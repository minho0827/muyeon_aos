package com.muyeon.app.ui.jobposting.form

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.components.imageLoadingPainter
import com.muyeon.app.ui.jobposting.IMAGES_MAX
import com.muyeon.app.ui.quote.QuoteUi
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography

/** ④ 사진(선택) — 72dp 한 줄. 첫 장이 대표, 없어도 된다. */
@Composable
internal fun JobPhotoRow(photos: List<String>, uploading: Boolean, onAdd: () -> Unit, onRemove: (Int) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.job_form_s_photos), style = AppTypography.Section16, color = AppColors.TextHead)
        Text(stringResource(R.string.job_form_photo_hint), style = AppTypography.Caption12, color = AppColors.TextSub)
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("job.photos"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        photos.forEachIndexed { i, url -> JobPhoto(url, cover = i == 0) { onRemove(i) } }
        if (photos.size < IMAGES_MAX) JobPhotoAdd(photos.size, uploading, onAdd)
    }
}

@Composable
private fun JobPhoto(url: String, cover: Boolean, onRemove: () -> Unit) = Box(Modifier.size(72.dp).clip(RoundedCornerShape(10.dp))) {
    AsyncImage(QuoteUi.imageUrl(url), null, contentScale = ContentScale.Crop, placeholder = imageLoadingPainter(), modifier = Modifier.matchParentSize())
    if (cover) Text(
        stringResource(R.string.job_form_photo_cover), style = AppTypography.Caption12, color = Color.White, textAlign = TextAlign.Center,
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(MuyeonTone.OR500).padding(vertical = 1.dp).testTag("job.photo.cover"),
    )
    Box(Modifier.align(Alignment.TopEnd).size(30.dp).clickable(onClick = onRemove).testTag("job.photo.remove"), Alignment.Center) {
        Box(Modifier.size(20.dp).clip(CircleShape).background(Color.Black.copy(alpha = .55f)), Alignment.Center) {
            Image(painterResource(R.drawable.ic_pv_close), stringResource(R.string.job_form_photo_remove), colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(10.dp))
        }
    }
}

@Composable
private fun JobPhotoAdd(count: Int, uploading: Boolean, onAdd: () -> Unit) = Column(
    Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)).background(MuyeonTone.OR50).border(1.dp, MuyeonTone.OR200, RoundedCornerShape(10.dp))
        .clickable(enabled = !uploading, onClick = onAdd).testTag("job.photo.add"),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
) {
    if (uploading) CircularProgressIndicator(color = MuyeonTone.OR500, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
    else {
        Image(painterResource(R.drawable.ic_pv_plus), stringResource(R.string.job_form_photo_add), colorFilter = ColorFilter.tint(MuyeonTone.OR700), modifier = Modifier.size(16.dp))
        Text("$count/$IMAGES_MAX", style = AppTypography.Caption12, color = MuyeonTone.OR700)
    }
}
