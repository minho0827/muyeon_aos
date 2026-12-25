package com.muyeon.app.ui.earnloop.beet.grow.store

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.MissionTargets
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.app.ui.points.components.PointsEmpty
import com.muyeon.app.ui.points.components.PointsError
import com.muyeon.app.ui.points.components.PointsLoading
import com.muyeon.app.ui.points.shortage.PointShortageHost
import com.muyeon.app.ui.points.shortage.rememberPointShortage
import com.muyeon.app.ui.theme.AppColors
import org.koin.androidx.compose.koinViewModel

/** ★ 2026-12-25 비트 스토어 — 내 간식 · 포인트로 사는 간식(★ 12-26) · 참여하고 받는 간식. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BeetStoreScreen(onBack: () -> Unit, onOpenPath: (String) -> Unit, onOpenExternal: (String) -> Unit, onInvite: () -> Unit, viewModel: BeetStoreViewModel = koinViewModel()) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var toast by remember { mutableStateOf<MuyeonToastData?>(null) }
    var seq by remember { mutableLongStateOf(0L) }
    val shortage = rememberPointShortage(onEnough = viewModel::continueBuying)
    val goInvite by rememberUpdatedState(onInvite)
    BackHandler(onBack = onBack)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResumed() }
    LaunchedEffect(viewModel) { 
        viewModel.events.collect { e ->
            when (e) {
                is BeetStoreEvent.Say -> toast = MuyeonToastData(++seq, context.getString(e.res, *e.args))
                is BeetStoreEvent.Short -> shortage.show(e.shortage)
                BeetStoreEvent.Invite -> goInvite()
            }
        }
    }
    Box(Modifier.fillMaxSize().background(AppColors.SurfaceMuted).navigationBarsPadding().testTag("beet.store")) {
        Column(Modifier.fillMaxSize()) {
            MainTopBar(title = stringResource(R.string.beet_store_title), primary = false, onBack = onBack)
            PullToRefreshBox(s.refreshing, viewModel::refresh, Modifier.fillMaxSize()) {
                when (val c = s.content) {
                    PointsUiState.Loading -> PointsLoading(header = false, rows = 4)
                    is PointsUiState.Content -> BeetStoreContent(c.data, viewModel::buy, viewModel::join)
                    PointsUiState.Empty -> PointsEmpty(stringResource(R.string.beet_store_empty))
                    is PointsUiState.Error -> PointsError(stringResource(R.string.beet_store_error), c.message, viewModel::load)
                }
            }
        }
        MuyeonToastHost(toast, Modifier.align(Alignment.BottomCenter))
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { viewModel.pick(it.toString()) } }
    val open = { path: String -> viewModel.left(); if (MissionTargets.isExternal(path)) onOpenExternal(path) else onOpenPath(path) }
    s.joining?.let { good ->
        val before = remember(good.code) { toast?.seq }
        BeetJoinSheet(
            good, s.picked, s.uploading, toast?.takeIf { it.seq != before },
            BeetJoinActions(
                onOpenApp = s.link?.let { link -> { open(link) } }, onPick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, onUpload = viewModel::upload,
                onClose = { viewModel.closeJoin() },
            ),
        )
    }
    s.buying?.let { pack ->
        val before = remember(pack.id) { toast?.seq }
        BeetBuySheet(pack, s.balance, s.paying, toast?.takeIf { it.seq != before }, onPay = viewModel::pay, onClose = { viewModel.closeBuy() })
    }
    PointShortageHost(shortage, stringResource(R.string.points_feature_beet_snack))
}
