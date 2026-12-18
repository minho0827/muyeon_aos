package com.muyeon.app.ui.reqlist.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.reqlist.ReqLabels
import com.muyeon.app.ui.reqlist.ReqPalette
import com.muyeon.app.ui.reqlist.drawReqWave
import com.muyeon.app.ui.reqlist.reqStyle
import com.muyeon.domain.model.reqlist.ReqCardRules
import com.muyeon.domain.model.reqlist.ReqListItem

/** 카드에서 누를 수 있는 것. [onUnhide] 는 숨긴 목록에서만. */
class ReqCardActions(
    val onOpen: (ReqListItem) -> Unit,
    val onSend: (ReqListItem) -> Unit,
    val onHide: (ReqListItem) -> Unit,
    val onUnhide: (ReqListItem) -> Unit,
)

private val CardShadow = Color(0xFF3A2A22)
private val HideBorder = Color(0xFFEFE6DF)
private val GoBorder = Color(0xFFE2D8D0)
private val GoSentBg = Color(0xFFF6F2EF)
private val CellLabel = Color(0xFF9C8E84)
private val CellValue = Color(0xFF101116)
private val RowInk = Color(0xFF3A2A22)
private val Orange = Color(0xFFF58232)
private val OrangeDeep = Color(0xFFC2540F)

/** 전공 색 바탕(135도) + 아래 물결. */
private fun Modifier.reqCover(pal: ReqPalette): Modifier = drawBehind {
    drawRect(pal.brush(size))
    drawReqWave(pal.acc)
}

/** 오늘 마감 / NEW — 둘 다 아니면 자리만 두고 안 보이게(카드 높이가 같게). */
@Composable
private fun badgeText(item: ReqListItem, now: Long): String? = when {
    ReqCardRules.deadline(item.expiresAt, now) == ReqCardRules.Deadline.Today -> stringResource(R.string.reqlist_deadline_today)
    ReqCardRules.isNew(item, now) -> stringResource(R.string.reqlist_new)
    else -> null
}

/** 2열 그리드 카드(기본 · 시안 rl-c4). */
@Composable
fun ReqGridCard(item: ReqListItem, now: Long, hiddenList: Boolean, actions: ReqCardActions, modifier: Modifier = Modifier) {
    val pal = ReqPalette.of(item.categoryId)
    val badge = badgeText(item, now)
    Column(
        modifier
            .alpha(if (hiddenList) .55f else 1f)
            .shadow(3.dp, RoundedCornerShape(14.dp), ambientColor = CardShadow, spotColor = CardShadow.copy(alpha = .5f))
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .clickable(enabled = !hiddenList) { actions.onOpen(item) }
            .testTag("reqlist.card.${item.id}"),
    ) {
        Column(Modifier.fillMaxWidth().height(112.dp).reqCover(pal).padding(horizontal = 10.dp, vertical = 9.dp)) {
            Row(Modifier.fillMaxWidth().height(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    ReqLabels.category(item), style = reqStyle(10f, 800, pal.acc, 1f), maxLines = 1,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = .9f)).padding(horizontal = 7.dp, vertical = 4.dp),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    badge ?: stringResource(R.string.reqlist_new), style = reqStyle(9.5f, 800, OrangeDeep, 1f), maxLines = 1,
                    modifier = Modifier.alpha(if (badge != null) 1f else 0f).clip(RoundedCornerShape(9.dp)).background(Color.White).padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Text(ReqLabels.who(item) ?: ReqLabels.category(item), style = reqStyle(10.5f, 700, ReqPalette.Sub), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                ReqLabels.title(item), style = reqStyle(13.5f, 800, ReqPalette.Ink, 1.28f, -.3f), maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Column(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 9.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            IconLine(R.drawable.ic_req_pin, item.regionLabel ?: "")
            IconLine(R.drawable.ic_req_cal, ReqLabels.days(item) ?: ReqLabels.start(item))
            DeadlineLine(item, now, 10.5f)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (hiddenList) {
                    UnhideButton(item, actions, Modifier.weight(1f).height(32.dp))
                } else {
                    HideButton(item, actions, 32.dp)
                    GoButton(item, actions, short = true, modifier = Modifier.weight(1f).height(32.dp), fontSize = 11.5f)
                }
            }
        }
    }
}

/** 압축 줄(시안 rl-c2) — 왼쪽 전공 칸 56 · 가운데 세 줄 · 오른쪽 시간 · 마감 · 숨기기. */
@Composable
fun ReqCompactCard(item: ReqListItem, now: Long, hiddenList: Boolean, actions: ReqCardActions, modifier: Modifier = Modifier) {
    val pal = ReqPalette.of(item.categoryId)
    Row(
        modifier
            .alpha(if (hiddenList) .55f else 1f)
            .shadow(2.dp, RoundedCornerShape(14.dp), ambientColor = CardShadow, spotColor = CardShadow.copy(alpha = .4f))
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .clickable(enabled = !hiddenList) { actions.onOpen(item) }
            .padding(10.dp)
            .testTag("reqlist.card.${item.id}"),
        horizontalArrangement = Arrangement.spacedBy(11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).reqCover(pal), contentAlignment = Alignment.Center) {
            Text(ReqLabels.category(item), style = reqStyle(13f, 900, pal.acc, 1.1f, -.4f), textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(4.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(ReqLabels.title(item), style = reqStyle(13.5f, 800, CellValue, 1.35f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(ReqLabels.category(item), ReqLabels.who(item)).joinToString(" · "),
                style = reqStyle(11.5f, 500, Color(0xFF6E5E55), 1.4f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp),
            )
            Text(
                listOfNotNull(item.regionLabel, ReqLabels.days(item)).joinToString(" · "),
                style = reqStyle(11.5f, 500, Color(0xFF6E5E55), 1.4f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp),
            )
            Row(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val tag = if (item.isAcademy) item.payLabel else ReqLabels.formats(item)
                tag?.let { Tag(it) }
                Tag(stringResource(R.string.reqlist_sent_tag), Modifier.alpha(if (item.mySent) 1f else 0f))
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(ReqLabels.ago(item, now) ?: "", style = reqStyle(10.5f, 600, Color(0xFF8E8E8E), 1.5f), maxLines = 1)
            Text(ReqLabels.deadline(item, now) ?: "", style = reqStyle(11f, 800, OrangeDeep, 1.5f), maxLines = 1)
            Spacer(Modifier.height(6.dp))
            if (hiddenList) UnhideButton(item, actions, Modifier.width(72.dp).height(28.dp), 11f)
            else HideButton(item, actions, 28.dp, 15.dp)
        }
    }
}

/** 큰 카드(시안 rl-c1) — 위 색 칸 · 세 칸 · 아래 [숨기기][견적 보내기]. */
@Composable
fun ReqLargeCard(item: ReqListItem, now: Long, hiddenList: Boolean, actions: ReqCardActions, modifier: Modifier = Modifier) {
    val pal = ReqPalette.of(item.categoryId)
    val badge = badgeText(item, now)
    val today = ReqCardRules.deadline(item.expiresAt, now) == ReqCardRules.Deadline.Today
    Column(
        modifier
            .alpha(if (hiddenList) .55f else 1f)
            .shadow(5.dp, RoundedCornerShape(18.dp), ambientColor = CardShadow, spotColor = CardShadow.copy(alpha = .5f))
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .clickable(enabled = !hiddenList) { actions.onOpen(item) }
            .testTag("reqlist.card.${item.id}"),
    ) {
        Box(Modifier.fillMaxWidth().heightIn(min = 118.dp).reqCover(pal)) {
            Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)) {
                Text(
                    listOfNotNull(ReqLabels.category(item), ReqLabels.ago(item, now)).joinToString(" · "),
                    style = reqStyle(10.5f, 800, pal.acc, 1f), maxLines = 1,
                    modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = .92f)).padding(horizontal = 8.dp, vertical = 5.dp),
                )
                Spacer(Modifier.height(12.dp))
                Text(ReqLabels.who(item) ?: "", style = reqStyle(11.5f, 700, ReqPalette.Sub), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    ReqLabels.title(item), style = reqStyle(17f, 800, ReqPalette.Ink, 1.3f, -.4f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Row(
                Modifier.align(Alignment.TopEnd).padding(12.dp).alpha(if (badge != null) 1f else 0f)
                    .shadow(2.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp))
                    .background(if (today) RowInk else Color.White).padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val c = if (today) Color(0xFFFFD3A8) else OrangeDeep
                Box(Modifier.size(6.dp).clip(CircleShape).background(c))
                Text(badge ?: stringResource(R.string.reqlist_new), style = reqStyle(10.5f, 800, c, 1f))
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)) {
            Cell(R.drawable.ic_req_pin, ReqLabels.method(item), item.regionLabel ?: "", first = true)
            Cell(R.drawable.ic_req_cal, stringResource(R.string.reqlist_cell_days), ReqLabels.days(item) ?: ReqLabels.start(item))
            if (item.isAcademy) Cell(R.drawable.ic_req_won, stringResource(R.string.reqlist_cell_pay), item.payLabel ?: "")
            else Cell(R.drawable.ic_req_people, stringResource(R.string.reqlist_cell_format), ReqLabels.formats(item) ?: "")
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                listOfNotNull(ReqLabels.start(item), ReqLabels.deadline(item, now)).joinToString(" · "),
                style = reqStyle(11.5f, 600, Color(0xFF6E5E55)), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (hiddenList) UnhideButton(item, actions, Modifier.width(96.dp).height(34.dp))
                else {
                    HideButton(item, actions, 34.dp)
                    GoButton(item, actions, short = false, modifier = Modifier.width(96.dp).height(34.dp), fontSize = 12f)
                }
            }
        }
    }
}

@Composable
private fun RowScope.Cell(icon: Int, label: String, value: String, first: Boolean = false) {
    Column(
        Modifier.weight(1f)
            .drawBehind { if (!first) drawLine(Color(0xFFF1ECE8), androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(0f, size.height), 1.dp.toPx()) }
            .padding(horizontal = 6.dp),
    ) {
        Icon(painterResource(icon), null, tint = Color.Unspecified, modifier = Modifier.size(16.dp))
        Spacer(Modifier.height(5.dp))
        Text(label, style = reqStyle(10f, 600, CellLabel, 1.2f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = reqStyle(12f, 700, CellValue, 1.35f), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun IconLine(icon: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(painterResource(icon), null, tint = Color.Unspecified, modifier = Modifier.size(13.dp))
        Text(text, style = reqStyle(11f, 600, RowInk, 1.3f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** "바로 시작 · 마감 D-n"(마감만 진한 주황). */
@Composable
private fun DeadlineLine(item: ReqListItem, now: Long, size: Float) {
    val start = ReqLabels.start(item)
    val dd = ReqLabels.deadline(item, now)
    Text(
        buildAnnotatedString {
            append(start)
            if (dd != null) {
                append(" · ")
                withStyle(SpanStyle(color = OrangeDeep, fontWeight = FontWeight(800))) { append(dd) }
            }
        },
        style = reqStyle(size, 600, ReqPalette.Muted, 1.3f), maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun Tag(text: String, modifier: Modifier = Modifier) {
    Text(
        text, style = reqStyle(10f, 600, Color(0xFF6E5E55), 1f), maxLines = 1,
        modifier = modifier.clip(RoundedCornerShape(5.dp)).background(Color(0xFFF6F4F2)).padding(horizontal = 6.dp, vertical = 4.dp),
    )
}

/** 눈 가림 버튼 — 정사각(같은 줄 버튼과 같은 높이). */
@Composable
private fun HideButton(item: ReqListItem, actions: ReqCardActions, size: Dp, icon: Dp = 18.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(if (size < 30.dp) 8.dp else 10.dp))
            .border(1.dp, HideBorder, RoundedCornerShape(if (size < 30.dp) 8.dp else 10.dp))
            .background(Color.White)
            .clickable { actions.onHide(item) }
            .testTag("reqlist.hide.${item.id}"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(R.drawable.ic_req_eye_off), stringResource(R.string.reqlist_hide_cd), tint = Color.Unspecified, modifier = Modifier.size(icon))
    }
}

/** [견적 보내기] / [보낸 견적] — 흰 버튼(시안 마지막 결정). */
@Composable
private fun GoButton(item: ReqListItem, actions: ReqCardActions, short: Boolean, modifier: Modifier, fontSize: Float) {
    val sent = item.mySent
    Box(
        modifier.clip(RoundedCornerShape(10.dp))
            .border(1.dp, GoBorder, RoundedCornerShape(10.dp))
            .background(if (sent) GoSentBg else Color.White)
            .clickable { actions.onSend(item) }
            .testTag("reqlist.go.${item.id}"),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(if (!sent) R.string.reqlist_send else if (short) R.string.reqlist_sent_short else R.string.reqlist_sent_view),
            style = reqStyle(fontSize, 800, if (sent) ReqPalette.Sub else ReqPalette.Ink, 1f), maxLines = 1,
        )
    }
}

@Composable
private fun UnhideButton(item: ReqListItem, actions: ReqCardActions, modifier: Modifier, fontSize: Float = 12f) {
    Box(
        modifier.clip(RoundedCornerShape(10.dp)).border(1.5.dp, Orange, RoundedCornerShape(10.dp)).background(Color.White)
            .clickable { actions.onUnhide(item) }
            .testTag("reqlist.unhide.${item.id}"),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.reqlist_unhide), style = reqStyle(fontSize, 800, OrangeDeep, 1f), maxLines = 1)
    }
}
