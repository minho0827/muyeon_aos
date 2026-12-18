package com.muyeon.domain.model.recruit

/**
 * ★ 2026-12-18 파워 공고 카드 모양(서버 powerStyle) — 원장이 고르는 움직임 · 카드 색 · 아이콘 · (C만) 글자 테두리 색 · 바뀌는 글자 색.
 *   정해진 값만 받는다. 모르는 값 · 빈 값은 기본값(서버와 같은 규칙). 기획: docs/plans/power-ad-plan.md(muyeon-backend).
 */
data class PowerStyle(
    val anim: PowerAnim = PowerAnim.B,
    val color: PowerColor = PowerColor.ORANGE,
    val icon: PowerIcon = PowerIcon.MEGA,
    val outline: PowerOutline = PowerOutline.DEEP,
    val text: PowerText = PowerText.WHITE,
) {
    /** 서버로 보내는 값 — 글자 테두리 · 글자 색은 C 일 때만. */
    fun toMap(): Map<String, String> = buildMap {
        put("anim", anim.key); put("color", color.key); put("icon", icon.key)
        if (anim == PowerAnim.C) { put("outline", outline.key); put("text", text.key) }
    }

    companion object {
        val DEFAULT = PowerStyle()

        /** 서버 값(객체 또는 JSON 글자) → 모양. 비었거나 객체가 아니면 null. */
        fun fromRaw(raw: Any?): PowerStyle? = when (raw) {
            null -> null
            is Map<*, *> -> fromMap(raw.entries.associate { (k, v) -> k.toString() to v?.toString() })
            is String -> raw.trim().takeIf { it.startsWith("{") }?.let { s ->
                fromMap(PAIR.findAll(s).associate { it.groupValues[1] to it.groupValues[2] })
            }
            else -> null
        }

        fun fromMap(m: Map<String, String?>): PowerStyle = PowerStyle(
            anim = PowerAnim.of(m["anim"]),
            color = PowerColor.of(m["color"]),
            icon = PowerIcon.of(m["icon"]),
            outline = PowerOutline.of(m["outline"]),
            text = PowerText.of(m["text"]),
        )

        private val PAIR = Regex("\"(\\w+)\"\\s*:\\s*\"([^\"]*)\"")
    }
}

/** A 빛 스치기 · B 테두리 빛(기본) · C 글자 바뀜. */
enum class PowerAnim(val key: String) {
    A("A"), B("B"), C("C");
    companion object { fun of(v: String?) = entries.firstOrNull { it.key.equals(v?.trim(), ignoreCase = true) } ?: B }
}

/** 카드 색 6 — 색 값은 앱이 가진다(c0 진한 · c1 기본 · c2 밝은 · c3 연한). */
enum class PowerColor(val key: String, val c0: Long, val c1: Long, val c2: Long, val c3: Long) {
    ORANGE("orange", 0xFF9A4510, 0xFFF58232, 0xFFFFB15A, 0xFFFFEBDC),
    CORAL("coral", 0xFFA3283D, 0xFFF2677A, 0xFFFFA59A, 0xFFFFE3E6),
    LAVENDER("lavender", 0xFF4B3296, 0xFF8B6FE0, 0xFFBFA9FF, 0xFFEEE8FF),
    SKY("sky", 0xFF1C4F94, 0xFF3D8BEA, 0xFF8CC4FF, 0xFFE3F0FF),
    GOLD("gold", 0xFF7A5A10, 0xFFC99A2E, 0xFFF2CF6B, 0xFFFBF1D6),
    CHARCOAL("charcoal", 0xFF222222, 0xFF3A3A3A, 0xFF6B6B6B, 0xFFECECEC);
    companion object { fun of(v: String?) = entries.firstOrNull { it.key == v?.trim()?.lowercase() } ?: ORANGE }
}

/** 아이콘 6 — 무용연이 직접 그린 그림(앱 PowerIcons). */
enum class PowerIcon(val key: String) {
    MEGA("mega"), BOLT("bolt"), STAR("star"), HEART("heart"), NOTE("note"), CROWN("crown");
    companion object { fun of(v: String?) = entries.firstOrNull { it.key == v?.trim()?.lowercase() } ?: MEGA }
}

/** C 글자 테두리 색 — [argb] null 이면 카드 c0(deep) · NONE 은 테두리 없음. */
enum class PowerOutline(val key: String, val argb: Long?) {
    NONE("none", null), DEEP("deep", null), BLACK("black", 0xFF101116), WHITE("white", 0xFFFFFFFF), YELLOW("yellow", 0xFFFFE45C), CORAL("coral", 0xFFE2475C);
    fun argbOn(color: PowerColor): Long? = if (this == NONE) null else argb ?: color.c0
    companion object { fun of(v: String?) = entries.firstOrNull { it.key == v?.trim()?.lowercase() } ?: DEEP }
}

/** C 바뀌는 글자 색 — [argb] null 이면 카드 c0(deep). */
enum class PowerText(val key: String, val argb: Long?) {
    WHITE("white", 0xFFFFFFFF), BLACK("black", 0xFF101116), YELLOW("yellow", 0xFFFFE45C), CREAM("cream", 0xFFFFF3DC), DEEP("deep", null);
    fun argbOn(color: PowerColor): Long = argb ?: color.c0
    companion object { fun of(v: String?) = entries.firstOrNull { it.key == v?.trim()?.lowercase() } ?: WHITE }
}
