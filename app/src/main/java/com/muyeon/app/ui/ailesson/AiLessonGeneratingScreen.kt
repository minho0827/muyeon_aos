package com.muyeon.app.ui.ailesson

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.ailesson.components.AiErrorView
import com.muyeon.app.ui.ailesson.components.AiInk
import com.muyeon.app.ui.ailesson.components.AiTopBar
import com.muyeon.app.ui.ailesson.components.aiText
import kotlinx.coroutines.delay

/** L4 만드는 중 — 프로필 읽는 중 → 경력 모으는 중 → 완료. 받으면 바로 초안으로. */
@Composable
fun AiLessonGeneratingScreen(vm: AiLessonViewModel, onBack: () -> Unit, onDone: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.ensureGenerating() }
    LaunchedEffect(s.gen) { if (s.gen is AiUiState.Content) onDone() }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.White, AiInk.or50)))) {
        AiTopBar("", onBack = onBack)
        Box(Modifier.weight(1f)) {
            when (val g = s.gen) {
                is AiUiState.Error -> AiErrorView(stringResource(R.string.ai_lesson_gen_error), g, onRetry = vm::retryGenerate)
                else -> GeneratingStages(done = g is AiUiState.Content)
            }
        }
    }
}

@Composable
private fun GeneratingStages(done: Boolean) {
    var stage by remember { mutableIntStateOf(0) }
    // 화면 움직임 — 단계 글은 시간에 따라 넘긴다(결과 전달과 상관없음).
    LaunchedEffect(Unit) { delay(800); stage = 1; delay(800); stage = 2 }
    val step = if (done) 2 else stage
    Column(Modifier.fillMaxSize().padding(top = 60.dp).testTag("ai.generating"), horizontalAlignment = Alignment.CenterHorizontally) {
        ScanCard()
        val (msg, sub) = when (step) {
            0 -> R.string.ai_lesson_gen_1 to R.string.ai_lesson_gen_1_sub
            1 -> R.string.ai_lesson_gen_2 to R.string.ai_lesson_gen_2_sub
            else -> R.string.ai_lesson_gen_3 to null
        }
        if (step == 2) {
            Icon(painterResource(R.drawable.check), null, tint = AiInk.or500, modifier = Modifier.padding(top = 22.dp).size(28.dp))
        }
        Text(stringResource(msg), style = aiText(22, FontWeight.Bold), color = AiInk.head, textAlign = TextAlign.Center, modifier = Modifier.padding(top = if (step == 2) 6.dp else 22.dp))
        sub?.let { Text(stringResource(it), style = aiText(13), color = AiInk.sub, modifier = Modifier.padding(top = 6.dp)) }
    }
}

@Composable
private fun ScanCard() {
    val t = rememberInfiniteTransition(label = "scan")
    val a by t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "a")
    Column(
        Modifier.width(160.dp).clip(RoundedCornerShape(14.dp)).background(Color.White).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(0.6f, 0.85f, 0.45f, 0.7f).forEach { w ->
            Box(Modifier.fillMaxWidth(w).height(8.dp).clip(RoundedCornerShape(4.dp)).background(AiInk.or200).fadeAlpha(a))
        }
    }
}
