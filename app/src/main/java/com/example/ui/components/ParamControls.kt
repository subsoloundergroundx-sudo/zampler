package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.NativeEngine
import com.example.ui.theme.PastelMint
import com.example.ui.theme.PastelPink
import com.example.ui.theme.RetroBorder
import com.example.ui.theme.RetroDarkBg
import com.example.ui.theme.RetroGlassSurface
import com.example.ui.theme.RetroTextDisabled
import com.example.ui.theme.RetroTextSecondary
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-performance, isolated parameter slider.
 *
 * Avoids screen-wide recompositions by maintaining local state and directly pushing
 * atomic float stores to the audio engine in C++ via lock-free JNI calls.
 * Persists to ViewModel/parent only in onValueChangeFinished.
 * Supports double-tap to reset to defaultValue.
 */
@Composable
fun ParamSlider(
    paramId: Int,
    label: String,
    valueRange: ClosedFloatingPointRange<Float>,
    initial: Float,
    defaultValue: Float = initial,
    displayFormatter: (Float) -> String = { "%.0f%%".format(it * 100f) },
    accentColor: Color = PastelPink,
    steps: Int = 0,
    modifier: Modifier = Modifier,
    onValueChangeFinished: ((Float) -> Unit)? = null,
    onCustomChange: ((Float) -> Unit)? = null
) {
    // Local state strictly isolated to this composable to prevent parent recomposition
    var localValue by remember(initial) { mutableFloatStateOf(initial.coerceIn(valueRange.start, valueRange.endInclusive)) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("param_slider_$paramId")
    ) {
        // Label & Readout Row (Double tap resets to default)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(defaultValue, paramId) {
                    detectTapGestures(
                        onDoubleTap = {
                            localValue = defaultValue
                            if (paramId >= 0) {
                                NativeEngine.setParam(paramId, defaultValue)
                            }
                            onCustomChange?.invoke(defaultValue)
                            onValueChangeFinished?.invoke(defaultValue)
                        }
                    )
                },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp,
                color = RetroTextSecondary,
                letterSpacing = 0.5.sp
            )
            Text(
                text = displayFormatter(localValue),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 8.sp,
                color = accentColor
            )
        }

        // Slider with atomic update on move and parent callback on finish
        Slider(
            value = localValue,
            onValueChange = { newVal ->
                localValue = newVal
                if (paramId >= 0) {
                    NativeEngine.setParam(paramId, newVal)
                }
                onCustomChange?.invoke(newVal)
            },
            onValueChangeFinished = {
                onValueChangeFinished?.invoke(localValue)
            },
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = RetroBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .height(36.dp)
        )
    }
}

/**
 * Reusable 8-bit retro rotary knob control.
 *
 * Utilizes low-level pointerInput with gesture consumption to avoid conflict with parent
 * vertical scroll containers. Features:
 * - Direct C++ atomic update on drag
 * - Zero parent recompositions
 * - Double-tap to reset to defaultValue
 * - Smooth 270-degree arc graphic with LED indicator dot
 */
@Composable
fun ParamKnob(
    paramId: Int,
    label: String,
    valueRange: ClosedFloatingPointRange<Float>,
    initial: Float,
    defaultValue: Float = initial,
    displayFormatter: (Float) -> String = { "%.0f%%".format(it * 100f) },
    accentColor: Color = PastelMint,
    sizeDp: Dp = 54.dp,
    modifier: Modifier = Modifier,
    onValueChangeFinished: ((Float) -> Unit)? = null,
    onCustomChange: ((Float) -> Unit)? = null
) {
    var localValue by remember(initial) { mutableFloatStateOf(initial.coerceIn(valueRange.start, valueRange.endInclusive)) }
    val dragValueHolder = remember { floatArrayOf(localValue) }
    SideEffect {
        dragValueHolder[0] = localValue
    }
    val density = LocalDensity.current

    // Convert value to normalized 0.0..1.0
    val rangeSpan = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val normalized = ((localValue - valueRange.start) / rangeSpan).coerceIn(0.0f, 1.0f)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .testTag("param_knob_$paramId")
    ) {
        // Label
        Text(
            text = label,
            fontFamily = FontFamily.Monospace,
            fontSize = 7.sp,
            color = RetroTextSecondary,
            maxLines = 1
        )

        Spacer(modifier = Modifier.height(2.dp))

        // Knob Dial with gesture detection and nested-scroll isolation (>= 48dp touch area)
        Box(
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .pointerInput(paramId, defaultValue, valueRange) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var isDrag = false
                        val startTime = down.uptimeMillis
                        var currentVal = dragValueHolder[0]

                        // Process subsequent events
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break

                            if (change.pressed) {
                                val positionChange = change.positionChange()
                                if (positionChange.y != 0f || positionChange.x != 0f) {
                                    isDrag = true
                                    // Consume change so parent vertical scroll containers do NOT steal the drag
                                    change.consume()

                                    // Dragging UP or RIGHT increases value, DOWN or LEFT decreases value
                                    val deltaPixels = -positionChange.y + (positionChange.x * 0.35f)
                                    val deltaDp = deltaPixels / density.density
                                    // 160dp travel spans full parameter range
                                    val deltaVal = (deltaDp / 160f) * rangeSpan
                                    val clamped = (currentVal + deltaVal).coerceIn(valueRange.start, valueRange.endInclusive)

                                    if (clamped != currentVal) {
                                        currentVal = clamped
                                        dragValueHolder[0] = clamped
                                        localValue = clamped
                                        if (paramId >= 0) {
                                            NativeEngine.setParam(paramId, clamped)
                                        }
                                        onCustomChange?.invoke(clamped)
                                    }
                                }
                            } else {
                                // Released
                                val duration = change.uptimeMillis - startTime
                                if (!isDrag && duration < 300L) {
                                    // Single tap; double-tap handled below
                                }
                                onValueChangeFinished?.invoke(currentVal)
                                break
                            }
                        }
                    }
                }
                .pointerInput(defaultValue, paramId) {
                    detectTapGestures(
                        onDoubleTap = {
                            dragValueHolder[0] = defaultValue
                            localValue = defaultValue
                            if (paramId >= 0) {
                                NativeEngine.setParam(paramId, defaultValue)
                            }
                            onCustomChange?.invoke(defaultValue)
                            onValueChangeFinished?.invoke(defaultValue)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(sizeDp)
                    .clip(CircleShape)
                    .background(RetroDarkBg)
                    .border(1.dp, RetroBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
            // Retro Vector Dial Canvas
            Canvas(modifier = Modifier.size(sizeDp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val strokeWidth = 3.dp.toPx()
                val radius = (size.minDimension - strokeWidth * 2.5f) / 2f

                val startAngle = 135f
                val sweepAngleTotal = 270f
                val activeSweep = normalized * sweepAngleTotal

                // 1. Inactive Track Arc
                drawArc(
                    color = RetroBorder,
                    startAngle = startAngle,
                    sweepAngle = sweepAngleTotal,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // 2. Active Value Arc
                if (activeSweep > 0.5f) {
                    drawArc(
                        color = accentColor,
                        startAngle = startAngle,
                        sweepAngle = activeSweep,
                        useCenter = false,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }

                // 3. Inner Dial Body
                val innerRadius = radius * 0.72f
                drawCircle(
                    color = RetroGlassSurface,
                    radius = innerRadius,
                    center = center
                )
                drawCircle(
                    color = RetroBorder,
                    radius = innerRadius,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                // 4. Rotating Pointer Indicator
                val currentAngleRad = Math.toRadians((startAngle + activeSweep).toDouble())
                val pointerStartX = center.x + (innerRadius * 0.25f * cos(currentAngleRad)).toFloat()
                val pointerStartY = center.y + (innerRadius * 0.25f * sin(currentAngleRad)).toFloat()
                val pointerEndX = center.x + (innerRadius * 0.85f * cos(currentAngleRad)).toFloat()
                val pointerEndY = center.y + (innerRadius * 0.85f * sin(currentAngleRad)).toFloat()

                drawLine(
                    color = accentColor,
                    start = Offset(pointerStartX, pointerStartY),
                    end = Offset(pointerEndX, pointerEndY),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Formatted Value Readout
        Text(
            text = displayFormatter(localValue),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            color = accentColor
        )
    }
}
