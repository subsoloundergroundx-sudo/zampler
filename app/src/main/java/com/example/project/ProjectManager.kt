package com.example.project

import android.content.Context
import android.util.Log
import com.example.NativeEngine
import com.example.PadMode
import com.example.audio.AudioDecoder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object ProjectManager {
    private const val TAG = "ProjectManager"
    private const val PROJECT_FILE_NAME = "project.json"

    private var autoSaveJob: Job? = null

    fun getDefaultProjectDir(context: Context): File {
        val dir = File(context.filesDir, "projects/current_project")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun hasSavedProject(context: Context): Boolean {
        val file = File(getDefaultProjectDir(context), PROJECT_FILE_NAME)
        return file.exists() && file.length() > 0
    }

    /**
     * Debounced auto-save: delays 2000ms after last edit before triggering save.
     */
    fun scheduleAutoSave(scope: CoroutineScope, onSave: suspend () -> Unit) {
        autoSaveJob?.cancel()
        autoSaveJob = scope.launch(Dispatchers.IO) {
            delay(2000L)
            try {
                onSave()
                Log.d(TAG, "Debounced auto-save executed successfully.")
            } catch (e: Exception) {
                Log.e(TAG, "Auto-save failed", e)
            }
        }
    }

    /**
     * Immediate flush of pending auto-save (e.g. on onStop / process pause).
     */
    suspend fun flushAutoSave(onSave: suspend () -> Unit) = withContext(Dispatchers.IO) {
        autoSaveJob?.cancel()
        autoSaveJob = null
        try {
            onSave()
            Log.d(TAG, "Flush auto-save executed on onStop.")
        } catch (e: Exception) {
            Log.e(TAG, "Flush auto-save failed", e)
        }
    }

    suspend fun saveProject(
        context: Context,
        projectDir: File,
        metadata: ProjectMetadata,
        pads: List<PadProjectConfig>,
        fxParams: Map<Int, Float>,
        patterns: Map<Int, List<Pair<Int, Float>>>,
        mixerChannels: List<MixerChannelConfig> = emptyList(),
        patternBank: List<PatternSlotConfig> = emptyList(),
        activePatternIndex: Int = 0
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (!projectDir.exists()) {
                projectDir.mkdirs()
            }

            val root = JSONObject()

            // 1. Metadata
            val metaObj = JSONObject().apply {
                put("version", metadata.version)
                put("name", metadata.name)
                put("updatedAt", System.currentTimeMillis())
                put("bpm", metadata.bpm.toDouble())
                put("swing", metadata.swing.toDouble())
                put("patternLength", metadata.patternLength)
                put("masterVolume", metadata.masterVolume.toDouble())
            }
            root.put("metadata", metaObj)

            // 2. Pad Configs & Samples
            val padsArray = JSONArray()
            pads.forEach { pad ->
                val eqObj = JSONObject().apply {
                    put("enabled", pad.eq.enabled)
                    put("lowFreq", pad.eq.lowFreq.toDouble())
                    put("lowGainDb", pad.eq.lowGainDb.toDouble())
                    put("midFreq", pad.eq.midFreq.toDouble())
                    put("midGainDb", pad.eq.midGainDb.toDouble())
                    put("midQ", pad.eq.midQ.toDouble())
                    put("highFreq", pad.eq.highFreq.toDouble())
                    put("highGainDb", pad.eq.highGainDb.toDouble())
                }
                val padObj = JSONObject().apply {
                    put("padIndex", pad.padIndex)
                    put("name", pad.name)
                    put("isLoaded", pad.isLoaded)
                    put("isBuiltin", pad.isBuiltin)
                    put("sampleFileName", pad.sampleFileName)
                    put("mode", pad.mode.id)
                    put("pitchSemitones", pad.pitchSemitones.toDouble())
                    put("gain", pad.gain.toDouble())
                    put("pan", pad.pan.toDouble())
                    put("attackMs", pad.attackMs.toDouble())
                    put("releaseMs", pad.releaseMs.toDouble())
                    put("chokeGroup", pad.chokeGroup)
                    put("startFrame", pad.startFrame)
                    put("endFrame", pad.endFrame)
                    put("durationSec", pad.durationSec.toDouble())
                    put("mixerChannel", pad.mixerChannel)
                    put("stretchEnabled", pad.stretchEnabled)
                    put("stretchBeats", pad.stretchBeats.toDouble())
                    put("eq", eqObj)
                }
                padsArray.put(padObj)

                // Export sample buffer to WAV in project folder if loaded
                if (pad.isLoaded && NativeEngine.isPadLoaded(pad.padIndex)) {
                    val sampleFile = File(projectDir, "pad_${pad.padIndex}.wav")
                    NativeEngine.savePadToWav(pad.padIndex, sampleFile.absolutePath)
                }
            }
            root.put("pads", padsArray)

            // 2b. 10-Channel Mixer & 10 Plugin Slots
            val mixerArray = JSONArray()
            mixerChannels.forEach { ch ->
                val slotsArray = JSONArray()
                ch.slots.forEach { slot ->
                    if (slot.pluginType != 0) {
                        val paramsArray = JSONArray().apply {
                            slot.params.forEach { p -> put(p.toDouble()) }
                        }
                        slotsArray.put(JSONObject().apply {
                            put("slotIndex", slot.slotIndex)
                            put("pluginType", slot.pluginType)
                            put("bypassed", slot.bypassed)
                            put("params", paramsArray)
                        })
                    }
                }
                mixerArray.put(JSONObject().apply {
                    put("channelIndex", ch.channelIndex)
                    put("volume", ch.volume.toDouble())
                    put("pan", ch.pan.toDouble())
                    put("mute", ch.mute)
                    put("solo", ch.solo)
                    put("slots", slotsArray)
                })
            }
            root.put("mixerChannels", mixerArray)

            // 3. Effects Rack Parameters
            val fxObj = JSONObject()
            fxParams.forEach { (id, value) ->
                fxObj.put(id.toString(), value.toDouble())
            }
            root.put("fx", fxObj)

            // 4. Sequencer Patterns
            val patternsArray = JSONArray()
            patterns.forEach { (padIndex, steps) ->
                val trackObj = JSONObject().apply {
                    put("padIndex", padIndex)
                    val stepsArray = JSONArray()
                    steps.forEach { (step, vel) ->
                        val stepObj = JSONObject().apply {
                            put("step", step)
                            put("velocity", vel.toDouble())
                        }
                        stepsArray.put(stepObj)
                    }
                    put("steps", stepsArray)
                }
                patternsArray.put(trackObj)
            }
            root.put("patterns", patternsArray)

            // 4b. Multi-Pattern Bank ("Casinha" 16 Pattern Slots with Micro-Shift & Duration)
            root.put("activePatternIndex", activePatternIndex)
            val bankArray = JSONArray()
            patternBank.forEach { slot ->
                val notesArray = JSONArray()
                slot.notes.forEach { n ->
                    notesArray.put(JSONObject().apply {
                        put("padIndex", n.padIndex)
                        put("tick", n.tick)
                        put("velocity", n.velocity.toDouble())
                        put("shift", n.shift.toDouble())
                        put("durationTicks", n.durationTicks)
                    })
                }
                bankArray.put(JSONObject().apply {
                    put("index", slot.index)
                    put("lengthSteps", slot.lengthSteps)
                    put("notes", notesArray)
                })
            }
            root.put("patternBank", bankArray)

            // Write project.json
            val projectFile = File(projectDir, PROJECT_FILE_NAME)
            projectFile.writeText(root.toString(2))

            Log.i(TAG, "Project saved to ${projectFile.absolutePath}")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save project", e)
            Result.failure(e)
        }
    }

    suspend fun loadProject(
        context: Context,
        projectDir: File,
        targetSampleRate: Int,
        onProgress: (Float, String) -> Unit
    ): Result<ProjectData> = withContext(Dispatchers.IO) {
        try {
            val projectFile = File(projectDir, PROJECT_FILE_NAME)
            if (!projectFile.exists()) {
                return@withContext Result.failure(Exception("Project file not found at ${projectFile.absolutePath}"))
            }

            onProgress(0.05f, "Reading project configuration...")
            val jsonStr = projectFile.readText()
            val root = JSONObject(jsonStr)

            // 1. Metadata
            val metaObj = root.optJSONObject("metadata") ?: JSONObject()
            val metadata = ProjectMetadata(
                version = metaObj.optInt("version", 1),
                name = metaObj.optString("name", "Restored Project"),
                updatedAt = metaObj.optLong("updatedAt", System.currentTimeMillis()),
                bpm = metaObj.optDouble("bpm", 120.0).toFloat(),
                swing = metaObj.optDouble("swing", 0.0).toFloat(),
                patternLength = metaObj.optInt("patternLength", 16),
                masterVolume = metaObj.optDouble("masterVolume", 0.95).toFloat()
            )

            onProgress(0.15f, "Applying tempo & clock settings...")
            NativeEngine.setBpm(metadata.bpm)
            NativeEngine.setSwing(metadata.swing)
            NativeEngine.setPatternLength(metadata.patternLength)
            NativeEngine.setMasterGain(metadata.masterVolume)

            // 2. Effects Rack Parameters
            onProgress(0.22f, "Restoring 5-bus master DSP...")
            val fxParams = mutableMapOf<Int, Float>()
            val fxObj = root.optJSONObject("fx")
            if (fxObj != null) {
                val keys = fxObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val id = key.toIntOrNull()
                    if (id != null) {
                        val v = fxObj.optDouble(key, 0.0).toFloat()
                        fxParams[id] = v
                        NativeEngine.setParam(id, v)
                    }
                }
            }

            // 3. Sequencer Patterns (legacy + multi-pattern bank with shift/duration)
            onProgress(0.30f, "Restoring step patterns...")
            NativeEngine.clearPattern()
            val patterns = mutableMapOf<Int, List<Pair<Int, Float>>>()
            val patternsArray = root.optJSONArray("patterns")
            if (patternsArray != null) {
                for (p in 0 until patternsArray.length()) {
                    val trackObj = patternsArray.getJSONObject(p)
                    val padIdx = trackObj.getInt("padIndex")
                    val stepsList = mutableListOf<Pair<Int, Float>>()
                    val stepsArray = trackObj.optJSONArray("steps")
                    if (stepsArray != null) {
                        for (s in 0 until stepsArray.length()) {
                            val stepObj = stepsArray.getJSONObject(s)
                            val step = stepObj.getInt("step")
                            val vel = stepObj.optDouble("velocity", 1.0).toFloat()
                            stepsList.add(step to vel)
                            NativeEngine.setStep(padIdx, step, true, vel)
                        }
                    }
                    patterns[padIdx] = stepsList
                }
            }

            val activePatternIdx = root.optInt("activePatternIndex", 0).coerceIn(0, 15)
            val restoredBank = mutableListOf<PatternSlotConfig>()
            val bankArray = root.optJSONArray("patternBank")
            if (bankArray != null && bankArray.length() > 0) {
                for (i in 0 until bankArray.length()) {
                    val slotObj = bankArray.optJSONObject(i) ?: continue
                    val idx = slotObj.optInt("index", i).coerceIn(0, 15)
                    val lenSteps = slotObj.optInt("lengthSteps", 16)
                    val notesList = mutableListOf<SequenceNote>()
                    val notesArr = slotObj.optJSONArray("notes")
                    if (notesArr != null) {
                        for (n in 0 until notesArr.length()) {
                            val nObj = notesArr.optJSONObject(n) ?: continue
                            notesList.add(
                                SequenceNote(
                                    padIndex = nObj.optInt("padIndex", 0).coerceIn(0, 15),
                                    tick = nObj.optInt("tick", 0).coerceIn(0, 127),
                                    velocity = nObj.optDouble("velocity", 0.95).toFloat().coerceIn(0.05f, 1.0f),
                                    shift = nObj.optDouble("shift", 0.0).toFloat().coerceIn(-0.50f, 0.75f),
                                    durationTicks = nObj.optInt("durationTicks", 2).coerceIn(1, 128)
                                )
                            )
                        }
                    }
                    restoredBank.add(PatternSlotConfig(index = idx, lengthSteps = lenSteps, notes = notesList))
                }
                val activeSlot = restoredBank.find { it.index == activePatternIdx } ?: restoredBank.firstOrNull()
                if (activeSlot != null) {
                    NativeEngine.applyPatternSnapshot(
                        lengthSteps = activeSlot.lengthSteps,
                        pads = activeSlot.notes.map { it.padIndex }.toIntArray(),
                        ticks = activeSlot.notes.map { it.tick }.toIntArray(),
                        velocities = activeSlot.notes.map { it.velocity }.toFloatArray(),
                        shifts = activeSlot.notes.map { it.shift }.toFloatArray(),
                        durationTicks = activeSlot.notes.map { it.durationTicks }.toIntArray()
                    )
                }
            }

            // 4. Pad Configs & Samples (Loaded one by one with progress)
            val padConfigs = mutableListOf<PadProjectConfig>()
            val padsArray = root.optJSONArray("pads")
            val totalPads = padsArray?.length() ?: 16

            for (i in 0 until totalPads) {
                val padProgress = 0.35f + 0.60f * (i.toFloat() / totalPads.toFloat())
                val padObj = padsArray?.optJSONObject(i)

                val padIdx = padObj?.optInt("padIndex", i) ?: i
                val padName = padObj?.optString("name", "PAD ${i + 1}") ?: "PAD ${i + 1}"
                val isLoaded = padObj?.optBoolean("isLoaded", false) ?: false
                val isBuiltin = padObj?.optBoolean("isBuiltin", i < 4) ?: (i < 4)
                val sampleFileName = padObj?.optString("sampleFileName", "pad_$padIdx.wav") ?: "pad_$padIdx.wav"
                val mode = PadMode.fromId(padObj?.optInt("mode", 0) ?: 0)
                val pitch = padObj?.optDouble("pitchSemitones", 0.0)?.toFloat() ?: 0.0f
                val gain = padObj?.optDouble("gain", 0.9)?.toFloat() ?: 0.9f
                val pan = padObj?.optDouble("pan", 0.0)?.toFloat() ?: 0.0f
                val attack = padObj?.optDouble("attackMs", 2.0)?.toFloat() ?: 2.0f
                val release = padObj?.optDouble("releaseMs", 50.0)?.toFloat() ?: 50.0f
                val choke = padObj?.optInt("chokeGroup", if (i in 2..3) 1 else -1) ?: -1
                val startFrame = padObj?.optInt("startFrame", 0) ?: 0
                val endFrame = padObj?.optInt("endFrame", 0) ?: 0
                val durationSec = padObj?.optDouble("durationSec", 1.0)?.toFloat() ?: 1.0f
                val mixerChannel = padObj?.optInt("mixerChannel", -1) ?: -1
                val stretchEnabled = padObj?.optBoolean("stretchEnabled", false) ?: false
                val stretchBeats = padObj?.optDouble("stretchBeats", 16.0)?.toFloat() ?: 16.0f
                val eqObj = padObj?.optJSONObject("eq")
                val eqConfig = PadEqConfig(
                    enabled = eqObj?.optBoolean("enabled", true) ?: true,
                    lowFreq = eqObj?.optDouble("lowFreq", 100.0)?.toFloat() ?: 100f,
                    lowGainDb = eqObj?.optDouble("lowGainDb", 0.0)?.toFloat() ?: 0f,
                    midFreq = eqObj?.optDouble("midFreq", 1000.0)?.toFloat() ?: 1000f,
                    midGainDb = eqObj?.optDouble("midGainDb", 0.0)?.toFloat() ?: 0f,
                    midQ = eqObj?.optDouble("midQ", 1.4)?.toFloat() ?: 1.4f,
                    highFreq = eqObj?.optDouble("highFreq", 6500.0)?.toFloat() ?: 6500f,
                    highGainDb = eqObj?.optDouble("highGainDb", 0.0)?.toFloat() ?: 0f
                )

                onProgress(padProgress, "Loading pad ${i + 1}/$totalPads: $padName...")

                if (isLoaded) {
                    val sampleFile = File(projectDir, sampleFileName.ifEmpty { "pad_$padIdx.wav" })
                    if (sampleFile.exists()) {
                        val decodeResult = AudioDecoder.decodeAudioFile(sampleFile, targetSampleRate)
                        decodeResult.onSuccess { decoded ->
                            NativeEngine.loadSample(
                                padIndex = padIdx,
                                byteBuffer = decoded.directBuffer,
                                frames = decoded.frames,
                                sampleRate = decoded.sampleRate
                            )
                        }
                    }
                }

                // Apply pad parameters
                NativeEngine.setPadMode(padIdx, mode)
                NativeEngine.setPadPitch(padIdx, pitch)
                NativeEngine.setPadGain(padIdx, gain)
                NativeEngine.setPadPan(padIdx, pan)
                NativeEngine.setPadAttack(padIdx, attack)
                NativeEngine.setPadRelease(padIdx, release)
                NativeEngine.setPadChoke(padIdx, choke)
                NativeEngine.setPadMixerChannel(padIdx, mixerChannel)
                NativeEngine.setPadStretchEnabled(padIdx, stretchEnabled)
                NativeEngine.setPadStretchBeats(padIdx, stretchBeats)
                NativeEngine.setPadEqEnabled(padIdx, eqConfig.enabled)
                NativeEngine.setPadEqLow(padIdx, eqConfig.lowFreq, eqConfig.lowGainDb)
                NativeEngine.setPadEqMid(padIdx, eqConfig.midFreq, eqConfig.midGainDb, eqConfig.midQ)
                NativeEngine.setPadEqHigh(padIdx, eqConfig.highFreq, eqConfig.highGainDb)
                if (endFrame > startFrame) {
                    NativeEngine.setPadBounds(padIdx, startFrame, endFrame)
                }

                padConfigs.add(
                    PadProjectConfig(
                        padIndex = padIdx,
                        name = padName,
                        isLoaded = isLoaded,
                        isBuiltin = isBuiltin,
                        sampleFileName = sampleFileName,
                        mode = mode,
                        pitchSemitones = pitch,
                        gain = gain,
                        pan = pan,
                        attackMs = attack,
                        releaseMs = release,
                        chokeGroup = choke,
                        startFrame = startFrame,
                        endFrame = endFrame,
                        durationSec = durationSec,
                        mixerChannel = mixerChannel,
                        stretchEnabled = stretchEnabled,
                        stretchBeats = stretchBeats,
                        eq = eqConfig
                    )
                )
            }

            // 5. Restore 10-Channel Mixer & 10 Plugin Slots
            for (ch in 0 until NativeEngine.NUM_MIXER_CHANNELS) {
                NativeEngine.setMixerChannelVolume(ch, 0.85f)
                NativeEngine.setMixerChannelPan(ch, 0.0f)
                NativeEngine.setMixerChannelMute(ch, false)
                NativeEngine.setMixerChannelSolo(ch, false)
                for (sl in 0 until NativeEngine.NUM_MIXER_SLOTS) {
                    NativeEngine.setMixerSlotPlugin(ch, sl, 0)
                    NativeEngine.setMixerSlotBypass(ch, sl, false)
                }
            }
            val restoredChannels = mutableListOf<MixerChannelConfig>()
            val mixerArray = root.optJSONArray("mixerChannels")
            if (mixerArray != null) {
                for (c in 0 until mixerArray.length()) {
                    val chObj = mixerArray.optJSONObject(c) ?: continue
                    val chIdx = chObj.optInt("channelIndex", c)
                    val vol = chObj.optDouble("volume", 0.85).toFloat()
                    val pan = chObj.optDouble("pan", 0.0).toFloat()
                    val mute = chObj.optBoolean("mute", false)
                    val solo = chObj.optBoolean("solo", false)
                    NativeEngine.setMixerChannelVolume(chIdx, vol)
                    NativeEngine.setMixerChannelPan(chIdx, pan)
                    NativeEngine.setMixerChannelMute(chIdx, mute)
                    NativeEngine.setMixerChannelSolo(chIdx, solo)

                    val slotConfigs = mutableListOf<MixerSlotConfig>()
                    val slotsArr = chObj.optJSONArray("slots")
                    if (slotsArr != null) {
                        for (s in 0 until slotsArr.length()) {
                            val sObj = slotsArr.optJSONObject(s) ?: continue
                            val sIdx = sObj.optInt("slotIndex", s)
                            val pType = sObj.optInt("pluginType", 0)
                            val bypassed = sObj.optBoolean("bypassed", false)
                            val pArr = sObj.optJSONArray("params")
                            val pList = mutableListOf<Float>()
                            NativeEngine.setMixerSlotPlugin(chIdx, sIdx, pType)
                            NativeEngine.setMixerSlotBypass(chIdx, sIdx, bypassed)
                            if (pArr != null) {
                                for (k in 0 until minOf(6, pArr.length())) {
                                    val pv = pArr.optDouble(k, 0.5).toFloat()
                                    pList.add(pv)
                                    NativeEngine.setMixerSlotParam(chIdx, sIdx, k, pv)
                                }
                            }
                            while (pList.size < 6) pList.add(0.5f)
                            slotConfigs.add(MixerSlotConfig(sIdx, pType, bypassed, pList))
                        }
                    }
                    restoredChannels.add(MixerChannelConfig(chIdx, vol, pan, mute, solo, slotConfigs))
                }
            }

            onProgress(1.0f, "Project successfully restored!")
            Result.success(
                ProjectData(
                    metadata = metadata,
                    pads = padConfigs,
                    fxParams = fxParams,
                    patterns = patterns,
                    mixerChannels = restoredChannels,
                    patternBank = restoredBank,
                    activePatternIndex = activePatternIdx
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load project", e)
            Result.failure(e)
        }
    }

    /**
     * Kit export = zip of folder (using java.util.zip) to OutputStream (for SAF/URI export).
     */
    suspend fun exportKitZip(projectDir: File, outputStream: java.io.OutputStream): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (!projectDir.exists()) {
                return@withContext Result.failure(Exception("Project directory does not exist: ${projectDir.absolutePath}"))
            }

            ZipOutputStream(BufferedOutputStream(outputStream)).use { zos ->
                val files = projectDir.listFiles() ?: emptyArray()
                for (file in files) {
                    if (file.isFile) {
                        val entry = ZipEntry(file.name)
                        zos.putNextEntry(entry)
                        FileInputStream(file).use { fis ->
                            fis.copyTo(zos)
                        }
                        zos.closeEntry()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to stream kit ZIP export", e)
            Result.failure(e)
        }
    }

    /**
     * Kit export = zip of folder to local File.
     */
    suspend fun exportKitZip(projectDir: File, targetZipFile: File): Result<File> = withContext(Dispatchers.IO) {
        if (targetZipFile.exists()) {
            targetZipFile.delete()
        }
        targetZipFile.parentFile?.mkdirs()
        FileOutputStream(targetZipFile).use { fos ->
            val res = exportKitZip(projectDir, fos)
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull()!!)
        }
        Log.i(TAG, "Kit exported to ZIP: ${targetZipFile.absolutePath} (${targetZipFile.length()} bytes)")
        Result.success(targetZipFile)
    }

    /**
     * Kit import = unzip stream into target project folder (with Zip-Slip protection).
     */
    suspend fun importKitZip(inputStream: java.io.InputStream, destProjectDir: File): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (destProjectDir.exists()) {
                destProjectDir.deleteRecursively()
            }
            destProjectDir.mkdirs()

            ZipInputStream(BufferedInputStream(inputStream)).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                val buffer = ByteArray(4096)
                while (entry != null) {
                    // Prevent Zip Slip vulnerability
                    val targetFile = File(destProjectDir, entry.name)
                    if (!targetFile.canonicalPath.startsWith(destProjectDir.canonicalPath)) {
                        throw SecurityException("Zip entry is outside destination dir: ${entry.name}")
                    }

                    if (entry.isDirectory) {
                        targetFile.mkdirs()
                    } else {
                        targetFile.parentFile?.mkdirs()
                        FileOutputStream(targetFile).use { fos ->
                            var len: Int
                            while (zis.read(buffer).also { len = it } > 0) {
                                fos.write(buffer, 0, len)
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            Log.i(TAG, "Kit imported successfully into ${destProjectDir.absolutePath}")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to import kit ZIP stream", e)
            Result.failure(e)
        }
    }

    /**
     * Kit import = unzip archive file into target project folder.
     */
    suspend fun importKitZip(sourceZipFile: File, destProjectDir: File): Result<Unit> = withContext(Dispatchers.IO) {
        if (!sourceZipFile.exists()) {
            return@withContext Result.failure(Exception("ZIP file not found: ${sourceZipFile.absolutePath}"))
        }
        FileInputStream(sourceZipFile).use { fis ->
            importKitZip(fis, destProjectDir)
        }
    }

    /**
     * Scans assets/presets for effect preset JSON files.
     */
    suspend fun loadFxPresets(context: Context): List<FxPreset> = withContext(Dispatchers.IO) {
        val presets = mutableListOf<FxPreset>()
        try {
            val assetFiles = context.assets.list("presets") ?: emptyArray()
            for (fileName in assetFiles) {
                if (fileName.endsWith(".json")) {
                    try {
                        val jsonStr = context.assets.open("presets/$fileName").bufferedReader().use { it.readText() }
                        val root = JSONObject(jsonStr)
                        val name = root.optString("name", fileName.removeSuffix(".json").replace("_", " ").uppercase())
                        val category = root.optString("category", "PRESET")
                        val description = root.optString("description", "")
                        val paramsObj = root.optJSONObject("params")
                        val paramMap = mutableMapOf<String, Float>()
                        if (paramsObj != null) {
                            val keys = paramsObj.keys()
                            while (keys.hasNext()) {
                                val key = keys.next()
                                paramMap[key] = paramsObj.getDouble(key).toFloat()
                            }
                        }
                        presets.add(FxPreset(name, category, description, paramMap))
                    } catch (t: Throwable) {
                        Log.w(TAG, "Failed to parse preset file: $fileName", t)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to scan assets/presets", e)
        }

        // Add built-in defaults if assets are empty
        if (presets.isEmpty()) {
            presets.add(
                FxPreset(
                    name = "AMBIENT SPACE",
                    category = "ATMOSPHERE",
                    description = "Lush hall reverb with stereophonic feedback delay and soft lowpass warmth",
                    params = mapOf(
                        "reverb_bypass" to 0.0f,
                        "reverb_size" to 0.85f,
                        "reverb_damp" to 0.30f,
                        "reverb_wet" to 0.55f,
                        "delay_bypass" to 0.0f,
                        "delay_time" to 0.375f,
                        "delay_feedback" to 0.50f,
                        "delay_wet" to 0.40f,
                        "filter_bypass" to 0.0f,
                        "filter_cutoff" to 6500.0f,
                        "comp_bypass" to 0.0f
                    )
                )
            )
        }

        presets
    }
}
