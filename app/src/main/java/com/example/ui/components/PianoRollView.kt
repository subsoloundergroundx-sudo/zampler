package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.NativeEngine
import com.example.PadUiModel
import com.example.project.PatternSlotConfig
import com.example.project.SequenceNote
import com.example.ui.theme.KoalaBurgundyBg
import com.example.ui.theme.KoalaCoral
import com.example.ui.theme.KoalaCyan
import com.example.ui.theme.KoalaPanelWine
import com.example.ui.theme.PastelPink
import com.example.ui.theme.PastelYellow
import com.example.ui.theme.RetroBorder
import com.example.ui.theme.RetroDarkBg
import com.example.ui.theme.RetroRecordRed
import com.example.ui.theme.RetroTextDisabled
import com.example.ui.theme.RetroTextPrimary
import com.example.ui.theme.RetroTextSecondary
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val PianoRollSurfaceDark = Color(0xFF1E1C1E)
private val PianoRollGridBg = Color(0xFF2B282A)
private val PianoRollTrackEven = Color(0xFF2F2B2D)
private val PianoRollTrackOdd = Color(0xFF292628)
private val PianoRollNoteFill = Color(0xFFAD2E58)
private val PianoRollNoteBright = Color(0xFFD63B6C)

@Composable
private fun GroupActionButton(label: String, tag: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(RetroDarkBg)
                .border(1.dp, KoalaCyan, RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            Text(
                text = label,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                color = KoalaCyan
            )
        }
    }
}

@Composable
fun PianoRollDialog(
    patternSlot: PatternSlotConfig,
    pads: Map<Int, PadUiModel>,
    isPlaying: Boolean,
    isRecording: Boolean,
    playheadStepFloat: Float,
    canUndo: Boolean,
    canRedo: Boolean,
    onTogglePlay: () -> Unit,
    onToggleRecord: () -> Unit,
    onChangeLength: (Int) -> Unit,
    onCommitNotes: (List<SequenceNote>) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val horizontalScroll = rememberScrollState()
    val verticalScroll = rememberScrollState()

    var snapGrid by remember { mutableStateOf(SnapGrid.SIXTEENTH) }
    var showSnapMenu by remember { mutableStateOf(false) }
    var showLengthMenu by remember { mutableStateOf(false) }
    var isPencilMode by remember { mutableStateOf(true) }
    var showVelocityLane by remember { mutableStateOf(false) }
    var showExtraContextActions by remember { mutableStateOf(false) }

    // Selected note key(s): (padIndex, tick)
    var selectedNoteKeys by remember { mutableStateOf<Set<Pair<Int, Int>>>(emptySet()) }
    // Box-select marquee (long-press then drag), in grid pixel space
    var marqueeStart by remember { mutableStateOf<Offset?>(null) }
    var marqueeEnd by remember { mutableStateOf<Offset?>(null) }
    var activeEditPad by remember { mutableStateOf(0) }

    val notes = patternSlot.notes
    val lengthSteps = patternSlot.lengthSteps.coerceIn(8, 64)
    val selectedNotes = remember(notes, selectedNoteKeys) {
        notes.filter { (it.padIndex to it.tick) in selectedNoteKeys }
    }
    val primarySelectedNote = selectedNotes.firstOrNull()

    // Grid metrics (48dp tracks ensure comfortable >= 48dp touch targets for track headers & note rows)
    val stepWidthDp = 34.dp
    val trackHeightDp = 48.dp
    val leftLabelWidthDp = 48.dp
    val totalGridWidthDp = stepWidthDp * lengthSteps

    Surface(
        color = PianoRollSurfaceDark,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("piano_roll_dialog")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // 1. KOALA PIANO ROLL TOP BAR: [▶] [●] [1 BAR ▼] [🎹 Pads] [✕]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Play + Rec paired pill
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF151416))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .background(if (isPlaying) KoalaCyan else Color.Transparent)
                                .clickable { onTogglePlay() }
                                .testTag("pr_btn_play"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Stop" else "Play",
                                tint = if (isPlaying) Color.Black else Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(48.dp)
                                .background(Color.White.copy(alpha = 0.2f))
                        )
                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .background(if (isRecording) KoalaCoral.copy(alpha = 0.28f) else Color.Transparent)
                                .clickable { onToggleRecord() }
                                .testTag("pr_btn_record"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(if (isRecording) RetroRecordRed else KoalaCoral)
                            )
                        }
                    }

                    // Length selector dropdown: [ 1 BAR ▼ ]
                    Box {
                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = 86.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF151416))
                                .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(6.dp))
                                .clickable { showLengthMenu = true }
                                .padding(horizontal = 10.dp)
                                .testTag("pr_btn_length"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = PatternBankUtils.barLabelForLength(lengthSteps),
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = KoalaCyan
                                )
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Pattern Length",
                                    tint = KoalaCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showLengthMenu,
                            onDismissRequest = { showLengthMenu = false },
                            modifier = Modifier.background(KoalaPanelWine)
                        ) {
                            listOf(8 to "1/2 BAR", 16 to "1 BAR", 32 to "2 BARS", 64 to "4 BARS").forEach { (len, label) ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = label,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = if (len == lengthSteps) KoalaCyan else RetroTextPrimary
                                        )
                                    },
                                    onClick = {
                                        showLengthMenu = false
                                        onChangeLength(len)
                                    }
                                )
                            }
                        }
                    }

                    // Piano Roll / Pad View toggle button
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 64.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF151416))
                            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                            .clickable { onClose() }
                            .padding(horizontal = 8.dp)
                            .testTag("pr_btn_back_pads"),
                        contentAlignment = Alignment.Center
                    ) {
                        MiniKeyboardGlyph(modifier = Modifier.size(width = 48.dp, height = 26.dp))
                    }
                }

                // Close [X] button (>= 48dp)
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onClose() }
                        .testTag("pr_btn_close"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Piano Roll",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // 2. MINI OVERVIEW SCRUB BAR
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF161416))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                    .testTag("pr_overview_scrub")
            ) {
                val barW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val gridTotalPx = with(density) { totalGridWidthDp.toPx() }
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(gridTotalPx, barW) {
                            detectTapGestures { offset ->
                                val ratio = (offset.x / barW).coerceIn(0f, 1f)
                                val targetPx = (ratio * horizontalScroll.maxValue).roundToInt()
                                coroutineScope.launch {
                                    horizontalScroll.animateScrollTo(targetPx)
                                }
                            }
                        }
                ) {
                    val maxTicks = (lengthSteps * 2).toFloat()
                    // Draw tiny coral note ticks
                    notes.forEach { n ->
                        val nx = (n.tick / maxTicks) * size.width
                        val nw = ((n.durationTicks / maxTicks) * size.width).coerceAtLeast(3.dp.toPx())
                        val ny = (n.padIndex / 16f) * size.height
                        val nh = (size.height / 16f).coerceAtLeast(2.dp.toPx())
                        drawRect(
                            color = PianoRollNoteBright,
                            topLeft = Offset(nx, ny),
                            size = Size(nw, nh)
                        )
                    }

                    // Active viewport highlight box
                    val viewFraction = if (horizontalScroll.maxValue > 0 && gridTotalPx > 0f) {
                        ((gridTotalPx - horizontalScroll.maxValue) / gridTotalPx).coerceIn(0.18f, 1f)
                    } else 1f
                    val startFraction = if (horizontalScroll.maxValue > 0) {
                        (horizontalScroll.value.toFloat() / horizontalScroll.maxValue.toFloat()) * (1f - viewFraction)
                    } else 0f
                    drawRect(
                        color = Color.White.copy(alpha = 0.16f),
                        topLeft = Offset(startFraction * size.width, 0f),
                        size = Size(viewFraction * size.width, size.height)
                    )

                    if (isPlaying) {
                        val phX = (playheadStepFloat / lengthSteps.toFloat()).coerceIn(0f, 1f) * size.width
                        drawLine(
                            color = KoalaCyan,
                            start = Offset(phX, 0f),
                            end = Offset(phX, size.height),
                            strokeWidth = 2.dp.toPx()
                        )
                    }
                }
            }

            // 3. TIMELINE RULER + 16-TRACK PIANO ROLL GRID + CONTEXT BUBBLE
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                    .background(PianoRollGridBg)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // 3a. Top Ruler Row (Corner spacer + horizontally scrolled Bar.Beat ruler)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .background(Color(0xFF0A0A0B))
                    ) {
                        Box(
                            modifier = Modifier
                                .width(leftLabelWidthDp)
                                .fillMaxHeight()
                                .background(Color(0xFF191719))
                                .border(0.5.dp, Color.White.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = snapGrid.label,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.sp,
                                color = KoalaCyan
                            )
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .horizontalScroll(horizontalScroll)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(totalGridWidthDp)
                                    .fillMaxHeight()
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val stepPx = size.width / lengthSteps.toFloat()
                                    // Playhead progress fill in dark teal (matching Koala screenshot)
                                    if (isPlaying) {
                                        val progW = (playheadStepFloat / lengthSteps.toFloat()).coerceIn(0f, 1f) * size.width
                                        drawRect(
                                            color = KoalaCyan.copy(alpha = 0.45f),
                                            topLeft = Offset.Zero,
                                            size = Size(progW, size.height)
                                        )
                                    }
                                    // Subdivision tick marks
                                    for (s in 0 until lengthSteps) {
                                        val x = s * stepPx
                                        val isBar = (s % 16 == 0)
                                        val isBeat = (s % 4 == 0)
                                        val tickH = when {
                                            isBar -> size.height * 0.5f
                                            isBeat -> size.height * 0.35f
                                            else -> size.height * 0.18f
                                        }
                                        drawLine(
                                            color = Color.White.copy(alpha = if (isBeat) 0.7f else 0.25f),
                                            start = Offset(x, size.height - tickH),
                                            end = Offset(x, size.height),
                                            strokeWidth = if (isBar) 1.5.dp.toPx() else 1.dp.toPx()
                                        )
                                    }
                                }

                                // Bar.Beat labels aligned above beats
                                Row(modifier = Modifier.fillMaxSize()) {
                                    val numTwoBeats = lengthSteps / 2
                                    for (idx in 0 until numTwoBeats) {
                                        val s = idx * 2
                                        val bar = (s / 16) + 1
                                        val beat = ((s % 16) / 4) + 1
                                        val sub = ((s % 4) + 1)
                                        Box(
                                            modifier = Modifier
                                                .width(stepWidthDp * 2)
                                                .fillMaxHeight()
                                                .padding(start = 3.dp, top = 2.dp),
                                            contentAlignment = Alignment.TopStart
                                        ) {
                                            Text(
                                                text = "$bar.$beat.$sub",
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 9.sp,
                                                color = if (s % 4 == 0) Color.White else Color.White.copy(alpha = 0.55f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3b. Vertically scrolled 16 Tracks (Left A1..A16 column + Horizontally scrolled Note Canvas)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(verticalScroll)
                    ) {
                        // Left Sticky Track Labels: A1..A16 (Cyan when loaded, tap auditions & selects track)
                        Column(
                            modifier = Modifier
                                .width(leftLabelWidthDp)
                                .background(Color(0xFF191719))
                        ) {
                            for (padIdx in 0 until 16) {
                                val padModel = pads[padIdx] ?: PadUiModel(padIdx)
                                val isActiveTrack = padIdx == activeEditPad
                                val hasNotes = notes.any { it.padIndex == padIdx }
                                Box(
                                    modifier = Modifier
                                        .width(leftLabelWidthDp)
                                        .height(trackHeightDp)
                                        .background(
                                            when {
                                                isActiveTrack -> Color.White.copy(alpha = 0.12f)
                                                padIdx % 2 == 0 -> PianoRollTrackEven
                                                else -> PianoRollTrackOdd
                                            }
                                        )
                                        .border(0.5.dp, Color.White.copy(alpha = 0.10f))
                                        .clickable {
                                            activeEditPad = padIdx
                                            if (padModel.isLoaded) {
                                                NativeEngine.triggerPad(padIdx, NativeEngine.getFixedVelocity())
                                            }
                                        }
                                        .testTag("pr_track_label_$padIdx"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "A${padIdx + 1}",
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = if (padModel.isLoaded || isActiveTrack) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 11.sp,
                                        color = when {
                                            padModel.isLoaded -> KoalaCyan
                                            hasNotes -> PastelPink
                                            else -> Color.White.copy(alpha = 0.42f)
                                        }
                                    )
                                }
                            }
                        }

                        // Horizontally Scrolled Interactive Note Canvas
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(horizontalScroll)
                        ) {
                            val gridHeightDp = trackHeightDp * 16
                            val stepWidthPx = with(density) { stepWidthDp.toPx() }
                            val trackHeightPx = with(density) { trackHeightDp.toPx() }

                            Canvas(
                                modifier = Modifier
                                    .width(totalGridWidthDp)
                                    .height(gridHeightDp)
                                    .testTag("pr_grid_canvas")
                                    .pointerInput(notes, stepWidthPx, trackHeightPx) {
                                        // Hold, then drag: box-select every note the rectangle touches
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { offset ->
                                                marqueeStart = offset
                                                marqueeEnd = offset
                                            },
                                            onDrag = { change, _ ->
                                                change.consume()
                                                marqueeEnd = change.position
                                            },
                                            onDragEnd = {
                                                val ms = marqueeStart
                                                val me = marqueeEnd
                                                if (ms != null && me != null) {
                                                    val l = kotlin.math.min(ms.x, me.x)
                                                    val r = kotlin.math.max(ms.x, me.x)
                                                    val t = kotlin.math.min(ms.y, me.y)
                                                    val b = kotlin.math.max(ms.y, me.y)
                                                    selectedNoteKeys = notes.filter { n ->
                                                        val startX = (n.tick * 0.5f + n.shift) * stepWidthPx
                                                        val noteW = (n.durationTicks * 0.5f * stepWidthPx).coerceAtLeast(stepWidthPx * 0.45f)
                                                        val y0 = n.padIndex * trackHeightPx
                                                        val y1 = y0 + trackHeightPx
                                                        startX < r && startX + noteW > l && y0 < b && y1 > t
                                                    }.map { it.padIndex to it.tick }.toSet()
                                                }
                                                marqueeStart = null
                                                marqueeEnd = null
                                            },
                                            onDragCancel = {
                                                marqueeStart = null
                                                marqueeEnd = null
                                            }
                                        )
                                    }
                                    .pointerInput(notes, lengthSteps, snapGrid, isPencilMode, stepWidthPx, trackHeightPx) {
                                        detectTapGestures { tapOffset ->
                                            android.util.Log.d("PRDBG", "tap x=${tapOffset.x} y=${tapOffset.y} pencil=$isPencilMode notes=${notes.size} lenSteps=$lengthSteps")
                                            val padIdx = (tapOffset.y / trackHeightPx).toInt().coerceIn(0, 15)
                                            activeEditPad = padIdx
                                            val rawStep = (tapOffset.x / stepWidthPx).coerceIn(0f, lengthSteps.toFloat() - 0.01f)

                                            // Hit-test existing note rectangle first (including FL shift offset!)
                                            val hitNote = notes.firstOrNull { n ->
                                                if (n.padIndex != padIdx) return@firstOrNull false
                                                val startX = (n.tick * 0.5f + n.shift) * stepWidthPx
                                                val noteW = (n.durationTicks * 0.5f * stepWidthPx).coerceAtLeast(stepWidthPx * 0.65f)
                                                tapOffset.x >= (startX - stepWidthPx * 0.25f) && tapOffset.x <= (startX + noteW + stepWidthPx * 0.25f)
                                            }

                                            if (hitNote != null) {
                                                val key = hitNote.padIndex to hitNote.tick
                                                if (isPencilMode) {
                                                    if (key in selectedNoteKeys) {
                                                        // Second tap on selected note in Pencil mode erases it cleanly
                                                        onCommitNotes(notes.filterNot { it.padIndex == hitNote.padIndex && it.tick == hitNote.tick })
                                                        selectedNoteKeys = selectedNoteKeys - key
                                                    } else {
                                                        selectedNoteKeys = setOf(key)
                                                        if (pads[padIdx]?.isLoaded == true) {
                                                            NativeEngine.triggerPad(padIdx, hitNote.velocity)
                                                        }
                                                    }
                                                } else {
                                                    // Multi-select toggle in Select mode
                                                    selectedNoteKeys = if (key in selectedNoteKeys) selectedNoteKeys - key else selectedNoteKeys + key
                                                }
                                            } else {
                                                if (isPencilMode) {
                                                    // Place new note snapped to current snapGrid
                                                    val inc = snapGrid.stepIncrement
                                                    val snappedStep = ((rawStep / inc).toInt() * inc).coerceIn(0f, lengthSteps - 0.5f)
                                                    val (tick, shiftVal) = PatternBankUtils.floatStepToTickAndShift(snappedStep, lengthSteps)
                                                    val durTicks = when (snapGrid) {
                                                        SnapGrid.QUARTER -> 8
                                                        SnapGrid.EIGHTH -> 4
                                                        SnapGrid.THIRTY_SECOND -> 1
                                                        else -> 2
                                                    }
                                                    val newNote = SequenceNote(
                                                        padIndex = padIdx,
                                                        tick = tick,
                                                        velocity = 0.95f,
                                                        shift = shiftVal,
                                                        durationTicks = durTicks
                                                    )
                                                    val filtered = notes.filterNot { it.padIndex == padIdx && it.tick == tick }
                                                    onCommitNotes((filtered + newNote).sortedWith(compareBy<SequenceNote> { it.tick }.thenBy { it.padIndex }))
                                                    selectedNoteKeys = setOf(padIdx to tick)
                                                    if (pads[padIdx]?.isLoaded == true) {
                                                        NativeEngine.triggerPad(padIdx, newNote.velocity)
                                                    }
                                                } else {
                                                    selectedNoteKeys = emptySet()
                                                }
                                            }
                                        }
                                    }
                            ) {
                                // 1. Row backgrounds & horizontal dividers
                                for (r in 0 until 16) {
                                    val y = r * trackHeightPx
                                    drawRect(
                                        color = if (r == activeEditPad) Color.White.copy(alpha = 0.06f)
                                        else if (r % 2 == 0) PianoRollTrackEven else PianoRollTrackOdd,
                                        topLeft = Offset(0f, y),
                                        size = Size(size.width, trackHeightPx)
                                    )
                                    drawLine(
                                        color = Color.White.copy(alpha = 0.08f),
                                        start = Offset(0f, y + trackHeightPx),
                                        end = Offset(size.width, y + trackHeightPx),
                                        strokeWidth = 0.75.dp.toPx()
                                    )
                                }

                                // 2. Vertical bar / beat / snap grid lines
                                val stepDivisor = when (snapGrid) {
                                    SnapGrid.THIRTY_SECOND -> 2
                                    else -> 1
                                }
                                val totalLines = lengthSteps * stepDivisor
                                for (i in 0..totalLines) {
                                    val stepPos = i.toFloat() / stepDivisor.toFloat()
                                    val x = stepPos * stepWidthPx
                                    val isBar = (i % (16 * stepDivisor) == 0)
                                    val isBeat = (i % (4 * stepDivisor) == 0)
                                    val isStep = (i % stepDivisor == 0)
                                    drawLine(
                                        color = Color.White.copy(
                                            alpha = when {
                                                isBar -> 0.28f
                                                isBeat -> 0.16f
                                                isStep -> 0.08f
                                                else -> 0.04f
                                            }
                                        ),
                                        start = Offset(x, 0f),
                                        end = Offset(x, size.height),
                                        strokeWidth = if (isBar) 1.5.dp.toPx() else 0.75.dp.toPx()
                                    )
                                }

                                // 3. Draw Note Rectangles with FL-style micro-shift offset!
                                notes.forEach { n ->
                                    val key = n.padIndex to n.tick
                                    val isSelected = key in selectedNoteKeys
                                    val baseStepX = (n.tick * 0.5f) * stepWidthPx
                                    val shiftedX = (baseStepX + n.shift * stepWidthPx).coerceAtLeast(0f)
                                    val noteW = (n.durationTicks * 0.5f * stepWidthPx).coerceAtLeast(stepWidthPx * 0.45f)
                                    val noteY = n.padIndex * trackHeightPx + 2.dp.toPx()
                                    val noteH = trackHeightPx - 4.dp.toPx()

                                    // If micro-shifted away from grid, draw faint anchor guide line so user sees offset visually
                                    if (kotlin.math.abs(n.shift) >= 0.02f) {
                                        drawLine(
                                            color = PastelYellow.copy(alpha = 0.55f),
                                            start = Offset(baseStepX, noteY),
                                            end = Offset(baseStepX, noteY + noteH),
                                            strokeWidth = 1.5.dp.toPx()
                                        )
                                    }

                                    drawRoundRect(
                                        color = if (isSelected) PianoRollNoteBright else PianoRollNoteFill,
                                        topLeft = Offset(shiftedX, noteY),
                                        size = Size(noteW, noteH),
                                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                                    )

                                    // Velocity top accent bar inside note
                                    drawRect(
                                        color = Color.White.copy(alpha = 0.25f * n.velocity),
                                        topLeft = Offset(shiftedX, noteY),
                                        size = Size(noteW, 2.5.dp.toPx())
                                    )

                                    if (isSelected) {
                                        drawRoundRect(
                                            color = Color.White.copy(alpha = 0.92f),
                                            topLeft = Offset(shiftedX - 2.dp.toPx(), noteY - 2.dp.toPx()),
                                            size = Size(noteW + 4.dp.toPx(), noteH + 4.dp.toPx()),
                                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                                            style = Stroke(width = 1.5.dp.toPx())
                                        )
                                    }
                                }

                                // 4. Playhead vertical cursor
                                if (isPlaying) {
                                    val phX = playheadStepFloat * stepWidthPx
                                    drawLine(
                                        color = KoalaCyan,
                                        start = Offset(phX, 0f),
                                        end = Offset(phX, size.height),
                                        strokeWidth = 2.dp.toPx()
                                    )
                                }

                                // 5. Box-select marquee
                                val mStart = marqueeStart
                                val mEnd = marqueeEnd
                                if (mStart != null && mEnd != null) {
                                    val ml = kotlin.math.min(mStart.x, mEnd.x)
                                    val mt = kotlin.math.min(mStart.y, mEnd.y)
                                    val mw = kotlin.math.abs(mEnd.x - mStart.x)
                                    val mh = kotlin.math.abs(mEnd.y - mStart.y)
                                    drawRect(
                                        color = KoalaCyan.copy(alpha = 0.18f),
                                        topLeft = Offset(ml, mt),
                                        size = Size(mw, mh)
                                    )
                                    drawRect(
                                        color = KoalaCyan,
                                        topLeft = Offset(ml, mt),
                                        size = Size(mw, mh),
                                        style = Stroke(width = 1.dp.toPx())
                                    )
                                }
                            }
                        }
                    }
                }

                // 3c. KOALA FLOATING WHITE CONTEXT BUBBLE: [< | LEGATO | REVERSE | 200% | 50% | REPEAT]
                if (primarySelectedNote != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 34.dp, start = 12.dp, end = 12.dp)
                            .testTag("pr_note_context_bubble")
                    ) {
                        KoalaNoteContextBubble(
                            showExtra = showExtraContextActions,
                            onToggleExtra = { showExtraContextActions = !showExtraContextActions },
                            onLegato = {
                                onCommitNotes(PatternBankUtils.applyLegato(notes, selectedNoteKeys, lengthSteps))
                            },
                            onReverse = {
                                onCommitNotes(PatternBankUtils.applyReverse(notes, selectedNoteKeys, lengthSteps))
                            },
                            on200 = {
                                onCommitNotes(PatternBankUtils.applyScale200(notes, selectedNoteKeys, lengthSteps))
                            },
                            on50 = {
                                onCommitNotes(PatternBankUtils.applyScale50(notes, selectedNoteKeys, lengthSteps))
                            },
                            onRepeat = {
                                val (updated, newSel) = PatternBankUtils.applyRepeat(notes, selectedNoteKeys, lengthSteps)
                                onCommitNotes(updated)
                                selectedNoteKeys = newSel
                            },
                            onDelete = {
                                onCommitNotes(notes.filterNot { (it.padIndex to it.tick) in selectedNoteKeys })
                                selectedNoteKeys = emptySet()
                            },
                            onShiftPlus70 = {
                                val updated = notes.map { n ->
                                    if ((n.padIndex to n.tick) in selectedNoteKeys) {
                                        NativeEngine.setStepShift(n.padIndex, n.tick, 0.70f)
                                        n.copy(shift = 0.70f)
                                    } else n
                                }
                                onCommitNotes(updated)
                            }
                        )
                    }
                }
            }

            // 3d. GROUP ACTIONS for a box-selected set: volume, nudge, snap to grid (one undo step each)
            if (selectedNotes.size > 1) {
                val nudgeTicks = kotlin.math.max(1, kotlin.math.round(snapGrid.stepIncrement * 2f).toInt())
                Surface(
                    color = KoalaPanelWine,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, KoalaCyan.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pr_group_bar")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${selectedNotes.size} NOTAS",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = KoalaCyan,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        GroupActionButton("VOL -", "pr_grp_vol_down") {
                            onCommitNotes(PatternBankUtils.scaleSelectedVelocity(notes, selectedNoteKeys, 0.8f))
                        }
                        GroupActionButton("VOL +", "pr_grp_vol_up") {
                            onCommitNotes(PatternBankUtils.scaleSelectedVelocity(notes, selectedNoteKeys, 1.25f))
                        }
                        GroupActionButton("<<", "pr_grp_nudge_left") {
                            val (upd, sel) = PatternBankUtils.moveSelected(notes, selectedNoteKeys, -nudgeTicks, lengthSteps)
                            onCommitNotes(upd)
                            selectedNoteKeys = sel
                        }
                        GroupActionButton(">>", "pr_grp_nudge_right") {
                            val (upd, sel) = PatternBankUtils.moveSelected(notes, selectedNoteKeys, nudgeTicks, lengthSteps)
                            onCommitNotes(upd)
                            selectedNoteKeys = sel
                        }
                        GroupActionButton("ENCAIXAR", "pr_grp_snap") {
                            val (upd, sel) = PatternBankUtils.snapSelected(notes, selectedNoteKeys, snapGrid.stepIncrement, lengthSteps)
                            onCommitNotes(upd)
                            selectedNoteKeys = sel
                        }
                        GroupActionButton("X", "pr_grp_clear") {
                            selectedNoteKeys = emptySet()
                        }
                    }
                }
            }

            // 4. FL STUDIO-STYLE NOTE MICRO-TIMING SHIFT KNOB + VELOCITY INSPECTOR STRIP
            if (primarySelectedNote != null || showVelocityLane) {
                Surface(
                    color = KoalaPanelWine,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, PastelYellow.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pr_shift_velocity_strip")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val targetNote = primarySelectedNote ?: notes.lastOrNull { it.padIndex == activeEditPad } ?: notes.firstOrNull()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val padName = targetNote?.let { pads[it.padIndex]?.name ?: "PAD ${it.padIndex + 1}" } ?: "NO NOTE SELECTED"
                            val shiftPct = targetNote?.let { (it.shift * 100f).roundToInt() } ?: 0
                            val shiftStr = if (shiftPct > 0) "+${shiftPct}%" else "${shiftPct}%"
                            Text(
                                text = if (targetNote != null) {
                                    "A${targetNote.padIndex + 1} $padName • SHIFT $shiftStr • VEL ${(targetNote.velocity * 100).roundToInt()}%"
                                } else "TAP A NOTE TO ADJUST FL SHIFT & VELOCITY",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = PastelYellow
                            )

                            if (targetNote != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    // +70% HI-HAT DELAY QUICK PRESET (>= 48dp touch height)
                                    Box(
                                        modifier = Modifier
                                            .sizeIn(minWidth = 54.dp, minHeight = 48.dp)
                                            .clickable {
                                                val updated = notes.map { n ->
                                                    if ((n.padIndex to n.tick) in selectedNoteKeys || (n.padIndex == targetNote.padIndex && n.tick == targetNote.tick)) {
                                                        NativeEngine.setStepShift(n.padIndex, n.tick, 0.70f)
                                                        n.copy(shift = 0.70f)
                                                    } else n
                                                }
                                                onCommitNotes(updated)
                                            }
                                            .testTag("pr_shift_70_btn"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(if (kotlin.math.abs(targetNote.shift - 0.70f) < 0.03f) PastelYellow else RetroDarkBg)
                                                .border(1.dp, PastelYellow, RoundedCornerShape(4.dp))
                                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = "+70%",
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp,
                                                color = if (kotlin.math.abs(targetNote.shift - 0.70f) < 0.03f) Color.Black else PastelYellow
                                            )
                                        }
                                    }

                                    // 0% RESET QUICK BUTTON (>= 48dp touch height)
                                    Box(
                                        modifier = Modifier
                                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                            .clickable {
                                                val updated = notes.map { n ->
                                                    if ((n.padIndex to n.tick) in selectedNoteKeys || (n.padIndex == targetNote.padIndex && n.tick == targetNote.tick)) {
                                                        NativeEngine.setStepShift(n.padIndex, n.tick, 0.0f)
                                                        n.copy(shift = 0.0f)
                                                    } else n
                                                }
                                                onCommitNotes(updated)
                                            }
                                            .testTag("pr_shift_0_btn"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(RetroDarkBg)
                                                .border(1.dp, RetroBorder, RoundedCornerShape(4.dp))
                                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = "0%",
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp,
                                                color = RetroTextPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (targetNote != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // FL Studio Micro-Timing SHIFT Knob (-50% early to +75% late)
                                ParamKnob(
                                    paramId = -1,
                                    label = "FL SHIFT",
                                    valueRange = -0.50f..0.75f,
                                    initial = targetNote.shift,
                                    defaultValue = 0.0f,
                                    displayFormatter = { v ->
                                        val pct = (v * 100f).roundToInt()
                                        if (pct > 0) "+${pct}%" else "${pct}%"
                                    },
                                    accentColor = PastelYellow,
                                    sizeDp = 46.dp,
                                    modifier = Modifier.testTag("pr_shift_knob"),
                                    onCustomChange = { sh ->
                                        NativeEngine.setStepShift(targetNote.padIndex, targetNote.tick, sh)
                                    },
                                    onValueChangeFinished = { sh ->
                                        val updated = notes.map { n ->
                                            if ((n.padIndex to n.tick) in selectedNoteKeys || (n.padIndex == targetNote.padIndex && n.tick == targetNote.tick)) {
                                                NativeEngine.setStepShift(n.padIndex, n.tick, sh)
                                                n.copy(shift = sh)
                                            } else n
                                        }
                                        onCommitNotes(updated)
                                    }
                                )

                                // Velocity Knob (0.10..1.00)
                                ParamKnob(
                                    paramId = -1,
                                    label = "VEL",
                                    valueRange = 0.10f..1.0f,
                                    initial = targetNote.velocity,
                                    defaultValue = 0.95f,
                                    displayFormatter = { v -> "${(v * 100f).roundToInt()}%" },
                                    accentColor = KoalaCyan,
                                    sizeDp = 46.dp,
                                    modifier = Modifier.testTag("pr_vel_knob"),
                                    onCustomChange = { vel ->
                                        NativeEngine.setStepExtended(
                                            targetNote.padIndex,
                                            targetNote.tick,
                                            true,
                                            vel,
                                            targetNote.shift,
                                            targetNote.durationTicks
                                        )
                                    },
                                    onValueChangeFinished = { vel ->
                                        val updated = notes.map { n ->
                                            if ((n.padIndex to n.tick) in selectedNoteKeys || (n.padIndex == targetNote.padIndex && n.tick == targetNote.tick)) {
                                                n.copy(velocity = vel)
                                            } else n
                                        }
                                        onCommitNotes(updated)
                                    }
                                )

                                // Gate Duration Stepper
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "LEN (${targetNote.durationTicks}/32)",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 7.sp,
                                        color = RetroTextSecondary
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                                .clickable {
                                                    val nextDur = (targetNote.durationTicks - 1).coerceAtLeast(1)
                                                    val updated = notes.map { n ->
                                                        if ((n.padIndex to n.tick) in selectedNoteKeys || (n.padIndex == targetNote.padIndex && n.tick == targetNote.tick)) n.copy(durationTicks = nextDur) else n
                                                    }
                                                    onCommitNotes(updated)
                                                }
                                                .testTag("pr_len_dec"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(RetroDarkBg)
                                                    .border(1.dp, RetroBorder, RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Text("-", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = RetroTextPrimary)
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                                .clickable {
                                                    val nextDur = (targetNote.durationTicks + 1).coerceAtMost(lengthSteps * 2)
                                                    val updated = notes.map { n ->
                                                        if ((n.padIndex to n.tick) in selectedNoteKeys || (n.padIndex == targetNote.padIndex && n.tick == targetNote.tick)) n.copy(durationTicks = nextDur) else n
                                                    }
                                                    onCommitNotes(updated)
                                                }
                                                .testTag("pr_len_inc"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(RetroDarkBg)
                                                    .border(1.dp, RetroBorder, RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Text("+", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = RetroTextPrimary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. KOALA BOTTOM BAR: [✏️] [VEL] [🎲] | [SNAP: 1/16 ▲] | [UNDO] [REDO]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Tool group: [✏️ | VEL | 🎲]
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF151416))
                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .background(if (isPencilMode) KoalaCyan else Color.Transparent)
                            .clickable { isPencilMode = !isPencilMode }
                            .testTag("pr_tool_pencil"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Pencil Tool",
                            tint = if (isPencilMode) Color.Black else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Box(modifier = Modifier.width(1.dp).height(48.dp).background(Color.White.copy(alpha = 0.2f)))
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .background(if (showVelocityLane) KoalaCyan else Color.Transparent)
                            .clickable { showVelocityLane = !showVelocityLane }
                            .testTag("pr_tool_vel"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "VEL",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = if (showVelocityLane) Color.Black else Color.White
                        )
                    }
                    Box(modifier = Modifier.width(1.dp).height(48.dp).background(Color.White.copy(alpha = 0.2f)))
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .clickable {
                                onCommitNotes(PatternBankUtils.applyHumanize(notes))
                            }
                            .testTag("pr_tool_humanize"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Casino,
                            contentDescription = "Humanize Dice",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // [ SNAP: 1/16 ▲ ]
                Box(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF151416))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                            .clickable { showSnapMenu = true }
                            .padding(horizontal = 8.dp)
                            .testTag("pr_btn_snap"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "SNAP: ${snapGrid.label}",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = KoalaCyan,
                                maxLines = 1
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowUp,
                                contentDescription = "Snap Grid",
                                tint = KoalaCyan,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showSnapMenu,
                        onDismissRequest = { showSnapMenu = false },
                        modifier = Modifier.background(KoalaPanelWine)
                    ) {
                        SnapGrid.values().forEach { grid ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = grid.label,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (grid == snapGrid) KoalaCyan else RetroTextPrimary
                                    )
                                },
                                onClick = {
                                    snapGrid = grid
                                    showSnapMenu = false
                                }
                            )
                        }
                    }
                }

                // [ SEL ALL ] selects every note in the pattern, so group shift / volume / snap apply to all
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF151416))
                        .border(1.dp, KoalaCyan.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                        .sizeIn(minWidth = 60.dp, minHeight = 48.dp)
                        .clickable(enabled = notes.isNotEmpty()) {
                            selectedNoteKeys = notes.map { it.padIndex to it.tick }.toSet()
                        }
                        .padding(horizontal = 8.dp)
                        .testTag("pr_btn_select_all"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "SEL ALL",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = KoalaCyan
                    )
                }

                // [ UNDO | REDO ]
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF151416))
                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 52.dp, minHeight = 48.dp)
                            .clickable(enabled = canUndo) { onUndo() }
                            .padding(horizontal = 6.dp)
                            .testTag("pr_btn_undo"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Icon(
                                imageVector = Icons.Default.Undo,
                                contentDescription = "Undo",
                                tint = if (canUndo) Color.White else RetroTextDisabled,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "UNDO",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = if (canUndo) Color.White else RetroTextDisabled
                            )
                        }
                    }
                    Box(modifier = Modifier.width(1.dp).height(48.dp).background(Color.White.copy(alpha = 0.2f)))
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 52.dp, minHeight = 48.dp)
                            .clickable(enabled = canRedo) { onRedo() }
                            .padding(horizontal = 6.dp)
                            .testTag("pr_btn_redo"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "REDO",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = if (canRedo) Color.White else RetroTextDisabled
                            )
                            Icon(
                                imageVector = Icons.Default.Redo,
                                contentDescription = "Redo",
                                tint = if (canRedo) Color.White else RetroTextDisabled,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KoalaNoteContextBubble(
    showExtra: Boolean,
    onToggleExtra: () -> Unit,
    onLegato: () -> Unit,
    onReverse: () -> Unit,
    on200: () -> Unit,
    on50: () -> Unit,
    onRepeat: () -> Unit,
    onDelete: () -> Unit,
    onShiftPlus70: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        // White pointer triangle pointing UP toward selected note row
        Canvas(modifier = Modifier.size(width = 16.dp, height = 8.dp)) {
            val path = Path().apply {
                moveTo(size.width / 2f, 0f)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(path, Color.White)
        }

        Surface(
            color = Color.White,
            shape = RoundedCornerShape(6.dp),
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BubbleActionItem(
                    label = if (showExtra) ">" else "<",
                    tag = "pr_ctx_more",
                    onClick = onToggleExtra
                )
                if (showExtra) {
                    BubbleDivider()
                    BubbleActionItem(label = "+70%", tag = "pr_ctx_shift70", onClick = onShiftPlus70)
                    BubbleDivider()
                    BubbleActionItem(label = "DEL", tag = "pr_ctx_delete", onClick = onDelete)
                }
                BubbleDivider()
                BubbleActionItem(label = "LEGATO", tag = "pr_ctx_legato", onClick = onLegato)
                BubbleDivider()
                BubbleActionItem(label = "REVERSE", tag = "pr_ctx_reverse", onClick = onReverse)
                BubbleDivider()
                BubbleActionItem(label = "200%", tag = "pr_ctx_200", onClick = on200)
                BubbleDivider()
                BubbleActionItem(label = "50%", tag = "pr_ctx_50", onClick = on50)
                BubbleDivider()
                BubbleActionItem(label = "REPEAT", tag = "pr_ctx_repeat", onClick = onRepeat)
            }
        }
    }
}

@Composable
private fun BubbleActionItem(
    label: String,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clickable { onClick() }
            .padding(horizontal = 8.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = KoalaCoral,
            maxLines = 1
        )
    }
}

@Composable
private fun BubbleDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(26.dp)
            .background(Color(0xFFE0D8DC))
    )
}

@Composable
fun MiniKeyboardGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val numWhite = 6
        val keyW = size.width / numWhite.toFloat()
        for (i in 0 until numWhite) {
            drawRect(
                color = Color.White,
                topLeft = Offset(i * keyW + 0.5.dp.toPx(), 0f),
                size = Size(keyW - 1.dp.toPx(), size.height)
            )
        }
        val blackPositions = listOf(0, 1, 3, 4)
        blackPositions.forEach { pos ->
            val bx = (pos + 0.68f) * keyW
            drawRect(
                color = Color(0xFF1A1418),
                topLeft = Offset(bx, 0f),
                size = Size(keyW * 0.64f, size.height * 0.62f)
            )
        }
    }
}
