package com.muyeon.app.ui.benefits

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.components.BenefitConsentSheet
import com.muyeon.app.ui.benefits.components.BenefitsContent
import com.muyeon.app.ui.benefits.components.BenefitsLabels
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
    viewModel: BenefitsViewModel = koinViewModel(),
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val goStyle by rememberUpdatedState(onStyle)
    var toast by remember { mutableStateOf<MuyeonToastData?>(null) }
    var seq by remember { mutableLongStateOf(0L) }
    BackHandler(onBack = onBack)
    LaunchedEffect(returned) {
        if (returned) {
            viewModel.reloadQuietly()
            onReturnHandled()
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { e ->
            when (e) {
                BenefitsEvent.OpenStyle -> goStyle()
                is BenefitsEvent.Toast -> {
                    val text = when (val t = e.toast) {
                        is BenefitsToast.Claimed -> context.getString(R.string.benefits_claimed, PointsFormat.number(t.amount))
                        BenefitsToast.BudgetOut -> context.getString(R.string.benefits_budget_out)
                        is BenefitsToast.Ineligible -> context.getString(BenefitsLabels.reason(t.reason))
                        BenefitsToast.Closed -> context.getString(R.string.benefits_event_closed)
                        is BenefitsToast.Failed -> t.message
                    }
                    toast = MuyeonToastData(++seq, text)
                }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(AppColors.Surface).navigationBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            MainTopBar(title = stringResource(R.string.benefits_title), primary = false, onBack = onBack)
            PullToRefreshBox(isRefreshing = s.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
                when (val c = s.content) {
                    PointsUiState.Loading -> PointsLoading(header = false, rows = 4)
                    is PointsUiState.Content -> BenefitsContent(
                        info = c.data, claiming = s.claiming,
                        onMyPoints = onMyPoints,
                        onConsent = viewModel::openConsent,
                        onClaim = viewModel::claim,
                        onGoStyle = onStyle,
                        onSpend = onLessons,
                    )
                    PointsUiState.Empty -> PointsEmpty(stringResource(R.string.points_disabled))
                    is PointsUiState.Error -> PointsError(stringResource(R.string.benefits_error), c.message, viewModel::load)
                }
            }
        }
        MuyeonToastHost(toast, Modifier.align(Alignment.BottomCenter))
    }
    s.consent?.let { e -> BenefitConsentSheet(e, busy = s.consenting, onAgree = viewModel::agree, onDismiss = viewModel::dismissConsent) }
}
