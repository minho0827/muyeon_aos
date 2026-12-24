package com.muyeon.app.ui.bitconsult

import android.content.Context

/** 방에 처음 들어왔는지 — 비트 등장은 방마다 한 번뿐이다. */
interface ConsultVisits {
    /** 처음이면 true. 물어본 뒤에는 늘 false. */
    fun firstVisit(roomId: Int): Boolean
}

class PrefConsultVisits(context: Context) : ConsultVisits {
    private val prefs = context.applicationContext.getSharedPreferences("muyeon.bitConsult", Context.MODE_PRIVATE)

    override fun firstVisit(roomId: Int): Boolean {
        val key = "arrived.$roomId"
        if (prefs.getBoolean(key, false)) return false
        prefs.edit().putBoolean(key, true).apply()
        return true
    }
}
