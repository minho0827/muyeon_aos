package com.muyeon.app.ui.resume

import com.muyeon.app.ui.common.fadeAlpha

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.MuyeonDialog
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind
import com.muyeon.app.ui.quote.QuoteDialog
import com.muyeon.app.ui.quote.QuoteUi
import com.muyeon.app.ui.review.ReviewApi
import com.muyeon.app.ui.review.ReviewList
import com.muyeon.app.ui.review.ReviewOptions
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * 공개 프로필(강사 상세) — iOS `PublicProfileView.swift` 이식.
 *  히어로(사진·이름·평점) + 섹션(소개/전문분야/활동지역/레슨시간/경력/학력/자격증/공연/수상/포트폴리오/후기)
 *  + 하단 CTA(문의하기·견적요청) + 찜/신고.
 *
 *  preview=true 는 **본인이 일반회원 시점으로 확인**하는 모드(공개범위 화면의 미리보기).
 */
@Composable
fun PublicProfileScreen(
    api: ResumeApi,
    reviewApi: ReviewApi,
    userId: Int,
    preview: Boolean = false,
    src: String? = null,
    // 학원·공연팀(채용) 시점 — 하단 CTA 가 무료 [채팅하기] 하나로 바뀐다(iOS recruitMode)
    recruitMode: Boolean = false,
    // 다른 화면 안에 끼워 넣은 경우 — 자체 뒤로가기 버튼을 숨긴다(iOS embedded)
    embedded: Boolean = false,
    // 열람 전용 맥락 — 하단 CTA 전체 숨김(iOS hideCta)
    hideCta: Boolean = false,
    // 이미 받아둔 프로필로 시작(지원자 이력서 등) — 네트워크 재조회를 하지 않는다
    initialProfile: PublicProfile? = null,
    onClose: () -> Unit,
    onOpenChat: (Int) -> Unit,
    /** 레슨 문의 — 강사의 대표 장르(첫 장르)의 견적 종류 id 를 넘긴다(웹 Home·LessonTab 과 같이 종류 고르기를 건너뛴다). */
    onRequestQuote: (category: String?) -> Unit,
    onOpenReviews: () -> Unit,
    // 이미 이 강사에게 견적요청했고 응답이 있으면 [받은 견적 보기] → 받은 견적(quoteId) (iOS onReceivedQuotes)
    onOpenReceivedQuotes: (Int) -> Unit = {},
    /** 내 후기 [수정] → 작성 화면 수정 모드. 비우면 [수정]·[삭제] 를 그리지 않는다(미리보기·지원자 화면). */
    onEditMyReview: (() -> Unit)? = null,
    /** 내 후기 삭제 뒤(이 화면 후기는 여기서 다시 읽는다). */
    onDeletedMyReview: () -> Unit = {},
) {
    var profile by remember { mutableStateOf<PublicProfile?>(null) }
    var reviews by remember { mutableStateOf<ReviewList?>(null) }
    var loading by remember { mutableStateOf(true) }
    // ★ 2026-11-19 탈퇴한 회원(404 MEMBER_WITHDRAWN) — 안내 + 찜 목록에서 빼기
    var withdrawn by remember { mutableStateOf(false) }
    var scrapped by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var reportOpen by remember { mutableStateOf(false) }
    var deleteOpen by remember { mutableStateOf(false) }
    // 이 화면은 사용자 단위라 이력서 id 가 없다. '구직'에 노출되는 건 기본 이력서이므로 그걸 관리 대상으로 삼는다.
    var myResumeId by remember { mutableStateOf<Int?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    // 무용수 활동유형은 레슨(견적) 요청 불가(2026-09-26 정책) — 버튼은 보이고, 누르면 안내 후 일반 전환 시 이어서 진행(iOS attemptQuote).

    // 본인 프로필 → [수정하기](별도 액티비티)에서 돌아오면 다시 읽는다(결과 키 RESUME/PROFILE).
    var reloadTick by rememberSaveable { mutableIntStateOf(0) }
    val editLauncher = com.muyeon.app.result.rememberResultLauncher { keys ->
        if (com.muyeon.app.result.ResultKeys.RESUME in keys || com.muyeon.app.result.ResultKeys.PROFILE in keys) {
            reloadTick++
        }
    }

    LaunchedEffect(userId, preview, initialProfile, reloadTick, com.muyeon.app.auth.accountEpoch()) {
        if (initialProfile != null) {
            profile = initialProfile
            scrapped = initialProfile.scrapped == true
        } else {
            api.publicProfile(userId, preview, src).onSuccess {
                profile = it
                scrapped = it.scrapped == true
                if (it.selfView == true) {
                    api.list().onSuccess { items ->
                        myResumeId = (items.firstOrNull { r -> r.isDefault } ?: items.firstOrNull())?.id
                    }
                }
            }.onFailure { withdrawn = it is MemberWithdrawnException }
        }
        reviewApi.list(userId).onSuccess { reviews = it }
        loading = false
    }

    // 내 프로필(본인 열람/미리보기) — 자기 자신에게 채팅/문의 CTA는 무의미하므로 하단 CTA 전체 숨김(iOS isSelfProfile).
    val isSelf = preview || profile?.selfView == true
    val playing = com.muyeon.app.ui.portfolio.rememberProfileVideoState()

    Box(Modifier.fillMaxSize().background(MuyeonColors.surface)) {
        if (loading) {
            CircularProgressIndicator(color = MuyeonColors.primary, modifier = Modifier.align(Alignment.Center))
            return@Box
        }
        val p = profile
        if (p == null && withdrawn) {
            com.muyeon.app.ui.components.EmptyView(
                androidx.compose.ui.res.stringResource(com.muyeon.app.R.string.member_withdrawn_title),
                modifier = Modifier.align(Alignment.Center),
                content = androidx.compose.ui.res.stringResource(com.muyeon.app.R.string.member_withdrawn_desc),
                buttonText = androidx.compose.ui.res.stringResource(com.muyeon.app.R.string.member_withdrawn_unscrap),
                onButton = {
                    scope.launch { api.setScrap(userId, false).onSuccess { onClose() }.onFailure { toast = it.message } }
                },
            )
            return@Box
        }
        if (p == null) {
            Text(
                "프로필을 불러오지 못했어요",
                fontFamily = customFontFamily, fontSize = 14.sp, color = MuyeonColors.secondary,
                modifier = Modifier.align(Alignment.Center),
            )
            return@Box
        }

        Column(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                ProfileHero(p)
                // 본문 — iOS content(p): 이름/배지/칩/확인 기관/한 줄 소개/예시 안내/본인 안내 → 섹션
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                    // 이름 + 찜(iOS nameHeader — 하트는 이름 줄 오른쪽)
                    Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            p.name ?: "강사",
                            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp,
                            lineHeight = 26.sp, color = MuyeonColors.textHead,
                        )
                        if (p.isDemoProfile == true) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "프로필 예시",
                                fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp,
                                color = MuyeonColors.primary,
                                modifier = Modifier.clip(RoundedCornerShape(99.dp))
                                    .background(MuyeonColors.primary.copy(alpha = 0.10f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        if (!preview) {
                            ProfileFavoriteButton(scrapped) {
                                // ★ 11-17 비로그인 — 하트가 칠해졌다가 서버 401 로 조용히 되돌아갔다(운영 로그 확인). 로그인으로 보내고 돌아오게.
                                if (com.muyeon.app.utils.TokenManager.getAccessToken(ctx).isNullOrBlank()) {
                                    com.muyeon.app.ui.auth.LoginActivity.start(ctx, "/teachers/$userId")
                                    return@ProfileFavoriteButton
                                }
                                val next = !scrapped
                                scrapped = next
                                scope.launch { api.setScrap(userId, next).onFailure { scrapped = !next } }
                            }
                        }
                    }
                    CredentialBadgeRow(p.badges) // ★ 2026-10-12
                    ChipRow(p, onOpenReviews)
                    // ★ 2026-12-24 수업 대상 · 레슨 스타일 두 줄(2안) — 값이 없는 줄은 넣지 않는다.
                    com.muyeon.app.ui.lessonstyle.TeacherLessonInfo(
                        p.targets.map(ResumeOptions::targetLabel),
                        com.muyeon.app.ui.lessonstyle.rememberLessonStyleLabels(p.lessonStyles, p.lessonStyleLabels),
                        Modifier.padding(top = 12.dp),
                    )
                    // ★ 2026-11-04 확인 기관 로고(이름·분야 바로 아래) — 비어 있으면 문구·자리 모두 그리지 않는다.
                    p.badges?.logos?.takeIf { it.isNotEmpty() }?.let {
                        VerifiedLogoRow(it, Modifier.padding(top = 10.dp))
                    }
                    p.oneLiner?.takeIf { it.isNotEmpty() }?.let {
                        Text(
                            it,
                            fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp,
                            lineHeight = 20.sp, color = MuyeonColors.textSub,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    if (p.isDemoProfile == true) {
                        Text(
                            "무용연에서 제공하는 프로필 예시예요. 실제 강사가 아니므로 레슨 문의, 견적 요청 및 예약은 이용할 수 없어요.",
                            fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp,
                            lineHeight = 19.sp, color = MuyeonColors.textSub,
                            modifier = Modifier.fillMaxWidth().padding(top = 14.dp)
                                .clip(RoundedCornerShape(12.dp)).background(MuyeonColors.tileIdle).padding(14.dp),
                        )
                    }
                    // 본인 프로필(채용 시점) — 공개범위 안내(iOS recruitStatus)
                    if (recruitMode && p.selfView == true) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 14.dp)
                                .clip(RoundedCornerShape(12.dp)).background(MuyeonColors.tileIdle).padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.AccountCircle, null, tint = MuyeonColors.primary, modifier = Modifier.size(14.dp).padding(top = 1.dp))
                            Text(
                                "내 프로필이에요. 비공개로 설정한 항목은 나에게만 보이고 다른 회원에게는 노출되지 않아요.",
                                fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp,
                                lineHeight = 19.sp, color = MuyeonColors.textSub,
                            )
                        }
                    }
                }
                // 내 후기 줄의 [수정]·[삭제] — 부품(ReviewOwnerActions)을 칸에 끼워 넣기만 한다.
                val mineActions: @Composable () -> Unit = {
                    onEditMyReview?.let { edit ->
                        com.muyeon.app.ui.review.ReviewOwnerActions(
                            reviewApi, userId, onEdit = edit,
                            onDeleted = {
                                onDeletedMyReview()
                                scope.launch { reviewApi.list(userId).onSuccess { reviews = it } }
                            },
                        )
                    }
                }
                ProfileBody(p, reviews, isSelf, onOpenReviews, mineActions, onOpenVideo = { playing.index = it })   // 레이아웃 분기
                Spacer(Modifier.height(20.dp))
            }

            // 하단 CTA(iOS ctaBar) — 채용 시점은 무료 [채팅하기] 하나,
            //  일반은 기존 채팅방이 있을 때만 [문의하기] + [레슨 문의](이미 받은 견적이 있으면 [받은 견적 보기]).
            // ★ 2026-11-26 원장(ACADEMY 보유·공연팀 모드 아님)이면 채용 모드 CTA 가 [레슨요청]이다(RecruitMode.kt AcademyLessonRequest).
            val academyLessonFirst = AcademyLessonRequest.isAcademy(com.muyeon.app.ui.common.rememberActiveType())
            if (!hideCta && !isSelf) {
                ProfileCtaBar {
                    if (p.isDemoProfile == true && !recruitMode) {
                        CtaButton("문의하기", filled = false, enabled = false, modifier = Modifier.weight(1f)) {}
                        CtaButton("레슨 견적 요청하기", filled = true, enabled = false, modifier = Modifier.weight(1f)) {}
                    } else if (recruitMode && academyLessonFirst) {
                        // ★ 2026-11-26 원장 — 채팅을 바로 걸지 않는다. 방이 있으면(요청 수락·예전 대화) [채팅하기],
                        //  없으면 [레슨요청](이 강사 지정 요청 → 강사가 수락하면 채팅방이 열린다). 웹·iOS 와 같은 규칙.
                        if ((p.chatRoomId ?: 0) > 0) {
                            CtaButton("채팅하기", filled = true, modifier = Modifier.weight(1f)) { onOpenChat(p.id) }
                        } else {
                            CtaButton(
                                "레슨요청", filled = true, modifier = Modifier.weight(1f)
                                    .fadeAlpha(if (p.isDemoProfile == true) 0.45f else 1f),
                                enabled = p.isDemoProfile != true, keepFilledWhenDisabled = true,
                            ) { onRequestQuote(quoteCategoryOf(p)) }
                        }
                    } else if (recruitMode) {
                        CtaButton(
                            "채팅하기", filled = true, modifier = Modifier.weight(1f)
                                .fadeAlpha(if (p.isDemoProfile == true) 0.45f else 1f),
                            enabled = p.isDemoProfile != true, keepFilledWhenDisabled = true,
                        ) { onOpenChat(p.id) }
                    } else {
                        val roomId = p.chatRoomId ?: 0
                        if (roomId > 0) {
                            CtaButton("문의하기", filled = false, modifier = Modifier.weight(1f)) { onOpenChat(roomId) }
                        }
                        val receivedId = (p.myQuoteId ?: 0).takeIf { it > 0 && p.myQuoteHasResponse == true }
                        CtaButton(if (receivedId != null) "받은 견적 보기" else "레슨 문의", filled = true, modifier = Modifier.weight(1f)) {
                            // 이미 이 강사에게 견적요청한 상태 → 받은 견적 확인으로 분기(iOS·웹 TeacherDetail 과 동일 규칙)
                            when {
                                receivedId != null -> onOpenReceivedQuotes(receivedId)
                                else -> onRequestQuote(quoteCategoryOf(p))
                            }
                        }
                    }
                }
            }
        }

        // 뒤로 / ⋮ — 스크롤과 무관하게 화면 위에 고정(iOS overlay topLeading/topTrailing)
        if (!embedded) {
            CircleIconButton(
                Icons.AutoMirrored.Filled.ArrowBack, "뒤로",
                modifier = Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 8.dp),
                onClick = onClose,
            )
        }
        if (!preview) {
            Box(Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = 8.dp)) {
                CircleIconButton(Icons.Filled.MoreHoriz, "더보기", iconSize = 18.dp) { menuOpen = true }
                // 본인 프로필이면 관리(수정/삭제), 남의 프로필이면 신고.
                //  자기 자신을 신고하는 메뉴는 의미가 없어 서로 배타로 둔다(iOS 동일).
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (p.selfView == true) {
                        DropdownMenuItem(
                            text = { Text("수정하기", fontFamily = customFontFamily, fontSize = 14.sp) },
                            onClick = {
                                menuOpen = false
                                editLauncher.launch(ResumeActivity.editIntent(ctx, myResumeId, null))
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("삭제", fontFamily = customFontFamily, fontSize = 14.sp, color = MuyeonColors.danger) },
                            onClick = { menuOpen = false; deleteOpen = true },
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text("신고하기", fontFamily = customFontFamily, fontSize = 14.sp, color = MuyeonColors.danger) },
                            // ★ 11-17 비회원 — 사유까지 고른 뒤 '신고 접수에 실패했어요'만 떴다. 로그인으로 보내고 돌아오게.
                            onClick = {
                                menuOpen = false
                                if (com.muyeon.app.utils.TokenManager.getAccessToken(ctx).isNullOrBlank()) {
                                    com.muyeon.app.ui.auth.LoginActivity.start(ctx, "/teachers/$userId")
                                } else reportOpen = true
                            },
                        )
                    }
                }
            }
        }
    }

    // 삭제 확인 — 되돌릴 수 없어 한 번 더 묻는다. 지원 이력이 있으면 서버가 막고 사유를 돌려준다.
    if (deleteOpen) {
        QuoteDialog(
            title = "이 이력서를 삭제할까요?",
            message = "구직 목록에서 사라져요. 되돌릴 수 없어요.",
            confirmText = "삭제",
            onConfirm = {
                deleteOpen = false
                val id = myResumeId
                if (id == null) toast = "삭제할 이력서를 찾지 못했어요."
                else scope.launch {
                    api.remove(id).onSuccess { onClose() }.onFailure { toast = it.message }
                }
            },
            onDismiss = { deleteOpen = false },
        )
    }

    // ★ 2026-12-23 영상 재생 — 신고 시트·안내보다 먼저 그려야 그것들이 위에 뜬다.
    profile?.let { p ->
        val lessonCta = !hideCta && !isSelf && !recruitMode && p.isDemoProfile != true
        com.muyeon.app.ui.portfolio.ProfileVideoPlayer(
            playing, p.portfolioVideos, p.id.toLong(), p.name ?: "강사", p.image,
            listOfNotNull(p.genres?.firstOrNull(), p.activeRegion).filter { it.isNotBlank() }.joinToString(" · "), dancer = false,
            own = isSelf, covered = reportOpen || toast != null, onReport = {
                if (com.muyeon.app.utils.TokenManager.getAccessToken(ctx).isNullOrBlank()) com.muyeon.app.ui.auth.LoginActivity.start(ctx, "/teachers/$userId")
                else reportOpen = true
            },
            onLogin = { com.muyeon.app.ui.auth.LoginActivity.start(ctx, "/teachers/$userId") },
            inquiry = if (!lessonCta) null else ({
                val received = (p.myQuoteId ?: 0).takeIf { it > 0 && p.myQuoteHasResponse == true }
                if (received != null) onOpenReceivedQuotes(received) else onRequestQuote(quoteCategoryOf(p))
            }),
        )
    }

    // 신고 — 사유 4개 중 선택(iOS confirmationDialog "신고 사유를 선택해 주세요"). 본문 {targetType:TEACHER, targetId, reason}.
    if (reportOpen) {
        ReportReasonSheet(
            onPick = { reason ->
                reportOpen = false
                scope.launch {
                    api.report(userId, reason)
                        .onSuccess { toast = "신고가 접수됐어요." }
                        .onFailure { toast = it.message ?: "신고 접수에 실패했어요." }
                }
            },
            onDismiss = { reportOpen = false },
        )
    }
    toast?.let { msg ->
        QuoteDialog("알림", msg, "확인", onConfirm = { toast = null }, onDismiss = { toast = null })
    }
}

/**
 * 히어로 — 풀블리드 사진(360) + 좌하단 "{장르} 강사" 태그. 사진 없으면 회색 240 + 사람 아이콘(iOS hero).
 *  인스타 스타일 — 사진은 자르지 않고 전체(Fit), 남는 여백은 같은 사진을 흐리게 확대해 비슷한 색감으로 채운다.
 *  blur 는 API 31+ 에서만 적용, 그 이하는 어둡게만.
 */
@Composable
private fun ProfileHero(p: PublicProfile) {
    ProfileHeroImage(p.image, p.genres?.firstOrNull()?.let { "$it 강사" })
}

/** 지역·전문분야 회색 칩 + 평점(탭 → 전체 후기) — iOS chipRow. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(p: PublicProfile, onOpenReviews: () -> Unit) {
    val region = p.activeRegion?.takeIf { it.isNotEmpty() }
    val fs = (p.fields ?: p.genres)?.takeIf { it.isNotEmpty() }
    val cnt = p.ratingCount ?: 0
    if (region == null && fs == null && cnt <= 0) {
        Spacer(Modifier.height(8.dp))
        return
    }
    // ★ 2026-11-07 한 줄(Row)이라 지역이 길면 뒤 칩(전문 분야 '기초반, 취미반')이 잘려 보였다 → 넘치면 다음 줄로(FlowRow, 전문 분야 섹션과 같은 부품).
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        region?.let { GrayChip(it) }
        fs?.let { GrayChip(it.take(2).joinToString(", ") { f -> ResumeOptions.fieldLabel(f) }) }
        if (cnt > 0) {
            Row(
                Modifier.clickable(onClick = onOpenReviews),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Star, null, tint = MuyeonColors.primary, modifier = Modifier.size(12.dp))
                Text(
                    String.format(Locale.KOREA, "%.1f", p.ratingAvg ?: 0.0),
                    fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    lineHeight = 16.sp, color = MuyeonColors.textHead,
                )
                Text(
                    "(후기 $cnt)",
                    fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp,
                    lineHeight = 15.sp, color = MuyeonColors.textSub,
                )
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MuyeonColors.hint,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
    }
}

/**
 * 본문 — 레이아웃 분기(웹 TeacherDetail 4e39a91 와 같은 규칙).
 *  · 이미지형(detailType=IMAGE) + 상세컷 있음 → 상세컷 전체폭 세로 스택(★ 2026-12-21 멤버십 조건 뺌 — 서버도 늘 true)
 *  · 그 외 모든 강사 → 꾸민 레이아웃(ProfileSections — 레슨 가능 시간 점 표·영상·후기)
 *  ★ 2026-11-04 멤버십 없는 강사에게 보이던 기본 폼(라벨 + 읽기전용 박스)은 없앴다.
 */
@Composable
private fun ProfileBody(
    p: PublicProfile, reviews: ReviewList?, isSelf: Boolean, onOpenReviews: () -> Unit,
    mineActions: @Composable () -> Unit = {}, onOpenVideo: (Int) -> Unit = {},
) {
    val detailImages = p.detailImages.orEmpty().filter { it.isNotBlank() }
    if (p.detailType == "IMAGE" && detailImages.isNotEmpty()) {
        Column(Modifier.fillMaxWidth()) {
            ContactSection(p)
            com.muyeon.app.ui.portfolio.ProfilePortfolioVideos(p.portfolioVideos, onOpen = onOpenVideo)
            Column(Modifier.fillMaxWidth().padding(top = 18.dp)) {
                detailImages.forEach { url ->
                    AsyncImage(
                        QuoteUi.imageUrl(url), null, contentScale = ContentScale.FillWidth,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = com.muyeon.app.ui.components.imageLoadingPainter(),
                    )
                }
            }
            VideoSection(p)
            ProfileSnsSection(p.sns)
            ReviewsSection(reviews, onOpenReviews, mineActions)
        }
    } else {
        ProfileSections(p, reviews, isSelf, onOpenReviews, mineActions, onOpenVideo)
    }
}

/** 꾸민 레이아웃 섹션 묶음 — iOS PublicProfileView.sections(p) 와 같은 순서·스타일. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileSections(
    p: PublicProfile, reviews: ReviewList?, isSelf: Boolean, onOpenReviews: () -> Unit,
    mineActions: @Composable () -> Unit = {}, onOpenVideo: (Int) -> Unit = {},
) {
    val ctx = LocalContext.current
    val careerApi = remember { ResumeApi(com.muyeon.app.utils.TokenManager.getAccessToken(ctx)) }
    val onOpenFellow: (Int) -> Unit = { uid -> (ctx as? android.app.Activity)?.let { a -> com.muyeon.app.webview.NativeActionRouter.open(a, "openPublicProfile", org.json.JSONObject().put("userId", uid)) } }
    Column(Modifier.fillMaxWidth()) {
        com.muyeon.app.ui.portfolio.ProfilePortfolioVideos(p.portfolioVideos, onOpen = onOpenVideo)
        p.intro?.replace("\r", "")?.takeIf { it.isNotEmpty() }?.let {
            ProfileSection("소개글") {
                Text(it, fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 22.sp, color = MuyeonColors.body)
            }
        }
        // ★ 2026-11-04 기본 정보 — 웹 TeacherDetail 꾸민 레이아웃과 같은 줄·순서(빈 값 줄은 뺀다).
        //  활동 지역·연락처는 이 표로 옮겼다(예전엔 따로 섹션·맨 위 연락처).
        BasicInfoSection(p)
        (p.fields ?: p.genres)?.takeIf { it.isNotEmpty() }?.let { fs ->
            ProfileSection("전문 분야") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    fs.forEach { f ->
                        Text(
                            ResumeOptions.fieldLabel(f),
                            fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                            lineHeight = 16.sp, color = MuyeonColors.primary, maxLines = 1,
                            modifier = Modifier.clip(RoundedCornerShape(50))
                                .background(MuyeonColors.primary.copy(alpha = 0.10f))
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
        if (!p.availableDays.isNullOrEmpty() || !p.availableTimeSlots.isNullOrEmpty()) {
            ProfileSection("레슨 가능 시간") { LessonTimeGrid(p) }
        }
        p.careers?.takeIf { it.isNotEmpty() }?.let { cs ->
            ProfileSection("경력") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    verified(p, "CAREER")?.let { SectionVerifiedLine(it) }
                    CareerSummary(cs, p.career)
                }
            }
        }
        p.educations?.takeIf { it.isNotEmpty() }?.let { edus ->
            ProfileSection("학력") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    verified(p, "EDUCATION")?.let { SectionVerifiedLine(it) }
                    edus.forEach { e ->
                        val text = listOf(e.school, e.period).filter { it.isNotEmpty() }.joinToString(" (") +
                            (if (e.period.isEmpty()) "" else ")")
                        BodyText(text)
                    }
                }
            }
        }
        // 경력 · 자격 — 웹과 같이 무용단 경력·자격증 줄(확인 기관 자격 로고는 맨 위).
        val certLogos = verified(p, "CERT")
        if (!p.companyCareer.isNullOrBlank() || !p.certificates.isNullOrBlank() || certLogos != null) {
            ProfileSection("경력 · 자격") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    certLogos?.let { SectionVerifiedLine(it) }
                    InfoRows(listOf("무용단 경력" to p.companyCareer, "자격증" to p.certificates))
                }
            }
        }
        p.performances?.takeIf { it.isNotEmpty() }?.let { perfs ->
            // ★ 2026-12-19 그 자리에서 펼쳐지는 줄 + 형광펜 + 정보 수정 요청(본인: 사진 올리기 · 작품 연결).
            ProfileSection("공연 이력") {
                CareerPerfSection(perfs, p.id, p.name, isOwner = isSelf, api = careerApi, onOpenProfile = onOpenFellow)
            }
        }
        p.awards?.takeIf { it.isNotEmpty() }?.let { ProfileSection("수상 이력") { LineList(it) } }
        ProfileSnsSection(p.sns)
        p.images?.takeIf { it.isNotEmpty() }?.let { imgs ->
            ProfileSection("포트폴리오") { PortfolioGrid(imgs, allowSave = isSelf) }
        }
        VideoSection(p)
        ReviewsSection(reviews, onOpenReviews, mineActions)
    }
}

/** 기본 정보 — 활동 지역 · 희망 근무 지역 · 경력(구간 · 연차) · 희망 급여 · 연락처(공개일 때, 누르면 전화) · 지도 가능 분야. */
@Composable
private fun BasicInfoSection(p: PublicProfile) {
    val ctx = LocalContext.current
    val phone = p.contactPhone?.trim()?.takeIf { p.contactVisible == true && it.isNotEmpty() }
    val rows = listOf(
        "활동 지역" to p.activeRegion,
        "희망 근무 지역" to p.desiredRegion,
        "경력" to listOf(ResumeOptions.careerLabel(p.career).takeIf { !p.career.isNullOrBlank() }, p.careerYears)
            .filter { !it.isNullOrBlank() }.joinToString(" · "),
        "희망 급여" to p.desiredSalary?.let { ResumeOptions.salaryLabel(it) },
    )
    val fields = p.fields.orEmpty().joinToString(", ") { ResumeOptions.fieldLabel(it) }
    if (rows.all { it.second.isNullOrBlank() } && phone == null && fields.isBlank()) return
    ProfileSection("기본 정보") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            InfoRows(rows)
            phone?.let { ph ->
                InfoRow("연락처") {
                    Text(
                        "$ph · 전화하기 ›",
                        fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp,
                        color = MuyeonColors.primary,
                        modifier = Modifier.clickable {
                            val digits = ph.filter { it.isDigit() }
                            if (digits.isNotEmpty()) runCatching { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits"))) }
                        },
                    )
                }
            }
            InfoRows(listOf("지도 가능 분야" to fields))
        }
    }
}

/** 강사 대표 장르 → 견적 종류 id(ballet·korean …). 모르는 장르면 null(종류 고르기 화면). */
private fun quoteCategoryOf(p: PublicProfile): String? = com.muyeon.app.ui.quote.LessonInquiry.categoryOf(p.genres)

/** 경력 — 전부 + "경력 X"(iOS careerSummary). ★ 2026-11-25 2건 + "외 N건"으로 접던 것을 전부 보이게(운영 요청). */
@Composable
private fun CareerSummary(cs: List<CareerItem>, bucket: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        cs.forEach { c ->
            val head = listOf(c.academy, c.position).filter { it.isNotEmpty() }.joinToString(" ")
            val line = listOf(head, if (c.period.isEmpty()) "" else "(${c.period})").filter { it.isNotEmpty() }.joinToString(" ")
            BodyText(line)
        }
        bucket?.takeIf { it.isNotEmpty() }?.let { SubText("경력 ${ResumeOptions.careerLabel(it)}") }
    }
}

@Composable
private fun SubText(text: String) {
    Text(text, fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 16.sp, color = MuyeonColors.textSub)
}

/** 연락처 — 서버가 열람 권한을 판단해 내려준 경우만(꾸민·이미지 레이아웃 공통). */
@Composable
private fun ContactSection(p: PublicProfile) {
    val ctx = LocalContext.current
    // 연락처 — 서버가 열람 권한을 판단해 contactVisible/contactPhone 을 내려준 경우만.
    //  ★ 화면에서 권한을 판정하지 않는다. 번호가 없으면 서버가 허용하지 않은 것이다.
    //  iOS PublicProfileView.contactSection 과 같은 조건/같은 위치(최상단).
    val contactPhone = p.contactPhone?.trim()
    if (p.contactVisible == true && !contactPhone.isNullOrEmpty()) {
        ProfileSection("연락처") {
            Row(
                Modifier.fillMaxWidth().clickable {
                    val digits = contactPhone.filter { it.isDigit() }
                    if (digits.isNotEmpty()) {
                        runCatching {
                            ctx.startActivity(
                                Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits")),
                            )
                        }
                    }
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    contactPhone,
                    fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                    lineHeight = 18.sp, color = MuyeonColors.textHead, modifier = Modifier.weight(1f),
                )
                Icon(
                    Icons.Filled.Phone, contentDescription = null,
                    tint = MuyeonColors.primary, modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    "전화하기",
                    fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                    lineHeight = 16.sp, color = MuyeonColors.primary,
                )
            }
        }
    }
}

/**
 * ★ 2026-10-31 영상 포트폴리오 — 카드의 '영상 보유'를 보고 들어와도 상세에 영상이 없었다(웹·iOS 와 같은 자리).
 *  http(s) 링크만 연다(유튜브 앱·브라우저).
 */
@Composable
private fun VideoSection(p: PublicProfile) {
    ProfileVideoSection(p.videoUrl)
}

/** 레슨 후기 요약 — 태그 배지(상위 4) + 최근 3개(별 5개·작성자·내용) + 전체보기. iOS reviewsSection.
 *  ★ 2026-11-16 무용수 상세도 같은 칸을 쓴다(후기 없으면 칸 자체를 안 그림). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReviewsSection(reviews: ReviewList?, onOpenReviews: () -> Unit, mineActions: @Composable () -> Unit = {}) {
    reviews?.items?.takeIf { it.isNotEmpty() }?.let { items ->
        ProfileSection("레슨 후기 ${reviews.count ?: items.size}개") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val top = reviews.tagCounts.entries.sortedByDescending { it.value }.take(4)
                if (top.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        top.forEach { (tag, n) ->
                            Text(
                                "${ReviewOptions.tagLabel(tag)} $n",
                                fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp,
                                lineHeight = 14.sp, color = MuyeonColors.primary, maxLines = 1,
                                modifier = Modifier.clip(RoundedCornerShape(50))
                                    .background(MuyeonColors.primary.copy(alpha = 0.08f))
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items.take(3).forEach { r ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                                repeat(5) { i ->
                                    Icon(
                                        if (i < (r.rating ?: 0)) Icons.Filled.Star else Icons.Outlined.StarBorder, null,
                                        tint = MuyeonColors.primary, modifier = Modifier.size(12.dp),
                                    )
                                }
                                Text(
                                    r.reviewerName ?: "회원",
                                    fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp,
                                    lineHeight = 14.sp, color = MuyeonColors.hint,
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                                if (r.mine == true) {
                                    Spacer(Modifier.weight(1f))
                                    mineActions()
                                }
                            }
                            r.content?.takeIf { it.isNotEmpty() }?.let {
                                Text(
                                    it, fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp,
                                    lineHeight = 20.sp, color = MuyeonColors.body, maxLines = 3,
                                )
                            }
                        }
                    }
                }
                if (items.size > 3) {
                    Text(
                        "후기 전체 보기",
                        fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                        lineHeight = 16.sp, color = MuyeonColors.primary,
                        modifier = Modifier.clickable(onClick = onOpenReviews),
                    )
                }
            }
        }
    }
}

/**
 * 레슨 가능 시간 — 월~일 × 오전/오후/저녁 도트 그리드(iOS lessonTimeGrid 와 같은 규칙).
 *  행(시간대) 켜짐 = 그 행 버킷 중 하나라도 선택 || 시간대 미선택,
 *  점 켜짐 = 행 켜짐 && (요일 미선택 || 그 요일 선택), 둘 다 비어 있으면 전부 회색.
 *  켜짐 = 주황(primary), 꺼짐 = 회색(border EAEAEA), 8dp 원.
 */
@Composable
private fun LessonTimeGrid(p: PublicProfile) {
    ProfileLessonTimeGrid(p.availableDays.orEmpty(), p.availableTimeSlots.orEmpty())
}

@Composable
private fun BodySection(title: String, text: String) {
    ProfileSection(title) { BodyText(text) }
}

/** 신고 사유 선택 시트 — iOS 와 같은 사유·순서·서버 코드. */
private val REPORT_REASONS = listOf(
    "FAKE_RESUME" to "허위 이력서/프로필",
    "INAPPROPRIATE" to "부적절한 내용",
    "SPAM" to "스팸/광고",
    "ETC" to "기타",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportReasonSheet(onPick: (String) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                "신고 사유를 선택해 주세요",
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                lineHeight = 19.sp, color = MuyeonColors.textHead,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            )
            HorizontalDivider(color = MuyeonColors.border)
            REPORT_REASONS.forEach { (code, label) ->
                Text(
                    label,
                    fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 15.sp,
                    lineHeight = 18.sp, color = MuyeonColors.textHead,
                    modifier = Modifier.fillMaxWidth().clickable { onPick(code) }
                        .padding(horizontal = 20.dp, vertical = 13.dp),
                )
            }
            Text(
                "취소",
                fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                lineHeight = 18.sp, color = MuyeonColors.textSub,
                modifier = Modifier.fillMaxWidth().clickable(onClick = onDismiss)
                    .padding(horizontal = 20.dp, vertical = 13.dp),
            )
        }
    }
}

/** 섹션의 확인 기관 항목(없으면 null — 섹션은 지금과 같다). */
private fun verified(p: PublicProfile, section: String): List<VerifiedLogo>? = p.badges?.logos.orEmpty().forSection(section)
