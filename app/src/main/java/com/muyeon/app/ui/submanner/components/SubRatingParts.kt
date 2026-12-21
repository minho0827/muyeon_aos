package com.muyeon.app.ui.submanner.components

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.ui.common.fadeAlpha
import com.muyeon.app.ui.submanner.MannerTone
import com.muyeon.app.ui.submanner.PartnerRatingView
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.account.SubRatingForm
import com.muyeon.domain.model.account.SubRatingOption
import java.text.NumberFormat
import java.util.Locale

/*
 * ★ 2026-12-21 대타 평가 화면 조각 — 웹 SubRating.js + SubManner.scss(#sub_rating).
 *   막힌 버튼은 자리를 지킨 채 흐리게(0.35) — 사라지거나 줄이 밀리지 않는다.
 */

private const val DISABLED_ALPHA = 0.35f

/** 상대 이름 + 수업 날짜 · 공고 제목. */
@Composable
fun RatingWho(f: SubRatingForm) {
    val name = f.partnerName.orEmpty()
    Column(Modifier.fillMaxWidth().padding(start = Dimensions.gutter, end = Dimensions.gutter, top = Dimensions.spacingXL), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            if (f.isTeacher) stringResource(R.string.subrating_who_author, name) else stringResource(R.string.subrating_who_teacher, name),
            style = AppTypography.Title18, color = AppColors.TextHead, modifier = Modifier.testTag("rating.who"),
        )
        Text(
            listOfNotNull(listOfNotNull(f.classDate, f.classTime).joinToString(" ").ifBlank { null }, f.postingTitle).joinToString(" · "),
            style = AppTypography.Sub13, color = MannerTone.Label,
        )
    }
}

/** 안내 상자(수업 전 · 기간 지남 · 고칠 수 없음). */
@Composable
fun RatingInfoBox(text: String, tag: String) {
    Text(
        text, style = AppTypography.Sub13, color = MannerTone.InfoText,
        modifier = Modifier.fillMaxWidth().padding(start = Dimensions.gutter, end = Dimensions.gutter, top = Dimensions.spacingXL)
            .background(MannerTone.InfoBg, RoundedCornerShape(12.dp)).padding(14.dp).testTag(tag),
    )
}

@Composable
fun RatingQuestion() {
    Text(
        stringResource(R.string.subrating_question), style = AppTypography.Title18, color = AppColors.TextHead,
        modifier = Modifier.fillMaxWidth().padding(start = Dimensions.gutter, end = Dimensions.gutter, top = Dimensions.spacingXXL, bottom = Dimensions.spacingM),
    )
}

/** 얼굴 3개 — 같은 너비(1:1:1) · 같은 높이 76 고정. */
@Composable
fun MoodButtons(moods: List<SubRatingOption>, selected: String?, enabled: Boolean, onPick: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        moods.forEach { m ->
            val on = selected == m.code
            val shape = RoundedCornerShape(12.dp)
            val ink = if (on) MannerTone.Hot else MannerTone.Ink
            Column(
                Modifier.weight(1f).height(76.dp).fadeAlpha(if (enabled) 1f else DISABLED_ALPHA).clip(shape)
                    .background(if (on) MannerTone.TubeBg else AppColors.Surface)
                    .border(1.5.dp, if (on) MannerTone.Warm else MannerTone.Line, shape)
                    .selectable(selected = on, enabled = enabled, role = Role.RadioButton) { onPick(m.code) }
                    .testTag("rating.mood.${m.code}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            ) {
                MoodFace(m.code, ink, Modifier.size(28.dp))
                Text(m.label, style = AppTypography.Body14SemiBold, color = ink, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** 칸 제목(+ 설명). */
@Composable
fun RatingSecLabel(label: String, desc: String? = null) {
    Column(Modifier.fillMaxWidth().padding(start = Dimensions.gutter, end = Dimensions.gutter, top = Dimensions.spacingXXL)) {
        Text(label, style = AppTypography.Sub13SemiBold.copy(fontWeight = FontWeight.Bold), color = MannerTone.Label)
        if (desc != null) Text(desc, style = AppTypography.Caption12.copy(fontWeight = FontWeight.Normal), color = MannerTone.Tick, modifier = Modifier.padding(top = 2.dp).testTag("rating.bad.desc"))
    }
}

/** 고르는 칩 줄(여러 개) — 높이 36 고정, 넘치면 다음 줄. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RatingTagChips(options: List<SubRatingOption>, selected: List<String>, enabled: Boolean, tagPrefix: String, onToggle: (String) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(start = Dimensions.gutter, end = Dimensions.gutter, top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { t ->
            val on = t.code in selected
            val shape = RoundedCornerShape(18.dp)
            Box(
                Modifier.height(36.dp).fadeAlpha(if (enabled) 1f else DISABLED_ALPHA).clip(shape)
                    .background(if (on) MannerTone.ChipOn else AppColors.Surface)
                    .border(1.dp, if (on) MannerTone.Warm else MannerTone.Line, shape)
                    .toggleable(value = on, enabled = enabled, role = Role.Checkbox) { onToggle(t.code) }
                    .padding(horizontal = 14.dp)
                    .testTag("$tagPrefix.${t.code}"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    t.label, style = if (on) AppTypography.Chip14Selected else AppTypography.Chip14,
                    color = if (on) AppColors.TextHead else MannerTone.Ink, maxLines = 1, softWrap = false,
                )
            }
        }
    }
}

/** 페이 확인(대타 강사만) — 두 버튼 같은 너비 · 높이 44 고정. 정한 금액이 있으면 질문에 넣는다. */
@Composable
fun PayBox(agreedPay: Int?, paid: String?, enabled: Boolean, onPick: (String) -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(start = Dimensions.gutter, end = Dimensions.gutter, top = Dimensions.spacingXXL)
            .background(MannerTone.TubeBg, RoundedCornerShape(12.dp)).padding(14.dp).testTag("rating.pay"),
    ) {
        Text(
            agreedPay?.let { stringResource(R.string.subrating_pay_q_amount, NumberFormat.getNumberInstance(Locale.KOREA).format(it)) }
                ?: stringResource(R.string.subrating_pay_q),
            style = AppTypography.Body14SemiBold.copy(fontWeight = FontWeight.Bold), color = AppColors.TextHead,
            modifier = Modifier.testTag("rating.pay.q"),
        )
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PayButton(stringResource(R.string.subrating_pay_yes), paid == SubRatingForm.PAID_YES, enabled, "rating.pay.yes") { onPick(SubRatingForm.PAID_YES) }
            PayButton(stringResource(R.string.subrating_pay_not_yet), paid == SubRatingForm.PAID_NOT_YET, enabled, "rating.pay.notYet") { onPick(SubRatingForm.PAID_NOT_YET) }
        }
        Text(stringResource(R.string.subrating_pay_note), style = AppTypography.Caption12.copy(fontWeight = FontWeight.Normal), color = MannerTone.Label, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.PayButton(text: String, on: Boolean, enabled: Boolean, tag: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.weight(1f).height(44.dp).fadeAlpha(if (enabled) 1f else DISABLED_ALPHA).clip(shape).background(AppColors.Surface)
            .border(1.5.dp, if (on) MannerTone.Warm else MannerTone.Line, shape)
            .selectable(selected = on, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = AppTypography.Body14SemiBold, color = if (on) MannerTone.Hot else MannerTone.Ink, maxLines = 1, softWrap = false)
    }
}

/** 상대 평가 자리 — 공개(상자) · 아직(자물쇠 한 줄). 상태마다 따로 그린다. */
@Composable
fun PartnerRating(v: PartnerRatingView) {
    when (v) {
        is PartnerRatingView.Revealed -> TheirsBox(v)
        is PartnerRatingView.Hidden -> LockLine(v.partnerRated)
    }
}

@Composable
private fun TheirsBox(v: PartnerRatingView.Revealed) {
    Column(
        Modifier.fillMaxWidth().padding(start = Dimensions.gutter, end = Dimensions.gutter, top = Dimensions.spacingXL)
            .border(1.dp, MannerTone.CardLine, RoundedCornerShape(12.dp)).padding(14.dp).testTag("rating.theirs"),
    ) {
        Text(stringResource(R.string.subrating_theirs_title, v.partnerName), style = AppTypography.Sub13SemiBold.copy(fontWeight = FontWeight.Bold), color = MannerTone.Label)
        Text(moodText(v.mood), style = AppTypography.Section16, color = MannerTone.Hot, modifier = Modifier.padding(top = 6.dp))
        if (v.labels.isNotEmpty()) MannerTagRow(v.labels, Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun LockLine(partnerRated: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(start = Dimensions.gutter, end = Dimensions.gutter, top = Dimensions.spacingXL).testTag("rating.lock"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        LockGlyph(MannerTone.Label, Modifier.size(12.dp))
        Text(
            stringResource(if (partnerRated) R.string.subrating_lock_partner_rated else R.string.subrating_lock_wait),
            style = AppTypography.Caption12.copy(fontWeight = FontWeight.Normal, fontSize = 12.sp), color = MannerTone.Label,
            modifier = Modifier.weight(1f), overflow = TextOverflow.Clip,
        )
    }
}

@Composable
fun moodText(mood: String): String = when (mood) {
    SubRatingForm.MOOD_GOOD -> stringResource(R.string.subrating_mood_GOOD)
    SubRatingForm.MOOD_OK -> stringResource(R.string.subrating_mood_OK)
    SubRatingForm.MOOD_BAD -> stringResource(R.string.subrating_mood_BAD)
    else -> ""
}
