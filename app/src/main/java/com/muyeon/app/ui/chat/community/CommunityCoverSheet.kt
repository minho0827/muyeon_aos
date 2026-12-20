package com.muyeon.app.ui.chat.community

import com.muyeon.app.ui.common.fadeAlpha

import com.muyeon.app.ui.common.rememberMuyeonSheetState

import androidx.compose.foundation.background
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.MuyeonList
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * ★ 2026-12-04 참여 전 방 보기(커버) → [참여하기] → 입장 방식 고르기(익명 캐릭터·닉네임 / 내 프로필).
 *  iOS `CommunityCoverSheet.swift`. 들어갈 수 없는 방(가득 참·내보내짐·없어짐)은 버튼 대신 사유를 보인다.
 */
class CommunityCoverViewModel(preview: CommunityRoomCard, private val api: CommunityChatApi) : ViewModel() {
    var card by mutableStateOf(preview)
        private set
    var loading by mutableStateOf(true)
        private set
    var joining by mutableStateOf(false)
        private set
    /** 입장 실패 — 서버 문구가 있으면 그대로, 없으면 code 로 앱 문구. */
    var error by mutableStateOf<CommunityError?>(null)
        private set

    fun load() {
        loading = true
        viewModelScope.launch {
            runCatching { api.cover(card.roomId) }
                .onSuccess { card = it }
                .onFailure { e ->
                    // 없는 방은 사유로, 그 밖은 미리 받은 카드로 보인다.
                    if ((e as? CommunityError)?.code == CommunityError.NOT_FOUND) card = card.copy(blockedReason = "CLOSED")
                }
            loading = false
        }
    }

    /** 들어가기 — 성공하면 [onJoined], 가득 참 등은 사유 표시로 바꾸고 [onBlocked]. 누르는 중에는 다시 보내지 않는다. */
    fun join(display: CommunityDisplayMode, name: String, avatar: String, onJoined: (CommunityRoomState) -> Unit, onBlocked: () -> Unit) {
        if (joining) return
        joining = true
        error = null
        viewModelScope.launch {
            runCatching { api.join(card.roomId, display, name.trim().ifEmpty { null }, avatar) }
                .onSuccess { onJoined(it) }
                .onFailure { e ->
                    val err = e.asCommunityError()
                    val reason = when (err.code) {
                        CommunityError.FULL -> "FULL"
                        CommunityError.KICKED -> "KICKED"
                        CommunityError.CLOSED, CommunityError.NOT_FOUND -> "CLOSED"
                        else -> null
                    }
                    if (reason != null) {
                        card = card.copy(blockedReason = reason)
                        onBlocked()
                    } else {
                        error = err
                    }
                }
            joining = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityCoverSheet(
    preview: CommunityRoomCard,
    onDismiss: () -> Unit,
    onJoined: (CommunityRoomState) -> Unit,
    /** ★ 12-05 링크로 연 시트 — 읽어 보니 이미 참여 중이면 시트 대신 방으로(null 이면 그대로 시트). */
    onAlreadyJoined: ((CommunityRoomCard) -> Unit)? = null,
    vm: CommunityCoverViewModel = koinViewModel(key = "communityCover-${preview.roomId}") { parametersOf(preview) },
) {
    var joinStep by rememberSaveable(preview.roomId) { mutableStateOf(false) }
    LaunchedEffect(preview.roomId) { vm.load() }
    LaunchedEffect(vm.loading, vm.card.joined) {
        if (!vm.loading && vm.card.joined) onAlreadyJoined?.invoke(vm.card)
    }
    val focus = LocalFocusManager.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true),
        containerColor = MuyeonColors.surface,
        dragHandle = null,
    ) {
        // 전체 높이 — 커버 ↔ 입장 방식 단계가 바뀌어도 시트 높이와 아래 버튼 자리가 그대로다.
        Column(Modifier.fillMaxWidth().fillMaxHeight().navigationBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                // 뒤로 칸은 늘 자리를 차지한다(커버 단계에서는 투명·누름 없음).
                Box(
                    Modifier.size(44.dp).fadeAlpha(if (joinStep) 1f else 0f).clickable(enabled = joinStep) { joinStep = false }
                        .then(if (joinStep) Modifier.semantics { contentDescription = "community.cover.back" } else Modifier.clearAndSetSemantics {}),
                    Alignment.Center,
                ) { CommunityBackIcon() }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.size(44.dp).clickable(onClick = onDismiss).testTag("community.cover.close"),
                    Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_web_close), stringResource(R.string.common_close), tint = MuyeonColors.textHead, modifier = Modifier.size(22.dp))
                }
            }
            if (joinStep) {
                CommunityJoinPanel(
                    entryMode = vm.card.entryMode,
                    busy = vm.joining,
                    error = vm.error,
                    onJoin = { display, name, avatar ->
                        focus.clearFocus()
                        vm.join(display, name, avatar, onJoined = onJoined, onBlocked = { joinStep = false })
                    },
                )
            } else {
                CommunityCoverBody(vm.card, canJoin = !(vm.loading && vm.card.owner == null), onJoin = { joinStep = true })
            }
        }
    }
}

@Composable
private fun CommunityCoverBody(c: CommunityRoomCard, canJoin: Boolean, onJoin: () -> Unit) {
    Column(Modifier.fillMaxHeight()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CommunityRoomCover(c.name, c.topic, c.coverUrl, 88.dp)
            Text(
                c.name, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp,
                color = MuyeonColors.textHead, textAlign = TextAlign.Center,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CommunityTag(stringResource(c.topic.title), communityTopicColor(c.topic))
                CommunityTag(stringResource(c.entryMode.title), CommunityTagGray)
                Text(
                    stringResource(R.string.community_members_fmt, c.memberCount, c.maxMembers),
                    fontFamily = customFontFamily, fontSize = 13.sp, color = MuyeonColors.textSub,
                )
            }
            c.owner?.let { owner ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CommunityAvatar(owner, 28.dp)
                    Text(
                        owner.name.ifBlank { stringResource(R.string.community_unknown_member) }, fontFamily = customFontFamily,
                        fontWeight = FontWeight.Medium, fontSize = 14.sp, color = MuyeonColors.textHead, maxLines = 1,
                    )
                    CommunityTag(stringResource(R.string.community_owner), MuyeonColors.primary)
                }
            }
            c.intro?.takeIf { it.isNotEmpty() }?.let {
                Text(
                    it, fontFamily = customFontFamily, fontSize = 14.sp, color = MuyeonColors.textHead,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MuyeonList.ink100).padding(14.dp),
                )
            }
            CommunityGuideBox()
        }
        // 아래 버튼 자리 고정(52) — 참여 여부·사유에 따라 글자만 바뀐다(참여하기 ↔ 참여 중 ↔ 사유).
        val reason = c.blockedReason
        Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            when {
                reason != null -> CommunityCtaNote(stringResource(CommunityError.textRes(reason)), "community.cover.blocked")
                c.joined -> CommunityCtaNote(stringResource(R.string.community_joined), "community.cover.joined")
                else -> CommunityPrimaryButton(stringResource(R.string.community_join), enabled = canJoin, busy = false, tag = "community.cover.join", onClick = onJoin)
            }
        }
    }
}

/** 아래 버튼 자리에 버튼 대신 들어가는 글(같은 52 높이 — 자리가 움직이지 않는다). */
@Composable
private fun CommunityCtaNote(text: String, tag: String) {
    Box(
        Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(12.dp)).background(MuyeonList.ink100).testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = MuyeonColors.textSub,
            textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}

/** 방 이용 안내(개조식) — 입장 전에도 보인다. */
@Composable
fun CommunityGuideBox() {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).border(1.dp, MuyeonList.ink200, RoundedCornerShape(10.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(R.string.community_guide_1, R.string.community_guide_2, R.string.community_guide_3).forEach {
            Text("• " + stringResource(it), fontFamily = customFontFamily, fontSize = 12.sp, color = MuyeonColors.textSub)
        }
    }
}

// ───────── 입장 방식 ─────────

/**
 * 익명(캐릭터 + 닉네임) / 내 프로필 고르기 — 만들기 화면도 같이 쓴다. 방이 허용하지 않는 모습은 고를 수 없다.
 * ★ 2026-12-04 고르는 줄 52 · 얼굴 34. 아래 두 모습(익명 입력 / 프로필 안내)은 겹쳐 두고 고른 쪽만 보인다 —
 *  높이가 큰 쪽(익명)으로 고정되어 바꿔 골라도 시트·버튼이 움직이지 않는다. 안 보이는 쪽은 누를 수 없고 접근성에서도 숨긴다.
 */
@Composable
fun CommunityIdentityPicker(
    entryMode: CommunityEntryMode,
    display: CommunityDisplayMode,
    onDisplay: (CommunityDisplayMode) -> Unit,
    name: String,
    onName: (String) -> Unit,
    avatar: String,
    onAvatar: (String) -> Unit,
) {
    val modes = entryMode.displayModes
    LaunchedEffect(entryMode) { if (!entryMode.allows(display)) onDisplay(modes.first()) }
    val adjectives = stringResource(R.string.community_anon_adjectives)
    val nouns = stringResource(R.string.community_anon_nouns)
    val focus = LocalFocusManager.current
    val anon = display == CommunityDisplayMode.ANON

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (modes.size > 1) {
            Column {
                modes.forEach { m ->
                    val on = display == m
                    Row(
                        Modifier.fillMaxWidth().height(52.dp).clickable { onDisplay(m) }
                            .semantics { selected = on }.testTag("community.identity.${m.name}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (m == CommunityDisplayMode.ANON) {
                            CommunityAnonFace(avatar, 34.dp, Modifier.clip(CircleShape))
                        } else {
                            Box(Modifier.size(34.dp).clip(CircleShape).background(MuyeonList.ink100), Alignment.Center) {
                                Icon(painterResource(R.drawable.ic_web_user), null, tint = MuyeonColors.textSub, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(
                            stringResource(if (m == CommunityDisplayMode.ANON) R.string.community_as_anon else R.string.community_as_profile),
                            fontFamily = customFontFamily, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, fontSize = 15.sp,
                            color = MuyeonColors.textHead, modifier = Modifier.weight(1f),
                        )
                        Box(
                            Modifier.size(20.dp).clip(CircleShape).background(if (on) MuyeonColors.primary else MuyeonList.ink200),
                            Alignment.Center,
                        ) { if (on) Box(Modifier.size(8.dp).clip(CircleShape).background(Color.White)) }
                    }
                }
            }
        }
        Box {
            // 익명 — 캐릭터 + 닉네임 + 캐릭터 고르기.
            Column(
                Modifier.fadeAlpha(if (anon) 1f else 0f).then(if (anon) Modifier else Modifier.clearAndSetSemantics {}),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    CommunityAnonFace(avatar, 64.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            BasicTextField(
                                value = name,
                                onValueChange = { onName(CommunityAnonName.clip(it)) },
                                enabled = anon,
                                singleLine = true,
                                textStyle = TextStyle(fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = MuyeonColors.textHead),
                                cursorBrush = SolidColor(MuyeonColors.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                                modifier = Modifier.weight(1f).testTag("community.anonName"),
                                decorationBox = { inner ->
                                    Box {
                                        if (name.isEmpty()) Text(stringResource(R.string.community_anon_name_hint), fontFamily = customFontFamily, fontSize = 16.sp, color = MuyeonColors.hint)
                                        inner()
                                    }
                                },
                            )
                            Text(
                                stringResource(R.string.community_reroll), fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp, color = MuyeonColors.primary,
                                modifier = Modifier.clip(CircleShape).background(MuyeonColors.primary.copy(alpha = 0.1f))
                                    .clickable(enabled = anon) {
                                        onName(CommunityAnonName.random(adjectives, nouns))
                                        onAvatar(CommunityAvatarKey.random())
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp).testTag("community.reroll"),
                            )
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(MuyeonList.ink300))
                        val problem = CommunityAnonName.problem(name)
                        Text(
                            when (problem) {
                                CommunityAnonName.Problem.TOO_LONG -> stringResource(R.string.community_anon_name_long, CommunityAnonName.MAX)
                                CommunityAnonName.Problem.INVALID -> stringResource(R.string.community_anon_name_invalid)
                                null -> stringResource(R.string.community_anon_name_count, name.codePointCount(0, name.length), CommunityAnonName.MAX)
                            },
                            fontFamily = customFontFamily, fontSize = 12.sp,
                            color = if (problem == null) MuyeonColors.textSub else MuyeonColors.danger,
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    CommunityAvatarKey.all.forEach { key ->
                        val on = avatar == key
                        Box(
                            Modifier.size(40.dp).clip(CircleShape)
                                .border(2.5.dp, if (on) MuyeonColors.primary else Color.Transparent, CircleShape)
                                .clickable(enabled = anon) { onAvatar(key) }.padding(2.dp)
                                .semantics { selected = on; contentDescription = "community.avatar.$key" },
                            Alignment.Center,
                        ) { CommunityAnonFace(key, 34.dp) }
                    }
                }
                Text("• " + stringResource(R.string.community_anon_note), fontFamily = customFontFamily, fontSize = 12.sp, color = MuyeonColors.textSub)
            }
            // 내 프로필 — 안내 한 줄(같은 자리 위에 겹침).
            Text(
                "• " + stringResource(R.string.community_profile_note), fontFamily = customFontFamily, fontSize = 13.sp, color = MuyeonColors.textSub,
                modifier = Modifier.fadeAlpha(if (anon) 0f else 1f).then(if (anon) Modifier.clearAndSetSemantics {} else Modifier),
            )
        }
    }
}

@Composable
private fun CommunityJoinPanel(
    entryMode: CommunityEntryMode,
    busy: Boolean,
    error: CommunityError?,
    onJoin: (CommunityDisplayMode, String, String) -> Unit,
) {
    val adjectives = stringResource(R.string.community_anon_adjectives)
    val nouns = stringResource(R.string.community_anon_nouns)
    var display by rememberSaveable { mutableStateOf(entryMode.displayModes.first()) }
    var name by rememberSaveable { mutableStateOf(CommunityAnonName.random(adjectives, nouns)) }
    var avatar by rememberSaveable { mutableStateOf(CommunityAvatarKey.random()) }
    val canJoin = !busy && (display == CommunityDisplayMode.PROFILE || CommunityAnonName.problem(name) == null)
    val focus = LocalFocusManager.current

    // 바깥(빈 곳)을 누르면 키보드를 내린다.
    Column(Modifier.fillMaxHeight().pointerInput(Unit) { detectTapGestures { focus.clearFocus() } }) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.community_join_title), fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MuyeonColors.textHead)
            CommunityIdentityPicker(
                entryMode = entryMode, display = display, onDisplay = { display = it },
                name = name, onName = { name = it }, avatar = avatar, onAvatar = { avatar = it },
            )
            error?.let {
                Text(
                    it.serverMessage ?: stringResource(CommunityError.textRes(it.code)),
                    fontFamily = customFontFamily, fontSize = 13.sp, color = MuyeonColors.danger,
                    modifier = Modifier.testTag("community.join.error"),
                )
            }
        }
        Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            CommunityPrimaryButton(
                stringResource(R.string.community_join_done), enabled = canJoin, busy = busy, tag = "community.join.submit",
                onClick = { onJoin(display, name, avatar) },
            )
        }
    }
}

/** 아래 큰 주황 버튼 — 누르는 중(busy)에는 돌림 + 막힘. */
@Composable
fun CommunityPrimaryButton(text: String, enabled: Boolean, busy: Boolean, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(12.dp))
            .background(if (enabled && !busy) MuyeonColors.primary else MuyeonList.ink300)
            .clickable(enabled = enabled && !busy, onClick = onClick).testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
        else Text(text, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
    }
}
