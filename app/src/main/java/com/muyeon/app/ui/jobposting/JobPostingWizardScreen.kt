package com.muyeon.app.ui.jobposting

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
private const val IMAGES_MAX = 10

private val STEP_TITLES = listOf("기본 정보", "상세 정보", "근무 조건", "등록 완료")

private val YMD = SimpleDateFormat("yyyy-MM-dd", Locale.KOREA)

/**
 * 채용 공고 등록 위저드 — iOS `JobPostingWizardView.swift`(+Steps) 1:1.
 *  4단계(기본정보→상세정보→근무조건→등록완료) + 상단 스텝 인디케이터 + [임시저장][이전][다음].
 *
 * ⚠️ 종전 AOS 는 이걸 단일 폼으로 압축해 두어 대표/상세 이미지·상세 설명·모집 인원·
 *   급여 부가설명·필요 경력 직접입력이 통째로 빠져 있었다(같은 공고인데 등록 경로에 따라
 *   항목이 달랐다). 단계 구성과 필드를 iOS 에 맞춘다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobPostingWizardScreen(
    api: JobPostingApi,
    jobId: Int?,
    onClose: () -> Unit,
    onSaved: () -> Unit,
    /** 공고 공개 한도 — 멤버십 화면(가입·등급 올리기)으로 보낸다. */
    onOpenMembership: () -> Unit = {},
    /** 공고 공개 한도(이미 멤버) — 내 공고 관리 목록으로 보낸다. */
    onOpenMyPostings: () -> Unit = {},
    /** ★ 2026-11-10 레슨 요청 → '채용 공고 쓰기'의 미리 채우기 번호(GET /quotes/recruit-prefill/<id>). 새 공고 전용. */
    prefillId: String? = null,
) {
    var form by remember { mutableStateOf(JobForm()) }
    // ★ 12-17 대표 사진 기본 이미지(비트) — 꺼짐 · 오류면 예전 대표 이미지 칸 그대로.
    val coverVm: com.muyeon.app.ui.cover.DefaultCoverViewModel = org.koin.compose.viewmodel.koinViewModel(key = "cover.job.${jobId ?: "new"}")
    val coverUi by coverVm.state.collectAsState()
    LaunchedEffect(Unit) { coverVm.start(editing = jobId != null) }
    // 미저장 이탈 가드 기준값 — 로드 직후(신규는 빈 폼) 스냅샷과 비교해 dirty 판정.
    var baseline by remember { mutableStateOf(JobForm()) }
    var step by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(jobId != null || prefillId != null) }
    var saving by remember { mutableStateOf(false) }
    var uploadingCover by remember { mutableStateOf(false) }
    var uploadingDetail by remember { mutableStateOf(false) }
    // ★ 2026-10-28 상세 페이지 이미지(detailImages) — 레슨 위저드와 같은 이용권 판정(멤버십 DETAIL_IMAGE).
    var uploadingDetailCut by remember { mutableStateOf(false) }
    var hasDetailEnt by remember { mutableStateOf(false) }
    // 불러온 공고가 이미 이미지형이면 이용권 없이도 계속 고칠 수 있다(서버와 같은 기준).
    var existingDetailType by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    // 공고 공개 한도 초과(403 POSTING_MEMBERSHIP_REQUIRED) — tier 유무로 안내를 나눈다.
    var postingLimit by remember { mutableStateOf<PostingLimitException?>(null) }
    var showExit by remember { mutableStateOf(false) }
    var showPreview by remember { mutableStateOf(false) }
    var showDeadlinePicker by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val required = com.muyeon.app.ui.common.rememberRequiredForm()

    LaunchedEffect(jobId) {
        jobId?.let { api.loadJob(it).onSuccess { f -> form = f; baseline = f; existingDetailType = f.detailType; coverVm.setExisting(f.coverDefaultId, !f.imageUrl.isNullOrEmpty()) } }
        // ★ 2026-11-10 문진 답으로 빈 칸만 채운다(iOS JobWizardVM.loadRecruitPrefill). 실패(만료·권한·네트워크)는 조용히 빈 폼.
        //  baseline 은 빈 폼 그대로 → 채워진 내용도 '작성 중'으로 보고 이탈 확인을 띄운다.
        if (jobId == null && prefillId != null) {
            api.recruitPrefillJob(prefillId).onSuccess { job -> form = applyRecruitPrefill(form, job) }
        }
        loading = false
    }
    LaunchedEffect(Unit) { hasDetailEnt = LessonWizardApi(api.token).hasDetailImage() }
    LaunchedEffect(form.genre) { coverVm.setGenre(form.genre, !form.imageUrl.isNullOrEmpty()) }
    // 단계 전환 시 최상단으로 — 안 하면 중간부터 보인다(iOS scrollTo(topAnchor)).
    LaunchedEffect(step) { scroll.scrollTo(0) }

    val isDirty = form != baseline
    // Step1 필수: 제목·장르·모집분야·지역 (웹 JobCreate submit 검증과 동일 기준)
    val step1Valid = form.title.isNotBlank() &&
        !form.genre.isNullOrEmpty() &&
        !form.fields.isNullOrEmpty() &&
        !form.region.isNullOrEmpty()
    // Step2 필수: 지원 마감일 — 날짜 또는 상시 모집('-') 중 하나를 반드시 고른다.
    //  상시 모집 해제 + 날짜 미선택이면 deadline 이 빠진 채 저장돼 서버가 기존 '-'(상시 모집)를 유지했다.
    val deadlineChosen = !form.deadline.isNullOrBlank()
    val canNext = when (step) {
        0 -> step1Valid
        1 -> deadlineChosen
        else -> true
    }
    val images = form.images ?: emptyList()

    suspend fun readBytes(uri: android.net.Uri): ByteArray? =
        com.muyeon.app.ui.common.UploadImagePreparer.prepare(ctx, uri)

    fun uploadCover(uri: android.net.Uri) {
        uploadingCover = true
        scope.launch {
            readBytes(uri)?.let { bytes ->
                api.uploadImage(bytes)
                    .onSuccess { form = form.copy(imageUrl = it); coverVm.onUserPhoto() }
                    .onFailure { errorMessage = "이미지 업로드에 실패했어요." }
            } ?: run { errorMessage = "이미지 업로드에 실패했어요." }
            uploadingCover = false
        }
    }
    val coverCamera = com.muyeon.app.ui.cover.rememberCoverCamera(onShot = ::uploadCover, onDenied = { errorMessage = ctx.getString(com.muyeon.app.R.string.cover_camera_denied) })
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        uploadingCover = true
        scope.launch {
            readBytes(uri)?.let { bytes ->
                api.uploadImage(bytes)
                    .onSuccess { form = form.copy(imageUrl = it); coverVm.onUserPhoto() }
                    .onFailure { errorMessage = "이미지 업로드에 실패했어요." }
            } ?: run { errorMessage = "이미지 업로드에 실패했어요." }
            uploadingCover = false
        }
    }
    val detailPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = IMAGES_MAX),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        uploadingDetail = true
        scope.launch {
            // 최대 장수를 넘는 선택분은 자른다(이력서 포트폴리오와 동일 정책).
            val room = (IMAGES_MAX - (form.images?.size ?: 0)).coerceAtLeast(0)
            var list = form.images ?: emptyList()
            uris.take(room).forEach { u ->
                readBytes(u)?.let { bytes -> api.uploadImage(bytes).onSuccess { list = list + it } }
            }
            form = form.copy(images = list.ifEmpty { null })
            uploadingDetail = false
        }
    }

    val detailCutAllowed = hasDetailEnt || existingDetailType == "IMAGE"
    val detailCuts = form.detailImages ?: emptyList()
    val detailCutPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = IMAGES_MAX),
    ) { uris ->
        if (uris.isEmpty() || !detailCutAllowed) return@rememberLauncherForActivityResult
        uploadingDetailCut = true
        scope.launch {
            val room = (IMAGES_MAX - (form.detailImages?.size ?: 0)).coerceAtLeast(0)
            var list = form.detailImages ?: emptyList()
            var failed = false
            uris.take(room).forEach { u ->
                val bytes = readBytes(u)
                if (bytes == null) failed = true
                else api.uploadImage(bytes).onSuccess { list = list + it }.onFailure { failed = true }
            }
            // 올리면 IMAGE, 하나도 없으면 그대로(레슨 위저드와 동일).
            form = form.copy(detailImages = list.ifEmpty { null }, detailType = if (list.isEmpty()) form.detailType else "IMAGE")
            if (failed) errorMessage = "상세 이미지 업로드에 실패했어요."
            uploadingDetailCut = false
        }
    }

    fun save(asDraft: Boolean) {
        if (saving) return
        // 등록·수정 저장은 마감일 선택이 필수(임시저장은 작성 중이라 예외). 수정 모드 Step1 '저장'도 여기서 막는다.
        if (!asDraft && !deadlineChosen) {
            step = 1
            errorMessage = DEADLINE_REQUIRED_MESSAGE
            return
        }
        saving = true
        scope.launch {
            // 수정 모드에서 기존 상태(마감·보류)를 임의로 OPEN 으로 되돌리지 않는다.
            //  임시저장(DRAFT)만 '등록하기' 시 OPEN 으로 전환.
            val status = when {
                asDraft -> "DRAFT"
                !form.status.isNullOrEmpty() && form.status != "DRAFT" -> form.status
                else -> "OPEN"
            }
            api.saveJob(jobId, form.copy(status = status), coverVm.saveValue(!form.imageUrl.isNullOrEmpty(), jobId != null))
                .onSuccess { baseline = form; onSaved() }
                .onFailure {
                    val msg = it.message.orEmpty()
                    when {
                        it is PostingLimitException -> postingLimit = it
                        // 구 서버(message 에 코드만 실어 보내던 시절) 호환 — 종전 무료 회원 안내.
                        msg.contains(PostingLimitException.CODE) ->
                            postingLimit = PostingLimitException(null, false, null, null, null, null)
                        else -> errorMessage = msg.ifEmpty { "저장에 실패했어요." }
                    }
                }
            saving = false
        }
    }

    // ★ 2026-11-02 AI 이미지 자동입력 — 모든 단계의 칸을 한 번에 채운다(저장은 사용자가 [등록하기]로).
    //  빈 값 = 모름 → 기존 값 유지. 학원명(academy)은 계정 이름으로 쓰므로 무시, 지역 선택도 건드리지 않는다.
    fun applyAiDraft(d: org.json.JSONObject) {
        form = applyJobAiDraft(form, d)
    }

    // 뒤로가기 공통 — 2단계 이상은 이전 단계로, 1단계는 이탈 확인.
    fun requestBack() {
        if (step > 0) { step -= 1; return }
        if (isDirty) showExit = true else onClose()
    }

    Column(Modifier.fillMaxSize().background(MuyeonColors.surface)) {
        // 내비 — 좌측 뒤로 / 가운데 제목 / 우측 미리보기
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
            Text(
                if (jobId != null) "채용 공고 수정" else "채용 공고 등록",
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp,
                lineHeight = 22.sp, color = MuyeonColors.textHead,
                textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center),
            )
            Icon(
                Icons.Filled.Close, "뒤로", tint = MuyeonColors.body,
                modifier = Modifier.align(Alignment.CenterStart).size(18.dp).clickable { requestBack() },
            )
            Icon(
                Icons.Outlined.Info, "공고 미리보기", tint = MuyeonColors.primary,
                modifier = Modifier.align(Alignment.CenterEnd).size(20.dp).clickable { showPreview = true },
            )
        }

        StepIndicator(step)
        Box(Modifier.fillMaxWidth().height(1.dp).background(MuyeonColors.border))

        if (loading) {
            Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                CircularProgressIndicator(color = MuyeonColors.primary)
            }
            return@Column
        }

        Column(
            Modifier.weight(1f).verticalScroll(scroll)
                .padding(horizontal = 20.dp).padding(top = 18.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            when (step) {
                0 -> {
                    // ★ 2026-11-02 AI 자동입력 카드 — 새 공고일 때만(수정 화면엔 없음, 웹 JobCreate !isEdit 과 같다).
                    if (jobId == null) {
                        com.muyeon.app.ui.common.AiAutofillCard(
                            kind = com.muyeon.app.ui.common.AiAutofillKind.JOB,
                            upload = { api.uploadImage(it) },
                            onDraft = { applyAiDraft(it) },
                        )
                    }
                    SectionHead("기본 정보", "공고의 기본 정보를 입력해 주세요.")
                    Column(Modifier.requiredField(required, "title", "공고 제목", form.title.isNotBlank(), "s0"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        JobField("공고 제목", form.title, "예) 성인 발레 강사 모집", required = true) { form = form.copy(title = it) }
                        RequiredHint(required, "title")
                    }
                    Column(Modifier.requiredField(required, "genre", "장르", !form.genre.isNullOrEmpty(), "s0"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        JobChips("장르", JobFormOptions.genres.map { it to it }, setOfNotNull(form.genre)) {
                            form = form.copy(genre = if (form.genre == it) null else it)
                        }
                        RequiredHint(required, "genre")
                    }
                    Column(Modifier.requiredField(required, "fields", "모집 분야", !form.fields.isNullOrEmpty(), "s0"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        JobChips("모집 분야", ResumeOptions.teachingFields, (form.fields ?: emptyList()).toSet()) { v ->
                            val cur = form.fields ?: emptyList()
                            form = form.copy(fields = (if (cur.contains(v)) cur - v else cur + v).ifEmpty { null })
                        }
                        RequiredHint(required, "fields")
                    }
                    JobChips("수업 대상", ResumeOptions.classTargets, setOfNotNull(form.target)) {
                        form = form.copy(target = if (form.target == it) null else it)
                    }
                    // ★ 자유 텍스트가 아니라 /regions 코드에서 고른다 — regionCode 가 있어야
                    //   공고 목록의 지역 필터·관심조건 매칭 알림이 걸린다(iOS RegionPickRow).
                    Column(Modifier.requiredField(required, "region", "근무 지역", !form.region.isNullOrEmpty(), "s0"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                "근무 지역",
                                fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                                color = MuyeonColors.textHead,
                            )
                            Text(
                                "*",
                                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                                color = MuyeonColors.primary,
                            )
                        }
                        com.muyeon.app.ui.quote.RegionPickRow(
                            token = api.token, placeholder = "지역을 선택하세요",
                            name = form.region.orEmpty(),
                        ) { name, code ->
                            form = form.copy(region = name, regionCode = code)
                        }
                        RequiredHint(required, "region")
                    }
                    if (coverUi.ready != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "대표 이미지",
                                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                                lineHeight = 18.sp, color = MuyeonColors.textHead,
                            )
                            com.muyeon.app.ui.cover.CoverSlotCard(form.imageUrl, coverUi, uploadingCover, onTap = coverVm::openSheet)
                        }
                    } else CoverUpload(form.imageUrl, uploadingCover) {
                        coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    DetailImages(
                        images = images, uploading = uploadingDetail,
                        onAdd = {
                            detailPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        onRemove = { idx ->
                            form = form.copy(images = images.filterIndexed { i, _ -> i != idx }.ifEmpty { null })
                        },
                    )
                }
                1 -> {
                    SectionHead("상세 정보", "지원자에게 보여 줄 상세 내용을 입력해 주세요.")
                    JobMultiline("상세 설명", form.description.orEmpty(), "근무 내용, 지원 자격 등 자세히 적어주세요.") {
                        form = form.copy(description = it)
                    }
                    if (detailCutAllowed) {
                        DetailImages(
                            images = detailCuts, uploading = uploadingDetailCut,
                            title = "상세 페이지 이미지", membershipBadge = true,
                            hint = "이미지를 올리면 공고 상세에 글 대신 이미지가 세로로 보여요(최대 10장).",
                            onAdd = {
                                detailCutPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            onRemove = { idx ->
                                val left = detailCuts.filterIndexed { i, _ -> i != idx }
                                form = form.copy(
                                    detailImages = left.ifEmpty { null },
                                    detailType = if (left.isEmpty()) "TEXT" else form.detailType,
                                )
                            },
                        )
                    } else {
                        DetailCutsLocked(onMembership = onOpenMembership)
                    }
                    JobField("학원명", form.academy.orEmpty(), "예) 미노발레아카데미") { form = form.copy(academy = it) }
                    // ★ 2026-12-09 근무지 주소는 카카오 검색으로만 고른다(좌표 같이 저장) + 나머지 주소(선택).
                    //  옛 공고의 자유 주소는 그대로 보이고, 바꾸려면 다시 검색한다.
                    AddressPickFields(
                        label = stringResource(R.string.job_address_label),
                        address = form.address.orEmpty(), lat = form.lat, lng = form.lng,
                        detail = form.addressDetail.orEmpty(), name = form.academy.orEmpty(),
                        onPick = { a, la, ln -> form = form.copy(address = a, lat = la, lng = ln) },
                        onDetailChange = { form = form.copy(addressDetail = it) },
                    )
                    JobField("가까운 지하철역", form.subway.orEmpty(), "예) 강남역 도보 5분") { form = form.copy(subway = it) }
                    JobChips("고용 형태", JobFormOptions.employments, setOfNotNull(form.employment)) {
                        form = form.copy(employment = if (form.employment == it) null else it)
                    }
                    JobField(
                        "모집 인원", form.headcount?.toString().orEmpty(), "예) 1",
                        keyboard = KeyboardType.Number,
                    ) { form = form.copy(headcount = it.toIntOrNull()) }
                    // 목록 카드의 D-day / 상세의 '지원 마감일' 근거값 — 자유 텍스트는 표기가 제각각이라 휠로 받는다.
                    //  상시 모집 체크 = 마감일 '-'(웹 DateSelect '상시 모집' 과 같은 규약), 해제 = 미입력.
                    DeadlineRow(
                        deadline = form.deadline,
                        onPick = { showDeadlinePicker = true },
                        onToggleOpenEnded = { on -> form = form.copy(deadline = if (on) "-" else null) },
                    )
                    // 지원 방법(선택, 200자) — 웹 JobCreate 와 같은 위치(마감일 바로 아래).
                    JobField(
                        "지원 방법 (선택)", form.applyMethod.orEmpty(),
                        "예: 이력서 제출 후 채팅으로 면접 일정 조율",
                    ) { form = form.copy(applyMethod = it.take(APPLY_METHOD_MAX)) }
                }
                2 -> {
                    SectionHead("근무 조건", "근무 요일·시간·급여·경력 조건을 입력해 주세요.")
                    val days = (form.days ?: "").split("·").filter { it.isNotEmpty() }
                    JobChips("근무 요일", JobFormOptions.weekDays.map { it to it }, days.toSet()) { d ->
                        val next = if (days.contains(d)) days - d else days + d
                        form = form.copy(days = next.joinToString("·").ifEmpty { null })
                    }
                    JobTimeRange("근무 시간", form.time.orEmpty()) { form = form.copy(time = it) }
                    JobChips("급여 (시급)", JobFormOptions.salaryRanges, setOfNotNull(form.salary)) {
                        form = form.copy(salary = if (form.salary == it) null else it)
                    }
                    JobField("급여 부가설명", form.pay.orEmpty(), "예) 경력에 따라 협의") { form = form.copy(pay = it) }
                    JobChips("허용 경력", JobFormOptions.careerLevels, (form.careerLevels ?: emptyList()).toSet()) { v ->
                        val cur = form.careerLevels ?: emptyList()
                        // 상관없음(ANY)은 단독 — 고르면 나머지 해제, 다른 경력을 고르면 상관없음 해제.
                        val next = when {
                            v == "ANY" -> if (cur.contains("ANY")) emptyList() else listOf("ANY")
                            cur.contains(v) -> cur - v
                            else -> (cur - "ANY") + v
                        }
                        form = form.copy(careerLevels = next.ifEmpty { null })
                    }
                    JobField(
                        "필요 경력 직접입력", form.careerText.orEmpty(),
                        "예) 발레 전공 5년 이상, 입시 지도 경험 우대",
                    ) { form = form.copy(careerText = it.ifBlank { null }) }

                    // 원하는 강사 조건 — 웹 JobCreate 와 항목이 같아야 한다.
                    JobChips(
                        "지도 가능 분야(우대)", ResumeOptions.teachingFields,
                        (form.pref.fields ?: emptyList()).toSet(),
                    ) { v ->
                        val cur = form.pref.fields ?: emptyList()
                        val next = if (cur.contains(v)) cur - v else cur + v
                        form = form.copy(pref = form.pref.copy(fields = next.ifEmpty { null }))
                    }
                    JobYesNo("예고 출신 우대", form.pref.artHigh) { form = form.copy(pref = form.pref.copy(artHigh = it)) }
                    JobYesNo("대학 졸업 우대", form.pref.university) { form = form.copy(pref = form.pref.copy(university = it)) }
                    JobField("우대 대학명", form.pref.universityName.orEmpty(), "예: 한예종, 세종대 (선택)") {
                        form = form.copy(pref = form.pref.copy(universityName = it.ifBlank { null }))
                    }
                    JobYesNo("무용단 출신 우대", form.pref.company) { form = form.copy(pref = form.pref.copy(company = it)) }
                    JobYesNo("자격증 필수", form.pref.certRequired) { form = form.copy(pref = form.pref.copy(certRequired = it)) }
                    JobYesNo("영상 포트폴리오 필수", form.pref.videoRequired) {
                        form = form.copy(pref = form.pref.copy(videoRequired = it))
                    }
                    JobField("기타 우대 조건", form.pref.note.orEmpty(), "예: 성인반 경험자 우대") {
                        form = form.copy(pref = form.pref.copy(note = it.ifBlank { null }))
                    }
                }
                else -> {
                    SectionHead("등록 완료", "입력한 내용을 확인하고 등록해 주세요.")
                    SummaryRow("공고 제목", form.title)
                    SummaryRow("장르", form.genre.orEmpty())
                    SummaryRow("모집 분야", (form.fields ?: emptyList()).joinToString(", ") { ResumeOptions.fieldLabel(it) })
                    SummaryRow("근무 지역", form.region.orEmpty())
                    SummaryRow("근무 요일", form.days.orEmpty())
                    SummaryRow("급여", JobFormOptions.salaryLabel(form.salary))
                    SummaryRow("지원 마감일", if (form.deadline.isNullOrEmpty()) "" else displayDeadline(form.deadline))
                    SummaryRow("지원 방법", form.applyMethod?.trim().orEmpty())
                    SummaryRow("상세 이미지", if (images.isEmpty()) "" else "${images.size}장")
                    Row(
                        Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .border(1.dp, MuyeonColors.primary, RoundedCornerShape(12.dp))
                            .clickable { showPreview = true }
                            .padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Visibility, null, tint = MuyeonColors.primary, modifier = Modifier.size(15.dp))
                        Text(
                            "미리보기",
                            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                            lineHeight = 18.sp, color = MuyeonColors.primary,
                        )
                    }
                    Text(
                        "공고는 등록하자마자 강사님들에게 보여요. 임시저장한 공고는 목록에서 언제든 이어서 작성할 수 있어요.",
                        fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp,
                        lineHeight = 18.sp, color = MuyeonColors.chevron,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        Row(
            Modifier.padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (step == 0) {
                // 수정 모드는 '임시저장'(DRAFT 강등) 대신 현재 상태 그대로 저장.
                JobButton(
                    if (jobId == null) "임시저장" else "저장",
                    filled = false, enabled = !saving, modifier = Modifier.weight(1f),
                ) { save(jobId == null) }
            } else {
                JobButton("이전", filled = false, enabled = true, modifier = Modifier.weight(1f)) { step -= 1 }
            }
            if (step < 3) {
                // 공통 필수값 확인 — 이 단계에서 빠진 칸으로 스크롤·강조·토스트(RequiredForm). 마감일은 단계 2 묶음.
                JobButton("다음", filled = true, enabled = true, modifier = Modifier.weight(1f)) {
                    if (required.validate(ctx, "s$step") && canNext) step += 1
                    else if (step == 1 && !deadlineChosen) android.widget.Toast.makeText(ctx, ctx.getString(R.string.required_missing, "지원 마감일"), android.widget.Toast.LENGTH_SHORT).show()
                }
            } else {
                JobButton(
                    if (saving) "등록 중…" else "등록하기",
                    filled = true, enabled = !saving, modifier = Modifier.weight(1f),
                ) { save(false) }
            }
        }
    }

    if (showPreview) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showPreview = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) { JobPostingPreviewScreen(form) { showPreview = false } }
    }

    if (showDeadlinePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = form.deadline?.take(10)
                ?.let { runCatching { YMD.parse(it)?.time }.getOrNull() } ?: System.currentTimeMillis(),
        )
        DatePickerDialog(
            onDismissRequest = { showDeadlinePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    // [완료] 를 눌렀을 때만 반영 → 취소하면 기존 값(또는 미정) 유지(iOS 와 동일).
                    state.selectedDateMillis?.let { form = form.copy(deadline = YMD.format(Date(it))) }
                    showDeadlinePicker = false
                }) { Text("완료", fontFamily = customFontFamily, color = MuyeonColors.primary) }
            },
            dismissButton = {
                TextButton(onClick = { showDeadlinePicker = false }) {
                    Text("취소", fontFamily = customFontFamily, color = MuyeonColors.textSub)
                }
            },
        ) { DatePicker(state) }
    }

    if (coverUi.sheet) com.muyeon.app.ui.cover.CoverPhotoSheet(
        canNext = coverUi.canNext,
        canDelete = !form.imageUrl.isNullOrEmpty() || coverUi.picked != null,
        onAlbum = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onCamera = coverCamera,
        onNext = { form = form.copy(imageUrl = null); coverVm.next() },
        onDelete = { form = form.copy(imageUrl = null); coverVm.remove() },
        onDismiss = coverVm::closeSheet,
    )
    if (showExit) {
        JobExitPrompt(
            // 수정 모드에서 '임시저장'을 하면 이미 게시된 공고가 DRAFT 로 내려간다 → 신규일 때만 임시저장.
            saveLabel = if (jobId == null) "임시저장 후 나가기" else "저장하고 나가기",
            onSave = { showExit = false; save(jobId == null) },
            onDiscard = { showExit = false; onClose() },
            onCancel = { showExit = false },
        )
    }
    postingLimit?.let { e ->
        val tier = e.tier
        if (e.hasData && tier != null) {
            // 이미 멤버 — 가입 유도가 아니라 공고 정리 / 등급 올리기.
            val message = e.serverMessage ?: (
                "$tier 멤버십은 공개 중인 ${e.kindLabel} 공고를 ${e.limit ?: 0}개까지 등록할 수 있어요" +
                    "(현재 ${e.used ?: 0}개). 마감할 공고를 정리하거나 멤버십 등급을 올려 주세요."
                )
            PostingLimitPrompt(
                message = message,
                onMyPostings = { postingLimit = null; onOpenMyPostings() },
                onUpgrade = { postingLimit = null; onOpenMembership() },
                onClose = { postingLimit = null },
            )
        } else {
            // 무료 회원(tier null) 또는 data 없는 구 응답 — 종전 가입 유도. 문구는 서버 것이 있으면 그것.
            QuoteDialog(
                "공고를 하나 더 등록할까요?",
                e.serverMessage.takeIf { e.hasData }
                    ?: "무료 회원은 공개중인 공고를 1개까지 등록할 수 있어요. 멤버십에 가입하면 공고를 더 등록할 수 있어요.",
                "멤버십 보기",
                onConfirm = { postingLimit = null; onOpenMembership() },
                onDismiss = { postingLimit = null },
            )
        }
    }
    errorMessage?.let { msg ->
        QuoteDialog("오류", msg, "확인", onConfirm = { errorMessage = null }, onDismiss = { errorMessage = null })
    }
}

/**
 * ★ 2026-11-02 AI 지도 분야 코드 → 앱 칩 코드.
 *  ★ 2026-11-07 앱 칩(ResumeOptions.teachingFields)을 서버·웹·iOS 와 같은 새 코드(BASIC…OTHER)로 바꿔 AI 코드를 그대로 받는다.
 *  옛 코드로 온 값만 뜻이 같은 새 코드로 옮긴다(애매한 유아·초등·한국무용 등은 버림).
 */
private val AI_FIELD_TO_APP_CHIP = mapOf(
    "BALLET_ADULT" to "HOBBY",
    "BALLET_MAJOR" to "MAJOR",
    "BALLET_EXAM" to "EXAM",
)

private fun mapAiTeachingFields(codes: List<String>): List<String> =
    codes.map { it.uppercase() }
        .mapNotNull { c -> AI_FIELD_TO_APP_CHIP[c] ?: c.takeIf { code -> ResumeOptions.teachingFields.any { it.first == code } } }
        .distinct()

/**
 * ★ 2026-11-02 AI draft → 위저드 폼. 웹 JobCreate.applyAiAutofill 과 같은 규칙(빈 값은 기존 유지).
 *  ★ 비어 있는 칸만 채운다 — 사용자가 이미 적거나 고른 값은 덮지 않는다(위저드는 새 공고 전용이라 대개 비어 있다).
 *  선택지 칸은 이 화면 칩에 있는 값만 받는다 — 칩에 없는 값이 들어가면 화면엔 안 보이는데 저장만 된다.
 */
private fun applyJobAiDraft(f: JobForm, d: org.json.JSONObject): JobForm {
    fun <T> pick(v: String?, opts: List<Pair<String, T>>) = v?.takeIf { c -> opts.any { it.first == c } }
    fun String?.empty() = this.isNullOrBlank()
    fun List<*>?.empty() = this.isNullOrEmpty()
    val genre = d.aiText("genre")?.takeIf { it in JobFormOptions.genres }
    val days = d.aiList("workDays").toSet().let { set -> JobFormOptions.weekDays.filter { it in set } }
    val careers = d.aiList("careerLevels").filter { c -> JobFormOptions.careerLevels.any { it.first == c } }
        .let { if ("ANY" in it) listOf("ANY") else it }
    // 지도 가능 분야(우대) — 웹은 draft.fields 를 preferences.fields 로 쓴다. 새 코드는 앱 칩 코드로 옮긴다.
    val prefFields = mapAiTeachingFields(d.aiList("fields"))
    val headcount = d.aiText("headcount")?.let { Regex("\\d+").find(it)?.value?.toIntOrNull() }?.takeIf { it > 0 }
    val deadline = d.aiText("deadline")?.takeIf { it == "-" || Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(it) }
    val note = d.aiText("preferred")
    return f.copy(
        title = if (f.title.isBlank()) d.aiText("title") ?: f.title else f.title,
        genre = if (f.genre.empty()) genre ?: f.genre else f.genre,
        days = if (f.days.empty()) days.takeIf { it.isNotEmpty() }?.joinToString("·") ?: f.days else f.days,
        time = if (f.time.empty()) d.aiText("workTime")?.let(::parseAiTimeRange) ?: f.time else f.time,
        salary = if (f.salary.empty()) pick(d.aiText("salary"), JobFormOptions.salaryRanges) ?: f.salary else f.salary,
        pay = if (f.pay.empty()) d.aiText("pay") ?: f.pay else f.pay,
        careerLevels = if (f.careerLevels.empty()) careers.ifEmpty { null } ?: f.careerLevels else f.careerLevels,
        employment = if (f.employment.empty()) pick(d.aiText("employment"), JobFormOptions.employments) ?: f.employment else f.employment,
        target = if (f.target.empty()) pick(d.aiText("target"), ResumeOptions.classTargets) ?: f.target else f.target,
        headcount = f.headcount ?: headcount,
        deadline = if (f.deadline.empty()) deadline ?: f.deadline else f.deadline,
        address = if (f.address.empty()) d.aiText("address") ?: f.address else f.address,
        applyMethod = if (f.applyMethod.empty()) d.aiText("applyMethod")?.take(APPLY_METHOD_MAX) ?: f.applyMethod else f.applyMethod,
        description = if (f.description.empty()) d.aiText("description") ?: f.description else f.description,
        pref = f.pref.copy(
            fields = if (f.pref.fields.empty()) prefFields.ifEmpty { null } ?: f.pref.fields else f.pref.fields,
            note = if (f.pref.note.empty()) note ?: f.pref.note else f.pref.note,
        ),
    )
}

/**
 * ★ 2026-11-10 레슨 요청 미리 채우기 — job { form{title,genre,target,region,regionCode,workTime,desc}, workDays[], fields[] } → 빈 칸만.
 *  iOS applyRecruitPrefill 과 같다: AI 초안 규칙(허용 코드만·빈 칸만)을 쓰고, 모집 분야(fields)·지역은 따로 채운다.
 *  ⚠️ AOS AI 초안의 fields 는 '우대 분야'(pref.fields)라 여기선 넘기지 않고 모집 분야(form.fields)로 넣는다.
 */
private fun applyRecruitPrefill(f: JobForm, job: org.json.JSONObject): JobForm {
    val src = job.optJSONObject("form") ?: org.json.JSONObject()
    val d = org.json.JSONObject(src.toString())
    if (!d.has("description") && d.has("desc")) d.put("description", d.opt("desc"))
    job.optJSONArray("workDays")?.let { d.put("workDays", it) }
    d.remove("fields")
    var out = applyJobAiDraft(f, d)
    if (out.fields.isNullOrEmpty()) {
        val fields = job.aiList("fields").filter { c -> com.muyeon.app.ui.resume.ResumeOptions.teachingFields.any { it.first == c } }
        if (fields.isNotEmpty()) out = out.copy(fields = fields)
    }
    if (out.region.isNullOrBlank()) {
        d.aiText("region")?.let { out = out.copy(region = it, regionCode = d.aiText("regionCode")) }
    }
    return out
}

/**
 * ★ 2026-11-02 근무 시간 원문 → 시간 선택 칸 형식 "HH:MM ~ HH:MM"(5분 단위).
 *  "14:00~22:00", "14시~22시 30분", "오후 2시 ~ 10시", "14~22시" 를 읽는다. 못 읽으면 null(기존 값 유지) —
 *  자유 문장을 그대로 넣으면 선택 칸엔 안 보이는데 저장만 된다.
 */
private fun parseAiTimeRange(raw: String): String? {
    val sides = raw.split('~', '-', '–', '∼', '〜').map { it.trim() }.filter { it.isNotEmpty() }
    if (sides.size != 2) return null
    val re = Regex("(오전|오후)?\\s*(\\d{1,2})\\s*(?:[:시]\\s*(\\d{1,2})?)?")
    var pm = false
    val times = sides.map { side ->
        val m = re.find(side) ?: return null
        val ampm = m.groupValues[1]
        if (ampm == "오후") pm = true else if (ampm == "오전") pm = false
        var h = m.groupValues[2].toIntOrNull() ?: return null
        val min = m.groupValues[3].toIntOrNull() ?: 0
        // '오후 2시 ~ 10시' 처럼 뒤쪽 오전/오후가 생략되면 앞쪽을 따른다.
        if (pm && h < 12) h += 12
        if (h > 23 || min > 59) return null
        "%02d:%02d".format(h, min - min % 5)
    }
    return "${times[0]} ~ ${times[1]}"
}

/** 지원 방법 최대 길이 — 서버 CreateJobDto.applyMethod @MaxLength(200). */
private const val APPLY_METHOD_MAX = 200

private fun displayDeadline(raw: String?): String {
    if (raw == "-") return "상시 모집"
    val d = raw?.takeIf { it.isNotEmpty() } ?: return DEADLINE_PLACEHOLDER
    return d.take(10).replace("-", ".")
}

private const val DEADLINE_PLACEHOLDER = "날짜를 선택해 주세요"
private const val DEADLINE_REQUIRED_MESSAGE = "마감일을 선택하거나 상시 모집을 선택해 주세요."

/** 스텝 인디케이터 (1—2—3—4). */
@Composable
private fun StepIndicator(step: Int) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        (0..3).forEach { i ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    Modifier.size(26.dp).clip(CircleShape)
                        .background(if (i <= step) MuyeonColors.primary else MuyeonColors.border),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "${i + 1}",
                        fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                        lineHeight = 16.sp,
                        color = if (i <= step) Color.White else MuyeonColors.chevron,
                    )
                }
                Text(
                    STEP_TITLES[i],
                    fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = if (i == step) MuyeonColors.textHead else MuyeonColors.chevron,
                )
            }
            if (i < 3) {
                Box(
                    Modifier.weight(1f).padding(top = 12.dp).height(2.dp)
                        .background(if (i < step) MuyeonColors.primary else MuyeonColors.border),
                )
            }
        }
    }
}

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

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(
            label,
            fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp,
            lineHeight = 16.sp, color = MuyeonColors.textSub, modifier = Modifier.width(80.dp),
        )
        Text(
            value.ifEmpty { "-" },
            fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
            lineHeight = 17.sp, color = MuyeonColors.textHead,
        )
    }
}

@Composable
private fun JobMultiline(label: String, value: String, placeholder: String, onChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            label,
            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp,
            lineHeight = 18.sp, color = MuyeonColors.textHead,
        )
        OutlinedTextField(
            value = value, onValueChange = onChange,
            placeholder = {
                Text(placeholder, fontFamily = customFontFamily, fontSize = 14.sp, color = MuyeonColors.chevron)
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
        )
    }
}

/** 대표 이미지 — 없으면 점선 업로드 박스, 있으면 160dp 미리보기(iOS coverUpload). */
@Composable
private fun CoverUpload(imageUrl: String?, uploading: Boolean, onPick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "대표 이미지",
            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp,
            lineHeight = 18.sp, color = MuyeonColors.textHead,
        )
        if (!imageUrl.isNullOrEmpty()) {
            AsyncImage(
                QuoteUi.imageUrl(imageUrl), null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onPick),
                    placeholder = com.muyeon.app.ui.components.imageLoadingPainter(),
            )
        } else {
            Column(
                Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFF7F7F7))
                    .border(1.dp, MuyeonColors.border, RoundedCornerShape(12.dp))
                    .clickable(enabled = !uploading, onClick = onPick),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            ) {
                if (uploading) {
                    CircularProgressIndicator(color = MuyeonColors.primary, modifier = Modifier.size(24.dp))
                } else {
                    Icon(Icons.Filled.AddPhotoAlternate, null, tint = MuyeonColors.textSub, modifier = Modifier.size(26.dp))
                    Text(
                        "이미지 업로드",
                        fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                        lineHeight = 17.sp, color = MuyeonColors.textSub,
                    )
                    Text(
                        "JPG, PNG (최대 5MB)",
                        fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp,
                        lineHeight = 15.sp, color = MuyeonColors.chevron,
                    )
                }
            }
        }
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
    membershipBadge: Boolean = false,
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
            if (membershipBadge) MembershipBadge()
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

@Composable
private fun MembershipBadge() {
    Text(
        "멤버십",
        fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, lineHeight = 12.sp,
        color = Color.White,
        modifier = Modifier.clip(CircleShape).background(MuyeonColors.primary).padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/** 상세 페이지 이미지 잠금 — 이용권이 없을 때. 웹 DetailImageField 잠금 카드와 같은 안내 + [멤버십 혜택 보기]. */
@Composable
private fun DetailCutsLocked(onMembership: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "상세 페이지 이미지",
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                lineHeight = 18.sp, color = MuyeonColors.textHead,
            )
            MembershipBadge()
        }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFFF7F7F7)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Lock, null, tint = MuyeonColors.textSub, modifier = Modifier.size(14.dp))
                Text(
                    "멤버십이 있으면 공고 상세를 이미지로 꾸밀 수 있어요.",
                    fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp,
                    lineHeight = 17.sp, color = MuyeonColors.textSub,
                )
            }
            Text(
                "멤버십 혜택 보기",
                fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 16.sp,
                color = MuyeonColors.primary,
                modifier = Modifier.clip(RoundedCornerShape(8.dp))
                    .border(1.dp, MuyeonColors.primary, RoundedCornerShape(8.dp))
                    .clickable(onClick = onMembership)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun DeadlineRow(deadline: String?, onPick: () -> Unit, onToggleOpenEnded: (Boolean) -> Unit) {
    val text = displayDeadline(deadline)
    val openEnded = deadline == "-"
    val hasDate = !deadline.isNullOrEmpty() && !openEnded
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "지원 마감일",
            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp,
            lineHeight = 18.sp, color = MuyeonColors.textHead,
        )
        // 상시 모집이면 날짜 선택을 막는다(웹은 date 입력 disabled).
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .background(if (openEnded) Color(0xFFF7F7F7) else Color.Transparent)
                .border(1.dp, MuyeonColors.border, RoundedCornerShape(10.dp))
                .clickable(enabled = !openEnded, onClick = onPick)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text,
                fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp,
                lineHeight = 17.sp,
                color = if (hasDate) MuyeonColors.textHead else MuyeonColors.chevron,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.Filled.CalendarMonth, null, tint = MuyeonColors.chevron, modifier = Modifier.size(13.dp))
        }
        // 체크 = '-' 저장, 해제 = 미입력. 날짜가 있던 상태에서 체크하면 날짜는 지워진다.
        Row(
            Modifier.clickable { onToggleOpenEnded(!openEnded) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = openEnded, onCheckedChange = onToggleOpenEnded,
                colors = CheckboxDefaults.colors(checkedColor = MuyeonColors.primary),
            )
            Text(
                "상시 모집",
                fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp,
                lineHeight = 17.sp, color = MuyeonColors.textHead,
            )
        }
        // 날짜도 상시 모집도 고르지 않았으면 인라인 안내('다음'은 비활성).
        if (deadline.isNullOrBlank()) {
            Text(
                DEADLINE_REQUIRED_MESSAGE,
                fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp,
                lineHeight = 15.sp, color = MuyeonColors.danger,
            )
        }
    }
}

/**
 * 작성 중 이탈 확인 — iOS `PostingClosePrompt` / confirmationDialog 대응.
 *  버튼이 3개라 AlertDialog 의 confirm/dismiss 두 슬롯으로는 못 담아 목록형으로 만든다.
 */
@Composable
private fun JobExitPrompt(
    saveLabel: String,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
    onCancel: () -> Unit,
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onCancel) {
        Column(
            Modifier.clip(RoundedCornerShape(16.dp)).background(MuyeonColors.surface).padding(vertical = 20.dp),
        ) {
            Text(
                "작성 중인 내용이 사라져요.",
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                lineHeight = 19.sp, color = MuyeonColors.textHead,
                modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp),
            )
            ExitAction(saveLabel, MuyeonColors.primary, onSave)
            ExitAction("저장 안 하고 나가기", MuyeonColors.danger, onDiscard)
            ExitAction("계속 작성", MuyeonColors.textSub, onCancel)
        }
    }
}

/** 공고 공개 한도(멤버) — [내 공고 관리] / [등급 올리기] / [닫기]. JobExitPrompt 와 같은 세로 액션 시트 모양. */
@Composable
private fun PostingLimitPrompt(
    message: String,
    onMyPostings: () -> Unit,
    onUpgrade: () -> Unit,
    onClose: () -> Unit,
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.clip(RoundedCornerShape(16.dp)).background(MuyeonColors.surface).padding(vertical = 20.dp),
        ) {
            Text(
                "공고 등록 한도에 도달했어요",
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                lineHeight = 19.sp, color = MuyeonColors.textHead,
                modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 8.dp),
            )
            Text(
                message,
                fontFamily = customFontFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp,
                lineHeight = 20.sp, color = MuyeonColors.textSub,
                modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 12.dp),
            )
            ExitAction("내 공고 관리", MuyeonColors.primary, onMyPostings)
            ExitAction("등급 올리기", MuyeonColors.primary, onUpgrade)
            ExitAction("닫기", MuyeonColors.textSub, onClose)
        }
    }
}

@Composable
private fun ExitAction(text: String, color: Color, onClick: () -> Unit) {
    Text(
        text,
        fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
        lineHeight = 18.sp, color = color, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
    )
}
