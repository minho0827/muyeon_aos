package com.muyeon.network.dto.invite

import com.muyeon.domain.model.invite.MyInvite
import com.squareup.moshi.JsonClass

/**
 * ★ 2026-12-09 GET /invites/me — 앱 팝업에 쓰는 칸만(나머지 code·link·friends·gift·attach 는 받지 않는다).
 *   모든 칸 `?`(서버가 빠뜨려도 앱이 죽지 않게).
 */
@JsonClass(generateAdapter = true)
data class MyInviteDto(
    val canInvite: Boolean? = null,
    val goal: Int? = null,
    val qualified: Int? = null,
) {
    fun toDomain(): MyInvite = MyInvite(
        canInvite = canInvite == true,
        goal = (goal ?: MyInvite.DEFAULT_GOAL).coerceAtLeast(1),
        qualified = (qualified ?: 0).coerceAtLeast(0),
    )
}
