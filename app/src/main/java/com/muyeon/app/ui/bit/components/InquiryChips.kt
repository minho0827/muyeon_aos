package com.muyeon.app.ui.bit.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.bit.BitHint
import com.muyeon.app.ui.bit.InquiryChoice
import com.muyeon.app.ui.bit.InquiryPool
import com.muyeon.app.ui.bit.InquiryRules
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.quote.QuoteColors
import kotlinx.coroutines.delay

/** ★ 2026-12-25 문의 질문 — 칩 8개 + [추천 키워드 새로고침] + 직접 쓰는 칸. 칩 모양은 추가 요청 칩과 같다. */
@Composable
fun InquiryChips(
    pool: InquiryPool,
    choice: InquiryChoice,
    onToggle: (BitHint) -> Unit,
    onFree: (String) -> Unit,
    onShown: (List<String>) -> Unit,
) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val list = InquiryRules.page(pool, choice.chips, page)
    val ids = list.map { it.id }
    LaunchedEffect(ids) { onShown(ids) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BitHintChips(
            hints = list,
            selectedIds = choice.chips.map { it.id }.toSet(),
            onToggle = onToggle,
            onRefresh = { page += 1 }.takeIf { pool.hints.size > pool.pageSize },
            disabledIds = list.filter { InquiryRules.overflows(choice, it) }.map { it.id }.toSet(),
        )
        InquiryFreeField(choice.free, onFree)
    }
}

/** 키보드가 뜨면 칸 전체(테두리까지)를 화면 안으로 끌어온다 — 추가 작성 칸([com.muyeon.app.ui.bit.BitDetailBlock])과 같은 방식. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun InquiryFreeField(value: String, onChange: (String) -> Unit) {
    val requester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val ime = WindowInsets.isImeVisible
    LaunchedEffect(ime, focused) {
        if (ime && focused) {
            delay(KEYBOARD_SETTLE_MS)
            requester.bringIntoView()
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(requester)
            .onFocusChanged { focused = it.hasFocus }
            .heightIn(min = 76.dp)
            .border(1.dp, QuoteColors.cEAEAEA, RoundedCornerShape(12.dp))
            .padding(16.dp),
    ) {
        if (value.isEmpty()) {
            Text(stringResource(R.string.inquiry_free_placeholder), fontFamily = customFontFamily, fontSize = 15.sp, color = QuoteColors.c8E8E8E)
        }
        BasicTextField(
            value = value,
            onValueChange = onChange,
            textStyle = TextStyle(fontFamily = customFontFamily, fontSize = 15.sp, color = MuyeonColors.textHead),
            modifier = Modifier.fillMaxWidth().testTag(BitTags.INQUIRY_FREE),
        )
    }
}

private const val KEYBOARD_SETTLE_MS = 250L
