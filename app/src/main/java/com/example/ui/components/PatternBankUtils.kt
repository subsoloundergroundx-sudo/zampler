package com.example.ui.components

import com.example.NativeEngine
import com.example.project.PatternSlotConfig
import com.example.project.SequenceNote
import kotlin.math.roundToInt
import kotlin.random.Random

enum class SnapGrid(val label: String, val stepIncrement: Float) {
    QUARTER("1/4", 4f),
    EIGHTH("1/8", 2f),
    SIXTEENTH("1/16", 1f),
    THIRTY_SECOND("1/32", 0.5f),
    TRIPLET_16TH("1/16T", 2f / 3f),
    OFF("OFF", 0.25f)
}

object PatternBankUtils {

    fun defaultPatternBank(): List<PatternSlotConfig> {
        val notes0 = captureEngineNotes()
        val bank = MutableList(16) { idx ->
            PatternSlotConfig(index = idx, lengthSteps = 16, notes = emptyList())
        }
        if (notes0.isNotEmpty()) {
            bank[0] = PatternSlotConfig(index = 0, lengthSteps = NativeEngine.getPatternLength().coerceIn(8, 64), notes = notes0)
        } else {
            // Mirror default engine boom-bap pattern when native lib is absent (e.g., Robolectric unit tests)
            bank[0] = PatternSlotConfig(
                index = 0,
                lengthSteps = 16,
                notes = listOf(
                    SequenceNote(0, 0, 1.0f, 0f, 2),
                    SequenceNote(0, 12, 0.85f, 0f, 2),
                    SequenceNote(0, 16, 0.95f, 0f, 2),
                    SequenceNote(0, 20, 0.80f, 0f, 2),
                    SequenceNote(0, 28, 0.90f, 0f, 2),
                    SequenceNote(1, 8, 1.0f, 0f, 2),
                    SequenceNote(1, 24, 1.0f, 0f, 2),
                    SequenceNote(2, 0, 0.75f, 0f, 2),
                    SequenceNote(2, 4, 0.60f, 0f, 2),
                    SequenceNote(2, 8, 0.75f, 0f, 2),
                    SequenceNote(2, 12, 0.60f, 0f, 2),
                    SequenceNote(2, 16, 0.75f, 0f, 2),
                    SequenceNote(2, 20, 0.60f, 0f, 2),
                    SequenceNote(2, 24, 0.75f, 0f, 2),
                    SequenceNote(2, 28, 0.60f, 0f, 2),
                    SequenceNote(3, 28, 0.85f, 0f, 2)
                )
            )
        }
        return bank
    }

    fun captureEngineNotes(): List<SequenceNote> {
        if (!NativeEngine.isAvailable) return emptyList()
        val flat = NativeEngine.exportActiveNotesFlat()
        val list = mutableListOf<SequenceNote>()
        var i = 0
        while (i + 4 < flat.size) {
            list.add(
                SequenceNote(
                    padIndex = flat[i].toInt().coerceIn(0, 15),
                    tick = flat[i + 1].toInt().coerceIn(0, 127),
                    velocity = flat[i + 2].coerceIn(0.05f, 1.0f),
                    shift = flat[i + 3].coerceIn(-0.50f, 0.75f),
                    durationTicks = flat[i + 4].toInt().coerceIn(1, 128)
                )
            )
            i += 5
        }
        return list
    }

    fun pushPatternToEngine(slot: PatternSlotConfig) {
        if (!NativeEngine.isAvailable) return
        val notes = slot.notes
        NativeEngine.applyPatternSnapshot(
            lengthSteps = slot.lengthSteps.coerceIn(8, 64),
            pads = IntArray(notes.size) { notes[it].padIndex },
            ticks = IntArray(notes.size) { notes[it].tick },
            velocities = FloatArray(notes.size) { notes[it].velocity },
            shifts = FloatArray(notes.size) { notes[it].shift },
            durationTicks = IntArray(notes.size) { notes[it].durationTicks }
        )
    }

    /**
     * Converts fractional 16th-note position (0.0 .. lengthSteps) to nearest tick (0..127) + micro-shift (-0.50..+0.75).
     */
    fun floatStepToTickAndShift(stepPos: Float, maxSteps: Int): Pair<Int, Float> {
        val totalTicks = (maxSteps * 2).coerceIn(2, 128)
        val clampedStep = stepPos.coerceIn(0f, maxSteps.toFloat() - 0.01f)
        val rawTickFloat = clampedStep * 2f
        val nearestTick = rawTickFloat.roundToInt().coerceIn(0, totalTicks - 1)
        val residualSteps = (rawTickFloat - nearestTick) * 0.5f
        return nearestTick to residualSteps.coerceIn(-0.50f, 0.75f)
    }

    fun barLabelForLength(lengthSteps: Int): String = when (lengthSteps) {
        8 -> "1/2 BAR"
        16 -> "1 BAR"
        32 -> "2 BARS"
        64 -> "4 BARS"
        else -> "${lengthSteps}S"
    }

    /**
     * Koala Piano Roll LEGATO: extends each selected note's duration until the next note on the same pad track (or pattern end).
     */
    fun applyLegato(allNotes: List<SequenceNote>, selectedKeys: Set<Pair<Int, Int>>, lengthSteps: Int): List<SequenceNote> {
        val maxTicks = lengthSteps * 2
        val targetKeys = if (selectedKeys.isEmpty()) allNotes.map { it.padIndex to it.tick }.toSet() else selectedKeys
        val groupedByPad = allNotes.groupBy { it.padIndex }
        return allNotes.map { note ->
            if ((note.padIndex to note.tick) !in targetKeys) {
                note
            } else {
                val trackNotes = groupedByPad[note.padIndex].orEmpty().sortedBy { it.tick }
                val nextNote = trackNotes.firstOrNull { it.tick > note.tick }
                val newDur = ((nextNote?.tick ?: maxTicks) - note.tick).coerceIn(1, maxTicks)
                note.copy(durationTicks = newDur)
            }
        }
    }

    /**
     * Koala Piano Roll REVERSE: reverses timing of selected notes (or all notes on track if 1 note) horizontally across span/pattern.
     */
    fun applyReverse(allNotes: List<SequenceNote>, selectedKeys: Set<Pair<Int, Int>>, lengthSteps: Int): List<SequenceNote> {
        val maxTicks = lengthSteps * 2
        val targetNotes = if (selectedKeys.isEmpty()) allNotes else allNotes.filter { (it.padIndex to it.tick) in selectedKeys }
        if (targetNotes.isEmpty()) return allNotes

        val remaining = allNotes.filter { note -> targetNotes.none { it.padIndex == note.padIndex && it.tick == note.tick } }
        val minTick = if (targetNotes.size > 1) targetNotes.minOf { it.tick } else 0
        val maxEnd = if (targetNotes.size > 1) targetNotes.maxOf { (it.tick + it.durationTicks).coerceAtMost(maxTicks) } else maxTicks

        val transformed = targetNotes.map { n ->
            val mirroredStart = (maxEnd - (n.tick - minTick) - n.durationTicks).coerceIn(0, maxTicks - 1)
            n.copy(
                tick = mirroredStart,
                shift = (-n.shift).coerceIn(-0.50f, 0.75f)
            )
        }
        return mergeDeduplicated(remaining, transformed)
    }

    /**
     * Koala Piano Roll 200%: stretches selected notes (or all if none selected) x2 in time & duration.
     */
    fun applyScale200(allNotes: List<SequenceNote>, selectedKeys: Set<Pair<Int, Int>>, lengthSteps: Int): List<SequenceNote> {
        val maxTicks = lengthSteps * 2
        val targetNotes = if (selectedKeys.isEmpty()) allNotes else allNotes.filter { (it.padIndex to it.tick) in selectedKeys }
        if (targetNotes.isEmpty()) return allNotes

        val remaining = allNotes.filter { note -> targetNotes.none { it.padIndex == note.padIndex && it.tick == note.tick } }
        val anchor = if (targetNotes.size > 1) targetNotes.minOf { it.tick } else targetNotes.first().tick

        val transformed = targetNotes.mapNotNull { n ->
            val rel = n.tick - anchor
            val newTick = if (targetNotes.size > 1) anchor + rel * 2 else n.tick
            if (newTick >= maxTicks) null
            else n.copy(
                tick = newTick.coerceIn(0, maxTicks - 1),
                durationTicks = (n.durationTicks * 2).coerceIn(1, maxTicks - newTick)
            )
        }
        return mergeDeduplicated(remaining, transformed)
    }

    /**
     * Koala Piano Roll 50%: compresses selected notes (or all) x0.5 in time & duration (great for hi-hat rolls).
     */
    fun applyScale50(allNotes: List<SequenceNote>, selectedKeys: Set<Pair<Int, Int>>, lengthSteps: Int): List<SequenceNote> {
        val maxTicks = lengthSteps * 2
        val targetNotes = if (selectedKeys.isEmpty()) allNotes else allNotes.filter { (it.padIndex to it.tick) in selectedKeys }
        if (targetNotes.isEmpty()) return allNotes

        val remaining = allNotes.filter { note -> targetNotes.none { it.padIndex == note.padIndex && it.tick == note.tick } }
        val anchor = if (targetNotes.size > 1) targetNotes.minOf { it.tick } else targetNotes.first().tick

        val transformed = targetNotes.map { n ->
            val rel = n.tick - anchor
            val newTick = if (targetNotes.size > 1) (anchor + rel / 2).coerceIn(0, maxTicks - 1) else n.tick
            n.copy(
                tick = newTick,
                durationTicks = (n.durationTicks / 2).coerceAtLeast(1)
            )
        }
        return mergeDeduplicated(remaining, transformed)
    }

    /**
     * Koala Piano Roll REPEAT: duplicates selected note(s) immediately after their duration/span.
     */
    fun applyRepeat(allNotes: List<SequenceNote>, selectedKeys: Set<Pair<Int, Int>>, lengthSteps: Int): Pair<List<SequenceNote>, Set<Pair<Int, Int>>> {
        val maxTicks = lengthSteps * 2
        val targetNotes = if (selectedKeys.isEmpty()) allNotes else allNotes.filter { (it.padIndex to it.tick) in selectedKeys }
        if (targetNotes.isEmpty()) return allNotes to selectedKeys

        val minTick = targetNotes.minOf { it.tick }
        val spanTicks = if (targetNotes.size > 1) {
            (targetNotes.maxOf { it.tick + it.durationTicks } - minTick).coerceAtLeast(2)
        } else {
            targetNotes.first().durationTicks.coerceAtLeast(1)
        }

        val added = targetNotes.mapNotNull { n ->
            val nextTick = n.tick + spanTicks
            if (nextTick >= maxTicks) null
            else n.copy(tick = nextTick)
        }
        if (added.isEmpty()) return allNotes to selectedKeys
        val merged = mergeDeduplicated(allNotes, added)
        val newSelection = added.map { it.padIndex to it.tick }.toSet()
        return merged to newSelection
    }

    /**
     * Koala Dice (Humanize): adds subtle FL-style micro-timing shift (±8%) and velocity variation (±12%).
     */
    fun applyHumanize(allNotes: List<SequenceNote>, seed: Long = System.currentTimeMillis()): List<SequenceNote> {
        val rng = Random(seed)
        return allNotes.map { n ->
            val velJitter = (rng.nextFloat() * 0.24f) - 0.12f
            val shiftJitter = (rng.nextFloat() * 0.16f) - 0.08f
            n.copy(
                velocity = (n.velocity + velJitter).coerceIn(0.25f, 1.0f),
                shift = (n.shift + shiftJitter).coerceIn(-0.50f, 0.75f)
            )
        }
    }

    /** Group move: shifts all selected notes by deltaTicks (clamped to pattern). Returns notes and new selection keys. */
    fun moveSelected(
        allNotes: List<SequenceNote>,
        selectedKeys: Set<Pair<Int, Int>>,
        deltaTicks: Int,
        lengthSteps: Int
    ): Pair<List<SequenceNote>, Set<Pair<Int, Int>>> {
        if (selectedKeys.isEmpty() || deltaTicks == 0) return allNotes to selectedKeys
        val maxTicks = lengthSteps * 2
        val moved = allNotes.filter { (it.padIndex to it.tick) in selectedKeys }
            .map { n -> n.copy(tick = (n.tick + deltaTicks).coerceIn(0, maxTicks - 1)) }
        val rest = allNotes.filter { (it.padIndex to it.tick) !in selectedKeys }
        return mergeDeduplicated(rest, moved) to moved.map { it.padIndex to it.tick }.toSet()
    }

    /** Group volume: multiplies velocity of all selected notes (0.10..1.00). */
    fun scaleSelectedVelocity(
        allNotes: List<SequenceNote>,
        selectedKeys: Set<Pair<Int, Int>>,
        factor: Float
    ): List<SequenceNote> = allNotes.map { n ->
        if ((n.padIndex to n.tick) in selectedKeys) n.copy(velocity = (n.velocity * factor).coerceIn(0.10f, 1.0f)) else n
    }

    /**
     * Group snap ("encaixar"): moves each selected note's real start (tick + shift) to the nearest grid line
     * of [stepIncrement] steps, and clears its micro-shift.
     */
    fun snapSelected(
        allNotes: List<SequenceNote>,
        selectedKeys: Set<Pair<Int, Int>>,
        stepIncrement: Float,
        lengthSteps: Int
    ): Pair<List<SequenceNote>, Set<Pair<Int, Int>>> {
        if (selectedKeys.isEmpty() || stepIncrement <= 0f) return allNotes to selectedKeys
        val maxTicks = lengthSteps * 2
        val moved = allNotes.filter { (it.padIndex to it.tick) in selectedKeys }.map { n ->
            val posSteps = n.tick * 0.5f + n.shift
            val snappedSteps = (posSteps / stepIncrement).roundToInt() * stepIncrement
            val newTick = (snappedSteps * 2f).roundToInt().coerceIn(0, maxTicks - 1)
            n.copy(tick = newTick, shift = 0f)
        }
        val rest = allNotes.filter { (it.padIndex to it.tick) !in selectedKeys }
        return mergeDeduplicated(rest, moved) to moved.map { it.padIndex to it.tick }.toSet()
    }

    private fun mergeDeduplicated(base: List<SequenceNote>, incoming: List<SequenceNote>): List<SequenceNote> {
        val map = LinkedHashMap<Pair<Int, Int>, SequenceNote>()
        base.forEach { map[it.padIndex to it.tick] = it }
        incoming.forEach { map[it.padIndex to it.tick] = it }
        return map.values.sortedWith(compareBy<SequenceNote> { it.tick }.thenBy { it.padIndex })
    }
}
