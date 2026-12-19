package com.muyeon.domain.model.member

/**
 * ★ 2026-12-19 지금 유형으로 할 수 있는 일 — 서버 GET /me/roles · GET /auth/me 의 `capabilities`.
 *
 *   유형 판정은 이 값 한 곳에서 한다(앱은 ActiveRole 이 들고 있다). 화면마다 "강사면 …" 같은 비교를 새로 만들지 않는다.
 *   모든 값은 **지금 유형(X-Active-Type) 기준** 이라, 유형을 바꾸면 [activeType] 이 달라져 옛 값은 쓰지 않는다.
 *
 *   - [lessonProvider]  레슨 운영(AI 레슨 · 내 레슨 관리 · 레슨 만들기) — 강사 · 학원 · 레슨 받는 무용수
 *   - [quoteProvider]   견적 보내기 · 자동 견적
 *   - [teacherProfile]  강사 프로필 미션 대상(강사)
 *   - [dancerProfile]   무용수 프로필 미션 대상(무용수)
 *   - [qnaReward]       Q&A 채택 미션 대상(강사 · 무용수)
 *   - [academyPending]  학원 유형으로 쓰는 중 + 아직 학원 인증 전
 *   - [reviewWriter]    리뷰 쓰기 미션 대상(일반 유형 + 레슨을 받은 적 있음). 일반이 아니거나 레슨을 안 받았으면 false.
 *
 *   옛 서버(값 없음)면 [fallback] — 예전 규칙(레슨 제공 유형 명부 [LessonProviders])으로 되돌아간다.
 */
data class RoleCapabilities(
    val activeType: String,
    val lessonProvider: Boolean,
    val quoteProvider: Boolean,
    val teacherProfile: Boolean,
    val dancerProfile: Boolean,
    val qnaReward: Boolean,
    val academyPending: Boolean,
    val reviewWriter: Boolean,
) {
    /** 이 값이 [type] 유형 것인가 — 화면용 유형(취미·공간 = 일반)으로 비교한다. */
    fun isFor(type: String?): Boolean = ActiveType.visible(activeType) == ActiveType.visible(type)

    companion object {
        /**
         * 서버 값이 없을 때의 판정 — 예전 규칙 그대로.
         *  리뷰 쓰기 · 학원 인증 대기는 서버만 알 수 있어 false(혜택 미션은 서버가 이미 걸러서 보낸다).
         */
        fun fallback(activeType: String?): RoleCapabilities {
            val t = ActiveType.visible(activeType)
            val provider = LessonProviders.canProvide(t)
            return RoleCapabilities(
                activeType = t,
                lessonProvider = provider,
                quoteProvider = provider,
                teacherProfile = t == ActiveType.TEACHER,
                dancerProfile = t == ActiveType.DANCER,
                qnaReward = t == ActiveType.TEACHER || t == ActiveType.DANCER,
                academyPending = false,
                reviewWriter = false,
            )
        }
    }
}
