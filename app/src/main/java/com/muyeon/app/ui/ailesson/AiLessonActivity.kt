package com.muyeon.app.ui.ailesson

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.muyeon.app.R
import com.muyeon.app.ui.ailesson.components.AiToastHost
import com.muyeon.app.ui.common.applyEdgeToEdge
import com.muyeon.app.ui.common.nav.MuyeonNav
import com.muyeon.app.ui.common.setEdgeContent
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 2026-12-16 AI 레슨 만들기 — 내 레슨의 [AI 레슨 만들기] → AI로 만들기 에서 연다([AiLessonContract]).
 *   템플릿 → 내 정보 확인 → 만드는 중 → AI 초안 → 새 레슨. 등록되면 받은 포인트를 결과로 돌려주고 닫힌다.
 *   임시 저장 글이 있으면 새 레슨 화면부터 연다.
 */
class AiLessonActivity : ComponentActivity() {

    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        applyEdgeToEdge()
        super.onCreate(savedInstanceState)
        setEdgeContent {
            val vm: AiLessonViewModel = koinViewModel()
            val toast by vm.toast.collectAsStateWithLifecycle()
            LaunchedEffect(vm) {
                lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    vm.events.collect { e ->
                        when (e) {
                            is AiEvent.Created -> {
                                setResult(Activity.RESULT_OK, AiLessonContract.encode(e.rewardPoints))
                                finish()
                            }
                        }
                    }
                }
            }
            val nav = rememberNavController()
            com.muyeon.app.analytics.TrackNavigation("AiLesson", nav)
            fun back() { if (!nav.popBackStack()) finish() }
            Box(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
                NavHost(
                    nav, startDestination = if (vm.resumeCompose) R_COMPOSE else R_TEMPLATES,
                    popEnterTransition = MuyeonNav.popEnter, popExitTransition = MuyeonNav.popExit,
                ) {
                    composable(R_TEMPLATES) {
                        AiLessonTemplateScreen(
                            vm, onBack = { finish() }, onNext = { nav.navigate(R_INFO) { launchSingleTop = true } },
                            onProfile = { AiProfileGate.openProfile(this@AiLessonActivity); finish() },
                        )
                    }
                    composable(R_INFO) {
                        AiLessonInfoScreen(vm, onBack = { back() }, onMake = { nav.navigate(R_GENERATING) { launchSingleTop = true } })
                    }
                    composable(R_GENERATING) {
                        val leave = { vm.cancelGenerate(); back() }
                        BackHandler { leave() }
                        AiLessonGeneratingScreen(vm, onBack = leave, onDone = {
                            nav.navigate(R_DRAFT) { popUpTo(R_GENERATING) { inclusive = true }; launchSingleTop = true }
                        })
                    }
                    composable(R_DRAFT) {
                        AiLessonDraftScreen(
                            vm, onBack = { back() },
                            onRedo = {
                                if (vm.redo()) nav.navigate(R_GENERATING) { popUpTo(R_DRAFT) { inclusive = true }; launchSingleTop = true }
                            },
                            onRegister = { nav.navigate(R_COMPOSE) { launchSingleTop = true } },
                        )
                    }
                    composable(R_COMPOSE) {
                        AiLessonComposeScreen(vm, onLeave = { back() })
                    }
                }
                AiToastHost(toast, onUndo = vm::undo, modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter))
            }
        }
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(R.anim.chat_slide_in_from_left, R.anim.chat_slide_out_right)
    }

    companion object {
        const val R_TEMPLATES = "templates"
        const val R_INFO = "info"
        const val R_GENERATING = "generating"
        const val R_DRAFT = "draft"
        const val R_COMPOSE = "compose"
    }
}

/** 등록 결과 — created = 올렸음, rewardPoints = 받은 포인트(포인트 꺼짐·대상 아님이면 null). */
data class AiLessonResult(val rewardPoints: Int?)

class AiLessonContract : ActivityResultContract<Unit, AiLessonResult?>() {
    override fun createIntent(context: Context, input: Unit): Intent = Intent(context, AiLessonActivity::class.java)

    override fun parseResult(resultCode: Int, intent: Intent?): AiLessonResult? {
        if (resultCode != Activity.RESULT_OK || intent?.getBooleanExtra(EXTRA_CREATED, false) != true) return null
        return AiLessonResult(intent.getIntExtra(EXTRA_REWARD, -1).takeIf { it > 0 })
    }

    companion object {
        private const val EXTRA_CREATED = "aiLesson.created"
        private const val EXTRA_REWARD = "aiLesson.reward"
        fun encode(reward: Int?): Intent = Intent().putExtra(EXTRA_CREATED, true).putExtra(EXTRA_REWARD, reward ?: -1)
    }
}
