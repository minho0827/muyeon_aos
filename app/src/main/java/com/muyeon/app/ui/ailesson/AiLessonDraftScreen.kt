package com.muyeon.app.ui.ailesson

import androidx.compose.ui.draw.drawBehind
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.muyeon.app.R
import com.muyeon.app.ui.ailesson.components.AiBottomBar
import com.muyeon.app.ui.ailesson.components.AiInk
import com.muyeon.app.ui.ailesson.components.AiOutlineButton
import com.muyeon.app.ui.ailesson.components.AiPill
import com.muyeon.app.ui.ailesson.components.AiPrimaryButton
import com.muyeon.app.ui.ailesson.components.AiTopBar
import com.muyeon.app.ui.ailesson.components.aiClick
import com.muyeon.app.ui.ailesson.components.aiText
import com.muyeon.app.ui.ailesson.components.templateMeta
import com.muyeon.app.ui.common.MuyeonDialog
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind
import kotlinx.coroutines.launch

/** L5 AI 초안 — 탭: 레슨 글 · 사진 · 홍보 문구. [수정]→칸별 입력 + 이 부분만 다시 쓰기. */
@Composable
fun AiLessonDraftScreen(vm: AiLessonViewModel, onBack: () -> Unit, onRedo: () -> Unit, onRegister: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    val draft = s.gen.valueOrNull() ?: return
    val pick = s.pick ?: return
    val context = LocalContext.current
    var askRedo by rememberSaveable { mutableStateOf(false) }
    val pager = rememberPagerState { 3 }
    val scope = rememberCoroutineScope()
    val album = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(AiLessonLimits.MAX_PHOTOS)) { uris ->
        uris.forEach { persist(context, it) }
        vm.addAlbum(uris.map { it.toString() })
    }
    val labels = bodyLabels()
    Column(Modifier.fillMaxSize().background(Color.White).imePadding()) {
        AiTopBar(stringResource(R.string.ai_lesson_draft_title), onBack = onBack)
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(R.string.ai_lesson_tab_post, R.string.ai_lesson_tab_photos, R.string.ai_lesson_tab_promo).forEachIndexed { i, r ->
                AiPill(stringResource(r), pager.currentPage == i, "ai.tab.$i") { scope.launch { pager.animateScrollToPage(i) } }
            }
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
            when (page) {
                0 -> PostTab(vm, s, draft, pick)
                1 -> PhotosTab(vm, s, onAlbum = { album.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) })
                else -> PromoTab(vm, draft)
            }
        }
        AiBottomBar {
            AiOutlineButton(stringResource(R.string.ai_lesson_redo, draft.redoLeft), enabled = draft.redoLeft > 0, tag = "ai.redo", modifier = Modifier.weight(1f)) {
                if (s.edited || s.editing) askRedo = true else onRedo()
            }
            AiPrimaryButton(stringResource(R.string.ai_lesson_register), enabled = true, tag = "ai.register", modifier = Modifier.weight(1f)) {
                if (vm.openCompose(labels)) onRegister()
            }
        }
    }
    if (askRedo) {
        MuyeonDialog(
            title = stringResource(R.string.ai_lesson_redo_title),
            message = stringResource(R.string.ai_lesson_redo_message),
            actions = listOf(
                MuyeonDialogAction(stringResource(R.string.ai_lesson_redo_confirm), MuyeonDialogKind.PRIMARY) { onRedo() },
                MuyeonDialogAction(stringResource(R.string.ai_lesson_cancel), MuyeonDialogKind.CANCEL),
            ),
            onDismiss = { askRedo = false },
        )
    }
}

@Composable
fun bodyLabels(): AiBodyLabels {
    val who = stringResource(R.string.ai_lesson_field_who)
    val cur = stringResource(R.string.ai_lesson_field_cur)
    val prep = stringResource(R.string.ai_lesson_prep_line, "%s")
    return AiBodyLabels(who, cur) { prep.replace("%s", it) }
}

/** 앨범 사진 읽기 권한을 남긴다(앱을 껐다 켜도 임시 저장 글의 사진이 보이게). */
internal fun persist(context: Context, uri: Uri) {
    runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
}

@Composable
private fun PostTab(vm: AiLessonViewModel, s: AiFlowState, d: AiDraft, pick: PickedTemplate) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).testTag("ai.draft.post")) {
        Column(
            Modifier.padding(top = 4.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AiInk.or50)
                .border(1.5.dp, AiInk.or200, RoundedCornerShape(14.dp)).padding(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (s.edited) R.string.ai_lesson_draft_label_edited else R.string.ai_lesson_draft_label),
                    style = aiText(12, FontWeight.Bold), color = AiInk.or700, modifier = Modifier.weight(1f).testTag("ai.draft.label"),
                )
                FeedbackButton(R.string.ai_lesson_feedback_good, R.string.ai_lesson_feedback_good_desc, s.feedback == true) { vm.sendFeedback(true) }
                FeedbackButton(R.string.ai_lesson_feedback_bad, R.string.ai_lesson_feedback_bad_desc, s.feedback == false) { vm.sendFeedback(false) }
                Box(
                    Modifier.padding(start = 6.dp).height(32.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (s.editing) AiInk.or500 else Color.White)
                        .border(1.dp, if (s.editing) AiInk.or500 else AiInk.line, RoundedCornerShape(16.dp))
                        .aiClick { if (s.editing) vm.finishEdit() else vm.startEdit() }.padding(horizontal = 14.dp).testTag("ai.edit"),
                    Alignment.Center,
                ) {
                    Text(stringResource(if (s.editing) R.string.ai_lesson_edit_done else R.string.ai_lesson_edit), style = aiText(13, FontWeight.SemiBold), color = if (s.editing) Color.White else AiInk.body)
                }
            }
            Column(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.White).padding(12.dp)) {
                if (s.editing) DraftEdit(vm, s) else DraftView(d, pick, s.price)
            }
        }
        Text(stringResource(R.string.ai_lesson_disclaimer), style = aiText(12), color = AiInk.hint, modifier = Modifier.padding(top = 6.dp, bottom = 20.dp))
    }
}

@Composable
private fun FeedbackButton(emoji: Int, desc: Int, on: Boolean, onClick: () -> Unit) {
    val d = stringResource(desc)
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(if (on) AiInk.or100 else Color.Transparent)
            .aiClick(onClick = onClick).semantics { contentDescription = d; selected = on },
        Alignment.Center,
    ) { Text(stringResource(emoji), style = aiText(15)) }
}

@Composable
private fun DraftView(d: AiDraft, pick: PickedTemplate, price: PriceChoice) {
    val body = aiText(13, line = 1.6f)
    Text(d.title, style = aiText(15, FontWeight.Bold), color = AiInk.head, modifier = Modifier.testTag("ai.draft.title"))
    val meta = listOfNotNull(pick.genreName, templateMeta(pick.template), AiLessonPrice.value(price)?.let { "1회 " + AiLessonPrice.label(it) }).joinToString(" · ")
    Text(meta, style = aiText(12), color = AiInk.sub)
    Text(d.description, style = body, color = AiInk.body, modifier = Modifier.padding(top = 12.dp).testTag("ai.draft.desc"))
    if (d.recommendFor.isNotEmpty()) {
        Text(stringResource(R.string.ai_lesson_field_who), style = aiText(13, FontWeight.Bold), color = AiInk.head, modifier = Modifier.padding(top = 12.dp))
        Text(d.recommendFor.joinToString("\n") { "· $it" }, style = body, color = AiInk.body, modifier = Modifier.testTag("ai.draft.who"))
    }
    if (d.curriculum.isNotEmpty()) {
        Text(stringResource(R.string.ai_lesson_field_cur), style = aiText(13, FontWeight.Bold), color = AiInk.head, modifier = Modifier.padding(top = 12.dp))
        Text(d.curriculum.joinToString(" · "), style = body, color = AiInk.body, modifier = Modifier.testTag("ai.draft.cur"))
    }
    if (d.preparation.isNotEmpty()) {
        Text(stringResource(R.string.ai_lesson_prep_line, d.preparation), style = body, color = AiInk.body, modifier = Modifier.padding(top = 12.dp).testTag("ai.draft.prep"))
    }
}

@Composable
private fun DraftEdit(vm: AiLessonViewModel, s: AiFlowState) {
    val labels = mapOf(
        DraftField.TITLE to R.string.ai_lesson_field_title, DraftField.DESCRIPTION to R.string.ai_lesson_field_desc,
        DraftField.RECOMMEND_FOR to R.string.ai_lesson_field_who, DraftField.CURRICULUM to R.string.ai_lesson_field_cur,
        DraftField.PREPARATION to R.string.ai_lesson_field_prep,
    )
    DraftField.entries.forEach { f ->
        Column(Modifier.padding(bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(labels.getValue(f)), style = aiText(12, FontWeight.Bold), color = Color(0xFF4D4F53), modifier = Modifier.weight(1f))
                val busy = f in s.rewriting
                Text(
                    stringResource(if (busy) R.string.ai_lesson_rewriting else R.string.ai_lesson_rewrite), style = aiText(12, FontWeight.SemiBold), color = AiInk.or700,
                    modifier = Modifier.aiClick(enabled = !busy) { vm.rewrite(f) }.padding(vertical = 6.dp).testTag("ai.rewrite.${f.key}"),
                )
            }
            BasicTextField(
                value = s.editBuf[f].orEmpty(),
                onValueChange = { vm.editField(f, it) },
                singleLine = !f.multiLine,
                textStyle = aiText(13, if (f == DraftField.TITLE) FontWeight.SemiBold else FontWeight.Normal, 1.5f).copy(color = AiInk.head),
                cursorBrush = SolidColor(AiInk.or500),
                keyboardOptions = KeyboardOptions(imeAction = if (f.multiLine) ImeAction.Default else ImeAction.Next),
                modifier = Modifier.padding(top = 4.dp).fillMaxWidth().heightIn(min = if (f.multiLine) 72.dp else 40.dp)
                    .clip(RoundedCornerShape(8.dp)).border(1.5.dp, AiInk.or200, RoundedCornerShape(8.dp)).padding(8.dp)
                    .testTag("ai.field.${f.key}"),
            )
        }
    }
    Text(stringResource(R.string.ai_lesson_who_hint), style = aiText(12), color = AiInk.hint)
}

@Composable
private fun PhotosTab(vm: AiLessonViewModel, s: AiFlowState, onAlbum: () -> Unit) {
    val info = s.info.valueOrNull()
    val mine = if (s.uses("photos")) info?.photos.orEmpty() else emptyList()
    val all = s.album + mine
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text(
            stringResource(if (s.uses("photos")) R.string.ai_lesson_photos_hint else R.string.ai_lesson_photos_hint_excluded),
            style = aiText(12), color = AiInk.sub, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
        )
        LazyVerticalGrid(
            GridCells.Fixed(3), Modifier.fillMaxSize().testTag("ai.photos"),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            item {
                // ★ 12-17 사진 칸과 같은 정사각형 · 점선(1.5dp, 5/4) OR200 · 둥글기 8 · 더하기 아이콘 위 글 아래(iOS 와 같다).
                Column(
                    Modifier.fillMaxWidth().aspectRatio(1f).drawBehind {
                        drawRoundRect(
                            AiInk.or200, cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = 1.5.dp.toPx(),
                                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
                            ),
                        )
                    }.clip(RoundedCornerShape(8.dp)).aiClick(onClick = onAlbum).testTag("ai.photos.album"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                ) {
                    androidx.compose.material3.Icon(painterResource(R.drawable.ic_add), null, tint = AiInk.or500, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.ai_lesson_photos_album), style = aiText(11, FontWeight.SemiBold), color = AiInk.or700, textAlign = TextAlign.Center)
                }
            }
            items(all, key = { it }) { src ->
                val n = s.picks.indexOf(src) + 1
                PhotoCell(src, n, Modifier.fillMaxWidth().testTag("ai.photo.${all.indexOf(src)}")) { vm.togglePick(src) }
            }
        }
    }
}

@Composable
private fun PhotoCell(src: String, number: Int, modifier: Modifier, onClick: () -> Unit) {
    val desc = stringResource(R.string.ai_lesson_photo_pick_desc, number)
    Box(
        modifier.aspectRatio(1f).clip(RoundedCornerShape(8.dp)).background(AiInk.or100).aiClick(onClick = onClick)
            .semantics { selected = number > 0; if (number > 0) contentDescription = desc },
    ) {
        AiImage(src, Modifier.fillMaxSize())
        Box(
            Modifier.align(Alignment.TopEnd).padding(5.dp).size(20.dp).clip(CircleShape)
                .background(if (number > 0) AiInk.or500 else Color.Black.copy(alpha = 0.15f))
                .border(1.5.dp, if (number > 0) AiInk.or500 else Color.White, CircleShape),
            Alignment.Center,
        ) { if (number > 0) Text("$number", style = aiText(10, FontWeight.Bold), color = Color.White) }
    }
}

/** 사진 — 불러오는 중 · 실패 모두 주황 톤 자리(OR50 바탕 + 사진 아이콘 OR300). Coil 캐시. */
@Composable
fun AiImage(src: String, modifier: Modifier) {
    var failed by remember(src) { mutableStateOf(false) }
    Box(modifier.background(AiInk.or50), contentAlignment = Alignment.Center) {
        AsyncImage(
            model = if (src.startsWith("content:") || src.startsWith("file:")) Uri.parse(src) else com.muyeon.app.ui.quote.QuoteUi.imageUrl(src),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            onState = { failed = it is coil3.compose.AsyncImagePainter.State.Error },
            modifier = Modifier.fillMaxSize(),
        )
        if (failed) {
            androidx.compose.material3.Icon(
                painterResource(R.drawable.ic_chat_photos), null, tint = AiInk.or300,
                modifier = Modifier.fillMaxSize(0.28f).testTag("ai.image.fallback"),
            )
        }
    }
}

@Composable
private fun PromoTab(vm: AiLessonViewModel, d: AiDraft) {
    val context = LocalContext.current
    val text = listOf(d.promoText, d.hashtags.joinToString(" ") { if (it.startsWith("#")) it else "#$it" }).filter { it.isNotBlank() }.joinToString("\n")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Column(
            Modifier.padding(top = 4.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AiInk.or50)
                .border(1.5.dp, AiInk.or200, RoundedCornerShape(14.dp)).padding(12.dp),
        ) {
            Text(stringResource(R.string.ai_lesson_tab_promo), style = aiText(12, FontWeight.Bold), color = AiInk.or700)
            Text(
                text, style = aiText(13, line = 1.6f), color = AiInk.body,
                modifier = Modifier.padding(top = 6.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.White).padding(12.dp).testTag("ai.promo.text"),
            )
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AiOutlineButton(stringResource(R.string.ai_lesson_promo_copy), true, "ai.promo.copy", Modifier.weight(1f)) {
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("promo", text))
                    vm.toast(R.string.ai_lesson_promo_copied)
                }
                AiPrimaryButton(stringResource(R.string.ai_lesson_promo_share), true, "ai.promo.share", Modifier.weight(1f)) {
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
                }
            }
        }
    }
}
