package com.muyeon.app.ui.bit.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.muyeon.app.ui.bit.BitDimens
import com.muyeon.app.ui.bit.BitPose
import com.muyeon.app.ui.bit.character.BitCharacter
import com.muyeon.app.ui.bit.character.BitMood

/** 상황 → 표정. */
val BitPose.mood: BitMood
    get() = when (this) {
        BitPose.EXPLORE -> BitMood.FIND
        BitPose.HELLO -> BitMood.EMPATHY
        BitPose.CELEBRATE -> BitMood.JOY
        BitPose.CONSULT -> BitMood.SORRY
    }

/** 말풍선 위 큰 비트 — 상황마다 표정이 다르다. */
@Composable
fun BitPoseImage(pose: BitPose, modifier: Modifier = Modifier) {
    BitCharacter(pose.mood, BitDimens.poseWidth, modifier.testTag(BitTags.POSE + pose.name))
}
