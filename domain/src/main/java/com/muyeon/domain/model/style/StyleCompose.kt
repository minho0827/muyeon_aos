package com.muyeon.domain.model.style

/*
 * ★ 2026-12-06 스타일 올리기 흐름 — 글쓰기 유형(genre)·스타일(styles)·제목·체형 정보.
 *   계획: Muyeon/docs/style-upload-flow-plan-2026-12-06.md "고른 값 목록"·"서버 약속(API)".
 *   코드는 서버·웹·iOS·AOS 가 같은 값을 쓴다(GET /style/compose-options). 순서도 이 순서 그대로 보여 준다.
 */

/** 고르기 칩 하나 — [label] 이 비면 화면이 앱 문구(strings.xml)로 채운다. */
data class StyleComposeOption(val code: String, val label: String)

/**
 * GET /style/compose-options → { genres, styles, sections }.
 *   ★ 12-23 [sections] = 글쓰기 카테고리(관리자가 바꾼다). code "" = 스타일(게시판 없음). 앱 기본 목록은 없다 — 빈 목록 = 모름.
 */
data class StyleComposeOptions(
    val genres: List<StyleComposeOption>,
    val styles: List<StyleComposeOption>,
    val sections: List<StyleComposeOption> = emptyList(),
) {
    /** 카테고리 칸을 보이는가 — 고를 것이 둘 이상일 때만. */
    val showsSections: Boolean get() = sections.size > 1

    companion object {
        /** 유형 코드 — 하나만, 안 골라도 된다. */
        val GENRE_CODES = listOf("ballet", "contemporary", "korean", "street", "jazz", "kpop", "etc")

        /** 스타일 코드 — 여러 개(최대 [STYLES_MAX]), 안 골라도 된다. */
        val STYLE_CODES = listOf("practice", "stage", "daily", "minimal", "colorful", "layered", "sporty", "classic", "warmup")

        const val STYLES_MAX = 5

        /** 못 받았을 때의 앱 기본 목록(이름은 화면이 채운다). */
        val DEFAULT = StyleComposeOptions(
            GENRE_CODES.map { StyleComposeOption(it, "") },
            STYLE_CODES.map { StyleComposeOption(it, "") },
        )

        /**
         * 받은 목록 정리 — 모르는 코드는 버리고, 같은 코드는 한 번만, 이름은 앞뒤 공백을 뺀다.
         *   한쪽이 비면 그쪽만 기본 목록. null(못 받음)이면 전체 기본 목록.
         */
        fun sanitize(received: StyleComposeOptions?): StyleComposeOptions {
            if (received == null) return DEFAULT
            val g = received.genres.mapNotNull { o -> normalizeGenre(o.code)?.let { StyleComposeOption(it, o.label.trim()) } }.distinctBy { it.code }
            val s = received.styles.mapNotNull { o -> normalizeStyle(o.code)?.let { StyleComposeOption(it, o.label.trim()) } }.distinctBy { it.code }
            val c = received.sections.mapNotNull { o ->
                val code = if (o.code.isBlank()) "" else StyleCategories.normalize(o.code) ?: return@mapNotNull null
                o.label.trim().takeIf { it.isNotEmpty() }?.let { StyleComposeOption(code, it) }
            }.distinctBy { it.code }
            return StyleComposeOptions(g.ifEmpty { DEFAULT.genres }, s.ifEmpty { DEFAULT.styles }, c)
        }

        /** 아는 유형 코드면 소문자 코드, 아니면 null(모르는 값은 서버가 400 — 보내지 않는다). */
        fun normalizeGenre(code: String?): String? = code?.trim()?.lowercase()?.takeIf { it in GENRE_CODES }

        fun normalizeStyle(code: String?): String? = code?.trim()?.lowercase()?.takeIf { it in STYLE_CODES }

        /** 아는 코드만, 같은 코드는 한 번만(순서 유지), 최대 [STYLES_MAX]. */
        fun normalizeStyles(codes: List<String>?): List<String> =
            codes.orEmpty().mapNotNull { normalizeStyle(it) }.distinct().take(STYLES_MAX)

        /** 스타일 칩 누르기 — 있으면 빼고, 없으면 끝에 넣는다(한도면 그대로 + false). */
        fun toggleStyle(current: List<String>, code: String): Pair<List<String>, Boolean> {
            val c = normalizeStyle(code) ?: return current to true
            if (c in current) return current - c to true
            if (current.size >= STYLES_MAX) return current to false
            return current + c to true
        }
    }
}

/**
 * 내 체형 정보 — GET/PUT /style/me/body. 다음 글에 미리 채운다. 글에는 따로 박아 둔다(StyleDraft.heightCm·weightKg).
 */
data class StyleBody(val heightCm: Int?, val weightKg: Int?, val consent: Boolean = false) {
    val isEmpty: Boolean get() = heightCm == null && weightKg == null

    companion object {
        val EMPTY = StyleBody(null, null, false)
        val HEIGHT_RANGE = 30..250
        val WEIGHT_RANGE = 20..300

        /** 숫자만 3자리까지(키·몸무게 칸). */
        const val INPUT_MAX = 3

        /** "172cm/78kg" · "172cm" · "78kg" · null. 범위 밖 값은 보이지 않는다. */
        fun label(heightCm: Int?, weightKg: Int?): String? {
            val h = heightCm?.takeIf { it in HEIGHT_RANGE }?.let { "${it}cm" }
            val w = weightKg?.takeIf { it in WEIGHT_RANGE }?.let { "${it}kg" }
            return listOfNotNull(h, w).joinToString("/").ifEmpty { null }
        }

        /** 칸 글자 → 숫자만 [INPUT_MAX] 자리(앞의 0 은 뺀다). */
        fun cleanInput(raw: String): String = raw.filter(Char::isDigit).trimStart('0').take(INPUT_MAX)

        /** 칸 값 검사 — 비었으면 OK(선택), 숫자인데 범위 밖이면 틀림. */
        fun heightValid(text: String): Boolean = text.isEmpty() || text.toIntOrNull()?.let { it in HEIGHT_RANGE } == true
        fun weightValid(text: String): Boolean = text.isEmpty() || text.toIntOrNull()?.let { it in WEIGHT_RANGE } == true

        /**
         * [동의 후 저장하기]를 켤지 — 키는 꼭(30~250), 몸무게는 비우거나 범위 안, 그리고 동의 체크(12-06 사용자 결정).
         *   서버도 값이 있는데 consent=false 면 400 "개인정보 수집·이용에 동의해 주세요".
         */
        fun canSave(height: String, weight: String, consent: Boolean): Boolean =
            consent && height.isNotEmpty() && heightValid(height) && weightValid(weight)
    }
}

/** 제목 정리 — 앞뒤 공백을 빼고 [StyleLimits.TITLE_MAX] 자(코드 포인트 기준, 이모지도 1자)까지. 빈 값은 null. */
fun cleanStyleTitle(raw: String?): String? {
    val t = joinStyleTitleLines(raw.orEmpty()).trim()
    if (t.isEmpty()) return null
    val cps = t.codePoints().toArray()
    return if (cps.size <= StyleLimits.TITLE_MAX) t else String(cps, 0, StyleLimits.TITLE_MAX).trim()
}

private val TITLE_LINE_BREAK = Regex("[ \\t]*[\\r\\n\\u0085\\u2028\\u2029]+\\s*")

/** ★ 12-10 제목에는 줄바꿈을 넣지 않는다 — 줄바꿈(과 그 앞뒤 빈칸)은 빈칸 하나로. */
fun joinStyleTitleLines(raw: String): String = raw.replace(TITLE_LINE_BREAK, " ")

/** ★ 12-10 [after] 가 [before] 에 줄바꿈 하나만 더 친 것인가(키보드 확인 키) — 제목은 바꾸지 않고 본문으로 간다. */
fun isStyleTitleEnter(before: String, after: String): Boolean {
    if (after.length != before.length + 1) return false
    val i = after.indexOf('\n')
    return i >= 0 && after.removeRange(i, i + 1) == before
}

/** 입력 중 제목 자르기(앞뒤 공백은 그대로) — 칸에 [StyleLimits.TITLE_MAX] 자 넘게 들어가지 않게. */
fun limitStyleTitle(raw: String): String {
    val cps = raw.codePoints().toArray()
    return if (cps.size <= StyleLimits.TITLE_MAX) raw else String(cps, 0, StyleLimits.TITLE_MAX)
}

/**
 * 추천 해시태그 칩을 누르면 본문 끝에 "#칩이름 " 을 붙인다 — 칩 이름 안의 공백은 뺀다.
 *   본문이 공백·줄바꿈으로 끝나지 않으면 공백 하나를 먼저 넣는다. 한도를 넘으면 그대로.
 */
fun appendStyleHashtag(body: String, label: String, max: Int = StyleLimits.BODY_MAX): String {
    val tag = label.trim().removePrefix("#").filterNot(Char::isWhitespace)
    if (tag.isEmpty()) return body
    val sep = if (body.isEmpty() || body.last().isWhitespace()) "" else " "
    val next = "$body$sep#$tag "
    return if (next.length > max) body else next
}
