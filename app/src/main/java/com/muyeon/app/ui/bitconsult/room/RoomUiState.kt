package com.muyeon.app.ui.bitconsult.room

import com.muyeon.app.ui.bitconsult.model.ConsultChip
import com.muyeon.app.ui.bitconsult.model.ConsultItem
import com.muyeon.app.ui.bitconsult.model.ConsultMemory
import com.muyeon.app.ui.bitconsult.model.ConsultPerson
import com.muyeon.app.ui.bitconsult.model.ConsultQuota
import com.muyeon.app.ui.bitconsult.model.ConsultWelcome
import com.muyeon.app.ui.bitconsult.room.head.HeadState

/** 상담 방 상태 하나 — 상태마다 다른 컴포넌트가 그린다. */
sealed interface RoomUiState {
    data object Loading : RoomUiState
    /** [message] 서버 글(없으면 앱 문구). */
    data class Error(val message: String?) : RoomUiState
    data class Content(
        val roomId: Int,
        val quoteId: Int,
        val name: String,
        val welcome: ConsultWelcome?,
        val placeholder: String,
        val canSend: Boolean,
        val quota: ConsultQuota,
        val rows: List<ConsultRow>,
        val chips: List<ConsultChip>,
        /** 첫 화면 [더보기]를 펼쳤나. */
        val moreOpen: Boolean = false,
        val typing: Typing? = null,
        /** 서버 답을 기다리는 중. */
        val sending: Boolean = false,
        /** 받았지만 아직 그리지 않은 칸. */
        val waiting: List<ConsultItem> = emptyList(),
        val paused: Boolean = false,
        /** 견적서에 추가 · 강사에게 요청 처리 중. */
        val working: Boolean = false,
        /** 이번에 서버가 받은 내 마지막 말('방금 읽음'). */
        val readKey: String? = null,
        /** 머리의 비트와 이름표. */
        val head: HeadState = HeadState(),
        /** 비트가 화면 밖에서 뛰어오는 중 — 방에 처음 들어왔을 때 한 번. */
        val arriving: Boolean = false,
        val sheet: RoomSheet? = null,
        val draft: String = "",
        /** 앱이 입력칸을 비우거나 채울 때만 오른다 — 입력칸은 이때만 다시 읽는다(한글 조합이 끊기지 않게). */
        val draftSeq: Int = 0,
    ) : RoomUiState {
        private val drawing: Boolean get() = waiting.isNotEmpty() && !paused
        val busy: Boolean get() = sending || drawing || working
        val canStop: Boolean get() = !paused && (sending || waiting.isNotEmpty())
        val canType: Boolean get() = canSend && quota.remaining > 0
        val showWelcome: Boolean get() = rows.isEmpty() && welcome != null && !busy && !paused
    }

    /** 점 세 개 — [status] 머리 상태 글자(null = '생각 중'), [steps] 지금까지 보여 준 단계 줄. */
    data class Typing(val status: String? = null, val steps: List<String> = emptyList())
}

/** 방 위에 뜨는 창 — 한 번에 하나. */
sealed interface RoomSheet {
    data class Edit(val item: ConsultItem.Summary, val saving: Boolean = false) : RoomSheet
    data class Person(val person: ConsultPerson) : RoomSheet
    data class Memory(val body: MemoryBody) : RoomSheet
    /** 지우기 전 확인. */
    data object ClearMemory : RoomSheet
}

sealed interface MemoryBody {
    data object Loading : MemoryBody
    data class Error(val message: String?) : MemoryBody
    data class Content(val memory: ConsultMemory) : MemoryBody
}

/** 화면이 한 번만 처리하는 일. */
sealed interface RoomEvent {
    /** null = 서버 글이 없음(네트워크). */
    data class Message(val text: String?) : RoomEvent
    data object NoteAdded : RoomEvent
    data object OpenQuote : RoomEvent
}
