package com.muyeon.app.ui.earnloop.beet.grow.motion

/** 그 순간의 자세. 단위는 그림 380×420 기준 px · 도. 값의 뜻은 기획안 motion.js 의 REST 와 같다. */
internal data class BeetPose(
    var x: Double = 0.0, var y: Double = 0.0, var aura: Double = 0.0, var scale: Double = 1.0, var sx: Double = 1.0, var sy: Double = 1.0,
    var crack: Double = 0.0, var leak: Double = 0.0, var flat: Double = 0.0, var turn: Double = 0.0, var roll: Double = 0.0,
    var head: Double = 0.0, var tilt: Double = 0.0, var twist: Double = 0.0, var look: Double = 0.0, var lookY: Double = 0.0,
    var ear: Double = 0.0, var push: Double = 0.0, var sheen: Double = 0.0, var white: Double = 0.0, var glow: Double = 0.0, var blush: Double = 0.0,
    var haloIn: Double = 1.0, var haloTurn: Double = 0.0, var eyeS: Double = 1.0, var smile: Double = 0.0, var close: Double = 0.0, var glint: Double = 0.0, var heart: Double = 0.0,
    // 늦게 따라오는 것들([BeetFollow] 가 채운다)
    var lean: Double = 0.0, var earLag: Double = 0.0, var earDrop: Double = 0.0, var orbX: Double = 0.0, var orbY: Double = 0.0,
    var haloLean: Double = 0.0, var haloY: Double = 0.0, var haloLook: Double = 0.0,
    /** 앞을 보는 정도 0~1 — 돌면 귀 · 꼬리 휘기를 푼다. */
    var front: Double = 1.0,
) {
    /** 지금 기운 각도(고개 + 몸). */
    fun leaning() = head + tilt + twist * .8 + push * .6
}
