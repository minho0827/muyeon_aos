package com.muyeon.app.ui.bit.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.muyeon.app.R
import com.muyeon.app.ui.bit.BitDimens
import com.muyeon.app.ui.bit.BitAvatarMode
import com.muyeon.app.ui.bit.BitPose

/*
 * ★ 2026-12-15 상황별 비트 그림 — A 새싹머리 세트(웹과 같은 자리). 꾸밈 그림이라 접근성 이름 없음.
 */

@DrawableRes
fun BitPose.drawable(): Int = when (this) {
    BitPose.EXPLORE -> R.drawable.bit_pose_explore
    BitPose.HELLO -> R.drawable.bit_pose_hello
    BitPose.CELEBRATE -> R.drawable.bit_pose_celebrate
    BitPose.CONSULT -> R.drawable.bit_pose_consult
}

/** 상황 그림 → 움직임(docs/bit-motion.md 표). */
fun BitPose.motion(): BitAvatarMode = when (this) {
    BitPose.EXPLORE -> BitAvatarMode.SWAY
    BitPose.HELLO -> BitAvatarMode.TILT
    BitPose.CELEBRATE -> BitAvatarMode.HOP
    BitPose.CONSULT -> BitAvatarMode.BREATHE
}

/** 말풍선 위 큰 그림 ~96×80dp, 비율 맞춤 · 상황별 움직임. */
@Composable
fun BitPoseImage(pose: BitPose, modifier: Modifier = Modifier) {
    BitAnimatedImage(
        pose.drawable(),
        pose.motion(),
        modifier.size(BitDimens.poseWidth, BitDimens.poseHeight).testTag(BitTags.POSE + pose.name),
    )
}
