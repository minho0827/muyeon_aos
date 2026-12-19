package com.muyeon.app.ui.resume

import org.json.JSONArray
import org.json.JSONObject

/**
 * ★ 2026-12-19 공연 이력 펼침 — 연결된 작품 정보(GET /performances/works) · 정보 수정 요청(POST · GET /me/profile-fix-requests).
 *   계약: muyeon-backend docs/plans/dev-1219-api.md 4절. 예매 · 가격 · 상연 상태는 받지도 그리지도 않는다.
 */
/** 함께 출연한 회원 — genres 는 12-19 추가(최대 2개, 옛 서버는 키 없음 → 빈 목록). */
data class WorkFellow(
    val userId: Int,
    val name: String,
    val image: String?,
    val role: String?,
    val memberType: String?,
    val genres: List<String> = emptyList(),
)

data class CareerWork(
    val id: Int,
    val title: String,
    val posterUrl: String?,
    val posterCredit: String?,
    val genre: String?,
    val company: String?,
    val venue: String?,
    val year: String?,
    val description: String?,
    val fellows: List<WorkFellow>,
    /** 12-19 한 줄 요약(40자 안팎) — 옛 서버는 키 없음 → null, 그때는 소개를 예전처럼 3줄. */
    val summary: String? = null,
) {
    /** 요약 아래 [더보기] — 요약과 소개가 둘 다 있고 서로 다를 때만. */
    val hasMore: Boolean get() = summary != null && description != null && description != summary

    companion object {
        private fun JSONObject.str(k: String): String? = if (isNull(k)) null else optString(k).trim().takeIf { it.isNotEmpty() }

        fun from(o: JSONObject) = CareerWork(
            id = o.optInt("id"),
            title = o.optString("title"),
            posterUrl = o.str("posterUrl"),
            posterCredit = o.str("posterCredit"),
            genre = o.str("genre")?.takeIf { it != "기타" },
            company = o.str("company"),
            venue = o.str("venue"),
            year = o.str("year"),
            description = o.str("description"),
            summary = o.str("summary"),
            fellows = (o.optJSONArray("fellows") ?: JSONArray()).let { a ->
                (0 until a.length()).mapNotNull { i ->
                    a.optJSONObject(i)?.let { f ->
                        val g = f.optJSONArray("genres") ?: JSONArray()
                        val genres = (0 until g.length()).mapNotNull { j -> g.optString(j).trim().takeIf { it.isNotEmpty() && it != "null" } }.distinct().take(2)
                        WorkFellow(f.optInt("userId"), f.optString("name"), f.str("image"), f.str("role"), f.str("memberType"), genres)
                    }
                }.filter { it.userId > 0 && it.name.isNotBlank() }
            },
        )

        fun list(raw: String): List<CareerWork> = runCatching {
            val a = JSONObject(raw).optJSONArray("items") ?: JSONArray()
            (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(::from) }.filter { it.id > 0 }
        }.getOrDefault(emptyList())
    }
}

/** 내가 보낸 정보 수정 요청 한 건 — 상태 RECEIVED · REVIEWING 이면 그 줄에 "반영 대기". */
data class FixRequest(val id: Int, val targetUserId: Int, val section: String, val lineYear: String, val lineTitle: String, val status: String) {
    val pending: Boolean get() = status == "RECEIVED" || status == "REVIEWING"

    companion object {
        fun list(raw: String): List<FixRequest> = runCatching {
            val a = JSONObject(raw).optJSONArray("items") ?: JSONArray()
            (0 until a.length()).mapNotNull { i ->
                a.optJSONObject(i)?.let { o ->
                    FixRequest(o.optInt("id"), o.optInt("targetUserId"), o.optString("section"), o.optString("lineYear"), o.optString("lineTitle"), o.optString("status"))
                }
            }
        }.getOrDefault(emptyList())
    }
}

/** 보낼 내용. */
data class FixRequestDraft(
    val targetUserId: Int,
    val section: String,
    val lineYear: String,
    val lineTitle: String,
    val lineText: String,
    val message: String,
    val workTitle: String = "",
    val workYear: String = "",
    val workVenue: String = "",
    val images: List<String> = emptyList(),
) {
    fun toJson(): JSONObject = JSONObject()
        .put("targetUserId", targetUserId).put("section", section)
        .put("lineYear", lineYear).put("lineTitle", lineTitle).put("lineText", lineText)
        .put("message", message.trim())
        .also { j ->
            workTitle.trim().takeIf { it.isNotEmpty() }?.let { j.put("workTitle", it) }
            workYear.trim().takeIf { it.isNotEmpty() }?.let { j.put("workYear", it) }
            workVenue.trim().takeIf { it.isNotEmpty() }?.let { j.put("workVenue", it) }
            if (images.isNotEmpty()) j.put("images", JSONArray(images.take(FixRequestRules.MAX_IMAGES)))
        }
}

/** 화면 규칙 — 화면 밖에서 시험. */
object FixRequestRules {
    const val MAX_IMAGES = 5
    const val MIN_MSG = 5
    const val MAX_MSG = 300

    /** [보내기] 켜짐 — 주인: 사진 1장 이상 또는 메모 5자 이상 · 남: 메모 5~300자. */
    fun canSend(owner: Boolean, message: String, images: Int, uploading: Boolean): Boolean {
        if (uploading) return false
        val n = message.trim().length
        if (n > MAX_MSG) return false
        return if (owner) images > 0 || n >= MIN_MSG else n >= MIN_MSG
    }

    /** 줄 열쇠 — 연도 + 제목(서버가 줄을 맞추는 기준과 같다). */
    fun key(year: String, title: String): String = "${year.trim()}|${title.trim()}"

    /** 줄 글 — "2024 호두까기인형 · 클라라 역". */
    fun lineText(p: PerfItem): String = listOf("${p.year} ${p.title}".trim(), p.role).filter { it.isNotBlank() }.joinToString(" · ")
}

/** 눌러 연 공연(형광펜 남길 줄) 기기 기록 — 쉼표로 이은 글, 최근 것이 뒤, 최대 500개. */
object CareerSeenIds {
    const val CAP = 500
    fun decode(raw: String?): List<Int> = raw.orEmpty().split(',').mapNotNull { it.trim().toIntOrNull() }.distinct()
    fun encode(ids: List<Int>): String = ids.joinToString(",")
    fun add(ids: List<Int>, id: Int, cap: Int = CAP): List<Int> = (ids.filter { it != id } + id).takeLast(cap)
}
