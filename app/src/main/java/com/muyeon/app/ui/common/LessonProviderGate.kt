package com.muyeon.app.ui.common

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.muyeon.app.webview.ActiveRole
import com.muyeon.domain.model.member.TypeFeature

/**
 * ★★ 2026-12-19 레슨 운영 화면 입구 — AI 레슨 · 내 레슨 관리 · 레슨 만들기 · 견적 보내기 · 자동 견적(사용자 결정).
 *
 *   지금 유형이 레슨을 운영할 수 있으면(ActiveRole.canProvideLessons — 서버 capabilities.lessonProvider) 바로 true.
 *   아니면(일반 · 공연팀 · 레슨 안 받는 무용수) 빈 화면 위에 공통 유형 전환 팝업(TypeGate, "강사 유형으로 전환하고 이용")을 띄우고 false.
 *     - 전환 성공 → 화면을 다시 만든다(recreate) — 다시 onCreate 에서 이 검사를 통과해 원래 화면이 열린다.
 *     - 취소 · 유형 추가로 감 · 실패 → 화면을 닫는다.
 *   예전 ActiveRole.allowLessonProvider 는 무용수만 토스트로 막고 일반 · 공연팀은 그냥 들여보냈다(다시 만들지 말 것).
 *
 *   쓰는 법(Activity.onCreate, super 다음): `if (!LessonProviderGate.allow(this)) return`
 *   웹뷰 화면처럼 내용을 갈아 끼우면 안 되는 곳은 쓰지 말고 대상 화면(AiLessonActivity 등)을 열어 그 화면이 막게 한다.
 */
object LessonProviderGate {
    fun allow(activity: ComponentActivity): Boolean {
        if (ActiveRole.canProvideLessons(activity)) return true
        activity.setEdgeContent {
            val gate = rememberTypeGate()
            LaunchedEffect(gate) {
                gate.require(
                    TypeFeature.LESSON_PROVIDE,
                    onLogin = { com.muyeon.app.ui.auth.LoginActivity.start(activity, null); activity.finish() },
                    onCancel = { activity.finish() },
                ) { activity.recreate() }
            }
            Box(Modifier.fillMaxSize().testTag("lessonProviderGate"))
            TypeGateHost(gate)
        }
        return false
    }
}
