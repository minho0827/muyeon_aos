package com.muyeon.app.ui.points.welcome

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.gift.GiftGoalObserver
import com.muyeon.app.ui.gift.GiftPopupUiState
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.app.webview.ActiveRole
import org.koin.compose.koinInject

/**
 * ★ 2026-12-20 앱 루트(MainActivity)에 한 번 — 가입 축하 시트. 기프티콘 팝업이 떠 있으면 그 뒤로(겹치지 않게).
 *  친구 초대 팝업([com.muyeon.app.ui.invite.InvitePopupHost])은 이 시트가 닫힌 뒤에 뜬다.
 */
@Composable
fun SignupWelcomeHost(
    onPointsHistory: () -> Unit,
    observer: SignupWelcomeObserver = koinInject(),
    gift: GiftGoalObserver = koinInject(),
) {
    val state by observer.state.collectAsStateWithLifecycle()
    val giftPopup by gift.popup.collectAsStateWithLifecycle()
    if (giftPopup is GiftPopupUiState.Open) return
    val open = state as? SignupWelcomeUiState.Open ?: return
    val context = LocalContext.current
    SignupWelcomeSheet(
        amount = open.amount,
        quoteCost = open.quoteCost.takeIf { SignupWelcome.showsQuoteRow(it, ActiveRole.current(context)) },
        onOk = observer::close,
        onHistory = { observer.close(); onPointsHistory() },
    )
}

/**
 * 주황 동전 P · "첫 가입을 축하드립니다" · "{amount}P 지급" · (강사·무용수) "견적 보내기 · {quoteCost}P" · [확인] / [포인트 내역].
 *  닫기(바깥 · 내려 밀기 · 뒤로) = [확인].
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun SignupWelcomeSheet(amount: Long, quoteCost: Long?, onOk: () -> Unit, onHistory: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onOk,
        sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true),
        containerColor = AppColors.Surface,
        dragHandle = null,
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(Dimensions.gutter)
                .semantics { testTagsAsResourceId = true }.testTag("signupWelcome.sheet"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(painterResource(R.drawable.ic_point_coin), contentDescription = null, modifier = Modifier.padding(top = 8.dp).size(56.dp))
            Text(
                stringResource(R.string.signup_welcome_title),
                style = AppTypography.Title20, color = AppColors.TextHead, modifier = Modifier.padding(top = 14.dp),
            )
            Text(
                stringResource(R.string.signup_welcome_amount, PointsFormat.number(amount)),
                style = AppTypography.Title22, color = MuyeonTone.OR600,
                modifier = Modifier.padding(top = 6.dp).testTag("signupWelcome.amount"),
            )
            // 강사·무용수만 — 시트를 여는 순간 정해져 떠 있는 동안 바뀌지 않는다(나타났다 사라짐 없음).
            if (quoteCost != null) {
                Row(
                    Modifier.padding(top = 18.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(MuyeonTone.OR50)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("signupWelcome.quoteRow"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.signup_welcome_quote), style = AppTypography.Body14, color = MuyeonTone.OR800, modifier = Modifier.weight(1f))
                    Text(
                        stringResource(R.string.signup_welcome_quote_cost, PointsFormat.number(quoteCost)),
                        style = AppTypography.Body14.copy(fontWeight = FontWeight.Bold), color = MuyeonTone.OR700,
                    )
                }
            }
            // ★ 12-20 iOS 처럼 한 줄 두 칸 — 같은 너비 · 높이 52. [확인] = 주황 채움, [포인트 내역] = 옅은 주황 바탕 + 주황 글자.
            Row(Modifier.padding(top = 18.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WelcomeButton(stringResource(R.string.signup_welcome_ok), filled = true, onClick = onOk, modifier = Modifier.weight(1f).testTag("signupWelcome.ok"))
                WelcomeButton(stringResource(R.string.signup_welcome_history), filled = false, onClick = onHistory, modifier = Modifier.weight(1f).testTag("signupWelcome.history"))
            }
        }
    }
}

/** 시트 아래 버튼 한 칸 — 높이 52 · 둥글기 12. 글자는 한 줄(줄지 않음). */
@Composable
private fun WelcomeButton(text: String, filled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.height(52.dp).clip(RoundedCornerShape(12.dp))
            .background(if (filled) MuyeonTone.OR500 else MuyeonTone.OR100)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, style = AppTypography.CardTitle16.copy(fontWeight = FontWeight.Bold),
            color = if (filled) androidx.compose.ui.graphics.Color.White else MuyeonTone.OR700, maxLines = 1,
        )
    }
}
