package com.muyeon.network.dto.performance

import com.squareup.moshi.JsonClass

/** ★ 2026-12-19 GET /performances/regions → { items: [{ sido, name, count, gus: [{ name, count }] }] }. */
@JsonClass(generateAdapter = true)
data class PerformanceRegionsDto(val items: List<PerformanceRegionDto>? = null)

@JsonClass(generateAdapter = true)
data class PerformanceRegionDto(val sido: String? = null, val name: String? = null, val count: Int? = null, val gus: List<PerformanceGuDto>? = null)

@JsonClass(generateAdapter = true)
data class PerformanceGuDto(val name: String? = null, val count: Int? = null)
