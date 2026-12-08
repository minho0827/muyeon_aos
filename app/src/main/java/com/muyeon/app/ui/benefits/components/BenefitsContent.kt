package com.muyeon.app.ui.benefits.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.BenefitEvent
import com.muyeon.domain.model.points.BenefitsInfo

/**
 * ★ 2026-12-08 혜택 내용 — 내 포인트 줄 · 이벤트 줄들 · 포인트 쓰는 곳 줄(PACERA BenefitsView 배치).
 *   이벤트가 없으면 내 포인트 · 쓰는 곳 두 줄만(빈 화면 문구 없음).
 */
@Composable
fun BenefitsContent(
    info: BenefitsInfo,
    claiming: String?,
    onMyPoints: () -> Unit,
    onConsent: (BenefitEvent) -> Unit,
    onClaim: (BenefitEvent) -> Unit,
    onGoStyle: () -> Unit,
    onSpend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier.fillMaxSize().testTag("benefits.content")) {
        item(key = "me") { BenefitsMyPointsRow(info.balance, onMyPoints) }
        item(key = "gap.top") { SectionGap() }
        items(info.events, key = { "e.${it.code}" }) { e ->
            BenefitEventRow(e, claiming = claiming != null, onConsent = { onConsent(e) }, onClaim = { onClaim(e) }, onGo = onGoStyle)
            HorizontalDivider(Modifier, thickness = 1.dp, color = AppColors.Divider)
        }
        item(key = "spend") { BenefitsSpendRow(onSpend) }
        item(key = "bottom") { Spacer(Modifier.height(Dimensions.spacing3XL)) }
    }
}

/** 묶음 사이 굵은 회색 띠. */
@Composable
private fun SectionGap() {
    HorizontalDivider(thickness = Dimensions.spacingS, color = AppColors.SurfaceMuted)
}
