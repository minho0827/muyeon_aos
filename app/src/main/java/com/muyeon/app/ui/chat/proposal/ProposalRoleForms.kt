package com.muyeon.app.ui.chat.proposal

import androidx.compose.runtime.Composable

/**
 * ★ 2026-11-14 약속잡기 본문(날짜·시간, 길이, 캘린더, 장소, 메모).
 *  ★ 2026-11-27 견적에 적힌 길이·장소는 미리 채우고 강사가 고칠 수 있다.
 *  ★ 2026-12-15 강사만 보낸다 — 회원용 본문·예약금 안내 카드는 뺐다.
 */
@Composable
fun TeacherProposalForm(s: ProposalFormState) {
    ProposalIntro("회원이 수락하면 레슨이 확정되고 캘린더에 등록돼요.")
    ProposalDateTimeField(s.startAt) { s.startAt = it }
    ProposalDurationChips(s.durationMin) { s.durationMin = it }
    ProposalCalendarField(s.selectedCalendar, s.calendars) { s.calendarId = it }
    ProposalPlaceField(s.place) { s.place = it }
    ProposalMemoField(s.memo) { s.memo = it }
    ProposalError(s.errorText)
}
