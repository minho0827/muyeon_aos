package com.muyeon.app.ui.portfolio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.muyeon.app.BuildConfig
import com.muyeon.app.ui.style.components.StyleShare
import com.muyeon.domain.model.video.PortfolioVideo

/** 프로필 공유 주소 — 웹 상세 주소와 같다. */
fun profileShareUrl(ownerId: Long, dancer: Boolean): String = "${BuildConfig.API_BASE_URL.trimEnd('/')}/${if (dancer) "dancers" else "teachers"}/$ownerId"

/** 상세 화면이 들고 있는 "지금 재생 중인 영상" — 문의 화면에 다녀와도(회전 포함) 이어진다. */
class ProfileVideoState internal constructor(private val get: () -> Int, private val set: (Int) -> Unit) {
    var index: Int
        get() = get.invoke()
        set(v) = set.invoke(v)
}

@Composable
fun rememberProfileVideoState(): ProfileVideoState {
    var i by rememberSaveable { mutableIntStateOf(-1) }
    return remember { ProfileVideoState({ i }, { i = it }) }
}

/**
 * 강사·무용수 상세 위에 뜨는 재생 화면. 신고 시트·안내보다 먼저(아래에) 그려야 그것들이 위에 뜬다.
 *  [covered] 신고 시트·안내가 떠 있음, [inquiry] 이 화면의 문의 버튼 동작(문의 버튼이 없으면 null).
 */
@Composable
fun ProfileVideoPlayer(
    state: ProfileVideoState, videos: List<PortfolioVideo>, ownerId: Long, ownerName: String, ownerImage: String?, ownerSub: String, dancer: Boolean,
    own: Boolean, covered: Boolean, onReport: (() -> Unit)?, onLogin: () -> Unit, inquiry: (() -> Unit)?,
) {
    if (state.index !in videos.indices) return
    val context = LocalContext.current
    val api = remember { PortfolioVideoApi(context) }
    val items = remember(videos) { videos.map { PlayItem(ownerId, ownerName, ownerImage, ownerSub, it) } }
    VideoPlayerScreen(
        items, state.index, onClose = { state.index = -1 }, own = own, covered = covered, scraps = api, onIndex = { state.index = it },
        actions = VideoPlayerActions(
            onReport = onReport?.let { r -> { _ -> r() } },
            onShare = { StyleShare.send(context, profileShareUrl(ownerId, dancer), ownerName) },
            // 이미 그 사람 프로필에서 열었다 — 재생만 닫는다.
            onOwner = { state.index = -1 },
            inquiry = { inquiry },
            onLogin = { onLogin() },
        ),
    )
}
