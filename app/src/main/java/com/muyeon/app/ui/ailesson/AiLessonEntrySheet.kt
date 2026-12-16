package com.muyeon.app.ui.ailesson

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.ailesson.components.AiChevron
import com.muyeon.app.ui.ailesson.components.AiInk
import com.muyeon.app.ui.ailesson.components.aiClick
import com.muyeon.app.ui.ailesson.components.aiText
import com.muyeon.app.ui.common.rememberMuyeonSheetState

/** 내 레슨 [AI 레슨 만들기] → 시트: AI로 만들기 / 직접 쓰기(기존 레슨 개설). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun AiLessonEntrySheet(onDismiss: () -> Unit, onAi: () -> Unit, onDirect: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true), containerColor = Color.White) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)
                .semantics { testTagsAsResourceId = true }.testTag("ai.entry.sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.ai_lesson_entry_new), style = aiText(12, FontWeight.SemiBold), color = AiInk.or700)
            Text(stringResource(R.string.ai_lesson_entry_title), style = aiText(20, FontWeight.Bold), color = AiInk.head)
            EntryRow(stringResource(R.string.ai_lesson_entry_ai), stringResource(R.string.ai_lesson_entry_ai_desc), strong = true, tag = "ai.entry.ai", onClick = onAi)
            EntryRow(stringResource(R.string.ai_lesson_entry_direct), stringResource(R.string.ai_lesson_entry_direct_desc), strong = false, tag = "ai.entry.direct", onClick = onDirect)
        }
    }
}

@Composable
private fun EntryRow(title: String, desc: String, strong: Boolean, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (strong) AiInk.or50 else Color.White)
            .border(if (strong) 1.5.dp else 1.dp, if (strong) AiInk.or300 else AiInk.line, RoundedCornerShape(14.dp))
            .aiClick(onClick = onClick).padding(16.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = aiText(16, FontWeight.Bold), color = if (strong) AiInk.or700 else AiInk.head)
            Text(desc, style = aiText(12), color = AiInk.sub)
        }
        AiChevron()
    }
}
