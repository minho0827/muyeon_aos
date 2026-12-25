package com.muyeon.app.ui.bitconsult.room.timeline

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.bitconsult.common.ConsultColors
import com.muyeon.app.ui.bitconsult.common.KeepText
import com.muyeon.app.ui.bitconsult.common.consultText
import com.muyeon.app.ui.bitconsult.model.ConsultChip
import com.muyeon.app.ui.bitconsult.model.ConsultWelcome
import com.muyeon.app.ui.bitconsult.room.head.ArrivalStage

/** 아직 대화가 없는 첫 화면 — 인사 · 많이들 나누시는 고민 · [더보기]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WelcomeView(welcome: ConsultWelcome, moreOpen: Boolean, topPadding: Dp, bottomPadding: Dp, onTap: (ConsultChip) -> Unit, onMore: () -> Unit, stage: ArrivalStage, typing: Boolean) {
    val scroll = rememberScrollState()
    // 키보드가 올라오면 고를 칩이 입력칸 바로 위에 남게 맨 아래로(올라오는 동안 계속 맞춘다).
    LaunchedEffect(typing) { if (typing) snapshotFlow { scroll.maxValue }.collect { scroll.scrollTo(it) } }
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, top = topPadding, bottom = bottomPadding)) {
        KeepText(welcome.title, consultText(24f, 30f, weight = FontWeight.Bold), modifier = Modifier.onGloballyPositioned(stage::placeTitle))
        welcome.body?.let { KeepText(it, consultText(14f, 20f, ConsultColors.sub), modifier = Modifier.padding(top = 10.dp)) }
        welcome.label?.let { KeepText(it, consultText(14f, 20f, ConsultColors.sub), modifier = Modifier.padding(top = 30.dp, bottom = 12.dp)) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            welcome.chips.forEach { WelcomeChip(it.label) { onTap(it) } }
            if (moreOpen) welcome.more.forEach { WelcomeChip(it.label) { onTap(it) } }
            else welcome.moreLabel?.takeIf { welcome.more.isNotEmpty() }?.let { WelcomeChip(it, onMore) }
        }
    }
}

@Composable
private fun WelcomeChip(label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.heightIn(min = 36.dp).clip(shape).border(1.dp, ConsultColors.chipLine, shape)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) { KeepText(label, consultText(15f, 20f)) }
}
