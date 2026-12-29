package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GameMode
import com.example.game.GameEngine
import com.example.game.GameSnapshot
import com.example.game.LevelGenerator
import com.example.game.PlayStatus
import com.example.game.SoundEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class GameViewModel(
    private val engine: GameEngine = GameEngine(),
    val soundEngine: SoundEngine = SoundEngine()
) : ViewModel() {

    private val _snapshot = MutableStateFlow(
        engine.createInitialSnapshot(LevelGenerator.generate(1))
    )
    val snapshot: StateFlow<GameSnapshot> = _snapshot.asStateFlow()

    private var loopJob: Job? = null
    private var reportedResultForSession = false
    private var onMatchFinished: ((GameSnapshot) -> Unit)? = null

    var hapticsEnabled: Boolean = true

    fun startLevel(
        level: Int,
        forceMode: GameMode? = null,
        onFinished: (GameSnapshot) -> Unit
    ) {
        onMatchFinished = onFinished
        reportedResultForSession = false
        val config = LevelGenerator.generate(level, forceMode)
        _snapshot.value = engine.createInitialSnapshot(config)
        startTicker()
    }

    fun restartLevel() {
        val current = _snapshot.value
        reportedResultForSession = false
        _snapshot.value = engine.createInitialSnapshot(current.config)
        startTicker()
    }

    fun pauseGame() {
        if (_snapshot.value.status == PlayStatus.ACTIVE) {
            _snapshot.value = _snapshot.value.copy(status = PlayStatus.PAUSED)
        }
    }

    fun resumeGame() {
        if (_snapshot.value.status == PlayStatus.PAUSED) {
            _snapshot.value = _snapshot.value.copy(status = PlayStatus.ACTIVE)
        }
    }

    fun toggleBombArmed() {
        val cur = _snapshot.value
        if (cur.status != PlayStatus.ACTIVE || cur.bombCharge < 100) return
        _snapshot.value = cur.copy(bombArmed = !cur.bombArmed)
        soundEngine.playPickup()
    }

    fun detonateBombAt(row: Int, col: Int) {
        val cur = _snapshot.value
        if (!cur.bombArmed || cur.bombCharge < 100 || cur.status != PlayStatus.ACTIVE) return
        val next = engine.detonateBomb(cur, row, col)
        _snapshot.value = next
        soundEngine.playBomb()
        checkAndReportEndState(next)
    }

    fun placePiece(trayIndex: Int, anchorRow: Int, anchorCol: Int): Boolean {
        val cur = _snapshot.value
        val outcome = engine.placePiece(cur, trayIndex, anchorRow, anchorCol)
        if (outcome == null) {
            soundEngine.playInvalid()
            return false
        }
        _snapshot.value = outcome.snapshot
        when {
            outcome.bossDamaged > 0 -> {
                soundEngine.playClear(outcome.snapshot.combo)
                soundEngine.playBossHit()
            }
            outcome.linesClearedNow > 0 -> soundEngine.playClear(outcome.snapshot.combo)
            else -> soundEngine.playPlace()
        }
        checkAndReportEndState(outcome.snapshot)
        return true
    }

    fun previewClearingLines(trayIndex: Int, anchorRow: Int, anchorCol: Int): Pair<Set<Int>, Set<Int>> {
        val cur = _snapshot.value
        val piece = cur.tray.getOrNull(trayIndex) ?: return emptySet<Int>() to emptySet()
        return engine.previewClearingLines(cur.board, piece, anchorRow, anchorCol)
    }

    fun canPlace(trayIndex: Int, anchorRow: Int, anchorCol: Int): Boolean {
        val cur = _snapshot.value
        val piece = cur.tray.getOrNull(trayIndex) ?: return false
        return engine.canPlace(cur.board, piece, anchorRow, anchorCol)
    }

    fun dismissBossBanner() {
        _snapshot.value = _snapshot.value.copy(lastBossBanner = null)
    }

    fun stopLoop() {
        loopJob?.cancel()
        loopJob = null
    }

    private fun startTicker() {
        loopJob?.cancel()
        loopJob = viewModelScope.launch {
            var lastNs = System.nanoTime()
            while (isActive) {
                delay(16L)
                val now = System.nanoTime()
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNs = now
                val cur = _snapshot.value
                if (cur.status == PlayStatus.ACTIVE) {
                    val hasFx = cur.particles.isNotEmpty() ||
                        cur.floatingTexts.isNotEmpty() ||
                        cur.clearingFlashes.isNotEmpty() ||
                        cur.shakeIntensity > 0f ||
                        cur.board.any { r -> r.any { c -> c != null && (c.scale != 1f || c.flash > 0f) } }
                    val isSurvival = cur.config.mode == GameMode.SURVIVAL
                    if (hasFx || isSurvival) {
                        val next = engine.stepVisuals(cur, dt)
                        _snapshot.value = next
                        checkAndReportEndState(next)
                    }
                }
            }
        }
    }

    private fun checkAndReportEndState(snap: GameSnapshot) {
        if (reportedResultForSession) return
        if (snap.status == PlayStatus.VICTORY || snap.status == PlayStatus.GAME_OVER) {
            reportedResultForSession = true
            if (snap.status == PlayStatus.VICTORY) soundEngine.playVictory()
            else soundEngine.playGameOver()
            onMatchFinished?.invoke(snap)
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopLoop()
    }
}
