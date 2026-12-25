package com.muyeon.app.ui.quote

/**
 * 견적 문진(채팅형 위저드) 데이터 모델 — iOS `QuoteQuestion.swift` 1:1 이식.
 *  옵션 id·질문 id·순서를 iOS/웹과 동일하게 유지해야 서버 answers 매핑이 맞는다(절대 변경 금지).
 */

enum class QuoteAnswerType { SINGLE, MULTI, REGION, DATE, TEXT }

data class QuoteOption(
    val id: String,
    val label: String,
    /** ★ 2026-11-10 강사 화면 요약 라벨(서버 설문 options[].short). 위저드는 label 을 쓴다. */
    val short: String? = null,
    /** ★ 2026-11-10 '무관' 같은 단독 선택지 — 고르면 다른 선택을 푼다(multi 에서만 의미). */
    val exclusive: Boolean = false,
    /** ★ 2026-11-10 선택지 아래 작은 설명(0단계 신청자 유형). */
    val description: String? = null,
)

/** ★ 2026-11-10 앞 질문 답(optionIds)에 [anyOf] 중 하나가 있을 때만 묻는다(서버 visibleWhen). */
data class QuoteVisibleWhen(val questionId: String, val anyOf: List<String>)

data class QuoteQuestion(
    val id: String,
    val type: QuoteAnswerType,
    val title: String,
    val options: List<QuoteOption> = emptyList(),
    val required: Boolean = true,
    // ★ 2026-11-10 서버 동적 설문 칸 — 하드코딩 질문(폴백)에선 비어 있다.
    val subtitle: String? = null,
    val placeholder: String? = null,
    val short: String? = null,
    val visibleWhen: QuoteVisibleWhen? = null,
) {
    /** 지금 답으로 이 질문을 물어야 하는지 — visibleWhen 이 없으면 항상. */
    fun isVisible(answers: Map<String, QuoteAnswer>): Boolean {
        val cond = visibleWhen ?: return true
        val picked = answers[cond.questionId]?.selectedOptionIds ?: return false
        return picked.any { it in cond.anyOf }
    }
}

data class QuoteAnswer(
    val questionId: String,
    val selectedOptionIds: List<String> = emptyList(),
    val text: String? = null,
    val region: String? = null,
    val regionCode: String? = null,
    val dateText: String? = null, // yyyy.MM.dd(E) 표시용 — 서버는 date 문자열
    /** ★ 2026-11-10 서버로 보낼 날짜(yyyy-MM-dd). 없으면 dateText 를 보낸다(예전 동작). */
    val dateValue: String? = null,
    /** ★ 2026-12-25 문의 질문의 칩 상태 — 있으면 칩 화면. 서버로 보내지 않고 임시 저장에만 남긴다. */
    val inquiry: com.muyeon.app.ui.bit.InquiryChoice? = null,
) {
    val isEmpty: Boolean
        get() = selectedOptionIds.isEmpty() && text.isNullOrEmpty() &&
                region.isNullOrEmpty() && dateText.isNullOrEmpty()

    /** 채팅 로그에 보여줄 답변 텍스트 — iOS displayText(in:) 동일. */
    fun displayText(question: QuoteQuestion): String = when (question.type) {
        QuoteAnswerType.SINGLE, QuoteAnswerType.MULTI ->
            question.options.filter { selectedOptionIds.contains(it.id) }.joinToString(", ") { it.label }
        QuoteAnswerType.REGION -> region ?: ""
        QuoteAnswerType.TEXT -> text ?: ""
        QuoteAnswerType.DATE -> dateText ?: ""
    }
}

data class QuoteCategory(
    val id: String,
    val name: String,
    val title: String,
    val classOptions: List<QuoteOption>,
) {
    companion object {
        val all: List<QuoteCategory> = listOf(
            QuoteCategory("ballet", "발레", "발레 레슨", listOf(
                QuoteOption("adult", "성인 발레"), QuoteOption("teen", "초중고 발레"),
                QuoteOption("kid", "유아 발레"), QuoteOption("major", "전공반"), QuoteOption("etc", "기타"))),
            QuoteCategory("barre", "바레", "바레 레슨", listOf(
                QuoteOption("adult", "성인 바레"), QuoteOption("diet", "다이어트 바레"),
                QuoteOption("posture", "체형교정·재활"), QuoteOption("group", "그룹 바레"), QuoteOption("etc", "기타"))),
            QuoteCategory("korean", "한국무용", "한국무용 레슨", listOf(
                QuoteOption("adult", "성인 한국무용"), QuoteOption("teen", "초중고"),
                QuoteOption("kid", "유아"), QuoteOption("major", "전공반(입시)"), QuoteOption("etc", "기타"))),
            QuoteCategory("modern", "현대무용", "현대무용 레슨", listOf(
                QuoteOption("adult", "성인 현대무용"), QuoteOption("teen", "초중고"),
                QuoteOption("major", "전공반(입시)"), QuoteOption("contemp", "컨템포러리"), QuoteOption("etc", "기타"))),
            QuoteCategory("practical", "실용무용", "실용무용 레슨", listOf(
                QuoteOption("kpop", "방송댄스(K-pop)"), QuoteOption("hiphop", "힙합"),
                QuoteOption("cover", "커버댄스"), QuoteOption("exam", "입시 실용무용"), QuoteOption("etc", "기타"))),
            QuoteCategory("balletfit", "발레핏", "발레핏 레슨", listOf(
                QuoteOption("adult", "성인 발레핏"), QuoteOption("diet", "다이어트"),
                QuoteOption("posture", "체형교정"), QuoteOption("group", "그룹"), QuoteOption("etc", "기타"))),
            QuoteCategory("pilates", "필라테스", "필라테스 레슨", listOf(
                QuoteOption("reformer", "기구 필라테스"), QuoteOption("mat", "매트 필라테스"),
                QuoteOption("recommend", "강사님 추천 프로그램"))),
            QuoteCategory("musical", "뮤지컬", "뮤지컬 레슨", listOf(
                QuoteOption("exam", "뮤지컬 입시(연기·노래·춤)"), QuoteOption("audition", "오디션 준비"),
                QuoteOption("hobby", "취미 뮤지컬"), QuoteOption("workshop", "무대 워크숍"), QuoteOption("etc", "기타"))),
        )

        fun find(idOrName: String?): QuoteCategory? =
            all.firstOrNull { it.id == idOrName || it.name == idOrName }
    }
}

object QuoteQuestions {
    /** 카테고리 무관 공통 문진 — iOS `QuoteQuestion.common` 과 동일 순서/옵션. */
    private val common: List<QuoteQuestion> = listOf(
        QuoteQuestion("age", QuoteAnswerType.SINGLE, "레슨생의 연령대는 어떻게 되나요?", listOf(
            QuoteOption("preschool", "미취학 아동"), QuoteOption("elem", "초등학생"), QuoteOption("middle", "중학생"),
            QuoteOption("high", "고등학생"), QuoteOption("20s", "20대"), QuoteOption("30s", "30대"),
            QuoteOption("40s+", "40대 이상"))),
        QuoteQuestion("format", QuoteAnswerType.MULTI, "어떤 레슨 형태를 원하시나요?", listOf(
            QuoteOption("private", "개인 레슨"), QuoteOption("group", "그룹 레슨"), QuoteOption("academy", "학원에 다니며 배우기"),
            QuoteOption("any", "무관", exclusive = true), QuoteOption("etc", "기타"))),
        QuoteQuestion("days", QuoteAnswerType.MULTI, "선호하는 레슨 요일을 선택해 주세요.", listOf(
            QuoteOption("mon", "월요일"), QuoteOption("tue", "화요일"), QuoteOption("wed", "수요일"),
            QuoteOption("thu", "목요일"), QuoteOption("fri", "금요일"), QuoteOption("sat", "토요일"),
            QuoteOption("sun", "일요일"))),
        QuoteQuestion("time", QuoteAnswerType.MULTI, "희망하는 레슨 시간대는 언제인가요?", listOf(
            QuoteOption("dawn", "이른 오전 (9시 이전)"), QuoteOption("morning", "오전 (9~12시)"),
            QuoteOption("noon", "오후 (12~3시)"), QuoteOption("afternoon", "늦은 오후 (3~6시)"),
            QuoteOption("evening", "저녁 (6~9시)"), QuoteOption("night", "늦은 저녁 (9시 이후)"))),
        QuoteQuestion("gender", QuoteAnswerType.SINGLE, "레슨생의 성별은 무엇인가요?", listOf(
            QuoteOption("male", "남자"), QuoteOption("female", "여자"))),
        QuoteQuestion("teacherGender", QuoteAnswerType.SINGLE, "선호하는 강사의 성별이 있나요?", listOf(
            QuoteOption("any", "무관"), QuoteOption("male", "남"), QuoteOption("female", "여")), required = false),
        QuoteQuestion("when", QuoteAnswerType.SINGLE, "레슨받고 싶은 날이 언제인가요?", listOf(
            QuoteOption("negotiable", "협의 가능해요."), QuoteOption("asap", "최대한 빨리 시작하고 싶어요."),
            QuoteOption("week", "일주일 안에 시작하고 싶어요."), QuoteOption("date", "원하는 날짜가 있어요."),
            QuoteOption("etc", "기타"))),
        QuoteQuestion("region", QuoteAnswerType.REGION, "레슨받고 싶은 지역이 어디인가요?"),
        QuoteQuestion("method", QuoteAnswerType.SINGLE, "어떻게 진행하기 원하시나요?", listOf(
            QuoteOption("visitMe", "제가 있는 곳으로 와주세요. (집·개인 연습실)"), QuoteOption("visitThem", "강사가 있는 곳으로 갈게요."),
            QuoteOption("any", "어떤 방식이든 상관없어요."))),
        QuoteQuestion("inquiry", QuoteAnswerType.SINGLE, "수업 관련 문의사항을 알려주세요!", listOf(
            QuoteOption("later", "강사와 상담 시 논의할게요"), QuoteOption("now", "지금 작성할게요"))),
        QuoteQuestion("detail", QuoteAnswerType.TEXT, "추가 요청사항이 있으면 알려주세요.", required = false),
    )

    /**
     * 카테고리별 첫 질문("어떤 수업") + 공통 문진.
     *  ★ 2026-11-07 지정(1:1) 요청은 강사가 이미 정해져 있어 '선호 강사 성별'을 묻지 않는다(웹과 같음).
     */
    fun forCategory(category: QuoteCategory, isDirect: Boolean = false): List<QuoteQuestion> =
        listOf(
            QuoteQuestion("class", QuoteAnswerType.MULTI, "어떤 수업을 원하시나요?", category.classOptions)
        ) + common.filter { !(isDirect && it.id == "teacherGender") }

    /** 문진 짧은 라벨(웹 QUESTION_TITLES 와 동일 — 목록 표시용). */
    private val shortLabels: Map<String, String> = mapOf(
        "class" to "수업", "age" to "연령대", "format" to "레슨 형태", "days" to "선호 요일",
        "time" to "시간대", "gender" to "성별", "teacherGender" to "선호 강사 성별",
        "when" to "레슨 시기", "region" to "지역", "method" to "진행 방식",
        "inquiry" to "문의", "detail" to "추가 요청",
    )

    /**
     * ★ 2026-11-10 강사 화면 답 목록 — 서버가 만든 describedAnswers(신청 당시 설문 문구·순서)가 있으면 그대로,
     *  없거나 비면 기존 로컬 describe. [exclude] 의 질문 id 는 뺀다(예: 위 요약에 이미 보이는 region, 제목에 안 쓰는 academyName).
     */
    fun describe(quote: QuoteFull?, exclude: Set<String> = emptySet()): List<Pair<String, String>> {
        val described = quote?.describedAnswers.orEmpty()
        if (described.isNotEmpty()) {
            return described.filter { it.questionId !in exclude && it.value.isNotEmpty() }.map { it.label to it.value }
        }
        val answers = (quote?.answers ?: emptyList()).filter { it.questionId !in exclude }
        return describe(quote?.categoryId, answers)
    }

    /**
     * 견적 답변을 (짧은 라벨, 값) 목록으로 복원 — iOS `QuoteQuestion.describe` 1:1.
     *  정본 순서(class → 공통 문진 순)로 정렬한다. 서버 answers 는 클라 append 순서 그대로라
     *  요청마다 순서가 들쑥날쑥하던 문제(모아보기 카드 등)를 여기서 정규화. 미정의 id 는 뒤에 원순서 유지.
     */
    fun describe(categoryId: String?, answers: List<QuoteAnswerRaw>): List<Pair<String, String>> {
        val category = QuoteCategory.find(categoryId)
        val canonical = listOf("class") + common.map { it.id }
        val ordered = answers.withIndex().sortedWith(
            compareBy(
                { canonical.indexOf(it.value.questionId).let { i -> if (i < 0) Int.MAX_VALUE else i } },
                { it.index },
            )
        ).map { it.value }

        val out = mutableListOf<Pair<String, String>>()
        for (a in ordered) {
            val qid = a.questionId ?: continue
            val question: QuoteQuestion? = if (qid == "class") {
                category?.let { QuoteQuestion("class", QuoteAnswerType.MULTI, "수업", it.classOptions) }
            } else {
                common.firstOrNull { it.id == qid }
            }
            val q = question ?: continue
            val value = when {
                !a.optionIds.isNullOrEmpty() ->
                    a.optionIds.joinToString(", ") { oid -> q.options.firstOrNull { it.id == oid }?.label ?: oid }
                !a.region.isNullOrEmpty() -> a.region
                !a.date.isNullOrEmpty() -> a.date
                !a.text.isNullOrEmpty() -> a.text
                else -> ""
            }
            if (value.isNotEmpty()) out.add((shortLabels[qid] ?: q.title) to value)
        }
        return out
    }
}
