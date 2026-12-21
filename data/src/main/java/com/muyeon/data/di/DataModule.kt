package com.muyeon.data.di

import com.muyeon.data.local.MenuCache
import com.muyeon.data.repository.AppMenuRepositoryImpl
import com.muyeon.data.local.PrefsKeyValueStore
import com.muyeon.data.repository.MemberRepositoryImpl
import com.muyeon.data.repository.PerformanceRepositoryImpl
import com.muyeon.data.repository.ScrapRepositoryImpl
import com.muyeon.domain.common.KeyValueStore
import com.muyeon.domain.repository.PerformanceRepository
import com.muyeon.domain.repository.ScrapRepository
import com.muyeon.domain.repository.AppMenuRepository
import com.muyeon.domain.repository.MemberRepository
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

/** 저장소 구현 바인딩. 새 저장소는 여기 한 줄 — docs/ARCHITECTURE.md 9단계 체크리스트 5번. */
val dataModule = module {
    single { MenuCache(androidContext(), get()) }
    single<AppMenuRepository> { AppMenuRepositoryImpl(get(), get(), get()) }
    single<MemberRepository> { MemberRepositoryImpl(get(), get(), get()) }
    single<KeyValueStore> { PrefsKeyValueStore(androidContext()) }
    single<ScrapRepository> { ScrapRepositoryImpl(get(), get(), get()) }
    single<PerformanceRepository> { PerformanceRepositoryImpl(get(), get()) }
    single<com.muyeon.domain.repository.CommunityRepository> { com.muyeon.data.repository.CommunityRepositoryImpl(get(), get(), get()) }
    single<com.muyeon.domain.repository.TeacherRepository> { com.muyeon.data.repository.TeacherRepositoryImpl(get(), get()) }
    single<com.muyeon.domain.repository.RegionRepository> { com.muyeon.data.repository.RegionRepositoryImpl(androidContext(), get(), get()) { get<com.muyeon.domain.common.TokenStore>().isLoggedIn } }
    single<com.muyeon.domain.repository.UiFlagRepository> { com.muyeon.data.repository.UiFlagRepositoryImpl(androidContext(), get(), get(), get()) }
    single<com.muyeon.domain.repository.MyPageRepository> { com.muyeon.data.repository.MyPageRepositoryImpl(get(), get()) }
    single<com.muyeon.domain.repository.HomeRepository> { com.muyeon.data.repository.HomeRepositoryImpl(get(), get()) }
    single<com.muyeon.domain.repository.RecruitRepository> { com.muyeon.data.repository.RecruitRepositoryImpl(get(), get()) }
    single<com.muyeon.domain.repository.ReservationRepository> { com.muyeon.data.repository.ReservationRepositoryImpl(get(), get()) }
    single<com.muyeon.domain.repository.ApplicationRepository> { com.muyeon.data.repository.ApplicationRepositoryImpl(get(), get()) }
    single<com.muyeon.domain.repository.DancerRepository> { com.muyeon.data.repository.DancerRepositoryImpl(get(), get()) }
    single<com.muyeon.domain.repository.AccountRepository> { com.muyeon.data.repository.AccountRepositoryImpl(get(), get()) }
    single<com.muyeon.domain.repository.SubRatingRepository> { com.muyeon.data.repository.SubRatingRepositoryImpl(get(), get()) } // ★ 2026-12-21 대타 매너 온도
    single<com.muyeon.domain.repository.CredentialRepository> { com.muyeon.data.repository.CredentialRepositoryImpl(get(), get()) }
    single<com.muyeon.domain.repository.SupportChatRepository> { com.muyeon.data.repository.SupportChatRepositoryImpl(get(), get()) }
    single<com.muyeon.domain.repository.SupportRepository> { com.muyeon.data.repository.SupportRepositoryImpl(get(), get()) }
    single<com.muyeon.domain.repository.SafetyRepository> { com.muyeon.data.repository.SafetyRepositoryImpl(get(), get()) }
    single<com.muyeon.domain.repository.AuthRepository> { com.muyeon.data.repository.AuthRepositoryImpl(get(), get()) }
    // ★ 2026-11-08 (b4) 관심 조건 알림 · 약관
    single<com.muyeon.domain.repository.AlertPrefsRepository> { com.muyeon.data.repository.AlertPrefsRepositoryImpl(get(), get()) }
    single<com.muyeon.domain.repository.PolicyRepository> { com.muyeon.data.repository.PolicyRepositoryImpl(androidContext(), get(), get()) }
    // ★ 2026-11-08 묶음 2 — 학원 정보 관리 · 캐스팅·공연 자료 업로드
    single<com.muyeon.domain.repository.AcademyProfileRepository> { com.muyeon.data.repository.AcademyProfileRepositoryImpl(get(), get()) }
    single<com.muyeon.domain.repository.CastingMaterialRepository> { com.muyeon.data.repository.CastingMaterialRepositoryImpl(get(), get()) }
    // ★ 2026-11-08 묶음 3 — 대타공고 수정 · 커뮤니티 글쓰기/수정
    single<com.muyeon.domain.repository.SubEditRepository> { com.muyeon.data.repository.SubEditRepositoryImpl(get(), get()) }
    single<com.muyeon.domain.repository.CommunityWriteRepository> { com.muyeon.data.repository.CommunityWriteRepositoryImpl(get(), get()) }
    single<com.muyeon.domain.repository.QuoteFeedRepository> { com.muyeon.data.repository.QuoteFeedRepositoryImpl(get(), get()) }
    single<com.muyeon.domain.repository.ReqListRepository> { com.muyeon.data.repository.ReqListRepositoryImpl(get(), get()) } // ★ 12-18
    // ★ 2026-12-05 스타일 탭
    single<com.muyeon.domain.repository.StyleRepository> { com.muyeon.data.repository.StyleRepositoryImpl(get(), get(), get()) }
    // ★ 2026-12-08 포인트
    // ★ 2026-12-19 PointsRepository 자리는 앱의 잔액 저장소(PointBalanceStore)가 맡는다 — 여기는 서버 호출 본체만.
    single { com.muyeon.data.repository.PointsRepositoryImpl(get(), get()) }
    single<com.muyeon.domain.repository.LessonDepositRepository> { com.muyeon.data.repository.LessonDepositRepositoryImpl(get(), get()) } // ★ 12-14 채팅 예약금
    single<com.muyeon.domain.repository.BenefitsRepository> { com.muyeon.data.repository.BenefitsRepositoryImpl(get(), get()) }
    // ★ 2026-12-08 스타일탭 오픈 이벤트(좋아요 10개 → 기프티콘)
    single<com.muyeon.domain.repository.GiftEventsRepository> { com.muyeon.data.repository.GiftEventsRepositoryImpl(get(), get()) }
    // ★ 2026-12-09 친구 초대 팝업(내 초대 현황)
    single<com.muyeon.domain.repository.InvitesRepository> { com.muyeon.data.repository.InvitesRepositoryImpl(get(), get()) }
}
