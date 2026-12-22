package com.muyeon.app.ui.shop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavBackStackEntry
import com.muyeon.app.R
import com.muyeon.app.ui.components.MuyeonToastData

/** ★ 2026-12-06 쇼핑 화면이 밖으로 나가는 길 — AppNavGraphShop 이 채운다(화면은 내비게이션을 모른다). */
class ShopActions(
    val back: () -> Unit,
    val login: () -> Unit,
    val openProducts: (category: Long, sub: Long?, title: String?) -> Unit,
    /** 두 번째 값 = 어디서 눌렀는지(search·brand_list·category·brand·product, ★ 12-06 이용 기록용). */
    val openBrand: (Long, String?) -> Unit,
    val openProduct: (Long, String?) -> Unit,
    val openUrl: (String) -> Unit,
    /** ★ 2026-12-22 쇼핑몰을 열면서 브라우저에 알림 한 번(할인 코드 자동 복사 안내) — 없으면 [openUrl] 그대로. */
    val openUrlWithNotice: (url: String, notice: String) -> Unit = { u, _ -> openUrl(u) },
    /** ★ 12-11 브랜드 자사몰 — 둘째 값은 안내 토스트의 브랜드 이름. */
    val openMall: (url: String, brand: String) -> Unit,
    val openSavedBrands: () -> Unit,
    val openSavedProducts: () -> Unit,
    val openPath: (String) -> Unit,
    /** 상세 → 앞 화면에 관심 바뀜을 남긴다(SavedStateHandle). */
    val sendResult: (ShopScrapChange) -> Unit,
    val entry: NavBackStackEntry? = null,
    /** ★ 12-06 내 브랜드면 브랜드 상세 [상품 관리] → 관리 목록. */
    val openManage: (Long) -> Unit = {},
)

/** ★ 12-11 상품 카드 누름 → 바로 쇼핑몰(앱 안 브라우저). 나가기 주소를 모르면(옛 서버) 상품 상세. */
fun ShopActions.openProductCard(card: com.muyeon.domain.model.shop.ShopProductCard, from: String) {
    card.outboundUrl(from)?.let(openUrl) ?: openProduct(card.id, from)
}

object ShopBrowseKeys {
    /** 알림 [보러가기] — 카테고리|브랜드 화면이 이 값이 바뀌면 브랜드 탭 · 관심 브랜드 칩으로 간다. */
    const val OPEN_SAVED = "shop.openSaved"
}

/**
 * 화면 중복 열기 막기 — 이미 다른 화면으로 넘어가는 중(이 화면이 RESUMED 가 아님)이면 무시한다(StyleFeedScreen 과 같은 규칙).
 *   빠르게 두 번 눌러도 첫 번째에서 이 화면이 멈춰 두 번째는 버려진다.
 */
@Composable
fun rememberShopGuard(): (() -> Unit) -> Unit {
    val owner = LocalLifecycleOwner.current
    return remember(owner) { { go -> if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) go() } }
}

/** 상세에서 돌아온 관심 바뀜(앞 화면 SavedStateHandle)을 한 번 읽고 지운다 — 그 줄만 고친다. */
@Composable
fun ShopResultEffect(entry: NavBackStackEntry?, onChange: (ShopScrapChange) -> Unit) {
    val handle = entry?.savedStateHandle ?: return
    LaunchedEffect(handle) {
        handle.getStateFlow<String?>(ShopScrapChange.KEY, null).collect { raw ->
            ShopScrapChange.decode(raw)?.let { onChange(it); handle[ShopScrapChange.KEY] = null }
        }
    }
}

/** 화면 상태의 알림 → 공용 아래 알림 모양(문구 · [보러가기]). */
@Composable
fun shopToastData(toast: ShopToast?, onGoBrands: () -> Unit, onGoProducts: () -> Unit): MuyeonToastData? {
    toast ?: return null
    val go = stringResource(R.string.shop_toast_go)
    val msg = stringResource(
        when (toast.kind) {
            ShopToast.Kind.BRAND_SAVED -> R.string.shop_toast_brand_saved
            ShopToast.Kind.PRODUCT_SAVED -> R.string.shop_toast_product_saved
            ShopToast.Kind.UNSAVED -> R.string.shop_toast_unsaved
            ShopToast.Kind.FAILED -> R.string.shop_toast_failed
            // ★ 2026-12-22 혜택(할인 코드)
            ShopToast.Kind.BENEFIT_COPIED -> R.string.shop_benefit_toast_copied
            ShopToast.Kind.BENEFIT_SOLD_OUT -> R.string.shop_benefit_toast_sold_out
            ShopToast.Kind.BENEFIT_CLAIM_FAILED -> R.string.shop_benefit_toast_claim_failed
        },
        toast.arg.orEmpty(),
    )
    return when (toast.kind) {
        ShopToast.Kind.BRAND_SAVED -> MuyeonToastData(toast.seq, msg, go, onGoBrands, toast.imageUrl, toast.round)
        ShopToast.Kind.PRODUCT_SAVED -> MuyeonToastData(toast.seq, msg, go, onGoProducts, toast.imageUrl, toast.round)
        ShopToast.Kind.UNSAVED -> MuyeonToastData(toast.seq, msg, imageUrl = toast.imageUrl, imageRound = toast.round)
        ShopToast.Kind.FAILED, ShopToast.Kind.BENEFIT_COPIED, ShopToast.Kind.BENEFIT_SOLD_OUT, ShopToast.Kind.BENEFIT_CLAIM_FAILED -> MuyeonToastData(toast.seq, msg)
    }
}
