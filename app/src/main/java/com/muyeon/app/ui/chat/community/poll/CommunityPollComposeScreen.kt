package com.muyeon.app.ui.chat.community.poll

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.chat.community.CommunityChatApi
import com.muyeon.app.ui.chat.community.CommunityConfirmDialog
import com.muyeon.app.ui.chat.community.CommunityError
import com.muyeon.app.ui.chat.community.asCommunityError
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind
import com.muyeon.app.ui.quote.QuoteUi
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-05 투표 만들기(PACERA PollComposeScreen·PollDraftCard·PollEndTimeCard) — ✕ / 투표 만들기 / 완료.
 *  카드 하나: 제목 · 종류 칩(글·날짜·사진, 바꾸면 확인) · 종류별 항목 · 여러 개 고르기·항목 추가 허용 · 마감 시각 카드.
 *  PACERA 의 "다음 투표 추가"(여러 투표 한 번에)·익명 투표는 무용연 계약에 없어 넣지 않았다.
 *  만들면 서버가 POLL 메시지를 방송한다 — 방 화면은 소켓으로 받는다(결과 전달 없음).
 */
class CommunityPollComposeViewModel(val roomId: Int, private val api: CommunityChatApi, private val appContext: android.content.Context) : ViewModel() {
    var draft by mutableStateOf(CommunityPollDraft())
        private set
    var submitting by mutableStateOf(false)
        private set
    var error by mutableStateOf<CommunityError?>(null)
        private set
    private var nextKey = 0

    fun update(f: (CommunityPollDraft) -> CommunityPollDraft) { draft = f(draft) }

    fun setEndEnabled(on: Boolean) {
        draft = draft.copy(endAtMs = if (on) CommunityPollDates.defaultEnd(System.currentTimeMillis()) else null)
    }

    /** 사진 항목 — 줄여 올리고(긴 변 1200·JPEG 80) 주소를 채운다. 실패한 칸은 표시만 하고 빼기 쉽게. */
    fun addImages(uris: List<android.net.Uri>) {
        val room = CommunityPollRules.OPTIONS_MAX - draft.images.size
        uris.take(room).forEach { uri ->
            val key = "img${nextKey++}"
            draft = draft.copy(images = draft.images + CommunityPollImageDraft(key, uri.toString()))
            viewModelScope.launch {
                val url = runCatching {
                    val bytes = com.muyeon.app.ui.chat.ChatImageCompressor.compress(appContext, uri, 1200, 80) ?: error("decode")
                    api.uploadImage(bytes)
                }.getOrNull()
                draft = draft.copy(images = draft.images.map { if (it.key == key) it.copy(remoteUrl = url, failed = url == null) else it })
            }
        }
    }

    fun removeImage(key: String) { draft = draft.copy(images = draft.images.filterNot { it.key == key }) }

    /** 완료 — 만들어지면 [onDone]. 누르는 중에는 다시 보내지 않는다. */
    fun submit(onDone: () -> Unit) {
        if (submitting || !draft.isReady(System.currentTimeMillis())) return
        submitting = true
        error = null
        viewModelScope.launch {
            runCatching { api.createPoll(roomId, draft.requestJson(CommunityPollDates::iso)) }
                .onSuccess { onDone() }
                .onFailure { error = it.asCommunityError() }
            submitting = false
        }
    }
}

@Composable
fun CommunityPollComposeScreen(vm: CommunityPollComposeViewModel, onClose: () -> Unit, onDone: () -> Unit) {
    var confirmExit by remember { mutableStateOf(false) }
    var pendingKind by remember { mutableStateOf<CommunityPollKind?>(null) }
    val d = vm.draft
    val ready = d.isReady(System.currentTimeMillis()) && !vm.submitting
    val tryClose = { if (d.question.isNotBlank() || d.hasOptions) confirmExit = true else onClose() }
    BackHandler(onBack = tryClose)
    Column(Modifier.fillMaxSize().background(MuyeonColors.groupedBg).imePadding().testTag("community.pollCompose")) {
        Row(Modifier.fillMaxWidth().height(52.dp).background(MuyeonColors.groupedBg).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clickable(onClick = tryClose).testTag("community.pollCompose.close"), Alignment.Center) {
                Icon(painterResource(R.drawable.ic_web_close), stringResource(R.string.common_close), tint = MuyeonColors.textHead, modifier = Modifier.size(20.dp))
            }
            Text(
                stringResource(R.string.community_poll_compose_title), fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp,
                color = MuyeonColors.textHead, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
            )
            Box(Modifier.size(56.dp, 44.dp).clickable(enabled = ready) { vm.submit(onDone) }.testTag("community.pollCompose.done"), Alignment.Center) {
                if (vm.submitting) CircularProgressIndicator(Modifier.size(18.dp), color = MuyeonColors.primary, strokeWidth = 2.dp)
                else Text(
                    stringResource(R.string.community_poll_done), fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 17.sp,
                    color = if (ready) MuyeonColors.textHead else MuyeonColors.hint,
                )
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PollDraftCard(
                draft = d,
                onQuestion = { q -> vm.update { it.copy(question = q.take(CommunityPollRules.QUESTION_MAX)) } },
                onKind = { k -> if (k != d.kind) { if (d.hasOptions) pendingKind = k else vm.update { it.changeKind(k) } } },
                onTexts = { t -> vm.update { it.copy(texts = t) } },
                onDates = { s -> vm.update { it.copy(dates = s) } },
                onAddImages = vm::addImages,
                onRemoveImage = vm::removeImage,
                onMultiple = { b -> vm.update { it.copy(multiple = b) } },
                onAllowAdd = { b -> vm.update { it.copy(allowAdd = b) } },
            )
            PollEndTimeCard(d.endAtMs, onToggle = vm::setEndEnabled, onPick = { ms -> vm.update { it.copy(endAtMs = ms) } })
            vm.error?.let {
                Text(it.serverMessage ?: stringResource(CommunityError.textRes(it.code)), fontFamily = customFontFamily, fontSize = 13.sp, color = MuyeonColors.danger)
            }
        }
    }
    pendingKind?.let { k ->
        CommunityConfirmDialog(
            title = stringResource(R.string.community_poll_kind_change_title),
            message = stringResource(R.string.community_poll_kind_change_desc),
            actions = listOf(
                MuyeonDialogAction(stringResource(R.string.common_cancel), MuyeonDialogKind.CANCEL),
                MuyeonDialogAction(stringResource(R.string.community_poll_change), MuyeonDialogKind.PRIMARY) { vm.update { it.changeKind(k) } },
            ),
            onDismiss = { pendingKind = null },
        )
    }
    if (confirmExit) {
        CommunityConfirmDialog(
            title = stringResource(R.string.community_poll_discard_title),
            message = stringResource(R.string.community_poll_discard_desc),
            actions = listOf(
                MuyeonDialogAction(stringResource(R.string.common_cancel), MuyeonDialogKind.CANCEL),
                MuyeonDialogAction(stringResource(R.string.community_poll_discard), MuyeonDialogKind.DESTRUCTIVE) { onClose() },
            ),
            onDismiss = { confirmExit = false },
        )
    }
}

@Composable
private fun PollDraftCard(
    draft: CommunityPollDraft,
    onQuestion: (String) -> Unit,
    onKind: (CommunityPollKind) -> Unit,
    onTexts: (List<String>) -> Unit,
    onDates: (Set<String>) -> Unit,
    onAddImages: (List<android.net.Uri>) -> Unit,
    onRemoveImage: (String) -> Unit,
    onMultiple: (Boolean) -> Unit,
    onAllowAdd: (Boolean) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MuyeonColors.surface).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PollField(draft.question, stringResource(R.string.community_poll_question_hint), onQuestion, big = true, tag = "community.pollCompose.question")
        PollKindChips(draft.kind, onKind)
        when (draft.kind) {
            CommunityPollKind.TEXT -> TextOptionsEditor(draft.texts, onTexts)
            CommunityPollKind.DATE -> DateOptionsEditor(draft.dates, onDates)
            CommunityPollKind.IMAGE -> ImageOptionsEditor(draft.images, onAddImages, onRemoveImage)
        }
        PollToggleRow(stringResource(R.string.community_poll_multiple), draft.multiple, "community.pollCompose.multiple", onMultiple)
        PollToggleRow(stringResource(R.string.community_poll_allow_add), draft.allowAdd, "community.pollCompose.allowAdd", onAllowAdd)
    }
}

@Composable
private fun PollField(value: String, hint: String, onChange: (String) -> Unit, big: Boolean, tag: String, trailing: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MuyeonColors.groupedBg)
            .padding(start = if (big) 20.dp else 16.dp, end = 8.dp).height(if (big) 64.dp else 50.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = TextStyle(fontFamily = customFontFamily, fontSize = if (big) 20.sp else 15.sp, fontWeight = if (big) FontWeight.Bold else FontWeight.Normal, color = MuyeonColors.textHead),
            cursorBrush = SolidColor(MuyeonColors.primary),
            modifier = Modifier.weight(1f).testTag(tag),
            decorationBox = { inner ->
                Box { if (value.isEmpty()) Text(hint, fontFamily = customFontFamily, fontSize = if (big) 20.sp else 15.sp, fontWeight = if (big) FontWeight.Bold else FontWeight.Normal, color = MuyeonColors.hint); inner() }
            },
        )
        trailing?.invoke()
    }
}

@Composable
private fun PollKindChips(kind: CommunityPollKind, onKind: (CommunityPollKind) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            CommunityPollKind.TEXT to R.string.community_poll_kind_text,
            CommunityPollKind.DATE to R.string.community_poll_kind_date,
            CommunityPollKind.IMAGE to R.string.community_poll_kind_image,
        ).forEach { (k, label) ->
            val on = k == kind
            Text(
                stringResource(label), fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                color = if (on) Color.White else MuyeonColors.textHead,
                modifier = Modifier.clip(CircleShape).background(if (on) MuyeonColors.textHead else MuyeonColors.groupedBg)
                    .clickable { onKind(k) }.padding(horizontal = 16.dp, vertical = 8.dp).testTag("community.pollCompose.kind.${k.name}"),
            )
        }
    }
}

@Composable
private fun TextOptionsEditor(texts: List<String>, onTexts: (List<String>) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        texts.forEachIndexed { i, t ->
            PollField(
                t, stringResource(R.string.community_poll_option_hint),
                { v -> onTexts(texts.toMutableList().also { it[i] = v.take(CommunityPollRules.OPTION_TEXT_MAX) }) },
                big = false, tag = "community.pollCompose.option.$i",
                trailing = if (texts.size > CommunityPollRules.OPTIONS_MIN) ({
                    Box(Modifier.size(36.dp).clickable { onTexts(texts.filterIndexed { j, _ -> j != i }) }, Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_web_close), stringResource(R.string.community_poll_option_remove), tint = MuyeonColors.hint, modifier = Modifier.size(12.dp))
                    }
                }) else null,
            )
        }
        if (texts.size < CommunityPollRules.OPTIONS_MAX) AddRow(stringResource(R.string.community_poll_add_option), "community.pollCompose.addOption") { onTexts(texts + "") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DateOptionsEditor(dates: Set<String>, onDates: (Set<String>) -> Unit) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            dates.sorted().forEach { key ->
                Row(
                    Modifier.clip(CircleShape).background(MuyeonColors.groupedBg).padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(pollDayLabel(key, long = false) ?: key, fontFamily = customFontFamily, fontSize = 14.sp, color = MuyeonColors.textHead)
                    Box(Modifier.size(28.dp).clickable { onDates(dates - key) }, Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_web_close), stringResource(R.string.community_poll_option_remove), tint = MuyeonColors.hint, modifier = Modifier.size(10.dp))
                    }
                }
            }
        }
        if (dates.size < CommunityPollRules.OPTIONS_MAX) {
            AddRow(stringResource(R.string.community_poll_date_add), "community.pollCompose.addDate") {
                showPollDatePicker(context, System.currentTimeMillis(), null) { onDates(dates + it) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImageOptionsEditor(images: List<CommunityPollImageDraft>, onAdd: (List<android.net.Uri>) -> Unit, onRemove: (String) -> Unit) {
    val left = CommunityPollRules.OPTIONS_MAX - images.size
    val many = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)) { if (it.isNotEmpty()) onAdd(it) }
    val one = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let { u -> onAdd(listOf(u)) } }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            images.forEach { img ->
                Box(Modifier.size(84.dp).clip(RoundedCornerShape(12.dp)).background(MuyeonColors.groupedBg)) {
                    AsyncImage(img.remoteUrl?.let { QuoteUi.imageUrl(it) } ?: img.localUri, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    if (img.remoteUrl == null && !img.failed) {
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)), Alignment.Center) {
                            CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                        }
                    }
                    if (img.failed) {
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)), Alignment.Center) {
                            Icon(painterResource(R.drawable.ic_chat_retry), null, tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    }
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f))
                            .clickable { onRemove(img.key) },
                        Alignment.Center,
                    ) {
                        Icon(painterResource(R.drawable.ic_web_close), stringResource(R.string.community_poll_option_remove), tint = Color.White, modifier = Modifier.size(9.dp))
                    }
                }
            }
        }
        if (left > 0) {
            AddRow(stringResource(R.string.community_poll_photo_add), "community.pollCompose.addPhoto") {
                val req = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                if (left >= 2) many.launch(req) else one.launch(req)
            }
        }
    }
}

@Composable
private fun AddRow(title: String, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, MuyeonColors.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(painterResource(R.drawable.ic_add), null, tint = MuyeonColors.textSub, modifier = Modifier.size(16.dp))
        Text(title, fontFamily = customFontFamily, fontSize = 15.sp, color = MuyeonColors.textSub)
    }
}

@Composable
private fun PollToggleRow(title: String, on: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!on) }.testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontFamily = customFontFamily, fontSize = 15.sp, color = MuyeonColors.textHead, modifier = Modifier.weight(1f))
        Switch(
            checked = on, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = MuyeonColors.primary, checkedThumbColor = Color.White),
        )
    }
}

/** 마감 시각 카드(PACERA PollEndTimeCard) — 켜면 오늘~7일 뒤 중 날짜 + 시각. 지난 시각이면 [완료]가 꺼진다. */
@Composable
private fun PollEndTimeCard(endAtMs: Long?, onToggle: (Boolean) -> Unit, onPick: (Long) -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MuyeonColors.surface).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PollToggleRow(stringResource(R.string.community_poll_end), endAtMs != null, "community.pollCompose.end", onToggle)
        if (endAtMs != null) {
            val cal = java.util.Calendar.getInstance().apply { timeInMillis = endAtMs }
            val dateText = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(cal.time)
            val timeText = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(cal.time)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EndChip(stringResource(R.string.community_poll_end_date), dateText, Modifier.weight(1f), "community.pollCompose.endDate") {
                    val now = System.currentTimeMillis()
                    val max = now + CommunityPollRules.END_MAX_DAYS * 86_400_000L
                    android.app.DatePickerDialog(context, { _, y, m, d ->
                        onPick(java.util.Calendar.getInstance().apply { timeInMillis = endAtMs; set(y, m, d) }.timeInMillis)
                    }, cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH), cal.get(java.util.Calendar.DAY_OF_MONTH)).apply {
                        datePicker.minDate = now - 1000
                        datePicker.maxDate = max
                    }.show()
                }
                EndChip(stringResource(R.string.community_poll_end_time), timeText, Modifier.weight(1f), "community.pollCompose.endTime") {
                    android.app.TimePickerDialog(context, { _, h, min ->
                        onPick(java.util.Calendar.getInstance().apply {
                            timeInMillis = endAtMs
                            set(java.util.Calendar.HOUR_OF_DAY, h); set(java.util.Calendar.MINUTE, min); set(java.util.Calendar.SECOND, 0)
                        }.timeInMillis)
                    }, cal.get(java.util.Calendar.HOUR_OF_DAY), cal.get(java.util.Calendar.MINUTE), android.text.format.DateFormat.is24HourFormat(context)).show()
                }
            }
            if (endAtMs <= System.currentTimeMillis()) {
                Text(stringResource(R.string.community_poll_end_past), fontFamily = customFontFamily, fontSize = 13.sp, color = MuyeonColors.danger)
            }
        }
    }
}

@Composable
private fun EndChip(label: String, value: String, modifier: Modifier, tag: String, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(MuyeonColors.groupedBg).clickable(onClick = onClick).padding(12.dp).testTag(tag),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, fontFamily = customFontFamily, fontSize = 12.sp, color = MuyeonColors.textSub)
        Text(value, fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = MuyeonColors.textHead)
    }
}
