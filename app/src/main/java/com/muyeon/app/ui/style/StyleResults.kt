package com.muyeon.app.ui.style

import com.muyeon.app.navigation.AppResults

/**
 * ★ 2026-12-05 3차 스타일 결과 키 — 기존 결과 방식(AppResults)에 "무엇이 어떻게 바뀌었나"를 같이 싣는다.
 *   늘 [StyleGridViewModel.RESULT_STYLE] 를 같이 보내 예전 받는 쪽(내 스타일·상대 페이지·상세)은 그대로 다시 받는다.
 *   스타일 탭은 자세한 키가 있으면 그 칸만 고치고(수정=그 칸, 삭제=칸 제거), 자세한 키가 없을 때만 전체를 조용히 다시 받는다.
 */
object StyleResults {
    private const val CREATED = "STYLE_CREATED:"
    private const val EDITED = "STYLE_EDITED:"
    private const val REMOVED = "STYLE_REMOVED:"

    sealed interface Change {
        val id: Long
        data class Created(override val id: Long) : Change
        data class Edited(override val id: Long) : Change
        data class Removed(override val id: Long) : Change
    }

    fun publishCreated(id: Long) = publish("$CREATED$id")
    fun publishEdited(id: Long) = publish("$EDITED$id")
    fun publishRemoved(id: Long) = publish("$REMOVED$id")

    private fun publish(key: String) = AppResults.publish(setOf(StyleGridViewModel.RESULT_STYLE, key))

    /** 받은 키 → 바뀐 것 목록. 비면 자세한 키가 없는 결과(차단 등 — 전체를 다시 받는다). */
    fun parse(keys: Set<String>): List<Change> = keys.mapNotNull { k ->
        when {
            k.startsWith(CREATED) -> k.removePrefix(CREATED).toLongOrNull()?.let { Change.Created(it) }
            k.startsWith(EDITED) -> k.removePrefix(EDITED).toLongOrNull()?.let { Change.Edited(it) }
            k.startsWith(REMOVED) -> k.removePrefix(REMOVED).toLongOrNull()?.let { Change.Removed(it) }
            else -> null
        }
    }
}
