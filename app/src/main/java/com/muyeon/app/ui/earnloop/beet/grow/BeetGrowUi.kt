package com.muyeon.app.ui.earnloop.beet.grow

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.muyeon.app.R
import com.muyeon.app.ui.earnloop.BeetDex
import com.muyeon.domain.model.points.BeetChoice
import com.muyeon.domain.model.points.BeetForm

/** ★ 2026-12-25 자라는 비트에서 떠 있는 것들. [picking] = 고르는 중인 길(null 이면 시트 닫힘). */
data class BeetGrowUi(val picking: String? = null, val busy: Boolean = false, val dex: BeetDexUi? = null, val scene: BeetScene? = null)

data class BeetScene(val from: BeetForm, val to: BeetForm, val owner: String?)

sealed interface BeetDexUi {
    data object Loading : BeetDexUi
    data object Error : BeetDexUi
    data class Content(val dex: BeetDex) : BeetDexUi
}

/** 길마다 다른 것 — 그림 · 카드 바탕 · 강조색 · 눈 높이 · 볼 자리(그림 380×420 기준). 새 길은 줄 하나. */
enum class BeetLine(
    val path: String, val soft: Color, val strong: Color,
    @DrawableRes val beat: Int, @DrawableRes val beatEyes: Int, @DrawableRes val spirit: Int, @DrawableRes val guardian: Int,
    val eyeY: Float, val cheeks: List<Pair<Float, Float>>,
    @DrawableRes val spiritEyes: Int, @DrawableRes val spiritDropA: Int, @DrawableRes val spiritDropB: Int,
) {
    PEACH("PEACH", Color(0xFFFBE7EF), Color(0xFFE986AC), R.drawable.bit_grow_a3_body, R.drawable.bit_grow_a3_eyes, R.drawable.bit_grow_a4_body, R.drawable.bit_grow_a5_body, 242f, listOf(92f to 272f, 236f to 272f), R.drawable.bit_grow_a4_eyes, R.drawable.bit_grow_a4_dropa, R.drawable.bit_grow_a4_dropb),
    SKY("SKY", Color(0xFFE1F2F8), Color(0xFF4FA5C4), R.drawable.bit_grow_s3_body, R.drawable.bit_grow_s3_eyes, R.drawable.bit_grow_s4_body, R.drawable.bit_grow_s5_body, 247.5f, listOf(87f to 268f, 243f to 268f), R.drawable.bit_grow_s4_eyes, R.drawable.bit_grow_s4_dropa, R.drawable.bit_grow_s4_dropb),
    LAVENDER("LAVENDER", Color(0xFFF0E9F8), Color(0xFF9C7CC6), R.drawable.bit_grow_l3_body, R.drawable.bit_grow_l3_eyes, R.drawable.bit_grow_l4_body, R.drawable.bit_grow_l5_body, 221.5f, listOf(91f to 245f, 240f to 244f), R.drawable.bit_grow_l4_eyes, R.drawable.bit_grow_l4_dropa, R.drawable.bit_grow_l4_dropb),
    MINT("MINT", Color(0xFFEBF6E6), Color(0xFF69AC78), R.drawable.bit_grow_m3_body, R.drawable.bit_grow_m3_eyes, R.drawable.bit_grow_m4_body, R.drawable.bit_grow_m5_body, 250.5f, listOf(93f to 273f, 242f to 272f), R.drawable.bit_grow_m4_eyes, R.drawable.bit_grow_m4_dropa, R.drawable.bit_grow_m4_dropb),
    ;

    companion object {
        fun of(path: String?): BeetLine? = entries.firstOrNull { it.path == path }
    }
}

/** 그리는 데 필요한 것 한 벌. */
data class BeetArt(
    val stage: Int, @DrawableRes val body: Int, @DrawableRes val eyes: Int?, @DrawableRes val dropA: Int?, @DrawableRes val dropB: Int?,
    val eyeY: Float, val cheeks: List<Pair<Float, Float>>, val soft: Color, val strong: Color,
)

object BeetGrowRules {
    private val CommonSoft = Color(0xFFF6F0F6)
    private val CommonStrong = Color(0xFFC79BC2)
    private val drop = BeetArt(2, R.drawable.bit_grow_a2_body, R.drawable.bit_grow_a2_eyes, null, null, 244f, emptyList(), CommonSoft, CommonStrong)

    /** 모습 → 그림. 이 앱이 모르는 길이면 방울 그림(빈 자리가 되지 않게). */
    fun art(f: BeetForm): BeetArt {
        if (f.stage == 1) return BeetArt(1, R.drawable.bit_grow_a1_body, null, null, null, 0f, emptyList(), CommonSoft, CommonStrong)
        val l = BeetLine.of(f.path) ?: return drop
        return when (f.stage) {
            3 -> BeetArt(3, l.beat, l.beatEyes, null, null, l.eyeY, l.cheeks, l.soft, l.strong)
            4 -> BeetArt(4, l.spirit, l.spiritEyes, l.spiritDropA, l.spiritDropB, 152f, emptyList(), l.soft, l.strong)
            5 -> BeetArt(5, l.guardian, R.drawable.bit_grow_a5_eyes, R.drawable.bit_grow_a5_dropa, R.drawable.bit_grow_a5_dropb, 147.5f, emptyList(), l.soft, l.strong)
            else -> drop
        }
    }

    /** 이 앱에 그림이 있는 길만 고를 수 있다(나중에 는 길은 앱을 새로 받아야 보인다). */
    fun usable(choices: List<BeetChoice>): List<BeetChoice> = choices.filter { it.form.stage < 3 || BeetLine.of(it.form.path) != null }
}
