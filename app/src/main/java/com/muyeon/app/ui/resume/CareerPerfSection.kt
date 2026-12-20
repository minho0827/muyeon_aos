package com.muyeon.app.ui.resume

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.animation.animateContentSize
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import coil3.compose.AsyncImage
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.UploadImagePreparer
import com.muyeon.app.ui.jobposting.power.rememberReduceMotion
import com.muyeon.app.ui.quote.QuoteUi
import com.muyeon.app.ui.theme.AppColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val HL = Color(0xFFFBD3B4)
private val BAR = Color(0xFFF58232)
private val TINT = Color(0xFFFFF6EF)
private val Ease = CubicBezierEasing(.3f, .7f, .3f, 1f)
private val Gray = Color(0xFF9C8E84)
private val Ink = Color(0xFF3A2A22)
private const val BAR_MS = 450
private const val BAR_GAP_MS = 80

/** 막대 · 말풍선 · 연 줄 기기 기록 — iOS 와 같은 키. */
private object CareerHintPrefs {
    private fun p(c: Context) = c.getSharedPreferences("muyeon.career", Context.MODE_PRIVATE)
    fun tipSeen(c: Context) = p(c).getBoolean("career_tip_seen", false)
    fun setTipSeen(c: Context) = p(c).edit().putBoolean("career_tip_seen", true).apply()
    fun barIntro(c: Context) = p(c).getBoolean("career_bar_intro", false)
    fun setBarIntro(c: Context) = p(c).edit().putBoolean("career_bar_intro", true).apply()
    fun seenIds(c: Context): List<Int> = CareerSeenIds.decode(p(c).getString("career_seen_perf_ids", null))
    fun saveSeenIds(c: Context, ids: List<Int>) = p(c).edit().putString("career_seen_perf_ids", CareerSeenIds.encode(ids)).apply()
}

/**
 * ★ 2026-12-19 프로필 공연 이력 — 그 자리에서 펼쳐지는 줄(B) + 형광펜(C) + 정보 수정 요청 · 사진 올리기 · 작품 연결(본인).
 *   - 작품이 연결된 줄만 누를 수 있다(왼쪽 주황 막대 + 연한 바탕 · 연 줄은 공연 이름에 형광펜). 한 번에 한 줄, 0.3초 펼침. 예매 · 상연 상태 · 이동 없음.
 *   - 연결 안 된 줄: 글만(남에게는 화살표 · 안내 없음). 본인에게만 작은 [사진 올리기] [작품 연결] · 보낸 요청이 기다리면 회색 "반영 대기".
 *   - 맨 아래 [정보 수정 요청] 하나.
 *   공연 정보가 하나도 연결 안 돼 있어도(지금 운영) 예전과 같은 글 줄로 그린다.
 */
@Composable
fun CareerPerfSection(
    perfs: List<PerfItem>,
    userId: Int,
    personName: String?,
    isOwner: Boolean,
    api: ResumeApi,
    onOpenProfile: (Int) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loggedIn = !api.token.isNullOrEmpty()
    var works by remember(userId) { mutableStateOf<Map<Int, CareerWork>>(emptyMap()) }
    var pendingKeys by remember(userId) { mutableStateOf<Set<String>>(emptySet()) }
    // 이 화면에서 연결한 줄(본인 [작품 연결] 뒤 바로 펼칠 수 있게).
    val localLinks = remember(userId) { mutableStateOf<Map<String, Int>>(emptyMap()) }
    val ids = perfs.mapNotNull { it.performanceId } + localLinks.value.values
    LaunchedEffect(userId, ids.toSet()) {
        if (ids.isEmpty()) return@LaunchedEffect
        api.careerWorks(ids, userId).onSuccess { list -> works = list.associateBy { it.id } }
    }
    LaunchedEffect(userId, isOwner) {
        if (!isOwner || !loggedIn) return@LaunchedEffect
        api.myFixRequests().onSuccess { list ->
            pendingKeys = list.filter { it.targetUserId == userId && it.section == "performance" && it.pending }
                .map { FixRequestRules.key(it.lineYear, it.lineTitle) }.toSet()
        }
    }
    var openIndex by remember(userId) { mutableIntStateOf(-1) }
    var sheetLine by remember { mutableStateOf<Int?>(null) } // -1 = 줄 고르기부터
    var linkLine by remember { mutableStateOf<Int?>(null) }
    val reduce = rememberReduceMotion()

    // 왼쪽 막대 — 이 기기에서 처음 이 칸이 화면에 60% 넘게 보일 때 위→아래로 한 번(줄마다 0.08초 차이).
    val linkedRank = perfs.map { lineWork(it, works, localLinks.value) != null }.runningFold(0) { a, b -> if (b) a + 1 else a }
    val linkedCount = linkedRank.last()
    val introDone = remember { CareerHintPrefs.barIntro(context) || reduce }
    val barClock = remember(userId) { Animatable(if (introDone) Float.MAX_VALUE else 0f) }
    var barStarted by remember(userId) { mutableStateOf(introDone) }
    var tip by remember { mutableStateOf(false) }
    var posKey by remember { mutableStateOf(0f to 0f) }
    val view = LocalView.current
    val firstLinked = perfs.indexOfFirst { lineWork(it, works, localLinks.value) != null }
    LaunchedEffect(posKey, linkedCount) {
        if (barStarted || linkedCount == 0) return@LaunchedEffect
        val (top, h) = posKey
        if (h <= 0f) return@LaunchedEffect
        val visible = (minOf(top + h, view.height.toFloat()) - maxOf(top, 0f)).coerceAtLeast(0f) / h
        if (visible < .6f) return@LaunchedEffect
        barStarted = true
        CareerHintPrefs.setBarIntro(context)
        val total = BAR_MS + BAR_GAP_MS * (linkedCount - 1)
        barClock.animateTo(total.toFloat(), tween(total, easing = androidx.compose.animation.core.LinearEasing))
        if (!CareerHintPrefs.tipSeen(context)) {
            CareerHintPrefs.setTipSeen(context)
            tip = true; delay(2400 + 200); tip = false
        }
    }
    fun barFraction(rank: Int): Float {
        val t = ((barClock.value - rank * BAR_GAP_MS) / BAR_MS).coerceIn(0f, 1f)
        return Ease.transform(t)
    }

    // 연 줄만 형광펜 — 눌러 연 공연 이름에 0.6초 왼쪽→오른쪽, 접어도 · 다시 와도 남음(이 기기 기록).
    var seenIds by remember { mutableStateOf(CareerHintPrefs.seenIds(context)) }
    var sweepId by remember { mutableStateOf<Int?>(null) }
    val sweep = remember { Animatable(1f) }

    Column(
        Modifier.fillMaxWidth().onGloballyPositioned { c -> val b = c.boundsInWindow(); posKey = b.top to b.height },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        perfs.forEachIndexed { i, pf ->
            val key = FixRequestRules.key(pf.year, pf.title)
            val work = lineWork(pf, works, localLinks.value)
            val text = FixRequestRules.lineText(pf)
            // ★ 12-19 컴포넌트 분리 — 줄 종류마다 따로 만든 컴포넌트를 고르기만 한다.
            when {
                work != null -> {
                    val open = openIndex == i
                    LinkedPerfRow(
                        pf = pf, work = work, text = text, open = open, reduce = reduce,
                        bar = barFraction(linkedRank[i]),
                        highlight = when {
                            work.id == sweepId -> sweep.value
                            work.id in seenIds -> 1f
                            else -> 0f
                        },
                        personName = personName, onOpenProfile = onOpenProfile,
                        onClick = {
                            tip = false
                            if (!open && work.id !in seenIds) {
                                seenIds = CareerSeenIds.add(seenIds, work.id)
                                CareerHintPrefs.saveSeenIds(context, seenIds)
                                if (!reduce) {
                                    sweepId = work.id
                                    scope.launch { sweep.snapTo(0f); sweep.animateTo(1f, tween(600, easing = Ease)) }
                                }
                            }
                            openIndex = if (open) -1 else i
                        },
                    )
                }
                isOwner -> OwnerPlainPerfRow(
                    text = text, index = i, pending = key in pendingKeys,
                    onLink = { linkLine = i }, onPhoto = { sheetLine = i },
                )
                else -> PlainPerfRow(text)
            }
        }
        // 공연 이력 칸 맨 아래 하나 — 비회원은 로그인부터.
        Text(
            "정보 수정 요청", style = small(Gray).copy(textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline),
            modifier = Modifier.padding(top = 10.dp).clickable(enabled = true) {
                if (!loggedIn) com.muyeon.app.ui.auth.LoginActivity.start(context, null) else sheetLine = -1
            }.padding(vertical = 6.dp).testTag("career.fixRequest"),
        )
    }

    sheetLine?.let { start ->
        val onSent: (String) -> Unit = { k -> pendingKeys = pendingKeys + k; sheetLine = null }
        // 본인 · 남 시트는 따로 만든 화면 — 여기서는 고르기만.
        if (isOwner) OwnerFixRequestSheet(perfs, start, userId, api, pendingKeys, onDismiss = { sheetLine = null }, onSent = onSent)
        else MemberFixRequestSheet(perfs, start, userId, api, pendingKeys, onDismiss = { sheetLine = null }, onSent = onSent)
    }
    linkLine?.let { li ->
        val pf = perfs.getOrNull(li)
        if (pf == null) linkLine = null
        else WorkLinkSheet(pf, api, onDismiss = { linkLine = null }, onLinked = { w ->
            works = works + (w.id to w)
            localLinks.value = localLinks.value + (FixRequestRules.key(pf.year, pf.title) to w.id)
            linkLine = null
        })
    }
}

/** 작품이 연결된 줄 — 누를 수 있는 줄 + 그 아래 펼침(사용자가 눌러 여는 펼침이라 0.3초 높이 · 투명도로 부드럽게). */
@Composable
private fun LinkedPerfRow(
    pf: PerfItem, work: CareerWork, text: String, open: Boolean, reduce: Boolean, bar: Float, highlight: Float,
    personName: String?, onOpenProfile: (Int) -> Unit, onClick: () -> Unit,
) {
    // 바깥 칸과 같은 2 사이(예전처럼 줄 · 펼침이 바깥 칸의 두 아이였을 때와 같은 간격).
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        LinkedLine(text = text, title = pf.title, open = open, bar = bar, highlight = highlight, onClick = onClick)
        AnimatedVisibility(
            open,
            enter = if (reduce) fadeIn(tween(0)) else expandVertically(tween(300)) + fadeIn(tween(300)),
            exit = if (reduce) fadeOut(tween(0)) else shrinkVertically(tween(300)) + fadeOut(tween(200)),
        ) { WorkDetail(pf, work, personName, onOpenProfile) }
    }
}

/** 연결 안 된 줄(남이 볼 때) — 글만. */
@Composable
private fun PlainPerfRow(text: String) {
    Row(Modifier.fillMaxWidth().heightIn(min = 28.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { BodyText(text) }
    }
}

/** 연결 안 된 줄(본인) — 글 + 오른쪽 [작품 연결] [사진 올리기] ↔ "반영 대기"(자리는 늘 같다 · 0.2초 흐려지며 바뀜). */
@Composable
private fun OwnerPlainPerfRow(text: String, index: Int, pending: Boolean, onLink: () -> Unit, onPhoto: () -> Unit) {
    val a by animateFloatAsState(if (pending) 1f else 0f, tween(200), label = "pending")
    Row(Modifier.fillMaxWidth().heightIn(min = 28.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { BodyText(text) }
        Box(contentAlignment = Alignment.CenterEnd) {
            Text("반영 대기", style = small(Gray), modifier = Modifier.fadeAlpha(a).testTag("career.pending.$index"))
            Row(Modifier.fadeAlpha(1f - a), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SmallTextButton("작품 연결", enabled = !pending, tag = "career.link.$index", onClick = onLink)
                SmallTextButton("사진 올리기", enabled = !pending, tag = "career.photo.$index", onClick = onPhoto)
            }
        }
    }
}

private fun lineWork(pf: PerfItem, works: Map<Int, CareerWork>, local: Map<String, Int>): CareerWork? =
    (pf.performanceId ?: local[FixRequestRules.key(pf.year, pf.title)])?.let { works[it] }

private fun small(c: Color) = TextStyle(fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, color = c)

@Composable
private fun SmallTextButton(text: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    Text(
        text, style = small(AppColors.Primary),
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick).padding(vertical = 6.dp).testTag(tag),
    )
}

/**
 * 누를 수 있는 줄 — 줄 전체 44 · 왼쪽 3dp 주황 막대(위아래 8 띄움) · 연주황→흰 바탕(80%) · 모서리 8.
 * 연 줄은 공연 이름 글 아래 45%에 형광펜(#FBD3B4). 막대 · 형광펜은 그리기만 해서 크기는 그대로.
 */
@Composable
private fun LinkedLine(text: String, title: String, open: Boolean, bar: Float, highlight: Float, onClick: () -> Unit) {
    var layout by remember { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(shape)
            .background(Brush.horizontalGradient(0f to TINT, .8f to Color.White))
            .drawBehind {
                if (bar > 0f) {
                    val inset = 8.dp.toPx()
                    val h = (size.height - inset * 2).coerceAtLeast(0f)
                    drawRoundRect(BAR, Offset(0f, inset), Size(3.dp.toPx(), h * bar), CornerRadius(2.dp.toPx()))
                }
            }
            .clickable(onClick = onClick)
            .semantics { contentDescription = "$text, " + (if (open) "접기" else "자세히 보기"); role = Role.Button }
            .padding(start = 12.dp, end = 8.dp)
            .testTag("career.line"),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text,
            fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, color = MuyeonColors.body,
            onTextLayout = { layout = it },
            modifier = Modifier.drawBehind {
                val l = layout ?: return@drawBehind
                if (highlight <= 0f || title.isBlank()) return@drawBehind
                val start = text.indexOf(title).takeIf { it >= 0 } ?: return@drawBehind
                val end = start + title.length
                val first = l.getLineForOffset(start)
                val last = l.getLineForOffset(end - 1)
                // 여러 줄이면 앞 줄부터 차례로 칠한다.
                val spans = (first..last).map { ln ->
                    val x0 = if (ln == first) l.getHorizontalPosition(start, true) else l.getLineLeft(ln)
                    val x1 = if (ln == last) l.getHorizontalPosition(end, true) else l.getLineRight(ln)
                    Triple(ln, minOf(x0, x1), maxOf(x0, x1))
                }
                val total = spans.sumOf { (it.third - it.second).toDouble() }.toFloat()
                var budget = total * highlight
                for ((ln, x0, x1) in spans) {
                    if (budget <= 0f) break
                    val w = minOf(x1 - x0, budget); budget -= w
                    val top = l.getLineTop(ln); val bottom = l.getLineBottom(ln)
                    val h = (bottom - top) * .45f
                    drawRect(HL, Offset(x0, bottom - h), Size(w, h))
                }
            },
        )
    }
}

/** "눌러서 자세히" 말풍선 — 겹쳐 뜨는 층(아래 줄을 밀지 않음). */
@Composable
private fun TipBubble() {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(200)); delay(2400); a.animateTo(0f, tween(200)) }
    Popup(alignment = Alignment.TopEnd, offset = androidx.compose.ui.unit.IntOffset(0, -60)) {
        Text(
            "눌러서 자세히", style = small(Color.White),
            modifier = Modifier.fadeAlpha(a.value).clip(RoundedCornerShape(10.dp)).background(Ink).padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

/** 펼친 내용 — 강사 출연 줄(연도 · 역 강조) + 작은 포스터 · 작품 정보 + 한 줄 요약([더보기]로 소개) 또는 소개 3줄 + 함께 출연한 무용연 회원. 빈 칸은 줄째 뺀다. */
@Composable
private fun WorkDetail(pf: PerfItem, w: CareerWork, personName: String?, onOpenProfile: (Int) -> Unit) {
    var showCoCast by remember(w.id) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFFAF7F4)).padding(14.dp)
            .testTag("career.detail"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            buildAnnotatedString {
                personName?.takeIf { it.isNotBlank() }?.let { append("$it · ") }
                withStyle(SpanStyle(color = AppColors.Primary, fontWeight = FontWeight.Bold)) { append(pf.year.ifBlank { w.year.orEmpty() }) }
                append(" ${pf.title.ifBlank { w.title }} 출연")
                if (pf.role.isNotBlank()) { append(" · "); withStyle(SpanStyle(color = AppColors.Primary, fontWeight = FontWeight.Bold)) { append(pf.role) } }
            },
            fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, lineHeight = 19.sp, color = Ink,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // 포스터가 없는 작품은 칸째 뺀다(펼친 뒤 바뀌지 않는 작품 정보 — 밀림 없음).
            w.posterUrl?.let { WorkPosterThumb(it, w.posterCredit) }
            WorkInfoColumn(w, Modifier.weight(1f))
        }
        // ★ 12-19 컴포넌트 분리 — 한 줄 요약(+[더보기]) · 소개 3줄은 따로 만든 컴포넌트.
        when {
            w.summary != null && w.hasMore -> WorkSummaryWithMore(w.id, w.summary, w.description.orEmpty())
            w.summary != null -> WorkSummaryOnly(w.summary)
            w.description != null -> WorkDescriptionShort(w.description)
        }
        if (w.fellows.isNotEmpty()) FellowsButton(w.fellows.size) { showCoCast = true }
    }
    if (showCoCast) CoCastScreen(w, onOpenProfile = onOpenProfile, onClose = { showCoCast = false })
}

@Composable
private fun WorkPosterThumb(url: String, credit: String?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        AsyncImage(
            QuoteUi.imageUrl(url), null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(64.dp, 90.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFFEFE7E1)),
        )
        credit?.let { Text(it, style = small(Gray).copy(fontSize = 9.5.sp, lineHeight = 12.sp), maxLines = 2, modifier = Modifier.width(64.dp).padding(top = 3.dp)) }
    }
}

@Composable
private fun WorkInfoColumn(w: CareerWork, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(w.title, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp, color = Color(0xFF161210))
        listOfNotNull(w.genre, w.company).joinToString(" · ").takeIf { it.isNotEmpty() }?.let { Text(it, style = small(Gray)) }
        listOfNotNull(w.venue, w.year).joinToString(" · ").takeIf { it.isNotEmpty() }?.let { Text(it, style = small(Gray)) }
    }
}

@Composable
private fun WorkSummaryText(summary: String) {
    Text(
        summary, fontFamily = customFontFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp,
        color = MuyeonColors.body, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("career.summary"),
    )
}

/** 한 줄 요약만(긴 소개 없음). */
@Composable
private fun WorkSummaryOnly(summary: String) {
    Column { WorkSummaryText(summary) }
}

/** 한 줄 요약 + [더보기] — 사용자가 눌러 여는 펼침(그 자리 아래 · 높이 · 투명도 0.2초). */
@Composable
private fun WorkSummaryWithMore(workId: Int, summary: String, description: String) {
    var more by remember(workId) { mutableStateOf(false) }
    Column {
        WorkSummaryText(summary)
        AnimatedVisibility(
            visible = more,
            enter = expandVertically(tween(200)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(200)) + fadeOut(tween(200)),
        ) {
            Text(
                description, fontFamily = customFontFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp,
                color = MuyeonColors.body, modifier = Modifier.padding(top = 6.dp).testTag("career.description"),
            )
        }
        Text(
            if (more) "접기" else "더보기",
            fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp,
            color = com.muyeon.app.ui.common.MuyeonTone.OR700, maxLines = 1, softWrap = false,
            modifier = Modifier.clickable { more = !more }.semantics { role = Role.Button }
                .padding(top = 4.dp, bottom = 2.dp).testTag("career.more"),
        )
    }
}

/** 요약이 없는 작품(예전 서버) — 소개 3줄. */
@Composable
private fun WorkDescriptionShort(description: String) {
    Text(description, fontFamily = customFontFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp, color = MuyeonColors.body, maxLines = 3, overflow = TextOverflow.Ellipsis)
}

/** 12-19 시안 A — 함께 출연한 무용연 회원 [N명 ›] 테두리 버튼. 누르면 흐린 포스터 + 출연자 카드 화면. */
@Composable
private fun FellowsButton(count: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(32.dp).clip(RoundedCornerShape(8.dp)).background(Color.White)
            .border(1.dp, com.muyeon.app.ui.common.MuyeonTone.OR200, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .semantics { role = Role.Button }
            .padding(horizontal = 12.dp)
            .testTag("career.fellows"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "함께 출연한 무용연 회원 ${count}명", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            fontFamily = customFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = com.muyeon.app.ui.common.MuyeonTone.OR700,
            modifier = Modifier.weight(1f),
        )
        Text("›", fontFamily = customFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = com.muyeon.app.ui.common.MuyeonTone.OR700)
    }
}

/**
 * 정보 수정 요청 시트(본인) — 줄 고르기 · 작품명 · 연도 · 공연장 · 메모 · 사진 최대 5장(사진 고르기, 전체 사진 권한 없음).
 *   ★ 12-19 컴포넌트 분리 — 본인 시트와 남 시트는 따로 만든 화면. 같은 틀([FixRequestSheetFrame])에 본인만의 칸을 끼운다.
 *   본인은 사진 1장 이상 또는 메모.
 */
@Composable
private fun OwnerFixRequestSheet(
    perfs: List<PerfItem>, startIndex: Int, userId: Int, api: ResumeApi, pendingKeys: Set<String>,
    onDismiss: () -> Unit, onSent: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var wTitle by remember { mutableStateOf("") }
    var wYear by remember { mutableStateOf("") }
    var wVenue by remember { mutableStateOf("") }
    val images = remember { mutableStateListOf<String>() }
    var uploading by remember { mutableStateOf(false) }
    var photoError by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(FixRequestRules.MAX_IMAGES)) { uris ->
        val room = FixRequestRules.MAX_IMAGES - images.size
        if (uris.isEmpty() || room <= 0) return@rememberLauncherForActivityResult
        uploading = true
        scope.launch {
            uris.take(room).forEach { u ->
                val bytes = UploadImagePreparer.prepare(context, u)
                if (bytes == null) photoError = "사진을 읽지 못함 · 10MB 이하로"
                else api.uploadImage(bytes).onSuccess { if (it.isNotBlank()) images.add(it) }.onFailure { photoError = it.message }
            }
            uploading = false
        }
    }
    FixRequestSheetFrame(
        perfs = perfs, startIndex = startIndex, owner = true, userId = userId, api = api, pendingKeys = pendingKeys,
        title = "공연 정보 요청", msgHint = "예: 졸업 공연 · 포스터와 프로그램북 첨부",
        imageCount = images.size, uploading = uploading, extraError = photoError,
        draftExtras = { d -> d.copy(workTitle = wTitle, workYear = wYear, workVenue = wVenue, images = images.toList()) },
        onDismiss = onDismiss, onSent = onSent,
        beforeMemo = {
            OwnerWorkFields(
                wTitle, { wTitle = it.take(80) }, wYear, { v -> wYear = v.filter(Char::isDigit).take(4) }, wVenue, { wVenue = it.take(60) },
            )
        },
        afterMemo = {
            OwnerPhotoRow(images, uploading) { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        },
    )
}

/** 정보 수정 요청 시트(남) — 줄 고르기 · 메모만(5자 이상). */
@Composable
private fun MemberFixRequestSheet(
    perfs: List<PerfItem>, startIndex: Int, userId: Int, api: ResumeApi, pendingKeys: Set<String>,
    onDismiss: () -> Unit, onSent: (String) -> Unit,
) {
    FixRequestSheetFrame(
        perfs = perfs, startIndex = startIndex, owner = false, userId = userId, api = api, pendingKeys = pendingKeys,
        title = "정보 수정 요청", msgHint = "예: 공연 연도는 2023",
        imageCount = 0, uploading = false, extraError = null, draftExtras = { it },
        onDismiss = onDismiss, onSent = onSent,
        beforeMemo = {}, afterMemo = {},
    )
}

/** 본인 시트 — 작품명 · 연도 · 공연장(선택). */
@Composable
private fun OwnerWorkFields(
    title: String, onTitle: (String) -> Unit, year: String, onYear: (String) -> Unit, venue: String, onVenue: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("작품명 · 연도 · 공연장 (선택)", style = small(Gray))
        Field(title, onTitle, "작품명", "career.fix.title")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { Field(year, onYear, "연도", "career.fix.year") }
            Box(Modifier.weight(2f)) { Field(venue, onVenue, "공연장", "career.fix.venue") }
        }
    }
}

/** 본인 시트 — 사진 최대 5장 줄. */
@Composable
private fun OwnerPhotoRow(images: MutableList<String>, uploading: Boolean, onAdd: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("사진 최대 ${FixRequestRules.MAX_IMAGES}장 · 포스터 · 프로그램북 · 티켓 · 무대 사진 캡처", style = small(Gray))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            images.forEachIndexed { i, url ->
                Box(Modifier.size(64.dp)) {
                    AsyncImage(QuoteUi.imageUrl(url), null, contentScale = ContentScale.Crop, modifier = Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)))
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(3.dp).size(20.dp).clip(CircleShape).background(Color(0x99000000))
                            .clickable { images.removeAt(i) }.testTag("career.fix.removeImage.$i"),
                        contentAlignment = Alignment.Center,
                    ) { Text("×", color = Color.White, fontSize = 13.sp) }
                }
            }
            val full = images.size >= FixRequestRules.MAX_IMAGES
            Box(
                Modifier.size(64.dp).fadeAlpha(if (full) .35f else 1f).clip(RoundedCornerShape(8.dp)).border(1.dp, Color(0xFFE6DDD6), RoundedCornerShape(8.dp))
                    .clickable(enabled = !full && !uploading, onClick = onAdd)
                    .testTag("career.fix.addImage"),
                contentAlignment = Alignment.Center,
            ) { Text(if (uploading) "…" else "+", fontFamily = customFontFamily, fontSize = 22.sp, color = Gray) }
        }
    }
}

/**
 * 정보 수정 요청 시트 틀 — 제목 · 줄 고르기 · [beforeMemo] · 메모 · [afterMemo] · 알림 한 줄(자리 유지) · [닫기] [보내기] 같은 크기.
 *   본인 · 남 시트가 같이 쓴다. 틀 안에는 누가 보는지에 따른 갈림이 없다(보내기 규칙 [FixRequestRules.canSend] 만 owner 를 받는다).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FixRequestSheetFrame(
    perfs: List<PerfItem>,
    startIndex: Int,
    owner: Boolean,
    userId: Int,
    api: ResumeApi,
    pendingKeys: Set<String>,
    title: String,
    msgHint: String,
    imageCount: Int,
    uploading: Boolean,
    extraError: String?,
    draftExtras: (FixRequestDraft) -> FixRequestDraft,
    onDismiss: () -> Unit,
    onSent: (String) -> Unit,
    beforeMemo: @Composable () -> Unit,
    afterMemo: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var line by remember { mutableIntStateOf(startIndex.coerceAtLeast(0)) }
    var msg by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var sendError by remember { mutableStateOf<String?>(null) }
    val error = sendError ?: extraError
    val pf = perfs.getOrNull(line)
    val key = pf?.let { FixRequestRules.key(it.year, it.title) }
    val blocked = key != null && key in pendingKeys
    val canSend = pf != null && !blocked && !sending && FixRequestRules.canSend(owner, msg, imageCount, uploading)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = Color.White) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 4.dp)
                .testTag("career.fixSheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF161210))
            // 줄 고르기 — 칩 줄(가로 넘김). 기다리는 요청이 있는 줄은 흐리게.
            Text("이력 줄", style = small(Gray))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                perfs.forEachIndexed { i, p ->
                    val sel = i == line
                    val pend = FixRequestRules.key(p.year, p.title) in pendingKeys
                    Text(
                        FixRequestRules.lineText(p) + if (pend) " · 반영 대기" else "",
                        style = small(if (sel) Color.White else Ink), maxLines = 1,
                        modifier = Modifier.fadeAlpha(if (pend && !sel) .5f else 1f).clip(RoundedCornerShape(16.dp))
                            .background(if (sel) Ink else Color(0xFFF4EFEA)).clickable { line = i }
                            .padding(horizontal = 12.dp, vertical = 8.dp).testTag("career.fix.line.$i"),
                    )
                }
            }
            beforeMemo()
            Text("메모 · 무엇이 다른지", style = small(Gray))
            Field(msg, { msg = it.take(FixRequestRules.MAX_MSG) }, msgHint, "career.fix.msg", minHeight = 88)
            Text("${msg.trim().length} / ${FixRequestRules.MAX_MSG}", style = small(Gray).copy(fontSize = 11.sp))
            afterMemo()
            Text(error ?: (if (blocked) "이 줄은 반영 대기 중" else " "), style = small(Gray), modifier = Modifier.fadeAlpha(if (error != null || blocked) 1f else 0f))
            Row(Modifier.fillMaxWidth().height(50.dp).padding(bottom = 0.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SheetButton("닫기", primary = false, enabled = true, tag = "career.fix.close", modifier = Modifier.weight(1f), onClick = onDismiss)
                SheetButton(if (sending) "보내는 중" else "보내기", primary = true, enabled = canSend, tag = "career.fix.send", modifier = Modifier.weight(1f)) {
                    val p = pf ?: return@SheetButton
                    sending = true; sendError = null
                    scope.launch {
                        api.sendFixRequest(
                            draftExtras(
                                FixRequestDraft(
                                    targetUserId = userId, section = "performance", lineYear = p.year, lineTitle = p.title,
                                    lineText = FixRequestRules.lineText(p), message = msg,
                                    workTitle = "", workYear = "", workVenue = "", images = emptyList(),
                                ),
                            ),
                        ).onSuccess {
                            android.widget.Toast.makeText(context, "요청 접수 · 반영되면 알림", android.widget.Toast.LENGTH_SHORT).show()
                            onSent(FixRequestRules.key(p.year, p.title))
                        }.onFailure {
                            sendError = if (it.message?.contains("429") == true || it.message?.contains("DAILY") == true) "같은 줄은 하루 한 번" else it.message ?: "보내지 못함"
                        }
                        sending = false
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** 본인 [작품 연결] — 검색해서 고르기(2자 이상). 목록에 없으면 [사진 올리기]로 요청. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkLinkSheet(pf: PerfItem, api: ResumeApi, onDismiss: () -> Unit, onLinked: (CareerWork) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf(pf.title) }
    var results by remember { mutableStateOf<List<CareerWork>?>(null) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(q) {
        if (q.trim().length < 2) { results = null; return@LaunchedEffect }
        delay(300)
        api.linkSearch(q).onSuccess { results = it }.onFailure { results = emptyList() }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color.White) {
        Column(
            Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal = 20.dp).testTag("career.linkSheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("작품 연결", fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF161210))
            Text(FixRequestRules.lineText(pf), style = small(Gray))
            Field(q, { q = it.take(40) }, "작품명 검색", "career.link.q")
            // ★ 12-19 결과 칸 — 빈 360 자리를 미리 잡는 건 과해서(사용자: 말도 안 되게 큰 자리는 예외) 내용만큼, 최대 360.
            //  크기 변화는 0.2초로 부드럽게. "없음" 안내는 같은 자리에 겹쳐 0.2초 흐려짐.
            val r = results
            Box(Modifier.fillMaxWidth().heightIn(min = 48.dp, max = 360.dp).animateContentSize(androidx.compose.animation.core.tween(200))) {
                LinkResultList(r.orEmpty(), busy) { w ->
                    busy = true
                    scope.launch {
                        api.linkPerformance(pf.year, pf.title, w.id)
                            .onSuccess { onLinked(w) }
                            .onFailure { android.widget.Toast.makeText(context, it.message ?: "연결하지 못함", android.widget.Toast.LENGTH_SHORT).show() }
                        busy = false
                    }
                }
                LinkEmptyNote(visible = r != null && r.isEmpty())
            }
            SheetButton("닫기", primary = false, enabled = true, tag = "career.link.close", modifier = Modifier.fillMaxWidth().height(50.dp), onClick = onDismiss)
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** 작품 검색 "없음" 안내 — 자리는 결과 칸 위에 겹쳐 두고 투명도만 0.2초. */
@Composable
private fun LinkEmptyNote(visible: Boolean) {
    val a by animateFloatAsState(if (visible) 1f else 0f, tween(200), label = "linkEmpty")
    Text("찾는 작품 없음 · [사진 올리기]로 요청", style = small(Gray), modifier = Modifier.fadeAlpha(a).padding(vertical = 12.dp))
}

/** 작품 검색 결과 목록. */
@Composable
private fun LinkResultList(list: List<CareerWork>, busy: Boolean, onPick: (CareerWork) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        list.forEach { w ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(enabled = !busy) { onPick(w) }
                    .padding(vertical = 8.dp).testTag("career.link.item.${w.id}"),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(QuoteUi.imageUrl(w.posterUrl ?: ""), null, contentScale = ContentScale.Crop,
                    modifier = Modifier.size(40.dp, 56.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFEFE7E1)))
                Column(Modifier.weight(1f)) {
                    Text(w.title, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(listOfNotNull(w.company, w.venue, w.year).joinToString(" · "), style = small(Gray), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, hint: String, tag: String, minHeight: Int = 44) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = minHeight.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, Color(0xFFE6DDD6), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        // 안내 글은 늘 그 자리에 두고 투명도만(넣고 빼지 않는다).
        Text(hint, fontFamily = customFontFamily, fontSize = 14.sp, color = Color(0xFFBFB3AA), modifier = Modifier.fadeAlpha(if (value.isEmpty()) 1f else 0f))
        BasicTextField(
            value, onChange,
            textStyle = TextStyle(fontFamily = customFontFamily, fontSize = 14.sp, lineHeight = 20.sp, color = Ink),
            modifier = Modifier.fillMaxWidth().testTag(tag),
        )
    }
}

@Composable
private fun SheetButton(text: String, primary: Boolean, enabled: Boolean, tag: String, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.fillMaxWidth().height(50.dp).clip(shape)
            .background(if (primary) AppColors.Primary else Color.White)
            .then(if (primary) Modifier else Modifier.border(1.dp, Color(0xFFE6DDD6), shape))
            .fadeAlpha(if (enabled) 1f else .4f)
            .clickable(enabled = enabled, onClick = onClick).testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = if (primary) Color.White else Ink, maxLines = 1)
    }
}
