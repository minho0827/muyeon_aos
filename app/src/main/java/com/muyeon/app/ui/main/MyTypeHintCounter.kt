package com.muyeon.app.ui.main

import android.content.Context
import com.muyeon.domain.model.member.MyTypeHintRules

/**
 * ★ 2026-12-06 MY 말풍선 '○○ 유형도 있어요' — 실행(앱을 켠 번) 기준 처음 3번만 띄운다(웹 · iOS 와 같다).
 *  이 기기에 보인 실행 수를 저장하고, 한 실행 안에서는 처음 보일 때 한 번만 센다.
 */
object MyTypeHintCounter {
    private const val PREFS = "muyeon.myTypeHint"
    private const val KEY = "seenRuns"

    /** 프로세스 동안만 — 이번 실행을 이미 셌는지. */
    @Volatile private var countedThisRun = false

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun allowed(context: Context): Boolean = MyTypeHintRules.allowed(prefs(context).getInt(KEY, 0), countedThisRun)

    fun markShown(context: Context) {
        if (countedThisRun) return
        countedThisRun = true
        val p = prefs(context)
        p.edit().putInt(KEY, p.getInt(KEY, 0) + 1).apply()
    }
}
