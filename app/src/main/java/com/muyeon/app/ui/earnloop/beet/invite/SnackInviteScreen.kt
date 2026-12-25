package com.muyeon.app.ui.earnloop.beet.invite

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.app.ui.points.components.PointsEmpty
import com.muyeon.app.ui.points.components.PointsError
import com.muyeon.app.ui.points.components.PointsLoading
import com.muyeon.app.ui.theme.AppColors
import org.koin.androidx.compose.koinViewModel

/** ★ 2026-12-26 간식 친구 초대(친구 2명 = 하트 케이크 1개) — 1,000P 친구 초대 · 커피 이벤트와 링크 · 셈이 모두 따로다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SnackInviteScreen(onBack: () -> Unit, viewModel: SnackInviteViewModel = koinViewModel()) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var toast by remember { mutableStateOf<MuyeonToastData?>(null) }
    var seq by remember { mutableLongStateOf(0L) }
    var sharedAt by remember { mutableLongStateOf(0L) }
    BackHandler(onBack = onBack)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResumed() }
    Column(Modifier.fillMaxSize().background(AppColors.Surface).navigationBarsPadding().testTag("snackInvite")) {
        MainTopBar(title = stringResource(R.string.snack_invite_title), primary = false, onBack = onBack)
        Box(Modifier.weight(1f)) {
            PullToRefreshBox(s.refreshing, viewModel::refresh, Modifier.fillMaxSize()) {
                when (val c = s.content) {
                    PointsUiState.Loading -> PointsLoading(rows = 4)
                    is PointsUiState.Content -> SnackInviteContent(c.data)
                    PointsUiState.Empty -> PointsEmpty(stringResource(R.string.snack_invite_off))
                    is PointsUiState.Error -> PointsError(stringResource(R.string.snack_invite_error), c.message, viewModel::load)
                }
            }
            MuyeonToastHost(toast, Modifier.align(androidx.compose.ui.Alignment.BottomCenter))
        }
        s.link?.let { link ->
            SnackInviteBar(
                onShare = {
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (now - sharedAt > SHARE_LOCK_MS) { sharedAt = now; viewModel.onShared(); context.shareLink(link) }
                },
                onCopy = { context.copyLink(link); toast = MuyeonToastData(++seq, context.getString(R.string.snack_invite_copied)) },
            )
        }
    }
}

private fun Context.shareLink(link: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, getString(R.string.snack_invite_message) + "\n" + link)
    runCatching { startActivity(Intent.createChooser(send, getString(R.string.snack_invite_title))) }
}

private fun Context.copyLink(link: String) { runCatching { (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("snack invite", link)) } }

/** 공유 창이 두 번 열리지 않게. */
private const val SHARE_LOCK_MS = 1_000L
