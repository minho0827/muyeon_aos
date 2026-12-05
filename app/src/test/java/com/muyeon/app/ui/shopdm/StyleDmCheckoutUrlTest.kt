package com.muyeon.app.ui.shopdm

import org.junit.Assert.assertEquals
import org.junit.Test

class StyleDmCheckoutUrlTest {
    private val cases = listOf(
        "https://haglingballet.com/order/orderform.html?basket_type=A0000" to true,
        "https://m.haglingballet.com/order/basket.html" to true,
        "https://haglingballet.com/order/order_result.html?order_id=1" to true,
        "https://shop.imweb.me/shop_payment/?order_code=1" to true,
        "https://x.godomall.com/order/cart.php" to true,
        "https://orders.pay.naver.com/order/abc" to true,
        "https://mobile.inicis.com/smart/payment/" to true,
        "https://haglingballet.com/product/detail.html?product_no=12" to false,
        "https://haglingballet.com/" to false,
        "https://display.shop.com/product/1" to false,
        "https://smartstore.naver.com/hagling/products/123" to false,
        "https://haglingballet.com/category/skirt/25/" to false,
        "https://haglingballet.com/board/free/list.html" to false,
    )

    @Test fun `주문·결제·장바구니 주소만 숨김 대상이다`() {
        for ((url, want) in cases) assertEquals(url, want, StyleDmCheckoutUrl.isCheckout(url))
    }

    @Test fun `빈 주소나 이상한 주소는 숨기지 않는다`() {
        assertEquals(false, StyleDmCheckoutUrl.isCheckout(null))
        assertEquals(false, StyleDmCheckoutUrl.isCheckout(""))
        assertEquals(false, StyleDmCheckoutUrl.isCheckout("not a url ::"))
    }
}
