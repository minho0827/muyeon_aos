package com.muyeon.domain.di

import com.muyeon.domain.usecase.menu.GetMyMenusUseCase
import com.muyeon.domain.usecase.menu.GetTabMenusUseCase
import com.muyeon.domain.usecase.member.GetMyRolesUseCase
import com.muyeon.domain.usecase.member.GetRoleManageLaunchUseCase
import com.muyeon.domain.usecase.member.SwitchActiveTypeUseCase
import com.muyeon.domain.usecase.performance.GetPerformanceDetailUseCase
import com.muyeon.domain.usecase.performance.GetPerformancePageUseCase
import com.muyeon.domain.usecase.scrap.GetLikedIdsUseCase
import com.muyeon.domain.usecase.scrap.ToggleScrapUseCase
import com.muyeon.domain.usecase.community.*
import com.muyeon.domain.usecase.safety.BlockUserUseCase
import com.muyeon.domain.usecase.safety.ReportUseCase
import com.muyeon.domain.usecase.region.DetectRegionUseCase
import com.muyeon.domain.usecase.region.ObserveActiveRegionUseCase
import com.muyeon.domain.usecase.teacher.GetLessonTeachersPageUseCase
import com.muyeon.domain.usecase.uiflag.MarkGuideSeenUseCase
import com.muyeon.domain.usecase.uiflag.ShouldShowGuideUseCase
import com.muyeon.domain.usecase.my.GetBadgeCountsUseCase
import com.muyeon.domain.usecase.my.GetMyPageInfoUseCase
import com.muyeon.domain.usecase.my.LogoutUseCase
import com.muyeon.domain.usecase.home.HomeArtistsUseCase
import com.muyeon.domain.usecase.home.HomeLessonsUseCase
import org.koin.dsl.module

/**
 * :domain 유스케이스 등록. 저장소 구현은 :data 의 dataModule 이 바인딩한다.
 *   새 유스케이스는 여기 한 줄 — docs/ARCHITECTURE.md 9단계 체크리스트 6번.
 */
val domainModule = module {
    // 메뉴(탭·MY)
    factory { GetTabMenusUseCase(get()) }
    factory { GetMyMenusUseCase(get()) }
    // 회원 유형
    factory { GetMyRolesUseCase(get()) }
    factory { SwitchActiveTypeUseCase(get()) }
    factory { GetRoleManageLaunchUseCase(get()) }
    // 찜
    factory { GetLikedIdsUseCase(get(), get()) }
    factory { ToggleScrapUseCase(get(), get()) }
    factory { com.muyeon.domain.usecase.scrap.GetLikedItemsUseCase(get()) }
    factory { com.muyeon.domain.usecase.scrap.ObserveScrapChangesUseCase(get()) }
    // 공연
    factory { GetPerformancePageUseCase(get()) }
    factory { GetPerformanceDetailUseCase(get()) }
    factory { com.muyeon.domain.usecase.performance.SearchPerformancesUseCase(get()) }
    factory { com.muyeon.domain.usecase.performance.CountPerformanceSearchUseCase(get()) }
    // 커뮤니티
    factory { GetCommunityPostsUseCase(get()) }
    factory { GetCommunityPostUseCase(get()) }
    factory { GetCommunityCommentsUseCase(get()) }
    factory { EditCommunityCommentUseCase(get()) }
    factory { LikeCommunityUseCase(get()) }
    factory { DeleteCommunityPostUseCase(get()) }
    // 고객센터(공지·FAQ·1:1 문의·의견)
    factory { com.muyeon.domain.usecase.support.GetNoticesUseCase(get()) }
    factory { com.muyeon.domain.usecase.support.GetFaqsUseCase(get()) }
    factory { com.muyeon.domain.usecase.support.MyInquiriesUseCase(get()) }
    factory { com.muyeon.domain.usecase.support.SendSupportUseCase(get()) }
    factory { com.muyeon.domain.usecase.support.SupportChatUseCase(get()) }
    // 내가 예약한 내역
    factory { com.muyeon.domain.usecase.reservation.GetMyReservationsPageUseCase(get()) }
    // 지원 내역(내가 지원한 공고 · 받은 지원)
    factory { com.muyeon.domain.usecase.application.MyApplicationsUseCase(get()) }
    factory { com.muyeon.domain.usecase.application.ReceivedApplicationsUseCase(get()) }
    // 무용수 프로필 열람
    factory { com.muyeon.domain.usecase.dancer.DancersUseCase(get()) }
    // 개인정보 수정
    factory { com.muyeon.domain.usecase.account.EditAccountUseCase(get()) }
    factory { com.muyeon.domain.usecase.account.ChangePasswordUseCase(get()) }
    factory { com.muyeon.domain.usecase.account.GetSubTrustUseCase(get()) }
    factory { com.muyeon.domain.usecase.account.WithdrawUseCase(get()) }
    factory { com.muyeon.domain.usecase.account.LessonGenresUseCase(get()) }
    // ★ 2026-11-08 로그인·아이디 찾기·비밀번호 재설정·약관 동의
    factory { com.muyeon.domain.usecase.auth.EmailLoginUseCase(get()) }
    factory { com.muyeon.domain.usecase.auth.FindIdUseCase(get()) }
    factory { com.muyeon.domain.usecase.auth.ResetPasswordUseCase(get()) }
    factory { com.muyeon.domain.usecase.auth.AgreeTermsUseCase(get()) }
    // ★ 2026-11-08 [b1] 가입·소셜 추가정보·본인확인·가입 직후 회원유형
    factory { com.muyeon.domain.usecase.auth.SignupIdentityUseCase(get()) }
    factory { com.muyeon.domain.usecase.auth.RegisterUseCase(get(), get(), get()) }
    factory { com.muyeon.domain.usecase.auth.SocialSignupUseCase(get(), get(), get()) }
    // ★ 2026-12-08 친구 초대 — 받은 초대 코드 보관소(앱 링크·설치 referrer 가 넣고 가입 유스케이스가 꺼낸다).
    single { com.muyeon.domain.model.invite.InviteCodeStore(get()) }
    // ★ 2026-12-26 간식 친구 초대 — 위와 따로 보관한다.
    single { com.muyeon.domain.model.invite.SnackInviteCodeStore(get()) }
    factory { com.muyeon.domain.usecase.auth.CompleteRoleOnboardingUseCase(get()) }
    // 경력·자격 확인
    factory { com.muyeon.domain.usecase.credential.CredentialsUseCase(get()) }
    // 신고·차단
    factory { ReportUseCase(get()) }
    factory { BlockUserUseCase(get()) }
    factory { com.muyeon.domain.usecase.safety.BlockedUsersUseCase(get()) }
    // 강사·지역·안내
    factory { GetLessonTeachersPageUseCase(get()) }
    factory { ObserveActiveRegionUseCase(get()) }
    factory { DetectRegionUseCase(get()) }
    factory { ShouldShowGuideUseCase(get(), get()) }
    factory { MarkGuideSeenUseCase(get()) }
    // MY
    factory { GetMyPageInfoUseCase(get()) }
    factory { GetBadgeCountsUseCase(get()) }
    factory { LogoutUseCase(get()) }
    // 홈
    factory { HomeArtistsUseCase(get()) }
    factory { HomeLessonsUseCase(get()) }
    // 하단 [공연] 칸 점 — 마지막으로 본 시각을 쥐고 있어 하나만.
    single { com.muyeon.domain.usecase.home.TabUpdatesUseCase(get(), get()) }
    factory { com.muyeon.domain.usecase.recruit.JobListUseCase(get(), get()) }
    factory { com.muyeon.domain.usecase.recruit.SubListUseCase(get()) }
    factory { com.muyeon.domain.usecase.recruit.CreateSubUseCase(get()) }
    // ★ 2026-11-08 (b4) 약관·관심 지역·관심 조건 알림
    factory { com.muyeon.domain.usecase.region.MyRegionsUseCase(get()) }
    factory { com.muyeon.domain.usecase.region.AddRegionOptionsUseCase(get()) }
    factory { com.muyeon.domain.usecase.alert.AlertPrefsUseCase(get(), get(), get()) }
    factory { com.muyeon.domain.usecase.policy.GetPolicyUseCase(get()) }
    // ★ 2026-11-08 묶음 2 — 학원 정보 관리 · 캐스팅·공연 자료 업로드
    factory { com.muyeon.domain.usecase.academy.AcademyProfileUseCase(get()) }
    factory { com.muyeon.domain.usecase.castingmaterial.CastingMaterialUseCase(get()) }
    // ★ 2026-11-08 묶음 3 — 대타공고 수정 · 커뮤니티 글쓰기/수정
    factory { com.muyeon.domain.usecase.write.EditSubUseCase(get()) }
    factory { com.muyeon.domain.usecase.write.WriteCommunityPostUseCase(get()) }
    // ★ 2026-11-08 홈 [레슨] 레슨을 찾는 회원들
    factory { com.muyeon.domain.usecase.quotefeed.QuoteFeedUseCase(get(), get(), get()) }
    // ★ 2026-12-18 레슨을 찾는 회원 새 목록(필터 · 숨기기)
    factory { com.muyeon.domain.usecase.reqlist.ReqListUseCase(get()) }
    // ★ 2026-12-05 스타일 탭
    factory { com.muyeon.domain.usecase.style.GetStyleFeedUseCase(get()) }
    factory { com.muyeon.domain.usecase.style.StylePostUseCase(get()) }
    factory { com.muyeon.domain.usecase.style.StyleCommentUseCase(get()) }
    factory { com.muyeon.domain.usecase.style.WriteStylePostUseCase(get()) }
    factory { com.muyeon.domain.usecase.style.StyleInsightsUseCase(get()) }
    factory { com.muyeon.domain.usecase.style.StyleComposeUseCase(get()) } // ★ 12-06 올리기 흐름
    factory { com.muyeon.domain.usecase.style.StyleUserPageUseCase(get()) }
    // ★ 2026-12-06 하단 [스타일] 칸 새 글 점
    factory { com.muyeon.domain.usecase.style.StyleNewDotUseCase(get(), get()) }
}
