package com.muyeon.app.ui.reqlist.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.muyeon.app.ui.bitconsult.model.ConsultJson
import com.muyeon.app.ui.bitconsult.model.ConsultNote
import com.muyeon.app.ui.bitconsult.note.ConsultNoteBlock
import com.muyeon.app.ui.common.NativeHttp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** 요청 상세 시트(강사)의 비트 상담 정리 — GET /quotes/:id 의 consultNote. 없거나 못 읽으면 아무것도 넣지 않는다. */
class ReqConsultNoteViewModel(quoteId: Int, http: NativeHttp) : ViewModel() {
    private val _note = MutableStateFlow<ConsultNote?>(null)
    val note: StateFlow<ConsultNote?> = _note.asStateFlow()

    init {
        if (quoteId > 0) viewModelScope.launch {
            _note.value = http.get("/quotes/$quoteId").mapCatching {
                val o = JSONObject(it.ifBlank { "{}" })
                ConsultJson.note((o.optJSONObject("quote") ?: o).optJSONObject("consultNote"))
            }.getOrNull()
        }
    }
}

@Composable
internal fun ReqConsultNote(quoteId: Int, modifier: Modifier = Modifier) {
    val vm: ReqConsultNoteViewModel = koinViewModel(key = "req-consult-note-$quoteId") { parametersOf(quoteId) }
    val note by vm.note.collectAsStateWithLifecycle()
    note?.let { ConsultNoteBlock(it, modifier) }
}
