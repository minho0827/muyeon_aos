package com.muyeon.app.ui.bit

/** 대화 목록 한 줄 — 키는 복원·회전 뒤에도 같아야 자동 스크롤·등장 움직임이 한 번만 돈다. */
sealed interface BitRow {
    val key: String

    /** 사용자 말풍선(오른쪽) — 원래 글 · 고른 답. */
    data class User(override val key: String, val text: String) : BitRow
    /** 비트 말풍선(왼쪽) — 정리 글 · 안전 안내. */
    data class Bit(override val key: String, val text: String) : BitRow
    /** 비트 질문 카드(칩) — 답한 턴은 고른 칩만 켜진 채 잠긴다. */
    data class Choice(
        override val key: String,
        val questionKey: String,
        val title: String,
        val options: List<RefineOption>,
        val selectedIds: List<String>,
        val open: Boolean,
    ) : BitRow
    /** 비트 생각 중(•••). */
    data class Typing(override val key: String = "typing") : BitRow
    /** 상황별 비트 그림(말풍선 위 큰 그림) — 그림만, 글 없음. */
    data class Pose(override val key: String, val pose: BitPose) : BitRow
}

/** ★ 2026-12-15 상황별 비트 그림(A 새싹머리 세트, 웹과 같은 자리). */
enum class BitPose {
    /** 돋보기 — 처음 받기·복원 중 · 답 보내는 중(••• 위). */
    EXPLORE,
    /** 손 흔들기 — 첫 질문(index 1) 위. */
    HELLO,
    /** 별 — 정리 끝, 정리 글 위. */
    CELEBRATE,
    /** 생각 — 실패 줄 위. */
    CONSULT,
}

/** 화면 상태 하나(R11) — 상태마다 다른 컴포넌트가 그린다. */
sealed interface BitRefineUiState {
    /** 처음 받기 · 복원 중. */
    data class Loading(val rows: List<BitRow>) : BitRefineUiState
    /** 질문 중 — [sending] 이면 칩·버튼 비활성. */
    data class Asking(val rows: List<BitRow>, val question: RefineQuestion, val sending: Boolean) : BitRefineUiState
    /** 정리 끝 — [이 글로 채우기]. */
    data class Done(val rows: List<BitRow>, val resultText: String) : BitRefineUiState
    /** 실패 — [다시 시도] · 하단 [이대로 저장]. */
    data class Error(val rows: List<BitRow>) : BitRefineUiState
}

/** 화면 전체 — 상태 + 나가기 팝업 + 하단 버튼 처리 중. */
data class BitScreenUi(
    val ui: BitRefineUiState,
    val askExit: Boolean = false,
    /** compose · discard 중(하단·팝업 버튼 연타 막기). */
    val working: Boolean = false,
) {
    val busy: Boolean get() = working || (ui is BitRefineUiState.Asking && ui.sending) || ui is BitRefineUiState.Loading
}

/** 서버 RefineState → 화면 줄·상태. 순수 함수(시험 대상). */
object BitRefineReducer {
    const val KEY_ORIGINAL = "original"

    private fun answerLabel(options: List<RefineOption>, answer: RefineAnswer): String {
        val labels = answer.optionIds.mapNotNull { id -> options.firstOrNull { it.id == id }?.label }
        val other = answer.otherText?.trim().orEmpty()
        return (labels + listOfNotNull(other.takeIf { it.isNotEmpty() })).joinToString(" · ")
    }

    /** 원래 글 + 지난 턴(질문 카드 + 내 답). */
    fun history(originalText: String, state: RefineState?): List<BitRow> {
        val rows = mutableListOf<BitRow>(BitRow.User(KEY_ORIGINAL, originalText))
        state?.turns?.forEachIndexed { i, t ->
            val ans = t.answer
            rows += BitRow.Choice("turn$i.${t.questionKey}", t.questionKey, t.title, t.options, ans?.optionIds.orEmpty(), open = false)
            if (ans != null) {
                val label = answerLabel(t.options, ans)
                if (label.isNotEmpty()) rows += BitRow.User("answer$i.${t.questionKey}", label)
            }
        }
        return rows
    }

    fun loading(originalText: String, state: RefineState? = null): BitRefineUiState.Loading =
        BitRefineUiState.Loading(history(originalText, state) + BitRow.Pose("pose.explore", BitPose.EXPLORE) + BitRow.Typing())

    /** 받은 상태 → 화면. 서버가 이상한 조합(ASKING 인데 current 없음 등)을 주면 Error. */
    fun reduce(originalText: String, state: RefineState): BitRefineUiState {
        val base = history(originalText, state)
        return when (state.status) {
            RefineStatus.ASKING -> {
                val q = state.current ?: return BitRefineUiState.Error(base)
                val answeredSameKey = state.turns.any { it.questionKey == q.questionKey && it.answer != null }
                val hello = listOfNotNull(BitRow.Pose("pose.hello", BitPose.HELLO).takeIf { q.index == 1 && !answeredSameKey })
                val rows = if (answeredSameKey) base else base + hello + BitRow.Choice("current.${q.questionKey}.${q.index}", q.questionKey, q.title, q.options, emptyList(), open = true)
                BitRefineUiState.Asking(rows, q, sending = false)
            }
            RefineStatus.DONE -> {
                val text = state.resultText?.takeIf { it.isNotBlank() } ?: return BitRefineUiState.Error(base)
                val rows = base + BitRow.Pose("pose.celebrate", BitPose.CELEBRATE) + BitRow.Bit("result", text) + listOfNotNull(state.safetyNote?.takeIf { it.isNotBlank() }?.let { BitRow.Bit("safety", it) })
                BitRefineUiState.Done(rows, text)
            }
            RefineStatus.FAILED -> BitRefineUiState.Error(base)
        }
    }

    /** 답 보내는 중 — 고른 칩을 바로 켜고(잠금) 내 말풍선 + ••• 를 붙인다. */
    fun sending(asking: BitRefineUiState.Asking, optionIds: List<String>, otherText: String?): BitRefineUiState.Asking {
        val q = asking.question
        val rows = asking.rows.map { r ->
            if (r is BitRow.Choice && r.open) r.copy(selectedIds = optionIds, open = false) else r
        }
        val label = answerLabel(q.options, RefineAnswer(optionIds, otherText))
        return asking.copy(
            rows = rows + listOfNotNull(label.takeIf { it.isNotEmpty() }?.let { BitRow.User("pending.${q.questionKey}", it) }) +
                BitRow.Pose("pose.explore", BitPose.EXPLORE) + BitRow.Typing(),
            sending = true,
        )
    }

    /** 오류 화면 줄 — 지금 보이는 줄에서 ••• 와 상황 그림을 빼고 그대로 둔다(실패 그림은 실패 줄이 따로 그린다). */
    fun rowsOf(ui: BitRefineUiState): List<BitRow> = when (ui) {
        is BitRefineUiState.Loading -> ui.rows
        is BitRefineUiState.Asking -> ui.rows
        is BitRefineUiState.Done -> ui.rows
        is BitRefineUiState.Error -> ui.rows
    }.filterNot { it is BitRow.Typing || it is BitRow.Pose }
}
