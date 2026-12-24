package com.muyeon.app.ui.lessonstyle

import android.content.Context
import com.muyeon.app.ui.common.NativeHttp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 레슨 스타일 목록 서버 호출 — 시험에서 가짜로 바꿀 수 있게 나눠 둔다. */
fun interface LessonStyleSource {
    suspend fun load(): Result<String>
}

class LessonStyleApi(context: Context) : LessonStyleSource {
    private val http = NativeHttp(context)
    override suspend fun load(): Result<String> = http.get("/lesson-styles")
}

/** ★ 2026-12-24 앱을 켜 둔 동안 한 번 받아 같이 쓴다. 못 받으면 기본 7개로 두고, 다음에 부를 때 다시 받는다. */
class LessonStyleStore(private val source: LessonStyleSource) {
    private val state = MutableStateFlow(LessonStyleCatalog.FALLBACK)
    private val lock = Mutex()
    val catalog: StateFlow<LessonStyleCatalog> = state.asStateFlow()

    suspend fun load() = lock.withLock {
        if (!state.value.ready) source.load().getOrNull()?.let(LessonStyleCatalog::parse)?.let { state.value = it }
    }
}
