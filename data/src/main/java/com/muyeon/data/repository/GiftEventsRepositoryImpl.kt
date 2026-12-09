package com.muyeon.data.repository

import com.muyeon.data.common.safeApiCall
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.gift.GiftEventStatus
import com.muyeon.domain.model.gift.GiftRequestResult
import com.muyeon.domain.repository.GiftEventsRepository
import com.muyeon.network.api.GiftEventsApi
import com.squareup.moshi.Moshi

/** ★ 2026-12-08 스타일탭 오픈 이벤트 저장소 — DTO → 앱 모델만(캐시 없음). */
class GiftEventsRepositoryImpl(
    private val api: GiftEventsApi,
    private val moshi: Moshi,
) : GiftEventsRepository {
    override suspend fun styleOpen(): ApiResult<GiftEventStatus> =
        safeApiCall(moshi) { api.styleOpen() }.map { it.toDomain() }

    override suspend fun styleOpenInfo(): ApiResult<GiftEventStatus> =
        safeApiCall(moshi) { api.styleOpenInfo() }.map { it.toDomain() }

    override suspend fun friendInviteInfo(): ApiResult<GiftEventStatus> =
        safeApiCall(moshi) { api.friendInviteInfo() }.map { it.toDomain() }

    override suspend fun request(): ApiResult<GiftRequestResult> =
        when (val r = safeApiCall(moshi) { api.request() }) {
            is ApiResult.Success -> ApiResult.Success(GiftRequestResult.Requested)
            is ApiResult.Error -> requestError(r)
        }

    override suspend fun popupSeen(): ApiResult<Unit> =
        safeApiCall(moshi) { api.popupSeen() }.map { }

    override suspend fun cards(): ApiResult<List<com.muyeon.domain.model.gift.GiftEventCard>> =
        safeApiCall(moshi) { api.list() }.map { it.toDomain() }

    companion object {
        const val CODE_NOT_REACHED = "GIFT_NOT_REACHED"
        const val CODE_PHONE_REQUIRED = "GIFT_PHONE_REQUIRED"
        const val CODE_CLOSED = "GIFT_EVENT_CLOSED"

        /** 400 GIFT_* → 결과, 그 밖은 오류 그대로. */
        fun requestError(e: ApiResult.Error): ApiResult<GiftRequestResult> = when (e.code) {
            CODE_PHONE_REQUIRED -> ApiResult.Success(GiftRequestResult.PhoneRequired)
            CODE_NOT_REACHED -> ApiResult.Success(GiftRequestResult.NotReached)
            CODE_CLOSED -> ApiResult.Success(GiftRequestResult.Closed)
            else -> e
        }
    }
}
