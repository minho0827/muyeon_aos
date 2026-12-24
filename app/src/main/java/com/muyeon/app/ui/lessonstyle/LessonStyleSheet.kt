package com.muyeon.app.ui.lessonstyle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.quote.ai.QaiButton
import kotlinx.coroutines.launch

/** 전체 보기 — 전공 묶음부터 종류별로. 누르는 대로 바로 골라지고, 닫는 방법과 상관없이 고른 값이 남는다. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun LessonStyleSheet(groups: List<LessonStyleGroup>, selected: List<String>, onToggle: (String) -> Unit, onClose: () -> Unit) {
    val state = rememberMuyeonSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Color.White, sheetState = state) {
        Column(Modifier.fillMaxWidth().semantics { testTagsAsResourceId = true }.navigationBarsPadding().testTag("lessonStyle.sheet")) {
            Column(
                Modifier.fillMaxHeight(.8f).weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LessonStyleHeader(selected.size)
                groups.forEach { g ->
                    Text(
                        g.title, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp,
                        color = MuyeonColors.textSub, modifier = Modifier.padding(top = 10.dp),
                    )
                    LessonStyleChipFlow(g.styles, selected, true, onToggle, tag = "lessonStyle.sheetChip")
                }
            }
            QaiButton(
                stringResource(R.string.lesson_style_done), filled = true, enabled = true,
                onClick = { scope.launch { state.hide() }.invokeOnCompletion { onClose() } }, tag = "lessonStyle.done",
                modifier = Modifier.padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 16.dp),
            )
        }
    }
}
