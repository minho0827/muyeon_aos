package com.muyeon.domain.model.style

import com.muyeon.domain.model.home.TabUpdateDot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * ★ 2026-12-06 하단 [스타일] 칸 새 글 점 — `GET /style/has-new?since=` 결과.
 *   [latestAt] = 내가 볼 수 있는 가장 최근 공개 글 시각(내 글·차단·테스트 계정·정지·탈퇴 회원 글은 서버가 뺀다). 없으면 null.
 *   [hasNew] = latestAt 이 since 보다 늦은가. since 가 없거나 깨지면 false.
 */
data class StyleHasNew(val hasNew: Boolean, val latestAt: String?)

/** 점 규칙 — 순수 함수(단위 시험용). 공연 칸 점(TabUpdateDot)과 같은 모양. */
object StyleNewDotRules {
    /** 점을 켤지 · 마지막으로 본 시각을 무엇으로 저장할지(null = 그대로). */
    data class Decision(val dot: Boolean, val saveSeen: String?)

    /** 계정마다 따로(로그아웃 상태는 한 키를 같이 쓴다). */
    fun seenKey(userKey: String?): String = KEY_PREFIX + (userKey?.takeIf { it.isNotBlank() } ?: GUEST)

    /**
     * 앱이 앞으로 옴·실시간 새 글 뒤 확인.
     * @param result 서버 답(실패·옛 서버 404 = null)
     * @param lastSeen 기기에 저장한 마지막으로 본 시각(처음 = null)
     * @param onTab 지금 스타일 탭을 보고 있음
     * @param now 지금 시각(ISO) — 최신 글이 없을 때 '본 시각'으로 쓴다
     */
    fun decide(result: StyleHasNew?, lastSeen: String?, onTab: Boolean, now: String): Decision {
        val seen = lastSeen?.let(TabUpdateDot::millis)
        // 처음(저장값 없음·깨짐) — 지금 것을 본 것으로 두고 점은 안 켠다(설치 직후 점 없음).
        if (seen == null) return Decision(false, seenValue(result?.latestAt, null, now))
        if (result == null) return Decision(false, null)
        // 보고 있으면 본 것으로 저장만.
        if (onTab) return Decision(false, seenValue(result.latestAt, lastSeen, now))
        return Decision(result.hasNew, null)
    }

    /**
     * 스타일 탭을 봤다 — 그때의 latestAt(없으면 지금 시각)을 본 것으로. 저장값보다 앞이면 그대로 둔다(되돌리지 않는다).
     * @return 저장할 값. null = 그대로.
     */
    fun seenValue(latestAt: String?, lastSeen: String?, now: String): String? {
        val candidate = latestAt?.takeIf { TabUpdateDot.millis(it) != null } ?: now
        val c = TabUpdateDot.millis(candidate) ?: return null
        val s = lastSeen?.let(TabUpdateDot::millis) ?: return candidate
        return if (c > s) candidate else null
    }

    /** 지금 시각 ISO(UTC, 밀리초). minSdk 24 라 java.time 대신 SimpleDateFormat. */
    fun iso(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(millis))

    const val KEY_PREFIX = "style.newDot.lastSeen."
    private const val GUEST = "guest"
}
