package com.muyeon.app.ui.common.banner

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * ★ 2026-12-05 앱 전체 위 배너(TopBanner) — 영상 분석 수치: 0.15초에 내려와 3.3초 머물고 0.1초에 올라간다. 위로 밀면 바로 닫힌다.
 *   쓰는 곳 두 군데: "○○님에게 보냈어요 [보기]"(쇼핑몰 메시지 보낸 뒤) · 앱 쓰는 중에 온 채팅 푸시(시스템 알림 대신).
 *   상태는 앱에 하나([TopBannerCenter]) — MainActivity·ChatActivity 둘 다 [TopBannerHost] 를 붙이고, 앞에 있는(RESUMED) 화면만 그린다.
 */
data class TopBannerItem(
    val image: String?,
    val name: String,
    val title: String,
    val body: String? = null,
    val actionLabel: String? = null,
    /** 누르거나 [보기] — 이 대화방으로. null 이면 닫기만. */
    val roomId: Int? = null,
    val roomTitle: String? = null,
    val key: Long = System.nanoTime(),
)

object TopBannerTimings {
    const val ENTER_MS = 150
    const val HOLD_MS = 3300L
    const val EXIT_MS = 100

    /** 위로 이만큼(dp) 밀면 닫는다. */
    const val SWIPE_DISMISS_DP = 24

    /** 나타나기 시작한 때부터 올라가기 시작할 때까지. */
    const val VISIBLE_MS: Long = ENTER_MS + HOLD_MS

    /** [shownAt] 에 띄운 배너가 [now] 에 아직 떠 있어야 하는지(올라가는 0.1초 전까지). */
    fun isShowing(shownAt: Long, now: Long): Boolean = now - shownAt in 0 until VISIBLE_MS
}

/** 채팅 푸시를 어디로 보낼지 — 앱 쓰는 중이면 위 배너, 보고 있는 방이면 아무것도, 백그라운드면 시스템 알림. */
object TopBannerRules {
    enum class PushRoute { BANNER, SKIP, SYSTEM }

    fun routeChatPush(foreground: Boolean, isChat: Boolean, roomId: Int?, viewingRoomId: Int?): PushRoute = when {
        !isChat || roomId == null -> PushRoute.SYSTEM
        !foreground -> PushRoute.SYSTEM
        roomId == viewingRoomId -> PushRoute.SKIP
        else -> PushRoute.BANNER
    }
}

object TopBannerCenter {
    private val _current = MutableStateFlow<TopBannerItem?>(null)
    val current: StateFlow<TopBannerItem?> = _current.asStateFlow()

    /** 지금 화면에 떠 있는 1:1 대화방(ChatActivity ActiveRoomEffect). */
    @Volatile var viewingRoomId: Int? = null

    /** 앱이 앞에 있는지(ProcessLifecycleOwner, MainActivity 에서 붙인다). */
    @Volatile var appForeground: Boolean = false

    /** 새 배너는 떠 있던 것을 바로 바꾼다(줄 세우지 않음 — 영상도 하나씩). */
    fun show(item: TopBannerItem) { _current.value = item }

    fun dismiss(key: Long) { if (_current.value?.key == key) _current.value = null }

    private var attached = false

    /** 앱 앞·뒤를 따라간다(한 번만). */
    fun attachProcessLifecycle() {
        if (attached) return
        attached = true
        androidx.lifecycle.ProcessLifecycleOwner.get().lifecycle.addObserver(object : androidx.lifecycle.DefaultLifecycleObserver {
            override fun onStart(owner: androidx.lifecycle.LifecycleOwner) { appForeground = true }
            override fun onStop(owner: androidx.lifecycle.LifecycleOwner) { appForeground = false }
        })
    }
}

/** 배너 [보기] — 대화방을 연다. 대화방은 아래에서 0.2초에 올라온다(영상 19.5~19.7초). */
fun openTopBannerRoom(context: Context, roomId: Int, title: String?) {
    com.muyeon.app.ui.chat.ChatActivity.startRoom(context, roomId, title)
    @Suppress("DEPRECATION")
    context.findActivityOrNull()?.overridePendingTransition(R.anim.shopdm_slide_up_in, R.anim.shopdm_hold)
}

private fun Context.findActivityOrNull(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

/** 화면 맨 위에 붙이는 자리 — Box 안 맨 끝(다른 내용 위)에 둔다. */
@Composable
fun TopBannerHost(modifier: Modifier = Modifier) {
    val item by TopBannerCenter.current.collectAsState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val lifeState by lifecycle.currentStateFlow.collectAsState()
    val resumed = lifeState.isAtLeast(Lifecycle.State.RESUMED)
    // 올라가는 동안에도 내용이 남아 있게 마지막 배너를 붙잡아 둔다.
    var last by remember { mutableStateOf<TopBannerItem?>(null) }
    if (item != null) last = item
    val context = LocalContext.current

    LaunchedEffect(item?.key, resumed) {
        val it = item ?: return@LaunchedEffect
        if (!resumed) return@LaunchedEffect
        delay(TopBannerTimings.VISIBLE_MS)
        TopBannerCenter.dismiss(it.key)
    }

    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            visible = item != null && resumed,
            enter = slideInVertically(tween(TopBannerTimings.ENTER_MS)) { -it } + fadeIn(tween(TopBannerTimings.ENTER_MS)),
            exit = slideOutVertically(tween(TopBannerTimings.EXIT_MS)) { -it } + fadeOut(tween(TopBannerTimings.EXIT_MS)),
        ) {
            last?.let { b ->
                TopBanner(
                    item = b,
                    onAction = {
                        TopBannerCenter.dismiss(b.key)
                        b.roomId?.let { openTopBannerRoom(context, it, b.roomTitle ?: b.name) }
                    },
                    onDismiss = { TopBannerCenter.dismiss(b.key) },
                )
            }
        }
    }
}

/** 배너 한 장 — 반투명 유리 캡슐(사진 · 두 줄 글 · 오른쪽 [보기]). 좌우 여백 12, 모서리 22. */
@Composable
fun TopBanner(item: TopBannerItem, onAction: () -> Unit, onDismiss: () -> Unit) {
    val density = LocalDensity.current
    val dragY = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val shape = RoundedCornerShape(22.dp)
    val dismissPx = with(density) { TopBannerTimings.SWIPE_DISMISS_DP.dp.toPx() }
    val closeLabel = stringResource(R.string.shopdm_banner_close)
    Row(
        Modifier
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .offset { IntOffset(0, dragY.value.roundToInt()) }
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .shadow(10.dp, shape, ambientColor = Color.Black.copy(alpha = 0.18f), spotColor = Color.Black.copy(alpha = 0.18f))
            .clip(shape)
            .background(Color(0xFFF4F4F6).copy(alpha = 0.94f))
            .border(0.5.dp, Color.White.copy(alpha = 0.6f), shape)
            .pointerInput(item.key) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        scope.launch {
                            if (dragY.value < -dismissPx) onDismiss() else dragY.animateTo(0f, tween(120))
                        }
                    },
                    onDragCancel = { scope.launch { dragY.animateTo(0f, tween(120)) } },
                ) { change, amount ->
                    change.consume()
                    // 위로만 따라간다(아래로는 살짝만).
                    scope.launch { dragY.snapTo((dragY.value + amount).coerceAtMost(8f)) }
                }
            }
            .clickable(onClick = onAction)
            .semantics {
                liveRegion = LiveRegionMode.Polite
                customActions = listOf(androidx.compose.ui.semantics.CustomAccessibilityAction(closeLabel) { onDismiss(); true })
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.muyeon.app.ui.quote.QuoteAvatar(item.image, item.name, 40.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.title, fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp,
                color = MuyeonColors.textHead, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            // 두 번째 줄은 비어 있어도 자리를 지킨다(높이가 흔들리지 않게).
            Text(
                item.body.orEmpty().ifEmpty { " " }, fontFamily = customFontFamily, fontSize = 13.sp, lineHeight = 17.sp,
                color = MuyeonColors.textSub, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (item.actionLabel != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                item.actionLabel, fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                color = MuyeonColors.textHead,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onAction).padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

/** 보낸 뒤 배너 — "○○님에게 보냈어요 [보기]". */
fun sentBanner(context: Context, name: String, image: String?, roomId: Int): TopBannerItem = TopBannerItem(
    image = image,
    name = name,
    title = context.getString(R.string.shopdm_sent_banner, name),
    actionLabel = context.getString(R.string.shopdm_banner_view),
    roomId = roomId,
    roomTitle = name,
)

