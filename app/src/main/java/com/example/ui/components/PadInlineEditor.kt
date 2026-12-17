package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.NativeEngine
import com.example.PadMode
import com.example.PadUiModel
import com.example.project.PadEqConfig
import com.example.ui.theme.KoalaBurgundyBg
import com.example.ui.theme.KoalaCoral
import com.example.ui.theme.KoalaCyan
import com.example.ui.theme.KoalaPanelWine
import com.example.ui.theme.KoalaTealTab
import com.example.ui.theme.KoalaTrimWine
import com.example.ui.theme.RetroBorder
import com.example.ui.theme.RetroDarkBg
import com.example.ui.theme.RetroPanelBg
import com.example.ui.theme.RetroTextPrimary
import com.example.ui.theme.RetroTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private val STRETCH_BAR_OPTIONS: List<Pair<Float, String>> = listOf(
    1f to "1/4",
    2f to "1/2",
    4f to "1 BAR",
    8f to "2 BARS",
    16f to "4 BARS",
    32f to "8 BARS",
    64f to "16 BARS"
)

private fun stretchBeatsLabel(beats: Float): String {
    return STRETCH_BAR_OPTIONS.minByOrNull { abs(it.first - beats) }?.second ?: "4 BARS"
}

@Composable
fun PadInlineEditor(
    pad: PadUiModel,
    bpm: Float,
    isEngineRunning: Boolean,
    isCompactHeight: Boolean,
    onUpdatePad: (PadUiModel) -> Unit,
    onRequestFullWaveEdit: (Int) -> Unit,
    onRequestImportAudio: (Int) -> Unit,
    onDeletePad: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    // 0 = SAMPLE (Waveform + Stretch), 1 = MIX (3-Band EQ + Bus Router)
    var inlineTab by remember { mutableIntStateOf(0) }
    val cyanBoxHeight = if (isCompactHeight) 128.dp else 174.dp
    val knobSize = if (isCompactHeight) 40.dp else 46.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pad_inline_editor"),
        verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 3.dp else 6.dp)
    ) {
        // Koala Cyan Rounded Card + Vertical Right Tabs (SAMPLE / MIX)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(cyanBoxHeight)
                .clip(RoundedCornerShape(10.dp))
                .background(KoalaCyan)
                .padding(start = 5.dp, top = 5.dp, bottom = 5.dp, end = 0.dp)
        ) {
            // Main Inner Editor Area
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (inlineTab == 0) {
                    InlineSampleEditorPane(
                        pad = pad,
                        bpm = bpm,
                        isEngineRunning = isEngineRunning,
                        isCompact = isCompactHeight,
                        onUpdatePad = onUpdatePad,
                        onRequestFullWaveEdit = { onRequestFullWaveEdit(pad.index) },
                        onRequestImportAudio = { onRequestImportAudio(pad.index) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                } else {
                    InlineMixEqPane(
                        pad = pad,
                        isCompact = isCompactHeight,
                        onUpdatePad = onUpdatePad,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }

            // Right-edge Vertical Tabs (48dp wide touch target)
            Column(
                modifier = Modifier
                    .width(51.dp)
                    .fillMaxHeight()
                    .padding(start = 3.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                VerticalEditorTab(
                    label = "SAMPLE",
                    selected = inlineTab == 0,
                    testTag = "inline_tab_sample",
                    onClick = { inlineTab = 0 },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
                VerticalEditorTab(
                    label = "MIX",
                    selected = inlineTab == 1,
                    testTag = "inline_tab_mix",
                    onClick = { inlineTab = 1 },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }

        // Bottom Rotary Knobs Row: [VOL] [PITCH] [PAN] + [EDIT] / [DELETE]
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                KoalaWhiteKnob(
                    keyId = "${pad.index}_vol",
                    label = "VOL",
                    valueRange = 0.0f..1.5f,
                    initial = pad.gain,
                    defaultValue = 0.9f,
                    sizeDp = knobSize,
                    testTag = "inline_knob_vol",
                    onDragValue = { v -> NativeEngine.setPadGain(pad.index, v) },
                    onCommitValue = { v ->
                        NativeEngine.setPadGain(pad.index, v)
                        onUpdatePad(pad.copy(gain = v))
                    }
                )
                KoalaWhiteKnob(
                    keyId = "${pad.index}_pitch",
                    label = "PITCH",
                    valueRange = -24.0f..24.0f,
                    initial = pad.pitchSemitones,
                    defaultValue = 0.0f,
                    sizeDp = knobSize,
                    testTag = "inline_knob_pitch",
                    onDragValue = { v -> NativeEngine.setPadPitch(pad.index, v) },
                    onCommitValue = { v ->
                        NativeEngine.setPadPitch(pad.index, v)
                        onUpdatePad(pad.copy(pitchSemitones = v))
                    }
                )
                KoalaWhiteKnob(
                    keyId = "${pad.index}_pan",
                    label = "PAN",
                    valueRange = -1.0f..1.0f,
                    initial = pad.pan,
                    defaultValue = 0.0f,
                    sizeDp = knobSize,
                    testTag = "inline_knob_pan",
                    onDragValue = { v -> NativeEngine.setPadPan(pad.index, v) },
                    onCommitValue = { v ->
                        NativeEngine.setPadPan(pad.index, v)
                        onUpdatePad(pad.copy(pan = v))
                    }
                )
            }

            // Right Action Stack: EDIT + DELETE
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(KoalaCyan)
                        .clickable {
                            if (pad.isLoaded) onRequestFullWaveEdit(pad.index)
                            else onRequestImportAudio(pad.index)
                        }
                        .padding(horizontal = 10.dp)
                        .testTag("inline_edit_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (pad.isLoaded) "EDIT" else "LOAD",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = KoalaBurgundyBg
                    )
                }

                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White)
                        .clickable(enabled = pad.isLoaded) {
                            if (pad.isLoaded) onDeletePad(pad.index)
                        }
                        .padding(horizontal = 8.dp)
                        .testTag("inline_delete_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "DEL",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (pad.isLoaded) KoalaCoral else RetroTextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun VerticalEditorTab(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) KoalaCyan else KoalaTealTab
    val fg = if (selected) KoalaBurgundyBg else Color.White.copy(alpha = 0.85f)
    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp))
            .background(bg)
            .clickable { onClick() }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
private fun InlineSampleEditorPane(
    pad: PadUiModel,
    bpm: Float,
    isEngineRunning: Boolean,
    isCompact: Boolean,
    onUpdatePad: (PadUiModel) -> Unit,
    onRequestFullWaveEdit: () -> Unit,
    onRequestImportAudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var peaks by remember(pad.index, pad.isLoaded) { mutableStateOf(pad.waveform) }
    var totalFrames by remember(pad.index, pad.isLoaded) { mutableIntStateOf(0) }
    var startNorm by remember(pad.index, pad.isLoaded) { mutableFloatStateOf(0f) }
    var endNorm by remember(pad.index, pad.isLoaded) { mutableFloatStateOf(1f) }
    var playhead by remember { mutableFloatStateOf(-1f) }

    var showBarsMenu by remember { mutableStateOf(false) }
    var showToolsMenu by remember { mutableStateOf(false) }

    LaunchedEffect(pad.index, pad.isLoaded, pad.durationSec) {
        if (pad.isLoaded && NativeEngine.isAvailable) {
            val frames = NativeEngine.getPadFrames(pad.index).coerceAtLeast(1)
            totalFrames = frames
            val sF = NativeEngine.getPadStartFrame(pad.index)
            val eF = NativeEngine.getPadEndFrame(pad.index).let { if (it <= sF) frames else it }
            startNorm = (sF.toFloat() / frames.toFloat()).coerceIn(0f, 0.95f)
            endNorm = (eF.toFloat() / frames.toFloat()).coerceIn((startNorm + 0.02f).coerceAtMost(1f), 1f)
            val hiRes = withContext(Dispatchers.Default) {
                NativeEngine.getWaveformPeaks(pad.index, 240)
            }
            if (hiRes != null && hiRes.isNotEmpty()) {
                peaks = hiRes
            }
        } else {
            totalFrames = 0
            startNorm = 0f
            endNorm = 1f
            peaks = pad.waveform
        }
    }

    LaunchedEffect(pad.index, isEngineRunning, pad.isLoaded) {
        while (isActive) {
            if (pad.isLoaded && isEngineRunning) {
                playhead = NativeEngine.getPadPlayhead(pad.index)
            } else {
                playhead = -1f
            }
            delay(33L)
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Waveform Canvas Box with Bar Gridlines, Trim Handles & Overlay Selector
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(KoalaPanelWine)
                .border(1.dp, Color.Black.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
        ) {
            if (!pad.isLoaded) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { onRequestImportAudio() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "PAD %02d EMPTY • TAP TO LOAD SAMPLE".format(pad.index + 1),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = KoalaCyan
                    )
                }
            } else {
                // Waveform & Beat Grid Canvas
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(pad.index, totalFrames) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val touchNorm = (down.position.x / w).coerceIn(0f, 1f)
                                val distStart = abs(touchNorm - startNorm)
                                val distEnd = abs(touchNorm - endNorm)
                                val draggingStart = distStart <= distEnd

                                var curStart = startNorm
                                var curEnd = endNorm

                                while (true) {
                                    val evt = awaitPointerEvent()
                                    val ch = evt.changes.firstOrNull { it.id == down.id } ?: break
                                    if (ch.pressed) {
                                        val dx = ch.positionChange().x / w
                                        if (dx != 0f) {
                                            ch.consume()
                                            if (draggingStart) {
                                                curStart = (curStart + dx).coerceIn(0f, (curEnd - 0.03f).coerceAtLeast(0f))
                                                startNorm = curStart
                                            } else {
                                                curEnd = (curEnd + dx).coerceIn((curStart + 0.03f).coerceAtMost(1f), 1f)
                                                endNorm = curEnd
                                            }
                                            if (totalFrames > 0) {
                                                val sf = (curStart * totalFrames).toInt()
                                                val ef = (curEnd * totalFrames).toInt().coerceAtLeast(sf + 64)
                                                NativeEngine.setPadBounds(pad.index, sf, ef)
                                            }
                                        }
                                    } else {
                                        break
                                    }
                                }
                            }
                        }
                ) {
                    val w = size.width
                    val h = size.height
                    val midY = h / 2f
                    val startX = startNorm * w
                    val endX = endNorm * w
                    val trimW = (endX - startX).coerceAtLeast(4f)

                    // Highlighted crimson trim region
                    drawRect(
                        color = KoalaTrimWine.copy(alpha = 0.65f),
                        topLeft = Offset(startX, 0f),
                        size = Size(trimW, h)
                    )

                    // Beat / Bar vertical grid lines across trim region
                    val numGridLines = pad.stretchBeats.toInt().coerceIn(2, 16)
                    for (g in 1 until numGridLines) {
                        val gx = startX + (g.toFloat() / numGridLines.toFloat()) * trimW
                        val isBarLine = (g % 4 == 0)
                        drawLine(
                            color = if (isBarLine) Color.White.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.14f),
                            start = Offset(gx, 0f),
                            end = Offset(gx, h),
                            strokeWidth = if (isBarLine) 1.5.dp.toPx() else 0.8.dp.toPx()
                        )
                    }

                    // Waveform Rendering (supports both interleaved min/max pairs and simple 0..1 arrays)
                    val arr = peaks
                    if (arr.isNotEmpty()) {
                        val isMinMax = arr.size >= 100
                        val cols = if (isMinMax) arr.size / 2 else arr.size
                        val stepX = w / cols.toFloat().coerceAtLeast(1f)
                        val barW = (stepX * 0.8f).coerceAtLeast(1.5f)
                        for (i in 0 until cols) {
                            val x = i * stepX
                            val inBounds = (x in startX..endX)
                            val waveColor = if (inBounds) KoalaCyan else KoalaCyan.copy(alpha = 0.35f)
                            if (isMinMax) {
                                val minV = arr[i * 2]
                                val maxV = arr[i * 2 + 1]
                                val topY = midY - maxV * (h * 0.45f)
                                val botY = midY - minV * (h * 0.45f)
                                drawLine(
                                    color = waveColor,
                                    start = Offset(x, topY),
                                    end = Offset(x, botY.coerceAtLeast(topY + 1.5f)),
                                    strokeWidth = barW
                                )
                            } else {
                                val amp = arr[i] * (h * 0.44f)
                                drawLine(
                                    color = waveColor,
                                    start = Offset(x, midY - amp),
                                    end = Offset(x, midY + amp.coerceAtLeast(1.5f)),
                                    strokeWidth = barW
                                )
                            }
                        }
                    }

                    // Start & End Trim Handles
                    drawLine(KoalaCoral, Offset(startX, 0f), Offset(startX, h), strokeWidth = 2.5.dp.toPx())
                    drawLine(KoalaCoral, Offset(endX, 0f), Offset(endX, h), strokeWidth = 2.5.dp.toPx())

                    // Playhead
                    if (playhead in 0f..1f) {
                        val px = playhead * w
                        drawLine(Color.White, Offset(px, 0f), Offset(px, h), strokeWidth = 2.dp.toPx())
                    }
                }

                // Top-Center KoalaCoral Bar Count Selector Badge ("4 BARS ▼") + Pad Name
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = "%02d %s".format(pad.index + 1, pad.name.take(9)),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1
                    )

                    Box {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(KoalaCoral)
                                .clickable { showBarsMenu = true }
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                .testTag("inline_stretch_bars_btn"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stretchBeatsLabel(pad.stretchBeats),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (isCompact) 8.sp else 9.sp,
                                color = Color.White
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Stretch Bars",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showBarsMenu,
                            onDismissRequest = { showBarsMenu = false },
                            containerColor = RetroPanelBg
                        ) {
                            STRETCH_BAR_OPTIONS.forEach { (beats, title) ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "$title (${bpm.toInt()} BPM)",
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = if (abs(pad.stretchBeats - beats) < 0.1f) KoalaCyan else RetroTextPrimary
                                        )
                                    },
                                    onClick = {
                                        showBarsMenu = false
                                        NativeEngine.setPadStretchBeats(pad.index, beats)
                                        if (!pad.stretchEnabled) {
                                            NativeEngine.setPadStretchEnabled(pad.index, true)
                                        }
                                        onUpdatePad(pad.copy(stretchBeats = beats, stretchEnabled = true))
                                    }
                                )
                            }
                        }
                    }

                    Text(
                        text = if (pad.mixerChannel >= 0) "CH${pad.mixerChannel + 1}" else "MAIN",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        color = KoalaCyan
                    )
                }
            }
        }

        // Bottom Button Strip inside Cyan Frame: [MODE] [STRETCH] [TOOLS]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Mode Cycle Pill (1-SHOT -> GATE -> LOOP)
            val nextMode = when (pad.mode) {
                PadMode.ONE_SHOT -> PadMode.GATE
                PadMode.GATE -> PadMode.LOOP
                PadMode.LOOP -> PadMode.ONE_SHOT
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White)
                    .clickable {
                        NativeEngine.setPadMode(pad.index, nextMode)
                        onUpdatePad(pad.copy(mode = nextMode))
                    }
                    .testTag("inline_mode_btn"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when (pad.mode) {
                        PadMode.ONE_SHOT -> "1-SHOT"
                        PadMode.GATE -> "GATE"
                        PadMode.LOOP -> "LOOP"
                    },
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = KoalaCoral,
                    maxLines = 1
                )
            }

            // STRETCH Toggle Pill (Synced to project BPM!)
            Box(
                modifier = Modifier
                    .weight(1.15f)
                    .minimumInteractiveComponentSize()
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (pad.stretchEnabled) KoalaCoral else Color.White)
                    .clickable {
                        val next = !pad.stretchEnabled
                        NativeEngine.setPadStretchEnabled(pad.index, next)
                        onUpdatePad(pad.copy(stretchEnabled = next))
                    }
                    .testTag("inline_stretch_btn"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "STRETCH",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = if (pad.stretchEnabled) Color.White else KoalaCoral,
                    maxLines = 1
                )
            }

            // TOOLS Dropdown Pill
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White)
                        .clickable { showToolsMenu = true }
                        .testTag("inline_tools_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "TOOLS",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = KoalaCoral,
                        maxLines = 1
                    )
                }

                DropdownMenu(
                    expanded = showToolsMenu,
                    onDismissRequest = { showToolsMenu = false },
                    containerColor = RetroPanelBg
                ) {
                    DropdownMenuItem(
                        text = { Text("FULL WAVE EDITOR", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = KoalaCyan) },
                        onClick = {
                            showToolsMenu = false
                            onRequestFullWaveEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("NORMALIZE", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = RetroTextPrimary) },
                        onClick = {
                            showToolsMenu = false
                            scope.launch(Dispatchers.Default) {
                                if (NativeEngine.normalizeSample(pad.index)) {
                                    val newWf = NativeEngine.getWaveformPeaks(pad.index, 240)
                                    withContext(Dispatchers.Main) {
                                        if (newWf != null) peaks = newWf
                                        onUpdatePad(pad.copy(waveform = newWf ?: pad.waveform))
                                    }
                                }
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("REVERSE", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = RetroTextPrimary) },
                        onClick = {
                            showToolsMenu = false
                            scope.launch(Dispatchers.Default) {
                                if (NativeEngine.reverseSample(pad.index)) {
                                    val newWf = NativeEngine.getWaveformPeaks(pad.index, 240)
                                    withContext(Dispatchers.Main) {
                                        if (newWf != null) peaks = newWf
                                        onUpdatePad(pad.copy(waveform = newWf ?: pad.waveform))
                                    }
                                }
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("FADE IN", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = RetroTextPrimary) },
                        onClick = {
                            showToolsMenu = false
                            scope.launch(Dispatchers.Default) {
                                if (NativeEngine.fadeSample(pad.index, true, 2400)) {
                                    val newWf = NativeEngine.getWaveformPeaks(pad.index, 240)
                                    withContext(Dispatchers.Main) {
                                        if (newWf != null) peaks = newWf
                                        onUpdatePad(pad.copy(waveform = newWf ?: pad.waveform))
                                    }
                                }
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("FADE OUT", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = RetroTextPrimary) },
                        onClick = {
                            showToolsMenu = false
                            scope.launch(Dispatchers.Default) {
                                if (NativeEngine.fadeSample(pad.index, false, 3600)) {
                                    val newWf = NativeEngine.getWaveformPeaks(pad.index, 240)
                                    withContext(Dispatchers.Main) {
                                        if (newWf != null) peaks = newWf
                                        onUpdatePad(pad.copy(waveform = newWf ?: pad.waveform))
                                    }
                                }
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("REPLACE AUDIO FILE", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = KoalaCoral) },
                        onClick = {
                            showToolsMenu = false
                            onRequestImportAudio()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun InlineMixEqPane(
    pad: PadUiModel,
    isCompact: Boolean,
    onUpdatePad: (PadUiModel) -> Unit,
    modifier: Modifier = Modifier
) {
    var eqEnabled by remember(pad.index, pad.eq.enabled) { mutableStateOf(pad.eq.enabled) }
    // Live FFT spectrum of the master output, polled ~30 fps (getSpectrum returns -120 dB when engine is off)
    var specBins by remember { mutableStateOf(FloatArray(64) { -120f }) }
    LaunchedEffect(Unit) {
        while (isActive) {
            specBins = NativeEngine.getSpectrum(64)
            delay(33)
        }
    }
    var lowFreq by remember(pad.index, pad.eq.lowFreq) { mutableFloatStateOf(pad.eq.lowFreq) }
    var lowGain by remember(pad.index, pad.eq.lowGainDb) { mutableFloatStateOf(pad.eq.lowGainDb) }
    var midFreq by remember(pad.index, pad.eq.midFreq) { mutableFloatStateOf(pad.eq.midFreq) }
    var midGain by remember(pad.index, pad.eq.midGainDb) { mutableFloatStateOf(pad.eq.midGainDb) }
    var midQ by remember(pad.index, pad.eq.midQ) { mutableFloatStateOf(pad.eq.midQ) }
    var highFreq by remember(pad.index, pad.eq.highFreq) { mutableFloatStateOf(pad.eq.highFreq) }
    var highGain by remember(pad.index, pad.eq.highGainDb) { mutableFloatStateOf(pad.eq.highGainDb) }

    var activeBand by remember { mutableIntStateOf(1) } // 0=low, 1=mid, 2=high
    var showBusDropdown by remember { mutableStateOf(false) }

    fun pushEqCommit() {
        onUpdatePad(
            pad.copy(
                eq = PadEqConfig(
                    enabled = eqEnabled,
                    lowFreq = lowFreq,
                    lowGainDb = lowGain,
                    midFreq = midFreq,
                    midGainDb = midGain,
                    midQ = midQ,
                    highFreq = highFreq,
                    highGainDb = highGain
                )
            )
        )
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Black 3-Band EQ Graph Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black)
                .border(1.dp, Color.Black, RoundedCornerShape(6.dp))
                .testTag("inline_eq_graph")
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(pad.index) {
                        val minF = 30f
                        val maxF = 18000f
                        val logMin = ln(minF)
                        val logMax = ln(maxF)

                        fun freqToX(f: Float, w: Float): Float =
                            ((ln(f.coerceIn(minF, maxF)) - logMin) / (logMax - logMin)) * w

                        fun gainToY(g: Float, h: Float): Float =
                            ((15f - g.coerceIn(-15f, 15f)) / 30f) * h

                        fun xToFreq(x: Float, w: Float): Float =
                            exp(logMin + (x / w).coerceIn(0f, 1f) * (logMax - logMin))

                        fun yToGain(y: Float, h: Float): Float =
                            (15f - ((y / h).coerceIn(0f, 1f) * 30f)).coerceIn(-15f, 15f)

                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)

                            val lx = freqToX(lowFreq, w); val ly = gainToY(lowGain, h)
                            val mx = freqToX(midFreq, w); val my = gainToY(midGain, h)
                            val hx = freqToX(highFreq, w); val hy = gainToY(highGain, h)

                            val dL = hypotSq(down.position.x - lx, down.position.y - ly)
                            val dM = hypotSq(down.position.x - mx, down.position.y - my)
                            val dH = hypotSq(down.position.x - hx, down.position.y - hy)

                            val picked = when {
                                dL <= dM && dL <= dH -> 0
                                dM <= dH -> 1
                                else -> 2
                            }
                            activeBand = picked

                            while (true) {
                                val evt = awaitPointerEvent()
                                val ch = evt.changes.firstOrNull { it.id == down.id } ?: break
                                if (ch.pressed) {
                                    ch.consume()
                                    val nx = ch.position.x
                                    val ny = ch.position.y
                                    val newF = xToFreq(nx, w)
                                    val newG = yToGain(ny, h)
                                    when (picked) {
                                        0 -> {
                                            lowFreq = newF.coerceIn(30f, 450f)
                                            lowGain = newG
                                            NativeEngine.setPadEqLow(pad.index, lowFreq, lowGain)
                                        }
                                        1 -> {
                                            midFreq = newF.coerceIn(120f, 6500f)
                                            midGain = newG
                                            NativeEngine.setPadEqMid(pad.index, midFreq, midGain, midQ)
                                        }
                                        else -> {
                                            highFreq = newF.coerceIn(1500f, 16000f)
                                            highGain = newG
                                            NativeEngine.setPadEqHigh(pad.index, highFreq, highGain)
                                        }
                                    }
                                } else {
                                    pushEqCommit()
                                    break
                                }
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val minF = 30f
                val maxF = 18000f
                val logMin = ln(minF)
                val logMax = ln(maxF)

                fun freqToX(f: Float): Float =
                    ((ln(f.coerceIn(minF, maxF)) - logMin) / (logMax - logMin)) * w

                fun gainToY(g: Float): Float =
                    ((15f - g.coerceIn(-15f, 15f)) / 30f) * h

                // Horizontal dB Gridlines (+12, +6, 0, -6, -12)
                for (db in listOf(12f, 6f, 0f, -6f, -12f)) {
                    val y = gainToY(db)
                    drawLine(
                        color = if (db == 0f) Color.White.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Vertical Log Frequency Gridlines
                for (freqMark in listOf(50f, 100f, 200f, 500f, 1000f, 2000f, 5000f, 10000f)) {
                    val x = freqToX(freqMark)
                    val major = (freqMark == 100f || freqMark == 1000f || freqMark == 10000f)
                    drawLine(
                        color = if (major) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f),
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Live FFT analyzer bars (master output, log-spaced), drawn under the EQ curve
                run {
                    val count = specBins.size.coerceAtLeast(1)
                    val slotW = w / count
                    for (bi in 0 until count) {
                        val db = specBins[bi].coerceIn(-90f, 0f)
                        val bh = ((db + 90f) / 90f) * h
                        if (bh > 0.5f) {
                            drawRect(
                                color = KoalaCyan.copy(alpha = 0.32f),
                                topLeft = Offset(bi * slotW, h - bh),
                                size = Size(slotW * 0.82f, bh)
                            )
                        }
                    }
                }

                // Compute exact RBJ combined magnitude curve across width
                val sr = 48000f
                val lowCoeffs = computeLowShelfCoeffs(lowFreq, lowGain, 0.707f, sr)
                val midCoeffs = computePeakingCoeffs(midFreq, midGain, midQ, sr)
                val highCoeffs = computeHighShelfCoeffs(highFreq, highGain, 0.707f, sr)

                val curvePath = Path()
                val fillPath = Path()
                val zeroY = gainToY(0f)
                fillPath.moveTo(0f, zeroY)

                val steps = 64
                for (i in 0..steps) {
                    val t = i.toFloat() / steps.toFloat()
                    val f = exp(logMin + t * (logMax - logMin))
                    val dbTotal = if (eqEnabled) {
                        biquadMagDb(lowCoeffs, f, sr) +
                            biquadMagDb(midCoeffs, f, sr) +
                            biquadMagDb(highCoeffs, f, sr)
                    } else 0f
                    val px = t * w
                    val py = gainToY(dbTotal)
                    if (i == 0) curvePath.moveTo(px, py) else curvePath.lineTo(px, py)
                    fillPath.lineTo(px, py)
                }
                fillPath.lineTo(w, zeroY)
                fillPath.close()

                val curveColor = if (eqEnabled) KoalaCoral else Color.Gray
                drawPath(fillPath, color = curveColor.copy(alpha = 0.25f))
                drawPath(curvePath, color = curveColor, style = Stroke(width = 2.dp.toPx()))

                // Draw 3 Band Nodes (Low, Mid, High)
                val nodes = listOf(
                    Offset(freqToX(lowFreq), gainToY(lowGain)),
                    Offset(freqToX(midFreq), gainToY(midGain)),
                    Offset(freqToX(highFreq), gainToY(highGain))
                )
                nodes.forEachIndexed { idx, pt ->
                    val isActive = idx == activeBand
                    drawCircle(
                        color = KoalaCyan.copy(alpha = if (isActive) 0.30f else 0.16f),
                        radius = if (isActive) 14.dp.toPx() else 10.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = if (eqEnabled) KoalaCyan else Color.LightGray,
                        radius = 4.5.dp.toPx(),
                        center = pt
                    )
                }
            }

            // dB Scale Labels on Left + Log Freq Labels at Bottom
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(start = 3.dp, top = 2.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("+12", "+6", "0", "-6", "-12").forEach { lbl ->
                    Text(lbl, fontFamily = FontFamily.Monospace, fontSize = 6.sp, color = Color.White.copy(alpha = 0.45f))
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 1.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("100", fontFamily = FontFamily.Monospace, fontSize = 6.sp, color = Color.White.copy(alpha = 0.45f))
                Text("1k", fontFamily = FontFamily.Monospace, fontSize = 6.sp, color = Color.White.copy(alpha = 0.45f))
                Text("10k", fontFamily = FontFamily.Monospace, fontSize = 6.sp, color = Color.White.copy(alpha = 0.45f))
            }

            // Mid-Band Q Badge (Tap to cycle Q: 0.7 -> 1.4 -> 3.0 -> 6.0 -> 10.0)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White)
                    .clickable {
                        val nextQ = when {
                            midQ < 1.0f -> 1.4f
                            midQ < 2.5f -> 3.0f
                            midQ < 5.0f -> 6.0f
                            midQ < 8.5f -> 10.0f
                            else -> 0.7f
                        }
                        midQ = nextQ
                        NativeEngine.setPadEqMid(pad.index, midFreq, midGain, nextQ)
                        pushEqCommit()
                    }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("inline_eq_q_badge")
            ) {
                Text(
                    text = "Q: %.1f".format(midQ),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp,
                    color = KoalaCoral
                )
            }
        }

        // Bottom Controls Strip: [ENABLED] [RESET EQ] [MAIN ▼ / CH 1..10]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (eqEnabled) KoalaCoral else Color.White)
                    .clickable {
                        val next = !eqEnabled
                        eqEnabled = next
                        NativeEngine.setPadEqEnabled(pad.index, next)
                        pushEqCommit()
                    }
                    .testTag("inline_eq_enabled_btn"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (eqEnabled) "ENABLED" else "BYPASS",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = if (eqEnabled) Color.White else KoalaCoral,
                    maxLines = 1
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White)
                    .clickable {
                        eqEnabled = true
                        lowFreq = 100f; lowGain = 0f
                        midFreq = 1000f; midGain = 0f; midQ = 1.4f
                        highFreq = 6500f; highGain = 0f
                        NativeEngine.resetPadEq(pad.index)
                        pushEqCommit()
                    }
                    .testTag("inline_eq_reset_btn"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "RESET EQ",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = KoalaCoral,
                    maxLines = 1
                )
            }

            // Mixer Bus Dropdown Selector (MAIN / CH 1 .. CH 10)
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White)
                        .clickable { showBusDropdown = true }
                        .padding(horizontal = 6.dp)
                        .testTag("inline_bus_selector"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (pad.mixerChannel >= 0) "CH ${pad.mixerChannel + 1}" else "MAIN",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = KoalaCoral,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Select Mixer Channel",
                        tint = KoalaCoral,
                        modifier = Modifier.size(16.dp)
                    )
                }

                DropdownMenu(
                    expanded = showBusDropdown,
                    onDismissRequest = { showBusDropdown = false },
                    containerColor = RetroPanelBg
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "MAIN (Direct Out)",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (pad.mixerChannel < 0) KoalaCyan else RetroTextPrimary
                            )
                        },
                        onClick = {
                            showBusDropdown = false
                            NativeEngine.setPadMixerChannel(pad.index, -1)
                            onUpdatePad(pad.copy(mixerChannel = -1))
                        }
                    )
                    for (ch in 0 until NativeEngine.NUM_MIXER_CHANNELS) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "CH ${ch + 1} (Mixer Bus ${ch + 1})",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = if (pad.mixerChannel == ch) KoalaCyan else RetroTextPrimary
                                )
                            },
                            onClick = {
                                showBusDropdown = false
                                NativeEngine.setPadMixerChannel(pad.index, ch)
                                onUpdatePad(pad.copy(mixerChannel = ch))
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KoalaWhiteKnob(
    keyId: String,
    label: String,
    valueRange: ClosedFloatingPointRange<Float>,
    initial: Float,
    defaultValue: Float,
    sizeDp: Dp,
    testTag: String,
    onDragValue: (Float) -> Unit,
    onCommitValue: (Float) -> Unit
) {
    var localValue by remember(keyId, initial) {
        mutableFloatStateOf(initial.coerceIn(valueRange.start, valueRange.endInclusive))
    }
    val dragHolder = remember(keyId) { floatArrayOf(localValue) }
    SideEffect { dragHolder[0] = localValue }

    val density = LocalDensity.current
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val norm = ((localValue - valueRange.start) / span).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .pointerInput(keyId, valueRange) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var curVal = dragHolder[0]
                    while (true) {
                        val evt = awaitPointerEvent()
                        val ch = evt.changes.firstOrNull { it.id == down.id } ?: break
                        if (ch.pressed) {
                            val d = ch.positionChange()
                            if (d.x != 0f || d.y != 0f) {
                                ch.consume()
                                val deltaPx = -d.y + (d.x * 0.35f)
                                val deltaDp = deltaPx / density.density
                                val next = (curVal + (deltaDp / 140f) * span)
                                    .coerceIn(valueRange.start, valueRange.endInclusive)
                                if (next != curVal) {
                                    curVal = next
                                    dragHolder[0] = next
                                    localValue = next
                                    onDragValue(next)
                                }
                            }
                        } else {
                            onCommitValue(curVal)
                            break
                        }
                    }
                }
            }
            .pointerInput(keyId, defaultValue) {
                detectTapGestures(
                    onDoubleTap = {
                        dragHolder[0] = defaultValue
                        localValue = defaultValue
                        onDragValue(defaultValue)
                        onCommitValue(defaultValue)
                    }
                )
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(sizeDp)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension / 2f
                val angleDeg = 135f + norm * 270f
                val angleRad = Math.toRadians(angleDeg.toDouble())
                val pStart = Offset(
                    center.x + (r * 0.45f * cos(angleRad)).toFloat(),
                    center.y + (r * 0.45f * sin(angleRad)).toFloat()
                )
                val pEnd = Offset(
                    center.x + (r * 0.90f * cos(angleRad)).toFloat(),
                    center.y + (r * 0.90f * sin(angleRad)).toFloat()
                )
                drawLine(
                    color = KoalaBurgundyBg,
                    start = pStart,
                    end = pEnd,
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            Text(
                text = label,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 8.sp,
                color = KoalaCoral
            )
        }
    }
}

private fun hypotSq(dx: Float, dy: Float): Float = dx * dx + dy * dy

private data class BqCoeffs(val b0: Float, val b1: Float, val b2: Float, val a1: Float, val a2: Float)

private fun computeLowShelfCoeffs(freq: Float, gainDb: Float, q: Float, sr: Float): BqCoeffs {
    if (abs(gainDb) < 0.05f) return BqCoeffs(1f, 0f, 0f, 0f, 0f)
    val f = freq.coerceIn(20f, sr * 0.45f)
    val a = 10f.pow(gainDb * 0.025f)
    val w0 = (2.0 * PI * f / sr).toFloat()
    val cosW = cos(w0)
    val sinW = sin(w0)
    val alpha = sinW / (2f * q.coerceIn(0.3f, 4f))
    val twoSqrtAAlpha = 2f * sqrt(a) * alpha
    val na0 = (a + 1f) + (a - 1f) * cosW + twoSqrtAAlpha
    val inv = 1f / na0.coerceAtLeast(1e-6f)
    return BqCoeffs(
        b0 = a * ((a + 1f) - (a - 1f) * cosW + twoSqrtAAlpha) * inv,
        b1 = 2f * a * ((a - 1f) - (a + 1f) * cosW) * inv,
        b2 = a * ((a + 1f) - (a - 1f) * cosW - twoSqrtAAlpha) * inv,
        a1 = -2f * ((a - 1f) + (a + 1f) * cosW) * inv,
        a2 = ((a + 1f) + (a - 1f) * cosW - twoSqrtAAlpha) * inv
    )
}

private fun computePeakingCoeffs(freq: Float, gainDb: Float, q: Float, sr: Float): BqCoeffs {
    if (abs(gainDb) < 0.05f) return BqCoeffs(1f, 0f, 0f, 0f, 0f)
    val f = freq.coerceIn(20f, sr * 0.45f)
    val a = 10f.pow(gainDb * 0.025f)
    val w0 = (2.0 * PI * f / sr).toFloat()
    val cosW = cos(w0)
    val sinW = sin(w0)
    val alpha = sinW / (2f * q.coerceIn(0.3f, 16f))
    val na0 = 1f + alpha / a
    val inv = 1f / na0.coerceAtLeast(1e-6f)
    return BqCoeffs(
        b0 = (1f + alpha * a) * inv,
        b1 = (-2f * cosW) * inv,
        b2 = (1f - alpha * a) * inv,
        a1 = (-2f * cosW) * inv,
        a2 = (1f - alpha / a) * inv
    )
}

private fun computeHighShelfCoeffs(freq: Float, gainDb: Float, q: Float, sr: Float): BqCoeffs {
    if (abs(gainDb) < 0.05f) return BqCoeffs(1f, 0f, 0f, 0f, 0f)
    val f = freq.coerceIn(20f, sr * 0.45f)
    val a = 10f.pow(gainDb * 0.025f)
    val w0 = (2.0 * PI * f / sr).toFloat()
    val cosW = cos(w0)
    val sinW = sin(w0)
    val alpha = sinW / (2f * q.coerceIn(0.3f, 4f))
    val twoSqrtAAlpha = 2f * sqrt(a) * alpha
    val na0 = (a + 1f) - (a - 1f) * cosW + twoSqrtAAlpha
    val inv = 1f / na0.coerceAtLeast(1e-6f)
    return BqCoeffs(
        b0 = a * ((a + 1f) + (a - 1f) * cosW + twoSqrtAAlpha) * inv,
        b1 = -2f * a * ((a - 1f) + (a + 1f) * cosW) * inv,
        b2 = a * ((a + 1f) + (a - 1f) * cosW - twoSqrtAAlpha) * inv,
        a1 = 2f * ((a - 1f) - (a + 1f) * cosW) * inv,
        a2 = ((a + 1f) - (a - 1f) * cosW - twoSqrtAAlpha) * inv
    )
}

private fun biquadMagDb(c: BqCoeffs, freq: Float, sr: Float): Float {
    val w = (2.0 * PI * freq / sr).toFloat()
    val cosW = cos(w)
    val sinW = sin(w)
    val cos2W = cos(2f * w)
    val sin2W = sin(2f * w)
    val numR = c.b0 + c.b1 * cosW + c.b2 * cos2W
    val numI = -c.b1 * sinW - c.b2 * sin2W
    val denR = 1f + c.a1 * cosW + c.a2 * cos2W
    val denI = -c.a1 * sinW - c.a2 * sin2W
    val numSq = (numR * numR + numI * numI).coerceAtLeast(1e-12f)
    val denSq = (denR * denR + denI * denI).coerceAtLeast(1e-12f)
    return (10f * log10(numSq / denSq)).coerceIn(-24f, 24f)
}
