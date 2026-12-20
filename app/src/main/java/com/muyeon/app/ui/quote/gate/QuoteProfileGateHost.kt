package com.muyeon.app.ui.quote.gate

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonTone
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.result.ResultActivity
import com.muyeon.app.result.ResultKeys
import com.muyeon.app.result.findActivity
import com.muyeon.app.result.resultKeys
import com.muyeon.app.result.resultPayload
import com.muyeon.app.ui.common.MuyeonDialog
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind
import com.muyeon.app.ui.quote.QuoteFull
import com.muyeon.app.ui.quote.respond.decline.QuoteDeclineAction
import com.muyeon.app.ui.resume.ResumeActivity
import com.muyeon.app.webview.ActiveRole
import org.koin.compose.koinInject

@Composable
fun rememberQuoteProfileGate(repo: QuoteProfileGateRepository = koinInject()): QuoteProfileGate =
    rememberSaveable(saver = QuoteProfileGate.saver(repo)) { QuoteProfileGate(repo) }

/**
 * [gate] 가 여는 것들 — 작성 시트([sheet]) · 안내창 · 프로필 작성 화면.
 *  @param onDeclined 나를 지정한 요청의 '죄송해요, 다음에' — 거절은 작성 시트에 있어, 시트가 막혀도 할 수 있게 안내창에 같은 링크를 둔다. null 이면 없음.
 *  ★ 화면 맨 위에서 늘 부른다(조건 안에 두면 프로필 화면에서 돌아온 결과를 못 받는다).
 */
@Composable
fun QuoteProfileGateHost(gate: QuoteProfileGate, onDeclined: (() -> Unit)? = null, sheet: @Composable (QuoteFull) -> Unit) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val keys = r.data.resultKeys()
        if (keys.isNotEmpty()) (context.findActivity() as? ResultActivity)?.absorbChildResult(keys, r.data.resultPayload())
        gate.backFromProfile(saved = r.resultCode == Activity.RESULT_OK && r.data?.getBooleanExtra(ResumeActivity.RESULT_SAVED, false) == true)
    }
    if (gate.composing) ComposingSheet(gate, sheet)
    gate.blocked?.let { b ->
        QuoteProfileRequiredDialog(
            missing = b.missing,
            onWrite = {
                gate.goProfile()
                launcher.launch(
                    ResumeActivity.quoteProfileIntent(context, b.resumeId, b.role ?: ActiveRole.current(context))
                        .putExtra(ResultKeys.EXTRA_FROM_NATIVE, true),
                )
            },
            onLater = gate::later,
            decline = declineLink(gate, onDeclined),
        )
    }
}

private fun declineLink(gate: QuoteProfileGate, onDeclined: (() -> Unit)?): (@Composable () -> Unit)? {
    val quote = gate.quote?.takeIf { it.isDirect && !gate.composing } ?: return null
    return onDeclined?.let { done -> { QuoteDeclineAction(quote, onDeclined = { gate.later(); done() }) } }
}

@Composable
private fun ComposingSheet(gate: QuoteProfileGate, sheet: @Composable (QuoteFull) -> Unit) {
    LaunchedEffect(gate) { gate.restoreQuote() }
    // 요청마다 따로 — 다시 만들어질 때 다른 요청에 쓰던 글이 들어오지 않게.
    gate.quote?.let { key(it.id) { sheet(it) } }
}

/**
 * ★ 2026-12-20 B안 — "강사·무용수는 이력서 작성 후 견적 보내기 가능" · 남은 칸은 작은 주황 칩 · [이력서 작성하기] / [나중에].
 *  보내기 전 확인(GET /quotes/respond-gate)과 보낼 때 막힘(403 PROFILE_REQUIRED) 둘 다 이 팝업.
 */
@Composable
fun QuoteProfileRequiredDialog(missing: List<String>, onWrite: () -> Unit, onLater: () -> Unit, decline: (@Composable () -> Unit)? = null) {
    val chips: (@Composable () -> Unit)? = missing.filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }?.let { items -> { MissingChips(items) } }
    MuyeonDialog(
        title = stringResource(R.string.quote_gate_title),
        actions = listOf(
            MuyeonDialogAction(stringResource(R.string.quote_gate_write), MuyeonDialogKind.PRIMARY, onWrite),
            MuyeonDialogAction(stringResource(R.string.quote_gate_later), MuyeonDialogKind.CANCEL, onLater),
        ),
        dismissOnAction = false,
        content = if (chips == null && decline == null) null else ({
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                chips?.invoke()
                decline?.invoke()
            }
        }),
        onDismiss = onLater,
    )
}

/** 남은 칸 — 작은 주황 칩(바탕 OR50 · 테두리 OR200 · 글자 OR800). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MissingChips(items: List<String>) {
    FlowRow(
        Modifier.padding(top = 4.dp).testTag("quoteGate.missing"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items.forEach { label ->
            Text(
                label,
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 15.sp,
                color = MuyeonTone.OR800, maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MuyeonTone.OR50)
                    .border(1.dp, MuyeonTone.OR200, RoundedCornerShape(8.dp))
                    .padding(horizontal = 9.dp, vertical = 5.dp),
            )
        }
    }
}
