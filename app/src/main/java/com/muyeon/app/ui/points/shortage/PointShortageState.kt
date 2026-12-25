package com.muyeon.app.ui.points.shortage

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.collect.CollectPointsContract
import com.muyeon.app.ui.benefits.collect.CollectRequest
import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.points.PointShortage
import com.muyeon.domain.model.points.QuickMission

/**
 * ★ 2026-12-16 포인트 부족(402 POINT_INSUFFICIENT) 처리 — 기능 화면(글쓰기 · 보내기)이 하나씩 든다.
 *   [handle] 로 실패를 넘기면 부족일 때만 "모으기 먼저" 시트를 띄우고 true. 화면은 쓰던 내용을 그대로 둔다.
 *   [collect] → 모으기 화면(PointsCollectActivity, 결과 API) → 목표를 채우고 [이동]이면 [onEnough].
 *   시트·모으는 중 상태는 rememberSaveable(화면 회전 · 프로세스 종료 뒤에도 그대로).
 */
@Stable
class PointShortageState internal constructor(shortage: PointShortage?, collecting: Boolean) {
    /** 시트에 띄운 부족 — null 이면 닫힘. */
    var shortage by mutableStateOf(shortage)
        private set

    /** 모으기 화면에 가 있다 — 연타로 두 번 열지 않게. */
    var collecting by mutableStateOf(collecting)
        internal set

    internal var launch: (CollectRequest) -> Unit = {}
    internal var launchBuy: (CollectRequest) -> Unit = {}

    /** 실패가 포인트 부족이면 시트를 띄우고 true. */
    fun handle(e: Throwable): Boolean = show(shortageOf(e))

    fun handle(e: ApiResult.Error): Boolean = show(e.shortage)

    fun show(s: PointShortage?): Boolean {
        if (s == null) return false
        shortage = s
        return true
    }

    fun dismiss() { shortage = null }

    /** [포인트 모으기] — 시트를 닫고 모으기 화면. */
    fun collect(label: String) {
        val s = shortage ?: return
        if (collecting) return
        collecting = true
        shortage = null
        launch(CollectRequest(s.required, label))
    }

    /** ★ 12-17 [포인트 구매] — 시트를 닫고 구매 화면(목표를 채우고 [이동]이면 하던 화면이 이어 함). */
    fun buy(label: String) {
        val s = shortage ?: return
        if (collecting) return
        collecting = true
        shortage = null
        launchBuy(CollectRequest(s.required, label))
    }

    companion object {
        val Saver: Saver<PointShortageState, Any> = Saver(
            save = { st ->
                val s = st.shortage
                arrayListOf<Any?>(
                    st.collecting, s?.feature, s?.required, s?.balance, s?.shortfall,
                    ArrayList(s?.quick.orEmpty().map { arrayListOf(it.code, it.title, it.amount) }),
                    s?.label,
                )
            },
            restore = { v ->
                val l = v as List<*>
                val required = l[2] as? Long
                val quick = (l[5] as? List<*>).orEmpty().mapNotNull { q -> (q as? List<*>)?.let { QuickMission(it[0] as String, it[1] as String, it[2] as Long) } }
                PointShortageState(
                    required?.let { PointShortage(l[1] as String?, it, l[3] as Long, l[4] as Long, quick, l.getOrNull(6) as String?) },
                    l[0] as Boolean,
                )
            },
        )

        /** 앱의 서버 오류 두 갈래(NativeHttp · QuoteApi) 어디서 왔든 402 본문. */
        fun shortageOf(e: Throwable?): PointShortage? = when (e) {
            is ApiMessageError -> e.shortage
            is com.muyeon.app.ui.quote.ApiMessageException -> e.shortage
            else -> null
        }

        /** 서버 기능 코드 → 하던 일 이름. 모르는 코드는 화면이 준 이름. */
        /** 서버 기능 코드(point-features.rules POINT_FEATURES) → 하던 일 이름. 모르는 코드는 null(서버 label · 화면 이름). */
        @StringRes
        fun featureLabel(feature: String?): Int? = when (feature) {
            "QUOTE_SEND" -> R.string.points_feature_quote
            "LESSON_REQUEST" -> R.string.points_feature_lesson_request
            "LESSON_REQUEST_BROADCAST" -> R.string.points_feature_job_alert
            "POSTING" -> R.string.points_feature_posting
            "POSTING_BUMP" -> R.string.points_feature_bump
            "POSTING_POWER" -> R.string.power_feature_label
            "RESUME_VIEW" -> R.string.points_feature_resume_view
            "SUB_DISPATCH" -> R.string.points_feature_sub_urgent
            "AI_TEXT" -> R.string.points_feature_ai_text
            "AI_IMAGE" -> R.string.points_feature_ai_image
            "AI_JOB_POSTING" -> R.string.posting_ai_feature_job
            "AI_JOB_IMAGE" -> R.string.ai_image_feature
            "AI_SUB_POSTING" -> R.string.posting_ai_feature_sub
            "BEET_SNACK" -> R.string.points_feature_beet_snack
            "AUTO_QUOTE" -> R.string.points_feature_auto_quote
            "REMIND" -> R.string.points_feature_realert
            "PROPOSAL", "RECRUIT_OFFER" -> R.string.points_feature_proposal
            else -> null
        }
    }
}

/** @param onEnough 목표를 채우고 [이동]으로 돌아왔다 — 화면은 쓰던 내용 그대로(필요하면 다시 보내기 버튼을 살린다). */
@Composable
fun rememberPointShortage(onEnough: () -> Unit = {}): PointShortageState {
    val state = rememberSaveable(saver = PointShortageState.Saver) { PointShortageState(null, false) }
    val enough by rememberUpdatedState(onEnough)
    val launcher = rememberLauncherForActivityResult(CollectPointsContract()) { ok ->
        state.collecting = false
        if (ok) enough()
    }
    state.launch = { launcher.launch(it) }
    val buyLauncher = rememberLauncherForActivityResult(com.muyeon.app.ui.points.purchase.PurchasePointsContract()) { ok ->
        state.collecting = false
        if (ok) enough()
    }
    state.launchBuy = { buyLauncher.launch(it) }
    return state
}
