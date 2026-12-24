package com.muyeon.app.ui.postingai

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.points.shortage.PointShortageHost
import com.muyeon.app.ui.points.shortage.rememberPointShortage

/** 공고 화면이 한 줄로 붙이는 AI 시트 · 알림 · 포인트 부족. [context] 가 바뀌면 칩을 다시 맞춘다. */
@Composable
fun PostingAiHost(vm: PostingAiViewModel, context: PostingAiContext, onFill: (PostingAiEffect.Fill) -> Unit) {
    val ui by vm.state.collectAsState()
    val ctx = LocalContext.current
    val fill by rememberUpdatedState(onFill)
    val note by rememberUpdatedState(context.note)
    val shortage = rememberPointShortage()
    LaunchedEffect(vm, context) { vm.contextChanged(context) }
    LaunchedEffect(vm) {
        vm.effects.collect { e ->
            when (e) {
                is PostingAiEffect.Fill -> { fill(e); Toast.makeText(ctx, R.string.posting_ai_put_toast, Toast.LENGTH_SHORT).show() }
                is PostingAiEffect.Shortage -> shortage.show(e.shortage)
                is PostingAiEffect.Failed -> Toast.makeText(ctx, e.message ?: ctx.getString(if (e.again) R.string.quote_ai_failed_again else R.string.quote_ai_failed_first), Toast.LENGTH_LONG).show()
                PostingAiEffect.LimitChips -> Toast.makeText(ctx, ctx.getString(R.string.posting_ai_limit, PostingAi.MAX_CHIPS), Toast.LENGTH_SHORT).show()
            }
        }
    }
    PostingAiSheet(ui, vm.sheetActions { note })
    PointShortageHost(shortage, stringResource(R.string.posting_ai_feature_job))
}
