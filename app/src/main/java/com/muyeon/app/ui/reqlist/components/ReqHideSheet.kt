package com.muyeon.app.ui.reqlist.components

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.reqlist.ReqLabels
import com.muyeon.app.ui.components.SheetAction
import com.muyeon.app.ui.components.SheetButton
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.reqlist.ReqHideMode
import com.muyeon.domain.model.reqlist.ReqListItem


/**
 * ★ 2026-12-18 숨기기 작은 시트(시안 rl-hsh) — [이 요청만 숨기기] [이 회원(학원) 요청 모두 숨기기 · 앞으로 올리는 것도] [취소].
 *   회원 정보는 적지 않는다. 비회원 요청이면 회원 숨기기는 흐리게(누를 수 없음 · 서버 400 GUEST_REQUESTER).
 */
@Composable
fun ReqHideSheet(item: ReqListItem, canHideRequester: Boolean, onPick: (ReqHideMode) -> Unit, onCancel: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(SheetShape).background(AppColors.Surface)
            .clickable(remember { MutableInteractionSource() }, indication = null) { }
            .navigationBarsPadding()
            .padding(start = Dimensions.gutter, end = Dimensions.gutter, top = 6.dp, bottom = Dimensions.spacingL)
            .testTag("reqlist.hideSheet"),
    ) {
        // iOS ReqHidePanel 숫자 — 손잡이 36×5(위 6 · 아래 14) · 제목 18 · 안내 위 6 아래 16.
        Box(Modifier.fillMaxWidth().padding(bottom = 14.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(36.dp, 5.dp).clip(RoundedCornerShape(2.5.dp)).background(AppColors.DividerStrong))
        }
        Text(stringResource(R.string.reqlist_hide_title), style = AppTypography.Title18, color = AppColors.TextHead)
        Text(stringResource(R.string.reqlist_hide_sub), style = AppTypography.Sub13, color = AppColors.TextSub, modifier = Modifier.padding(top = 6.dp, bottom = Dimensions.spacingL))
        Option(
            R.drawable.ic_req_eye_off, stringResource(R.string.reqlist_hide_one),
            "${ReqLabels.category(item)} · ${ReqLabels.title(item)}", enabled = true, tag = "reqlist.hide.one",
        ) { onPick(ReqHideMode.QUOTE) }
        Option(
            R.drawable.ic_req_person,
            stringResource(if (item.isAcademy) R.string.reqlist_hide_academy else R.string.reqlist_hide_member),
            stringResource(
                when {
                    !canHideRequester -> R.string.reqlist_hide_guest_sub
                    item.isAcademy -> R.string.reqlist_hide_academy_sub
                    else -> R.string.reqlist_hide_member_sub
                },
            ),
            enabled = canHideRequester, tag = "reqlist.hide.member",
        ) { onPick(ReqHideMode.REQUESTER) }
        SheetButton(SheetAction(stringResource(R.string.reqlist_cancel), false, onCancel), Modifier.padding(top = 4.dp).fillMaxWidth().testTag("reqlist.hide.cancel"))
    }
}

@Composable
private fun Option(icon: Int, title: String, sub: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.padding(bottom = 8.dp).fillMaxWidth().height(60.dp)
            .fadeAlpha(if (enabled) 1f else .35f)
            .clip(RoundedCornerShape(10.dp)).border(1.dp, AppColors.ChipBorder, RoundedCornerShape(10.dp)).background(AppColors.Surface)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 14.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(AppColors.SurfaceMuted), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), null, tint = Color.Unspecified, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = AppTypography.Body14SemiBold, color = AppColors.TextHead, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = AppTypography.Caption12, color = AppColors.TextSub, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
    }
}
