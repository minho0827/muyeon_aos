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
