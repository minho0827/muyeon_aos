package com.muyeon.app.ui.earnloop.beet

import com.muyeon.app.ui.common.ApiMessageError
import java.util.UUID

/**
 * ★ 2026-12-26 간식 주기 · 간식 사기에 붙이는 번호(서버는 같은 번호를 한 번만 한다). 누를 때마다 새 번호.
 *   답을 듣지 못했으면([failed]) 되었는지 알 수 없으므로 번호를 쥐고 있다가 같은 일을 다시 누르면 그 번호로 보낸다.
 */
internal class BeetOrders(private val make: () -> String = { UUID.randomUUID().toString() }) {
    /** [again] = 답을 못 들은 번호를 다시 보내는 것. */
    data class Ticket(val order: String, val again: Boolean)

    private val unheard = mutableMapOf<String, String>()

    fun of(what: String): Ticket = unheard[what]?.let { Ticket(it, true) } ?: Ticket(make(), false)
    /** 서버가 되었다 · 안 되었다를 말했다. */
    fun heard(what: String) { unheard.remove(what) }
    fun failed(what: String, order: String, e: Throwable) { if (refused(e)) heard(what) else unheard[what] = order }
    fun clear() = unheard.clear()

    /** 서버가 받아들이지 않은 것(4xx)은 다시 보내도 새 일이다. */
    private fun refused(e: Throwable) = e is ApiMessageError && e.status in 400..499 && e.status != TIMEOUT
    private companion object { const val TIMEOUT = 408 }
}
