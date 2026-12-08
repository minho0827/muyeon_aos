package com.muyeon.domain.repository

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.gift.GiftEventStatus
import com.muyeon.domain.model.gift.GiftRequestResult

/** ★ 2026-12-08 스타일탭 오픈 이벤트(좋아요 10개 → 기프티콘). */
interface GiftEventsRepository {
    /** 로그인 회원 상태(JWT). */
    suspend fun styleOpen(): ApiResult<GiftEventStatus>
    /** 로그인 없이 — 비회원은 '진행 중 · 글 없음'. */
    suspend fun styleOpenInfo(): ApiResult<GiftEventStatus>
    /** ★ 2026-12-08 친구 초대 이벤트 정보(로그인 없이) — open 이면 MY '친구 초대' 줄을 보인다. */
    suspend fun friendInviteInfo(): ApiResult<GiftEventStatus>
    /** 400 GIFT_* 코드는 [GiftRequestResult] 로 돌려준다(그 밖 오류만 Error). 두 번 눌러도 서버가 한 번만 처리. */
    suspend fun request(): ApiResult<GiftRequestResult>
    suspend fun popupSeen(): ApiResult<Unit>
}
