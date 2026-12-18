package com.muyeon.app.ui.reqlist.debug

import android.content.Intent
import android.os.Bundle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.muyeon.app.result.ResultActivity
import com.muyeon.app.ui.common.setEdgeContent
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.quotefeed.components.QuoteFeedSection
import com.muyeon.app.ui.reqlist.ReqListOpen
import com.muyeon.app.ui.reqlist.ReqListScreen
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.quotefeed.QuoteFeedItem
import com.muyeon.domain.model.reqlist.ReqListFilter
import com.muyeon.domain.model.reqlist.ReqListQuery
import com.muyeon.domain.model.reqlist.ReqRequesterType
import com.muyeon.domain.model.reqlist.ReqSort
import com.muyeon.domain.usecase.reqlist.ReqListUseCase
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

/**
 * ★ 2026-12-18 디버그 빌드 전용 — 로그인 · 서버 없이 '레슨을 찾는 회원' 새 목록을 진짜 화면으로 연다(가짜 서버 [ReqListStub]).
 *
 *   adb shell am start -S -n com.muyeon.app/.ui.reqlist.debug.ReqListDebugActivity
 *     --el balance 1624     내 포인트(200 보다 적으면 [포인트 충전])
 *     --es send fail        견적 보내기 실패(작성 화면이 그대로 남는다)
 *     --ez empty true       빈 목록
 *     --ez home true        ★ 12-18 홈 '레슨을 찾는 회원' 가로 줄(누르면 새 목록 + 그 요청 상세 시트)
 *     --ez ios true         ★ 12-18 iOS 가짜 서버와 같은 요청 8개(나란히 비교용)
 *     --el open 103         ★ 12-18 목록을 열자마자 그 요청 상세 시트(홈 카드에서 온 것처럼)
 *
 *   요청 기록: adb logcat -s ReqListStub
 */
class ReqListDebugActivity : ResultActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ReqListStub.install()
        if (savedInstanceState == null && !intent.getBooleanExtra(KEEP, false)) {
            ReqListStub.reset(
                ReqListStub.Config(
                    balance = intent.getLongExtra("balance", 1624),
                    send = intent.getStringExtra("send") ?: "ok",
                    empty = intent.getBooleanExtra("empty", false),
                    ios = intent.getBooleanExtra("ios", false),
                ),
            )
            com.muyeon.app.ui.points.PointCosts.refresh(force = true)
        }
        if (intent.getBooleanExtra("home", false)) {
            setEdgeContent(statusBar = AppColors.Primary) { HomePreview() }
            return
        }
        val open = intent.getLongExtra("open", 0L).takeIf { it > 0 }
        setEdgeContent(statusBar = AppColors.Primary) { ReqListScreen(viewModel = koinViewModel(), onBack = { finish() }, openId = open) }
    }

    /** 홈 칸 미리 보기 — 가짜 서버 목록 첫 쪽을 홈 카드로(앱 홈 HomeLessonPage 와 같은 [QuoteFeedSection]). */
    @androidx.compose.runtime.Composable
    private fun HomePreview() {
        val useCase: ReqListUseCase = koinInject()
        var items by remember { mutableStateOf<List<QuoteFeedItem>>(emptyList()) }
        LaunchedEffect(Unit) {
            val r = useCase.page(ReqListQuery(ReqRequesterType.GENERAL, ReqListFilter(), ReqSort.NEW, false, 0))
            items = (r as? ApiResult.Success)?.data?.items.orEmpty().map { c ->
                QuoteFeedItem(
                    c.id, c.categoryId, c.region, emptyList(), emptyList(), emptyList(), c.createdAt,
                    isMine = false, canRespond = !c.mySent, guestRequest = c.guestRequest, card = c,
                )
            }
        }
        Column(Modifier.fillMaxSize().background(AppColors.Surface)) {
            MainTopBar("홈")
            QuoteFeedSection(
                items, sentOf = { !it.canRespond }, pro = true, onAll = {},
                onOpen = { q ->
                    q.card?.let { ReqListOpen.put(it) }
                    startActivity(Intent(this@ReqListDebugActivity, ReqListDebugActivity::class.java).putExtra("open", q.id).putExtra(KEEP, true))
                },
            )
        }
    }

    private companion object {
        const val KEEP = "keepStub"
    }
}
