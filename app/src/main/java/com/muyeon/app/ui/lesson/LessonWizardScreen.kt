package com.muyeon.app.ui.lesson

import com.muyeon.app.ui.cover.putCover
import com.muyeon.app.ui.common.requiredField
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.WheelField
import com.muyeon.app.ui.quote.QuoteDialog
import com.muyeon.app.ui.quote.QuoteNavBar
import com.muyeon.app.ui.quote.QuoteUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 레슨 개설 위저드 — iOS `Wizard/LessonWizardView.swift` + `+Steps.swift` 1:1.
 *  6단계: 기본 / 소개·사진 / 위치 / 시간·정원·가격 / 예약 안내(선택) / 미리보기.
 *  lessonId 가 있으면 수정 모드(프리필 + PUT).
 *
 * ⚠️ 단계 진행 조건(canProceed)은 iOS 와 동일:
 *   0=제목+장르 / 2=온라인이거나 장소·주소 중 하나 / 3=요일 1개 이상(원데이·체험은 날짜 1개 이상) / 나머지 자유.
 */
private val STEP_TITLES = listOf("기본 정보", "소개·사진", "위치", "시간·정원·가격", "예약 안내", "미리보기")
private val STEP_SUBTITLES = listOf(
    "이름·장르·수업 종류를 정해 주세요.",
    "레슨을 소개하고 사진을 올려주세요.",
    "수업 장소와 주소를 등록하세요.",
    "요일·시간·정원·가격을 설정하면 예약 시간이 자동 생성돼요.",
    "예약할 때 수강생에게 보이는 안내예요. 비워 둬도 돼요.",
    "내용을 확인하고 게시하세요.",
)

@Composable
fun LessonWizardScreen(
    api: LessonWizardApi,
    lessonId: Int?,            // null = 개설, 값 = 수정
    onClose: () -> Unit,
    onCreated: (Int) -> Unit,
    aiDraftId: String? = null, // AI 도우미 초안(3단계) — 개설 모드에서 칸을 채운다
) {
    var step by remember { mutableIntStateOf(0) }
    var draft by remember { mutableStateOf(LessonWizardDraft()) }
    var hasDetailImageEnt by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    // 레슨 판매 한도 초과(403 LESSON_MEMBERSHIP_REQUIRED) — 멤버십 화면으로 안내.
    var lessonLimit by remember { mutableStateOf<LessonLimitException?>(null) }
    var showExit by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // 명의 후보(소속) — 개설 모드에서만 채운다. 활성유형은 웹이 syncActiveType 으로 넘겨준 값.
    var bylines by remember { mutableStateOf<List<LessonByline>>(emptyList()) }
    // ★ 2026-11-16 주체(학원 / 개인)와 문구는 표(LessonOwnerMode · LessonProviderCopy)로 — 유형이 바뀌면 다시 읽는다.
    val ownerMode = com.muyeon.domain.model.member.LessonOwnerMode.of(com.muyeon.app.ui.common.rememberActiveType())
    val copy = com.muyeon.domain.model.member.LessonProviderCopy.of(ownerMode)

    // ★ 12-17 대표 사진 기본 이미지(비트) — 사진이 없을 때만 3:4 칸. 꺼짐 · 오류면 예전 사진 줄 그대로.
    val coverVm: com.muyeon.app.ui.cover.DefaultCoverViewModel = org.koin.compose.viewmodel.koinViewModel(key = "cover.lesson.${lessonId ?: "new"}")
    val coverUi by coverVm.state.collectAsState()
    LaunchedEffect(Unit) { coverVm.start(editing = lessonId != null) }
    LaunchedEffect(draft.genre) { coverVm.setGenre(draft.genre, draft.images.isNotEmpty()) }
    var recentPlaces by remember { mutableStateOf<List<LessonWizardDraft>>(emptyList()) }
    LaunchedEffect(lessonId) {
        if (lessonId == null) recentPlaces = api.recentPlaces()
        hasDetailImageEnt = api.hasDetailImage()
        if (lessonId == null) bylines = api.affiliations(ownerMode)
        if (lessonId != null) {
            api.getProduct(lessonId).onSuccess { d ->
                draft = d.toDraft() // 온라인 판정은 LessonFormat.isOnline(formats·장소명)
                coverVm.setExisting(d.coverDefaultId, !d.images.isNullOrEmpty())
            }
        }
        // AI 초안: 제목·소개·공지·취소 규정(AI 가 쓴 칸은 덮어쓴다), 장르는 비어 있을 때만 — iOS applyAiDraft 와 같다.
        if (lessonId == null && aiDraftId != null) {
            com.muyeon.app.ui.assistant.AssistantDraft.payload(context, aiDraftId)?.let { p ->
                fun s(k: String) = p.optString(k).takeIf { it.isNotEmpty() && it != "null" }
                draft = draft.copy(
                    title = s("title") ?: draft.title,
                    intro = s("description") ?: draft.intro,
                    notice = s("notice") ?: draft.notice,
                    cancelPolicy = s("cancelPolicy") ?: draft.cancelPolicy,
                    genre = draft.genre.ifEmpty { s("genre") ?: "" },
                )
            }
        }
    }

    suspend fun upload(uri: android.net.Uri): String? {
        val bytes = com.muyeon.app.ui.common.UploadImagePreparer.prepare(context, uri) ?: return null
        return api.uploadImage(bytes).getOrNull()
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        uploading = true
        scope.launch {
            uris.forEach { u -> upload(u)?.let { draft = draft.copy(images = draft.images + it) } }
            if (draft.images.isNotEmpty()) coverVm.onUserPhoto()
            uploading = false
        }
    }
    val coverCamera = com.muyeon.app.ui.cover.rememberCoverCamera(
        onShot = { u ->
            uploading = true
            scope.launch {
                upload(u)?.let { draft = draft.copy(images = draft.images + it); coverVm.onUserPhoto() }
                uploading = false
            }
        },
        onDenied = { errorMessage = context.getString(com.muyeon.app.R.string.cover_camera_denied) },
    )
    val detailPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        uploading = true
        scope.launch {
            uris.forEach { u -> upload(u)?.let { draft = draft.copy(detailImages = draft.detailImages + it) } }
            uploading = false
        }
    }

    val canProceed = when (step) {
        0 -> draft.title.trim().isNotEmpty() && draft.genre.isNotEmpty()
        2 -> draft.isOnline || draft.place.trim().isNotEmpty() || draft.address.trim().isNotEmpty()
        3 -> if (draft.isDated) draft.dates.isNotEmpty() else draft.days.isNotEmpty()
        else -> true
    }
    val isLast = step == STEP_TITLES.lastIndex

    val required = com.muyeon.app.ui.common.rememberRequiredForm()
    androidx.compose.runtime.CompositionLocalProvider(com.muyeon.app.ui.common.LocalRequiredForm provides required) {
    Column(Modifier.fillMaxSize().background(MuyeonColors.surface)) {
        QuoteNavBar(
            title = if (lessonId != null) copy.editTitle else copy.createTitle,
            onClose = { showExit = true },
        )

        // 진행바
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            STEP_TITLES.indices.forEach { i ->
                Box(
                    Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(50))
                        .background(if (i <= step) MuyeonColors.primary else MuyeonColors.border),
                )
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 16.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                STEP_TITLES[step],
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp,
                lineHeight = 24.sp, color = MuyeonColors.textHead,
            )
            Text(
                STEP_SUBTITLES[step],
                fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp,
                lineHeight = 18.sp, color = MuyeonColors.textSub,
            )
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            when (step) {
                0 -> StepBasic(draft, bylines, ownerMode, lessonId != null) { draft = it }
                1 -> StepIntro(draft, hasDetailImageEnt, uploading, { draft = it },
                    cover = coverUi.takeIf { it.ready != null && draft.images.isEmpty() }, onCoverTap = coverVm::openSheet,
                    onPickPhotos = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    onPickDetail = { detailPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) })
                2 -> StepLocation(draft, api.token, if (lessonId == null) recentPlaces else emptyList()) { draft = it }
                3 -> StepSchedule(draft) { draft = it }
                4 -> StepExtra(draft) { draft = it }
                else -> StepPreview(draft)
            }
        }

        // 하단 버튼
        Row(
            Modifier.fillMaxWidth().background(MuyeonColors.surface).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (step > 0) {
                WizardButton("이전", filled = false, enabled = true, modifier = Modifier.weight(1f)) { step -= 1 }
            }
            val label = if (isLast) {
                if (submitting) "저장 중…" else if (lessonId != null) "수정 완료" else "레슨 게시"
            } else "다음"
            val enabled = if (isLast) !submitting else true
            WizardButton(label, filled = true, enabled = enabled, modifier = Modifier.weight(1f)) {
                if (!isLast) {
                    // 빠진 필수 칸 → 스크롤·강조·토스트. 장소(온라인·장소·주소 중 하나)처럼 칸 하나로 못 말하는 건 안내 문구.
                    if (!required.validate(context)) return@WizardButton
                    if (!canProceed) { android.widget.Toast.makeText(context, com.muyeon.app.R.string.required_check, android.widget.Toast.LENGTH_SHORT).show(); return@WizardButton }
                    step += 1; return@WizardButton
                }
                // 예약금 한도는 관리자 '환불 규정' 값으로 검사한다(iOS submit() 과 같은 규칙, 최종 검사는 서버).
                if (draft.paymentMode == "DEPOSIT") {
                    val policy = LessonRefundPolicyRepo.current()
                    val problem = if (draft.price > 0) policy.depositError(draft.depositAmount, draft.price) else policy.deposit.hint
                    if (problem != null) { errorMessage = problem; return@WizardButton }
                }
                submitting = true
                scope.launch {
                    // 명의 키는 개설에만 붙인다(수정은 서버가 명의를 바꾸지 않는다).
                    // 체험을 고를 수 없는 경우(강사 개인 레슨)엔 체험으로 보내지 않는다 — 명의를 바꾸기 전 값이 남아 있을 수 있다.
                    val sendDraft = if (draft.lessonKind != "EXPERIENCE" || draft.experienceVisible(ownerMode, lessonId != null)) draft
                    else draft.copy(lessonKind = "REGULAR")
                    val cover = coverVm.saveValue(sendDraft.images.isNotEmpty(), lessonId != null)
                    val result = if (lessonId != null) api.updateProduct(lessonId, sendDraft.toPayload().putCover(cover))
                    else api.createProduct(sendDraft.toCreatePayload(ownerMode).putCover(cover))
                    result.onSuccess { id ->
                        if (lessonId == null) com.muyeon.app.ui.assistant.AssistantDraft.saved(context, aiDraftId, "LESSON", id, draft.intro) // AI 초안 채택 기록
                        onCreated(if (id > 0) id else (lessonId ?: 0))
                    }
                        .onFailure { if (it is LessonLimitException) lessonLimit = it else errorMessage = it.message }
                    submitting = false
                }
            }
        }
    }
    }

    if (coverUi.sheet) com.muyeon.app.ui.cover.CoverPhotoSheet(
        canNext = coverUi.canNext,
        canDelete = coverUi.picked != null,
        onAlbum = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onCamera = coverCamera,
        onNext = coverVm::next,
        onDelete = coverVm::remove,
        onDismiss = coverVm::closeSheet,
    )
    if (showExit) {
        QuoteDialog(
            title = "작성을 그만둘까요?",
            message = "저장하지 않은 내용은 사라져요.",
            confirmText = "나가기",
            onConfirm = { showExit = false; onClose() },
            onDismiss = { showExit = false },
        )
    }
    errorMessage?.let { msg ->
        QuoteDialog("알림", msg, "확인", onConfirm = { errorMessage = null }, onDismiss = { errorMessage = null })
    }
    lessonLimit?.let { e ->
        QuoteDialog(
            "레슨 등록 한도",
            e.dialogMessage,
            "멤버십 보기",
            onConfirm = { lessonLimit = null; com.muyeon.app.ui.membership.MembershipActivity.start(context) },
            onDismiss = { lessonLimit = null },
        )
    }
}

// ============================================================
// 단계별 폼
// ============================================================

@Composable
private fun StepBasic(
    d: LessonWizardDraft,
    bylines: List<LessonByline>,
    mode: com.muyeon.domain.model.member.LessonOwnerMode,
    isEdit: Boolean,
    onChange: (LessonWizardDraft) -> Unit,
) {
    val copy = com.muyeon.domain.model.member.LessonProviderCopy.of(mode)
    // 명의 — 소속이 있을 때만, 그리고 개설 모드에서만.
    //  수정에서는 서버가 명의를 바꾸지 않으므로 보이면 "바꿨는데 안 바뀌는" 칸이 된다.
    if (!isEdit && bylines.isNotEmpty()) {
        val selfLabel = copy.selfByline
        val labels = listOf(selfLabel) + bylines.map { copy.partyLabel(mode, it.partyName) }
        val current = d.bylinePartyId?.let { id ->
            bylines.firstOrNull { it.partyId == id }
                ?.let { copy.partyLabel(mode, it.partyName) }
        } ?: selfLabel
        WizardField(copy.bylineQuestion) {
            WizardMenu(current, selfLabel, labels) { picked ->
                val idx = labels.indexOf(picked)
                onChange(d.copy(bylinePartyId = if (idx <= 0) null else bylines[idx - 1].partyId))
            }
            Text(
                copy.bylineHint,
                fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 17.sp, color = MuyeonColors.textSub,
            )
        }
    }
    WizardField(copy.nameField, required = true, filled = d.title.trim().isNotEmpty()) {
        WizardTextField(d.title, "예: 성인 취미 발레 (초급)") { onChange(d.copy(title = it)) }
    }
    WizardField("장르", required = true, filled = d.genre.isNotEmpty()) {
        WizardMenu(d.genre, "장르를 선택하세요", LessonOptions.genres) { onChange(d.copy(genre = it)) }
    }
    WizardField("난이도") {
        WizardMenu(d.level, "난이도를 선택하세요", LessonOptions.levels) { onChange(d.copy(level = it)) }
    }
    // 수업 유형 — 홈은 유형별 한 칸(정규→추천 레슨, 원데이→원데이 클래스, 체험→체험 클래스).
    //  ★ 2026-10-23 '체험 가능' 토글 대신 유형으로 고른다. 체험은 학원 수업만 보인다(iOS 와 같음).
    val kinds = d.kindOptions(mode, isEdit)
    LaunchedEffect(kinds) { if (kinds.none { it.first == d.lessonKind }) onChange(d.copy(lessonKind = "REGULAR")) }
    WizardField("수업 유형", required = true) {
        WizardChips(kinds, d.lessonKind) { onChange(d.copy(lessonKind = it)) }
        Text(
            if (d.isDated) "진행 날짜를 직접 골라요. 반복 설정은 없어요."
            else "요일과 시간을 정하면 예약 일정이 반복해서 만들어져요.",
            fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 17.sp, color = MuyeonColors.textSub,
        )
    }
}

/** 한 줄 선택 칩(단일 선택) — 유형·반복 주수. */
@Composable
private fun WizardChips(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            val on = value == selected
            Text(
                label,
                fontFamily = customFontFamily,
                fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                fontSize = 14.sp, lineHeight = 17.sp,
                color = if (on) Color.White else MuyeonColors.textHead,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (on) MuyeonColors.primary else Color(0xFFF2F2F7))
                    .clickable { onSelect(value) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            )
        }
    }
}

@Composable
private fun StepIntro(
    d: LessonWizardDraft,
    hasDetailEnt: Boolean,
    uploading: Boolean,
    onChange: (LessonWizardDraft) -> Unit,
    onPickPhotos: () -> Unit,
    onPickDetail: () -> Unit,
    /** ★ 12-17 사진이 없고 기본 이미지가 켜져 있으면 3:4 칸(누르면 사진 시트). null 이면 예전 사진 줄. */
    cover: com.muyeon.app.ui.cover.CoverSlotUi? = null,
    onCoverTap: () -> Unit = {},
) {
    WizardField("레슨 소개") {
        WizardMultiline(d.intro, "어떤 레슨인지, 누구에게 맞는지 알려주세요.") { onChange(d.copy(intro = it)) }
    }
    WizardField("대표 사진") {
        if (cover != null) com.muyeon.app.ui.cover.CoverSlotCard(null, cover, uploading, onTap = onCoverTap)
        else PhotoStrip(d.images, uploading, onPickPhotos) { url -> onChange(d.copy(images = d.images - url)) }
    }
    // 상세페이지 — 이미지형은 멤버십 features 에 DETAIL_IMAGE 가 있는 회원만(서버·웹과 같은 판정).
    WizardField("상세 페이지") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("TEXT" to "글", "IMAGE" to "이미지").forEach { (v, label) ->
                    val on = d.detailType == v
                    val locked = v == "IMAGE" && !hasDetailEnt
                    Text(
                        if (locked) "$label (이용권)" else label,
                        fontFamily = customFontFamily,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp, lineHeight = 16.sp, textAlign = TextAlign.Center,
                        color = if (on) Color.White else if (locked) MuyeonColors.secondary else MuyeonColors.textSub,
                        modifier = Modifier.weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(if (on) MuyeonColors.primary else Color(0xFFF2F2F7))
                            .clickable(enabled = !locked) { onChange(d.copy(detailType = v)) }
                            .padding(vertical = 9.dp),
                    )
                }
            }
            if (d.detailType == "IMAGE") {
                PhotoStrip(d.detailImages, uploading, onPickDetail) { url ->
                    onChange(d.copy(detailImages = d.detailImages - url))
                }
            }
        }
    }
}

@Composable
private fun StepLocation(d: LessonWizardDraft, token: String?, recent: List<LessonWizardDraft>, onChange: (LessonWizardDraft) -> Unit) {
    var showPostcode by remember { mutableStateOf(false) }
    var geocoding by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    // 온라인↔오프라인 전환 시 위치 입력을 전부 초기화 — 서로 의미가 다른 값이 남아
    //  '유령 좌표'로 게시되는 것을 막는다(iOS setOnline 규칙).
    WizardToggle("온라인(비대면) 레슨", d.isOnline) { on ->
        onChange(d.copy(isOnline = on, place = "", address = "", addressDetail = "", region = "", regionCode = "", lat = null, lng = null))
    }
    if (!d.isOnline) {
        // 지난 레슨 장소 — 누르면 장소·주소·지역·좌표·전화·주차를 한 번에 채운다(개설할 때만, 10-23).
        val others = recent.filter { it.address != d.address }
        if (others.isNotEmpty()) {
            Text("지난 레슨 장소", fontFamily = customFontFamily, fontSize = 13.sp, color = MuyeonColors.textSub)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                others.forEach { p ->
                    Text(p.place.ifBlank { p.address }, fontFamily = customFontFamily, fontSize = 14.sp, color = MuyeonColors.textHead, maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(50)).border(1.dp, MuyeonColors.border, RoundedCornerShape(50))
                            .clickable {
                                // 지역은 주소에서 다시 계산(예전에 저장된 지역이 주소와 어긋난 경우가 있다), 좌표가 없으면 주소로 다시 찾는다.
                                val region = shortRegion(p.address)
                                val base = d.copy(place = p.place, address = p.address, region = region, regionCode = p.regionCode,
                                    lat = p.lat, lng = p.lng, phone = d.phone.ifBlank { p.phone }, parkingInfo = d.parkingInfo.ifBlank { p.parkingInfo })
                                onChange(base)
                                geocoding = p.lat == null
                                scope.launch {
                                    val coord = if (p.lat != null && p.lng != null) p.lat to p.lng else geocodeOne(ctx, p.address)
                                    val code = regionCodeFor(token, region)
                                    geocoding = false
                                    onChange(base.copy(regionCode = code ?: p.regionCode, lat = coord?.first, lng = coord?.second))
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp))
                }
            }
        }
        WizardField("장소명") {
            WizardTextField(d.place, "예: 무용연 스튜디오 강남점") { onChange(d.copy(place = it)) }
        }
        WizardField("주소") {
            // ★ 자유 입력이 아니라 주소 검색(카카오 로컬) — 주소가 표준화돼야
            //   region(지역 필터)·lat/lng(지도 핀)가 붙는다(iOS setSearchedAddress).
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .border(1.dp, MuyeonColors.border, RoundedCornerShape(10.dp))
                    .clickable { showPostcode = true }
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Search, null, tint = MuyeonColors.primary, modifier = Modifier.size(16.dp))
                Text(
                    d.address.ifEmpty { "주소 검색" },
                    fontFamily = customFontFamily, fontSize = 14.sp, lineHeight = 17.sp,
                    color = if (d.address.isEmpty()) MuyeonColors.chevron else MuyeonColors.textHead,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                Text("›", fontFamily = customFontFamily, fontSize = 14.sp, color = MuyeonColors.chevron)
            }
        }
        if (d.address.isNotEmpty()) {
            WizardField("상세 주소") {
                WizardTextField(d.addressDetail, "건물명·동·호수") { onChange(d.copy(addressDetail = it)) }
            }
        }
        if (d.region.isNotEmpty()) {
            Text(
                "지역: ${d.region}",
                fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = MuyeonColors.textSub,
            )
        }
        when {
            geocoding -> Text(
                "지도 위치를 찾는 중…",
                fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = MuyeonColors.textSub,
            )
            d.lat != null && d.lng != null -> LocationPreviewCard(
                LessonPlace(d.place.ifEmpty { d.address }, d.address, d.lat, d.lng),
            ) { openLessonNaverMap(ctx, d.place.ifEmpty { d.address }, d.lat, d.lng) }
            d.address.isNotEmpty() -> Text(
                "지도에서 위치를 못 찾았어요. 주소는 저장돼요.",
                fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = MuyeonColors.textSub,
            )
        }
        Text(
            "장소명 또는 주소 중 하나는 입력해야 다음으로 넘어갈 수 있어요.",
            fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = MuyeonColors.textSub,
        )

        if (showPostcode) {
            // ★ 2026-10-20 주소 검색도 장소 검색과 같은 시트(카카오 로컬) — 우편번호 웹뷰 + Geocoder 재조회 대신
            //   검색 결과의 좌표를 그대로 쓴다(iOS setSearchedAddress). '직접입력'(좌표 없음)이면 예전처럼 좌표를 찾아 본다.
            LocationSearchSheet(
                placeholder = "주소·건물명 검색 (예: 사당동)",
                onSelect = { p ->
                    val addr = (p.address ?: p.name).trim()
                    val region = shortRegion(addr)
                    // 장소명이 있는 결과(예: 사당역)를 골랐고 '장소명'이 비어 있으면 함께 채운다.
                    val place = if (p.address != null && p.name != addr && d.place.isBlank()) p.name else d.place
                    val base = d.copy(place = place, address = addr, region = region, lat = p.lat, lng = p.lng)
                    onChange(base)
                    geocoding = !p.hasCoord
                    scope.launch {
                        val coord = if (p.hasCoord) p.lat!! to p.lng!! else geocodeOne(ctx, addr)
                        // regionCode 는 /regions 이름 매칭으로 채운다 — 없으면 지역 필터에서 빠진다.
                        val code = regionCodeFor(token, region)
                        geocoding = false
                        onChange(base.copy(regionCode = code ?: d.regionCode, lat = coord?.first, lng = coord?.second))
                    }
                },
                onDismiss = { showPostcode = false },
            )
        }
    } else {
        Text(
            "온라인 레슨은 장소·주소가 필요 없어요. 접속 방법은 '예약 안내'에 적어주세요.",
            fontFamily = customFontFamily, fontSize = 13.sp, lineHeight = 18.sp, color = MuyeonColors.textSub,
        )
    }
}

@Composable
private fun StepSchedule(d: LessonWizardDraft, onChange: (LessonWizardDraft) -> Unit) {
    // ★ 2026-10-23 유형별 일정 — 정규 = 요일 + 반복, 원데이·체험 = 진행 날짜 여러 개(반복 없음). 값은 휠로 고른다.
    if (d.isDated) {
        WizardField("진행 날짜 (여러 날 선택)", required = true, filled = d.dates.isNotEmpty()) {
            LessonMultiDateCalendar(d.dates) { ymd ->
                onChange(
                    d.copy(
                        dates = when {
                            ymd in d.dates -> d.dates - ymd
                            d.dates.size < LessonOptions.MAX_DATES -> d.dates + ymd
                            else -> d.dates
                        },
                    ),
                )
            }
            Text(
                if (d.dates.isEmpty()) "수업을 여는 날을 모두 눌러 주세요." else "${d.dates.size}일 선택 · 날짜를 다시 누르면 빠져요.",
                fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = MuyeonColors.textSub,
            )
        }
    } else {
        WizardField("요일", required = true, filled = d.days.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                LessonOptions.weekdays.forEach { (value, label) ->
                    val on = d.days.contains(value)
                    Text(
                        label,
                        fontFamily = customFontFamily,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp, lineHeight = 16.sp, textAlign = TextAlign.Center,
                        color = if (on) Color.White else MuyeonColors.textSub,
                        modifier = Modifier.weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(if (on) MuyeonColors.primary else Color(0xFFF2F2F7))
                            .clickable { onChange(d.copy(days = if (on) d.days - value else d.days + value)) }
                            .padding(vertical = 9.dp),
                    )
                }
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.weight(1f)) {
            WizardField("시작 시간") {
                WheelField("시작 시간", LessonOptions.wheelStartTimes, d.startTime, { it }) { onChange(d.copy(startTime = it)) }
            }
        }
        Box(Modifier.weight(1f)) {
            WizardField("수업 시간") {
                WheelField("수업 시간", LessonOptions.wheelDurations, d.duration, { "${it}분" }) { onChange(d.copy(duration = it)) }
            }
        }
    }
    if (!d.isDated) {
        WizardField("예약 반복") {
            val keep = d.keptEndDate?.let { listOf("keep" to "지금 종료일 유지 (${it}까지)") }.orEmpty()
            WizardChips(keep + LessonOptions.repeatWeeks.map { it.toString() to LessonOptions.repeatLabel(it) },
                if (d.keepEndDate) "keep" else d.repeatWeeks.toString()) { v ->
                onChange(if (v == "keep") d.copy(keepEndDate = true) else d.copy(keepEndDate = false, repeatWeeks = v.toInt()))
            }
            Text(
                "선택한 요일과 시간에 예약 가능한 수업 일정이 반복해서 생성돼요.",
                fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = MuyeonColors.textSub,
            )
        }
    }
    val summary = scheduleSummary(d)
    if (summary.isNotEmpty()) {
        Text(
            "예약 일정 자동 생성: $summary",
            fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
            lineHeight = 18.sp, color = MuyeonColors.primary,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .background(MuyeonColors.primary.copy(alpha = 0.08f)).padding(12.dp),
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.weight(1f)) {
            WizardField("정원") {
                WheelField("정원", LessonOptions.wheelCapacities, d.capacity, LessonOptions::capacityLabel) { onChange(d.copy(capacity = it)) }
            }
        }
        Box(Modifier.weight(1f)) {
            // 수업료는 무용연이 받지 않고 현장에서 학원·강사에게 낸다(★ 2026-10-23 — 대행 결제로 오해하지 않게).
            WizardField("수업료 (현장 결제)") {
                WheelField("수업료", LessonOptions.wheelPrices, d.price, LessonOptions::priceLabel) { onChange(d.copy(price = it)) }
            }
        }
    }
    LessonPaymentSection(d, onChange)
}

@Composable
private fun StepExtra(d: LessonWizardDraft, onChange: (LessonWizardDraft) -> Unit) {
    WizardField("연락처") { WizardTextField(d.phone, "예약 문의용", KeyboardType.Phone) { onChange(d.copy(phone = it)) } }
    WizardField("주차 안내") { WizardTextField(d.parkingInfo, "") { onChange(d.copy(parkingInfo = it)) } }
    WizardField("발렛 안내") { WizardTextField(d.valetInfo, "") { onChange(d.copy(valetInfo = it)) } }
    WizardField("홈페이지") { WizardTextField(d.homepage, "https://") { onChange(d.copy(homepage = it)) } }
    WizardField("공지사항") { WizardMultiline(d.notice, "수강생에게 알릴 내용") { onChange(d.copy(notice = it)) } }
    // 취소 규정 입력칸은 없앴다 — 환불 규정은 무용연이 정한다(관리자 '환불 규정').
    //  서버도 이 값을 더는 저장하지 않는다. 기존 값은 DB 에 보존.
}

@Composable
private fun StepPreview(d: LessonWizardDraft) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (d.images.isNotEmpty()) {
            AsyncImage(
                QuoteUi.imageUrl(d.images.first()), null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(12.dp)),
                placeholder = com.muyeon.app.ui.components.imageLoadingPainter(),
            )
        }
        Text(
            d.title.ifEmpty { "(레슨명 없음)" },
            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp,
            lineHeight = 24.sp, color = MuyeonColors.textHead,
        )
        Text(
            listOf(d.genre, d.level).filter { it.isNotEmpty() }.joinToString(" · "),
            fontFamily = customFontFamily, fontSize = 14.sp, lineHeight = 18.sp, color = MuyeonColors.textSub,
        )
        PreviewRow("수업 유형", LessonOptions.lessonKindLabel(d.lessonKind))
        PreviewRow("일정", scheduleSummary(d))
        PreviewRow("장소", if (d.isOnline) "온라인 레슨" else listOf(d.place, d.address).filter { it.isNotEmpty() }.joinToString(" · "))
        PreviewRow("정원", "${d.capacity}명")
        PreviewRow("수업료", LessonOptions.priceLabel(d.price) + (if (d.priceUnit == "PER_BOOKING") " · 예약 1건당" else " · 1인당") + " · 현장 결제")
        PreviewRow("예약 결제", paymentSummary(d))
        if (d.intro.isNotEmpty()) PreviewRow("소개", d.intro)
    }
}

/** "매주 월·수 19:00~20:00 · 8주" / "10/25(토)·11/1(토) 14:00~15:00" — iOS scheduleText + 반복. */
private fun scheduleSummary(d: LessonWizardDraft): String {
    val text = d.scheduleText()
    if (text.isEmpty()) return ""
    return if (d.isDated) text else "$text · ${d.repeatText()}"
}

// ============================================================
// 공용 폼 요소
// ============================================================

@Composable
internal fun WizardField(label: String, required: Boolean = false, filled: Boolean? = null, content: @Composable ColumnScope.() -> Unit) {
    // ★ 2026-11-08 공통 필수값 확인(RequiredForm) — 필수 칸에 filled 를 넘기면 [다음]에서 빠진 칸으로 스크롤·강조.
    val form = com.muyeon.app.ui.common.LocalRequiredForm.current
    val check = form != null && required && filled != null
    Column(
        if (check) Modifier.requiredField(form!!, label, label, filled!!) else Modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 17.sp,
                color = if (check && form!!.isError(label)) com.muyeon.app.ui.theme.AppColors.Danger else MuyeonColors.textHead)
            if (required) Text("*", fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MuyeonColors.primary)
        }
        content()
        if (check) com.muyeon.app.ui.common.RequiredHint(form!!, label)
    }
}

@Composable
private fun WizardTextField(
    value: String,
    placeholder: String,
    keyboard: KeyboardType = KeyboardType.Text,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, singleLine = true,
        placeholder = { if (placeholder.isNotEmpty()) Text(placeholder, fontFamily = customFontFamily, fontSize = 14.sp) },
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun WizardMultiline(value: String, placeholder: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange,
        placeholder = { Text(placeholder, fontFamily = customFontFamily, fontSize = 14.sp) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp),
    )
}

@Composable
internal fun WizardMenu(value: String, placeholder: String, options: List<String>, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .border(1.dp, MuyeonColors.border, RoundedCornerShape(10.dp))
                .clickable { open = true }.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                value.ifEmpty { placeholder },
                fontFamily = customFontFamily, fontSize = 15.sp, lineHeight = 18.sp,
                color = if (value.isEmpty()) MuyeonColors.secondary else MuyeonColors.textHead,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.Filled.KeyboardArrowDown, null, tint = MuyeonColors.secondary, modifier = Modifier.size(16.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { o ->
                DropdownMenuItem(
                    text = { Text(o, fontFamily = customFontFamily, fontSize = 14.sp) },
                    onClick = { open = false; onSelect(o) },
                )
            }
        }
    }
}

@Composable
private fun WizardIntMenu(value: Int, options: List<Int>, label: (Int) -> String, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .border(1.dp, MuyeonColors.border, RoundedCornerShape(10.dp))
                .clickable { open = true }.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label(value),
                fontFamily = customFontFamily, fontSize = 15.sp, lineHeight = 18.sp,
                color = MuyeonColors.textHead, modifier = Modifier.weight(1f),
            )
            Icon(Icons.Filled.KeyboardArrowDown, null, tint = MuyeonColors.secondary, modifier = Modifier.size(16.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { o ->
                DropdownMenuItem(
                    text = { Text(label(o), fontFamily = customFontFamily, fontSize = 14.sp) },
                    onClick = { open = false; onSelect(o) },
                )
            }
        }
    }
}

@Composable
internal fun WizardToggle(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
            lineHeight = 17.sp, color = MuyeonColors.textHead, modifier = Modifier.weight(1f),
        )
        Switch(checked = on, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = MuyeonColors.primary))
    }
}

@Composable
private fun PhotoStrip(images: List<String>, uploading: Boolean, onAdd: () -> Unit, onRemove: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.size(78.dp).clip(RoundedCornerShape(10.dp))
                .border(1.dp, MuyeonColors.border, RoundedCornerShape(10.dp))
                .clickable(enabled = !uploading, onClick = onAdd),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Add, "사진 추가", tint = MuyeonColors.secondary, modifier = Modifier.size(22.dp))
        }
        images.forEach { url ->
            Box {
                AsyncImage(
                    QuoteUi.imageUrl(url), null, contentScale = ContentScale.Crop,
                    modifier = Modifier.size(78.dp).clip(RoundedCornerShape(10.dp)),
                    placeholder = com.muyeon.app.ui.components.imageLoadingPainter(),
                )
                Icon(
                    Icons.Filled.Close, "삭제", tint = Color.White,
                    modifier = Modifier.align(Alignment.TopEnd).padding(2.dp).size(16.dp)
                        .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.5f))
                        .clickable { onRemove(url) },
                )
            }
        }
    }
}

@Composable
private fun PreviewRow(label: String, value: String) {
    if (value.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            label,
            fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp,
            lineHeight = 18.sp, color = MuyeonColors.textSub, modifier = Modifier.width(50.dp),
        )
        Text(
            value,
            fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
            lineHeight = 18.sp, color = MuyeonColors.textHead, modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun WizardButton(
    text: String,
    filled: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Text(
        text,
        fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 19.sp,
        color = if (filled) Color.White else MuyeonColors.textHead, textAlign = TextAlign.Center,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    !filled -> Color(0xFFE5E5EA)
                    enabled -> MuyeonColors.primary
                    else -> Color.Gray.copy(alpha = 0.4f)
                },
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 16.dp),
    )
}

/** 지번 주소 앞 2어절 = 지역("서울 강남구") — iOS shortRegion. */
private fun shortRegion(addr: String): String =
    addr.trim().split(" ").filter { it.isNotEmpty() }.take(2).joinToString(" ")

/** 주소 → 좌표. 키가 필요 없는 플랫폼 Geocoder(iOS CLGeocoder 대응). 실패하면 핀 생략. */
private suspend fun geocodeOne(ctx: android.content.Context, query: String): Pair<Double, Double>? =
    withContext(Dispatchers.IO) {
        if (!android.location.Geocoder.isPresent()) return@withContext null
        runCatching {
            @Suppress("DEPRECATION")
            android.location.Geocoder(ctx, java.util.Locale.KOREA)
                .getFromLocationName(query, 1)?.firstOrNull()?.let { it.latitude to it.longitude }
        }.getOrNull()
    }

/**
 * 지역명 → regionCode. /regions 의 name 과 정확히 같은 포맷("서울 강남구")이라 이름으로 찾는다.
 *  못 찾으면 null — 코드 없이도 저장은 되지만 지역 필터에선 빠진다.
 */
private suspend fun regionCodeFor(token: String?, region: String): String? {
    if (region.isEmpty()) return null
    val regions = com.muyeon.app.ui.quote.RegionRepo.fetchRegions(token)
    return regions.firstOrNull { it.name == region }?.code
}
