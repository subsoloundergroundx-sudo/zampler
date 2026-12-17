#include "engine.h"
#include <chrono>
#include <cstring>
#include <thread>
#include <algorithm>
#include <random>

AudioEngine::AudioEngine() {
    initBuiltinSamples();

    // Default Pad Configurations
    // Pads 0..3 preloaded with classic rhythm kit (Kick, Snare, Closed Hat, Open Hat)
    // Other pads (4..15) start as clean empty slots ready for audio import
    for (size_t i = 0; i < NUM_PADS; ++i) {
        padConfigs_[i].sampleId = static_cast<int32_t>(i);
        padConfigs_[i].startFrame = 0;
        padConfigs_[i].gain = 0.9f;
        padConfigs_[i].pan = 0.0f;
        padConfigs_[i].pitchSemitones = 0.0f;
        padConfigs_[i].attackMs = 2.0f;   // Minimum 2 ms to prevent clicks
        padConfigs_[i].releaseMs = 50.0f; // Minimum 2 ms
        padConfigs_[i].chokeGroup = -1;  // Default: no choke
        padConfigs_[i].mode = PlayMode::OneShot;

        if (i < 4) {
            padSamples_[i] = &builtinSamples_[i];
            padConfigs_[i].endFrame = builtinSamples_[i].frames;
        } else {
            padSamples_[i] = nullptr;
            padConfigs_[i].endFrame = 0;
        }
        padPlayhead_[i].store(-1.0f, std::memory_order_relaxed);
    }

    // Classic Choke Group: Closed Hat (Pad 2) & Open Hat (Pad 3)
    padConfigs_[2].chokeGroup = 1;
    padConfigs_[3].chokeGroup = 1;

    // Initialize atomic parameter array and smoothed current values
    for (size_t p = 0; p < MAX_PARAMS; ++p) {
        params_[p].store(0.0f, std::memory_order_relaxed);
        currentParams_[p] = 0.0f;
    }

    // Global parameters defaults
    params_[PARAM_MASTER_GAIN].store(0.95f, std::memory_order_relaxed);
    currentParams_[PARAM_MASTER_GAIN] = 0.95f;
    params_[PARAM_MASTER_PITCH].store(0.0f, std::memory_order_relaxed);
    currentParams_[PARAM_MASTER_PITCH] = 0.0f;
    params_[PARAM_DRIVE].store(1.0f, std::memory_order_relaxed);
    currentParams_[PARAM_DRIVE] = 1.0f;
    params_[PARAM_TEMPO].store(120.0f, std::memory_order_relaxed);
    currentParams_[PARAM_TEMPO] = 120.0f;
    params_[PARAM_SWING].store(0.0f, std::memory_order_relaxed);
    currentParams_[PARAM_SWING] = 0.0f;

    // 1. Filter DSP defaults
    params_[PARAM_FILTER_CUTOFF].store(20000.0f, std::memory_order_relaxed);
    currentParams_[PARAM_FILTER_CUTOFF] = 20000.0f;
    params_[PARAM_FILTER_RES].store(0.0f, std::memory_order_relaxed);
    currentParams_[PARAM_FILTER_RES] = 0.0f;
    params_[PARAM_FILTER_BYPASS].store(1.0f, std::memory_order_relaxed); // 1.0 = Bypassed
    currentParams_[PARAM_FILTER_BYPASS] = 1.0f;
    params_[PARAM_FILTER_TYPE].store(0.0f, std::memory_order_relaxed);   // 0 = LP, 1 = HP
    currentParams_[PARAM_FILTER_TYPE] = 0.0f;
    params_[PARAM_FILTER_WET].store(1.0f, std::memory_order_relaxed);
    currentParams_[PARAM_FILTER_WET] = 1.0f;

    // 2. Bitcrush DSP defaults
    params_[PARAM_BITCRUSH].store(0.0f, std::memory_order_relaxed);
    currentParams_[PARAM_BITCRUSH] = 0.0f;
    params_[PARAM_CRUSH_BYPASS].store(1.0f, std::memory_order_relaxed);
    currentParams_[PARAM_CRUSH_BYPASS] = 1.0f;
    params_[PARAM_CRUSH_RATE].store(1.0f, std::memory_order_relaxed);
    currentParams_[PARAM_CRUSH_RATE] = 1.0f;
    params_[PARAM_CRUSH_WET].store(1.0f, std::memory_order_relaxed);
    currentParams_[PARAM_CRUSH_WET] = 1.0f;

    // 3. Delay DSP defaults
    params_[PARAM_DELAY].store(0.25f, std::memory_order_relaxed); // 250ms
    currentParams_[PARAM_DELAY] = 0.25f;
    params_[PARAM_DELAY_BYPASS].store(1.0f, std::memory_order_relaxed);
    currentParams_[PARAM_DELAY_BYPASS] = 1.0f;
    params_[PARAM_DELAY_FEEDBACK].store(0.35f, std::memory_order_relaxed);
    currentParams_[PARAM_DELAY_FEEDBACK] = 0.35f;
    params_[PARAM_DELAY_WET].store(0.4f, std::memory_order_relaxed);
    currentParams_[PARAM_DELAY_WET] = 0.4f;

    // 4. Reverb DSP defaults
    params_[PARAM_REVERB].store(0.5f, std::memory_order_relaxed); // Room Size
    currentParams_[PARAM_REVERB] = 0.5f;
    params_[PARAM_REVERB_BYPASS].store(1.0f, std::memory_order_relaxed);
    currentParams_[PARAM_REVERB_BYPASS] = 1.0f;
    params_[PARAM_REVERB_DAMP].store(0.5f, std::memory_order_relaxed);
    currentParams_[PARAM_REVERB_DAMP] = 0.5f;
    params_[PARAM_REVERB_WET].store(0.35f, std::memory_order_relaxed);
    currentParams_[PARAM_REVERB_WET] = 0.35f;

    // 5. Compressor DSP defaults
    params_[PARAM_COMP_BYPASS].store(1.0f, std::memory_order_relaxed);
    currentParams_[PARAM_COMP_BYPASS] = 1.0f;
    params_[PARAM_COMP_THRESH].store(-12.0f, std::memory_order_relaxed);
    currentParams_[PARAM_COMP_THRESH] = -12.0f;
    params_[PARAM_COMP_RATIO].store(4.0f, std::memory_order_relaxed);
    currentParams_[PARAM_COMP_RATIO] = 4.0f;
    params_[PARAM_COMP_ATTACK].store(10.0f, std::memory_order_relaxed);
    currentParams_[PARAM_COMP_ATTACK] = 10.0f;
    params_[PARAM_COMP_RELEASE].store(100.0f, std::memory_order_relaxed);
    currentParams_[PARAM_COMP_RELEASE] = 100.0f;
    params_[PARAM_COMP_MAKEUP].store(0.0f, std::memory_order_relaxed);
    currentParams_[PARAM_COMP_MAKEUP] = 0.0f;
    params_[PARAM_COMP_WET].store(1.0f, std::memory_order_relaxed);
    currentParams_[PARAM_COMP_WET] = 1.0f;
    params_[PARAM_TOUCH_VELOCITY].store(1.0f, std::memory_order_relaxed);
    currentParams_[PARAM_TOUCH_VELOCITY] = 1.0f;

    // Initialize DSP Modules
    filterFx_.reset();
    crushFx_.reset();
    delayFx_.init();
    reverbFx_.init(48000.0f);
    compFx_.reset();

    for (size_t i = 0; i < NUM_PADS; ++i) {
        padEqDsps_[i].reset();
    }
    for (size_t c = 0; c < NUM_MIXER_CHANNELS; ++c) {
        mixerChannels_[c].init();
    }
    for (size_t i = 0; i < MAX_CHAN_DELAY_POOL; ++i) {
        delayPool_[i].init();
        delayPoolUsed_[i] = false;
    }
    for (size_t i = 0; i < MAX_CHAN_REVERB_POOL; ++i) {
        reverbPool_[i].init(48000.0f);
        reverbPoolUsed_[i] = false;
    }
    for (size_t i = 0; i < MAX_CHAN_CHORUS_POOL; ++i) {
        chorusPool_[i].init();
        chorusPoolUsed_[i] = false;
    }
    for (size_t i = 0; i < MAX_CHAN_SIDECHAIN_POOL; ++i) {
        sidechainPool_[i].init();
        sidechainPoolUsed_[i] = false;
    }

    initDefaultPattern();
    preTouchMemory();
}

AudioEngine::~AudioEngine() {
    shuttingDown_.store(true, std::memory_order_release);
    stop();
    drainFreeQueue();
    drainRetiredPoolQueue();
    freeBuiltinSamples();

    // Clean up any remaining imported sample pointers
    for (size_t i = 0; i < NUM_PADS; ++i) {
        if (padSamples_[i] && !padSamples_[i]->isBuiltin) {
            delete[] padSamples_[i]->left;
            delete[] padSamples_[i]->right;
            delete padSamples_[i];
            padSamples_[i] = nullptr;
        }
    }
}

void AudioEngine::initBuiltinSamples() noexcept {
    constexpr float twoPi = 2.0f * 3.14159265359f;
    constexpr float kSampleRate = 48000.0f;

    for (size_t s = 0; s < MAX_BUILTIN_SAMPLES; ++s) {
        int32_t numFrames = 48000; // 1.0 second
        if (s == 2) numFrames = 12000; // Closed Hat (0.25s)
        if (s == 3) numFrames = 36000; // Open Hat (0.75s)

        builtinSamples_[s].frames = numFrames;
        builtinSamples_[s].sampleRate = 48000;
        builtinSamples_[s].isBuiltin = true;
        builtinSamples_[s].left = new float[numFrames];
        builtinSamples_[s].right = new float[numFrames];

        float* L = builtinSamples_[s].left;
        float* R = builtinSamples_[s].right;

        uint32_t seed = static_cast<uint32_t>(s * 7919 + 1337);
        auto lcg = [&seed]() -> float {
            seed = seed * 1664525u + 1013904223u;
            return (static_cast<float>(seed & 0x7FFFFFFF) / static_cast<float>(0x7FFFFFFF)) * 2.0f - 1.0f;
        };

        switch (s) {
            case 0: { // 808-Style Pitch Sweep Kick
                for (int32_t i = 0; i < numFrames; ++i) {
                    float t = static_cast<float>(i) / kSampleRate;
                    float pitchDecay = std::exp(-t * 28.0f);
                    float freq = 42.0f + 160.0f * pitchDecay;
                    float phase = twoPi * freq * t;
                    float amp = std::exp(-t * 5.0f);
                    float v = std::tanh(std::sin(phase) * 1.5f) * amp * 0.95f;
                    L[i] = v;
                    R[i] = v;
                }
                break;
            }
            case 1: { // 8-Bit Retro Snare
                for (int32_t i = 0; i < numFrames; ++i) {
                    float t = static_cast<float>(i) / kSampleRate;
                    float body = std::sin(twoPi * 185.0f * t) * std::exp(-t * 22.0f) * 0.6f;
                    float noise = lcg() * std::exp(-t * 12.0f) * 0.7f;
                    float v = (body + noise) * 0.85f;
                    L[i] = v;
                    R[i] = v;
                }
                break;
            }
            case 2: { // Closed Hi-Hat (Choke Group 1)
                for (int32_t i = 0; i < numFrames; ++i) {
                    float t = static_cast<float>(i) / kSampleRate;
                    float n = lcg();
                    float metallic = (std::sin(twoPi * 8200.0f * t) + std::sin(twoPi * 11400.0f * t)) * 0.3f;
                    float v = (n * 0.7f + metallic) * std::exp(-t * 70.0f) * 0.75f;
                    L[i] = v;
                    R[i] = v;
                }
                break;
            }
            case 3: { // Open Hi-Hat (Choke Group 1)
                for (int32_t i = 0; i < numFrames; ++i) {
                    float t = static_cast<float>(i) / kSampleRate;
                    float n = lcg();
                    float metallic = (std::sin(twoPi * 7800.0f * t) + std::sin(twoPi * 10500.0f * t)) * 0.35f;
                    float v = (n * 0.65f + metallic) * std::exp(-t * 7.5f) * 0.75f;
                    L[i] = v;
                    R[i] = v;
                }
                break;
            }
            default: { // Synth sine baseline for backup
                for (int32_t i = 0; i < numFrames; ++i) {
                    float t = static_cast<float>(i) / kSampleRate;
                    float v = std::sin(twoPi * 440.0f * t) * std::exp(-t * 2.0f) * 0.6f;
                    L[i] = v;
                    R[i] = v;
                }
                break;
            }
        }
    }
}

void AudioEngine::freeBuiltinSamples() noexcept {
    for (size_t s = 0; s < MAX_BUILTIN_SAMPLES; ++s) {
        delete[] builtinSamples_[s].left;
        delete[] builtinSamples_[s].right;
        builtinSamples_[s].left = nullptr;
        builtinSamples_[s].right = nullptr;
        builtinSamples_[s].frames = 0;
    }
}

void AudioEngine::drainFreeQueue() noexcept {
    SampleData* toFree = nullptr;
    while (freeQueue_.pop(toFree)) {
        if (toFree && !toFree->isBuiltin) {
            delete[] toFree->left;
            delete[] toFree->right;
            delete toFree;
        }
    }
}

void AudioEngine::preTouchMemory() noexcept {
    for (size_t i = 0; i < VOICE_POOL_SIZE; ++i) {
        voices_[i].init();
    }

    for (size_t s = 0; s < MAX_BUILTIN_SAMPLES; ++s) {
        if (builtinSamples_[s].left && builtinSamples_[s].frames > 0) {
            volatile float dummy = 0.0f;
            for (int32_t f = 0; f < builtinSamples_[s].frames; f += 1024) {
                dummy += builtinSamples_[s].left[f] + builtinSamples_[s].right[f];
            }
            (void)dummy;
        }
    }

    // Pre-touch delay line and reverb buffers
    volatile float dummyFx = 0.0f;
    for (int32_t i = 0; i < MAX_DELAY_SAMPLES; i += 1024) {
        dummyFx += delayFx_.bufferL[i] + delayFx_.bufferR[i];
    }
    for (int32_t c = 0; c < NUM_COMBS; ++c) {
        for (int32_t i = 0; i < MAX_COMB_BUF; i += 256) {
            dummyFx += reverbFx_.combsL[c].buffer[i] + reverbFx_.combsR[c].buffer[i];
        }
    }
    for (int32_t a = 0; a < NUM_ALLPASS; ++a) {
        for (int32_t i = 0; i < MAX_ALLPASS_BUF; i += 128) {
            dummyFx += reverbFx_.allpassL[a].buffer[i] + reverbFx_.allpassR[a].buffer[i];
        }
    }
    for (size_t p = 0; p < NUM_PADS; ++p) {
        std::fill(std::begin(padMixBuffers_[p]), std::end(padMixBuffers_[p]), 0.0f);
    }
    for (size_t c = 0; c < NUM_MIXER_CHANNELS; ++c) {
        std::fill(std::begin(channelMixBuffers_[c]), std::end(channelMixBuffers_[c]), 0.0f);
        std::fill(std::begin(sidechainChannelDry_[c]), std::end(sidechainChannelDry_[c]), 0.0f);
    }
    (void)dummyFx;
}

void AudioEngine::setPreferredAudioConfig(int32_t sampleRate, int32_t framesPerBurst) noexcept {
    if (sampleRate >= 8000 && sampleRate <= 192000) {
        preferredSampleRate_ = sampleRate;
        oboe::DefaultStreamValues::SampleRate = sampleRate;
    }
    if (framesPerBurst >= 16 && framesPerBurst <= 8192) {
        preferredFramesPerBurst_ = framesPerBurst;
        oboe::DefaultStreamValues::FramesPerBurst = framesPerBurst;
    }
    oboe::DefaultStreamValues::ChannelCount = 2;
}

void AudioEngine::closeStreamLocked() {
    std::shared_ptr<oboe::AudioStream> localStream = std::move(stream_);
    isRunning_.store(false, std::memory_order_release);
    if (!localStream) {
        return;
    }

    oboe::StreamState state = localStream->getState();
    if (state != oboe::StreamState::Closed &&
        state != oboe::StreamState::Closing &&
        state != oboe::StreamState::Uninitialized) {
        if (state == oboe::StreamState::Started ||
            state == oboe::StreamState::Starting ||
            state == oboe::StreamState::Pausing ||
            state == oboe::StreamState::Flushing) {
            localStream->requestStop();
            oboe::StreamState nextState = localStream->getState();
            localStream->waitForStateChange(oboe::StreamState::Stopping, &nextState, 200000000L);
        }
        localStream->close();
    }
}

bool AudioEngine::openStreamLocked() {
    if (stream_) {
        oboe::StreamState state = stream_->getState();
        if (state == oboe::StreamState::Started || state == oboe::StreamState::Starting) {
            isRunning_.store(true, std::memory_order_release);
            return true;
        }
        closeStreamLocked();
    }

    auto tryOpenAndStart = [this](oboe::SharingMode sharingMode, int32_t sampleRateHz) -> bool {
        oboe::AudioStreamBuilder builder;
        builder.setDirection(oboe::Direction::Output);
        builder.setPerformanceMode(oboe::PerformanceMode::LowLatency);
        builder.setSharingMode(sharingMode);
        builder.setFormat(oboe::AudioFormat::Float);
        builder.setChannelCount(oboe::ChannelCount::Stereo);
        builder.setUsage(oboe::Usage::Game);
        builder.setContentType(oboe::ContentType::Music);
        if (sampleRateHz > 0) {
            builder.setSampleRate(sampleRateHz);
        }
        builder.setBufferCapacityInFrames(std::max(preferredFramesPerBurst_ * 16, 8192));
        builder.setChannelConversionAllowed(true);
        builder.setFormatConversionAllowed(true);
        builder.setDataCallback(this);
        builder.setErrorCallback(this);

        std::shared_ptr<oboe::AudioStream> candidate;
        oboe::Result openRes = builder.openStream(candidate);
        if (openRes != oboe::Result::OK || !candidate) {
            return false;
        }

        int32_t reportedRate = candidate->getSampleRate();
        sampleRate_ = (reportedRate > 0) ? reportedRate : (preferredSampleRate_ > 0 ? preferredSampleRate_ : 48000);

        int32_t burst = candidate->getFramesPerBurst();
        if (burst < 16) {
            burst = (preferredFramesPerBurst_ >= 16) ? preferredFramesPerBurst_ : 192;
        }
        framesPerBurst_ = burst;

        // Ensure 2-burst initial buffer size on AAudio Exclusive/LowLatency,
        // and safe headroom on AudioTrack/OpenSL fallback to avoid emulator EVENT_MORE_DATA -1 underruns.
        int32_t callbackFrames = candidate->getFramesPerDataCallback();
        int32_t minTwoBursts = framesPerBurst_ * 2;
        bool isExclusiveAAudio = (candidate->getAudioApi() == oboe::AudioApi::AAudio) &&
                                 (candidate->getSharingMode() == oboe::SharingMode::Exclusive);
        int32_t targetMinFrames = isExclusiveAAudio ? minTwoBursts : std::max(minTwoBursts, framesPerBurst_ * 4);
        int32_t initialBufferSize = (callbackFrames > 0)
            ? std::max(targetMinFrames, callbackFrames * 2)
            : targetMinFrames;
        int32_t maxCapacity = candidate->getBufferCapacityInFrames();
        if (maxCapacity > 0) {
            initialBufferSize = std::min(initialBufferSize, maxCapacity);
        }
        candidate->setBufferSizeInFrames(initialBufferSize);

        // Initialize reverb scaled cleanly to actual device sample rate BEFORE audio starts
        reverbFx_.init(static_cast<float>(sampleRate_));
        delayFx_.init();

        oboe::Result startRes = candidate->requestStart();
        if (startRes != oboe::Result::OK) {
            candidate->close();
            return false;
        }

        stream_ = std::move(candidate);
        bufferSizeInFrames_.store(stream_->getBufferSizeInFrames(), std::memory_order_relaxed);
        lastKnownXRuns_ = 0;
        repeatedXRunEvents_ = 0;
        xrunCount_.store(0, std::memory_order_relaxed);
        isRunning_.store(true, std::memory_order_release);
        return true;
    };

    // 1. Float + LowLatency + Exclusive + device sample rate
    if (tryOpenAndStart(oboe::SharingMode::Exclusive, preferredSampleRate_)) {
        return true;
    }
    // 2. Float + LowLatency + Shared + device sample rate
    if (tryOpenAndStart(oboe::SharingMode::Shared, preferredSampleRate_)) {
        return true;
    }
    // 3. Fallback without pinned sample rate (e.g. Bluetooth SCO / exotic HAL)
    return tryOpenAndStart(oboe::SharingMode::Shared, oboe::Unspecified);
}

bool AudioEngine::start() {
    std::lock_guard<std::mutex> lock(streamMutex_);
    if (shuttingDown_.load(std::memory_order_acquire)) {
        return false;
    }
    return openStreamLocked();
}

void AudioEngine::stop() {
    std::lock_guard<std::mutex> lock(streamMutex_);
    closeStreamLocked();
}

bool AudioEngine::restartStreamSync() {
    std::lock_guard<std::mutex> lock(streamMutex_);
    if (shuttingDown_.load(std::memory_order_acquire)) {
        return false;
    }
    closeStreamLocked();
    std::this_thread::sleep_for(std::chrono::milliseconds(40));
    if (shuttingDown_.load(std::memory_order_acquire)) {
        return false;
    }
    return openStreamLocked();
}

void AudioEngine::restartStream() {
    bool expected = false;
    if (!restartPending_.compare_exchange_strong(expected, true, std::memory_order_acq_rel)) {
        return;
    }
    std::thread([this]() {
        if (!shuttingDown_.load(std::memory_order_acquire)) {
            restartStreamSync();
        }
        restartPending_.store(false, std::memory_order_release);
    }).detach();
}

bool AudioEngine::triggerPad(uint8_t index, float velocity) noexcept {
    EngineCommand cmd;
    cmd.type = CommandType::NOTE_ON;
    cmd.padIndex = index % NUM_PADS;
    cmd.velocity = std::max(0.01f, std::min(1.0f, velocity));
    return commandQueue_.push(cmd);
}

bool AudioEngine::releasePad(uint8_t index) noexcept {
    EngineCommand cmd;
    cmd.type = CommandType::NOTE_OFF;
    cmd.padIndex = index % NUM_PADS;
    return commandQueue_.push(cmd);
}

bool AudioEngine::setParam(uint8_t id, float value) noexcept {
    if (id >= MAX_PARAMS) return false;
    params_[id].store(value, std::memory_order_relaxed);
    EngineCommand cmd;
    cmd.type = CommandType::SET_PARAM;
    cmd.paramId = id;
    cmd.value = value;
    return commandQueue_.push(cmd);
}

float AudioEngine::getParam(uint8_t id) const noexcept {
    if (id >= MAX_PARAMS) return 0.0f;
    return params_[id].load(std::memory_order_relaxed);
}

bool AudioEngine::setPadParam(uint8_t padIndex, uint8_t paramId, float value) noexcept {
    if (padIndex >= NUM_PADS) return false;
    // Update atomic pad EQ parameters immediately for wait-free readback + DSP smoothing
    switch (paramId) {
        case PAD_PARAM_EQ_ENABLED:
            padEqParams_[padIndex].enabled.store(value > 0.5f ? 1 : 0, std::memory_order_relaxed);
            return true;
        case PAD_PARAM_EQ_LOW_FREQ:
            padEqParams_[padIndex].lowFreq.store(clampFloat(value, 30.0f, 400.0f), std::memory_order_relaxed);
            return true;
        case PAD_PARAM_EQ_LOW_GAIN:
            padEqParams_[padIndex].lowGainDb.store(clampFloat(value, -15.0f, 15.0f), std::memory_order_relaxed);
            return true;
        case PAD_PARAM_EQ_MID_FREQ:
            padEqParams_[padIndex].midFreq.store(clampFloat(value, 150.0f, 8000.0f), std::memory_order_relaxed);
            return true;
        case PAD_PARAM_EQ_MID_GAIN:
            padEqParams_[padIndex].midGainDb.store(clampFloat(value, -15.0f, 15.0f), std::memory_order_relaxed);
            return true;
        case PAD_PARAM_EQ_MID_Q:
            padEqParams_[padIndex].midQ.store(clampFloat(value, 0.3f, 12.0f), std::memory_order_relaxed);
            return true;
        case PAD_PARAM_EQ_HIGH_FREQ:
            padEqParams_[padIndex].highFreq.store(clampFloat(value, 2000.0f, 16000.0f), std::memory_order_relaxed);
            return true;
        case PAD_PARAM_EQ_HIGH_GAIN:
            padEqParams_[padIndex].highGainDb.store(clampFloat(value, -15.0f, 15.0f), std::memory_order_relaxed);
            return true;
        default:
            break;
    }

    EngineCommand cmd;
    cmd.type = CommandType::SET_PAD_PARAM;
    cmd.padIndex = padIndex;
    cmd.paramId = paramId;
    cmd.value = value;
    return commandQueue_.push(cmd);
}

bool AudioEngine::swapSample(uint8_t padIndex, SampleData* newSample) noexcept {
    if (padIndex >= NUM_PADS) return false;
    EngineCommand cmd;
    cmd.type = CommandType::SWAP_SAMPLE;
    cmd.padIndex = padIndex;
    cmd.samplePtr = newSample;
    return commandQueue_.push(cmd);
}

bool AudioEngine::stopAll() noexcept {
    EngineCommand cmd;
    cmd.type = CommandType::STOP_ALL;
    return commandQueue_.push(cmd);
}

void AudioEngine::drainRetiredPoolQueue() noexcept {
    std::lock_guard<std::mutex> lock(poolMutex_);
    RetiredPoolItem item;
    while (retiredPoolQueue_.pop(item)) {
        if (item.poolIndex < 0) continue;
        auto type = static_cast<MixerPluginType>(item.pluginType);
        if (type == MixerPluginType::DELAY && static_cast<size_t>(item.poolIndex) < MAX_CHAN_DELAY_POOL) {
            delayPoolUsed_[item.poolIndex] = false;
        } else if (type == MixerPluginType::REVERB && static_cast<size_t>(item.poolIndex) < MAX_CHAN_REVERB_POOL) {
            reverbPoolUsed_[item.poolIndex] = false;
        } else if (type == MixerPluginType::CHORUS && static_cast<size_t>(item.poolIndex) < MAX_CHAN_CHORUS_POOL) {
            chorusPoolUsed_[item.poolIndex] = false;
        } else if (type == MixerPluginType::SIDECHAIN && static_cast<size_t>(item.poolIndex) < MAX_CHAN_SIDECHAIN_POOL) {
            sidechainPoolUsed_[item.poolIndex] = false;
        }
    }
}

bool AudioEngine::setMixerChannelVolume(uint8_t ch, float vol) noexcept {
    if (ch >= NUM_MIXER_CHANNELS) return false;
    mixerChannels_[ch].volume.store(clampFloat(vol, 0.0f, 1.5f), std::memory_order_relaxed);
    return true;
}

float AudioEngine::getMixerChannelVolume(uint8_t ch) const noexcept {
    return (ch < NUM_MIXER_CHANNELS) ? mixerChannels_[ch].volume.load(std::memory_order_relaxed) : 0.85f;
}

bool AudioEngine::setMixerChannelPan(uint8_t ch, float pan) noexcept {
    if (ch >= NUM_MIXER_CHANNELS) return false;
    mixerChannels_[ch].pan.store(clampFloat(pan, -1.0f, 1.0f), std::memory_order_relaxed);
    return true;
}

float AudioEngine::getMixerChannelPan(uint8_t ch) const noexcept {
    return (ch < NUM_MIXER_CHANNELS) ? mixerChannels_[ch].pan.load(std::memory_order_relaxed) : 0.0f;
}

bool AudioEngine::setMixerChannelMute(uint8_t ch, bool mute) noexcept {
    if (ch >= NUM_MIXER_CHANNELS) return false;
    mixerChannels_[ch].mute.store(mute ? 1 : 0, std::memory_order_relaxed);
    return true;
}

bool AudioEngine::getMixerChannelMute(uint8_t ch) const noexcept {
    return (ch < NUM_MIXER_CHANNELS) && (mixerChannels_[ch].mute.load(std::memory_order_relaxed) != 0);
}

bool AudioEngine::setMixerChannelSolo(uint8_t ch, bool solo) noexcept {
    if (ch >= NUM_MIXER_CHANNELS) return false;
    mixerChannels_[ch].solo.store(solo ? 1 : 0, std::memory_order_relaxed);
    return true;
}

bool AudioEngine::getMixerChannelSolo(uint8_t ch) const noexcept {
    return (ch < NUM_MIXER_CHANNELS) && (mixerChannels_[ch].solo.load(std::memory_order_relaxed) != 0);
}

float AudioEngine::getMixerChannelPeak(uint8_t ch) const noexcept {
    return (ch < NUM_MIXER_CHANNELS) ? mixerChannels_[ch].peakLevel.load(std::memory_order_relaxed) : 0.0f;
}

float AudioEngine::getMixerChannelPeakL(uint8_t ch) const noexcept {
    return (ch < NUM_MIXER_CHANNELS) ? mixerChannels_[ch].peakLevelL.load(std::memory_order_relaxed) : 0.0f;
}

float AudioEngine::getMixerChannelPeakR(uint8_t ch) const noexcept {
    return (ch < NUM_MIXER_CHANNELS) ? mixerChannels_[ch].peakLevelR.load(std::memory_order_relaxed) : 0.0f;
}

bool AudioEngine::setMixerSlotPlugin(uint8_t ch, uint8_t slot, uint8_t pluginType) noexcept {
    if (ch >= NUM_MIXER_CHANNELS || slot >= NUM_MIXER_SLOTS) return false;

    drainRetiredPoolQueue();

    int16_t allocatedPoolIdx = -1;
    auto typeEnum = static_cast<MixerPluginType>(pluginType);
    {
        std::lock_guard<std::mutex> lock(poolMutex_);
        if (typeEnum == MixerPluginType::DELAY) {
            for (size_t i = 0; i < MAX_CHAN_DELAY_POOL; ++i) {
                if (!delayPoolUsed_[i]) {
                    delayPoolUsed_[i] = true;
                    delayPool_[i].init();
                    allocatedPoolIdx = static_cast<int16_t>(i);
                    break;
                }
            }
            if (allocatedPoolIdx < 0) return false;
        } else if (typeEnum == MixerPluginType::REVERB) {
            for (size_t i = 0; i < MAX_CHAN_REVERB_POOL; ++i) {
                if (!reverbPoolUsed_[i]) {
                    reverbPoolUsed_[i] = true;
                    reverbPool_[i].init(static_cast<float>(sampleRate_ > 0 ? sampleRate_ : 48000));
                    allocatedPoolIdx = static_cast<int16_t>(i);
                    break;
                }
            }
            if (allocatedPoolIdx < 0) return false;
        } else if (typeEnum == MixerPluginType::CHORUS) {
            for (size_t i = 0; i < MAX_CHAN_CHORUS_POOL; ++i) {
                if (!chorusPoolUsed_[i]) {
                    chorusPoolUsed_[i] = true;
                    chorusPool_[i].init();
                    allocatedPoolIdx = static_cast<int16_t>(i);
                    break;
                }
            }
            if (allocatedPoolIdx < 0) return false;
        } else if (typeEnum == MixerPluginType::SIDECHAIN) {
            for (size_t i = 0; i < MAX_CHAN_SIDECHAIN_POOL; ++i) {
                if (!sidechainPoolUsed_[i]) {
                    sidechainPoolUsed_[i] = true;
                    sidechainPool_[i].init();
                    allocatedPoolIdx = static_cast<int16_t>(i);
                    break;
                }
            }
            if (allocatedPoolIdx < 0) return false;
        }
    }

    // Set sensible musical defaults for each plugin type
    MixerPluginSlotDsp& s = mixerChannels_[ch].slots[slot];
    for (int k = 0; k < 6; ++k) {
        s.params[k].store(0.5f, std::memory_order_relaxed);
    }
    switch (typeEnum) {
        case MixerPluginType::FILTER:
            s.params[0].store(0.75f, std::memory_order_relaxed); // Cutoff
            s.params[1].store(0.20f, std::memory_order_relaxed); // Res
            s.params[2].store(0.00f, std::memory_order_relaxed); // LP/HP
            s.params[3].store(1.00f, std::memory_order_relaxed); // Wet
            break;
        case MixerPluginType::EQ3:
            s.params[0].store(0.50f, std::memory_order_relaxed); // Low 0dB
            s.params[1].store(0.50f, std::memory_order_relaxed); // Mid 0dB
            s.params[2].store(0.50f, std::memory_order_relaxed); // High 0dB
            s.params[3].store(0.45f, std::memory_order_relaxed); // Mid Freq
            break;
        case MixerPluginType::COMPRESSOR:
            s.params[0].store(0.65f, std::memory_order_relaxed); // Thresh
            s.params[1].store(0.25f, std::memory_order_relaxed); // Ratio
            s.params[2].store(0.20f, std::memory_order_relaxed); // Makeup
            s.params[3].store(1.00f, std::memory_order_relaxed); // Wet
            break;
        case MixerPluginType::SATURATOR:
            s.params[0].store(0.35f, std::memory_order_relaxed); // Drive
            s.params[1].store(0.70f, std::memory_order_relaxed); // Tone
            s.params[2].store(0.75f, std::memory_order_relaxed); // Out
            s.params[3].store(1.00f, std::memory_order_relaxed); // Wet
            break;
        case MixerPluginType::BITCRUSHER:
            s.params[0].store(0.35f, std::memory_order_relaxed); // Crush depth
            s.params[1].store(0.15f, std::memory_order_relaxed); // Rate reduction
            s.params[2].store(0.85f, std::memory_order_relaxed); // Out
            s.params[3].store(1.00f, std::memory_order_relaxed); // Wet
            break;
        case MixerPluginType::DELAY:
            s.params[0].store(0.45f, std::memory_order_relaxed); // Time
            s.params[1].store(0.35f, std::memory_order_relaxed); // Feedback
            s.params[2].store(0.70f, std::memory_order_relaxed); // Tone
            s.params[3].store(0.35f, std::memory_order_relaxed); // Wet
            break;
        case MixerPluginType::REVERB:
            s.params[0].store(0.55f, std::memory_order_relaxed); // Room Size
            s.params[1].store(0.45f, std::memory_order_relaxed); // Damping
            s.params[2].store(0.60f, std::memory_order_relaxed); // Tail level
            s.params[3].store(0.30f, std::memory_order_relaxed); // Wet
            break;
        case MixerPluginType::CHORUS:
            s.params[0].store(0.25f, std::memory_order_relaxed); // Rate
            s.params[1].store(0.50f, std::memory_order_relaxed); // Depth
            s.params[2].store(0.20f, std::memory_order_relaxed); // Feedback
            s.params[3].store(0.50f, std::memory_order_relaxed); // Wet
            break;
        case MixerPluginType::AUTOPAN:
            s.params[0].store(0.35f, std::memory_order_relaxed); // Rate
            s.params[1].store(0.65f, std::memory_order_relaxed); // Depth
            s.params[2].store(0.00f, std::memory_order_relaxed); // Pan / Trem blend
            s.params[3].store(1.00f, std::memory_order_relaxed); // Wet
            break;
        case MixerPluginType::LIMITER:
            s.params[0].store(0.90f, std::memory_order_relaxed); // Ceiling
            s.params[1].store(0.25f, std::memory_order_relaxed); // Input gain
            s.params[2].store(0.40f, std::memory_order_relaxed); // Release
            s.params[3].store(1.00f, std::memory_order_relaxed); // Wet
            break;
        case MixerPluginType::SIDECHAIN:
            s.params[0].store(0.55f, std::memory_order_relaxed); // Sens / Thresh
            s.params[1].store(0.80f, std::memory_order_relaxed); // Depth / Amount
            s.params[2].store(0.08f, std::memory_order_relaxed); // Attack (fast ~7ms)
            s.params[3].store(0.30f, std::memory_order_relaxed); // Release (~190ms)
            s.params[4].store(0.50f, std::memory_order_relaxed); // Mode: 0=DUCK, 0.5=MASK, 1=DUAL
            s.params[5].store(11.0f / 26.0f, std::memory_order_relaxed); // Default Key: PAD 01 (Kick)
            break;
        case MixerPluginType::URBAN:
            s.params[0].store(0.55f, std::memory_order_relaxed); // Sens
            s.params[1].store(0.70f, std::memory_order_relaxed); // Depth
            s.params[2].store(0.10f, std::memory_order_relaxed); // Attack (~4ms)
            s.params[3].store(0.30f, std::memory_order_relaxed); // Release (~134ms base)
            s.params[4].store(0.50f, std::memory_order_relaxed); // Adapt
            s.params[5].store(11.0f / 26.0f, std::memory_order_relaxed); // Key: PAD 01
            break;
        case MixerPluginType::NONE:
        default:
            break;
    }

    s.uiPluginType.store(pluginType, std::memory_order_relaxed);
    s.bypassed.store(0, std::memory_order_relaxed);

    EngineCommand cmd;
    cmd.type = CommandType::SET_MIXER_SLOT;
    cmd.padIndex = ch;
    cmd.stepIndex = slot;
    cmd.stepActive = pluginType;
    cmd.poolIndex = allocatedPoolIdx;
    if (!commandQueue_.push(cmd)) {
        // Queue full: reclaim allocated pool index
        std::lock_guard<std::mutex> lock(poolMutex_);
        if (allocatedPoolIdx >= 0) {
            if (typeEnum == MixerPluginType::DELAY) delayPoolUsed_[allocatedPoolIdx] = false;
            else if (typeEnum == MixerPluginType::REVERB) reverbPoolUsed_[allocatedPoolIdx] = false;
            else if (typeEnum == MixerPluginType::CHORUS) chorusPoolUsed_[allocatedPoolIdx] = false;
            else if (typeEnum == MixerPluginType::SIDECHAIN) sidechainPoolUsed_[allocatedPoolIdx] = false;
        }
        return false;
    }
    return true;
}

uint8_t AudioEngine::getMixerSlotPlugin(uint8_t ch, uint8_t slot) const noexcept {
    if (ch >= NUM_MIXER_CHANNELS || slot >= NUM_MIXER_SLOTS) return 0;
    return mixerChannels_[ch].slots[slot].uiPluginType.load(std::memory_order_relaxed);
}

bool AudioEngine::setMixerSlotBypass(uint8_t ch, uint8_t slot, bool bypassed) noexcept {
    if (ch >= NUM_MIXER_CHANNELS || slot >= NUM_MIXER_SLOTS) return false;
    mixerChannels_[ch].slots[slot].bypassed.store(bypassed ? 1 : 0, std::memory_order_relaxed);
    return true;
}

bool AudioEngine::getMixerSlotBypass(uint8_t ch, uint8_t slot) const noexcept {
    if (ch >= NUM_MIXER_CHANNELS || slot >= NUM_MIXER_SLOTS) return false;
    return mixerChannels_[ch].slots[slot].bypassed.load(std::memory_order_relaxed) != 0;
}

bool AudioEngine::setMixerSlotParam(uint8_t ch, uint8_t slot, uint8_t paramIdx, float normValue) noexcept {
    if (ch >= NUM_MIXER_CHANNELS || slot >= NUM_MIXER_SLOTS || paramIdx >= 6) return false;
    mixerChannels_[ch].slots[slot].params[paramIdx].store(clampFloat(normValue, 0.0f, 1.0f), std::memory_order_relaxed);
    return true;
}

float AudioEngine::getMixerSlotParam(uint8_t ch, uint8_t slot, uint8_t paramIdx) const noexcept {
    if (ch >= NUM_MIXER_CHANNELS || slot >= NUM_MIXER_SLOTS || paramIdx >= 6) return 0.5f;
    return mixerChannels_[ch].slots[slot].params[paramIdx].load(std::memory_order_relaxed);
}

void AudioEngine::getMixerSlotMeters(uint8_t ch, uint8_t slot, float* outMeters5) const noexcept {
    if (!outMeters5) return;
    if (ch >= NUM_MIXER_CHANNELS || slot >= NUM_MIXER_SLOTS) {
        for (int i = 0; i < 5; ++i) outMeters5[i] = 0.0f;
        return;
    }
    for (int i = 0; i < 5; ++i) {
        outMeters5[i] = mixerChannels_[ch].slots[slot].meterValues[i].load(std::memory_order_relaxed);
    }
}

PadConfig AudioEngine::getPadConfig(uint8_t padIndex) const noexcept {
    if (padIndex >= NUM_PADS) return PadConfig{};
    return padConfigs_[padIndex];
}

int8_t AudioEngine::getPadMixerChannel(uint8_t padIndex) const noexcept {
    return (padIndex < NUM_PADS) ? padConfigs_[padIndex].mixerChannel : -1;
}

bool AudioEngine::isPadStretchEnabled(uint8_t padIndex) const noexcept {
    return (padIndex < NUM_PADS) && padConfigs_[padIndex].stretchEnabled;
}

float AudioEngine::getPadStretchBeats(uint8_t padIndex) const noexcept {
    return (padIndex < NUM_PADS) ? padConfigs_[padIndex].stretchBeats : 16.0f;
}

bool AudioEngine::isPadEqEnabled(uint8_t padIndex) const noexcept {
    return (padIndex < NUM_PADS) && (padEqParams_[padIndex].enabled.load(std::memory_order_relaxed) != 0);
}

float AudioEngine::getPadEqParam(uint8_t padIndex, uint8_t eqParamId) const noexcept {
    if (padIndex >= NUM_PADS) return 0.0f;
    switch (eqParamId) {
        case PAD_PARAM_EQ_ENABLED:   return padEqParams_[padIndex].enabled.load(std::memory_order_relaxed) ? 1.0f : 0.0f;
        case PAD_PARAM_EQ_LOW_FREQ:  return padEqParams_[padIndex].lowFreq.load(std::memory_order_relaxed);
        case PAD_PARAM_EQ_LOW_GAIN:  return padEqParams_[padIndex].lowGainDb.load(std::memory_order_relaxed);
        case PAD_PARAM_EQ_MID_FREQ:  return padEqParams_[padIndex].midFreq.load(std::memory_order_relaxed);
        case PAD_PARAM_EQ_MID_GAIN:  return padEqParams_[padIndex].midGainDb.load(std::memory_order_relaxed);
        case PAD_PARAM_EQ_MID_Q:     return padEqParams_[padIndex].midQ.load(std::memory_order_relaxed);
        case PAD_PARAM_EQ_HIGH_FREQ: return padEqParams_[padIndex].highFreq.load(std::memory_order_relaxed);
        case PAD_PARAM_EQ_HIGH_GAIN: return padEqParams_[padIndex].highGainDb.load(std::memory_order_relaxed);
        default: return 0.0f;
    }
}

bool AudioEngine::isPadLoaded(uint8_t padIndex) const noexcept {
    if (padIndex >= NUM_PADS) return false;
    return (padSamples_[padIndex] != nullptr && padSamples_[padIndex]->frames > 0);
}

int32_t AudioEngine::getPadFrames(uint8_t padIndex) const noexcept {
    if (padIndex >= NUM_PADS) return 0;
    return padSamples_[padIndex] ? padSamples_[padIndex]->frames : 0;
}

int32_t AudioEngine::getPadStartFrame(uint8_t padIndex) const noexcept {
    if (padIndex >= NUM_PADS) return 0;
    return padConfigs_[padIndex].startFrame;
}

int32_t AudioEngine::getPadEndFrame(uint8_t padIndex) const noexcept {
    if (padIndex >= NUM_PADS) return 0;
    return padConfigs_[padIndex].endFrame;
}

int32_t AudioEngine::getPadSampleRate(uint8_t padIndex) const noexcept {
    if (padIndex >= NUM_PADS || !padSamples_[padIndex]) return 48000;
    return padSamples_[padIndex]->sampleRate;
}

float AudioEngine::getPadPlayhead(uint8_t padIndex) const noexcept {
    if (padIndex >= NUM_PADS) return -1.0f;
    return padPlayhead_[padIndex].load(std::memory_order_relaxed);
}

bool AudioEngine::setPadBounds(uint8_t padIndex, int32_t startFrame, int32_t endFrame) noexcept {
    if (padIndex >= NUM_PADS) return false;
    bool s1 = setPadParam(padIndex, PAD_PARAM_START_FRAME, static_cast<float>(startFrame));
    bool s2 = setPadParam(padIndex, PAD_PARAM_END_FRAME, static_cast<float>(endFrame));
    return s1 && s2;
}

int32_t AudioEngine::findZeroCrossing(uint8_t padIndex, int32_t targetFrame, int32_t searchRadius) const noexcept {
    if (padIndex >= NUM_PADS || !padSamples_[padIndex] || !padSamples_[padIndex]->left) {
        return targetFrame;
    }
    const SampleData* sample = padSamples_[padIndex];
    int32_t total = sample->frames;
    if (total <= 1) return 0;

    int32_t center = std::max(0, std::min(targetFrame, total - 1));
    int32_t minF = std::max(1, center - searchRadius);
    int32_t maxF = std::min(total - 1, center + searchRadius);

    const float* L = sample->left;
    int32_t bestFrame = center;
    float bestVal = std::abs(L[center]);

    for (int32_t f = minF; f <= maxF; ++f) {
        if ((L[f] >= 0.0f && L[f - 1] < 0.0f) || (L[f] <= 0.0f && L[f - 1] > 0.0f)) {
            return f;
        }
        float absV = std::abs(L[f]);
        if (absV < bestVal) {
            bestVal = absV;
            bestFrame = f;
        }
    }
    return bestFrame;
}

bool AudioEngine::getWaveformPeaks(uint8_t padIndex, int32_t numPoints, float* outMinMax) const noexcept {
    if (padIndex >= NUM_PADS || !padSamples_[padIndex] || !padSamples_[padIndex]->left || numPoints <= 0 || !outMinMax) {
        return false;
    }
    const SampleData* sample = padSamples_[padIndex];
    int32_t totalFrames = sample->frames;
    if (totalFrames <= 0) return false;

    const float* L = sample->left;
    const float* R = sample->right ? sample->right : sample->left;

    double framesPerPoint = static_cast<double>(totalFrames) / static_cast<double>(numPoints);

    for (int32_t p = 0; p < numPoints; ++p) {
        int32_t startIdx = static_cast<int32_t>(p * framesPerPoint);
        int32_t endIdx = static_cast<int32_t>((p + 1) * framesPerPoint);
        if (endIdx > totalFrames) endIdx = totalFrames;
        if (endIdx <= startIdx) endIdx = startIdx + 1;

        float minVal = 0.0f;
        float maxVal = 0.0f;

        for (int32_t i = startIdx; i < endIdx; ++i) {
            float v = (L[i] + R[i]) * 0.5f;
            if (v < minVal) minVal = v;
            if (v > maxVal) maxVal = v;
        }

        outMinMax[p * 2]     = std::max(-1.0f, std::min(0.0f, minVal));
        outMinMax[p * 2 + 1] = std::max(0.0f, std::min(1.0f, maxVal));
    }
    return true;
}

bool AudioEngine::normalizeSample(uint8_t padIndex) noexcept {
    if (padIndex >= NUM_PADS || !padSamples_[padIndex] || !padSamples_[padIndex]->left) {
        return false;
    }
    const SampleData* oldSample = padSamples_[padIndex];
    int32_t frames = oldSample->frames;
    if (frames <= 0) return false;

    float peak = 0.0f;
    for (int32_t i = 0; i < frames; ++i) {
        float l = std::abs(oldSample->left[i]);
        float r = oldSample->right ? std::abs(oldSample->right[i]) : l;
        if (l > peak) peak = l;
        if (r > peak) peak = r;
    }

    if (peak < 1e-5f) return false;
    float scale = 0.95f / peak;

    auto* newSample = new SampleData();
    newSample->frames = frames;
    newSample->sampleRate = oldSample->sampleRate;
    newSample->isBuiltin = false;
    newSample->left = new float[frames];
    newSample->right = new float[frames];

    for (int32_t i = 0; i < frames; ++i) {
        newSample->left[i] = oldSample->left[i] * scale;
        newSample->right[i] = oldSample->right ? (oldSample->right[i] * scale) : newSample->left[i];
    }

    drainFreeQueue();
    return swapSample(padIndex, newSample);
}

bool AudioEngine::reverseSample(uint8_t padIndex) noexcept {
    if (padIndex >= NUM_PADS || !padSamples_[padIndex] || !padSamples_[padIndex]->left) {
        return false;
    }
    const SampleData* oldSample = padSamples_[padIndex];
    int32_t frames = oldSample->frames;
    if (frames <= 0) return false;

    auto* newSample = new SampleData();
    newSample->frames = frames;
    newSample->sampleRate = oldSample->sampleRate;
    newSample->isBuiltin = false;
    newSample->left = new float[frames];
    newSample->right = new float[frames];

    for (int32_t i = 0; i < frames; ++i) {
        int32_t src = frames - 1 - i;
        newSample->left[i] = oldSample->left[src];
        newSample->right[i] = oldSample->right ? oldSample->right[src] : newSample->left[i];
    }

    drainFreeQueue();
    return swapSample(padIndex, newSample);
}

bool AudioEngine::fadeSample(uint8_t padIndex, bool isFadeIn, int32_t fadeFrames) noexcept {
    if (padIndex >= NUM_PADS || !padSamples_[padIndex] || !padSamples_[padIndex]->left) {
        return false;
    }
    const SampleData* oldSample = padSamples_[padIndex];
    int32_t frames = oldSample->frames;
    if (frames <= 0) return false;

    int32_t nFade = std::min(fadeFrames, frames);
    if (nFade <= 0) nFade = std::min(frames, 2400);

    auto* newSample = new SampleData();
    newSample->frames = frames;
    newSample->sampleRate = oldSample->sampleRate;
    newSample->isBuiltin = false;
    newSample->left = new float[frames];
    newSample->right = new float[frames];

    for (int32_t i = 0; i < frames; ++i) {
        float mult = 1.0f;
        if (isFadeIn && i < nFade) {
            mult = static_cast<float>(i) / static_cast<float>(nFade);
        } else if (!isFadeIn && i >= (frames - nFade)) {
            mult = static_cast<float>(frames - 1 - i) / static_cast<float>(nFade);
        }
        newSample->left[i] = oldSample->left[i] * mult;
        newSample->right[i] = oldSample->right ? (oldSample->right[i] * mult) : newSample->left[i];
    }

    drainFreeQueue();
    return swapSample(padIndex, newSample);
}

bool AudioEngine::savePadToWav(uint8_t padIndex, const char* filePath) const noexcept {
    if (padIndex >= NUM_PADS || !padSamples_[padIndex] || !padSamples_[padIndex]->left) {
        return false;
    }
    const SampleData* sample = padSamples_[padIndex];
    int32_t frames = sample->frames;
    int32_t sampleRate = sample->sampleRate;
    if (frames <= 0 || !filePath) return false;

    FILE* fp = fopen(filePath, "wb");
    if (!fp) return false;

    int32_t channels = 2;
    int32_t bytesPerSample = 2; // 16-bit PCM
    int32_t dataSize = frames * channels * bytesPerSample;
    int32_t fileSize = 44 + dataSize;

    // 1. RIFF Header
    fwrite("RIFF", 1, 4, fp);
    int32_t chunkSize = fileSize - 8;
    fwrite(&chunkSize, 4, 1, fp);
    fwrite("WAVE", 1, 4, fp);

    // 2. fmt chunk
    fwrite("fmt ", 1, 4, fp);
    int32_t subchunk1Size = 16;
    fwrite(&subchunk1Size, 4, 1, fp);
    int16_t audioFormat = 1; // PCM
    fwrite(&audioFormat, 2, 1, fp);
    int16_t numChannels = static_cast<int16_t>(channels);
    fwrite(&numChannels, 2, 1, fp);
    fwrite(&sampleRate, 4, 1, fp);
    int32_t byteRate = sampleRate * channels * bytesPerSample;
    fwrite(&byteRate, 4, 1, fp);
    int16_t blockAlign = static_cast<int16_t>(channels * bytesPerSample);
    fwrite(&blockAlign, 2, 1, fp);
    int16_t bitsPerSample = 16;
    fwrite(&bitsPerSample, 2, 1, fp);

    // 3. data chunk
    fwrite("data", 1, 4, fp);
    fwrite(&dataSize, 4, 1, fp);

    const float* L = sample->left;
    const float* R = sample->right ? sample->right : sample->left;

    // Stream chunked write
    constexpr size_t CHUNK_FRAMES = 1024;
    int16_t pcmBuf[CHUNK_FRAMES * 2];

    for (int32_t f = 0; f < frames; f += CHUNK_FRAMES) {
        int32_t chunk = std::min(static_cast<int32_t>(CHUNK_FRAMES), frames - f);
        for (int32_t i = 0; i < chunk; ++i) {
            float valL = std::max(-1.0f, std::min(1.0f, L[f + i]));
            float valR = std::max(-1.0f, std::min(1.0f, R[f + i]));
            pcmBuf[i * 2]     = static_cast<int16_t>(valL * 32767.0f);
            pcmBuf[i * 2 + 1] = static_cast<int16_t>(valR * 32767.0f);
        }
        fwrite(pcmBuf, sizeof(int16_t), chunk * 2, fp);
    }

    fclose(fp);
    return true;
}

void AudioEngine::initDefaultPattern() noexcept {
    auto setTickAtomic = [this](size_t p, size_t tick, uint8_t act, float vel, float shift = 0.0f, uint8_t dur = 2) {
        pattern_[p][tick].active.store(act, std::memory_order_relaxed);
        pattern_[p][tick].velocity.store(vel, std::memory_order_relaxed);
        pattern_[p][tick].shift.store(shift, std::memory_order_relaxed);
        pattern_[p][tick].durationTicks.store(dur, std::memory_order_relaxed);
    };

    for (size_t p = 0; p < NUM_PADS; ++p) {
        for (size_t t = 0; t < MAX_TICKS; ++t) {
            setTickAtomic(p, t, 0, 1.0f, 0.0f, 2);
        }
    }

    // Default preset 0: Groovy 8-Bit Electro Boom-Bap (16th steps mapped to even 32nd ticks s*2)
    setTickAtomic(0, 0 * 2, 1, 1.0f);
    setTickAtomic(0, 6 * 2, 1, 0.85f);
    setTickAtomic(0, 8 * 2, 1, 0.95f);
    setTickAtomic(0, 10 * 2, 1, 0.80f);
    setTickAtomic(0, 14 * 2, 1, 0.90f);

    setTickAtomic(1, 4 * 2, 1, 1.0f);
    setTickAtomic(1, 12 * 2, 1, 1.0f);

    for (size_t s = 0; s < 16; s += 2) {
        setTickAtomic(2, s * 2, 1, (s % 4 == 0) ? 0.75f : 0.60f);
    }

    setTickAtomic(3, 14 * 2, 1, 0.85f);

    patternVersion_.fetch_add(1, std::memory_order_relaxed);
}

void AudioEngine::clearScheduledTriggers() noexcept {
    for (size_t i = 0; i < MAX_SCHEDULED_TRIGGERS; ++i) {
        scheduledTriggers_[i].used = false;
    }
}

void AudioEngine::triggerPadImmediate(uint8_t pad, float velocity, int32_t gateHoldFrames) noexcept {
    const PadConfig& config = padConfigs_[pad];
    const SampleData* sample = padSamples_[pad];
    if (!sample || sample->frames <= 0) return;

    if (config.chokeGroup >= 0) {
        for (size_t v = 0; v < VOICE_POOL_SIZE; ++v) {
            if (voices_[v].active && voices_[v].chokeGroup == config.chokeGroup) {
                voices_[v].fastRelease();
                activeGateFrames_[v] = 0;
            }
        }
    }

    int32_t bestVoice = -1;
    uint64_t oldestAge = UINT64_MAX;
    for (size_t v = 0; v < VOICE_POOL_SIZE; ++v) {
        if (!voices_[v].active) {
            bestVoice = static_cast<int32_t>(v);
            break;
        }
        if (voices_[v].age < oldestAge) {
            oldestAge = voices_[v].age;
            bestVoice = static_cast<int32_t>(v);
        }
    }

    if (bestVoice >= 0) {
        voices_[bestVoice].trigger(
            pad,
            config,
            sample,
            velocity,
            static_cast<float>(sampleRate_),
            ++voiceAgeCounter_
        );
        activeGateFrames_[bestVoice] = (gateHoldFrames > 0) ? gateHoldFrames : 0;
    }
}

void AudioEngine::scheduleTickBoundary(int32_t tickIndex, double baseStep16Frames, float curSwing, int32_t totalTicks) noexcept {
    if (totalTicks <= 0 || tickIndex < 0 || tickIndex >= static_cast<int32_t>(MAX_TICKS)) return;

    int32_t step16 = tickIndex / 2;
    double curStep16Len = (step16 % 2 == 0) ? (baseStep16Frames * (1.0 + curSwing))
                                            : (baseStep16Frames * (1.0 - curSwing));
    double tickLen = std::max(1.0, curStep16Len * 0.5);

    auto enqueueTrigger = [this](uint8_t pad, float vel, int32_t delayFrames, int32_t gateHold) {
        if (delayFrames <= 0) {
            triggerPadImmediate(pad, vel, gateHold);
            return;
        }
        for (size_t slot = 0; slot < MAX_SCHEDULED_TRIGGERS; ++slot) {
            if (!scheduledTriggers_[slot].used) {
                scheduledTriggers_[slot].used = true;
                scheduledTriggers_[slot].pad = pad;
                scheduledTriggers_[slot].velocity = vel;
                scheduledTriggers_[slot].delayFrames = delayFrames;
                scheduledTriggers_[slot].gateHoldFrames = gateHold;
                return;
            }
        }
        // Fallback if queue full: fire immediately rather than drop note
        triggerPadImmediate(pad, vel, gateHold);
    };

    int32_t nextTick = (tickIndex + 1) % totalTicks;

    for (uint8_t p = 0; p < NUM_PADS; ++p) {
        // 1. Notes on current tick with shift >= 0 (on-time or delayed FL-style)
        if (pattern_[p][tickIndex].active.load(std::memory_order_relaxed)) {
            float sh = clampFloat(pattern_[p][tickIndex].shift.load(std::memory_order_relaxed), -0.50f, 0.75f);
            if (sh >= 0.0f) {
                float vel = pattern_[p][tickIndex].velocity.load(std::memory_order_relaxed);
                uint8_t durTicks = std::max<uint8_t>(1, pattern_[p][tickIndex].durationTicks.load(std::memory_order_relaxed));
                int32_t delay = static_cast<int32_t>(std::llround(static_cast<double>(sh) * curStep16Len));
                int32_t gateHold = (padConfigs_[p].mode == PlayMode::Gate || padConfigs_[p].mode == PlayMode::Loop)
                    ? std::max(64, static_cast<int32_t>(std::llround(static_cast<double>(durTicks) * (baseStep16Frames * 0.5))))
                    : 0;
                enqueueTrigger(p, vel, delay, gateHold);
            }
        }

        // 2. Lookahead next tick for notes with shift < 0 (rushed / advanced FL-style)
        if (pattern_[p][nextTick].active.load(std::memory_order_relaxed)) {
            float shNext = clampFloat(pattern_[p][nextTick].shift.load(std::memory_order_relaxed), -0.50f, 0.75f);
            if (shNext < 0.0f) {
                int32_t nextStep16 = nextTick / 2;
                double nextStep16Len = (nextStep16 % 2 == 0) ? (baseStep16Frames * (1.0 + curSwing))
                                                             : (baseStep16Frames * (1.0 - curSwing));
                float vel = pattern_[p][nextTick].velocity.load(std::memory_order_relaxed);
                uint8_t durTicks = std::max<uint8_t>(1, pattern_[p][nextTick].durationTicks.load(std::memory_order_relaxed));
                int32_t delay = std::max(0, static_cast<int32_t>(std::llround(tickLen + static_cast<double>(shNext) * nextStep16Len)));
                int32_t gateHold = (padConfigs_[p].mode == PlayMode::Gate || padConfigs_[p].mode == PlayMode::Loop)
                    ? std::max(64, static_cast<int32_t>(std::llround(static_cast<double>(durTicks) * (baseStep16Frames * 0.5))))
                    : 0;
                enqueueTrigger(p, vel, delay, gateHold);
            }
        }
    }

    // Metronome click on quarter-note downbeats (every 4 16th steps = 8 32nd ticks)
    if (metronomeEnabled_.load(std::memory_order_relaxed) && (tickIndex % 8 == 0)) {
        bool isDownbeat = (tickIndex % 32 == 0);
        float freq = isDownbeat ? 1760.0f : 880.0f;
        metronomePhase_ = 0.0f;
        metronomePhaseInc_ = 2.0f * 3.14159265359f * freq / static_cast<float>(sampleRate_);
        metronomeAmp_ = isDownbeat ? 0.80f : 0.50f;
        metronomeDecay_ = std::exp(-1.0f / (0.012f * static_cast<float>(sampleRate_))); // 12ms decay
    }
}

void AudioEngine::renderMetronome(float* buffer, int32_t frames) noexcept {
    if (metronomeAmp_ < 0.0005f) return;
    for (int32_t i = 0; i < frames; ++i) {
        float click = std::sin(metronomePhase_) * metronomeAmp_;
        metronomePhase_ += metronomePhaseInc_;
        if (metronomePhase_ > 2.0f * 3.14159265359f) {
            metronomePhase_ -= 2.0f * 3.14159265359f;
        }
        metronomeAmp_ *= metronomeDecay_;
        buffer[i * 2]     += click;
        buffer[i * 2 + 1] += click;
        if (metronomeAmp_ < 0.0005f) {
            metronomeAmp_ = 0.0f;
            break;
        }
    }
}

bool AudioEngine::setPlaying(bool play) noexcept {
    if (play) {
        currentPlayheadStep_.store(0, std::memory_order_relaxed);
        currentPlayheadFloat_.store(0.0f, std::memory_order_relaxed);
        // Reset wasPlaying_ state will happen cleanly on the audio thread when renderAudioChunk sees playing && !wasPlaying_
        if (isPlaying_.load(std::memory_order_relaxed)) {
            // Force restart from beat 1 if already playing
            isPlaying_.store(false, std::memory_order_release);
        }
        isPlaying_.store(true, std::memory_order_release);
    } else {
        isPlaying_.store(false, std::memory_order_release);
        isRecording_.store(false, std::memory_order_relaxed);
        currentPlayheadStep_.store(0, std::memory_order_relaxed);
        currentPlayheadFloat_.store(0.0f, std::memory_order_relaxed);
    }
    return true;
}

bool AudioEngine::setRecording(bool rec) noexcept {
    isRecording_.store(rec, std::memory_order_relaxed);
    if (rec && !isPlaying_.load(std::memory_order_relaxed)) {
        setPlaying(true);
    }
    return true;
}

bool AudioEngine::setBpm(float bpm) noexcept {
    float clamped = std::max(40.0f, std::min(300.0f, bpm));
    bpm_.store(clamped, std::memory_order_relaxed);
    params_[PARAM_TEMPO].store(clamped, std::memory_order_relaxed);
    return true;
}

bool AudioEngine::setSwing(float swing) noexcept {
    float clamped = std::max(0.0f, std::min(0.75f, swing));
    swing_.store(clamped, std::memory_order_relaxed);
    params_[PARAM_SWING].store(clamped, std::memory_order_relaxed);
    return true;
}

bool AudioEngine::setPatternLength(int32_t length) noexcept {
    int32_t valid = (length >= 1 && length <= static_cast<int32_t>(MAX_STEPS)) ? length : 16;
    patternLength_.store(valid, std::memory_order_relaxed);
    return true;
}

bool AudioEngine::setStep(uint8_t pad, uint8_t step, bool active, float velocity) noexcept {
    if (pad >= NUM_PADS || step >= MAX_STEPS) return false;
    uint8_t tick = static_cast<uint8_t>(step * 2);
    pattern_[pad][tick].active.store(active ? 1 : 0, std::memory_order_relaxed);
    pattern_[pad][tick].velocity.store(std::max(0.01f, std::min(1.0f, velocity)), std::memory_order_relaxed);
    if (!active) {
        pattern_[pad][tick].shift.store(0.0f, std::memory_order_relaxed);
        pattern_[pad][tick].durationTicks.store(2, std::memory_order_relaxed);
    }
    patternVersion_.fetch_add(1, std::memory_order_relaxed);
    return true;
}

bool AudioEngine::setStepExtended(uint8_t pad, uint8_t tick, bool active, float velocity, float shift, uint8_t durationTicks) noexcept {
    if (pad >= NUM_PADS || tick >= MAX_TICKS) return false;
    pattern_[pad][tick].active.store(active ? 1 : 0, std::memory_order_relaxed);
    pattern_[pad][tick].velocity.store(std::max(0.01f, std::min(1.0f, velocity)), std::memory_order_relaxed);
    pattern_[pad][tick].shift.store(clampFloat(shift, -0.50f, 0.75f), std::memory_order_relaxed);
    pattern_[pad][tick].durationTicks.store(static_cast<uint8_t>(std::max<int>(1, std::min<int>(128, durationTicks))), std::memory_order_relaxed);
    patternVersion_.fetch_add(1, std::memory_order_relaxed);
    return true;
}

bool AudioEngine::setStepShift(uint8_t pad, uint8_t tick, float shift) noexcept {
    if (pad >= NUM_PADS || tick >= MAX_TICKS) return false;
    pattern_[pad][tick].shift.store(clampFloat(shift, -0.50f, 0.75f), std::memory_order_relaxed);
    patternVersion_.fetch_add(1, std::memory_order_relaxed);
    return true;
}

bool AudioEngine::getStep(uint8_t pad, uint8_t step, bool& outActive, float& outVelocity) const noexcept {
    if (pad >= NUM_PADS || step >= MAX_STEPS) {
        outActive = false;
        outVelocity = 0.0f;
        return false;
    }
    uint8_t tick = static_cast<uint8_t>(step * 2);
    outActive = (pattern_[pad][tick].active.load(std::memory_order_relaxed) != 0);
    outVelocity = pattern_[pad][tick].velocity.load(std::memory_order_relaxed);
    return true;
}

bool AudioEngine::getTick(uint8_t pad, uint8_t tick, bool& outActive, float& outVelocity, float& outShift, uint8_t& outDurTicks) const noexcept {
    if (pad >= NUM_PADS || tick >= MAX_TICKS) {
        outActive = false;
        outVelocity = 0.0f;
        outShift = 0.0f;
        outDurTicks = 2;
        return false;
    }
    outActive = (pattern_[pad][tick].active.load(std::memory_order_relaxed) != 0);
    outVelocity = pattern_[pad][tick].velocity.load(std::memory_order_relaxed);
    outShift = pattern_[pad][tick].shift.load(std::memory_order_relaxed);
    outDurTicks = pattern_[pad][tick].durationTicks.load(std::memory_order_relaxed);
    return true;
}

float AudioEngine::getStepShift(uint8_t pad, uint8_t tick) const noexcept {
    if (pad >= NUM_PADS || tick >= MAX_TICKS) return 0.0f;
    return pattern_[pad][tick].shift.load(std::memory_order_relaxed);
}

uint8_t AudioEngine::getStepDurationTicks(uint8_t pad, uint8_t tick) const noexcept {
    if (pad >= NUM_PADS || tick >= MAX_TICKS) return 2;
    return pattern_[pad][tick].durationTicks.load(std::memory_order_relaxed);
}

bool AudioEngine::applyPatternSnapshot(
    int32_t lengthSteps,
    int32_t count,
    const int32_t* pads,
    const int32_t* ticks,
    const float* velocities,
    const float* shifts,
    const int32_t* durationTicks) noexcept {
    int32_t validLen = (lengthSteps >= 1 && lengthSteps <= static_cast<int32_t>(MAX_STEPS)) ? lengthSteps : 16;
    patternLength_.store(validLen, std::memory_order_relaxed);

    for (size_t p = 0; p < NUM_PADS; ++p) {
        for (size_t t = 0; t < MAX_TICKS; ++t) {
            pattern_[p][t].active.store(0, std::memory_order_relaxed);
            pattern_[p][t].velocity.store(1.0f, std::memory_order_relaxed);
            pattern_[p][t].shift.store(0.0f, std::memory_order_relaxed);
            pattern_[p][t].durationTicks.store(2, std::memory_order_relaxed);
        }
    }

    if (count > 0 && pads && ticks && velocities && shifts && durationTicks) {
        for (int32_t i = 0; i < count; ++i) {
            int32_t p = pads[i];
            int32_t t = ticks[i];
            if (p >= 0 && p < static_cast<int32_t>(NUM_PADS) && t >= 0 && t < static_cast<int32_t>(MAX_TICKS)) {
                pattern_[p][t].active.store(1, std::memory_order_relaxed);
                pattern_[p][t].velocity.store(clampFloat(velocities[i], 0.01f, 1.0f), std::memory_order_relaxed);
                pattern_[p][t].shift.store(clampFloat(shifts[i], -0.50f, 0.75f), std::memory_order_relaxed);
                pattern_[p][t].durationTicks.store(static_cast<uint8_t>(std::max(1, std::min(128, durationTicks[i]))), std::memory_order_relaxed);
            }
        }
    }

    patternVersion_.fetch_add(1, std::memory_order_relaxed);
    return true;
}

bool AudioEngine::clearPattern() noexcept {
    for (size_t p = 0; p < NUM_PADS; ++p) {
        for (size_t t = 0; t < MAX_TICKS; ++t) {
            pattern_[p][t].active.store(0, std::memory_order_relaxed);
            pattern_[p][t].velocity.store(1.0f, std::memory_order_relaxed);
            pattern_[p][t].shift.store(0.0f, std::memory_order_relaxed);
            pattern_[p][t].durationTicks.store(2, std::memory_order_relaxed);
        }
    }
    patternVersion_.fetch_add(1, std::memory_order_relaxed);
    return true;
}

bool AudioEngine::clearPadPattern(uint8_t pad) noexcept {
    if (pad >= NUM_PADS) return false;
    for (size_t t = 0; t < MAX_TICKS; ++t) {
        pattern_[pad][t].active.store(0, std::memory_order_relaxed);
        pattern_[pad][t].velocity.store(1.0f, std::memory_order_relaxed);
        pattern_[pad][t].shift.store(0.0f, std::memory_order_relaxed);
        pattern_[pad][t].durationTicks.store(2, std::memory_order_relaxed);
    }
    patternVersion_.fetch_add(1, std::memory_order_relaxed);
    return true;
}

bool AudioEngine::loadPresetPattern(int32_t presetId) noexcept {
    auto setTickAtomic = [this](size_t p, size_t tick, uint8_t act, float vel) {
        pattern_[p][tick].active.store(act, std::memory_order_relaxed);
        pattern_[p][tick].velocity.store(vel, std::memory_order_relaxed);
        pattern_[p][tick].shift.store(0.0f, std::memory_order_relaxed);
        pattern_[p][tick].durationTicks.store(2, std::memory_order_relaxed);
    };
    clearPattern();
    switch (presetId) {
        case 0: // 8-Bit Boom-Bap
            initDefaultPattern();
            break;
        case 1: // Four-on-the-Floor Techno / House
            for (size_t s = 0; s < 16; s += 4) {
                setTickAtomic(0, s * 2, 1, 1.0f);
            }
            setTickAtomic(1, 4 * 2, 1, 0.95f);
            setTickAtomic(1, 12 * 2, 1, 0.95f);
            for (size_t s = 2; s < 16; s += 4) {
                setTickAtomic(3, s * 2, 1, 0.85f);
            }
            for (size_t s = 0; s < 16; ++s) {
                if (s % 4 != 2) {
                    setTickAtomic(2, s * 2, 1, 0.55f);
                }
            }
            patternVersion_.fetch_add(1, std::memory_order_relaxed);
            break;
        case 2: // Trap 808
            setTickAtomic(0, 0 * 2, 1, 1.0f);
            setTickAtomic(0, 7 * 2, 1, 0.85f);
            setTickAtomic(0, 10 * 2, 1, 0.90f);
            setTickAtomic(1, 4 * 2, 1, 1.0f);
            setTickAtomic(1, 12 * 2, 1, 1.0f);
            for (size_t s = 0; s < 16; ++s) {
                setTickAtomic(2, s * 2, 1, 0.70f);
            }
            setTickAtomic(3, 14 * 2, 1, 0.80f);
            patternVersion_.fetch_add(1, std::memory_order_relaxed);
            break;
        case 3: // Clear all
        default:
            break;
    }
    return true;
}

int32_t AudioEngine::getXRunCount() noexcept {
    std::unique_lock<std::mutex> lock(streamMutex_, std::try_to_lock);
    if (!lock.owns_lock() || !stream_ || !isRunning_.load(std::memory_order_acquire)) {
        return xrunCount_.load(std::memory_order_relaxed);
    }

    // Update latency safely off the real-time audio callback thread
    auto latencyRes = stream_->calculateLatencyMillis();
    if (latencyRes) {
        latencyMillis_.store(static_cast<float>(latencyRes.value()), std::memory_order_relaxed);
    } else if (sampleRate_ > 0) {
        float estMs = (static_cast<float>(bufferSizeInFrames_.load(std::memory_order_relaxed)) * 1000.0f)
            / static_cast<float>(sampleRate_);
        latencyMillis_.store(estMs, std::memory_order_relaxed);
    }

    auto result = stream_->getXRunCount();
    if (result) {
        int32_t currentXRuns = result.value();
        xrunCount_.store(currentXRuns, std::memory_order_relaxed);

        // Auto-raise buffer size by 1 burst ONLY after repeated xrun increments (>= 3)
        if (currentXRuns > lastKnownXRuns_) {
            repeatedXRunEvents_++;
            lastKnownXRuns_ = currentXRuns;
            if (repeatedXRunEvents_ >= 3) {
                repeatedXRunEvents_ = 0;
                int32_t currentBuf = stream_->getBufferSizeInFrames();
                int32_t maxBuf = stream_->getBufferCapacityInFrames();
                int32_t newBuf = std::min(maxBuf, currentBuf + framesPerBurst_);
                if (newBuf > currentBuf) {
                    stream_->setBufferSizeInFrames(newBuf);
                    bufferSizeInFrames_.store(stream_->getBufferSizeInFrames(), std::memory_order_relaxed);
                }
            }
        }
    }
    return xrunCount_.load(std::memory_order_relaxed);
}

void AudioEngine::onErrorBeforeClose(oboe::AudioStream *audioStream, oboe::Result error) {
    (void)error;
    if (stream_.get() == audioStream) {
        isRunning_.store(false, std::memory_order_release);
    }
}

void AudioEngine::onErrorAfterClose(oboe::AudioStream *audioStream, oboe::Result error) {
    {
        std::lock_guard<std::mutex> lock(streamMutex_);
        if (stream_.get() == audioStream) {
            isRunning_.store(false, std::memory_order_release);
            // Oboe has already closed audioStream before invoking onErrorAfterClose
            stream_.reset();
        }
    }
    if (error == oboe::Result::ErrorDisconnected && !shuttingDown_.load(std::memory_order_acquire)) {
        restartStream();
    }
}

// REAL-TIME AUDIO THREAD CALLBACK: Zero Lock, Zero Allocation, Zero JNI
oboe::DataCallbackResult AudioEngine::onAudioReady(
    oboe::AudioStream *audioStream,
    void *audioData,
    int32_t numFrames) noexcept {

    const auto startTime = std::chrono::steady_clock::now();
    float* outBuffer = static_cast<float*>(audioData);

    // 1. Drain command queue (capped to prevent audio thread starvation)
    EngineCommand cmd;
    size_t processedCommands = 0;
    while (processedCommands++ < MAX_COMMANDS_PER_BLOCK && commandQueue_.pop(cmd)) {
        switch (cmd.type) {
            case CommandType::NOTE_ON: {
                uint8_t pad = cmd.padIndex % NUM_PADS;
                const PadConfig& config = padConfigs_[pad];
                const SampleData* sample = padSamples_[pad];

                if (!sample || sample->frames <= 0) break;

                // 1.1 Choke Group Fast Release
                if (config.chokeGroup >= 0) {
                    for (size_t v = 0; v < VOICE_POOL_SIZE; ++v) {
                        if (voices_[v].active && voices_[v].chokeGroup == config.chokeGroup) {
                            voices_[v].fastRelease();
                        }
                    }
                }

                // 1.2 Find free voice or steal oldest active
                int32_t bestVoice = -1;
                uint64_t oldestAge = UINT64_MAX;

                for (size_t v = 0; v < VOICE_POOL_SIZE; ++v) {
                    if (!voices_[v].active) {
                        bestVoice = static_cast<int32_t>(v);
                        break;
                    }
                    if (voices_[v].age < oldestAge) {
                        oldestAge = voices_[v].age;
                        bestVoice = static_cast<int32_t>(v);
                    }
                }

                if (bestVoice >= 0) {
                    voices_[bestVoice].trigger(
                        pad,
                        config,
                        sample,
                        cmd.velocity,
                        static_cast<float>(sampleRate_),
                        ++voiceAgeCounter_
                    );
                }

                // Live recording quantization into 32nd-tick grid if recording & playing
                if (isRecording_.load(std::memory_order_relaxed) && isPlaying_.load(std::memory_order_relaxed)) {
                    float curBpm = std::max(40.0f, std::min(300.0f, bpm_.load(std::memory_order_relaxed)));
                    float curSwing = std::max(0.0f, std::min(0.75f, swing_.load(std::memory_order_relaxed)));
                    double baseStep16Frames = (static_cast<double>(sampleRate_) * 60.0) / (static_cast<double>(curBpm) * 4.0);
                    int32_t patLen = patternLength_.load(std::memory_order_relaxed);
                    if (patLen <= 0 || patLen > static_cast<int32_t>(MAX_STEPS)) patLen = 16;
                    int32_t totalTicks = patLen * 2;
                    int32_t step16 = currentTick_ / 2;
                    double tickLen = ((step16 % 2 == 0) ? (baseStep16Frames * (1.0 + curSwing))
                                                        : (baseStep16Frames * (1.0 - curSwing))) * 0.5;
                    int32_t targetTick = currentTick_;
                    if (tickLen > 0.0 && (stepFrameCounter_ / tickLen) >= 0.5) {
                        targetTick = (currentTick_ + 1) % totalTicks;
                    }
                    // Snap live pad hits cleanly to 16th-note boundaries unless odd 32nd is close
                    int32_t snappedTick = (targetTick + 1) / 2 * 2;
                    if (snappedTick >= totalTicks) snappedTick = 0;
                    pattern_[pad][snappedTick].active.store(1, std::memory_order_relaxed);
                    pattern_[pad][snappedTick].velocity.store(cmd.velocity, std::memory_order_relaxed);
                    pattern_[pad][snappedTick].shift.store(0.0f, std::memory_order_relaxed);
                    pattern_[pad][snappedTick].durationTicks.store(2, std::memory_order_relaxed);
                    patternVersion_.fetch_add(1, std::memory_order_relaxed);
                }
                break;
            }

            case CommandType::NOTE_OFF: {
                uint8_t pad = cmd.padIndex % NUM_PADS;
                for (size_t v = 0; v < VOICE_POOL_SIZE; ++v) {
                    if (voices_[v].active && voices_[v].padIndex == pad) {
                        voices_[v].noteOff();
                    }
                }
                break;
            }

            case CommandType::SWAP_SAMPLE: {
                uint8_t pad = cmd.padIndex % NUM_PADS;
                SampleData* oldSample = padSamples_[pad];

                for (size_t v = 0; v < VOICE_POOL_SIZE; ++v) {
                    if (voices_[v].active && voices_[v].padIndex == pad) {
                        voices_[v].fastRelease();
                    }
                }

                padSamples_[pad] = cmd.samplePtr;
                padConfigs_[pad].startFrame = 0;
                padConfigs_[pad].endFrame = cmd.samplePtr ? cmd.samplePtr->frames : 0;

                if (oldSample && !oldSample->isBuiltin) {
                    freeQueue_.push(oldSample);
                }
                break;
            }

            case CommandType::SET_PARAM: {
                if (cmd.paramId < MAX_PARAMS) {
                    params_[cmd.paramId].store(cmd.value, std::memory_order_relaxed);
                }
                break;
            }

            case CommandType::SET_PAD_PARAM: {
                uint8_t pad = cmd.padIndex % NUM_PADS;
                switch (cmd.paramId) {
                    case PAD_PARAM_MODE:
                        padConfigs_[pad].mode = static_cast<PlayMode>(static_cast<uint8_t>(cmd.value));
                        break;
                    case PAD_PARAM_PITCH:
                        padConfigs_[pad].pitchSemitones = cmd.value;
                        break;
                    case PAD_PARAM_GAIN:
                        padConfigs_[pad].gain = std::max(0.0f, std::min(2.0f, cmd.value));
                        break;
                    case PAD_PARAM_PAN:
                        padConfigs_[pad].pan = std::max(-1.0f, std::min(1.0f, cmd.value));
                        break;
                    case PAD_PARAM_ATTACK:
                        padConfigs_[pad].attackMs = std::max(2.0f, cmd.value);
                        break;
                    case PAD_PARAM_RELEASE:
                        padConfigs_[pad].releaseMs = std::max(2.0f, cmd.value);
                        break;
                    case PAD_PARAM_CHOKE:
                        padConfigs_[pad].chokeGroup = static_cast<int8_t>(cmd.value);
                        break;
                    case PAD_PARAM_START_FRAME: {
                        int32_t val = static_cast<int32_t>(cmd.value);
                        int32_t totalFrames = padSamples_[pad] ? padSamples_[pad]->frames : 0;
                        if (totalFrames > 0) {
                            padConfigs_[pad].startFrame = std::max(0, std::min(val, totalFrames - 1));
                            if (padConfigs_[pad].endFrame <= padConfigs_[pad].startFrame) {
                                padConfigs_[pad].endFrame = std::min(padConfigs_[pad].startFrame + 1, totalFrames);
                            }
                        } else {
                            padConfigs_[pad].startFrame = std::max(0, val);
                        }
                        for (size_t v = 0; v < VOICE_POOL_SIZE; ++v) {
                            if (voices_[v].active && voices_[v].padIndex == pad) {
                                voices_[v].startFrame = padConfigs_[pad].startFrame;
                                if (voices_[v].position < voices_[v].startFrame) {
                                    voices_[v].position = voices_[v].startFrame;
                                }
                            }
                        }
                        break;
                    }
                    case PAD_PARAM_END_FRAME: {
                        int32_t val = static_cast<int32_t>(cmd.value);
                        int32_t totalFrames = padSamples_[pad] ? padSamples_[pad]->frames : 0;
                        if (totalFrames > 0) {
                            padConfigs_[pad].endFrame = std::max(padConfigs_[pad].startFrame + 1, std::min(val, totalFrames));
                        } else {
                            padConfigs_[pad].endFrame = std::max(padConfigs_[pad].startFrame + 1, val);
                        }
                        for (size_t v = 0; v < VOICE_POOL_SIZE; ++v) {
                            if (voices_[v].active && voices_[v].padIndex == pad) {
                                voices_[v].endFrame = padConfigs_[pad].endFrame;
                                if (voices_[v].position >= voices_[v].endFrame) {
                                    if (voices_[v].mode == PlayMode::Loop) {
                                        voices_[v].position = voices_[v].startFrame;
                                    } else {
                                        voices_[v].fastRelease();
                                    }
                                }
                            }
                        }
                        break;
                    }
                    case PAD_PARAM_MIXER_CH: {
                        int8_t ch = static_cast<int8_t>(std::round(cmd.value));
                        padConfigs_[pad].mixerChannel = (ch >= 0 && ch < static_cast<int8_t>(NUM_MIXER_CHANNELS)) ? ch : -1;
                        break;
                    }
                    case PAD_PARAM_STRETCH_EN:
                        padConfigs_[pad].stretchEnabled = (cmd.value > 0.5f);
                        break;
                    case PAD_PARAM_STRETCH_BEATS:
                        padConfigs_[pad].stretchBeats = clampFloat(cmd.value, 0.25f, 64.0f);
                        break;
                }
                break;
            }

            case CommandType::STOP_ALL: {
                for (size_t v = 0; v < VOICE_POOL_SIZE; ++v) {
                    voices_[v].fastRelease();
                }
                break;
            }

            case CommandType::SET_STEP: {
                uint8_t p = cmd.padIndex % NUM_PADS;
                uint8_t tick = (cmd.stepIndex % MAX_STEPS) * 2;
                pattern_[p][tick].active.store(cmd.stepActive, std::memory_order_relaxed);
                pattern_[p][tick].velocity.store(std::max(0.01f, std::min(1.0f, cmd.velocity)), std::memory_order_relaxed);
                patternVersion_.fetch_add(1, std::memory_order_relaxed);
                break;
            }

            case CommandType::CLEAR_PATTERN: {
                clearPattern();
                break;
            }

            case CommandType::CLEAR_PAD_PATTERN: {
                clearPadPattern(cmd.padIndex % NUM_PADS);
                break;
            }

            case CommandType::LOAD_PRESET: {
                loadPresetPattern(static_cast<int32_t>(cmd.value));
                break;
            }

            case CommandType::SET_MIXER_SLOT: {
                uint8_t ch = cmd.padIndex;
                uint8_t sl = cmd.stepIndex;
                if (ch < NUM_MIXER_CHANNELS && sl < NUM_MIXER_SLOTS) {
                    MixerPluginSlotDsp& targetSlot = mixerChannels_[ch].slots[sl];
                    if (targetSlot.poolIndex >= 0) {
                        RetiredPoolItem ret;
                        ret.pluginType = static_cast<uint8_t>(targetSlot.activeType);
                        ret.poolIndex = targetSlot.poolIndex;
                        retiredPoolQueue_.push(ret);
                    }
                    targetSlot.activeType = static_cast<MixerPluginType>(cmd.stepActive);
                    targetSlot.poolIndex = cmd.poolIndex;
                    targetSlot.resetDsp();
                }
                break;
            }
        }
    }

    // 2. Render in <= MAX_AUDIO_CHUNK_FRAMES blocks for fixed stack/member bus routing
    int32_t offset = 0;
    float maxBlockPeak = 0.0f;
    const float sr = static_cast<float>(sampleRate_ > 0 ? sampleRate_ : 48000);

    while (offset < numFrames) {
        int32_t chunkFrames = std::min(static_cast<int32_t>(MAX_AUDIO_CHUNK_FRAMES), numFrames - offset);
        float* chunkOut = outBuffer + (offset * 2);
        renderAudioChunk(chunkOut, chunkFrames);

        for (int32_t i = 0; i < chunkFrames; ++i) {
            float m = std::max(std::abs(chunkOut[i * 2]), std::abs(chunkOut[i * 2 + 1]));
            if (m > maxBlockPeak) maxBlockPeak = m;
        }
        offset += chunkFrames;
    }

    // 3. Update atomic telemetry
    int32_t activeCount = 0;
    for (size_t v = 0; v < VOICE_POOL_SIZE; ++v) {
        if (voices_[v].active) activeCount++;
    }
    activeVoiceCount_.store(activeCount, std::memory_order_relaxed);
    peakLevel_.store(maxBlockPeak, std::memory_order_relaxed);

    const auto endTime = std::chrono::steady_clock::now();
    const float renderDurationSec = std::chrono::duration<float>(endTime - startTime).count();
    const float blockDurationSec = static_cast<float>(numFrames) / sr;
    const float load = (blockDurationSec > 0.0f) ? (renderDurationSec / blockDurationSec) : 0.0f;
    float prevLoad = cpuLoad_.load(std::memory_order_relaxed);
    cpuLoad_.store(prevLoad * 0.9f + load * 0.1f, std::memory_order_relaxed);

    (void)audioStream;

    // 4. Update per-pad playhead positions for real-time UI tracking
    float tempPlayhead[NUM_PADS];
    uint64_t latestVoiceAge[NUM_PADS];
    for (size_t p = 0; p < NUM_PADS; ++p) {
        tempPlayhead[p] = -1.0f;
        latestVoiceAge[p] = 0;
    }
    for (size_t v = 0; v < VOICE_POOL_SIZE; ++v) {
        if (voices_[v].active && voices_[v].sample && voices_[v].sample->frames > 0) {
            uint8_t p = voices_[v].padIndex;
            if (p < NUM_PADS && voices_[v].age >= latestVoiceAge[p]) {
                latestVoiceAge[p] = voices_[v].age;
                tempPlayhead[p] = static_cast<float>(voices_[v].position) / static_cast<float>(voices_[v].sample->frames);
            }
        }
    }
    for (size_t p = 0; p < NUM_PADS; ++p) {
        padPlayhead_[p].store(tempPlayhead[p], std::memory_order_relaxed);
    }

    return oboe::DataCallbackResult::Continue;
}

void AudioEngine::processMixerSlot(uint8_t chIdx, MixerPluginSlotDsp& slot, float* buf, int32_t frames, float sr, float alpha, const bool* padActive) noexcept {
    if (slot.activeType == MixerPluginType::NONE || slot.bypassed.load(std::memory_order_relaxed) != 0) {
        if (slot.activeType == MixerPluginType::SIDECHAIN) {
            for (int m = 0; m < 5; ++m) {
                slot.meterValues[m].store(0.0f, std::memory_order_relaxed);
            }
        }
        return;
    }

    const float p0 = slot.params[0].load(std::memory_order_relaxed);
    const float p1 = slot.params[1].load(std::memory_order_relaxed);
    const float p2 = slot.params[2].load(std::memory_order_relaxed);
    const float p3 = slot.params[3].load(std::memory_order_relaxed);
    const float p4 = slot.params[4].load(std::memory_order_relaxed);
    const float p5 = slot.params[5].load(std::memory_order_relaxed);

    switch (slot.activeType) {
        case MixerPluginType::FILTER: {
            float cutoffHz = 20.0f * std::pow(1000.0f, clampFloat(p0, 0.0f, 1.0f)); // 20Hz..20kHz exponential
            float res = clampFloat(p1 * 0.92f, 0.0f, 0.92f);
            float typeVal = (p2 >= 0.5f) ? 1.0f : 0.0f;
            for (int32_t i = 0; i < frames; ++i) {
                slot.svf.processSample(buf[i * 2], buf[i * 2 + 1], cutoffHz, res, typeVal, p3, 0.0f, sr, alpha);
            }
            break;
        }
        case MixerPluginType::EQ3: {
            float lowDb  = (p0 - 0.5f) * 24.0f; // -12 .. +12 dB
            float midDb  = (p1 - 0.5f) * 24.0f;
            float highDb = (p2 - 0.5f) * 24.0f;
            float midHz  = 180.0f * std::pow(35.0f, clampFloat(p3, 0.0f, 1.0f));
            slot.eq3.processBlock(buf, frames, 100.0f, lowDb, midHz, midDb, 1.4f, 6500.0f, highDb, true, sr);
            break;
        }
        case MixerPluginType::COMPRESSOR: {
            float thresh = -40.0f + p0 * 40.0f;
            float ratio  = 1.0f + p1 * 19.0f;
            float makeup = p2 * 18.0f;
            for (int32_t i = 0; i < frames; ++i) {
                slot.comp.processSample(buf[i * 2], buf[i * 2 + 1], thresh, ratio, 8.0f, 90.0f, makeup, p3, 0.0f, sr, alpha);
            }
            break;
        }
        case MixerPluginType::SATURATOR: {
            float drive = 1.0f + p0 * 9.0f;
            float toneCoeff = 0.08f + clampFloat(p1, 0.0f, 1.0f) * 0.90f;
            float outGain = 0.25f + p2 * 1.0f;
            for (int32_t i = 0; i < frames; ++i) {
                float dryL = buf[i * 2];
                float dryR = buf[i * 2 + 1];
                float satL = std::tanh(dryL * drive);
                float satR = std::tanh(dryR * drive);
                slot.toneLpL = sanitizeFloat(slot.toneLpL + (satL - slot.toneLpL) * toneCoeff);
                slot.toneLpR = sanitizeFloat(slot.toneLpR + (satR - slot.toneLpR) * toneCoeff);
                buf[i * 2]     = dryL * (1.0f - p3) + slot.toneLpL * outGain * p3;
                buf[i * 2 + 1] = dryR * (1.0f - p3) + slot.toneLpR * outGain * p3;
            }
            break;
        }
        case MixerPluginType::BITCRUSHER: {
            float rateDown = 1.0f + p1 * 31.0f;
            float outGain  = 0.2f + p2 * 1.0f;
            for (int32_t i = 0; i < frames; ++i) {
                float l = buf[i * 2];
                float r = buf[i * 2 + 1];
                slot.crusher.processSample(l, r, p0, rateDown, p3, 0.0f, alpha);
                buf[i * 2]     = l * outGain;
                buf[i * 2 + 1] = r * outGain;
            }
            break;
        }
        case MixerPluginType::DELAY: {
            int16_t pidx = slot.poolIndex;
            if (pidx >= 0 && static_cast<size_t>(pidx) < MAX_CHAN_DELAY_POOL) {
                delayPool_[pidx].processBlock(buf, frames, p0, p1, p2, p3, sr, alpha);
            }
            break;
        }
        case MixerPluginType::REVERB: {
            int16_t pidx = slot.poolIndex;
            if (pidx >= 0 && static_cast<size_t>(pidx) < MAX_CHAN_REVERB_POOL) {
                float boostWidth = 0.5f + p2 * 1.5f;
                for (int32_t i = 0; i < frames; ++i) {
                    float l = buf[i * 2];
                    float r = buf[i * 2 + 1];
                    reverbPool_[pidx].processSample(l, r, p0, p1, clampFloat(p3 * boostWidth, 0.0f, 1.0f), 0.0f, alpha);
                    buf[i * 2]     = l;
                    buf[i * 2 + 1] = r;
                }
            }
            break;
        }
        case MixerPluginType::CHORUS: {
            int16_t pidx = slot.poolIndex;
            if (pidx >= 0 && static_cast<size_t>(pidx) < MAX_CHAN_CHORUS_POOL) {
                chorusPool_[pidx].processBlock(buf, frames, p0, p1, p2, p3, sr, alpha);
            }
            break;
        }
        case MixerPluginType::AUTOPAN: {
            float rateHz = 0.2f + p0 * 9.8f;
            float depth  = clampFloat(p1, 0.0f, 1.0f);
            float tremMix = clampFloat(p2, 0.0f, 1.0f);
            for (int32_t i = 0; i < frames; ++i) {
                slot.lfoPhase += rateHz / sr;
                if (slot.lfoPhase >= 1.0f) slot.lfoPhase -= 1.0f;
                float mod = 0.5f * (1.0f + std::sin(2.0f * kPi * slot.lfoPhase));
                float panL = 1.0f - depth * mod;
                float panR = 1.0f - depth * (1.0f - mod);
                float tremG = 1.0f - depth * mod;
                float gL = panL * (1.0f - tremMix) + tremG * tremMix;
                float gR = panR * (1.0f - tremMix) + tremG * tremMix;
                float dryL = buf[i * 2];
                float dryR = buf[i * 2 + 1];
                buf[i * 2]     = dryL * (1.0f - p3) + (dryL * gL) * p3;
                buf[i * 2 + 1] = dryR * (1.0f - p3) + (dryR * gR) * p3;
            }
            break;
        }
        case MixerPluginType::LIMITER: {
            float ceiling = std::pow(10.0f, (-12.0f + p0 * 12.0f) * 0.05f);
            float inGain  = std::pow(10.0f, (p1 * 12.0f) * 0.05f);
            float relSec  = 0.02f + p2 * 0.28f;
            float relCoeff = 1.0f - std::exp(-1.0f / (relSec * sr));
            for (int32_t i = 0; i < frames; ++i) {
                float dryL = buf[i * 2];
                float dryR = buf[i * 2 + 1];
                float xL = dryL * inGain;
                float xR = dryR * inGain;
                float peak = std::max(std::abs(xL), std::abs(xR));
                float targetEnv = (peak > ceiling && peak > 1e-6f) ? (ceiling / peak) : 1.0f;
                if (targetEnv < slot.limiterEnv) {
                    slot.limiterEnv = targetEnv; // zero-latency brickwall attack
                } else {
                    slot.limiterEnv += (targetEnv - slot.limiterEnv) * relCoeff;
                }
                float limL = xL * slot.limiterEnv;
                float limR = xR * slot.limiterEnv;
                buf[i * 2]     = dryL * (1.0f - p3) + limL * p3;
                buf[i * 2 + 1] = dryR * (1.0f - p3) + limR * p3;
            }
            break;
        }
        case MixerPluginType::SIDECHAIN: {
            int16_t pidx = slot.poolIndex;
            if (pidx >= 0 && static_cast<size_t>(pidx) < MAX_CHAN_SIDECHAIN_POOL) {
                // Decode Key Source from p5: 0=OFF, 1..10=CH 1..10, 11..26=PAD 1..16
                int32_t srcCode = static_cast<int32_t>(std::round(clampFloat(p5, 0.0f, 1.0f) * 26.0f));
                const float* keyPtr = nullptr;
                bool hasKey = false;

                if (srcCode >= 1 && srcCode <= static_cast<int32_t>(NUM_MIXER_CHANNELS)) {
                    int32_t kCh = srcCode - 1;
                    // Prevent self-feedback loop if keying on the exact same channel dry signal unless intended:
                    // reading sidechainChannelDry_[kCh] reads the pre-insert dry mix, so even self-key is safe & stable!
                    if (kCh != static_cast<int32_t>(chIdx) && sidechainChannelHasSignal_[kCh]) {
                        keyPtr = sidechainChannelDry_[kCh];
                        hasKey = true;
                    }
                } else if (srcCode >= 11 && srcCode <= 26) {
                    int32_t kPad = srcCode - 11;
                    if (kPad >= 0 && kPad < static_cast<int32_t>(NUM_PADS) && padActive && padActive[kPad]) {
                        keyPtr = padMixBuffers_[kPad];
                        hasKey = true;
                    }
                }

                sidechainPool_[pidx].processBlock(buf, keyPtr, hasKey, frames, p0, p1, p2, p3, p4, sr, alpha);
                slot.meterValues[0].store(sidechainPool_[pidx].meterBroad, std::memory_order_relaxed);
                for (int b = 0; b < 4; ++b) {
                    slot.meterValues[1 + b].store(sidechainPool_[pidx].meterBands[b], std::memory_order_relaxed);
                }
            }
            break;
        }
        case MixerPluginType::URBAN: {
            // URBAN: adaptive sidechain ducker
            // p0 SENS, p1 DEPTH, p2 ATT (1..30ms), p3 REL (20..400ms), p4 ADAPT, p5 SOURCE (same codes as SIDECHAIN)
            int32_t srcCode = static_cast<int32_t>(std::round(clampFloat(p5, 0.0f, 1.0f) * 26.0f));
            const float* keyPtr = nullptr;
            bool hasKey = false;
            if (srcCode >= 1 && srcCode <= static_cast<int32_t>(NUM_MIXER_CHANNELS)) {
                int32_t kCh = srcCode - 1;
                if (kCh != static_cast<int32_t>(chIdx) && sidechainChannelHasSignal_[kCh]) {
                    keyPtr = sidechainChannelDry_[kCh];
                    hasKey = true;
                }
            } else if (srcCode >= 11 && srcCode <= 26) {
                int32_t kPad = srcCode - 11;
                if (kPad >= 0 && kPad < static_cast<int32_t>(NUM_PADS) && padActive && padActive[kPad]) {
                    keyPtr = padMixBuffers_[kPad];
                    hasKey = true;
                }
            }

            const float threshLin = std::pow(10.0f, (-2.0f - clampFloat(p0, 0.0f, 1.0f) * 42.0f) * 0.05f);
            const float depth = clampFloat(p1, 0.0f, 1.0f);
            const float adapt = clampFloat(p4, 0.0f, 1.0f);
            const float attCoeff = 1.0f - std::exp(-1.0f / (0.001f * (1.0f + clampFloat(p2, 0.0f, 1.0f) * 29.0f) * sr));
            const float relBaseMs = 20.0f + clampFloat(p3, 0.0f, 1.0f) * 380.0f;
            const float fastRise = 1.0f - std::exp(-1.0f / (0.0005f * sr));  // 0.5 ms key rise
            const float fastCoeff = 1.0f - std::exp(-1.0f / (0.002f * sr));   // 2 ms key fall
            const float slowCoeff = 1.0f - std::exp(-1.0f / (0.300f * sr));   // 300 ms program level

            for (int32_t i = 0; i < frames; ++i) {
                float kPeak = 0.0f;
                if (hasKey) {
                    kPeak = std::max(std::abs(keyPtr[i * 2]), std::abs(keyPtr[i * 2 + 1]));
                }
                slot.urbanEnvFast += (kPeak - slot.urbanEnvFast) * ((kPeak > slot.urbanEnvFast) ? fastRise : fastCoeff);
                slot.urbanEnvSlow += (slot.urbanEnvFast - slot.urbanEnvSlow) * slowCoeff;

                // Adaptive release: transient-heavy key -> shorter release, steady key -> longer release
                float transient = clampFloat((slot.urbanEnvFast - slot.urbanEnvSlow) / (slot.urbanEnvSlow + 1e-4f), 0.0f, 1.0f);
                float relScale = clampFloat(1.0f + adapt * (1.0f - 2.0f * transient), 0.25f, 2.0f);
                float relCoeff = 1.0f - std::exp(-1.0f / (0.001f * relBaseMs * relScale * sr));

                float target = 0.0f;
                if (slot.urbanEnvFast > threshLin) {
                    float over = (slot.urbanEnvFast - threshLin) / std::max(0.01f, slot.urbanEnvFast + threshLin * 0.25f);
                    target = clampFloat(over * 1.6f * depth, 0.0f, 0.96f * depth);
                }
                slot.urbanGr += (target - slot.urbanGr) * ((target > slot.urbanGr) ? attCoeff : relCoeff);

                float g = 1.0f - slot.urbanGr;
                buf[i * 2]     *= g;
                buf[i * 2 + 1] *= g;
            }
            break;
        }
        case MixerPluginType::NONE:
        default:
            break;
    }
}

void AudioEngine::renderAudioChunk(float* chunkOut, int32_t chunkFrames) noexcept {
    const float sr = static_cast<float>(sampleRate_ > 0 ? sampleRate_ : 48000);
    const float alpha = 1.0f - std::exp(-1.0f / (0.010f * sr));
    const float curBpm = std::max(40.0f, std::min(300.0f, bpm_.load(std::memory_order_relaxed)));

    std::memset(chunkOut, 0, static_cast<size_t>(chunkFrames) * 2 * sizeof(float));

    bool padActive[NUM_PADS]{false};
    for (size_t v = 0; v < VOICE_POOL_SIZE; ++v) {
        if (voices_[v].active) {
            uint8_t p = voices_[v].padIndex % NUM_PADS;
            if (!padActive[p]) {
                std::memset(padMixBuffers_[p], 0, static_cast<size_t>(chunkFrames) * 2 * sizeof(float));
                padActive[p] = true;
            }
        }
    }

    // 1. Render Voices & Sequencer timing into per-pad mix buffers (sample-accurate 32nd ticks + micro-shift)
    bool playing = isPlaying_.load(std::memory_order_acquire);
    if (!playing) {
        if (wasPlaying_) {
            wasPlaying_ = false;
            clearScheduledTriggers();
            for (size_t v = 0; v < VOICE_POOL_SIZE; ++v) {
                activeGateFrames_[v] = 0;
            }
        }
        for (size_t v = 0; v < VOICE_POOL_SIZE; ++v) {
            if (voices_[v].active) {
                uint8_t p = voices_[v].padIndex % NUM_PADS;
                voices_[v].renderAdd(padMixBuffers_[p], chunkFrames, curBpm);
            }
        }
    } else {
        float liveBpm = curBpm;
        float curSwing = std::max(0.0f, std::min(0.75f, swing_.load(std::memory_order_relaxed)));
        double baseStep16Frames = (static_cast<double>(sr) * 60.0) / (static_cast<double>(liveBpm) * 4.0);
        int32_t patLen = patternLength_.load(std::memory_order_relaxed);
        if (patLen <= 0 || patLen > static_cast<int32_t>(MAX_STEPS)) patLen = 16;
        int32_t totalTicks = patLen * 2;

        if (!wasPlaying_) {
            wasPlaying_ = true;
            currentTick_ = 0;
            stepFrameCounter_ = 0.0;
            clearScheduledTriggers();
            for (size_t v = 0; v < VOICE_POOL_SIZE; ++v) {
                activeGateFrames_[v] = 0;
            }
            currentPlayheadStep_.store(0, std::memory_order_relaxed);
            currentPlayheadFloat_.store(0.0f, std::memory_order_relaxed);
            scheduleTickBoundary(0, baseStep16Frames, curSwing, totalTicks);
        }

        int32_t framesRendered = 0;
        while (framesRendered < chunkFrames) {
            // Fire any scheduled micro-shifted triggers whose countdown hit <= 0
            for (size_t s = 0; s < MAX_SCHEDULED_TRIGGERS; ++s) {
                if (scheduledTriggers_[s].used && scheduledTriggers_[s].delayFrames <= 0) {
                    triggerPadImmediate(
                        scheduledTriggers_[s].pad,
                        scheduledTriggers_[s].velocity,
                        scheduledTriggers_[s].gateHoldFrames
                    );
                    scheduledTriggers_[s].used = false;
                }
            }

            int32_t step16 = currentTick_ / 2;
            double curStep16Len = (step16 % 2 == 0) ? (baseStep16Frames * (1.0 + curSwing))
                                                    : (baseStep16Frames * (1.0 - curSwing));
            double tickLen = std::max(1.0, curStep16Len * 0.5);

            int32_t framesLeftInTick = static_cast<int32_t>(std::ceil(tickLen - stepFrameCounter_));
            if (framesLeftInTick <= 0) framesLeftInTick = 1;

            int32_t framesThisSlice = std::min(chunkFrames - framesRendered, framesLeftInTick);

            // Split slice at nearest scheduled micro-shift trigger for sample-exact timing
            for (size_t s = 0; s < MAX_SCHEDULED_TRIGGERS; ++s) {
                if (scheduledTriggers_[s].used && scheduledTriggers_[s].delayFrames > 0) {
                    if (scheduledTriggers_[s].delayFrames < framesThisSlice) {
                        framesThisSlice = scheduledTriggers_[s].delayFrames;
                    }
                }
            }
            // Split slice at nearest active Gate note-off
            for (size_t v = 0; v < VOICE_POOL_SIZE; ++v) {
                if (voices_[v].active && activeGateFrames_[v] > 0 && activeGateFrames_[v] < framesThisSlice) {
                    framesThisSlice = activeGateFrames_[v];
                }
            }
            if (framesThisSlice <= 0) framesThisSlice = 1;

            for (size_t v = 0; v < VOICE_POOL_SIZE; ++v) {
                if (voices_[v].active) {
                    uint8_t p = voices_[v].padIndex % NUM_PADS;
                    if (!padActive[p]) {
                        std::memset(padMixBuffers_[p], 0, static_cast<size_t>(chunkFrames) * 2 * sizeof(float));
                        padActive[p] = true;
                    }
                    voices_[v].renderAdd(padMixBuffers_[p] + (framesRendered * 2), framesThisSlice, liveBpm);
                    if (activeGateFrames_[v] > 0) {
                        activeGateFrames_[v] -= framesThisSlice;
                        if (activeGateFrames_[v] <= 0) {
                            activeGateFrames_[v] = 0;
                            voices_[v].noteOff();
                        }
                    }
                } else {
                    activeGateFrames_[v] = 0;
                }
            }

            renderMetronome(chunkOut + (framesRendered * 2), framesThisSlice);

            // Advance countdowns for pending shifted triggers
            for (size_t s = 0; s < MAX_SCHEDULED_TRIGGERS; ++s) {
                if (scheduledTriggers_[s].used) {
                    scheduledTriggers_[s].delayFrames -= framesThisSlice;
                }
            }

            framesRendered += framesThisSlice;
            stepFrameCounter_ += framesThisSlice;

            if (stepFrameCounter_ >= tickLen) {
                stepFrameCounter_ -= tickLen;
                currentTick_ = (currentTick_ + 1) % totalTicks;
                currentPlayheadStep_.store(currentTick_ / 2, std::memory_order_relaxed);
                scheduleTickBoundary(currentTick_, baseStep16Frames, curSwing, totalTicks);
            }
        }

        // Store smooth continuous 16th-step playhead position (0.0 .. patternLength)
        int32_t step16 = currentTick_ / 2;
        double curStep16Len = (step16 % 2 == 0) ? (baseStep16Frames * (1.0 + curSwing))
                                                : (baseStep16Frames * (1.0 - curSwing));
        double tickLen = std::max(1.0, curStep16Len * 0.5);
        double frac = std::max(0.0, std::min(0.999, stepFrameCounter_ / tickLen));
        currentPlayheadFloat_.store(static_cast<float>(currentTick_ + frac) * 0.5f, std::memory_order_relaxed);
    }

    // Check which mixer channels have pad audio OR active time-based FX tails (Delay/Reverb/Chorus)
    bool channelActive[NUM_MIXER_CHANNELS]{false};
    for (size_t c = 0; c < NUM_MIXER_CHANNELS; ++c) {
        bool hasTailFx = false;
        for (size_t s = 0; s < NUM_MIXER_SLOTS; ++s) {
            auto t = mixerChannels_[c].slots[s].activeType;
            if (t == MixerPluginType::DELAY || t == MixerPluginType::REVERB || t == MixerPluginType::CHORUS) {
                hasTailFx = true;
                break;
            }
        }
        if (hasTailFx) {
            std::memset(channelMixBuffers_[c], 0, static_cast<size_t>(chunkFrames) * 2 * sizeof(float));
            channelActive[c] = true;
        }
    }

    // 2. Apply Per-Pad 3-Band EQ & Route each Pad to MAIN (-1) or Mixer Channel (0..9)
    for (size_t p = 0; p < NUM_PADS; ++p) {
        if (!padActive[p]) continue;

        float* pBuf = padMixBuffers_[p];
        bool eqEn = (padEqParams_[p].enabled.load(std::memory_order_relaxed) != 0);
        padEqDsps_[p].processBlock(
            pBuf,
            chunkFrames,
            padEqParams_[p].lowFreq.load(std::memory_order_relaxed),
            padEqParams_[p].lowGainDb.load(std::memory_order_relaxed),
            padEqParams_[p].midFreq.load(std::memory_order_relaxed),
            padEqParams_[p].midGainDb.load(std::memory_order_relaxed),
            padEqParams_[p].midQ.load(std::memory_order_relaxed),
            padEqParams_[p].highFreq.load(std::memory_order_relaxed),
            padEqParams_[p].highGainDb.load(std::memory_order_relaxed),
            eqEn,
            sr
        );

        int8_t destCh = padConfigs_[p].mixerChannel;
        if (destCh >= 0 && destCh < static_cast<int8_t>(NUM_MIXER_CHANNELS)) {
            if (!channelActive[destCh]) {
                std::memset(channelMixBuffers_[destCh], 0, static_cast<size_t>(chunkFrames) * 2 * sizeof(float));
                channelActive[destCh] = true;
            }
            float* cBuf = channelMixBuffers_[destCh];
            for (int32_t i = 0; i < chunkFrames * 2; ++i) {
                cBuf[i] += pBuf[i];
            }
        } else {
            for (int32_t i = 0; i < chunkFrames * 2; ++i) {
                chunkOut[i] += pBuf[i];
            }
        }
    }

    // 3. Snapshot pre-insert channel dry buses for cross-channel Sidechain Keying
    for (size_t c = 0; c < NUM_MIXER_CHANNELS; ++c) {
        sidechainChannelHasSignal_[c] = channelActive[c];
        if (channelActive[c]) {
            std::memcpy(sidechainChannelDry_[c], channelMixBuffers_[c], static_cast<size_t>(chunkFrames) * 2 * sizeof(float));
        }
    }

    // 4. Process 10 Mixer Channels (10 Insert Plugin Slots per channel + Mute/Solo/Vol/Pan -> Main)
    bool anySolo = false;
    for (size_t c = 0; c < NUM_MIXER_CHANNELS; ++c) {
        if (mixerChannels_[c].solo.load(std::memory_order_relaxed) != 0) {
            anySolo = true;
            break;
        }
    }

    for (size_t c = 0; c < NUM_MIXER_CHANNELS; ++c) {
        MixerChannelDsp& ch = mixerChannels_[c];
        if (!channelActive[c]) {
            float prevPeak = ch.peakLevel.load(std::memory_order_relaxed);
            float prevL = ch.peakLevelL.load(std::memory_order_relaxed);
            float prevR = ch.peakLevelR.load(std::memory_order_relaxed);
            ch.peakLevel.store(prevPeak > 0.0005f ? prevPeak * 0.88f : 0.0f, std::memory_order_relaxed);
            ch.peakLevelL.store(prevL > 0.0005f ? prevL * 0.88f : 0.0f, std::memory_order_relaxed);
            ch.peakLevelR.store(prevR > 0.0005f ? prevR * 0.88f : 0.0f, std::memory_order_relaxed);
            continue;
        }

        float* cBuf = channelMixBuffers_[c];
        for (size_t sl = 0; sl < NUM_MIXER_SLOTS; ++sl) {
            processMixerSlot(static_cast<uint8_t>(c), ch.slots[sl], cBuf, chunkFrames, sr, alpha, padActive);
        }

        bool isMuted = (ch.mute.load(std::memory_order_relaxed) != 0) ||
                       (anySolo && ch.solo.load(std::memory_order_relaxed) == 0);
        float vol = isMuted ? 0.0f : ch.volume.load(std::memory_order_relaxed);
        float pan = ch.pan.load(std::memory_order_relaxed);
        float panRad = (pan + 1.0f) * (0.25f * kPi);
        float targetGL = std::cos(panRad) * vol * 1.41421356f;
        float targetGR = std::sin(panRad) * vol * 1.41421356f;

        float chPeakL = 0.0f;
        float chPeakR = 0.0f;
        for (int32_t i = 0; i < chunkFrames; ++i) {
            ch.smoothGainL += (targetGL - ch.smoothGainL) * alpha;
            ch.smoothGainR += (targetGR - ch.smoothGainR) * alpha;
            float outL = cBuf[i * 2]     * ch.smoothGainL;
            float outR = cBuf[i * 2 + 1] * ch.smoothGainR;
            chunkOut[i * 2]     += outL;
            chunkOut[i * 2 + 1] += outR;
            float aL = std::abs(outL);
            float aR = std::abs(outR);
            if (aL > chPeakL) chPeakL = aL;
            if (aR > chPeakR) chPeakR = aR;
        }
        float chPeak = std::max(chPeakL, chPeakR);
        float prevPeak = ch.peakLevel.load(std::memory_order_relaxed);
        float prevL = ch.peakLevelL.load(std::memory_order_relaxed);
        float prevR = ch.peakLevelR.load(std::memory_order_relaxed);
        ch.peakLevel.store(std::max(chPeak, prevPeak * 0.90f), std::memory_order_relaxed);
        ch.peakLevelL.store(std::max(chPeakL, prevL * 0.90f), std::memory_order_relaxed);
        ch.peakLevelR.store(std::max(chPeakR, prevR * 0.90f), std::memory_order_relaxed);
    }

    // 5. Master Effects Chain Processing (In-place on chunkOut)
    const float targetGain = params_[PARAM_MASTER_GAIN].load(std::memory_order_relaxed);
    const float targetDrive = params_[PARAM_DRIVE].load(std::memory_order_relaxed);

    const float fCutoff = params_[PARAM_FILTER_CUTOFF].load(std::memory_order_relaxed);
    const float fRes    = params_[PARAM_FILTER_RES].load(std::memory_order_relaxed);
    const float fType   = params_[PARAM_FILTER_TYPE].load(std::memory_order_relaxed);
    const float fWet    = params_[PARAM_FILTER_WET].load(std::memory_order_relaxed);
    const float fBypass = params_[PARAM_FILTER_BYPASS].load(std::memory_order_relaxed);

    const float cDepth  = params_[PARAM_BITCRUSH].load(std::memory_order_relaxed);
    const float cRate   = params_[PARAM_CRUSH_RATE].load(std::memory_order_relaxed);
    const float cWet    = params_[PARAM_CRUSH_WET].load(std::memory_order_relaxed);
    const float cBypass = params_[PARAM_CRUSH_BYPASS].load(std::memory_order_relaxed);

    const float dTime   = params_[PARAM_DELAY].load(std::memory_order_relaxed);
    const float dFb     = params_[PARAM_DELAY_FEEDBACK].load(std::memory_order_relaxed);
    const float dWet    = params_[PARAM_DELAY_WET].load(std::memory_order_relaxed);
    const float dBypass = params_[PARAM_DELAY_BYPASS].load(std::memory_order_relaxed);

    const float rSize   = params_[PARAM_REVERB].load(std::memory_order_relaxed);
    const float rDamp   = params_[PARAM_REVERB_DAMP].load(std::memory_order_relaxed);
    const float rWet    = params_[PARAM_REVERB_WET].load(std::memory_order_relaxed);
    const float rBypass = params_[PARAM_REVERB_BYPASS].load(std::memory_order_relaxed);

    const float cmpThresh = params_[PARAM_COMP_THRESH].load(std::memory_order_relaxed);
    const float cmpRatio  = params_[PARAM_COMP_RATIO].load(std::memory_order_relaxed);
    const float cmpAtt    = params_[PARAM_COMP_ATTACK].load(std::memory_order_relaxed);
    const float cmpRel    = params_[PARAM_COMP_RELEASE].load(std::memory_order_relaxed);
    const float cmpMake   = params_[PARAM_COMP_MAKEUP].load(std::memory_order_relaxed);
    const float cmpWet    = params_[PARAM_COMP_WET].load(std::memory_order_relaxed);
    const float cmpBypass = params_[PARAM_COMP_BYPASS].load(std::memory_order_relaxed);

    float mPeakL = 0.0f;
    float mPeakR = 0.0f;
    for (int32_t i = 0; i < chunkFrames; ++i) {
        currentParams_[PARAM_MASTER_GAIN] += (targetGain - currentParams_[PARAM_MASTER_GAIN]) * alpha;
        currentParams_[PARAM_DRIVE]       += (targetDrive - currentParams_[PARAM_DRIVE]) * alpha;

        float left  = chunkOut[i * 2]     * currentParams_[PARAM_MASTER_GAIN];
        float right = chunkOut[i * 2 + 1] * currentParams_[PARAM_MASTER_GAIN];

        filterFx_.processSample(left, right, fCutoff, fRes, fType, fWet, fBypass, sr, alpha);
        crushFx_.processSample(left, right, cDepth, cRate, cWet, cBypass, alpha);
        delayFx_.processSample(left, right, dTime, dFb, dWet, dBypass, sr, alpha);
        reverbFx_.processSample(left, right, rSize, rDamp, rWet, rBypass, alpha);
        compFx_.processSample(left, right, cmpThresh, cmpRatio, cmpAtt, cmpRel, cmpMake, cmpWet, cmpBypass, sr, alpha);

        float drive = currentParams_[PARAM_DRIVE];
        if (drive > 1.01f) {
            left  *= drive;
            right *= drive;
        }

        float finalL = std::tanh(left);
        float finalR = std::tanh(right);
        chunkOut[i * 2]     = finalL;
        chunkOut[i * 2 + 1] = finalR;
        float aL = std::abs(finalL);
        float aR = std::abs(finalR);
        if (aL > mPeakL) mPeakL = aL;
        if (aR > mPeakR) mPeakR = aR;
        // Feed the spectrum analyzer with the mono master
        {
            const int sw = specWrite_.load(std::memory_order_relaxed);
            specRing_[sw] = 0.5f * (finalL + finalR);
            specWrite_.store((sw + 1) & (kSpecRingSize - 1), std::memory_order_relaxed);
        }
    }
    float prevMasterL = masterPeakL_.load(std::memory_order_relaxed);
    float prevMasterR = masterPeakR_.load(std::memory_order_relaxed);
    masterPeakL_.store(std::max(mPeakL, prevMasterL * 0.90f), std::memory_order_relaxed);
    masterPeakR_.store(std::max(mPeakR, prevMasterR * 0.90f), std::memory_order_relaxed);
}
