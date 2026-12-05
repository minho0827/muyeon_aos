package com.muyeon.app.ui.chat.community

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.muyeon.app.ui.chat.community.poll.CommunityPollComposeScreen
import com.muyeon.app.ui.chat.community.poll.CommunityPollComposeViewModel
import com.muyeon.app.ui.chat.community.poll.CommunityPollDetailScreen
import com.muyeon.app.ui.chat.community.poll.CommunityPollDetailViewModel
import com.muyeon.app.ui.chat.community.poll.CommunityPollListScreen
import com.muyeon.app.ui.chat.community.poll.CommunityPollListViewModel
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * ★ 2026-12-05 커뮤니티 방 하위 화면(사진 모아보기 · 링크 · 참여자 · 투표 목록/상세/만들기) — ChatActivity NavHost 에 붙인다.
 *  결과는 방 화면 SavedStateHandle 로만 돌려준다(지연·전역 이벤트 없음). 투표가 새로 생기면 서버가 메시지를 방송한다.
 */
object CommunityRoutes {
    const val ROOM = "community/{roomId}?title={title}&muted={muted}"
    /** 투표 상세에서 내 표가 바뀜 — [pollId, 고른 항목…]. 방 화면이 받아 카드의 ✓ 를 고친다. */
    const val KEY_POLL_VOTED = "communityPollVoted"

    fun media(roomId: Int) = "community/$roomId/media"
    fun links(roomId: Int) = "community/$roomId/links"
    fun polls(roomId: Int, owner: Boolean) = "community/$roomId/polls?owner=$owner"
    fun members(roomId: Int, owner: Boolean) = "community/$roomId/members?owner=$owner"
    fun poll(roomId: Int, pollId: Int, owner: Boolean) = "community/$roomId/poll/$pollId?owner=$owner"
    fun pollCompose(roomId: Int) = "community/$roomId/pollCompose"
}

/** 방 화면에서 쓸 이동 콜백 — 연타·중복 이동은 지금 화면이 방일 때만, [guard] 로 한 번. */
fun communityRoomNav(nav: NavHostController, roomId: Int, guard: CommunityTapGuard): CommunityRoomNav {
    fun go(route: String) { if (nav.currentDestination?.route == CommunityRoutes.ROOM && guard.pass()) nav.navigate(route) }
    return CommunityRoomNav(
        onMedia = { go(CommunityRoutes.media(roomId)) },
        onLinks = { go(CommunityRoutes.links(roomId)) },
        onPolls = { owner -> go(CommunityRoutes.polls(roomId, owner)) },
        onMembers = { owner -> go(CommunityRoutes.members(roomId, owner)) },
        onPoll = { id, owner -> go(CommunityRoutes.poll(roomId, id, owner)) },
        onPollCompose = { go(CommunityRoutes.pollCompose(roomId)) },
    )
}

/** 방 화면 쪽 — 투표 상세에서 돌아온 내 표를 받아 반영하고 비운다. */
@Composable
fun CommunityPollResultEffect(entry: NavBackStackEntry, onVoted: (pollId: Int, mine: List<Int>) -> Unit) {
    val handle = entry.savedStateHandle
    val flow = remember(handle) { handle.getStateFlow<IntArray?>(CommunityRoutes.KEY_POLL_VOTED, null) }
    val voted by flow.collectAsState()
    LaunchedEffect(voted) {
        val v = voted ?: return@LaunchedEffect
        if (v.isNotEmpty()) onVoted(v[0], v.drop(1))
        handle[CommunityRoutes.KEY_POLL_VOTED] = null
    }
}

fun NavGraphBuilder.communitySubScreens(nav: NavHostController, onClose: () -> Unit) {
    val back: () -> Unit = { if (!nav.popBackStack()) onClose() }
    fun NavBackStackEntry.roomId() = arguments?.getString("roomId")?.toIntOrNull() ?: 0
    fun NavBackStackEntry.owner() = arguments?.getString("owner") == "true"

    composable("community/{roomId}/media") { e ->
        val rid = e.roomId()
        val vm: CommunityMediaViewModel = koinViewModel(key = "communityMedia-$rid") { parametersOf(rid) }
        CommunityMediaGallery(vm, onBack = back)
    }
    composable("community/{roomId}/links") { e ->
        val rid = e.roomId()
        val vm: CommunityLinksViewModel = koinViewModel(key = "communityLinks-$rid") { parametersOf(rid) }
        CommunityLinksScreen(vm, onBack = back)
    }
    composable(
        "community/{roomId}/members?owner={owner}",
        arguments = listOf(navArgument("owner") { defaultValue = "false" }),
    ) { e ->
        val rid = e.roomId()
        val vm: CommunityMembersViewModel = koinViewModel(key = "communityMembersAll-$rid") { parametersOf(rid) }
        CommunityMembersScreen(vm, amOwner = e.owner(), onBack = back)
    }
    composable(
        "community/{roomId}/polls?owner={owner}",
        arguments = listOf(navArgument("owner") { defaultValue = "false" }),
    ) { e ->
        val rid = e.roomId()
        val vm: CommunityPollListViewModel = koinViewModel(key = "communityPolls-$rid") { parametersOf(rid) }
        val guard = remember { CommunityTapGuard() }
        CommunityPollListScreen(vm, onBack = back, onOpen = { p ->
            if (nav.currentDestination?.route == "community/{roomId}/polls?owner={owner}" && guard.pass()) {
                nav.navigate(CommunityRoutes.poll(rid, p.id, e.owner()))
            }
        })
    }
    composable(
        "community/{roomId}/poll/{pollId}?owner={owner}",
        arguments = listOf(navArgument("owner") { defaultValue = "false" }),
    ) { e ->
        val rid = e.roomId()
        val pid = e.arguments?.getString("pollId")?.toIntOrNull() ?: 0
        val vm: CommunityPollDetailViewModel = koinViewModel(key = "communityPoll-$rid-$pid") { parametersOf(rid, pid) }
        CommunityPollDetailScreen(
            vm, amOwner = e.owner(), onClose = back,
            onVoted = { p ->
                // 방 화면(뒤 어딘가에 있는)으로 내 표를 돌려준다.
                runCatching { nav.getBackStackEntry(CommunityRoutes.ROOM) }.getOrNull()?.savedStateHandle
                    ?.set(CommunityRoutes.KEY_POLL_VOTED, intArrayOf(p.id, *p.myOptionIds.toIntArray()))
            },
        )
    }
    composable("community/{roomId}/pollCompose") { e ->
        val rid = e.roomId()
        val vm: CommunityPollComposeViewModel = koinViewModel(key = "communityPollCompose-$rid") { parametersOf(rid) }
        CommunityPollComposeScreen(vm, onClose = back, onDone = back)
    }
}
