package com.muyeon.app.ui.bitconsult.room

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bit.character.BitCharacter
import com.muyeon.app.ui.bit.character.BitMood
import com.muyeon.app.ui.bit.components.BitSkeleton
import com.muyeon.app.ui.bitconsult.common.CapsuleButton
import com.muyeon.app.ui.bitconsult.common.KeepText
import com.muyeon.app.ui.bitconsult.common.consultText

/** 방을 읽는 중 — 첫 화면 자리만. */
@Composable
fun RoomLoadingBody(topPadding: Dp) {
    val label = stringResource(R.string.bit_a11y_loading)
    Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = topPadding).semantics { contentDescription = label }, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(180.dp to 26.dp, 240.dp to 18.dp, 300.dp to 44.dp, 260.dp to 44.dp).forEach { (w, h) ->
            BitSkeleton(Modifier.width(w).height(h).clip(RoundedCornerShape(12.dp)))
        }
    }
}

/** 못 읽음 — 서버 글(없으면 '비트를 불러오지 못했어요') + [다시 시도]. */
@Composable
fun RoomErrorBody(message: String?, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(horizontal = 32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            BitCharacter(BitMood.SORRY, 124.dp)
            KeepText(message ?: stringResource(R.string.bitc_load_failed), consultText(16f, 22f, weight = FontWeight.SemiBold), textAlign = TextAlign.Center)
            CapsuleButton(stringResource(R.string.bitc_retry), primary = true, onClick = onRetry, modifier = Modifier.widthIn(max = 200.dp).fillMaxWidth())
        }
    }
}
