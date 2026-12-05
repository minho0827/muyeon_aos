package com.muyeon.app.ui.floating

import com.muyeon.app.util.optStringOrNull

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.muyeon.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * 플로팅 오버레이 상태 — iOS `WebViewModel` 의 currentRoute/floatingHidden/hideChatFloat 대응.
 *
 * 웹은 이 값을 `routeChanged` / `setFloatingHidden` 상태 통지로 알려준다.
 * AOS 는 웹뷰가 액티비티에 있고 오버레이는 그 위 ComposeView 라, 둘이 공유할 곳이 필요해
 * 전역 object 로 둔다(웹뷰는 앱에 하나뿐이다).
 */
object FloatingState {

    /**
     * 현재 웹 라우트. 기본값 "/" 는 인증 라우트로 취급한다 —
     *  웹이 routeChanged 로 알려주기 전까지는 어느 화면인지 알 수 없으므로 안 띄우는 쪽이 안전하다
     *  (기본값을 /home 으로 두면 앱 실행 직후 로그인 화면에 플로팅이 스친다. iOS 주석과 같은 이유).
     */
    var currentRoute by mutableStateOf("/")
        private set

    /** 웹 모달(하단시트/딤드) 표시 중 — 네이티브 플로팅 전체 숨김(X버튼 가림 방지). */
    var floatingHidden by mutableStateOf(false)
        private set

    /** 스크롤 다운 등으로 채팅 플로팅만 숨김. */
    var hideChatFloat by mutableStateOf(false)
        private set

    /** 채팅 안 읽음 수 — 홈 위 바 종이비행기 아이콘이 읽는다(오버레이가 채운다). */
    var chatUnread by mutableIntStateOf(0)
        private set
    fun updateChatUnread(n: Int) { chatUnread = n }

    /** 상태 재조회를 요청하는 신호(소켓 이벤트·로그인 변경). 값이 바뀌면 오버레이가 다시 읽는다. */
    var refreshTick by mutableIntStateOf(0)
        private set

    // ⚠️ 이름을 setFloatingHidden 으로 두면 `var floatingHidden` 의 JVM setter 와
    //   시그니처가 겹쳐 컴파일이 막힌다(Platform declaration clash).
    fun updateRoute(path: String) {
        val next = path.ifEmpty { "/" }
        if (currentRoute != next) hideChatFloat = false
        currentRoute = next
    }
    fun updateFloatingHidden(hidden: Boolean) { floatingHidden = hidden }

    /**
     * ★ 12-05 앱 탭 셸 위에 떠 있는 상세 화면 경로(탭 첫 화면이면 null) — AppNavHost 가 알린다.
     *  탭 셸이 상태가 바뀔 때마다 탭 경로를 다시 알리면서 상세 화면 경로를 덮던 것을 막는다
     *  (플로팅이 MY·홈·레슨 탭 첫 화면에서만 뜨게 되어, 상세 위에 버튼이 다시 생기면 안 된다).
     */
    var shellDetailRoute: String? = null

    /** 탭 셸의 현재 경로를 알린다 — 상세가 떠 있으면 상세 경로, 아니면 탭 경로. */
    fun syncShellRoute(tabWebPath: String?) {
        val route = shellDetailRoute ?: tabWebPath ?: return
        updateRoute(route)
    }
    fun updateHideChatFloat(hidden: Boolean) { hideChatFloat = hidden }
    fun requestRefresh() { refreshTick += 1 }

    /**
     * 인증 전(공개) 라우트 — 웹 PublicRoutes 와 1:1. 여기서는 어떤 플로팅도 띄우지 않는다.
     *  ⚠️ 토큰은 기기에 남아 있어 재설치 후 웹 세션만 초기화되면 '네이티브는 로그인 /
     *    웹은 로그인화면' 상태가 된다. 그때 로그인 화면 위에 책갈피가 뜨는 걸 막는다.
     */
    private val AUTH_ROUTES = setOf(
        "/", "/login", "/register", "/signupTerms", "/social-signup",
        "/oauth/kakao", "/naverAuth", "/accountRecovery", "/notFound", "/maintenance",
        "/verify-required", // ★ 2026-11-07 학원 인증 강제 차단 화면 — 플로팅(채팅·책갈피·AI 버튼) 없음
    )

    /** 플로팅 채팅버튼 노출 라우트(최상위 탭만) + 일반회원 탭. */
    private val CHAT_FLOAT_ROUTES = setOf(
        "/home", "/lessons", "/casting", "/jobs", "/subs", "/mypage",
        "/community", "/performance",
    )

    private val normalizedRoute: String
        get() {
            val path = currentRoute.substringBefore("?")
            if (path == "/") return "/"
            return if (path.endsWith("/") && path.length > 1) path.dropLast(1) else path
        }

    val isAuthRoute: Boolean get() = normalizedRoute in AUTH_ROUTES

    /** ★ 2026-11-08 채팅은 홈 위 바 알림 옆 종이비행기로 옮겼다(사용자 요청) — 떠 있는 채팅 버튼은 띄우지 않는다. */
    @Suppress("unused")
    val isChatFloatRoute: Boolean
        get() = false
}

/**
 * 인증 상태 요약 — GET /me/roles/verification-status.
 * @param resume ★ 2026-11-23 학원 인증 이어하기 — 학원 원장을 골랐는데 아직 제출하지 않은 경우에만 온다.
 *   심사중(PENDING)·이미 학원 보유·인증 강제 차단 중이면 서버가 null 로 보낸다. 옛 서버는 키 자체가 없다(null 로 본다).
 */
data class VerifyStatus(
    val role: String?,
    val status: String,
    val acknowledged: Boolean,
    val resume: VerifyResume? = null,
)

/** 이어하기 입력 단계 — 서버 step 값(NAME / BIZ_NUMBER / START_DATE / SUBMIT). */
enum class VerifyResumeStep(val server: String, val hint: String) {
    NAME("NAME", "다음: 학원명"),
    BIZ_NUMBER("BIZ_NUMBER", "다음: 사업자등록번호"),
    START_DATE("START_DATE", "다음: 개업일자"),
    SUBMIT("SUBMIT", "제출만 남았어요");

    companion object {
        fun from(v: String?): VerifyResumeStep = entries.firstOrNull { it.server == v } ?: NAME
    }
}

/** 이어하기 임시 저장값 — 서버 draft. 사업자등록번호는 이미 국세청 확인을 마친 10자리다. */
data class VerifyResumeDraft(
    val academyName: String?,
    val businessRegistrationNumber: String?,
    /** YYYYMMDD */
    val businessStartDate: String?,
    val documentUrls: List<String>,
)

/** 학원 인증 이어하기 정보 — verification-status 의 resume. */
data class VerifyResume(
    val role: String,
    val step: VerifyResumeStep,
    val draft: VerifyResumeDraft,
) {
    companion object {
        fun parse(o: JSONObject?): VerifyResume? {
            if (o == null) return null
            val d = o.optJSONObject("draft") ?: JSONObject()
            val docs = d.optJSONArray("documents")
            val urls = buildList {
                if (docs != null) for (i in 0 until docs.length()) {
                    docs.optJSONObject(i)?.optStringOrNull("url")?.let(::add)
                }
            }
            return VerifyResume(
                role = o.optStringOrNull("role") ?: "ACADEMY",
                step = VerifyResumeStep.from(o.optStringOrNull("step")),
                draft = VerifyResumeDraft(
                    academyName = d.optStringOrNull("academyName"),
                    businessRegistrationNumber = d.optStringOrNull("businessRegistrationNumber")?.filter(Char::isDigit)?.takeIf { it.length == 10 },
                    businessStartDate = d.optStringOrNull("businessStartDate")?.filter(Char::isDigit)?.take(8),
                    documentUrls = urls,
                ),
            )
        }
    }
}

class FloatingApi(private val tokenProvider: () -> String?) {
    private val token: String? get() = tokenProvider()


    private val client = com.muyeon.app.ui.common.AppHttp.client
    private val apiBase = BuildConfig.API_BASE_URL + "/api"

    val isLoggedIn: Boolean get() = !token.isNullOrEmpty()

    suspend fun verificationStatus(): VerifyStatus? = get("/me/roles/verification-status")?.let {
        VerifyStatus(
            it.optStringOrNull("role"),
            it.optString("status").ifEmpty { "NONE" },
            it.optBoolean("acknowledged", false),
            VerifyResume.parse(it.optJSONObject("resume")),
        )
    }

    suspend fun acknowledgeVerification(role: String): Boolean = withContext(Dispatchers.IO) {
        val token = token
        if (token.isNullOrEmpty()) return@withContext false
        runCatching {
            val body = JSONObject().put("role", role).toString()
                .toRequestBody("application/json".toMediaType())
            val req = Request.Builder()
                .url("$apiBase/me/roles/verification-status/acknowledge")
                .patch(body)
                .addHeader("Authorization", "Bearer $token")
                .build()
            client.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    suspend fun unreadCount(): Int = get("/chat/unread-count")?.optInt("count") ?: 0

    private suspend fun get(path: String): JSONObject? = withContext(Dispatchers.IO) {
        val token = token
        if (token.isNullOrEmpty()) return@withContext null
        runCatching {
            val req = Request.Builder().url(apiBase + path)
                .addHeader("Authorization", "Bearer $token").build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use null
                res.body?.string()?.takeIf { it.isNotBlank() }?.let { JSONObject(it) }
            }
        }.getOrNull()
    }
}
