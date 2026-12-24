package com.muyeon.app.ui.jobposting

import com.muyeon.app.ui.common.withoutMembershipCopy
import com.muyeon.app.ui.blocks.blockImeHideOnDrag
import com.muyeon.app.R
import com.muyeon.app.ui.common.requiredField
import com.muyeon.app.ui.common.RequiredHint
import com.muyeon.app.ui.common.market.AddressPickFields
import androidx.compose.ui.res.stringResource

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import com.muyeon.app.ui.lesson.LessonWizardApi
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.muyeon.app.ui.jobposting.power.keepPlace
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.aiList
import com.muyeon.app.ui.common.aiText
import com.muyeon.app.ui.quote.QuoteDialog
import com.muyeon.app.ui.quote.QuoteUi
import com.muyeon.app.ui.resume.ResumeOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 상세 이미지 최대 장수 — iOS JobFormData.imagesMax. */
internal const val IMAGES_MAX = 10

@Composable
internal fun SectionHead(title: String, sub: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            title,
            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp,
            lineHeight = 24.sp, color = MuyeonColors.textHead,
        )
        Text(
            sub,
            fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp,
            lineHeight = 16.sp, color = MuyeonColors.textSub,
        )
    }
}

/**
 * 상세 이미지(최대 10장) — 웹 JobCreate 의 "상세 이미지" 와 같은 images[].
 *  ⚠️ 가변폭 그리드는 이미지가 셀 폭을 밀어 서로 겹쳐 보인다 → 고정 정사각형 가로 스트립(iOS 와 동일).
 */
@Composable
internal fun DetailImages(
    images: List<String>,
    uploading: Boolean,
    onAdd: () -> Unit,
    onRemove: (Int) -> Unit,
    // 상세 페이지 이미지(detailImages) 칸도 같은 모양으로 쓴다.
    title: String = "상세 이미지",
    hint: String = "공고 상세에서 좌우로 넘겨보는 이미지예요.",
    // ★ 2026-11-08 묶음 2 — 학원 사진(8장)·캐스팅 자료(20장)도 같은 칸을 쓴다.
    max: Int = IMAGES_MAX,
) {
    val side = 96.dp
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                lineHeight = 18.sp, color = MuyeonColors.textHead,
            )
            Text(
                "${images.size}/$max",
                fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp,
                lineHeight = 15.sp, color = MuyeonColors.chevron,
            )
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (images.size < max) {
                Column(
                    Modifier.size(side).clip(RoundedCornerShape(10.dp)).background(Color(0xFFF7F7F7))
                        .border(1.dp, MuyeonColors.border, RoundedCornerShape(10.dp))
                        .clickable(enabled = !uploading, onClick = onAdd),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                ) {
                    if (uploading) {
                        CircularProgressIndicator(color = MuyeonColors.primary, modifier = Modifier.size(20.dp))
                    } else {
                        Icon(Icons.Filled.AddPhotoAlternate, null, tint = MuyeonColors.textSub, modifier = Modifier.size(20.dp))
                        Text(
                            "${images.size}/$max",
                            fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp,
                            lineHeight = 14.sp, color = MuyeonColors.textSub,
                        )
                    }
                }
            }
            images.forEachIndexed { idx, path ->
                Box {
                    AsyncImage(
                        QuoteUi.imageUrl(path), null, contentScale = ContentScale.Crop,
                        modifier = Modifier.size(side).clip(RoundedCornerShape(10.dp)),
                        placeholder = com.muyeon.app.ui.components.imageLoadingPainter(),
                    )
                    Icon(
                        Icons.Filled.Close, "삭제", tint = Color.White,
                        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(16.dp)
                            .clip(CircleShape).background(Color.Black.copy(alpha = 0.5f))
                            .clickable { onRemove(idx) },
                    )
                }
            }
        }
        Text(
            hint,
            fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp,
            lineHeight = 15.sp, color = MuyeonColors.chevron,
        )
    }
}


/** 파워 카드 글자 — 지금 쓰는 공고 값으로(제목이 비면 '채용 공고'). */
@Composable
internal fun powerCardText(form: JobForm): com.muyeon.app.ui.jobposting.power.PowerCardText =
    com.muyeon.app.ui.jobposting.power.powerCardText(
        genre = form.genre,
        salaryLabel = form.salary?.takeIf { it != "NEGOTIABLE" }?.let { JobFormOptions.salaryLabel(it) },
        pay = form.pay ?: form.salary?.let { JobFormOptions.salaryLabel(it) },
        title = form.title.ifBlank { "채용 공고" },
        region = form.region, days = form.days, time = form.time,
    )

