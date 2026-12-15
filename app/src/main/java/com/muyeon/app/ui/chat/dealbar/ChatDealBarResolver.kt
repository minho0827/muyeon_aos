package com.muyeon.app.ui.chat.dealbar

/**
 * ★ 2026-11-14 채팅방 상단 고정 바(당근 거래 바) — '지금 무엇을 보여 줄지'만 정하는 순수 함수(화면 없음, iOS ChatDealBarResolver 1:1).
 *  화면(ChatDealBar)은 이 결과만 그린다. 짝(pair)·내 역할·레슨 단계별 버튼 규칙은 여기 한 곳.
 *
 *  회원↔강사(MEMBER_TEACHER)
 *   - 회원: 제안 도착 [받은 제안 보기][채택하기] → 채택 [약속 확인하기(약속이 왔을 때)][받은 제안 보기] → 확정 [일정 보기][전화] → 완료 [후기 보내기][일정 보기]
 *   - 강사: 채택 전 [견적 보기] → 채택 [약속잡기|약속 확인하기] → 확정 [일정 보기][레슨 완료] → 완료 [일정 보기]
 *  학원↔강사(ACADEMY_TEACHER, 채택 = 함께하기): 학원 [받은 제안 보기][함께하기] / 강사 [학원 정보 보기], 함께한 뒤 [전화]
 *  ★ 2026-12-15 약속잡기(날짜·예약금)는 강사만 — 강사가 자기 일정에 맞춰 정한다. 회원은 받은 약속을 수락하거나 [다른 시간 제안]만.
 *  약속잡기 방(PROPOSAL): 강사 [약속잡기] … 확정 [일정 보기][레슨 완료] / 회원 [약속 확인하기] … 완료 [후기 보내기]
 *  공간·양도·채용·그 밖, 잠긴 방: 바를 숨긴다(첫 안내만).
 */
/**
 * ★ 2026-12-14 [labelRes] = 딜 바 버튼 문구(strings.xml, iOS 와 같은 짧은 명사형 — 3칸 줄에서도 안 잘린다).
 *   [label] 은 딜 바 밖(진행 카드 등)에서 쓰는 예전 문구 그대로.
 */
enum class DealAction(val label: String, @androidx.annotation.StringRes val labelRes: Int? = null) {
    VIEW_QUOTES("받은 제안 보기", com.muyeon.app.R.string.dealbar_view_quotes),
    VIEW_MY_QUOTE("견적 보기", com.muyeon.app.R.string.dealbar_view_my_quote),
    ACCEPT("채택하기", com.muyeon.app.R.string.dealbar_accept),
    HIRE("함께하기"),
    SCHEDULE("약속잡기"),
    CHECK_PROPOSAL("약속 확인하기", com.muyeon.app.R.string.dealbar_check_proposal),
    VIEW_LESSON("일정 보기"),
    COMPLETE_LESSON("레슨 완료"),
    REVIEW("후기 보내기", com.muyeon.app.R.string.dealbar_review),
    CALL("전화"),
    ACADEMY_INFO("학원 정보 보기", com.muyeon.app.R.string.dealbar_academy_info),
    // ★ 2026-12-14 채팅 예약금(docs/lesson-deposit-client-spec.md) — 화면 글자는 strings_deposit.xml.
    DEPOSIT_PAY("예약금 결제", com.muyeon.app.R.string.deposit_action_pay),
    DEPOSIT_ASK("예약금 요청", com.muyeon.app.R.string.deposit_action_ask),
    DEPOSIT_SET("예약금 설정", com.muyeon.app.R.string.deposit_action_set),
    DEPOSIT_CHANGE("예약금 변경", com.muyeon.app.R.string.deposit_action_change),
    ;

    val isDeposit: Boolean get() = this in DEPOSIT_ACTIONS

    companion object {
        val DEPOSIT_ACTIONS = setOf(DEPOSIT_PAY, DEPOSIT_ASK, DEPOSIT_SET, DEPOSIT_CHANGE)
    }
}

/** ★ 2026-12-14 예약금이 정한 상태 글(문구는 화면이 strings 로 그린다). null 이면 기존 [DealBarModel.status]. */
sealed interface DepositStatusLine {
    /** 학생 · 결제 대기 — "예약금 N원 · 결제하면 확정"(주황). */
    data class StudentRequested(val amount: Int) : DepositStatusLine
    /** 강사 · 결제 대기 — "예약금 N원 · 결제 대기". */
    data class TeacherRequested(val amount: Int) : DepositStatusLine
    /** 결제 완료 — "레슨 확정". */
    data object Paid : DepositStatusLine
}

/** 바 위 요약 줄 + 버튼(최대 3개). */
data class DealBarModel(
    val title: String,
    val status: String,
    val statusEmphasis: Boolean,   // 내 차례(채택·약속 확인·레슨 완료·후기)면 주황 강조
    val detail: String?,           // 가격 또는 일정 한 줄
    val actions: List<DealAction>,
    val cyclesCount: Int,
    /** ★ 12-14 예약금 상태 글(있으면 [status] 대신). */
    val depositStatus: DepositStatusLine? = null,
    /** ★ 12-14 금액 이야기 뒤 아직 다음 행동 전 — 이 버튼에 주황 테두리 + 빨간 점. */
    val highlightAction: DealAction? = null,
    /** ★ 12-14 바 아래 한 줄 안내(서버 deposit.hint 그대로). */
    val hint: String? = null,
)

/** 방 상세에서 모은 값(VM 이 채운다). 단계 값은 서버 progress.step 그대로. */
data class DealBarInput(
    val pair: String?,             // 서버 room-pair. 예전 서버(null)면 견적 유무로 추정한다
    val myRole: String?,           // customer | pro
    val locked: Boolean,
    val step: String?,             // RESPONDED | ACCEPTED | SCHEDULED | DONE (대표 사이클)
    val title: String?,            // "발레 레슨"
    val priceText: String?,
    val scheduleText: String?,     // "11/26(목) 오후 3:00"
    val lessonId: Int?,
    val canAccept: Boolean,        // 채택 가능(마감·잠금 아님)
    val proposalWaiting: Boolean,  // 대기 중인 약속 제안이 있다(누가 보냈든)
    val proposalAwaitingMe: Boolean, // 내가 수락할 제안이 있다
    val contactRevealed: Boolean,
    val cyclesCount: Int,
    val hasQuote: Boolean,         // 예전 서버 추정용
    /** ★ 2026-11-14 레슨 시작 시각이 지났는가 — [레슨 완료]는 시작 뒤에만(시작 전 오탭 → 회원 후기 요청 방지). */
    val lessonStarted: Boolean = true,
    /** ★ 2026-12-14 방 상세 deposit — null(서버 스위치 꺼짐·옛 서버)이면 바는 예전과 똑같다. */
    val deposit: com.muyeon.domain.model.deposit.RoomDeposit? = null,
)

object ChatDealBarResolver {

    fun resolve(i: DealBarInput): DealBarModel? {
        if (i.locked) return null
        val pair = i.pair ?: if (i.hasQuote) "MEMBER_TEACHER" else null
        val pro = i.myRole == "pro"
        val step = i.step ?: return null
        val actions: List<DealAction> = when (pair) {
            "MEMBER_TEACHER" -> if (pro) teacherActions(i, step) else memberActions(i, step)
            "PROPOSAL" -> if (pro) proposalTeacherActions(i, step) else proposalMemberActions(i, step)
            "ACADEMY_TEACHER" -> academyActions(i, step, pro)
            else -> return null
        }
        val base = DealBarModel(
            title = i.title?.takeIf { it.isNotBlank() } ?: if (pair == "ACADEMY_TEACHER") "학원 강사 제안" else "레슨",
            status = statusText(pair, step, pro),
            statusEmphasis = actions.firstOrNull() in setOf(DealAction.ACCEPT, DealAction.HIRE, DealAction.CHECK_PROPOSAL, DealAction.COMPLETE_LESSON, DealAction.REVIEW),
            detail = if (step == "SCHEDULED" || step == "DONE") i.scheduleText ?: i.priceText else i.priceText,
            actions = actions.take(MAX_ACTIONS),
            cyclesCount = i.cyclesCount,
        )
        val withDeposit = if (pair == "MEMBER_TEACHER") applyDeposit(base, actions, i.deposit) else base
        return withDeposit.takeIf { it.actions.isNotEmpty() }
    }

    const val MAX_ACTIONS = 3

    /**
     * ★ 2026-12-14 채팅 예약금 — 기존 버튼 위에 얹는다(docs/lesson-deposit-client-spec.md 딜 바 표).
     *  deposit null · UNAVAILABLE 이면 그대로. 버튼은 서버 can* 값만 믿는다(상태 글만 state 로 고른다).
     *  버튼이 3개를 넘으면 가장 덜 중요한 기존 버튼부터 뺀다([dropLeastImportant]: 받은 제안 보기 → 견적 보기 → 전화).
     */
    fun applyDeposit(base: DealBarModel, existing: List<DealAction>, d: com.muyeon.domain.model.deposit.RoomDeposit?): DealBarModel {
        if (d == null) return base
        val st = d.state
        if (st == com.muyeon.domain.model.deposit.RoomDepositState.UNAVAILABLE) return base
        val requested = st == com.muyeon.domain.model.deposit.RoomDepositState.REQUESTED
        val paid = st == com.muyeon.domain.model.deposit.RoomDepositState.PAID
        val amount = d.amount ?: 0
        var actions = existing
        var emphasis = base.statusEmphasis
        var status: DepositStatusLine? = null
        if (d.isTeacher) {
            when {
                requested -> {
                    status = DepositStatusLine.TeacherRequested(amount)
                    if (d.canSet) actions = existing + DealAction.DEPOSIT_CHANGE
                }
                paid -> status = null
                d.canSet -> { actions = listOf(DealAction.DEPOSIT_SET) + existing; emphasis = true }
            }
        } else {
            when {
                requested && d.canPay -> {
                    status = DepositStatusLine.StudentRequested(amount)
                    // 결제가 곧 채택이다 — 채택 버튼은 빼고(결제 없이 채택하는 길을 열어 두지 않는다) 결제를 첫 자리에.
                    actions = listOf(DealAction.DEPOSIT_PAY) + existing.filter { it != DealAction.ACCEPT && it != DealAction.HIRE }
                    emphasis = true
                }
                paid -> status = DepositStatusLine.Paid
                d.canRequest -> actions = existing + DealAction.DEPOSIT_ASK
            }
        }
        actions = dropLeastImportant(actions.distinct())
        val ring = if (d.highlight) actions.firstOrNull { it.isDeposit } else null
        return base.copy(
            actions = actions,
            statusEmphasis = emphasis,
            depositStatus = status,
            highlightAction = ring,
            hint = d.hint?.takeIf { it.isNotBlank() && d.highlight },
        )
    }

    /** 3개를 넘으면 덜 중요한 기존 버튼부터 뺀다. 예약금 버튼은 빼지 않는다. */
    private val DROP_ORDER = listOf(DealAction.VIEW_QUOTES, DealAction.VIEW_MY_QUOTE, DealAction.CALL, DealAction.VIEW_LESSON)

    fun dropLeastImportant(actions: List<DealAction>): List<DealAction> {
        var out = actions
        for (a in DROP_ORDER) {
            if (out.size <= MAX_ACTIONS) break
            out = out - a
        }
        return out.take(MAX_ACTIONS)
    }

    private fun scheduleAction(i: DealBarInput): DealAction? = when {
        i.proposalAwaitingMe || i.proposalWaiting -> DealAction.CHECK_PROPOSAL
        else -> DealAction.SCHEDULE
    }

    private fun memberActions(i: DealBarInput, step: String): List<DealAction> = when (step) {
        "RESPONDED" -> listOfNotNull(DealAction.VIEW_QUOTES, DealAction.ACCEPT.takeIf { i.canAccept })
        "ACCEPTED" -> listOfNotNull(
            DealAction.CHECK_PROPOSAL.takeIf { i.proposalAwaitingMe || i.proposalWaiting },
            DealAction.VIEW_QUOTES, DealAction.CALL.takeIf { i.contactRevealed },
        )
        "SCHEDULED" -> listOfNotNull(DealAction.VIEW_LESSON.takeIf { i.lessonId != null }, DealAction.CALL.takeIf { i.contactRevealed })
        "DONE" -> listOfNotNull(DealAction.REVIEW, DealAction.VIEW_LESSON.takeIf { i.lessonId != null })
        else -> emptyList()
    }

    private fun teacherActions(i: DealBarInput, step: String): List<DealAction> = when (step) {
        "RESPONDED" -> listOf(DealAction.VIEW_MY_QUOTE)
        "ACCEPTED" -> listOfNotNull(scheduleAction(i), DealAction.CALL.takeIf { i.contactRevealed })
        "SCHEDULED" -> if (i.lessonId != null) listOfNotNull(
            DealAction.VIEW_LESSON,
            DealAction.COMPLETE_LESSON.takeIf { i.lessonStarted },
            DealAction.CALL.takeIf { i.contactRevealed },
        ) else emptyList()
        "DONE" -> listOfNotNull(DealAction.VIEW_LESSON.takeIf { i.lessonId != null })
        else -> emptyList()
    }

    private fun proposalTeacherActions(i: DealBarInput, step: String): List<DealAction> = when (step) {
        "SCHEDULED", "DONE" -> teacherActions(i, step)
        else -> listOfNotNull(scheduleAction(i))
    }

    private fun proposalMemberActions(i: DealBarInput, step: String): List<DealAction> = when (step) {
        "SCHEDULED", "DONE" -> memberActions(i, step)
        else -> listOfNotNull(DealAction.CHECK_PROPOSAL.takeIf { i.proposalAwaitingMe || i.proposalWaiting })
    }

    private fun academyActions(i: DealBarInput, step: String, pro: Boolean): List<DealAction> {
        val hired = step != "RESPONDED"
        return when {
            !hired && !pro -> listOfNotNull(DealAction.VIEW_QUOTES, DealAction.HIRE.takeIf { i.canAccept })
            !hired && pro -> listOf(DealAction.ACADEMY_INFO)
            pro -> listOfNotNull(DealAction.ACADEMY_INFO, DealAction.CALL.takeIf { i.contactRevealed })
            else -> listOfNotNull(DealAction.CALL.takeIf { i.contactRevealed })
        }
    }

    private fun statusText(pair: String, step: String, pro: Boolean): String = when {
        pair == "ACADEMY_TEACHER" -> if (step == "RESPONDED") (if (pro) "제안 보냄" else "제안 도착") else "함께하기로 했어요"
        step == "RESPONDED" -> if (pro) "견적 보냄" else "제안 도착"
        step == "ACCEPTED" -> if (pair == "PROPOSAL") "약속 잡는 중" else "채택됨"
        step == "SCHEDULED" -> "레슨 예정"
        step == "DONE" -> "레슨 완료"
        else -> ""
    }
}
