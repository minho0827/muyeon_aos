package com.muyeon.app.ui.quote.gate

import android.content.Context
import com.muyeon.app.ui.common.NativeHttp
import com.muyeon.app.ui.quote.QuoteFull
import com.muyeon.app.ui.quote.respond.QuoteRespondApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

interface QuoteProfileGateRepository {
    /** 프로필을 작성했나 — 조회 실패·모르는 모양이면 null. */
    suspend fun respondGate(): QuoteRespondGate?

    /** 화면이 다시 만들어져 요청 내용을 잃었을 때 — 읽지 못하면 null. */
    suspend fun quote(id: Int): QuoteFull?
}

class QuoteProfileGateApi(context: Context) : QuoteProfileGateRepository {
    private val http = NativeHttp(context)
    private val quotes = QuoteRespondApi(context)

    /** 통신은 스레드를 붙잡아 취소되지 않는다 — 따로 돌려 부르는 쪽 시간 제한이 바로 듣게 한다. */
    private val detached = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override suspend fun respondGate(): QuoteRespondGate? =
        detached.async { http.get("/quotes/respond-gate").getOrNull()?.let(QuoteRespondGate::from) }.await()

    override suspend fun quote(id: Int): QuoteFull? = quotes.getQuote(id).getOrNull()?.quote
}
