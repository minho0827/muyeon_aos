package com.muyeon.app.ui.ailesson

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonDialog
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind
import com.muyeon.app.ui.resume.ResumeActivity
import com.muyeon.app.webview.ActiveRole

/**
 * ★ 2026-12-18 AI 레슨은 내 프로필 정보를 불러와 초안을 만든다 — 강사·무용수 프로필을 등록한 회원만.
 *   GET /lesson-templates 의 profileReady 가 false(또는 없음)면 템플릿 대신 이 팝업. [직접 쓰기]는 막지 않는다.
 *   [프로필 등록] = 미션 ProfileEdit 과 같은 길(/profileResume?as=teacher|dancer → 이력서 목록).
 */
object AiProfileGate {
    /** 보유 유형이 무용수뿐이면 dancer, 아니면 teacher. 보유 유형을 아직 모르면 지금 유형으로 판단. */
    fun resumeMode(held: List<String>?, active: String?): String {
        val types = held?.takeIf { it.isNotEmpty() } ?: listOfNotNull(active)
        // ★ 2026-12-19 유형 문자열 대신 ActiveType 상수(대소문자 무관).
        return if (types.isNotEmpty() && types.all { it.trim().uppercase() == com.muyeon.domain.model.member.ActiveType.DANCER }) "dancer" else "teacher"
    }

    fun openProfile(context: Context) {
        ResumeActivity.startList(context, resumeMode(ActiveRole.heldTypes(), ActiveRole.current(context)))
    }
}

/** 등록 안내 팝업(앱 공통 MuyeonDialog) — 바깥·뒤로 = 닫기. */
@Composable
fun AiProfileGateScreen(onClose: () -> Unit, onProfile: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.White).testTag("ai.profileGate"))
    MuyeonDialog(
        title = stringResource(R.string.ai_lesson_profile_gate_title),
        message = stringResource(R.string.ai_lesson_profile_gate_message),
        actions = listOf(
            MuyeonDialogAction(stringResource(R.string.ai_lesson_profile_gate_register), MuyeonDialogKind.PRIMARY, onProfile),
            MuyeonDialogAction(stringResource(R.string.ai_lesson_close), MuyeonDialogKind.CANCEL, onClose),
        ),
        // 버튼은 각자 동작만(닫기 먼저 돌면 화면이 닫힌 뒤 이동한다). 바깥 누름·뒤로 = 닫기.
        dismissOnAction = false,
        onDismiss = onClose,
    )
}
