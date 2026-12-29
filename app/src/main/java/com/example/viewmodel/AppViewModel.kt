package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AchievementDef
import com.example.data.GameMode
import com.example.data.GameRepository
import com.example.data.LeaderboardBoard
import com.example.data.LeaderboardEntry
import com.example.data.LevelRecord
import com.example.data.PlayerProfile
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(
    private val repository: GameRepository,
    private val currentUserId: String,
    defaultDisplayName: String
) : ViewModel() {

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _recentUnlocks = MutableStateFlow<List<AchievementDef>>(emptyList())
    val recentUnlocks: StateFlow<List<AchievementDef>> = _recentUnlocks.asStateFlow()

    val profileState: StateFlow<UiState<PlayerProfile?>> = repository.observeProfile(currentUserId)
        .map<PlayerProfile?, UiState<PlayerProfile?>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing profile", fsError ?: error)
            emit(UiState.Error((fsError ?: error).localizedMessage ?: "Failed to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val levelRecordsState: StateFlow<UiState<List<LevelRecord>>> = repository.observeLevelRecords(currentUserId)
        .map<List<LevelRecord>, UiState<List<LevelRecord>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing level records", fsError ?: error)
            emit(UiState.Error((fsError ?: error).localizedMessage ?: "Failed to load levels"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val ascentLeaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> =
        repository.observeLeaderboard(LeaderboardBoard.ASCENT)
            .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing ascent leaderboard", fsError ?: error)
                emit(UiState.Error((fsError ?: error).localizedMessage ?: "Failed to load leaderboard"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val survivalLeaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> =
        repository.observeLeaderboard(LeaderboardBoard.SURVIVAL)
            .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing survival leaderboard", fsError ?: error)
                emit(UiState.Error((fsError ?: error).localizedMessage ?: "Failed to load survival board"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    init {
        viewModelScope.launch {
            repository.ensureProfileExists(defaultDisplayName)
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Could not initialize player profile"
                }
        }
    }

    fun currentProfileOrNull(): PlayerProfile? =
        (profileState.value as? UiState.Success)?.data

    fun currentLevelRecords(): Map<Int, LevelRecord> {
        val list = (levelRecordsState.value as? UiState.Success)?.data.orEmpty()
        return list.associateBy { it.level.toInt() }
    }

    fun recordMatchResult(
        level: Int,
        mode: GameMode,
        won: Boolean,
        score: Long,
        stars: Int,
        blocksCleared: Int,
        linesCleared: Int,
        maxCombo: Int
    ) {
        val profile = currentProfileOrNull() ?: return
        val existingRecord = currentLevelRecords()[level]
        viewModelScope.launch {
            repository.recordMatchResult(
                currentProfile = profile,
                level = level,
                mode = mode,
                won = won,
                score = score,
                stars = stars,
                blocksCleared = blocksCleared,
                linesCleared = linesCleared,
                maxCombo = maxCombo,
                existingLevelRecord = existingRecord
            ).onSuccess { unlocks ->
                if (unlocks.isNotEmpty()) {
                    _recentUnlocks.value = unlocks
                }
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Progress sync failed"
            }
        }
    }

    fun updateSettings(
        displayName: String? = null,
        avatarColorHex: String? = null,
        soundEnabled: Boolean? = null,
        hapticsEnabled: Boolean? = null
    ) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            repository.updateDisplaySettings(
                displayName = displayName,
                avatarColorHex = avatarColorHex,
                soundEnabled = soundEnabled,
                hapticsEnabled = hapticsEnabled,
                currentProfile = profile
            ).onSuccess {
                if (displayName != null) _toastMessage.value = "Display name updated!"
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to update settings"
            }
        }
    }

    fun addFriendCode(rawCode: String) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            repository.addFriendCode(profile, rawCode)
                .onSuccess {
                    _toastMessage.value = "Friend code added!"
                }
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Invalid friend code"
                }
        }
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    fun consumeUnlocks() {
        _recentUnlocks.value = emptyList()
    }

    private companion object {
        const val TAG = "AppViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
