package com.muyeon.app.ui.chat.chips

import com.muyeon.app.ui.common.NativeHttp
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** ★ 2026-12-19 채팅방 AI 추천 칩 Koin 모듈(기능별 파일) — MuyeonApplication 이 같이 올린다. */
val chatChipsModule = module {
    single<ChatChipsRepository> { ChatChipsApi(NativeHttp(androidContext())) }
    viewModel { p -> ChatChipsViewModel(p.get(), get()) }
}
