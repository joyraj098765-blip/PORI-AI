package com.poriai.app

import kotlin.math.sin

/**
 * Lightweight procedural skeletal pose for the current locally-rendered fairy.
 * Angles are degrees and are intentionally bounded for stable mobile rendering.
 */
internal data class PoriAvatarPose(
    val floatY: Float,
    val headYaw: Float,
    val headPitch: Float,
    val headTilt: Float,
    val torsoSway: Float,
    val leftUpperArm: Float,
    val rightUpperArm: Float,
    val leftForearm: Float,
    val rightForearm: Float,
    val hairSway: Float
)

internal object PoriAvatarRig {
    fun pose(state: PoriAvatarState, seconds: Float): PoriAvatarPose {
        val t = seconds.coerceAtLeast(0f)
        val breath = sin(t * 1.25f)
        val slowSway = sin(t * 0.72f)
        val quick = sin(t * 2.4f)
        val speaking = sin(t * 7.5f)
        val pose = when (state) {
            PoriAvatarState.IDLE -> PoriAvatarPose(
                breath * 0.045f, slowSway * 2.5f, breath * 1.2f, slowSway * 1.5f,
                slowSway * 1.4f, -4f + breath * 2f, 4f - breath * 2f, -3f, 3f, quick * 2.5f
            )
            PoriAvatarState.LISTENING -> PoriAvatarPose(
                breath * 0.025f, quick * 3.5f, -3f + breath * 1.4f, -2.5f + quick * 1.5f,
                -1.2f, -9f, 9f, -7f, 7f, quick * 3.8f
            )
            PoriAvatarState.THINKING -> PoriAvatarPose(
                breath * 0.018f, slowSway * 7f, 7f + sin(t * 1.8f) * 2f, 5f + slowSway * 2f,
                slowSway * 2f, -18f, 18f, -28f, 28f, slowSway * 2f
            )
            PoriAvatarState.SPEAKING -> PoriAvatarPose(
                breath * 0.035f, sin(t * 3.4f) * 3f, sin(t * 5f) * 1.8f, sin(t * 2.2f) * 2f,
                sin(t * 2.1f) * 1.7f, -12f + speaking * 5f, 12f - speaking * 5f,
                -16f + speaking * 8f, 16f - speaking * 8f, speaking * 3f
            )
        }
        return pose.copy(
            headYaw = pose.headYaw.coerceIn(-10f, 10f),
            headPitch = pose.headPitch.coerceIn(-8f, 12f),
            headTilt = pose.headTilt.coerceIn(-8f, 8f),
            torsoSway = pose.torsoSway.coerceIn(-4f, 4f),
            leftUpperArm = pose.leftUpperArm.coerceIn(-25f, 25f),
            rightUpperArm = pose.rightUpperArm.coerceIn(-25f, 25f),
            leftForearm = pose.leftForearm.coerceIn(-35f, 35f),
            rightForearm = pose.rightForearm.coerceIn(-35f, 35f),
            hairSway = pose.hairSway.coerceIn(-6f, 6f)
        )
    }
}
