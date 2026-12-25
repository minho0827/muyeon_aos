package com.muyeon.app.ui.earnloop

import com.muyeon.domain.model.points.BeetEmotion
import com.muyeon.domain.model.points.BeetForm
import com.muyeon.domain.model.points.BeetSnack
import com.muyeon.domain.model.points.BeetSnacks
import org.json.JSONArray
import org.json.JSONObject

/**
 * ★ 2026-12-17 포인트 계속 모으기 A안 — 앱 모델(서버: muyeon-backend earn-loop.service · dance-qna.service).
 *   설계: muyeon-backend docs/plans/earn-loop-a-design.md. JSON 은 org.json 으로 직접 읽는다(빈 칸은 기본값).
 */

private fun JSONObject.str(k: String): String? = if (isNull(k)) null else optString(k).takeIf { it.isNotBlank() }
private fun JSONObject.lng(k: String): Long? = if (isNull(k) || !has(k)) null else optLong(k)
private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

/** POST /benefits/beet/water · nutrient · harvest. */
data class BeetActResult(val status: String, val cells: Int?, val goal: Int?, val stage: Int?, val canHarvest: Boolean, val amount: Long, val balance: Long?) {
    val ok: Boolean get() = status == "ok"
    companion object {
        fun parse(text: String): BeetActResult = JSONObject(text).let { o ->
            BeetActResult(
                o.optString("status", "error"), o.lng("cells")?.toInt(), o.lng("goal")?.toInt(), o.lng("stage")?.toInt(),
                o.optBoolean("canHarvest"), o.lng("amount") ?: 0, o.lng("balance"),
            )
        }
    }
}

/** ★ 12-25 POST /benefits/beet/evolve. [to] 는 ok 일 때만. */
data class BeetGrowResult(val status: String, val to: BeetForm?) {
    val ok: Boolean get() = status == "ok"
    companion object {
        fun parse(text: String): BeetGrowResult = JSONObject(text).let { BeetGrowResult(it.optString("status", "error"), it.optJSONObject("to")?.beetForm()) }
    }
}

/** ★ 12-25 POST /benefits/beet/name. status: ok | too_long | bad_word | not_ready | ineligible. */
data class BeetNameResult(val status: String, val petName: String?, val form: BeetForm?) {
    companion object {
        fun parse(text: String): BeetNameResult = JSONObject(text).let { BeetNameResult(it.optString("status", "error"), it.str("petName"), it.optJSONObject("form")?.beetForm()) }
    }
}

/** ★ 12-25 POST /benefits/beet/learn. [line] = 비트가 하는 말(서버가 이름까지 채운 글). */
data class BeetLearnResult(val status: String, val emotion: BeetEmotion?, val line: String) {
    companion object {
        fun parse(text: String): BeetLearnResult = JSONObject(text).let { o ->
            val e = o.optJSONObject("emotion")
            BeetLearnResult(o.optString("status", "error"), e?.str("code")?.let { BeetEmotion(it, e.str("name") ?: "", e.str("hint") ?: "") }, e?.str("line") ?: "")
        }
    }
}

/** ★ 12-25 GET /benefits/beet/dex — 내 비트의 다섯 단계. 못 만난 칸은 [BeetDexItem.form] 이 null. */
data class BeetDex(val items: List<BeetDexItem>, val have: Int, val total: Int) {
    companion object {
        fun parse(text: String): BeetDex = JSONObject(text).let { o ->
            BeetDex(o.optJSONArray("items").objects().map { BeetDexItem(it.optInt("stage"), it.beetForm()) }, o.optInt("have"), o.optInt("total"))
        }
    }
}
data class BeetDexItem(val stage: Int, val form: BeetForm?)

/** ★ 12-25 GET /benefits/beet/store — 비트 스토어. ★ 12-26 [packs] = 포인트로 사는 묶음(없으면 빈 목록). */
data class BeetStore(val snacks: BeetSnacks, val goods: List<BeetGood>, val packs: List<BeetPack> = emptyList()) {
    companion object {
        fun parse(text: String): BeetStore = JSONObject(text).let { o ->
            BeetStore(o.optJSONObject("snacks").beetSnacks(), o.optJSONArray("goods").objects().mapNotNull(BeetGood::parse), o.optJSONArray("packs").objects().mapNotNull(BeetPack::parse))
        }
    }
}

private fun JSONObject?.beetSnacks(): BeetSnacks {
    val items = this?.optJSONArray("items").objects().mapNotNull { i -> i.str("code")?.let { BeetSnack(it, i.str("name") ?: "", i.optInt("count"), i.power()) } }.filter { it.count > 0 }
    return BeetSnacks(this?.optInt("total") ?: 0, items)
}
private fun JSONObject.power(): Int = optInt("power", 1).coerceAtLeast(1)

/** ★ 12-26 포인트로 사는 묶음. */
data class BeetPack(val id: Int, val snack: String, val name: String, val count: Int, val price: Long) {
    companion object {
        internal fun parse(o: JSONObject): BeetPack? {
            val count = o.optInt("count"); val price = o.optLong("price")
            return if (count <= 0 || price <= 0) null else BeetPack(o.optInt("id"), o.str("snack") ?: return null, o.str("name") ?: "", count, price)
        }
    }
}

/** ★ 12-26 POST /benefits/beet/snacks/buy. status: ok | changed(값이 바뀜) | closed(팔지 않음) | ineligible. */
data class BeetBuyResult(val status: String, val snacks: BeetSnacks?, val balance: Long?) {
    companion object {
        fun parse(text: String): BeetBuyResult = JSONObject(text).let { o -> BeetBuyResult(o.optString("status", "error"), o.optJSONObject("snacks")?.beetSnacks(), o.lng("balance")) }
    }
}

/** ★ 12-26 GET /snack-invites/me — 간식 친구 초대. [every] 명마다 [snack] 하나, [towardNext] = 다음 간식까지 센 친구. */
data class SnackInvites(
    val active: Boolean, val link: String, val snack: Prize, val every: Int, val cakes: Int, val towardNext: Int, val monthCount: Int, val monthMax: Int, val friends: List<Friend>,
) {
    data class Prize(val code: String, val name: String, val power: Int)
    data class Friend(val name: String, val joinedAt: String?, val state: State)
    enum class State { DONE, WAITING, EXCLUDED }

    companion object {
        /** 링크나 간식이 없으면 초대할 수 없다 → null. */
        fun parse(text: String): SnackInvites? = JSONObject(text).let { o ->
            val s = o.optJSONObject("snack") ?: return null
            SnackInvites(
                o.optBoolean("active"), o.str("link") ?: return null, Prize(s.str("code") ?: return null, s.str("name") ?: "", s.power()), o.optInt("every", 2).coerceAtLeast(1),
                o.optInt("cakes"), o.optInt("towardNext"), o.optInt("monthCount"), o.optInt("monthMax"),
                o.optJSONArray("friends").objects().map { f -> Friend(f.str("name") ?: "", f.str("joinedAt"), State.entries.firstOrNull { it.name == f.str("state")?.uppercase() } ?: State.EXCLUDED) },
            )
        }
    }
}

/** 참여하고 받는 간식 한 줄. */
data class BeetGood(
    val code: String, val name: String, val amount: Int, val event: String, val appName: String?, val action: String, val often: String,
    val how: How, val missionCode: String?, val state: State, val power: Int = 1,
) {
    /** PROOF = 캡처를 올리면 하나 먼저, 확인 뒤 나머지 · FRIENDS = 간식 친구 초대 화면에서. */
    enum class How { PROOF, FRIENDS }
    enum class State { OPEN, WAITING, DONE, REJECTED }

    companion object {
        /** 모르는 방법이면 null — 앱이 도와줄 수 없는 줄은 보이지 않는다. */
        internal fun parse(o: JSONObject): BeetGood? {
            val how = How.entries.firstOrNull { it.name == o.str("how") } ?: return null
            return BeetGood(
                o.str("code") ?: return null, o.str("name") ?: "", o.optInt("amount"), o.str("event") ?: "", o.str("appName"), o.str("action") ?: "", o.str("often") ?: "",
                how, o.str("missionCode"), State.entries.firstOrNull { it.name == o.str("state")?.uppercase() } ?: State.OPEN, o.power(),
            )
        }
    }
}

private fun JSONObject.beetForm(): BeetForm? {
    val stage = optInt("stage")
    return str("code")?.takeIf { stage in 1..5 }?.let { BeetForm(it, stage, str("path"), str("name") ?: "") }
}

/** POST /benefits/pickup. */
data class PickupResult(
    val amount: Long, val base: Long?, val bonus: Long?, val streak: Int, val tomorrowAmount: Long, val maxAmount: Long, val balance: Long?, val already: Boolean,
) {
    companion object {
        fun parse(text: String): PickupResult = JSONObject(text).let { o ->
            PickupResult(
                o.lng("amount") ?: 0, o.lng("base"), o.lng("bonus"), o.optInt("streak"), o.lng("tomorrowAmount") ?: 0, o.lng("maxAmount") ?: 0,
                o.lng("balance"), o.optBoolean("already"),
            )
        }
    }
}

/** GET /benefits/quote-outcomes — 한 단계(답장 · 예약 확정). status: none|waiting|ready|paid|cancelled. */
data class OutcomeStep(val status: String, val amount: Long)

data class QuoteOutcome(val responseId: Int, val charged: Long, val reply: OutcomeStep, val booked: OutcomeStep) {
    companion object {
        /** enabled:false 면 빈 표. */
        fun parse(text: String): Map<Int, QuoteOutcome> {
            val o = JSONObject(text)
            if (!o.optBoolean("enabled")) return emptyMap()
            fun step(x: JSONObject?) = OutcomeStep(x?.optString("status", "none") ?: "none", x?.optLong("amount") ?: 0)
            return o.optJSONArray("items").objects().associate { i ->
                val id = i.optInt("responseId")
                id to QuoteOutcome(id, i.optLong("charged"), step(i.optJSONObject("reply")), step(i.optJSONObject("booked")))
            }
        }
    }
}

/** GET /benefits/lesson-promo. */
data class LessonPromo(
    val code: String,
    val visitAmount: Long,
    val dailyCap: Long,
    val requestAmount: Long,
    val todayEarned: Long,
    val lessons: List<PromoLesson>,
) {
    /** 오늘 들어온 사람 수 · 하루 최대 사람 수. */
    val todayPeople: Int get() = if (visitAmount <= 0) 0 else (todayEarned / visitAmount).toInt()
    val maxPeople: Int get() = if (visitAmount <= 0) 0 else (dailyCap / visitAmount).toInt()

    companion object {
        /** enabled:false 면 null. */
        fun parse(text: String): LessonPromo? {
            val o = JSONObject(text)
            if (!o.optBoolean("enabled")) return null
            return LessonPromo(
                o.optString("code"), o.optLong("visitAmount", 50), o.optLong("dailyCap", 100), o.optLong("requestAmount", 200), o.optLong("todayEarned"),
                o.optJSONArray("lessons").objects().map { l ->
                    PromoLesson(
                        l.optInt("lessonId"), l.optString("title"), l.str("image"), l.optString("link"), l.optString("promoText"),
                        l.optJSONArray("hashtags")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } }.orEmpty(),
                    )
                },
            )
        }
    }
}

data class PromoLesson(val lessonId: Int, val title: String, val image: String?, val link: String, val promoText: String, val hashtags: List<String>) {
    /** 복사·공유할 글 — 문구 · 해시태그 · 링크. */
    fun shareText(): String = buildString {
        append(promoText.trim())
        if (hashtags.isNotEmpty()) append("\n").append(hashtags.joinToString(" ") { if (it.startsWith("#")) it else "#$it" })
        append("\n").append(link)
    }
}

// ───────────────────────── 무용 질문 ─────────────────────────

data class QnaAuthor(val id: Int, val name: String, val image: String?, val isTeacher: Boolean, val isDancer: Boolean = false) {
    companion object {
        fun parse(o: JSONObject?) = QnaAuthor(o?.optInt("id") ?: 0, o?.str("name") ?: "회원", o?.str("image"), o?.optBoolean("isTeacher") == true, o?.optBoolean("isDancer") == true)
    }
}

/** 질문 상태 — OPEN(답변 대기) · ADOPTED(채택 완료) · CLOSED(마감) · HIDDEN(숨김). */
data class QnaQuestionItem(
    val id: Int, val title: String, val preview: String, val genre: String?, val answerCount: Int, val status: String, val createdAt: String?, val mine: Boolean, val author: QnaAuthor,
) {
    companion object {
        fun parse(o: JSONObject) = QnaQuestionItem(
            o.optInt("id"), o.optString("title"), o.optString("preview"), o.str("genre"), o.optInt("answerCount"), o.optString("status", "OPEN"),
            o.str("createdAt"), o.optBoolean("mine"), QnaAuthor.parse(o.optJSONObject("author")),
        )
    }
}

data class QnaPage(val items: List<QnaQuestionItem>, val nextCursor: String?) {
    companion object {
        fun parse(text: String): QnaPage = JSONObject(text).let { o ->
            QnaPage(o.optJSONArray("items").objects().map(QnaQuestionItem::parse), if (o.isNull("nextCursor") || !o.has("nextCursor")) null else o.optString("nextCursor"))
        }
    }
}

data class QnaQuestion(
    val id: Int, val title: String, val body: String, val genre: String?, val status: String, val answerCount: Int, val createdAt: String?, val mine: Boolean, val author: QnaAuthor,
)

/** [earnable] false = 강사 · 무용수 답변이 아니라 채택돼도 0P(없으면 true). */
data class QnaAnswer(val id: Int, val body: String, val createdAt: String?, val adopted: Boolean, val hidden: Boolean, val mine: Boolean, val author: QnaAuthor, val earnable: Boolean = true)

/** [askerVerified] 내 질문일 때만 true/false(본인 인증 여부), 남의 질문이면 null. */
data class QnaDetail(val question: QnaQuestion, val answers: List<QnaAnswer>, val canAdopt: Boolean, val myAnswerId: Int?, val rewardAmount: Long, val askerVerified: Boolean? = null) {
    companion object {
        fun parse(text: String): QnaDetail = JSONObject(text).let { o ->
            val q = o.getJSONObject("question")
            QnaDetail(
                QnaQuestion(
                    q.optInt("id"), q.optString("title"), q.optString("body"), q.str("genre"), q.optString("status", "OPEN"), q.optInt("answerCount"),
                    q.str("createdAt"), q.optBoolean("mine"), QnaAuthor.parse(q.optJSONObject("author")),
                ),
                o.optJSONArray("answers").objects().map { a ->
                    QnaAnswer(a.optInt("id"), a.optString("body"), a.str("createdAt"), a.optBoolean("adopted"), a.optBoolean("hidden"), a.optBoolean("mine"), QnaAuthor.parse(a.optJSONObject("author")), a.optBoolean("earnable", true))
                },
                o.optBoolean("canAdopt"), if (o.isNull("myAnswerId") || !o.has("myAnswerId")) null else o.optInt("myAnswerId"), o.optLong("rewardAmount", 50),
                if (o.has("askerVerified") && !o.isNull("askerVerified")) o.optBoolean("askerVerified") else null,
            )
        }
    }
}

/** POST /dance-qna/questions/:id/answers — rewardable=false 면 [reason] short|contact|copy|ineligible. */
data class AnswerPosted(val id: Int, val rewardable: Boolean, val reason: String?)

/** POST adopt — reward.status ok 면 [amount] 적립(받기 대기). 0P 면 서버가 [note](까닭 한 줄)를 줄 수 있다. */
data class AdoptResult(val status: String, val amount: Long, val note: String? = null)

/** POST /benefits/pickup/reminder — 광고 알림 수신 동의가 없으면 [consentRequired](켜지 않음). */
/** ★ 12-18 agreeAll(알림 모두 켜기) 이면 서버가 동의 시각 [agreedAt](ISO)을 준다. */
data class ReminderResult(val reminder: Boolean, val consentRequired: Boolean, val settingsPath: String? = null, val agreedAt: String? = null)

/** 무용 질문 장르 — 서버에 코드로 보낸다(iOS 와 같은 표). 모르는 코드는 그대로 보인다. */
enum class QnaGenre(val code: String) {
    BALLET("BALLET"), MODERN("MODERN"), KOREAN("KOREAN"), STREET("STREET"), ETC("ETC");

    companion object {
        fun from(code: String?): QnaGenre? = entries.firstOrNull { it.code == code }
    }
}

/** 목록 칸 — 전체 · 답변 대기 · 채택 완료 · 내 질문. */
enum class QnaFilter(val code: String) { ALL("all"), OPEN("open"), ADOPTED("adopted"), MINE("mine") }
