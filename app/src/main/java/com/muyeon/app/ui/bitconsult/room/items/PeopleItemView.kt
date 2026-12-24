package com.muyeon.app.ui.bitconsult.room.items

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.muyeon.app.R
import com.muyeon.app.ui.bitconsult.common.ConsultColors
import com.muyeon.app.ui.bitconsult.common.ConsultIcon
import com.muyeon.app.ui.bitconsult.common.KeepText
import com.muyeon.app.ui.bitconsult.common.consultText
import com.muyeon.app.ui.bitconsult.model.ConsultItem
import com.muyeon.app.ui.bitconsult.model.ConsultPerson
import com.muyeon.app.ui.quote.QuoteUi

/** 고민에 맞는 강사 · 학원 목록 — 누르면 상세 창. */
@Composable
fun PeopleItemView(item: ConsultItem.People, onOpen: (ConsultPerson) -> Unit) {
    ConsultCard {
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            ConsultIcon(R.drawable.ic_bitc_best, 16.dp)
            KeepText(item.title, consultText(16f, 20f, weight = FontWeight.SemiBold))
        }
        item.note?.let { KeepText(it, consultText(13f, 17f, ConsultColors.sub), modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp)) }
        Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            item.people.forEach { PersonRow(it) { onOpen(it) } }
        }
    }
}

@Composable
private fun PersonRow(person: ConsultPerson, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PersonPhoto(person)
        Column(Modifier.weight(1f)) {
            KeepText(person.title, consultText(15f, 18f, weight = FontWeight.SemiBold))
            person.sub?.let { KeepText(it, consultText(13f, 17f, ConsultColors.sub)) }
            person.reason?.let { KeepText(it, consultText(13f, 17f, ConsultColors.sub)) }
        }
        ConsultIcon(R.drawable.ic_bitc_chev, 12.dp, ConsultColors.sub)
    }
}

/** 사진 64 — 없거나 못 받으면 이름 첫 글자. */
@Composable
private fun PersonPhoto(person: ConsultPerson) {
    Box(
        Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)).background(PhotoColors[Math.floorMod(person.id, PhotoColors.size)]),
        contentAlignment = Alignment.Center,
    ) {
        KeepText(person.name.take(1), consultText(22f, 28f, Color.White, FontWeight.Bold))
        person.imageUrl?.let { AsyncImage(QuoteUi.imageUrl(it), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

private val PhotoColors = listOf(0xFFB85C38, 0xFF3F7D8C, 0xFF8B5E9B, 0xFF5E7F3B, 0xFFA8505F, 0xFF9A6B2F, 0xFF47689B).map { Color(it) }
