package com.muyeon.domain.repository

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.invite.MyInvite

/** ★ 2026-12-09 무용인 친구 초대 — muyeon-backend invites 모듈. */
interface InvitesRepository {
    /** 내 초대 현황(JWT). */
    suspend fun me(): ApiResult<MyInvite>
}
