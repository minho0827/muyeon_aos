package com.muyeon.app.ui.quote.debug

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.muyeon.app.result.ResultActivity
import com.muyeon.app.ui.common.setEdgeContent
import com.muyeon.app.ui.quote.QuoteApi
import com.muyeon.app.ui.quote.QuoteBrowseScreen
import com.muyeon.app.ui.quote.StudentConsultScreen
import com.muyeon.app.ui.quote.respond.QuoteRespondActions
import com.muyeon.app.ui.quote.respond.QuoteRespondApi
import com.muyeon.app.ui.quote.respond.QuoteRespondScreen
import com.muyeon.app.ui.quote.respond.QuoteRespondState
import java.lang.ref.WeakReference

/**
 * ★ 2026-12-10 디버그 빌드 전용 — 로그인·서버 없이 '견적 보내기 전 프로필 확인'을 진짜 세 화면 + 진짜 이력서 편집 화면으로 연다.
 *
 *   adb shell am start -S -n com.muyeon.app/.ui.quote.debug.QuoteGateDebugActivity
 *     --es screen browse     browse(모아보기, 기본) | respond(요청 하나) | consult(수강생 상담)
 *     --es gate blocked      blocked(기본) | pass(통과) | fail(조회 404) | slow(15초 — 4초 뒤 그냥 열려야 한다)
 *     --es role DANCER       TEACHER(기본) | DANCER
 *     --ei resume 0          0 = 이력서 없음(새로 작성), 기본 7(학력만 빈 이력서)
 *     --es missing ""        남은 항목(쉼표 구분, 빈 값이면 둘째 줄 없음)
 *     --es send blocked      전송이 403 PROFILE_REQUIRED(gate 를 pass 로 같이 준다)
 *     --ez outside true      전공 외 요청
 *     --ez direct false      나를 지정하지 않은 요청(상담 목록에는 안 나온다)
 *     --ez compose true      respond 를 열자마자 작성 시트
 *     --es requester GENERAL 일반 요청(회당 수업 길이 필수) · 기본 ACADEMY
 *     --es ai fail           ★ 12-20 견적 메시지 AI: ok(기본) | fail(503 AI_FAILED) | short(402 부족) | off(꺼짐)
 *     --el balance 50        GET /points/me 잔액(없으면 404 — 잔액 모름)
 *     --es send short        전송이 402 포인트 부족
 *
 *   요청 기록: adb logcat -s QuoteGateStub   · 앱을 완전히 끄면(-S 로 다시 열면) 평소 앱으로 돌아온다.
 */
class QuoteGateDebugActivity : ResultActivity() {
    companion object {
        var current = WeakReference<QuoteGateDebugActivity>(null)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        current = WeakReference(this)
        QuoteGateStub.install()
        if (savedInstanceState == null) QuoteGateStub.config = configOf(intent)
        val screen = intent.getStringExtra("screen") ?: "browse"
        val autoCompose = intent.getBooleanExtra("compose", false)
        setEdgeContent {
            when (screen) {
                "respond" -> Respond(autoCompose)
                "consult" -> StudentConsultScreen(api = remember { QuoteApi(null) }, onOpenSent = {})
                else -> QuoteBrowseScreen(api = remember { QuoteApi(null) }, onClose = { finish() })
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Respond(autoCompose: Boolean) {
        var compose by rememberSaveable { mutableStateOf(autoCompose) }
        val state = remember { QuoteRespondState(QuoteRespondApi(this), 101, { true }, compose, { compose = false }) }
        LaunchedEffect(Unit) { state.load() }
        QuoteRespondScreen(
            state,
            QuoteRespondActions({ finish() }, { id, _ -> Toast.makeText(this, "채팅방 $id", Toast.LENGTH_SHORT).show() }, { finish() }, { finish() }, {}, {}, {}, { _, _ -> }),
        )
    }

    private fun configOf(i: Intent) = QuoteGateStub.Config(
        gate = i.getStringExtra("gate") ?: "blocked",
        role = i.getStringExtra("role") ?: "TEACHER",
        missing = i.getStringExtra("missing")?.let { m -> m.split(",").map { it.trim() }.filter { it.isNotEmpty() } } ?: listOf("희망 근무 지역", "학력"),
        resumeId = i.getIntExtra("resume", 7).takeIf { it > 0 },
        send = i.getStringExtra("send") ?: "ok",
        direct = i.getBooleanExtra("direct", true),
        outside = i.getBooleanExtra("outside", false),
        requester = i.getStringExtra("requester") ?: "ACADEMY",
        ai = i.getStringExtra("ai") ?: "ok",
        balance = i.getLongExtra("balance", -1L).takeIf { it >= 0 },
    )
}
