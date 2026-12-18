package com.muyeon.app.ui.invite

import android.graphics.drawable.Animatable
import android.graphics.drawable.Drawable
import android.os.Build
import android.widget.ImageView
import androidx.annotation.RawRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.muyeon.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 장면 번호(InvitePopupRules.scene) → 투명 배경 움직이는 WebP(res/raw, 400px · 15fps · 무한 반복). */
@RawRes
internal fun inviteSceneRes(scene: Int): Int = when (scene) {
    0 -> R.raw.invite_stretch_0
    1 -> R.raw.invite_stretch_1
    2 -> R.raw.invite_stretch_2
    else -> R.raw.invite_stretch_3
}

/**
 * ★ 2026-12-09 친구 초대 팝업 가운데 발레리나 영상 — 안드로이드 기본 ImageDecoder → AnimatedImageDrawable(API 28+).
 *   28 미만은 첫 장면 정지 그림. 풀기는 IO 스레드, 풀기 전·실패는 빈 자리(크기는 부르는 쪽이 고정).
 *   장식 그림이라 화면 읽기에서 뺀다.
 *   ★ 무한 반복은 파일 값에 기대지 않고 REPEAT_INFINITE 로 직접 지정, 앱이 뒤로 갔다 오면 멈춘 채 남으므로
 *     ON_RESUME 에서 다시 시작하고 ON_PAUSE 에서 멈춘다.
 */
@Composable
fun InviteStretchVideo(scene: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val res = inviteSceneRes(scene)
    val drawable by produceState<Drawable?>(null, res) {
        value = withContext(Dispatchers.IO) { runCatching { decode(context, res) }.getOrNull() }
    }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
        },
        update = { view ->
            if (view.drawable !== drawable) {
                (view.drawable as? Animatable)?.stop()
                view.setImageDrawable(drawable)
                (drawable as? Animatable)?.start()
            }
        },
        onRelease = { view -> (view.drawable as? Animatable)?.stop() },
    )
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, drawable) {
        val observer = LifecycleEventObserver { _, event ->
            val anim = drawable as? Animatable ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_RESUME -> { anim.stop(); anim.start() }
                Lifecycle.Event.ON_PAUSE -> anim.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

private fun decode(context: android.content.Context, @RawRes res: Int): Drawable? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        android.graphics.ImageDecoder.decodeDrawable(android.graphics.ImageDecoder.createSource(context.resources, res)).also {
            (it as? android.graphics.drawable.AnimatedImageDrawable)?.repeatCount = android.graphics.drawable.AnimatedImageDrawable.REPEAT_INFINITE
        }
    } else {
        android.graphics.BitmapFactory.decodeResource(context.resources, res)?.let { android.graphics.drawable.BitmapDrawable(context.resources, it) }
    }
