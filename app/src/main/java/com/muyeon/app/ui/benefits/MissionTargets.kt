package com.muyeon.app.ui.benefits

import com.muyeon.domain.model.points.MissionGo

/**
 * ★ 2026-12-16 미션 [참여] → 열 앱 경로. 서버 go.native(point-missions.rules MISSIONS) 를 앱 경로로 바꾸고, 모르는 이름이면 webPath.
 *   경로는 앱 공용 규칙(NativeRoutes · MainActivity.openPath)으로 연다 — 앱 화면이 있으면 앱 화면, 없으면 웹 창.
 *   External(인스타·유튜브·카카오 채널)은 params.url(없으면 webPath)을 바깥 앱으로.
 */
object MissionTargets {
    /** 스타일 탭 — 혜택 화면은 경로 대신 탭 이동(onStyle)으로 연다. */
    const val STYLE_TAB = "/style"
    /** 스타일 탭 + 올리기 시트 — 앱 경로 규칙(NativeRoutesStyle sheet=1 → 탭 · MainActivity openStyleUpload). */
    const val STYLE_UPLOAD = "/style/write?sheet=1"

    private val NATIVE = mapOf(
        "StyleFeed" to STYLE_TAB,
        // ★ 12-20 스타일 글 올리기 [참여] — 스타일 탭으로 옮기고 스타일 올리기 바닥 시트까지 띄운다(사용자 결정, 12-18 '탭만'을 바꿈).
        "StyleCompose" to STYLE_UPLOAD,
        "LessonTemplates" to "/lessons/create/ai", // ★ 12-18 AI 레슨 화면(꺼짐이면 일반 개설) — 예전엔 일반 개설로 바로 갔다.
        "MyLessons" to "/myLessons",
        "MyLessonsDone" to "/myQuotes",
        "InviteFriends" to "/events/friend-invite",
        "AcademyVerify" to "/verify/academy",
        // ★ 12-17 포인트 계속 모으기 A안 — 무용 질문 · 내 레슨 홍보(앱 화면) · 보낸 견적(견적 성과 돌려받기).
        "DanceQna" to "/benefits/qna",
        "LessonPromo" to "/benefits/promo",
        "MyQuotesSent" to "/myQuotes?tab=sent",
    )

    fun pathOf(go: MissionGo?): String? {
        if (go == null) return null
        when (go.native) {
            "External" -> return go.params["url"] ?: go.webPath
            // 프로필 등록 — 강사·무용수 이력서(앱 화면). 역할 없으면 강사.
            "ProfileEdit" -> return if (go.params["role"] == "DANCER") "/profileResume?as=dancer" else "/profileResume?as=teacher"
            // 링크 공유 — 친구 초대 화면이 공유 시트를 연다.
            "ShareSheet" -> return "/events/friend-invite"
        }
        return NATIVE[go.native] ?: go.webPath
    }

    /** 바깥 앱으로 여는 주소(인스타·유튜브·카카오 채널). */
    fun isExternal(path: String): Boolean = path.startsWith("http://") || path.startsWith("https://")
}
