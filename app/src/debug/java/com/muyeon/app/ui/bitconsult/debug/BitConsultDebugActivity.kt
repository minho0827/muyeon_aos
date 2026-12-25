package com.muyeon.app.ui.bitconsult.debug

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.muyeon.app.result.ResultActivity
import com.muyeon.app.theme.MuyeonTheme
import com.muyeon.app.ui.bit.character.BitCharacterArt
import com.muyeon.app.ui.bit.character.BitMood
import com.muyeon.app.ui.bitconsult.common.ConsultText
import com.muyeon.app.ui.bitconsult.common.consultText
import com.muyeon.app.ui.bitconsult.room.BitConsultContract
import com.muyeon.app.ui.common.setEdgeContent
import com.muyeon.app.ui.quote.QuoteHubActivity
import com.muyeon.app.ui.quote.QuoteWizardActivity
import com.muyeon.app.ui.quote.compose.QuoteComposeRequest
import com.muyeon.app.ui.quote.compose.QuoteComposeScreen
import com.muyeon.app.ui.quote.respond.QuoteRespondHost
import com.muyeon.app.utils.TokenManager
import com.muyeon.app.webview.ActiveRole

/**
 * ★ 2026-12-25 디버그 빌드 전용 — 로그인 · 서버 없이 '견적 보낸 뒤 비트 상담'을 진짜 화면으로 연다(가짜 서버 [BitConsultStub]).
 *
 *   adb shell am start -S -n com.muyeon.app/.ui.bitconsult.debug.BitConsultDebugActivity
 *     --es open wizard      wizard(레슨 요청 → 완료 화면 → 팝업) | quote(요청자 요청 상세) | room(상담 방)
 *                           | teacher(강사가 보는 요청 상세) | compose(견적 쓰기) | moods(표정표 — 철 그림 없이) | small(작은 크기 · 흰 하트)
 *     --es entry ok         ok | off | fail | slow(6초)
 *     --ei failSend 0       이 번째 보내기만 502
 *     --el delay 700        보내기 응답 지연(ms)
 *     --ez long false       긴 글 · 긴 단어
 *     --ez failRoom false   방 읽기 실패      --ez closed false  보내면 409 마감
 *     --ez ai false         상담 방만 진짜 AI(맥 중계기 · adb reverse tcp:8791 tcp:8791)
 *     --ez note false       견적서에 정리가 이미 있음
 *     --ez hat false        표정표에 산타 모자
 *     --ez visited false    이미 와 본 방(비트 등장 없음)
 *
 *   요청 기록: adb logcat -s BitConsultStub
 */
class BitConsultDebugActivity : ResultActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        BitConsultStub.install()
        val open = intent.getStringExtra("open") ?: "wizard"
        if (savedInstanceState == null) {
            BitConsultStub.reset(
                BitConsultStub.Config(
                    entry = intent.getStringExtra("entry") ?: "ok",
                    failSend = intent.getIntExtra("failSend", 0),
                    delayMs = intent.getLongExtra("delay", 700),
                    long = intent.getBooleanExtra("long", false),
                    failRoom = intent.getBooleanExtra("failRoom", false),
                    closed = intent.getBooleanExtra("closed", false),
                    realAi = intent.getBooleanExtra("ai", false),
                ),
                withNote = intent.getBooleanExtra("note", false), withRoom = open == "room",
            )
            if (!intent.getBooleanExtra("visited", false)) getSharedPreferences("muyeon.bitConsult", MODE_PRIVATE).edit().clear().commit()
            if (TokenManager.getAccessToken(this).isNullOrEmpty()) TokenManager.saveTokens(this, FAKE, FAKE)
        }
        val quote = BitConsultStub.QUOTE
        when (open) {
            "wizard" -> {
                getSharedPreferences("muyeon.quoteQuestionnaire", MODE_PRIVATE).edit().clear().apply()
                leaveTo(QuoteWizardActivity.intent(this, "ballet", null))
            }
            "quote" -> leaveTo(QuoteHubActivity.intent(this, isPro = false, quoteId = quote))
            "room" -> leaveTo(BitConsultContract().createIntent(this, BitConsultStub.ROOM))
            "teacher" -> { ActiveRole.store(this, ActiveRole.TEACHER); setEdgeContent { QuoteRespondHost(this, quote, compose = false, reloadSignal = 0) } }
            "compose" -> setEdgeContent { QuoteComposeScreen(QuoteComposeRequest(quote, "ballet"), onClose = ::finish, onDone = { Toast.makeText(this, "보냄", Toast.LENGTH_SHORT).show(); finish() }) }
            "moods" -> { val hat = intent.getBooleanExtra("hat", false); setContent { MuyeonTheme { MoodSheet(hat) } } }
            "small" -> setContent { MuyeonTheme { SmallSheet() } }
            else -> setContent { MuyeonTheme { MoodSheet(hat = false) } }
        }
    }

    private fun leaveTo(next: Intent) { startActivity(next); finish() }

    private companion object { const val FAKE = "bit.stub.token" }
}

/** 모든 표정 — sheet_w.png · sheet2.png 와 나란히 비교. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoodSheet(hat: Boolean) {
    FlowRow(Modifier.fillMaxSize().background(Color.White).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(12.dp), maxItemsInEachRow = 3, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BitMood.entries.forEach { m ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BitCharacterArt(m, 116.dp, Modifier.padding(top = 16.dp), hat = hat)
                Text(m.key, style = consultText(13f, 18f))
            }
        }
    }
}

/** 32 · 44 · 60dp 와 흰 하트(글꼴 · 그림). */
@Composable
private fun SmallSheet() {
    Column(Modifier.fillMaxSize().background(Color.White).safeDrawingPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        listOf(32.dp, 44.dp, 60.dp).forEach { s -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(BitMood.IDLE, BitMood.THINK, BitMood.CURIOUS, BitMood.JOY, BitMood.SANTA).forEach { BitCharacterArt(it, s) } } }
        listOf(false, true).forEach { ConsultText("많이 걱정되셨겠어요 🤍 천천히 **말씀해 주세요 🤍**", consultText(16f, 20f), drawHeart = it) }
    }
}
