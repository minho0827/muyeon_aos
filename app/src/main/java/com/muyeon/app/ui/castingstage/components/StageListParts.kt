package com.muyeon.app.ui.castingstage.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.castingstage.model.*
import com.muyeon.app.ui.castingstage.data.*
import com.muyeon.app.ui.castingstage.screens.*
import com.muyeon.app.ui.jobposting.bump.BumpedChip
import com.muyeon.app.ui.jobposting.bump.bumpedBorder

/** 목록 부품 — 상단바·한 줄(iOS StageListBar·StageListRow). */

// 10-27 공용 제목줄(ui/common/MuyeonListKit)로 옮겼다 — 뒤로 단추 표시(stage.detail.back)는 시험이 찾으므로 그대로.
@Composable
internal fun StageListBar(title: String, onBack: () -> Unit, onCreate: (() -> Unit)? = null) {
    com.muyeon.app.ui.common.MuyeonListHeader(title, onBack = onBack, backTag = "stage.detail.back") {
        // 공연 공고 등록(공연팀만). null 이면 숨김.
        if (onCreate != null) com.muyeon.app.ui.common.MuyeonHeaderIcon(Icons.Filled.Add, "공연 공고 등록", onClick = onCreate)
    }
}

@Composable
internal fun StageListRow(image: String?, icon: ImageVector, tint: Color, bg: Color, kicker: String?, title: String, sub: String?, placeholder: Int? = null, highlighted: Boolean = false, onClick: () -> Unit) {
    // ★ 2026-12-17 끌어올린 캐스팅 공고(24시간) — 줄 둘레 주황 테두리 + 제목 위 '끌어올림' 칩.
    val box = RoundedCornerShape(12.dp)
    val outer = if (highlighted) Modifier.padding(horizontal = 8.dp, vertical = 4.dp).clip(box).bumpedBorder(true, box) else Modifier
    Row(outer.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = if (highlighted) 8.dp else 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.width(104.dp).height(136.dp).clip(RoundedCornerShape(12.dp)).background(bg), Alignment.Center) {
            if (placeholder != null && stageImageUrl(image) == null)
                androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(placeholder), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Icon(icon, null, tint = tint, modifier = Modifier.size(28.dp))
            stageImageUrl(image)?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, placeholder = com.muyeon.app.ui.components.imageLoadingPainter()) }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (highlighted) BumpedChip()
            kicker?.let { Text(it, style = Bold, fontSize = 14.sp, color = Blue) }
            Text(title, style = Semi, fontSize = 17.sp, color = MuyeonColors.textHead, maxLines = 2, overflow = TextOverflow.Ellipsis)
            sub?.takeIf { it.isNotBlank() }?.let { Text(it, style = Regular, fontSize = 14.sp, color = MuyeonColors.textSub, maxLines = 2) }
        }
    }
}

/** 캐스팅 공고 한 줄(전체 목록·검색 결과가 같이 쓴다) — 포스터 · 마감 · 제목 · 단체·장르. */
@Composable
internal fun StageCastingRow(c: StageCasting, onClick: () -> Unit) {
    StageListRow(c.imageUrl, Icons.Filled.Star, Color(0xFFFFA262), Color(0xFFFFF3EA), StageDate.deadline(c.deadline), c.title,
        listOfNotNull(c.team, c.genre).joinToString(" · "), placeholder = com.muyeon.app.R.drawable.stage_noimage_casting, highlighted = c.highlighted, onClick = onClick)
}
