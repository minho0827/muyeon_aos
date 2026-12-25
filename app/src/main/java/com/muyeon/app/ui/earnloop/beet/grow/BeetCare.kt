package com.muyeon.app.ui.earnloop.beet.grow

import androidx.annotation.StringRes
import com.muyeon.app.R
import com.muyeon.domain.model.points.BeetGrowth
import com.muyeon.domain.model.points.BeetHarvestBlock
import com.muyeon.domain.model.points.BenefitBeet

/** 카드에서 지금 할 수 있는 일(순수 함수). */
internal object BeetCare {
    fun full(b: BenefitBeet) = b.goal > 0 && b.cells >= b.goal
    fun canHarvest(b: BenefitBeet, g: BeetGrowth) = b.canHarvest && g.harvestBlock == null
    /** 하트가 꽉 찬 날에도 물은 줄 수 있다(성장만 는다). */
    fun canWater(b: BenefitBeet) = !b.wateredToday
    /** 새 감정을 배울 때까지 갔나. */
    fun canLearn(g: BeetGrowth) = g.emotions?.canLearn == true
    fun canGrow(g: BeetGrowth) = canLearn(g) || (g.canEvolve && BeetLook.usable(g.choices).isNotEmpty())
    fun learned(g: BeetGrowth): Set<String> = g.emotions?.learned.orEmpty().mapTo(mutableSetOf()) { it.code }

    /** 하트 줄 오른쪽 글. */
    fun heartNote(b: BenefitBeet, g: BeetGrowth): BeetText = when {
        !full(b) -> BeetText(R.string.beet_grow_heart_left, b.goal - b.cells)
        g.harvestBlock == BeetHarvestBlock.WEEK -> BeetText(R.string.beet_grow_heart_week)
        g.harvestBlock == BeetHarvestBlock.MONTH -> BeetText(R.string.beet_grow_heart_month)
        else -> BeetText(R.string.beet_grow_heart_full)
    }

    /** 이름 아래 한 줄. */
    fun sub(g: BeetGrowth): BeetText = if (g.form.stage >= LAST) feelSub(g) else growSub(g)

    private fun feelSub(g: BeetGrowth) = when {
        g.waterNeed == 0 -> BeetText(R.string.beet_grow_all_feel)
        canLearn(g) -> BeetText(R.string.beet_grow_ready_feel)
        else -> BeetText(R.string.beet_grow_sub_feel, left(g))
    }

    private fun growSub(g: BeetGrowth) = if (g.canEvolve) BeetText(READY[g.form.stage] ?: R.string.beet_grow_ready)
    else when (g.form.stage) { 1 -> BeetText(R.string.beet_grow_sub_egg); 2 -> BeetText(R.string.beet_grow_sub_drop, left(g)); else -> BeetText(R.string.beet_grow_sub_grow, left(g)) }

    @StringRes fun growButton(g: BeetGrowth): Int = GROW.getValue(g.form.stage)

    private fun left(g: BeetGrowth) = (g.waterNeed - g.waters).coerceAtLeast(0)
    const val LAST = 5
    private val READY = mapOf(1 to R.string.beet_grow_ready_egg, 2 to R.string.beet_grow_ready_drop)
    private val GROW = mapOf(1 to R.string.beet_grow_btn_egg, 2 to R.string.beet_grow_btn_drop, 3 to R.string.beet_grow_btn_mate, 4 to R.string.beet_grow_btn_master, 5 to R.string.beet_grow_btn_feel)
}

/** 문구 자원과 숫자 하나. */
internal data class BeetText(@StringRes val res: Int, val n: Int? = null)

/** 간식 버튼 — 지금 사정에 맞는 글과 누를 수 있는지. 누르면 하는 일은 [BeetGrowHandler.snack]. */
internal sealed class BeetSnackSlot(val text: BeetText, val enabled: Boolean) {
    data object Done : BeetSnackSlot(BeetText(R.string.beet_grow_snack_done), false)
    /** 가진 것이 없음 → 비트 스토어. */
    data object Shop : BeetSnackSlot(BeetText(R.string.beet_grow_snack_get), true)
    /** 하트가 꽉 차면 줄 수 없다. */
    class Give(count: Int, full: Boolean) : BeetSnackSlot(BeetText(R.string.beet_grow_snack_count, count), !full)
    /** 서버에 간식 표가 없을 때 — 그날 미션을 하면 한 번. */
    class Plain(ready: Boolean) : BeetSnackSlot(BeetText(R.string.beet_grow_snack), ready)

    companion object {
        fun of(b: BenefitBeet, g: BeetGrowth): BeetSnackSlot {
            val bag = g.snacks
            return when {
                b.nutrientToday -> Done
                bag == null -> Plain(b.nutrientAvailable)
                bag.total <= 0 -> Shop
                else -> Give(bag.total, BeetCare.full(b))
            }
        }
    }
}
