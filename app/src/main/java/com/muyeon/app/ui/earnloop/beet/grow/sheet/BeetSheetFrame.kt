package com.muyeon.app.ui.earnloop.beet.grow.sheet

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/** 비트 화면의 아래 시트 틀. [locked] 동안은 끌어내려도 닫히지 않는다. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
internal fun BeetSheetFrame(tag: String, onDismiss: () -> Unit, locked: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val hold by rememberUpdatedState(locked)
    ModalBottomSheet(onDismiss, sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true, confirmValueChange = { !hold }), containerColor = AppColors.Surface) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = (LocalConfiguration.current.screenHeightDp * MAX_H).dp).navigationBarsPadding().padding(horizontal = Dimensions.gutter).padding(bottom = Dimensions.spacingM)
                .semantics { testTagsAsResourceId = true }.testTag(tag),
            content = content,
        )
    }
}

@Composable
internal fun BeetSheetTitle(title: String, tag: String, lead: String? = null) {
    Text(title, style = AppTypography.Title20, color = AppColors.TextHead, modifier = Modifier.testTag(tag))
    lead?.let { Text(it, style = AppTypography.Body14, color = AppColors.TextSub, modifier = Modifier.padding(top = Dimensions.spacingXS)) }
}

/** 시트가 상태 표시줄까지 올라가지 않게. */
private const val MAX_H = .85f
