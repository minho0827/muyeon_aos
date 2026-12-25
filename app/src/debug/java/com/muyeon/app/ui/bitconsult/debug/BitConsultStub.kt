package com.muyeon.app.ui.bitconsult.debug

import android.util.Log
import com.muyeon.app.ui.bit.debug.BitStub
import com.muyeon.app.ui.common.AppHttp
import com.muyeon.app.ui.common.NativeHttp
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONArray
import org.json.JSONObject

/**
 * ★ 2026-12-25 디버그 전용 가짜 서버(견적 보낸 뒤 비트 상담) — 규격(bit-consult-api.md) 모양 그대로 답해 진짜 파서 · Api 까지 지나간다.
 *   상담이 아닌 요청(위저드 등)은 [BitStub] 으로 넘긴다. 운영 서버로 아무것도 나가지 않는다.
 */
object BitConsultStub {
    data class Config(
        /** ok | off(enabled=false) | fail(500) | slow(6초) */
        val entry: String = "ok",
        /** 이 번째 보내기만 실패(0 = 없음). */
        val failSend: Int = 0,
        /** 보내기 응답 지연(ms). */
        val delayMs: Long = 700,
        /** 글 10줄 이상 · 긴 단어. */
        val long: Boolean = false,
        /** 방 읽기 실패. */
        val failRoom: Boolean = false,
        /** 보내면 409 마감. */
        val closed: Boolean = false,
        /** ★ 12-26 상담 방만 맥의 중계기(adb reverse tcp:8791)로 넘긴다 — 운영 상담 코드·진짜 AI, 저장과 강사 요청은 가짜. */
        val realAi: Boolean = false,
    )

    const val TAG = "BitConsultStub"
    const val ROOM = 12
    @Volatile var config = Config()
    private val PUBLIC_PROFILE = Regex("""/teachers/\d+(/reviews)?""")

    private var installed = false
    private var started = false
    private var popupSeen = false
    private var sends = 0
    private var seq = 0
    private var step = 0
    private var note: JSONObject? = null
    private val items = mutableListOf<JSONObject>()
    private var chips = JSONArray()
    private val saved = mutableMapOf<String, String>()

    @Synchronized fun install() {
        if (installed) return
        val stub = Interceptor(::answer)
        for (c in listOf(AppHttp.client, NativeHttp.sharedClient)) {
            OkHttpClient::class.java.getDeclaredField("interceptors").apply { isAccessible = true }.set(c, listOf(stub))
        }
        installed = true
    }

    @Synchronized fun reset(c: Config, withNote: Boolean, withRoom: Boolean) {
        config = c; relayFresh = true
        started = withRoom; popupSeen = false; sends = 0; step = 0
        items.clear(); chips = JSONArray(); saved.clear()
        note = if (withNote) noteJson() else null
    }

    private fun answer(chain: Interceptor.Chain): Response {
        val req = chain.request()
        val path = req.url.encodedPath.removePrefix("/api")
        val sent = req.body?.let { b -> Buffer().also(b::writeTo).readUtf8() }.orEmpty()
        Log.i(TAG, "${req.method} $path ${sent.take(300)}")
        // 실제 강사로 연습할 때만: 공개 프로필 · 후기 읽기는 로그인 정보 없이 실제 서버로.
        if (config.realAi && req.method == "GET" && PUBLIC_PROFILE.matches(path)) {
            return chain.proceed(req.newBuilder().removeHeader("Authorization").removeHeader("Cookie").build())
        }
        when {
            path.endsWith("/send") && !config.realAi -> Thread.sleep(config.delayMs)
            path == "/bit-consult/entry" && config.entry == "slow" -> Thread.sleep(6_000)
        }
        val (code, text) = synchronized(this) { route(req.method, path, sent) ?: BitStub.route(req.method, path, sent) }
        return Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(code).message("stub")
            .body(text.toResponseBody("application/json".toMediaType())).build()
    }

    // MARK: - 길

    private fun route(method: String, path: String, sent: String): Pair<Int, String>? {
        val body = runCatching { JSONObject(sent) }.getOrDefault(JSONObject())
        val room = "/bit-consult/rooms/$ROOM"
        if (config.realAi && path.startsWith(room)) return relay(method, path, sent)
        return when {
            path == "/bit-consult/entry" -> entry()
            path == "/bit-consult/popup" -> { popupSeen = true; 204 to "" }
            path == "/bit-consult/start" -> { started = true; 200 to roomJson().toString() }
            path == room -> if (config.failRoom) err(500, "ROOM_FAILED", "비트를 불러오지 못했어요. 잠시 후 다시 시도해 주세요.") else 200 to roomJson().toString()
            path == "$room/send" -> send(body)
            path == "$room/request" -> request(body)
            path == "$room/rate" -> 204 to ""
            path == "$room/memory" && method == "GET" -> 200 to memory().toString()
            path == "$room/memory" && method == "DELETE" -> { items.clear(); chips = JSONArray(); step = 0; 200 to roomJson().toString() }
            path.startsWith("$room/summary/") && path.endsWith("/add") -> add(path.split("/")[5])
            path.startsWith("$room/summary/") && path.endsWith("/edit") -> edit(path.split("/")[5], body)
            path.startsWith("/bit-consult/quotes/") && method == "DELETE" -> { note = null; 204 to "" }
            method == "GET" && (path == "/quotes/$QUOTE" || path == "/public/quotes/$QUOTE") -> 200 to quote().toString()
            method == "GET" && path == "/quotes/$QUOTE/recommendations" -> 200 to """{"teachers":[]}"""
            else -> null
        }
    }

    private var relayFresh = true

    private fun relay(method: String, path: String, sent: String): Pair<Int, String> = runCatching {
        val url = java.net.URL("http://127.0.0.1:8791$path" + if (relayFresh) "?reset=1" else "")
        val c = url.openConnection() as java.net.HttpURLConnection
        c.requestMethod = method; c.connectTimeout = 3_000; c.readTimeout = 40_000
        if (sent.isNotEmpty()) { c.doOutput = true; c.outputStream.use { it.write(sent.toByteArray()) } }
        val code = c.responseCode
        val text = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
        relayFresh = false
        if (path.endsWith("/add") && code < 400) JSONObject(text).getJSONArray("updated").optJSONObject(0)?.optJSONArray("rows")?.let { note = noteJson(it) }
        code to text
    }.getOrElse { Log.w(TAG, "relay", it); err(502, "RELAY", "맥과 연결이 끊겼어요. 케이블과 중계기를 확인해 주세요.") }

    private fun entry(): Pair<Int, String> = when (config.entry) {
        "fail" -> err(500, "X", "서버 오류")
        "off" -> 200 to JSONObject().put("enabled", false).toString()
        else -> 200 to JSONObject().put("enabled", true)
            .put("popup", if (popupSeen || started) JSONObject.NULL else obj("title" to "말 못 한 고민 있으신가요?", "body" to "비트가 먼저 듣고, 마음 편히 전할 수 있게 정리해 드릴게요", "yes" to "비트에게 털어놓기", "later" to "나중에"))
            .put("button", if (started) obj("title" to "비트 상담 이어하기", "sub" to "나누던 이야기를 이어 갈 수 있어요") else obj("title" to "비트와 상담하기", "sub" to "고민을 들려주시면 마음을 담아 정리해 드려요"))
            .put(
                "consent",
                obj("title" to "시작하기 전에, 이것만 먼저 말씀드릴게요", "body" to "아픈 곳이나 몸 상태처럼 조심스러운 이야기를 나눌 수도 있어서, 먼저 편하게 여쭤보고 시작하고 싶어요 🤍", "agree" to "동의하고 시작", "cancel" to "괜찮아요, 안 할래요").put(
                    "items",
                    JSONArray()
                        .put(obj("label" to "이런 이야기를 저장해 둬요", "text" to "나눠 주신 고민과 몸 상태, 목표를 놓치지 않고 기억해 둘게요"))
                        .put(obj("label" to "이럴 때만 써요", "text" to "이야기를 정리하고, 잘 맞는 선생님을 찾아 드릴 때 써요"))
                        .put(obj("label" to "선생님께는 이렇게 보여요", "text" to "[견적서에 추가]를 직접 누르셨을 때만 보여 드려요. 누르시기 전에는 보이지 않으니 편하게 말씀해 주세요"))
                        .put(obj("label" to "언제든 지우실 수 있어요", "text" to "직접 지우시거나 탈퇴하시면 저장해 둔 이야기도 지워 드려요")),
                ),
            )
            .put("conversationId", if (started) ROOM else JSONObject.NULL).put("note", note ?: JSONObject.NULL).toString()
    }

    private fun roomJson() = JSONObject().put("id", ROOM).put("quoteId", QUOTE).put("name", "비트")
        .put(
            "welcome",
            obj("title" to "어떤 마음이\n제일 쓰이세요?", "body" to "보내신 발레 레슨 요청, 차근차근 보고 있어요.", "label" to "많이들 나누시는 고민", "moreLabel" to "더보기")
                .put("chips", chips("scoliosis" to "척추측만증이 있어요", "posture" to "자세를 바로잡고 싶어요", "stiff" to "몸이 너무 뻣뻣해요", "knee" to "무릎이 아파요", "first" to "춤은 처음이에요"))
                .put("more", chips("late" to "늦게 시작해도 될까요", "restart" to "쉬었다 다시 해요", "cost" to "레슨비가 걱정돼요", "prep" to "준비물이 궁금해요")),
        )
        .put("items", JSONArray(items.map { it })).put("chips", chips)
        .put("placeholder", "마음에 걸리는 점, 편하게 적어 주세요").put("canSend", true)

    // MARK: - 대화

    private fun send(b: JSONObject): Pair<Int, String> {
        val id = b.optString("clientMsgId")
        saved[id]?.let { return 200 to it }
        if (config.closed) return err(409, "CONSULT_CLOSED", "마감된 요청이라 상담을 이어 갈 수 없어요.")
        sends++
        if (sends == config.failSend) return err(502, "CONSULT_FAILED", "지금은 답을 드리기 어려워요. 잠시 후 다시 보내 주세요.")
        lock()
        val kind = b.optString("kind")
        val said = when (kind) {
            "TEXT" -> b.optString("text")
            "ASK" -> "윤가온 강사님이 저와 잘 맞을까요?"
            "OPTION" -> pick(b.optString("itemId"), b.optString("optionId"))
            else -> chipLabel(b.optString("chipId"))
        }
        val user = item("user", 0, null).put("text", said).put("imageUrl", JSONObject.NULL).put("heart", kind == "CHIP" && step == 0).put("clientMsgId", id)
        return finish(id, user, if (kind == "ASK") answerAsk() else next(b.optString("chipId")))
    }

    private data class Turn(val items: List<JSONObject>, val chips: JSONArray, val action: String? = null)

    private fun next(chipId: String): Turn = when {
        chipId == "open" -> Turn(listOf(text("견적서 화면으로 모셔다 드릴게요.", 600)), JSONArray(), "OPEN_QUOTE")
        chipId == "teacher" -> Turn(
            listOf(
                text("회원님 마음에 잘 맞는 선생님을 찾아봤어요.", 1800, "강사 찾는 중", mood = "joy").put("steps", JSONArray(listOf("같은 동네 선생님을 보고 있어요", "체형 레슨 경험을 살펴보고 있어요", "후기를 읽고 있어요"))),
                people(),
            ),
            chips("academy" to "학원도 볼래요", "open" to "견적서 보기"),
        )
        chipId == "tip" -> Turn(
            listOf(
                text(if (config.long) LONG else "처음에는 **바닥에서 하는 기초 동작과 천천히 중심 잡는 연습**으로 마음을 놓고 시작하는 수업이 잘 맞아요 🤍", 900, mood = "empathy", rateable = true),
                item("future_card", 100, "정리 중").put("title", "모르는 카드"),
            ),
            chips("teacher" to "강사 추천받기", "summary" to "정리 보기", "open" to "견적서 보기", "more" to "더 이야기하기"),
        )
        else -> script()
    }

    /** 고민 → 질문 둘 → 안전 · 정리. */
    private fun script(): Turn {
        step++
        return when (step) {
            1 -> Turn(
                listOf(
                    text("무릎이 아프시다니 많이 걱정되셨겠어요 🤍 어떤 동작에서 불편한지 알면 선생님이 무리 가지 않게 수업을 조절해 주실 수 있어요.", 1100, mood = "empathy"),
                    choice("어떤 동작에서 제일 아프세요?", "무릎 구부릴 때", "점프하고 내려올 때", "돌 때", "계단 오를 때"),
                ),
                JSONArray(),
            )
            2 -> Turn(listOf(choice("언제부터 아프셨어요? 그동안 많이 신경 쓰이셨을 것 같아요.", "1주 안쪽", "한 달쯤", "몇 달 넘었어요")), chips("skip" to "건너뛰기", "why" to "왜 물어보세요?"))
            3 -> Turn(
                listOf(
                    item("safety", 900, "확인 중", "worry").put("title", "먼저 확인하시면 좋아요").put("body", "아픈데 참고 연습하지 마세요. **2주 넘게 아프면** 레슨 전에 진료를 먼저 받는 게 좋아요."),
                    text("들려주신 이야기를 선생님께 전하기 좋게 정리해 봤어요.", 1000, "정리 중", mood = "joy"),
                    item("pose", 300, null, "joy").put("pose", "celebrate"),
                    summary(),
                ),
                chips("teacher" to "강사 추천받기", "tip" to "조심할 점 알려 주세요"),
            )
            else -> Turn(
                listOf(text(if (config.long) LONG else "그러셨군요. 편하게 더 말씀해 주세요. 선생님께 전할 이야기에 함께 담아 둘게요 🤍", 900, mood = "love", rateable = true)),
                chips("teacher" to "강사 추천받기"),
            )
        }
    }

    private fun answerAsk() = Turn(
        listOf(text("윤가온 강사님은 **체형 레슨**을 오래 하셨어요. 무릎 이야기를 먼저 전해 두시면 더 편하실 거예요.", 1200, "프로필 읽는 중", mood = "cheer", rateable = true)),
        chips("teacher" to "강사 추천받기"),
    )

    private fun request(b: JSONObject): Pair<Int, String> {
        val id = b.optInt("targetId")
        val open = items.lastOrNull { it.optString("type") == "summary" }?.takeIf { it.optString("state") == "OPEN" }
        if ((open != null) != b.has("noteItemId")) return err(400, "NOTE", "확인 창을 거치지 않았어요.")
        val withNote = open != null && b.optString("noteItemId") == open.optString("id")
        if (id == 89) return err(409, "ALREADY", "이미 견적을 보내신 선생님이에요.")
        items.filter { it.optString("type") == "people" }.forEach { p ->
            p.getJSONArray("people").let { a -> (0 until a.length()).map(a::getJSONObject) }.filter { it.optInt("id") == id }.forEach { it.put("requested", true).put("requestLabel", "요청을 보냈어요") }
        }
        return finish(null, null, Turn(listOf(text("윤가온 강사님께 요청을 보냈어요. 답이 오면 알려 드릴게요 🤍${if (withNote) " 상담 정리도 함께 보실 수 있어요." else ""}", 800, "보내는 중", mood = "joy")), chips("open" to "견적서 보기")), items.filter { it.optString("type") == "people" })
    }

    private fun add(itemId: String): Pair<Int, String> {
        val card = items.firstOrNull { it.optString("id") == itemId } ?: return err(404, "NOT_FOUND", "정리를 찾지 못했어요.")
        card.put("state", "ADDED").put("addLabel", "견적서에 추가했어요")
        note = noteJson(card.getJSONArray("rows"))
        return finish(null, null, Turn(listOf(text("견적서에 넣어 두었어요. 선생님이 보시고 더 세심하게 준비해 주실 거예요.", 700, mood = "joy")), chips("teacher" to "강사 추천받기", "open" to "견적서 보기")), listOf(card))
    }

    private fun edit(itemId: String, b: JSONObject): Pair<Int, String> {
        val card = items.first { it.optString("id") == itemId }
        val labels = card.getJSONArray("rows").let { a -> (0 until a.length()).map(a::getJSONObject) }.associate { it.optString("key") to it.optString("label") }
        val rows = JSONArray()
        b.getJSONArray("rows").let { a -> (0 until a.length()).map(a::getJSONObject) }.filter { it.optString("value").isNotBlank() }
            .forEach { rows.put(obj("key" to it.optString("key"), "label" to labels[it.optString("key")].orEmpty(), "value" to it.optString("value"))) }
        b.optString("memo").takeIf { it.isNotBlank() }?.let { rows.put(obj("key" to "memo", "label" to "전할 말", "value" to it)) }
        card.put("rows", rows)
        return 200 to JSONObject().put("item", card).toString()
    }

    private fun finish(clientMsgId: String?, user: JSONObject?, turn: Turn, updated: List<JSONObject> = emptyList()): Pair<Int, String> {
        user?.let { items += it }
        items += turn.items
        chips = turn.chips
        val text = JSONObject().put("userItem", user ?: JSONObject.NULL).put("updated", JSONArray(updated)).put("items", JSONArray(turn.items)).put("chips", turn.chips)
            .put("action", turn.action ?: JSONObject.NULL).toString()
        clientMsgId?.let { saved[it] = text }
        return 200 to text
    }

    // MARK: - 조각

    private fun obj(vararg p: Pair<String, Any?>) = JSONObject().also { o -> p.forEach { (k, v) -> o.put(k, v) } }
    private fun chips(vararg p: Pair<String, String>) = JSONArray(p.map { obj("id" to it.first, "label" to it.second) })
    private fun err(code: Int, c: String, m: String) = code to obj("statusCode" to code, "code" to c, "message" to m).toString()

    private fun item(type: String, delay: Int, status: String?, mood: String? = null) = JSONObject().put("id", "a${++seq}-0").put("type", type)
        .put("at", java.time.Instant.now().toString()).put("delayMs", delay).put("status", status ?: JSONObject.NULL).put("steps", JSONObject.NULL).put("mood", mood ?: JSONObject.NULL)

    private fun text(t: String, delay: Int, status: String? = "생각 중", mood: String? = null, rateable: Boolean = false) =
        item("text", delay, status, mood).put("text", t).put("rateable", rateable).put("rating", JSONObject.NULL)

    private fun choice(q: String, vararg o: String) = item("choice", 900, "입력 중", "curious").put("question", q)
        .put("options", JSONArray(o.mapIndexed { i, s -> obj("id" to "$i", "label" to s) })).put("selectedId", JSONObject.NULL).put("locked", false)

    private fun rows() = JSONArray()
        .put(obj("key" to "concern", "label" to "고민", "value" to "무릎이 아파요"))
        .put(obj("key" to "motion", "label" to "아픈 동작", "value" to "점프하고 내려올 때"))
        .put(obj("key" to "since", "label" to "기간", "value" to "한 달쯤"))
        .put(obj("key" to "goal", "label" to "바라는 점", "value" to if (config.long) LONG_NOTE else "안 아프게 배우기"))

    private fun summary() = item("summary", 1100, "정리 중", "joy").put("title", "선생님께 전할 이야기").put("rows", rows())
        .put("state", "OPEN").put("editLabel", "수정하기").put("addLabel", "견적서에 추가")

    private fun people(): JSONObject {
        fun p(id: Int, name: String, sub: String, reason: String) = obj(
            "id" to id, "name" to name, "title" to "$name 강사", "imageUrl" to JSONObject.NULL, "sub" to sub, "reason" to reason, "requested" to false,
            "requestLabel" to "이 선생님께 견적 요청", "askLabel" to "비트에게 더 물어보기", "profilePath" to "/teachers/$id",
            "missing" to obj("label" to "아직 확인하지 못한 정보", "text" to "주차, 레슨실 위치는 선생님께 여쭤보세요."),
        ).put(
            "detail",
            JSONArray().put(obj("label" to "추천한 이유", "text" to "같은 동네에서 체형 레슨을 오래 하셨어요."))
                .put(obj("label" to "경력", "text" to "발레단 활동 8년 · 성인 취미반 6년")).put(obj("label" to "레슨 스타일", "text" to "천천히, 설명을 자세히 해 주시는 편이에요.")),
        )
        return item("people", 900, "강사 찾는 중", "joy").put("title", "마음이 맞을 선생님").put("note", "가상의 선생님이에요. 견적을 받아 보고 골라 주세요.").put("kind", "TEACHER")
            .put("people", JSONArray().put(p(88, "윤가온", "서울 송파구 · 발레", "같은 동네 · 체형 레슨")).put(p(89, "한다온", "서울 강동구 · 발레", "성인 입문 레슨 6년")).put(p(90, "서이든", "서울 송파구 · 발레", "재활 운동 자격")))
    }

    private fun noteJson(rows: JSONArray = rows()) = obj("title" to "비트 상담 정리", "sub" to "회원이 직접 추가 · 오늘 14:20", "updatedAt" to "2026-12-25T05:20:00Z").put("rows", rows)

    private fun memory() = JSONObject().put("title", "비트가 기억하는 내용").put("body", "상담을 이어 가려고 이만큼만 기억하고 있어요.")
        .put("rows", if (items.isEmpty()) JSONArray() else rows()).put("empty", "아직 기억하는 내용이 없어요.").put("okLabel", "확인").put("clearLabel", "대화와 기억 지우기")

    private fun quote() = JSONObject().put(
        "quote",
        JSONObject().put("id", QUOTE).put("categoryId", "ballet").put("region", "서울 송파구").put("status", "OPEN").put("createdAt", "2026-12-25T03:00:00Z").put("expired", false)
            .put("describedAnswers", JSONArray().put(obj("questionId" to "class", "label" to "어떤 수업", "value" to "성인 발레")).put(obj("questionId" to "detail", "label" to "추가 요청사항", "value" to "평일 저녁이면 좋겠어요")))
            .put("consultNote", note ?: JSONObject.NULL),
    ).put("responses", JSONArray())

    private fun lock() = items.filter { it.optString("type") == "choice" }.forEach { it.put("locked", true) }

    private fun pick(itemId: String, optionId: String): String {
        val card = items.first { it.optString("id") == itemId }.put("selectedId", optionId)
        val options = card.getJSONArray("options")
        return (0 until options.length()).map(options::getJSONObject).first { it.optString("id") == optionId }.optString("label")
    }

    private fun chipLabel(id: String): String {
        val w = roomJson().getJSONObject("welcome")
        val all = listOf(chips, w.getJSONArray("chips"), w.getJSONArray("more"))
        return all.flatMap { a -> (0 until a.length()).map(a::getJSONObject) }.firstOrNull { it.optString("id") == id }?.optString("label") ?: id
    }

    const val QUOTE = 555
    /** 한 줄 300자 가까운 정리 — 견적서에서 잘리지 않는지 본다. */
    private const val LONG_NOTE = "다음 달 셋째 주 토요일 결혼식에서 신랑과 둘이 3분 정도 축무를 추고 싶어요. 평일은 저녁 8시 이후만 되고 주말은 오전이 좋아요. 예전에 왼쪽 발목을 접질린 적이 있어서 점프는 조금 무서워요. 음악은 아직 못 골라서 추천을 받고 싶고, 연습 영상을 찍어 집에서 복습해도 되는지 궁금해요. 치마를 입고 출 예정이라 돌 때 걸리지 않는 동작이면 좋겠어요. 끝까지보이는지확인하는마지막말"
    private val LONG = (1..12).joinToString("\n") { "$it. 천천히 **중심 잡는 연습**부터 해요 🤍" } + "\n플리에턴아웃그랑바뜨망데브로페아라베스크에샤페앙트르샤그랑주떼" + "\nhttps://example.com/a-very-long-word-without-any-break-in-the-middle"
}
