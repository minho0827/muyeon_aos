package com.muyeon.app.ui.earnloop.quote

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.earnloop.EarnLoopRepository
import com.muyeon.app.ui.earnloop.OutcomeStep
import com.muyeon.app.ui.earnloop.QuoteOutcome
import com.muyeon.app.ui.earnloop.qna.QnaPill
import com.muyeon.app.ui.points.PointsFormat
import org.koin.compose.koinInject

/**
 * ★ 2026-12-17 견적 성과 돌려받기 — 보낸 견적 번호들로 GET /benefits/quote-outcomes 를 한 번 받아 둔다.
 *   꺼짐(enabled:false) · 실패면 빈 표 → 칩이 없다(지금 화면 그대로). [ids] 가 바뀌면(더 보기 · 새로 고침) 다시 받는다.
 */
@Composable
fun rememberQuoteOutcomes(ids: List<Int>): Map<Int, QuoteOutcome> {
    val repo: EarnLoopRepository = koinInject()
    var map by remember { mutableStateOf<Map<Int, QuoteOutcome>>(emptyMap()) }
    LaunchedEffect(ids) { map = if (ids.isEmpty()) emptyMap() else repo.quoteOutcomes(ids).getOrDefault(emptyMap()) }
    return map
}

/** 보낸 견적 한 칸 아래 칩 — 답장 · 예약 확정 단계마다(돌려받음 = OR700 흰 글자 · 받기 가능/확인 중 = OR100). 없으면 아무것도 안 그린다. */
@Composable
fun QuoteOutcomeChips(o: QuoteOutcome?, modifier: Modifier = Modifier) {
    if (o == null) return
    val reply = chip(o.reply, R.string.outcome_reply_paid, R.string.outcome_reply_ready, R.string.outcome_reply_waiting)
    val booked = chip(o.booked, R.string.outcome_booked_paid, R.string.outcome_booked_ready, R.string.outcome_booked_waiting)
    if (reply == null && booked == null) return
    Row(modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp).testTag("outcome.${o.responseId}"), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        reply?.let { (t, c) -> QnaPill(t, c.first, c.second, Modifier.testTag("outcome.reply.${o.responseId}")) }
        booked?.let { (t, c) -> QnaPill(t, c.first, c.second, Modifier.testTag("outcome.booked.${o.responseId}")) }
    }
}

@Composable
private fun chip(s: OutcomeStep, paid: Int, ready: Int, waiting: Int): Pair<String, Pair<Color, Color>>? {
    if (s.amount <= 0) return null
    val n = PointsFormat.number(s.amount)
    return when (s.status) {
        "paid" -> stringResource(paid, n) to (MuyeonTone.OR700 to Color.White)
        "ready" -> stringResource(ready, n) to (MuyeonTone.OR100 to MuyeonTone.OR800)
        "waiting" -> stringResource(waiting, n) to (MuyeonTone.OR100 to MuyeonTone.OR800)
        else -> null
    }
}
