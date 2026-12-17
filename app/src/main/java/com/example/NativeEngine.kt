package com.example

import android.util.Log
import java.nio.ByteBuffer

enum class PadMode(val id: Int, val label: String) {
    ONE_SHOT(0, "ONE-SHOT"),
    GATE(1, "GATE"),
    LOOP(2, "LOOP");

    companion object {
        fun fromId(id: Int): PadMode = values().find { it.id == id } ?: ONE_SHOT
    }
}

object NativeEngine {
    private const val TAG = "NativeEngine"
    private var isLoaded = false

    // Global Parameter ID Constants matching C++ GlobalParamId enum
    const val PARAM_MASTER_GAIN = 0
    const val PARAM_FILTER_CUTOFF = 1
    const val PARAM_FILTER_RES = 2
    const val PARAM_MASTER_PITCH = 3
    const val PARAM_BITCRUSH = 4
    const val PARAM_DRIVE = 5
    const val PARAM_REVERB = 6
    const val PARAM_DELAY = 7
    const val PARAM_TEMPO = 8
    const val PARAM_SWING = 9

    // 1. Filter Effect (Andy Simper SVF)
    const val PARAM_FILTER_BYPASS = 10
    const val PARAM_FILTER_TYPE = 11 // 0.0 = Low-pass, 1.0 = High-pass
    const val PARAM_FILTER_WET = 12

    // 2. Bitcrush Effect (Quantization & Downsample)
    const val PARAM_CRUSH_BYPASS = 13
    const val PARAM_CRUSH_RATE = 14
    const val PARAM_CRUSH_WET = 15

    // 3. Delay Effect (Stereo Feedback Delay)
    const val PARAM_DELAY_BYPASS = 16
    const val PARAM_DELAY_FEEDBACK = 17
    const val PARAM_DELAY_WET = 18

    // 4. Reverb Effect (Schroeder-Moorer Freeverb Network)
    const val PARAM_REVERB_BYPASS = 19
    const val PARAM_REVERB_DAMP = 20
    const val PARAM_REVERB_WET = 21

    // 5. Dynamic Range Compressor
    const val PARAM_COMP_BYPASS = 22
    const val PARAM_COMP_THRESH = 23
    const val PARAM_COMP_RATIO = 24
    const val PARAM_COMP_ATTACK = 25
    const val PARAM_COMP_RELEASE = 26
    const val PARAM_COMP_MAKEUP = 27
    const val PARAM_COMP_WET = 28
    const val PARAM_TOUCH_VELOCITY = 29

    // Pad Parameter ID Constants matching C++ PadParamId enum
    const val PAD_PARAM_MODE = 10
    const val PAD_PARAM_PITCH = 11
    const val PAD_PARAM_GAIN = 12
    const val PAD_PARAM_PAN = 13
    const val PAD_PARAM_ATTACK = 14
    const val PAD_PARAM_RELEASE = 15
    const val PAD_PARAM_CHOKE = 16
    const val PAD_PARAM_START_FRAME = 17
    const val PAD_PARAM_END_FRAME = 18
    const val PAD_PARAM_MIXER_CH = 19
    const val PAD_PARAM_STRETCH_EN = 20
    const val PAD_PARAM_STRETCH_BEATS = 21
    const val PAD_PARAM_EQ_ENABLED = 22
    const val PAD_PARAM_EQ_LOW_FREQ = 23
    const val PAD_PARAM_EQ_LOW_GAIN = 24
    const val PAD_PARAM_EQ_MID_FREQ = 25
    const val PAD_PARAM_EQ_MID_GAIN = 26
    const val PAD_PARAM_EQ_MID_Q = 27
    const val PAD_PARAM_EQ_HIGH_FREQ = 28
    const val PAD_PARAM_EQ_HIGH_GAIN = 29

    const val NUM_MIXER_CHANNELS = 10
    const val NUM_MIXER_SLOTS = 10

    init {
        try {
            System.loadLibrary("padengine")
            isLoaded = true
            Log.i(TAG, "Native library 'padengine' loaded successfully.")
        } catch (e: UnsatisfiedLinkError) {
            Log.e(TAG, "Failed to load 'padengine'", e)
            isLoaded = false
        }
    }

    val isAvailable: Boolean
        get() = isLoaded

    // JNI external functions
    external fun ping(): String
    external fun initEngine(): Boolean
    external fun nativeStart(): Boolean
    external fun nativeStop()
    external fun nativeSetPreferredAudioConfig(sampleRate: Int, framesPerBurst: Int)
    external fun nativeRestartStream(sampleRate: Int, framesPerBurst: Int): Boolean
    external fun nativeTriggerPad(index: Int, velocity: Float): Boolean
    external fun nativeReleasePad(index: Int): Boolean
    external fun nativeSetParam(id: Int, value: Float): Boolean
    external fun nativeGetParam(id: Int): Float
    external fun nativeSetPadParam(padIndex: Int, paramId: Int, value: Float): Boolean
    external fun nativeLoadSample(padIndex: Int, byteBuffer: ByteBuffer, frames: Int, sampleRate: Int): Boolean
    external fun nativeClearPad(padIndex: Int): Boolean
    external fun nativeDrainFreeQueue()
    external fun nativeIsPadLoaded(padIndex: Int): Boolean
    external fun nativeGetPadFrames(padIndex: Int): Int
    external fun nativeStopAll(): Boolean
    external fun nativeGetLatencyMillis(): Float
    external fun nativeGetXRunCount(): Int
    external fun nativeGetCpuLoad(): Float
    external fun nativeGetPeakLevel(): Float
    external fun nativeIsRunning(): Boolean
    external fun nativeGetBufferSize(): Int
    external fun nativeGetSampleRate(): Int
    external fun nativeGetActiveVoiceCount(): Int
    external fun nativeGetPadMode(padIndex: Int): Int
    external fun nativeGetPadPitch(padIndex: Int): Float
    external fun nativeGetPadGain(padIndex: Int): Float
    external fun nativeGetPadPan(padIndex: Int): Float
    external fun nativeGetPadChoke(padIndex: Int): Int
    external fun nativeGetPadStartFrame(padIndex: Int): Int
    external fun nativeGetPadEndFrame(padIndex: Int): Int
    external fun nativeGetPadSampleRate(padIndex: Int): Int
    external fun nativeGetPadPlayhead(padIndex: Int): Float
    external fun nativeSetPadBounds(padIndex: Int, startFrame: Int, endFrame: Int): Boolean
    external fun nativeFindZeroCrossing(padIndex: Int, targetFrame: Int, searchRadius: Int): Int
    external fun nativeGetWaveformPeaks(padIndex: Int, numPoints: Int): FloatArray?
    external fun nativeNormalizeSample(padIndex: Int): Boolean
    external fun nativeReverseSample(padIndex: Int): Boolean
    external fun nativeFadeSample(padIndex: Int, isFadeIn: Boolean, fadeFrames: Int): Boolean
    external fun nativeSavePadToWav(padIndex: Int, filePath: String): Boolean
    external fun nativeSetPlaying(play: Boolean): Boolean
    external fun nativeIsPlaying(): Boolean
    external fun nativeSetRecording(rec: Boolean): Boolean
    external fun nativeIsRecording(): Boolean
    external fun nativeSetBpm(bpm: Float): Boolean
    external fun nativeGetBpm(): Float
    external fun nativeSetSwing(swing: Float): Boolean
    external fun nativeGetSwing(): Float
    external fun nativeSetPatternLength(length: Int): Boolean
    external fun nativeGetPatternLength(): Int
    external fun nativeGetCurrentStep(): Int
    external fun nativeSetMetronome(enable: Boolean)
    external fun nativeIsMetronomeEnabled(): Boolean
    external fun nativeSetStep(pad: Int, step: Int, active: Boolean, velocity: Float): Boolean
    external fun nativeSetStepExtended(pad: Int, tick: Int, active: Boolean, velocity: Float, shift: Float, durationTicks: Int): Boolean
    external fun nativeSetStepShift(pad: Int, tick: Int, shift: Float): Boolean
    external fun nativeGetStepActive(pad: Int, step: Int): Boolean
    external fun nativeGetStepVelocity(pad: Int, step: Int): Float
    external fun nativeGetStepShift(pad: Int, tick: Int): Float
    external fun nativeGetStepDurationTicks(pad: Int, tick: Int): Int
    external fun nativeGetPlayheadStepFloat(): Float
    external fun nativeApplyPatternSnapshot(
        lengthSteps: Int,
        pads: IntArray,
        ticks: IntArray,
        velocities: FloatArray,
        shifts: FloatArray,
        durationTicks: IntArray
    ): Boolean
    external fun nativeExportActiveNotesFlat(): FloatArray?
    external fun nativeClearPattern(): Boolean
    external fun nativeClearPadPattern(pad: Int): Boolean
    external fun nativeLoadPresetPattern(presetId: Int): Boolean
    external fun nativeGetPatternVersion(): Int

    // Per-Pad EQ, BPM Stretch & Mixer Bus JNI
    external fun nativeGetPadMixerChannel(padIndex: Int): Int
    external fun nativeIsPadStretchEnabled(padIndex: Int): Boolean
    external fun nativeGetPadStretchBeats(padIndex: Int): Float
    external fun nativeIsPadEqEnabled(padIndex: Int): Boolean
    external fun nativeGetPadEqParam(padIndex: Int, eqParamId: Int): Float

    // 10-Channel x 10-Slot Mixer JNI
    external fun nativeSetMixerChannelVolume(ch: Int, vol: Float): Boolean
    external fun nativeGetMixerChannelVolume(ch: Int): Float
    external fun nativeSetMixerChannelPan(ch: Int, pan: Float): Boolean
    external fun nativeGetMixerChannelPan(ch: Int): Float
    external fun nativeSetMixerChannelMute(ch: Int, mute: Boolean): Boolean
    external fun nativeGetMixerChannelMute(ch: Int): Boolean
    external fun nativeSetMixerChannelSolo(ch: Int, solo: Boolean): Boolean
    external fun nativeGetMixerChannelSolo(ch: Int): Boolean
    external fun nativeGetMixerChannelPeak(ch: Int): Float
    external fun nativeGetMixerChannelPeakL(ch: Int): Float
    external fun nativeGetMixerChannelPeakR(ch: Int): Float
    external fun nativeGetMasterPeakL(): Float
    external fun nativeGetMasterPeakR(): Float
    external fun nativeSetMixerSlotPlugin(ch: Int, slot: Int, pluginType: Int): Boolean
    external fun nativeGetMixerSlotPlugin(ch: Int, slot: Int): Int
    external fun nativeSetMixerSlotBypass(ch: Int, slot: Int, bypassed: Boolean): Boolean
    external fun nativeGetMixerSlotBypass(ch: Int, slot: Int): Boolean
    external fun nativeSetMixerSlotParam(ch: Int, slot: Int, paramIdx: Int, normValue: Float): Boolean
    external fun nativeGetMixerSlotParam(ch: Int, slot: Int, paramIdx: Int): Float
    external fun nativeGetMixerSlotMeters(ch: Int, slot: Int): FloatArray?
    external fun nativeGetSpectrum(bins: Int): FloatArray?

    /** Live FFT spectrum of the master output, log-spaced bins in dBFS (about -120..0). */
    fun getSpectrum(bins: Int): FloatArray =
        if (isLoaded) (nativeGetSpectrum(bins) ?: FloatArray(bins) { -120f }) else FloatArray(bins) { -120f }

    @Volatile
    private var fixedVelocity: Float = 1.0f

    fun setFixedVelocity(velocity: Float) {
        val clamped = velocity.coerceIn(0.1f, 1.0f)
        fixedVelocity = clamped
        if (isLoaded) nativeSetParam(PARAM_TOUCH_VELOCITY, clamped)
    }

    fun getFixedVelocity(): Float = fixedVelocity

    fun setAudioDefaults(sampleRate: Int, framesPerBurst: Int) {
        if (isLoaded) nativeSetPreferredAudioConfig(sampleRate, framesPerBurst)
    }

    fun restartStream(sampleRate: Int, framesPerBurst: Int): Boolean {
        return if (isLoaded) nativeRestartStream(sampleRate, framesPerBurst) else false
    }

    // Safe wrappers that guard against missing native libs
    fun start(): Boolean {
        return if (isLoaded) {
            initEngine()
            nativeStart()
        } else false
    }

    fun stop() {
        if (isLoaded) nativeStop()
    }

    fun triggerPad(index: Int, velocity: Float = 1.0f): Boolean {
        return if (isLoaded) nativeTriggerPad(index, velocity) else false
    }

    fun releasePad(index: Int): Boolean {
        return if (isLoaded) nativeReleasePad(index) else false
    }

    fun setParam(id: Int, value: Float): Boolean {
        return if (isLoaded) nativeSetParam(id, value) else false
    }

    fun getParam(id: Int): Float {
        return if (isLoaded) nativeGetParam(id) else 0.0f
    }

    fun setEffectBypass(bypassParamId: Int, bypassed: Boolean): Boolean {
        return setParam(bypassParamId, if (bypassed) 1.0f else 0.0f)
    }

    fun isEffectBypassed(bypassParamId: Int): Boolean {
        return getParam(bypassParamId) > 0.5f
    }

    fun loadSample(padIndex: Int, byteBuffer: ByteBuffer, frames: Int, sampleRate: Int): Boolean {
        return if (isLoaded) nativeLoadSample(padIndex, byteBuffer, frames, sampleRate) else false
    }

    fun clearPad(padIndex: Int): Boolean {
        return if (isLoaded) nativeClearPad(padIndex) else false
    }

    fun isPadLoaded(padIndex: Int): Boolean {
        return if (isLoaded) nativeIsPadLoaded(padIndex) else false
    }

    fun getPadFrames(padIndex: Int): Int {
        return if (isLoaded) nativeGetPadFrames(padIndex) else 0
    }

    fun drainFreeQueue() {
        if (isLoaded) nativeDrainFreeQueue()
    }

    fun setMasterGain(gain: Float): Boolean {
        return setParam(PARAM_MASTER_GAIN, gain)
    }

    fun setPadParam(padIndex: Int, paramId: Int, value: Float): Boolean {
        return if (isLoaded) nativeSetPadParam(padIndex, paramId, value) else false
    }

    fun setPadMode(padIndex: Int, mode: PadMode): Boolean {
        return setPadParam(padIndex, PAD_PARAM_MODE, mode.id.toFloat())
    }

    fun setPadPitch(padIndex: Int, semitones: Float): Boolean {
        return setPadParam(padIndex, PAD_PARAM_PITCH, semitones)
    }

    fun setPadGain(padIndex: Int, gain: Float): Boolean {
        return setPadParam(padIndex, PAD_PARAM_GAIN, gain)
    }

    fun setPadPan(padIndex: Int, pan: Float): Boolean {
        return setPadParam(padIndex, PAD_PARAM_PAN, pan)
    }

    fun setPadAttack(padIndex: Int, attackMs: Float): Boolean {
        return setPadParam(padIndex, PAD_PARAM_ATTACK, attackMs)
    }

    fun setPadRelease(padIndex: Int, releaseMs: Float): Boolean {
        return setPadParam(padIndex, PAD_PARAM_RELEASE, releaseMs)
    }

    fun setPadChoke(padIndex: Int, chokeGroup: Int): Boolean {
        return setPadParam(padIndex, PAD_PARAM_CHOKE, chokeGroup.toFloat())
    }

    fun setPadMixerChannel(padIndex: Int, channel: Int): Boolean {
        return setPadParam(padIndex, PAD_PARAM_MIXER_CH, channel.toFloat())
    }

    fun setPadStretchEnabled(padIndex: Int, enabled: Boolean): Boolean {
        return setPadParam(padIndex, PAD_PARAM_STRETCH_EN, if (enabled) 1.0f else 0.0f)
    }

    fun setPadStretchBeats(padIndex: Int, beats: Float): Boolean {
        return setPadParam(padIndex, PAD_PARAM_STRETCH_BEATS, beats)
    }

    fun setPadEqEnabled(padIndex: Int, enabled: Boolean): Boolean {
        return setPadParam(padIndex, PAD_PARAM_EQ_ENABLED, if (enabled) 1.0f else 0.0f)
    }

    fun setPadEqLow(padIndex: Int, freqHz: Float, gainDb: Float): Boolean {
        val f = setPadParam(padIndex, PAD_PARAM_EQ_LOW_FREQ, freqHz)
        val g = setPadParam(padIndex, PAD_PARAM_EQ_LOW_GAIN, gainDb)
        return f && g
    }

    fun setPadEqMid(padIndex: Int, freqHz: Float, gainDb: Float, q: Float): Boolean {
        val f = setPadParam(padIndex, PAD_PARAM_EQ_MID_FREQ, freqHz)
        val g = setPadParam(padIndex, PAD_PARAM_EQ_MID_GAIN, gainDb)
        val qOk = setPadParam(padIndex, PAD_PARAM_EQ_MID_Q, q)
        return f && g && qOk
    }

    fun setPadEqHigh(padIndex: Int, freqHz: Float, gainDb: Float): Boolean {
        val f = setPadParam(padIndex, PAD_PARAM_EQ_HIGH_FREQ, freqHz)
        val g = setPadParam(padIndex, PAD_PARAM_EQ_HIGH_GAIN, gainDb)
        return f && g
    }

    fun resetPadEq(padIndex: Int): Boolean {
        val e = setPadEqEnabled(padIndex, true)
        val l = setPadEqLow(padIndex, 100f, 0f)
        val m = setPadEqMid(padIndex, 1000f, 0f, 1.4f)
        val h = setPadEqHigh(padIndex, 6500f, 0f)
        return e && l && m && h
    }

    fun getPadMixerChannel(padIndex: Int): Int = if (isLoaded) nativeGetPadMixerChannel(padIndex) else -1
    fun isPadStretchEnabled(padIndex: Int): Boolean = if (isLoaded) nativeIsPadStretchEnabled(padIndex) else false
    fun getPadStretchBeats(padIndex: Int): Float = if (isLoaded) nativeGetPadStretchBeats(padIndex) else 16.0f
    fun isPadEqEnabled(padIndex: Int): Boolean = if (isLoaded) nativeIsPadEqEnabled(padIndex) else true
    fun getPadEqParam(padIndex: Int, eqParamId: Int): Float = if (isLoaded) nativeGetPadEqParam(padIndex, eqParamId) else 0.0f

    // 10-Channel Mixer & 10 Plugin Slots
    fun setMixerChannelVolume(ch: Int, vol: Float): Boolean = if (isLoaded) nativeSetMixerChannelVolume(ch, vol) else false
    fun getMixerChannelVolume(ch: Int): Float = if (isLoaded) nativeGetMixerChannelVolume(ch) else 0.85f
    fun setMixerChannelPan(ch: Int, pan: Float): Boolean = if (isLoaded) nativeSetMixerChannelPan(ch, pan) else false
    fun getMixerChannelPan(ch: Int): Float = if (isLoaded) nativeGetMixerChannelPan(ch) else 0.0f
    fun setMixerChannelMute(ch: Int, mute: Boolean): Boolean = if (isLoaded) nativeSetMixerChannelMute(ch, mute) else false
    fun getMixerChannelMute(ch: Int): Boolean = if (isLoaded) nativeGetMixerChannelMute(ch) else false
    fun setMixerChannelSolo(ch: Int, solo: Boolean): Boolean = if (isLoaded) nativeSetMixerChannelSolo(ch, solo) else false
    fun getMixerChannelSolo(ch: Int): Boolean = if (isLoaded) nativeGetMixerChannelSolo(ch) else false
    fun getMixerChannelPeak(ch: Int): Float = if (isLoaded) nativeGetMixerChannelPeak(ch) else 0.0f
    fun getMixerChannelPeakL(ch: Int): Float = if (isLoaded) nativeGetMixerChannelPeakL(ch) else 0.0f
    fun getMixerChannelPeakR(ch: Int): Float = if (isLoaded) nativeGetMixerChannelPeakR(ch) else 0.0f
    fun getMasterPeakL(): Float = if (isLoaded) nativeGetMasterPeakL() else 0.0f
    fun getMasterPeakR(): Float = if (isLoaded) nativeGetMasterPeakR() else 0.0f

    fun setMixerSlotPlugin(ch: Int, slot: Int, pluginType: Int): Boolean =
        if (isLoaded) nativeSetMixerSlotPlugin(ch, slot, pluginType) else false
    fun getMixerSlotPlugin(ch: Int, slot: Int): Int =
        if (isLoaded) nativeGetMixerSlotPlugin(ch, slot) else 0
    fun setMixerSlotBypass(ch: Int, slot: Int, bypassed: Boolean): Boolean =
        if (isLoaded) nativeSetMixerSlotBypass(ch, slot, bypassed) else false
    fun getMixerSlotBypass(ch: Int, slot: Int): Boolean =
        if (isLoaded) nativeGetMixerSlotBypass(ch, slot) else false
    fun setMixerSlotParam(ch: Int, slot: Int, paramIdx: Int, normValue: Float): Boolean =
        if (isLoaded) nativeSetMixerSlotParam(ch, slot, paramIdx, normValue) else false
    fun getMixerSlotParam(ch: Int, slot: Int, paramIdx: Int): Float =
        if (isLoaded) nativeGetMixerSlotParam(ch, slot, paramIdx) else 0.5f
    fun getMixerSlotMeters(ch: Int, slot: Int): FloatArray =
        if (isLoaded) (nativeGetMixerSlotMeters(ch, slot) ?: FloatArray(5)) else FloatArray(5)

    fun stopAll(): Boolean {
        return if (isLoaded) nativeStopAll() else false
    }

    fun getLatencyMillis(): Float = if (isLoaded) nativeGetLatencyMillis() else 0.0f
    fun getXRunCount(): Int = if (isLoaded) nativeGetXRunCount() else 0
    fun getCpuLoad(): Float = if (isLoaded) nativeGetCpuLoad() else 0.0f
    fun getPeakLevel(): Float = if (isLoaded) nativeGetPeakLevel() else 0.0f
    fun isRunning(): Boolean = if (isLoaded) nativeIsRunning() else false
    fun getBufferSize(): Int = if (isLoaded) nativeGetBufferSize() else 0
    fun getSampleRate(): Int = if (isLoaded) nativeGetSampleRate() else 48000
    fun getActiveVoiceCount(): Int = if (isLoaded) nativeGetActiveVoiceCount() else 0
    fun getPadMode(padIndex: Int): PadMode = if (isLoaded) PadMode.fromId(nativeGetPadMode(padIndex)) else PadMode.ONE_SHOT
    fun getPadPitch(padIndex: Int): Float = if (isLoaded) nativeGetPadPitch(padIndex) else 0.0f
    fun getPadGain(padIndex: Int): Float = if (isLoaded) nativeGetPadGain(padIndex) else 0.9f
    fun getPadPan(padIndex: Int): Float = if (isLoaded) nativeGetPadPan(padIndex) else 0.0f
    fun getPadChoke(padIndex: Int): Int = if (isLoaded) nativeGetPadChoke(padIndex) else -1
    fun getPadStartFrame(padIndex: Int): Int = if (isLoaded) nativeGetPadStartFrame(padIndex) else 0
    fun getPadEndFrame(padIndex: Int): Int = if (isLoaded) nativeGetPadEndFrame(padIndex) else 0
    fun getPadSampleRate(padIndex: Int): Int = if (isLoaded) nativeGetPadSampleRate(padIndex) else 48000
    fun getPadPlayhead(padIndex: Int): Float = if (isLoaded) nativeGetPadPlayhead(padIndex) else -1.0f
    fun setPadBounds(padIndex: Int, startFrame: Int, endFrame: Int): Boolean =
        if (isLoaded) nativeSetPadBounds(padIndex, startFrame, endFrame) else false
    fun findZeroCrossing(padIndex: Int, targetFrame: Int, searchRadius: Int = 400): Int =
        if (isLoaded) nativeFindZeroCrossing(padIndex, targetFrame, searchRadius) else targetFrame
    fun getWaveformPeaks(padIndex: Int, numPoints: Int = 2000): FloatArray? =
        if (isLoaded) nativeGetWaveformPeaks(padIndex, numPoints) else null
    fun normalizeSample(padIndex: Int): Boolean = if (isLoaded) nativeNormalizeSample(padIndex) else false
    fun reverseSample(padIndex: Int): Boolean = if (isLoaded) nativeReverseSample(padIndex) else false
    fun fadeSample(padIndex: Int, isFadeIn: Boolean, fadeFrames: Int = 2400): Boolean =
        if (isLoaded) nativeFadeSample(padIndex, isFadeIn, fadeFrames) else false
    fun savePadToWav(padIndex: Int, filePath: String): Boolean =
        if (isLoaded) nativeSavePadToWav(padIndex, filePath) else false

    // Sequencer & Live Record Controls
    fun setPlaying(play: Boolean): Boolean = if (isLoaded) nativeSetPlaying(play) else false
    fun isPlaying(): Boolean = if (isLoaded) nativeIsPlaying() else false
    fun setRecording(rec: Boolean): Boolean = if (isLoaded) nativeSetRecording(rec) else false
    fun isRecording(): Boolean = if (isLoaded) nativeIsRecording() else false
    fun setBpm(bpm: Float): Boolean = if (isLoaded) nativeSetBpm(bpm) else false
    fun getBpm(): Float = if (isLoaded) nativeGetBpm() else 120.0f
    fun setSwing(swing: Float): Boolean = if (isLoaded) nativeSetSwing(swing) else false
    fun getSwing(): Float = if (isLoaded) nativeGetSwing() else 0.0f
    fun setPatternLength(length: Int): Boolean = if (isLoaded) nativeSetPatternLength(length) else false
    fun getPatternLength(): Int = if (isLoaded) nativeGetPatternLength() else 16
    fun getCurrentStep(): Int = if (isLoaded) nativeGetCurrentStep() else 0
    fun setMetronome(enable: Boolean) { if (isLoaded) nativeSetMetronome(enable) }
    fun isMetronomeEnabled(): Boolean = if (isLoaded) nativeIsMetronomeEnabled() else false
    fun setStep(pad: Int, step: Int, active: Boolean, velocity: Float = 1.0f): Boolean =
        if (isLoaded) nativeSetStep(pad, step, active, velocity) else false
    fun setStepExtended(
        pad: Int,
        tick: Int,
        active: Boolean,
        velocity: Float = 1.0f,
        shift: Float = 0.0f,
        durationTicks: Int = 2
    ): Boolean = if (isLoaded) nativeSetStepExtended(pad, tick, active, velocity, shift, durationTicks) else false
    fun setStepShift(pad: Int, tick: Int, shift: Float): Boolean =
        if (isLoaded) nativeSetStepShift(pad, tick, shift) else false
    fun getStepActive(pad: Int, step: Int): Boolean = if (isLoaded) nativeGetStepActive(pad, step) else false
    fun getStepVelocity(pad: Int, step: Int): Float = if (isLoaded) nativeGetStepVelocity(pad, step) else 1.0f
    fun getStepShift(pad: Int, tick: Int): Float = if (isLoaded) nativeGetStepShift(pad, tick) else 0.0f
    fun getStepDurationTicks(pad: Int, tick: Int): Int = if (isLoaded) nativeGetStepDurationTicks(pad, tick) else 2
    fun getPlayheadStepFloat(): Float = if (isLoaded) nativeGetPlayheadStepFloat() else 0.0f
    fun applyPatternSnapshot(
        lengthSteps: Int,
        pads: IntArray,
        ticks: IntArray,
        velocities: FloatArray,
        shifts: FloatArray,
        durationTicks: IntArray
    ): Boolean = if (isLoaded) {
        nativeApplyPatternSnapshot(lengthSteps, pads, ticks, velocities, shifts, durationTicks)
    } else false
    fun exportActiveNotesFlat(): FloatArray =
        if (isLoaded) (nativeExportActiveNotesFlat() ?: FloatArray(0)) else FloatArray(0)
    fun clearPattern(): Boolean = if (isLoaded) nativeClearPattern() else false
    fun clearPadPattern(pad: Int): Boolean = if (isLoaded) nativeClearPadPattern(pad) else false
    fun loadPresetPattern(presetId: Int): Boolean = if (isLoaded) nativeLoadPresetPattern(presetId) else false
    fun getPatternVersion(): Int = if (isLoaded) nativeGetPatternVersion() else 0

    // Pattern Snapshot JSON Export / Import (Pure Kotlin, preserves shift & duration)
    fun exportPatternJson(): String {
        val root = org.json.JSONObject()
        root.put("version", 2)
        root.put("bpm", getBpm().toDouble())
        root.put("swing", getSwing().toDouble())
        val length = getPatternLength()
        root.put("patternLength", length)

        val flat = exportActiveNotesFlat()
        val tracksArray = org.json.JSONArray()
        for (pad in 0 until 16) {
            val padObj = org.json.JSONObject()
            padObj.put("padIndex", pad)
            val stepsArray = org.json.JSONArray()
            var idx = 0
            while (idx + 4 < flat.size) {
                if (flat[idx].toInt() == pad) {
                    val tick = flat[idx + 1].toInt()
                    val vel = flat[idx + 2]
                    val sh = flat[idx + 3]
                    val dur = flat[idx + 4].toInt()
                    val stepObj = org.json.JSONObject()
                    stepObj.put("step", tick / 2)
                    stepObj.put("tick", tick)
                    stepObj.put("velocity", vel.toDouble())
                    stepObj.put("shift", sh.toDouble())
                    stepObj.put("durationTicks", dur)
                    stepsArray.put(stepObj)
                }
                idx += 5
            }
            padObj.put("steps", stepsArray)
            tracksArray.put(padObj)
        }
        root.put("tracks", tracksArray)
        return root.toString(2)
    }

    fun importPatternJson(jsonStr: String): Boolean {
        return try {
            val root = org.json.JSONObject(jsonStr)
            val bpm = root.optDouble("bpm", 120.0).toFloat()
            val swing = root.optDouble("swing", 0.0).toFloat()
            val length = root.optInt("patternLength", 16)

            setBpm(bpm)
            setSwing(swing)
            setPatternLength(length)
            clearPattern()

            val tracksArray = root.optJSONArray("tracks") ?: return true
            for (t in 0 until tracksArray.length()) {
                val padObj = tracksArray.getJSONObject(t)
                val padIndex = padObj.getInt("padIndex")
                val stepsArray = padObj.optJSONArray("steps") ?: continue
                for (s in 0 until stepsArray.length()) {
                    val stepObj = stepsArray.getJSONObject(s)
                    val tick = if (stepObj.has("tick")) stepObj.getInt("tick") else stepObj.getInt("step") * 2
                    val vel = stepObj.optDouble("velocity", 1.0).toFloat()
                    val sh = stepObj.optDouble("shift", 0.0).toFloat()
                    val dur = stepObj.optInt("durationTicks", 2)
                    setStepExtended(padIndex, tick, true, vel, sh, dur)
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to import pattern JSON", e)
            false
        }
    }
}
