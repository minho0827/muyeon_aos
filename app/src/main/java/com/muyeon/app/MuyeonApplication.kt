package com.muyeon.app

import android.app.Application
import org.koin.android.ext.koin.androidContext
import com.muyeon.app.analytics.Analytics

/**
 * 앱 전역 시작점.
 *
 *  · 이용 행동 로그(Analytics) — 세션·네이티브 화면·첫 실행 설치 경로를 우리 서버에 모은다.
 */
class MuyeonApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // ★ 2026-12-05 앱 앞·뒤 — 앱 쓰는 중 채팅 푸시는 위 배너(TopBanner), 뒤에 있으면 시스템 알림.
        com.muyeon.app.ui.common.banner.TopBannerCenter.attachProcessLifecycle()
        // ★ 2026-11-07 탭 네이티브 전환 — Koin(:network → :data → :domain → :app). docs/ARCHITECTURE.md
        org.koin.core.context.startKoin {
            androidContext(this@MuyeonApplication)
            modules(
                com.muyeon.network.di.networkModules() + listOf(
                    com.muyeon.data.di.dataModule,
                    com.muyeon.domain.di.domainModule,
                    com.muyeon.app.di.appModule,
                    com.muyeon.app.di.viewModelModule,
                    // ★ 2026-12-17 포인트 계속 모으기 A안
                    com.muyeon.app.ui.earnloop.earnLoopModule,
                    // ★ 2026-12-19 채팅방 AI 추천 칩
                    com.muyeon.app.ui.chat.chips.chatChipsModule,
                    // ★ 2026-12-19 레슨 견적 요청 이어쓰기(서버 초안)
                    com.muyeon.app.ui.quote.draft.quoteDraftModule,
                    com.muyeon.app.ui.bitconsult.bitConsultModule,
                ),
            )
        }
        com.muyeon.domain.common.UserFacingError.install(
            network = { getString(R.string.common_error_network) },
            server = { getString(R.string.common_error_server) },
        )
        // ★ 2026-11-09 계정 바뀜 신호 — 지금 회원을 적고, 로그아웃 때 지울 기억값 지우개를 건다(auth/SessionResets).
        com.muyeon.domain.common.SessionEvents.start(com.muyeon.app.utils.TokenManager.accountKey(com.muyeon.app.utils.TokenManager.getAccessToken(this)))
        com.muyeon.app.auth.SessionResets.install(this, org.koin.java.KoinJavaComponent.get(com.muyeon.domain.common.KeyValueStore::class.java))
        // ★ 2026-12-19 강사 · 학원이면 요청 링크(/availableQuotes/:id)를 새 목록 + 상세 시트로(NativeRoutes).
        com.muyeon.app.navigation.NativeRoutes.opensReqList = {
            org.koin.java.KoinJavaComponent.get<com.muyeon.domain.usecase.quotefeed.QuoteFeedUseCase>(com.muyeon.domain.usecase.quotefeed.QuoteFeedUseCase::class.java).canBrowseAll
        }
        // ★ 2026-11-27 앞으로 나올 때마다 푸시 토큰·알림 허용 상태를 서버와 맞춘다(전엔 로그인 때만 보냈다).
        // ★ 2026-12-06 하단 [스타일] 칸 새 글 점 — 앱이 앞에 있는 동안 `/style` 소켓을 듣고, 앞으로 올 때 한 번 묻는다.
        org.koin.java.KoinJavaComponent.get<com.muyeon.app.ui.style.realtime.StyleNewDot>(com.muyeon.app.ui.style.realtime.StyleNewDot::class.java).install()
        // ★ 2026-12-08 스타일탭 오픈 이벤트 — 앱이 앞 · 로그인 · 진행 중이면 소켓으로 좋아요 10개 달성을 듣고 바로 팝업.
        org.koin.java.KoinJavaComponent.get<com.muyeon.app.ui.gift.GiftGoalObserver>(com.muyeon.app.ui.gift.GiftGoalObserver::class.java).install()
        com.muyeon.app.auth.DeviceSyncLifecycleObserver.install(org.koin.java.KoinJavaComponent.get(com.muyeon.app.auth.DeviceSync::class.java))
        // ★ 2026-12-17 기능별 사용 포인트 — 관리자가 바꾼 값을 받아 둔다(마지막 받은 값 → 지금 값 차례).
        com.muyeon.app.ui.points.PointCosts.start(this)
        // ★ 2026-12-17 포인트 구매 — 결제됐는데 서버 확인을 못 한 구매를 시작 · 복귀 때 다시 보낸다(성공 뒤 consume).
        org.koin.java.KoinJavaComponent.get<com.muyeon.app.ui.points.purchase.PointPurchaseSync>(com.muyeon.app.ui.points.purchase.PointPurchaseSync::class.java).install()
        Analytics.start(this)
        // AI 도우미 플로팅 — 모든 화면 위에 버튼을 붙인다(ui/assistant/AssistantOverlay).
        com.muyeon.app.ui.assistant.AssistantOverlay.start(this)
        // ★ 2026-11-07 학원 인증 강제 차단 — 앱이 앞으로 올 때 서버에 묻고, 차단 중이면 네이티브 화면을 닫고 웹 차단 화면으로.
        com.muyeon.app.webview.VerifyGate.start(this)
    }
}
