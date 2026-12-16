package com.muyeon.app.ui.points.purchase

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import com.muyeon.app.ui.common.applyEdgeToEdge
import com.muyeon.app.ui.common.setEdgeContent

/**
 * ★ 2026-12-17 포인트 구매 화면 — 어느 화면에서든 그 위에 한 장(포인트 화면 · 부족 시트 · 혜택 홈).
 *   부족 시트에서 열면 필요 포인트 · 하던 일 이름을 들고 연다. 채우고 [이동] = RESULT_OK(하던 화면이 이어 함).
 *   뒤로 = RESULT_CANCELED. 충전은 했으면 [EXTRA_CHARGED] = true(부른 화면이 보유 숫자를 다시 받음).
 */
class PointPurchaseActivity : ComponentActivity() {
    private var charged = false

    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        applyEdgeToEdge()
        super.onCreate(savedInstanceState)
        charged = savedInstanceState?.getBoolean(EXTRA_CHARGED) ?: false
        setEdgeContent {
            Box(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
                PointPurchaseScreen(
                    onBack = { finishWith(Activity.RESULT_CANCELED) },
                    onContinue = { finishWith(Activity.RESULT_OK) },
                    onCharged = { charged = true },
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(EXTRA_CHARGED, charged)
    }

    private fun finishWith(code: Int) {
        setResult(code, Intent().putExtra(EXTRA_CHARGED, charged))
        finish()
    }

    companion object {
        const val EXTRA_CHARGED = "purchase.charged"

        fun intent(context: Context, required: Long = 0, label: String = ""): Intent =
            Intent(context, PointPurchaseActivity::class.java)
                .putExtra(PointPurchaseViewModel.ARG_REQUIRED, required)
                .putExtra(PointPurchaseViewModel.ARG_LABEL, label)
    }
}

/** 부족 시트 → 구매. 결과 true = 목표를 채우고 [이동]. */
class PurchasePointsContract : ActivityResultContract<com.muyeon.app.ui.benefits.collect.CollectRequest, Boolean>() {
    override fun createIntent(context: Context, input: com.muyeon.app.ui.benefits.collect.CollectRequest): Intent =
        PointPurchaseActivity.intent(context, input.required, input.label)
    override fun parseResult(resultCode: Int, intent: Intent?): Boolean = resultCode == Activity.RESULT_OK
}

/** 포인트 화면 · 혜택 홈 → 구매. 결과 true = 충전했다(보유 숫자 다시 받기). */
class OpenPurchaseContract : ActivityResultContract<Unit, Boolean>() {
    override fun createIntent(context: Context, input: Unit): Intent = PointPurchaseActivity.intent(context)
    override fun parseResult(resultCode: Int, intent: Intent?): Boolean = intent?.getBooleanExtra(PointPurchaseActivity.EXTRA_CHARGED, false) == true
}
