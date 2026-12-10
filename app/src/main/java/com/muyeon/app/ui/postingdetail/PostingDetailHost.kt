package com.muyeon.app.ui.postingdetail

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.BuildConfig
import com.muyeon.app.R
import com.muyeon.app.result.findActivity
import com.muyeon.app.ui.common.NativeHttp
import com.muyeon.app.ui.common.jBool
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.components.TopBarIconButton
import com.muyeon.app.ui.jobposting.JobPostingApi
import com.muyeon.app.ui.jobposting.PostingOwnerBar
import com.muyeon.app.ui.jobposting.PostingRef
import com.muyeon.app.ui.jobposting.rememberPostingActions
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.app.webview.NativeActionRouter
import kotlinx.coroutines.launch
import org.json.JSONObject

/** 상세에서 밖으로 나가는 길 — 부모(내비게이션)가 준다. */
class PostingDetailNav(
    val onBack: () -> Unit,
    /** 같은 종류 다른 공고 — 위에 쌓는다. */
    val onOpenPosting: (Int) -> Unit,
    /** 앱 안 주소(받은 지원 · 목록 탭). */
    val onOpenPath: (String) -> Unit,
    val onLogin: () -> Unit,
    val onEdit: () -> Unit,
    val onWriteResume: () -> Unit,
)

/** 다 받은 공고 화면이 쓰는 것 묶음. */
internal class LoadedPosting(
    val vm: PostingDetailViewModel,
    val state: PostingDetailState,
    val content: PostingContent.Loaded,
    val nav: PostingDetailNav,
    val scroll: ScrollState,
    /** 지금 시각 — 마감이 지나거나 화면이 다시 보이면 바뀐다. */
    val now: Long,
    val onTimeUp: () -> Unit,
    private val guard: (() -> Unit) -> Unit,
) {
    val json: JSONObject get() = content.json
    val owner: Boolean = vm.isOwner(content.json)
    val pendingOwner: Boolean = owner && content.json.jBool("pendingVerification")

    fun open(id: Int) = guard { nav.onOpenPosting(id) }
    fun path(path: String) = guard { nav.onOpenPath(path) }
    fun url(context: Context, url: String) = guard { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
    fun once(block: () -> Unit) = guard(block)
}

/**
 * 공고 상세 세 화면의 틀 — 위 바·상태(불러오는 중·다시 시도·없는 공고·본문)·시트·작성자 하단 바.
 *  [title] 공유할 제목, [mini] 비슷한 공고 한 줄, [loaded] 종류마다 다른 본문.
 */
@Composable
internal fun PostingDetailHost(
    vm: PostingDetailViewModel,
    nav: PostingDetailNav,
    title: (JSONObject) -> String,
    mini: (JSONObject, Long) -> MiniPosting,
    loaded: @Composable (LoadedPosting) -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scroll = rememberPostingScroll()
    val guard = rememberTapGuard()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LifecycleResumeEffect(vm) {
        now = System.currentTimeMillis()
        vm.onResume()
        onPauseOrDispose { }
    }
    PostingEvents(vm, nav)

    Column(Modifier.fillMaxSize().background(AppColors.Surface)) {
        val content = state.content
        val json = (content as? PostingContent.Loaded)?.json
        MainTopBar(stringResource(vm.kind.title), primary = false, onBack = nav.onBack) {
            if (json != null && !(vm.isOwner(json) && json.jBool("pendingVerification"))) {
                TopBarIconButton(R.drawable.ic_shop_share, stringResource(R.string.posting_share), primary = false,
                    onClick = { guard { share(context, title(json), vm) } })
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (content) {
                PostingContent.Loading -> PostingLoading()
                is PostingContent.Failed -> PostingFailed(content.message) { vm.load() }
                is PostingContent.Gone -> PostingGone(vm.kind, content, { mini(it, now) }, { guard { nav.onOpenPath("/${vm.kind.path}") } }, { guard { nav.onOpenPosting(it) } })
                is PostingContent.Loaded -> loaded(LoadedPosting(vm, state, content, nav, scroll, now, { now = System.currentTimeMillis() }, guard))
            }
        }
    }
    PostingOverlays(vm, state, token = { NativeHttp(context).token() }, onWriteResume = nav.onWriteResume)
}

/** 스크롤 본문 + 하단 바. [overlay] 는 본문 위에 붙는 것(붙는 탭). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PostingDetailFrame(
    p: LoadedPosting,
    button: BarButton,
    onAction: (BarAction) -> Unit,
    overlay: @Composable BoxScope.() -> Unit = {},
    body: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            PullToRefreshBox(p.state.refreshing, onRefresh = { p.vm.load(pull = true) }, modifier = Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().verticalScroll(p.scroll).testTag("posting.scroll")) {
                    body()
                    Spacer(Modifier.height(Dimensions.emptyBottom))
                }
            }
            overlay()
            val far by remember(p.scroll) { derivedStateOf { p.scroll.value > TO_TOP_PX } }
            if (far) ToTopButton({ scope.launch { p.scroll.animateScrollTo(0) } }, Modifier.align(Alignment.BottomEnd).padding(Dimensions.floatingMargin))
        }
        if (p.owner) OwnerBar(p) else PostingApplyBar(button, p.state.liked, p.state.busy, p.vm::toggleLike, onAction)
    }
}

/** 작성자 하단 — 내 공고 관리와 같은 삭제·마감·수정. */
@Composable
private fun OwnerBar(p: LoadedPosting) {
    val context = LocalContext.current
    val api = remember { JobPostingApi(NativeHttp(context).token()) }
    val actions = rememberPostingActions(api) { _, change -> p.vm.onOwnerChange(change) }
    val ref = PostingRef(p.vm.kind.code, p.vm.id)
    PostingOwnerBar(
        open = p.json.optString("status").let { it.isEmpty() || it == "OPEN" }, busy = actions.busy,
        onDelete = { actions.requestDelete(ref) }, onClose = { actions.requestClose(ref) }, onEdit = { p.once(p.nav.onEdit) },
    )
    actions.Dialogs()
}

// ── 상태별 화면 ──

@Composable
private fun PostingLoading() {
    Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = AppColors.Primary) }
}

@Composable
private fun PostingFailed(message: String?, onRetry: () -> Unit) =
    EmptyView(stringResource(R.string.posting_load_failed), content = message, buttonText = stringResource(R.string.common_retry), onButton = onRetry)

/** 없어진 공고 — 서버 문구 + [다른 공고 보기] + 비슷한 공고. */
@Composable
private fun PostingGone(kind: DetailKind, c: PostingContent.Gone, mini: (JSONObject) -> MiniPosting, onBrowse: () -> Unit, onOpen: (Int) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        EmptyView(c.message, buttonText = stringResource(R.string.posting_browse_others), onButton = onBrowse)
        SimilarSection(kind, c.similar.map(mini), onOpen)
        Spacer(Modifier.height(Dimensions.sectionGap))
    }
}

@Composable
private fun PostingEvents(vm: PostingDetailViewModel, nav: PostingDetailNav) {
    val context = LocalContext.current
    val current by rememberUpdatedState(nav)
    LaunchedEffect(vm) {
        vm.events.collect { e ->
            when (e) {
                is PostingEvent.Toast -> Toast.makeText(context, e.res, Toast.LENGTH_SHORT).show()
                is PostingEvent.Message -> Toast.makeText(context, e.text, Toast.LENGTH_LONG).show()
                PostingEvent.Login -> current.onLogin()
                is PostingEvent.OpenRoom -> context.findActivity()?.let { NativeActionRouter.open(it, "openChatRoom", JSONObject().put("roomId", e.roomId.toString())) }
                PostingEvent.Close -> current.onBack()
            }
        }
    }
}

private fun share(context: Context, title: String, vm: PostingDetailViewModel) {
    val text = listOf(title, "${BuildConfig.API_BASE_URL}/${vm.kind.path}/${vm.id}").filter { it.isNotBlank() }.joinToString("\n")
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    runCatching { context.startActivity(Intent.createChooser(send, null)) }
}

/** 연타 막기 — 화면을 옮기는 누름은 잠깐 동안 한 번만. */
@Composable
private fun rememberTapGuard(): (() -> Unit) -> Unit = remember {
    var last = 0L
    { block ->
        val t = android.os.SystemClock.elapsedRealtime()
        if (t - last > TAP_GAP_MS) { last = t; block() }
    }
}

/**
 * 스크롤 — 다른 화면에 다녀와도 보던 자리. 앱이 죽었다 살아나 내용이 나중에 채워지면, 채워지는 만큼 다시 그 자리로 내린다
 *  (손으로 움직이면 그만둔다).
 */
@Composable
private fun rememberPostingScroll(): ScrollState {
    val scroll = rememberScrollState()
    var target by remember { mutableIntStateOf(scroll.value) }
    LaunchedEffect(scroll) {
        launch { scroll.interactionSource.interactions.collect { if (it is DragInteraction.Start) target = 0 } }
        snapshotFlow { scroll.maxValue }.collect { max ->
            if (target > 0 && max != Int.MAX_VALUE && scroll.value < target) scroll.scrollTo(minOf(target, max))
        }
    }
    return scroll
}

private const val TO_TOP_PX = 1600
private const val TAP_GAP_MS = 700L
