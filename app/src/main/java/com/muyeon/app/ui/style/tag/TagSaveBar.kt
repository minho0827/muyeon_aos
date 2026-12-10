package com.muyeon.app.ui.style.tag

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.SheetAction
import com.muyeon.app.ui.components.SheetButton
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/** 아래 단추 줄 — 고치기면 [태그 지우기]도. */
@Composable
fun TagSaveBar(editing: Boolean, saving: Boolean, linkBroken: Boolean, onSave: () -> Unit, onDelete: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS), modifier = Modifier.padding(top = Dimensions.spacingS, bottom = Dimensions.spacingL)) {
        if (editing) SheetButton(SheetAction(stringResource(R.string.style_tag_delete), false, onDelete), Modifier.weight(1f))
        SaveButton(saving = saving, enabled = !linkBroken && !saving, onClick = onSave, modifier = Modifier.weight(1f))
    }
}

/** [붙이기] — 확인을 기다리는 동안 버튼 안 로딩(SheetButton 주 버튼과 같은 모양). */
@Composable
private fun SaveButton(saving: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick, enabled = enabled, shape = RoundedCornerShape(Dimensions.spacingS), modifier = modifier.height(48.dp).testTag("style.tag.save"),
        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Primary, contentColor = AppColors.TextOnPrimary),
    ) {
        if (saving) CircularProgressIndicator(Modifier.size(20.dp), color = AppColors.TextOnPrimary, strokeWidth = 2.dp)
        else Text(stringResource(R.string.style_tag_save), style = AppTypography.CardTitle16)
    }
}
