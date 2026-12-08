package com.muyeon.app.ui.style.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.muyeon.app.R
import com.muyeon.app.ui.components.Avatar
import com.muyeon.app.ui.style.StyleFeedHeader
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/*
 * ★ 2026-12-05 3차 스타일 탭 위 바(KREAM 식) — 흰 바탕(상태바 뒤까지) · 왼쪽 알약 검색칸 · 오른쪽 알약 [+ 🔔 내 사진].
 *   검색칸을 누르면 그 자리에서 검색 모드로 바뀐다(새 화면 아님):
 *   검색칸이 오른쪽으로 늘고, 오른쪽 알약은 스프링(약 0.4초, 살짝 넘쳤다 제자리)으로 [취소] 폭까지 줄며
 *   안의 아이콘은 흐려지고(blur · 투명, blur 는 API 31+ 에서만 보이고 아래는 투명만) [취소] 글자가 흐림 → 선명으로 나타난다.
 *   닫을 때(약 0.2초)는 거꾸로. 주황 바탕은 쓰지 않는다(상태바 아이콘은 어두운색).
 */

private val BarHeight = 60.dp
private val PillHeight = 44.dp
// ★ 12-06 [카테고리] 아이콘이 붙어 4칸(40×4 + 여백).
private val ActionsWidth = 172.dp
private val CancelWidth = 64.dp
private val PillBg = AppColors.SurfaceMuted
private val PillBorder = AppColors.DividerStrong
private val BlurMax = 8.dp
private val PointChipMax = 120.dp

@Composable
fun StyleTopBar(
    searchMode: Boolean,
    query: String,
    header: StyleFeedHeader,
    onQuery: (String) -> Unit,
    onSubmit: () -> Unit,
    onOpenSearch: () -> Unit,
    onCancel: () -> Unit,
    onWrite: () -> Unit,
    onBell: () -> Unit,
    onMe: () -> Unit,
    modifier: Modifier = Modifier,
    /** ★ 12-06 쇼핑 카테고리 · 브랜드 화면 열기(맨 앞 아이콘). */
    onShop: () -> Unit = {},
    /** ★ 12-08 포인트 칩(P 동전 + 'nP 받기' 또는 'nP') — null 이면 숨김. 검색 모드에서는 숨긴다. */
    pointChip: com.muyeon.app.ui.benefits.BenefitsChip? = null,
    onPointChip: () -> Unit = {},
) {
    LightStatusBarEffect()
    // 열 때는 스프링(살짝 넘침), 닫을 때는 짧게(0.2초).
    val rightWidth by animateDpAsState(
        if (searchMode) CancelWidth else ActionsWidth,
        animationSpec = if (searchMode) spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow) else tween(200),
        label = "styleBarRight",
    )
    // 아이콘: 열 때 0.15초에 흐려지며 사라짐, 닫을 때 0.05초 뒤 0.1초에 선명. [취소]: 열 때 0.1초 뒤 0.15초에 선명, 닫을 때 바로 사라짐.
    val actionsAlpha by animateFloatAsState(
        if (searchMode) 0f else 1f, if (searchMode) tween(150) else tween(100, delayMillis = 50), label = "styleBarActions",
    )
    val cancelAlpha by animateFloatAsState(
        if (searchMode) 1f else 0f, if (searchMode) tween(150, delayMillis = 100) else tween(80), label = "styleBarCancel",
    )
    Box(modifier.fillMaxWidth().background(AppColors.Surface).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().height(BarHeight).padding(horizontal = Dimensions.gutter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS),
        ) {
            SearchPill(searchMode, query, onQuery, onSubmit, onOpenSearch, Modifier.weight(1f))
            if (pointChip != null && !searchMode) {
                com.muyeon.app.ui.benefits.components.PointCapsule(
                    text = if (pointChip.claimable > 0) stringResource(R.string.benefits_chip_claim, com.muyeon.app.ui.points.PointsFormat.number(pointChip.claimable))
                    else stringResource(R.string.points_amount, com.muyeon.app.ui.points.PointsFormat.number(pointChip.balance)),
                    onClick = onPointChip,
                    // 큰 숫자·큰 글자에서도 검색칸 자리를 남긴다(넘치면 …).
                    modifier = Modifier.widthIn(max = PointChipMax).testTag("style.bar.points"),
                )
            }
            Box(Modifier.width(rightWidth).height(PillHeight).pill()) {
                // 아이콘 묶음 — 검색 모드에서는 누르지 못한다
                Row(
                    Modifier.fillMaxSize().alpha(actionsAlpha).blur(BlurMax * (1f - actionsAlpha)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    if (actionsAlpha > 0.01f) {
                        BarAction(stringResource(R.string.shop_entry), "style.bar.shop", !searchMode, onShop) {
                            Icon(painterResource(R.drawable.ic_shop_category), null, tint = AppColors.TextHead, modifier = Modifier.size(24.dp))
                        }
                        BarAction(stringResource(R.string.style_write_fab), "style.bar.write", !searchMode, onWrite) {
                            Icon(painterResource(R.drawable.ic_add), null, tint = AppColors.TextHead, modifier = Modifier.size(24.dp))
                        }
                        BarAction(stringResource(R.string.home_notifications), "style.bar.bell", !searchMode, onBell) {
                            Icon(painterResource(R.drawable.ic_web_bell), null, tint = AppColors.TextHead, modifier = Modifier.size(24.dp))
                            if (header.unread > 0) Box(
                                Modifier.align(Alignment.TopEnd).offset(x = (-6).dp, y = 6.dp).size(7.dp).background(AppColors.Danger, CircleShape),
                            )
                        }
                        BarAction(
                            stringResource(if (header.loggedIn) R.string.style_my_entry else R.string.style_login_entry),
                            "style.bar.me", !searchMode, onMe,
                        ) { Avatar(header.myImage.takeIf { header.loggedIn }, 30.dp) }
                    }
                }
                if (cancelAlpha > 0.01f) {
                    Box(
                        Modifier.fillMaxSize().alpha(cancelAlpha).blur(BlurMax * (1f - cancelAlpha))
                            .clip(CircleShape).clickable(enabled = searchMode, onClick = onCancel).testTag("style.bar.cancel"),
                        contentAlignment = Alignment.Center,
                    ) { Text(stringResource(R.string.style_search_cancel), style = AppTypography.Body15, color = AppColors.TextHead, maxLines = 1) }
                }
            }
        }
    }
}

/** 흰 유리 느낌 알약 — 아주 연한 회색 바탕 + 얇은 테두리 + 옅은 그림자 + 완전 둥근 모서리. */
private fun Modifier.pill(): Modifier =
    this.shadow(2.dp, CircleShape, ambientColor = AppColors.DividerStrong, spotColor = AppColors.DividerStrong)
        .clip(CircleShape).background(PillBg).border(0.5.dp, PillBorder, CircleShape)

/** 왼쪽 검색칸 — 평소엔 안내 글(누르면 검색 모드), 검색 모드면 입력칸(자동 포커스 · 지우기 x · 키보드 [검색]). */
@Composable
private fun SearchPill(
    searchMode: Boolean,
    query: String,
    onQuery: (String) -> Unit,
    onSubmit: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier,
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    LaunchedEffect(searchMode) {
        if (searchMode) runCatching { focus.requestFocus() } else { focusManager.clearFocus(); keyboard?.hide() }
    }
    val hint = stringResource(R.string.style_search_hint)
    Row(
        modifier.height(PillHeight).pill()
            .then(if (pressed) Modifier.background(AppColors.Surface.copy(alpha = 0.6f)) else Modifier)
            .clickable(interactionSource = interaction, indication = null, enabled = !searchMode, onClick = onOpen)
            .padding(start = 18.dp, end = 6.dp)
            .testTag("style.bar.search"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) Text(hint, style = AppTypography.Body15, color = AppColors.TextHint, maxLines = 1)
            if (searchMode) {
                BasicTextField(
                    value = query,
                    onValueChange = onQuery,
                    singleLine = true,
                    textStyle = AppTypography.Body15.copy(color = AppColors.TextHead),
                    cursorBrush = SolidColor(AppColors.TextHead),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide(); focusManager.clearFocus(); onSubmit() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = hint }.testTag("style.search.input"),
                )
            }
        }
        // 지우기 x 자리는 늘 잡는다(글자가 생겨도 칸이 흔들리지 않게)
        val showClear = searchMode && query.isNotEmpty()
        Box(
            Modifier.size(32.dp).alpha(if (showClear) 1f else 0f).clip(CircleShape)
                .clickable(enabled = showClear) { onQuery(""); runCatching { focus.requestFocus() } }
                .testTag("style.search.clear"),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(R.drawable.ic_web_close), stringResource(R.string.style_search_clear), tint = AppColors.TextSub, modifier = Modifier.size(16.dp)) }
    }
}

@Composable
private fun BarAction(label: String, tag: String, enabled: Boolean, onClick: () -> Unit, content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label }.testTag(tag),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/** 상태바 아이콘을 어두운색으로 — 처음 그릴 때와 화면이 다시 보일 때마다(다른 탭·상세에서 돌아옴) 맞춘다. */
@Composable
private fun LightStatusBarEffect() {
    val view = LocalView.current
    val owner = LocalLifecycleOwner.current
    if (view.isInEditMode) return
    DisposableEffect(owner) {
        fun apply() {
            (view.context as? android.app.Activity)?.window?.let { w ->
                androidx.core.view.WindowCompat.getInsetsController(w, view).isAppearanceLightStatusBars = true
            }
        }
        apply()
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) apply() }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
}
