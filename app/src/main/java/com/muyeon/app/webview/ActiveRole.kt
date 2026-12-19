package com.muyeon.app.webview

import android.content.Context
import com.muyeon.app.BuildConfig
import com.muyeon.app.utils.TokenManager
import com.muyeon.domain.model.member.ActiveType
import com.muyeon.domain.model.member.LessonProviders
import com.muyeon.domain.model.member.RoleCapabilities
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 활성 회원유형 저장소 — iOS `RoleGate.activeType` 대응.
 *
 * 웹이 로그인·유형 전환 때마다 `syncActiveType` 브릿지로 보내주는데(muyeon-front AuthContext),
 * AOS 는 그동안 이 값을 **받고도 버리고 있었다**(SILENT_ACTIONS 로만 처리).
 * 그래서 네이티브 화면이 "지금 이 사람이 학원인가 강사인가"를 알 방법이 없었다.
 *
 * ★ 서버 판정은 여전히 요청 헤더(X-Active-Type)와 토큰이 한다. 이 값은 **화면 분기 전용**이다.
 *   여기 값이 틀려도 서버가 막아주므로, UI 는 보수적으로(막는 쪽으로) 쓰는 게 안전하다.
 *
 * ★★ 2026-12-19 유형 판정은 앱에서 여기 한 곳(사용자 결정 — 다음에 다시 흩어지지 않게).
 *   - 지금 유형 · 보유 유형 · 서버 `capabilities`(지금 유형으로 할 수 있는 일)를 모두 이 객체가 들고 있다.
 *   - GET /me/roles 를 부르는 세 길(syncFromServer · fetchRolesJson · MainViewModel.refreshRoles)은
 *     받은 값을 반드시 [applyRoles] 로 여기에 넣는다. 화면이 따로 들고 있지 않는다.
 *   - 화면은 "강사면 …" 같은 유형 문자열 비교를 새로 만들지 말고 [capabilities] · ActiveType 상수 · TypeFeature 를 읽는다.
 *   - 레슨 운영(AI 레슨 · 내 레슨 관리 · 레슨 만들기 · 견적 보내기 · 자동 견적)은 [canProvideLessons] 하나로 판정한다.
 *     예전 allowLessonProvider 는 무용수만 막고 일반 · 공연팀은 그냥 들여보냈다 → 지금은 막히면
 *     공통 유형 전환 팝업(LessonProviderGate → TypeGate, "강사 유형으로 전환하고 이용")을 띄운다.
 *   - 서버가 capabilities 를 안 주면(옛 서버) [RoleCapabilities.fallback] — 레슨 제공 유형 명부([LessonProviders]) 규칙.
 */
object ActiveRole {
    private const val PREFS = "muyeon.role"
    private const val KEY = "activeType"
    const val ACADEMY = ActiveType.ACADEMY
    const val TEACHER = ActiveType.TEACHER
    const val DANCER = ActiveType.DANCER

    /**
     * 헤더 부착용 앱 컨텍스트 — 네이티브 API 클라이언트는 Context 없이 토큰만 받는 구조라,
     *  여기 한 번 붙들어 두고 [withActiveType] 이 꺼내 쓴다. (TokenManager.getAccessToken 이 매번 bind)
     */
    @Volatile private var appContext: Context? = null

    /**
     * ★ 2026-11-16 지금 유형 알림 — 화면이 유형을 한 번만 읽고 잔상을 남기지 않게, 저장(store)·지우기(clear) 때마다 새 값이 흐른다.
     *  셸 밖 화면(채팅방·무용수 상세·캐스팅 상세·견적)은 [rememberActiveType] 또는 이 흐름을 구독한다.
     *  값은 화면용 유형(취미·공간은 일반).
     */
    private val _type = kotlinx.coroutines.flow.MutableStateFlow(com.muyeon.domain.model.member.ActiveType.GENERAL)
    val type: kotlinx.coroutines.flow.StateFlow<String> = _type

    private fun publish(raw: String?) { _type.value = com.muyeon.domain.model.member.ActiveType.visible(raw) }

    fun bind(context: Context) {
        if (appContext == null) {
            val app = context.applicationContext
            appContext = app
            val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            publish(prefs.getString(KEY, null))
            // 지난번 서버가 알려 준 레슨 제공 유형 — 스플래시를 건너뛰고 복원된 화면에서도 같은 규칙을 쓴다.
            prefs.getString(KEY_PROVIDERS, null)?.let { LessonProviders.update(it.split(',')) }
            LessonProviders.onChanged = { now -> prefs.edit().putString(KEY_PROVIDERS, now.joinToString(",")).apply() }
            if (caps == null) caps = prefs.getString(KEY_CAPS, null)?.let { runCatching { parseCapabilities(JSONObject(it)) }.getOrNull() }
        }
    }

    private const val KEY_PROVIDERS = "lessonProviderTypes"
    private const val KEY_HELD = "heldTypes"
    private const val KEY_CAPS = "capabilities"

    /** 마지막으로 서버가 알려 준 capabilities(그때 유형 기준). 유형이 바뀌면 [capabilities] 가 쓰지 않는다. */
    @Volatile private var caps: RoleCapabilities? = null

    /**
     * ★ 2026-12-19 지금 유형으로 할 수 있는 일 — 서버 값이 지금 유형 것이면 그 값, 아니면(옛 서버 · 유형을 막 바꿈) 예전 규칙.
     */
    fun capabilities(context: Context): RoleCapabilities {
        val now = current(context)
        return caps?.takeIf { it.isFor(now) } ?: RoleCapabilities.fallback(now)
    }

    /** 레슨 운영(AI 레슨 · 내 레슨 관리 · 레슨 만들기 · 견적 보내기 · 자동 견적)을 지금 유형으로 할 수 있나. */
    fun canProvideLessons(context: Context): Boolean = capabilities(context).lessonProvider

    /**
     * ★ 2026-12-19 GET /me/roles 결과를 넣는 단 한 곳 — 보유 유형 · capabilities.
     *  [held] 가 null 이면(응답에 없음) 보유 유형은 그대로, [capabilities] 가 null 이면(옛 서버) 저장한 값을 지운다.
     */
    fun applyRoles(held: List<String>?, capabilities: RoleCapabilities?) {
        caps = capabilities
        val prefs = appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE) ?: return
        val e = prefs.edit()
        held?.let { h -> e.putString(KEY_HELD, h.map { it.trim().uppercase() }.filter { it.isNotBlank() }.joinToString(",")) }
        if (capabilities == null) e.remove(KEY_CAPS) else e.putString(KEY_CAPS, encodeCapabilities(capabilities).toString())
        e.apply()
    }

    /** GET /me/roles 본문(JSON 글) → [applyRoles]. 못 읽으면 아무것도 바꾸지 않는다. */
    fun applyRolesJson(text: String?) {
        val o = runCatching { JSONObject(text ?: return) }.getOrNull() ?: return
        val held = o.optJSONArray("held")?.let { a -> (0 until a.length()).map { a.optString(it) } }
        applyRoles(held, parseCapabilities(o.optJSONObject("capabilities")))
    }

    /** 서버 `capabilities` 칸 → 값. activeType 이 없으면 어느 유형 값인지 몰라 쓰지 않는다(null). */
    fun parseCapabilities(o: JSONObject?): RoleCapabilities? {
        o ?: return null
        val t = o.optString("activeType").takeIf { it.isNotBlank() && it != "null" } ?: return null
        return RoleCapabilities(
            activeType = ActiveType.visible(t),
            lessonProvider = o.optBoolean("lessonProvider"),
            quoteProvider = o.optBoolean("quoteProvider"),
            teacherProfile = o.optBoolean("teacherProfile"),
            dancerProfile = o.optBoolean("dancerProfile"),
            qnaReward = o.optBoolean("qnaReward"),
            academyPending = o.optBoolean("academyPending"),
            reviewWriter = o.optBoolean("reviewWriter"),
        )
    }

    private fun encodeCapabilities(c: RoleCapabilities): JSONObject = JSONObject()
        .put("activeType", c.activeType).put("lessonProvider", c.lessonProvider).put("quoteProvider", c.quoteProvider)
        .put("teacherProfile", c.teacherProfile).put("dancerProfile", c.dancerProfile).put("qnaReward", c.qnaReward)
        .put("academyPending", c.academyPending).put("reviewWriter", c.reviewWriter)

    /**
     * ★ 2026-11-26 보유 유형(서버 /api/me/roles 의 held). 원장 판정(AcademyLessonRequest)용.
     *  아직 읽지 못했으면 null — 그때는 활동 유형만으로 판정한다. iOS RoleGate.heldTypes 와 같다.
     */
    fun heldTypes(): List<String>? =
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.getString(KEY_HELD, null)
            ?.split(',')?.filter { it.isNotBlank() }

    /**
     * ★ 2026-11-16 서버가 알려 준 레슨 제공 유형(/auth/me·/app-gate 의 lessonProviderTypes)을 명부에 반영한다(저장은 bind 의 onChanged).
     *  값이 없으면(null) 기본(강사·학원)으로 돌아간다.
     */
    fun storeLessonProviders(context: Context, types: List<String>?) {
        bind(context)
        LessonProviders.update(types)
    }

    /** JSON 응답(/auth/me·/app-gate)에서 lessonProviderTypes 를 읽어 반영한다. 칸이 없으면 기본값. */
    fun storeLessonProviders(context: Context, json: JSONObject?) {
        val arr = json?.optJSONArray("lessonProviderTypes")
        storeLessonProviders(context, arr?.let { a -> (0 until a.length()).map { a.optString(it) } })
    }

    /** 로컬 값이 바뀔 때마다 오른다 — 응답이 늦게 온 서버 동기화가 그사이 바꾼 값을 덮지 않게 한다. */
    @Volatile private var version = 0

    fun store(context: Context, type: String?) {
        bind(context)
        version++
        val v = (type ?: "").trim().uppercase().ifEmpty { "GENERAL" }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, v).apply()
        publish(v)
    }

    /** 로그아웃 — 다음 계정이 앞 계정의 유형을 X-Active-Type 으로 물려받지 않게 지운다. */
    fun clear(context: Context) {
        bind(context)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY).remove(KEY_HELD).remove(KEY_CAPS).apply()
        caps = null
        publish(null)
    }

    private val syncClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    /**
     * 서버에 저장된 활성유형으로 맞춘다 — 로그인 직후·화면 복귀 때. iOS `RoleGate.syncFromServer` 1:1.
     *  웹 syncActiveType 통지만 기다리면 가입 직후(서버는 강사, 앱은 GENERAL)나 계정을 바꾼 뒤
     *  낡은 값이 헤더로 나가 이력서 저장 등이 403 으로 막혔다(2026-10-18 iOS 사고). 웹 재통지는 하지 않는다.
     *  실패하면 기존 값을 그대로 둔다(서버가 DB 활성유형과 다시 대조한다).
     */
    fun syncFromServer(context: Context) {
        val app = context.applicationContext
        val token = TokenManager.getAccessToken(app)
        if (token.isNullOrEmpty()) {
            clear(app)
            return
        }
        val startedAt = version
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val req = Request.Builder()
                    .url("${BuildConfig.API_BASE_URL}/api/me/roles")
                    .addHeader("Authorization", "Bearer $token")
                    .get().build()
                syncClient.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) {
                        // ★ 2026-11-04 화면 복귀마다 도는 조회 — 세션 교체·정지면 강제 로그아웃(놓친 소켓 신호 보완).
                        if (TokenManager.getAccessToken(app) == token) com.muyeon.app.chat.socket.ForceLogout.checkResponse(app, res.code, res.body?.string())
                        return@use
                    }
                    val text = res.body?.string().orEmpty().ifBlank { "{}" }
                    val body = JSONObject(text)
                    val type = body.optString("activeType")
                    bind(app)
                    applyRolesJson(text)
                    // ★ 조회 중에 사용자가 전환했으면(웹 syncActiveType·네이티브 선택) 이 응답은 옛 값이다.
                    if (type.isNotBlank() && type != "null" && version == startedAt) store(app, type)
                }
            } catch (_: Exception) {
                // 네트워크 실패 — 기존 값 유지
            }
        }
    }

    /**
     * 활성유형을 서버에 저장 — iOS `RoleGate.switchTo` 의 PATCH 와 같다. 성공(2xx)이면 true.
     *  ★ 2026-10-19 네이티브 선택이 로컬에만 저장되고 웹 콜백(나갈 때 실행)에 서버 저장을 맡겨,
     *    웹의 복귀 시 역할 조회가 먼저 끝나면 서버의 옛 값(일반)으로 되돌아갔다.
     */
    suspend fun saveOnServer(context: Context, type: String): Boolean = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val token = TokenManager.getAccessToken(context.applicationContext)
        if (token.isNullOrEmpty()) return@withContext false
        try {
            val body = JSONObject().put("type", type).toString()
                .toRequestBody("application/json".toMediaType())
            val req = Request.Builder()
                .url("${BuildConfig.API_BASE_URL}/api/auth/me/active-type")
                .addHeader("Authorization", "Bearer $token")
                .patch(body).build()
            syncClient.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }
    }

    /** 역할 추가 결과 — iOS `RoleGate.AddResult` 와 같다. */
    sealed class AddResult {
        /** 추가 후 역할 목록(GET /me/roles 와 같은 모양) JSON. 파싱 실패면 null. */
        data class Added(val rolesJson: String?) : AddResult()
        /** 409 — 휴대폰 본인인증 전(강사·무용수). 안내는 웹 IdentityRequiredHost 가 한다. */
        object IdentityRequired : AddResult()
        data class Failed(val message: String) : AddResult()
    }

    /**
     * 서버 역할 조회 — GET /api/me/roles 본문({held, roles, activeType}).
     *  ★ 2026-10-19 회원유형 화면이 웹이 넘긴 값만 믿어, 웹 상태가 낡으면 강사로 바꿔 둔 회원도 일반으로 보였다.
     */
    suspend fun fetchRolesJson(context: Context): String? = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val token = TokenManager.getAccessToken(context.applicationContext)
        if (token.isNullOrEmpty()) return@withContext null
        try {
            val req = Request.Builder()
                .url("${BuildConfig.API_BASE_URL}/api/me/roles")
                .addHeader("Authorization", "Bearer $token")
                .get().build()
            // ★ 2026-12-19 받은 보유 유형 · capabilities 는 여기서도 [applyRoles] 로 넣는다(세 길 모두 같은 저장소).
            syncClient.newCall(req).execute().use { res -> if (res.isSuccessful) res.body?.string()?.also { bind(context); applyRolesJson(it) } else null }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 역할 추가 — POST /api/me/roles. 종전엔 웹 콜백(__onRoleManageAdd)을 화면을 나갈 때 보내서,
     *  같은 화면에서 '추가 → 그 유형 선택'을 하면 서버엔 아직 없는 유형이라 전환이 늘 실패했다(2026-10-19).
     */
    suspend fun addRole(context: Context, role: String): AddResult = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val fail = "회원유형을 추가하지 못했어요. 잠시 후 다시 시도해 주세요."
        val token = TokenManager.getAccessToken(context.applicationContext)
        if (token.isNullOrEmpty()) return@withContext AddResult.Failed(fail)
        try {
            val body = JSONObject().put("role", role).toString()
                .toRequestBody("application/json".toMediaType())
            val req = Request.Builder()
                .url("${BuildConfig.API_BASE_URL}/api/me/roles")
                .addHeader("Authorization", "Bearer $token")
                .post(body).build()
            syncClient.newCall(req).execute().use { res ->
                val text = res.body?.string().orEmpty()
                if (res.isSuccessful) return@use AddResult.Added(text.ifBlank { null })
                val o = runCatching { JSONObject(text) }.getOrNull()
                if (o?.optString("code") == "IDENTITY_REQUIRED") return@use AddResult.IdentityRequired
                val msg = o?.optString("message")?.takeIf { it.isNotBlank() && !it.startsWith("[") }
                AddResult.Failed(msg ?: fail)
            }
        } catch (_: Exception) {
            AddResult.Failed(fail)
        }
    }

    fun current(context: Context): String {
        bind(context)
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "GENERAL") ?: "GENERAL"
    }

    /** 컨텍스트 없이 현재 활성유형 — 바인드 전이면 null(헤더 생략 → 서버가 기본 판정). */
    fun currentOrNull(): String? = appContext?.let { current(it) }

    fun isAcademy(context: Context): Boolean = current(context) == ACADEMY

    /** 무용수 유형 활성 여부 — 고객측(레슨 요청·예약) 차단 기준(2026-09-26 정책). */
    fun isDancer(context: Context): Boolean = current(context) == DANCER

    /** 지금 활성유형이 레슨 제공자인가 — [canProvideLessons] 와 같다(서버 capabilities, 없으면 명부). */
    fun isLessonProvider(context: Context): Boolean = canProvideLessons(context)

    /** 제공측으로 전환할 때 시도할 순서 — 강사 → 학원 → 그 밖 명부 유형. */
    fun providerSwitchOrder(): List<String> =
        (listOf(TEACHER, ACADEMY) + LessonProviders.types.sorted()).distinct().filter { LessonProviders.canProvide(it) }

    // ★ 2026-11-16 고객측(레슨 요청·예약·후기)은 지금 유형으로 막지 않는다(사용자 결정) — 위저드 첫 단계(수강생 / 학원)가 요청 종류를 정한다.

    // ★ 2026-12-19 예전 allowLessonProvider(무용수만 토스트로 막고 일반 · 공연팀은 통과)는 없앴다.
    //  레슨 운영 화면 입구는 ui/common/LessonProviderGate.allow(activity) — 막히면 유형 전환 팝업.

    /** 긴 유형 이름(전환 토스트) — 유형 정보 표([com.muyeon.domain.model.member.ActiveTypeInfos]). */
    fun label(type: String): String = com.muyeon.domain.model.member.ActiveTypeInfos.find(type)?.long ?: type
}

/**
 * 네이티브 REST 요청에 X-Active-Type 부착 — 서버 유형 판정(무용수 레슨 차단 SWITCH_REQUIRED 등)은
 *  이 헤더가 있어야만 동작한다. 웹 axios 인터셉터·iOS APIClient 와 동일 값.
 */
fun Request.Builder.withActiveType(): Request.Builder = apply {
    ActiveRole.currentOrNull()?.let { header("X-Active-Type", it) }
}
