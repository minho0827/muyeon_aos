package com.muyeon.app.ui.reqlist.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.CardTags
import com.muyeon.app.ui.components.SlotText
import com.muyeon.app.ui.recruit.components.JobDeadlineBadge
import com.muyeon.app.ui.recruit.components.JobInfoLine
import com.muyeon.app.ui.recruit.components.JobNewBadge
import com.muyeon.app.ui.reqlist.ReqLabels
import com.muyeon.app.ui.reqlist.ReqPalette
import com.muyeon.app.ui.reqlist.drawReqWave
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.reqlist.ReqCardRules
import com.muyeon.domain.model.reqlist.ReqListItem

/** 카드에서 누를 수 있는 것. [onUnhide] 는 숨긴 목록에서만. */
class ReqCardActions(
    val onOpen: (ReqListItem) -> Unit,
    val onSend: (ReqListItem) -> Unit,
    val onHide: (ReqListItem) -> Unit,
    val onUnhide: (ReqListItem) -> Unit,
)

/** 전공 색 바탕(135도) + 아래 물결 — 채용 카드의 '사진 없을 때 그림' 자리. */
private fun Modifier.reqCover(pal: ReqPalette): Modifier = drawBehind {
    drawRect(pal.brush(size))
    drawReqWave(pal.acc)
}

/** 같은 줄 버튼 높이(숨기기 정사각 · [견적 보내기]) — 고정. */
private val ButtonH = 36.dp
private val CardShape = RoundedCornerShape(Dimensions.cardRadius)

/** 카드 태그 — 채용 카드 규칙: 상태 1개(보냄) + 전공 · 형태(학원은 급여) · 시작. */
@Composable
private fun tagsOf(item: ReqListItem): List<String> = listOfNotNull(
    if (item.mySent) stringResource(R.string.reqlist_sent_tag) else null,
    ReqLabels.category(item),
    if (item.isAcademy) item.payLabel ?: stringResource(R.string.reqlist_pay_nego) else item.formatLabels.firstOrNull(),
    item.whenLabel?.takeIf { !ReqCardRules.startsSoon(item) } ?: ReqLabels.start(item),
)

/**
 * ★ 2026-12-18 오후 "앱 기존 화면과 최대한 비슷하게" — 채용 공고 카드([com.muyeon.app.ui.recruit.components.JobCardView])와 같은 뼈대.
 *   위: 전공 연한 색 + 물결 칸(그리드 79:64 · 큰 카드 2:1) 가운데 "발레 레슨" + 대상, 왼쪽 위 [신규] · 왼쪽 아래 마감 [D-n](채용 배지 그대로).
 *   아래 흰 칸: 제목 한 줄 · 📍 지역 · ⏰ 요일 시간 · 복숭아 태그 · [숨기기][견적 보내기](같은 높이).
 *   [showHide] false(홈 가로 줄)면 숨기기 없이 버튼이 꽉 찬다. [label] 은 버튼 글을 바꿀 때(홈 '요청 보기' 등).
 */
@Composable
fun ReqJobCard(
    item: ReqListItem,
    now: Long,
    big: Boolean,
    hiddenList: Boolean,
    actions: ReqCardActions,
    modifier: Modifier = Modifier,
    showHide: Boolean = true,
    label: String? = null,
) {
    val pal = ReqPalette.of(item.categoryId)
    Column(
        modifier
            .fillMaxWidth()
            .alpha(if (hiddenList) .55f else 1f)
            .clip(CardShape)
            .border(1.dp, AppColors.Divider, CardShape)
            .background(AppColors.Surface)
            .clickable(enabled = !hiddenList) { actions.onOpen(item) }
            .testTag("reqlist.card.${item.id}"),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(if (big) 2f else 79f / 64f).reqCover(pal)) {
            Column(Modifier.align(Alignment.Center).padding(horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    ReqLabels.thumbTitle(item), style = if (big) AppTypography.Title22 else AppTypography.Title18, color = pal.acc,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                )
                Text(
                    ReqLabels.who(item) ?: stringResource(R.string.reqlist_who_any), style = AppTypography.Sub13, color = ReqPalette.Sub,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (ReqCardRules.isNew(item, now)) JobNewBadge(Modifier.align(Alignment.TopStart).padding(10.dp))
            JobDeadlineBadge(ReqLabels.deadlineInfo(item, now), Modifier.align(Alignment.BottomStart).padding(10.dp))
        }
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            SlotText(ReqLabels.title(item), AppTypography.CardTitle16, AppColors.TextHead)
            val region = item.regionLabel ?: stringResource(R.string.reqlist_region_any)
            JobInfoLine("📍 " + if (big) "$region · ${ReqLabels.method(item)}" else region)
            JobInfoLine(ReqLabels.days(item)?.let { "⏰ $it" })
            CardTags(tagsOf(item), Modifier.padding(top = 4.dp))
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (hiddenList) {
                    UnhideButton(item, actions, Modifier.weight(1f).height(ButtonH))
                } else {
                    if (showHide) HideButton(item, actions, ButtonH)
                    GoButton(item, actions, label, Modifier.weight(1f).height(ButtonH))
                }
            }
        }
    }
}

/** 압축 줄 — 채용 '한 줄 카드'(JobRowCard) 모양: 왼쪽 전공 칸 · 제목 · 대상 · 지역/요일 · 오른쪽 올라온 때 · 마감 · 숨기기. */
@Composable
fun ReqCompactCard(item: ReqListItem, now: Long, hiddenList: Boolean, actions: ReqCardActions, modifier: Modifier = Modifier) {
    val pal = ReqPalette.of(item.categoryId)
    Row(
        modifier
            .fillMaxWidth()
            .alpha(if (hiddenList) .55f else 1f)
            .clip(CardShape)
            .border(1.dp, AppColors.Divider, CardShape)
            .background(AppColors.Surface)
            .clickable(enabled = !hiddenList) { actions.onOpen(item) }
            .padding(Dimensions.spacingM)
            .testTag("reqlist.card.${item.id}"),
        horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(Dimensions.imageRadius)).reqCover(pal), contentAlignment = Alignment.Center) {
            Text(ReqLabels.category(item), style = AppTypography.Sub13SemiBold, color = pal.acc, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(4.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS)) {
            Text(ReqLabels.title(item), style = AppTypography.Body14SemiBold, color = AppColors.TextHead, maxLines = 1, overflow = TextOverflow.Ellipsis)
            SlotText(ReqLabels.who(item), AppTypography.Sub13, AppColors.TextSub)
            SlotText(listOfNotNull(item.regionLabel, ReqLabels.days(item)).joinToString(" · "), AppTypography.Sub13, AppColors.TextSub)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS)) {
            SlotText(ReqLabels.ago(item, now), AppTypography.Caption12, AppColors.TextHint)
            val dd = ReqLabels.deadlineInfo(item, now)
            SlotText(ReqLabels.deadline(item, now), AppTypography.Badge12, if (dd?.urgent == true) AppColors.Danger else AppColors.Primary)
            Spacer(Modifier.height(Dimensions.spacingXS))
            if (hiddenList) UnhideButton(item, actions, Modifier.width(84.dp).height(32.dp))
            else HideButton(item, actions, 32.dp, 16.dp)
        }
    }
}

/** 눈 가림 버튼 — 정사각(같은 줄 버튼과 같은 높이) · 채용 화면 외곽선 버튼 색. */
@Composable
private fun HideButton(item: ReqListItem, actions: ReqCardActions, size: Dp, icon: Dp = 18.dp) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.size(size).clip(shape).border(1.dp, AppColors.ButtonOutline, shape).background(AppColors.Surface)
            .clickable { actions.onHide(item) }
            .testTag("reqlist.hide.${item.id}"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(R.drawable.ic_req_eye_off), stringResource(R.string.reqlist_hide_cd), tint = AppColors.TextSub, modifier = Modifier.size(icon))
    }
}

/** [견적 보내기] / [보낸 견적] — 흰 외곽선 버튼(보냄은 회색 바탕). */
@Composable
private fun GoButton(item: ReqListItem, actions: ReqCardActions, label: String?, modifier: Modifier) {
    val sent = item.mySent
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier.clip(shape)
            .border(1.dp, if (sent) AppColors.ChipBorder else AppColors.ButtonOutline, shape)
            .background(if (sent) AppColors.SurfaceMuted else AppColors.Surface)
            .clickable { actions.onSend(item) }
            .testTag("reqlist.go.${item.id}"),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label ?: stringResource(if (sent) R.string.reqlist_sent_short else R.string.reqlist_send),
            style = AppTypography.Body14SemiBold, color = if (sent) AppColors.TextBody else AppColors.TextHead, maxLines = 1,
        )
    }
}

@Composable
private fun UnhideButton(item: ReqListItem, actions: ReqCardActions, modifier: Modifier) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier.clip(shape).border(1.dp, AppColors.Primary, shape).background(AppColors.Surface)
            .clickable { actions.onUnhide(item) }
            .testTag("reqlist.unhide.${item.id}"),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.reqlist_unhide), style = AppTypography.Sub13SemiBold, color = AppColors.Primary, maxLines = 1)
    }
}
