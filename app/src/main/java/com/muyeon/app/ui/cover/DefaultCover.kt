package com.muyeon.app.ui.cover

import org.json.JSONObject

/**
 * ★ 2026-12-17 대표 사진 기본 이미지(비트) — 서버 GET /default-covers 모양.
 *   꺼짐(enabled:false · 404)이면 화면은 아무것도 새로 그리지 않는다(= 지금 운영 그대로).
 */
data class CoverImage(val id: Int, val url: String, val sort: Int)

data class CoverGenre(val code: String, val name: String, val images: List<CoverImage>)

data class CoverCatalog(val version: Int, val genres: List<CoverGenre>) {
    /** 분야 이미지(sort 순) — 분야가 비었으면 공통, 공통도 비었으면 빈 목록(서버 규칙과 같다). */
    fun pool(code: String): List<CoverImage> =
        genres.firstOrNull { it.code == code }?.images?.takeIf { it.isNotEmpty() }?.sortedBy { it.sort }
            ?: genres.firstOrNull { it.code == DefaultCovers.COMMON }?.images?.sortedBy { it.sort }.orEmpty()

    fun image(id: Int?): CoverImage? = id?.let { i -> genres.firstNotNullOfOrNull { g -> g.images.firstOrNull { it.id == i } } }

    companion object {
        /** null = 꺼짐. */
        fun parse(text: String): CoverCatalog? {
            val o = JSONObject(text.ifBlank { "{}" })
            if (!o.optBoolean("enabled", false)) return null
            val gs = o.optJSONArray("genres") ?: return null
            val genres = (0 until gs.length()).mapNotNull { gs.optJSONObject(it) }.map { g ->
                val imgs = g.optJSONArray("images")
                CoverGenre(
                    g.optString("code"), g.optString("name"),
                    (0 until (imgs?.length() ?: 0)).mapNotNull { imgs!!.optJSONObject(it) }
                        .mapNotNull { i -> i.optString("url").takeIf { it.isNotBlank() }?.let { CoverImage(i.optInt("id"), it, i.optInt("sort")) } },
                )
            }
            return CoverCatalog(o.optInt("version"), genres)
        }
    }
}

/** 목록 · 쓰기 화면 4상태 — 불러오는 중 · 켜짐(내용) · 꺼짐(빈 화면 = 새 UI 없음) · 오류(새 UI 없음, 다시 열면 다시 받음). */
sealed interface CoverUiState {
    data object Loading : CoverUiState
    data class Ready(val catalog: CoverCatalog) : CoverUiState
    data object Off : CoverUiState
    data class Error(val message: String?) : CoverUiState
}

/** 저장 본문 값 — [id] null 이면 고른 것 지우기(JSON null). 본문에 안 넣을 때는 CoverSave 자체가 null. */
data class CoverSave(val id: Int?)

fun JSONObject.putCover(save: CoverSave?): JSONObject = apply { if (save != null) put("coverDefaultId", save.id ?: JSONObject.NULL) }

object DefaultCovers {
    const val COMMON = "common"

    /**
     * 앱 장르 값 → 이미지 분야 코드. 앱은 한글 장르(발레 · 한국무용 …)를 쓰고, 견적 · AI 는 영문 코드(practical = 실용무용)를 쓴다.
     *   이미지 분야에서 실용무용은 street. 모르는 값 · 빈 값 · 행사는 공통.
     */
    fun genreCode(genre: String?): String = when (genre?.trim()?.lowercase()) {
        "발레", "ballet" -> "ballet"
        "한국무용", "korean" -> "korean"
        "현대무용", "modern", "contemporary" -> "modern"
        "실용무용", "street", "practical", "kpop", "k-pop" -> "street"
        "뮤지컬", "musical" -> "musical"
        "바레", "barre" -> "barre"
        "발레핏", "balletfit", "ballet_fit" -> "balletfit"
        "필라테스", "pilates" -> "pilates"
        else -> COMMON
    }

    /** 응답의 coverDefault.url(사진 없고 스위치 켜짐일 때만 서버가 붙임). 없으면 null. */
    fun url(o: JSONObject?): String? = o?.optJSONObject("coverDefault")?.optString("url")?.takeIf { it.isNotBlank() && it != "null" }

    fun id(o: JSONObject?): Int? = o?.optJSONObject("coverDefault")?.let { if (it.has("id")) it.optInt("id") else null }
}
