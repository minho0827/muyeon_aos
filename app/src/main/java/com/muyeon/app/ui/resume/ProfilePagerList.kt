package com.muyeon.app.ui.resume

import android.content.Context

/** 넘기기 한 장 — 강사 id · 이름(이름 알약용). */
data class ProfilePage(val userId: Int, val name: String)

/**
 * ★ 2026-12-19 프로필 옆으로 넘기기(A) — 들어온 목록 순서를 프로필 화면에 넘겨 주는 자리.
 *   목록이 프로필을 열기 직전 [offer] 로 맡기고, 프로필 화면이 [take] 로 한 번 가져간다(3초 넘으면 버림 — 다른 길로 연 프로필에 붙지 않게).
 *   채팅 · 알림 · 링크로 한 명만 열면 맡긴 목록이 없어 넘기기 없음. "3 / 24" 번호는 없다.
 */
object ProfilePagerList {
    private var pending: Triple<List<ProfilePage>, Int, Long>? = null

    /** 돌아갈 때 목록이 맞출 마지막에 본 강사. */
    @Volatile var lastViewed: Int? = null

    fun offer(pages: List<ProfilePage>, startUserId: Int) {
        pending = if (pages.size > 1 && pages.any { it.userId == startUserId }) Triple(pages.distinctBy { it.userId }, startUserId, System.currentTimeMillis()) else null
    }

    fun take(userId: Int, now: Long = System.currentTimeMillis()): List<ProfilePage>? {
        val p = pending ?: return null
        pending = null
        if (p.second != userId || now - p.third > 3_000) return null
        return p.first
    }
}

/** 처음 들어올 때 살짝 보여 주기 — 기기 기록(profile_peek_count · profile_swiped). iOS 와 같은 키. */
object ProfilePeekRules {
    const val MAX_PEEKS = 1 // ★ 12-19 사용자: 최초 한 번만

    /** 보여 줄까 — 직접 넘긴 적 없음 · 3번 미만 · 다음 장이 있음 · 시트 없음. */
    fun shouldPeek(peekCount: Int, swiped: Boolean, pages: Int, index: Int): Boolean =
        !swiped && peekCount < MAX_PEEKS && pages > 1 && index < pages - 1

    private fun p(c: Context) = c.getSharedPreferences("muyeon.profilePager", Context.MODE_PRIVATE)
    fun count(c: Context) = p(c).getInt("profile_peek_count", 0)
    fun addCount(c: Context) = p(c).edit().putInt("profile_peek_count", count(c) + 1).apply()
    fun swiped(c: Context) = p(c).getBoolean("profile_swiped", false)
    fun setSwiped(c: Context) = p(c).edit().putBoolean("profile_swiped", true).apply()
}
