package com.muyeon.app.ui.reqlist.debug

import android.os.Bundle
import com.muyeon.app.result.ResultActivity
import com.muyeon.app.ui.common.setEdgeContent
import com.muyeon.app.ui.reqlist.ReqListScreen
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 2026-12-18 디버그 빌드 전용 — 로그인 · 서버 없이 '레슨을 찾는 회원' 새 목록을 진짜 화면으로 연다(가짜 서버 [ReqListStub]).
 *
 *   adb shell am start -S -n com.muyeon.app/.ui.reqlist.debug.ReqListDebugActivity
 *     --el balance 1624     내 포인트(200 보다 적으면 [포인트 충전])
 *     --es send fail        견적 보내기 실패(작성 화면이 그대로 남는다)
 *     --ez empty true       빈 목록
 *
 *   요청 기록: adb logcat -s ReqListStub
 */
class ReqListDebugActivity : ResultActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ReqListStub.install()
        if (savedInstanceState == null) {
            ReqListStub.reset(
                ReqListStub.Config(
                    balance = intent.getLongExtra("balance", 1624),
                    send = intent.getStringExtra("send") ?: "ok",
                    empty = intent.getBooleanExtra("empty", false),
                ),
            )
            com.muyeon.app.ui.points.PointCosts.refresh(force = true)
        }
        setEdgeContent { ReqListScreen(viewModel = koinViewModel(), onBack = { finish() }) }
    }
}
