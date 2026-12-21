package com.muyeon.app.ui.resume

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.FormTextField
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.ThousandsCommaTransformation
import com.muyeon.app.ui.common.fadeAlpha
import com.muyeon.app.ui.home.HomeLabels
import com.muyeon.app.ui.quote.QuoteUi
import com.muyeon.app.ui.submanner.components.MannerTagRow
import com.muyeon.app.ui.submanner.components.MannerThermo
import com.muyeon.app.ui.submanner.components.mannerText
import com.muyeon.domain.model.account.SubManner

/*
 * ★ 2026-12-21 지원자 화면의 대타 매너 온도 — 웹 ApplicantResume.js '대타 정보'(온도계 · 많이 받은 좋은 점 · [대타 평가하기])
 *   + 대타 확정 팝업 한 줄(이름 · 경력 · 매너) + 일반 대타의 '정한 금액(타임당, 선택)'.
 */

internal object ApplicantManner {
    const val PAY_MIN = 1_000
    const val PAY_MAX = 2_000_000

    /** 확정된 대타 수업이 시작됐으면 평가할 수 있다(웹 isApplicationConfirmed && subClassStart < now). */
    fun canRate(a: Applicant): Boolean =
        (a.status == "ACCEPTED" || a.status == "HIRED") &&
            (QuoteUi.parseDate(a.postingClassStartAt)?.let { it < System.currentTimeMillis() } ?: false)

    /** 입력 글자 → 보낼 금액(1,000~2,000,000원만, 아니면 null). */
    fun agreedPayOf(input: String): Int? = input.filter { it.isDigit() }.toLongOrNull()?.takeIf { it in PAY_MIN..PAY_MAX }?.toInt()
}

/** 대타 정보 — 온도계 + 많이 받은 좋은 점 + (확정 · 수업 지남) [대타 평가하기]. */
@Composable
internal fun ApplicantSubMannerSection(manner: SubManner?, canRate: Boolean, onRate: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().testTag("applicant.subInfo")) {
        Text(
            stringResource(R.string.manner_sub_info),
            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 18.sp, color = MuyeonColors.textHead,
        )
        if (manner != null) {
            MannerThermo(manner, Modifier.padding(top = 8.dp))
            if (manner.topTags.isNotEmpty()) {
                MannerTagRow(manner.topTags.map { stringResource(R.string.manner_tag, it.label, it.count) }, Modifier.padding(top = 8.dp))
            }
        }
        if (canRate) {
            Box(
                Modifier.padding(top = 12.dp).width(120.dp).height(36.dp).clip(RoundedCornerShape(18.dp))
                    .border(1.dp, MuyeonColors.border, RoundedCornerShape(18.dp)).background(MuyeonColors.surface)
                    .clickable(role = Role.Button, onClick = onRate).testTag("applicant.rate"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.manner_rate_sub),
                    fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = MuyeonColors.textHead,
                    maxLines = 1, softWrap = false,
                )
            }
        }
    }
}

/** 확정 팝업 한 줄 — 「이름 · 경력 3~5년 · 매너 38.2℃」(평가 3개 전이면 「첫 온도 36.5℃」). */
@Composable
internal fun confirmWhoLine(a: Applicant, name: String): String {
    val career = a.mergedData.career?.let { ResumeOptions.careerLabel(it) }?.takeIf { it.isNotBlank() }
    val manner = a.applicantManner?.takeIf { it.shown }?.let { stringResource(R.string.manner_applicant_line, mannerText(it.temperature)) }
        ?: stringResource(R.string.manner_confirm_first)
    return listOfNotNull(name, career?.let { stringResource(R.string.applicant_confirm_career, it) }, manner).joinToString(" · ")
}

/**
 * 대타 확정 팝업 본문 — 누구인지 한 줄 + (일반 대타만) 정한 금액 칸 · 기록 안내 · 마감 안내.
 *   금액 안내 줄은 값이 없어도 자리를 지킨다(투명) — 입력할 때 팝업 높이가 바뀌지 않게.
 */
@Composable
internal fun SubConfirmBody(whoLine: String, askPay: Boolean, payInput: String, onPayInput: (String) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            whoLine, fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp,
            color = MuyeonColors.textHead, modifier = Modifier.testTag("applicant.confirm.who"),
        )
        if (askPay) {
            FormTextField(
                value = payInput, onValueChange = { onPayInput(it.filter { c -> c.isDigit() }) },
                placeholder = stringResource(R.string.applicant_agreed_pay_hint), max = 7, tag = "applicant.confirm.pay",
                keyboardType = KeyboardType.Number, visualTransformation = ThousandsCommaTransformation,
                suffix = stringResource(R.string.applicant_agreed_pay_unit), last = true,
            )
            val pay = ApplicantManner.agreedPayOf(payInput)
            Text(
                stringResource(R.string.applicant_agreed_pay_note, HomeLabels.won(pay ?: 0)),
                fontFamily = customFontFamily, fontSize = 13.sp, lineHeight = 18.sp, color = MuyeonColors.primary,
                modifier = Modifier.fadeAlpha(if (pay != null) 1f else 0f).testTag("applicant.confirm.payNote"),
            )
            Text(
                stringResource(R.string.applicant_confirm_sub_note),
                fontFamily = customFontFamily, fontSize = 13.sp, lineHeight = 18.sp, color = MuyeonColors.textSub,
                modifier = Modifier.testTag("applicant.confirm.subNote"),
            )
        }
    }
}

