package com.muyeon.app.ui.ailesson

import androidx.annotation.StringRes

/** 화면 상태 4가지 — 로딩 · 내용 · 빈 화면 · 오류(다시 시도). 화면은 상태마다 따로 그린다. */
sealed interface AiUiState<out T> {
    data object Loading : AiUiState<Nothing>
    data class Content<T>(val value: T) : AiUiState<T>
    data object Empty : AiUiState<Nothing>
    /** offline = 네트워크 실패(서버 문구 없음). */
    data class Error(val message: String?, val offline: Boolean) : AiUiState<Nothing>
}

fun <T> AiUiState<T>.valueOrNull(): T? = (this as? AiUiState.Content<T>)?.value

/** 고른 템플릿 + 장르 이름. */
data class PickedTemplate(val template: LessonTemplate, val genreName: String)

/** 흐름 전체 값 — 화면마다 필요한 조각만 읽는다. SavedStateHandle·임시 저장에는 [AiLessonViewModel.encode] 로. */
data class AiFlowState(
    val catalog: AiUiState<List<TemplateGenre>> = AiUiState.Loading,
    /** ★ 12-18 프로필(강사·무용수) 미등록 — 템플릿 대신 등록 안내 팝업. 저장하지 않는다(열 때마다 서버로 다시 판단). */
    val needsProfile: Boolean = false,
    /**
     * ★ 2026-12-19 서버가 403 SWITCH_REQUIRED · ROLE_REQUIRED 로 막았다 — 지금 유형으로는 레슨 운영 불가.
     *  오류 화면 대신 공통 유형 전환 팝업(AiRoleSwitchGate). 저장하지 않는다.
     */
    val needsSwitch: Boolean = false,
    val genreIndex: Int = 0,
    val selectedId: String? = null,
    val pick: PickedTemplate? = null,
    val info: AiUiState<MyInfo> = AiUiState.Loading,
    val excluded: Set<String> = emptySet(),
    val rows: List<TimeRow> = emptyList(),
    val repeat: RepeatSpec = RepeatSpec(),
    val price: PriceChoice = PriceChoice.None,
    /** Loading = 만드는 중. */
    val gen: AiUiState<AiDraft> = AiUiState.Loading,
    val edited: Boolean = false,
    val editing: Boolean = false,
    val editBuf: Map<DraftField, String> = emptyMap(),
    val rewriting: Set<DraftField> = emptySet(),
    val feedback: Boolean? = null,
    /** 고른 사진(누른 순서, 1번 = 대표) — 서버 주소 또는 앨범 uri. */
    val picks: List<String> = emptyList(),
    /** 앨범에서 올린 사진(아직 서버에 없음). */
    val album: List<String> = emptyList(),
    val compose: ComposeState? = null,
    /** AI 초안 붙여넣는 중(입력 잠금) — 저장하지 않는다(복원된 글은 다시 붙이지 않음). */
    val pasting: Boolean = false,
    val submitting: Boolean = false,
) {
    fun uses(key: String) = key !in excluded
    val canMake: Boolean get() = AiLessonPrice.decided(price)
    val canSubmit: Boolean
        get() = compose?.title?.isNotBlank() == true && AiLessonPrice.value(price) != null && rows.isNotEmpty()
}

/** 되돌리기 대상. */
sealed interface AiUndo {
    data class Chip(val key: String) : AiUndo
    data class Row(val index: Int, val row: TimeRow) : AiUndo
    /** 블록 지우기 — 지우기 전 목록 그대로. */
    data class Blocks(val snapshot: List<com.muyeon.app.ui.blocks.ContentBlock>) : AiUndo
}

/** 아래 알림 — 문구 리소스 + 인자, 되돌리기면 [undo]. */
data class AiToast(val seq: Long, @StringRes val res: Int, val args: List<Any> = emptyList(), val undo: AiUndo? = null, val raw: String? = null)

sealed interface AiEvent {
    /** 등록 완료 — 받은 포인트(포인트 꺼져 있으면 null). */
    data class Created(val rewardPoints: Int?) : AiEvent
}
