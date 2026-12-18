package com.muyeon.app.ui.jobposting.power

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.recruit.JobCard
import com.muyeon.domain.model.recruit.PowerStyle

/**
 * ★ 2026-12-18 채용 목록 맨 위 "파워 공고" 가로 줄 — 움직이는 파워 카드(원장이 고른 모양). 0개면 부르는 쪽이 줄을 넣지 않는다.
 *   카드 누르면 공고 상세.
 */
@Composable
fun PowerRail(items: List<JobCard>, onOpen: (Long) -> Unit, modifier: Modifier = Modifier, contentPadding: PaddingValues = PaddingValues(horizontal = 10.dp)) {
    Column(modifier.fillMaxWidth().testTag("power.rail")) {
        Row(Modifier.fillMaxWidth().padding(contentPadding).padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.power_rail_title), style = AppTypography.Section16, color = AppColors.TextHead, modifier = Modifier.weight(1f).semantics { heading() })
            Text(
                stringResource(R.string.power_ad), style = pwStyle(10f, FontWeight.SemiBold), color = PW_OR_DEEP, maxLines = 1,
                modifier = Modifier.background(PW_OR_BG, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        LazyRow(contentPadding = contentPadding, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            items(items, key = { "power-${it.id}" }) { j ->
                PowerCard(j.power ?: PowerStyle.DEFAULT, jobCardText(j), onClick = { onOpen(j.id) }, modifier = Modifier.testTag("power.rail.${j.id}"))
            }
        }
    }
}

/** 공개 목록 카드 → 파워 카드 글자. */
@Composable
fun jobCardText(j: JobCard): PowerCardText =
    powerCardText(genre = j.genre, salaryLabel = salaryName(j.salary), pay = j.pay, title = j.title, region = j.region, days = j.days, time = j.time)
