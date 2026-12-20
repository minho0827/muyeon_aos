package com.muyeon.app.ui.chat.community

import com.muyeon.app.ui.common.fadeAlpha

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors

/**
 * ★ 2026-12-05 PACERA 서랍(ChatRoomInfoSheet) 카드들 — 치수는 PACERA 그대로, 색·글꼴·아이콘만 무용연.
 *  위 아이콘 줄(좌우 12·위아래 8·원 42) · 방 머리(표지 72) · 카드(흰 바탕 모서리 16) 줄 = 아이콘 22 · 간격 14 · 글 16 · 꺾쇠.
 */

/** PACERA 서랍 고정색 — 사진·투표 초록, 링크·공지 파랑, 방장 분홍. */
private object DrawerPalette {
    val green = Color(0xFF34C759)
    val blue = Color(0xFF0A84FF)
    val ownerPink = Color(0xFFE91E63)
}

private val CardShape = RoundedCornerShape(16.dp)

@Composable
fun DrawerHeaderBar(muted: Boolean, amOwner: Boolean, enabled: Boolean, onClose: () -> Unit, onMute: () -> Unit, onEdit: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DrawerCircleButton(R.drawable.ic_web_close, stringResource(R.string.common_close), true, "community.drawer.back", onClose)
        Spacer(Modifier.weight(1f))
        DrawerCircleButton(
            if (muted) R.drawable.ic_chat_bell_off else R.drawable.ic_chat_bell,
            stringResource(if (muted) R.string.community_unmute else R.string.community_mute),
            enabled, "community.drawer.mute", onMute,
        )
        if (amOwner) DrawerCircleButton(R.drawable.ic_edit, stringResource(R.string.community_edit_title), enabled, "community.drawer.edit", onEdit)
    }
}

@Composable
private fun DrawerCircleButton(@DrawableRes icon: Int, label: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).clip(CircleShape).background(MuyeonColors.surface).clickable(enabled = enabled, onClick = onClick).testTag(tag),
        Alignment.Center,
    ) {
        Icon(painterResource(icon), label, tint = MuyeonColors.textHead, modifier = Modifier.size(20.dp))
    }
}

/** 방 머리 — 표지 72 → 10 → 이름 20 Bold → 주제·입장 방식 · 인원 12 → 소개. */
@Composable
fun DrawerRoomHeader(room: CommunityRoomState) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        CommunityRoomCover(room.name, room.topic, room.coverUrl, 72.dp)
        Spacer(Modifier.height(8.dp))
        Text(
            room.name, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MuyeonColors.textHead,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Text(
            stringResource(room.topic.title) + " · " + stringResource(room.entryMode.title) + " · " +
                stringResource(R.string.community_drawer_count, room.memberCount, room.maxMembers),
            fontFamily = customFontFamily, fontSize = 12.sp, color = MuyeonColors.textSub, textAlign = TextAlign.Center,
        )
        room.intro?.takeIf { it.isNotBlank() }?.let {
            Text(
                it, fontFamily = customFontFamily, fontSize = 13.sp, color = MuyeonColors.textSub, textAlign = TextAlign.Center,
                maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

/** 카드 1 — 사진(최근 4장 썸네일) · 링크 · 투표 · 공지(없으면 흐리게). */
@Composable
fun DrawerContentCard(
    photos: List<CommunityPhoto>,
    notice: CommunityMessage?,
    onPhotos: () -> Unit,
    onLinks: () -> Unit,
    onPolls: () -> Unit,
    onNotice: () -> Unit,
) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().clip(CardShape).background(MuyeonColors.surface).padding(vertical = 4.dp)) {
        DrawerCardRow(R.drawable.ic_chat_photos, DrawerPalette.green, stringResource(R.string.community_drawer_photos), null, true, "community.drawer.photos", onPhotos)
        if (photos.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                photos.take(4).forEach { p ->
                    CommunityPhotoCell(p.url, Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)).testTag("community.drawer.thumb")) {
                        openCommunityViewer(context, p.messageUrls, p.indexInMessage)
                    }
                }
            }
        }
        DrawerCardRow(R.drawable.ic_chat_link, DrawerPalette.blue, stringResource(R.string.community_drawer_links), null, true, "community.drawer.links", onLinks)
        DrawerCardRow(R.drawable.ic_chat_poll, DrawerPalette.green, stringResource(R.string.community_drawer_polls), null, true, "community.drawer.polls", onPolls)
        DrawerCardRow(
            R.drawable.ic_menu_notice, DrawerPalette.blue, stringResource(R.string.community_drawer_notice),
            notice?.content?.takeIf { it.isNotBlank() } ?: stringResource(R.string.community_drawer_notice_none),
            notice != null, "community.drawer.notice", onNotice,
        )
    }
}

/** PACERA cardRow — 아이콘 22 · 간격 14 · 제목 16 · 오른쪽 글 12(최대 140) · 꺾쇠 18. */
@Composable
private fun DrawerCardRow(@DrawableRes icon: Int, iconTint: Color, title: String, trailing: String?, enabled: Boolean, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().fadeAlpha(if (enabled) 1f else 0.4f).clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, tint = iconTint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(title, fontFamily = customFontFamily, fontSize = 16.sp, color = MuyeonColors.textHead)
        Spacer(Modifier.weight(1f).widthIn(min = 8.dp))
        trailing?.let {
            Text(
                it, fontFamily = customFontFamily, fontSize = 12.sp, color = MuyeonColors.textSub, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End, modifier = Modifier.widthIn(max = 140.dp).padding(end = 6.dp),
            )
        }
        DrawerChevron()
    }
}

@Composable
private fun DrawerChevron() {
    Icon(painterResource(R.drawable.ic_web_arrow_right_bold), null, tint = MuyeonColors.chevron, modifier = Modifier.size(14.dp))
}

/** 카드 2 — 참여자 n명 > · 방장 먼저·그다음 나 · 30명까지 · 방장은 줄마다 [내보내기]. */
@Composable
fun DrawerMembersCard(
    members: CommunityMembersViewModel,
    count: Int,
    amOwner: Boolean,
    onAll: () -> Unit,
    onKick: (CommunityMember) -> Unit,
) {
    Column(Modifier.fillMaxWidth().clip(CardShape).background(MuyeonColors.surface).padding(top = 4.dp, bottom = 10.dp)) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onAll).padding(horizontal = 16.dp, vertical = 12.dp).testTag("community.drawer.members"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.community_drawer_members, count), fontFamily = customFontFamily, fontWeight = FontWeight.Bold,
                fontSize = 16.sp, color = MuyeonColors.textHead, modifier = Modifier.weight(1f),
            )
            DrawerChevron()
        }
        when (val s = members.state) {
            CommunityUiState.Loading -> Box(Modifier.fillMaxWidth().height(60.dp), Alignment.Center) {
                CircularProgressIndicator(Modifier.size(22.dp), color = MuyeonColors.primary, strokeWidth = 2.dp)
            }
            is CommunityUiState.Error -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(s.error.serverMessage ?: stringResource(CommunityError.textRes(s.error.code)), fontFamily = customFontFamily, fontSize = 13.sp, color = MuyeonColors.textSub)
                TextButton(onClick = members::retry) { Text(stringResource(R.string.common_retry), fontFamily = customFontFamily, color = MuyeonColors.primary) }
            }
            CommunityUiState.Empty -> Text(
                stringResource(R.string.community_members_empty), fontFamily = customFontFamily, fontSize = 13.sp, color = MuyeonColors.textSub,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            CommunityUiState.Content -> {
                val sorted = CommunityMemberOrder.sort(members.members)
                sorted.take(CommunityMemberOrder.PREVIEW).forEach { m ->
                    CommunityMemberLine(m, canKick = amOwner && !m.isOwner && !m.isMe) { onKick(m) }
                }
                if (sorted.size > CommunityMemberOrder.PREVIEW || count > CommunityMemberOrder.PREVIEW) {
                    Text(
                        stringResource(R.string.community_drawer_see_all), fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp, color = MuyeonColors.textSub, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().clickable(onClick = onAll).padding(vertical = 12.dp).testTag("community.drawer.membersAll"),
                    )
                }
            }
        }
    }
}

/**
 * 참여자 한 줄(PACERA memberRow) — 얼굴 44(방장은 오른쪽 아래 분홍 원 18 안 왕관) · "나" 원 18 · 이름 16.
 *  방장은 남의 줄에 [내보내기]. 서랍 카드와 전체 참여자 화면이 같이 쓴다.
 */
@Composable
fun CommunityMemberLine(member: CommunityMember, canKick: Boolean, onKick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).testTag("community.member.${member.memberId}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(44.dp)) {
            CommunityAvatar(member, 44.dp, stringResource(R.string.community_unknown_member))
            if (member.isOwner) {
                Box(
                    Modifier.align(Alignment.BottomEnd).size(18.dp).clip(CircleShape).background(DrawerPalette.ownerPink),
                    Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_chat_crown), stringResource(R.string.community_owner), tint = Color.White, modifier = Modifier.size(11.dp))
                }
            }
        }
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (member.isMe) {
                Box(Modifier.size(18.dp).clip(CircleShape).background(MuyeonColors.hint), Alignment.Center) {
                    Text(stringResource(R.string.community_me), fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = Color.White)
                }
            }
            Text(
                member.name.ifBlank { stringResource(R.string.community_unknown_member) }, fontFamily = customFontFamily, fontSize = 16.sp,
                color = MuyeonColors.textHead, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (canKick) {
            Text(
                stringResource(R.string.community_kick), fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp,
                color = MuyeonColors.danger,
                modifier = Modifier.border(1.dp, MuyeonColors.danger.copy(alpha = 0.4f), CircleShape).clip(CircleShape)
                    .clickable(onClick = onKick).padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("community.kick.${member.memberId}"),
            )
        }
    }
}

/** 카드 3 — 방 주소 복사 · 방 신고 · (방장) 채팅방 삭제 · 나가기. 글 15, 줄 사이 선(왼쪽 16). */
@Composable
fun DrawerActionsCard(amOwner: Boolean, enabled: Boolean, onCopy: () -> Unit, onReport: () -> Unit, onCloseRoom: () -> Unit, onLeave: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(CardShape).background(MuyeonColors.surface).padding(vertical = 4.dp)) {
        DrawerActionRow(R.drawable.ic_chat_copy, stringResource(R.string.community_copy_link), MuyeonColors.textHead, true, "community.drawer.copyLink", onCopy)
        DrawerDivider()
        DrawerActionRow(R.drawable.ic_chat_report, stringResource(R.string.community_report_room), MuyeonColors.textHead, enabled, "community.drawer.report", onReport)
        if (amOwner) {
            DrawerDivider()
            DrawerActionRow(R.drawable.ic_web_close, stringResource(R.string.community_close_room), MuyeonColors.danger, enabled, "community.drawer.close", onCloseRoom)
        }
        DrawerDivider()
        DrawerActionRow(R.drawable.ic_chat_leave, stringResource(R.string.community_leave), MuyeonColors.primary, enabled, "community.drawer.leave", onLeave)
    }
}

@Composable
private fun DrawerDivider() {
    Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(1.dp).background(MuyeonColors.border))
}

@Composable
private fun DrawerActionRow(@DrawableRes icon: Int, title: String, tint: Color, enabled: Boolean, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(painterResource(icon), null, tint = tint, modifier = Modifier.size(18.dp))
        Text(title, fontFamily = customFontFamily, fontSize = 15.sp, color = tint)
    }
}

/** 맨 아래 — "2026.12.04에 만든 방이에요"(서버가 만든 날을 아직 안 주면 없음). */
@Composable
fun DrawerFooter(createdAt: String?) {
    val day = communityDay(createdAt).ifBlank { return }
    Text(
        stringResource(R.string.community_created_on, day), fontFamily = customFontFamily, fontSize = 12.sp, color = MuyeonColors.textSub,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp).testTag("community.drawer.footer"),
    )
}
