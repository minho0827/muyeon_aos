package com.muyeon.app.ui.ailesson.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.ui.ailesson.AiToast
import com.muyeon.app.ui.ailesson.AiUiState
import com.muyeon.app.ui.ailesson.AiLessonLimits
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.theme.AppFonts

/** 주황 톤온톤 — 상태색(초록·빨강) 쓰지 않는다. */
object AiInk {
    val or50 = Color(0xFFFFF6EF)
    val or100 = Color(0xFFFFEBDC)
    val or200 = Color(0xFFFDD5B8)
    val or300 = Color(0xFFF1A56B)
    val or500 = Color(0xFFF58232)
    val or700 = Color(0xFFC2540F)
    val head = Color(0xFF101116)
    val body = Color(0xFF37383B)
    val sub = Color(0xFF6D6E71)
    val hint = Color(0xFF8E8E8E)
    val line = Color(0xFFEAEAEA)
    val fill = Color(0xFFF7F7F7)
    val off = Color(0xFFD0D0D0)
}

fun aiText(size: Int, weight: FontWeight = FontWeight.Normal, line: Float = 1.4f) =
    androidx.compose.ui.text.TextStyle(fontFamily = AppFonts.Pretendard, fontSize = size.sp, fontWeight = weight, lineHeight = (size * line).sp)

/** 연타 방지 클릭 — 0.6초 안의 두 번째 누름은 버린다. */
fun Modifier.aiClick(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val last = remember { longArrayOf(0L) }
    clickable(enabled = enabled) {
        val now = System.currentTimeMillis()
        if (now - last[0] < 600) return@clickable
        last[0] = now
        onClick()
    }
}

/** 제목줄 — ‹ 또는 ✕ + 제목 + 오른쪽 칸. 앱 아이콘만 쓴다(시스템 아이콘 없음). */
@Composable
fun AiTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    onClose: (() -> Unit)? = null,
    centerTitle: Boolean = false,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Box(Modifier.fillMaxWidth().height(52.dp).background(Color.White)) {
        Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            val action = onBack ?: onClose
            if (action != null) {
                val label = stringResource(if (onBack != null) R.string.ai_lesson_back else R.string.ai_lesson_close)
                Box(Modifier.size(44.dp).aiClick(onClick = action).semantics { contentDescription = label }.testTag("ai.top.back"), Alignment.Center) {
                    Icon(
                        painterResource(if (onBack != null) R.drawable.icon_navigation else R.drawable.ic_web_close), null,
                        tint = AiInk.head, modifier = Modifier.size(24.dp),
                    )
                }
            } else Spacer(Modifier.width(12.dp))
            if (!centerTitle) {
                Text(title, style = aiText(20, FontWeight.Bold), color = AiInk.head, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            } else Spacer(Modifier.weight(1f))
            trailing?.invoke(this)
        }
        if (centerTitle) {
            Text(title, style = aiText(18, FontWeight.SemiBold), color = AiInk.head, modifier = Modifier.align(Alignment.Center))
        }
    }
}

/** 아래 꽉 찬 버튼 — 꺼짐이면 회색. */
@Composable
fun AiPrimaryButton(text: String, enabled: Boolean, tag: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(12.dp))
            .background(if (enabled) AiInk.or500 else AiInk.off)
            .aiClick(enabled) { onClick() }
            .testTag(tag),
        Alignment.Center,
    ) {
        Text(text, style = aiText(16, FontWeight.Bold), color = Color.White, maxLines = 1)
    }
}

/** 외곽선 버튼(같은 줄 버튼은 같은 너비·높이로 — 부르는 쪽이 weight(1f)). */
@Composable
fun AiOutlineButton(text: String, enabled: Boolean, tag: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(52.dp).clip(RoundedCornerShape(12.dp))
            .border(1.dp, if (enabled) AiInk.or300 else AiInk.line, RoundedCornerShape(12.dp))
            .background(Color.White)
            .aiClick(enabled) { onClick() }
            .testTag(tag),
        Alignment.Center,
    ) {
        Text(text, style = aiText(15, FontWeight.SemiBold), color = if (enabled) AiInk.or700 else AiInk.hint, maxLines = 1)
    }
}

/** 아래 고정 줄(흰 바탕 + 윗선). */
@Composable
fun AiBottomBar(content: @Composable RowScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color.White)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(AiInk.line))
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

/** 작은 알약 칩 — on = 검정 채움. */
@Composable
fun AiPill(text: String, on: Boolean, tag: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(36.dp).clip(RoundedCornerShape(18.dp))
            .background(if (on) AiInk.head else Color.White)
            .border(1.dp, if (on) AiInk.head else AiInk.line, RoundedCornerShape(18.dp))
            .aiClick(onClick = onClick)
            .padding(horizontal = 14.dp)
            .testTag(tag),
        Alignment.Center,
    ) {
        Text(text, style = aiText(13, FontWeight.SemiBold), color = if (on) Color.White else AiInk.body, maxLines = 1)
    }
}

/** 배지(인기·새로) · 만듦. */
@Composable
fun AiBadge(text: String, strong: Boolean) {
    Text(
        text, style = aiText(11, FontWeight.Bold), color = if (strong) AiInk.or700 else AiInk.sub,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (strong) AiInk.or100 else AiInk.fill).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
fun AiLoadingView(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().testTag("ai.loading"), Alignment.Center) {
        CircularProgressIndicator(color = AiInk.or500)
    }
}

/** 오류 — 문구 + [다시 시도]. */
@Composable
fun AiErrorView(title: String, error: AiUiState.Error, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(top = 80.dp, start = 20.dp, end = 20.dp).testTag("ai.error"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(painterResource(R.drawable.ic_web_nodata), null, tint = Color.Unspecified, modifier = Modifier.size(48.dp))
        Text(title, style = aiText(18, FontWeight.Medium), color = AiInk.head, textAlign = TextAlign.Center)
        Text(
            error.message ?: stringResource(if (error.offline) R.string.ai_lesson_offline else R.string.ai_lesson_failed),
            style = aiText(14), color = AiInk.sub, textAlign = TextAlign.Center,
        )
        Box(
            Modifier.padding(top = 8.dp).width(140.dp).height(44.dp).clip(RoundedCornerShape(22.dp))
                .border(1.dp, AiInk.or300, RoundedCornerShape(22.dp)).aiClick(onClick = onRetry).testTag("ai.retry"),
            Alignment.Center,
        ) { Text(stringResource(R.string.ai_lesson_retry), style = aiText(14, FontWeight.SemiBold), color = AiInk.or700) }
    }
}

@Composable
fun AiEmptyView(title: String, desc: String?) = EmptyView(title, content = desc)

/** 아래 알림 — 되돌리기는 4초 + [되돌리기]. */
@Composable
fun AiToastHost(toast: AiToast?, onUndo: (com.muyeon.app.ui.ailesson.AiUndo) -> Unit, modifier: Modifier = Modifier, bottomPadding: androidx.compose.ui.unit.Dp = 84.dp) {
    val undoLabel = stringResource(R.string.ai_lesson_undo)
    val text = toast?.let { t -> t.raw ?: stringResource(t.res, *t.args.toTypedArray()) }
    val data = remember(toast?.seq) {
        toast?.let { t ->
            MuyeonToastData(
                seq = t.seq, message = text.orEmpty(),
                actionLabel = t.undo?.let { undoLabel },
                onAction = t.undo?.let { u -> { onUndo(u) } },
                stayMs = if (t.undo != null) AiLessonLimits.UNDO_MS else com.muyeon.app.ui.components.MuyeonToastTimings.STAY_MS,
            )
        }
    }
    MuyeonToastHost(data, modifier, bottomPadding = bottomPadding)
}

/** 회색 자리(템플릿 목록 처음). */
@Composable
fun AiSkeletonList() {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("ai.skeleton")) {
        repeat(5) {
            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Box(Modifier.fillMaxWidth(0.6f).height(13.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFEFEFEF)))
                Box(Modifier.padding(top = 7.dp).fillMaxWidth(0.4f).height(10.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFF5F5F5)))
            }
        }
    }
}

/** 시트 줄 — 아이콘 · 제목 · 설명 · 오른쪽(PACERA 게시물 설정 줄 모양). */
@Composable
fun AiSettingRow(
    icon: Int,
    title: String,
    desc: String,
    descStrong: Boolean = false,
    tag: String,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.aiClick(onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 14.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(painterResource(icon), null, tint = AiInk.sub, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = aiText(16, FontWeight.SemiBold), color = AiInk.head)
            Text(desc, style = aiText(12), color = if (descStrong) AiInk.or700 else AiInk.sub)
        }
        trailing()
    }
}

/** 오른쪽 › (앱 아래 화살표를 돌려 쓴다). */
@Composable
fun AiChevron() {
    Icon(
        painterResource(R.drawable.ic_web_arrow), null, tint = AiInk.hint,
        modifier = Modifier.size(16.dp).rotate(-90f),
    )
}

/** 템플릿 미리 정한 값 한 줄 — "입문 · 성인 · 1:1 · 60분". */
@Composable
fun templateMeta(t: com.muyeon.app.ui.ailesson.LessonTemplate): String =
    listOfNotNull(
        t.level, t.targets.joinToString("·").ifEmpty { null }, t.format,
        stringResource(R.string.ai_lesson_minutes, t.durationMin),
    ).joinToString(" · ")

/** 시트·팝업은 따로 그려지는 창이라 시험용 태그 노출을 그 뿌리에 다시 건다. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
fun Modifier.aiTags(): Modifier = this.semantics { testTagsAsResourceId = true }
