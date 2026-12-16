package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.NativeEngine
import com.example.project.FxPreset
import com.example.project.ProjectManager
import com.example.ui.theme.PastelBlue
import com.example.ui.theme.PastelMint
import com.example.ui.theme.PastelPink
import com.example.ui.theme.PastelYellow
import com.example.ui.theme.RetroBorder
import com.example.ui.theme.RetroDarkBg
import com.example.ui.theme.RetroGlassSurface
import com.example.ui.theme.RetroPanelBg
import com.example.ui.theme.RetroPlayGreen
import com.example.ui.theme.RetroTextDisabled
import com.example.ui.theme.RetroTextPrimary
import com.example.ui.theme.RetroTextSecondary

/**
 * Master Effects Rack containing 5 preallocated DSP modules:
 * 1. Filter (Andy Simper SVF Low-pass / High-pass)
 * 2. Bit-crusher (Retro 8-bit Quantization + Downsampling)
 * 3. Delay (Stereo Feedback Delay)
 * 4. Reverb (Freeverb Comb + Allpass network)
 * 5. Compressor (Dynamic Range Compressor with VCA ballistics)
 *
 * Each card features:
 * - Atomic bypass toggle with illuminated LED indicator
 * - Dedicated parameter knobs with double-tap reset and 10ms clickless smoothing
 * - 8-Bit Retro Glassmorphism styling with M3 pastel accents
 */
@Composable
fun EffectsRack(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val presets = remember { mutableStateListOf<FxPreset>() }
    var selectedPresetName by remember { mutableStateOf<String?>(null) }
    var rackVersion by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        val loaded = ProjectManager.loadFxPresets(context)
        presets.clear()
        presets.addAll(loaded)
    }

    fun applyPreset(preset: FxPreset) {
        selectedPresetName = preset.name
        preset.params.forEach { (name, value) ->
            val id = when (name) {
                "filter_cutoff" -> NativeEngine.PARAM_FILTER_CUTOFF
                "filter_res" -> NativeEngine.PARAM_FILTER_RES
                "filter_type" -> NativeEngine.PARAM_FILTER_TYPE
                "filter_wet" -> NativeEngine.PARAM_FILTER_WET
                "filter_bypass" -> NativeEngine.PARAM_FILTER_BYPASS
                "crush_rate" -> NativeEngine.PARAM_CRUSH_RATE
                "crush_depth" -> NativeEngine.PARAM_BITCRUSH
                "crush_wet" -> NativeEngine.PARAM_CRUSH_WET
                "crush_bypass" -> NativeEngine.PARAM_CRUSH_BYPASS
                "delay_time" -> NativeEngine.PARAM_DELAY
                "delay_feedback" -> NativeEngine.PARAM_DELAY_FEEDBACK
                "delay_wet" -> NativeEngine.PARAM_DELAY_WET
                "delay_bypass" -> NativeEngine.PARAM_DELAY_BYPASS
                "reverb_size" -> NativeEngine.PARAM_REVERB
                "reverb_damp" -> NativeEngine.PARAM_REVERB_DAMP
                "reverb_wet" -> NativeEngine.PARAM_REVERB_WET
                "reverb_bypass" -> NativeEngine.PARAM_REVERB_BYPASS
                "comp_thresh" -> NativeEngine.PARAM_COMP_THRESH
                "comp_ratio" -> NativeEngine.PARAM_COMP_RATIO
                "comp_attack" -> NativeEngine.PARAM_COMP_ATTACK
                "comp_release" -> NativeEngine.PARAM_COMP_RELEASE
                "comp_makeup" -> NativeEngine.PARAM_COMP_MAKEUP
                "comp_wet" -> NativeEngine.PARAM_COMP_WET
                "comp_bypass" -> NativeEngine.PARAM_COMP_BYPASS
                else -> -1
            }
            if (id >= 0) {
                NativeEngine.setParam(id, value)
            }
        }
        rackVersion++
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = RetroPanelBg,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, RetroBorder, RoundedCornerShape(8.dp))
            .testTag("effects_rack_container")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MASTER DSP EFFECTS CHAIN",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = RetroTextSecondary,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "5-BUS IN-PLACE DSP",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.sp,
                    color = PastelMint
                )
            }

            // Presets Row
            if (presets.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PRESET:",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 7.sp,
                        color = RetroTextDisabled
                    )
                    presets.forEach { preset ->
                        val isSelected = (preset.name == selectedPresetName)
                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { applyPreset(preset) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isSelected) PastelMint.copy(alpha = 0.25f) else RetroDarkBg)
                                    .border(1.dp, if (isSelected) PastelMint else RetroBorder, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = preset.name,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 8.sp,
                                    color = if (isSelected) PastelMint else RetroTextSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Horizontal Scrollable Cards List
            androidx.compose.runtime.key(rackVersion) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterCard()
                    BitcrushCard()
                    DelayCard()
                    ReverbCard()
                    CompressorCard()
                }
            }
        }
    }
}

/**
 * Effect Card Base Container with Header, Bypass Button, and LED Status.
 */
@Composable
private fun EffectCardContainer(
    title: String,
    accentColor: Color,
    bypassParamId: Int,
    testTagPrefix: String,
    modifier: Modifier = Modifier,
    headerExtra: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    var isBypassed by remember {
        mutableStateOf(NativeEngine.getParam(bypassParamId) > 0.5f)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(RetroGlassSurface)
            .border(1.dp, if (!isBypassed) accentColor.copy(alpha = 0.5f) else RetroBorder, RoundedCornerShape(6.dp))
            .padding(6.dp)
            .testTag(testTagPrefix)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Card Title & Bypass Toggle Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Bypass Toggle Button with >= 48.dp touch target
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .clickable {
                                val newBypassed = !isBypassed
                                isBypassed = newBypassed
                                NativeEngine.setEffectBypass(bypassParamId, newBypassed)
                            }
                            .testTag("${testTagPrefix}_bypass"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(RetroDarkBg)
                                .border(1.dp, if (!isBypassed) accentColor else RetroBorder, RoundedCornerShape(3.dp))
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            // Illuminated LED Dot
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (!isBypassed) RetroPlayGreen else RetroTextDisabled)
                            )
                            Text(
                                text = if (!isBypassed) "ON" else "BYP",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 7.sp,
                                color = if (!isBypassed) accentColor else RetroTextDisabled
                            )
                        }
                    }

                    Text(
                        text = title,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        color = if (!isBypassed) RetroTextPrimary else RetroTextSecondary
                    )
                }

                headerExtra?.invoke()
            }

            // Parameter Knobs Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                content()
            }
        }
    }
}

/**
 * 1. FILTER CARD (Low-pass / High-pass State Variable Filter)
 */
@Composable
private fun FilterCard() {
    var isHpMode by remember {
        mutableStateOf(NativeEngine.getParam(NativeEngine.PARAM_FILTER_TYPE) > 0.5f)
    }

    EffectCardContainer(
        title = "FILTER",
        accentColor = PastelMint,
        bypassParamId = NativeEngine.PARAM_FILTER_BYPASS,
        testTagPrefix = "fx_filter",
        headerExtra = {
            // Mode toggle button (LP / HP) with >= 48.dp touch target
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .clickable {
                        isHpMode = !isHpMode
                        NativeEngine.setParam(
                            NativeEngine.PARAM_FILTER_TYPE,
                            if (isHpMode) 1.0f else 0.0f
                        )
                    }
                    .testTag("filter_mode_toggle"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(PastelMint.copy(alpha = 0.15f))
                        .border(1.dp, PastelMint.copy(alpha = 0.5f), RoundedCornerShape(3.dp))
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (isHpMode) "HP" else "LP",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 7.sp,
                        color = PastelMint
                    )
                }
            }
        }
    ) {
        ParamKnob(
            paramId = NativeEngine.PARAM_FILTER_CUTOFF,
            label = "CUTOFF",
            valueRange = 20.0f..20000.0f,
            initial = NativeEngine.getParam(NativeEngine.PARAM_FILTER_CUTOFF).let { if (it <= 0f) 20000f else it },
            defaultValue = 20000.0f,
            displayFormatter = { freq ->
                if (freq >= 1000f) "%.1fk".format(freq / 1000f) else "%.0fHz".format(freq)
            },
            accentColor = PastelMint,
            sizeDp = 38.dp
        )

        ParamKnob(
            paramId = NativeEngine.PARAM_FILTER_RES,
            label = "RES",
            valueRange = 0.0f..0.95f,
            initial = NativeEngine.getParam(NativeEngine.PARAM_FILTER_RES),
            defaultValue = 0.0f,
            displayFormatter = { "%.0f%%".format(it * 100f) },
            accentColor = PastelMint,
            sizeDp = 38.dp
        )

        ParamKnob(
            paramId = NativeEngine.PARAM_FILTER_WET,
            label = "WET",
            valueRange = 0.0f..1.0f,
            initial = NativeEngine.getParam(NativeEngine.PARAM_FILTER_WET).let { if (it <= 0f) 1.0f else it },
            defaultValue = 1.0f,
            displayFormatter = { "%.0f%%".format(it * 100f) },
            accentColor = PastelMint,
            sizeDp = 38.dp
        )
    }
}

/**
 * 2. BITCRUSHER CARD (Quantization Depth + Downsample Rate)
 */
@Composable
private fun BitcrushCard() {
    EffectCardContainer(
        title = "CRUSHER",
        accentColor = PastelYellow,
        bypassParamId = NativeEngine.PARAM_CRUSH_BYPASS,
        testTagPrefix = "fx_crusher"
    ) {
        ParamKnob(
            paramId = NativeEngine.PARAM_BITCRUSH,
            label = "BITS",
            valueRange = 0.0f..1.0f,
            initial = NativeEngine.getParam(NativeEngine.PARAM_BITCRUSH),
            defaultValue = 0.0f,
            displayFormatter = { "%.0f%%".format(it * 100f) },
            accentColor = PastelYellow,
            sizeDp = 38.dp
        )

        ParamKnob(
            paramId = NativeEngine.PARAM_CRUSH_RATE,
            label = "RATE",
            valueRange = 1.0f..32.0f,
            initial = NativeEngine.getParam(NativeEngine.PARAM_CRUSH_RATE).coerceAtLeast(1.0f),
            defaultValue = 1.0f,
            displayFormatter = { "%.0fx".format(it) },
            accentColor = PastelYellow,
            sizeDp = 38.dp
        )

        ParamKnob(
            paramId = NativeEngine.PARAM_CRUSH_WET,
            label = "WET",
            valueRange = 0.0f..1.0f,
            initial = NativeEngine.getParam(NativeEngine.PARAM_CRUSH_WET).let { if (it <= 0f) 1.0f else it },
            defaultValue = 1.0f,
            displayFormatter = { "%.0f%%".format(it * 100f) },
            accentColor = PastelYellow,
            sizeDp = 38.dp
        )
    }
}

/**
 * 3. DELAY CARD (Stereo Feedback Delay)
 */
@Composable
private fun DelayCard() {
    EffectCardContainer(
        title = "DELAY",
        accentColor = PastelBlue,
        bypassParamId = NativeEngine.PARAM_DELAY_BYPASS,
        testTagPrefix = "fx_delay"
    ) {
        ParamKnob(
            paramId = NativeEngine.PARAM_DELAY,
            label = "TIME",
            valueRange = 0.02f..1.0f,
            initial = NativeEngine.getParam(NativeEngine.PARAM_DELAY).let { if (it <= 0f) 0.25f else it },
            defaultValue = 0.25f,
            displayFormatter = { "%.0fms".format(it * 1000f) },
            accentColor = PastelBlue,
            sizeDp = 38.dp
        )

        ParamKnob(
            paramId = NativeEngine.PARAM_DELAY_FEEDBACK,
            label = "FEEDBK",
            valueRange = 0.0f..0.85f,
            initial = NativeEngine.getParam(NativeEngine.PARAM_DELAY_FEEDBACK).let { if (it <= 0f) 0.35f else it },
            defaultValue = 0.35f,
            displayFormatter = { "%.0f%%".format(it * 100f) },
            accentColor = PastelBlue,
            sizeDp = 38.dp
        )

        ParamKnob(
            paramId = NativeEngine.PARAM_DELAY_WET,
            label = "WET",
            valueRange = 0.0f..1.0f,
            initial = NativeEngine.getParam(NativeEngine.PARAM_DELAY_WET).let { if (it <= 0f) 0.4f else it },
            defaultValue = 0.4f,
            displayFormatter = { "%.0f%%".format(it * 100f) },
            accentColor = PastelBlue,
            sizeDp = 38.dp
        )
    }
}

/**
 * 4. REVERB CARD (Freeverb Comb + Allpass Network)
 */
@Composable
private fun ReverbCard() {
    EffectCardContainer(
        title = "REVERB",
        accentColor = PastelPink,
        bypassParamId = NativeEngine.PARAM_REVERB_BYPASS,
        testTagPrefix = "fx_reverb"
    ) {
        ParamKnob(
            paramId = NativeEngine.PARAM_REVERB,
            label = "SIZE",
            valueRange = 0.0f..1.0f,
            initial = NativeEngine.getParam(NativeEngine.PARAM_REVERB).let { if (it <= 0f) 0.5f else it },
            defaultValue = 0.5f,
            displayFormatter = { "%.0f%%".format(it * 100f) },
            accentColor = PastelPink,
            sizeDp = 38.dp
        )

        ParamKnob(
            paramId = NativeEngine.PARAM_REVERB_DAMP,
            label = "DAMP",
            valueRange = 0.0f..1.0f,
            initial = NativeEngine.getParam(NativeEngine.PARAM_REVERB_DAMP).let { if (it <= 0f) 0.5f else it },
            defaultValue = 0.5f,
            displayFormatter = { "%.0f%%".format(it * 100f) },
            accentColor = PastelPink,
            sizeDp = 38.dp
        )

        ParamKnob(
            paramId = NativeEngine.PARAM_REVERB_WET,
            label = "WET",
            valueRange = 0.0f..1.0f,
            initial = NativeEngine.getParam(NativeEngine.PARAM_REVERB_WET).let { if (it <= 0f) 0.35f else it },
            defaultValue = 0.35f,
            displayFormatter = { "%.0f%%".format(it * 100f) },
            accentColor = PastelPink,
            sizeDp = 38.dp
        )
    }
}

/**
 * 5. COMPRESSOR CARD (VCA Dynamic Range Compressor)
 */
@Composable
private fun CompressorCard() {
    EffectCardContainer(
        title = "COMP",
        accentColor = PastelMint,
        bypassParamId = NativeEngine.PARAM_COMP_BYPASS,
        testTagPrefix = "fx_compressor"
    ) {
        ParamKnob(
            paramId = NativeEngine.PARAM_COMP_THRESH,
            label = "THRESH",
            valueRange = -40.0f..0.0f,
            initial = NativeEngine.getParam(NativeEngine.PARAM_COMP_THRESH).let { if (it >= 0f) -12.0f else it },
            defaultValue = -12.0f,
            displayFormatter = { "%.0fdB".format(it) },
            accentColor = PastelMint,
            sizeDp = 38.dp
        )

        ParamKnob(
            paramId = NativeEngine.PARAM_COMP_RATIO,
            label = "RATIO",
            valueRange = 1.0f..20.0f,
            initial = NativeEngine.getParam(NativeEngine.PARAM_COMP_RATIO).let { if (it <= 0f) 4.0f else it },
            defaultValue = 4.0f,
            displayFormatter = { "%.0f:1".format(it) },
            accentColor = PastelMint,
            sizeDp = 38.dp
        )

        ParamKnob(
            paramId = NativeEngine.PARAM_COMP_MAKEUP,
            label = "GAIN",
            valueRange = 0.0f..18.0f,
            initial = NativeEngine.getParam(NativeEngine.PARAM_COMP_MAKEUP),
            defaultValue = 0.0f,
            displayFormatter = { "+%.0fdB".format(it) },
            accentColor = PastelMint,
            sizeDp = 38.dp
        )

        ParamKnob(
            paramId = NativeEngine.PARAM_COMP_WET,
            label = "WET",
            valueRange = 0.0f..1.0f,
            initial = NativeEngine.getParam(NativeEngine.PARAM_COMP_WET).let { if (it <= 0f) 1.0f else it },
            defaultValue = 1.0f,
            displayFormatter = { "%.0f%%".format(it * 100f) },
            accentColor = PastelMint,
            sizeDp = 38.dp
        )
    }
}
