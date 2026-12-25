package com.muyeon.app.ui.benefits

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.components.BenefitConsentSheet
import com.muyeon.app.ui.benefits.components.BenefitsContent
import com.muyeon.app.ui.benefits.components.BenefitsContentActions
import com.muyeon.app.ui.benefits.components.BenefitsLabels
import com.muyeon.app.ui.benefits.components.ContinueDialog
import com.muyeon.app.ui.benefits.components.DrawResultSheet
import com.muyeon.app.ui.benefits.components.SnsProofSheet
import com.muyeon.app.ui.benefits.motion.CoinFlyLayer
import com.muyeon.app.ui.benefits.motion.rememberRewardAnchors
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.app.ui.points.components.PointsEmpty
import com.muyeon.app.ui.points.components.PointsError
import com.muyeon.app.ui.points.components.PointsLoading
import com.muyeon.app.ui.theme.AppColors
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 2026-12-08 혜택 화면(PACERA BenefitsView 배치) — 위 바 '혜택' · 내 포인트 줄 · 이벤트 줄 · 포인트 쓰는 곳.
 *   상태 하나로 화면을 고른다: 불러오는 중 / 내용 / 빈 화면(포인트 서비스 준비 중) / 오류+다시 시도. 모두 당겨서 새로 고침.
 *   [returned] = 포인트 화면에서 돌아옴 → 다시 받고 [onReturnHandled].
 *   알림은 앱 공용 아래 알림(MuyeonToastHost).
 *
 * ★ 2026-12-16 2차 — 출석 · 뽑기 · 미션(참여 → [onOpenPath] / 받기 / SNS 인증 시트) · 동전 움직임.
 *   미션 하러 나갔다 돌아오면(ON_RESUME) 조용히 다시 받는다 — 목록 key 가 코드라 스크롤은 그대로.
 *   [onContinue] (포인트 부족에서 온 경우) — 목표를 채우면 팝업 [이동] → 하던 화면으로.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BenefitsScreen(
    onBack: () -> Unit,
    onMyPoints: () -> Unit,
    onStyle: () -> Unit,
    onLessons: () -> Unit,
    returned: Boolean = false,
    onReturnHandled: () -> Unit = {},
    onOpenPath: (String) -> Unit = {},
    onOpenExternal: (String) -> Unit = {},
    onContinue: () -> Unit = {},
    /** ★ 12-25 비트 스토어 화면으로. */
    onBeetStore: () -> Unit = {},
    viewModel: BenefitsViewModel = koinViewModel(),
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val goStyle by rememberUpdatedState(onStyle)
    val goStore by rememberUpdatedState(onBeetStore)
    var toast by remember { mutableStateOf<MuyeonToastData?>(null) }
    var seq by remember { mutableLongStateOf(0L) }
    val anchors = rememberRewardAnchors()
    val listState = rememberLazyListState()
    BackHandler(onBack = onBack)
    LaunchedEffect(returned) {
        if (returned) {
            viewModel.reloadQuietly()
            onReturnHandled()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResumed() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { e ->
            when (e) {
                BenefitsEvent.OpenStyle -> goStyle()
                BenefitsEvent.OpenBeetStore -> goStore()
                is BenefitsEvent.Toast -> {
                    val text = when (val t = e.toast) {
                        is BenefitsToast.Claimed -> context.getString(R.string.benefits_claimed, PointsFormat.number(t.amount))
                        BenefitsToast.BudgetOut -> context.getString(R.string.benefits_budget_out)
                        is BenefitsToast.Ineligible -> context.getString(BenefitsLabels.reason(t.reason))
                        BenefitsToast.Closed -> context.getString(R.string.benefits_event_closed)
                        BenefitsToast.ProofSent -> context.getString(R.string.benefits_sns_sent)
                        is BenefitsToast.Failed -> t.message
                        is BenefitsToast.Say -> t.text
                        is BenefitsToast.Res -> if (t.arg != null) context.getString(t.res, t.arg) else context.getString(t.res)
                    }
                    toast = MuyeonToastData(++seq, text)
                }
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        // ★ 12-18 1안 — 고르면 미리 보기만(올리기는 [확인]). 취소하면 지금 상태 그대로.
        uri?.let { viewModel.pickProof(it.toString()) }
    }
    val cb by rememberUpdatedState(BenefitsCallbacks(onMyPoints, onLessons, onOpenPath, onOpenExternal))
    // ★ 2026-12-17 [포인트 구매] — 충전하고 돌아오면 조용히 다시 받는다.
    val buy = rememberLauncherForActivityResult(com.muyeon.app.ui.points.purchase.OpenPurchaseContract()) { charged ->
        if (charged) viewModel.reloadQuietly()
    }
    val canBuy = com.muyeon.app.ui.points.purchase.rememberPurchaseVisible()
    // ★ 12-18 [알림 모두 켜기] — 안드로이드 13+ 알림 권한이 없으면 먼저 묻는다(거절해도 서버는 켠다).
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.pickupAllOn() }
    val allOn: () -> Unit = {
        val need = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        if (need) notifPerm.launch(android.Manifest.permission.POST_NOTIFICATIONS) else viewModel.pickupAllOn()
    }
    val allOnLatest by rememberUpdatedState(allOn)
    val actions = remember(viewModel, canBuy) {
        BenefitsContentActions(
            onMyPoints = { cb.onMyPoints() },
            onConsent = viewModel::openConsent,
            onClaim = viewModel::claim,
            onGoStyle = { goStyle() },
            onAttend = viewModel::attend,
            onStampShown = viewModel::stampShown,
            onDraw = viewModel::draw,
            onMissionGo = { m ->
                if (viewModel.go(m)) MissionTargets.pathOf(m.go)?.let { p ->
                    when {
                        MissionTargets.isExternal(p) -> cb.onOpenExternal(p)
                        // ★ 12-18 스타일 미션 — 스타일 탭으로 바로(경로를 웹 · 시트로 열지 않는다).
                        p == MissionTargets.STYLE_TAB -> goStyle()
                        else -> cb.onOpenPath(p)
                    }
                }
            },
            onMissionClaim = viewModel::claimMission,
            onBuy = if (canBuy) ({ buy.launch(Unit) }) else null,
            onBeet = { viewModel.beet(it) },
            onBeetAnimDone = viewModel::beetAnimShown,
            beet = com.muyeon.app.ui.earnloop.beet.grow.card.BeetCardActions(
                onGrow = viewModel.beetGrow::grow, onDex = viewModel.beetGrow::openDex, onSnack = viewModel.beetGrow::snack, onFeel = viewModel.beetGrow::feel,
                onStore = { viewModel.leftForSns(); goStore() },
            ),
            onPickup = viewModel::pickup,
            onPickupReminder = viewModel::pickupReminder,
            onPickupAllOn = { allOnLatest() },
        )
    }

    val growth = (s.content as? PointsUiState.Content)?.data?.beet?.growth
    Box(Modifier.fillMaxSize().background(AppColors.Surface).navigationBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            MainTopBar(title = stringResource(R.string.benefits_title), primary = false, onBack = onBack)
            PullToRefreshBox(isRefreshing = s.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
                when (val c = s.content) {
                    PointsUiState.Loading -> PointsLoading(header = false, rows = 4)
                    is PointsUiState.Content -> BenefitsContent(c.data, s, anchors, actions, listState = listState)
                    PointsUiState.Empty -> PointsEmpty(stringResource(R.string.points_disabled))
                    is PointsUiState.Error -> PointsError(stringResource(R.string.benefits_error), c.message, viewModel::load)
                }
            }
        }
        val hearts = s.reward?.from == RewardAnchor.HEARTS
        CoinFlyLayer(s.reward?.id.takeIf { !hearts }, s.reward?.from, anchors, viewModel::rewardShown)
        com.muyeon.app.ui.earnloop.beet.grow.card.BeetHeartFlyLayer(s.reward?.id.takeIf { hearts }, growth?.form, anchors, viewModel::rewardShown)
        MuyeonToastHost(toast, Modifier.align(Alignment.BottomCenter))
    }
    s.consent?.let { e -> BenefitConsentSheet(e, busy = s.consenting, onAgree = viewModel::agree, onDismiss = viewModel::dismissConsent) }
    s.drawSheet?.let { d -> DrawResultSheet(d, viewModel::closeDraw) }
    s.pickupSheet?.let { p -> com.muyeon.app.ui.earnloop.pickup.PickupResultSheet(p, viewModel::closePickup) }
    com.muyeon.app.ui.earnloop.beet.grow.BeetGrowOverlays(s.beetGrow, growth, viewModel.beetGrow)
    s.sns?.let { m ->
        val account = MissionTargets.pathOf(m.go)
        // 시트를 연 뒤 생긴 알림만 시트 안에 다시 띄운다(열 때 남아 있던 알림은 빼고).
        val openSeq = remember(m.code) { toast?.seq }
        SnsProofSheet(
            m, s.snsUploading, s.snsPicked,
            onOpenAccount = account?.let { p -> { viewModel.leftForSns(); if (MissionTargets.isExternal(p)) onOpenExternal(p) else onOpenPath(p) } },
            onPick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onConfirm = viewModel::confirmProof,
            onDismiss = viewModel::dismissSns,
            toast = toast?.takeIf { it.seq != openSeq },
        )
    }
    val goal = s.goal
    if (s.continuePrompt && goal != null) {
        val balance = (s.content as? PointsUiState.Content)?.data?.balance ?: 0
        ContinueDialog(goal, balance, onGo = onContinue, onLater = viewModel::dismissContinue)
    }
}

/** 화면 밖 이동 콜백 묶음 — 줄 동작(remember)이 늘 최신 콜백을 부르게. */
private class BenefitsCallbacks(
    val onMyPoints: () -> Unit,
    val onLessons: () -> Unit,
    val onOpenPath: (String) -> Unit,
    val onOpenExternal: (String) -> Unit,
)
