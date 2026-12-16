package com.muyeon.app.ui.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 네이티브 화면 공용 디자인 토큰 — iOS `Color+Muyeon.swift` / `MuyeonLayout.swift` 1:1.
 *  화면마다 여백/서체가 제각각이던 문제를 한 곳에서 통일한다.
 *
 * ⚠️ iOS 와 값이 어긋나면 두 앱 화면이 달라진다. 한쪽만 고치지 말 것.
 */

object MuyeonColors {
    /** 메인 컬러(주황) — front $primary-500 #F58232 */
    val primary = Color(0xFFF58232)
    /** 테두리/구분선 — front $gray-100 #EAEAEA */
    val border = Color(0xFFEAEAEA)
    /** 보조 텍스트 — front $gray-600 #6D6E71 */
    val textSub = Color(0xFF6D6E71)
    /** 헤드라인 텍스트 — front $gray-900 #101116 */
    val textHead = Color(0xFF101116)

    // iOS 가 SwiftUI 시스템 색을 쓰는 자리 — Android 는 명시값으로 고정(다크모드 미지원 화면)
    val surface = Color(0xFFFFFFFF)          // Color(.systemBackground)
    val groupedBg = Color(0xFFF2F2F7)        // Color(.systemGroupedBackground)
    val secondary = Color(0xFF8E8E93)        // Color.secondary
    val green = Color(0xFF34C759)            // Color.green (채택/매칭)
    val orange = Color(0xFFFF9500)           // Color.orange (견적 받는 중)
    val yellow = Color(0xFFFFCC00)           // Color.yellow (별점)
    val danger = Color(0xFFE64747)           // 철회 버튼 — iOS Color(red:0.9 green:0.28 blue:0.28)
    val placeholder = Color(0xFFEBEBEB)      // Color(white: 0.92) 아바타 플레이스홀더
    val chevron = Color(0xFFBFBFBF)          // Color(white: 0.75)
    val info = Color(0xFF007AFF)             // Color(.systemBlue) — 미확인 표시 점 등
    val body = Color(0xFF37383B)             // Asset.Colors.color37383B (견적 메시지 본문)

    // 회원유형 관리(RoleManageScreen) 타일 — iOS Asset.Colors 와 같은 값
    val tileHeld = Color(0xFFFFE4D2)         // colorFFE4D2 (보유 타일, 0.6 알파로 사용)
    val tileLocked = Color(0xFFC5C4C4)       // colorC5C4C4 (잠금 타일 / '미보유' 텍스트)
    val tileIdle = Color(0xFFF7F7F7)         // colorF7F7F7 (기본 타일)
    val primaryDeep = Color(0xFFF4741A)      // colorF4741A — CTA 그라데이션 끝색
    val hint = Color(0xFFAFAFAF)             // colorAFAFAF — 플레이스홀더/빈 상태 안내/삭제 아이콘
    /** ★ 2026-12-15 비트(AI 진단 도우미) 보라 — 위저드 [비트의 도움받아 자세한 진단하기] 버튼(계약 #7A3FB0). */
    /** ★ 2026-12-15 비트 라즈베리(새 캐릭터) — 비트 버튼·힌트 칩·••• 점. */
    val bitMain = Color(0xFFC8344F)
    /** 비트 옅은 바탕 — 고르지 않은 힌트 칩. */
    val bitSoft = Color(0xFFFCEBEE)
}

object MuyeonLayout {
    val gutter = 20.dp          // 좌우 페이지 여백
    val sectionGap = 20.dp      // 섹션 사이 상단 간격
    val headerSize = 15.sp      // 섹션 제목
    val captionSize = 13.sp     // 보조 설명
}

/**
 * ★ 2026-12-14 컴포넌트 크기 규칙(docs/lesson-deposit-client-spec.md '크기 규칙') — 크기는 모두 고정값.
 *   글자가 길면 글자를 줄이지 않고 한 줄 말줄임(…). 글자 자동 축소 금지. 같은 줄 버튼은 같은 너비(weight 1).
 *   지금은 채팅 예약금 UI 와, 예약금 버튼이 같이 나오는 딜 바 줄에 쓴다.
 */
object MuyeonSize {
    // 딜 바 버튼
    val dealButtonHeight = 40.dp
    val dealButtonRadius = 10.dp
    val dealButtonText = 14.sp
    val dealButtonIcon = 16.dp
    val dealButtonIconGap = 4.dp
    val dealButtonPadH = 8.dp
    val dealButtonGap = 8.dp
    val dealStatusText = 13.sp
    // 강조
    val highlightDot = 8.dp
    val highlightRing = 1.5.dp
    // 안내 띠
    val hintMinHeight = 44.dp
    val hintPadH = 16.dp
    val hintPadV = 12.dp
    val hintText = 13.sp
    val hintCloseWidth = 48.dp
    // 채팅 카드
    val chatCardMaxWidth = 320.dp
    val chatCardPadding = 16.dp
    val chatCardRadius = 16.dp
    val cardButtonHeight = 44.dp
    val cardButtonRadius = 10.dp
    val cardButtonText = 15.sp
    // 상태 배지
    val badgeHeight = 24.dp
    val badgePadH = 8.dp
    val badgeText = 12.sp
    val badgeRadius = 12.dp
    // 금액 칩
    val chipHeight = 48.dp
    val chipGap = 8.dp
    val chipText = 16.sp
    val chipRadius = 10.dp
    // 화면 아래 주 버튼
    val bottomButtonHeight = 52.dp
    val bottomButtonRadius = 12.dp
    val bottomButtonText = 16.sp
    // 목록 행 · 입력 칸
    val listRowMinHeight = 64.dp
    val listRowPadH = 20.dp
    val inputHeight = 48.dp
    val inputRadius = 10.dp
    val inputText = 15.sp
}

/**
 * ★ 2026-12-14 예약금 UI 색(톤온톤) — 브랜드 주황 한 색의 밝기 단계만. 초록·빨강·파랑은 쓰지 않는다.
 *   회색 대신 따뜻한 회색(WARM). docs/lesson-deposit-client-spec.md '색 규칙'.
 */
object MuyeonTone {
    val OR50 = Color(0xFFFFF6EF)    // 안내 띠 바탕 · 선택 칩 바탕 · 내역 상자 바탕
    val OR100 = Color(0xFFFFEBDC)   // 배지 바탕(대기·지급 예정)
    val OR200 = Color(0xFFFDD5B8)   // 카드 테두리 · 보조 버튼 테두리
    val OR300 = Color(0xFFFAB27E)   // ★ 12-17 끌어올린 공고 카드 테두리(24시간 강조)
    val OR500 = Color(0xFFF58232)   // 주 버튼 · 강조 테두리 · 선택 칩 테두리 · 원 아이콘
    val OR600 = Color(0xFFE0691A)   // 눌림 · 강조 점 · [닫기]
    val OR700 = Color(0xFFC2540F)   // 금액 글자 · 진한 배지 바탕(흰 글자)
    val OR800 = Color(0xFF9A4510)   // 배지 글자 · 안내 띠 글자 · 보조 버튼 글자
    val OR900 = Color(0xFF7A3A0C)   // 카드 제목
    val WARM100 = Color(0xFFF6EFEA) // 끝난 상태 배지 바탕
    val WARM700 = Color(0xFF7D5F4B) // 끝난 상태 배지 글자
}
