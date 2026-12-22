package com.muyeon.app.ui.browser.benefit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.ui.shopdm.StyleDmCheckoutUrl
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.shop.ShopBenefit
import com.muyeon.domain.model.shop.ShopBenefitEventKind
import com.muyeon.domain.repository.ShopBenefitRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** ★ 2026-12-22 떠 있는 복사 버튼 단계 — 처음(주황) → 누름(체크 · 어두운 바탕 2초) → 흐림(작고 옅게, 다시 누르면 처음부터). */
enum class BenefitFabPhase { READY, DONE, DIM }

/** 단계별 모양 — 흐림이면 작고(0.8) 옅게(0.35) · 배지 숨김. 누름이면 체크 + 어두운 바탕. */
data class BenefitFabLook(val alpha: Float, val scale: Float, val showBadge: Boolean, val done: Boolean)

data class BrowserBenefitUi(
    /** 지금 페이지 호스트(www. 뺌, 소문자). */
    val host: String? = null,
    /** 지금 쇼핑몰 혜택 — 모르면 null(버튼 없음). */
    val benefit: ShopBenefit? = null,
    val phase: BenefitFabPhase = BenefitFabPhase.READY,
    /** 복사 알림 — 누를 때마다 새 번호(같은 코드라도 시간을 처음부터). 0 이면 없음. */
    val toastSeq: Long = 0L,
    val toastCode: String? = null,
)

object BrowserBenefitRules {
    const val DONE_MS = 2_000L
    const val LOOKUP_DEBOUNCE_MS = 400L

    fun hostOf(url: String?): String? {
        val u = url?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val uri = runCatching { java.net.URI(u) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return null
        return uri.host?.lowercase()?.removePrefix("www.")?.takeIf { it.isNotBlank() }
    }

    /** 버튼에 쓸 코드 — 장바구니·주문·결제 화면이고, 이 쇼핑몰 혜택에 쓸 수 있는 코드가 있을 때만(잠김 · 코드 없음이면 null = 버튼 숨김). */
    fun fabCode(url: String?, benefit: ShopBenefit?): String? =
        if (StyleDmCheckoutUrl.isCheckout(url)) benefit?.usableCode() else null

    fun look(phase: BenefitFabPhase): BenefitFabLook = when (phase) {
        BenefitFabPhase.READY -> BenefitFabLook(alpha = 1f, scale = 1f, showBadge = true, done = false)
        BenefitFabPhase.DONE -> BenefitFabLook(alpha = 1f, scale = 1f, showBadge = true, done = true)
        BenefitFabPhase.DIM -> BenefitFabLook(alpha = 0.35f, scale = 0.8f, showBadge = false, done = false)
    }
}

/**
 * ★ 2026-12-22 앱 안 브라우저 혜택 — 페이지 호스트가 바뀌면 0.4초 뒤 GET /shop/mall-context(호스트마다 한 번, 이 브라우저 동안 기억).
 *   오류는 조용히 넘긴다(버튼만 안 뜬다). 누르면 코드 · 알림 · COPY 기록, 2초 뒤 흐림.
 */
class BrowserBenefitViewModel(private val repo: ShopBenefitRepository) : ViewModel() {
    private val _state = MutableStateFlow(BrowserBenefitUi())
    val state: StateFlow<BrowserBenefitUi> = _state.asStateFlow()
    private val cache = HashMap<String, ShopBenefit?>()
    private var lookup: Job? = null
    private var dimJob: Job? = null

    fun onUrl(url: String) {
        val host = BrowserBenefitRules.hostOf(url) ?: return
        if (host == _state.value.host) return
        dimJob?.cancel()
        lookup?.cancel()
        _state.update { it.copy(host = host, benefit = cache[host], phase = BenefitFabPhase.READY) }
        if (cache.containsKey(host)) return
        lookup = viewModelScope.launch {
            delay(BrowserBenefitRules.LOOKUP_DEBOUNCE_MS)
            val r = repo.mallContext(url)
            if (r is ApiResult.Success) {
                cache[host] = r.data.benefit
                _state.update { if (it.host == host) it.copy(benefit = r.data.benefit) else it }
            }
        }
    }

    /** 버튼 누름 — 복사할 코드(없으면 null). 화면이 클립보드에 넣는다. */
    fun tap(): String? {
        val b = _state.value.benefit ?: return null
        val code = b.usableCode() ?: return null
        _state.update { it.copy(phase = BenefitFabPhase.DONE, toastSeq = it.toastSeq + 1, toastCode = code) }
        viewModelScope.launch { repo.recordEvent(b.id, ShopBenefitEventKind.COPY, from = FROM) }
        dimJob?.cancel()
        dimJob = viewModelScope.launch {
            delay(BrowserBenefitRules.DONE_MS)
            _state.update { it.copy(phase = BenefitFabPhase.DIM) }
        }
        return code
    }

    companion object {
        const val FROM = "browser"
    }
}
