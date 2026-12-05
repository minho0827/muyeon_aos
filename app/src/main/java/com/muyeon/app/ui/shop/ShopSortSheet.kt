@file:OptIn(ExperimentalMaterial3Api::class)

package com.muyeon.app.ui.shop

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.shop.ShopSort
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-06 정렬 시트 — 내용 높이만큼만 올라온다(영상 77~81초). 고른 항목에 ✓, 고르면 닫히고 목록을 다시 받는다.
 */
@Composable
fun ShopSortSheet(selected: ShopSort, onSelect: (ShopSort) -> Unit, onDismiss: () -> Unit) {
    val state = rememberMuyeonSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = AppColors.Surface, scrimColor = AppColors.Scrim) {
        Column(Modifier.fillMaxWidth().testTag("shop.sortSheet")) {
            ShopSort.entries.forEach { s ->
                val on = s == selected
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        .clickable { scope.launch { state.hide() }.invokeOnCompletion { onSelect(s) } }
                        .semantics { this.selected = on; role = Role.RadioButton }
                        .testTag("shop.sort.${s.name}")
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(sortName(s), style = AppTypography.Body15.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Normal), color = AppColors.TextHead, modifier = Modifier.weight(1f))
                    if (on) Icon(Icons.Rounded.Check, null, tint = AppColors.TextHead, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
