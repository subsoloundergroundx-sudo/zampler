package com.example

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.exp
import kotlin.math.pow

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun testMasterEffectParamConstants() {
    // Filter
    assertEquals(10, NativeEngine.PARAM_FILTER_BYPASS)
    assertEquals(11, NativeEngine.PARAM_FILTER_TYPE)
    assertEquals(12, NativeEngine.PARAM_FILTER_WET)
    assertEquals(1, NativeEngine.PARAM_FILTER_CUTOFF)
    assertEquals(2, NativeEngine.PARAM_FILTER_RES)

    // Bitcrush
    assertEquals(13, NativeEngine.PARAM_CRUSH_BYPASS)
    assertEquals(14, NativeEngine.PARAM_CRUSH_RATE)
    assertEquals(15, NativeEngine.PARAM_CRUSH_WET)
    assertEquals(4, NativeEngine.PARAM_BITCRUSH)

    // Delay
    assertEquals(16, NativeEngine.PARAM_DELAY_BYPASS)
    assertEquals(17, NativeEngine.PARAM_DELAY_FEEDBACK)
    assertEquals(18, NativeEngine.PARAM_DELAY_WET)
    assertEquals(7, NativeEngine.PARAM_DELAY)

    // Reverb
    assertEquals(19, NativeEngine.PARAM_REVERB_BYPASS)
    assertEquals(20, NativeEngine.PARAM_REVERB_DAMP)
    assertEquals(21, NativeEngine.PARAM_REVERB_WET)
    assertEquals(6, NativeEngine.PARAM_REVERB)

    // Compressor
    assertEquals(22, NativeEngine.PARAM_COMP_BYPASS)
    assertEquals(23, NativeEngine.PARAM_COMP_THRESH)
    assertEquals(24, NativeEngine.PARAM_COMP_RATIO)
    assertEquals(25, NativeEngine.PARAM_COMP_ATTACK)
    assertEquals(26, NativeEngine.PARAM_COMP_RELEASE)
    assertEquals(27, NativeEngine.PARAM_COMP_MAKEUP)
    assertEquals(28, NativeEngine.PARAM_COMP_WET)
  }

  @Test
  fun testOnePoleSmoothingAlpha() {
    val sampleRate = 48000.0
    val tauSeconds = 0.010 // 10ms smoothing
    val alpha = 1.0 - exp(-1.0 / (tauSeconds * sampleRate))
    assertTrue("Alpha should be between 0.001 and 0.005", alpha in 0.001..0.005)
  }

  @Test
  fun testCompressorMakeupDbToLinear() {
    val makeupDb = 6.0f
    val linearGain = 10.0f.pow(makeupDb * 0.05f)
    assertTrue("6dB makeup should roughly equal ~1.995x voltage gain", linearGain in 1.99f..2.01f)
  }

  @Test
  fun testSequencerSamplesPerStepCalculation() {
    val sampleRate = 48000.0
    // samplesPerStep = sampleRate * 60 / (bpm * 4)
    val stepFrames120 = (sampleRate * 60.0) / (120.0 * 4.0)
    assertEquals(6000.0, stepFrames120, 0.001)

    val stepFrames60 = (sampleRate * 60.0) / (60.0 * 4.0)
    assertEquals(12000.0, stepFrames60, 0.001)

    val stepFrames200 = (sampleRate * 60.0) / (200.0 * 4.0)
    assertEquals(3600.0, stepFrames200, 0.001)
  }

  @Test
  fun testSwingDurationsSumToNominal() {
    val sampleRate = 48000.0
    val bpm = 120.0
    val baseStep = (sampleRate * 60.0) / (bpm * 4.0) // 6000 frames
    val swing = 0.50f // 50% swing (triplet feel)

    val evenStep = baseStep * (1.0 + swing) // 9000 frames
    val oddStep = baseStep * (1.0 - swing)  // 3000 frames

    assertEquals(9000.0, evenStep, 0.001)
    assertEquals(3000.0, oddStep, 0.001)
    assertEquals(2.0 * baseStep, evenStep + oddStep, 0.001)
  }

  @Test
  fun testLiveRecordingQuantizationLogic() {
    // If progress in step < 0.5, quantize to current step
    // If progress >= 0.5, quantize to next step
    val curStep = 3
    val patLen = 16

    val progressEarly = 0.2
    val targetEarly = if (progressEarly >= 0.5) (curStep + 1) % patLen else curStep
    assertEquals(3, targetEarly)

    val progressLate = 0.7
    val targetLate = if (progressLate >= 0.5) (curStep + 1) % patLen else curStep
    assertEquals(4, targetLate)

    // Wrap-around at step 15
    val lastStep = 15
    val targetWrap = if (progressLate >= 0.5) (lastStep + 1) % patLen else lastStep
    assertEquals(0, targetWrap)
  }

  @Test
  fun testPatternJsonStructure() {
    val root = org.json.JSONObject()
    root.put("version", 1)
    root.put("bpm", 128.0)
    root.put("swing", 0.25)
    root.put("patternLength", 16)

    val tracksArray = org.json.JSONArray()
    val padObj = org.json.JSONObject()
    padObj.put("padIndex", 0)
    val stepsArray = org.json.JSONArray()
    val stepObj = org.json.JSONObject()
    stepObj.put("step", 0)
    stepObj.put("velocity", 0.95)
    stepsArray.put(stepObj)
    padObj.put("steps", stepsArray)
    tracksArray.put(padObj)
    root.put("tracks", tracksArray)

    val jsonStr = root.toString()
    assertTrue(jsonStr.contains("\"bpm\":128"))
    assertTrue(jsonStr.contains("\"patternLength\":16"))

    // Parse back
    val parsed = org.json.JSONObject(jsonStr)
    assertEquals(128.0, parsed.getDouble("bpm"), 0.01)
    assertEquals(0.25, parsed.getDouble("swing"), 0.01)
    val parsedTracks = parsed.getJSONArray("tracks")
    assertEquals(1, parsedTracks.length())
    val parsedPad = parsedTracks.getJSONObject(0)
    assertEquals(0, parsedPad.getInt("padIndex"))
    val parsedSteps = parsedPad.getJSONArray("steps")
    assertEquals(1, parsedSteps.length())
    val parsedStep = parsedSteps.getJSONObject(0)
    assertEquals(0, parsedStep.getInt("step"))
    assertEquals(0.95, parsedStep.getDouble("velocity"), 0.01)
  }

  @Test
  fun testProjectJsonStructure() {
    val meta = com.example.project.ProjectMetadata(
        version = 1,
        name = "My Synthwave Beat",
        bpm = 135.0f,
        swing = 0.15f,
        patternLength = 16,
        masterVolume = 0.90f
    )
    val root = org.json.JSONObject()
    val metaObj = org.json.JSONObject().apply {
      put("version", meta.version)
      put("name", meta.name)
      put("bpm", meta.bpm.toDouble())
      put("swing", meta.swing.toDouble())
      put("patternLength", meta.patternLength)
      put("masterVolume", meta.masterVolume.toDouble())
    }
    root.put("metadata", metaObj)

    val padsArray = org.json.JSONArray()
    val padObj = org.json.JSONObject().apply {
      put("padIndex", 0)
      put("name", "808 KICK")
      put("isLoaded", true)
      put("sampleFileName", "pad_0.wav")
      put("mode", 0)
      put("pitchSemitones", 0.0)
      put("gain", 0.95)
      put("pan", 0.0)
      put("attackMs", 2.0)
      put("releaseMs", 80.0)
      put("chokeGroup", -1)
      put("durationSec", 1.2)
    }
    padsArray.put(padObj)
    root.put("pads", padsArray)

    val fxObj = org.json.JSONObject()
    fxObj.put("1", 2400.0) // filter cutoff
    fxObj.put("7", 0.35)   // delay time
    root.put("fx", fxObj)

    val jsonStr = root.toString(2)
    assertTrue(jsonStr.contains("My Synthwave Beat"))
    assertTrue(jsonStr.contains("808 KICK"))

    val parsed = org.json.JSONObject(jsonStr)
    val parsedMeta = parsed.getJSONObject("metadata")
    assertEquals("My Synthwave Beat", parsedMeta.getString("name"))
    assertEquals(135.0, parsedMeta.getDouble("bpm"), 0.001)

    val parsedPads = parsed.getJSONArray("pads")
    assertEquals(1, parsedPads.length())
    val parsedPad0 = parsedPads.getJSONObject(0)
    assertEquals(0, parsedPad0.getInt("padIndex"))
    assertEquals("808 KICK", parsedPad0.getString("name"))
    assertTrue(parsedPad0.getBoolean("isLoaded"))

    val parsedFx = parsed.getJSONObject("fx")
    assertEquals(2400.0, parsedFx.getDouble("1"), 0.001)
  }

  @Test
  fun testKitZipExportAndImportRoundTrip() = kotlinx.coroutines.runBlocking {
    val tempDir = java.io.File(System.getProperty("java.io.tmpdir"), "padforge_test_src_${System.currentTimeMillis()}")
    val destDir = java.io.File(System.getProperty("java.io.tmpdir"), "padforge_test_dest_${System.currentTimeMillis()}")
    val zipFile = java.io.File(System.getProperty("java.io.tmpdir"), "padforge_test_${System.currentTimeMillis()}.zip")

    try {
      tempDir.mkdirs()
      java.io.File(tempDir, "project.json").writeText("{\"metadata\":{\"name\":\"TestKit\"}}")
      java.io.File(tempDir, "pad_0.wav").writeBytes(byteArrayOf(0x52, 0x49, 0x46, 0x46, 0x00, 0x00, 0x00, 0x00))

      // Export
      val exportResult = com.example.project.ProjectManager.exportKitZip(tempDir, zipFile)
      assertTrue("ZIP export should succeed", exportResult.isSuccess)
      assertTrue("ZIP file should exist and have content", zipFile.exists() && zipFile.length() > 0)

      // Import
      val importResult = com.example.project.ProjectManager.importKitZip(zipFile, destDir)
      assertTrue("ZIP import should succeed", importResult.isSuccess)

      val restoredProjectFile = java.io.File(destDir, "project.json")
      assertTrue("Restored project.json must exist", restoredProjectFile.exists())
      assertTrue("Restored project.json content must match", restoredProjectFile.readText().contains("TestKit"))

      val restoredWavFile = java.io.File(destDir, "pad_0.wav")
      assertTrue("Restored pad_0.wav must exist", restoredWavFile.exists())
      assertEquals(8, restoredWavFile.length())
    } finally {
      tempDir.deleteRecursively()
      destDir.deleteRecursively()
      zipFile.delete()
    }
  }

  @Test
  fun testZipSlipProtection() = kotlinx.coroutines.runBlocking {
    val destDir = java.io.File(System.getProperty("java.io.tmpdir"), "padforge_zipslip_${System.currentTimeMillis()}")
    destDir.mkdirs()

    val memStream = java.io.ByteArrayOutputStream()
    java.util.zip.ZipOutputStream(memStream).use { zos ->
      val entry = java.util.zip.ZipEntry("../malicious.txt")
      zos.putNextEntry(entry)
      zos.write("malicious payload".toByteArray())
      zos.closeEntry()
    }

    val inStream = java.io.ByteArrayInputStream(memStream.toByteArray())
    val result = com.example.project.ProjectManager.importKitZip(inStream, destDir)
    assertTrue("Malicious Zip Slip entry must fail", result.isFailure)
    assertTrue(
        "Exception should be SecurityException",
        result.exceptionOrNull() is SecurityException
    )
    destDir.deleteRecursively()
    Unit
  }

  @Test
  fun testFlMicroShiftPlus70SampleDelayMath() {
    val sampleRate = 48000.0
    val bpm = 120.0
    val stepFrames16 = (sampleRate * 60.0) / (bpm * 4.0) // 6000 frames per 16th note
    val shift70 = 0.70
    val delayedFrames = kotlin.math.round(shift70 * stepFrames16).toLong()
    assertEquals(4200L, delayedFrames)
    assertTrue("Delayed frames must be less than one full 16th step", delayedFrames < stepFrames16.toLong())

    val stepFramesTick = stepFrames16 * 0.5 // 3000 frames per 32nd tick
    val earlyNeg30 = -0.30
    // Negative shift triggers 30% of a 16th note early (= 1800 frames ahead from next tick)
    val earlyDelay = kotlin.math.round(stepFramesTick + earlyNeg30 * stepFrames16).toLong()
    assertEquals(1200L, earlyDelay)
  }

  @Test
  fun testPatternBankUtilsTransformsPreserveShiftAndDuration() {
    val base = listOf(
        com.example.project.SequenceNote(padIndex = 2, tick = 0, velocity = 0.8f, shift = 0.70f, durationTicks = 2),
        com.example.project.SequenceNote(padIndex = 2, tick = 8, velocity = 0.9f, shift = 0.0f, durationTicks = 2)
    )
    val sel0 = setOf(2 to 0)

    // LEGATO extends note (2, 0) up to tick 8 -> durationTicks = 8
    val legato = com.example.ui.components.PatternBankUtils.applyLegato(base, sel0, 16)
    assertEquals(8, legato.first { it.tick == 0 }.durationTicks)
    assertEquals(0.70f, legato.first { it.tick == 0 }.shift, 0.001f)

    // REPEAT duplicates selected note at tick + durationTicks (= 2) with shift preserved
    val (repeated, newSel) = com.example.ui.components.PatternBankUtils.applyRepeat(base, sel0, 16)
    assertTrue(repeated.any { it.padIndex == 2 && it.tick == 2 && kotlin.math.abs(it.shift - 0.70f) < 0.001f })
    assertEquals(setOf(2 to 2), newSel)

    // 200% doubles duration (single selected note keeps tick & doubles durationTicks 2 -> 4)
    val doubled = com.example.ui.components.PatternBankUtils.applyScale200(base, sel0, 16)
    assertEquals(4, doubled.first { it.tick == 0 }.durationTicks)

    // 50% halves duration (durationTicks 2 -> 1)
    val halved = com.example.ui.components.PatternBankUtils.applyScale50(base, sel0, 16)
    assertEquals(1, halved.first { it.tick == 0 }.durationTicks)

    // REVERSE mirrors multiple notes cleanly inside pattern span
    val reversed = com.example.ui.components.PatternBankUtils.applyReverse(base, setOf(2 to 0, 2 to 8), 16)
    assertEquals(2, reversed.size)

    // HUMANIZE preserves bounds
    val humanized = com.example.ui.components.PatternBankUtils.applyHumanize(base, seed = 42L)
    humanized.forEach { n ->
      assertTrue(n.velocity in 0.25f..1.0f)
      assertTrue(n.shift in -0.50f..0.75f)
    }

    // floatStepToTickAndShift converts fractional steps accurately
    val (tick, sh) = com.example.ui.components.PatternBankUtils.floatStepToTickAndShift(1.70f, 16)
    assertEquals(3, tick) // 1.70 * 2 = 3.4 -> nearest tick 3 (step 1.5), shift = +0.20 steps
    assertEquals(0.20f, sh, 0.01f)
  }
}
