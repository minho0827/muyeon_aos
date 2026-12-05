package com.muyeon.app.ui.shopdm

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.muyeon.app.ui.common.banner.TopBannerCenter
import com.muyeon.app.ui.common.banner.sentBanner

/** 브라우저 화면이 쓰는 모델 — 스타일 글·태그 상품에서 연 때만(postId 가 있을 때). 화면 수명에 붙는다. */
@Composable
fun rememberStyleDmModel(postId: Long?, tagId: Long?): StyleDmModel? {
    if (postId == null || postId <= 0) return null
    val context = LocalContext.current.applicationContext
    val vm: StyleDmViewModel = viewModel(key = "styleDm-$postId-$tagId") {
        StyleDmViewModel(ChatApiStyleDmService { com.muyeon.app.utils.TokenManager.getAccessToken(context) }, postId, tagId)
    }
    return vm.model
}

/**
 * ★ 2026-12-05 쇼핑몰 화면 위 메시지 보내기 층 — 아래 줄(StyleDmBar) + 시트(StyleDmSheet) + 보낸 뒤 위 배너.
 *   보내면 시트가 닫히고 TopBanner "○○님에게 보냈어요 [보기]" — [보기]면 그 대화방. 비로그인은 [메시지 보내기] → 로그인.
 */
@Composable
fun StyleDmLayer(model: StyleDmModel, currentUrl: String, onLogin: () -> Unit, modifier: Modifier = Modifier, hideBar: Boolean = false) {
    val state by model.state.collectAsState()
    val context = LocalContext.current
    model.pageUrl = currentUrl

    LaunchedEffect(model) {
        model.events.collect { e ->
            when (e) {
                StyleDmEvent.LoginRequired -> onLogin()
                is StyleDmEvent.Sent -> {
                    val name = e.result.recipientName.ifBlank { state.target?.recipient?.name.orEmpty() }
                    TopBannerCenter.show(sentBanner(context, name, e.result.recipientImage ?: state.target?.recipient?.image, e.result.roomId))
                }
            }
        }
    }
    // 로그인하고 돌아오면(비로그인 줄이었으면) 다시 받는다 — 이제 보낼 수 있는지 서버가 다시 정한다.
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, model) {
        val obs = LifecycleEventObserver { _, ev ->
            if (ev == Lifecycle.Event.ON_RESUME && model.state.value.target?.needsLogin == true) model.load()
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    // ★ 12-05 주문·결제 화면에서는 줄을 숨긴다(이미 열린 메시지 창은 그대로).
    androidx.compose.animation.AnimatedVisibility(
        visible = !hideBar,
        enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.slideInVertically { it },
        exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.slideOutVertically { it },
        modifier = modifier,
    ) {
        StyleDmBar(state.bar, onSend = model::openSheet)
    }
    val target = state.target
    if (state.sheetOpen && target != null) {
        StyleDmSheet(
            state = state,
            target = target,
            onDismiss = model::closeSheet,
            onInput = model::onInput,
            onSuggestion = { model.sendSuggestion(it) },
            onSend = { model.sendInput() },
            onRetry = { model.retry() },
        )
    }
}

/** 웹 내용 아래에 줄 자리를 잡아야 하는지(뼈대·줄이 보일 때). */
fun StyleDmBarState.reservesSpace(): Boolean = this !is StyleDmBarState.Hidden
