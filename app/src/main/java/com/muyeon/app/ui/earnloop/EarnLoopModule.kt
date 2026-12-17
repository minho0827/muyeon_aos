package com.muyeon.app.ui.earnloop

import com.muyeon.app.ui.common.NativeHttp
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/**
 * ★ 2026-12-17 포인트 계속 모으기 A안 Koin 모듈(기능별 파일) — 저장소 · 무용 질문 · 내 레슨 홍보 화면 ViewModel.
 *   MuyeonApplication 이 앱 모듈들과 같이 올린다.
 */
val earnLoopModule = module {
    single<EarnLoopRepository> { EarnLoopApi(NativeHttp(androidContext())) }
    single<DanceQnaRepository> { DanceQnaApi(NativeHttp(androidContext())) }
    single<com.muyeon.app.ui.earnloop.qna.QnaDraftStore> { com.muyeon.app.ui.earnloop.qna.PrefsQnaDraftStore(androidContext()) }
    viewModel { com.muyeon.app.ui.earnloop.qna.DanceQnaListViewModel(get(), get()) }
    viewModel { p -> com.muyeon.app.ui.earnloop.qna.DanceQnaDetailViewModel(p.get(), get()) }
    viewModel { p -> com.muyeon.app.ui.earnloop.qna.QnaWriteViewModel(p.get(), get(), get(), get()) }
    viewModel { com.muyeon.app.ui.earnloop.promo.LessonPromoViewModel(get()) }
}
