package com.muyeon.network.di

import com.muyeon.network.BuildConfig
import com.muyeon.network.api.AppMenuApi
import com.muyeon.network.api.MemberApi
import com.muyeon.network.api.PerformanceApi
import com.muyeon.network.api.ScrapApi
import com.muyeon.network.interceptor.ForceLogoutInterceptor
import com.muyeon.network.interceptor.SessionHeadersInterceptor
import com.squareup.moshi.Moshi
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import org.koin.core.module.Module
import org.koin.dsl.module
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

/**
 * :network Koin 모듈 — OkHttp/Retrofit/Moshi/Api 만. 저장소는 :data 의 dataModule.
 *   TokenStore·ActiveTypeStore·ForceLogoutTrigger 는 :app 의 appModule 이 바인딩한다.
 */
val networkModule = module {
    single<Moshi> { Moshi.Builder().add(com.muyeon.network.dto.style.StyleTagBodyAdapterFactory).build() }

    single<OkHttpClient> {
        val koin = getKoin()
        OkHttpClient.Builder()
            .addInterceptor(SessionHeadersInterceptor(get(), get()))
            // 늦게 꺼낸다 — 트리거 구현(:app)이 Activity 를 띄우므로 앱 시작 순서에 묶이지 않게.
            .addInterceptor(ForceLogoutInterceptor { koin.get() })
            // 연결 실패·타임아웃 → '다시 시도' 팝업(웹 GlobalNetworkOverlay). 구현(:app)은 늦게 꺼낸다.
            .addInterceptor(com.muyeon.network.interceptor.NetworkRetryInterceptor { koin.get() })
            // ★ 2026-12-19 포인트를 쓰거나 받은 응답 → 앱 잔액 저장소 다시 받기(받는 쪽은 :app 이 바인딩, 없으면 무시).
            .addInterceptor(com.muyeon.network.interceptor.PointsChangeInterceptor { koin.getOrNull<com.muyeon.domain.common.PointsChangeSink>() })
            .apply {
                if (BuildConfig.LOG_HTTP) addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
            }
            // 웹 axios timeout 30초와 같게.
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    single<Retrofit> {
        Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(get())
            .addConverterFactory(MoshiConverterFactory.create(get()))
            .build()
    }
}

/** 새 Api 는 여기 한 줄 — docs/ARCHITECTURE.md 9단계 체크리스트 3번. */
val apiModule = module {
    single<AppMenuApi> { get<Retrofit>().create(AppMenuApi::class.java) }
    single<MemberApi> { get<Retrofit>().create(MemberApi::class.java) }
    single<ScrapApi> { get<Retrofit>().create(ScrapApi::class.java) }
    single<PerformanceApi> { get<Retrofit>().create(PerformanceApi::class.java) }
    single<com.muyeon.network.api.CommunityApi> { get<Retrofit>().create(com.muyeon.network.api.CommunityApi::class.java) }
    single<com.muyeon.network.api.TeacherApi> { get<Retrofit>().create(com.muyeon.network.api.TeacherApi::class.java) }
    single<com.muyeon.network.api.RegionApi> { get<Retrofit>().create(com.muyeon.network.api.RegionApi::class.java) }
    single<com.muyeon.network.api.MyApi> { get<Retrofit>().create(com.muyeon.network.api.MyApi::class.java) }
    single<com.muyeon.network.api.HomeApi> { get<Retrofit>().create(com.muyeon.network.api.HomeApi::class.java) }
    single<com.muyeon.network.api.RecruitApi> { get<Retrofit>().create(com.muyeon.network.api.RecruitApi::class.java) }
    single<com.muyeon.network.api.ReservationApi> { get<Retrofit>().create(com.muyeon.network.api.ReservationApi::class.java) }
    single<com.muyeon.network.api.ApplicationApi> { get<Retrofit>().create(com.muyeon.network.api.ApplicationApi::class.java) }
    single<com.muyeon.network.api.DancerApi> { get<Retrofit>().create(com.muyeon.network.api.DancerApi::class.java) }
    single<com.muyeon.network.api.AccountApi> { get<Retrofit>().create(com.muyeon.network.api.AccountApi::class.java) }
    single<com.muyeon.network.api.CredentialApi> { get<Retrofit>().create(com.muyeon.network.api.CredentialApi::class.java) }
    single<com.muyeon.network.api.SupportChatApi> { get<Retrofit>().create(com.muyeon.network.api.SupportChatApi::class.java) }
    single<com.muyeon.network.api.SupportApi> { get<Retrofit>().create(com.muyeon.network.api.SupportApi::class.java) }
    single<com.muyeon.network.api.SafetyApi> { get<Retrofit>().create(com.muyeon.network.api.SafetyApi::class.java) }
    single<com.muyeon.network.api.AuthApi> { get<Retrofit>().create(com.muyeon.network.api.AuthApi::class.java) }
    // ★ 2026-11-08 (b4) 관심 조건 알림 · 약관
    single<com.muyeon.network.api.AlertPrefsApi> { get<Retrofit>().create(com.muyeon.network.api.AlertPrefsApi::class.java) }
    single<com.muyeon.network.api.PolicyApi> { get<Retrofit>().create(com.muyeon.network.api.PolicyApi::class.java) }
    // ★ 2026-11-08 묶음 2 — 학원 정보 관리 · 캐스팅·공연 자료 업로드
    single<com.muyeon.network.api.AcademyProfileApi> { get<Retrofit>().create(com.muyeon.network.api.AcademyProfileApi::class.java) }
    single<com.muyeon.network.api.CastingMaterialApi> { get<Retrofit>().create(com.muyeon.network.api.CastingMaterialApi::class.java) }
    // ★ 2026-11-08 묶음 3 — 대타공고 수정 · 커뮤니티 글쓰기/수정
    single<com.muyeon.network.api.WriteApi> { get<Retrofit>().create(com.muyeon.network.api.WriteApi::class.java) }
    single<com.muyeon.network.api.QuoteFeedApi> { get<Retrofit>().create(com.muyeon.network.api.QuoteFeedApi::class.java) }
    single<com.muyeon.network.api.ReqListApi> { get<Retrofit>().create(com.muyeon.network.api.ReqListApi::class.java) } // ★ 12-18 레슨을 찾는 회원 새 목록
    // ★ 2026-12-05 스타일 탭
    single<com.muyeon.network.api.StyleApi> { get<Retrofit>().create(com.muyeon.network.api.StyleApi::class.java) }
    single<com.muyeon.network.api.ShopApi> { get<Retrofit>().create(com.muyeon.network.api.ShopApi::class.java) } // ★ 12-06 쇼핑 카테고리 · 브랜드
    single<com.muyeon.network.api.ShopManageApi> { get<Retrofit>().create(com.muyeon.network.api.ShopManageApi::class.java) } // ★ 12-06 내 브랜드 상품 관리
    single<com.muyeon.network.api.ShopBrandProfileApi> { get<Retrofit>().create(com.muyeon.network.api.ShopBrandProfileApi::class.java) } // ★ 12-07 내 브랜드 정보
    single<com.muyeon.network.api.ShopBenefitApi> { get<Retrofit>().create(com.muyeon.network.api.ShopBenefitApi::class.java) } // ★ 12-22 브랜드 혜택(할인 코드)
    single<com.muyeon.network.api.PointsApi> { get<Retrofit>().create(com.muyeon.network.api.PointsApi::class.java) } // ★ 12-08 포인트
    single<com.muyeon.network.api.BenefitsApi> { get<Retrofit>().create(com.muyeon.network.api.BenefitsApi::class.java) } // ★ 12-08 포인트 혜택
    single<com.muyeon.network.api.GiftEventsApi> { get<Retrofit>().create(com.muyeon.network.api.GiftEventsApi::class.java) } // ★ 12-08 스타일탭 오픈 이벤트
    single<com.muyeon.network.api.LessonDepositApi> { get<Retrofit>().create(com.muyeon.network.api.LessonDepositApi::class.java) } // ★ 12-14 채팅 예약금
    single<com.muyeon.network.api.InvitesApi> { get<Retrofit>().create(com.muyeon.network.api.InvitesApi::class.java) } // ★ 12-09 친구 초대 팝업
}

fun networkModules(): List<Module> = listOf(networkModule, apiModule)
