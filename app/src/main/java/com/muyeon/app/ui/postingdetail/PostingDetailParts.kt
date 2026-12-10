package com.muyeon.app.ui.postingdetail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.ImageViewerActivity
import com.muyeon.app.ui.common.market.MarketMapCard
import com.muyeon.app.ui.components.HeroImage
import com.muyeon.app.ui.components.LevelBadge
import com.muyeon.app.ui.format.ImageUrls
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import org.json.JSONArray

// 공고 상세 세 화면(채용·대타·공연)이 같이 쓰는 조각.

private val BOX_RADIUS = RoundedCornerShape(Dimensions.cardRadius)
private val FIELD_RADIUS = RoundedCornerShape(Dimensions.buttonRadius)

/** 대표 사진 — 누르면 크게 보기. */
@Composable
internal fun PostingImages(images: List<String>) {
    if (images.isEmpty()) return
    val ctx = LocalContext.current
    val urls = images.mapNotNull(ImageUrls::resolve)
    HeroImage(
        urls, Modifier.padding(horizontal = Dimensions.gutter).padding(top = Dimensions.spacingM).clip(BOX_RADIUS), ratio = IMAGE_RATIO,
        onOpen = { ImageViewerActivity.start(ctx, JSONArray(urls).toString(), it, false) },
    )
}

internal const val IMAGE_RATIO = 16f / 9f

/** 낱말 중간에서 줄이 바뀌지 않게(웹 word-break: keep-all). */
private val KEEP_WORDS = LineBreak(LineBreak.Strategy.Simple, LineBreak.Strictness.Default, LineBreak.WordBreak.Phrase)

/** 칩 · 제목 · 종류마다 다른 줄([extra]) · 아래 구분선. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PostingHead(chips: List<HeadChip>, title: String, extra: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter).padding(top = Dimensions.spacingXL), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingXS), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXS)) {
            chips.forEach { LevelBadge(it.text, it.level) }
        }
        Text(title, style = AppTypography.Title20.copy(lineBreak = KEEP_WORDS), color = AppColors.TextHead)
        extra()
        HorizontalDivider(Modifier.padding(top = Dimensions.spacingM), color = AppColors.Divider)
    }
}

/** 머리의 보조 줄 — 값이 있을 때만. */
@Composable
internal fun HeadLine(text: String?) {
    if (!text.isNullOrBlank()) Text(text, style = AppTypography.Body14, color = AppColors.TextSub)
}

// ── 본문 줄 ──

/** 순서대로 — 보통 공고(라벨 + 회색 상자). */
@Composable
internal fun PostingItems(items: List<PostingItem>, onOpenUrl: (String) -> Unit, onHistory: (List<String>) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter).padding(top = Dimensions.spacingXXL), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXL)) {
        items.forEach { PostingItemView(it, onOpenUrl, onHistory) }
    }
}

@Composable
private fun PostingItemView(item: PostingItem, onOpenUrl: (String) -> Unit, onHistory: (List<String>) -> Unit) = when (item) {
    is PostingItem.Section -> SectionTitle(stringResource(item.title))
    is PostingItem.Field -> LabeledBox(stringResource(item.label), item.value, Dimensions.spacingM)
    is PostingItem.Area -> LabeledBox(stringResource(item.label), item.value, Dimensions.spacingL)
    is PostingItem.Link -> LabeledLink(stringResource(item.label), stringResource(item.text)) { onOpenUrl(item.url) }
    is PostingItem.Note -> Text(stringResource(item.text), style = AppTypography.Sub13, color = AppColors.TextSub)
    is PostingItem.PayChange -> PayChangeLine(item, onHistory)
}

@Composable
internal fun SectionTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, style = AppTypography.Section16, color = AppColors.TextHead, modifier = modifier)

@Composable
private fun LabeledBox(label: String, value: String, padding: androidx.compose.ui.unit.Dp) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
        FieldLabel(label)
        Text(
            value, style = AppTypography.Chip14, color = AppColors.TextBody,
            modifier = Modifier.fillMaxWidth().background(AppColors.SurfaceMuted, FIELD_RADIUS).border(1.dp, AppColors.ChipBorder, FIELD_RADIUS)
                .heightIn(min = 48.dp).wrapContentHeight().padding(horizontal = padding, vertical = 14.dp),
        )
    }
}

@Composable
private fun FieldLabel(text: String) = Text(text, style = AppTypography.Chip14, color = AppColors.TextSub, modifier = Modifier.padding(horizontal = Dimensions.spacingXS))

@Composable
private fun LabeledLink(label: String, text: String, onClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXS)) {
        FieldLabel(label)
        UnderlineLink(text, onClick)
    }
}

/** 밑줄 글자 링크(웹 .t-btn). */
@Composable
internal fun UnderlineLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) = Text(
    text, style = AppTypography.Body14SemiBold.copy(textDecoration = TextDecoration.Underline), color = AppColors.TextSub,
    modifier = modifier.clip(RoundedCornerShape(Dimensions.spacingS)).clickable(onClick = onClick).padding(horizontal = Dimensions.spacingXS, vertical = Dimensions.spacingS),
)

@Composable
private fun PayChangeLine(item: PostingItem.PayChange, onHistory: (List<String>) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXS)) {
        if (item.before != null) Text(
            buildAnnotatedString {
                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append(item.before) }
                append(item.after.orEmpty())
            },
            style = AppTypography.Sub13, color = AppColors.TextSub,
        )
        if (item.history.isNotEmpty()) UnderlineLink(stringResource(R.string.posting_pay_history_count, item.history.size), { onHistory(item.history) })
    }
}

/** 프로필 멤버십 공고 — 상자 없이 제목 + 라벨·값 한 줄씩. */
@Composable
internal fun PostingProfileItems(items: List<PostingItem>) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter).padding(top = Dimensions.spacingXXL), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM)) {
        items.forEach { ProfileItemView(it) }
    }
}

@Composable
private fun ProfileItemView(item: PostingItem) = when (item) {
    is PostingItem.Section -> SectionTitle(stringResource(item.title))
    is PostingItem.Field -> ProfileRow(stringResource(item.label), item.value)
    is PostingItem.Area -> Column(Modifier.padding(top = Dimensions.spacingM), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
        SectionTitle(stringResource(item.label))
        Text(item.value, style = AppTypography.Body15, color = AppColors.TextBody)
    }
    is PostingItem.Link, is PostingItem.Note, is PostingItem.PayChange -> Unit
}

@Composable
private fun ProfileRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingM)) {
        Text(label, style = AppTypography.Body14, color = AppColors.TextSub, modifier = Modifier.widthIn(min = 96.dp, max = 120.dp))
        Text(value, style = AppTypography.Body15Medium, color = AppColors.TextHead, modifier = Modifier.weight(1f))
    }
}

// ── 위치 · 아래 섹션 ──

@Composable
internal fun PostingLocationSection(loc: PostingLocation?) {
    if (loc == null) return
    Column(Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter).padding(top = Dimensions.sectionGap), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM)) {
        SectionTitle(stringResource(R.string.posting_location))
        MarketMapCard(loc.name, loc.address.takeIf { it != loc.name }, loc.lat, loc.lng)
    }
}

/** 제목(18) + 오른쪽 링크 + 내용 — 학원 정보 · 비슷한 공고. */
@Composable
internal fun PostingSection(title: String, modifier: Modifier = Modifier, more: String? = null, onMore: () -> Unit = {}, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter).padding(top = Dimensions.sectionGap), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = AppTypography.Title18, color = AppColors.TextHead, modifier = Modifier.weight(1f))
            if (more != null) Text(more, style = AppTypography.Sub13SemiBold, color = AppColors.Primary,
                modifier = Modifier.clip(RoundedCornerShape(Dimensions.spacingS)).clickable(onClick = onMore).padding(Dimensions.spacingS))
        }
        content()
        HorizontalDivider(Modifier.padding(top = Dimensions.spacingM), color = AppColors.Divider)
    }
}

/** 작은 공고 카드 목록 — 제목 / D-day · 학원 · 지역 · 급여. */
@Composable
internal fun MiniPostingList(items: List<MiniPosting>, onOpen: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
        items.forEach { p -> MiniPostingCard(p) { onOpen(p.id) } }
    }
}

@Composable
private fun MiniPostingCard(p: MiniPosting, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(FIELD_RADIUS).border(1.dp, AppColors.DividerStrong, FIELD_RADIUS).clickable(onClick = onClick)
            .padding(horizontal = Dimensions.spacingL, vertical = Dimensions.spacingM).testTag("posting.mini.${p.id}"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXS)) {
            Text(p.title, style = AppTypography.Body14SemiBold.copy(fontWeight = FontWeight.Bold), color = AppColors.TextHead)
            val label = p.deadline?.label
            if (label != null || p.meta.isNotEmpty()) Text(
                buildAnnotatedString {
                    if (label != null) {
                        withStyle(SpanStyle(color = deadlineColor(p.deadline), fontWeight = FontWeight.Bold)) { append(label) }
                        if (p.meta.isNotEmpty()) append(" · ")
                    }
                    append(p.meta)
                },
                style = AppTypography.Sub13, color = AppColors.TextSub,
            )
        }
        Icon(painterResource(R.drawable.ic_web_arrow), null, tint = AppColors.IconOff, modifier = Modifier.size(Dimensions.iconS).rotate(-90f))
    }
}

private fun deadlineColor(d: DeadlineInfo) = when {
    d.closed -> AppColors.TextDisabled
    d.urgent -> AppColors.Danger
    else -> AppColors.Primary
}

/** 비슷한 공고 — 없으면 그리지 않는다. */
@Composable
internal fun SimilarSection(kind: DetailKind, items: List<MiniPosting>, onOpen: (Int) -> Unit, modifier: Modifier = Modifier) {
    if (items.isEmpty()) return
    PostingSection(stringResource(kind.similarTitle), modifier) { MiniPostingList(items, onOpen) }
}

@Composable
internal fun ReportRow(onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(top = Dimensions.spacingXXL), Alignment.Center) {
        UnderlineLink(stringResource(R.string.report_button), onClick, Modifier.testTag("posting.report"))
    }
}

/** 작성자 — 받은 지원자 N명(받은 지원 목록으로). */
@Composable
internal fun ReceivedCard(count: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter).padding(top = Dimensions.sectionGap).clip(BOX_RADIUS)
            .border(1.dp, AppColors.DividerStrong, BOX_RADIUS).clickable(onClick = onClick).padding(Dimensions.spacingL),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXS)) {
            Text(stringResource(R.string.posting_received_count, count), style = AppTypography.Section16, color = AppColors.TextHead)
            Text(stringResource(R.string.posting_received_desc), style = AppTypography.Sub13, color = AppColors.TextSub)
        }
        Icon(painterResource(R.drawable.ic_web_arrow), null, tint = AppColors.IconOff, modifier = Modifier.size(Dimensions.iconS).rotate(-90f))
    }
}

/** 맨 위로 — 흰 동그라미 + 앱의 화살표 그림. */
@Composable
internal fun ToTopButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(Dimensions.floatingSize).clip(CircleShape).background(AppColors.Surface).border(1.dp, AppColors.ChipBorder, CircleShape)
            .clickable(onClick = onClick).testTag("posting.top"),
        Alignment.Center,
    ) {
        Icon(painterResource(R.drawable.ic_web_arrow), stringResource(R.string.posting_to_top), tint = AppColors.TextHead, modifier = Modifier.size(Dimensions.iconL).rotate(180f))
    }
}
