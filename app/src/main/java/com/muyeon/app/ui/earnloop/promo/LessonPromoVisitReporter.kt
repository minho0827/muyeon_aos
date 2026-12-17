package com.muyeon.app.ui.earnloop.promo

import android.content.Context
import com.muyeon.app.ui.common.NativeHttp
import com.muyeon.app.ui.earnloop.EarnLoopApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-17 내 레슨 홍보 — 로그인한 회원이 홍보 링크(https://muyeon.co.kr/lessons/{번호}?pc={코드})로 들어오면
 *   POST /benefits/lesson-promo/visit { code, lessonId } 를 한 번 알린다(판정 · 중복 막기는 서버, 결과는 화면에 안 보인다).
 *   링크 공유(ShareVisitReporter)와 같은 자리(앱 링크 처리)에서 부른다. 레슨 화면은 막지 않는다.
 */
object LessonPromoVisitReporter {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val LESSON = Regex("^/lessons/(\\d+)/?$")
    private val CODE = Regex("^[A-Za-z0-9_-]{2,32}$")

    /** [path] = 앱 경로(쿼리 없이) · [pc] = 쿼리 pc 값. 모양이 맞고 로그인했을 때만. */
    fun report(context: Context, path: String, pc: String?) {
        val code = pc?.trim()?.takeIf { CODE.matches(it) } ?: return
        val lessonId = LESSON.find(path)?.groupValues?.get(1)?.toIntOrNull() ?: return
        val http = NativeHttp(context)
        if (!http.isLoggedIn) return
        scope.launch { EarnLoopApi(http).promoVisit(code, lessonId) }
    }
}
