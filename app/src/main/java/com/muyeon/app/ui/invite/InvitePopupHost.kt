package com.muyeon.app.ui.invite

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.ui.gift.GiftGoalObserver
import com.muyeon.app.ui.gift.GiftPopupUiState
import com.muyeon.app.ui.my.components.FRIEND_INVITE_PATH
import org.koin.compose.koinInject

/**
 * ★ 2026-12-09 앱 루트(MainActivity)에 한 번 — 친구 초대 팝업을 어느 화면 위에든 그린다.
 *   스타일탭 기프티콘 팝업(GiftGoal)이 떠 있으면 그리지 않고 기다린다 — 그 팝업이 닫히면 이어서 뜬다(겹치지 않게).
 *   ★ 12-20 가입 축하 시트(SignupWelcomeHost)가 떠 있어도 기다린다.
 *   [친구 부르기] → MY '친구 초대' 줄과 같은 곳(내 초대 현황 웹 화면 [FRIEND_INVITE_PATH]).
 */
@Composable
fun InvitePopupHost(
    onOpenPath: (String) -> Unit,
    observer: InvitePopupObserver = koinInject(),
    gift: GiftGoalObserver = koinInject(),
    welcome: com.muyeon.app.ui.points.welcome.SignupWelcomeObserver = koinInject(),
) {
    val popup by observer.popup.collectAsStateWithLifecycle()
    val giftPopup by gift.popup.collectAsStateWithLifecycle()
    val welcomeSheet by welcome.state.collectAsStateWithLifecycle()
    if (giftPopup is GiftPopupUiState.Open) return
    // ★ 2026-12-20 가입 축하 시트가 먼저 — 닫히면 이어서.
    if (welcomeSheet is com.muyeon.app.ui.points.welcome.SignupWelcomeUiState.Open) return
    when (val p = popup) {
        InvitePopupUiState.Hidden -> Unit
        is InvitePopupUiState.Open -> InvitePopupDialog(
            p,
            onClose = observer::close,
            onInvite = { if (observer.takeInvite()) onOpenPath(FRIEND_INVITE_PATH) },
            onNeverShow = observer::neverShowAgain,
        )
    }
}
