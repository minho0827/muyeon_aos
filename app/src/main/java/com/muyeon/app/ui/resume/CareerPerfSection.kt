package com.muyeon.app.ui.resume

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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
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

private val HL = Color(0xFFFFD9BC)
private val ARROW = Color(0xFFC9B8AA)
private val DOT = Color(0xFFF2B488)
private val Ease = CubicBezierEasing(.2f, .8f, .2f, 1f)
private val Gray = Color(0xFF9C8E84)
private val Ink = Color(0xFF3A2A22)

/** 형광펜 · 말풍선 기기 기록 — iOS 와 같은 키. */
private object CareerHintPrefs {
    private fun p(c: Context) = c.getSharedPreferences("muyeon.career", Context.MODE_PRIVATE)
    fun tipSeen(c: Context) = p(c).getBoolean("career_tip_seen", false)
    fun setTipSeen(c: Context) = p(c).edit().putBoolean("career_tip_seen", true).apply()
    fun tapped(c: Context) = p(c).getBoolean("career_tapped", false)
    fun setTapped(c: Context) = p(c).edit().putBoolean("career_tapped", true).apply()
}

/**
 * ★ 2026-12-19 프로필 공연 이력 — 그 자리에서 펼쳐지는 줄(B) + 형광펜(C) + 정보 수정 요청 · 사진 올리기 · 작품 연결(본인).
 *   - 작품이 연결된 줄만 누를 수 있다(› · 점선 밑줄). 한 번에 한 줄, 0.3초 펼침. 예매 · 상연 상태 · 이동 없음.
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

    // 형광펜 — 이 칸이 화면에 60% 넘게 보이고 1.2초 멈추면 첫 누를 수 있는 줄에 한 번.
    val tapped = remember { mutableStateOf(CareerHintPrefs.tapped(context)) }
    val hl = remember(userId) { Animatable(if (tapped.value || reduce) 1f else 0f) }
    var hlStarted by remember(userId) { mutableStateOf(tapped.value || reduce) }
    var tip by remember { mutableStateOf(false) }
    var posKey by remember { mutableStateOf(0f to 0f) }
    val view = LocalView.current
    val firstLinked = perfs.indexOfFirst { lineWork(it, works, localLinks.value) != null }
    LaunchedEffect(posKey, firstLinked) {
        if (hlStarted || firstLinked < 0) return@LaunchedEffect
        val (top, h) = posKey
        if (h <= 0f) return@LaunchedEffect
        val visible = (minOf(top + h, view.height.toFloat()) - maxOf(top, 0f)).coerceAtLeast(0f) / h
        if (visible < .6f) return@LaunchedEffect
        delay(1200)
        hlStarted = true
        hl.animateTo(1f, tween(520, easing = Ease))
        if (!CareerHintPrefs.tipSeen(context)) {
            CareerHintPrefs.setTipSeen(context)
            tip = true; delay(2400 + 200); tip = false
        }
    }

    Column(
        Modifier.fillMaxWidth().onGloballyPositioned { c -> val b = c.boundsInWindow(); posKey = b.top to b.height },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        perfs.forEachIndexed { i, pf ->
            val key = FixRequestRules.key(pf.year, pf.title)
            val work = lineWork(pf, works, localLinks.value)
            val text = FixRequestRules.lineText(pf)
            if (work != null) {
                val open = openIndex == i
                Box {
                    LinkedLine(
                        text = text, open = open, highlight = if (i == firstLinked) hl.value else 0f,
                        onClick = {
                            if (!tapped.value) { tapped.value = true; CareerHintPrefs.setTapped(context) }
                            scope.launch { hl.snapTo(1f) }; hlStarted = true; tip = false
                            openIndex = if (open) -1 else i
                        },
                    )
                    if (tip && i == firstLinked) TipBubble()
                }
                AnimatedVisibility(
                    open,
                    enter = if (reduce) fadeIn(tween(0)) else expandVertically(tween(300)) + fadeIn(tween(300)),
                    exit = if (reduce) fadeOut(tween(0)) else shrinkVertically(tween(300)) + fadeOut(tween(200)),
                ) { WorkDetail(pf, work, personName, onOpenProfile) }
            } else {
                Row(Modifier.fillMaxWidth().heightIn(min = 28.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { BodyText(text) }
                    if (isOwner) {
                        val pending = key in pendingKeys
                        // 자리는 늘 같다 — [사진 올리기] ↔ "반영 대기" 0.2초 흐려지며 바뀜.
                        val a by animateFloatAsState(if (pending) 1f else 0f, tween(200), label = "pending")
                        Box(contentAlignment = Alignment.CenterEnd) {
                            Text("반영 대기", style = small(Gray), modifier = Modifier.alpha(a).testTag("career.pending.$i"))
                            Row(Modifier.alpha(1f - a), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                SmallTextButton("작품 연결", enabled = !pending, tag = "career.link.$i") { linkLine = i }
                                SmallTextButton("사진 올리기", enabled = !pending, tag = "career.photo.$i") { sheetLine = i }
                            }
                        }
                    }
                }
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
        FixRequestSheet(
            perfs = perfs, startIndex = start, owner = isOwner, userId = userId, api = api,
            pendingKeys = pendingKeys,
            onDismiss = { sheetLine = null },
            onSent = { k -> pendingKeys = pendingKeys + k; sheetLine = null },
        )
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

/** 누를 수 있는 줄 — 줄 전체 44 · 글 아래 점선(OR200) · 끝 ›(#C9B8AA) · 형광펜(글 아래 42%). */
@Composable
private fun LinkedLine(text: String, open: Boolean, highlight: Float, onClick: () -> Unit) {
    val rot by animateFloatAsState(if (open) 90f else 0f, tween(300), label = "arrow")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(onClick = onClick)
            .semantics { contentDescription = "$text, 자세히 보기"; role = Role.Button }
            .testTag("career.line"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, color = MuyeonColors.body,
            modifier = Modifier.weight(1f, fill = false).drawBehind {
                if (highlight > 0f) {
                    val h = size.height * .42f
                    drawRect(HL, Offset(0f, size.height - h), Size(size.width * highlight, h))
                }
                val y = size.height - 1.dp.toPx()
                drawLine(DOT, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())))
            },
        )
        Spacer(Modifier.weight(0.0001f))
        Text(
            "›", fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = ARROW,
            modifier = Modifier.padding(start = 8.dp).graphicsLayer { rotationZ = rot },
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
            modifier = Modifier.alpha(a.value).clip(RoundedCornerShape(10.dp)).background(Ink).padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

/** 펼친 내용 — 강사 출연 줄(연도 · 역 강조) + 작은 포스터 · 작품 정보 + 소개 3줄 + 함께 출연한 무용연 회원. 빈 칸은 줄째 뺀다. */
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
            if (w.posterUrl != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AsyncImage(
                        QuoteUi.imageUrl(w.posterUrl), null, contentScale = ContentScale.Crop,
                        modifier = Modifier.size(64.dp, 90.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFFEFE7E1)),
                    )
                    w.posterCredit?.let { Text(it, style = small(Gray).copy(fontSize = 9.5.sp, lineHeight = 12.sp), maxLines = 2, modifier = Modifier.width(64.dp).padding(top = 3.dp)) }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(w.title, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp, color = Color(0xFF161210))
                listOfNotNull(w.genre, w.company).joinToString(" · ").takeIf { it.isNotEmpty() }?.let { Text(it, style = small(Gray)) }
                listOfNotNull(w.venue, w.year).joinToString(" · ").takeIf { it.isNotEmpty() }?.let { Text(it, style = small(Gray)) }
            }
        }
        w.description?.let {
            Text(it, fontFamily = customFontFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp, color = MuyeonColors.body, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        if (w.fellows.isNotEmpty()) {
            // 12-19 시안 A — 사진 줄 대신 테두리 버튼 하나. 누르면 흐린 포스터 + 출연자 카드 화면.
            Row(
                Modifier.fillMaxWidth().height(32.dp).clip(RoundedCornerShape(8.dp)).background(Color.White)
                    .border(1.dp, com.muyeon.app.ui.common.MuyeonTone.OR200, RoundedCornerShape(8.dp))
                    .clickable { showCoCast = true }
                    .semantics { role = Role.Button }
                    .padding(horizontal = 12.dp)
                    .testTag("career.fellows"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "함께 출연한 무용연 회원 ${w.fellows.size}명", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                    fontFamily = customFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = com.muyeon.app.ui.common.MuyeonTone.OR700,
                    modifier = Modifier.weight(1f),
                )
                Text("›", fontFamily = customFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = com.muyeon.app.ui.common.MuyeonTone.OR700)
            }
        }
    }
    if (showCoCast) CoCastScreen(w, onOpenProfile = onOpenProfile, onClose = { showCoCast = false })
}

/**
 * 정보 수정 요청 시트 — 줄 고르기 · (주인) 작품명 · 연도 · 공연장 · 메모 · 사진 최대 5장(사진 고르기, 전체 사진 권한 없음).
 *   [닫기] [보내기] 같은 크기. 주인은 사진 1장 이상 또는 메모, 남은 메모 5자 이상.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FixRequestSheet(
    perfs: List<PerfItem>,
    startIndex: Int,
    owner: Boolean,
    userId: Int,
    api: ResumeApi,
    pendingKeys: Set<String>,
    onDismiss: () -> Unit,
    onSent: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var line by remember { mutableIntStateOf(startIndex.coerceAtLeast(0)) }
    var msg by remember { mutableStateOf("") }
    var wTitle by remember { mutableStateOf("") }
    var wYear by remember { mutableStateOf("") }
    var wVenue by remember { mutableStateOf("") }
    val images = remember { mutableStateListOf<String>() }
    var uploading by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(FixRequestRules.MAX_IMAGES)) { uris ->
        val room = FixRequestRules.MAX_IMAGES - images.size
        if (uris.isEmpty() || room <= 0) return@rememberLauncherForActivityResult
        uploading = true
        scope.launch {
            uris.take(room).forEach { u ->
                val bytes = UploadImagePreparer.prepare(context, u)
                if (bytes == null) error = "사진을 읽지 못함 · 10MB 이하로"
                else api.uploadImage(bytes).onSuccess { if (it.isNotBlank()) images.add(it) }.onFailure { error = it.message }
            }
            uploading = false
        }
    }
    val pf = perfs.getOrNull(line)
    val key = pf?.let { FixRequestRules.key(it.year, it.title) }
    val blocked = key != null && key in pendingKeys
    val canSend = pf != null && !blocked && !sending && FixRequestRules.canSend(owner, msg, images.size, uploading)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = Color.White) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 4.dp)
                .testTag("career.fixSheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (owner) "공연 정보 요청" else "정보 수정 요청", fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF161210))
            // 줄 고르기 — 칩 줄(가로 넘김). 기다리는 요청이 있는 줄은 흐리게.
            Text("이력 줄", style = small(Gray))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                perfs.forEachIndexed { i, p ->
                    val sel = i == line
                    val pend = FixRequestRules.key(p.year, p.title) in pendingKeys
                    Text(
                        FixRequestRules.lineText(p) + if (pend) " · 반영 대기" else "",
                        style = small(if (sel) Color.White else Ink), maxLines = 1,
                        modifier = Modifier.alpha(if (pend && !sel) .5f else 1f).clip(RoundedCornerShape(16.dp))
                            .background(if (sel) Ink else Color(0xFFF4EFEA)).clickable { line = i }
                            .padding(horizontal = 12.dp, vertical = 8.dp).testTag("career.fix.line.$i"),
                    )
                }
            }
            if (owner) {
                Text("작품명 · 연도 · 공연장 (선택)", style = small(Gray))
                Field(wTitle, { wTitle = it.take(80) }, "작품명", "career.fix.title")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { Field(wYear, { v -> wYear = v.filter(Char::isDigit).take(4) }, "연도", "career.fix.year") }
                    Box(Modifier.weight(2f)) { Field(wVenue, { wVenue = it.take(60) }, "공연장", "career.fix.venue") }
                }
            }
            Text("메모 · 무엇이 다른지", style = small(Gray))
            Field(msg, { msg = it.take(FixRequestRules.MAX_MSG) }, if (owner) "예: 졸업 공연 · 포스터와 프로그램북 첨부" else "예: 공연 연도는 2023", "career.fix.msg", minHeight = 88)
            Text("${msg.trim().length} / ${FixRequestRules.MAX_MSG}", style = small(Gray).copy(fontSize = 11.sp))
            if (owner) {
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
                        Modifier.size(64.dp).alpha(if (full) .35f else 1f).clip(RoundedCornerShape(8.dp)).border(1.dp, Color(0xFFE6DDD6), RoundedCornerShape(8.dp))
                            .clickable(enabled = !full && !uploading) { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                            .testTag("career.fix.addImage"),
                        contentAlignment = Alignment.Center,
                    ) { Text(if (uploading) "…" else "+", fontFamily = customFontFamily, fontSize = 22.sp, color = Gray) }
                }
            }
            Text(error ?: (if (blocked) "이 줄은 반영 대기 중" else " "), style = small(Gray), modifier = Modifier.alpha(if (error != null || blocked) 1f else 0f))
            Row(Modifier.fillMaxWidth().height(50.dp).padding(bottom = 0.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SheetButton("닫기", primary = false, enabled = true, tag = "career.fix.close", modifier = Modifier.weight(1f), onClick = onDismiss)
                SheetButton(if (sending) "보내는 중" else "보내기", primary = true, enabled = canSend, tag = "career.fix.send", modifier = Modifier.weight(1f)) {
                    val p = pf ?: return@SheetButton
                    sending = true; error = null
                    scope.launch {
                        api.sendFixRequest(
                            FixRequestDraft(
                                targetUserId = userId, section = "performance", lineYear = p.year, lineTitle = p.title,
                                lineText = FixRequestRules.lineText(p), message = msg,
                                workTitle = if (owner) wTitle else "", workYear = if (owner) wYear else "", workVenue = if (owner) wVenue else "",
                                images = if (owner) images.toList() else emptyList(),
                            ),
                        ).onSuccess {
                            android.widget.Toast.makeText(context, "요청 접수 · 반영되면 알림", android.widget.Toast.LENGTH_SHORT).show()
                            onSent(FixRequestRules.key(p.year, p.title))
                        }.onFailure {
                            error = if (it.message?.contains("429") == true || it.message?.contains("DAILY") == true) "같은 줄은 하루 한 번" else it.message ?: "보내지 못함"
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
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val r = results
                if (r != null && r.isEmpty()) Text("찾는 작품 없음 · [사진 올리기]로 요청", style = small(Gray), modifier = Modifier.padding(vertical = 12.dp))
                r.orEmpty().forEach { w ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(enabled = !busy) {
                            busy = true
                            scope.launch {
                                api.linkPerformance(pf.year, pf.title, w.id)
                                    .onSuccess { onLinked(w) }
                                    .onFailure { android.widget.Toast.makeText(context, it.message ?: "연결하지 못함", android.widget.Toast.LENGTH_SHORT).show() }
                                busy = false
                            }
                        }.padding(vertical = 8.dp).testTag("career.link.item.${w.id}"),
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
            SheetButton("닫기", primary = false, enabled = true, tag = "career.link.close", modifier = Modifier.fillMaxWidth().height(50.dp), onClick = onDismiss)
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, hint: String, tag: String, minHeight: Int = 44) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = minHeight.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, Color(0xFFE6DDD6), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        if (value.isEmpty()) Text(hint, fontFamily = customFontFamily, fontSize = 14.sp, color = Color(0xFFBFB3AA))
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
            .alpha(if (enabled) 1f else .4f)
            .clickable(enabled = enabled, onClick = onClick).testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = if (primary) Color.White else Ink, maxLines = 1)
    }
}
