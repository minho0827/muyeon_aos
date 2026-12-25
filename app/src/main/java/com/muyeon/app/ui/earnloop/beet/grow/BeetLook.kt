package com.muyeon.app.ui.earnloop.beet.grow

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.muyeon.app.R
import com.muyeon.app.ui.earnloop.beet.grow.draw.BubbleTint
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetAmbient
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetAnatomy
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetEyes
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetTurn
import com.muyeon.domain.model.points.BeetChoice
import com.muyeon.domain.model.points.BeetForm
import com.muyeon.domain.model.points.BeetGrowth

/** 모습 하나를 그리는 데 필요한 것 한 벌. [half] 반옆 그림(있으면 고개를 돌려 옆을 볼 수 있다). */
internal class BeetLook(
    val anatomy: BeetAnatomy, @DrawableRes val body: Int, @DrawableRes val half: Int? = null, val eyes: BeetEyes? = null, val turn: BeetTurn? = null,
    val ambient: BeetAmbient? = null, val bubble: BubbleTint = BubbleTint.PEARL, val soft: Color = CommonSoft, val strong: Color = CommonStrong,
) {
    val stage get() = anatomy.stage

    companion object {
        private val CommonSoft = Color(0xFFF6F0F6)
        private val CommonStrong = Color(0xFFC79BC2)
        /** 금이 간 알 — 깨우기 장면도 이 그림에서 갈라진다. */
        val EGG = BeetLook(BeetAnatomy.EGG, R.drawable.bit_grow_a1_body)
        /** 처음 알 — 금이 없다. */
        val EGG_WHOLE = BeetLook(BeetAnatomy.EGG, R.drawable.bit_grow_a1_whole)
        val DROP = BeetLook(BeetAnatomy.DROP, R.drawable.bit_grow_a2_body, R.drawable.bit_grow_a2_q, BeetEyes.DROP, BeetTurn.DROP)

        /** 모습 → 그림. 이 앱이 모르는 길이면 방울 그림(빈 자리가 되지 않게). */
        fun of(f: BeetForm): BeetLook = if (f.stage == 1) EGG else BeetLine.of(f.path)?.looks?.getOrNull(f.stage - 3) ?: DROP

        /** 키우는 카드 — 알은 절반을 채우기 전까지 금이 없다. */
        fun of(g: BeetGrowth): BeetLook = if (g.form.stage == 1 && g.waters * 2 < g.waterNeed) EGG_WHOLE else of(g.form)

        /** 도감 — 알은 처음 만난 모습. */
        fun first(f: BeetForm): BeetLook = if (f.stage == 1) EGG_WHOLE else of(f)

        /** 이 앱에 그림이 있는 길만 고를 수 있다(나중에 느는 길은 앱을 새로 받아야 보인다). */
        fun usable(choices: List<BeetChoice>): List<BeetChoice> = choices.filter { it.form.stage < 3 || BeetLine.of(it.form.path) != null }
    }
}

/** 네 길 — 색 · 그림 · 둘레 물방울. [looks] 는 비트 · 메이트 · 마스터. 새 길은 줄 하나. */
internal enum class BeetLine(val looks: List<BeetLook>) {
    PEACH(line(
        Color(0xFFFBE7EF), Color(0xFFE986AC), BubbleTint.PEACH, BeetAmbient.PEACH, BeetEyes.PEACH, BeetAnatomy.MASTER, R.drawable.bit_grow_a3_body,
        R.drawable.bit_grow_a4_body, R.drawable.bit_grow_a4_q, R.drawable.bit_grow_a5_body, R.drawable.bit_grow_a5_q,
    )),
    SKY(line(
        Color(0xFFE1F2F8), Color(0xFF4FA5C4), BubbleTint.SKY, BeetAmbient.SKY, BeetEyes.SKY, BeetAnatomy.MASTER_SKY, R.drawable.bit_grow_s3_body,
        R.drawable.bit_grow_s4_body, R.drawable.bit_grow_s4_q, R.drawable.bit_grow_s5_body, R.drawable.bit_grow_s5_q,
    )),
    LAVENDER(line(
        Color(0xFFF0E9F8), Color(0xFF9C7CC6), BubbleTint.LAVENDER, BeetAmbient.LAVENDER, BeetEyes.LAVENDER, BeetAnatomy.MASTER_LAVENDER, R.drawable.bit_grow_l3_body,
        R.drawable.bit_grow_l4_body, R.drawable.bit_grow_l4_q, R.drawable.bit_grow_l5_body, R.drawable.bit_grow_l5_q,
    )),
    MINT(line(
        Color(0xFFEBF6E6), Color(0xFF69AC78), BubbleTint.MINT, BeetAmbient.MINT, BeetEyes.MINT, BeetAnatomy.MASTER_MINT, R.drawable.bit_grow_m3_body,
        R.drawable.bit_grow_m4_body, R.drawable.bit_grow_m4_q, R.drawable.bit_grow_m5_body, R.drawable.bit_grow_m5_q,
    )),
    ;

    companion object { fun of(path: String?): BeetLine? = entries.firstOrNull { it.name == path } }
}

private fun line(
    soft: Color, strong: Color, tint: BubbleTint, ambient: BeetAmbient, eyes: List<BeetEyes>, master: BeetAnatomy, beat: Int, mate: Int, mateHalf: Int, last: Int, lastHalf: Int,
) = listOf(
    BeetLook(BeetAnatomy.BEAT, beat, null, eyes[0], null, null, BubbleTint.PEARL, soft, strong),
    BeetLook(BeetAnatomy.MATE, mate, mateHalf, eyes[1], BeetTurn.MATE, ambient, tint, soft, strong),
    BeetLook(master, last, lastHalf, eyes[2], BeetTurn.MASTER, ambient, tint, soft, strong),
)
