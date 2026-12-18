package com.muyeon.app.ui.entitlement

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.result.findActivity
import com.muyeon.app.ui.common.MuyeonDialog
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind

/**
 * ★ 2026-12-16 무료 횟수·유료 안내 시트 하나 — 레슨 요청 한도·학원 1:1 안내·공고·레슨 개수·채팅 인원 한도·가입 안내가 모두 이것
 *  (예전 LessonRequestLimitDialog·DirectOnlyDialog·RecruitChatLimitDialog·공고/레슨 한도 팝업을 합침).
 *  무엇을 띄울지는 [PaywallRouter] 가 정한다. 본문은 서버 문구 그대로(없으면 [PaywallSheet.kind] 기본 문구).
 *  연타 방지 — 첫 탭만 받는다(시트가 닫히면 상태도 같이 사라진다).
 */
@Composable
fun PaywallDialog(
    sheet: PaywallSheet,
    onAction: (PaywallAction) -> Unit,
    onDismiss: () -> Unit,
) {
    var handled by remember(sheet) { mutableStateOf(false) }
    val once: (() -> Unit) -> () -> Unit = { action -> { if (!handled) { handled = true; action() } } }
    MuyeonDialog(
        title = stringResource(titleOf(sheet.kind)),
        message = sheet.message ?: stringResource(messageOf(sheet.kind)),
        actions = sheet.actions.mapIndexed { i, a ->
            MuyeonDialogAction(stringResource(labelOf(a)), if (i == 0) MuyeonDialogKind.PRIMARY else MuyeonDialogKind.CANCEL, once { onAction(a) })
        } + MuyeonDialogAction(stringResource(R.string.lrq_action_close), MuyeonDialogKind.CANCEL, once(onDismiss)),
        dismissOnAction = false,
        onDismiss = once(onDismiss),
    )
}

/**
 * 시트 + 버튼 이동을 한 번에 — 화면은 시트 상태만 들고 [onClose] 로 지운다(채팅·이력서·무용수·레슨 작성 화면이 같이 쓴다).
 */
@Composable
fun PaywallHost(sheet: PaywallSheet?, onClose: () -> Unit) {
    if (sheet == null) return
    val context = androidx.compose.ui.platform.LocalContext.current
    PaywallDialog(
        sheet,
        onAction = { a ->
            onClose()
            context.findActivity()?.let { PaywallNavigator.open(it, sheet, a) }
        },
        onDismiss = onClose,
    )
}

private fun titleOf(kind: PaywallKind): Int = when (kind) {
    PaywallKind.DIRECT_ONLY -> R.string.lrq_direct_only_title
    PaywallKind.LESSON_LIMIT -> R.string.lrq_limit_title
    PaywallKind.CHAT_LIMIT -> R.string.paywall_title_chat_limit
    PaywallKind.LESSON_COUNT -> R.string.paywall_title_lesson_count
    PaywallKind.LIMIT -> R.string.paywall_title_limit
    PaywallKind.MEMBERSHIP_ONLY -> R.string.paywall_title_membership_only
    PaywallKind.SIGNUP -> R.string.paywall_title_signup
}

private fun messageOf(kind: PaywallKind): Int = when (kind) {
    PaywallKind.DIRECT_ONLY -> R.string.lrq_direct_only_message
    PaywallKind.LESSON_LIMIT -> R.string.lrq_limit_message_default
    PaywallKind.CHAT_LIMIT -> R.string.paywall_message_chat_limit
    PaywallKind.LESSON_COUNT -> R.string.paywall_message_lesson_count
    PaywallKind.LIMIT, PaywallKind.MEMBERSHIP_ONLY -> R.string.paywall_message_membership
    PaywallKind.SIGNUP -> R.string.paywall_message_signup
}

private fun labelOf(action: PaywallAction): Int = when (action) {
    PaywallAction.TEACHERS -> R.string.paywall_action_teachers
    PaywallAction.MEMBERSHIP -> R.string.paywall_action_membership
    PaywallAction.POST_JOB -> R.string.lrq_action_job
    PaywallAction.POST_SUB -> R.string.lrq_action_sub
    PaywallAction.LESSON_MANAGE -> R.string.paywall_action_lesson_manage
    PaywallAction.SIGNUP -> R.string.paywall_action_signup
}

/**
 * 시트 버튼 → 여는 화면(앱 공통). 부르는 화면은 닫을지만 정한다.
 *  강사 목록 = 홈 강사 모드(웹 /teachers 와 같은 목록) · 멤버십 = 멤버십 화면 · 공고 = 앱 공고 작성(NativeRoutes) · 레슨 관리 · 가입 = 약관 동의부터.
 */
object PaywallNavigator {
    fun open(activity: Activity, sheet: PaywallSheet, action: PaywallAction) {
        when (action) {
            PaywallAction.TEACHERS -> {
                com.muyeon.app.ui.home.HomeModeRequests.request(com.muyeon.app.ui.home.HomeMode.TEACHERS)
                com.muyeon.app.ui.main.MainActivity.openTab(activity, com.muyeon.app.ui.main.MainTab.HOME)
            }
            PaywallAction.MEMBERSHIP -> com.muyeon.app.ui.membership.MembershipActivity.start(activity)
            PaywallAction.POST_JOB -> com.muyeon.app.ui.main.MainActivity.openPath(activity, sheet.jobPath)
            PaywallAction.POST_SUB -> com.muyeon.app.ui.main.MainActivity.openPath(activity, sheet.subPath)
            PaywallAction.LESSON_MANAGE -> com.muyeon.app.ui.lesson.LessonActivity.startManage(activity)
            PaywallAction.SIGNUP -> com.muyeon.app.ui.auth.LoginActivity.startSignup(activity, "/signupTerms")
        }
    }
}
