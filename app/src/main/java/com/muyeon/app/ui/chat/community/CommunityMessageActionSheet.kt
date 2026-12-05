package com.muyeon.app.ui.chat.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.chat.ChatReactionKeys
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-05 길게 누르기 시트(PACERA ChatMessageActionSheet) — 첫 줄 반응 6개(48 원, 내 반응은 연한 주색 바탕),
 *  선 아래 행동 줄(아이콘 22 · 간격 16 · 글 16 · 높이 52): 답장 · 복사 · 공지로 올리기(방장) · 삭제(내 글, 빨강) · 신고(남의 글).
 *  무엇을 보일지는 [CommunityMessageActions] 가 정한다. 시트를 닫은 뒤에 행동한다(다음 팝업과 겹치지 않게).
 */
sealed interface CommunityMessageAction {
    data class React(val emoji: String) : CommunityMessageAction
    data object Reply : CommunityMessageAction
    data object Copy : CommunityMessageAction
    data object SetNotice : CommunityMessageAction
    data object Delete : CommunityMessageAction
    data object Report : CommunityMessageAction
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityMessageActionSheet(actions: CommunityMessageActions, onDismiss: () -> Unit, onAction: (CommunityMessageAction) -> Unit) {
    val scope = rememberCoroutineScope()
    val sheet = rememberMuyeonSheetState(skipPartiallyExpanded = true)
    val finish: (CommunityMessageAction) -> Unit = { a ->
        scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss(); onAction(a) }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        containerColor = MuyeonColors.surface,
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 8.dp).testTag("community.actionSheet")) {
            if (actions.canReact) {
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 8.dp)) {
                    ChatReactionKeys.ALL.forEach { glyph ->
                        val mine = actions.myReaction == glyph
                        val label = stringResource(R.string.community_action_reaction, glyph)
                        Box(Modifier.weight(1f), Alignment.Center) {
                            Box(
                                Modifier.size(48.dp).clip(CircleShape)
                                    .background(if (mine) MuyeonColors.primary.copy(alpha = 0.15f) else Color.Transparent)
                                    .clickable { finish(CommunityMessageAction.React(glyph)) }
                                    .semantics { contentDescription = label; selected = mine }
                                    .testTag("community.reaction.$glyph"),
                                Alignment.Center,
                            ) { Text(glyph, fontSize = 26.sp) }
                        }
                    }
                }
                HorizontalDivider(color = MuyeonColors.border, modifier = Modifier.padding(vertical = 4.dp))
            }
            Column(Modifier.padding(vertical = 6.dp)) {
                if (actions.canReply) ActionRow(painterResource(R.drawable.ic_chat_reply), stringResource(R.string.community_action_reply), "reply") { finish(CommunityMessageAction.Reply) }
                if (actions.canCopy) ActionRow(painterResource(R.drawable.ic_chat_copy), stringResource(R.string.community_copy), "copy") { finish(CommunityMessageAction.Copy) }
                if (actions.canSetNotice) ActionRow(painterResource(R.drawable.ic_menu_notice), stringResource(R.string.community_set_notice), "notice") { finish(CommunityMessageAction.SetNotice) }
                if (actions.canDelete) {
                    // 삭제 줄 — 1:1 채팅 시트와 같은 휴지통 모양.
                    ActionRow(
                        rememberVectorPainter(Icons.Filled.Delete), stringResource(R.string.community_delete), "delete",
                        tint = MuyeonColors.danger,
                    ) { finish(CommunityMessageAction.Delete) }
                }
                if (actions.canReport) ActionRow(painterResource(R.drawable.ic_chat_report), stringResource(R.string.community_action_report), "report") { finish(CommunityMessageAction.Report) }
            }
        }
    }
}

@Composable
private fun ActionRow(icon: Painter, label: String, tag: String, tint: Color = MuyeonColors.textHead, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(52.dp).clickable(onClick = onClick).padding(horizontal = 20.dp).testTag("community.action.$tag"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Text(label, fontFamily = customFontFamily, fontSize = 16.sp, color = tint)
    }
}
