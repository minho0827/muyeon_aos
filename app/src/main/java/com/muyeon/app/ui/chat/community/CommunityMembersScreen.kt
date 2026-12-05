package com.muyeon.app.ui.chat.community

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind
import com.muyeon.app.ui.components.EmptyView
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * ★ 2026-12-05 전체 참여자(서랍 [참여자 n명 >] · [전체 보기]) — 방장 먼저·그다음 나, 쪽 나눔, 당겨서 새로고침.
 *  방장이면 남의 줄마다 [내보내기](확인 팝업). 내보낸 결과는 이 화면이 다시 읽고, 방 화면은 소켓(community-members-changed)으로 안다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityMembersScreen(vm: CommunityMembersViewModel, amOwner: Boolean, onBack: () -> Unit) {
    LaunchedEffect(Unit) { vm.refresh() }
    var kickTarget by remember { mutableStateOf<CommunityMember?>(null) }
    CommunitySubScreen(stringResource(R.string.community_drawer_members, vm.total ?: vm.members.size), onBack, "community.membersAll") {
        when (val s = vm.state) {
            CommunityUiState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator(Modifier.size(28.dp), color = MuyeonColors.primary, strokeWidth = 2.5.dp)
            }
            CommunityUiState.Empty -> EmptyView(stringResource(R.string.community_members_empty))
            is CommunityUiState.Error -> CommunityErrorView(s.error, vm::retry)
            CommunityUiState.Content -> PullToRefreshBox(vm.refreshing, onRefresh = { vm.refresh(pull = true) }, modifier = Modifier.fillMaxSize()) {
                val list = rememberLazyListState()
                LaunchedEffect(list) {
                    snapshotFlow {
                        val info = list.layoutInfo
                        (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 4
                    }.distinctUntilChanged().collect { near -> if (near) vm.loadMore() }
                }
                LazyColumn(Modifier.fillMaxSize().testTag("community.membersAll.list"), state = list) {
                    items(CommunityMemberOrder.sort(vm.members), key = { it.memberId }) { m ->
                        CommunityMemberLine(m, canKick = amOwner && !m.isOwner && !m.isMe && !vm.kicking) { kickTarget = m }
                    }
                    if (vm.loadingMore || vm.pageFailed) item(key = "footer") { CommunityPageFooter(vm.loadingMore, vm::loadMore) }
                }
            }
        }
    }
    kickTarget?.let { m ->
        CommunityConfirmDialog(
            title = stringResource(R.string.community_kick_title, m.name),
            message = stringResource(R.string.community_kick_desc),
            actions = listOf(
                MuyeonDialogAction(stringResource(R.string.common_cancel), MuyeonDialogKind.CANCEL),
                MuyeonDialogAction(stringResource(R.string.community_kick), MuyeonDialogKind.DESTRUCTIVE) { vm.kick(m) },
            ),
            onDismiss = { kickTarget = null },
        )
    }
}
