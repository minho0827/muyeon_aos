package com.muyeon.app.ui.bitconsult.room.items

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.bitconsult.common.ConsultColors

/** 넓은 카드 몸통(정리 · 강사 · 안전) — 폭 356, 둥글기 20. */
@Composable
fun ConsultCard(modifier: Modifier = Modifier, background: Color = ConsultColors.bubble, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.widthIn(max = 356.dp).fillMaxWidth().then(modifier).clip(RoundedCornerShape(20.dp)).background(background).padding(top = 16.dp, bottom = 12.dp),
    content = content,
)
