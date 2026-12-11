package com.arewadjpro.audio

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * First dual-deck playback/sync core.
 *
 * Beat-grid values must come from an analyzer (BPM + first-beat offset).
 * Sync matches tempo, aligns beat phase, then corrects measured drift.
 * Keep all UI work off the audio timing path.
 */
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
                if (deck in loopEnabled && loop != null && player(deck).isPlaying && player(deck).currentPosition >= loop.second) player(deck).seekTo(loop.first)
            }
            handler.postDelayed(this, 40L)
        }
    }

    init { handler.post(driftTask) }

    fun load(deck: Deck, uri: Uri) {
        val player = player(deck)
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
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
    fun setHotCue(deck: Deck, slot: Int) { require(slot in 1..4); hotCues.getValue(deck)[slot] = player(deck).currentPosition }
    fun tapHotCue(deck: Deck, slot: Int) {
        if (hotCues.getValue(deck).containsKey(slot)) triggerHotCue(deck, slot) else setHotCue(deck, slot)
    }
    fun triggerHotCue(deck: Deck, slot: Int): Boolean {
        val point = hotCues.getValue(deck)[slot] ?: return false
        player(deck).seekTo(point); player(deck).play(); return true
    }
    fun setCuePoint(deck: Deck) { cuePoints[deck] = player(deck).currentPosition }
    fun returnToCue(deck: Deck) {
        val p = player(deck)
        if (p.isPlaying) { cuePoints[deck] = p.currentPosition; p.pause() }
        else p.seekTo(cuePoints[deck] ?: 0L)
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
        if (end > start) { loops[deck] = start to end; loopEnabled.add(deck); player(deck).seekTo(start); player(deck).play() }
    }
    fun toggleLoop(deck: Deck): Boolean {
        if (loops[deck] == null) { val start = player(deck).currentPosition; loops[deck] = start to (start + 4_000L) }
        if (!loopEnabled.add(deck)) loopEnabled.remove(deck)
        return deck in loopEnabled
    }
    fun clearLoop(deck: Deck) { loopEnabled.remove(deck); loops.remove(deck) }
    fun setBeatGrid(deck: Deck, grid: BeatGrid) {
        if (deck == Deck.A) gridA = grid else gridB = grid
    }

    fun setMaster(deck: Deck) { master = deck }
    fun disableSync() {
        syncEnabled = false
        val slave = other(master)
        player(slave).setPlaybackParameters(PlaybackParameters(pitchValues[slave] ?: 1f, 1f))
    }

    fun setCrossfader(value: Float) {
        val x = value.coerceIn(0f, 1f)
        // Equal-power crossfade keeps perceived loudness steadier near the middle.
        deckA.volume = kotlin.math.cos(x * Math.PI / 2.0).toFloat()
        deckB.volume = kotlin.math.sin(x * Math.PI / 2.0).toFloat()
    }

    fun enableSync(enabled: Boolean): Boolean {
        val masterGrid = grid(master) ?: return false
        val slave = other(master)
        val slaveGrid = grid(slave) ?: return false
        syncEnabled = enabled
        if (enabled) {
            applyTempo(masterGrid, slaveGrid, slave)
            alignNextBeat(master, slave, masterGrid, slaveGrid)
            correctDrift()
        } else {
            player(slave).setPlaybackParameters(PlaybackParameters(1f, 1f))
        }
        return true
    }

    private fun applyTempo(masterGrid: BeatGrid, slaveGrid: BeatGrid, slave: Deck) {
        val speed = (masterGrid.bpm / slaveGrid.bpm).toFloat().coerceIn(0.5f, 2f)
        // pitch=1 preserves pitch; device/codec support still needs hardware validation.
        player(slave).setPlaybackParameters(PlaybackParameters(speed, 1f))
    }

    private fun alignNextBeat(masterDeck: Deck, slaveDeck: Deck, masterGrid: BeatGrid, slaveGrid: BeatGrid) {
        val masterPosition = player(masterDeck).currentPosition
        val slavePlayer = player(slaveDeck)
        val masterPhase = positiveModulo(masterPosition - masterGrid.firstBeatMs, masterGrid.beatMs)
        val targetPhase = positiveModulo(slavePlayer.currentPosition - slaveGrid.firstBeatMs, slaveGrid.beatMs)
        val phaseError = masterPhase - targetPhase
        val correction = phaseError.roundToLong()
        val aligned = (slavePlayer.currentPosition + correction).coerceAtLeast(0L)
        slavePlayer.seekTo(aligned)
    }

    private fun correctDrift() {
        val masterGrid = grid(master) ?: return
        val slave = other(master)
        val slaveGrid = grid(slave) ?: return
        val masterPlayer = player(master)
        val slavePlayer = player(slave)
        if (!masterPlayer.isPlaying || !slavePlayer.isPlaying) return
        applyTempo(masterGrid, slaveGrid, slave)

        val masterPhase = positiveModulo(masterPlayer.currentPosition - masterGrid.firstBeatMs, masterGrid.beatMs)
        val slavePhase = positiveModulo(slavePlayer.currentPosition - slaveGrid.firstBeatMs, slaveGrid.beatMs)
        var error = masterPhase - slavePhase
        val beat = slaveGrid.beatMs
        if (error > beat / 2) error -= beat
        if (error < -beat / 2) error += beat

        // Small errors are corrected by tiny temporary rate nudges; large errors seek to the grid.
        if (abs(error) > beat * 0.22) {
            slavePlayer.seekTo((slavePlayer.currentPosition + error.roundToLong()).coerceAtLeast(0L))
        } else {
            val base = (masterGrid.bpm / slaveGrid.bpm).toFloat()
            val nudge = (error / beat * 0.012).toFloat().coerceIn(-0.006f, 0.006f)
            slavePlayer.setPlaybackParameters(PlaybackParameters((base + nudge).coerceIn(0.5f, 2f), 1f))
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
        deckA.release()
        deckB.release()
    }
}
