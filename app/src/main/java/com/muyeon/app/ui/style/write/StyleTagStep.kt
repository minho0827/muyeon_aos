package com.muyeon.app.ui.style.write

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.style.StyleWriteUiState
import com.muyeon.app.ui.style.components.StyleBrandLogo
import com.muyeon.app.ui.style.components.StyleTagEditHooks
import com.muyeon.app.ui.style.components.StyleTagIndicator
import com.muyeon.app.ui.style.components.tagIndicatorRect
import com.muyeon.app.ui.style.components.tagsHitControl
import androidx.compose.ui.platform.LocalDensity
import com.muyeon.app.ui.style.components.StyleTagOverlay
import com.muyeon.app.ui.style.components.imageRect
import com.muyeon.app.ui.style.components.styleThumb
import com.muyeon.app.ui.style.components.toImageRatio
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.style.StyleTag
import com.muyeon.domain.model.style.formatStylePrice

/**
 * ★ 2026-12-06 상품 태그 단계(참고 영상 21~68초) — 위 바(← · [다음]) · 사진 넘기기(첫 사진 비율, 아래 회색 띠에 막대 장 표시, 왼쪽 아래 태그 동그라미) ·
 *   테두리 버튼 [상품 태그 추가하기] · 태그 없으면 "상품 태그를 추가해 보세요" · 있으면 상품 줄(사진·이름·가격·[수정]·✕).
 *   사진 빈 곳을 누르면 그 자리에 태그 추가 시작(상품 찾기 시트). 태그 끌기는 [StyleTagOverlay] 편집 모드.
 */
@Composable
fun StyleTagStep(
    s: StyleWriteUiState,
    pager: PagerState,
    /** 고치기면 ✕, 새 글이면 null(뒤로 ←). */
    backIcon: Int?,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onTapAt: (Int, Float, Float) -> Unit,
    onAddTag: (Int) -> Unit,
    onDrag: (Int, Int, Float, Float) -> Unit,
    onRelease: (Int, Int) -> Unit,
    onEditTag: (Int, Int) -> Unit,
    onRemoveTag: (Int, Int) -> Unit,
) {
    val page = pager.currentPage.coerceIn(0, (s.images.size - 1).coerceAtLeast(0))
    var showTags by remember { mutableStateOf(true) }
    Column(Modifier.fillMaxSize().background(AppColors.Surface).navigationBarsPadding()) {
        StyleFlowTopBar(
            leftIcon = backIcon, leftLabel = stringResource(R.string.common_back), onLeft = onBack,
            right = { StyleFlowPill(stringResource(R.string.style_next), dark = false, enabled = s.images.isNotEmpty(), loading = false, tag = "style.tag.next", onClick = onNext) },
        )
        BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(s.frame).background(AppColors.ImagePlaceholder)) {
            // ★ 12-06 왼쪽 아래 태그 버튼이 지금 사진의 점·말풍선과 겹치면 흐리게
            val density = LocalDensity.current.density
            val bw = constraints.maxWidth.toFloat()
            val bh = constraints.maxHeight.toFloat()
            val cur = s.images.getOrNull(pager.currentPage)
            val dimIndicator = showTags && cur != null &&
                tagsHitControl(tagIndicatorRect(bh, density), bw, bh, cur.photo.aspect, cur.tags, density, ContentScale.Fit)
            HorizontalPager(pager, Modifier.fillMaxSize(), key = { it }) { p ->
                val img = s.images.getOrNull(p) ?: return@HorizontalPager
                // ★ 12-06 iOS 와 같게 — 틀은 첫 사진 비율, 비율이 다른 사진(고치기에서 섞인 글)은 틀 안에 맞춰 통째로 보인다.
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                BoxWithConstraints(Modifier.aspectRatio(img.photo.aspect)) {
                    val w = constraints.maxWidth.toFloat()
                    val h = constraints.maxHeight.toFloat()
                    val latest by rememberUpdatedState(img)
                    Box(
                        Modifier.fillMaxSize().testTag("style.tag.photo").pointerInput(w, h, p) {
                            detectTapGestures { o ->
                                val rect = imageRect(w, h, latest.photo.aspect, ContentScale.Crop)
                                toImageRatio(rect, o.x, o.y, w, h)?.let { (x, y) -> onTapAt(p, x, y) }
                            }
                        },
                    ) {
                        RemoteImage(img.photo.url, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        StyleTagOverlay(
                            img.tags, visible = showTags, imageAspect = img.photo.aspect, contentScale = ContentScale.Crop, animMillis = 200,
                            edit = StyleTagEditHooks(
                                onDrag = { ti, x, y -> onDrag(p, ti, x, y) },
                                onTap = { ti -> onEditTag(p, ti) },
                                onRelease = { ti -> onRelease(p, ti) },
                                freshIndex = s.freshTag?.takeIf { it.first == p }?.second,
                            ),
                        )
                    }
                }
                }
            }
            StyleTagIndicator(showTags, Modifier.align(Alignment.BottomStart), dimmed = dimIndicator) { showTags = !showTags }
        }
        // 사진 아래 회색 띠 — 막대 모양 장 표시
        Box(Modifier.fillMaxWidth().height(22.dp).background(AppColors.SurfaceMuted), contentAlignment = Alignment.Center) {
            if (s.images.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(s.images.size) { i ->
                    Box(Modifier.width(14.dp).height(2.dp).clip(RoundedCornerShape(1.dp)).background(if (i == page) AppColors.TextHead else AppColors.DividerStrong))
                }
            }
        }
        Box(
            Modifier.padding(Dimensions.spacingM).fillMaxWidth().height(40.dp).clip(RoundedCornerShape(8.dp))
                .border(1.dp, AppColors.ChipBorder, RoundedCornerShape(8.dp)).clickable { onAddTag(page) }.testTag("style.tag.addButton"),
            contentAlignment = Alignment.Center,
        ) { Text(stringResource(R.string.style_tag_add), style = AppTypography.Sub13SemiBold, color = AppColors.TextHead) }
        val tags = s.images.getOrNull(page)?.tags.orEmpty()
        if (tags.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.TopCenter) {
                Text(stringResource(R.string.style_tag_empty), style = AppTypography.Sub13, color = AppColors.TextHint, textAlign = TextAlign.Center)
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = Dimensions.spacingM, vertical = 4.dp)) {
                items(tags.size, key = { "$page-$it" }) { i ->
                    StyleTagProductRow(tags[i], onEdit = { onEditTag(page, i) }, onRemove = { onRemoveTag(page, i) })
                }
            }
        }
    }
}

/** 상품 줄 — 사진 · 이름 · 가격(없으면 "-") · 브랜드 · [수정](밑줄) · 오른쪽 ✕. */
@Composable
fun StyleTagProductRow(tag: StyleTag, onEdit: () -> Unit, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag("style.tag.row"), verticalAlignment = Alignment.CenterVertically) {
        ProductThumb(tag.productImage, tag.shownLogo, 48)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text((tag.name ?: tag.brand).orEmpty(), style = AppTypography.Sub13, color = AppColors.TextHead, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                tag.price?.let { stringResource(R.string.style_price_format, formatStylePrice(it)) } ?: stringResource(R.string.style_price_none),
                style = AppTypography.Sub13SemiBold, color = AppColors.TextHead,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tag.brand?.takeIf { tag.name != null }?.let {
                    Text(it, style = AppTypography.Caption12, color = AppColors.TextHint, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                }
                Text(
                    stringResource(R.string.style_tag_row_edit), style = AppTypography.Caption12.copy(textDecoration = TextDecoration.Underline),
                    color = AppColors.TextSub, modifier = Modifier.clickable(onClick = onEdit).testTag("style.tag.row.edit"),
                )
            }
        }
        Box(Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onRemove).testTag("style.tag.row.remove"), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Cancel, stringResource(R.string.style_tag_row_remove), tint = AppColors.DividerStrong, modifier = Modifier.size(20.dp))
        }
    }
}

/** 상품 사진 → 브랜드 로고 → 회색 네모 + 태그 아이콘. */
@Composable
fun ProductThumb(productImage: String?, logo: String?, sizeDp: Int) {
    val size = sizeDp.dp
    val shape = RoundedCornerShape(6.dp)
    when {
        productImage != null -> Box(Modifier.size(size).clip(shape).background(AppColors.SurfaceMuted)) {
            RemoteImage(styleThumb(productImage), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        logo != null -> StyleBrandLogo(logo, size)
        else -> Box(Modifier.size(size).clip(shape).background(AppColors.SurfaceMuted), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.LocalOffer, null, tint = AppColors.TextHint, modifier = Modifier.size(sizeDp.dp / 2))
        }
    }
}
