package com.muyeon.app.ui.reqlist.components

import com.muyeon.app.ui.common.fadeAlpha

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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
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
import com.muyeon.domain.model.reqlist.ReqSentState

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

/** 내가 견적을 보낸 카드의 상태 글 — 회원 확인함 · 회원 확인 전 · 견적 보냄(방금 보냄 · 비회원). 안 보냈으면 null. */
@Composable
private fun sentLabel(item: ReqListItem): String? = item.takeIf { it.mySent }?.let {
    stringResource(
        when (it.sentState) {
            ReqSentState.SEEN -> R.string.reqlist_sent_seen
            ReqSentState.UNSEEN -> R.string.reqlist_sent_unseen
            null -> R.string.reqlist_sent_tag
        },
    )
}

/** 카드 태그 — 채용 카드 규칙: 상태 1개(보낸 견적 상태) + 전공 · 형태(학원은 급여) · 시작. */
@Composable
private fun tagsOf(item: ReqListItem): List<String> = listOfNotNull(
    sentLabel(item),
    ReqLabels.category(item),
    if (item.isAcademy) item.payLabel ?: stringResource(R.string.reqlist_pay_nego) else item.formatLabels.firstOrNull(),
    item.whenLabel?.takeIf { !ReqCardRules.startsSoon(item) } ?: ReqLabels.start(item),
)

/**
 * ★ 2026-12-18 오후 "앱 기존 화면과 최대한 비슷하게" — 채용 공고 카드([com.muyeon.app.ui.recruit.components.JobCardView])와 같은 뼈대.
 *   위: 전공 연한 색 + 물결 칸(그리드 79:64 · 큰 카드 2:1) 가운데 "발레 레슨" + 대상, 왼쪽 위 [신규]. ★ 12-18 마감 배지는 넣지 않는다(급해 보여서).
 *   아래 흰 칸: 제목 한 줄 · 📍 지역 · ⏰ 요일 시간 · 복숭아 태그 · [숨기기][견적 보내기](같은 높이).
 *   [showHide] false(홈 가로 줄)면 숨기기 없이 버튼이 꽉 찬다. [label] 은 버튼 글을 바꿀 때(홈 '요청 보기' 등).
 *   ★ 12-18 저녁 iOS ReqJobCard 숫자 그대로 — 사진 칸 글 16/12(큰 카드 20/13) · 사이 4(6) · 좌우 10, 버튼 테두리 연회색 · 글 13.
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
    newIds: Set<Long> = emptySet(),
) {
    val pal = ReqPalette.of(item.categoryId)
    Column(
        modifier
            .fillMaxWidth()
            .fadeAlpha(if (hiddenList) .55f else 1f)
            .clip(CardShape)
            .border(1.dp, AppColors.Divider, CardShape)
            .background(AppColors.Surface)
            .clickable(enabled = !hiddenList) { actions.onOpen(item) }
            .testTag("reqlist.card.${item.id}"),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(if (big) 2f else 79f / 64f).clipToBounds().reqCover(pal)) {
            Column(
                Modifier.align(Alignment.Center).padding(horizontal = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (big) 6.dp else 4.dp),
            ) {
                Text(
                    ReqLabels.thumbTitle(item), style = if (big) AppTypography.Title20 else AppTypography.Section16, color = pal.acc,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                )
                Text(
                    ReqLabels.whoLine(item), style = if (big) AppTypography.Sub13 else AppTypography.Caption12, color = ReqPalette.Sub,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                )
            }
            // [신규] — 자리를 지키고 투명도로만(GONE 금지).
            //   ★ 12-19 바뀔 때는 0.2초에 걸쳐 흐려지거나 나타난다.
            val isNew = ReqCardRules.isNew(item, now, newIds)
            val newAlpha by androidx.compose.animation.core.animateFloatAsState(
                if (isNew) 1f else 0f, androidx.compose.animation.core.tween(200), label = "reqNew",
            )
            JobNewBadge(Modifier.align(Alignment.TopStart).padding(10.dp).fadeAlpha(newAlpha))
        }
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            SlotText(ReqLabels.title(item), AppTypography.CardTitle16, AppColors.TextHead)
            val region = ReqLabels.region(item)
            JobInfoLine("📍 " + if (big) "$region · ${ReqLabels.method(item)}" else region)
            JobInfoLine("⏰ " + ReqLabels.dayTime(item))
            CardTags(tagsOf(item), Modifier.padding(top = 4.dp))
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (hiddenList) {
                    UnhideButton(item, actions, Modifier.weight(1f).height(ButtonH))
                } else {
                    if (showHide) HideButton(item, actions, ButtonH)
                    GoButton(item, actions, label ?: if (item.mySent) stringResource(if (big) R.string.reqlist_sent_view else R.string.reqlist_sent_short) else null, Modifier.weight(1f).height(ButtonH))
                }
            }
        }
    }
}

/**
 * 압축 줄 — 채용 '한 줄 카드'(JobRowCard) 모양: 왼쪽 전공 칸 · 제목 · 대상 · 지역/요일 · 오른쪽 올라온 때 · 숨기기(마감 글 없음).
 *   ★ 12-18 저녁 iOS ReqRowCard 숫자 그대로 — 안쪽 8 · 색 칸 72 · 전공 글 4자 넘으면 13 아니면 14 · 숨기기 32 · 다시 보이기 76×32.
 */
@Composable
fun ReqCompactCard(
    item: ReqListItem, now: Long, hiddenList: Boolean, actions: ReqCardActions, modifier: Modifier = Modifier,
    /** ★ 12-19 일반 회원 · 비회원 목록은 숨기기 없음(자리만 둔다). */
    showHide: Boolean = true,
) {
    val pal = ReqPalette.of(item.categoryId)
    Row(
        modifier
            .fillMaxWidth()
            .fadeAlpha(if (hiddenList) .55f else 1f)
            .clip(CardShape)
            .border(1.dp, AppColors.Divider, CardShape)
            .background(AppColors.Surface)
            .clickable(enabled = !hiddenList) { actions.onOpen(item) }
            .padding(Dimensions.spacingS)
            .testTag("reqlist.card.${item.id}"),
        horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(RowThumb).clip(RoundedCornerShape(Dimensions.imageRadius)).reqCover(pal), contentAlignment = Alignment.Center) {
            val cat = ReqLabels.category(item)
            Text(
                cat, style = if (cat.length > 3) AppTypography.Sub13SemiBold else AppTypography.Body14SemiBold, color = pal.acc,
                textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(4.dp),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS)) {
            Text(ReqLabels.title(item), style = AppTypography.Body14SemiBold, color = AppColors.TextHead, maxLines = 1, overflow = TextOverflow.Ellipsis)
            SlotText(listOfNotNull(sentLabel(item), ReqLabels.whoLine(item)).joinToString(" · "), AppTypography.Sub13, AppColors.TextSub)
            SlotText("${ReqLabels.region(item)} · ${ReqLabels.dayTime(item)}", AppTypography.Sub13, AppColors.TextSub)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS)) {
            SlotText(ReqLabels.ago(item, now), AppTypography.Caption12, AppColors.TextHint)
            // ★ 12-19 오른쪽 아래 칸 — 목록 종류마다 따로 만든 컴포넌트를 고르기만(숨기기 없는 목록은 같은 크기 빈 자리).
            Box(Modifier.padding(top = Dimensions.spacingXS)) {
                when {
                    hiddenList -> UnhideButton(item, actions, Modifier.width(76.dp).height(32.dp))
                    showHide -> HideButton(item, actions, 32.dp)
                    else -> Spacer(Modifier.size(32.dp))
                }
            }
        }
    }
}

private val RowThumb = 72.dp

/** 눈 가림 버튼 — 정사각(같은 줄 버튼과 같은 높이) · 흰 바탕 연회색 테두리 · 아이콘은 칸의 반(iOS ReqHideButton). */
@Composable
private fun HideButton(item: ReqListItem, actions: ReqCardActions, size: Dp) {
    val shape = RoundedCornerShape(BtnRadius)
    Box(
        Modifier.size(size).clip(shape).border(1.dp, AppColors.ChipBorder, shape).background(AppColors.Surface)
            .clickable { actions.onHide(item) }
            .testTag("reqlist.hide.${item.id}"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(R.drawable.ic_req_eye_off), stringResource(R.string.reqlist_hide_cd), tint = Color.Unspecified, modifier = Modifier.size(size / 2))
    }
}

/** [견적 보내기] / [보낸 견적] — 흰 버튼 · 연회색 테두리 · 글 13(보냄은 회색 바탕 · 회색 글). */
@Composable
private fun GoButton(item: ReqListItem, actions: ReqCardActions, label: String?, modifier: Modifier) {
    val sent = item.mySent
    val shape = RoundedCornerShape(BtnRadius)
    Box(
        modifier.clip(shape)
            .border(1.dp, AppColors.ChipBorder, shape)
            .background(if (sent) AppColors.SurfaceMuted else AppColors.Surface)
            .clickable { actions.onSend(item) }
            .testTag("reqlist.go.${item.id}"),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label ?: stringResource(R.string.reqlist_send),
            style = AppTypography.Sub13SemiBold, color = if (sent) AppColors.TextSub else AppColors.TextHead, maxLines = 1,
        )
    }
}

@Composable
private fun UnhideButton(item: ReqListItem, actions: ReqCardActions, modifier: Modifier) {
    val shape = RoundedCornerShape(BtnRadius)
    Box(
        modifier.clip(shape).border(1.dp, AppColors.Primary, shape).background(AppColors.Surface)
            .clickable { actions.onUnhide(item) }
            .testTag("reqlist.unhide.${item.id}"),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.reqlist_unhide), style = AppTypography.Sub13SemiBold, color = AppColors.Primary, maxLines = 1)
    }
}

/** 카드 버튼 모서리(iOS Dimensions.cardButtonRadius). */
private val BtnRadius = 10.dp
