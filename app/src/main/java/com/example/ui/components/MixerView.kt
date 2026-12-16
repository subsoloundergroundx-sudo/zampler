package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.NativeEngine
import com.example.PadUiModel
import com.example.project.MixerChannelConfig
import com.example.project.MixerSlotConfig
import com.example.ui.theme.KoalaCoral
import com.example.ui.theme.KoalaCyan
import com.example.ui.theme.KoalaMixerBg
import com.example.ui.theme.KoalaMixerBorder
import com.example.ui.theme.KoalaMixerSlotEmpty
import com.example.ui.theme.KoalaMixerStripBg
import com.example.ui.theme.PastelYellow
import com.example.ui.theme.RetroBorder
import com.example.ui.theme.RetroDarkBg
import com.example.ui.theme.RetroPanelBg
import com.example.ui.theme.RetroRecordRed
import com.example.ui.theme.RetroTextDisabled
import com.example.ui.theme.RetroTextPrimary
import com.example.ui.theme.RetroTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.log10

private data class MasterBusFxRef(
    val shortName: String,
    val bypassParamId: Int
)

private val MASTER_BUS_FX = listOf(
    MasterBusFxRef("FILTER", NativeEngine.PARAM_FILTER_BYPASS),
    MasterBusFxRef("CRUSH", NativeEngine.PARAM_CRUSH_BYPASS),
    MasterBusFxRef("DELAY", NativeEngine.PARAM_DELAY_BYPASS),
    MasterBusFxRef("REVERB", NativeEngine.PARAM_REVERB_BYPASS),
    MasterBusFxRef("COMP", NativeEngine.PARAM_COMP_BYPASS)
)

@Composable
fun MixerView(
    channels: List<MixerChannelConfig>,
    pads: Map<Int, PadUiModel>,
    isEngineRunning: Boolean,
    cpuLoad: Float = 0f,
    masterVolume: Float = 0.95f,
    masterMuted: Boolean = false,
    onMasterVolumeDrag: (Float) -> Unit = { NativeEngine.setMasterGain(it) },
    onMasterVolumeCommit: (Float) -> Unit = { NativeEngine.setMasterGain(it) },
    onToggleMasterMute: () -> Unit = {},
    onUpdateChannel: (Int, (MixerChannelConfig) -> MixerChannelConfig) -> Unit,
    onAssignPadToChannel: (padIndex: Int, channelIndex: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    // Active modal states:
    // - routingChannelIndex: opens pad-assignment & pan dialog when CH header is tapped
    // - pluginPickerSlot: opens plugin list when empty slot is tapped or SWAP pressed
    // - openPopupSlot: opens floating Koala-style plugin window when loaded slot is tapped
    var routingChannelIndex by remember { mutableStateOf<Int?>(null) }
    var pluginPickerSlot by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var openPopupSlot by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    val channelPeaksL = remember { FloatArray(NativeEngine.NUM_MIXER_CHANNELS) }
    val channelPeaksR = remember { FloatArray(NativeEngine.NUM_MIXER_CHANNELS) }
    val channelHoldsL = remember { FloatArray(NativeEngine.NUM_MIXER_CHANNELS) }
    val channelHoldsR = remember { FloatArray(NativeEngine.NUM_MIXER_CHANNELS) }
    var masterPeakL by remember { mutableFloatStateOf(0f) }
    var masterPeakR by remember { mutableFloatStateOf(0f) }
    var masterHoldL by remember { mutableFloatStateOf(0f) }
    var masterHoldR by remember { mutableFloatStateOf(0f) }
    var meterTick by remember { mutableIntStateOf(0) }

    // Track Master FX bypass states for MAIN strip pills
    var masterFxTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(isEngineRunning) {
        while (isActive) {
            if (isEngineRunning && NativeEngine.isAvailable) {
                for (ch in 0 until NativeEngine.NUM_MIXER_CHANNELS) {
                    val pL = NativeEngine.getMixerChannelPeakL(ch)
                    val pR = NativeEngine.getMixerChannelPeakR(ch)
                    channelPeaksL[ch] = pL
                    channelPeaksR[ch] = pR
                    channelHoldsL[ch] = maxOf(pL, channelHoldsL[ch] * 0.94f)
                    channelHoldsR[ch] = maxOf(pR, channelHoldsR[ch] * 0.94f)
                }
                val mL = NativeEngine.getMasterPeakL()
                val mR = NativeEngine.getMasterPeakR()
                masterPeakL = mL
                masterPeakR = mR
                masterHoldL = maxOf(mL, masterHoldL * 0.94f)
                masterHoldR = maxOf(mR, masterHoldR * 0.94f)
                meterTick++
            } else {
                var any = false
                for (ch in 0 until NativeEngine.NUM_MIXER_CHANNELS) {
                    if (channelPeaksL[ch] > 0.001f || channelPeaksR[ch] > 0.001f) any = true
                    channelPeaksL[ch] *= 0.78f
                    channelPeaksR[ch] *= 0.78f
                    channelHoldsL[ch] *= 0.85f
                    channelHoldsR[ch] *= 0.85f
                }
                if (masterPeakL > 0.001f || masterPeakR > 0.001f) any = true
                masterPeakL *= 0.78f
                masterPeakR *= 0.78f
                masterHoldL *= 0.85f
                masterHoldR *= 0.85f
                if (any) meterTick++
            }
            delay(33L)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(8.dp))
            .background(KoalaMixerBg)
            .border(1.dp, KoalaMixerBorder.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
            .testTag("mixer_view")
    ) {
        val isCompactWidth = maxWidth < 360.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Koala Top Readout Row: CPU: XX% + MIXER label
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CPU: ${cpuLoad.toInt().coerceIn(0, 99)}%",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = RetroTextPrimary,
                    modifier = Modifier.testTag("mixer_cpu_label")
                )

                Text(
                    text = if (isCompactWidth) "10×10 MIXER" else "MIXER 10 CH × 10 SLOTS • TAP CH TO ROUTE",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = KoalaCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Horizontal Scrollable 10 Channel Strips + Rightmost MAIN Strip
            @Suppress("UNUSED_VARIABLE")
            val mTick = meterTick
            @Suppress("UNUSED_VARIABLE")
            val fxTick = masterFxTick

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                for (chIdx in 0 until NativeEngine.NUM_MIXER_CHANNELS) {
                    val ch = channels.getOrNull(chIdx) ?: MixerChannelConfig(chIdx)
                    val routedPads = (0 until 16).filter { (pads[it]?.mixerChannel ?: -1) == chIdx }

                    KoalaChannelStrip(
                        channel = ch,
                        routedPads = routedPads,
                        peakL = channelPeaksL[chIdx],
                        peakR = channelPeaksR[chIdx],
                        holdL = channelHoldsL[chIdx],
                        holdR = channelHoldsR[chIdx],
                        onOpenRouting = { routingChannelIndex = chIdx },
                        onSlotClick = { slotIdx ->
                            val slot = ch.slots.getOrNull(slotIdx) ?: MixerSlotConfig(slotIdx)
                            if (slot.pluginType == 0) {
                                pluginPickerSlot = chIdx to slotIdx
                            } else {
                                openPopupSlot = chIdx to slotIdx
                            }
                        },
                        onVolumeDrag = { v -> NativeEngine.setMixerChannelVolume(chIdx, v) },
                        onVolumeCommit = { v ->
                            NativeEngine.setMixerChannelVolume(chIdx, v)
                            onUpdateChannel(chIdx) { it.copy(volume = v) }
                        },
                        onToggleMute = {
                            val next = !ch.mute
                            NativeEngine.setMixerChannelMute(chIdx, next)
                            onUpdateChannel(chIdx) { it.copy(mute = next) }
                        },
                        onToggleSolo = {
                            val next = !ch.solo
                            NativeEngine.setMixerChannelSolo(chIdx, next)
                            onUpdateChannel(chIdx) { it.copy(solo = next) }
                        }
                    )
                }

                // Rightmost MAIN Master Strip (Koala style)
                KoalaMainStrip(
                    masterVolume = masterVolume,
                    masterMuted = masterMuted,
                    peakL = masterPeakL,
                    peakR = masterPeakR,
                    holdL = masterHoldL,
                    holdR = masterHoldR,
                    onMasterVolumeDrag = onMasterVolumeDrag,
                    onMasterVolumeCommit = onMasterVolumeCommit,
                    onToggleMasterMute = onToggleMasterMute,
                    onToggleMasterFxBypass = { fx ->
                        val bypassedNow = NativeEngine.isEffectBypassed(fx.bypassParamId)
                        NativeEngine.setEffectBypass(fx.bypassParamId, !bypassedNow)
                        masterFxTick++
                    }
                )
            }
        }
    }

    // 1. Floating Pop-Up Window Host when tapping any loaded plugin slot
    openPopupSlot?.let { (chIdx, slotIdx) ->
        val ch = channels.getOrNull(chIdx) ?: MixerChannelConfig(chIdx)
        val slot = ch.slots.getOrNull(slotIdx) ?: MixerSlotConfig(slotIdx)
        if (slot.pluginType == 0) {
            openPopupSlot = null
        } else {
            MixerPluginPopup(
                channelIndex = chIdx,
                slotIndex = slotIdx,
                slot = slot,
                pads = pads,
                isEngineRunning = isEngineRunning,
                onToggleBypass = {
                    val nextByp = !slot.bypassed
                    NativeEngine.setMixerSlotBypass(chIdx, slotIdx, nextByp)
                    onUpdateChannel(chIdx) { curCh ->
                        val updated = curCh.slots.toMutableList()
                        if (slotIdx < updated.size) {
                            updated[slotIdx] = updated[slotIdx].copy(bypassed = nextByp)
                        }
                        curCh.copy(slots = updated)
                    }
                },
                onParamDrag = { pIdx, v ->
                    NativeEngine.setMixerSlotParam(chIdx, slotIdx, pIdx, v)
                },
                onParamCommit = { pIdx, v ->
                    NativeEngine.setMixerSlotParam(chIdx, slotIdx, pIdx, v)
                    onUpdateChannel(chIdx) { curCh ->
                        val updatedSlots = curCh.slots.toMutableList()
                        while (updatedSlots.size <= slotIdx) {
                            updatedSlots.add(MixerSlotConfig(updatedSlots.size))
                        }
                        val curSlot = updatedSlots[slotIdx]
                        val newParams = curSlot.params.toMutableList()
                        while (newParams.size < 6) newParams.add(0.5f)
                        newParams[pIdx] = v
                        updatedSlots[slotIdx] = curSlot.copy(params = newParams)
                        curCh.copy(slots = updatedSlots)
                    }
                },
                onResetParams = {
                    val plugin = MixerPluginId.fromId(slot.pluginType)
                    val defaults = plugin.params.map { it.defaultNorm }.toMutableList()
                    while (defaults.size < 6) defaults.add(0.5f)
                    defaults.forEachIndexed { idx, v ->
                        NativeEngine.setMixerSlotParam(chIdx, slotIdx, idx, v)
                    }
                    onUpdateChannel(chIdx) { curCh ->
                        val updatedSlots = curCh.slots.toMutableList()
                        if (slotIdx < updatedSlots.size) {
                            updatedSlots[slotIdx] = updatedSlots[slotIdx].copy(params = defaults)
                        }
                        curCh.copy(slots = updatedSlots)
                    }
                },
                onOpenSwapPicker = {
                    pluginPickerSlot = chIdx to slotIdx
                },
                onRemovePlugin = {
                    NativeEngine.setMixerSlotPlugin(chIdx, slotIdx, 0)
                    onUpdateChannel(chIdx) { curCh ->
                        val updatedSlots = curCh.slots.toMutableList()
                        while (updatedSlots.size <= slotIdx) {
                            updatedSlots.add(MixerSlotConfig(updatedSlots.size))
                        }
                        updatedSlots[slotIdx] = MixerSlotConfig(slotIndex = slotIdx)
                        curCh.copy(slots = updatedSlots)
                    }
                    openPopupSlot = null
                },
                onDismiss = { openPopupSlot = null }
            )
        }
    }

    // 2. Plugin Picker Dialog (Sidechain Duck & Mask + 10 other plugins)
    pluginPickerSlot?.let { (chIdx, slotIdx) ->
        val currentPluginId = channels.getOrNull(chIdx)?.slots?.getOrNull(slotIdx)?.pluginType ?: 0
        MixerPluginPickerDialog(
            channelIndex = chIdx,
            slotIndex = slotIdx,
            currentPluginId = currentPluginId,
            onSelectPlugin = { plugin ->
                NativeEngine.setMixerSlotPlugin(chIdx, slotIdx, plugin.id)
                onUpdateChannel(chIdx) { ch ->
                    val updatedSlots = ch.slots.toMutableList()
                    while (updatedSlots.size <= slotIdx) {
                        updatedSlots.add(MixerSlotConfig(updatedSlots.size))
                    }
                    val defaultParams = if (plugin == MixerPluginId.NONE) {
                        listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f)
                    } else {
                        plugin.params.map { it.defaultNorm }.toMutableList().apply {
                            while (size < 6) add(0.5f)
                        }
                    }
                    defaultParams.forEachIndexed { idx, pv ->
                        NativeEngine.setMixerSlotParam(chIdx, slotIdx, idx, pv)
                    }
                    updatedSlots[slotIdx] = MixerSlotConfig(
                        slotIndex = slotIdx,
                        pluginType = plugin.id,
                        bypassed = false,
                        params = defaultParams
                    )
                    ch.copy(slots = updatedSlots)
                }
                pluginPickerSlot = null
                // Koala workflow: selecting a plugin opens its floating window right away
                if (plugin != MixerPluginId.NONE) {
                    openPopupSlot = chIdx to slotIdx
                } else {
                    openPopupSlot = null
                }
            },
            onDismiss = { pluginPickerSlot = null }
        )
    }

    // 3. Channel Header Routing & Pan Pop-Up Dialog
    routingChannelIndex?.let { chIdx ->
        val ch = channels.getOrNull(chIdx) ?: MixerChannelConfig(chIdx)
        ChannelRoutingDialog(
            channel = ch,
            pads = pads,
            onAssignPadToChannel = onAssignPadToChannel,
            onPanChange = { v -> NativeEngine.setMixerChannelPan(chIdx, v) },
            onPanCommit = { v ->
                NativeEngine.setMixerChannelPan(chIdx, v)
                onUpdateChannel(chIdx) { it.copy(pan = v) }
            },
            onDismiss = { routingChannelIndex = null }
        )
    }
}

@Composable
private fun KoalaChannelStrip(
    channel: MixerChannelConfig,
    routedPads: List<Int>,
    peakL: Float,
    peakR: Float,
    holdL: Float,
    holdR: Float,
    onOpenRouting: () -> Unit,
    onSlotClick: (slotIdx: Int) -> Unit,
    onVolumeDrag: (Float) -> Unit,
    onVolumeCommit: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onToggleSolo: () -> Unit
) {
    val chIdx = channel.channelIndex

    Column(
        modifier = Modifier
            .width(108.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(6.dp))
            .background(KoalaMixerStripBg)
            .border(1.dp, KoalaMixerBorder, RoundedCornerShape(6.dp))
            .padding(3.dp)
            .testTag("mixer_channel_$chIdx"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        // Channel Header ("CH 1" .. "CH 10") - tap to route pads & pan
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(KoalaMixerSlotEmpty)
                .border(1.dp, KoalaMixerBorder.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                .clickable { onOpenRouting() }
                .padding(horizontal = 4.dp)
                .testTag("mixer_ch_header_$chIdx"),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "CH ${chIdx + 1}",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = Color.White,
                    maxLines = 1
                )
                Text(
                    text = if (routedPads.isEmpty()) "ROUTE PADS"
                    else routedPads.take(3).joinToString(",") { "P%02d".format(it + 1) } +
                        if (routedPads.size > 3) "+" else "",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 7.sp,
                    color = if (routedPads.isNotEmpty()) KoalaCyan else RetroTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Scrollable 10 Vertical Insert Plugin Slots (S1..S10, each >= 48dp touch height)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.46f)
                .clip(RoundedCornerShape(4.dp))
                .border(1.dp, KoalaMixerBorder.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                .verticalScroll(rememberScrollState())
        ) {
            for (slotIdx in 0 until NativeEngine.NUM_MIXER_SLOTS) {
                val slot = channel.slots.getOrNull(slotIdx) ?: MixerSlotConfig(slotIdx)
                val plugin = MixerPluginId.fromId(slot.pluginType)
                val isLoaded = plugin != MixerPluginId.NONE

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(
                            when {
                                !isLoaded -> KoalaMixerSlotEmpty
                                slot.bypassed -> KoalaCyan.copy(alpha = 0.25f)
                                else -> KoalaCyan
                            }
                        )
                        .clickable { onSlotClick(slotIdx) }
                        .padding(horizontal = 4.dp)
                        .testTag("mixer_slot_${chIdx}_$slotIdx"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isLoaded) plugin.shortName else "--",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isLoaded) 10.sp else 11.sp,
                        color = when {
                            !isLoaded -> RetroTextSecondary.copy(alpha = 0.65f)
                            slot.bypassed -> Color.White.copy(alpha = 0.55f)
                            else -> Color.White
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (slotIdx < NativeEngine.NUM_MIXER_SLOTS - 1) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(KoalaMixerBorder.copy(alpha = 0.5f))
                    )
                }
            }
        }

        // Fader + Dual Cyan Stereo VU Meter with dB scale
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.54f)
                .clip(RoundedCornerShape(4.dp))
                .background(KoalaMixerSlotEmpty.copy(alpha = 0.65f))
                .border(1.dp, KoalaMixerBorder.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                .padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            KoalaCoralVerticalFader(
                keyId = "ch_fader_$chIdx",
                initial = channel.volume,
                defaultValue = 1.0f,
                onDragValue = onVolumeDrag,
                onCommitValue = onVolumeCommit,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("mixer_fader_$chIdx")
            )

            KoalaStereoVuMeter(
                peakL = peakL,
                peakR = peakR,
                holdL = holdL,
                holdR = holdR,
                modifier = Modifier
                    .width(46.dp)
                    .fillMaxHeight()
            )
        }

        // Bottom M | S Buttons (50dp x 48dp touch targets)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (channel.mute) KoalaCoral else KoalaMixerSlotEmpty)
                    .border(
                        1.dp,
                        if (channel.mute) KoalaCoral else KoalaMixerBorder,
                        RoundedCornerShape(4.dp)
                    )
                    .clickable { onToggleMute() }
                    .testTag("mixer_mute_$chIdx"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "M",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = if (channel.mute) Color.White else KoalaCoral
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (channel.solo) KoalaCyan else KoalaMixerSlotEmpty)
                    .border(
                        1.dp,
                        if (channel.solo) KoalaCyan else KoalaMixerBorder,
                        RoundedCornerShape(4.dp)
                    )
                    .clickable { onToggleSolo() }
                    .testTag("mixer_solo_$chIdx"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "S",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = if (channel.solo) Color.Black else KoalaCyan
                )
            }
        }
    }
}

@Composable
private fun KoalaMainStrip(
    masterVolume: Float,
    masterMuted: Boolean,
    peakL: Float,
    peakR: Float,
    holdL: Float,
    holdR: Float,
    onMasterVolumeDrag: (Float) -> Unit,
    onMasterVolumeCommit: (Float) -> Unit,
    onToggleMasterMute: () -> Unit,
    onToggleMasterFxBypass: (MasterBusFxRef) -> Unit
) {
    Column(
        modifier = Modifier
            .width(108.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(6.dp))
            .background(KoalaMixerStripBg)
            .border(1.5.dp, KoalaCoral.copy(alpha = 0.75f), RoundedCornerShape(6.dp))
            .padding(3.dp)
            .testTag("mixer_main_strip"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        // MAIN Coral Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(KoalaMixerSlotEmpty)
                .border(1.dp, KoalaCoral.copy(alpha = 0.65f), RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "MAIN",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = KoalaCoral,
                    maxLines = 1
                )
                Text(
                    text = "MASTER BUS",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 7.sp,
                    color = RetroTextSecondary
                )
            }
        }

        // Scrollable 5 Master FX Quick Toggle Pills (Matching Koala MAIN strip)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.46f)
                .clip(RoundedCornerShape(4.dp))
                .border(1.dp, KoalaMixerBorder.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                .verticalScroll(rememberScrollState())
        ) {
            MASTER_BUS_FX.forEachIndexed { idx, fx ->
                val bypassed = NativeEngine.isEffectBypassed(fx.bypassParamId)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(if (bypassed) KoalaMixerSlotEmpty else KoalaCyan)
                        .clickable { onToggleMasterFxBypass(fx) }
                        .padding(horizontal = 4.dp)
                        .testTag("mixer_main_fx_$idx"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = fx.shortName,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (bypassed) RetroTextSecondary.copy(alpha = 0.65f) else Color.White,
                        maxLines = 1
                    )
                }
                if (idx < MASTER_BUS_FX.size - 1) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(KoalaMixerBorder.copy(alpha = 0.5f))
                    )
                }
            }
        }

        // Master Fader + Dual Cyan Stereo VU Meter
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.54f)
                .clip(RoundedCornerShape(4.dp))
                .background(KoalaMixerSlotEmpty.copy(alpha = 0.65f))
                .border(1.dp, KoalaMixerBorder.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                .padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            KoalaCoralVerticalFader(
                keyId = "main_master_fader",
                initial = masterVolume,
                defaultValue = 1.0f,
                onDragValue = onMasterVolumeDrag,
                onCommitValue = onMasterVolumeCommit,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("mixer_main_fader")
            )

            KoalaStereoVuMeter(
                peakL = peakL,
                peakR = peakR,
                holdL = holdL,
                holdR = holdR,
                modifier = Modifier
                    .width(46.dp)
                    .fillMaxHeight()
            )
        }

        // Bottom Full-Width M (Mute) Button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (masterMuted) KoalaCoral else KoalaMixerSlotEmpty)
                .border(
                    1.dp,
                    if (masterMuted) KoalaCoral else KoalaMixerBorder,
                    RoundedCornerShape(4.dp)
                )
                .clickable { onToggleMasterMute() }
                .testTag("mixer_main_mute"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "M",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = if (masterMuted) Color.White else KoalaCoral
            )
        }
    }
}

@Composable
private fun KoalaCoralVerticalFader(
    keyId: String,
    initial: Float,
    defaultValue: Float,
    onDragValue: (Float) -> Unit,
    onCommitValue: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var localValue by remember(keyId, initial) { mutableFloatStateOf(initial.coerceIn(0f, 1.25f)) }
    val dragHolder = remember(keyId) { floatArrayOf(localValue) }
    SideEffect { dragHolder[0] = localValue }

    val dbLabel = remember(localValue) {
        when {
            localValue <= 0.002f -> "-∞ dB"
            else -> {
                val db = 20f * log10(localValue)
                if (kotlin.math.abs(db) < 0.05f) "0.0 dB" else "%.1f dB".format(db)
            }
        }
    }

    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Color(0xFF150F33))
            .pointerInput(keyId) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    var curVal = dragHolder[0]
                    while (true) {
                        val evt = awaitPointerEvent()
                        val ch = evt.changes.firstOrNull { it.id == down.id } ?: break
                        if (ch.pressed) {
                            val dy = ch.positionChange().y
                            if (dy != 0f) {
                                ch.consume()
                                val deltaVal = (-dy / h) * 1.25f
                                val next = (curVal + deltaVal).coerceIn(0f, 1.25f)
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
            },
        contentAlignment = Alignment.Center
    ) {
        // Coral Solid Fill Bar from bottom up
        Canvas(modifier = Modifier.fillMaxSize()) {
            val norm = (localValue / 1.25f).coerceIn(0f, 1f)
            val fillH = size.height * norm
            if (fillH > 1f) {
                drawRect(
                    color = KoalaCoral,
                    topLeft = Offset(0f, size.height - fillH),
                    size = Size(size.width, fillH)
                )
            }
            // Top fader edge highlight line
            val edgeY = (size.height - fillH).coerceIn(1f, size.height - 1f)
            drawLine(
                color = Color.White.copy(alpha = 0.7f),
                start = Offset(0f, edgeY),
                end = Offset(size.width, edgeY),
                strokeWidth = 1.5.dp.toPx()
            )
        }

        // Rotated -90° white dB readout inside the fader bar (like Koala Sampler)
        Text(
            text = dbLabel,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = Color.White,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Int.MAX_VALUE))
                    layout(placeable.height, placeable.width) {
                        placeable.place(
                            x = (placeable.height - placeable.width) / 2,
                            y = (placeable.width - placeable.height) / 2
                        )
                    }
                }
                .graphicsLayer { rotationZ = -90f }
        )
    }
}

@Composable
private fun KoalaStereoVuMeter(
    peakL: Float,
    peakR: Float,
    holdL: Float,
    holdR: Float,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.padding(vertical = 2.dp, horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Dual Cyan L/R Bars + Peak-Hold Ticks
        Canvas(
            modifier = Modifier
                .width(18.dp)
                .fillMaxHeight()
        ) {
            val w = size.width
            val h = size.height
            val barW = ((w - 2.dp.toPx()) / 2f).coerceAtLeast(3f)

            fun drawBar(x: Float, level: Float, hold: Float) {
                val norm = level.coerceIn(0f, 1f)
                val barH = h * norm
                drawRect(
                    color = Color(0xFF150F33),
                    topLeft = Offset(x, 0f),
                    size = Size(barW, h)
                )
                if (barH > 1f) {
                    drawRect(
                        color = if (norm > 0.96f) KoalaCoral else KoalaCyan,
                        topLeft = Offset(x, h - barH),
                        size = Size(barW, barH)
                    )
                }
                val holdNorm = hold.coerceIn(0f, 1f)
                if (holdNorm > 0.02f) {
                    val hy = h - h * holdNorm
                    drawLine(
                        color = KoalaCyan,
                        start = Offset(x, hy),
                        end = Offset(x + barW, hy),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
            }

            drawBar(0f, peakL, holdL)
            drawBar(barW + 2.dp.toPx(), peakR, holdR)
        }

        // Koala dB Scale Ticks ("0", "12", "24", "36", "54")
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(vertical = 2.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End
        ) {
            listOf("0", "12", "24", "36", "54").forEach { tick ->
                Text(
                    text = tick,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.sp,
                    color = Color.White.copy(alpha = 0.65f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ChannelRoutingDialog(
    channel: MixerChannelConfig,
    pads: Map<Int, PadUiModel>,
    onAssignPadToChannel: (padIndex: Int, channelIndex: Int) -> Unit,
    onPanChange: (Float) -> Unit,
    onPanCommit: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val chIdx = channel.channelIndex

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RetroPanelBg,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "CH ${chIdx + 1} • PAD ROUTING",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = KoalaCyan
                    )
                    Text(
                        text = "Tap pads to route audio to CH ${chIdx + 1}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        color = RetroTextSecondary
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = RetroTextSecondary)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Channel Stereo Pan Knob
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CHANNEL PAN",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = RetroTextPrimary
                    )
                    ParamKnob(
                        paramId = -1,
                        label = "PAN",
                        valueRange = -1.0f..1.0f,
                        initial = channel.pan,
                        defaultValue = 0.0f,
                        displayFormatter = { v ->
                            when {
                                v < -0.05f -> "L${(-v * 100).toInt()}"
                                v > 0.05f -> "R${(v * 100).toInt()}"
                                else -> "C"
                            }
                        },
                        accentColor = KoalaCyan,
                        sizeDp = 42.dp,
                        onCustomChange = onPanChange,
                        onValueChangeFinished = onPanCommit
                    )
                }

                // 4x4 Grid of Pads P01..P16
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (r in 0 until 4) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (c in 0 until 4) {
                                val pIdx = r * 4 + c
                                val pad = pads[pIdx]
                                val curCh = pad?.mixerChannel ?: -1
                                val assignedHere = curCh == chIdx
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            when {
                                                assignedHere -> KoalaCyan
                                                curCh >= 0 -> KoalaCoral.copy(alpha = 0.25f)
                                                else -> RetroDarkBg
                                            }
                                        )
                                        .border(
                                            1.dp,
                                            when {
                                                assignedHere -> KoalaCyan
                                                curCh >= 0 -> KoalaCoral
                                                else -> RetroBorder
                                            },
                                            RoundedCornerShape(6.dp)
                                        )
                                        .clickable {
                                            val nextBus = if (assignedHere) -1 else chIdx
                                            onAssignPadToChannel(pIdx, nextBus)
                                        }
                                        .testTag("mixer_route_pad_$pIdx"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "P%02d".format(pIdx + 1),
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = if (assignedHere) Color.Black else RetroTextPrimary
                                        )
                                        Text(
                                            text = if (assignedHere) "CH${chIdx + 1}" else if (curCh >= 0) "CH${curCh + 1}" else "MAIN",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 7.sp,
                                            color = if (assignedHere) Color.Black else if (curCh >= 0) KoalaCoral else RetroTextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text("DONE", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = KoalaCyan)
            }
        }
    )
}

@Composable
private fun MixerPluginPickerDialog(
    channelIndex: Int,
    slotIndex: Int,
    currentPluginId: Int,
    onSelectPlugin: (MixerPluginId) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RetroPanelBg,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CH ${channelIndex + 1} • SLOT ${slotIndex + 1} PLUGINS",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = KoalaCyan
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = RetroTextSecondary)
                }
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .testTag("plugin_picker_list"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (currentPluginId != 0) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sizeIn(minHeight = 48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(RetroRecordRed.copy(alpha = 0.2f))
                                .border(1.dp, RetroRecordRed, RoundedCornerShape(6.dp))
                                .clickable { onSelectPlugin(MixerPluginId.NONE) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("plugin_pick_none"),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = "REMOVE PLUGIN (EMPTY SLOT)",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = RetroRecordRed
                            )
                        }
                    }
                }

                items(MixerPluginId.selectablePlugins) { plugin ->
                    val isCurrent = plugin.id == currentPluginId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minHeight = 48.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isCurrent) plugin.accentColor.copy(alpha = 0.25f) else RetroDarkBg)
                            .border(
                                1.dp,
                                if (isCurrent) plugin.accentColor else RetroBorder,
                                RoundedCornerShape(6.dp)
                            )
                            .clickable { onSelectPlugin(plugin) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("plugin_pick_${plugin.id}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                            Text(
                                text = plugin.title.uppercase(),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = plugin.accentColor
                            )
                            Text(
                                text = if (plugin == MixerPluginId.SIDECHAIN) {
                                    "DUCK • FREQ MASKING (CHILOREX STYLE)"
                                } else {
                                    plugin.params.joinToString(" • ") { it.name }
                                },
                                fontFamily = FontFamily.Monospace,
                                fontSize = 8.sp,
                                color = RetroTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (plugin == MixerPluginId.SIDECHAIN) KoalaCoral.copy(alpha = 0.2f)
                                    else plugin.accentColor.copy(alpha = 0.16f)
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (plugin == MixerPluginId.SIDECHAIN) "NEW" else plugin.category,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.sp,
                                color = if (plugin == MixerPluginId.SIDECHAIN) KoalaCoral else plugin.accentColor
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text("CANCEL", fontFamily = FontFamily.Monospace, color = KoalaCyan)
            }
        }
    )
}
