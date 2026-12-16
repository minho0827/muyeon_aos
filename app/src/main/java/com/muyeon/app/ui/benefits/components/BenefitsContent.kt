package com.muyeon.app.ui.benefits.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.benefits.BenefitsRules
import com.muyeon.app.ui.benefits.BenefitsScreenUi
import com.muyeon.app.ui.benefits.motion.RewardAnchors
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.BenefitEvent
import com.muyeon.domain.model.points.BenefitMission
import com.muyeon.domain.model.points.BenefitsInfo

/** 혜택 내용에서 누를 수 있는 것 — 화면(BenefitsScreen)이 채운다. */
class BenefitsContentActions(
    val onMyPoints: () -> Unit,
    val onConsent: (BenefitEvent) -> Unit,
    val onClaim: (BenefitEvent) -> Unit,
    val onGoStyle: () -> Unit,
    val onSpend: () -> Unit,
    val onAttend: () -> Unit = {},
    val onStampShown: () -> Unit = {},
    val onDraw: () -> Unit = {},
    val onMissionGo: (BenefitMission) -> Unit = {},
    val onMissionClaim: (BenefitMission) -> Unit = {},
    /** ★ 12-17 [포인트 구매] — null 이면 줄 없음(구매 스위치 꺼짐). */
    val onBuy: (() -> Unit)? = null,
)

/**
 * ★ 2026-12-08 혜택 내용 — 내 포인트 줄 · 이벤트 줄들 · 포인트 쓰는 곳 줄(PACERA BenefitsView 배치).
 *   이벤트가 없으면 내 포인트 · 쓰는 곳 두 줄만(빈 화면 문구 없음).
 * ★ 2026-12-16 2차(시안 missions-proto) — (모으기 목표 띠) · 내 포인트 · 출석 카드 · 뽑기 카드 · 이벤트 · 미션 묶음들 · 쓰는 곳.
 *   서버가 출석·뽑기·미션을 주지 않으면(스위치 꺼짐·옛 서버) 1차 화면 그대로.
 *   줄 key 는 코드라 다시 받아도 스크롤이 흔들리지 않는다([listState] 는 화면이 들고 있다 — 다른 화면에 다녀와도 그대로).
 */
@Composable
fun BenefitsContent(
    info: BenefitsInfo,
    ui: BenefitsScreenUi,
    anchors: RewardAnchors,
    actions: BenefitsContentActions,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    val shown = ui.shownBalance ?: info.balance
    LazyColumn(modifier.fillMaxSize().testTag("benefits.content"), state = listState) {
        ui.goal?.let { g -> item(key = "goal") { CollectGoalBar(g, shown) } }
        item(key = "me") { BenefitsMyPointsRow(shown, actions.onMyPoints, anchors) }
        actions.onBuy?.let { buy -> item(key = "buy") { com.muyeon.app.ui.points.purchase.PurchaseEntryRow(buy) } }
        item(key = "gap.top") { SectionGap() }
        if (info.attendance != null || info.draw != null) item(key = "cards.top") { Spacer(Modifier.height(Dimensions.spacingL)) }
        info.attendance?.let { a ->
            item(key = "attendance") {
                AttendanceCard(a, ui.attending, ui.stampPop, anchors, actions.onAttend, actions.onStampShown, Modifier.testTag("benefits.attendanceCard"))
            }
            item(key = "attendance.gap") { Spacer(Modifier.height(Dimensions.spacingM)) }
        }
        info.draw?.let { d ->
            item(key = "draw") { DrawCard(d, ui.drawing, anchors, actions.onDraw) }
            item(key = "draw.gap") { Spacer(Modifier.height(Dimensions.spacingM)) }
        }
        items(info.events, key = { "e.${it.code}" }) { e ->
            BenefitEventRow(e, claiming = ui.claiming != null, onConsent = { actions.onConsent(e) }, onClaim = { actions.onClaim(e) }, onGo = actions.onGoStyle)
            HorizontalDivider(Modifier, thickness = 1.dp, color = AppColors.Divider)
        }
        BenefitsRules.groups(info).forEach { (group, missions) ->
            item(key = "g.${group.code}") { MissionGroupHeader(stringResource(MissionLabels.group(group))) }
            items(missions, key = { "m.${it.code}" }) { m ->
                MissionRow(m, busy = ui.missionBusy != null, anchors = anchors, onGo = { actions.onMissionGo(m) }, onClaim = { actions.onMissionClaim(m) })
            }
        }
        item(key = "gap.spend") { SectionGap() }
        item(key = "spend") { BenefitsSpendRow(actions.onSpend) }
        item(key = "bottom") { Spacer(Modifier.height(Dimensions.spacing3XL)) }
    }
}

/** 묶음 사이 굵은 회색 띠. */
@Composable
private fun SectionGap() {
    HorizontalDivider(thickness = Dimensions.spacingS, color = AppColors.SurfaceMuted)
}
