package com.muyeon.app.ui.chat.community

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.MuyeonList
import com.muyeon.app.ui.common.WriteExitDialog
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * ★ 2026-12-04 커뮤니티 방 만들기 · 방 정보 고치기(방장) — iOS `CommunityCreateView.swift`.
 *  글쓰기 규칙: 나갈 때 [나가기(내용 유지) / 삭제하고 나가기 / 취소](공용 WriteExitDialog),
 *  쓰던 내용은 바뀔 때마다 SharedPreferences 에 남는다(앱을 꺼도). 고치기 모드는 임시 저장하지 않는다(서버 값이 원본).
 */
class CommunityCreateViewModel(
    /** null 이면 만들기, 있으면 그 방 고치기. */
    val editing: CommunityRoomState?,
    private val api: CommunityChatApi,
    private val drafts: CommunityDraftRepo,
) : ViewModel() {

    var draft by mutableStateOf(
        editing?.let {
            CommunityCreateDraft(
                name = it.name, intro = it.intro.orEmpty(), topic = it.topic.name,
                maxMembers = it.maxMembers, entryMode = it.entryMode.name,
            )
        } ?: drafts.load() ?: CommunityCreateDraft(avatar = CommunityAvatarKey.random()),
    )
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<CommunityError?>(null)
        private set

    val isEdit: Boolean get() = editing != null

    /** 고쳐 쓰기 — 만들기 모드면 바로 임시 저장(쓴 내용이 없으면 저장본을 지운다). */
    fun edit(transform: (CommunityCreateDraft) -> CommunityCreateDraft) {
        val next = transform(draft)
        if (next == draft) return
        draft = next
        if (!isEdit) drafts.save(next)
    }

    /** 이름 문제(필수·길이) — 없으면 null. */
    @get:StringRes
    val nameProblem: Int?
        get() {
            val n = draft.name.trim()
            return when {
                n.isEmpty() -> R.string.community_name_required
                n.codePointCount(0, n.length) > CommunityLimits.NAME_MAX -> R.string.community_name_long
                else -> null
            }
        }

    /** 고치기 — 지금 인원보다 적게 줄이지 못한다. */
    val membersFloor: Int get() = maxOf(CommunityLimits.MEMBERS_MIN, editing?.memberCount ?: CommunityLimits.MEMBERS_MIN)

    private val effectiveDisplay: CommunityDisplayMode
        get() {
            val mode = CommunityEntryMode.from(draft.entryMode)
            val want = if (draft.display == CommunityDisplayMode.PROFILE.name) CommunityDisplayMode.PROFILE else CommunityDisplayMode.ANON
            return if (mode.allows(want)) want else mode.displayModes.first()
        }

    val canSubmit: Boolean
        get() {
            if (busy || nameProblem != null || draft.intro.length > CommunityLimits.INTRO_MAX) return false
            if (!isEdit && effectiveDisplay == CommunityDisplayMode.ANON && CommunityAnonName.problem(draft.anonName) != null) return false
            return true
        }

    /** 만들기·저장 — 누르는 중에는 다시 보내지 않는다. 성공하면 [onDone](만들기는 저장본 삭제). */
    fun submit(onDone: (CommunityRoomState) -> Unit) {
        if (!canSubmit) return
        busy = true
        error = null
        val d = draft
        val body = JSONObject()
            .put("name", d.name.trim())
            .put("intro", d.intro.trim())
            .put("topic", d.topic)
            .put("maxMembers", d.maxMembers)
            .put("entryMode", d.entryMode)
        viewModelScope.launch {
            runCatching {
                val e = editing
                if (e != null) {
                    e.coverUrl?.let { body.put("coverUrl", it) }
                    api.update(e.roomId, body)
                } else {
                    val display = effectiveDisplay
                    body.put("displayMode", display.name)
                    if (display == CommunityDisplayMode.ANON) {
                        body.put("anonName", d.anonName.trim())
                        body.put("anonAvatar", d.avatar)
                    }
                    api.create(body).also { drafts.clear() }
                }
            }
                .onSuccess { onDone(it) }
                .onFailure { error = it.asCommunityError() }
            busy = false
        }
    }

    fun discardDraft() = drafts.clear()
}

@Composable
fun CommunityCreateScreen(
    vm: CommunityCreateViewModel,
    onClose: () -> Unit,
    onDone: (CommunityRoomState) -> Unit,
) {
    // AI 버튼 숨김 — 1:1 채팅방(ChatRoomScreen)과 같다. 보내기·캐릭터 고르기와 겹친다.
    androidx.compose.runtime.DisposableEffect(Unit) {
        com.muyeon.app.ui.assistant.AssistantOverlay.chatRooms++
        onDispose { com.muyeon.app.ui.assistant.AssistantOverlay.chatRooms = maxOf(0, com.muyeon.app.ui.assistant.AssistantOverlay.chatRooms - 1) }
    }
    var showExit by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val d = vm.draft
    val adjectives = stringResource(R.string.community_anon_adjectives)
    val nouns = stringResource(R.string.community_anon_nouns)

    // 처음 만들 때 익명 닉네임을 하나 뽑아 둔다(비워 두면 서버가 뽑지만 화면에 미리 보인다).
    LaunchedEffect(Unit) {
        if (!vm.isEdit && d.anonName.isBlank()) vm.edit { it.copy(anonName = CommunityAnonName.random(adjectives, nouns)) }
    }

    /** 쓰던 내용이 있으면 나가기 팝업(만들기만). 고치기는 바로 닫는다(저장 전 값은 버린다). */
    val attemptClose = {
        focus.clearFocus()
        if (!vm.isEdit && vm.draft.hasContent) showExit = true else onClose()
    }
    BackHandler(onBack = attemptClose)

    // 바깥(빈 곳)을 누르면 키보드를 내린다. 방 화면 위에 덮어 쓸 때(고치기) 아래 화면으로 누름이 새지 않게도 한다.
    Column(
        Modifier.fillMaxSize().background(MuyeonColors.surface)
            .pointerInput(Unit) { detectTapGestures { focus.clearFocus() } }
            .imePadding(),
    ) {
        CommunityFormHeader(
            title = stringResource(if (vm.isEdit) R.string.community_edit_title else R.string.community_create_title),
            onClose = attemptClose,
        )
        Column(
            Modifier.weight(1f).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            CommunityNameField(d.name, onChange = { v -> vm.edit { it.copy(name = CommunityAnonName.clip(v, CommunityLimits.NAME_MAX)) } }, onNext = { focus.moveFocus(FocusDirection.Down) })
            CommunityIntroField(d.intro) { v -> vm.edit { it.copy(intro = v.take(CommunityLimits.INTRO_MAX)) } }
            CommunityTopicField(d.topic) { t -> vm.edit { it.copy(topic = t.name) } }
            CommunityMembersField(d.maxMembers, vm.membersFloor) { n -> vm.edit { it.copy(maxMembers = n) } }
            if (!vm.isEdit) {
                CommunityEntryField(d.entryMode) { m ->
                    vm.edit {
                        val display = CommunityDisplayMode.entries.firstOrNull { x -> x.name == it.display } ?: CommunityDisplayMode.ANON
                        it.copy(entryMode = m.name, display = if (m.allows(display)) it.display else m.displayModes.first().name)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CommunityFieldLabel(R.string.community_field_me)
                    CommunityIdentityPicker(
                        entryMode = CommunityEntryMode.from(d.entryMode),
                        display = CommunityDisplayMode.entries.firstOrNull { it.name == d.display } ?: CommunityDisplayMode.ANON,
                        onDisplay = { m -> vm.edit { it.copy(display = m.name) } },
                        name = d.anonName, onName = { v -> vm.edit { it.copy(anonName = v) } },
                        avatar = d.avatar, onAvatar = { a -> vm.edit { it.copy(avatar = a) } },
                    )
                }
            }
            vm.error?.let {
                Text(
                    it.serverMessage ?: stringResource(CommunityError.textRes(it.code)), fontFamily = customFontFamily,
                    fontSize = 13.sp, color = MuyeonColors.danger, modifier = Modifier.testTag("community.create.error"),
                )
            }
        }
        Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            // 저장 중에도 버튼 모양은 그대로(회색으로 바뀌지 않게) — 누름은 위 덮개가 막는다.
            CommunityPrimaryButton(
                stringResource(if (vm.isEdit) R.string.community_save else R.string.community_create_done),
                enabled = vm.canSubmit || vm.busy, busy = false, tag = "community.create.submit",
                onClick = { focus.clearFocus(); vm.submit(onDone) },
            )
        }
    }
    // 저장 중 — 폼은 그대로 두고 흐린 덮개 + 가운데 스피너(누름 막음).
    if (vm.busy) {
        BackHandler {}
        Box(
            Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.6f))
                .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() } }
                .testTag("community.create.saving"),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(Modifier.size(30.dp), color = MuyeonColors.primary, strokeWidth = 2.5.dp)
        }
    }

    if (showExit) {
        WriteExitDialog(
            onKeepAndLeave = onClose,
            onDeleteAndLeave = { vm.discardDraft(); onClose() },
            onDismiss = { showExit = false },
        )
    }
}

/** ✕ + 제목(만들기·고치기). */
@Composable
private fun CommunityFormHeader(title: String, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clickable(onClick = onClose).testTag("community.create.close"), Alignment.Center) {
            Icon(painterResource(R.drawable.ic_web_close), stringResource(R.string.common_close), tint = MuyeonColors.textHead, modifier = Modifier.size(22.dp))
        }
        Text(title, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MuyeonColors.textHead, maxLines = 1)
    }
}

@Composable
private fun CommunityFieldLabel(@StringRes key: Int, count: String? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(key), fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = MuyeonColors.textHead)
        Spacer(Modifier.weight(1f))
        count?.let { Text(it, fontFamily = customFontFamily, fontSize = 12.sp, color = MuyeonColors.textSub) }
    }
}

private val fieldText = TextStyle(fontFamily = customFontFamily, fontSize = 16.sp, color = Color(0xFF101116))

@Composable
private fun CommunityNameField(value: String, onChange: (String) -> Unit, onNext: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CommunityFieldLabel(R.string.community_field_name, "${value.codePointCount(0, value.length)}/${CommunityLimits.NAME_MAX}")
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true, textStyle = fieldText,
            cursorBrush = SolidColor(MuyeonColors.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { onNext() }),
            modifier = Modifier.fillMaxWidth().testTag("community.create.name"),
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(12.dp))
                        .border(1.dp, MuyeonList.ink300, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) Text(stringResource(R.string.community_field_name_hint), style = fieldText, color = MuyeonColors.hint)
                    inner()
                }
            },
        )
    }
}

@Composable
private fun CommunityIntroField(value: String, onChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CommunityFieldLabel(R.string.community_field_intro, "${value.length}/${CommunityLimits.INTRO_MAX}")
        BasicTextField(
            value = value, onValueChange = onChange, textStyle = fieldText.copy(fontSize = 15.sp),
            cursorBrush = SolidColor(MuyeonColors.primary), minLines = 4, maxLines = 10,
            modifier = Modifier.fillMaxWidth().testTag("community.create.intro"),
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 96.dp).clip(RoundedCornerShape(12.dp))
                        .border(1.dp, MuyeonList.ink300, RoundedCornerShape(12.dp)).padding(14.dp),
                ) {
                    if (value.isEmpty()) Text(stringResource(R.string.community_field_intro_hint), style = fieldText.copy(fontSize = 15.sp), color = MuyeonColors.hint)
                    inner()
                }
            },
        )
    }
}

@Composable
private fun CommunityTopicField(selected: String, onSelect: (CommunityTopic) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CommunityFieldLabel(R.string.community_field_topic)
        CommunityTopic.entries.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { t ->
                    CommunityChoiceChip(stringResource(t.title), on = selected == t.name, tag = "community.topic.${t.name}", modifier = Modifier.weight(1f)) { onSelect(t) }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun CommunityMembersField(value: Int, floor: Int, onChange: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CommunityFieldLabel(R.string.community_field_members)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CommunityStepButton("−", enabled = value > floor) { onChange(maxOf(floor, value - if (value > 10) 10 else 1)) }
            Text(
                stringResource(R.string.community_members_value, value), fontFamily = customFontFamily, fontWeight = FontWeight.Bold,
                fontSize = 18.sp, color = MuyeonColors.textHead, textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 72.dp).testTag("community.create.members"),
            )
            CommunityStepButton("+", enabled = value < CommunityLimits.MEMBERS_MAX) {
                onChange(minOf(CommunityLimits.MEMBERS_MAX, value + if (value >= 10) 10 else 1))
            }
        }
        Text(
            "• " + stringResource(R.string.community_members_note, CommunityLimits.MEMBERS_MIN, CommunityLimits.MEMBERS_MAX),
            fontFamily = customFontFamily, fontSize = 12.sp, color = MuyeonColors.textSub,
        )
    }
}

@Composable
private fun CommunityEntryField(selected: String, onSelect: (CommunityEntryMode) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CommunityFieldLabel(R.string.community_field_entry)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CommunityEntryMode.entries.forEach { m ->
                CommunityChoiceChip(stringResource(m.title), on = selected == m.name, tag = "community.entry.${m.name}", modifier = Modifier.weight(1f)) { onSelect(m) }
            }
        }
    }
}

@Composable
private fun CommunityChoiceChip(title: String, on: Boolean, tag: String, modifier: Modifier, onClick: () -> Unit) {
    Text(
        title, fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
        color = if (on) Color.White else MuyeonColors.textHead, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier.clip(CircleShape).background(if (on) MuyeonColors.textHead else MuyeonList.ink100)
            .clickable(onClick = onClick).padding(vertical = 10.dp).semantics { selected = on }.testTag(tag),
    )
}

@Composable
private fun CommunityStepButton(title: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).border(1.dp, MuyeonList.ink300, CircleShape).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(title, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = if (enabled) MuyeonColors.textHead else MuyeonList.ink300)
    }
}
