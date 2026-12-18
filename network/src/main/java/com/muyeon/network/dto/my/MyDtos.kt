package com.muyeon.network.dto.my

import com.muyeon.domain.model.my.PendingPostings
import com.muyeon.domain.model.my.PendingRole
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
/** @param lessonProviderTypes ★ 2026-11-16 레슨 제공 유형(서버가 안 주면 null → 기본 강사·학원). */
data class MeDto(val name: String? = null, val lessonProviderTypes: List<String>? = null)

@JsonClass(generateAdapter = true)
data class CountDto(val count: Int? = null)

@JsonClass(generateAdapter = true)
data class AllowedDto(val allowed: Boolean? = null)

@JsonClass(generateAdapter = true)
data class EligibleDto(val eligible: Boolean? = null)

@JsonClass(generateAdapter = true)
data class PendingRoleDto(val role: String? = null, val status: String? = null)

@JsonClass(generateAdapter = true)
data class PendingSummaryDto(val total: Int? = null, val roles: List<PendingRoleDto>? = null) {
    fun toDomain() = PendingPostings(total ?: 0, roles.orEmpty().mapNotNull { r -> r.role?.let { PendingRole(it, r.status) } })
}
