package com.muyeon.app.ui.points.reward

import org.json.JSONObject

/**
 * ★ 2026-12-16 저장 응답의 포인트 적립 { points, code, waitingUntil? } — 0P 이하면 없는 것으로.
 *   waitingUntil 이 있으면 아직 안 들어온 적립(무용수 프로필 = 공개 7일 유지 뒤) — 동전 움직임 없이 '적립 예정'으로 보인다.
 */
data class PointReward(val points: Long, val code: String?, val waitingUntil: String? = null) {
    val waiting: Boolean get() = !waitingUntil.isNullOrBlank()

    companion object {
        fun from(o: JSONObject?): PointReward? {
            if (o == null) return null
            val p = if (o.has("points") && !o.isNull("points")) o.optLong("points", 0) else 0
            if (p <= 0) return null
            fun str(k: String) = if (o.isNull(k)) null else o.optString(k).takeIf { it.isNotBlank() && it != "null" }
            return PointReward(p, str("code"), str("waitingUntil"))
        }
    }
}

/** 팝업이 떠 있는 동안 화면이 다시 만들어져도 남게. */
val PointRewardSaver = androidx.compose.runtime.saveable.Saver<PointReward?, ArrayList<Any?>>(
    save = { r -> r?.let { arrayListOf(it.points, it.code, it.waitingUntil) } ?: arrayListOf() },
    restore = { l -> if (l.isEmpty()) null else PointReward(l[0] as Long, l[1] as String?, l.getOrNull(2) as String?) },
)
