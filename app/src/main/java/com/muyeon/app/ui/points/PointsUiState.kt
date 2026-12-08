package com.muyeon.app.ui.points

import com.muyeon.domain.common.CursorState
import com.muyeon.domain.model.points.PointEntry
import com.muyeon.domain.model.points.PointsHistoryType
import com.muyeon.domain.model.points.PointsRules
import com.muyeon.domain.model.points.PointsSummary

/**
 * ★ 2026-12-08 포인트 화면 상태 하나 — 4상태(불러오는 중 · 내용 · 빈 화면 · 오류+다시 시도).
 *   잔액(빈 화면 = 서비스 준비 중) · 칩별 내역(빈 화면 = 내역 없음) · 이용 안내가 같은 모양을 쓴다.
 */
sealed interface PointsUiState<out T> {
    data object Loading : PointsUiState<Nothing>
    data class Content<T>(val data: T) : PointsUiState<T>
    data object Empty : PointsUiState<Nothing>
    data class Error(val message: String?) : PointsUiState<Nothing>
}

fun <T> PointsUiState<T>.dataOrNull(): T? = (this as? PointsUiState.Content<T>)?.data

/** 위 탭 — 순서가 곧 페이지 번호. */
enum class PointsTab { HISTORY, GUIDE;
    companion object { fun fromName(name: String?): PointsTab = entries.firstOrNull { it.name == name } ?: HISTORY }
}

/** 칩 한 개의 내역 내용. */
data class PointsHistoryContent(
    val items: List<PointEntry>,
    val cursor: CursorState,
    val loadingMore: Boolean = false,
    val moreError: String? = null,
)

/** 칩 한 개의 목록 상태 — [started] 칩을 처음 고를 때 한 번만 받는다. */
data class PointsHistoryList(
    val ui: PointsUiState<PointsHistoryContent> = PointsUiState.Loading,
    val started: Boolean = false,
)

data class PointsScreenUi(
    /** 잔액 머리. Empty = 서버 스위치 꺼짐(포인트 서비스 준비 중). */
    val summary: PointsUiState<PointsSummary> = PointsUiState.Loading,
    val rules: PointsUiState<PointsRules> = PointsUiState.Loading,
    val tab: PointsTab = PointsTab.HISTORY,
    val filter: PointsHistoryType = PointsHistoryType.ALL,
    val lists: Map<PointsHistoryType, PointsHistoryList> = PointsHistoryType.entries.associateWith { PointsHistoryList() },
    /** 당겨서 새로 고치는 중. */
    val refreshing: Boolean = false,
) {
    fun list(type: PointsHistoryType): PointsHistoryList = lists[type] ?: PointsHistoryList()
}
