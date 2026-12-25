package com.muyeon.app.ui.earnloop.beet.grow

import com.muyeon.app.ui.earnloop.BeetDex
import com.muyeon.domain.model.points.BeetEmotion
import com.muyeon.domain.model.points.BeetForm

/** ★ 2026-12-25 비트 키우기에서 카드 위에 뜨는 것들. [picking] = 고르는 중인 모습 코드, [feeding] = 간식 고르기 시트. */
data class BeetGrowUi(
    val busy: Boolean = false, val picking: String? = null, val feeding: Boolean = false, val dex: BeetDexUi? = null, val scene: BeetSceneUi? = null,
) {
    /** 카드가 가려졌나 — 가려진 비트는 움직이지 않는다. */
    val covered get() = picking != null || feeding || dex != null || scene != null
}

/** 화면 전체를 덮는 장면. [form] 은 장면이 끝났을 때의 모습. */
sealed interface BeetSceneUi {
    val form: BeetForm

    /** 알 깨우기 · 진화. [naming] 이 있으면 인사 대신 이름 짓기. */
    data class Evolve(val from: BeetForm, override val form: BeetForm, val owner: String?, val naming: BeetNaming? = null) : BeetSceneUi
    data class Learn(override val form: BeetForm, val emotion: BeetEmotion, val line: String) : BeetSceneUi
}

/** 이름 짓기 칸. 저장에 실패해도 [text] 는 그대로 둔다. */
data class BeetNaming(val text: String = "", val saving: Boolean = false, val problem: Problem? = null) {
    enum class Problem { FAILED, BAD_WORD, TOO_LONG }
}

sealed interface BeetDexUi {
    data object Loading : BeetDexUi
    data object Error : BeetDexUi
    data class Content(val dex: BeetDex) : BeetDexUi
}
