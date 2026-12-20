package com.muyeon.app.ui.quote.compose

/**
 * ★ 2026-12-20 B안 — [견적 보내기 · 200P]는 늘 켜 두고, 누르면 빠진 칸으로 데려간다.
 *  빠진 칸은 화면 위에서 아래 순서(회당 수업 길이 → 예약금 → 견적 메시지) 중 첫째 하나.
 */
enum class QuoteComposeMissing { DURATION, DEPOSIT, MESSAGE }

object QuoteComposeCheck {
    /** 빠진 칸 모두(화면 순서). 비었으면 보낼 수 있다. */
    fun missing(message: String, durationRequired: Boolean, durationMin: Int?, depositProblem: String?): List<QuoteComposeMissing> =
        listOfNotNull(
            QuoteComposeMissing.DURATION.takeIf { durationRequired && durationMin == null },
            QuoteComposeMissing.DEPOSIT.takeIf { !depositProblem.isNullOrBlank() },
            QuoteComposeMissing.MESSAGE.takeIf { message.isBlank() },
        )

    fun firstMissing(message: String, durationRequired: Boolean, durationMin: Int?, depositProblem: String?): QuoteComposeMissing? =
        missing(message, durationRequired, durationMin, depositProblem).firstOrNull()

    /** 알림 한 줄 — 예약금은 지금 보이는 예약금 안내 문구 그대로. */
    fun toast(m: QuoteComposeMissing, depositProblem: String?): String = when (m) {
        QuoteComposeMissing.DURATION -> DURATION_TOAST
        QuoteComposeMissing.DEPOSIT -> depositProblem.orEmpty()
        QuoteComposeMissing.MESSAGE -> MESSAGE_TOAST
    }

    const val MESSAGE_TOAST = "견적 메시지를 입력해 주세요"
    const val DURATION_TOAST = "회당 수업 길이를 골라 주세요"
}
