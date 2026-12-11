package com.arewadjpro.audio

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToLong

/** Two independent players with manual beat-grid sync and Android device audio effects. */
class DualDeckAudioEngine(context: Context) {
    data class BeatGrid(val bpm: Double, val firstBeatMs: Long = 0L) {
        init { require(bpm in 50.0..220.0) }
        val beatMs: Double get() = 60_000.0 / bpm
    }
    enum class Deck { A, B }

    private val appContext = context.applicationContext
    val deckA = ExoPlayer.Builder(appContext).build()
    val deckB = ExoPlayer.Builder(appContext).build()
    private val hotCues = mapOf(Deck.A to mutableMapOf<Int, Long>(), Deck.B to mutableMapOf<Int, Long>())
    private val loops = mutableMapOf<Deck, Pair<Long, Long>>()
    private val loopEnabled = mutableSetOf<Deck>()
    private val cuePoints = mutableMapOf<Deck, Long>()
    private val eqValues = mapOf(Deck.A to FloatArray(3), Deck.B to FloatArray(3))
    private val pitchValues = mutableMapOf(Deck.A to 1f, Deck.B to 1f)
    private val keyLockEnabled = mutableSetOf<Deck>()
    private val equalizers = mutableMapOf<Deck, Equalizer>()
    private val bassBoosts = mutableMapOf<Deck, BassBoost>()
    private val virtualizers = mutableMapOf<Deck, Virtualizer>()
    private var gridA: BeatGrid? = null
    private var gridB: BeatGrid? = null
    private var master: Deck = Deck.A
    private var syncEnabled = false
    private val handler = Handler(Looper.getMainLooper())
    private val driftTask = object : Runnable {
        override fun run() {
            if (syncEnabled) correctDrift()
            Deck.values().forEach { deck ->
                val loop = loops[deck]
                val p = player(deck)
                if (deck in loopEnabled && loop != null && p.isPlaying && p.currentPosition >= loop.second) p.seekTo(loop.first)
            }
            handler.postDelayed(this, 40L)
        }
    }

    init { handler.post(driftTask) }

    fun load(deck: Deck, uri: Uri) {
        val p = player(deck)
        p.setMediaItem(MediaItem.fromUri(uri))
        p.prepare()
        syncEnabled = false
        gridA = null
        gridB = null
        releaseEffects(deck)
        handler.postDelayed({ attachEffects(deck) }, 900L)
        hotCues.getValue(deck).clear()
        loops.remove(deck)
        loopEnabled.remove(deck)
        cuePoints.remove(deck)
    }

    fun play(deck: Deck) = player(deck).play()
    fun pause(deck: Deck) = player(deck).pause()
    fun seekRelative(deck: Deck, deltaMs: Long) {
        val p = player(deck)
        val max = p.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
        p.seekTo((p.currentPosition + deltaMs).coerceIn(0L, max))
    }

    fun setHotCue(deck: Deck, slot: Int) {
        require(slot in 1..4)
        hotCues.getValue(deck)[slot] = player(deck).currentPosition
    }
    fun tapHotCue(deck: Deck, slot: Int) {
        if (hotCues.getValue(deck).containsKey(slot)) triggerHotCue(deck, slot) else setHotCue(deck, slot)
    }
    fun triggerHotCue(deck: Deck, slot: Int): Boolean {
        val point = hotCues.getValue(deck)[slot] ?: return false
        player(deck).seekTo(point)
        player(deck).play()
        return true
    }
    fun returnToCue(deck: Deck) {
        val p = player(deck)
        if (p.isPlaying) {
            cuePoints[deck] = p.currentPosition
            p.pause()
        } else p.seekTo(cuePoints[deck] ?: 0L)
    }
    fun setLoopIn(deck: Deck) {
        val start = player(deck).currentPosition
        val oldEnd = loops[deck]?.second
        loops[deck] = start to (oldEnd?.takeIf { it > start } ?: start + 4_000L)
        loopEnabled.remove(deck)
    }
    fun setLoopOut(deck: Deck) {
        val end = player(deck).currentPosition
        val start = loops[deck]?.first ?: (end - 4_000L).coerceAtLeast(0L)
        if (end > start) {
            loops[deck] = start to end
            loopEnabled.add(deck)
            player(deck).seekTo(start)
            player(deck).play()
        }
    }
    fun toggleLoop(deck: Deck): Boolean {
        if (loops[deck] == null) {
            val start = player(deck).currentPosition
            loops[deck] = start to (start + 4_000L)
        }
        if (!loopEnabled.add(deck)) loopEnabled.remove(deck)
        return deck in loopEnabled
    }
    fun clearLoop(deck: Deck) {
        loopEnabled.remove(deck)
        loops.remove(deck)
    }

    fun setBeatGrid(deck: Deck, grid: BeatGrid) {
        if (deck == Deck.A) gridA = grid else gridB = grid
    }
    fun setMaster(deck: Deck) { master = deck }
    fun disableSync() {
        syncEnabled = false
        val slave = other(master)
        player(slave).setPlaybackParameters(PlaybackParameters(pitchValues[slave] ?: 1f, if (slave in keyLockEnabled) 1f else (pitchValues[slave] ?: 1f)))
    }
    fun enableSync(enabled: Boolean): Boolean {
        if (!enabled) {
            disableSync()
            return true
        }
        val masterGrid = grid(master) ?: return false
        val slave = other(master)
        val slaveGrid = grid(slave) ?: return false
        syncEnabled = true
        applyTempo(masterGrid, slaveGrid, slave)
        alignBeatPhase(master, slave, masterGrid, slaveGrid)
        correctDrift()
        return true
    }

    fun setCrossfader(value: Float) {
        val x = value.coerceIn(0f, 1f)
        deckA.volume = cos(x * Math.PI / 2.0).toFloat()
        deckB.volume = sin(x * Math.PI / 2.0).toFloat()
    }
    fun setPitch(deck: Deck, percent: Float) {
        pitchValues[deck] = 1f + percent.coerceIn(-8f, 8f) / 100f
        val syncRate = if (syncEnabled && deck != master) {
            val mg = grid(master)
            val sg = grid(deck)
            if (mg != null && sg != null) (mg.bpm / sg.bpm).toFloat() else 1f
        } else 1f
        player(deck).setPlaybackParameters(PlaybackParameters((pitchValues[deck] ?: 1f) * syncRate, 1f))
    }

    fun setKeyLock(deck: Deck, enabled: Boolean) {
        if (enabled) keyLockEnabled.add(deck) else keyLockEnabled.remove(deck)
        val speed = pitchValues[deck] ?: 1f
        val syncRate = if (syncEnabled && deck != master) {
            val mg = grid(master); val sg = grid(deck)
            if (mg != null && sg != null) (mg.bpm / sg.bpm).toFloat() else 1f
        } else 1f
        val rate = speed * syncRate
        player(deck).setPlaybackParameters(PlaybackParameters(rate, if (enabled) 1f else rate))
    }

    fun setEq(deck: Deck, band: Int, value: Float) {
        if (band !in 0..2) return
        eqValues.getValue(deck)[band] = value.coerceIn(-12f, 12f)
        val eq = equalizers[deck] ?: return
        runCatching {
            val count = eq.numberOfBands.toInt()
            if (count > 0) {
                val index = when (band) {
                    0 -> 0
                    1 -> count / 2
                    else -> count - 1
                }
                val range = eq.bandLevelRange
                val level = (eqValues.getValue(deck)[band] / 12f * range[1])
                    .toInt().coerceIn(range[0].toInt(), range[1].toInt())
                eq.setBandLevel(index.toShort(), level.toShort())
            }
        }
    }
    fun setBassBoost(deck: Deck, enabled: Boolean) {
        bassBoosts[deck]?.let { effect -> runCatching { effect.enabled = enabled } }
    }
    fun setVirtualizer(deck: Deck, enabled: Boolean) {
        virtualizers[deck]?.let { effect -> runCatching { effect.enabled = enabled } }
    }
    private fun attachEffects(deck: Deck) {
        val session = player(deck).audioSessionId
        if (session <= 0) return
        runCatching {
            val effect = Equalizer(0, session)
            effect.enabled = true
            equalizers[deck] = effect
            for (band in 0..2) setEq(deck, band, eqValues.getValue(deck)[band])
        }
        runCatching { bassBoosts[deck] = BassBoost(0, session) }
        runCatching { virtualizers[deck] = Virtualizer(0, session) }
    }
    private fun releaseEffects(deck: Deck) {
        runCatching { equalizers.remove(deck)?.release() }
        runCatching { bassBoosts.remove(deck)?.release() }
        runCatching { virtualizers.remove(deck)?.release() }
    }

    private fun applyTempo(masterGrid: BeatGrid, slaveGrid: BeatGrid, slave: Deck) {
        val speed = (masterGrid.bpm / slaveGrid.bpm).toFloat() * (pitchValues[slave] ?: 1f)
        player(slave).setPlaybackParameters(PlaybackParameters(speed.coerceIn(0.5f, 2f), if (slave in keyLockEnabled) 1f else speed.coerceIn(0.5f, 2f)))
    }
    private fun alignBeatPhase(masterDeck: Deck, slaveDeck: Deck, masterGrid: BeatGrid, slaveGrid: BeatGrid) {
        val masterPhase = positiveModulo(player(masterDeck).currentPosition - masterGrid.firstBeatMs, masterGrid.beatMs) / masterGrid.beatMs
        val slavePlayer = player(slaveDeck)
        val slavePhase = positiveModulo(slavePlayer.currentPosition - slaveGrid.firstBeatMs, slaveGrid.beatMs) / slaveGrid.beatMs
        var phaseError = masterPhase - slavePhase
        if (phaseError > 0.5) phaseError -= 1.0
        if (phaseError < -0.5) phaseError += 1.0
        slavePlayer.seekTo((slavePlayer.currentPosition + (phaseError * slaveGrid.beatMs).roundToLong()).coerceAtLeast(0L))
    }
    private fun correctDrift() {
        val masterGrid = grid(master) ?: return
        val slave = other(master)
        val slaveGrid = grid(slave) ?: return
        val masterPlayer = player(master)
        val slavePlayer = player(slave)
        if (!masterPlayer.isPlaying || !slavePlayer.isPlaying) return
        applyTempo(masterGrid, slaveGrid, slave)
        val masterPhase = positiveModulo(masterPlayer.currentPosition - masterGrid.firstBeatMs, masterGrid.beatMs) / masterGrid.beatMs
        val slavePhase = positiveModulo(slavePlayer.currentPosition - slaveGrid.firstBeatMs, slaveGrid.beatMs) / slaveGrid.beatMs
        var phaseError = masterPhase - slavePhase
        if (phaseError > 0.5) phaseError -= 1.0
        if (phaseError < -0.5) phaseError += 1.0
        val errorMs = phaseError * slaveGrid.beatMs
        if (abs(errorMs) > slaveGrid.beatMs * 0.22) {
            slavePlayer.seekTo((slavePlayer.currentPosition + errorMs.roundToLong()).coerceAtLeast(0L))
        } else {
            val base = (masterGrid.bpm / slaveGrid.bpm).toFloat() * (pitchValues[slave] ?: 1f)
            val nudge = (errorMs / slaveGrid.beatMs * 0.012).toFloat().coerceIn(-0.006f, 0.006f)
            slavePlayer.setPlaybackParameters(PlaybackParameters((base + nudge).coerceIn(0.5f, 2f), if (slave in keyLockEnabled) 1f else (base + nudge).coerceIn(0.5f, 2f)))
        }
    }
    private fun positiveModulo(value: Long, divisor: Double): Double {
        val result = value.toDouble() % divisor
        return if (result < 0) result + divisor else result
    }
    private fun grid(deck: Deck) = if (deck == Deck.A) gridA else gridB
    private fun other(deck: Deck) = if (deck == Deck.A) Deck.B else Deck.A
    private fun player(deck: Deck) = if (deck == Deck.A) deckA else deckB

    fun release() {
        syncEnabled = false
        handler.removeCallbacksAndMessages(null)
        releaseEffects(Deck.A)
        releaseEffects(Deck.B)
        deckA.release()
        deckB.release()
    }
}
