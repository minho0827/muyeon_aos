package com.muyeon.app.ui.browser

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.muyeon.app.R
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.components.MuyeonToastTimings
import com.muyeon.app.ui.shopdm.reservesSpace
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography

/**
 * ★ 2026-12-05 앱 안 브라우저(바깥 쇼핑몰 주소) — 인스타처럼 내비게이션으로 밀려 들어오는 화면. Custom Tabs 를 쓰지 않는다(사용자 결정).
 *   ⚠️ 무용연 웹 본문 창(webview/WebViewActivity — 브리지·토큰)과 다른 **깨끗한 WebView**: 브리지·토큰 주입·무용연 쿠키 없음.
 *   위 바: [✕] 제목·도메인 [⋮ 새로고침·주소 복사·공유·기본 브라우저로 열기] · 진행 막대 · 아래 웹 뒤로·앞으로.
 *   시스템 뒤로: 웹 기록이 있으면 웹 뒤로, 없으면 화면 닫기. http(s) 아닌 주소(intent:·앱 스킴)는 밖으로 넘기고, 받을 앱이 없으면 무시.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppBrowserScreen(
    url: String,
    onClose: () -> Unit,
    /** ★ 12-05 스타일 글·태그 상품에서 연 때만 — 아래 글쓴이 줄(StyleDmBar)과 메시지 보내기. 없으면 예전 그대로. */
    postId: Long? = null,
    tagId: Long? = null,
    /** 비로그인이 [메시지 보내기]를 눌렀을 때. */
    onLogin: () -> Unit = {},
    /** ★ 12-11 브랜드 자사몰에서 연 때의 브랜드 이름 — "○○ 공식몰로 이동합니다" 안내. */
    brand: String? = null,
    /** ★ 2026-12-22 열자마자 한 번 띄울 알림(상품 상세 [공식몰 열기]의 할인 코드 자동 복사 안내). 쇼핑몰 안내보다 먼저. */
    notice: String? = null,
) {
    val context = LocalContext.current
    val styleDm = com.muyeon.app.ui.shopdm.rememberStyleDmModel(postId, tagId)
    var title by remember { mutableStateOf("") }
    var current by remember { mutableStateOf(url) }
    var progress by remember { mutableFloatStateOf(0f) }
    var loading by remember { mutableStateOf(true) }
    var canBack by remember { mutableStateOf(false) }
    var canForward by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val mall = remember(url) { com.muyeon.domain.model.style.StyleOutlink.mallLabel(url) }
    val copied = stringResource(R.string.browser_copied)

    val web = remember {
        WebView(context).apply {
            // ★ 12-15 높이를 꽉 채움으로 — 기본(내용 높이)이면 웹이 화면 높이(vh·dvh)를 0 으로 알아 결제사 창·시트가 잘렸다.
            layoutParams = android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.setSupportMultipleWindows(false)
            fun sync(v: WebView) { canBack = v.canGoBack(); canForward = v.canGoForward() }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val u = request.url
                    val scheme = u.scheme?.lowercase()
                    if (scheme == "http" || scheme == "https") return false
                    openOutside(context, u.toString())
                    return true
                }
                override fun onPageStarted(view: WebView, u: String?, favicon: Bitmap?) {
                    loading = true
                    u?.let { current = it }
                    sync(view)
                }
                override fun onPageFinished(view: WebView, u: String?) {
                    loading = false
                    u?.let { current = it }
                    view.title?.takeIf { it.isNotBlank() }?.let { title = it }
                    sync(view)
                }
                override fun doUpdateVisitedHistory(view: WebView, u: String?, isReload: Boolean) {
                    u?.let { current = it }
                    sync(view)
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, newProgress: Int) { progress = newProgress / 100f }
                override fun onReceivedTitle(view: WebView, t: String?) { t?.takeIf { it.isNotBlank() }?.let { title = it } }
            }
            loadUrl(url)
        }
    }
    DisposableEffect(web) {
        onDispose {
            web.stopLoading()
            web.destroy()
        }
    }
    BackHandler { if (web.canGoBack()) web.goBack() else onClose() }

    Column(Modifier.fillMaxSize().background(AppColors.Surface)) {
        Row(
            Modifier.fillMaxWidth().background(AppColors.Surface).statusBarsPadding().height(56.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarIcon(Icons.Filled.Close, stringResource(R.string.browser_close), onClick = onClose)
            Column(Modifier.weight(1f).padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title.ifBlank { hostOf(current) }, style = AppTypography.Body14SemiBold, color = AppColors.TextHead, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(hostOf(current), style = AppTypography.Caption12, color = AppColors.TextHint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box {
                BarIcon(Icons.Filled.MoreVert, stringResource(R.string.browser_more)) { menu = true }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.browser_reload)) }, onClick = { menu = false; web.reload() })
                    DropdownMenuItem(text = { Text(stringResource(R.string.browser_copy)) }, onClick = {
                        menu = false
                        (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.setPrimaryClip(ClipData.newPlainText("url", current))
                        Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
                    })
                    DropdownMenuItem(text = { Text(stringResource(R.string.browser_share)) }, onClick = {
                        menu = false
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, current)
                        runCatching { context.startActivity(Intent.createChooser(send, null)) }
                    })
                    DropdownMenuItem(text = { Text(stringResource(R.string.browser_open_external)) }, onClick = {
                        menu = false
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(current)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    })
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(2.dp)) {
            if (loading) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(2.dp), color = AppColors.Primary, trackColor = AppColors.Divider)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            // 줄(또는 같은 크기 뼈대)이 보이는 동안은 웹 내용 아래에 그만큼 자리를 비운다 — 줄이 내용을 가리지 않게.
            val dmBar = styleDm?.state?.collectAsState()?.value?.bar
            // ★ 12-05 주문·결제·장바구니 화면에서는 줄을 숨긴다(결제 버튼을 가리지 않게). 다른 화면으로 가면 다시 보인다.
            val onCheckout = com.muyeon.app.ui.shopdm.StyleDmCheckoutUrl.isCheckout(current)
            val reserve = dmBar?.reservesSpace() == true && !onCheckout
            AndroidView(
                factory = { web },
                modifier = Modifier.fillMaxSize().padding(bottom = if (reserve) com.muyeon.app.ui.shopdm.StyleDmTimings.BAR_SLOT_DP.dp else 0.dp),
            )
            if (styleDm != null) {
                com.muyeon.app.ui.shopdm.StyleDmLayer(
                    model = styleDm,
                    currentUrl = current,
                    hideBar = onCheckout,
                    onLogin = onLogin,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
            // ★ 2026-12-22 장바구니·주문·결제 화면에서만 할인 코드 복사 버튼(혜택 없으면 아무것도 없다). DM 줄은 이 화면에서 숨어 있다.
            com.muyeon.app.ui.browser.benefit.BrowserBenefitLayer(currentUrl = current)
            MallNoticeToast(
                mall = brand?.let { stringResource(R.string.browser_mall_official, it) } ?: mall,
                notice = notice,
                modifier = Modifier.align(Alignment.BottomCenter),
                bottomPadding = if (reserve) (com.muyeon.app.ui.shopdm.StyleDmTimings.BAR_SLOT_DP + 8).dp else 16.dp,
            )
        }
        HorizontalDivider(color = AppColors.Divider)
        Row(
            Modifier.fillMaxWidth().background(AppColors.Surface).navigationBarsPadding().height(48.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarIcon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.browser_back), enabled = canBack) { web.goBack() }
            Spacer(Modifier.width(16.dp))
            BarIcon(Icons.AutoMirrored.Filled.ArrowForward, stringResource(R.string.browser_forward), enabled = canForward) { web.goForward() }
        }
    }
}

/**
 * ★ 12-11 쇼핑몰로 나갈 때 한 번 — "○○ 공식몰로 이동합니다. 구매·배송은 …". [mall] 을 모르면 띄우지 않는다. 화면이 돌아가도 다시 띄우지 않는다.
 *   ★ 2026-12-22 [notice](할인 코드 복사 안내)가 있으면 그것 먼저, 사라진 뒤 쇼핑몰 안내.
 */
@Composable
private fun MallNoticeToast(mall: String?, notice: String?, modifier: Modifier, bottomPadding: Dp) {
    val messages = listOfNotNull(notice?.takeIf { it.isNotBlank() }, mall?.let { stringResource(R.string.browser_mall_notice, it) })
    if (messages.isEmpty()) return
    var told by rememberSaveable { mutableStateOf(false) }
    var toast by remember { mutableStateOf<MuyeonToastData?>(null) }
    LaunchedEffect(Unit) {
        if (told) return@LaunchedEffect
        told = true
        messages.forEachIndexed { i, m ->
            if (i > 0) kotlinx.coroutines.delay((MuyeonToastTimings.IN_MS + MuyeonToastTimings.STAY_MS + MuyeonToastTimings.OUT_MS).toLong())
            toast = MuyeonToastData(i + 1L, m)
        }
    }
    MuyeonToastHost(toast, modifier, bottomPadding)
}

@Composable
private fun BarIcon(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = if (enabled) AppColors.TextHead else AppColors.TextDisabled, modifier = Modifier.size(24.dp))
    }
}

private fun hostOf(u: String): String = runCatching { Uri.parse(u).host?.removePrefix("www.") }.getOrNull().orEmpty()

/** http(s) 아닌 주소 — intent: 는 그 앱으로, 그 밖 스킴은 ACTION_VIEW. 받을 앱이 없으면 아무것도 하지 않는다. */
private fun openOutside(context: Context, raw: String) {
    runCatching {
        val i = if (raw.startsWith("intent:", ignoreCase = true)) Intent.parseUri(raw, Intent.URI_INTENT_SCHEME).apply {
            addCategory(Intent.CATEGORY_BROWSABLE); component = null; selector = null
        } else Intent(Intent.ACTION_VIEW, Uri.parse(raw))
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(i)
    }
}
