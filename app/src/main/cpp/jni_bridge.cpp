#include <jni.h>
#include <memory>
#include <string>
#include "engine.h"

static std::unique_ptr<AudioEngine> sAudioEngine;

static AudioEngine* getEngine() {
    if (!sAudioEngine) {
        sAudioEngine = std::make_unique<AudioEngine>();
    }
    return sAudioEngine.get();
}

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_example_NativeEngine_ping(JNIEnv *env, jobject thiz) {
    return env->NewStringUTF("padengine v1.3 [Atomic Param Controls & DSP Smoothing] OK");
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_initEngine(JNIEnv *env, jobject thiz) {
    getEngine();
    return JNI_TRUE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeStart(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    return engine ? (engine->start() ? JNI_TRUE : JNI_FALSE) : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_example_NativeEngine_nativeStop(JNIEnv *env, jobject thiz) {
    if (sAudioEngine) {
        sAudioEngine->stop();
    }
}

JNIEXPORT void JNICALL
Java_com_example_NativeEngine_nativeSetPreferredAudioConfig(JNIEnv *env, jobject thiz, jint sampleRate, jint framesPerBurst) {
    AudioEngine* engine = getEngine();
    if (engine) {
        engine->setPreferredAudioConfig(sampleRate, framesPerBurst);
    }
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeRestartStream(JNIEnv *env, jobject thiz, jint sampleRate, jint framesPerBurst) {
    AudioEngine* engine = getEngine();
    if (!engine) return JNI_FALSE;
    engine->setPreferredAudioConfig(sampleRate, framesPerBurst);
    return engine->restartStreamSync() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeTriggerPad(JNIEnv *env, jobject thiz, jint index, jfloat velocity) {
    AudioEngine* engine = getEngine();
    if (engine) {
        return engine->triggerPad(static_cast<uint8_t>(index), velocity) ? JNI_TRUE : JNI_FALSE;
    }
    return JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeReleasePad(JNIEnv *env, jobject thiz, jint index) {
    AudioEngine* engine = getEngine();
    if (engine) {
        return engine->releasePad(static_cast<uint8_t>(index)) ? JNI_TRUE : JNI_FALSE;
    }
    return JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeSetParam(JNIEnv *env, jobject thiz, jint id, jfloat value) {
    AudioEngine* engine = getEngine();
    if (engine) {
        return engine->setParam(static_cast<uint8_t>(id), value) ? JNI_TRUE : JNI_FALSE;
    }
    return JNI_FALSE;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetParam(JNIEnv *env, jobject thiz, jint id) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getParam(static_cast<uint8_t>(id)) : 0.0f;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeSetPadParam(JNIEnv *env, jobject thiz, jint padIndex, jint paramId, jfloat value) {
    AudioEngine* engine = getEngine();
    if (engine) {
        return engine->setPadParam(static_cast<uint8_t>(padIndex), static_cast<uint8_t>(paramId), value) ? JNI_TRUE : JNI_FALSE;
    }
    return JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeLoadSample(JNIEnv *env, jobject thiz, jint padIndex, jobject byteBuffer, jint frames, jint sampleRate) {
    AudioEngine* engine = getEngine();
    if (!engine || !byteBuffer || frames <= 0) {
        return JNI_FALSE;
    }

    const float* interleavedData = static_cast<const float*>(env->GetDirectBufferAddress(byteBuffer));
    if (!interleavedData) {
        return JNI_FALSE;
    }

    // Allocate SampleData and float buffers on this CALLING thread (never on audio thread)
    auto* sample = new SampleData();
    sample->frames = frames;
    sample->sampleRate = sampleRate;
    sample->isBuiltin = false;
    sample->left = new float[frames];
    sample->right = new float[frames];

    // Copy and de-interleave stereo float PCM
    for (int32_t i = 0; i < frames; ++i) {
        sample->left[i] = interleavedData[i * 2];
        sample->right[i] = interleavedData[i * 2 + 1];
    }

    // Pre-touch memory pages on this calling thread
    volatile float dummy = 0.0f;
    for (int32_t f = 0; f < frames; f += 1024) {
        dummy += sample->left[f] + sample->right[f];
    }
    (void)dummy;

    // First reclaim any retired sample buffers
    engine->drainFreeQueue();

    // Publish pointer to the audio thread lock-free via command queue
    return engine->swapSample(static_cast<uint8_t>(padIndex), sample) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeClearPad(JNIEnv *env, jobject thiz, jint padIndex) {
    AudioEngine* engine = getEngine();
    if (engine) {
        engine->drainFreeQueue();
        return engine->swapSample(static_cast<uint8_t>(padIndex), nullptr) ? JNI_TRUE : JNI_FALSE;
    }
    return JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_example_NativeEngine_nativeDrainFreeQueue(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    if (engine) {
        engine->drainFreeQueue();
    }
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeIsPadLoaded(JNIEnv *env, jobject thiz, jint padIndex) {
    AudioEngine* engine = getEngine();
    return (engine && engine->isPadLoaded(static_cast<uint8_t>(padIndex))) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_com_example_NativeEngine_nativeGetPadFrames(JNIEnv *env, jobject thiz, jint padIndex) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getPadFrames(static_cast<uint8_t>(padIndex)) : 0;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeStopAll(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    if (engine) {
        return engine->stopAll() ? JNI_TRUE : JNI_FALSE;
    }
    return JNI_FALSE;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetLatencyMillis(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getLatencyMillis() : 0.0f;
}

JNIEXPORT jint JNICALL
Java_com_example_NativeEngine_nativeGetXRunCount(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getXRunCount() : 0;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetCpuLoad(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getCpuLoad() : 0.0f;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetPeakLevel(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getPeakLevel() : 0.0f;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeIsRunning(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    return (engine && engine->isRunning()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_com_example_NativeEngine_nativeGetBufferSize(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getBufferSize() : 0;
}

JNIEXPORT jint JNICALL
Java_com_example_NativeEngine_nativeGetSampleRate(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getSampleRate() : 0;
}

JNIEXPORT jint JNICALL
Java_com_example_NativeEngine_nativeGetActiveVoiceCount(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getActiveVoiceCount() : 0;
}

JNIEXPORT jint JNICALL
Java_com_example_NativeEngine_nativeGetPadMode(JNIEnv *env, jobject thiz, jint padIndex) {
    AudioEngine* engine = getEngine();
    return engine ? static_cast<jint>(engine->getPadConfig(static_cast<uint8_t>(padIndex)).mode) : 0;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetPadPitch(JNIEnv *env, jobject thiz, jint padIndex) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getPadConfig(static_cast<uint8_t>(padIndex)).pitchSemitones : 0.0f;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetPadGain(JNIEnv *env, jobject thiz, jint padIndex) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getPadConfig(static_cast<uint8_t>(padIndex)).gain : 0.9f;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetPadPan(JNIEnv *env, jobject thiz, jint padIndex) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getPadConfig(static_cast<uint8_t>(padIndex)).pan : 0.0f;
}

JNIEXPORT jint JNICALL
Java_com_example_NativeEngine_nativeGetPadChoke(JNIEnv *env, jobject thiz, jint padIndex) {
    AudioEngine* engine = getEngine();
    return engine ? static_cast<jint>(engine->getPadConfig(static_cast<uint8_t>(padIndex)).chokeGroup) : -1;
}

JNIEXPORT jint JNICALL
Java_com_example_NativeEngine_nativeGetPadStartFrame(JNIEnv *env, jobject thiz, jint padIndex) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getPadStartFrame(static_cast<uint8_t>(padIndex)) : 0;
}

JNIEXPORT jint JNICALL
Java_com_example_NativeEngine_nativeGetPadEndFrame(JNIEnv *env, jobject thiz, jint padIndex) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getPadEndFrame(static_cast<uint8_t>(padIndex)) : 0;
}

JNIEXPORT jint JNICALL
Java_com_example_NativeEngine_nativeGetPadSampleRate(JNIEnv *env, jobject thiz, jint padIndex) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getPadSampleRate(static_cast<uint8_t>(padIndex)) : 48000;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetPadPlayhead(JNIEnv *env, jobject thiz, jint padIndex) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getPadPlayhead(static_cast<uint8_t>(padIndex)) : -1.0f;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeSetPadBounds(JNIEnv *env, jobject thiz, jint padIndex, jint startFrame, jint endFrame) {
    AudioEngine* engine = getEngine();
    if (engine) {
        return engine->setPadBounds(static_cast<uint8_t>(padIndex), startFrame, endFrame) ? JNI_TRUE : JNI_FALSE;
    }
    return JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_com_example_NativeEngine_nativeFindZeroCrossing(JNIEnv *env, jobject thiz, jint padIndex, jint targetFrame, jint searchRadius) {
    AudioEngine* engine = getEngine();
    return engine ? engine->findZeroCrossing(static_cast<uint8_t>(padIndex), targetFrame, searchRadius) : targetFrame;
}

JNIEXPORT jfloatArray JNICALL
Java_com_example_NativeEngine_nativeGetWaveformPeaks(JNIEnv *env, jobject thiz, jint padIndex, jint numPoints) {
    AudioEngine* engine = getEngine();
    if (!engine || numPoints <= 0) {
        return nullptr;
    }

    int32_t totalValues = numPoints * 2;
    std::unique_ptr<float[]> tempBuf(new (std::nothrow) float[totalValues]);
    if (!tempBuf) {
        return nullptr;
    }

    if (!engine->getWaveformPeaks(static_cast<uint8_t>(padIndex), numPoints, tempBuf.get())) {
        return nullptr;
    }

    jfloatArray result = env->NewFloatArray(totalValues);
    if (!result) {
        return nullptr;
    }

    env->SetFloatArrayRegion(result, 0, totalValues, tempBuf.get());
    return result;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeNormalizeSample(JNIEnv *env, jobject thiz, jint padIndex) {
    AudioEngine* engine = getEngine();
    return (engine && engine->normalizeSample(static_cast<uint8_t>(padIndex))) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeReverseSample(JNIEnv *env, jobject thiz, jint padIndex) {
    AudioEngine* engine = getEngine();
    return (engine && engine->reverseSample(static_cast<uint8_t>(padIndex))) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeFadeSample(JNIEnv *env, jobject thiz, jint padIndex, jboolean isFadeIn, jint fadeFrames) {
    AudioEngine* engine = getEngine();
    return (engine && engine->fadeSample(static_cast<uint8_t>(padIndex), isFadeIn == JNI_TRUE, fadeFrames)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeSavePadToWav(JNIEnv *env, jobject thiz, jint padIndex, jstring filePath) {
    AudioEngine* engine = getEngine();
    if (!engine || !filePath) return JNI_FALSE;

    const char* pathStr = env->GetStringUTFChars(filePath, nullptr);
    if (!pathStr) return JNI_FALSE;

    bool result = engine->savePadToWav(static_cast<uint8_t>(padIndex), pathStr);
    env->ReleaseStringUTFChars(filePath, pathStr);
    return result ? JNI_TRUE : JNI_FALSE;
}

// ==========================================
// Sequencer & Live Recording JNI Bindings
// ==========================================

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeSetPlaying(JNIEnv *env, jobject thiz, jboolean play) {
    AudioEngine* engine = getEngine();
    return engine ? (engine->setPlaying(play == JNI_TRUE) ? JNI_TRUE : JNI_FALSE) : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeIsPlaying(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    return (engine && engine->isPlaying()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeSetRecording(JNIEnv *env, jobject thiz, jboolean rec) {
    AudioEngine* engine = getEngine();
    return engine ? (engine->setRecording(rec == JNI_TRUE) ? JNI_TRUE : JNI_FALSE) : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeIsRecording(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    return (engine && engine->isRecording()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeSetBpm(JNIEnv *env, jobject thiz, jfloat bpm) {
    AudioEngine* engine = getEngine();
    return engine ? (engine->setBpm(bpm) ? JNI_TRUE : JNI_FALSE) : JNI_FALSE;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetBpm(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getBpm() : 120.0f;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeSetSwing(JNIEnv *env, jobject thiz, jfloat swing) {
    AudioEngine* engine = getEngine();
    return engine ? (engine->setSwing(swing) ? JNI_TRUE : JNI_FALSE) : JNI_FALSE;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetSwing(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getSwing() : 0.0f;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeSetPatternLength(JNIEnv *env, jobject thiz, jint length) {
    AudioEngine* engine = getEngine();
    return engine ? (engine->setPatternLength(length) ? JNI_TRUE : JNI_FALSE) : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_com_example_NativeEngine_nativeGetPatternLength(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getPatternLength() : 16;
}

JNIEXPORT jint JNICALL
Java_com_example_NativeEngine_nativeGetCurrentStep(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getCurrentStep() : 0;
}

JNIEXPORT void JNICALL
Java_com_example_NativeEngine_nativeSetMetronome(JNIEnv *env, jobject thiz, jboolean enable) {
    AudioEngine* engine = getEngine();
    if (engine) {
        engine->setMetronome(enable == JNI_TRUE);
    }
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeIsMetronomeEnabled(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    return (engine && engine->isMetronomeEnabled()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeSetStep(JNIEnv *env, jobject thiz, jint pad, jint step, jboolean active, jfloat velocity) {
    AudioEngine* engine = getEngine();
    return (engine && engine->setStep(static_cast<uint8_t>(pad), static_cast<uint8_t>(step), active == JNI_TRUE, velocity)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeSetStepExtended(JNIEnv *env, jobject thiz, jint pad, jint tick, jboolean active, jfloat velocity, jfloat shift, jint durationTicks) {
    AudioEngine* engine = getEngine();
    return (engine && engine->setStepExtended(static_cast<uint8_t>(pad), static_cast<uint8_t>(tick), active == JNI_TRUE, velocity, shift, static_cast<uint8_t>(durationTicks))) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeSetStepShift(JNIEnv *env, jobject thiz, jint pad, jint tick, jfloat shift) {
    AudioEngine* engine = getEngine();
    return (engine && engine->setStepShift(static_cast<uint8_t>(pad), static_cast<uint8_t>(tick), shift)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeGetStepActive(JNIEnv *env, jobject thiz, jint pad, jint step) {
    AudioEngine* engine = getEngine();
    if (!engine) return JNI_FALSE;
    bool active = false;
    float vel = 0.0f;
    engine->getStep(static_cast<uint8_t>(pad), static_cast<uint8_t>(step), active, vel);
    return active ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetStepVelocity(JNIEnv *env, jobject thiz, jint pad, jint step) {
    AudioEngine* engine = getEngine();
    if (!engine) return 0.0f;
    bool active = false;
    float vel = 0.0f;
    engine->getStep(static_cast<uint8_t>(pad), static_cast<uint8_t>(step), active, vel);
    return vel;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetStepShift(JNIEnv *env, jobject thiz, jint pad, jint tick) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getStepShift(static_cast<uint8_t>(pad), static_cast<uint8_t>(tick)) : 0.0f;
}

JNIEXPORT jint JNICALL
Java_com_example_NativeEngine_nativeGetStepDurationTicks(JNIEnv *env, jobject thiz, jint pad, jint tick) {
    AudioEngine* engine = getEngine();
    return engine ? static_cast<jint>(engine->getStepDurationTicks(static_cast<uint8_t>(pad), static_cast<uint8_t>(tick))) : 2;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetPlayheadStepFloat(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getPlayheadStepFloat() : 0.0f;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeApplyPatternSnapshot(
    JNIEnv *env, jobject thiz,
    jint lengthSteps, jintArray padsArr, jintArray ticksArr,
    jfloatArray velArr, jfloatArray shiftArr, jintArray durArr) {
    AudioEngine* engine = getEngine();
    if (!engine) return JNI_FALSE;

    jint count = padsArr ? env->GetArrayLength(padsArr) : 0;
    if (count <= 0) {
        return engine->applyPatternSnapshot(lengthSteps, 0, nullptr, nullptr, nullptr, nullptr, nullptr) ? JNI_TRUE : JNI_FALSE;
    }

    jint* pads = env->GetIntArrayElements(padsArr, nullptr);
    jint* ticks = ticksArr ? env->GetIntArrayElements(ticksArr, nullptr) : nullptr;
    jfloat* vels = velArr ? env->GetFloatArrayElements(velArr, nullptr) : nullptr;
    jfloat* shifts = shiftArr ? env->GetFloatArrayElements(shiftArr, nullptr) : nullptr;
    jint* durs = durArr ? env->GetIntArrayElements(durArr, nullptr) : nullptr;

    bool ok = engine->applyPatternSnapshot(
        lengthSteps,
        count,
        reinterpret_cast<const int32_t*>(pads),
        reinterpret_cast<const int32_t*>(ticks),
        vels,
        shifts,
        reinterpret_cast<const int32_t*>(durs)
    );

    if (pads) env->ReleaseIntArrayElements(padsArr, pads, JNI_ABORT);
    if (ticks) env->ReleaseIntArrayElements(ticksArr, ticks, JNI_ABORT);
    if (vels) env->ReleaseFloatArrayElements(velArr, vels, JNI_ABORT);
    if (shifts) env->ReleaseFloatArrayElements(shiftArr, shifts, JNI_ABORT);
    if (durs) env->ReleaseIntArrayElements(durArr, durs, JNI_ABORT);

    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jfloatArray JNICALL
Java_com_example_NativeEngine_nativeExportActiveNotesFlat(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    if (!engine) return nullptr;

    // 5 floats per active note: pad, tick, velocity, shift, durationTicks
    // Stack buffer capped cleanly (max 256 notes = 1280 floats)
    constexpr int32_t MAX_EXPORT_NOTES = 256;
    float flat[MAX_EXPORT_NOTES * 5];
    int32_t count = 0;

    int32_t patLenSteps = engine->getPatternLength();
    int32_t maxTicks = std::min<int32_t>(MAX_TICKS, std::max<int32_t>(1, patLenSteps) * 2);

    // Note: use step/tick accessors cleanly without locking audio thread
    for (int32_t p = 0; p < static_cast<int32_t>(NUM_PADS) && count < MAX_EXPORT_NOTES; ++p) {
        for (int32_t t = 0; t < maxTicks && count < MAX_EXPORT_NOTES; ++t) {
            bool act = false;
            float vel = 1.0f;
            float sh = 0.0f;
            uint8_t dur = 2;
            engine->getTick(static_cast<uint8_t>(p), static_cast<uint8_t>(t), act, vel, sh, dur);
            if (act) {
                int32_t base = count * 5;
                flat[base]     = static_cast<float>(p);
                flat[base + 1] = static_cast<float>(t);
                flat[base + 2] = vel;
                flat[base + 3] = sh;
                flat[base + 4] = static_cast<float>(dur);
                count++;
            }
        }
    }

    jfloatArray out = env->NewFloatArray(count * 5);
    if (!out) return nullptr;
    if (count > 0) {
        env->SetFloatArrayRegion(out, 0, count * 5, flat);
    }
    return out;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeClearPattern(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    return (engine && engine->clearPattern()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeClearPadPattern(JNIEnv *env, jobject thiz, jint pad) {
    AudioEngine* engine = getEngine();
    return (engine && engine->clearPadPattern(static_cast<uint8_t>(pad))) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeLoadPresetPattern(JNIEnv *env, jobject thiz, jint presetId) {
    AudioEngine* engine = getEngine();
    return (engine && engine->loadPresetPattern(presetId)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_com_example_NativeEngine_nativeGetPatternVersion(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    return engine ? static_cast<jint>(engine->getPatternVersion()) : 0;
}

// ==========================================
// Per-Pad EQ, BPM Stretch & Mixer Routing
// ==========================================

JNIEXPORT jint JNICALL
Java_com_example_NativeEngine_nativeGetPadMixerChannel(JNIEnv *env, jobject thiz, jint padIndex) {
    AudioEngine* engine = getEngine();
    return engine ? static_cast<jint>(engine->getPadMixerChannel(static_cast<uint8_t>(padIndex))) : -1;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeIsPadStretchEnabled(JNIEnv *env, jobject thiz, jint padIndex) {
    AudioEngine* engine = getEngine();
    return (engine && engine->isPadStretchEnabled(static_cast<uint8_t>(padIndex))) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetPadStretchBeats(JNIEnv *env, jobject thiz, jint padIndex) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getPadStretchBeats(static_cast<uint8_t>(padIndex)) : 16.0f;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeIsPadEqEnabled(JNIEnv *env, jobject thiz, jint padIndex) {
    AudioEngine* engine = getEngine();
    return (engine && engine->isPadEqEnabled(static_cast<uint8_t>(padIndex))) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetPadEqParam(JNIEnv *env, jobject thiz, jint padIndex, jint eqParamId) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getPadEqParam(static_cast<uint8_t>(padIndex), static_cast<uint8_t>(eqParamId)) : 0.0f;
}

// ==========================================
// 10-Channel x 10-Slot Mixer JNI Bindings
// ==========================================

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeSetMixerChannelVolume(JNIEnv *env, jobject thiz, jint ch, jfloat vol) {
    AudioEngine* engine = getEngine();
    return (engine && engine->setMixerChannelVolume(static_cast<uint8_t>(ch), vol)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetMixerChannelVolume(JNIEnv *env, jobject thiz, jint ch) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getMixerChannelVolume(static_cast<uint8_t>(ch)) : 0.85f;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeSetMixerChannelPan(JNIEnv *env, jobject thiz, jint ch, jfloat pan) {
    AudioEngine* engine = getEngine();
    return (engine && engine->setMixerChannelPan(static_cast<uint8_t>(ch), pan)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetMixerChannelPan(JNIEnv *env, jobject thiz, jint ch) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getMixerChannelPan(static_cast<uint8_t>(ch)) : 0.0f;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeSetMixerChannelMute(JNIEnv *env, jobject thiz, jint ch, jboolean mute) {
    AudioEngine* engine = getEngine();
    return (engine && engine->setMixerChannelMute(static_cast<uint8_t>(ch), mute == JNI_TRUE)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeGetMixerChannelMute(JNIEnv *env, jobject thiz, jint ch) {
    AudioEngine* engine = getEngine();
    return (engine && engine->getMixerChannelMute(static_cast<uint8_t>(ch))) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeSetMixerChannelSolo(JNIEnv *env, jobject thiz, jint ch, jboolean solo) {
    AudioEngine* engine = getEngine();
    return (engine && engine->setMixerChannelSolo(static_cast<uint8_t>(ch), solo == JNI_TRUE)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeGetMixerChannelSolo(JNIEnv *env, jobject thiz, jint ch) {
    AudioEngine* engine = getEngine();
    return (engine && engine->getMixerChannelSolo(static_cast<uint8_t>(ch))) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetMixerChannelPeak(JNIEnv *env, jobject thiz, jint ch) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getMixerChannelPeak(static_cast<uint8_t>(ch)) : 0.0f;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetMixerChannelPeakL(JNIEnv *env, jobject thiz, jint ch) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getMixerChannelPeakL(static_cast<uint8_t>(ch)) : 0.0f;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetMixerChannelPeakR(JNIEnv *env, jobject thiz, jint ch) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getMixerChannelPeakR(static_cast<uint8_t>(ch)) : 0.0f;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetMasterPeakL(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getMasterPeakL() : 0.0f;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetMasterPeakR(JNIEnv *env, jobject thiz) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getMasterPeakR() : 0.0f;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeSetMixerSlotPlugin(JNIEnv *env, jobject thiz, jint ch, jint slot, jint pluginType) {
    AudioEngine* engine = getEngine();
    return (engine && engine->setMixerSlotPlugin(static_cast<uint8_t>(ch), static_cast<uint8_t>(slot), static_cast<uint8_t>(pluginType))) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_com_example_NativeEngine_nativeGetMixerSlotPlugin(JNIEnv *env, jobject thiz, jint ch, jint slot) {
    AudioEngine* engine = getEngine();
    return engine ? static_cast<jint>(engine->getMixerSlotPlugin(static_cast<uint8_t>(ch), static_cast<uint8_t>(slot))) : 0;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeSetMixerSlotBypass(JNIEnv *env, jobject thiz, jint ch, jint slot, jboolean bypassed) {
    AudioEngine* engine = getEngine();
    return (engine && engine->setMixerSlotBypass(static_cast<uint8_t>(ch), static_cast<uint8_t>(slot), bypassed == JNI_TRUE)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeGetMixerSlotBypass(JNIEnv *env, jobject thiz, jint ch, jint slot) {
    AudioEngine* engine = getEngine();
    return (engine && engine->getMixerSlotBypass(static_cast<uint8_t>(ch), static_cast<uint8_t>(slot))) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_NativeEngine_nativeSetMixerSlotParam(JNIEnv *env, jobject thiz, jint ch, jint slot, jint paramIdx, jfloat normValue) {
    AudioEngine* engine = getEngine();
    return (engine && engine->setMixerSlotParam(static_cast<uint8_t>(ch), static_cast<uint8_t>(slot), static_cast<uint8_t>(paramIdx), normValue)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jfloat JNICALL
Java_com_example_NativeEngine_nativeGetMixerSlotParam(JNIEnv *env, jobject thiz, jint ch, jint slot, jint paramIdx) {
    AudioEngine* engine = getEngine();
    return engine ? engine->getMixerSlotParam(static_cast<uint8_t>(ch), static_cast<uint8_t>(slot), static_cast<uint8_t>(paramIdx)) : 0.5f;
}

JNIEXPORT jfloatArray JNICALL
Java_com_example_NativeEngine_nativeGetMixerSlotMeters(JNIEnv *env, jobject thiz, jint ch, jint slot) {
    AudioEngine* engine = getEngine();
    float buf[5]{0.0f, 0.0f, 0.0f, 0.0f, 0.0f};
    if (engine) {
        engine->getMixerSlotMeters(static_cast<uint8_t>(ch), static_cast<uint8_t>(slot), buf);
    }
    jfloatArray res = env->NewFloatArray(5);
    if (res) {
        env->SetFloatArrayRegion(res, 0, 5, buf);
    }
    return res;
}

JNIEXPORT jfloatArray JNICALL
Java_com_example_NativeEngine_nativeGetSpectrum(JNIEnv *env, jobject thiz, jint bins) {
    const int n = bins < 2 ? 2 : (bins > 128 ? 128 : static_cast<int>(bins));
    float buf[128]{};
    AudioEngine* engine = getEngine();
    if (engine) {
        engine->getSpectrumDb(buf, n);
    } else {
        for (int i = 0; i < n; ++i) buf[i] = -120.0f;
    }
    jfloatArray res = env->NewFloatArray(n);
    if (res) {
        env->SetFloatArrayRegion(res, 0, n, buf);
    }
    return res;
}

} // extern "C"
