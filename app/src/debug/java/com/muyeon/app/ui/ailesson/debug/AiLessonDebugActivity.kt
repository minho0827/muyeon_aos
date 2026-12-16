package com.muyeon.app.ui.ailesson.debug

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import com.muyeon.app.ui.ailesson.PrefsAiLessonDraftStore
import com.muyeon.app.ui.common.applyEdgeToEdge
import com.muyeon.app.ui.common.setEdgeContent
import com.muyeon.app.ui.lesson.LessonManageScreen
import com.muyeon.app.ui.lesson.LessonProductApi
import com.muyeon.app.utils.TokenManager

/**
 * ★ 2026-12-16 디버그 빌드 전용 — 운영 서버 없이 '내 레슨'(진짜 LessonManageScreen) + AI 레슨 만들기 전체를 가짜 서버(AiLessonStub)로 연다.
 *
 *   adb shell am start -S -n com.muyeon.app/.ui.ailesson.debug.AiLessonDebugActivity
 *     --es templates ok         ok | empty | off
 *     --es templatesFail none   none | error | network (내 레슨 버튼 판단 다음 요청부터 failTimes 번)
 *     --es draftFail none       none | error | network
 *     --ei failTimes 1
 *     --el draftDelay 0
 *     --ez reward true          등록 응답 reward {points:300} / null
 *     --ez long false           소개 12줄
 *     --ez keepDraft false      임시 저장 글 남기기(기본은 지우고 시작)
 *
 *   요청 기록: adb logcat -s AiLessonStub
 */
class AiLessonDebugActivity : ComponentActivity() {
    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        applyEdgeToEdge()
        super.onCreate(savedInstanceState)
        AiLessonStub.install()
        if (savedInstanceState == null) {
            AiLessonStub.reset()
            AiLessonStub.config = AiLessonStub.Config(
                templates = intent.getStringExtra("templates") ?: "ok",
                templatesFail = intent.getStringExtra("templatesFail") ?: "none",
                failTimes = intent.getIntExtra("failTimes", 1),
                draftFail = intent.getStringExtra("draftFail") ?: "none",
                draftDelayMs = intent.getLongExtra("draftDelay", 0),
                reward = intent.getBooleanExtra("reward", true),
                longBody = intent.getBooleanExtra("long", false),
            )
            if (!intent.getBooleanExtra("keepDraft", false)) PrefsAiLessonDraftStore(this).clear()
        }
        setEdgeContent {
            val api = remember { LessonProductApi(TokenManager.getAccessToken(this)) }
            Box(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
                LessonManageScreen(
                    api = api,
                    onClose = { finish() },
                    onCreate = { Toast.makeText(this@AiLessonDebugActivity, "direct-create", Toast.LENGTH_SHORT).show() },
                    onEdit = {},
                    onSlots = {},
                )
            }
        }
    }
}
