package com.muyeon.app.ui.lesson

import com.muyeon.app.ui.common.muyeonCardBorder
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.muyeon.app.BuildConfig
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.quote.QuoteDialog
import com.muyeon.app.ui.quote.QuoteNavBar
import com.muyeon.app.ui.quote.QuoteUi
import com.muyeon.app.ui.quote.intOrNull
import com.muyeon.app.ui.quote.map
import com.muyeon.app.ui.quote.stringList
import com.muyeon.app.ui.quote.stringOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.components.EmptyView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId

/**
 * 내 레슨 관리 — iOS `LessonManageView.swift` 1:1.
 *  개설 목록(수정·삭제) + 보관함(복원). 홈 노출은 멤버십 혜택(노출중 배지만 표시).
 *
 * ⚠️ 삭제는 하드 삭제가 아니라 **보관(ARCHIVED) 소프트 삭제**다. 복원 경로가 반드시 함께 있어야 한다
 *   (레슨 슬롯 라이프사이클 규약).
 */
data class LessonProduct(
    val id: Int,
    val title: String?,
    val genre: String?,
    val isExperience: Boolean?,
    val promotedUntil: String?,   // ISO — 미래면 홈 노출중
    val images: List<String>?,
    val scheduleText: String?,
    val price: Int?,
    val region: String?,
    val status: String?,
    // 학원↔강사 소속으로 만든 레슨 — 노출은 creator(강사), 관리는 ownerAcademy(학원).
    val ownerAcademyId: Int? = null,
    val creatorName: String? = null,
    val ownerAcademyName: String? = null,
) {
    /** 홈 노출중이면 종료 시각(millis), 아니면 null. */
    val boostUntilMillis: Long?
        get() = QuoteUi.parseDate(promotedUntil)?.takeIf { it > System.currentTimeMillis() }

    /** 명의 배지 문구. 본인 명의(대부분)는 null — 전부 달면 배지가 도배돼 구분이 안 된다. */
    fun bylineText(isAcademy: Boolean): String? {
        if (ownerAcademyId == null) return null
        return if (isAcademy) "${creatorName ?: "강사"} 명의"      // 학원이 볼 때: 누구 이름으로 나가는가
        else "${ownerAcademyName ?: "학원"} 관리"                  // 강사가 볼 때: 어느 학원이 함께 관리하는가
    }

    companion object {
        fun from(o: JSONObject) = LessonProduct(
            o.optInt("id"), o.stringOrNull("title"), o.stringOrNull("genre"),
            o.optBoolean("isExperience", false), o.stringOrNull("promotedUntil"),
            (o.stringList("images")?.takeIf { it.isNotEmpty() } ?: com.muyeon.app.ui.cover.DefaultCovers.url(o)?.let { listOf(it) }), o.stringOrNull("scheduleText"),
            o.intOrNull("price"), o.stringOrNull("region"), o.stringOrNull("status"),
            ownerAcademyId = o.intOrNull("ownerAcademyId"),
            creatorName = o.optJSONObject("creator")?.stringOrNull("name"),
            ownerAcademyName = o.optJSONObject("ownerAcademy")?.stringOrNull("name"),
        )
    }
}

/** /lesson-products — iOS LessonProductService. */
class LessonProductApi(private val token: String?) {
    private val client = com.muyeon.app.ui.common.AppHttp.client
    private val apiBase = BuildConfig.API_BASE_URL + "/api"

    suspend fun myLessons(): Result<List<LessonProduct>> =
        call("/lesson-products/mine").map { JSONArray(it.ifBlank { "[]" }).map(LessonProduct::from) }

    suspend fun archivedLessons(): Result<List<LessonProduct>> =
        call("/lesson-products/archived").map { JSONArray(it.ifBlank { "[]" }).map(LessonProduct::from) }

    /** 보관(소프트 삭제) — 슬롯은 서버가 archiveProductSlots 로 정리. */
    suspend fun delete(id: Int): Result<Unit> = call("/lesson-products/$id", "DELETE").map { }

    suspend fun restore(id: Int): Result<Unit> = call("/lesson-products/$id/restore", "POST").map { }

    private suspend fun call(path: String, method: String = "GET", body: JSONObject? = null): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = when {
                    body != null -> body.toString().toRequestBody(JSON)
                    method != "GET" && method != "DELETE" -> "".toRequestBody(JSON)
                    else -> null
                }
                val req = Request.Builder().url(apiBase + path).method(method, payload)
                    .addHeader("Content-Type", "application/json")
                    .apply { if (!token.isNullOrEmpty()) addHeader("Authorization", "Bearer $token") }
                    .build()
                client.newCall(req).execute().use { res ->
                    val text = res.body?.string().orEmpty()
                    if (!res.isSuccessful) {
                        val msg = runCatching { JSONObject(text).optString("message") }.getOrNull()
                        throw IllegalStateException(msg?.ifEmpty { null } ?: "요청에 실패했어요.")
                    }
                    text
                }
            }
        }

    private companion object { val JSON = "application/json".toMediaType() }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun LessonManageScreen(
    api: LessonProductApi,
    onClose: () -> Unit,
    onCreate: () -> Unit,
    onEdit: (Int) -> Unit,
    onSlots: (Int) -> Unit,
    /** 「개인레슨 관리 > 레슨 소개」 탭으로 들어올 때 true — 자체 상단바를 걷어낸다. */
    embedded: Boolean = false,
    /** 값이 바뀌면 다시 읽는다 — 부모가 결과 키(LESSONS)를 받았을 때 올린다. */
    reloadSignal: Int = 0,
    /** 삭제·복원·노출권 신청 등 이 화면에서 레슨이 바뀜 — 부모가 결과 키에 LESSONS 를 싣는다. */
    onChanged: () -> Unit = {},
) {
    var rows by remember { mutableStateOf<List<LessonProduct>?>(null) }   // null = 로딩 전
    var archived by remember { mutableStateOf<List<LessonProduct>>(emptyList()) }
    var showArchive by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<LessonProduct?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // 명의 배지·버튼 문구 — 주체 모드(학원 / 개인) 표. 유형이 바뀌면 다시 읽는다.
    val ownerMode = com.muyeon.domain.model.member.LessonOwnerMode.of(com.muyeon.app.ui.common.rememberActiveType())
    val isAcademyViewer = ownerMode.isAcademy

    suspend fun load() {
        rows = api.myLessons().getOrDefault(emptyList())
        archived = api.archivedLessons().getOrDefault(emptyList())
    }

    // 최초 + 부모 신호(reloadSignal)마다. 개설·수정 화면에서 돌아오면 부모가 신호를 올린다.
    LaunchedEffect(reloadSignal) { load() }

    // ★ 2026-12-16 AI 레슨 만들기 — 서버 스위치(GET /lesson-templates enabled)가 켜졌을 때만 버튼을 보인다.
    val aiRepo = org.koin.compose.koinInject<com.muyeon.app.ui.ailesson.AiLessonRepository>()
    var aiEnabled by remember { mutableStateOf(false) }
    var aiSheet by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var rewardToast by remember { mutableStateOf<com.muyeon.app.ui.components.MuyeonToastData?>(null) }
    val rewardText = stringResource(R.string.ai_lesson_reward_toast)
    LaunchedEffect(reloadSignal) { aiEnabled = aiRepo.templates().getOrNull()?.enabled == true }
    val aiLauncher = androidx.activity.compose.rememberLauncherForActivityResult(com.muyeon.app.ui.ailesson.AiLessonContract()) { r ->
        if (r == null) return@rememberLauncherForActivityResult
        onChanged()
        scope.launch { load() }
        r.rewardPoints?.let { p -> rewardToast = com.muyeon.app.ui.components.MuyeonToastData(System.nanoTime(), String.format(rewardText, p)) }
    }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(com.muyeon.app.ui.common.MuyeonList.pageBg)) {
        if (!embedded) QuoteNavBar(title = "내 레슨 관리", onBack = onClose)

        val list = rows
        when {
            list == null -> Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                CircularProgressIndicator(color = MuyeonColors.primary)
            }
            list.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth()) {
                EmptyView(stringResource(R.string.lesson_manage_empty), content = stringResource(R.string.lesson_manage_empty_desc))
            }
            else -> PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { scope.launch { refreshing = true; load(); refreshing = false } },
                modifier = Modifier.weight(1f),
            ) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (archived.isNotEmpty()) {
                        item {
                            Text(
                                "보관함 ${archived.size}개 보기",
                                fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                                lineHeight = 16.sp, color = MuyeonColors.textSub,
                                modifier = Modifier.clickable { showArchive = true },
                            )
                        }
                    }
                    items(list, key = { it.id }) { l ->
                        LessonCard(
                            l = l,
                            isAcademyViewer = isAcademyViewer,
                            onEdit = { onEdit(l.id) },
                            onSlots = { onSlots(l.id) },
                            onDelete = { deleteTarget = l },
                        )
                    }
                }
            }
        }

        // 같은 줄 버튼은 같은 너비·높이 — AI 버튼이 있으면 둘로 나눈다.
        Row(
            Modifier.padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 12.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (aiEnabled) {
                Box(
                    Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFFFF6EF)).border(1.dp, Color(0xFFF1A56B), RoundedCornerShape(12.dp))
                        .clickable { aiSheet = true }
                        .semantics { testTagsAsResourceId = true }.testTag("lesson.ai.entry"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(R.string.ai_lesson_entry), fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                        lineHeight = 19.sp, color = Color(0xFFC2540F), maxLines = 1,
                    )
                }
            }
            Box(
                Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(12.dp))
                    .background(MuyeonColors.primary).clickable(onClick = onCreate),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    com.muyeon.domain.model.member.LessonProviderCopy.of(ownerMode).createButton,
                    fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                    lineHeight = 19.sp, color = Color.White, textAlign = TextAlign.Center, maxLines = 1,
                )
            }
        }
    }
    com.muyeon.app.ui.components.MuyeonToastHost(rewardToast, Modifier.align(Alignment.BottomCenter), bottomPadding = 84.dp)
    }

    if (aiSheet) {
        com.muyeon.app.ui.ailesson.AiLessonEntrySheet(
            onDismiss = { aiSheet = false },
            onAi = { aiSheet = false; aiLauncher.launch(Unit) },
            onDirect = { aiSheet = false; onCreate() },
        )
    }

    // 보관함 — 복원 경로(소프트 삭제라 반드시 필요)
    if (showArchive) {
        ModalBottomSheet(onDismissRequest = { showArchive = false }, containerColor = Color.White) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                Text(
                    "보관함",
                    fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                    lineHeight = 20.sp, color = MuyeonColors.textHead, modifier = Modifier.padding(bottom = 10.dp),
                )
                archived.forEach { a ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            a.title ?: "(제목 없음)",
                            fontFamily = customFontFamily, fontSize = 14.sp, lineHeight = 18.sp,
                            color = MuyeonColors.textHead, modifier = Modifier.weight(1f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "복원",
                            fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                            lineHeight = 16.sp, color = MuyeonColors.primary,
                            modifier = Modifier.clickable {
                                scope.launch {
                                    api.restore(a.id).onSuccess { toast = "복원했어요."; onChanged() }.onFailure { toast = it.message }
                                    load(); showArchive = false
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    deleteTarget?.let { t ->
        QuoteDialog(
            title = "이 레슨을 삭제할까요?",
            message = "보관함으로 이동해요. 예약 가능 시간도 함께 정리되며, 보관함에서 복원할 수 있어요.",
            confirmText = "삭제",
            onConfirm = {
                deleteTarget = null
                scope.launch {
                    api.delete(t.id).onSuccess { toast = "보관함으로 옮겼어요."; onChanged() }.onFailure { toast = it.message }
                    load()
                }
            },
            onDismiss = { deleteTarget = null },
        )
    }
    toast?.let { msg ->
        QuoteDialog("알림", msg, "확인", onConfirm = { toast = null }, onDismiss = { toast = null })
    }
}

@Composable
private fun LessonCard(
    l: LessonProduct,
    isAcademyViewer: Boolean,
    onEdit: () -> Unit,
    onSlots: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        // 10-27 테두리 카드 → 회색 바탕 위 흰 카드(iOS 와 같다).
        Modifier.fillMaxWidth().clip(com.muyeon.app.ui.common.MuyeonList.cardShape).muyeonCardBorder()
            .background(MuyeonColors.surface).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFF2F2F7))) {
                l.images?.firstOrNull()?.let {
                    AsyncImage(QuoteUi.imageUrl(it), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(), placeholder = com.muyeon.app.ui.components.imageLoadingPainter())
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        l.title ?: "(제목 없음)",
                        fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                        lineHeight = 18.sp, color = MuyeonColors.textHead,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                    )
                    if (l.isExperience == true) CardPill("체험", filled = false)
                    l.bylineText(isAcademyViewer)?.let { CardPill(it, filled = false) }
                    l.boostUntilMillis?.let {
                        CardPill("홈 노출중 ~${SimpleDateFormat("M.d", Locale.KOREA).format(Date(it))}", filled = true)
                    }
                }
                Text(
                    listOfNotNull(l.genre, l.region, l.scheduleText).joinToString(" · "),
                    fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 16.sp,
                    color = MuyeonColors.textSub, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                l.price?.let {
                    Text(
                        LessonOptions.priceLabel(it),
                        fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                        lineHeight = 16.sp, color = MuyeonColors.textHead,
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CardAction("수정", Modifier.weight(1f), onEdit)
            CardAction("예약 시간", Modifier.weight(1f), onSlots)
            // ★ 2026-10-19 '홈 노출' 제거 — 낱개 판매 폐지(2026-08-30)로 상품이 늘 비어 있었다. 노출은 멤버십 혜택(위 노출중 배지).
            CardAction("삭제", Modifier.weight(1f), onDelete, danger = true)
        }
    }
}

@Composable
private fun CardPill(text: String, filled: Boolean) {
    Text(
        text,
        fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, lineHeight = 12.sp,
        color = if (filled) Color.White else MuyeonColors.textSub,
        modifier = Modifier.clip(RoundedCornerShape(50))
            .background(if (filled) MuyeonColors.primary else Color(0xFFF2F2F7))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun CardAction(text: String, modifier: Modifier = Modifier, onClick: () -> Unit, danger: Boolean = false) {
    Text(
        text,
        fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 15.sp,
        color = if (danger) MuyeonColors.danger else MuyeonColors.textSub, textAlign = TextAlign.Center,
        modifier = modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFFF7F7F7))
            .clickable(onClick = onClick).padding(vertical = 9.dp),
    )
}
