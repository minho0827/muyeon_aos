package com.muyeon.app.navigation

/**
 * ★ 2026-12-05 스타일 주소 → 앱 화면. [NativeRoutes.resolve] 가 묶음 3 표 다음에 본다(iOS NativeRoutes+Style 과 같은 표).
 *   /style(탭 루트)은 MainTab.STYLE.webPath 로 탭이 된다(여기서 보지 않는다).
 *   /style/post/:id(?commentId=) 상세(★ 12-05 commentId 면 댓글 시트) · /style/post/:id/edit 고치기 · /style/write 글쓰기 · /style/me 내 스타일 · /style/insights(?id=) 통계
 *   · ★ 12-05 /style/u/:id 상대 스타일 페이지(공유 링크 — 앱 링크·푸시·딥링크 모두 이 표를 탄다).
 */
internal object NativeRoutesStyle {
    private val POST = Regex("^/style/post/(\\d+)$")
    private val POST_EDIT = Regex("^/style/post/(\\d+)/edit$")
    private val POST_INSIGHTS = Regex("^/style/post/(\\d+)/insights$")
    private val USER = Regex("^/style/u/(\\d+)$")

    /** [p] = 끝 / 를 뗀 경로, [query] = 쿼리. */
    private val SHOP_PRODUCTS = Regex("^/style/shop/category/(\\d+)/products$")
    private val SHOP_BRAND = Regex("^/style/shop/brand/(\\d+)$")
    private val SHOP_PRODUCT = Regex("^/style/shop/product/(\\d+)$")

    fun resolve(p: String, query: Map<String, String>): NativeRoutes.Target? {
        // ★ 12-06 쇼핑 카테고리 · 브랜드(웹 shopNav.js 와 같은 주소 — 브랜드 공유 링크도 여기).
        if (p == "/style/shop") return NativeRoutes.Target.Route(Screen.ShopBrowse.build(query["tab"]))
        SHOP_PRODUCTS.find(p)?.let { return NativeRoutes.Target.Route(Screen.ShopProducts.build(it.groupValues[1].toLong(), query["sub"]?.toLongOrNull())) }
        SHOP_BRAND.find(p)?.let { return NativeRoutes.Target.Route(Screen.ShopBrand.build(it.groupValues[1].toLong())) }
        SHOP_PRODUCT.find(p)?.let { return NativeRoutes.Target.Route(Screen.ShopProduct.build(it.groupValues[1].toLong())) }
        // ★ 12-05 ?commentId= — 알림으로 온 댓글(댓글 시트를 열고 그 댓글로). iOS NativeRoutes+Style 과 같다.
        POST.find(p)?.let { return NativeRoutes.Target.Route(Screen.StylePost.build(it.groupValues[1].toLong(), query["commentId"]?.toLongOrNull()?.takeIf { id -> id > 0 })) }
        POST_EDIT.find(p)?.let { return NativeRoutes.Target.Route(Screen.StyleWrite.build(it.groupValues[1].toLong()), auth = true) }
        USER.find(p)?.let { return NativeRoutes.Target.Route(Screen.StyleUser.build(it.groupValues[1].toLong())) }
        POST_INSIGHTS.find(p)?.let { return NativeRoutes.Target.Route(Screen.StyleInsights.build(it.groupValues[1].toLong()), auth = true) }
        return when (p) {
            // ★ 12-09 ?sheet=1(이벤트 상세 [스타일 올리기]) — 스타일 탭 [+] 과 같은 올리기 바닥 시트. 예전 앱은 이 쿼리를 몰라 글쓰기 화면을 바로 연다.
            WebPaths.STYLE_WRITE -> if (query["sheet"] == "1") NativeRoutes.Target.Tab(com.muyeon.app.ui.main.MainTab.STYLE) else NativeRoutes.Target.Route(Screen.StyleWrite.build(query["id"]?.toLongOrNull()), auth = true)
            WebPaths.STYLE_ME -> NativeRoutes.Target.Route(Screen.MyStyle.route, auth = true)
            "/style/insights" -> NativeRoutes.Target.Route(Screen.StyleInsights.build(query["id"]?.toLongOrNull()), auth = true)
            else -> null
        }
    }
}
