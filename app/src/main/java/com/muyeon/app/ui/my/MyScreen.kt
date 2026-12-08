package com.muyeon.app.ui.my

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import kotlinx.coroutines.launch
import androidx.compose.animation.togetherWith
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.common_components.dialog.ContentAlignment
import com.muyeon.app.common_components.dialog.CustomDialog
import com.muyeon.app.navigation.WebPaths
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.main.MainTab
import com.muyeon.app.ui.my.components.GuestMyHome
import com.muyeon.app.ui.my.components.MemberMyHome
import com.muyeon.app.ui.theme.AppColors
import org.koin.androidx.compose.koinViewModel

/**
 * MY 탭 — 웹 pages/muyeon/my/MyHome.js. 비회원이면 [GuestMyHome], 회원이면 [MemberMyHome].
 *
 * @param onNativeAction 기존 앱 화면(NativeActionRouter 표)
 * @param onRoleManage 회원유형 화면(탭 셸이 역할 원문을 받아 연다)
 * @param onOpenCasting 공연팀 '일정' 바로가기 — 캐스팅 화면
 * @param onOpenTab 다른 탭
 * @param onLoggedOut 로그아웃 뒤(탭 셸이 탭 목록·유형을 다시 읽고 홈으로)
 */
@Composable
fun MyScreen(
    isLoggedIn: Boolean,
    onOpenWeb: (String) -> Unit,
    onNativeAction: (String, Map<String, String>) -> Unit,
    onRoleManage: () -> Unit,
    onOpenCasting: () -> Unit,
    onOpenTab: (MainTab) -> Unit,
    /** 커뮤니티(탭이 아니라 MY 안 섹션 — 탭 위 화면으로 연다). */
    onOpenCommunity: () -> Unit,
    /** ★ 2026-12-05 내 스타일(탭 위 화면). */
    onOpenMyStyle: () -> Unit,
    onLoggedOut: () -> Unit,
    /** ★ 2026-12-06 내 브랜드 상품 관리(탭 위 화면). */
    onOpenShopManage: () -> Unit = {},
    /** ★ 2026-12-08 바로가기 '혜택'(탭 위 화면) — 포인트 서버가 켜져 있을 때만 칸이 보인다. */
    onOpenBenefits: () -> Unit = {},
    /** 지금 유형(탭 셸) — 바뀌면(MY 두 번 누르기·유형 시트) 머리글·메뉴를 바로 다시 읽는다. */
    activeType: String = "",
    viewModel: MyViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 대표 지역(홈 위 바에서 옮김) — 웹 /myRegions 에서 고르면 웹 창 닫힐 때 앱으로 맞춰진다(WebViewActivity syncRegionFromWeb).
    val region by org.koin.compose.koinInject<com.muyeon.domain.usecase.region.ObserveActiveRegionUseCase>().invoke().collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    // 탭바 유형이 바뀌면 곧바로 카드를 넘기고(preview), 서버 저장이 끝나면(#번호 바뀜) 메뉴·정보를 다시 읽는다.
    val shellType = activeType.substringBefore('#')
    LaunchedEffect(shellType) { viewModel.preview(shellType) }
    val savedEpoch = activeType.substringAfter('#', "")
    // 관리할 브랜드가 있는지 — MY 를 볼 때마다 다시 본다(브랜드 승인이 바뀌었을 수 있다).
    val shopManage = org.koin.compose.koinInject<com.muyeon.app.ui.shop.manage.ShopManageAccess>()
    val manageBrands by shopManage.brands.collectAsStateWithLifecycle()
    val manageScope = androidx.compose.runtime.rememberCoroutineScope()
    // ★ 2026-12-08 포인트 켜짐(GET /points/me) — MY 를 볼 때마다 다시 본다(서버 스위치가 바뀌었을 수 있다).
    val benefitsAccess = org.koin.compose.koinInject<com.muyeon.app.ui.benefits.BenefitsAccess>()
    val pointsMe by benefitsAccess.me.collectAsStateWithLifecycle()
    // ★ 2026-12-08 친구 초대 이벤트 켜짐(GET /gift-events/friend-invite/info open) — MY 를 볼 때마다 다시 본다(관리자 ON/OFF).
    val friendInviteAccess = org.koin.compose.koinInject<com.muyeon.app.ui.invite.FriendInviteAccess>()
    val friendInviteOpen by friendInviteAccess.visible.collectAsStateWithLifecycle()
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LifecycleResumeEffect(isLoggedIn, savedEpoch) {
        manageScope.launch { shopManage.refresh() }
        if (isLoggedIn) manageScope.launch { benefitsAccess.refreshMe() }
        if (isLoggedIn) manageScope.launch { friendInviteAccess.refresh() }
        viewModel.refresh()
        onPauseOrDispose { }
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { e -> if (e is MyEvent.LoggedOut) onLoggedOut() }
    }

    Column(Modifier.fillMaxSize().background(AppColors.Surface)) {
        MainTopBar(title = stringResource(R.string.tab_my), chat = true)
        if (!isLoggedIn) {
            GuestMyHome(onLogin = { onOpenWeb(WebPaths.login(MainTab.MY.webPath)) }, onOpenPath = onOpenWeb, onOpenCommunity = onOpenCommunity, onOpenSpace = { onOpenTab(MainTab.SPACES) },
                regionName = region?.name, onRegion = { onOpenWeb(WebPaths.MY_REGIONS) })
        } else {
            // ★ 2026-11-08 유형을 바꾸면 MY 가 카드 넘기듯 바뀐다(견적 모아보기 DeckPager 와 같은 느낌 — 사용자 요청):
            //  새 유형 화면이 오른쪽에서 밀려 들어와 위에 올라오고, 이전 화면은 0.9배로 작아지며 뒤로 흐려진다.
            //  각 카드는 자기 상태를 그대로 들고 있어(contentKey = 유형) 나가는 카드가 새 유형 글로 바뀌지 않는다.
            androidx.compose.animation.AnimatedContent(
                targetState = state,
                contentKey = { it.activeType },
                transitionSpec = {
                    val d = 520
                    (androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(d, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { it } +
                        androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(d / 2)))
                        .togetherWith(
                            androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(d), targetScale = 0.9f) +
                                androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(d)) { -it / 6 } +
                                androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(d)),
                        )
                },
                label = "myTypeDeck",
            ) { state ->
            MemberMyHome(
                state = state,
                // ★ 2026-11-14 주황 머리(이름 줄) = 개인정보 관리. 회원유형은 목록 맨 위 '회원유형 변경 / 수정'.
                onHeader = { onOpenWeb(MyMenuBuilder.PROFILE_EDIT_PATH) },
                onMenu = { item ->
                    when {
                        item.bridge == MyActions.MEMBER_TYPE -> onRoleManage()
                        else -> MyActions.of(item.bridge, state.activeType)?.let { onNativeAction(it.action, it.data) }
                            ?: item.path?.let(onOpenWeb)
                    }
                },
                onShortcutCalendar = { onNativeAction("openLessonCalendar", emptyMap()) },
                onShortcutCasting = onOpenCasting,
                onShortcutCommunity = onOpenCommunity,
                onSpaceRent = { onOpenTab(MainTab.SPACES) },
                onMyStyle = onOpenMyStyle,
                shopManage = manageBrands.isNotEmpty(),
                onShopManage = onOpenShopManage,
                benefits = pointsMe?.enabled == true,
                friendInvite = friendInviteOpen,
                // 화면이 맨 위(RESUMED)일 때만 — 두 번 눌러 두 번 쌓이지 않게.
                onBenefits = { if (owner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) onOpenBenefits() },
                regionName = region?.name,
                onRegion = { onOpenWeb(WebPaths.MY_REGIONS) },
                onSettings = { onOpenWeb(WebPaths.SETTINGS) },
                onLogout = { viewModel.askLogout(true) },
            )
            }
        }
    }

    CustomDialog(
        title = stringResource(R.string.my_logout_q), content = null,
        leftButtonText = stringResource(R.string.common_cancel), rightButtonText = stringResource(R.string.my_logout),
        buttonCount = 2, alignment = ContentAlignment.Middle,
        onDismiss = { viewModel.askLogout(false) }, onLeftButtonClick = { viewModel.askLogout(false) },
        onRightButtonClick = { viewModel.askLogout(false); viewModel.logout() },
        showPopup = state.confirmLogout,
    )
    val pending = state.info?.pending
    CustomDialog(
        title = stringResource(R.string.my_pending_title),
        content = pending?.let { stringResource(R.string.my_pending_body, it.total, MyMenuBuilder.roleLabel(it.roles.firstOrNull()?.role, context::getString)) },
        leftButtonText = stringResource(R.string.my_pending_later), rightButtonText = stringResource(R.string.my_pending_verify),
        buttonCount = 2, alignment = ContentAlignment.Middle,
        onDismiss = viewModel::dismissPendingNotice, onLeftButtonClick = viewModel::dismissPendingNotice,
        onRightButtonClick = {
            viewModel.dismissPendingNotice()
            // 인증하러 가기 — 비공개 공고의 유형 인증(앱 온보딩 인증 화면), 유형을 모르면 내 공고(웹).
            //  강사·무용수는 서류 없이 본인 인증으로 부여 — 그 흐름은 웹(내 공고)이 맡는다(웹 goRoleVerification).
            val role = pending?.roles?.firstOrNull()?.role
            if (role != null && role in com.muyeon.domain.usecase.auth.CompleteRoleOnboardingUseCase.VERIFICATION_REQUIRED_ROLES) onNativeAction("openRoleVerification", mapOf("role" to role)) else onOpenWeb("/myPostings")
        },
        showPopup = state.pendingNotice,
    )
}
