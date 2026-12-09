package com.muyeon.app.ui.style.feed

import android.content.Context
import com.muyeon.domain.model.style.StyleChip
import com.muyeon.domain.model.style.StyleChipKind
import com.muyeon.domain.model.style.StyleChips
import java.time.Instant

/**
 * ★ 2026-12-09 스타일 위쪽 칸 빨간 점(웹 styleChipDots.js 와 같은 규칙).
 *  칸의 최근 글·이벤트 시각(GET /style/chips latestAt)이 그 칸을 마지막으로 본 시각(기기 저장)보다 뒤면 점.
 *  고른 칸 · 기록 없는 칸은 지금 최근 시각으로 기록만(점 없음) — 처음 들어온 사람에게 점이 한꺼번에 뜨지 않게.
 */
object StyleChipDots {
    data class Result(val dots: Set<String>, val seen: Map<String, String>, val changed: Boolean)

    /** 칸 → 비교할 최근 시각. 전체·인기 = 최근 글, 이벤트 = 최근 이벤트, 그 밖은 null(점 없음). */
    fun latestOf(chip: StyleChip, chips: StyleChips): String? = when (chip.kind) {
        StyleChipKind.LATEST, StyleChipKind.POPULAR -> chips.latestPostAt
        StyleChipKind.EVENT -> chips.latestEventAt
        else -> null
    }

    fun compute(chips: StyleChips, selected: String, seen: Map<String, String>): Result {
        val next = seen.toMutableMap()
        val dots = HashSet<String>()
        var changed = false
        chips.items.forEach { c ->
            val latest = millis(latestOf(c, chips)) ?: return@forEach
            val saw = millis(seen[c.key])
            if (c.key == selected || saw == null) {
                if (saw == null || latest > saw) { next[c.key] = Instant.ofEpochMilli(latest).toString(); changed = true }
                return@forEach
            }
            if (latest > saw) dots.add(c.key)
        }
        return Result(dots, next, changed)
    }

    private fun millis(iso: String?): Long? = iso?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
}

/** 칸을 마지막으로 본 시각 — 기기 저장(서버로 보내지 않는다). 시험에서는 메모리 판으로 바꾼다. */
interface StyleChipSeenStore {
    fun load(): Map<String, String>
    fun save(seen: Map<String, String>)
}

/** SharedPreferences 판([StyleSortPrefs] 와 같은 방식) — 칸 key 마다 한 줄. */
class StyleChipSeenPrefs(context: Context) : StyleChipSeenStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override fun load(): Map<String, String> = prefs.all.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap()

    override fun save(seen: Map<String, String>) {
        prefs.edit().apply { seen.forEach { (k, v) -> putString(k, v) } }.apply()
    }

    private companion object {
        const val PREFS = "style_chip_seen"
    }
}
