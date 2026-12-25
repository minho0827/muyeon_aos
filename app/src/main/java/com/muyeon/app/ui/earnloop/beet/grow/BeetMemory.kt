package com.muyeon.app.ui.earnloop.beet.grow

import android.content.Context
import androidx.core.content.edit

/** 언제 마지막으로 비트를 만났나(날짜, KST) — 반가움 · 사랑이 하루 한 번만 나오게. 이 기기에만 둔다. */
interface BeetMemory {
    var metDay: String?
    var loveDay: String?

    /** 기억하지 않는 것(시험 · 기본값). */
    class Brief(override var metDay: String? = null, override var loveDay: String? = null) : BeetMemory
}

class BeetMemoryPrefs(context: Context) : BeetMemory {
    private val prefs = context.getSharedPreferences("beet_grow", Context.MODE_PRIVATE)
    override var metDay: String?
        get() = prefs.getString("met", null)
        set(v) = prefs.edit { putString("met", v) }
    override var loveDay: String?
        get() = prefs.getString("love", null)
        set(v) = prefs.edit { putString("love", v) }
}
