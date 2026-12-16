package com.muyeon.data.repository

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.points.BenefitConsentResult
import com.muyeon.domain.model.points.BenefitIneligibleReason
import com.muyeon.domain.model.points.BenefitState
import com.muyeon.network.api.BenefitsApi
import com.muyeon.network.dto.points.BenefitClaimDto
import com.muyeon.network.dto.points.BenefitConsentDto
import com.muyeon.network.dto.points.BenefitEventDto
import com.muyeon.network.dto.points.BenefitsDto
import com.muyeon.network.dto.points.StyleViewConfirmDto
import com.squareup.moshi.Moshi
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

/** ★ 2026-12-08 혜택 저장소 — 동의 결과 가르기 · 상태 모르는 값. */
class BenefitsRepositoryImplTest {
    private val moshi = Moshi.Builder().build()

    private class Api(var consent: Response<BenefitConsentDto>, var list: BenefitsDto = BenefitsDto()) : BenefitsApi {
        override suspend fun benefits(): Response<BenefitsDto> = Response.success(list)
        override suspend fun consent(code: String): Response<BenefitConsentDto> = consent
        override suspend fun claim(code: String): Response<BenefitClaimDto> = Response.success(BenefitClaimDto())
        override suspend fun confirmStyleView(postId: Long): Response<StyleViewConfirmDto> = Response.success(StyleViewConfirmDto())
        var attendanceRes: Response<com.muyeon.network.dto.points.AttendanceResultDto> = Response.success(com.muyeon.network.dto.points.AttendanceResultDto(10, 1, 1010))
        override suspend fun attendance() = attendanceRes
        override suspend fun draw() = Response.success(com.muyeon.network.dto.points.DrawResultDto(110, 1120))
        override suspend fun claimMission(code: String) = Response.success(com.muyeon.network.dto.points.MissionClaimDto(100, 1220))
        override suspend fun snsProof(code: String, body: com.muyeon.network.dto.points.SnsProofBody) =
            Response.success(com.muyeon.network.dto.points.SnsProofDto("waiting", "2026-12-17T03:00:00.000Z"))
        override suspend fun costs() = Response.success(com.muyeon.network.dto.points.PointCostsDto(true, items = listOf(com.muyeon.network.dto.points.PointCostItemDto("QUOTE_SEND", "견적 보내기", 200))))
    }

    // ★ 2026-12-16 포인트 2차
    @Test fun insufficient_402_carries_shortage() = runTest {
        val api = Api(Response.success(BenefitConsentDto(true)))
        api.attendanceRes = Response.error(402, """{"statusCode":402,"code":"POINT_INSUFFICIENT","feature":"QUOTE_SEND","required":200,"balance":50,"shortfall":150,"label":"견적 보내기","quick":[{"code":"comment","title":"스타일 댓글 쓰기","amount":100},{"code":"attendance","title":"출석 체크","amount":10}],"message":"포인트 부족"}""".toResponseBody("application/json".toMediaType()))
        val r = BenefitsRepositoryImpl(api, moshi).attendance() as ApiResult.Error
        val s = r.shortage!!
        assertEquals(200L, s.required); assertEquals(50L, s.balance); assertEquals(150L, s.shortfall)
        assertEquals(110L, s.quickTotal); assertEquals("QUOTE_SEND", s.feature); assertEquals("견적 보내기", s.label)
    }

    @Test fun other_errors_have_no_shortage_and_costs_read_items() = runTest {
        val api = Api(Response.success(BenefitConsentDto(true)))
        api.attendanceRes = Response.error(400, """{"statusCode":400,"message":"x"}""".toResponseBody("application/json".toMediaType()))
        assertEquals(null, (BenefitsRepositoryImpl(api, moshi).attendance() as ApiResult.Error).shortage)
        val c = (BenefitsRepositoryImpl(api, moshi).costs() as ApiResult.Success).data
        assertTrue(c.enabled); assertEquals(200L, c.costs["QUOTE_SEND"])
    }

    @Test fun missions_parse_with_unknown_values() = runTest {
        val dto = BenefitsDto(
            enabled = true,
            missions = listOf(
                com.muyeon.network.dto.points.BenefitMissionDto(code = "comment", group = "activity", state = "claim", claimable = 100, progress = com.muyeon.network.dto.points.MissionProgressDto(1, 5),
                    go = com.muyeon.network.dto.points.MissionGoDto("StyleFeed", mapOf("x" to 1.0), "/style")),
                com.muyeon.network.dto.points.BenefitMissionDto(code = "z", group = "weird", state = "weird"),
                com.muyeon.network.dto.points.BenefitMissionDto(code = null),
            ),
            attendance = com.muyeon.network.dto.points.BenefitAttendanceDto(false, 2, 20),
            draw = com.muyeon.network.dto.points.BenefitDrawDto(true, 110, 3),
        )
        val info = (BenefitsRepositoryImpl(Api(Response.success(BenefitConsentDto(true)), dto), moshi).benefits() as ApiResult.Success).data
        assertEquals(2, info.missions.size)
        assertEquals(com.muyeon.domain.model.points.MissionState.CLAIM, info.missions[0].state)
        assertEquals("1", info.missions[0].go?.params?.get("x"))
        assertEquals(com.muyeon.domain.model.points.MissionGroup.ACTIVITY, info.missions[1].group)
        assertEquals(com.muyeon.domain.model.points.MissionState.GO, info.missions[1].state)
        assertEquals(20L, info.attendance?.todayAmount)
        assertEquals(3, info.draw?.multiplier)
    }

    private fun err(code: Int, body: String) = Response.error<BenefitConsentDto>(code, body.toResponseBody("application/json".toMediaType()))

    @Test fun consent_agreed() = runTest {
        val r = BenefitsRepositoryImpl(Api(Response.success(BenefitConsentDto(true))), moshi).consent("style_view")
        assertEquals(ApiResult.Success(BenefitConsentResult.Agreed), r)
    }

    @Test fun consent_ineligible_reads_reason() = runTest {
        val api = Api(err(400, """{"statusCode":400,"message":"참여 대상 아님","code":"POINT_EVENT_INELIGIBLE","reason":"age"}"""))
        val r = BenefitsRepositoryImpl(api, moshi).consent("style_view")
        assertEquals(ApiResult.Success(BenefitConsentResult.Ineligible(BenefitIneligibleReason.AGE)), r)
    }

    @Test fun consent_404_is_closed_and_other_errors_stay_errors() = runTest {
        val closed = BenefitsRepositoryImpl(Api(err(404, """{"statusCode":404,"message":"없음"}""")), moshi).consent("x")
        assertEquals(ApiResult.Success(BenefitConsentResult.Closed), closed)
        val bad = BenefitsRepositoryImpl(Api(err(400, """{"statusCode":400,"message":"잘못된 요청"}""")), moshi).consent("x")
        assertTrue(bad is ApiResult.Error)
        assertEquals("잘못된 요청", (bad as ApiResult.Error).message)
    }

    @Test fun unknown_state_is_progress_and_unavailable_without_reason_is_excluded() = runTest {
        val dto = BenefitsDto(
            enabled = true,
            events = listOf(
                BenefitEventDto(code = "a", state = "weird"),
                BenefitEventDto(code = "b", state = "unavailable"),
                BenefitEventDto(code = null, state = "claim"),
            ),
        )
        val r = BenefitsRepositoryImpl(Api(Response.success(BenefitConsentDto()), dto), moshi).benefits() as ApiResult.Success
        assertEquals(listOf("a", "b"), r.data.events.map { it.code })
        assertEquals(BenefitState.PROGRESS, r.data.events[0].state)
        assertEquals(BenefitIneligibleReason.EXCLUDED, r.data.events[1].ineligibleReason)
    }
}
