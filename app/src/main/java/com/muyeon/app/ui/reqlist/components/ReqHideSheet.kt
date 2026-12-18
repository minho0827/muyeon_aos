package com.muyeon.app.ui.reqlist.components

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
import com.muyeon.app.ui.reqlist.reqStyle
import com.muyeon.domain.model.reqlist.ReqHideMode
import com.muyeon.domain.model.reqlist.ReqListItem

private val Muted = Color(0xFF8E7F75)

/**
 * ★ 2026-12-18 숨기기 작은 시트(시안 rl-hsh) — [이 요청만 숨기기] [이 회원(학원) 요청 모두 숨기기 · 앞으로 올리는 것도] [취소].
 *   회원 정보는 적지 않는다. 비회원 요청이면 회원 숨기기는 흐리게(누를 수 없음 · 서버 400 GUEST_REQUESTER).
 */
@Composable
fun ReqHideSheet(item: ReqListItem, canHideRequester: Boolean, onPick: (ReqHideMode) -> Unit, onCancel: () -> Unit) {
    Column(
        Modifier.padding(8.dp).navigationBarsPadding().fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp)).background(Color.White)
            .clickable(remember { MutableInteractionSource() }, indication = null) { }
            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 16.dp)
            .testTag("reqlist.hideSheet"),
    ) {
        Box(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(36.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFFE5DCD5)))
        }
        Text(stringResource(R.string.reqlist_hide_title), style = reqStyle(16f, 800, Color(0xFF101116)), modifier = Modifier.padding(top = 2.dp))
        Text(stringResource(R.string.reqlist_hide_sub), style = reqStyle(12f, 500, Muted), modifier = Modifier.padding(top = 2.dp, bottom = 12.dp))
        Option(
            R.drawable.ic_req_eye_off, stringResource(R.string.reqlist_hide_one),
            "${ReqLabels.category(item)} · ${ReqLabels.title(item)}", enabled = true, tag = "reqlist.hide.one",
        ) { onPick(ReqHideMode.QUOTE) }
        Option(
            R.drawable.ic_req_person,
            stringResource(if (item.isAcademy) R.string.reqlist_hide_academy else R.string.reqlist_hide_member),
            stringResource(if (canHideRequester) R.string.reqlist_hide_member_sub else R.string.reqlist_hide_guest_sub),
            enabled = canHideRequester, tag = "reqlist.hide.member",
        ) { onPick(ReqHideMode.REQUESTER) }
        Box(
            Modifier.padding(top = 2.dp).fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFF4EFEB))
                .clickable(onClick = onCancel).testTag("reqlist.hide.cancel"),
            contentAlignment = Alignment.Center,
        ) { Text(stringResource(R.string.reqlist_cancel), style = reqStyle(14f, 800, Color(0xFF3A2A22), 1f)) }
    }
}

@Composable
private fun Option(icon: Int, title: String, sub: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.padding(bottom = 8.dp).fillMaxWidth().height(58.dp)
            .alpha(if (enabled) 1f else .35f)
            .clip(RoundedCornerShape(14.dp)).border(1.dp, Color(0xFFEFE6DF), RoundedCornerShape(14.dp)).background(Color.White)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 14.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFFFF1E6)), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), null, tint = Color.Unspecified, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = reqStyle(13.5f, 800, Color(0xFF101116)), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = reqStyle(11.5f, 500, Muted), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 1.dp))
        }
    }
}
