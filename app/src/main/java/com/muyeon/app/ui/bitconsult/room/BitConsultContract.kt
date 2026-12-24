package com.muyeon.app.ui.bitconsult.room

import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import com.muyeon.app.result.ResultKeys

/** 상담 방에서 돌아온 결과 — [openQuote] = 비트가 [견적서 보기]로 보냈다. */
data class BitConsultOutcome(val openQuote: Boolean)

/** 상담 방 여는 계약(Activity Result API) — 완료 화면 · 요청 상세가 쓴다. */
class BitConsultContract : ActivityResultContract<Int, BitConsultOutcome>() {
    override fun createIntent(context: Context, input: Int): Intent =
        Intent(context, BitConsultActivity::class.java).putExtra(EXTRA_ROOM_ID, input).putExtra(ResultKeys.EXTRA_FROM_NATIVE, true)

    override fun parseResult(resultCode: Int, intent: Intent?): BitConsultOutcome =
        BitConsultOutcome(openQuote = intent?.getBooleanExtra(FLAG_OPEN_QUOTE, false) == true)

    companion object {
        const val EXTRA_ROOM_ID = "bitConsult.roomId"
        const val FLAG_OPEN_QUOTE = "bitConsult.openQuote"
    }
}
