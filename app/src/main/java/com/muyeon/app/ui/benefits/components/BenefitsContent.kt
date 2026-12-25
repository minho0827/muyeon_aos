package com.muyeon.app.ui.benefits.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
    val onAttend: () -> Unit = {},
    val onStampShown: () -> Unit = {},
    val onDraw: () -> Unit = {},
    val onMissionGo: (BenefitMission) -> Unit = {},
    val onMissionClaim: (BenefitMission) -> Unit = {},
    /** ★ 12-17 [포인트 구매] — null 이면 줄 없음(구매 스위치 꺼짐). */
    val onBuy: (() -> Unit)? = null,
    // ★ 12-17 포인트 계속 모으기 A안 — 비트 키우기 · 떨어진 포인트 줍기.
    val onBeet: (String) -> Unit = {},
    val onBeetAnimDone: (Long) -> Unit = {},
    /** ★ 12-25 비트 키우기 카드 · 비트 스토어. */
    val beet: com.muyeon.app.ui.earnloop.beet.grow.card.BeetCardActions = com.muyeon.app.ui.earnloop.beet.grow.card.BeetCardActions(),
    val onPickup: () -> Unit = {},
    val onPickupReminder: (Boolean) -> Unit = {},
    /** ★ 12-18 줍기 알림 — 광고 알림 수신 동의 없음 → [알림 모두 켜기](화면 이동 없음). */
    val onPickupAllOn: () -> Unit = {},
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
    // ★ 12-25 비트를 키우는 동안만 바뀌는 글(스위치가 꺼져 있으면 null → 지금 화면 그대로).
    val words = info.beet?.growth?.let { beetWords() }
    LazyColumn(modifier.fillMaxSize().testTag("benefits.content"), state = listState) {
        ui.goal?.let { g -> item(key = "goal") { CollectGoalBar(g, shown) } }
        item(key = "me") { BenefitsMyPointsRow(shown, actions.onMyPoints, anchors) }
        actions.onBuy?.let { buy -> item(key = "buy") { com.muyeon.app.ui.points.purchase.PurchaseEntryRow(buy) } }
        item(key = "gap.top") { SectionGap() }
        if (info.attendance != null || info.draw != null || info.pickup != null) item(key = "cards.top") { Spacer(Modifier.height(Dimensions.spacingL)) }
        // ★ 12-17 3초 미션 맨 위 — 떨어진 포인트 줍기(스위치 꺼짐 = 칸 없음).
        info.pickup?.let { p ->
            item(key = "pickup") {
                com.muyeon.app.ui.earnloop.pickup.PickupCard(p, ui.pickupBusy, ui.pickupAsk, ui.reminderBusy, anchors, actions.onPickup, actions.onPickupReminder, onAllOn = actions.onPickupAllOn)
            }
            item(key = "pickup.gap") { Spacer(Modifier.height(Dimensions.spacingM)) }
        }
        info.attendance?.let { a ->
            item(key = "attendance") {
                AttendanceCard(a, ui.attending, ui.stampPop, anchors, actions.onAttend, actions.onStampShown, Modifier.testTag("benefits.attendanceCard"), words = words?.attendance)
            }
            item(key = "attendance.gap") { Spacer(Modifier.height(Dimensions.spacingM)) }
        }
        info.draw?.let { d ->
            item(key = "draw") { DrawCard(d, ui.drawing, anchors, actions.onDraw) }
            item(key = "draw.gap") { Spacer(Modifier.height(Dimensions.spacingM)) }
        }
        // ★ 12-17 출석·뽑기 바로 아래 — 비트 키우기(스위치 꺼짐 = 칸 없음).
        info.beet?.let { b ->
            item(key = "beet") { BeetSection(b, ui, anchors, actions) }
            item(key = "beet.gap") { Spacer(Modifier.height(Dimensions.spacingM)) }
            b.growth?.let {
                item(key = "beet.store") { com.muyeon.app.ui.earnloop.beet.grow.card.BeetStoreCard(actions.beet.onStore) }
                item(key = "beet.store.gap") { Spacer(Modifier.height(Dimensions.spacingM)) }
            }
        }
        items(info.events, key = { "e.${it.code}" }) { e ->
            BenefitEventRow(e, claiming = ui.claiming != null, onConsent = { actions.onConsent(e) }, onClaim = { actions.onClaim(e) }, onGo = actions.onGoStyle)
            HorizontalDivider(Modifier, thickness = 1.dp, color = AppColors.Divider)
        }
        BenefitsRules.sections(info).forEach { sec ->
            when (sec) {
                is BenefitsRules.MissionSection.Group -> {
                    item(key = "g.${sec.group.code}") { MissionGroupHeader(stringResource(MissionLabels.group(sec.group))) }
                    items(sec.missions, key = { "m.${it.code}" }) { m ->
                        val beet = words?.takeIf { m.code == BeetWords.COMMENT }
                        MissionRow(
                            beet?.let { m.copy(title = it.commentTitle, subtitle = it.commentSub) } ?: m, busy = ui.missionBusy != null, anchors = anchors,
                            onGo = { actions.onMissionGo(m) }, onClaim = { actions.onMissionClaim(m) }, goText = beet?.commentGo,
                        )
                    }
                }
                // ★ 12-17 견적 성과(답장 · 예약 확정) — 한 카드로. 부제(예약 확정 안내)는 서버 글 그대로.
                //  ★ 2026-12-19 quote_reply · quote_booked 미션은 서버가 없앴다 — 오지 않으면 카드가 아무것도 그리지 않는다.
                is BenefitsRules.MissionSection.Quote -> item(key = "g.quote") {
                    QuoteOutcomeCard(sec.missions, busy = ui.missionBusy != null, anchors = anchors, onGo = actions.onMissionGo, onClaim = actions.onMissionClaim)
                }
            }
        }
        // ★★ 2026-12-19 '포인트 쓰는 곳' 줄은 모든 유형에서 숨김(사용자 결정) — 서버 showSpend 도 늘 false. 다시 넣지 말 것.
        item(key = "bottom") { Spacer(Modifier.height(Dimensions.spacing3XL)) }
    }
}

/** 비트 키우기 자리 — 서버가 키우는 비트를 주면 새 카드, 아니면(스위치 꺼짐 · 본인 인증 전) 예전 카드. */
@Composable
private fun BeetSection(b: com.muyeon.domain.model.points.BenefitBeet, ui: BenefitsScreenUi, anchors: RewardAnchors, actions: BenefitsContentActions) {
    val growth = b.growth ?: return com.muyeon.app.ui.earnloop.beet.BeetCard(b, ui.beetBusy, ui.beetAnim, anchors, { actions.onBeet(it) }, actions.onBeetAnimDone)
    com.muyeon.app.ui.earnloop.beet.grow.card.BeetGrowthCard(b, growth, ui.beetBusy, ui.beetGrow, ui.beetAnim, anchors, actions.onBeet, actions.beet, actions.onBeetAnimDone)
}

/** 비트를 키우는 동안 다른 줄에 쓰는 글. */
private class BeetWords(val attendance: Pair<String, String>, val commentTitle: String, val commentSub: String, val commentGo: String) { companion object { const val COMMENT = "comment" } }

@Composable
private fun beetWords() = BeetWords(
    stringResource(com.muyeon.app.R.string.beet_grow_attend_title) to stringResource(com.muyeon.app.R.string.beet_grow_attend_sub),
    stringResource(com.muyeon.app.R.string.beet_grow_comment_title), stringResource(com.muyeon.app.R.string.beet_grow_comment_sub), stringResource(com.muyeon.app.R.string.beet_grow_comment_go),
)

/** 묶음 사이 굵은 회색 띠. */
@Composable
private fun SectionGap() {
    HorizontalDivider(thickness = Dimensions.spacingS, color = AppColors.SurfaceMuted)
}

/**
 * ★ 2026-12-16 견적 성과 돌려받기 카드(답장 · 예약 확정) — 미션이 하나도 없으면 아무것도 그리지 않는다(빈 테두리 금지).
 *  ★ 2026-12-19 서버가 quote_* 미션을 없애 지금은 늘 빈 목록 — 옛 응답이 와도 이 카드 하나만 영향을 받게 따로 둔다.
 */
@Composable
private fun QuoteOutcomeCard(
    missions: List<BenefitMission>,
    busy: Boolean,
    anchors: RewardAnchors,
    onGo: (BenefitMission) -> Unit,
    onClaim: (BenefitMission) -> Unit,
) {
    if (missions.isEmpty()) return
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(Dimensions.cardRadius)
    Column(
        Modifier.padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingS).fillMaxWidth()
            .border(1.dp, com.muyeon.app.ui.common.MuyeonTone.OR200, shape).background(AppColors.Surface, shape)
            .testTag("benefits.quoteCard"),
    ) {
        MissionGroupHeader(stringResource(com.muyeon.app.R.string.earn_quote_card))
        missions.forEach { m ->
            MissionRow(m, busy = busy, anchors = anchors, onGo = { onGo(m) }, onClaim = { onClaim(m) })
        }
    }
}
