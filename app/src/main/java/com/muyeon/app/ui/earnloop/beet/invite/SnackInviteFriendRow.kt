package com.muyeon.app.ui.earnloop.beet.invite

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.earnloop.SnackInvites
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 초대한 친구 한 줄 — 이름 첫 글자 · 이름 · 가입한 날 · 어디까지 왔나. */
@Composable
internal fun SnackInviteFriendRow(f: SnackInvites.Friend) = Row(
    Modifier.fillMaxWidth().padding(vertical = 10.dp).testTag("snackInvite.friend"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
) {
    val name = f.name.ifBlank { stringResource(R.string.snack_invite_member) }
    val day = remember(f.joinedAt) { joinedDay(f.joinedAt) }
    Box(Modifier.size(32.dp).background(MuyeonTone.OR100, CircleShape), contentAlignment = Alignment.Center) { Text(name.take(name.offsetByCodePoints(0, 1)), style = AppTypography.Badge12, color = MuyeonTone.OR800) }
    Column(Modifier.weight(1f)) {
        Text(name, style = AppTypography.Body15, color = AppColors.TextHead, maxLines = 1, overflow = TextOverflow.Ellipsis)
        day?.let { Text(stringResource(R.string.snack_invite_joined, it.monthValue, it.dayOfMonth), style = AppTypography.Sub13, color = AppColors.TextSub) }
    }
    SnackInviteChip(FriendLook.valueOf(f.state.name))
}

private enum class FriendLook(@StringRes val text: Int, val back: Color, val ink: Color) {
    DONE(R.string.snack_invite_done, MuyeonTone.OR700, AppColors.Surface),
    WAITING(R.string.snack_invite_waiting, MuyeonTone.OR100, MuyeonTone.OR800),
    EXCLUDED(R.string.snack_invite_excluded, AppColors.SurfaceMuted, AppColors.TextSub),
}

@Composable
private fun SnackInviteChip(look: FriendLook) = Text(
    stringResource(look.text), style = AppTypography.Badge12, color = look.ink, textAlign = TextAlign.Center, maxLines = 1,
    modifier = Modifier.background(look.back, CircleShape).widthIn(min = 64.dp).padding(horizontal = Dimensions.spacingS, vertical = 4.dp).testTag("snackInvite.state"),
)

internal fun joinedDay(iso: String?): LocalDate? = iso?.let { runCatching { Instant.parse(it).atZone(ZoneId.of("Asia/Seoul")).toLocalDate() }.getOrNull() }
