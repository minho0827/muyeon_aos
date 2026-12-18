package com.muyeon.app.ui.points

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.muyeon.app.ui.common.NativeHttp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

/**
 * ★ 2026-12-17 기능별 사용 포인트 · 숫자 규칙 — 관리자가 언제든 바꾼다. 앱은 금액을 코드에 두지 않고 GET /points/costs 값만 보인다.
 *   응답 모양: { enabled, version, costs:{ FEATURE: n }, items:[{feature,label,cost}], settings:{ attendance, attendanceStreakDays, streakBonus, drawMin, drawMax, drawMaxMultiplier } }
 *   응답이 없을 때 차례: 마지막으로 받은 값(기기에 저장) → 지금 값([PointCostTable.DEFAULT]).
 *   실제로 빠지는 금액은 서버가 정한다(402 · 응답 charged). 여기 값은 버튼 · 안내 문구용.
 */
data class PointCostTable(
    val version: Long,
    val costs: Map<String, Long>,
    val attendance: Long,
    val streakDays: Int,
    val streakBonus: Int,
    val drawMin: Long,
    val drawMax: Long,
    val drawMaxMultiplier: Int,
    /** ★ 12-18 파워 공고 노출 시간(응답 최상위 powerHours, 없으면 48). */
    val powerHours: Int = 48,
) {
    fun cost(feature: String): Long = costs[feature] ?: DEFAULT.costs[feature] ?: 0L

    companion object {
        const val QUOTE_SEND = "QUOTE_SEND"
        const val LESSON_REQUEST = "LESSON_REQUEST"
        /** 구인 알림 · 조건 넓혀 다시 보내기. */
        const val LESSON_REQUEST_BROADCAST = "LESSON_REQUEST_BROADCAST"
        const val POSTING = "POSTING"
        const val RESUME_VIEW = "RESUME_VIEW"
        const val SUB_DISPATCH = "SUB_DISPATCH"
        const val AI_TEXT = "AI_TEXT"
        const val AI_IMAGE = "AI_IMAGE"
        const val AUTO_QUOTE = "AUTO_QUOTE"
        const val POSTING_BUMP = "POSTING_BUMP"
        const val REMIND = "REMIND"
        /** ★ 12-18 파워 공고 24시간(채용 공고만). */
        const val POSTING_POWER = "POSTING_POWER"

        /** 받은 적이 없을 때만 쓰는 지금 값(서버 point-features.rules · point-config.live 기본값과 같음). */
        val DEFAULT = PointCostTable(
            version = 0,
            costs = mapOf(
                QUOTE_SEND to 200L, LESSON_REQUEST to 200L, LESSON_REQUEST_BROADCAST to 500L, POSTING to 200L,
                RESUME_VIEW to 100L, SUB_DISPATCH to 500L, AI_TEXT to 100L, AI_IMAGE to 200L, AUTO_QUOTE to 200L,
                POSTING_BUMP to 300L, REMIND to 100L, POSTING_POWER to 300L,
            ),
            attendance = 10, streakDays = 3, streakBonus = 2, drawMin = 50, drawMax = 200, drawMaxMultiplier = 5,
        )

        /** 응답 → 표. 모르는 칸은 [base] 값(마지막 받은 값 또는 지금 값). 잘못된 본문은 null. */
        fun parse(text: String, base: PointCostTable = DEFAULT): PointCostTable? = runCatching {
            val o = JSONObject(text)
            val costs = base.costs.toMutableMap()
            o.optJSONObject("costs")?.let { c -> c.keys().forEach { k -> c.optLong(k, -1).takeIf { it >= 0 }?.let { costs[k] = it } } }
            o.optJSONArray("items")?.let { a ->
                for (i in 0 until a.length()) {
                    val it = a.optJSONObject(i) ?: continue
                    val f = it.optString("feature").ifEmpty { null } ?: continue
                    if (o.optJSONObject("costs")?.has(f) != true) it.optLong("cost", -1).takeIf { v -> v >= 0 }?.let { v -> costs[f] = v }
                }
            }
            val s = o.optJSONObject("settings")
            fun l(k: String, d: Long) = s?.optLong(k, -1)?.takeIf { it > 0 } ?: d
            fun n(k: String, d: Int) = s?.optInt(k, -1)?.takeIf { it > 0 } ?: d
            PointCostTable(
                version = o.optLong("version", base.version),
                costs = costs,
                attendance = l("attendance", base.attendance),
                streakDays = n("attendanceStreakDays", base.streakDays),
                streakBonus = n("streakBonus", base.streakBonus),
                drawMin = l("drawMin", base.drawMin),
                drawMax = l("drawMax", base.drawMax),
                drawMaxMultiplier = n("drawMaxMultiplier", base.drawMaxMultiplier),
                powerHours = o.optInt("powerHours", -1).takeIf { it in 1..720 } ?: base.powerHours,
            )
        }.getOrNull()
    }
}

/** 앱 하나에 하나 — 시작할 때 · 앞으로 나올 때 · 포인트 화면이 열릴 때 다시 묻는다(1분 안에는 다시 안 물음). */
object PointCosts {
    private val _state = MutableStateFlow(PointCostTable.DEFAULT)
    val state: StateFlow<PointCostTable> = _state.asStateFlow()
    val now: PointCostTable get() = _state.value
    fun cost(feature: String): Long = _state.value.cost(feature)

    private const val PREFS = "point_costs"
    private const val KEY = "last"
    private const val FRESH_MS = 60_000L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    @Volatile private var app: Context? = null
    @Volatile private var fetchedAt = 0L

    /** 앱 시작 — 저장해 둔 마지막 값을 먼저 쓰고 서버에 묻는다. */
    fun start(context: Context) {
        app = context.applicationContext
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            ?.let { PointCostTable.parse(it) }?.let { _state.value = it }
        refresh()
    }

    fun refresh(force: Boolean = false) {
        val ctx = app ?: return
        scope.launch {
            lock.withLock {
                if (!force && System.currentTimeMillis() - fetchedAt < FRESH_MS) return@withLock
                NativeHttp(ctx).get("/points/costs").onSuccess { text ->
                    val t = PointCostTable.parse(text, _state.value) ?: return@onSuccess
                    _state.value = t
                    fetchedAt = System.currentTimeMillis()
                    ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, text).apply()
                }
            }
        }
    }

    /** 시험 — 저장 값과 받은 시각을 비우고 지금 값으로. */
    fun resetForTest(context: Context) {
        app = context.applicationContext
        fetchedAt = 0L
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        _state.value = PointCostTable.DEFAULT
    }
}

/** 화면에서 — 열릴 때 한 번 새로 묻고, 바뀌면 다시 그린다. */
@Composable
fun rememberPointCosts(): PointCostTable {
    val t by PointCosts.state.collectAsState()
    LaunchedEffect(Unit) { PointCosts.refresh() }
    return t
}
