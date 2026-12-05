package com.muyeon.app.ui.shopdm

import java.net.URI

/**
 * ★ 12-05 쇼핑몰 주문·결제·장바구니 화면인지 — 이 화면에서는 아래 글쓴이 줄(StyleDmBar)을 숨긴다.
 *  결제 버튼을 가리지 않게. 쇼핑몰마다 주소가 달라 경로 조각과 결제사 주소로 판단한다.
 *  (카페24 /order/orderform.html·/order/basket.html, 아임웹 /shop_payment·/shop_cart, 고도몰 /order/cart.php,
 *   스마트스토어·결제사 pay.naver.com·inicis·kcp·tosspayments 등)
 *  iOS StyleDmCheckoutURL.swift 와 같은 규칙.
 */
object StyleDmCheckoutUrl {
    private val payHosts = listOf("inicis", "kcp.co.kr", "tosspayments", "nicepay", "payco", "danal", "kakaopay", "kicc", "settlebank", "ksnet")
    private val exactSegments = setOf("cart", "carts", "basket", "payment", "payments", "pay", "shop_payment", "shop_cart")
    private val prefixSegments = listOf("order", "checkout")

    fun isCheckout(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
        val host = (uri.host ?: "").lowercase()
        // pay.naver.com·orders.pay.naver.com 처럼 'pay' 가 호스트의 한 칸일 때만(display. 같은 글자는 아님).
        if (host.split('.').contains("pay")) return true
        if (payHosts.any { host.contains(it) }) return true
        for (raw in (uri.path ?: "").lowercase().split('/')) {
            if (raw.isEmpty()) continue
            val seg = raw.substringBefore('.')
            if (seg in exactSegments) return true
            if (prefixSegments.any { seg.startsWith(it) }) return true
        }
        return false
    }
}
