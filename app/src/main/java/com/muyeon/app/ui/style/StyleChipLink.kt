package com.muyeon.app.ui.style

/**
 * ★ 2026-12-09 스타일 탭 주소 규칙(iOS StyleChipLink 와 같다).
 *  이벤트 상세 [스타일 둘러보기]는 /style?chip=latest 로 오고 → 기본 칩([전체])으로 넘긴다.
 *  그냥 /style(웹 화면 왼쪽 위 뒤로가기 등)은 보던 칩 그대로 둔다.
 */
object StyleChipLink {
    fun wantsDefaultChip(path: String): Boolean {
        val q = path.substringAfter('?', "")
        if (q.isEmpty()) return false
        return q.split('&').any { it.startsWith("chip=") && it.length > 5 }
    }

    /** ★ 12-09 /style/write?sheet=1 — 스타일 탭을 열고 올리기 바닥 시트(이벤트 상세 [스타일 올리기]). */
    fun wantsUploadSheet(path: String): Boolean =
        path.substringBefore('?').trimEnd('/') == "/style/write" && path.substringAfter('?', "").split('&').contains("sheet=1")
}
