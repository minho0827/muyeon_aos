package com.muyeon.app.ui.earnloop.beet.grow.motion

/** 언제 어떤 감정을 보이나(순수 함수). 배운 감정만 쓰고, 아직이면 지금 하는 반응으로 대신한다. 한 번에 하나. */
internal object BeetMood {
    enum class Cue { WATER, SNACK, HARVEST, STROKE, TAP }

    /** 화면에 들어온 순간의 사정. [newDay] 날이 바뀐 첫 입장, [weekAttended] 오늘로 7일 연속 출석, [loveToday] 모두 배운 뒤 하루 한 번 자리가 남았나. */
    data class Entry(val hour: Int, val newDay: Boolean, val weekAttended: Boolean, val allLearned: Boolean, val loveToday: Boolean)

    /** [oneLeft] 물 · 간식을 준 뒤 하트가 한 칸 남았나. */
    fun pick(cue: Cue, learned: Set<String>, oneLeft: Boolean = false): BeetAct {
        val wanted = when (cue) {
            Cue.WATER, Cue.SNACK -> if (oneLeft && BeetAct.FLUTTER.name in learned) BeetAct.FLUTTER else BeetAct.JOY
            Cue.HARVEST -> BeetAct.PROUD
            Cue.STROKE -> BeetAct.SHY
            Cue.TAP -> BeetAct.TAP
        }
        return if (wanted.name in learned) wanted else PLAIN.getValue(cue)
    }

    /** 들어왔을 때 한 번 — 없으면 null. */
    fun enter(e: Entry, learned: Set<String>): BeetAct? = when {
        e.newDay && BeetAct.GLAD.name in learned -> BeetAct.GLAD
        e.weekAttended && BeetAct.EXCITED.name in learned -> BeetAct.EXCITED
        e.allLearned && e.loveToday && BeetAct.LOVE.name in learned -> BeetAct.LOVE
        (e.hour >= 22 || e.hour < 6) && BeetAct.SLEEPY.name in learned -> BeetAct.SLEEPY
        else -> null
    }

    private val PLAIN = mapOf(Cue.WATER to BeetAct.FEED, Cue.SNACK to BeetAct.FEED, Cue.HARVEST to BeetAct.FEED, Cue.STROKE to BeetAct.PET, Cue.TAP to BeetAct.TAP)
}
