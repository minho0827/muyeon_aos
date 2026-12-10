package com.muyeon.app.ui.quote.gate

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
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

/** 프로필을 먼저 작성해 주세요 — [프로필 작성하기] / [나중에]. */
@Composable
fun QuoteProfileRequiredDialog(missing: List<String>, onWrite: () -> Unit, onLater: () -> Unit, decline: (@Composable () -> Unit)? = null) {
    val left = missing.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.quote_gate_missing, it.joinToString(", ")) }
    MuyeonDialog(
        title = stringResource(R.string.quote_gate_title),
        message = listOfNotNull(stringResource(R.string.quote_gate_body), left).joinToString("\n"),
        actions = listOf(
            MuyeonDialogAction(stringResource(R.string.quote_gate_write), MuyeonDialogKind.PRIMARY, onWrite),
            MuyeonDialogAction(stringResource(R.string.quote_gate_later), MuyeonDialogKind.CANCEL, onLater),
        ),
        dismissOnAction = false,
        content = decline,
        onDismiss = onLater,
    )
}
