package com.muyeon.app.ui.benefits.collect

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.muyeon.app.navigation.NativeRoutes
import com.muyeon.app.ui.benefits.BenefitsResult
import com.muyeon.app.ui.benefits.BenefitsScreen
import com.muyeon.app.ui.benefits.BenefitsViewModel
import com.muyeon.app.ui.common.applyEdgeToEdge
import com.muyeon.app.ui.common.setEdgeContent
import com.muyeon.app.ui.points.PointsResult
import com.muyeon.app.ui.points.PointsScreen
import com.muyeon.app.webview.NativeActionRouter
import com.muyeon.app.webview.WebViewActivity
import org.json.JSONObject

/**
 * ★ 2026-12-16 포인트 부족 → [포인트 모으기] 로 여는 혜택 화면(하던 화면 위에 한 장 — 어느 화면에서든 같은 길).
 *   목표(필요 포인트 · 하던 일 이름)를 들고 연다. 목표를 채우면 팝업 [이동] → RESULT_OK 로 닫혀 하던 화면(쓰던 내용 그대로)으로.
 *   뒤로가기 · 닫기 = RESULT_CANCELED(하던 화면은 그대로).
 *   미션 [참여]는 이 화면 위에 연다(앱 화면 동작이 있으면 그 화면, 아니면 웹 창) — 셸(MainActivity)을 앞으로 부르면 하던 화면이 닫히므로 부르지 않는다.
 */
class PointsCollectActivity : ComponentActivity() {
    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        applyEdgeToEdge()
        super.onCreate(savedInstanceState)
        val required = intent.getLongExtra(EXTRA_REQUIRED, 0)
        val label = intent.getStringExtra(EXTRA_LABEL).orEmpty()
        setEdgeContent {
            val nav = rememberNavController()
            // 화면 시험(UiAutomator)이 testTag 로 찾게 — AiLessonActivity 와 같다.
            NavHost(nav, startDestination = ROUTE_BENEFITS, modifier = androidx.compose.ui.Modifier.semantics { testTagsAsResourceId = true }) {
                composable(
                    ROUTE_BENEFITS,
                    arguments = listOf(
                        navArgument(BenefitsViewModel.ARG_REQUIRED) { type = NavType.LongType; defaultValue = required },
                        navArgument(BenefitsViewModel.ARG_LABEL) { type = NavType.StringType; defaultValue = label },
                    ),
                ) { entry ->
                    val pointsReturned by entry.savedStateHandle.getStateFlow(PointsResult.KEY_REFRESH, false).collectAsState()
                    val top = { nav.currentBackStackEntry == entry }
                    BenefitsScreen(
                        onBack = { if (top()) finish() },
                        onMyPoints = { if (top()) nav.navigate(ROUTE_POINTS) },
                        onStyle = { if (top()) openPath("/style") },
                        onLessons = { if (top()) openPath("/lessons") },
                        returned = pointsReturned,
                        onReturnHandled = { entry.savedStateHandle[PointsResult.KEY_REFRESH] = false },
                        onOpenPath = { if (top()) openPath(it) },
                        onOpenExternal = { if (top()) openExternal(it) },
                        onContinue = {
                            setResult(Activity.RESULT_OK)
                            finish()
                        },
                    )
                }
                composable(ROUTE_POINTS) { entry ->
                    val benefitsReturned by entry.savedStateHandle.getStateFlow(BenefitsResult.KEY_REFRESH, false).collectAsState()
                    PointsScreen(
                        onBack = {
                            if (nav.currentBackStackEntry == entry) {
                                nav.previousBackStackEntry?.savedStateHandle?.set(PointsResult.KEY_REFRESH, true)
                                nav.popBackStack()
                            }
                        },
                        // '포인트 더 모으기' — 바로 아래가 혜택 화면이라 쌓지 않고 돌아간다.
                        onBenefits = {
                            if (nav.currentBackStackEntry == entry) {
                                nav.previousBackStackEntry?.savedStateHandle?.set(PointsResult.KEY_REFRESH, true)
                                nav.popBackStack()
                            }
                        },
                        returned = benefitsReturned,
                        onReturnHandled = { entry.savedStateHandle[BenefitsResult.KEY_REFRESH] = false },
                    )
                }
            }
        }
    }

    /** 앱 화면 동작(이력서·레슨 만들기 등)이 있으면 그 화면, 아니면 웹 창 — 모두 이 화면 위에 쌓인다. */
    private fun openPath(path: String) {
        val t = NativeRoutes.resolve(path)
        if (t is NativeRoutes.Target.Action && NativeActionRouter.open(this, t.action, JSONObject(t.data))) return
        WebViewActivity.startPath(this, path)
    }

    private fun openExternal(url: String) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    companion object {
        const val EXTRA_REQUIRED = "collect.required"
        const val EXTRA_LABEL = "collect.label"
        private const val ROUTE_BENEFITS = "collect?${BenefitsViewModel.ARG_REQUIRED}={${BenefitsViewModel.ARG_REQUIRED}}&${BenefitsViewModel.ARG_LABEL}={${BenefitsViewModel.ARG_LABEL}}"
        private const val ROUTE_POINTS = "points"

        fun intent(context: Context, required: Long, label: String): Intent =
            Intent(context, PointsCollectActivity::class.java).putExtra(EXTRA_REQUIRED, required).putExtra(EXTRA_LABEL, label)
    }
}

/** 하던 일 이름 + 필요 포인트 → 모으기 화면. 결과 true = 목표를 채우고 [이동]을 눌렀다. */
data class CollectRequest(val required: Long, val label: String)

class CollectPointsContract : ActivityResultContract<CollectRequest, Boolean>() {
    override fun createIntent(context: Context, input: CollectRequest): Intent = PointsCollectActivity.intent(context, input.required, input.label)
    override fun parseResult(resultCode: Int, intent: Intent?): Boolean = resultCode == Activity.RESULT_OK
}
