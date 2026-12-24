package com.muyeon.app.ui.bitconsult.room.timeline

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bitconsult.common.ConsultIcon
import com.muyeon.app.ui.bitconsult.common.ConsultTags
import com.muyeon.app.ui.bitconsult.common.consultText
import com.muyeon.app.ui.bitconsult.common.glass

/** 위로 올려 보는 중 — 맨 아래로(보이는 원 31, 누르는 자리 44). */
@Composable
fun JumpButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.size(44.dp).clickable(role = Role.Button, onClick = onClick).testTag(ConsultTags.JUMP), contentAlignment = Alignment.Center) {
        Box(Modifier.size(31.dp).glass(CircleShape), contentAlignment = Alignment.Center) {
            ConsultIcon(R.drawable.ic_bitc_down, 14.dp, label = stringResource(R.string.bit_a11y_scroll_bottom))
        }
    }
}

/** 위로 올려 보는 중에 새 글이 왔다 — 앞부분을 보여 주고, 누르면 맨 아래로. */
@Composable
fun NewMessagePill(preview: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.heightIn(min = 40.dp).glass(RoundedCornerShape(20.dp)).clickable(role = Role.Button, onClick = onClick)
            .testTag(ConsultTags.JUMP).padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(preview, style = consultText(14f, 20f), maxLines = 1) }
}
