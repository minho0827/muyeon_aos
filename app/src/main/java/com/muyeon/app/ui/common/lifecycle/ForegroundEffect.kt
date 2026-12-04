package com.muyeon.app.ui.common.lifecycle

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ★ 2026-12-04 앱이 앞으로 온 횟수(ProcessLifecycleOwner ON_START).
 *  LifecycleResumeEffect 는 상세에서 돌아올 때도 불려 '앱이 다시 켜짐'과 구분이 안 된다 — 목록 위치를 지키려고 따로 센다.
 */
object AppForeground {
    private val _epoch = MutableStateFlow(0)
    val epoch: StateFlow<Int> get() { attach(); return _epoch }
    private var attached = false
    private fun attach() {
        if (attached) return
        attached = true
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) { _epoch.value += 1 }
        })
    }
}

/**
 * 앱이 백그라운드에서 다시 앞으로 왔을 때만 [onForeground]. 처음 그릴 때·상세에서 돌아와 다시 그릴 때는 부르지 않는다.
 */
@Composable
fun ForegroundEffect(onForeground: () -> Unit) {
    val epoch by AppForeground.epoch.collectAsState()
    val latest = rememberUpdatedState(onForeground)
    var seen by rememberSaveable { mutableIntStateOf(-1) }
    LaunchedEffect(epoch) {
        if (seen != -1 && seen != epoch) latest.value()
        seen = epoch
    }
}
