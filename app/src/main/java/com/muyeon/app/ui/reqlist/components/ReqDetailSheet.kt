package com.muyeon.app.ui.reqlist.components

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.reqlist.ReqLabels
import com.muyeon.app.ui.reqlist.ReqPalette
import com.muyeon.app.ui.reqlist.drawReqWave
import com.muyeon.app.ui.reqlist.points
import com.muyeon.app.ui.reqlist.reqShine
import com.muyeon.app.ui.reqlist.reqStyle
import com.muyeon.domain.model.reqlist.ReqCardRules
import com.muyeon.domain.model.reqlist.ReqListItem

/** 상세 시트 아래 버튼이 할 일. */
enum class ReqDetailAction { SEND, VIEW_SENT, CHARGE }

/**
 * ★ 2026-12-19 누가 보나(요청서 상세 시트 C안) — 몸통은 같고 아래 줄만 바뀐다.
 *   TEACHER [견적 보내기] · GUEST [로그인하고 견적 보내기] · GENERAL [나도 요청하기][강사로 전환하기] · MINE [요청 마감하기][받은 견적 보기].
 */
enum class ReqViewer { TEACHER, GUEST, GENERAL, MINE }

/** 일반 회원 · 비회원 · 내 요청 아래 버튼이 할 일. */
enum class ReqGeneralAction { LOGIN, REQUEST_TOO, SWITCH_TEACHER, CLOSE_REQUEST, VIEW_RECEIVED }

/** 시트를 연 사람 — 내 요청이 먼저, 그다음 비회원 · 레슨 제공 회원 · 일반 회원. */
fun reqViewerOf(isMine: Boolean, loggedIn: Boolean, canProvide: Boolean): ReqViewer = when {
    isMine -> ReqViewer.MINE
    !loggedIn -> ReqViewer.GUEST
    canProvide -> ReqViewer.TEACHER
    else -> ReqViewer.GENERAL
}

/** 아래 줄 상태 — 보냄 · 모자람 · 보낼 수 있음. */
fun reqDetailAction(item: ReqListItem, balance: Long?, cost: Long): ReqDetailAction = when {
    item.mySent -> ReqDetailAction.VIEW_SENT
    balance != null && balance < cost -> ReqDetailAction.CHARGE
    else -> ReqDetailAction.SEND
}

/**
 * ★ 2026-12-18 요청 상세 — 하나뿐인 아래 시트(시안 H안). 카드를 눌러도, 카드의 [견적 보내기]를 눌러도 이 시트.
 *   위 104dp 전공 색 칸 + 물결 + 대각선 진한 막(16%) · 겹친 흰 카드(제목 · 대상 · 숫자 셋 · 남긴 말 · 세 줄) · 아래 78dp 고정 줄.
 *   본문을 20 넘게 내리면 화면 가득 커진다(손잡이를 눌러도).
 */
@Composable
fun ReqDetailSheet(
    item: ReqListItem,
    now: Long,
    balance: Long?,
    cost: Long,
    busy: Boolean,
    onClose: () -> Unit,
    onAction: (ReqDetailAction) -> Unit,
    viewer: ReqViewer = ReqViewer.TEACHER,
    onGeneral: (ReqGeneralAction) -> Unit = {},
    /** 내 요청 — 이미 마감했으면 [요청 마감하기]를 흐리게(자리 유지). */
    closed: Boolean = false,
) {
    val pal = ReqPalette.of(item.categoryId)
    val scroll = rememberScrollState()
    var full by remember(item.id) { mutableStateOf(false) }
    LaunchedEffect(scroll.value) { if (scroll.value > 20) full = true }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val parentH = maxHeight
        val h by animateDpAsState(if (full) parentH - 30.dp else parentH * .72f, tween(300, easing = ReqSheetEasing), label = "detailH")
        Column(
            Modifier.fillMaxWidth().height(h)
                .shadow(12.dp, SheetShape)
                .clip(SheetShape)
                .background(Color.White)
                .clickable(remember { MutableInteractionSource() }, indication = null) { }
                .testTag("reqlist.detail"),
        ) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = 24.dp)) {
                    Hero(pal)
                    Body(item, now, pal, teacher = viewer == ReqViewer.TEACHER)
                }
                // 손잡이 — iOS 시트처럼 색 칸 위에 겹친다(따로 띠를 두지 않는다). 누르면 크게 · 작게.
                Box(
                    Modifier.align(Alignment.TopCenter).size(width = 80.dp, height = 20.dp)
                        .clickable(remember { MutableInteractionSource() }, indication = null) { full = !full },
                    contentAlignment = Alignment.Center,
                ) { Box(Modifier.size(36.dp, 5.dp).clip(RoundedCornerShape(2.5.dp)).background(Color(0x66000000).copy(alpha = .22f))) }
                Box(
                    Modifier.padding(start = 14.dp, top = 14.dp).size(34.dp).clip(CircleShape).background(Color.White.copy(alpha = .9f))
                        .clickable(onClick = onClose).testTag("reqlist.detail.back"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_req_back), stringResource(R.string.reqlist_back), tint = Color.Unspecified, modifier = Modifier.size(16.dp))
                }
            }
            // ★ 12-19 컴포넌트 분리 — 보는 사람마다 따로 만든 아래 줄을 고르기만.
            when (viewer) {
                ReqViewer.TEACHER -> BottomBar(item, pal, balance, cost, busy, onAction)
                ReqViewer.GUEST -> GuestBottomBar(busy, onGeneral)
                ReqViewer.MINE -> MineBottomBar(busy, closed, onGeneral)
                ReqViewer.GENERAL -> MemberBottomBar(busy, onGeneral)
            }
        }
    }
}

@Composable
private fun Hero(pal: ReqPalette) {
    Box(
        Modifier.fillMaxWidth().height(104.dp).drawBehind {
            drawRect(pal.brush(size))
            drawReqWave(pal.acc)
            // 대각선 진한 막 — polygon(62% 0, 100% 0, 100% 100%, 30% 100%) · 글자색 6%(iOS 와 같다).
            val p = Path().apply {
                moveTo(size.width * .62f, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height); lineTo(size.width * .30f, size.height); close()
            }
            drawPath(p, ReqPalette.Ink.copy(alpha = .06f))
        },
    )
}

@Composable
private fun Body(item: ReqListItem, now: Long, pal: ReqPalette, teacher: Boolean = false) {
    Column(
        Modifier.fillMaxWidth().offset(y = (-28).dp)
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(Color.White)
            .padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            ReqLabels.category(item), style = reqStyle(11f, 700, pal.acc, 1f),
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(pal.chipBg).padding(horizontal = 9.dp, vertical = 5.dp),
        )
        Text(
            ReqLabels.title(item), style = reqStyle(23f, 700, Color(0xFF161210), 1.28f), textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 10.dp).testTag("reqlist.detail.title"),
        )
        Text(ReqLabels.whoRegion(item), style = reqStyle(13f, 600, ReqPalette.Sub), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        // 숫자 셋 — 시작 · 마감 · 등록.
        Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp)) {
            Stat(stringResource(if (ReqCardRules.startsSoon(item)) R.string.reqlist_d_now else R.string.reqlist_d_nego), stringResource(R.string.reqlist_d_start), first = true)
            // ★ 12-18 마감 — 날짜만("6/14"). D-n · 오늘 마감은 쓰지 않는다.
            Stat(ReqLabels.deadlineDate(item) ?: "-", stringResource(R.string.reqlist_d_deadline))
            Stat(ReqLabels.ago(item, now) ?: "", stringResource(R.string.reqlist_d_posted))
        }
        // ★ 2026-12-20 이 회원의 견적 확인 — 강사에게만, 요청 내용(남긴 말 · 세 줄) 위.
        if (teacher) com.muyeon.app.ui.quote.respond.components.RequesterConfirmLoader(item.id.toInt(), Modifier.padding(top = 14.dp))
        // 남긴 말 — 없으면 학원은 급여 · 고용 형태, 그 밖은 '남긴 말 없음'.
        val memo = item.memo
            ?: if (item.isAcademy) listOfNotNull(item.payLabel, item.employmentLabel).joinToString(" · ").ifBlank { null } else null
        Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Text(
                "\"" + (memo ?: stringResource(R.string.reqlist_d_memo_none)) + "\"",
                style = reqStyle(12.5f, 500, Color(0xFF5C524B), 1.6f), textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 14.dp).testTag("reqlist.detail.memo"),
            )
            HorizontalDivider(color = Color(0xFFF0EAE5), thickness = 1.dp)
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 6.dp)) {
            // iOS feat 세 줄과 같은 글 — 장소 · 지역 / 요일 시간 · 시작 / 형태(학원은 급여) · 대상(학원은 고용).
            Feat(R.drawable.ic_req_pin, ReqLabels.method(item), ReqLabels.region(item))
            Feat(R.drawable.ic_req_cal, ReqLabels.dayTime(item), ReqLabels.start(item))
            if (item.isAcademy) Feat(R.drawable.ic_req_won, item.payLabel ?: item.employmentLabel ?: ReqLabels.formats(item).orEmpty(), item.employmentLabel)
            else {
                // 서버 형태 글은 이미 '개인 레슨'처럼 '레슨'으로 끝난다 — 두 번 붙이지 않는다(iOS 는 '개인 레슨 레슨'으로 나옴, 보고함).
                val f = ReqLabels.formats(item)
                Feat(R.drawable.ic_req_people, f?.let { ReqLabels.withLesson(it) { b -> stringResource(R.string.reqlist_d_lesson, b) } } ?: stringResource(R.string.reqlist_d_memo_none), ReqLabels.who(item))
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Stat(value: String, label: String, first: Boolean = false) {
    Column(
        Modifier.weight(1f).drawBehind {
            if (!first) drawLine(Color(0xFFEEE7E1), Offset(0f, 0f), Offset(0f, size.height), 1.dp.toPx())
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, style = reqStyle(16f, 700, Color(0xFF101116)), maxLines = 1)
        Text(label, style = reqStyle(10.5f, 600, Color(0xFF8E8E8E)), maxLines = 1)
    }
}

@Composable
private fun Feat(icon: Int, title: String, sub: String?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(painterResource(icon), null, tint = Color.Unspecified, modifier = Modifier.padding(top = 1.dp).size(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = reqStyle(13f, 700, Color(0xFF101116), 1.35f))
            Text(sub ?: "", style = reqStyle(11.5f, 500, Color(0xFF8E8E8E), 1.45f), modifier = Modifier.fadeAlpha(if (sub.isNullOrBlank()) 0f else 1f))
        }
    }
}

/** 아래 78dp 고정 줄 — 왼쪽 두 줄(금액 · 포인트) + 오른쪽 150×48 버튼. */
@Composable
private fun BottomBar(
    item: ReqListItem, pal: ReqPalette, balance: Long?, cost: Long, busy: Boolean, onAction: (ReqDetailAction) -> Unit,
) {
    val action = reqDetailAction(item, balance, cost)
    Column(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding()) {
        HorizontalDivider(color = Color(0xFFEEEEEE), thickness = 1.dp)
        Row(Modifier.fillMaxWidth().height(78.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).testTag("reqlist.detail.cost")) {
                val (title, sub) = when (action) {
                    ReqDetailAction.VIEW_SENT -> stringResource(R.string.reqlist_d_sent_title) to stringResource(R.string.reqlist_d_sent_sub)
                    ReqDetailAction.CHARGE -> stringResource(R.string.reqlist_d_cost, points(cost)) to
                        stringResource(R.string.reqlist_d_short, points(balance ?: 0), points(cost - (balance ?: 0)))
                    ReqDetailAction.SEND -> stringResource(R.string.reqlist_d_cost, points(cost)) to
                        (balance?.let { stringResource(R.string.reqlist_d_balance, points(it), points((it - cost).coerceAtLeast(0))) } ?: "")
                }
                Text(title, style = reqStyle(14f, 700, Color(0xFF101116)), maxLines = 1)
                Text(sub, style = reqStyle(11f, 500, Color(0xFF8E8E8E)), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier.width(150.dp).height(48.dp)
                    .shadow(7.dp, RoundedCornerShape(12.dp), ambientColor = pal.acc.copy(alpha = .3f), spotColor = pal.acc.copy(alpha = .3f))
                    .clip(RoundedCornerShape(12.dp))
                    .background(pal.buttonBrush)
                    .reqShine(enabled = action == ReqDetailAction.SEND && !busy)
                    .fadeAlpha(if (busy) .6f else 1f)
                    .clickable(enabled = !busy) { onAction(action) }
                    .testTag("reqlist.detail.go"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(
                        when (action) {
                            ReqDetailAction.VIEW_SENT -> R.string.reqlist_sent_view
                            ReqDetailAction.CHARGE -> R.string.reqlist_d_charge
                            ReqDetailAction.SEND -> R.string.reqlist_send
                        },
                    ),
                    style = reqStyle(14f, 700, Color.White, 1f), maxLines = 1,
                )
            }
        }
    }
}

/**
 * ★ 2026-12-19 일반 회원 · 비회원 · 내 요청 아래 줄 — 강사 줄과 같은 78 높이 · 안내 한 줄 + 버튼.
 *   두 버튼은 같은 너비 · 높이(48). 색은 주황 하나(전공 색은 강사용 목록에만 — 12-19 색 규칙).
 */
/** 비회원 — [로그인하고 견적 보내기] 하나. */
@Composable
private fun GuestBottomBar(busy: Boolean, onGeneral: (ReqGeneralAction) -> Unit) {
    GeneralBarFrame(R.string.req_general_caption_guest) {
        GeneralButton(R.string.req_general_login, primary = true, enabled = !busy, tag = "reqlist.detail.login", modifier = Modifier.weight(1f)) {
            onGeneral(ReqGeneralAction.LOGIN)
        }
    }
}

/** 내 요청 — [요청 마감하기](마감했으면 흐리게 · 자리 유지) [받은 견적 보기]. */
@Composable
private fun MineBottomBar(busy: Boolean, closed: Boolean, onGeneral: (ReqGeneralAction) -> Unit) {
    GeneralBarFrame(R.string.req_general_caption_mine) {
        GeneralButton(R.string.req_general_close, primary = false, enabled = !busy && !closed, tag = "reqlist.detail.closeReq", modifier = Modifier.weight(1f)) {
            onGeneral(ReqGeneralAction.CLOSE_REQUEST)
        }
        GeneralButton(R.string.req_general_received, primary = true, enabled = !busy, tag = "reqlist.detail.received", modifier = Modifier.weight(1f)) {
            onGeneral(ReqGeneralAction.VIEW_RECEIVED)
        }
    }
}

/** 일반 회원 — [나도 요청하기] [강사로 전환하기]. */
@Composable
private fun MemberBottomBar(busy: Boolean, onGeneral: (ReqGeneralAction) -> Unit) {
    GeneralBarFrame(R.string.req_general_caption_member) {
        GeneralButton(R.string.req_general_request_too, primary = false, enabled = !busy, tag = "reqlist.detail.requestToo", modifier = Modifier.weight(1f)) {
            onGeneral(ReqGeneralAction.REQUEST_TOO)
        }
        GeneralButton(R.string.req_general_switch, primary = true, enabled = !busy, tag = "reqlist.detail.switch", modifier = Modifier.weight(1f)) {
            onGeneral(ReqGeneralAction.SWITCH_TEACHER)
        }
    }
}

/** 아래 줄 틀 — 선 · 안내 한 줄 · 48 높이 버튼 줄. */
@Composable
private fun GeneralBarFrame(caption: Int, buttons: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding()) {
        HorizontalDivider(color = Color(0xFFEEEEEE), thickness = 1.dp)
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(caption),
                style = reqStyle(11.5f, 600, Color(0xFF8E8E8E)), maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("reqlist.detail.caption"),
            )
            Row(Modifier.fillMaxWidth().height(48.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), content = buttons)
        }
    }
}

@Composable
private fun GeneralButton(text: Int, primary: Boolean, enabled: Boolean, tag: String, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.fillMaxSize().clip(shape)
            .background(if (primary) com.muyeon.app.ui.theme.AppColors.Primary else Color.White)
            .then(if (primary) Modifier else Modifier.border(1.dp, Color(0xFFE6DDD6), shape))
            .fadeAlpha(if (enabled) 1f else .4f)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(text), style = reqStyle(14f, 700, if (primary) Color.White else Color(0xFF3A2A22), 1f), maxLines = 1, softWrap = false)
    }
}
