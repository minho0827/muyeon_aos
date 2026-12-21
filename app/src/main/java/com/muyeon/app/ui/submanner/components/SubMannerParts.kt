package com.muyeon.app.ui.submanner.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.ReadSectionTitle
import com.muyeon.app.ui.format.KstDates
import com.muyeon.app.ui.submanner.MannerTone
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.account.MySubManner
import com.muyeon.domain.model.account.SubRatingForm
import com.muyeon.domain.model.account.SubRatingPending
import com.muyeon.domain.model.account.SubRatingReceived

/*
 * ★ 2026-12-21 MY 대타 매너 온도 조각 — 웹 SubManner.js(.manner-hero · .manner-row · 온도 기준).
 */

/** 맨 위 — 큰 온도계 + 많이 받은 좋은 점 + 안내 한 줄. */
@Composable
fun MannerHero(d: MySubManner) {
    val m = d.manner
    Column(Modifier.fillMaxWidth().padding(start = Dimensions.gutter, end = Dimensions.gutter, top = Dimensions.spacingXL, bottom = Dimensions.spacingM)) {
        MannerThermo(
            m, size = ThermoSize.LG,
            label = if (m.shown) stringResource(R.string.manner_label_hero, m.ratingCount, m.doneCount) else null,
        )
        if (m.topTags.isNotEmpty()) {
            MannerTagRow(m.topTags.map { stringResource(R.string.manner_tag, it.label, it.count) }, Modifier.padding(top = Dimensions.spacingS))
        }
        Text(
            stringResource(if (m.shown) R.string.manner_note_shown else R.string.manner_note_first),
            style = AppTypography.Sub13, color = AppColors.TextSub, modifier = Modifier.padding(top = Dimensions.spacingM),
        )
    }
}

@Composable
fun MannerSectionTitle(textRes: Int) {
    ReadSectionTitle(stringResource(textRes), Modifier.padding(horizontal = Dimensions.gutter))
}

/** 빈 줄 안내(남길 평가 없음 · 공개된 평가 없음). */
@Composable
fun MannerEmptyLine(text: String, tag: String) {
    Text(
        text, style = AppTypography.Body14, color = AppColors.TextSub,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter).padding(top = Dimensions.spacingXS, bottom = Dimensions.spacingM).testTag(tag),
    )
}

@Composable
fun ReceivedEmptyLine(waitingCount: Int) {
    MannerEmptyLine(
        if (waitingCount > 0) stringResource(R.string.manner_received_waiting, waitingCount) else stringResource(R.string.manner_received_empty),
        "manner.received.empty",
    )
}

/** 남길 평가 한 줄 — 상대 · 공고 제목(한 줄 말줄임) / 수업 날짜 · 마감 + [평가하기](너비 고정). */
@Composable
fun PendingRatingRow(p: SubRatingPending, onRate: (Long) -> Unit) {
    val partner = p.partnerName.orEmpty()
    val who = if (p.side == SubRatingForm.SIDE_APPLICANT) stringResource(R.string.manner_partner_author, partner)
    else stringResource(R.string.manner_partner_teacher, partner)
    MannerRow(
        title = listOfNotNull(who, p.postingTitle).joinToString(" · "),
        sub = listOf(listOfNotNull(p.classDate, p.classTime).joinToString(" "), stringResource(R.string.manner_pending_until, KstDates.dot(p.closesAt)))
            .filter { it.isNotBlank() }.joinToString(" · "),
        tag = "manner.pending.${p.applicationId}",
    ) {
        Box(
            Modifier.width(80.dp).height(32.dp).clip(RoundedCornerShape(16.dp))
                .border(1.dp, AppColors.ChipBorder, RoundedCornerShape(16.dp)).background(AppColors.Surface)
                .clickable(role = Role.Button) { onRate(p.applicationId) }
                .testTag("manner.rate.${p.applicationId}"),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.manner_rate), style = AppTypography.Sub13SemiBold, color = AppColors.TextBody, maxLines = 1, softWrap = false)
        }
    }
}

/** 받은 평가 한 줄 — 공고 제목 / 날짜 · 좋았던 점 + 오른쪽 기분(좋았어요 등). */
@Composable
fun ReceivedRatingRow(r: SubRatingReceived) {
    MannerRow(
        title = r.postingTitle ?: stringResource(R.string.subtrust_posting),
        sub = (listOf(KstDates.dot(r.createdAt)) + r.tags).filter { it.isNotBlank() }.joinToString(" · "),
        tag = "manner.received.${r.applicationId}",
    ) {
        Text(r.moodLabel, style = AppTypography.Sub13SemiBold.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = MannerTone.Hot, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun MannerRow(title: String, sub: String, tag: String, trailing: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter).testTag(tag)) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = AppTypography.Body14SemiBold, color = AppColors.TextHead, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(sub, style = AppTypography.Caption12.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = MannerTone.Label, modifier = Modifier.padding(top = 2.dp))
            }
            trailing()
        }
        HorizontalDivider(thickness = 1.dp, color = MannerTone.RowLine)
    }
}

/** 온도 기준 두 문장. */
@Composable
fun MannerRules() {
    Column(Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter).padding(bottom = Dimensions.spacingXXL)) {
        Text(stringResource(R.string.manner_rule_1), style = AppTypography.Sub13, color = AppColors.TextSub, modifier = Modifier.padding(top = Dimensions.spacingXS))
        Text(stringResource(R.string.manner_rule_2), style = AppTypography.Sub13, color = AppColors.TextSub, modifier = Modifier.padding(top = Dimensions.spacingXS))
    }
}
