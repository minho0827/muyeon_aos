package com.muyeon.data.repository

import com.muyeon.data.common.safeApiCall
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.invite.MyInvite
import com.muyeon.domain.repository.InvitesRepository
import com.muyeon.network.api.InvitesApi
import com.squareup.moshi.Moshi

/** ★ 2026-12-09 친구 초대 저장소 — DTO → 앱 모델만(캐시 없음). */
class InvitesRepositoryImpl(
    private val api: InvitesApi,
    private val moshi: Moshi,
) : InvitesRepository {
    override suspend fun me(): ApiResult<MyInvite> =
        safeApiCall(moshi) { api.me() }.map { it.toDomain() }
}
