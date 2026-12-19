package com.muyeon.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.ui.jobposting.power.rememberReduceMotion
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppFonts

/**
 * ★ 2026-12-19 떠 있는 [레슨 / 요청] 버튼 — 숨김 · 보임 판정(화면 밖에서 시험).
 *   내리면 숨김, 조금이라도 올리면 보임, 맨 위 근처(8dp 안)는 늘 보임. 아주 작은 떨림(2dp 이하)은 무시.
 */
class FloatScrollTracker(private val jitterDp: Float = 2f, private val topDp: Float = 8f) {
    var visible: Boolean = true
        private set

    /** @param dyDp 손가락 기준 아닌 목록 기준 이동(+ = 아래 내용이 보이게 내림) · @param offsetFromTopDp 맨 위에서 얼마나 내려왔나(모르면 null). */
    fun onScroll(dyDp: Float, offsetFromTopDp: Float?): Boolean {
        visible = when {
            offsetFromTopDp != null && offsetFromTopDp <= topDp -> true
            dyDp > jitterDp -> false
            dyDp < -jitterDp -> true
            else -> visible
        }
        return visible
    }

    fun reset() { visible = true }
}

/** 목록 스크롤을 지켜보는 상태 — [connection] 을 목록 바깥 그릇의 nestedScroll 에 건다. */
class LessonRequestFloatState(private val density: Float, private val offsetFromTop: () -> Float?) {
    private val tracker = FloatScrollTracker()
    var visible by mutableStateOf(true)
        private set

    val connection = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            // consumed.y < 0 = 내용이 위로 감(아래로 내림).
            if (consumed.y != 0f) visible = tracker.onScroll(-consumed.y / density, offsetFromTop())
            else if (offsetFromTop()?.let { it <= 8f } == true) { tracker.reset(); visible = true }
            return Offset.Zero
        }
    }

    fun show() { tracker.reset(); visible = true }
}

@Composable
fun rememberLessonRequestFloatState(offsetFromTopDp: () -> Float?): LessonRequestFloatState {
    val d = LocalDensity.current.density
    val latest = androidx.compose.runtime.rememberUpdatedState(offsetFromTopDp)
    return remember(d) { LessonRequestFloatState(d) { latest.value() } }
}

/**
 * ★ 2026-12-19 홈 · 레슨 요청 목록의 떠 있는 레슨 요청 카드(사용자 선택 시안 8번 · 아래 띠).
 *   좌우 16 여백 꽉 찬 폭 · 높이 60 · 흰 바탕 · 모서리 14 · 연한 테두리 + 그림자.
 *   왼쪽 "찾는 레슨이 없나요?"(800 14) / "요청하면 강사가 견적"(500 12 회색) · 오른쪽 주황 [요청하기] 80×40.
 *   숨을 때 0.2초 동안 24dp 내려가며 흐려짐(자리 유지 — 그리기만 바뀐다). 동작 줄이기면 바로. 카드 어디를 눌러도 [onClick].
 *   글자 크기는 앱 설정을 따르지 않고 고정(한 줄씩, 자동 축소 없음).
 */
@Composable
fun LessonRequestFloatButton(visible: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val still = rememberReduceMotion()
    val spec = if (still) snap<Float>() else tween(200)
    val a by animateFloatAsState(if (visible) 1f else 0f, spec, label = "lrfAlpha")
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed && !still) 0.98f else 1f, tween(100), label = "lrfPress")
    var last by remember { mutableLongStateOf(0L) }
    val density = LocalDensity.current
    val desc = stringResource(R.string.lesson_request_float_desc)
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(60.dp)
            .graphicsLayer {
                alpha = a
                translationY = (1f - a) * with(density) { 24.dp.toPx() }
                scaleX = scale; scaleY = scale
            }
            .shadow(if (a > 0f) 10.dp else 0.dp, shape)
            .background(AppColors.Surface, shape)
            .border(1.dp, AppColors.ChipBorder, shape)
            .pointerInput(visible) {
                if (!visible) return@pointerInput
                detectTapGestures(
                    onPress = { pressed = true; tryAwaitRelease(); pressed = false },
                    onTap = {
                        val now = System.currentTimeMillis()
                        if (now - last > 800) { last = now; onClick() }
                    },
                )
            }
            .semantics(mergeDescendants = true) { contentDescription = desc; role = Role.Button }
            .testTag("home.lessonRequestFloat")
            .padding(start = 16.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.lesson_request_card_title), maxLines = 1, softWrap = false,
                style = TextStyle(fontFamily = AppFonts.Pretendard, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, lineHeight = 18.sp, color = AppColors.TextHead))
            Text(stringResource(R.string.lesson_request_card_sub), maxLines = 1, softWrap = false,
                style = TextStyle(fontFamily = AppFonts.Pretendard, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, color = AppColors.TextSub))
        }
        Box(
            Modifier.size(width = 80.dp, height = 40.dp).background(AppColors.Primary, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.lesson_request_card_go), maxLines = 1, softWrap = false,
                style = TextStyle(fontFamily = AppFonts.Pretendard, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, lineHeight = 18.sp, color = AppColors.Surface, textAlign = TextAlign.Center))
        }
    }
}
