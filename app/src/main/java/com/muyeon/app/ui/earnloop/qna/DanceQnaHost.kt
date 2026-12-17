package com.muyeon.app.ui.earnloop.qna

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * ★ 2026-12-17 무용 질문 묶음(혜택 화면 안) — 목록 → 상세 → 질문 올리기 · 답변 쓰기.
 *   혜택 화면 위에 한 장(앱 셸 Screen.DanceQna)으로 쌓이고, 안쪽 이동은 이 NavHost 가 한다(시스템 뒤로 = 한 칸씩).
 *   결과는 SavedStateHandle 키로 앞 화면에 남긴다(지움 = 그 줄만 빼기 · 바뀜 = 조용히 다시 받기).
 *   나중에 커뮤니티 탭으로 옮기면 이 묶음을 그대로 그 입구에 붙이면 된다.
 */
@Composable
fun DanceQnaHost(onBack: () -> Unit, onOpenPath: (String) -> Unit) {
    val nav = rememberNavController()
    NavHost(nav, startDestination = LIST) {
        composable(LIST) { entry ->
            val vm: DanceQnaListViewModel = koinViewModel()
            val removed by entry.savedStateHandle.getStateFlow(K_REMOVED, 0).collectAsState()
            val changed by entry.savedStateHandle.getStateFlow(K_CHANGED, false).collectAsState()
            LaunchedEffect(removed) { if (removed > 0) { vm.removed(removed); entry.savedStateHandle[K_REMOVED] = 0 } }
            LaunchedEffect(changed) { if (changed) { vm.changed(); entry.savedStateHandle[K_CHANGED] = false } }
            val top = { nav.currentBackStackEntry == entry }
            DanceQnaListScreen(
                vm, onBack = { if (top()) onBack() },
                onOpen = { id -> if (top()) nav.navigate("$DETAIL/$id") },
                onWrite = { if (top()) nav.navigate(WRITE) },
            )
        }
        composable("$DETAIL/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entry ->
            val id = entry.arguments?.getInt("id") ?: 0
            val vm: DanceQnaDetailViewModel = koinViewModel(key = "qna.detail.$id") { parametersOf(id) }
            val answered by entry.savedStateHandle.getStateFlow(K_CHANGED, false).collectAsState()
            LaunchedEffect(answered) { if (answered) { vm.answered(); entry.savedStateHandle[K_CHANGED] = false } }
            val top = { nav.currentBackStackEntry == entry }
            val back = {
                if (top()) {
                    if (vm.changed) nav.previousBackStackEntry?.savedStateHandle?.set(K_CHANGED, true)
                    nav.popBackStack()
                }
            }
            androidx.activity.compose.BackHandler { back() }
            DanceQnaDetailScreen(
                vm, onBack = { back() },
                onAnswer = { if (top()) nav.navigate("$ANSWER/$id") },
                onLessonRequest = { teacherId -> if (top()) onOpenPath("/teachers/$teacherId") },
                onDeleted = { qid -> if (top()) { nav.previousBackStackEntry?.savedStateHandle?.set(K_REMOVED, qid); nav.popBackStack() } },
            )
        }
        composable(WRITE) { entry ->
            val vm: QnaWriteViewModel = koinViewModel(key = "qna.write.q") { parametersOf(QnaWriteTarget(null)) }
            val top = { nav.currentBackStackEntry == entry }
            QnaWriteScreen(
                vm, onClose = { if (top()) nav.popBackStack() },
                onDone = { if (top()) { nav.previousBackStackEntry?.savedStateHandle?.set(K_CHANGED, true); nav.popBackStack() } },
            )
        }
        composable("$ANSWER/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entry ->
            val qid = entry.arguments?.getInt("id") ?: 0
            val vm: QnaWriteViewModel = koinViewModel(key = "qna.write.a$qid") { parametersOf(QnaWriteTarget(qid)) }
            val top = { nav.currentBackStackEntry == entry }
            QnaWriteScreen(
                vm, onClose = { if (top()) nav.popBackStack() },
                onDone = { if (top()) { nav.previousBackStackEntry?.savedStateHandle?.set(K_CHANGED, true); nav.popBackStack() } },
            )
        }
    }
}

private const val LIST = "qna"
private const val DETAIL = "qna/detail"
private const val WRITE = "qna/write"
private const val ANSWER = "qna/answer"
private const val K_REMOVED = "qna.removed"
private const val K_CHANGED = "qna.changed"
