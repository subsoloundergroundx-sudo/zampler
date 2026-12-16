package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.NativeEngine
import com.example.project.PatternSlotConfig
import com.example.project.SequenceNote
import com.example.ui.theme.KoalaBurgundyBg
import com.example.ui.theme.KoalaCoral
import com.example.ui.theme.KoalaCyan
import com.example.ui.theme.KoalaPanelWine
import com.example.ui.theme.PastelBlue
import com.example.ui.theme.PastelMint
import com.example.ui.theme.PastelPink
import com.example.ui.theme.PastelYellow
import com.example.ui.theme.RetroBorder
import com.example.ui.theme.RetroDarkBg
import com.example.ui.theme.RetroPanelBg
import com.example.ui.theme.RetroRecordRed
import com.example.ui.theme.RetroTextDisabled
import com.example.ui.theme.RetroTextPrimary
import com.example.ui.theme.RetroTextSecondary
import kotlin.math.round

@Composable
fun SequencerView(
    patternBank: List<PatternSlotConfig>,
    activePatternIndex: Int,
    bpm: Float,
    isPlaying: Boolean,
    isRecording: Boolean,
    metronomeEnabled: Boolean,
    playheadStepFloat: Float,
    canUndo: Boolean,
    isCompactHeight: Boolean = false,
    onSelectPattern: (Int) -> Unit,
    onUpdatePatternSlot: (Int, PatternSlotConfig, Boolean) -> Unit,
    onOpenPianoRoll: () -> Unit,
    onUndo: () -> Unit,
    onClearActivePattern: () -> Unit,
    onChangeLength: (Int) -> Unit,
    onTogglePlay: () -> Unit,
    onToggleRecord: () -> Unit,
    onToggleMetronome: () -> Unit,
    onBpmChanged: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    // 2 pages of 8 pattern blocks ("Casinha": slots 0..7 and 8..15)
    var bankPage by remember { mutableIntStateOf(0) }
    var showLengthMenu by remember { mutableStateOf(false) }
    var showTempoDialog by remember { mutableStateOf(false) }
    var showJsonDialog by remember { mutableStateOf(false) }
    var jsonText by remember { mutableStateOf("") }
    var contextPatternIndex by remember { mutableStateOf<Int?>(null) }
    var copiedSlot by remember { mutableStateOf<PatternSlotConfig?>(null) }

    val activeSlot = patternBank.getOrElse(activePatternIndex) { PatternSlotConfig(activePatternIndex) }
    val lengthSteps = activeSlot.lengthSteps.coerceIn(8, 64)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sequencer_view"),
        verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 4.dp else 6.dp)
    ) {
        // 1. KOALA TRANSPORT ROW: [▶ | ●]  [110 BPM | 🔔]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Play + Record capsule
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(KoalaPanelWine)
                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(6.dp))
            ) {
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .background(if (isPlaying) KoalaCyan else Color.Transparent)
                        .clickable { onTogglePlay() }
                        .testTag("seq_btn_play"),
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
                        .background(Color.White.copy(alpha = 0.22f))
                )
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .background(if (isRecording) KoalaCoral.copy(alpha = 0.25f) else Color.Transparent)
                        .clickable { onToggleRecord() }
                        .testTag("seq_btn_record"),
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

            Spacer(modifier = Modifier.width(10.dp))

            // BPM + Metronome capsule
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(KoalaPanelWine)
                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(6.dp))
            ) {
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 104.dp, minHeight = 48.dp)
                        .clickable { showTempoDialog = true }
                        .padding(horizontal = 12.dp)
                        .testTag("seq_btn_bpm"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${bpm.toInt()} BPM",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = KoalaCyan,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(48.dp)
                        .background(Color.White.copy(alpha = 0.22f))
                )
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .background(if (metronomeEnabled) KoalaCyan else Color.Transparent)
                        .clickable { onToggleMetronome() }
                        .testTag("seq_btn_metronome"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.VolumeUp,
                        contentDescription = "Metronome",
                        tint = if (metronomeEnabled) Color.Black else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // 2. "CASINHA" PATTERN BLOCKS BANK (2 x 4 live miniature pattern blocks with < > arrows)
        Surface(
            color = Color(0xFF1F1621),
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("seq_pattern_bank")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 0.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Previous page arrow (<) (>= 48dp)
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 56.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { bankPage = if (bankPage == 0) 1 else 0 }
                        .testTag("seq_bank_prev"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronLeft,
                        contentDescription = "Previous Pattern Page",
                        tint = Color.White.copy(alpha = if (bankPage == 0) 0.45f else 0.9f),
                        modifier = Modifier.size(26.dp)
                    )
                }

                // 2 rows x 4 columns = 8 visible Pattern Blocks (48dp touch height, 2dp spacing)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val baseIndex = bankPage * 8
                    for (r in 0 until 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            for (c in 0 until 4) {
                                val slotIdx = baseIndex + (r * 4 + c)
                                val slot = patternBank.getOrElse(slotIdx) { PatternSlotConfig(slotIdx) }
                                val isActive = (slotIdx == activePatternIndex)
                                val hasNotes = slot.notes.isNotEmpty()

                                PatternBlockTile(
                                    slot = slot,
                                    isActive = isActive,
                                    hasNotes = hasNotes,
                                    isPlaying = isPlaying && isActive,
                                    playheadStepFloat = playheadStepFloat,
                                    isCompactHeight = isCompactHeight,
                                    modifier = Modifier
                                        .weight(1f)
                                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                                    onTap = { onSelectPattern(slotIdx) },
                                    onLongPress = { contextPatternIndex = slotIdx }
                                )
                            }
                        }
                    }
                }

                // Next page arrow (>) (>= 48dp)
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 56.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { bankPage = if (bankPage == 1) 0 else 1 }
                        .testTag("seq_bank_next"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Next Pattern Page",
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        // 3. KOALA SEQUENCE TOOLBAR ABOVE PADS: [🎹] [UNDO] [CLEAR] [1 BAR ▼]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // [ 🎹 Open Piano Roll ] (>= 48dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(KoalaPanelWine)
                    .border(1.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(6.dp))
                    .clickable { onOpenPianoRoll() }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("seq_btn_piano_roll"),
                contentAlignment = Alignment.Center
            ) {
                MiniKeyboardGlyph(modifier = Modifier.size(width = 48.dp, height = 24.dp))
            }

            // [ UNDO ] (>= 48dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(KoalaPanelWine)
                    .border(
                        1.dp,
                        if (canUndo) Color.White.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.14f),
                        RoundedCornerShape(6.dp)
                    )
                    .clickable(enabled = canUndo) { onUndo() }
                    .testTag("seq_btn_undo"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "UNDO",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = if (canUndo) RetroTextPrimary else RetroTextDisabled,
                    maxLines = 1
                )
            }

            // [ CLEAR ] (Koala white card with coral text, >= 48dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White)
                    .clickable { onClearActivePattern() }
                    .testTag("seq_btn_clear"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "CLEAR",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = KoalaCoral,
                    maxLines = 1
                )
            }

            // [ 1 BAR ▼ ] (Koala white card with coral text & dropdown, >= 48dp)
            Box(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White)
                        .clickable { showLengthMenu = true }
                        .padding(horizontal = 6.dp)
                        .testTag("seq_btn_length"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = PatternBankUtils.barLabelForLength(lengthSteps),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = KoalaCoral,
                            maxLines = 1
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Pattern Bars",
                            tint = KoalaCoral,
                            modifier = Modifier.size(14.dp)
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
        }
    }

    // BPM / Swing / Presets Dialog (tapped from BPM pill)
    if (showTempoDialog) {
        TempoAndGrooveDialog(
            initialBpm = bpm,
            onBpmChanged = onBpmChanged,
            onLoadPreset = { presetId ->
                if (NativeEngine.isAvailable) {
                    NativeEngine.loadPresetPattern(presetId)
                    val notes = PatternBankUtils.captureEngineNotes()
                    onUpdatePatternSlot(
                        activePatternIndex,
                        activeSlot.copy(lengthSteps = 16, notes = notes),
                        true
                    )
                }
                showTempoDialog = false
                Toast.makeText(context, "Pattern preset loaded", Toast.LENGTH_SHORT).show()
            },
            onOpenJsonSync = {
                showTempoDialog = false
                jsonText = NativeEngine.exportPatternJson()
                showJsonDialog = true
            },
            onDismiss = { showTempoDialog = false }
        )
    }

    // Pattern Block ("Casinha") Long-Press Context Dialog
    contextPatternIndex?.let { slotIdx ->
        val slot = patternBank.getOrElse(slotIdx) { PatternSlotConfig(slotIdx) }
        AlertDialog(
            onDismissRequest = { contextPatternIndex = null },
            containerColor = KoalaPanelWine,
            title = {
                Text(
                    text = "PATTERN ${slotIdx + 1} (${PatternBankUtils.barLabelForLength(slot.lengthSteps)})",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = KoalaCyan
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BlockMenuAction("COPY PATTERN") {
                        copiedSlot = slot
                        contextPatternIndex = null
                        Toast.makeText(context, "Copied Pattern ${slotIdx + 1}", Toast.LENGTH_SHORT).show()
                    }
                    if (copiedSlot != null) {
                        BlockMenuAction("PASTE HERE") {
                            val src = copiedSlot!!
                            onUpdatePatternSlot(
                                slotIdx,
                                src.copy(index = slotIdx),
                                true
                            )
                            onSelectPattern(slotIdx)
                            contextPatternIndex = null
                        }
                    }
                    BlockMenuAction("LOAD BOOM-BAP PRESET") {
                        NativeEngine.loadPresetPattern(0)
                        val notes = PatternBankUtils.captureEngineNotes()
                        onUpdatePatternSlot(slotIdx, PatternSlotConfig(slotIdx, 16, notes), true)
                        onSelectPattern(slotIdx)
                        contextPatternIndex = null
                    }
                    BlockMenuAction("CLEAR PATTERN ${slotIdx + 1}", accent = KoalaCoral) {
                        onUpdatePatternSlot(slotIdx, PatternSlotConfig(slotIdx, slot.lengthSteps, emptyList()), true)
                        contextPatternIndex = null
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { contextPatternIndex = null }) {
                    Text("CLOSE", fontFamily = FontFamily.Monospace, color = RetroTextSecondary)
                }
            }
        )
    }

    // JSON Pattern Export / Import Dialog
    if (showJsonDialog) {
        AlertDialog(
            onDismissRequest = { showJsonDialog = false },
            containerColor = KoalaPanelWine,
            title = {
                Text(
                    text = "PATTERN JSON (SAVE & SHARE)",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = PastelBlue
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Includes note ticks, velocity, FL micro-shift, and duration:",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        color = RetroTextSecondary
                    )
                    TextField(
                        value = jsonText,
                        onValueChange = { jsonText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = RetroDarkBg,
                            unfocusedContainerColor = RetroDarkBg,
                            focusedTextColor = RetroTextPrimary,
                            unfocusedTextColor = RetroTextPrimary
                        )
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        clipboardManager.setText(AnnotatedString(jsonText))
                        Toast.makeText(context, "Copied JSON!", Toast.LENGTH_SHORT).show()
                    }) {
                        Text("COPY", fontFamily = FontFamily.Monospace, color = PastelMint)
                    }
                    TextButton(onClick = {
                        val success = NativeEngine.importPatternJson(jsonText)
                        if (success) {
                            val notes = PatternBankUtils.captureEngineNotes()
                            val len = NativeEngine.getPatternLength().coerceIn(8, 64)
                            onUpdatePatternSlot(activePatternIndex, PatternSlotConfig(activePatternIndex, len, notes), true)
                            showJsonDialog = false
                            Toast.makeText(context, "Pattern imported!", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Invalid JSON format", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Text("IMPORT", fontFamily = FontFamily.Monospace, color = PastelBlue)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showJsonDialog = false }) {
                    Text("CLOSE", fontFamily = FontFamily.Monospace, color = RetroTextDisabled)
                }
            }
        )
    }
}

@Composable
private fun PatternBlockTile(
    slot: PatternSlotConfig,
    isActive: Boolean,
    hasNotes: Boolean,
    isPlaying: Boolean,
    playheadStepFloat: Float,
    isCompactHeight: Boolean,
    modifier: Modifier = Modifier,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val bgColor = when {
        isActive -> KoalaCyan
        hasNotes -> Color(0xFF0E475C)
        else -> Color(0xFF535054)
    }
    val borderColor = when {
        isActive -> Color.White
        hasNotes -> KoalaCyan.copy(alpha = 0.65f)
        else -> Color.White.copy(alpha = 0.28f)
    }
    val noteDotColor = if (isActive) KoalaBurgundyBg else KoalaCyan
    val visualHeight = if (isCompactHeight) 32.dp else 38.dp

    Box(
        modifier = modifier
            .height(48.dp)
            .pointerInput(slot.index) {
                detectTapGestures(
                    onTap = { onTap() },
                    onLongPress = { onLongPress() }
                )
            }
            .testTag("seq_pattern_block_${slot.index}"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(visualHeight)
                .clip(RoundedCornerShape(5.dp))
                .background(bgColor)
                .border(if (isActive) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(5.dp))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 3.dp, vertical = 3.dp)
            ) {
                val maxTicks = (slot.lengthSteps.coerceIn(8, 64) * 2).toFloat()
                val rowH = (size.height / 16f).coerceAtLeast(1.8.dp.toPx())
                slot.notes.forEach { n ->
                    val nx = ((n.tick * 0.5f + n.shift) / slot.lengthSteps.toFloat()).coerceIn(0f, 0.96f) * size.width
                    val nw = ((n.durationTicks / maxTicks) * size.width).coerceAtLeast(3.dp.toPx())
                    val ny = (n.padIndex / 16f) * (size.height - rowH)
                    drawRect(
                        color = noteDotColor,
                        topLeft = Offset(nx, ny),
                        size = Size(nw, rowH)
                    )
                }

                if (isPlaying) {
                    val phX = (playheadStepFloat / slot.lengthSteps.toFloat()).coerceIn(0f, 1f) * size.width
                    drawLine(
                        color = KoalaBurgundyBg,
                        start = Offset(phX, 0f),
                        end = Offset(phX, size.height),
                        strokeWidth = 1.8.dp.toPx()
                    )
                }
            }
        }
    }
}

@Composable
private fun BlockMenuAction(
    label: String,
    accent: Color = RetroTextPrimary,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(RetroDarkBg)
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = accent
        )
    }
}

@Composable
private fun TempoAndGrooveDialog(
    initialBpm: Float,
    onBpmChanged: (Float) -> Unit,
    onLoadPreset: (Int) -> Unit,
    onOpenJsonSync: () -> Unit,
    onDismiss: () -> Unit
) {
    var bpm by remember { mutableFloatStateOf(initialBpm) }
    var swing by remember { mutableFloatStateOf(NativeEngine.getSwing()) }
    val tapTimes = remember { mutableStateListOf<Long>() }
    var lastTapTime by remember { mutableLongStateOf(0L) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KoalaPanelWine,
        title = {
            Text(
                text = "TEMPO, SWING & PRESETS",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = KoalaCyan
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // TAP TEMPO (>= 48dp)
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 72.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(PastelBlue.copy(alpha = 0.2f))
                            .border(1.dp, PastelBlue, RoundedCornerShape(6.dp))
                            .clickable {
                                val now = System.currentTimeMillis()
                                if (now - lastTapTime > 2000L) tapTimes.clear()
                                lastTapTime = now
                                tapTimes.add(now)
                                if (tapTimes.size > 4) tapTimes.removeAt(0)
                                if (tapTimes.size >= 2) {
                                    val avg = (1 until tapTimes.size).map { tapTimes[it] - tapTimes[it - 1] }.average()
                                    if (avg > 0) {
                                        val nextBpm = round((60000.0 / avg).toFloat().coerceIn(40f, 260f))
                                        bpm = nextBpm
                                        NativeEngine.setBpm(nextBpm)
                                        onBpmChanged(nextBpm)
                                    }
                                }
                            }
                            .padding(horizontal = 10.dp)
                            .testTag("seq_btn_tap_tempo"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("TAP TEMPO", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = PastelBlue)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(RetroDarkBg)
                                .border(1.dp, RetroBorder, RoundedCornerShape(6.dp))
                                .clickable {
                                    bpm = (bpm - 1f).coerceAtLeast(40f)
                                    NativeEngine.setBpm(bpm)
                                    onBpmChanged(bpm)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("-1", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = RetroTextPrimary)
                        }
                        Text(
                            text = "${bpm.toInt()}",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = PastelPink,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(RetroDarkBg)
                                .border(1.dp, RetroBorder, RoundedCornerShape(6.dp))
                                .clickable {
                                    bpm = (bpm + 1f).coerceAtMost(300f)
                                    NativeEngine.setBpm(bpm)
                                    onBpmChanged(bpm)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+1", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = RetroTextPrimary)
                        }
                    }
                }

                ParamSlider(
                    paramId = -1,
                    label = "TEMPO (BPM)",
                    valueRange = 40f..240f,
                    initial = bpm,
                    defaultValue = 120f,
                    displayFormatter = { "%.0f BPM".format(it) },
                    accentColor = PastelPink,
                    onCustomChange = {
                        bpm = it
                        NativeEngine.setBpm(it)
                    },
                    onValueChangeFinished = {
                        bpm = it
                        NativeEngine.setBpm(it)
                        onBpmChanged(it)
                    }
                )

                ParamSlider(
                    paramId = -1,
                    label = "SWING GROOVE",
                    valueRange = 0f..0.75f,
                    initial = swing,
                    defaultValue = 0f,
                    displayFormatter = { "%.0f%%".format(it * 100f) },
                    accentColor = PastelYellow,
                    onCustomChange = {
                        swing = it
                        NativeEngine.setSwing(it)
                    },
                    onValueChangeFinished = {
                        swing = it
                        NativeEngine.setSwing(it)
                    }
                )

                Text(
                    text = "PATTERN PRESETS",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    color = RetroTextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0 to "BOOM-BAP", 1 to "HOUSE", 2 to "TRAP").forEach { (id, label) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .sizeIn(minHeight = 48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(RetroDarkBg)
                                .border(1.dp, PastelMint.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                .clickable { onLoadPreset(id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = PastelMint)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = 48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(RetroDarkBg)
                        .border(1.dp, PastelBlue.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                        .clickable { onOpenJsonSync() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("JSON PATTERN EXPORT / IMPORT", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = PastelBlue)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("DONE", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = KoalaCyan)
            }
        }
    )
}
