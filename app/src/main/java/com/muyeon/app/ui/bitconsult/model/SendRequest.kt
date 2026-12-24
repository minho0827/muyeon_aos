package com.muyeon.app.ui.bitconsult.model

import com.muyeon.app.ui.common.jInt
import com.muyeon.app.ui.common.jStr
import org.json.JSONObject

/** 보내기 한 번 — [clientMsgId] 는 다시 보낼 때도 같다(서버가 저장된 답을 그대로 준다). [bubble] = 누르자마자 그릴 내 말. */
sealed interface SendRequest {
    val clientMsgId: String
    val bubble: String
    fun body(): JSONObject

    data class Text(override val clientMsgId: String, val text: String) : SendRequest {
        override val bubble get() = text
        override fun body() = base("TEXT").put("text", text)
    }
    data class Chip(override val clientMsgId: String, val chip: ConsultChip) : SendRequest {
        override val bubble get() = chip.label
        override fun body() = base("CHIP").put("chipId", chip.id)
    }
    data class Option(override val clientMsgId: String, val itemId: String, val option: ConsultChip) : SendRequest {
        override val bubble get() = option.label
        override fun body() = base("OPTION").put("itemId", itemId).put("optionId", option.id)
    }
    /** 더 물어보기 — 누른 버튼 글([label])을 먼저 보이고, 서버가 만든 문장이 오면 바꾼다. */
    data class Ask(override val clientMsgId: String, val targetId: Int, val label: String) : SendRequest {
        override val bubble get() = label
        override fun body() = base("ASK").put("targetId", targetId)
    }
}

private fun SendRequest.base(kind: String) = JSONObject().put("clientMsgId", clientMsgId).put("kind", kind)

/** 앱이 정리됐다 돌아와도 보내던 말을 잃지 않게 — SavedStateHandle 에 한 건만 적는다. */
data class Outbox(val request: SendRequest, val failed: Boolean) {
    fun encode(): String = request.body().put("label", request.bubble).put("failed", failed).toString()

    companion object {
        fun decode(raw: String?): Outbox? = runCatching {
            val o = JSONObject(raw ?: return null)
            val id = o.jStr("clientMsgId") ?: return null
            val label = o.jStr("label").orEmpty()
            val req = when (o.jStr("kind")) {
                "TEXT" -> SendRequest.Text(id, o.getString("text"))
                "CHIP" -> SendRequest.Chip(id, ConsultChip(o.getString("chipId"), label))
                "OPTION" -> SendRequest.Option(id, o.getString("itemId"), ConsultChip(o.getString("optionId"), label))
                "ASK" -> SendRequest.Ask(id, o.jInt("targetId") ?: return null, label)
                else -> return null
            }
            Outbox(req, o.optBoolean("failed"))
        }.getOrNull()
    }
}
