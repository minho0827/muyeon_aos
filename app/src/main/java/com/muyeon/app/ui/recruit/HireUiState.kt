package com.muyeon.app.ui.recruit

import com.muyeon.app.ui.state.PagedList
import com.muyeon.domain.model.recruit.JobCard
import com.muyeon.domain.model.recruit.JobFilter
import com.muyeon.domain.model.recruit.JobQuery
import com.muyeon.domain.model.recruit.RecruitCategory
import com.muyeon.domain.model.recruit.RecruitRegion

/** 목록 한 장의 네 가지 모습 — 화면은 이 값 하나만 보고 그린다. */
sealed interface JobListView {
    data object Loading : JobListView
    data object Content : JobListView
    data object Empty : JobListView
    data class Error(val message: String) : JobListView
}

/** 카테고리 한 장의 목록. */
data class JobPage(val list: PagedList<JobCard> = PagedList(), val refreshing: Boolean = false) {
    val view: JobListView
        get() = when {
            list.items.isNotEmpty() -> JobListView.Content
            list.errorMessage != null -> JobListView.Error(list.errorMessage)
            list.isInitialLoading -> JobListView.Loading
            else -> JobListView.Empty
        }
}

/** 카드 놓는 모양 — 메뉴를 열면 한 줄 카드([ROW]), 닫으면 사람이 고른 모양. */
enum class JobListLayout(val columns: Int) { GRID(2), LIST(1), ROW(1) }

data class HireUiState(
    /** 서버가 준 카테고리('전체' 제외). */
    val categories: List<RecruitCategory> = emptyList(),
    /** 고른 카테고리 코드 — null 이면 전체. */
    val selected: String? = null,
    val region: RecruitRegion? = null,
    val filter: JobFilter = JobFilter(),
    val pages: Map<String?, JobPage> = emptyMap(),
    /** 조건(지역·필터)이 바뀐 횟수 — 바뀌면 목록 자리를 맨 위로. */
    val epoch: Int = 0,
    val grid: Boolean = true,
    val railOpen: Boolean = false,
    val applied: Set<Long> = emptySet(),
    val viewed: Set<Long> = emptySet(),
    val liked: Set<Long> = emptySet(),
    /** ★ 2026-12-18 맨 위 "파워 공고" 가로 줄(0개 · 스위치 꺼짐이면 줄 없음). */
    val power: List<JobCard> = emptyList(),
    /** ★ 12-18 파워 줄 첫 응답이 왔는지(실패 · 꺼짐 포함). 첫 화면은 이걸 기다렸다가(최대 1초) 목록과 한 번에 그린다. */
    val powerReady: Boolean = false,
) {
    /** 화면 순서의 카테고리 코드 — 맨 앞 null 이 '전체'. */
    val codes: List<String?> get() = listOf<String?>(null) + categories.map { it.code }
    val layout: JobListLayout get() = if (railOpen) JobListLayout.ROW else if (grid) JobListLayout.GRID else JobListLayout.LIST
    fun page(code: String?): JobPage = pages[code] ?: JobPage()
    fun query(code: String?) = JobQuery(code, region, filter)
    fun hasCondition(code: String?) = code != null || region != null || filter.isActive
}

sealed interface RecruitEvent {
    data class ScrapToast(val added: Boolean) : RecruitEvent
    data class Message(val text: String) : RecruitEvent
    data object LoginRequired : RecruitEvent
}
