package com.muyeon.app.ui.quote.draft

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonDialog
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind

/**
 * ★ 2026-12-19 마법사를 새로 열었는데 서버에 쓰던 레슨 요청이 있다 — 기존 공용 팝업(MuyeonDialog).
 *   문구는 사용자 문구(알림 본문과 같음), 버튼은 iOS 와 같이 AI 도우미 이어서 작성 팝업 이름([이어서 작성하기] · [새로 작성하기]).
 *   둘 중 하나를 골라야 문진으로 간다(바깥 눌러 닫기 없음).
 */
@Composable
fun QuoteDraftResumeDialog(onResume: () -> Unit, onNew: () -> Unit) {
    MuyeonDialog(
        title = stringResource(R.string.quote_draft_resume_title),
        message = stringResource(R.string.quote_draft_resume_message),
        actions = listOf(
            MuyeonDialogAction(stringResource(R.string.quote_draft_resume_continue), MuyeonDialogKind.PRIMARY, onResume),
            MuyeonDialogAction(stringResource(R.string.quote_draft_resume_new), MuyeonDialogKind.CANCEL, onNew),
        ),
        force = true,
        onDismiss = {},
    )
}
