package com.muyeon.app.ui.lesson

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.muyeon.app.BuildConfig
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.webview.ExternalScheme
import com.muyeon.app.webview.TokenWebViewInterface
import org.json.JSONObject
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 레슨 예약금 결제 창 — iOS `LessonPaymentWebView`(전체화면 커버)와 같은 흐름(2026-10-24).
 *  예약 화면 위에 웹 `/reservations/:id?pay=1` 을 연다 → 토스 결제창 → `/payment/result` 가 승인·확정.
 *  - 웹에 결제 창임을 알린다: `__muyeonPaymentAppScheme`(카드 앱 복귀 스킴), `__muyeonPaymentSheetClosable`
 *    → 웹이 결제 창 안에서는 탭바·뒤로가기를 숨기고, 결과 화면 '확인'으로 closePaymentSheet 를 보낸다(웹 util/paymentSheet.js).
 *  - 웹 → 앱 신호는 이 창 전용 AppBridge 로 받는다: closePaymentSheet(닫기), paymentCompleted(승인 성공 기억).
 *  - 닫힐 때 결과(paid)를 돌려준다 — 결제됐으면 예약 화면을 닫고 내 예약으로, 아니면 달력에 남아 다시 고른다.
 *  ★ 메인 웹뷰로 보내지 않는 이유: 예전엔 예약 화면을 닫고 메인에서 결제해, 취소하면 예약 화면이 사라져 있었다(iOS 와 달랐다).
 */
class LessonPaymentActivity : ComponentActivity() {

    private var paid = false
    private lateinit var webView: WebView

    companion object {
        private const val EXTRA_RESERVATION_ID = "reservationId"
        private const val EXTRA_PATH = "path"
        private const val EXTRA_TITLE = "title"
        const val EXTRA_PAID = "paid"

        /** iOS 와 같은 표시 — 카드 앱 인증 후 돌아올 스킴 + 웹에서 창을 닫을 수 있는 앱. */
        private const val PRELOAD_JS =
            "window.__muyeonPaymentAppScheme = 'muyeon://'; window.__muyeonPaymentSheetClosable = true;"

        fun intent(context: Context, reservationId: Int): Intent =
            Intent(context, LessonPaymentActivity::class.java).putExtra(EXTRA_RESERVATION_ID, reservationId)

        /** 다른 결제 웹 경로(예: 공간 대관 `/spacePay/{id}`)를 같은 결제 창으로 연다 — 신호·닫기 규칙은 같다. */
        fun pathIntent(context: Context, path: String, title: String): Intent =
            Intent(context, LessonPaymentActivity::class.java).putExtra(EXTRA_PATH, path).putExtra(EXTRA_TITLE, title)

        /** ★ 2026-12-14 채팅 예약금 결제 창 — 연 채팅방에 이 번호를 그대로 돌려준다. */
        const val EXTRA_DEPOSIT_ID = "depositId"
        private const val STATE_PAID = "state.paid"

        /**
         * ★ 2026-12-14 채팅 예약금 결제 — 웹 /lesson-deposits/:id/payment(웹 결과 kind=deposit&pid=id).
         *  결과는 '내 예약'으로 보내지 않는다. 창을 연 채팅방이 [DepositContract] 로 받아 그 방을 다시 읽는다.
         */
        fun depositIntent(context: Context, depositId: Int, title: String): Intent =
            pathIntent(context, "/lesson-deposits/$depositId/payment", title).putExtra(EXTRA_DEPOSIT_ID, depositId)
    }

    /** ★ 2026-12-14 예약금 결제 창이 돌려주는 값 — 결제 성공 신호(paymentCompleted)를 받았는지 + 연 예약금 번호. */
    data class DepositPaymentResult(val depositId: Int, val paid: Boolean)

    /** ★ 2026-12-14 채팅방 → 예약금 결제 창 계약. 입력 = (예약금 번호, 제목줄 문구). 결제·실패·닫음 모두 결과가 온다. */
    class DepositContract : ActivityResultContract<Pair<Int, String>, DepositPaymentResult>() {
        override fun createIntent(context: Context, input: Pair<Int, String>): Intent =
            depositIntent(context, input.first, input.second)
        override fun parseResult(resultCode: Int, intent: Intent?): DepositPaymentResult = DepositPaymentResult(
            depositId = intent?.getIntExtra(EXTRA_DEPOSIT_ID, 0) ?: 0,
            paid = intent?.getBooleanExtra(EXTRA_PAID, false) == true,
        )
    }

    /** 결제 웹 경로 + 제목줄 문구. */
    data class PaymentPage(val path: String, val title: String)

    /** 웹 경로로 여는 결제 창 계약(2026-11-03 공간 대관) — 결과는 결제됨 여부. */
    class PathContract : ActivityResultContract<PaymentPage, Boolean>() {
        override fun createIntent(context: Context, input: PaymentPage): Intent = pathIntent(context, input.path, input.title)
        override fun parseResult(resultCode: Int, intent: Intent?): Boolean =
            intent?.getBooleanExtra(EXTRA_PAID, false) == true
    }

    /** 예약 화면이 결과(결제됨 여부)를 받는 계약. */
    class Contract : ActivityResultContract<Int, Boolean>() {
        override fun createIntent(context: Context, input: Int): Intent = intent(context, input)
        override fun parseResult(resultCode: Int, intent: Intent?): Boolean =
            intent?.getBooleanExtra(EXTRA_PAID, false) == true
    }

    private fun finishWithResult() {
        val result = Intent().putExtra(EXTRA_PAID, paid)
        // ★ 12-14 예약금 결제 창이면 연 예약금 번호를 같이 돌려준다(채팅방이 받는다).
        intent.getIntExtra(EXTRA_DEPOSIT_ID, 0).takeIf { it > 0 }?.let { result.putExtra(EXTRA_DEPOSIT_ID, it) }
        setResult(Activity.RESULT_OK, result)
        finish()
    }

    /** ★ 12-14 결제 성공 신호는 창이 다시 만들어져도(다크 모드 전환·프로세스 종료) 잊지 않는다. */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_PAID, paid)
    }

    /** 웹 → 결제 창 신호. 다른 동작(화면 이동 등)은 이 창에서 받지 않는다. */
    private inner class PaymentBridge {
        @JavascriptInterface
        fun postMessage(raw: String?) {
            val action = runCatching { JSONObject(raw ?: "").optString("action") }.getOrNull() ?: return
            runOnUiThread {
                when (action) {
                    // 승인 성공은 버튼과 무관하게 기억한다 — 상단 '닫기'로 나가도 '결제됨'으로 처리해야 내 예약으로 보낸다.
                    "paymentCompleted" -> paid = true
                    // 웹 결과 화면의 '확인' — 상단 '닫기'와 똑같이 닫는다.
                    "closePaymentSheet" -> finishWithResult()
                }
            }
        }
    }

    /** 결제 창에 넣을 앱 로그인 스크립트(로그아웃 상태면 null). 문서 시작 스크립트가 없는 기기는 페이지 시작 때 넣는다. */
    private var loginJs: String? = null

    /** GET /auth/me 원문 — 실패하면 null(그래도 토큰은 넣는다). */
    private suspend fun fetchMeJson(): String? = withContext(Dispatchers.IO) {
        val token = com.muyeon.app.utils.TokenManager.getAccessToken(this@LessonPaymentActivity)?.takeIf { it.isNotBlank() }
            ?: return@withContext null
        runCatching {
            val req = okhttp3.Request.Builder().url(BuildConfig.API_BASE_URL + "/api/auth/me")
                .addHeader("Authorization", "Bearer $token").build()
            com.muyeon.app.ui.common.AppHttp.client.newCall(req).execute().use { res ->
                res.body?.string()?.takeIf { res.isSuccessful && it.trimStart().startsWith("{") }
            }
        }.getOrNull()
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        paid = savedInstanceState?.getBoolean(STATE_PAID, false) ?: false
        val reservationId = intent.getIntExtra(EXTRA_RESERVATION_ID, 0)
        val path = intent.getStringExtra(EXTRA_PATH)?.takeIf { it.startsWith("/") }
        val title = intent.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() } ?: "예약금 결제"
        val url = if (path != null) "${BuildConfig.API_BASE_URL}$path" else "${BuildConfig.API_BASE_URL}/reservations/$reservationId?pay=1"

        webView = WebView(this).apply {
            // ★ 12-15 높이를 꽉 채움으로 — 기본(내용 높이)이면 웹이 화면 높이(vh·dvh)를 0 으로 알아 결제사 창·시트가 잘렸다.
            layoutParams = android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            addJavascriptInterface(PaymentBridge(), "AppBridge")
            addJavascriptInterface(TokenWebViewInterface(this@LessonPaymentActivity, this), "AndroidToken")
            // 문서 시작 전에 표시를 심는다(웹이 첫 그림부터 결제 창으로 그리게). 미지원 기기는 페이지 시작 때 넣는다.
            val docStart = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
            if (docStart) {
                WebViewCompat.addDocumentStartJavaScript(this, PRELOAD_JS, setOf(BuildConfig.API_BASE_URL))
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    // http/https 는 이 창에서, 카드사·간편결제 앱(intent:// 등)은 밖으로(메인 웹뷰와 같은 규칙).
                    val scheme = request.url.scheme?.lowercase()
                    if (scheme == "http" || scheme == "https") return false
                    ExternalScheme.open(this@LessonPaymentActivity, view, request.url.toString())
                    return true
                }

                override fun onPageStarted(view: WebView?, u: String?, favicon: android.graphics.Bitmap?) {
                    super.onPageStarted(view, u, favicon)
                    if (!docStart) view?.evaluateJavascript(PRELOAD_JS, null)
                    if (!docStart) loginJs?.let { view?.evaluateJavascript(it, null) }
                }
            }
        }
        // ★ 2026-12-14 앱 로그인을 결제 창 웹 저장소에 넣은 뒤 연다 — 안 넣으면 웹이 '로그인' 화면을 띄웠다(학생 실기기).
        //  user 는 서버 /auth/me 원문(웹 AuthContext 가 쓰는 모양). 받기를 기다린 뒤 문서 시작 스크립트로 걸고 첫 문서를 연다.
        lifecycleScope.launch {
            val me = fetchMeJson()
            if (isFinishing || isDestroyed) return@launch
            loginJs = com.muyeon.app.webview.WebLogin.currentLoginScript(this@LessonPaymentActivity, me)
            val js = loginJs
            if (js != null && WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                runCatching { WebViewCompat.addDocumentStartJavaScript(webView, js, setOf(BuildConfig.API_BASE_URL)) }
            }
            webView.loadUrl(url)
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // 결제창 안에서 뒤로 갈 곳이 있으면 웹 뒤로, 없으면 닫기(iOS 는 스와이프로 닫히지 않고 '닫기'만 있다).
                // ★ 12-15 결제사 페이지(폼 전송으로 연 페이지)로 돌아가면 다시 열 수 없어 '웹페이지를 사용할 수 없음'이 떴다
                //  → 결제사 페이지는 건너뛰고 우리 화면(무용연 주소) 중 가장 가까운 곳으로, 없으면 닫는다.
                val history = webView.copyBackForwardList()
                var i = history.currentIndex - 1
                while (i >= 0 && history.getItemAtIndex(i)?.url?.startsWith(BuildConfig.API_BASE_URL) != true) i--
                if (i >= 0) webView.goBackOrForward(i - history.currentIndex) else finishWithResult()
            }
        })

        setContent {
            Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().navigationBarsPadding()) {
                // iOS 내비게이션 막대 — 왼쪽 '닫기', 가운데 '예약금 결제'.
                Box(Modifier.fillMaxWidth().height(44.dp)) {
                    Text(
                        "닫기", fontFamily = customFontFamily, fontSize = 17.sp, color = MuyeonColors.primary,
                        modifier = Modifier.align(Alignment.CenterStart).clickable { finishWithResult() }.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                    Text(
                        title, fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                        color = MuyeonColors.textHead, modifier = Modifier.align(Alignment.Center),
                    )
                }
                HorizontalDivider(thickness = 0.5.dp, color = Color(0xFFC6C6C8))
                AndroidView(factory = { webView }, modifier = Modifier.fillMaxSize())
            }
        }
    }

    override fun onDestroy() {
        if (::webView.isInitialized) {
            webView.removeJavascriptInterface("AppBridge")
            webView.destroy()
        }
        super.onDestroy()
    }
}
