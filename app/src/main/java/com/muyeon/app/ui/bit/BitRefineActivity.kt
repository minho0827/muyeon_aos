package com.muyeon.app.ui.bit

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.common.applyEdgeToEdge
import com.muyeon.app.ui.common.setEdgeContent
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 2026-12-15 비트 다듬기 화면 — 위저드가 registerForActivityResult([BitRefineContract])로 띄운다.
 *   결과는 Intent extra 하나(FILL · KEEP · DISCARD · DISABLED). ViewModel(Koin) 인자는 Activity extra → SavedStateHandle.
 */
class BitRefineActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        applyEdgeToEdge()
        super.onCreate(savedInstanceState)
        setEdgeContent {
            val vm: BitRefineViewModel = koinViewModel()
            LaunchedEffect(vm) {
                lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    vm.events.collect { e ->
                        when (e) {
                            BitEvent.DailyLimit -> Toast.makeText(this@BitRefineActivity, R.string.bit_daily_limit, Toast.LENGTH_SHORT).show()
                            is BitEvent.Finish -> {
                                setResult(RESULT_OK, BitRefineContract.encode(e.outcome))
                                finish()
                            }
                        }
                    }
                }
            }
            BitRefineScreen(vm)
        }
    }

    override fun finish() {
        super.finish()
        // 네이티브 화면 닫힘 — ResultActivity 와 같은 오른쪽으로 밀려 나감.
        @Suppress("DEPRECATION")
        overridePendingTransition(R.anim.chat_slide_in_from_left, R.anim.chat_slide_out_right)
    }
}
