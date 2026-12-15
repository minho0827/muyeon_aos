package com.muyeon.app.ui.bit

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract

/** 위저드 → 비트 화면 인자. answersJson = POST /quotes answers 형식(추가 작성 칸 제외). */
data class BitRefineArgs(
    val categoryId: String,
    val questionSetId: Int?,
    val targetTeacherId: String?,
    val requesterType: String,
    val answersJson: String,
    val text: String,
    /** 이어서(나가기로 돌아왔다가 다시 누름) — 있으면 GET 으로 복원. */
    val resumeRefineId: Int?,
)

/** 비트 화면 → 위저드 결과. */
sealed interface BitRefineOutcome {
    /** [이대로 저장](compose) · [이 글로 채우기](DONE) — 칸을 [text] 로 채우고 위저드에 머문다(보내지 않음). */
    data class Fill(val text: String, val refineId: Int?) : BitRefineOutcome
    /** 나가기 — 칸은 원래 글 그대로, refineId 유지(다시 누르면 이어서). */
    data class Keep(val refineId: Int?) : BitRefineOutcome
    /** 삭제하고 나가기 · 대화 없음(404) — 원래 글 그대로, refineId 버림. */
    data object Discard : BitRefineOutcome
    /** 503 CONSULT_DISABLED — 버튼 숨김, refineId 버림. */
    data object Disabled : BitRefineOutcome
}

object BitRefineKeys {
    const val CATEGORY = "bit.categoryId"
    const val SET_ID = "bit.questionSetId"
    const val TEACHER = "bit.targetTeacherId"
    const val REQUESTER = "bit.requesterType"
    const val ANSWERS = "bit.answers"
    const val TEXT = "bit.text"
    const val RESUME_ID = "bit.resumeRefineId"

    const val OUT_ACTION = "bit.out.action"
    const val OUT_TEXT = "bit.out.text"
    const val OUT_ID = "bit.out.refineId"
}

/** registerForActivityResult 계약 — 결과는 Intent extra 로만 오간다(전역 버스·지연 없음). */
class BitRefineContract : ActivityResultContract<BitRefineArgs, BitRefineOutcome?>() {
    override fun createIntent(context: Context, input: BitRefineArgs): Intent =
        Intent(context, BitRefineActivity::class.java)
            .putExtra(BitRefineKeys.CATEGORY, input.categoryId)
            .putExtra(BitRefineKeys.SET_ID, input.questionSetId ?: -1)
            .putExtra(BitRefineKeys.TEACHER, input.targetTeacherId.orEmpty())
            .putExtra(BitRefineKeys.REQUESTER, input.requesterType)
            .putExtra(BitRefineKeys.ANSWERS, input.answersJson)
            .putExtra(BitRefineKeys.TEXT, input.text)
            .putExtra(BitRefineKeys.RESUME_ID, input.resumeRefineId ?: -1)

    override fun parseResult(resultCode: Int, intent: Intent?): BitRefineOutcome? =
        if (resultCode != Activity.RESULT_OK || intent == null) null else decode(intent)

    companion object {
        fun encode(outcome: BitRefineOutcome): Intent = Intent().apply {
            when (outcome) {
                is BitRefineOutcome.Fill -> {
                    putExtra(BitRefineKeys.OUT_ACTION, "FILL")
                    putExtra(BitRefineKeys.OUT_TEXT, outcome.text)
                    putExtra(BitRefineKeys.OUT_ID, outcome.refineId ?: -1)
                }
                is BitRefineOutcome.Keep -> {
                    putExtra(BitRefineKeys.OUT_ACTION, "KEEP")
                    putExtra(BitRefineKeys.OUT_ID, outcome.refineId ?: -1)
                }
                BitRefineOutcome.Discard -> putExtra(BitRefineKeys.OUT_ACTION, "DISCARD")
                BitRefineOutcome.Disabled -> putExtra(BitRefineKeys.OUT_ACTION, "DISABLED")
            }
        }

        fun decode(intent: Intent): BitRefineOutcome? {
            val id = intent.getIntExtra(BitRefineKeys.OUT_ID, -1).takeIf { it > 0 }
            return when (intent.getStringExtra(BitRefineKeys.OUT_ACTION)) {
                "FILL" -> BitRefineOutcome.Fill(intent.getStringExtra(BitRefineKeys.OUT_TEXT).orEmpty(), id)
                "KEEP" -> BitRefineOutcome.Keep(id)
                "DISCARD" -> BitRefineOutcome.Discard
                "DISABLED" -> BitRefineOutcome.Disabled
                else -> null
            }
        }
    }
}

/**
 * 위저드가 결과를 받았을 때 칸·링크를 어떻게 바꿀지(순수 함수 — 시험 대상).
 *  이번 대화가 refine 을 남기지 않았으면(Keep(null)·Discard) 칸을 채웠던 예전 링크는 그대로 둔다 — 칸 글이 그 refine 의 글이라서.
 */
object BitOutcomeReducer {
    data class Applied(val newText: String?, val link: BitDetailRules.Link?, val bitEnabled: Boolean)

    fun apply(outcome: BitRefineOutcome?, currentText: String, currentLink: BitDetailRules.Link?, bitEnabled: Boolean): Applied {
        val filledLink = currentLink?.takeIf { it.filled }
        return when (outcome) {
            null -> Applied(null, currentLink, bitEnabled)
            is BitRefineOutcome.Fill -> {
                val text = BitDetailRules.clamp(outcome.text)
                Applied(text, outcome.refineId?.let { BitDetailRules.Link(it, text, filled = true) } ?: filledLink, bitEnabled)
            }
            is BitRefineOutcome.Keep -> Applied(null, outcome.refineId?.let { BitDetailRules.Link(it, currentText, filled = false) } ?: filledLink, bitEnabled)
            BitRefineOutcome.Discard -> Applied(null, filledLink, bitEnabled)
            BitRefineOutcome.Disabled -> Applied(null, filledLink, false)
        }
    }
}
