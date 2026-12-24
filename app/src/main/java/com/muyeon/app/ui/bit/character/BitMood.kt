package com.muyeon.app.ui.bit.character

import androidx.annotation.DrawableRes
import com.muyeon.app.R
import java.util.Calendar
import java.util.TimeZone

/** 비트 표정 — 화면은 표정만 말하고 그림 · 움직임은 [BitMoods.look] 표가 정한다. 새 표정 = 여기 이름 하나 + 표에 줄 하나. */
enum class BitMood {
    IDLE, THINK, EMPATHY, JOY, WORRY, CURIOUS, CHEER, REST, SANTA, WORK, LOVE, SURPRISE,
    MEMO, FIND, SORRY, TEARFUL, SHY, CELEBRATE;

    /** 서버 `mood` 값. */
    val key: String get() = name.lowercase()

    companion object {
        /** 없으면 null, 모르는 값이면 IDLE. */
        fun of(key: String?): BitMood? = key?.let { k -> entries.firstOrNull { it.key == k } ?: IDLE }
    }
}

enum class Blink { NONE, BOTH, LEFT_ONLY }

/** 그림 한 장 — [wide] 는 판보다 1.2배 큰 그림(가운데 맞춤, 판 밖으로 나가도 자르지 않는다). */
data class Art(@DrawableRes val id: Int, val wide: Boolean = false)

/** 눈 하나와 그 가운데(판 안의 자리 0~1) — 깜빡임의 중심. */
data class Eye(@DrawableRes val id: Int, val x: Float, val y: Float)

/** 떠 있는 것 하나 — [lateS] 만큼 늦게 시작하고, 회전 · 크기는 자기 판의 ([pivotX], [pivotY]) 를 중심으로. */
data class BitProp(@DrawableRes val id: Int, val motion: PropMotion, val wide: Boolean = false, val lateS: Float = 0f, val pivotX: Float = .5f, val pivotY: Float = .5f)

/** 표정 하나의 그림과 움직임(~/muyeon-bit-consult-ref/beat/SPEC.md). */
data class BitLook(
    val left: Eye,
    val right: Eye,
    /** 볼 · 눈썹 · 모자 · 노트북 · 메모장. */
    val on: Art? = null,
    val props: List<BitProp> = emptyList(),
    val blink: Blink = Blink.NONE,
    /** 눈만의 되풀이(두근 · 읽기 · 들여다보기). */
    val eyes: EyeMotion = EyeMotion.NONE,
    val breathS: Float = 1.7f,
    val swayDeg: Float = 1.4f,
    val swayS: Float = 2.9f,
    /** 몸 전체 갸우뚱. */
    val tiltDeg: Float = 0f,
    /** 이 표정이 될 때 폴짝 — 높이(판 비율) · 번. */
    val hopHeight: Float = 0f,
    val hops: Int = 0,
    /** 그 뒤에도 가끔 폴짝. */
    val keepsHopping: Boolean = false,
    /** 머리(이름표 위)에서의 크기 — 앞에 놓인 물건이 이름표에 가리지 않게. */
    val headScale: Float = 1f,
)

object BitMoods {
    /** 표정 표 — 모든 표정이 있다(시험으로 확인). santa 의 눈은 idle 것. */
    val look: Map<BitMood, BitLook> = mapOf(
        BitMood.IDLE to BitLook(
            Eye(R.drawable.beat_eye_idle_l, .3448f, .631f), Eye(R.drawable.beat_eye_idle_r, .6532f, .631f),
            blink = Blink.BOTH,
        ),
        BitMood.THINK to BitLook(
            Eye(R.drawable.beat_eye_think_l, .381f, .5988f), Eye(R.drawable.beat_eye_think_r, .6512f, .5645f),
            props = listOf(BitProp(R.drawable.beat_prop_think_1, PropMotion.DROP), BitProp(R.drawable.beat_prop_think_2, PropMotion.DROP, lateS = .32f), BitProp(R.drawable.beat_prop_think_3, PropMotion.DROP, lateS = .64f)),
            blink = Blink.BOTH,
        ),
        BitMood.EMPATHY to BitLook(
            Eye(R.drawable.beat_eye_empathy_l, .3488f, .625f), Eye(R.drawable.beat_eye_empathy_r, .6512f, .625f),
            on = Art(R.drawable.beat_on_empathy),
        ),
        BitMood.JOY to BitLook(
            Eye(R.drawable.beat_eye_joy_l, .3508f, .623f), Eye(R.drawable.beat_eye_joy_r, .6492f, .621f),
            on = Art(R.drawable.beat_on_joy),
            props = listOf(BitProp(R.drawable.beat_prop_joy, PropMotion.TWINKLE)),
            hopHeight = .09f, hops = 2, keepsHopping = true,
        ),
        BitMood.WORRY to BitLook(
            Eye(R.drawable.beat_eye_worry_l, .3508f, .631f), Eye(R.drawable.beat_eye_worry_r, .6492f, .631f),
            on = Art(R.drawable.beat_on_worry),
            blink = Blink.BOTH,
            swayDeg = .7f,
        ),
        BitMood.CURIOUS to BitLook(
            Eye(R.drawable.beat_eye_curious_l, .3448f, .5988f), Eye(R.drawable.beat_eye_curious_r, .6452f, .6593f),
            props = listOf(BitProp(R.drawable.beat_prop_curious, PropMotion.BOB)),
            blink = Blink.BOTH,
            tiltDeg = 10f,
        ),
        BitMood.CHEER to BitLook(
            Eye(R.drawable.beat_eye_cheer_l, .3448f, .631f), Eye(R.drawable.beat_eye_cheer_r, .6573f, .627f),
            on = Art(R.drawable.beat_on_cheer),
            blink = Blink.LEFT_ONLY,
        ),
        BitMood.REST to BitLook(
            Eye(R.drawable.beat_eye_rest_l, .3488f, .6411f), Eye(R.drawable.beat_eye_rest_r, .6512f, .6411f),
            breathS = 2.6f, swayDeg = .7f,
        ),
        BitMood.SANTA to BitLook(
            Eye(R.drawable.beat_eye_idle_l, .3448f, .631f), Eye(R.drawable.beat_eye_idle_r, .6532f, .631f),
            on = Art(R.drawable.beat_on_santa),
            blink = Blink.BOTH,
        ),
        BitMood.WORK to BitLook(
            Eye(R.drawable.beat_eye_work_l, .4204f, .6341f), Eye(R.drawable.beat_eye_work_r, .7198f, .628f),
            on = Art(R.drawable.beat_on_work, wide = true),
            blink = Blink.BOTH,
            eyes = EyeMotion.READ,
            headScale = .84f,
        ),
        BitMood.LOVE to BitLook(
            Eye(R.drawable.beat_eye_love_l, .3488f, .631f), Eye(R.drawable.beat_eye_love_r, .6512f, .631f),
            on = Art(R.drawable.beat_on_love),
            props = listOf(BitProp(R.drawable.beat_prop_love, PropMotion.TWINKLE)),
            eyes = EyeMotion.PULSE,
        ),
        BitMood.SURPRISE to BitLook(
            Eye(R.drawable.beat_eye_surprise_l, .3448f, .631f), Eye(R.drawable.beat_eye_surprise_r, .6552f, .631f),
            props = listOf(BitProp(R.drawable.beat_prop_surprise, PropMotion.POP)),
            blink = Blink.BOTH,
            hopHeight = .06f, hops = 1,
        ),
        BitMood.MEMO to BitLook(
            Eye(R.drawable.beat_eye_memo_l, .4304f, .6472f), Eye(R.drawable.beat_eye_memo_r, .7248f, .6331f),
            on = Art(R.drawable.beat_on_memo, wide = true),
            props = listOf(BitProp(R.drawable.beat_prop_memo, PropMotion.WRITE, wide = true, pivotX = .73f, pivotY = .86f), BitProp(R.drawable.beat_spark_memo, PropMotion.TWINKLE, wide = true)),
            blink = Blink.BOTH,
            headScale = .84f,
        ),
        BitMood.FIND to BitLook(
            Eye(R.drawable.beat_eye_find_l, .3468f, .63f), Eye(R.drawable.beat_eye_find_r, .6512f, .631f),
            props = listOf(BitProp(R.drawable.beat_prop_find, PropMotion.PEEK)),
            blink = Blink.BOTH,
            eyes = EyeMotion.PEEK,
        ),
        BitMood.SORRY to BitLook(
            Eye(R.drawable.beat_eye_sorry_l, .3468f, .63f), Eye(R.drawable.beat_eye_sorry_r, .6532f, .63f),
            on = Art(R.drawable.beat_on_sorry),
            props = listOf(BitProp(R.drawable.beat_prop_sorry, PropMotion.SWEAT)),
            blink = Blink.BOTH,
        ),
        BitMood.TEARFUL to BitLook(
            Eye(R.drawable.beat_eye_tearful_l, .3468f, .629f), Eye(R.drawable.beat_eye_tearful_r, .6532f, .629f),
            on = Art(R.drawable.beat_on_tearful),
            props = listOf(BitProp(R.drawable.beat_prop_tearful, PropMotion.TEAR)),
        ),
        BitMood.SHY to BitLook(
            Eye(R.drawable.beat_eye_shy_l, .3508f, .629f), Eye(R.drawable.beat_eye_shy_r, .6492f, .628f),
            on = Art(R.drawable.beat_on_shy),
            props = listOf(BitProp(R.drawable.beat_prop_shy, PropMotion.BOB)),
            swayS = 1.5f,
        ),
        BitMood.CELEBRATE to BitLook(
            Eye(R.drawable.beat_eye_celebrate_l, .3508f, .623f), Eye(R.drawable.beat_eye_celebrate_r, .6492f, .622f),
            on = Art(R.drawable.beat_on_celebrate),
            props = listOf(BitProp(R.drawable.beat_prop_celebrate, PropMotion.CONFETTI)),
            hopHeight = .09f, hops = 2, keepsHopping = true,
        ),
    )

    /** 산타 모자 — 표정이 아니라 덧그림이라 표정이 바뀌어도 그대로다. */
    val hat = Art(R.drawable.beat_on_santa)

    /** 12월 18~25일(한국)에는 모자를 쓴다. */
    fun wearsHat(nowMillis: Long): Boolean {
        val day = Calendar.getInstance(TimeZone.getTimeZone("Asia/Seoul")).apply { timeInMillis = nowMillis }
        return day.get(Calendar.MONTH) == Calendar.DECEMBER && day.get(Calendar.DAY_OF_MONTH) in 18..25
    }
}
