package com.zevra.android.presentation.common

import android.animation.ValueAnimator
import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zevra.android.presentation.theme.ZevraColors
import kotlinx.coroutines.delay
import kotlin.math.min

enum class EyeLogoAnimationMode {
    IDLE,
    SPLASH_GLOW,
    SINGLE_BLINK
}

internal object EyeBlinkAnimationMath {
    fun clampUnit(value: Float): Float = value.coerceIn(0f, 1f)

    fun lerpFloat(start: Float, stop: Float, fraction: Float): Float {
        val t = clampUnit(fraction)
        return start + (stop - start) * t
    }

    fun lerpOffset(start: Offset, stop: Offset, fraction: Float): Offset {
        val t = clampUnit(fraction)
        return Offset(
            x = start.x + (stop.x - start.x) * t,
            y = start.y + (stop.y - start.y) * t
        )
    }

    fun shouldDrawIris(blinkProgress: Float): Boolean = clampUnit(blinkProgress) < 0.97f
}

/**
 * Animated Zevra Eye Logo composed of two strictly separated layers:
 * 1. [EyeLogoBackgroundLayer]: Completely static backdrop and soft ground shadow.
 * 2. [EyeLogoLineArtLayer]: Transparent-background eye line-art layer (the ONLY animated layer).
 */
@Composable
fun AnimatedEyeLogo(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    animationMode: EyeLogoAnimationMode = EyeLogoAnimationMode.IDLE,
    onBlinkFinished: () -> Unit = {}
) {
    val context = LocalContext.current
    val animationsEnabled = remember(context) { areSystemAnimationsEnabled(context) }
    val currentOnBlinkFinished by rememberUpdatedState(onBlinkFinished)

    val glowRamp = remember { Animatable(0f) }
    val blinkProgress = remember { Animatable(0f) }

    LaunchedEffect(animationMode, animationsEnabled) {
        when (animationMode) {
            EyeLogoAnimationMode.IDLE -> {
                glowRamp.snapTo(0f)
                blinkProgress.snapTo(0f)
            }

            EyeLogoAnimationMode.SPLASH_GLOW -> {
                blinkProgress.snapTo(0f)
                if (!animationsEnabled) {
                    glowRamp.snapTo(0f)
                } else {
                    glowRamp.snapTo(0f)
                    glowRamp.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing)
                    )
                }
            }

            EyeLogoAnimationMode.SINGLE_BLINK -> {
                glowRamp.snapTo(0f)
                if (!animationsEnabled) {
                    blinkProgress.snapTo(0f)
                    currentOnBlinkFinished()
                } else {
                    blinkProgress.snapTo(0f)
                    delay(160L)
                    blinkProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 105, easing = FastOutLinearInEasing)
                    )
                    delay(45L)
                    blinkProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 155, easing = FastOutSlowInEasing)
                    )
                    blinkProgress.snapTo(0f)
                    currentOnBlinkFinished()
                }
            }
        }
    }

    val splashPulse = if (animationMode == EyeLogoAnimationMode.SPLASH_GLOW && animationsEnabled) {
        val infiniteTransition = rememberInfiniteTransition(label = "eyeGlowPulse")
        val pulse by infiniteTransition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "eyeGlowPulseValue"
        )
        pulse
    } else {
        0f
    }

    val effectiveGlow = if (animationMode == EyeLogoAnimationMode.SPLASH_GLOW && animationsEnabled) {
        EyeBlinkAnimationMath.clampUnit(glowRamp.value * splashPulse)
    } else {
        0f
    }

    val effectiveBlink = if (animationMode == EyeLogoAnimationMode.SINGLE_BLINK && animationsEnabled) {
        EyeBlinkAnimationMath.clampUnit(blinkProgress.value)
    } else {
        0f
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .semantics { contentDescription = "Zevra Eye Logo" },
        contentAlignment = Alignment.Center
    ) {
        // Layer 1: Static background + shadow (NEVER animates opacity, brightness, scale, position, color, or blur)
        EyeLogoBackgroundLayer(modifier = Modifier.fillMaxSize())

        // Layer 2: Transparent eye line-art layer (ONLY layer permitted to animate)
        EyeLogoLineArtLayer(
            glowIntensity = effectiveGlow,
            blinkProgress = effectiveBlink,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun EyeLogoBackgroundLayer(
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFFD3D3D6),
                    0.52f to Color(0xFFECECEE),
                    1.0f to Color(0xFFFAFAFA)
                ),
                start = Offset(w * 0.08f, h * 0.96f),
                end = Offset(w * 0.92f, h * 0.04f)
            )
        )

        val shadowCenter = Offset(w * 0.50f, h * 0.855f)
        val shadowRadiusX = w * 0.36f
        withTransform({
            scale(scaleX = 1f, scaleY = 0.14f, pivot = shadowCenter)
        }) {
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0x46000000),
                        0.45f to Color(0x20000000),
                        1.0f to Color.Transparent
                    ),
                    center = shadowCenter,
                    radius = shadowRadiusX
                ),
                radius = shadowRadiusX,
                center = shadowCenter
            )
        }
    }
}

@Composable
private fun EyeLogoLineArtLayer(
    glowIntensity: Float,
    blinkProgress: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val minDim = min(w, h)
        val t = EyeBlinkAnimationMath.clampUnit(blinkProgress)
        val glow = EyeBlinkAnimationMath.clampUnit(glowIntensity)

        fun pt(x: Float, y: Float) = Offset(x * w, y * h)

        // Restrained ink sheen on glow while strictly preserving the black line-art identity
        val lineArtColor = if (glow > 0f) {
            lerp(Color.Black, Color(0xFF211B3A), glow * 0.28f)
        } else {
            Color.Black
        }

        // Eyebrow (static anchor above the eye)
        val eyebrowPath = Path().apply {
            moveTo(0.315f * w, 0.262f * h)
            cubicTo(
                0.480f * w, 0.246f * h,
                0.625f * w, 0.256f * h,
                0.675f * w, 0.286f * h
            )
            cubicTo(
                0.735f * w, 0.324f * h,
                0.785f * w, 0.388f * h,
                0.828f * w, 0.456f * h
            )
            cubicTo(
                0.772f * w, 0.398f * h,
                0.718f * w, 0.342f * h,
                0.656f * w, 0.305f * h
            )
            cubicTo(
                0.595f * w, 0.272f * h,
                0.455f * w, 0.264f * h,
                0.315f * w, 0.262f * h
            )
            close()
        }

        // Lower eyelid (resting baseline)
        val lowerLidInnerStart = pt(0.374f, 0.486f)
        val lowerLidInnerC1 = pt(0.452f, 0.578f)
        val lowerLidInnerC2 = pt(0.618f, 0.612f)
        val innerRightCorner = pt(0.786f, 0.596f)
        val outerRightTip = pt(0.820f, 0.635f)

        val lowerEyelidPath = Path().apply {
            moveTo(0.350f * w, 0.496f * h)
            cubicTo(
                0.440f * w, 0.596f * h,
                0.585f * w, 0.632f * h,
                0.705f * w, 0.625f * h
            )
            cubicTo(
                0.752f * w, 0.623f * h,
                0.792f * w, 0.626f * h,
                outerRightTip.x, outerRightTip.y
            )
            lineTo(innerRightCorner.x, innerRightCorner.y)
            cubicTo(
                lowerLidInnerC2.x, lowerLidInnerC2.y,
                lowerLidInnerC1.x, lowerLidInnerC1.y,
                lowerLidInnerStart.x, lowerLidInnerStart.y
            )
            close()
        }

        // Upper eyelid + wing (smoothly lowers during blink from open arc down to lower lid line)
        val wingTip = EyeBlinkAnimationMath.lerpOffset(pt(0.114f, 0.302f), pt(0.138f, 0.422f), t)
        val wingOuterC1 = EyeBlinkAnimationMath.lerpOffset(pt(0.175f, 0.388f), pt(0.205f, 0.468f), t)
        val wingOuterC2 = EyeBlinkAnimationMath.lerpOffset(pt(0.245f, 0.415f), pt(0.278f, 0.484f), t)
        val upperRootOuter = EyeBlinkAnimationMath.lerpOffset(pt(0.365f, 0.415f), pt(0.374f, 0.480f), t)

        val upperOuterC1 = EyeBlinkAnimationMath.lerpOffset(pt(0.460f, 0.394f), pt(0.462f, 0.556f), t)
        val upperOuterC2 = EyeBlinkAnimationMath.lerpOffset(pt(0.555f, 0.392f), pt(0.602f, 0.588f), t)
        val upperOuterMid = EyeBlinkAnimationMath.lerpOffset(pt(0.665f, 0.416f), pt(0.695f, 0.586f), t)
        val upperOuterDrop1 = EyeBlinkAnimationMath.lerpOffset(pt(0.735f, 0.442f), pt(0.752f, 0.592f), t)
        val upperOuterDrop2 = EyeBlinkAnimationMath.lerpOffset(pt(0.786f, 0.520f), pt(0.795f, 0.608f), t)

        val upperInnerStart = EyeBlinkAnimationMath.lerpOffset(pt(0.345f, 0.436f), pt(0.374f, 0.494f), t)
        val upperInnerC1 = EyeBlinkAnimationMath.lerpOffset(pt(0.450f, 0.418f), lowerLidInnerC1, t)
        val upperInnerC2 = EyeBlinkAnimationMath.lerpOffset(pt(0.618f, 0.432f), lowerLidInnerC2, t)

        val wingInnerC1 = EyeBlinkAnimationMath.lerpOffset(pt(0.245f, 0.436f), pt(0.275f, 0.502f), t)
        val wingInnerC2 = EyeBlinkAnimationMath.lerpOffset(pt(0.165f, 0.405f), pt(0.195f, 0.482f), t)

        val upperEyelidPath = Path().apply {
            moveTo(wingTip.x, wingTip.y)
            cubicTo(wingOuterC1.x, wingOuterC1.y, wingOuterC2.x, wingOuterC2.y, upperRootOuter.x, upperRootOuter.y)
            cubicTo(upperOuterC1.x, upperOuterC1.y, upperOuterC2.x, upperOuterC2.y, upperOuterMid.x, upperOuterMid.y)
            cubicTo(upperOuterDrop1.x, upperOuterDrop1.y, upperOuterDrop2.x, upperOuterDrop2.y, outerRightTip.x, outerRightTip.y)
            lineTo(innerRightCorner.x, innerRightCorner.y)
            cubicTo(upperInnerC2.x, upperInnerC2.y, upperInnerC1.x, upperInnerC1.y, upperInnerStart.x, upperInnerStart.y)
            cubicTo(wingInnerC1.x, wingInnerC1.y, wingInnerC2.x, wingInnerC2.y, wingTip.x, wingTip.y)
            close()
        }

        // Secondary eyelashes (sweep gracefully with the upper eyelid margin)
        val lash2Tip = EyeBlinkAnimationMath.lerpOffset(pt(0.206f, 0.295f), pt(0.226f, 0.404f), t)
        val lash2OuterC1 = EyeBlinkAnimationMath.lerpOffset(pt(0.262f, 0.362f), pt(0.280f, 0.448f), t)
        val lash2OuterC2 = EyeBlinkAnimationMath.lerpOffset(pt(0.318f, 0.400f), pt(0.334f, 0.474f), t)
        val lash2RootOuter = EyeBlinkAnimationMath.lerpOffset(pt(0.388f, 0.414f), pt(0.396f, 0.484f), t)
        val lash2RootInner = EyeBlinkAnimationMath.lerpOffset(pt(0.352f, 0.422f), pt(0.362f, 0.488f), t)
        val lash2InnerC1 = EyeBlinkAnimationMath.lerpOffset(pt(0.290f, 0.398f), pt(0.308f, 0.470f), t)
        val lash2InnerC2 = EyeBlinkAnimationMath.lerpOffset(pt(0.240f, 0.356f), pt(0.258f, 0.442f), t)

        val lash2Path = Path().apply {
            moveTo(lash2Tip.x, lash2Tip.y)
            cubicTo(lash2OuterC1.x, lash2OuterC1.y, lash2OuterC2.x, lash2OuterC2.y, lash2RootOuter.x, lash2RootOuter.y)
            lineTo(lash2RootInner.x, lash2RootInner.y)
            cubicTo(lash2InnerC1.x, lash2InnerC1.y, lash2InnerC2.x, lash2InnerC2.y, lash2Tip.x, lash2Tip.y)
            close()
        }

        val lash3Tip = EyeBlinkAnimationMath.lerpOffset(pt(0.278f, 0.293f), pt(0.296f, 0.406f), t)
        val lash3OuterC1 = EyeBlinkAnimationMath.lerpOffset(pt(0.322f, 0.352f), pt(0.338f, 0.448f), t)
        val lash3OuterC2 = EyeBlinkAnimationMath.lerpOffset(pt(0.368f, 0.390f), pt(0.382f, 0.476f), t)
        val lash3RootOuter = EyeBlinkAnimationMath.lerpOffset(pt(0.425f, 0.408f), pt(0.432f, 0.494f), t)
        val lash3RootInner = EyeBlinkAnimationMath.lerpOffset(pt(0.395f, 0.416f), pt(0.404f, 0.494f), t)
        val lash3InnerC1 = EyeBlinkAnimationMath.lerpOffset(pt(0.345f, 0.392f), pt(0.360f, 0.472f), t)
        val lash3InnerC2 = EyeBlinkAnimationMath.lerpOffset(pt(0.306f, 0.350f), pt(0.322f, 0.442f), t)

        val lash3Path = Path().apply {
            moveTo(lash3Tip.x, lash3Tip.y)
            cubicTo(lash3OuterC1.x, lash3OuterC1.y, lash3OuterC2.x, lash3OuterC2.y, lash3RootOuter.x, lash3RootOuter.y)
            lineTo(lash3RootInner.x, lash3RootInner.y)
            cubicTo(lash3InnerC1.x, lash3InnerC1.y, lash3InnerC2.x, lash3InnerC2.y, lash3Tip.x, lash3Tip.y)
            close()
        }

        val lash4Tip = EyeBlinkAnimationMath.lerpOffset(pt(0.352f, 0.348f), pt(0.368f, 0.446f), t)
        val lash4OuterC1 = EyeBlinkAnimationMath.lerpOffset(pt(0.388f, 0.382f), pt(0.402f, 0.472f), t)
        val lash4OuterC2 = EyeBlinkAnimationMath.lerpOffset(pt(0.420f, 0.398f), pt(0.432f, 0.490f), t)
        val lash4RootOuter = EyeBlinkAnimationMath.lerpOffset(pt(0.460f, 0.405f), pt(0.466f, 0.506f), t)
        val lash4RootInner = EyeBlinkAnimationMath.lerpOffset(pt(0.430f, 0.410f), pt(0.438f, 0.502f), t)
        val lash4InnerC1 = EyeBlinkAnimationMath.lerpOffset(pt(0.398f, 0.396f), pt(0.412f, 0.484f), t)
        val lash4InnerC2 = EyeBlinkAnimationMath.lerpOffset(pt(0.372f, 0.378f), pt(0.388f, 0.468f), t)

        val lash4Path = Path().apply {
            moveTo(lash4Tip.x, lash4Tip.y)
            cubicTo(lash4OuterC1.x, lash4OuterC1.y, lash4OuterC2.x, lash4OuterC2.y, lash4RootOuter.x, lash4RootOuter.y)
            lineTo(lash4RootInner.x, lash4RootInner.y)
            cubicTo(lash4InnerC1.x, lash4InnerC1.y, lash4InnerC2.x, lash4InnerC2.y, lash4Tip.x, lash4Tip.y)
            close()
        }

        // Dynamic eye opening region (between moving upper lid inner edge & static lower lid inner edge)
        val eyeOpeningPath = Path().apply {
            moveTo(upperInnerStart.x, upperInnerStart.y)
            cubicTo(upperInnerC1.x, upperInnerC1.y, upperInnerC2.x, upperInnerC2.y, innerRightCorner.x, innerRightCorner.y)
            cubicTo(lowerLidInnerC2.x, lowerLidInnerC2.y, lowerLidInnerC1.x, lowerLidInnerC1.y, lowerLidInnerStart.x, lowerLidInnerStart.y)
            close()
        }

        // Iris & Pupil with transparent catchlight & bottom crescent cutout (PathOperation.Difference)
        val irisCenter = pt(0.562f, 0.502f)
        val irisRadius = 0.088f * minDim
        val irisBasePath = Path().apply {
            addOval(
                Rect(
                    left = irisCenter.x - irisRadius,
                    top = irisCenter.y - irisRadius,
                    right = irisCenter.x + irisRadius,
                    bottom = irisCenter.y + irisRadius
                )
            )
        }
        val topCatchlightCenter = pt(0.532f, 0.474f)
        val topCatchlightRadius = 0.020f * minDim
        val catchlightPath = Path().apply {
            addOval(
                Rect(
                    left = topCatchlightCenter.x - topCatchlightRadius,
                    top = topCatchlightCenter.y - topCatchlightRadius,
                    right = topCatchlightCenter.x + topCatchlightRadius,
                    bottom = topCatchlightCenter.y + topCatchlightRadius
                )
            )
        }
        val crescentPath = Path().apply {
            moveTo(0.502f * w, 0.528f * h)
            cubicTo(0.524f * w, 0.560f * h, 0.574f * w, 0.572f * h, 0.616f * w, 0.544f * h)
            cubicTo(0.586f * w, 0.582f * h, 0.518f * w, 0.578f * h, 0.502f * w, 0.528f * h)
            close()
        }
        val cutouts = Path.combine(PathOperation.Union, catchlightPath, crescentPath)
        val irisWithCutouts = Path.combine(PathOperation.Difference, irisBasePath, cutouts).apply {
            fillType = PathFillType.EvenOdd
        }

        // Phase A: Soft, restrained stroke-hugging glow ONLY on the eye line-art layer
        if (glow > 0f) {
            val haloColor = ZevraColors.PrimaryLight
            val haloLayers = listOf(
                Pair(0.052f * minDim, 0.045f * glow),
                Pair(0.030f * minDim, 0.075f * glow),
                Pair(0.015f * minDim, 0.115f * glow)
            )
            val glowStrokes = listOf(eyebrowPath, upperEyelidPath, lash2Path, lash3Path, lash4Path, lowerEyelidPath)

            haloLayers.forEach { (strokeWidth, alpha) ->
                val strokeStyle = Stroke(
                    width = strokeWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
                val color = haloColor.copy(alpha = alpha)
                glowStrokes.forEach { path ->
                    drawPath(path = path, color = color, style = strokeStyle)
                }
                if (EyeBlinkAnimationMath.shouldDrawIris(t)) {
                    clipPath(eyeOpeningPath) {
                        drawPath(path = irisBasePath, color = color, style = strokeStyle)
                    }
                }
            }

            if (EyeBlinkAnimationMath.shouldDrawIris(t)) {
                clipPath(eyeOpeningPath) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                ZevraColors.WhiteSurface.copy(alpha = 0.55f * glow),
                                ZevraColors.PrimaryLight.copy(alpha = 0.22f * glow),
                                Color.Transparent
                            ),
                            center = topCatchlightCenter,
                            radius = topCatchlightRadius * 2.2f
                        ),
                        radius = topCatchlightRadius * 2.2f,
                        center = topCatchlightCenter
                    )
                }
            }
        }

        // Crisp black eye line-art strokes
        drawPath(eyebrowPath, color = lineArtColor)
        drawPath(lash2Path, color = lineArtColor)
        drawPath(lash3Path, color = lineArtColor)
        drawPath(lash4Path, color = lineArtColor)
        drawPath(upperEyelidPath, color = lineArtColor)
        drawPath(lowerEyelidPath, color = lineArtColor)

        // Iris & pupil clipped cleanly inside the dynamic eye opening so the upper lid naturally covers it on blink
        if (EyeBlinkAnimationMath.shouldDrawIris(t)) {
            clipPath(eyeOpeningPath) {
                drawPath(irisWithCutouts, color = lineArtColor)
            }
        }
    }
}

private fun areSystemAnimationsEnabled(context: Context): Boolean {
    return try {
        val animatorsEnabled = ValueAnimator.areAnimatorsEnabled()
        val durationScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        animatorsEnabled && durationScale > 0f
    } catch (_: Throwable) {
        true
    }
}
