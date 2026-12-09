package com.muyeon.data.repository

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.gift.GiftEventState
import com.muyeon.domain.model.gift.GiftIneligibleReason
import com.muyeon.domain.model.gift.GiftRequestResult
import com.muyeon.network.api.GiftEventsApi
import com.muyeon.network.dto.gift.GiftEventBestDto
import com.muyeon.network.dto.gift.GiftEventInfoDto
import com.muyeon.network.dto.gift.GiftEventOkDto
import com.muyeon.network.dto.gift.GiftEventRequestDto
import com.muyeon.network.dto.gift.GiftEventStatusDto
import com.squareup.moshi.Moshi
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

/** ★ 2026-12-08 스타일탭 오픈 이벤트 저장소 — 상태 읽기 · 요청 400 코드 가르기 · 비회원 info. */
class GiftEventsRepositoryImplTest {
    private val moshi = Moshi.Builder().build()

    private class Api(
        var status: GiftEventStatusDto = GiftEventStatusDto(),
        var request: Response<GiftEventRequestDto> = Response.success(GiftEventRequestDto("requested", "2026-12-10T00:00:00Z")),
    ) : GiftEventsApi {
        override suspend fun styleOpen(): Response<GiftEventStatusDto> = Response.success(status)
        override suspend fun styleOpenInfo(): Response<GiftEventInfoDto> =
            Response.success(GiftEventInfoDto(code = "style_open", goal = 10, startsAt = "2026-12-08T15:00:00.000Z", endsAt = "2027-03-08T14:59:59.000Z", open = true))
        override suspend fun friendInviteInfo(): Response<GiftEventInfoDto> =
            Response.success(GiftEventInfoDto(code = "friend_invite", goal = 3, open = false))
        override suspend fun request(): Response<GiftEventRequestDto> = request
        override suspend fun popupSeen(): Response<GiftEventOkDto> = Response.success(GiftEventOkDto(true))
        override suspend fun list(): Response<com.muyeon.network.dto.gift.GiftEventListDto> = Response.success(
            com.muyeon.network.dto.gift.GiftEventListDto(
                listOf(
                    com.muyeon.network.dto.gift.GiftEventCardDto("style_open", " 스타일탭 오픈 이벤트 ", "2026-12-08T15:00:00.000Z", "2027-03-08T14:59:59.000Z", "progress", "/events/style-open", "/images/events/style-open-card.jpg"),
                    com.muyeon.network.dto.gift.GiftEventCardDto("friend_invite", "무용인 친구 초대", null, null, "weird", "/events/friend-invite", "javascript:x"),
                    com.muyeon.network.dto.gift.GiftEventCardDto("bad", "밖", null, null, "progress", "https://evil.com", null),
                    com.muyeon.network.dto.gift.GiftEventCardDto("bad2", " ", null, null, "progress", "/x", null),
                ),
            ),
        )
    }

    @Test fun cards_keep_valid_rows_unknown_state_is_off() = runTest {
        val c = (GiftEventsRepositoryImpl(Api(), moshi).cards() as ApiResult.Success).data
        assertEquals(listOf("style_open", "friend_invite"), c.map { it.code })
        assertEquals("스타일탭 오픈 이벤트", c[0].title)
        assertEquals(com.muyeon.domain.model.gift.GiftEventCardState.PROGRESS, c[0].state)
        assertEquals("/images/events/style-open-card.jpg", c[0].imageUrl)
        assertEquals(com.muyeon.domain.model.gift.GiftEventCardState.OFF, c[1].state)
        assertNull(c[1].imageUrl)
    }

    private fun err(code: String) = Response.error<GiftEventRequestDto>(
        400, """{"statusCode":400,"message":"안 됨","code":"$code"}""".toResponseBody("application/json".toMediaType()),
    )

    @Test fun friend_invite_info_maps_open() = runTest {
        val s = (GiftEventsRepositoryImpl(Api(), moshi).friendInviteInfo() as ApiResult.Success).data
        assertEquals("friend_invite", s.code)
        assertFalse(s.open)
    }

    @Test fun status_maps_fields_and_unknown_state_is_off() = runTest {
        val api = Api(GiftEventStatusDto(code = "style_open", goal = 10, open = true, state = "reached", best = GiftEventBestDto(5, 10), phoneMasked = "010-****-1234", popup = true))
        val s = (GiftEventsRepositoryImpl(api, moshi).styleOpen() as ApiResult.Success).data
        assertEquals(GiftEventState.REACHED, s.state)
        assertEquals(5L, s.best?.postId)
        assertEquals("010-****-1234", s.phoneMasked)
        assertTrue(s.popup)
        api.status = GiftEventStatusDto(state = "weird", best = GiftEventBestDto(null, 3))
        val u = (GiftEventsRepositoryImpl(api, moshi).styleOpen() as ApiResult.Success).data
        assertEquals(GiftEventState.OFF, u.state)
        assertNull(u.best)
        assertFalse(u.open)
        assertEquals(10, u.goal)
    }

    @Test fun unavailable_without_reason_is_excluded() = runTest {
        val api = Api(GiftEventStatusDto(state = "unavailable"))
        assertEquals(GiftIneligibleReason.EXCLUDED, (GiftEventsRepositoryImpl(api, moshi).styleOpen() as ApiResult.Success).data.ineligibleReason)
        api.status = GiftEventStatusDto(state = "unavailable", ineligibleReason = "age")
        assertEquals(GiftIneligibleReason.AGE, (GiftEventsRepositoryImpl(api, moshi).styleOpen() as ApiResult.Success).data.ineligibleReason)
    }

    @Test fun guest_info_is_progress_without_popup() = runTest {
        val s = (GiftEventsRepositoryImpl(Api(), moshi).styleOpenInfo() as ApiResult.Success).data
        assertEquals(GiftEventState.PROGRESS, s.state)
        assertTrue(s.open)
        assertFalse(s.popup)
    }

    @Test fun request_codes_become_results_other_errors_stay() = runTest {
        val api = Api()
        val repo = GiftEventsRepositoryImpl(api, moshi)
        assertEquals(ApiResult.Success(GiftRequestResult.Requested), repo.request())
        api.request = err("GIFT_PHONE_REQUIRED")
        assertEquals(ApiResult.Success(GiftRequestResult.PhoneRequired), repo.request())
        api.request = err("GIFT_NOT_REACHED")
        assertEquals(ApiResult.Success(GiftRequestResult.NotReached), repo.request())
        api.request = err("GIFT_EVENT_CLOSED")
        assertEquals(ApiResult.Success(GiftRequestResult.Closed), repo.request())
        api.request = err("SOMETHING")
        assertTrue(repo.request() is ApiResult.Error)
    }
}
