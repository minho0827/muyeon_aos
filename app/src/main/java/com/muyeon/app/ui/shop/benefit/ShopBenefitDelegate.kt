package com.muyeon.app.ui.shop.benefit

import com.muyeon.app.ui.shop.ShopToast
import com.muyeon.domain.model.shop.ShopBenefit
import com.muyeon.domain.model.shop.ShopBenefitClaim
import com.muyeon.domain.model.shop.ShopBenefitEventKind
import com.muyeon.domain.repository.ShopBenefitRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-22 상품·브랜드 상세가 같이 쓰는 혜택 동작 — 복사 기록 · [공식몰 열기] 자동 복사 · CODE_POOL 받기.
 *   상태는 각 화면의 UiState 안([ShopBenefitClaimState])에 두고, 여기서는 [read]/[write] 로만 만진다(화면 상태 하나).
 *   클립보드는 화면이 쓴다(Context). 기록은 보내고 잊는다 — 실패해도 화면은 모른다.
 */
class ShopBenefitDelegate(
    private val scope: CoroutineScope,
    private val repo: ShopBenefitRepository,
    private val productId: Long?,
    private val from: String?,
    private val read: () -> ShopBenefitClaimState,
    private val write: ((ShopBenefitClaimState) -> ShopBenefitClaimState) -> Unit,
    private val toast: (ShopToast.Kind, String?) -> Unit,
) {
    /** 배너 [코드 복사]·[복사] 를 눌러 화면이 클립보드에 넣은 뒤. */
    fun copied(benefit: ShopBenefit, text: String) {
        record(benefit, ShopBenefitEventKind.COPY)
        toast(ShopToast.Kind.BENEFIT_COPIED, text)
    }

    /**
     * [공식몰 열기] — 자동 복사할 코드가 있으면 기록하고 그 코드를 돌려준다(화면이 클립보드에 넣고 브라우저 알림으로 띄운다).
     *   없으면 null — 예전처럼 쇼핑몰만 연다.
     */
    fun mallOpening(benefit: ShopBenefit?): String? {
        val code = ShopBenefitRules.autoCopyCode(benefit, read()) ?: return null
        benefit?.let { record(it, ShopBenefitEventKind.AUTO_COPY) }
        return code
    }

    /** CODE_POOL [코드 받기] — 로그인 전이면 false(화면이 로그인으로). 받는 중 연타는 무시한다. */
    fun claim(benefit: ShopBenefit, loggedIn: Boolean): Boolean {
        if (!loggedIn) return false
        if (read().claimBusy || read().claimedCode != null) return true
        write { it.copy(claimBusy = true) }
        scope.launch {
            when (val r = repo.claim(benefit.id)) {
                is ShopBenefitClaim.Code -> write { it.copy(claimedCode = r.code, claimBusy = false) }
                ShopBenefitClaim.SoldOut -> { write { it.copy(claimBusy = false) }; toast(ShopToast.Kind.BENEFIT_SOLD_OUT, null) }
                is ShopBenefitClaim.Failed -> { write { it.copy(claimBusy = false) }; toast(ShopToast.Kind.BENEFIT_CLAIM_FAILED, null) }
            }
        }
        return true
    }

    private fun record(benefit: ShopBenefit, kind: ShopBenefitEventKind) {
        scope.launch { repo.recordEvent(benefit.id, kind, productId, from) }
    }
}
