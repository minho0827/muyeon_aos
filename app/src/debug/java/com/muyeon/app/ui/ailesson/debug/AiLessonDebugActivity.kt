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
 *     --es beet none            none(404) | on | off — ★ 12-17 비트 기본 이미지
 *     --ei picks 2              글쓰기 화면 [사진] 한 번에 붙는 장수(가짜 고르기)
 *     --ez profileReady true    ★ 12-18 false = 프로필 미등록(AI 흐름에 등록 안내 팝업)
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
                beet = intent.getStringExtra("beet") ?: "none",
                profileReady = intent.getBooleanExtra("profileReady", true),
            )
            // ★ 12-17 비트 기본 이미지 — 받아 둔 목록을 버리고 이번 설정으로 다시 받는다.
            org.koin.core.context.GlobalContext.get().get<com.muyeon.app.ui.cover.DefaultCoverRepository>().clearCache()
            if (!intent.getBooleanExtra("keepDraft", false)) PrefsAiLessonDraftStore(this).clear()
        }
        // ★ 12-17 글쓰기 화면 사진 버튼 — 가짜 고르기(고를 때마다 picks 장).
        com.muyeon.app.ui.blocks.debug.BlocksStub.installPicker(intent.getIntExtra("picks", 2))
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
