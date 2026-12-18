package com.muyeon.app.ui.common

/**
 * ★ 2026-12-18 멤버십 제거 — 서버 안내 문구가 아직 멤버십 가입 · 등급 올리기를 말하면 앱 기본 문구를 쓴다.
 *   (앱에는 멤버십으로 가는 버튼이 더 없다. 서버 문구는 서버가 바꾼다.)
 */
fun String?.withoutMembershipCopy(): String? =
    this?.takeIf { it.isNotBlank() && !it.contains("멤버십") && !it.contains("등급") }
