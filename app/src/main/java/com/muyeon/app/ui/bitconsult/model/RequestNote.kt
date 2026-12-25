package com.muyeon.app.ui.bitconsult.model

import org.json.JSONObject

/** 강사에게 요청할 때 상담 정리를 어떻게 할지 — 서버 `noteItemId`. */
sealed interface RequestNote {
    /** 물을 정리가 없었다 — 견적서에 이미 넣은 정리가 있으면 서버가 따라 붙인다. */
    data object NotAsked : RequestNote
    /** [함께 보내기] — 이 강사에게 보내는 요청에만 붙인다. */
    data class Attach(val itemId: String) : RequestNote
    /** [요청만 보내기]. */
    data object Without : RequestNote
}

fun RequestNote.body(targetId: Int): JSONObject = JSONObject().put("targetId", targetId).also {
    when (this) {
        RequestNote.NotAsked -> Unit
        is RequestNote.Attach -> it.put("noteItemId", itemId)
        RequestNote.Without -> it.put("noteItemId", JSONObject.NULL)
    }
}
