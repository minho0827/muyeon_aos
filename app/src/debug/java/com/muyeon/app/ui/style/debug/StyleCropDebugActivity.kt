package com.muyeon.app.ui.style.debug

import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.muyeon.app.theme.MuyeonTheme
import com.muyeon.app.ui.style.StyleWriteScreen
import com.muyeon.app.ui.style.StyleWriteViewModel
import com.muyeon.app.ui.style.write.StyleRatio
import com.muyeon.app.ui.style.write.StyleUploader
import com.muyeon.app.ui.style.write.StyleWriteFiles
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.style.StyleComposeOption
import com.muyeon.domain.model.style.StyleComposeOptions
import com.muyeon.domain.model.style.StyleUserProduct
import com.muyeon.domain.model.style.StyleUserProductsPage
import com.muyeon.domain.repository.StyleRepository
import com.muyeon.domain.usecase.style.StyleComposeUseCase
import com.muyeon.domain.usecase.style.StylePostUseCase
import com.muyeon.domain.usecase.style.WriteStylePostUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.lang.reflect.Proxy

/**
 * ★ 2026-12-10 디버그 빌드 전용 — 로그인·서버 없이 스타일 올리기(고르기 → 태그 → 글쓰기)를 진짜 화면·진짜 ViewModel 로 연다.
 *   사진은 코드로 만들고([StyleCropSamples]), 서버 자리는 모두 실패하는 가짜, 쓰던 글 폴더도 따로라 실제 쓰던 글을 건드리지 않는다.
 *
 *   adb shell am start -S -n com.muyeon.app/.ui.style.debug.StyleCropDebugActivity
 *     --es photos tall             portrait | tall | landscape | square | panorama | all(기본)
 *     --es ratio SQUARE            시작 비율 SQUARE | PORTRAIT(기본) | LANDSCAPE — 주면 캡슐 강조는 하지 않는다
 *     --ei repeat 8                같은 사진을 여러 번(마지막 줄 스크롤 확인)
 *     --ez multi true              여러 장 고르기(기본은 사진이 한 장일 때 끔)
 *
 *   상태는 로그로: adb logcat -s StyleCropDebug   · 시험 이름(testTag)은 uiautomator resource-id 로 보인다.
 *   "내가 태그한 상품"에 가짜 상품 둘이 있어 누르면 바로 태그가 붙는다. [등록]은 올리기 실패로 끝난다.
 */
class StyleCropDebugActivity : ComponentActivity() {
    private val vm: StyleWriteViewModel by viewModels {
        viewModelFactory {
            initializer {
                val dir = File(cacheDir, "style_crop_debug").apply { deleteRecursively(); mkdirs() }
                val files = StyleWriteFiles(applicationContext, { dir }, { Uri.parse(it).path.orEmpty() })
                val write = WriteStylePostUseCase(repo)
                val uploader = StyleUploader(write, tokens, files, upload = { _, _ -> Result.failure(java.io.IOException("debug")) })
                StyleWriteViewModel(
                    null, false, createSavedStateHandle(), StylePostUseCase(repo), write, StyleComposeUseCase(repo), tokens, files, uploader,
                ).apply { autoPickDone = true }
            }
        }
    }

    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (vm.state.value.picks.isEmpty()) seed()
        lifecycleScope.launch {
            vm.state.collect { s ->
                Log.i(TAG, "step=${s.step} ratio=${s.ratio} crops=${s.crops} images=${s.images.map { "${it.photo.width}x${it.photo.height} ${it.photo.url.substringAfterLast('/')} tags=${it.tags.map { t -> t.x to t.y }}" }}")
            }
        }
        setContent {
            MuyeonTheme {
                Box(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
                    StyleWriteScreen(editId = null, resume = false, onBack = { finish() }, onDone = { finish() }, onPosted = { finish() }, vm = vm)
                }
            }
        }
    }

    private fun seed() = lifecycleScope.launch {
        val kinds = StyleCropSamples.kinds(intent.getStringExtra("photos") ?: "all")
        val one = withContext(Dispatchers.IO) { kinds.map { Uri.fromFile(StyleCropSamples.file(cacheDir, it)) } }
        val uris = List(intent.getIntExtra("repeat", 1).coerceIn(1, 20)) { one }.flatten()
        vm.onPicked(uris)
        vm.state.first { it.importing == 0 && it.selection.preview != null }
        vm.setMulti(intent.getBooleanExtra("multi", uris.size > 1))
        intent.getStringExtra("ratio")?.let { vm.setRatio(StyleRatio.of(it)) }
    }

    private val tokens = object : TokenStore {
        override fun accessToken(): String? = null
        override fun myUserId(): Long? = 1
    }

    /** 서버 없음 — 모두 실패. "내가 태그한 상품" 둘과 카테고리만 가짜. */
    private val repo = Proxy.newProxyInstance(StyleRepository::class.java.classLoader, arrayOf(StyleRepository::class.java)) { _, m, _ ->
        when (m.name) {
            "userProducts" -> ApiResult.Success(StyleUserProductsPage(PRODUCTS, null, null))
            // ★ 12-23 글쓰기 카테고리 칸을 보려고(서버는 관리자 칩에서 준다).
            "composeOptions" -> ApiResult.Success(StyleComposeOptions(emptyList(), emptyList(), listOf(StyleComposeOption("", "스타일"), StyleComposeOption("CLOTHING", "의류"))))
            else -> ApiResult.Error(java.io.IOException("debug"), "debug")
        }
    } as StyleRepository

    private companion object {
        const val TAG = "StyleCropDebug"
        val PRODUCTS = listOf("레오타드" to 39000, "스커트" to 25000).mapIndexed { i, (n, p) ->
            StyleUserProduct(i.toLong(), 0, "TEST", null, n, "https://muyeon.co.kr/$i", null, p, null)
        }
    }
}
