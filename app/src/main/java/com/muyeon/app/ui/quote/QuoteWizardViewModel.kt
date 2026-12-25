package com.muyeon.app.ui.quote

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.ui.bit.BitDetailRules
import com.muyeon.app.ui.bit.BitHint
import com.muyeon.app.ui.bit.BitHintDeck
import com.muyeon.app.ui.bit.BitOutcomeReducer
import com.muyeon.app.ui.bit.BitRefineOutcome
import com.muyeon.app.ui.bit.BitRefineRepository
import com.muyeon.app.ui.bit.HintProfile
import com.muyeon.app.ui.bit.InquiryChoice
import com.muyeon.app.ui.bit.InquiryRules
import com.muyeon.app.ui.bit.RequestHintIds
import com.muyeon.app.ui.bit.RequestHintsLoader
import kotlinx.coroutines.launch

/**
 * 견적 문진 상태 — iOS `QuoteWizardViewModel.swift` 1:1 이식.
 *  progress/canProceed/answeredQuestions 계산식과 toggle 규칙(single=치환, multi=토글)을 동일하게 유지.
 *
 *  ★ 2026-11-10 질문은 서버 설문(QuestionnaireRepository)에서 받는다.
 *   - 0단계(신청자 유형)는 첫 질문으로 그리고, 답은 answers 가 아니라 맨 위 requesterType 으로 보낸다.
 *   - 0단계 답을 바꾸면 그 유형의 세트를 다시 받는다 — 같은 id 의 답은 남기고 나머지는 버린다.
 *   - visibleWhen(앞 답에 따라 묻는 질문 — whenDate·inquiryText)은 [questions] 계산에서 걸러진다.
 *   - 둘 다 못 받으면 하드코딩 설문(QuoteQuestions.forCategory)으로 돌고 0단계를 건너뛴다.
 */
class QuoteWizardViewModel(
    val category: QuoteCategory,
    private val seedAnswers: Map<String, QuoteAnswer> = emptyMap(),
    // ★ 2026-11-07 지정(1:1) 요청 — 질문 목록에서 teacherGender 를 뺀다(진행률·단계도 이 목록 기준이라 같이 맞는다).
    private val isDirect: Boolean = false,
    /** 서버 설문. null 이면 처음부터 하드코딩 설문(미리보기·테스트용). */
    private val repo: QuestionnaireSource? = null,
    /** ★ 2026-11-16 지정 요청 대상 — 0단계를 그 회원 기준으로 받는다(무용수 ← 학원 요청 없음). */
    private val targetTeacherId: String? = null,
    /** ★ 2026-12-19 서버에 둔 쓰던 내용 — 있으면 설문을 받은 뒤 맞는 답만 채우고 저장된 단계로 간다. */
    draft: com.muyeon.app.ui.quote.draft.LessonQuoteDraft? = null,
    /** ★ 2026-12-25 문의 칩 · 추가 요청 칩을 받는 곳. null 이면 칩 없음(예전 화면). */
    hintRepo: BitRefineRepository? = null,
) : ViewModel() {

    /** 아직 채우지 않은 초안 — 설문(세트)을 받은 뒤 한 번 쓰고 비운다. */
    private var pendingDraft = draft

    val answers = mutableStateMapOf<String, QuoteAnswer>()

    /** 0단계 질문(없으면 0단계 건너뜀). */
    var stepZero by mutableStateOf<QuoteQuestion?>(null)
        private set
    /** 지금 세트의 질문(visibleWhen 거르기 전). */
    private val setQuestions = mutableStateListOf<QuoteQuestion>()
    /** 받은 세트 — null 이면 하드코딩 폴백(requesterType·questionSetId 를 보내지 않는다). */
    var questionSet by mutableStateOf<QuestionnaireSet?>(null)
        private set
    /** 설문을 받는 중 — 화면은 '입력 중…' 말풍선을 띄우고 [다음]을 막는다. */
    var loading by mutableStateOf(repo != null)
        private set

    var currentIndex by mutableStateOf(0)
        private set
    /** '수정'으로 돌아갔을 때 원래 있던 질문 id — 질문 목록이 바뀌어도 id 로 찾아 돌아간다. */
    private var editReturnId: String? = null
    private var seedsApplied = draft != null   // 초안으로 이어 쓰면 '같은 조건' 프리필은 쓰지 않는다

    init {
        if (repo == null) applyFallback() else viewModelScope.launch { loadEntry() }
    }

    // MARK: - 설문 받기

    private suspend fun loadEntry() {
        loading = true
        val entry = repo?.entry(targetTeacherId)
        if (entry == null) { applyFallback(); restoreDraft(); loading = false; return }
        val q = entry.question
        if (entry.skip || q == null) {
            stepZero = null
            val set = repo?.set(REQUESTER_TYPE_GENERAL, category.id, isDirect)
            if (set == null) applyFallback() else applySet(set)
            currentIndex = 0
            restoreDraft()
            loading = false
            return
        } else {
            stepZero = q
            // 미리 '선택된 상태'로만 — 자동 진행 안 함.
            entry.preselect?.let { answers[REQUESTER_TYPE_QID] = QuoteAnswer(REQUESTER_TYPE_QID, selectedOptionIds = listOf(it)) }
            // ★ 2026-12-19 이어 쓰기 — 저장된 신청자 유형이 지금 0단계 보기에 있으면 고르고 그 세트를 받는다(없으면 0단계부터).
            val savedType = pendingDraft?.requesterType?.takeIf { t -> q.options.any { it.id == t } }
            if (savedType != null) {
                answers[REQUESTER_TYPE_QID] = QuoteAnswer(REQUESTER_TYPE_QID, selectedOptionIds = listOf(savedType))
                setQuestions.clear(); setQuestions.addAll(QuoteQuestions.forCategory(category, isDirect))
                loading = false
                loadSetFor(savedType)
                return
            }
            pendingDraft = null
            // 0단계에서 진행률 칸 수가 1/1 로 보이지 않게 — 고르기 전엔 하드코딩 목록을 자리만 채워 둔다(그려지지 않는다).
            setQuestions.clear(); setQuestions.addAll(QuoteQuestions.forCategory(category, isDirect))
        }
        currentIndex = 0
        loading = false
    }

    private fun applyFallback() {
        stepZero = null
        questionSet = null
        setQuestions.clear(); setQuestions.addAll(QuoteQuestions.forCategory(category, isDirect))
        applySeedsOnce()
    }

    /** 세트 적용 — 새 세트에 없는 답은 버리고, 비어 있는 질문은 서버 prefill 로 미리 채운다. */
    private fun applySet(set: QuestionnaireSet) {
        questionSet = set
        setQuestions.clear(); setQuestions.addAll(set.questions)
        val keep = set.questions.map { it.id }.toSet() + REQUESTER_TYPE_QID
        answers.keys.filter { it !in keep }.forEach { answers.remove(it) }
        set.prefill.forEach { (qid, a) ->
            if (qid in keep && answer(qid).isEmpty) answers[qid] = a
        }
        applySeedsOnce()
    }

    /** '같은 조건으로 견적 요청' 프리필 — 처음 한 번, 이 세트에 있는 질문에만(single 은 첫 값만). */
    private fun applySeedsOnce() {
        if (seedsApplied || seedAnswers.isEmpty()) { seedsApplied = true; return }
        seedsApplied = true
        for ((qid, a) in seedAnswers) {
            val q = setQuestions.firstOrNull { it.id == qid } ?: continue
            if (!answer(qid).isEmpty) continue
            answers[qid] = if (q.type == QuoteAnswerType.SINGLE) a.copy(selectedOptionIds = a.selectedOptionIds.take(1)) else a
        }
        if (stepZero == null) {
            // 프리필된 질문 뒤(첫 미답변)로 이동 — iOS convenience init 동일.
            while (currentIndex < questions.size - 1 && seedAnswers.containsKey(questions[currentIndex].id)) currentIndex += 1
        }
    }

    /** 0단계 답으로 세트를 받는다. 실패하면 하드코딩 설문(0단계 답은 보내지 않는다). */
    private fun loadSetFor(type: String) {
        val r = repo ?: return
        loading = true
        viewModelScope.launch {
            val set = r.set(type, category.id, isDirect)
            if (set == null) {
                questionSet = null
                setQuestions.clear(); setQuestions.addAll(QuoteQuestions.forCategory(category, isDirect))
                val keep = setQuestions.map { it.id }.toSet() + REQUESTER_TYPE_QID
                answers.keys.filter { it !in keep }.forEach { answers.remove(it) }
                applySeedsOnce()
            } else applySet(set)
            // 현재 위치는 0단계 다음.
            editReturnId = null
            currentIndex = minOf(1, questions.lastIndex)
            restoreDraft()
            loading = false
        }
    }

    /**
     * ★ 2026-12-19 초안 채우기 — 지금 세트에 맞는 답만(설문이 바뀌었으면 맞지 않는 답은 버림), 저장된 단계로.
     *  0단계가 있으면 0단계 다음보다 앞으로는 가지 않는다.
     */
    private fun restoreDraft() {
        val d = pendingDraft ?: return
        pendingDraft = null
        val valid = com.muyeon.app.ui.quote.draft.QuoteDraftRules.validAnswers(d.answers, setQuestions)
        answers.putAll(valid)
        val list = questions
        val idx = com.muyeon.app.ui.quote.draft.QuoteDraftRules.resumeIndex(list, answers, d.step, d.stepIndex)
        currentIndex = if (stepZero != null) idx.coerceIn(minOf(1, list.lastIndex), list.lastIndex.coerceAtLeast(0)) else idx
    }

    /**
     * ★ 2026-12-19 서버에 둘 쓰던 내용 — 답(0단계 제외) · 지금 질문 · 신청자 유형.
     *  아직 아무것도 고르지 않았으면 null(저장할 것이 없음).
     */
    fun draftSnapshot(targetTeacherId: String?, deck: BitHintDeck = BitHintDeck()): com.muyeon.app.ui.quote.draft.LessonQuoteDraft? {
        val saved = answers.filterKeys { it != REQUESTER_TYPE_QID }.filterValues { !it.isEmpty }
        if (saved.isEmpty() && currentIndex == 0) return null
        return com.muyeon.app.ui.quote.draft.LessonQuoteDraft(
            answers = saved,
            step = currentQuestionOrNull?.id,
            stepIndex = currentIndex,
            categoryId = category.id,
            requesterType = answer(REQUESTER_TYPE_QID).selectedOptionIds.firstOrNull() ?: questionSet?.requesterType,
            direct = isDirect,
            target = targetTeacherId?.ifEmpty { null },
            // 고른 문의 칩은 답 안에 있다 — 여기에는 추가 요청 칩과, 보여 준 칩 전부.
            hints = RequestHintIds(deck.hintIds, RequestHintIds.merge(emptyList(), inquiryShown, deck).shown),
        )
    }

    // MARK: - 질문 목록

    /** 지금 묻는 질문들 — 0단계 + 세트(visibleWhen 통과한 것만). 문의 칩 화면이면 글 질문은 따로 묻지 않는다(답은 그대로 보낸다). */
    val questions: List<QuoteQuestion>
        get() {
            val visible = setQuestions.filter { it.isVisible(answers) && !(inquiryOn && it.id == InquiryRules.TEXT_QID) }
            return stepZero?.let { listOf(it) + visible } ?: visible
        }

    val title: String get() = category.title
    val currentQuestionOrNull: QuoteQuestion? get() = questions.getOrNull(currentIndex)
    val currentQuestion: QuoteQuestion get() = questions[currentIndex]
    val isOnStepZero: Boolean get() = stepZero != null && currentIndex == 0
    /** 고른 신청자 유형과 받은 세트가 같은지 — 다르면 [다음]이 세트를 다시 받는다. */
    private val stepZeroDirty: Boolean
        get() {
            val picked = answer(REQUESTER_TYPE_QID).selectedOptionIds.firstOrNull() ?: return false
            return questionSet?.requesterType != picked
        }
    val isLastQuestion: Boolean get() = !isOnStepZero && currentIndex >= questions.size - 1

    /** 0.0~1.0 — iOS: currentIndex / max(count-1, 1) */
    val progress: Float
        get() = if (questions.isEmpty()) 0f
        else currentIndex.toFloat() / maxOf(questions.size - 1, 1).toFloat()

    /** 현재 질문 이전(이미 답변한) 질문들 — 채팅 로그용. */
    val answeredQuestions: List<QuoteQuestion> get() = questions.take(currentIndex)

    fun answer(q: QuoteQuestion): QuoteAnswer = answer(q.id)
    private fun answer(id: String): QuoteAnswer = answers[id] ?: QuoteAnswer(id)

    val canProceed: Boolean
        get() {
            if (loading || inquiryPending) return false
            val q = currentQuestionOrNull ?: return false
            if (!q.required) return true
            return !answer(q).isEmpty
        }

    fun isSelected(option: QuoteOption): Boolean =
        answer(currentQuestion).selectedOptionIds.contains(option.id)

    fun toggleOption(option: QuoteOption) {
        val q = currentQuestion
        val a = answer(q)
        val next = when (q.type) {
            QuoteAnswerType.SINGLE -> a.copy(selectedOptionIds = listOf(option.id))
            QuoteAnswerType.MULTI -> when {
                a.selectedOptionIds.contains(option.id) -> a.copy(selectedOptionIds = a.selectedOptionIds - option.id)
                // ★ 2026-11-10 '무관' 같은 단독 선택지 — 고르면 다른 선택을 푼다 / 다른 걸 고르면 단독 선택지를 푼다.
                option.exclusive -> a.copy(selectedOptionIds = listOf(option.id))
                else -> {
                    val exclusive = q.options.filter { it.exclusive }.map { it.id }.toSet()
                    a.copy(selectedOptionIds = a.selectedOptionIds.filter { it !in exclusive } + option.id)
                }
            }
            else -> a
        }
        answers[q.id] = next
    }

    fun setRegion(region: String, code: String?) {
        answers[currentQuestion.id] = answer(currentQuestion).copy(region = region, regionCode = code)
    }

    fun setText(text: String) {
        val q = currentQuestion
        // ★ 2026-12-15 추가 작성 칸은 500자까지(웹 입력 한도·비트 정리 글 한도와 같게). 고치면 비트 링크 규칙 적용.
        val v = if (q.id == BitDetailRules.DETAIL_QID) BitDetailRules.clamp(text) else text
        answers[q.id] = answer(q).copy(text = v)
        if (q.id == BitDetailRules.DETAIL_QID) bitLink = BitDetailRules.afterEdit(bitLink, v)
    }

    // MARK: - ★ 2026-12-25 문의 칩(1안) · 답에 맞춘 칩

    val requestHints = RequestHintsLoader(hintRepo, category.id)

    /** 수강생 요청에만 — 학원 요청은 예전 화면 그대로. */
    private val chipsKind: Boolean get() = (requesterType ?: REQUESTER_TYPE_GENERAL) == REQUESTER_TYPE_GENERAL

    /** 칩을 받을 때 보낼 답 — null 이면 받지 않는다(설문을 받는 중 · 학원 요청). */
    val hintProfile: HintProfile? get() = if (loading || !chipsKind) null else HintProfile.of(answers)

    /** 칩이 늦거나 못 받아 예전 화면으로 정했다 — 뒤늦게 와도 바꾸지 않는다. */
    private var inquiryPlain by mutableStateOf(false)
    private var inquiryShown: List<String> = draft?.hints?.shown.orEmpty()

    private val inquiryUsable: Boolean get() = chipsKind && InquiryRules.canUse(setQuestions)

    /** 문의 칩 화면인가. */
    val inquiryOn: Boolean get() = inquiryUsable && answers[InquiryRules.QID]?.inquiry != null
    val inquiryChoice: InquiryChoice get() = answers[InquiryRules.QID]?.inquiry ?: InquiryChoice()

    /** 이 질문을 칩 화면으로 그리는가. */
    fun isInquiryChips(q: QuoteQuestion?): Boolean = q?.id == InquiryRules.QID && inquiryOn

    /** 문의 질문에 처음 와서 칩을 기다리는 중 — 입력 중 말풍선, [다음] 막음. [openInquiry] 가 끝낸다. */
    val inquiryPending: Boolean
        get() = !loading && !inquiryPlain && inquiryUsable && currentQuestionOrNull?.id == InquiryRules.QID &&
            !inquiryOn && answer(InquiryRules.QID).isEmpty

    /** 칩이 있으면 칩 화면, 2.5초 넘게 늦거나 못 받으면 예전 화면(나중에 / 지금 작성). */
    suspend fun openInquiry() {
        if (!inquiryPending) return
        val pool = requestHints.await()
        if (!inquiryPending) return
        if (pool.inquiry.hints.isEmpty()) inquiryPlain = true else setInquiry(InquiryChoice())
    }

    fun setInquiry(choice: InquiryChoice) {
        val free = choice.free.take(InquiryRules.freeRoom(choice.chips))
        answers.putAll(InquiryRules.answers(choice.copy(free = free)))
    }

    fun toggleInquiry(hint: BitHint) = setInquiry(InquiryRules.toggle(inquiryChoice, hint))

    fun onInquiryShown(ids: List<String>) {
        inquiryShown = (inquiryShown + ids).distinct().take(RequestHintIds.MAX_SHOWN)
    }

    /** 고른 문의가 없다 — 단추가 [강사와 상담할 때 물어볼게요]. */
    val inquirySkipped: Boolean
        get() = isInquiryChips(currentQuestionOrNull) && answer(InquiryRules.TEXT_QID).text.isNullOrEmpty()

    /** 보낼 칩 id — 문의 칩 + 추가 요청 칩. */
    fun hintIds(deck: BitHintDeck): RequestHintIds =
        RequestHintIds.merge(if (inquiryOn) inquiryChoice.chips.map { it.id } else emptyList(), inquiryShown, deck)

    // MARK: - ★ 2026-12-15 비트(추가 작성 칸 다듬기)

    /** 비트와 이어진 refine(보낼 때 refineId · 다시 누를 때 이어 가기). */
    var bitLink by mutableStateOf<BitDetailRules.Link?>(null)
        private set

    /** 서버 home.enabled — 503 CONSULT_DISABLED 를 받으면 이번 위저드 동안 false. */
    var bitEnabled by mutableStateOf(false)
        private set

    /** 503 CONSULT_DISABLED 를 한 번이라도 받았나 — 늦게 온 home 응답이 다시 켜지 못하게. */
    private var bitOffForSession = false

    /** GET /dance-consult/home 결과(실패·시간 초과 = false). */
    fun onBitHome(enabled: Boolean) {
        bitEnabled = enabled && !bitOffForSession
    }

    val detailText: String get() = answer(BitDetailRules.DETAIL_QID).text.orEmpty()

    /** 비트·힌트 칩 대상 질문인가(detail + GENERAL). */
    fun isBitTarget(q: QuoteQuestion): Boolean = BitDetailRules.isTarget(q.id, requesterType)

    /** 비트 화면 결과 반영 — 채우기면 칸 글을 바꾸고(직접 고칠 수 있음), 링크·버튼 노출을 정한다. */
    fun applyBitOutcome(outcome: BitRefineOutcome?) {
        val r = BitOutcomeReducer.apply(outcome, detailText, bitLink, bitEnabled)
        r.newText?.let { answers[BitDetailRules.DETAIL_QID] = answer(BitDetailRules.DETAIL_QID).copy(text = it) }
        bitLink = r.link
        if (outcome is BitRefineOutcome.Disabled) bitOffForSession = true
        bitEnabled = r.bitEnabled && !bitOffForSession
    }

    /** 칩 탭 등으로 칸 글을 코드가 바꿀 때(사용자 입력과 같은 규칙). */
    fun setDetailText(text: String) {
        val v = BitDetailRules.clamp(text)
        answers[BitDetailRules.DETAIL_QID] = answer(BitDetailRules.DETAIL_QID).copy(text = v)
        bitLink = BitDetailRules.afterEdit(bitLink, v)
    }

    fun setDateText(dateText: String, dateValue: String? = null) {
        answers[currentQuestion.id] = answer(currentQuestion).copy(dateText = dateText, dateValue = dateValue)
    }

    /** 다음으로. 마지막이면 onComplete — iOS next(onComplete:) 동일. */
    fun goNextOrComplete(onComplete: () -> Unit) {
        if (loading || inquiryPending) return
        // ★ 2026-11-10 0단계 — 고른 유형의 세트를 (다시) 받는다. 받은 뒤 0단계 다음으로.
        if (isOnStepZero && (stepZeroDirty || questionSet == null) && repo != null &&
            answer(REQUESTER_TYPE_QID).selectedOptionIds.isNotEmpty()
        ) {
            loadSetFor(answer(REQUESTER_TYPE_QID).selectedOptionIds.first())
            return
        }
        val returnId = editReturnId
        if (returnId != null) {
            val list = questions
            val returnIdx = list.indexOfFirst { it.id == returnId }.takeIf { it >= 0 } ?: list.lastIndex
            // 수정으로 새로 보이게 된 질문(예: when=date → whenDate)이 비어 있으면 그것부터 묻는다.
            val pending = (currentIndex + 1 until returnIdx).firstOrNull { i -> list[i].required && answer(list[i]).isEmpty }
            if (pending != null) {
                currentIndex = pending
            } else {
                editReturnId = null
                currentIndex = maxOf(0, minOf(returnIdx, list.lastIndex))
            }
        } else if (isLastQuestion) {
            onComplete()
        } else {
            currentIndex += 1
        }
    }

    /** 이전 답변 '수정' — 해당 질문으로 이동. */
    fun editStep(questionId: String) {
        val list = questions
        val idx = list.indexOfFirst { it.id == questionId }
        if (idx >= 0) {
            if (editReturnId == null) editReturnId = list.getOrNull(currentIndex)?.id
            currentIndex = idx
        }
    }

    fun back() {
        if (currentIndex > 0) currentIndex -= 1
    }

    // MARK: - 보내기

    /** 고른 신청자 유형 — 세트를 받았을 때만(폴백이면 null → 보내지 않는다). 서버 응답의 유형을 따른다. */
    val requesterType: String? get() = questionSet?.requesterType
    val questionSetId: Int? get() = questionSet?.setId
    /** 같이 올리기 스펙 — 세트에 있을 때만. */
    val crossPost: List<CrossPostSpec> get() = questionSet?.crossPost.orEmpty()

    /** ★ 2026-11-10 마지막 단계 '☑ 채용 공고에도 올립니다' — 종류별 체크(없으면 기본 체크). */
    private val crossPostOff = mutableStateListOf<String>()
    fun isCrossPostOn(kind: String): Boolean = kind !in crossPostOff
    fun setCrossPost(kind: String, on: Boolean) { if (on) crossPostOff.remove(kind) else if (kind !in crossPostOff) crossPostOff.add(kind) }
    /** 보낼 종류 — 체크된 것만. */
    val checkedCrossPostKinds: List<String> get() = crossPost.map { it.kind }.filter { isCrossPostOn(it) }

    /** 보낼 답 — 지금 보이는 질문의 답만(0단계·숨은 질문 답은 뺀다). */
    fun submitAnswers(): Map<String, QuoteAnswer> {
        val ids = setQuestions.filter { it.isVisible(answers) }.map { it.id }.toSet()
        return answers.filterKeys { it in ids }
    }
}
