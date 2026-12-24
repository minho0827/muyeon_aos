package com.muyeon.app.ui.bitconsult

import com.muyeon.app.ui.bitconsult.entry.BitConsultEntryViewModel
import com.muyeon.app.ui.bitconsult.room.BitConsultRoomViewModel
import com.muyeon.app.ui.common.NativeHttp
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** ★ 2026-12-25 견적 보낸 뒤 비트 상담 — 저장소 · 입구(요청마다 하나, parametersOf(quoteId)) · 방(SavedStateHandle 인자). */
val bitConsultModule = module {
    single<BitConsultRepository> { BitConsultApi(NativeHttp(androidContext())) }
    single<ConsultVisits> { PrefConsultVisits(androidContext()) }
    viewModel { p -> BitConsultEntryViewModel(p.get(), get()) }
    viewModel { BitConsultRoomViewModel(get(), get(), get()) }
}
