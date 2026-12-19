package com.muyeon.app.ui.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.resume.AcademyLessonRequest

/**
 * ★ 2026-12-04 플로팅 버튼 종류 — 일반회원·학원원장은 레슨 요청(종이비행기), 나머지·비회원은 빠른 메뉴(돋보기).
 *  iOS FloatingButtonMode.kind 와 같은 규칙.
 */
object FloatingButtonKind {
    fun isLessonRequester(loggedIn: Boolean, activeType: String?, held: List<String>?): Boolean {
        if (!loggedIn || activeType == null) return false
        // ★ 2026-12-19 유형 문자열을 직접 쓰지 않는다 — ActiveType 상수 · visible(취미 · 공간 = 일반).
        val active = com.muyeon.domain.model.member.ActiveType.visible(activeType)
        if (active == com.muyeon.domain.model.member.ActiveType.GENERAL) return true
        return active == com.muyeon.domain.model.member.ActiveType.ACADEMY && AcademyLessonRequest.isAcademy(active, held)
    }
}

/**
 * ★ 2026-12-05 어느 화면에 어느 플로팅을 띄우나(사용자 결정) — iOS FloatingPlacement 와 같은 규칙.
 *  - 돋보기(빠른 메뉴): MY 화면(/mypage)에서만, 모든 회원·비회원.
 *  - 종이비행기(레슨 요청): 홈(/home)·레슨 목록(/lessons)에서만, 레슨 요청 대상 회원([FloatingButtonKind])만.
 *  - 그 밖의 화면(스타일·공연·채용·공간·상세·네이티브 전체 화면)에는 없다.
 *  경로는 앱 탭 셸이 알리는 MainTab.webPath 와 웹 routeChanged 경로(useTabMenus 의 탭 주소)가 같다.
 */
object FloatingPlacement {
    enum class Kind { NONE, ASSISTANT, LESSON_REQUEST }

    const val HOME = "/home"
    const val LESSONS = "/lessons"
    const val MY = "/mypage"

    /** @param route 탭 셸·웹 화면의 현재 경로(FloatingState.currentRoute). 네이티브 전체 화면이면 null. */
    fun kind(route: String?, loggedIn: Boolean, activeType: String?, held: List<String>?): Kind {
        val path = route?.substringBefore('?')?.substringBefore('#')?.trimEnd('/') ?: return Kind.NONE
        return when (path) {
            MY -> Kind.ASSISTANT
            // ★ 2026-12-19 종이비행기 레슨 요청 버튼은 없앰(사용자 결정) — 홈 · 목록은 화면 안의 [레슨 / 요청] 버튼이 맡는다.
            HOME, LESSONS -> Kind.NONE
            else -> Kind.NONE
        }
    }
}

/**
 * 레슨 요청 플로팅(시안 A2 채운 종이비행기). 탭 = 레슨 요청 · 길게 = 빠른 메뉴 / 이번에는 숨기기.
 *  돋보기 버튼(AssistantFab)과 따로 만든 컴포넌트 — 자리·끌기·빨간 점 규칙은 같다.
 */
@Composable
internal fun LessonRequestFab(
    modifier: Modifier,
    onWeb: Boolean,
    onLessonRequest: () -> Unit,
    onQuickMenu: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    var menu by remember { mutableStateOf(false) }
    // 연타 방지 — 위저드 화면이 뜨기 전 두 번 눌러도 한 번만 연다.
    var lastTap by remember { mutableLongStateOf(0L) }
    val screenDp = with(density) { context.resources.displayMetrics.heightPixels.toDp().value }
    val label = stringResource(R.string.floating_lesson_request)
    val hint = stringResource(R.string.floating_lesson_request_hint)
    Box(
        modifier
            .padding(end = 16.dp)
            .offset { IntOffset(0, -with(density) { AssistantOverlay.bottomFor(onWeb).dp.roundToPx() }) }
            .size(52.dp),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .shadow(6.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White)
                .border(1.5.dp, com.muyeon.app.theme.AppColor.Primary, CircleShape)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = { AssistantOverlay.saveY(context, onWeb) },
                        onVerticalDrag = { change, dy ->
                            change.consume()
                            AssistantOverlay.moveBy(with(density) { dy.toDp().value }, screenDp - 140f, onWeb)
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            val now = System.currentTimeMillis()
                            if (now - lastTap > 800) { lastTap = now; onLessonRequest() }
                        },
                        onLongPress = { menu = true },
                    )
                }
                .semantics { contentDescription = "$label, $hint" }
                .testTag("lessonRequest.floating"),
            contentAlignment = Alignment.Center,
        ) {
            // 색이 있는 그림(흰 접힘선) — 틴트 없이 그대로.
            Image(painterResource(R.drawable.ic_lesson_plane), contentDescription = null, modifier = Modifier.size(26.dp))
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.floating_quick_menu)) }, onClick = { menu = false; onQuickMenu() })
                DropdownMenuItem(text = { Text(stringResource(R.string.floating_hide_once)) }, onClick = { menu = false; AssistantOverlay.hide() })
            }
        }
        // ★ 2026-12-08 빨간 점 없음 — 돋보기에서 가져온 '알림+채팅+견적 합계' 점이 종이비행기(말풍선처럼 보임)에 떠
        //  좋아요 알림을 채팅으로 착각했다(사용자 제보). 채팅은 상단 말풍선, 알림은 상단 종에 점이 있다.
    }
}
