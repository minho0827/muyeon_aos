package com.muyeon.app.ui.postingdetail

/** 공고 상세 코드 → 문구 — 웹 constants/jobOptions.js · castingOptions.js 와 같은 값(목록·등록 화면의 줄임말과 다르다). */
internal object PostingLabels {
    private val salary = mapOf(
        "W1_2" to "1만원~2만원 미만", "W2_3" to "2만원~3만원 미만", "W3_4" to "3만원~4만원 미만", "W4_5" to "4만원~5만원 미만",
        "W5_6" to "5만원~6만원 미만", "W6_8" to "6만원~8만원 미만", "W8_UP" to "8만원 이상", "NEGOTIABLE" to "추후 협의",
    )
    private val career = mapOf(
        "ANY" to "상관없음", "NEW" to "신입", "Y1_3" to "1년이상~3년미만", "Y3_5" to "3년이상~5년미만",
        "Y5_10" to "5년이상~10년미만", "Y10" to "10년이상",
    )
    private val employment = mapOf("FULLTIME" to "정규", "CONTRACT" to "계약직", "PARTTIME" to "파트타임", "FREELANCE" to "프리랜서")
    private val fee = mapOf(
        "F0_10" to "10만원 미만", "F10_30" to "10만원~30만원 미만", "F30_50" to "30만원~50만원 미만",
        "F50_100" to "50만원~100만원 미만", "F100" to "100만원 이상", "NEGOTIABLE" to "추후 협의", "UNPAID" to "무보수",
    )

    fun salary(code: String?): String? = salary[code]
    fun career(code: String?): String? = career[code]
    fun careers(codes: List<String>): String? = codes.mapNotNull { career[it] }.joinToString(", ").ifEmpty { null }
    fun employment(code: String?): String? = code?.let { employment[it] ?: it }

    /** 출연료 — 구간 이름 + 덧붙인 설명(같은 글자는 한 번만). */
    fun castingFee(range: String?, text: String?): String? {
        val label = fee[range]
        val t = text?.trim()?.ifEmpty { null }
        return listOfNotNull(label, t.takeIf { it != label }).joinToString(" · ").ifEmpty { null }
    }

    fun tbd(v: String?): String? = if (v == "-") "미정" else v

    /** 값이 있는 것만 ` · ` 로 잇는다. */
    fun join(vararg parts: String?): String = parts.filter { !it.isNullOrBlank() }.joinToString(" · ")
}
