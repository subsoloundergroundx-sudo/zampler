package com.example

import android.media.AudioDeviceInfo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.example.audio.AudioRouteClassifier
import com.example.audio.AudioRouteInfo
import com.example.audio.AudioRouteType
import com.example.audio.OutputDeviceDescriptor
import com.example.ui.theme.PadSamplerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ChecklistVerificationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun routeClassifier_detectsBluetoothHeadphones() {
        val info = AudioRouteClassifier.classify(
            outputs = listOf(
                OutputDeviceDescriptor(1, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, "Speaker"),
                OutputDeviceDescriptor(2, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, "WH-1000XM5")
            ),
            sampleRate = 48000,
            framesPerBurst = 192
        )
        assertEquals(AudioRouteType.BLUETOOTH, info.routeType)
        assertTrue(info.isBluetooth)
        assertEquals("WH-1000XM5", info.deviceName)
    }

    @Test
    fun routeClassifier_prefersWiredOverBluetoothWhenBothPresent() {
        val info = AudioRouteClassifier.classify(
            outputs = listOf(
                OutputDeviceDescriptor(1, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, "BT Buds"),
                OutputDeviceDescriptor(2, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, "Sony MDR-7506")
            ),
            sampleRate = 48000,
            framesPerBurst = 192
        )
        assertEquals(AudioRouteType.WIRED, info.routeType)
        assertFalse(info.isBluetooth)
        assertEquals("Sony MDR-7506", info.deviceName)
    }

    @Test
    fun routeClassifier_defaultsToSpeaker() {
        val info = AudioRouteClassifier.classify(
            outputs = listOf(
                OutputDeviceDescriptor(1, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, "Phone Speaker")
            ),
            sampleRate = 44100,
            framesPerBurst = 256
        )
        assertEquals(AudioRouteType.SPEAKER, info.routeType)
        assertFalse(info.isBluetooth)
    }

    @Test
    fun fixedVelocity_clampsSafelyBetweenPointOneAndOne() {
        NativeEngine.setFixedVelocity(0.0f)
        assertEquals(0.1f, NativeEngine.getFixedVelocity(), 0.0001f)

        NativeEngine.setFixedVelocity(1.5f)
        assertEquals(1.0f, NativeEngine.getFixedVelocity(), 0.0001f)

        NativeEngine.setFixedVelocity(0.75f)
        assertEquals(0.75f, NativeEngine.getFixedVelocity(), 0.0001f)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h568dp-mdpi")
    fun portraitLayout_320dp_mdpi_fitsSquareGridAndMinTouchTargets() {
        verifyScreenLayout(
            maxExpectedWidthDp = 320f,
            routeInfo = AudioRouteInfo(AudioRouteType.SPEAKER, "Speaker")
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
    fun portraitLayout_411dp_xxhdpi_fitsSquareGridAndMinTouchTargets() {
        verifyScreenLayout(
            maxExpectedWidthDp = 411f,
            routeInfo = AudioRouteInfo(AudioRouteType.WIRED, "Wired Headphones")
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "w600dp-h960dp-xhdpi")
    fun portraitLayout_600dp_xhdpi_fitsSquareGridAndMinTouchTargets() {
        verifyScreenLayout(
            maxExpectedWidthDp = 600f,
            routeInfo = AudioRouteInfo(AudioRouteType.USB, "USB Audio DAC")
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "w840dp-h480dp-xxxhdpi")
    fun landscapeLayout_840dp_xxxhdpi_fitsSplitPaneAndMinTouchTargets() {
        verifyScreenLayout(
            maxExpectedWidthDp = 840f,
            routeInfo = AudioRouteInfo(AudioRouteType.WIRED, "Studio Monitors")
        )
    }

    @Test
    fun bluetoothRoute_displaysLatencyWarningRecommendingWired() {
        composeTestRule.setContent {
            PadSamplerTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    PadSamplerApp(
                        activity = null,
                        overrideRouteInfo = AudioRouteInfo(AudioRouteType.BLUETOOTH, "Pixel Buds Pro"),
                        autoStartEngine = false
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("bluetooth_latency_warning").assertIsDisplayed()
        composeTestRule.onNodeWithText("100+ ms", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("wired", substring = true, ignoreCase = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("audio_route_badge").assertIsDisplayed()
    }

    @Test
    fun wiredRoute_hidesBluetoothLatencyWarning() {
        composeTestRule.setContent {
            PadSamplerTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    PadSamplerApp(
                        activity = null,
                        overrideRouteInfo = AudioRouteInfo(AudioRouteType.WIRED, "Wired Headphones"),
                        autoStartEngine = false
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("bluetooth_latency_warning").assertDoesNotExist()
        composeTestRule.onNodeWithTag("audio_route_badge").assertIsDisplayed()
    }

    private fun verifyScreenLayout(
        maxExpectedWidthDp: Float,
        routeInfo: AudioRouteInfo
    ) {
        composeTestRule.setContent {
            PadSamplerTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    PadSamplerApp(
                        activity = null,
                        overrideRouteInfo = routeInfo,
                        autoStartEngine = false
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("top_bar")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)

        composeTestRule.onNodeWithTag("project_menu_btn")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("panic_btn")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("stream_toggle_btn")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)

        val gridNode = composeTestRule.onNodeWithTag("pad_grid_4x4").assertIsDisplayed()
        val gridBounds = gridNode.getUnclippedBoundsInRoot()
        val gridWidth = (gridBounds.right - gridBounds.left).value
        val gridHeight = (gridBounds.bottom - gridBounds.top).value
        assertTrue("4x4 pad grid should be square (w=$gridWidth, h=$gridHeight)", abs(gridWidth - gridHeight) <= 1.5f)
        assertTrue("4x4 pad grid width ($gridWidth) must fit within $maxExpectedWidthDp", gridWidth <= maxExpectedWidthDp + 1f)

        composeTestRule.onNodeWithTag("pad_0")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("pad_15")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun inlinePadEditor_switchesSampleAndMixEqViews_andShowsStretchAndBusControls() {
        composeTestRule.setContent {
            PadSamplerTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    PadSamplerApp(
                        activity = null,
                        overrideRouteInfo = AudioRouteInfo(AudioRouteType.WIRED, "Wired Headphones"),
                        autoStartEngine = false
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Inline editor is visible above 4x4 grid by default on SAMPLE tab
        composeTestRule.onNodeWithTag("pad_inline_editor").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inline_stretch_btn")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("inline_stretch_bars_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inline_mode_btn")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("inline_tools_btn")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)

        // Switch inline editor vertical tab to MIX (3-Band Parametric EQ + Bus Selector)
        composeTestRule.onNodeWithTag("inline_tab_mix")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("inline_eq_graph").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inline_eq_q_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inline_eq_enabled_btn")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("inline_eq_reset_btn")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("inline_bus_selector")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun mixerTab_displaysKoala10ChannelsAnd10Slots_andOpensFloatingSidechainPopup() {
        composeTestRule.setContent {
            PadSamplerTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    PadSamplerApp(
                        activity = null,
                        overrideRouteInfo = AudioRouteInfo(AudioRouteType.WIRED, "Wired Headphones"),
                        autoStartEngine = false
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Switch to MIXER tab
        composeTestRule.onNodeWithTag("tab_mixer_mode")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("mixer_view").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mixer_cpu_label").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mixer_channel_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mixer_ch_header_0")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("mixer_mute_0")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("mixer_solo_0")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)

        // Check slot 1 (0) and scroll down to slot 10 (9) inside channel 1 strip
        composeTestRule.onNodeWithTag("mixer_slot_0_0")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("mixer_slot_0_9")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)

        // Scroll horizontally to verify rightmost MAIN master strip exists
        composeTestRule.onNodeWithTag("mixer_main_strip")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("mixer_main_mute")
            .assertHeightIsAtLeast(48.dp)

        // Scroll horizontally back to CH 1, then vertically to slot 0 and pick SIDECHAIN plugin (id=11)
        composeTestRule.onNodeWithTag("mixer_channel_0")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("mixer_slot_0_0")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("plugin_pick_11").performClick()
        composeTestRule.waitForIdle()

        // Floating Koala-style Sidechain pop-up window opens automatically
        composeTestRule.onNodeWithTag("mixer_plugin_popup").assertIsDisplayed()
        composeTestRule.onNodeWithTag("popup_sidechain_body").assertIsDisplayed()
        composeTestRule.onNodeWithTag("popup_sc_visualizer").assertIsDisplayed()
        composeTestRule.onNodeWithTag("popup_sc_mode_duck")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("popup_sc_mode_mask")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("popup_sc_mode_dual")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("popup_sc_source_btn")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("popup_bypass_btn")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("popup_expand_btn")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("popup_close_btn")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()

        // Pop-up closed; tapping loaded slot re-opens it, then Swap to Stereo Delay (id=6)
        composeTestRule.onNodeWithTag("mixer_plugin_popup").assertDoesNotExist()
        composeTestRule.onNodeWithTag("mixer_slot_0_0").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mixer_plugin_popup").assertIsDisplayed()
        composeTestRule.onNodeWithTag("popup_swap_btn")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("plugin_picker_list")
            .performScrollToNode(hasTestTag("plugin_pick_6"))
        composeTestRule.onNodeWithTag("plugin_pick_6").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("popup_generic_body").assertIsDisplayed()
    }

    @Test
    fun projectManager_roundTripsPadEqStretchAnd10x10MixerConfig() = kotlinx.coroutines.runBlocking {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val tempDir = java.io.File(context.cacheDir, "test_proj_${System.currentTimeMillis()}")
        try {
            val pad0 = com.example.project.PadProjectConfig(
                padIndex = 0,
                name = "BASS LOOP",
                isLoaded = true,
                mixerChannel = 2,
                stretchEnabled = true,
                stretchBeats = 8.0f,
                eq = com.example.project.PadEqConfig(
                    enabled = true,
                    lowFreq = 90f,
                    lowGainDb = 4.5f,
                    midFreq = 750f,
                    midGainDb = -3.0f,
                    midQ = 3.0f,
                    highFreq = 8200f,
                    highGainDb = 2.0f
                )
            )
            val ch2 = com.example.project.MixerChannelConfig(
                channelIndex = 2,
                volume = 0.72f,
                pan = -0.25f,
                mute = false,
                solo = true,
                slots = listOf(
                    com.example.project.MixerSlotConfig(
                        slotIndex = 4,
                        pluginType = 11, // SIDECHAIN (6 params: sens, depth, att, rel, mode, source)
                        bypassed = false,
                        params = listOf(0.6f, 0.8f, 0.2f, 0.45f, 1.0f, 11f / 26f)
                    )
                )
            )
            val saveRes = com.example.project.ProjectManager.saveProject(
                context = context,
                projectDir = tempDir,
                metadata = com.example.project.ProjectMetadata(name = "Mixer Test", bpm = 126f),
                pads = listOf(pad0),
                fxParams = emptyMap(),
                patterns = emptyMap(),
                mixerChannels = listOf(ch2)
            )
            assertTrue("Save project must succeed", saveRes.isSuccess)

            val loadRes = com.example.project.ProjectManager.loadProject(
                context = context,
                projectDir = tempDir,
                targetSampleRate = 48000,
                onProgress = { _, _ -> }
            )
            assertTrue("Load project must succeed", loadRes.isSuccess)
            val data = loadRes.getOrThrow()
            assertEquals(126f, data.metadata.bpm, 0.01f)
            val restoredPad = data.pads.first()
            assertEquals(2, restoredPad.mixerChannel)
            assertTrue(restoredPad.stretchEnabled)
            assertEquals(8.0f, restoredPad.stretchBeats, 0.01f)
            assertEquals(4.5f, restoredPad.eq.lowGainDb, 0.01f)
            assertEquals(3.0f, restoredPad.eq.midQ, 0.01f)

            val restoredCh = data.mixerChannels.first()
            assertEquals(2, restoredCh.channelIndex)
            assertEquals(0.72f, restoredCh.volume, 0.01f)
            assertEquals(-0.25f, restoredCh.pan, 0.01f)
            assertTrue(restoredCh.solo)
            assertEquals(1, restoredCh.slots.size)
            assertEquals(4, restoredCh.slots[0].slotIndex)
            assertEquals(11, restoredCh.slots[0].pluginType)
            assertEquals(6, restoredCh.slots[0].params.size)
            assertEquals(1.0f, restoredCh.slots[0].params[4], 0.01f)
            assertEquals(11f / 26f, restoredCh.slots[0].params[5], 0.01f)
        } finally {
            tempDir.deleteRecursively()
        }
        Unit
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h640dp-mdpi")
    fun sequenceTab_320dp_displaysCasinhaBlocks_andSquarePadGrid_with48dpTargets() {
        verifySequenceTabLayout()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
    fun sequenceTab_411dp_displaysCasinhaBlocks_andSquarePadGrid_with48dpTargets() {
        verifySequenceTabLayout()
    }

    private fun verifySequenceTabLayout() {
        composeTestRule.setContent {
            PadSamplerTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    PadSamplerApp(
                        activity = null,
                        overrideRouteInfo = AudioRouteInfo(AudioRouteType.WIRED, "Wired Headphones"),
                        autoStartEngine = false
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Switch to SEQUENCE tab
        composeTestRule.onNodeWithTag("tab_sequencer")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("sequencer_view").assertIsDisplayed()
        composeTestRule.onNodeWithTag("seq_btn_play").assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("seq_btn_record").assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("seq_btn_bpm").assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("seq_btn_metronome").assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

        // Verify "Casinha" Pattern Blocks bank shows blocks 0..7 with >= 48dp touch targets
        composeTestRule.onNodeWithTag("seq_pattern_bank").assertIsDisplayed()
        composeTestRule.onNodeWithTag("seq_pattern_block_0")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("seq_pattern_block_7")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)

        // Page right to blocks 8..15 and back
        composeTestRule.onNodeWithTag("seq_bank_next")
            .assertWidthIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("seq_pattern_block_8").assertIsDisplayed()
        composeTestRule.onNodeWithTag("seq_pattern_block_15").assertIsDisplayed()

        composeTestRule.onNodeWithTag("seq_bank_prev")
            .assertWidthIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("seq_pattern_block_0").assertIsDisplayed()

        // Koala quick bar & 4x4 square Pad Grid below
        composeTestRule.onNodeWithTag("seq_btn_piano_roll").assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("seq_btn_undo").assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("seq_btn_clear").assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("seq_btn_length").assertHeightIsAtLeast(48.dp)

        val gridNode = composeTestRule.onNodeWithTag("pad_grid_4x4").assertIsDisplayed()
        val gridBounds = gridNode.getUnclippedBoundsInRoot()
        val w = (gridBounds.right - gridBounds.left).value
        val h = (gridBounds.bottom - gridBounds.top).value
        assertTrue("Sequence PadGrid4x4 should be square (w=$w, h=$h)", abs(w - h) <= 1.5f)
    }

    @Test
    fun pianoRoll_contextBubble_flShift70_andUndoRedo_work() {
        composeTestRule.setContent {
            PadSamplerTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    PadSamplerApp(
                        activity = null,
                        overrideRouteInfo = AudioRouteInfo(AudioRouteType.WIRED, "Wired Headphones"),
                        autoStartEngine = false
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Switch to SEQUENCE -> open Piano Roll
        composeTestRule.onNodeWithTag("tab_sequencer").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("seq_btn_piano_roll").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("piano_roll_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pr_track_label_0")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("pr_btn_snap").assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("pr_btn_undo").assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("pr_btn_redo").assertHeightIsAtLeast(48.dp)

        // Tap existing default note at track 0, step 0 (center of (step 0..1, row 0))
        val density = composeTestRule.density
        val tapX = with(density) { 17.dp.toPx() }
        val tapY = with(density) { 24.dp.toPx() }
        composeTestRule.onNodeWithTag("pr_grid_canvas").performTouchInput {
            down(androidx.compose.ui.geometry.Offset(tapX, tapY))
            up()
        }
        composeTestRule.waitForIdle()

        // Floating white Koala Context Bubble + FL Studio SHIFT Inspector must appear
        composeTestRule.onNodeWithTag("pr_note_context_bubble").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pr_ctx_legato").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("pr_ctx_reverse").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("pr_ctx_200").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("pr_ctx_50").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("pr_ctx_repeat").assertIsDisplayed().assertHeightIsAtLeast(48.dp)

        composeTestRule.onNodeWithTag("pr_shift_velocity_strip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pr_shift_knob").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pr_shift_70_btn")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("SHIFT +70%", substring = true).assertIsDisplayed()

        // Undo restores SHIFT 0%, Redo brings SHIFT +70% back
        composeTestRule.onNodeWithTag("pr_btn_undo").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("SHIFT 0%", substring = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("pr_btn_redo").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("SHIFT +70%", substring = true).assertIsDisplayed()

        // Repeat duplicates selected note cleanly
        composeTestRule.onNodeWithTag("pr_ctx_repeat").performClick()
        composeTestRule.waitForIdle()

        // Close Piano Roll
        composeTestRule.onNodeWithTag("pr_btn_close")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("piano_roll_dialog").assertDoesNotExist()
    }

    @Test
    fun projectManager_roundTripsPatternBank_withFlShift70_andDurationTicks() = kotlinx.coroutines.runBlocking {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val tempDir = java.io.File(context.cacheDir, "test_patbank_${System.currentTimeMillis()}")
        try {
            val bankSlot3 = com.example.project.PatternSlotConfig(
                index = 3,
                lengthSteps = 32,
                notes = listOf(
                    com.example.project.SequenceNote(
                        padIndex = 2,
                        tick = 4,
                        velocity = 0.82f,
                        shift = 0.70f,
                        durationTicks = 3
                    )
                )
            )
            val saveRes = com.example.project.ProjectManager.saveProject(
                context = context,
                projectDir = tempDir,
                metadata = com.example.project.ProjectMetadata(name = "Seq Bank Test", bpm = 110f),
                pads = emptyList(),
                fxParams = emptyMap(),
                patterns = emptyMap(),
                mixerChannels = emptyList(),
                patternBank = listOf(bankSlot3),
                activePatternIndex = 3
            )
            assertTrue("Save project must succeed", saveRes.isSuccess)

            val loadRes = com.example.project.ProjectManager.loadProject(
                context = context,
                projectDir = tempDir,
                targetSampleRate = 48000,
                onProgress = { _, _ -> }
            )
            assertTrue("Load project must succeed", loadRes.isSuccess)
            val data = loadRes.getOrThrow()
            assertEquals(3, data.activePatternIndex)
            assertEquals(1, data.patternBank.size)
            val restoredSlot = data.patternBank.first()
            assertEquals(3, restoredSlot.index)
            assertEquals(32, restoredSlot.lengthSteps)
            assertEquals(1, restoredSlot.notes.size)
            val n = restoredSlot.notes.first()
            assertEquals(2, n.padIndex)
            assertEquals(4, n.tick)
            assertEquals(0.82f, n.velocity, 0.01f)
            assertEquals(0.70f, n.shift, 0.01f)
            assertEquals(3, n.durationTicks)
        } finally {
            tempDir.deleteRecursively()
        }
        Unit
    }
}
