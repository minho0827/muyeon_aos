package com.muyeon.network.dto.member

import com.muyeon.domain.model.member.ActiveType
import com.muyeon.domain.model.member.MyRoles
import com.muyeon.domain.model.member.RoleCapabilities
import com.squareup.moshi.JsonClass

/** `GET /me/roles` → `{ held, roles, activeType }` (roles 는 탭 셸에 필요 없어 받지 않는다). */
@JsonClass(generateAdapter = true)
data class MyRolesDto(
    val held: List<String>? = null,
    val activeType: String? = null,
    /** 유형별 동그라미 사진(없으면 null) — 탭바 MY 칸. */
    val images: Map<String, String?>? = null,
    /** ★ 2026-12-19 지금 유형으로 할 수 있는 일 — 옛 서버는 없다(null). */
    val capabilities: RoleCapabilitiesDto? = null,
) {
    fun toDomain() = MyRoles(
        held.orEmpty(), activeType?.takeIf { it.isNotBlank() } ?: ActiveType.GENERAL,
        images.orEmpty().mapNotNull { (k, v) -> v?.takeIf { it.isNotBlank() }?.let { k.uppercase() to it } }.toMap(),
        capabilities?.toDomain(),
    )
}

/** `capabilities` — 모두 지금 유형 기준. activeType 이 없으면 쓰지 않는다(어느 유형 값인지 모름). */
@JsonClass(generateAdapter = true)
data class RoleCapabilitiesDto(
    val activeType: String? = null,
    val lessonProvider: Boolean? = null,
    val quoteProvider: Boolean? = null,
    val teacherProfile: Boolean? = null,
    val dancerProfile: Boolean? = null,
    val qnaReward: Boolean? = null,
    val academyPending: Boolean? = null,
    val reviewWriter: Boolean? = null,
) {
    fun toDomain(): RoleCapabilities? {
        val t = activeType?.takeIf { it.isNotBlank() } ?: return null
        return RoleCapabilities(
            activeType = ActiveType.visible(t),
            lessonProvider = lessonProvider == true,
            quoteProvider = quoteProvider == true,
            teacherProfile = teacherProfile == true,
            dancerProfile = dancerProfile == true,
            qnaReward = qnaReward == true,
            academyPending = academyPending == true,
            reviewWriter = reviewWriter == true,
        )
    }
}

@JsonClass(generateAdapter = true)
data class ActiveTypeBody(val type: String)

/** `GET /home/role-hero` → `{ image }`. */
@JsonClass(generateAdapter = true)
data class RoleHeroDto(val image: String? = null)
