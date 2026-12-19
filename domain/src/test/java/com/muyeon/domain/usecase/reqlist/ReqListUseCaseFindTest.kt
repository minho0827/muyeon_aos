package com.muyeon.domain.usecase.reqlist

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.reqlist.ReqListItem
import com.muyeon.domain.model.reqlist.ReqListPage
import com.muyeon.domain.model.reqlist.ReqListQuery
import com.muyeon.domain.model.reqlist.ReqRequesterType
import com.muyeon.domain.model.reqlist.ReqSort
import com.muyeon.domain.repository.ReqListRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private fun item(id: Long) = ReqListItem(
    id = id, requesterId = 1, categoryId = "ballet", categoryLabel = null, cardTitle = "발레 레슨", targetSummary = null, regionLabel = null,
    sidoCodes = emptyList(), method = null, methodLabel = null, whenCode = null, whenLabel = null, dayCodes = emptyList(),
    dayLabels = emptyList(), timeLabels = emptyList(), formatLabels = emptyList(), requesterKind = "GENERAL", academyName = null,
    employmentLabel = null, payLabel = null, mySent = false, hiddenBy = null, expiresAt = null, createdAt = null, guestRequest = false,
    memo = null, targetTeacherId = null, placeOwner = null, requesterType = null, region = null,
)

/** ★ 2026-12-19 푸시 · 알림톡 링크로 온 요청 찾기 — 필터 없이 두 탭 최신순 앞 몇 쪽. */
class ReqListUseCaseFindTest {

    /** 탭마다 쪽 목록(쪽 번호 = 순서). 실패로 둘 탭은 [fail]. */
    private class Repo(val pages: Map<ReqRequesterType, List<List<Long>>>, val fail: Set<ReqRequesterType> = emptySet(), val cards: Set<Long> = emptySet()) : ReqListRepository {
        val calls = mutableListOf<ReqListQuery>()
        override suspend fun card(id: Long): ApiResult<ReqListItem?> = ApiResult.Success(if (id in cards) item(id) else null)
        override suspend fun page(query: ReqListQuery): ApiResult<ReqListPage> {
            calls += query
            if (query.tab in fail) return ApiResult.Error(RuntimeException("x"))
            val all = pages[query.tab].orEmpty()
            val ids = all.getOrNull(query.page).orEmpty()
            return ApiResult.Success(
                ReqListPage(ids.map { item(it) }, 0, query.page, query.page + 1 < all.size, false, emptyList(), null, emptyMap()),
            )
        }
        override suspend fun hideQuote(quoteId: Long) = ApiResult.Success(Unit)
        override suspend fun unhideQuote(quoteId: Long) = ApiResult.Success(Unit)
        override suspend fun hideRequester(userId: Long) = ApiResult.Success(Unit)
        override suspend fun unhideRequester(userId: Long) = ApiResult.Success(Unit)
    }

    @Test fun `일반 탭 첫 쪽에 있으면 바로 돌려주고 더 부르지 않는다`() = runTest {
        val repo = Repo(mapOf(ReqRequesterType.GENERAL to listOf(listOf(5L, 7L))))
        assertEquals(7L, ReqListUseCase(repo).find(7)?.id)
        assertEquals(1, repo.calls.size)
        // 기기 필터 없이 · 최신순 · 숨긴 목록 아님.
        val q = repo.calls.single()
        assertTrue(q.filter.isEmpty)
        assertEquals(ReqSort.NEW, q.sort)
        assertEquals(false, q.hiddenOnly)
    }

    @Test fun `학원 탭 둘째 쪽에 있으면 찾는다`() = runTest {
        val repo = Repo(
            mapOf(
                ReqRequesterType.GENERAL to listOf(listOf(1L)),
                ReqRequesterType.ACADEMY to listOf(listOf(2L), listOf(9L)),
            ),
        )
        assertEquals(9L, ReqListUseCase(repo).find(9)?.id)
    }

    @Test fun `없거나(마감 · 삭제) 정해진 쪽 수를 넘으면 null`() = runTest {
        val many = (0 until 10).map { listOf(100L + it) }
        val repo = Repo(mapOf(ReqRequesterType.GENERAL to many, ReqRequesterType.ACADEMY to many))
        assertNull(ReqListUseCase(repo).find(105))
        // 탭마다 LINK_PAGES 쪽까지만.
        assertEquals(ReqListUseCase.LINK_PAGES * 2, repo.calls.size)
    }

    @Test fun `한 탭이 실패해도 다른 탭에서 찾는다`() = runTest {
        val repo = Repo(mapOf(ReqRequesterType.ACADEMY to listOf(listOf(3L))), fail = setOf(ReqRequesterType.GENERAL))
        assertEquals(3L, ReqListUseCase(repo).find(3)?.id)
    }

    @Test fun `12-19 단건 카드 API 가 주면 목록을 부르지 않는다`() = runTest {
        val repo = Repo(emptyMap(), cards = setOf(42L))
        assertEquals(42L, ReqListUseCase(repo).find(42)?.id)
        assertEquals(0, repo.calls.size)
    }
}
