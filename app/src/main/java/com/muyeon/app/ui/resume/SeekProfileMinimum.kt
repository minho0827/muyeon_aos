package com.muyeon.app.ui.resume

/**
 * 구직 프로필 저장에 필요한 칸 중 빈 것 — 서버 seek-profile-minimum.ts 와 같은 기준.
 *  강사는 늘 세 칸. 무용수는 [forQuote](견적을 보내려고 들어온 길)일 때만 학력 — 다른 길은 막지 않는다.
 */
fun seekProfileMissing(
    dancer: Boolean,
    forQuote: Boolean,
    hasActiveRegion: Boolean,
    hasDesiredRegion: Boolean,
    hasEducation: Boolean,
): List<String> = listOfNotNull(
    "활동 지역".takeIf { !dancer && !hasActiveRegion },
    "희망 근무 지역".takeIf { !dancer && !hasDesiredRegion },
    "학력".takeIf { (!dancer || forQuote) && !hasEducation },
)
