package com.muyeon.app.ui.earnloop.beet.grow.store

import androidx.annotation.DrawableRes
import com.muyeon.app.R

/** 간식 그림. 이 앱이 모르는 간식은 젤리 그림으로 보인다. */
internal object BeetSnackArt {
    private val ART = mapOf(
        "jelly" to R.drawable.ic_beet_snack_jelly, "star" to R.drawable.ic_beet_snack_star, "lemon" to R.drawable.ic_beet_snack_lemon, "cloud" to R.drawable.ic_beet_snack_cloud,
        "pudding" to R.drawable.ic_beet_snack_pudding, "rainbow" to R.drawable.ic_beet_snack_rainbow, "cake" to R.drawable.ic_beet_snack_cake,
    )
    @DrawableRes fun of(code: String?): Int = ART[code] ?: R.drawable.ic_beet_snack_jelly
}
