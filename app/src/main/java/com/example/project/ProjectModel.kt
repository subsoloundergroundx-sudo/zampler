package com.example.project

import com.example.PadMode

data class ProjectMetadata(
    val version: Int = 1,
    val name: String = "Untitled Project",
    val updatedAt: Long = System.currentTimeMillis(),
    val bpm: Float = 120.0f,
    val swing: Float = 0.0f,
    val patternLength: Int = 16,
    val masterVolume: Float = 0.95f
)

data class PadEqConfig(
    val enabled: Boolean = true,
    val lowFreq: Float = 100f,
    val lowGainDb: Float = 0f,
    val midFreq: Float = 1000f,
    val midGainDb: Float = 0f,
    val midQ: Float = 1.4f,
    val highFreq: Float = 6500f,
    val highGainDb: Float = 0f
)

data class PadProjectConfig(
    val padIndex: Int,
    val name: String,
    val isLoaded: Boolean = false,
    val isBuiltin: Boolean = false,
    val sampleFileName: String = "",
    val mode: PadMode = PadMode.ONE_SHOT,
    val pitchSemitones: Float = 0.0f,
    val gain: Float = 0.9f,
    val pan: Float = 0.0f,
    val attackMs: Float = 2.0f,
    val releaseMs: Float = 50.0f,
    val chokeGroup: Int = -1,
    val startFrame: Int = 0,
    val endFrame: Int = 0,
    val durationSec: Float = 0.0f,
    val mixerChannel: Int = -1, // -1 = MAIN, 0..9 = CH 1..CH 10
    val stretchEnabled: Boolean = false,
    val stretchBeats: Float = 16.0f,
    val eq: PadEqConfig = PadEqConfig()
)

data class MixerSlotConfig(
    val slotIndex: Int,
    val pluginType: Int = 0,
    val bypassed: Boolean = false,
    val params: List<Float> = listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f)
)

data class MixerChannelConfig(
    val channelIndex: Int,
    val volume: Float = 0.85f,
    val pan: Float = 0.0f,
    val mute: Boolean = false,
    val solo: Boolean = false,
    val slots: List<MixerSlotConfig> = emptyList()
)

data class FxPreset(
    val name: String,
    val category: String = "USER",
    val description: String = "",
    val params: Map<String, Float> = emptyMap()
)

data class SequenceNote(
    val padIndex: Int,
    val tick: Int,              // 0..127 (32nd-note grid: step16 * 2)
    val velocity: Float = 0.95f,
    val shift: Float = 0.0f,    // -0.50f (50% early) .. +0.75f (+70% FL-style late)
    val durationTicks: Int = 2  // 1..128 ticks (default 2 = one 16th step)
)

data class PatternSlotConfig(
    val index: Int,
    val lengthSteps: Int = 16,  // 8 (1/2 BAR), 16 (1 BAR), 32 (2 BARS), 64 (4 BARS)
    val notes: List<SequenceNote> = emptyList()
)

data class ProjectData(
    val metadata: ProjectMetadata,
    val pads: List<PadProjectConfig>,
    val fxParams: Map<Int, Float>,
    val patterns: Map<Int, List<Pair<Int, Float>>>, // padIndex -> list of (stepIndex, velocity)
    val mixerChannels: List<MixerChannelConfig> = emptyList(),
    val patternBank: List<PatternSlotConfig> = emptyList(),
    val activePatternIndex: Int = 0
)
