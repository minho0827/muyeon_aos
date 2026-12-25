package com.muyeon.app.di

import android.content.Context
import com.muyeon.app.chat.socket.ForceLogout
import com.muyeon.app.utils.TokenManager
import com.muyeon.app.webview.ActiveRole
import com.muyeon.domain.common.ActiveTypeStore
import com.muyeon.domain.common.ForceLogoutTrigger
import com.muyeon.domain.common.TokenStore
import com.muyeon.app.ui.main.MainViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/**
 * :app 이 하위 모듈에 넘겨 주는 구현 — 기존 저장소(TokenManager·ActiveRole·ForceLogout)를 그대로 쓴다.
 *   기존 웹뷰·네이티브 화면과 **같은 토큰·같은 활성유형**을 보게 하려는 것(따로 저장하면 어긋난다).
 *   ViewModel 등록은 기능별 모듈(ui/<feature>/di)이 아니라 여기 [viewModelModule] 한 곳에 모은다.
 */
val appModule = module {
    single<TokenStore> {
        val ctx: Context = androidContext()
        object : TokenStore {
            override fun accessToken(): String? = TokenManager.getAccessToken(ctx)?.takeIf { it.isNotBlank() }
            override fun myUserId(): Long? = com.muyeon.app.ui.common.NativeHttp(ctx).myUserId()?.toLong()
        }
    }
    single<ActiveTypeStore> {
        val ctx: Context = androidContext()
        object : ActiveTypeStore {
            override fun current(): String? = runCatching { ActiveRole.current(ctx) }.getOrNull()
            override fun save(type: String) = ActiveRole.store(ctx, type)
        }
    }
    single<com.muyeon.domain.repository.SessionController> {
        val ctx: Context = androidContext()
        object : com.muyeon.domain.repository.SessionController {
            override fun logout() {
                TokenManager.clearTokens(ctx)
                ActiveRole.clear(ctx)
                com.muyeon.app.chat.socket.ChatSocketManager.disconnect()
                com.muyeon.app.webview.WebLogout.mark(ctx)
                com.muyeon.app.webview.WebLogin.clear(ctx)
                com.muyeon.app.ui.floating.FloatingState.requestRefresh()
            }
        }
    }
    single { com.muyeon.app.auth.LoginRememberStore(androidContext()) }
    // ★ 2026-11-27 기기·푸시 상태 서버 동기화(로그인·앞으로 나옴·알림 허용 결과·새 토큰).
    single<com.muyeon.app.auth.DeviceSyncStore> { com.muyeon.app.auth.PrefsDeviceSyncStore(androidContext()) }
    single { com.muyeon.app.auth.DeviceSync(androidContext(), get()) }
    // ★ 2026-12-04 무용 커뮤니티 오픈채팅 — REST(토큰은 요청마다 TokenStore 에서) · 방 만들기 임시 저장(SharedPreferences).
    single { com.muyeon.app.ui.chat.community.CommunityChatApi { get<TokenStore>().accessToken() } }
    single { com.muyeon.app.ui.chat.community.CommunityDraftRepo(com.muyeon.app.ui.chat.community.PrefsCommunityDraftStore(androidContext())) }
    // ★ 2026-12-09 견적 금액 안내(같은 장르 회당 금액 범위) — 보내기·고치기 시트가 koinInject 로 받는다.
    single { com.muyeon.app.ui.quote.price.QuotePriceHintApi(com.muyeon.app.ui.common.NativeHttp(androidContext())) }
    // ★ 2026-12-10 견적 보내기 전 프로필 확인.
    single<com.muyeon.app.ui.quote.gate.QuoteProfileGateRepository> { com.muyeon.app.ui.quote.gate.QuoteProfileGateApi(androidContext()) }
    // ★ 2026-12-15 비트 — 추가 작성 칸 힌트 칩·다듬기(dance-consult hints·home·refine).
    single<com.muyeon.app.ui.bit.BitRefineRepository> { com.muyeon.app.ui.bit.BitRefineApi(com.muyeon.app.ui.common.NativeHttp(androidContext())) }
    // ★ 2026-12-16 AI 레슨 만들기 — 서버(템플릿·내 정보·초안·등록) · 새 레슨 임시 저장.
    single<com.muyeon.app.ui.ailesson.AiLessonRepository> { com.muyeon.app.ui.ailesson.AiLessonApi(com.muyeon.app.ui.common.NativeHttp(androidContext())) }
    single<com.muyeon.app.ui.ailesson.AiLessonDraftStore> { com.muyeon.app.ui.ailesson.PrefsAiLessonDraftStore(androidContext()) }
    single<com.muyeon.domain.common.NetworkRetryPrompt> { com.muyeon.app.ui.main.NetworkRetryHost }
    single<ForceLogoutTrigger> {
        val ctx: Context = androidContext()
        object : ForceLogoutTrigger {
            override fun check(httpCode: Int, body: String?): Boolean = ForceLogout.checkResponse(ctx, httpCode, body)
        }
    }
}

/** 화면 ViewModel — 새 화면은 여기 한 줄(docs/ARCHITECTURE.md 9단계 체크리스트 7번). */
val viewModelModule = module {
    // ★ 2026-11-09 공연 검색 도메인(검색 화면이 koinInject 로 받는다).
    factory { com.muyeon.app.ui.search.PerformanceSearchDomain(get(), get()) }
    viewModel { MainViewModel(get(), get(), get(), get(), get(), get(), get()) }
    // 공연
    viewModel { com.muyeon.app.ui.performance.PerformanceListViewModel(get(), get(), get(), get(), get(), get()) }
    viewModel { com.muyeon.app.ui.performance.PerformanceDetailViewModel(get(), get(), get(), get()) }
    // 홈
    // 채용 탭
    single { com.muyeon.app.ui.postingdetail.PostingDetailApi(com.muyeon.app.ui.common.NativeHttp(androidContext())) }
    viewModel { p -> com.muyeon.app.ui.postingdetail.PostingDetailViewModel(p.get(), p.get(), get(), get(), get(), get(), get(), get()) }
    viewModel { com.muyeon.app.ui.recruit.HireViewModel(get(), get(), get(), get(), get(), get()) }
    viewModel { com.muyeon.app.ui.recruit.SubsViewModel(get(), get()) }
    viewModel { p -> com.muyeon.app.ui.subwizard.SubWizardViewModel(get(), get(), get(), p.getOrNull(), drafts = get(), draftTitle = androidContext().getString(com.muyeon.app.R.string.posting_draft_title)) }
    viewModel { com.muyeon.app.ui.home.HomeViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    // ★ 2026-11-08 고객센터(공지·FAQ)
    viewModel { com.muyeon.app.ui.support.NoticeListViewModel(get()) }
    viewModel { p -> com.muyeon.app.ui.support.NoticeDetailViewModel(p.get(), get()) }
    viewModel { com.muyeon.app.ui.support.FaqViewModel(get(), get()) }
    viewModel { com.muyeon.app.ui.support.InquiryListViewModel(get()) }
    viewModel { p -> com.muyeon.app.ui.support.InquiryDetailViewModel(p.get(), get()) }
    viewModel { p -> com.muyeon.app.ui.support.SupportComposeViewModel(p.get(), get()) }
    // ★ 2026-11-08 찜/관심
    viewModel { com.muyeon.app.ui.likes.LikesViewModel(get(), get(), get(), com.muyeon.app.ui.portfolio.PortfolioVideoApi(get<android.content.Context>())) }
    // ★ 2026-11-08 내가 예약한 내역
    viewModel { com.muyeon.app.ui.reservation.MyReservationsViewModel(get()) }
    // ★ 2026-11-08 지원 내역 — 받은 지원 인자: kind, postingId(둘 다 선택)
    viewModel { com.muyeon.app.ui.application.MyApplicationsViewModel(get()) }
    viewModel { p -> com.muyeon.app.ui.application.ReceivedApplicationsViewModel(p.getOrNull(), p.getOrNull(), get()) }
    // ★ 2026-11-08 설정 · 차단한 사용자
    viewModel { com.muyeon.app.ui.settings.SettingsViewModel(get(), get()) }
    viewModel { com.muyeon.app.ui.settings.BlockedUsersViewModel(get()) }
    // ★ 2026-11-08 무용수 프로필 열람 — 상세 인자: id
    viewModel { com.muyeon.app.ui.dancer.DancerListViewModel(get(), get(), get(), get(), get(), get(), get()) }
    viewModel { p -> com.muyeon.app.ui.dancer.DancerDetailViewModel(p.get(), get(), get(), get(), get(), get(), get(), get()) }
    // ★ 2026-11-08 개인정보 수정
    viewModel { com.muyeon.app.ui.account.ProfileEditViewModel(get(), get()) }
    // ★ 2026-12-08 포인트 화면(고른 탭·칩은 SavedStateHandle)
    viewModel { com.muyeon.app.ui.points.PointsViewModel(get(), get()) }
    // ★ 2026-12-14 채팅 예약금 — 방마다 하나(koinViewModel(key = "deposit-$roomId") { parametersOf(roomId) }) · 강사 MY 정산 · 정산 계좌.
    viewModel { p -> com.muyeon.app.ui.chat.deposit.ChatDepositViewModel(p.get(), get(), get()) }
    viewModel { com.muyeon.app.ui.deposit.settlement.DepositSettlementsViewModel(get()) }
    single<com.muyeon.app.ui.deposit.payout.PayoutDraftStore> { com.muyeon.app.ui.deposit.payout.PrefsPayoutDraftStore(androidContext()) }
    viewModel { com.muyeon.app.ui.deposit.payout.PayoutAccountViewModel(get(), get(), get(), get()) }
    // ★ 2026-12-15 비트 다듬기 화면(SavedStateHandle = Activity extra + 복원 값).
    viewModel { com.muyeon.app.ui.bit.BitRefineViewModel(get(), get()) }
    // ★ 2026-12-16 AI 레슨 만들기 흐름 하나(SavedStateHandle + 임시 저장).
    viewModel { com.muyeon.app.ui.ailesson.AiLessonViewModel(get(), get(), get(), covers = get()) }
    // ★ 2026-12-08 포인트 2단계 혜택 — 진입점(MY·스타일 탭·스타일 상세)이 함께 보는 값은 앱에 하나.
    // ★★ 2026-12-19 포인트 잔액은 앱 한 벌(PointBalanceStore) — PointsRepository 를 받는 모든 곳이 같은 객체를 본다.
    single { com.muyeon.app.ui.points.PointBalanceStore(get<com.muyeon.data.repository.PointsRepositoryImpl>(), get()) }
    single<com.muyeon.domain.repository.PointsRepository> { get<com.muyeon.app.ui.points.PointBalanceStore>() }
    single<com.muyeon.domain.common.PointsChangeSink> { get<com.muyeon.app.ui.points.PointBalanceStore>() }
    single { com.muyeon.app.ui.benefits.BenefitsAccess(get(), get(), get()) }
    // ★ 2026-12-08 MY '친구 초대' 줄 — 이벤트 켜짐(open)일 때만.
    single { com.muyeon.app.ui.invite.FriendInviteAccess(get()) }
    // ★ 2026-12-16 2차 — SavedStateHandle(모으기 목표 인자) + SNS 인증 사진 올리기.
    single<com.muyeon.app.ui.benefits.ProofImageUploader> { com.muyeon.app.ui.benefits.ProofImageUploaderImpl(androidContext()) }
    single<com.muyeon.app.ui.earnloop.beet.grow.BeetMemory> { com.muyeon.app.ui.earnloop.beet.grow.BeetMemoryPrefs(androidContext()) }
    viewModel { com.muyeon.app.ui.benefits.BenefitsViewModel(get(), get(), get(), get(), get(), memory = get()) }
    // ★ 2026-12-25 비트 스토어.
    viewModel { com.muyeon.app.ui.earnloop.beet.grow.store.BeetStoreViewModel(get(), get(), get()) }
    viewModel { com.muyeon.app.ui.earnloop.beet.invite.SnackInviteViewModel(get()) }
    // ★ 2026-12-17 포인트 3차 — 공고 끌어올리기 · 구인 알림 다시 보내기(요청마다 하나: parametersOf(quoteId)).
    single<com.muyeon.app.ui.jobposting.bump.PostingBumpRepository> { com.muyeon.app.ui.jobposting.bump.PostingBumpApi(com.muyeon.app.ui.common.NativeHttp(androidContext())) }
    viewModel { com.muyeon.app.ui.jobposting.bump.PostingBumpViewModel(get(), get(), get()) }
    // ★ 2026-12-18 파워 공고 — 공고 쓰기 칸 · 내 공고 스타일 바꾸기 · 다시 올리기.
    single<com.muyeon.app.ui.jobposting.power.PowerRepository> { com.muyeon.app.ui.jobposting.power.PowerApi(com.muyeon.app.ui.common.NativeHttp(androidContext())) }
    viewModel { com.muyeon.app.ui.jobposting.power.PowerWriteViewModel(get(), get(), get()) }
    // ★ 2026-12-24 레슨 스타일 목록(서버 200개) — 이력서 고르기 · 공개 프로필 · 받은 견적이 같이 쓴다.
    single<com.muyeon.app.ui.lessonstyle.LessonStyleSource> { com.muyeon.app.ui.lessonstyle.LessonStyleApi(androidContext()) }
    single { com.muyeon.app.ui.lessonstyle.LessonStyleStore(get()) }
    // ★ 2026-12-24 채용공고 한 페이지(인자: api, 공고 번호(0 = 새 공고), 미리 채움 번호) · 공고 AI 쓰기(종류별) · 쓰던 새 공고 보관.
    single<com.muyeon.app.ui.jobposting.form.PostingDraftStore> { com.muyeon.app.ui.jobposting.form.PrefsPostingDraftStore(androidContext()) }
    viewModel { p -> com.muyeon.app.ui.jobposting.form.JobFormViewModel(androidContext(), p[0], p.get<Int>(1).takeIf { it > 0 }, p.get<String>(2).ifBlank { null }, get(), get()) }
    single<com.muyeon.app.ui.postingai.PostingAiSource> { com.muyeon.app.ui.postingai.PostingAiApi(androidContext()) }
    com.muyeon.app.ui.postingai.PostingAiKind.entries.forEach { k ->
        viewModel(org.koin.core.qualifier.named(k)) { com.muyeon.app.ui.postingai.PostingAiViewModel(k, get(), get(), get()) }
    }
    viewModel { com.muyeon.app.ui.jobposting.power.PostingPowerViewModel(get(), get(), get()) }
    single<com.muyeon.app.ui.quote.boost.QuoteBoostRepository> { com.muyeon.app.ui.quote.boost.QuoteBoostApi(com.muyeon.app.ui.common.NativeHttp(androidContext())) }
    viewModel { p -> com.muyeon.app.ui.quote.boost.QuoteBoostViewModel(p.get(), get(), get()) }
    // ★ 2026-12-20 회원이 받은 견적을 연 기록.
    single<com.muyeon.app.ui.quote.confirm.QuoteOpenRepository> { com.muyeon.app.ui.quote.confirm.QuoteOpenApi(com.muyeon.app.ui.common.NativeHttp(androidContext())) }
    // ★ 2026-12-25 요청 상세 시트의 비트 상담 정리(인자: 요청 번호).
    viewModel { p -> com.muyeon.app.ui.reqlist.components.ReqConsultNoteViewModel(p.get(), com.muyeon.app.ui.common.NativeHttp(androidContext())) }
    // ★ 2026-12-17 대표 사진 기본 이미지(비트) — 쓰기 화면마다 koinViewModel(key = "cover.<화면>").
    single<com.muyeon.app.ui.cover.DefaultCoverRepository> { com.muyeon.app.ui.cover.DefaultCoverApi(com.muyeon.app.ui.common.NativeHttp(androidContext())) }
    // ★ 2026-12-17 포인트 구매(인앱 결제) — 서버 · 스토어 창구 · 미완료 마무리.
    single<com.muyeon.app.ui.points.purchase.PointPurchaseRepository> { com.muyeon.app.ui.points.purchase.PointPurchaseApi(com.muyeon.app.ui.common.NativeHttp(androidContext()), get()) }
    single<com.muyeon.app.ui.points.purchase.PointBilling> { com.muyeon.app.ui.points.purchase.GooglePointBilling(androidContext() as android.app.Application) }
    single { com.muyeon.app.ui.points.purchase.PointPurchaseSync(get(), get()) }
    viewModel { com.muyeon.app.ui.cover.DefaultCoverViewModel(get(), get()) }
    viewModel { com.muyeon.app.ui.points.purchase.PointPurchaseViewModel(get(), get(), get(), get()) }
    // ★ 2026-12-09 친구 초대 이벤트 팝업(메인 화면이 앞으로 올 때 확인)
    single { com.muyeon.app.ui.invite.InvitePopupObserver(get(), get(), get(), get()) }
    // ★ 2026-12-20 가입 축하 시트(B안 · 메인 화면이 앞으로 올 때 확인)
    single<com.muyeon.app.ui.points.welcome.SignupWelcomeRepository> { com.muyeon.app.ui.points.welcome.SignupWelcomeApi(androidContext()) }
    single { com.muyeon.app.ui.points.welcome.SignupWelcomeObserver(get(), get()) }
    // ★ 2026-11-08 경력·자격 확인
    viewModel { com.muyeon.app.ui.credential.CredentialsViewModel(get()) }
    // ★ 2026-11-08 비밀번호 변경 · 대타 신뢰도
    viewModel { com.muyeon.app.ui.account.ChangePasswordViewModel(get()) }
    viewModel { com.muyeon.app.ui.settings.SubTrustViewModel(get()) }
    // ★ 2026-12-21 대타 매너 온도 · 대타 평가(지원 번호는 내비 인자 → SavedStateHandle)
    viewModel { com.muyeon.app.ui.submanner.SubMannerViewModel(get()) }
    viewModel { com.muyeon.app.ui.submanner.SubRatingViewModel(get(), get()) }
    viewModel { com.muyeon.app.ui.account.WithdrawViewModel(get(), get()) }
    viewModel { com.muyeon.app.ui.account.LessonGenresViewModel(get()) }
    // ★ 2026-11-08 상담 채팅 — 방 인자: roomId
    viewModel { com.muyeon.app.ui.support.SupportChatListViewModel(get()) }
    viewModel { p -> com.muyeon.app.ui.support.SupportChatRoomViewModel(p.get(), get()) }
    // ★ 2026-11-08 홈 '전체보기' 레슨 목록 — 인자: type(popular·experience·oneday)
    // 인자: type, genre(둘 다 선택 — 같은 String 이라 자리로 읽는다)
    viewModel { p -> com.muyeon.app.ui.lessonlist.LessonListViewModel(p.values.getOrNull(0) as String?, p.values.getOrNull(1) as String?, get(), get(), get(), get(), get(), get(), get()) }
    // ★ 2026-11-08 홈 [레슨] 레슨을 찾는 회원들 전체보기
    viewModel { p -> com.muyeon.app.ui.quotefeed.QuoteFeedViewModel(p.values.getOrNull(0) as String?, get(), get()) }
    viewModel { com.muyeon.app.ui.reqlist.ReqListViewModel(get(), get(), get(), get()) } // ★ 12-18 레슨을 찾는 회원 새 목록
    // ★ 2026-11-08 로그인 · 아이디 찾기/비밀번호 재설정 — 인자: type(id·pw)
    viewModel { com.muyeon.app.ui.auth.LoginViewModel(get(), get()) }
    viewModel { p -> com.muyeon.app.ui.auth.AccountRecoveryViewModel(p.get(), get(), get()) }
    // ★ [b1] 이메일 가입(인자: 약관 동의 체크 상태) · 소셜 추가정보(인자: 로그인 응답 이름)
    viewModel { p -> com.muyeon.app.ui.auth.signup.RegisterViewModel(p.get(), get(), get()) }
    viewModel { p -> com.muyeon.app.ui.auth.signup.SocialSignupViewModel(p.getOrNull(), get(), get()) }
    // MY
    viewModel { com.muyeon.app.ui.my.MyViewModel(get(), get(), get(), get(), get(), get(), get()) }
    // 강사
    viewModel { com.muyeon.app.ui.lessons.LessonTabViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    // 커뮤니티
    viewModel { com.muyeon.app.ui.community.CommunityListViewModel(get(), get(), get()) }
    viewModel { com.muyeon.app.ui.community.CommunityPostViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    // ★ 2026-11-08 (b4) 약관(인자: doc, version) · 관심 지역 · 지역 추가 · 관심 조건 알림
    viewModel { p -> com.muyeon.app.ui.policy.PolicyViewModel(p.get(), p.getOrNull(), get()) }
    viewModel { com.muyeon.app.ui.region.MyRegionsViewModel(get()) }
    viewModel { com.muyeon.app.ui.region.AddRegionViewModel(get(), get()) }
    viewModel { com.muyeon.app.ui.alerts.AlertSettingsViewModel(get()) }
    // ★ 2026-11-08 묶음 2 — 학원 정보 관리 · 캐스팅·공연 자료 업로드(인자: kind)
    viewModel { com.muyeon.app.ui.academyedit.AcademyEditViewModel(get()) }
    viewModel { p -> com.muyeon.app.ui.castingmaterial.CastingMaterialsViewModel(p.get(), get()) }
    // ★ 2026-11-08 묶음 3 — 대타공고 수정(같은 대타 입력 폼 · 인자: 공고 id) · 커뮤니티 글쓰기/수정(인자: 고칠 글 id 또는 null)
    viewModel(org.koin.core.qualifier.named(com.muyeon.app.ui.subwizard.SubWizardViewModel.EDIT)) { p ->
        com.muyeon.app.ui.subwizard.SubWizardViewModel(
            get(), get(), get(), null, get(), p.get<Long>(), draftTitle = androidContext().getString(com.muyeon.app.R.string.posting_draft_title),
            removeSub = { id -> com.muyeon.app.ui.jobposting.JobPostingApi(com.muyeon.app.utils.TokenManager.getAccessToken(androidContext())).remove("SUB", id.toInt()) },
        )
    }
    viewModel { p -> com.muyeon.app.ui.communitywrite.CommunityWriteViewModel(p.getOrNull(), get(), get()) }
    // ★ 2026-12-05 스타일 탭
    // ★ 12-05 3차 스타일 탭 — 실시간 소켓(/style)·검색 기록(기기 저장)은 앱에 하나.
    single<com.muyeon.app.ui.style.realtime.StyleRealtimeSource> { com.muyeon.app.ui.style.realtime.StyleSocket(get()) }
    // ★ 12-06 하단 [스타일] 칸 새 글 점 — 앱이 앞에 있는 동안 같은 소켓을 따로 잡아 듣는다.
    single { com.muyeon.app.ui.style.realtime.StyleNewDot(get(), get(), get()) }
    // ★ 2026-12-08 스타일탭 오픈 이벤트(좋아요 10개 → 기프티콘) — 상태·실시간·팝업 값은 앱에 하나.
    single { com.muyeon.app.ui.gift.GiftGoalObserver(get(), get(), get()) }
    single<com.muyeon.app.ui.style.search.StyleSearchHistory> { com.muyeon.app.ui.style.search.StyleSearchStore(androidContext()) }
    single<com.muyeon.app.ui.style.feed.StyleSortStore> { com.muyeon.app.ui.style.feed.StyleSortPrefs(androidContext()) }
    single<com.muyeon.app.ui.style.feed.StyleChipSeenStore> { com.muyeon.app.ui.style.feed.StyleChipSeenPrefs(androidContext()) }
    viewModel { com.muyeon.app.ui.style.StyleFeedViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    viewModel { com.muyeon.app.ui.style.search.StyleSearchViewModel(get(), get(), get()) }
    // ★ 2026-12-09 스타일 탭 '이벤트' 칩 카드 목록
    viewModel { com.muyeon.app.ui.style.feed.StyleEventsViewModel(get()) }
    viewModel { com.muyeon.app.ui.style.StylePostViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    // ★ 12-06 올리기 흐름 — 쓰던 글 파일 · [등록] 뒤 올리기(앱 전체에 하나, 자기 CoroutineScope).
    single { com.muyeon.app.ui.style.write.StyleWriteFiles(androidContext()) }
    single { com.muyeon.app.ui.style.write.StyleUploader(get(), get(), get()) }
    viewModel { com.muyeon.app.ui.style.StylePreviewViewModel(get(), get()) } // ★ 12-06 글쓰기 미리보기의 나
    viewModel { p ->
        com.muyeon.app.ui.style.StyleWriteViewModel(
            p.getOrNull<Long>(), p.getOrNull<Boolean>() == true, get(), get(), get(), get(), get(), get(), get(),
            wantedSection = p.getOrNull<String>(),
        )
    }
    viewModel { p -> com.muyeon.app.ui.style.StyleInsightsViewModel(p.getOrNull(), get()) }
    viewModel { com.muyeon.app.ui.style.MyStyleViewModel(get(), get(), get()) }
    viewModel { com.muyeon.app.ui.style.StyleUserViewModel(get(), get(), get(), get(), get(), get()) } // ★ 12-05 상대 스타일 페이지
    // ★ 2026-12-06 쇼핑 카테고리 · 브랜드 — 저장소(디버그에서만 가짜 데이터로 바꿀 수 있다: ShopDataSwitch) · 화면 ViewModel 4개.
    single<com.muyeon.domain.repository.ShopRepository> {
        com.muyeon.app.ui.shop.ShopDataSwitch.Switching(com.muyeon.data.repository.ShopRepositoryImpl(get(), get()))
    }
    viewModel { com.muyeon.app.ui.shop.ShopBrowseViewModel(get(), get(), get()) }
    viewModel { com.muyeon.app.ui.shop.ShopBrandTabViewModel(get(), get(), get()) }
    viewModel { com.muyeon.app.ui.shop.ShopProductListViewModel(get(), get(), get()) }
    viewModel { com.muyeon.app.ui.shop.ShopBrandDetailViewModel(get(), get(), get(), get()) }
    viewModel { com.muyeon.app.ui.shop.ShopProductDetailViewModel(get(), get(), get(), get()) }
    // ★ 2026-12-22 브랜드 혜택(할인 코드) — 저장소 · 앱 안 브라우저 떠 있는 복사 버튼.
    single<com.muyeon.domain.repository.ShopBenefitRepository> { com.muyeon.data.repository.ShopBenefitRepositoryImpl(get(), get()) }
    viewModel { com.muyeon.app.ui.browser.benefit.BrowserBenefitViewModel(get()) }
    // ★ 12-06 내 브랜드 상품 관리 — 디버그 가짜 스위치(ShopDataSwitch)를 함께 탄다.
    single<com.muyeon.domain.repository.ShopManageRepository> {
        com.muyeon.app.ui.shop.ShopDataSwitch.SwitchingManage(com.muyeon.data.repository.ShopManageRepositoryImpl(get(), get()))
    }
    single { com.muyeon.app.ui.shop.manage.ShopManageAccess(get(), get()) }
    single<com.muyeon.app.ui.shop.manage.ShopManageDraftStore> { com.muyeon.app.ui.shop.manage.PrefsShopManageDraftStore(androidContext()) }
    single<com.muyeon.app.ui.shop.manage.ShopImageUploader> {
        com.muyeon.app.ui.shop.ShopDataSwitch.SwitchingUploader(com.muyeon.app.ui.shop.manage.AppShopImageUploader(androidContext()))
    }
    viewModel { com.muyeon.app.ui.shop.manage.ShopManageListViewModel(get(), get(), get()) }
    viewModel { com.muyeon.app.ui.shop.manage.ShopManageEditViewModel(get(), get(), get(), get(), get(), get()) }
    // ★ 12-07 내 브랜드 정보 — 임시 저장 · 사진 업로더는 상품 관리와 같은 것을 쓴다.
    single<com.muyeon.domain.repository.ShopBrandProfileRepository> {
        com.muyeon.app.ui.shop.ShopDataSwitch.SwitchingBrandProfile(com.muyeon.data.repository.ShopBrandProfileRepositoryImpl(get(), get()))
    }
    viewModel { com.muyeon.app.ui.shop.manage.ShopBrandProfileViewModel(get(), get(), get(), get(), get()) }
    // ★ 2026-12-04 무용 커뮤니티 오픈채팅(채팅 목록 '커뮤니티' 칩) — 목록 둘은 채팅 화면(ChatActivity) 수명, 나머지는 화면마다.
    viewModel { com.muyeon.app.ui.chat.community.CommunityMineViewModel(get()) }
    viewModel { com.muyeon.app.ui.chat.community.CommunityBrowseViewModel(get(), get()) }
    // 인자: 미리 받은 방 카드
    viewModel { p -> com.muyeon.app.ui.chat.community.CommunityCoverViewModel(p.get(), get()) }
    // 인자: roomId, title, muted(자리로 읽는다)
    viewModel { p -> com.muyeon.app.ui.chat.community.CommunityRoomViewModel(p[0], p[1], p[2], get(), androidContext()) }
    // 인자: 고칠 방 상태 또는 없음(만들기)
    viewModel { p -> com.muyeon.app.ui.chat.community.CommunityCreateViewModel(p.getOrNull(), get(), get()) }
    // 인자: roomId
    viewModel { p -> com.muyeon.app.ui.chat.community.CommunityMembersViewModel(p.get(), get()) }
    // ★ 2026-12-05 커뮤니티 방 PACERA 옮기기 — 사진 모아보기 · 링크 · 투표 목록 · 투표 상세 · 투표 만들기(인자: roomId[, pollId]).
    viewModel { p -> com.muyeon.app.ui.chat.community.CommunityMediaViewModel(p.get(), get()) }
    viewModel { p -> com.muyeon.app.ui.chat.community.CommunityLinksViewModel(p.get(), get()) }
    viewModel { p -> com.muyeon.app.ui.chat.community.poll.CommunityPollListViewModel(p.get(), get()) }
    viewModel { p -> com.muyeon.app.ui.chat.community.poll.CommunityPollDetailViewModel(p[0], p[1], get()) }
    viewModel { p -> com.muyeon.app.ui.chat.community.poll.CommunityPollComposeViewModel(p.get(), get(), androidContext()) }
}
