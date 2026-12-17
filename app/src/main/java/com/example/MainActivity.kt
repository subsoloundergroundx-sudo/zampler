package com.example

import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import com.example.audio.AudioRouteInfo
import com.example.audio.AudioRouteMonitor
import com.example.project.PadProjectConfig
import com.example.project.ProjectManager
import com.example.project.ProjectMetadata
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.project.MixerChannelConfig
import com.example.project.MixerSlotConfig
import com.example.project.PadEqConfig
import com.example.project.PatternSlotConfig
import com.example.project.SequenceNote
import com.example.audio.AudioDecoder
import com.example.ui.components.EffectsRack
import com.example.ui.components.MixerPluginId
import com.example.ui.components.MixerView
import com.example.ui.components.PadEditView
import com.example.ui.components.PadInlineEditor
import com.example.ui.components.ParamKnob
import com.example.ui.components.ParamSlider
import com.example.ui.components.PatternBankUtils
import com.example.ui.components.PianoRollDialog
import com.example.ui.components.SequencerView
import com.example.ui.components.defaultMixerChannels
import com.example.ui.theme.KoalaBurgundyBg
import com.example.ui.theme.KoalaCoral
import com.example.ui.theme.KoalaCyan
import com.example.ui.theme.KoalaEmptyPad
import com.example.ui.theme.KoalaPanelWine
import com.example.ui.theme.PadSamplerTheme
import com.example.ui.theme.PastelBlue
import com.example.ui.theme.PastelMint
import com.example.ui.theme.PastelPink
import com.example.ui.theme.PastelYellow
import com.example.ui.theme.RetroBorder
import com.example.ui.theme.RetroDarkBg
import com.example.ui.theme.RetroGlassSurface
import com.example.ui.theme.RetroPanelBg
import com.example.ui.theme.RetroPlayGreen
import com.example.ui.theme.RetroRecordRed
import com.example.ui.theme.RetroTextDisabled
import com.example.ui.theme.RetroTextPrimary
import com.example.ui.theme.RetroTextSecondary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {
    private var onStopSaveAction: (() -> Unit)? = null

    fun setOnStopSaveAction(action: () -> Unit) {
        onStopSaveAction = action
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PadSamplerTheme {
                PadSamplerApp(activity = this)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        onStopSaveAction?.invoke()
    }

    override fun onDestroy() {
        super.onDestroy()
        NativeEngine.stop()
    }
}

val PAD_COLORS = listOf(
    PastelPink, PastelMint, PastelBlue, PastelYellow,
    PastelPink, PastelMint, PastelBlue, PastelYellow,
    PastelPink, PastelMint, PastelBlue, PastelYellow,
    PastelPink, PastelMint, PastelBlue, PastelYellow
)

@Immutable
data class PadUiModel(
    val index: Int,
    val isLoaded: Boolean = false,
    val name: String = "",
    val durationSec: Float = 0.0f,
    val waveform: FloatArray = FloatArray(0),
    val mode: PadMode = PadMode.ONE_SHOT,
    val pitchSemitones: Float = 0.0f,
    val gain: Float = 0.9f,
    val pan: Float = 0.0f,
    val attackMs: Float = 2.0f,
    val releaseMs: Float = 50.0f,
    val chokeGroup: Int = -1,
    val mixerChannel: Int = -1,
    val stretchEnabled: Boolean = false,
    val stretchBeats: Float = 16.0f,
    val eq: PadEqConfig = PadEqConfig()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PadUiModel) return false
        return index == other.index &&
                isLoaded == other.isLoaded &&
                name == other.name &&
                durationSec == other.durationSec &&
                waveform.contentEquals(other.waveform) &&
                mode == other.mode &&
                pitchSemitones == other.pitchSemitones &&
                gain == other.gain &&
                pan == other.pan &&
                attackMs == other.attackMs &&
                releaseMs == other.releaseMs &&
                chokeGroup == other.chokeGroup &&
                mixerChannel == other.mixerChannel &&
                stretchEnabled == other.stretchEnabled &&
                stretchBeats == other.stretchBeats &&
                eq == other.eq
    }

    override fun hashCode(): Int {
        var result = index
        result = 31 * result + isLoaded.hashCode()
        result = 31 * result + name.hashCode()
        result = 31 * result + durationSec.hashCode()
        result = 31 * result + waveform.contentHashCode()
        result = 31 * result + mode.hashCode()
        result = 31 * result + pitchSemitones.hashCode()
        result = 31 * result + gain.hashCode()
        result = 31 * result + pan.hashCode()
        result = 31 * result + attackMs.hashCode()
        result = 31 * result + releaseMs.hashCode()
        result = 31 * result + chokeGroup
        result = 31 * result + mixerChannel
        result = 31 * result + stretchEnabled.hashCode()
        result = 31 * result + stretchBeats.hashCode()
        result = 31 * result + eq.hashCode()
        return result
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PadSamplerApp(
    activity: MainActivity? = null,
    overrideRouteInfo: AudioRouteInfo? = null,
    autoStartEngine: Boolean = true
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var isEngineRunning by remember { mutableStateOf(false) }
    var liveRouteInfo by remember { mutableStateOf(overrideRouteInfo ?: AudioRouteInfo()) }
    val audioRouteInfo = overrideRouteInfo ?: liveRouteInfo

    // Live audio telemetry polled at 30 fps
    var peakLevel by remember { mutableFloatStateOf(0.0f) }
    var peakHold by remember { mutableFloatStateOf(0.0f) }
    var cpuLoad by remember { mutableFloatStateOf(0.0f) }
    var xrunCount by remember { mutableIntStateOf(0) }
    var latencyMs by remember { mutableFloatStateOf(0.0f) }
    var sampleRate by remember { mutableIntStateOf(48000) }
    var bufferSize by remember { mutableIntStateOf(384) }
    var activeVoiceCount by remember { mutableIntStateOf(0) }

    // Controls
    var masterVolume by remember { mutableFloatStateOf(0.95f) }
    var masterMuted by remember { mutableStateOf(false) }
    var globalVelocity by remember { mutableFloatStateOf(1.0f) }

    // Import status
    var isImporting by remember { mutableStateOf(false) }
    var importStatusText by remember { mutableStateOf("") }
    var targetPadForImport by remember { mutableIntStateOf(0) }

    // Project Persistence & Kit State
    var isProjectLoading by remember { mutableStateOf(false) }
    var projectLoadingProgress by remember { mutableFloatStateOf(0.0f) }
    var projectLoadingText by remember { mutableStateOf("") }
    var showProjectDialog by remember { mutableStateOf(false) }
    // Layout editor mode (toggled from the top-bar ⋮ menu)
    var layoutEditMode by remember { mutableStateOf(false) }
    // Layout prototype: true = pads above the sample editor (SAMPLE tab, portrait)
    val layoutPrefs = remember { context.getSharedPreferences("padforge_layout", android.content.Context.MODE_PRIVATE) }
    var layoutPadsOnTop by remember { mutableStateOf(layoutPrefs.getBoolean("pads_on_top", false)) }

    // Long press action sheet
    var contextMenuPad by remember { mutableStateOf<Int?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Parameter Inspector & Koala-style Inline Editor Selection
    var inspectorPad by remember { mutableStateOf<Int?>(null) }
    var waveEditorPad by remember { mutableStateOf<Int?>(null) }
    var selectedPadIndex by remember { mutableIntStateOf(0) }
    var activeBottomTab by remember { mutableIntStateOf(0) } // 0=SAMPLE, 1=SEQUENCE, 2=MIXER, 3=FX
    var projectBpm by remember { mutableFloatStateOf(NativeEngine.getBpm()) }
    var mixerChannels by remember { mutableStateOf(defaultMixerChannels()) }

    // Koala Sequencer ("Casinha" 16 Pattern Bank + Piano Roll + Live Telemetry)
    var patternBank by remember { mutableStateOf(PatternBankUtils.defaultPatternBank()) }
    var activePatternIndex by remember { mutableIntStateOf(0) }
    var showPianoRoll by remember { mutableStateOf(false) }
    var seqIsPlaying by remember { mutableStateOf(NativeEngine.isPlaying()) }
    var seqIsRecording by remember { mutableStateOf(NativeEngine.isRecording()) }
    var seqMetronome by remember { mutableStateOf(NativeEngine.isMetronomeEnabled()) }
    var seqPlayheadFloat by remember { mutableFloatStateOf(0f) }
    var lastPatternVersion by remember { mutableIntStateOf(NativeEngine.getPatternVersion()) }
    val seqUndoStack = remember { mutableStateListOf<Pair<Int, List<PatternSlotConfig>>>() }
    val seqRedoStack = remember { mutableStateListOf<Pair<Int, List<PatternSlotConfig>>>() }

    // 16 Pads state
    val pads = remember {
        mutableStateMapOf<Int, PadUiModel>().apply {
            put(0, PadUiModel(0, isLoaded = true, name = "808 KICK", durationSec = 1.0f, waveform = FloatArray(36) { 1.0f - (it / 36f) }))
            put(1, PadUiModel(1, isLoaded = true, name = "RETRO SNARE", durationSec = 1.0f, waveform = FloatArray(36) { 0.8f * (1.0f - (it / 36f)) }))
            put(2, PadUiModel(2, isLoaded = true, name = "CLOSED HAT", durationSec = 0.25f, chokeGroup = 1, waveform = FloatArray(36) { 0.6f * (1.0f - (it / 15f).coerceAtMost(1f)) }))
            put(3, PadUiModel(3, isLoaded = true, name = "OPEN HAT", durationSec = 0.75f, chokeGroup = 1, waveform = FloatArray(36) { 0.75f * (1.0f - (it / 36f)) }))

            for (i in 4 until 16) {
                put(i, PadUiModel(i, isLoaded = false, name = "EMPTY"))
            }
        }
    }

    suspend fun saveCurrentProjectSync() {
        val padConfigs = (0 until 16).map { i ->
            val p = pads[i] ?: PadUiModel(i)
            PadProjectConfig(
                padIndex = i,
                name = p.name,
                isLoaded = p.isLoaded,
                isBuiltin = (i < 4),
                sampleFileName = if (p.isLoaded) "pad_$i.wav" else "",
                mode = p.mode,
                pitchSemitones = p.pitchSemitones,
                gain = p.gain,
                pan = p.pan,
                attackMs = p.attackMs,
                releaseMs = p.releaseMs,
                chokeGroup = p.chokeGroup,
                startFrame = 0,
                endFrame = 0,
                durationSec = p.durationSec,
                mixerChannel = p.mixerChannel,
                stretchEnabled = p.stretchEnabled,
                stretchBeats = p.stretchBeats,
                eq = p.eq
            )
        }

        val fxParams = mutableMapOf<Int, Float>()
        val fxParamIds = listOf(
            NativeEngine.PARAM_FILTER_CUTOFF, NativeEngine.PARAM_FILTER_RES, NativeEngine.PARAM_FILTER_TYPE,
            NativeEngine.PARAM_FILTER_WET, NativeEngine.PARAM_FILTER_BYPASS,
            NativeEngine.PARAM_CRUSH_RATE, NativeEngine.PARAM_BITCRUSH, NativeEngine.PARAM_CRUSH_WET,
            NativeEngine.PARAM_CRUSH_BYPASS,
            NativeEngine.PARAM_DELAY, NativeEngine.PARAM_DELAY_FEEDBACK, NativeEngine.PARAM_DELAY_WET,
            NativeEngine.PARAM_DELAY_BYPASS,
            NativeEngine.PARAM_REVERB, NativeEngine.PARAM_REVERB_DAMP, NativeEngine.PARAM_REVERB_WET,
            NativeEngine.PARAM_REVERB_BYPASS,
            NativeEngine.PARAM_COMP_THRESH, NativeEngine.PARAM_COMP_RATIO, NativeEngine.PARAM_COMP_ATTACK,
            NativeEngine.PARAM_COMP_RELEASE, NativeEngine.PARAM_COMP_MAKEUP, NativeEngine.PARAM_COMP_WET,
            NativeEngine.PARAM_COMP_BYPASS
        )
        fxParamIds.forEach { id ->
            fxParams[id] = NativeEngine.getParam(id)
        }

        val activeSlot = patternBank.getOrElse(activePatternIndex) { PatternSlotConfig(activePatternIndex) }
        val patterns = activeSlot.notes.groupBy { it.padIndex }.mapValues { (_, list) ->
            list.map { (it.tick / 2) to it.velocity }
        }

        val metadata = ProjectMetadata(
            name = "PadForge Session",
            bpm = NativeEngine.getBpm(),
            swing = NativeEngine.getSwing(),
            patternLength = activeSlot.lengthSteps.coerceIn(8, 64),
            masterVolume = masterVolume
        )

        ProjectManager.saveProject(
            context = context,
            projectDir = ProjectManager.getDefaultProjectDir(context),
            metadata = metadata,
            pads = padConfigs,
            fxParams = fxParams,
            patterns = patterns,
            mixerChannels = mixerChannels,
            patternBank = patternBank,
            activePatternIndex = activePatternIndex
        )
    }

    fun triggerAutoSave() {
        ProjectManager.scheduleAutoSave(coroutineScope) {
            saveCurrentProjectSync()
        }
    }

    fun commitPatternSlot(slotIdx: Int, newSlot: PatternSlotConfig, pushUndo: Boolean) {
        if (pushUndo) {
            if (seqUndoStack.size >= 40) seqUndoStack.removeAt(0)
            seqUndoStack.add(activePatternIndex to patternBank)
            seqRedoStack.clear()
        }
        patternBank = patternBank.map { if (it.index == slotIdx) newSlot else it }
        if (slotIdx == activePatternIndex) {
            PatternBankUtils.pushPatternToEngine(newSlot)
            lastPatternVersion = NativeEngine.getPatternVersion()
        }
        triggerAutoSave()
    }

    fun selectPatternSlot(slotIdx: Int) {
        val clamped = slotIdx.coerceIn(0, 15)
        activePatternIndex = clamped
        val slot = patternBank.getOrElse(clamped) { PatternSlotConfig(clamped) }
        PatternBankUtils.pushPatternToEngine(slot)
        lastPatternVersion = NativeEngine.getPatternVersion()
        triggerAutoSave()
    }

    fun undoSequenceEdit() {
        if (seqUndoStack.isEmpty()) return
        seqRedoStack.add(activePatternIndex to patternBank)
        val (prevActive, prevBank) = seqUndoStack.removeAt(seqUndoStack.lastIndex)
        activePatternIndex = prevActive.coerceIn(0, 15)
        patternBank = prevBank
        val activeSlot = prevBank.getOrElse(activePatternIndex) { PatternSlotConfig(activePatternIndex) }
        PatternBankUtils.pushPatternToEngine(activeSlot)
        lastPatternVersion = NativeEngine.getPatternVersion()
        triggerAutoSave()
    }

    fun redoSequenceEdit() {
        if (seqRedoStack.isEmpty()) return
        seqUndoStack.add(activePatternIndex to patternBank)
        val (nextActive, nextBank) = seqRedoStack.removeAt(seqRedoStack.lastIndex)
        activePatternIndex = nextActive.coerceIn(0, 15)
        patternBank = nextBank
        val activeSlot = nextBank.getOrElse(activePatternIndex) { PatternSlotConfig(activePatternIndex) }
        PatternBankUtils.pushPatternToEngine(activeSlot)
        lastPatternVersion = NativeEngine.getPatternVersion()
        triggerAutoSave()
    }

    fun restorePatternBankFromData(data: com.example.project.ProjectData) {
        if (data.patternBank.isNotEmpty()) {
            val byIdx = data.patternBank.associateBy { it.index }
            patternBank = (0 until 16).map { idx ->
                byIdx[idx] ?: PatternSlotConfig(idx, 16, emptyList())
            }
            activePatternIndex = data.activePatternIndex.coerceIn(0, 15)
        } else if (data.patterns.isNotEmpty()) {
            val notes = data.patterns.flatMap { (padIdx, steps) ->
                steps.map { (step, vel) ->
                    SequenceNote(
                        padIndex = padIdx,
                        tick = (step * 2).coerceIn(0, 127),
                        velocity = vel,
                        shift = 0f,
                        durationTicks = 2
                    )
                }
            }
            patternBank = (0 until 16).map { idx ->
                if (idx == 0) PatternSlotConfig(0, data.metadata.patternLength.coerceIn(8, 64), notes)
                else PatternSlotConfig(idx, 16, emptyList())
            }
            activePatternIndex = 0
        }
        val activeSlot = patternBank.getOrElse(activePatternIndex) { PatternSlotConfig(activePatternIndex) }
        PatternBankUtils.pushPatternToEngine(activeSlot)
        lastPatternVersion = NativeEngine.getPatternVersion()
        seqUndoStack.clear()
        seqRedoStack.clear()
    }

    // Auto-save on onStop (non-blocking IO flush to prevent ANR on background transitions)
    val onStopScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.IO) }
    LaunchedEffect(activity) {
        activity?.setOnStopSaveAction {
            onStopScope.launch {
                ProjectManager.flushAutoSave {
                    saveCurrentProjectSync()
                }
            }
        }
    }

    // Audio file picker
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val padIndex = targetPadForImport
            isImporting = true
            importStatusText = "DECODING AUDIO PCM..."

            coroutineScope.launch {
                val targetRate = if (sampleRate > 0) sampleRate else 48000
                val decodeResult = AudioDecoder.decodeAudioUri(context, uri, targetRate)

                decodeResult.onSuccess { decoded ->
                    importStatusText = "SWAPPING POINTER LOCK-FREE..."
                    val loaded = NativeEngine.loadSample(
                        padIndex = padIndex,
                        byteBuffer = decoded.directBuffer,
                        frames = decoded.frames,
                        sampleRate = decoded.sampleRate
                    )

                    if (loaded) {
                        pads[padIndex] = (pads[padIndex] ?: PadUiModel(padIndex)).copy(
                            isLoaded = true,
                            name = decoded.name,
                            durationSec = decoded.durationSec,
                            waveform = decoded.waveform
                        )
                        triggerAutoSave()
                        Toast.makeText(context, "Loaded into Pad %02d".format(padIndex + 1), Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Failed to swap sample", Toast.LENGTH_LONG).show()
                    }
                }.onFailure { err ->
                    Toast.makeText(context, "Decode error: ${err.message}", Toast.LENGTH_LONG).show()
                }

                isImporting = false
                importStatusText = ""
            }
        }
    }

    // SAF Kit ZIP Exporter
    val zipExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    saveCurrentProjectSync()
                    context.contentResolver.openOutputStream(uri)?.use { outStream ->
                        val res = ProjectManager.exportKitZip(ProjectManager.getDefaultProjectDir(context), outStream)
                        if (res.isSuccess) {
                            Toast.makeText(context, "Kit exported as ZIP successfully!", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Export error: ${res.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // SAF Kit ZIP Importer
    val zipImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                isProjectLoading = true
                projectLoadingText = "Unzipping kit archive..."
                projectLoadingProgress = 0.1f
                try {
                    context.contentResolver.openInputStream(uri)?.use { inStream ->
                        val impRes = ProjectManager.importKitZip(inStream, ProjectManager.getDefaultProjectDir(context))
                        if (impRes.isSuccess) {
                            val loadRes = ProjectManager.loadProject(
                                context = context,
                                projectDir = ProjectManager.getDefaultProjectDir(context),
                                targetSampleRate = if (sampleRate > 0) sampleRate else 48000,
                                onProgress = { p, s ->
                                    projectLoadingProgress = p
                                    projectLoadingText = s
                                }
                            )
                            loadRes.onSuccess { data ->
                                masterVolume = data.metadata.masterVolume
                                projectBpm = data.metadata.bpm
                                data.pads.forEach { p ->
                                    val old = pads[p.padIndex] ?: PadUiModel(p.padIndex)
                                    val wf = if (p.isLoaded) FloatArray(36) { 0.8f * (1.0f - (it / 36f)) } else FloatArray(0)
                                    pads[p.padIndex] = old.copy(
                                        isLoaded = p.isLoaded,
                                        name = p.name,
                                        mode = p.mode,
                                        pitchSemitones = p.pitchSemitones,
                                        gain = p.gain,
                                        pan = p.pan,
                                        attackMs = p.attackMs,
                                        releaseMs = p.releaseMs,
                                        chokeGroup = p.chokeGroup,
                                        durationSec = p.durationSec,
                                        waveform = wf,
                                        mixerChannel = p.mixerChannel,
                                        stretchEnabled = p.stretchEnabled,
                                        stretchBeats = p.stretchBeats,
                                        eq = p.eq
                                    )
                                }
                                if (data.mixerChannels.isNotEmpty()) {
                                    val byIdx = data.mixerChannels.associateBy { it.channelIndex }
                                    mixerChannels = defaultMixerChannels().map { defCh ->
                                        val loadedCh = byIdx[defCh.channelIndex] ?: return@map defCh
                                        val slotMap = loadedCh.slots.associateBy { it.slotIndex }
                                        loadedCh.copy(
                                            slots = defCh.slots.map { defSlot ->
                                                slotMap[defSlot.slotIndex] ?: defSlot
                                            }
                                        )
                                    }
                                }
                                restorePatternBankFromData(data)
                                Toast.makeText(context, "Kit restored from ZIP!", Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                Toast.makeText(context, "Reload error: ${err.message}", Toast.LENGTH_LONG).show()
                            }
                        } else {
                            Toast.makeText(context, "Import failed: ${impRes.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, "Import failed: ${e.message}", Toast.LENGTH_LONG).show()
                } finally {
                    isProjectLoading = false
                }
            }
        }
    }

    // Monitor headphone plug/unplug and Bluetooth transitions; reopen Oboe stream on background thread
    val routeMonitor = remember(context) {
        AudioRouteMonitor(context) { newInfo, shouldReopenStream ->
            liveRouteInfo = newInfo
            NativeEngine.setAudioDefaults(newInfo.sampleRate, newInfo.framesPerBurst)
            if (shouldReopenStream && isEngineRunning && NativeEngine.isAvailable) {
                coroutineScope.launch(Dispatchers.IO) {
                    val reopened = NativeEngine.restartStream(newInfo.sampleRate, newInfo.framesPerBurst)
                    if (reopened) {
                        sampleRate = NativeEngine.getSampleRate()
                        bufferSize = NativeEngine.getBufferSize()
                    }
                    isEngineRunning = NativeEngine.isRunning()
                }
            }
        }
    }

    DisposableEffect(routeMonitor, overrideRouteInfo) {
        if (overrideRouteInfo == null) {
            liveRouteInfo = routeMonitor.start()
            NativeEngine.setAudioDefaults(liveRouteInfo.sampleRate, liveRouteInfo.framesPerBurst)
        }
        onDispose {
            routeMonitor.stop()
        }
    }

    // Auto-start stream on launch (configured with device optimal sampleRate & burst) and restore saved project
    LaunchedEffect(autoStartEngine) {
        if (autoStartEngine && NativeEngine.isAvailable) {
            val (hwRate, hwBurst) = routeMonitor.queryHardwareConfig()
            NativeEngine.setAudioDefaults(hwRate, hwBurst)
            val started = kotlinx.coroutines.withContext(Dispatchers.IO) {
                NativeEngine.start()
            }
            isEngineRunning = started
            if (started) {
                sampleRate = NativeEngine.getSampleRate()
                bufferSize = NativeEngine.getBufferSize()
            }
        }

        // Fresh start with no saved project: empty pads and no demo pattern in the engine
        if (autoStartEngine && NativeEngine.isAvailable && !ProjectManager.hasSavedProject(context)) {
            kotlinx.coroutines.withContext(Dispatchers.IO) {
                NativeEngine.clearPattern()
                for (p in 0 until 16) NativeEngine.clearPad(p)
            }
        }

        if (autoStartEngine && ProjectManager.hasSavedProject(context)) {
            isProjectLoading = true
            val loadRes = ProjectManager.loadProject(
                context = context,
                projectDir = ProjectManager.getDefaultProjectDir(context),
                targetSampleRate = if (sampleRate > 0) sampleRate else 48000,
                onProgress = { prog, text ->
                    projectLoadingProgress = prog
                    projectLoadingText = text
                }
            )
            loadRes.onSuccess { data ->
                masterVolume = data.metadata.masterVolume
                projectBpm = data.metadata.bpm
                data.pads.forEach { p ->
                    val old = pads[p.padIndex] ?: PadUiModel(p.padIndex)
                    val wf = if (p.isLoaded) FloatArray(36) { 0.8f * (1.0f - (it / 36f)) } else FloatArray(0)
                    pads[p.padIndex] = old.copy(
                        isLoaded = p.isLoaded,
                        name = p.name,
                        mode = p.mode,
                        pitchSemitones = p.pitchSemitones,
                        gain = p.gain,
                        pan = p.pan,
                        attackMs = p.attackMs,
                        releaseMs = p.releaseMs,
                        chokeGroup = p.chokeGroup,
                        durationSec = p.durationSec,
                        waveform = wf,
                        mixerChannel = p.mixerChannel,
                        stretchEnabled = p.stretchEnabled,
                        stretchBeats = p.stretchBeats,
                        eq = p.eq
                    )
                }
                if (data.mixerChannels.isNotEmpty()) {
                    val byIdx = data.mixerChannels.associateBy { it.channelIndex }
                    mixerChannels = defaultMixerChannels().map { defCh ->
                        val loadedCh = byIdx[defCh.channelIndex] ?: return@map defCh
                        val slotMap = loadedCh.slots.associateBy { it.slotIndex }
                        loadedCh.copy(
                            slots = defCh.slots.map { defSlot ->
                                slotMap[defSlot.slotIndex] ?: defSlot
                            }
                        )
                    }
                }
                restorePatternBankFromData(data)
            }
            isProjectLoading = false
        } else {
            // Initial save
            saveCurrentProjectSync()
        }
    }

    // Polled at 30 fps (~33ms) from atomic variables
    LaunchedEffect(isEngineRunning) {
        while (isActive) {
            if (isEngineRunning) {
                val currentPeak = NativeEngine.getPeakLevel()
                peakLevel = currentPeak
                if (currentPeak > peakHold) {
                    peakHold = currentPeak
                } else {
                    peakHold = (peakHold * 0.94f).coerceAtLeast(0.0f)
                }

                cpuLoad = (NativeEngine.getCpuLoad() * 100f).coerceIn(0f, 100f)
                xrunCount = NativeEngine.getXRunCount()
                latencyMs = NativeEngine.getLatencyMillis()
                sampleRate = NativeEngine.getSampleRate()
                bufferSize = NativeEngine.getBufferSize()
                activeVoiceCount = NativeEngine.getActiveVoiceCount()
                projectBpm = NativeEngine.getBpm()

                val engPlay = NativeEngine.isPlaying()
                if (seqIsPlaying != engPlay) seqIsPlaying = engPlay
                val engRec = NativeEngine.isRecording()
                if (seqIsRecording != engRec) seqIsRecording = engRec
                val engMetro = NativeEngine.isMetronomeEnabled()
                if (seqMetronome != engMetro) seqMetronome = engMetro

                if (engPlay) {
                    seqPlayheadFloat = NativeEngine.getPlayheadStepFloat()
                }
                val patVer = NativeEngine.getPatternVersion()
                if (patVer != lastPatternVersion) {
                    lastPatternVersion = patVer
                    val captured = PatternBankUtils.captureEngineNotes()
                    val curSlot = patternBank.getOrElse(activePatternIndex) { PatternSlotConfig(activePatternIndex) }
                    // Only touch state when notes really changed, so the 30 fps loop does not recompose the whole screen
                    if (curSlot.notes != captured) {
                        patternBank = patternBank.map {
                            if (it.index == activePatternIndex) curSlot.copy(notes = captured) else it
                        }
                    }
                }
            }
            delay(33)
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(RetroDarkBg)
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            val isLandscape = maxWidth > maxHeight
            val isCompactHeight = maxHeight < 650.dp

            if (activeBottomTab != 0 && waveEditorPad == null) {
                BackHandler { activeBottomTab = 0 }
            }

            if (!isLandscape) {
                // PORTRAIT LAYOUT: TopBar (48dp) -> Koala Mode Tabs (48dp) -> Active Workspace
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TopBar(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        isEngineRunning = isEngineRunning,
                        activeVoices = activeVoiceCount,
                        latencyMs = latencyMs,
                        xrunCount = xrunCount,
                        peakLevel = peakLevel,
                        routeInfo = audioRouteInfo,
                        onToggleEngine = {
                            if (isEngineRunning) {
                                NativeEngine.stop()
                                isEngineRunning = false
                            } else {
                                val (hwRate, hwBurst) = routeMonitor.queryHardwareConfig()
                                NativeEngine.setAudioDefaults(hwRate, hwBurst)
                                isEngineRunning = NativeEngine.start()
                            }
                        },
                        onPanicStop = { NativeEngine.stopAll() },
                        onOpenProjectMenu = { showProjectDialog = true },
                        layoutEditMode = layoutEditMode,
                        onLayoutEditToggle = { layoutEditMode = !layoutEditMode }
                    )

                    KoalaModeTabBar(
                        activeTab = activeBottomTab,
                        onSelectTab = { activeBottomTab = it }
                    )

                    if (audioRouteInfo.isBluetooth) {
                        BluetoothLatencyWarningBanner(deviceName = audioRouteInfo.deviceName)
                    }

                    if (isImporting) {
                        ImportProgressBanner(statusText = importStatusText)
                    }

                    when (activeBottomTab) {
                        0 -> {
                            // SAMPLE: Real-time Koala-style Pad Inline Editor ABOVE 4x4 Pad Grid
                            val currentPad = pads[selectedPadIndex] ?: PadUiModel(selectedPadIndex)
                            if (layoutEditMode) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(RetroDarkBg)
                                        .border(1.dp, PastelYellow, RoundedCornerShape(6.dp))
                                        .clickable {
                                            layoutPadsOnTop = !layoutPadsOnTop
                                            layoutPrefs.edit().putBoolean("pads_on_top", layoutPadsOnTop).apply()
                                        }
                                        .testTag("layout_swap_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (layoutPadsOnTop) "PADS EM CIMA: TROCAR" else "EDITOR EM CIMA: TROCAR",
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = PastelYellow
                                    )
                                }
                            }
                            val editorSlot: @Composable ColumnScope.() -> Unit = {
                            PadInlineEditor(
                                pad = currentPad,
                                bpm = projectBpm,
                                isEngineRunning = isEngineRunning,
                                isCompactHeight = isCompactHeight,
                                onUpdatePad = { updated ->
                                    pads[updated.index] = updated
                                    triggerAutoSave()
                                },
                                onRequestFullWaveEdit = { idx ->
                                    waveEditorPad = idx
                                },
                                onRequestImportAudio = { idx ->
                                    targetPadForImport = idx
                                    audioPickerLauncher.launch(arrayOf("audio/*", "application/ogg"))
                                },
                                onDeletePad = { idx ->
                                    NativeEngine.clearPad(idx)
                                    pads[idx] = PadUiModel(idx, isLoaded = false, name = "EMPTY")
                                    triggerAutoSave()
                                    Toast.makeText(context, "Pad %02d cleared".format(idx + 1), Toast.LENGTH_SHORT).show()
                                }
                            )
                            }
                            val gridSlot: @Composable ColumnScope.() -> Unit = {
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                val gridSize = minOf(maxWidth, maxHeight)
                                PadGrid4x4(
                                    modifier = Modifier.size(gridSize),
                                    pads = pads,
                                    selectedPadIndex = selectedPadIndex,
                                    isEnabled = !isProjectLoading,
                                    onSelectPad = { index ->
                                        selectedPadIndex = index
                                    },
                                    onEmptyPadTap = { index ->
                                        selectedPadIndex = index
                                        targetPadForImport = index
                                        audioPickerLauncher.launch(arrayOf("audio/*", "application/ogg"))
                                    },
                                    onLongPress = { index ->
                                        selectedPadIndex = index
                                        contextMenuPad = index
                                    }
                                )
                            }
                            }
                            if (layoutPadsOnTop) { gridSlot(); editorSlot() } else { editorSlot(); gridSlot() }
                        }
                        1 -> {
                            // SEQUENCE: Koala Transport + "Casinha" Pattern Blocks + Quick Toolbar ABOVE 4x4 Pad Grid (No nested scroll!)
                            val activeSlot = patternBank.getOrElse(activePatternIndex) { PatternSlotConfig(activePatternIndex) }
                            SequencerView(
                                patternBank = patternBank,
                                activePatternIndex = activePatternIndex,
                                bpm = projectBpm,
                                isPlaying = seqIsPlaying,
                                isRecording = seqIsRecording,
                                metronomeEnabled = seqMetronome,
                                playheadStepFloat = seqPlayheadFloat,
                                canUndo = seqUndoStack.isNotEmpty(),
                                isCompactHeight = isCompactHeight,
                                onSelectPattern = { slotIdx -> selectPatternSlot(slotIdx) },
                                onUpdatePatternSlot = { idx, slot, pushUndo -> commitPatternSlot(idx, slot, pushUndo) },
                                onOpenPianoRoll = { showPianoRoll = true },
                                onUndo = { undoSequenceEdit() },
                                onClearActivePattern = {
                                    commitPatternSlot(
                                        activePatternIndex,
                                        activeSlot.copy(notes = emptyList()),
                                        true
                                    )
                                },
                                onChangeLength = { newLen ->
                                    commitPatternSlot(
                                        activePatternIndex,
                                        activeSlot.copy(
                                            lengthSteps = newLen,
                                            notes = activeSlot.notes.filter { it.tick < newLen * 2 }
                                        ),
                                        true
                                    )
                                },
                                onTogglePlay = {
                                    val next = !seqIsPlaying
                                    NativeEngine.setPlaying(next)
                                    seqIsPlaying = next
                                },
                                onToggleRecord = {
                                    val next = !seqIsRecording
                                    NativeEngine.setRecording(next)
                                    seqIsRecording = next
                                },
                                onToggleMetronome = {
                                    val next = !seqMetronome
                                    NativeEngine.setMetronome(next)
                                    seqMetronome = next
                                },
                                onBpmChanged = { newBpm ->
                                    projectBpm = newBpm
                                    triggerAutoSave()
                                }
                            )

                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                val gridSize = minOf(maxWidth, maxHeight)
                                PadGrid4x4(
                                    modifier = Modifier.size(gridSize),
                                    pads = pads,
                                    selectedPadIndex = selectedPadIndex,
                                    isEnabled = !isProjectLoading,
                                    onSelectPad = { index ->
                                        selectedPadIndex = index
                                    },
                                    onEmptyPadTap = { index ->
                                        selectedPadIndex = index
                                        targetPadForImport = index
                                        audioPickerLauncher.launch(arrayOf("audio/*", "application/ogg"))
                                    },
                                    onLongPress = { index ->
                                        selectedPadIndex = index
                                        contextMenuPad = index
                                    }
                                )
                            }
                        }
                        2 -> {
                            MixerView(
                                channels = mixerChannels,
                                pads = pads,
                                isEngineRunning = isEngineRunning,
                                cpuLoad = cpuLoad,
                                masterVolume = masterVolume,
                                masterMuted = masterMuted,
                                onMasterVolumeDrag = { vol ->
                                    if (!masterMuted) NativeEngine.setMasterGain(vol)
                                },
                                onMasterVolumeCommit = { vol ->
                                    masterVolume = vol
                                    if (!masterMuted) NativeEngine.setMasterGain(vol)
                                    triggerAutoSave()
                                },
                                onToggleMasterMute = {
                                    val nextMute = !masterMuted
                                    masterMuted = nextMute
                                    NativeEngine.setMasterGain(if (nextMute) 0f else masterVolume)
                                },
                                onUpdateChannel = { chIdx, transform ->
                                    mixerChannels = mixerChannels.map { ch ->
                                        if (ch.channelIndex == chIdx) transform(ch) else ch
                                    }
                                    triggerAutoSave()
                                },
                                onAssignPadToChannel = { padIdx, chIdx ->
                                    NativeEngine.setPadMixerChannel(padIdx, chIdx)
                                    val old = pads[padIdx] ?: PadUiModel(padIdx)
                                    pads[padIdx] = old.copy(mixerChannel = chIdx)
                                    triggerAutoSave()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                        }
                        else -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                EffectsRack()
                                BottomControlsSection(
                                    masterVolume = masterVolume,
                                    onVolumeChange = { vol ->
                                        masterVolume = vol
                                        NativeEngine.setMasterGain(vol)
                                        triggerAutoSave()
                                    },
                                    velocity = globalVelocity,
                                    onVelocityChange = { globalVelocity = it },
                                    inspectorPad = inspectorPad,
                                    onOpenInspector = {
                                        inspectorPad = if (inspectorPad != null) null else selectedPadIndex
                                    }
                                )
                            }
                        }
                    }

                    // Inspector Drawer if explicitly opened
                    inspectorPad?.let { padIdx ->
                        val pad = pads[padIdx] ?: PadUiModel(padIdx)
                        PadParamInspector(
                            pad = pad,
                            onClose = { inspectorPad = null },
                            onOpenWaveEdit = {
                                waveEditorPad = padIdx
                                inspectorPad = null
                            },
                            onModeChange = { mode ->
                                pads[padIdx] = (pads[padIdx] ?: pad).copy(mode = mode)
                                NativeEngine.setPadMode(padIdx, mode)
                                triggerAutoSave()
                            },
                            onPitchPreview = { pitch ->
                                NativeEngine.setPadPitch(padIdx, pitch)
                            },
                            onPitchCommit = { pitch ->
                                pads[padIdx] = (pads[padIdx] ?: pad).copy(pitchSemitones = pitch)
                                NativeEngine.setPadPitch(padIdx, pitch)
                                triggerAutoSave()
                            },
                            onAttackPreview = { att ->
                                NativeEngine.setPadAttack(padIdx, att)
                            },
                            onAttackCommit = { att ->
                                pads[padIdx] = (pads[padIdx] ?: pad).copy(attackMs = att)
                                NativeEngine.setPadAttack(padIdx, att)
                                triggerAutoSave()
                            },
                            onReleasePreview = { rel ->
                                NativeEngine.setPadRelease(padIdx, rel)
                            },
                            onReleaseCommit = { rel ->
                                pads[padIdx] = (pads[padIdx] ?: pad).copy(releaseMs = rel)
                                NativeEngine.setPadRelease(padIdx, rel)
                                triggerAutoSave()
                            },
                            onChokeChange = { choke ->
                                pads[padIdx] = (pads[padIdx] ?: pad).copy(chokeGroup = choke)
                                NativeEngine.setPadChoke(padIdx, choke)
                                triggerAutoSave()
                            }
                        )
                    }
                }
            } else {
                // LANDSCAPE LAYOUT
                if (activeBottomTab == 2) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TopBar(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                isEngineRunning = isEngineRunning,
                                activeVoices = activeVoiceCount,
                                latencyMs = latencyMs,
                                xrunCount = xrunCount,
                                peakLevel = peakLevel,
                                routeInfo = audioRouteInfo,
                                onToggleEngine = {
                                    if (isEngineRunning) {
                                        NativeEngine.stop()
                                        isEngineRunning = false
                                    } else {
                                        val (hwRate, hwBurst) = routeMonitor.queryHardwareConfig()
                                        NativeEngine.setAudioDefaults(hwRate, hwBurst)
                                        isEngineRunning = NativeEngine.start()
                                    }
                                },
                                onPanicStop = { NativeEngine.stopAll() },
                                onOpenProjectMenu = { showProjectDialog = true },
                        layoutEditMode = layoutEditMode,
                        onLayoutEditToggle = { layoutEditMode = !layoutEditMode }
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                KoalaModeTabBar(
                                    activeTab = activeBottomTab,
                                    onSelectTab = { activeBottomTab = it }
                                )
                            }
                        }
                        MixerView(
                            channels = mixerChannels,
                            pads = pads,
                            isEngineRunning = isEngineRunning,
                            cpuLoad = cpuLoad,
                            masterVolume = masterVolume,
                            masterMuted = masterMuted,
                            onMasterVolumeDrag = { vol ->
                                if (!masterMuted) NativeEngine.setMasterGain(vol)
                            },
                            onMasterVolumeCommit = { vol ->
                                masterVolume = vol
                                if (!masterMuted) NativeEngine.setMasterGain(vol)
                                triggerAutoSave()
                            },
                            onToggleMasterMute = {
                                val nextMute = !masterMuted
                                masterMuted = nextMute
                                NativeEngine.setMasterGain(if (nextMute) 0f else masterVolume)
                            },
                            onUpdateChannel = { chIdx, transform ->
                                mixerChannels = mixerChannels.map { ch ->
                                    if (ch.channelIndex == chIdx) transform(ch) else ch
                                }
                                triggerAutoSave()
                            },
                            onAssignPadToChannel = { padIdx, chIdx ->
                                NativeEngine.setPadMixerChannel(padIdx, chIdx)
                                val old = pads[padIdx] ?: PadUiModel(padIdx)
                                pads[padIdx] = old.copy(mixerChannel = chIdx)
                                triggerAutoSave()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Left Column: Controls + Inline Editor (weight 0.44)
                        Column(
                            modifier = Modifier
                                .weight(0.44f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(end = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TopBar(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                isEngineRunning = isEngineRunning,
                                activeVoices = activeVoiceCount,
                                latencyMs = latencyMs,
                                xrunCount = xrunCount,
                                peakLevel = peakLevel,
                                routeInfo = audioRouteInfo,
                                onToggleEngine = {
                                    if (isEngineRunning) {
                                        NativeEngine.stop()
                                        isEngineRunning = false
                                    } else {
                                        val (hwRate, hwBurst) = routeMonitor.queryHardwareConfig()
                                        NativeEngine.setAudioDefaults(hwRate, hwBurst)
                                        isEngineRunning = NativeEngine.start()
                                    }
                                },
                                onPanicStop = { NativeEngine.stopAll() },
                                onOpenProjectMenu = { showProjectDialog = true },
                        layoutEditMode = layoutEditMode,
                        onLayoutEditToggle = { layoutEditMode = !layoutEditMode }
                            )

                            KoalaModeTabBar(
                                activeTab = activeBottomTab,
                                onSelectTab = { activeBottomTab = it }
                            )

                            if (audioRouteInfo.isBluetooth) {
                                BluetoothLatencyWarningBanner(deviceName = audioRouteInfo.deviceName)
                            }

                            if (isImporting) {
                                ImportProgressBanner(statusText = importStatusText)
                            }

                            when (activeBottomTab) {
                                0 -> {
                                    val currentPad = pads[selectedPadIndex] ?: PadUiModel(selectedPadIndex)
                                    PadInlineEditor(
                                        pad = currentPad,
                                        bpm = projectBpm,
                                        isEngineRunning = isEngineRunning,
                                        isCompactHeight = true,
                                        onUpdatePad = { updated ->
                                            pads[updated.index] = updated
                                            triggerAutoSave()
                                        },
                                        onRequestFullWaveEdit = { idx -> waveEditorPad = idx },
                                        onRequestImportAudio = { idx ->
                                            targetPadForImport = idx
                                            audioPickerLauncher.launch(arrayOf("audio/*", "application/ogg"))
                                        },
                                        onDeletePad = { idx ->
                                            NativeEngine.clearPad(idx)
                                            pads[idx] = PadUiModel(idx, isLoaded = false, name = "EMPTY")
                                            triggerAutoSave()
                                        }
                                    )
                                }
                                1 -> {
                                    val activeSlot = patternBank.getOrElse(activePatternIndex) { PatternSlotConfig(activePatternIndex) }
                                    SequencerView(
                                        patternBank = patternBank,
                                        activePatternIndex = activePatternIndex,
                                        bpm = projectBpm,
                                        isPlaying = seqIsPlaying,
                                        isRecording = seqIsRecording,
                                        metronomeEnabled = seqMetronome,
                                        playheadStepFloat = seqPlayheadFloat,
                                        canUndo = seqUndoStack.isNotEmpty(),
                                        isCompactHeight = true,
                                        onSelectPattern = { slotIdx -> selectPatternSlot(slotIdx) },
                                        onUpdatePatternSlot = { idx, slot, pushUndo -> commitPatternSlot(idx, slot, pushUndo) },
                                        onOpenPianoRoll = { showPianoRoll = true },
                                        onUndo = { undoSequenceEdit() },
                                        onClearActivePattern = {
                                            commitPatternSlot(
                                                activePatternIndex,
                                                activeSlot.copy(notes = emptyList()),
                                                true
                                            )
                                        },
                                        onChangeLength = { newLen ->
                                            commitPatternSlot(
                                                activePatternIndex,
                                                activeSlot.copy(
                                                    lengthSteps = newLen,
                                                    notes = activeSlot.notes.filter { it.tick < newLen * 2 }
                                                ),
                                                true
                                            )
                                        },
                                        onTogglePlay = {
                                            val next = !seqIsPlaying
                                            NativeEngine.setPlaying(next)
                                            seqIsPlaying = next
                                        },
                                        onToggleRecord = {
                                            val next = !seqIsRecording
                                            NativeEngine.setRecording(next)
                                            seqIsRecording = next
                                        },
                                        onToggleMetronome = {
                                            val next = !seqMetronome
                                            NativeEngine.setMetronome(next)
                                            seqMetronome = next
                                        },
                                        onBpmChanged = { newBpm ->
                                            projectBpm = newBpm
                                            triggerAutoSave()
                                        }
                                    )
                                }
                                else -> EffectsRack()
                            }

                            LandscapeControls(
                                masterVolume = masterVolume,
                                onVolumeChange = { vol ->
                                    masterVolume = vol
                                    NativeEngine.setMasterGain(vol)
                                    triggerAutoSave()
                                },
                                velocity = globalVelocity,
                                onVelocityChange = { globalVelocity = it },
                                cpuLoad = cpuLoad,
                                sampleRate = sampleRate,
                                bufferSize = bufferSize
                            )
                        }

                        // Right Column: Pad Grid 4x4 (weight 0.56, square 1:1 aspect ratio)
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(0.56f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            val gridSize = minOf(maxWidth, maxHeight)
                            PadGrid4x4(
                                modifier = Modifier.size(gridSize),
                                pads = pads,
                                selectedPadIndex = selectedPadIndex,
                                isEnabled = !isProjectLoading,
                                onSelectPad = { index ->
                                    selectedPadIndex = index
                                },
                                onEmptyPadTap = { index ->
                                    selectedPadIndex = index
                                    targetPadForImport = index
                                    audioPickerLauncher.launch(arrayOf("audio/*", "application/ogg"))
                                },
                                onLongPress = { index ->
                                    selectedPadIndex = index
                                    contextMenuPad = index
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Pad Context Bottom Sheet: [REPLACE], [CLEAR], [EDIT]
    contextMenuPad?.let { padIndex ->
        val pad = pads[padIndex] ?: PadUiModel(padIndex)
        ModalBottomSheet(
            onDismissRequest = { contextMenuPad = null },
            sheetState = sheetState,
            containerColor = RetroPanelBg,
            scrimColor = Color.Black.copy(alpha = 0.65f),
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(PAD_COLORS[padIndex])
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "PAD %02d // %s".format(padIndex + 1, if (pad.isLoaded) pad.name else "EMPTY"),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = PAD_COLORS[padIndex]
                    )
                }

                // Action: REPLACE / IMPORT SAMPLE
                ContextActionButton(
                    icon = Icons.Default.FileOpen,
                    label = if (pad.isLoaded) "REPLACE AUDIO SAMPLE" else "IMPORT AUDIO SAMPLE",
                    accent = PastelMint,
                    onClick = {
                        contextMenuPad = null
                        targetPadForImport = padIndex
                        audioPickerLauncher.launch(arrayOf("audio/*", "application/ogg"))
                    }
                )

                // Action: WAVE EDIT / SLICE
                if (pad.isLoaded) {
                    ContextActionButton(
                        icon = Icons.Default.PlayArrow,
                        label = "WAVE EDIT / SLICE (TRIM & DSP)",
                        accent = PastelMint,
                        onClick = {
                            val target = padIndex
                            contextMenuPad = null
                            waveEditorPad = target
                        }
                    )
                }

                // Action: EDIT PARAMETERS
                ContextActionButton(
                    icon = Icons.Default.Tune,
                    label = "EDIT PAD PARAMETERS",
                    accent = PastelBlue,
                    onClick = {
                        contextMenuPad = null
                        inspectorPad = padIndex
                    }
                )

                // Action: CLEAR PAD
                if (pad.isLoaded) {
                    ContextActionButton(
                        icon = Icons.Default.Clear,
                        label = "CLEAR PAD (REMOVE AUDIO)",
                        accent = RetroRecordRed,
                        onClick = {
                            contextMenuPad = null
                            NativeEngine.clearPad(padIndex)
                            pads[padIndex] = PadUiModel(padIndex, isLoaded = false, name = "EMPTY")
                            Toast.makeText(context, "Pad %02d cleared".format(padIndex + 1), Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Full Waveform Editor & Slicer Modal Overlay (Stage 8)
    waveEditorPad?.let { padIdx ->
        val pad = pads[padIdx] ?: PadUiModel(padIdx)
        BackHandler { waveEditorPad = null }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.95f))
        ) {
            PadEditView(
                padIndex = padIdx,
                padModel = pad,
                onClose = { waveEditorPad = null },
                onSampleModified = { newDurationSec, newWaveform ->
                    pads[padIdx] = (pads[padIdx] ?: PadUiModel(padIdx)).copy(
                        durationSec = newDurationSec,
                        waveform = newWaveform
                    )
                }
            )
        }
    }

    // Koala Piano Roll Fullscreen Modal Overlay (with FL Studio Micro-Timing Shift Knob)
    if (showPianoRoll) {
        val activeSlot = patternBank.getOrElse(activePatternIndex) { PatternSlotConfig(activePatternIndex) }
        PianoRollDialog(
            patternSlot = activeSlot,
            pads = pads,
            isPlaying = seqIsPlaying,
            isRecording = seqIsRecording,
            playheadStepFloat = seqPlayheadFloat,
            canUndo = seqUndoStack.isNotEmpty(),
            canRedo = seqRedoStack.isNotEmpty(),
            onTogglePlay = {
                val next = !seqIsPlaying
                NativeEngine.setPlaying(next)
                seqIsPlaying = next
            },
            onToggleRecord = {
                val next = !seqIsRecording
                NativeEngine.setRecording(next)
                seqIsRecording = next
            },
            onChangeLength = { newLen ->
                commitPatternSlot(
                    activePatternIndex,
                    activeSlot.copy(
                        lengthSteps = newLen,
                        notes = activeSlot.notes.filter { it.tick < newLen * 2 }
                    ),
                    true
                )
            },
            onCommitNotes = { newNotes ->
                commitPatternSlot(activePatternIndex, activeSlot.copy(notes = newNotes), true)
            },
            onUndo = { undoSequenceEdit() },
            onRedo = { redoSequenceEdit() },
            onClose = { showPianoRoll = false }
        )
    }

    // Project Manager Dialog
    if (showProjectDialog) {
        ProjectDialog(
            onDismiss = { showProjectDialog = false },
            onSaveNow = {
                showProjectDialog = false
                coroutineScope.launch {
                    saveCurrentProjectSync()
                    Toast.makeText(context, "Project saved to disk!", Toast.LENGTH_SHORT).show()
                }
            },
            onReload = {
                showProjectDialog = false
                coroutineScope.launch {
                    isProjectLoading = true
                    val loadRes = ProjectManager.loadProject(
                        context = context,
                        projectDir = ProjectManager.getDefaultProjectDir(context),
                        targetSampleRate = if (sampleRate > 0) sampleRate else 48000,
                        onProgress = { p, s ->
                            projectLoadingProgress = p
                            projectLoadingText = s
                        }
                    )
                    loadRes.onSuccess { data ->
                        masterVolume = data.metadata.masterVolume
                        projectBpm = data.metadata.bpm
                        data.pads.forEach { p ->
                            val old = pads[p.padIndex] ?: PadUiModel(p.padIndex)
                            val wf = if (p.isLoaded) FloatArray(36) { 0.8f * (1.0f - (it / 36f)) } else FloatArray(0)
                            pads[p.padIndex] = old.copy(
                                isLoaded = p.isLoaded,
                                name = p.name,
                                mode = p.mode,
                                pitchSemitones = p.pitchSemitones,
                                gain = p.gain,
                                pan = p.pan,
                                attackMs = p.attackMs,
                                releaseMs = p.releaseMs,
                                chokeGroup = p.chokeGroup,
                                durationSec = p.durationSec,
                                waveform = wf,
                                mixerChannel = p.mixerChannel,
                                stretchEnabled = p.stretchEnabled,
                                stretchBeats = p.stretchBeats,
                                eq = p.eq
                            )
                        }
                        if (data.mixerChannels.isNotEmpty()) {
                            val byIdx = data.mixerChannels.associateBy { it.channelIndex }
                            mixerChannels = defaultMixerChannels().map { defCh ->
                                val loadedCh = byIdx[defCh.channelIndex] ?: return@map defCh
                                val slotMap = loadedCh.slots.associateBy { it.slotIndex }
                                loadedCh.copy(
                                    slots = defCh.slots.map { defSlot ->
                                        slotMap[defSlot.slotIndex] ?: defSlot
                                    }
                                )
                            }
                        }
                        restorePatternBankFromData(data)
                        Toast.makeText(context, "Project reloaded!", Toast.LENGTH_SHORT).show()
                    }.onFailure { err ->
                        Toast.makeText(context, "Failed to reload: ${err.message}", Toast.LENGTH_LONG).show()
                    }
                    isProjectLoading = false
                }
            },
            onExportZip = {
                showProjectDialog = false
                zipExportLauncher.launch("PadForge_Kit.zip")
            },
            onImportZip = {
                showProjectDialog = false
                zipImportLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
            },
            onResetDefault = {
                showProjectDialog = false
                coroutineScope.launch {
                    NativeEngine.clearPattern()
                    for (i in 0 until 16) {
                        NativeEngine.clearPad(i)
                        NativeEngine.resetPadEq(i)
                        NativeEngine.setPadStretchEnabled(i, false)
                        NativeEngine.setPadMixerChannel(i, -1)
                    }
                    for (ch in 0 until NativeEngine.NUM_MIXER_CHANNELS) {
                        NativeEngine.setMixerChannelVolume(ch, 0.85f)
                        NativeEngine.setMixerChannelPan(ch, 0.0f)
                        NativeEngine.setMixerChannelMute(ch, false)
                        NativeEngine.setMixerChannelSolo(ch, false)
                        for (sl in 0 until NativeEngine.NUM_MIXER_SLOTS) {
                            NativeEngine.setMixerSlotPlugin(ch, sl, 0)
                        }
                    }
                    mixerChannels = defaultMixerChannels()
                    pads[0] = PadUiModel(0, isLoaded = true, name = "808 KICK", durationSec = 1.0f, waveform = FloatArray(36) { 1.0f - (it / 36f) })
                    pads[1] = PadUiModel(1, isLoaded = true, name = "RETRO SNARE", durationSec = 1.0f, waveform = FloatArray(36) { 0.8f * (1.0f - (it / 36f)) })
                    pads[2] = PadUiModel(2, isLoaded = true, name = "CLOSED HAT", durationSec = 0.25f, chokeGroup = 1, waveform = FloatArray(36) { 0.6f * (1.0f - (it / 15f).coerceAtMost(1f)) })
                    pads[3] = PadUiModel(3, isLoaded = true, name = "OPEN HAT", durationSec = 0.75f, chokeGroup = 1, waveform = FloatArray(36) { 0.75f * (1.0f - (it / 36f)) })
                    for (i in 4 until 16) {
                        pads[i] = PadUiModel(i, isLoaded = false, name = "EMPTY")
                    }
                    patternBank = PatternBankUtils.defaultPatternBank()
                    activePatternIndex = 0
                    seqUndoStack.clear()
                    seqRedoStack.clear()
                    PatternBankUtils.pushPatternToEngine(patternBank[0])
                    lastPatternVersion = NativeEngine.getPatternVersion()
                    saveCurrentProjectSync()
                    Toast.makeText(context, "Reset to default 808 kit", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    // Project Loading Progress HUD Modal Overlay
    if (isProjectLoading) {
        ProjectRestoreOverlay(
            progress = projectLoadingProgress,
            statusText = projectLoadingText
        )
    }
}

@Composable
private fun TopBar(
    modifier: Modifier = Modifier,
    isEngineRunning: Boolean,
    activeVoices: Int,
    latencyMs: Float,
    xrunCount: Int,
    peakLevel: Float,
    routeInfo: AudioRouteInfo,
    onToggleEngine: () -> Unit,
    onPanicStop: () -> Unit,
    onOpenProjectMenu: () -> Unit,
    layoutEditMode: Boolean = false,
    onLayoutEditToggle: () -> Unit = {}
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, RetroBorder, RoundedCornerShape(8.dp))
            .testTag("top_bar"),
        color = RetroPanelBg
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isUltraNarrow = maxWidth < 315.dp
            val isNarrow = maxWidth < 375.dp
            val showVuMeter = maxWidth >= 400.dp

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Three-dot menu (top-left): Edit Layout toggles the layout editor mode
                var menuOpen by remember { mutableStateOf(false) }
                Box {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clickable { menuOpen = true }
                            .testTag("top_menu_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Menu",
                            tint = if (layoutEditMode) PastelYellow else RetroTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (layoutEditMode) "Done editing layout" else "Edit Layout",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            onClick = {
                                menuOpen = false
                                onLayoutEditToggle()
                            },
                            modifier = Modifier.testTag("menu_edit_layout")
                        )
                    }
                }

                // App Title & Telemetry Pills
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (!isUltraNarrow) {
                        Text(
                            text = if (isNarrow) "PF" else "PADFORGE",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isNarrow) 11.sp else 12.sp,
                            color = PastelPink,
                            maxLines = 1
                        )
                    }

                    // Voices / Latency / XRuns Status Tag
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(RetroDarkBg)
                            .border(1.dp, RetroBorder, RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (isUltraNarrow) {
                                "V%d X%d".format(activeVoices, xrunCount)
                            } else if (isNarrow) {
                                "V%d XR%d".format(activeVoices, xrunCount)
                            } else {
                                "V:%02d/32 %s XR:%d".format(
                                    activeVoices,
                                    if (latencyMs > 0f) "%.1fms".format(latencyMs) else "<8ms",
                                    xrunCount
                                )
                            },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 8.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (xrunCount == 0) PastelMint else RetroRecordRed
                        )
                    }

                    // Active output route indicator
                    val routeColor = when {
                        routeInfo.isBluetooth -> PastelYellow
                        routeInfo.routeType == com.example.audio.AudioRouteType.WIRED -> RetroPlayGreen
                        routeInfo.routeType == com.example.audio.AudioRouteType.USB -> PastelBlue
                        else -> RetroTextSecondary
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(routeColor.copy(alpha = 0.14f))
                            .border(1.dp, routeColor.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("audio_route_badge")
                    ) {
                        Text(
                            text = routeInfo.routeType.shortLabel,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp,
                            color = routeColor,
                            maxLines = 1
                        )
                    }
                }

                // Real-time Mini VU Indicator on standard+ widths
                if (showVuMeter) {
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(8.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(RetroDarkBg)
                            .border(1.dp, RetroBorder, RoundedCornerShape(2.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize(fraction = peakLevel.coerceIn(0f, 1f))
                                .background(
                                    if (peakLevel > 0.92f) RetroRecordRed
                                    else if (peakLevel > 0.70f) PastelYellow
                                    else PastelMint
                                )
                        )
                    }
                }

                // Action Buttons (Minimum Touch Target 48.dp)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Project Menu Button (>= 48.dp touch target)
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onOpenProjectMenu() }
                            .testTag("project_menu_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(PastelMint.copy(alpha = 0.2f))
                                .border(1.dp, PastelMint, RoundedCornerShape(4.dp))
                                .padding(horizontal = if (isNarrow) 5.dp else 7.dp, vertical = 5.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Folder,
                                    contentDescription = "Project & Kit Menu",
                                    tint = PastelMint,
                                    modifier = Modifier.size(11.dp)
                                )
                                if (!isNarrow) {
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "PROJ",
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 8.sp,
                                        color = PastelMint,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Panic Button (>= 48.dp touch target)
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onPanicStop() }
                            .testTag("panic_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(RetroRecordRed.copy(alpha = 0.2f))
                                .border(1.dp, RetroRecordRed, RoundedCornerShape(4.dp))
                                .padding(horizontal = if (isNarrow) 5.dp else 7.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (isNarrow) "STOP" else "PANIC",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.sp,
                                color = RetroRecordRed,
                                maxLines = 1
                            )
                        }
                    }

                    // Stream Toggle (>= 48.dp touch target)
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onToggleEngine() }
                            .testTag("stream_toggle_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isEngineRunning) RetroPlayGreen.copy(alpha = 0.25f) else RetroDarkBg)
                                .border(1.dp, if (isEngineRunning) RetroPlayGreen else RetroBorder, RoundedCornerShape(4.dp))
                                .padding(horizontal = if (isNarrow) 5.dp else 7.dp, vertical = 5.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isEngineRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                                    contentDescription = if (isEngineRunning) "Stop Audio Stream" else "Start Audio Stream",
                                    tint = if (isEngineRunning) RetroPlayGreen else RetroTextDisabled,
                                    modifier = Modifier.size(11.dp)
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = if (isEngineRunning) "LIVE" else "OFF",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 8.sp,
                                    color = if (isEngineRunning) RetroPlayGreen else RetroTextDisabled,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BluetoothLatencyWarningBanner(deviceName: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(PastelYellow.copy(alpha = 0.16f))
            .border(1.dp, PastelYellow, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("bluetooth_latency_warning"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Bluetooth,
            contentDescription = "Bluetooth latency warning",
            tint = PastelYellow,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = "BT ($deviceName) adds 100+ ms latency — wired headphones recommended",
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            color = PastelYellow,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            tint = PastelYellow,
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun KoalaModeTabBar(
    activeTab: Int,
    onSelectTab: (Int) -> Unit
) {
    val tabs = listOf(
        0 to "SAMPLE",
        1 to "SEQUENCE",
        2 to "MIXER",
        3 to "FX"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(KoalaBurgundyBg)
            .border(1.dp, RetroBorder, RoundedCornerShape(6.dp))
            .padding(horizontal = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { (idx, label) ->
            val selected = idx == activeTab
            val tag = when (idx) {
                0 -> "tab_sample_mode"
                1 -> "tab_sequencer"
                2 -> "tab_mixer_mode"
                else -> "tab_fx_rack"
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable { onSelectTab(idx) }
                    .padding(vertical = 3.dp)
                    .testTag(tag),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (selected) KoalaCoral else KoalaPanelWine)
                        .border(
                            1.dp,
                            if (selected) KoalaCoral else Color.White.copy(alpha = 0.14f),
                            RoundedCornerShape(4.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = if (selected) Color.White else RetroTextSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun PadGrid4x4(
    modifier: Modifier = Modifier,
    pads: Map<Int, PadUiModel>,
    selectedPadIndex: Int,
    isEnabled: Boolean = true,
    onSelectPad: (Int) -> Unit,
    onEmptyPadTap: (Int) -> Unit,
    onLongPress: (Int) -> Unit
) {
    Column(
        modifier = modifier
            .testTag("pad_grid_4x4"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        for (row in 0 until 4) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (col in 0 until 4) {
                    val index = row * 4 + col
                    val pad = pads[index] ?: PadUiModel(index)
                    val color = PAD_COLORS[index]

                    PadCell(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        pad = pad,
                        color = color,
                        isSelected = index == selectedPadIndex,
                        isEnabled = isEnabled,
                        onSelectPad = onSelectPad,
                        onEmptyPadTap = onEmptyPadTap,
                        onLongPress = onLongPress
                    )
                }
            }
        }
    }
}

@Composable
private fun PadCell(
    modifier: Modifier = Modifier,
    pad: PadUiModel,
    color: Color,
    isSelected: Boolean,
    isEnabled: Boolean = true,
    onSelectPad: (Int) -> Unit,
    onEmptyPadTap: (Int) -> Unit,
    onLongPress: (Int) -> Unit
) {
    // Plain primitives for pointerInput so NO Compose State is read inside the audio-triggering pointer handler
    val padIndex = pad.index
    val isPadLoaded = pad.isLoaded

    // Isolated write-only press state per pad so 10 fingers play simultaneously without cross-recomposition
    var isPressed by remember { mutableStateOf(false) }

    // Animations only on graphicsLayer to prevent relayout jank
    val scaleAnim by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1.0f,
        animationSpec = tween(durationMillis = 35),
        label = "pad_scale"
    )

    val bgColor = when {
        isPressed -> Color.White
        isPadLoaded -> KoalaCyan
        else -> KoalaEmptyPad
    }
    val borderColor = when {
        isPressed -> Color.White
        isSelected -> KoalaCoral
        isPadLoaded -> KoalaCyan.copy(alpha = 0.85f)
        else -> RetroBorder
    }

    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scaleAnim
                scaleY = scaleAnim
                alpha = if (isEnabled) 1.0f else 0.45f
            }
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .border(
                width = if (isPressed || isSelected) 2.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(6.dp)
            )
            .pointerInput(padIndex, isPadLoaded, isEnabled) {
                if (!isEnabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // Zero-latency DOWN trigger FIRST (no Compose State reads before firing audio)
                    val velocity = if (down.pressure > 0.02f) {
                        down.pressure.coerceIn(0.1f, 1.0f)
                    } else {
                        NativeEngine.getFixedVelocity()
                    }

                    if (isPadLoaded) {
                        NativeEngine.triggerPad(padIndex, velocity)
                        isPressed = true
                        onSelectPad(padIndex)
                    } else {
                        onEmptyPadTap(padIndex)
                    }

                    val upOrCancel = waitForUpOrCancellation()
                    if (isPadLoaded) {
                        NativeEngine.releasePad(padIndex)
                        isPressed = false
                    }

                    if (upOrCancel != null) {
                        val duration = upOrCancel.uptimeMillis - down.uptimeMillis
                        if (duration >= 450L) {
                            onLongPress(padIndex)
                        }
                    }
                }
            }
            .testTag("pad_$padIndex"),
        contentAlignment = Alignment.Center
    ) {
        // Mini Waveform Background Canvas (Koala crisp dark waveform over cyan pad)
        if (pad.isLoaded && pad.waveform.isNotEmpty()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 6.dp)
            ) {
                val barCount = pad.waveform.size
                val stepX = size.width / barCount.toFloat()
                val centerY = size.height / 2f

                for (i in 0 until barCount) {
                    val peak = pad.waveform[i]
                    val barHeight = peak * size.height * 0.65f
                    val x = i * stepX + (stepX * 0.15f)
                    val width = stepX * 0.7f

                    drawRect(
                        color = KoalaBurgundyBg.copy(alpha = if (isPressed) 0.55f else 0.72f),
                        topLeft = Offset(x, centerY - barHeight / 2f),
                        size = Size(width, barHeight)
                    )
                }
            }
        }

        // Foreground Pad Content
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            // Header Row: Pad Number + Mixer Bus Badge / Choke Tag
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "%02d".format(pad.index + 1),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = if (isPadLoaded) KoalaBurgundyBg else Color.White.copy(alpha = 0.7f)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (pad.mixerChannel >= 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(2.dp))
                                .background(KoalaBurgundyBg)
                                .padding(horizontal = 2.dp)
                        ) {
                            Text(
                                text = "C${pad.mixerChannel + 1}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 6.sp,
                                fontWeight = FontWeight.Bold,
                                color = KoalaCyan
                            )
                        }
                    }
                    if (pad.stretchEnabled) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(2.dp))
                                .background(KoalaCoral)
                                .padding(horizontal = 2.dp)
                        ) {
                            Text(
                                text = "STR",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 6.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Center: Name or Empty Indicator
            if (pad.isLoaded) {
                Text(
                    text = pad.name.take(10),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp,
                    maxLines = 1,
                    color = KoalaBurgundyBg
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.4f),
                        modifier = Modifier.size(10.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "LOAD",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 7.sp,
                        color = Color.White.copy(alpha = 0.45f)
                    )
                }
            }

            // Footer Row: Duration & Mode
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (pad.isLoaded) {
                    Text(
                        text = if (pad.durationSec > 0f) "%.1fs".format(pad.durationSec) else "",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 7.sp,
                        color = KoalaBurgundyBg.copy(alpha = 0.85f)
                    )
                    Text(
                        text = pad.mode.label.take(4),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Bold,
                        color = KoalaBurgundyBg
                    )
                } else {
                    Text(
                        text = "TAP",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 6.sp,
                        color = Color.White.copy(alpha = 0.4f)
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomControlsSection(
    masterVolume: Float,
    onVolumeChange: (Float) -> Unit,
    velocity: Float,
    onVelocityChange: (Float) -> Unit,
    inspectorPad: Int?,
    onOpenInspector: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = RetroPanelBg,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, RetroBorder, RoundedCornerShape(8.dp))
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isCompactWidth = maxWidth < 400.dp

            if (isCompactWidth) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        ParamSlider(
                            paramId = NativeEngine.PARAM_MASTER_GAIN,
                            label = "MASTER",
                            valueRange = 0.0f..1.0f,
                            initial = masterVolume,
                            defaultValue = 0.95f,
                            accentColor = PastelPink,
                            onValueChangeFinished = onVolumeChange
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        ParamSlider(
                            paramId = -1,
                            label = "VEL",
                            valueRange = 0.1f..1.0f,
                            initial = velocity,
                            defaultValue = 1.0f,
                            accentColor = PastelMint,
                            onCustomChange = { NativeEngine.setFixedVelocity(it) },
                            onValueChangeFinished = {
                                NativeEngine.setFixedVelocity(it)
                                onVelocityChange(it)
                            }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onOpenInspector() },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (inspectorPad != null) PastelBlue.copy(alpha = 0.25f) else RetroDarkBg)
                                .border(1.dp, if (inspectorPad != null) PastelBlue else RetroBorder, RoundedCornerShape(4.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Inspector",
                                tint = if (inspectorPad != null) PastelBlue else RetroTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Master Gain ParamSlider (atomic update to C++ engine, parent commit only on finish)
                    Box(modifier = Modifier.weight(1.1f)) {
                        ParamSlider(
                            paramId = NativeEngine.PARAM_MASTER_GAIN,
                            label = "MASTER GAIN",
                            valueRange = 0.0f..1.0f,
                            initial = masterVolume,
                            defaultValue = 0.95f,
                            accentColor = PastelPink,
                            onValueChangeFinished = onVolumeChange
                        )
                    }

                    // Touch Velocity ParamSlider (atomic update on drag, Compose state commit only on finish)
                    Box(modifier = Modifier.weight(1.0f)) {
                        ParamSlider(
                            paramId = -1,
                            label = "VELOCITY",
                            valueRange = 0.1f..1.0f,
                            initial = velocity,
                            defaultValue = 1.0f,
                            accentColor = PastelMint,
                            onCustomChange = { NativeEngine.setFixedVelocity(it) },
                            onValueChangeFinished = {
                                NativeEngine.setFixedVelocity(it)
                                onVelocityChange(it)
                            }
                        )
                    }

                    // Real-time Bitcrush DSP Rotary Knob
                    ParamKnob(
                        paramId = NativeEngine.PARAM_BITCRUSH,
                        label = "CRUSH",
                        valueRange = 0.0f..1.0f,
                        initial = NativeEngine.getParam(NativeEngine.PARAM_BITCRUSH),
                        defaultValue = 0.0f,
                        accentColor = PastelYellow,
                        sizeDp = 38.dp
                    )

                    // Real-time Saturation / Overdrive DSP Rotary Knob
                    ParamKnob(
                        paramId = NativeEngine.PARAM_DRIVE,
                        label = "DRIVE",
                        valueRange = 1.0f..4.0f,
                        initial = NativeEngine.getParam(NativeEngine.PARAM_DRIVE).coerceAtLeast(1.0f),
                        defaultValue = 1.0f,
                        displayFormatter = { "%.1fx".format(it) },
                        accentColor = PastelBlue,
                        sizeDp = 38.dp
                    )

                    // Quick Inspector Button (>= 48.dp touch target)
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onOpenInspector() },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (inspectorPad != null) PastelBlue.copy(alpha = 0.25f) else RetroDarkBg)
                                .border(1.dp, if (inspectorPad != null) PastelBlue else RetroBorder, RoundedCornerShape(4.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Inspector",
                                tint = if (inspectorPad != null) PastelBlue else RetroTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LandscapeControls(
    masterVolume: Float,
    onVolumeChange: (Float) -> Unit,
    velocity: Float,
    onVelocityChange: (Float) -> Unit,
    cpuLoad: Float,
    sampleRate: Int,
    bufferSize: Int
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = RetroPanelBg,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, RetroBorder, RoundedCornerShape(8.dp))
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Master Gain ParamSlider
            ParamSlider(
                paramId = NativeEngine.PARAM_MASTER_GAIN,
                label = "MASTER GAIN",
                valueRange = 0.0f..1.0f,
                initial = masterVolume,
                defaultValue = 0.95f,
                accentColor = PastelPink,
                onValueChangeFinished = onVolumeChange
            )

            // Touch Velocity ParamSlider (atomic update on drag, Compose state commit only on finish)
            ParamSlider(
                paramId = -1,
                label = "TOUCH VELOCITY",
                valueRange = 0.1f..1.0f,
                initial = velocity,
                defaultValue = 1.0f,
                accentColor = PastelMint,
                onCustomChange = { NativeEngine.setFixedVelocity(it) },
                onValueChangeFinished = {
                    NativeEngine.setFixedVelocity(it)
                    onVelocityChange(it)
                }
            )

            // DSP Knobs Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ParamKnob(
                    paramId = NativeEngine.PARAM_BITCRUSH,
                    label = "CRUSH",
                    valueRange = 0.0f..1.0f,
                    initial = NativeEngine.getParam(NativeEngine.PARAM_BITCRUSH),
                    defaultValue = 0.0f,
                    accentColor = PastelYellow,
                    sizeDp = 42.dp
                )

                ParamKnob(
                    paramId = NativeEngine.PARAM_DRIVE,
                    label = "DRIVE",
                    valueRange = 1.0f..4.0f,
                    initial = NativeEngine.getParam(NativeEngine.PARAM_DRIVE).coerceAtLeast(1.0f),
                    defaultValue = 1.0f,
                    displayFormatter = { "%.1fx".format(it) },
                    accentColor = PastelBlue,
                    sizeDp = 42.dp
                )
            }

            // Telemetry Tag
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(RetroDarkBg)
                    .border(1.dp, RetroBorder, RoundedCornerShape(4.dp))
                    .padding(6.dp)
            ) {
                Text(
                    text = "CPU: %.1f%% • %dk • BUF:%d".format(cpuLoad, sampleRate / 1000, bufferSize),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.sp,
                    color = PastelYellow
                )
            }
        }
    }
}

@Composable
private fun ImportProgressBanner(statusText: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(PastelMint.copy(alpha = 0.2f))
            .border(1.dp, PastelMint, RoundedCornerShape(6.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                color = PastelMint,
                strokeWidth = 2.dp
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = statusText,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = PastelMint
            )
        }
    }
}

@Composable
private fun ContextActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.15f))
            .border(1.dp, accent, RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = label,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = accent
            )
        }
    }
}

@Composable
private fun PadParamInspector(
    pad: PadUiModel,
    onClose: () -> Unit,
    onOpenWaveEdit: () -> Unit,
    onModeChange: (PadMode) -> Unit,
    onPitchPreview: (Float) -> Unit,
    onPitchCommit: (Float) -> Unit,
    onAttackPreview: (Float) -> Unit,
    onAttackCommit: (Float) -> Unit,
    onReleasePreview: (Float) -> Unit,
    onReleaseCommit: (Float) -> Unit,
    onChokeChange: (Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = RetroPanelBg,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, RetroBorder, RoundedCornerShape(8.dp))
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(PAD_COLORS[pad.index])
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "PAD %02d // %s".format(pad.index + 1, pad.name),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = PAD_COLORS[pad.index]
                    )
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = "Close",
                        tint = RetroTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Mode Selector (>= 48.dp touch target height)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PadMode.values().forEach { mode ->
                    val isSelected = pad.mode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onModeChange(mode) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(30.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isSelected) PastelPink.copy(alpha = 0.25f) else RetroDarkBg)
                                .border(1.dp, if (isSelected) PastelPink else RetroBorder, RoundedCornerShape(4.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.sp,
                                color = if (isSelected) PastelPink else RetroTextSecondary
                            )
                        }
                    }
                }
            }

            // Sliders Container
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(RetroGlassSurface)
                    .border(1.dp, RetroBorder, RoundedCornerShape(4.dp))
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Pitch ParamSlider (atomic C++ on drag, Compose state commit only on finish)
                ParamSlider(
                    paramId = -1,
                    label = "PITCH",
                    valueRange = -24.0f..24.0f,
                    initial = pad.pitchSemitones,
                    defaultValue = 0.0f,
                    steps = 47,
                    displayFormatter = { "%+.0f st".format(it) },
                    accentColor = PastelMint,
                    onCustomChange = onPitchPreview,
                    onValueChangeFinished = onPitchCommit
                )

                // Attack & Release ParamSliders (atomic C++ on drag, Compose state commit only on finish)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        ParamSlider(
                            paramId = -1,
                            label = "ATTACK",
                            valueRange = 2.0f..150.0f,
                            initial = pad.attackMs,
                            defaultValue = 2.0f,
                            displayFormatter = { "%.0f ms".format(it) },
                            accentColor = PastelBlue,
                            onCustomChange = onAttackPreview,
                            onValueChangeFinished = onAttackCommit
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        ParamSlider(
                            paramId = -1,
                            label = "RELEASE",
                            valueRange = 2.0f..350.0f,
                            initial = pad.releaseMs,
                            defaultValue = 50.0f,
                            displayFormatter = { "%.0f ms".format(it) },
                            accentColor = PastelYellow,
                            onCustomChange = onReleasePreview,
                            onValueChangeFinished = onReleaseCommit
                        )
                    }
                }

                // Choke Group (>= 48.dp touch target)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "CHOKE GROUP:", fontFamily = FontFamily.Monospace, fontSize = 7.sp, color = RetroTextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        listOf(Pair(-1, "OFF"), Pair(1, "GRP 1"), Pair(2, "GRP 2")).forEach { (id, label) ->
                            val isSelected = pad.chokeGroup == id
                            Box(
                                modifier = Modifier
                                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .clickable { onChokeChange(id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (isSelected) RetroRecordRed.copy(alpha = 0.35f) else RetroDarkBg)
                                        .border(1.dp, if (isSelected) RetroRecordRed else RetroBorder, RoundedCornerShape(3.dp))
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = label,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 7.sp,
                                        color = if (isSelected) RetroRecordRed else RetroTextDisabled
                                    )
                                }
                            }
                        }
                    }
                }

                // Open Waveform Editor Button (>= 48.dp touch target)
                if (pad.isLoaded) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minHeight = 48.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(PastelMint.copy(alpha = 0.18f))
                            .border(1.dp, PastelMint, RoundedCornerShape(4.dp))
                            .clickable { onOpenWaveEdit() }
                            .testTag("open_waveform_editor_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "⚡ OPEN WAVEFORM EDITOR / SLICER",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = PastelMint
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectRestoreOverlay(
    progress: Float,
    statusText: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.85f))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = RetroPanelBg,
            modifier = Modifier
                .padding(24.dp)
                .fillMaxWidth(0.85f)
                .border(1.dp, PastelMint, RoundedCornerShape(8.dp))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "RESTORING PROJECT...",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = PastelMint
                )

                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = PastelMint,
                    trackColor = RetroDarkBg
                )

                Text(
                    text = statusText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    color = RetroTextSecondary
                )
            }
        }
    }
}

@Composable
private fun ProjectDialog(
    onDismiss: () -> Unit,
    onSaveNow: () -> Unit,
    onReload: () -> Unit,
    onExportZip: () -> Unit,
    onImportZip: () -> Unit,
    onResetDefault: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RetroPanelBg,
        title = {
            Text(
                text = "PROJECT & KIT MANAGER",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = PastelMint
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Projects auto-save on close and 2s after edits. Export as a .zip kit to share or archive.",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    color = RetroTextSecondary
                )

                Spacer(modifier = Modifier.height(4.dp))

                ProjectActionButton(
                    icon = Icons.Default.Save,
                    label = "SAVE PROJECT NOW",
                    accent = PastelMint,
                    onClick = onSaveNow
                )

                ProjectActionButton(
                    icon = Icons.Default.FileOpen,
                    label = "RELOAD SAVED PROJECT",
                    accent = PastelBlue,
                    onClick = onReload
                )

                ProjectActionButton(
                    icon = Icons.Default.Download,
                    label = "EXPORT KIT (.ZIP)",
                    accent = PastelYellow,
                    onClick = onExportZip
                )

                ProjectActionButton(
                    icon = Icons.Default.Upload,
                    label = "IMPORT KIT (.ZIP)",
                    accent = PastelPink,
                    onClick = onImportZip
                )

                ProjectActionButton(
                    icon = Icons.Default.Clear,
                    label = "RESET TO DEFAULT 808 KIT",
                    accent = RetroRecordRed,
                    onClick = onResetDefault
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text(
                    text = "CLOSE",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = PastelMint
                )
            }
        }
    )
}

@Composable
private fun ProjectActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.15f))
            .border(1.dp, accent, RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = label,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = accent
            )
        }
    }
}
