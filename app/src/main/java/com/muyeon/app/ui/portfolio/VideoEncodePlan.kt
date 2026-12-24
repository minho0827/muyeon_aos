package com.muyeon.app.ui.portfolio

/**
 * 상한·길이로 정한 인코딩 목표 — PACERA StoryVideoProcessor.kt 의 VideoEncodePlan 을 그대로 옮겼다(iOS 도 같은 계산).
 *   단계: 1080p(최대 8Mbps) → 720p(5Mbps) → 540p(2.5Mbps). 용기·키프레임 몫으로 10% 를 남긴다. 짧은 변 기준.
 */
data class VideoEncodePlan(val shortSide: Int, val videoBitrate: Int?) {
    companion object {
        private const val AUDIO_BITRATE = 128_000
        private val LADDER = listOf(
            Triple(1080, 8_000_000, 2_500_000),
            Triple(720, 5_000_000, 1_200_000),
            Triple(540, 2_500_000, 600_000),
        )

        /** maxBytes 안에 들어오는 가장 좋은 단계. 너무 길어 540p 최소도 안 되면 null. 원본보다 키우지 않는다. */
        fun make(durationSeconds: Double, maxBytes: Long, sourceShortSide: Int?): VideoEncodePlan? {
            if (durationSeconds <= 0) return null
            val available = maxBytes * 8 * 0.9 / durationSeconds - AUDIO_BITRATE
            val step = LADDER.firstOrNull { available >= it.third } ?: return null
            return VideoEncodePlan(
                shortSide = sourceShortSide?.let { minOf(step.first, it) } ?: step.first,
                videoBitrate = minOf(step.second.toDouble(), available).toInt(),
            )
        }

        /** 처음 두 번은 계획대로(두 번째는 75%), 그래도 넘치면 해상도만 낮춰 다시. */
        fun attempts(durationSeconds: Double, maxBytes: Long, sourceShortSide: Int?): List<VideoEncodePlan> = buildList {
            make(durationSeconds, maxBytes, sourceShortSide)?.let { p ->
                add(p)
                add(p.copy(videoBitrate = p.videoBitrate?.let { (it * 0.75).toInt() }))
            }
            add(VideoEncodePlan(shortSide = 720, videoBitrate = null))
            add(VideoEncodePlan(shortSide = 480, videoBitrate = null))
        }
    }
}
