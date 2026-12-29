package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

class GameRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun generateFriendCode(uid: String): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val hash = abs(uid.hashCode())
        val sb = StringBuilder(6)
        var v = hash
        repeat(6) { idx ->
            val mixed = abs((v * 31 + uid[idx % uid.length].code))
            sb.append(alphabet[mixed % alphabet.length])
            v = mixed / 3 + idx * 17
        }
        return sb.toString()
    }

    fun observeProfile(userId: String): Flow<PlayerProfile?> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Profile stream must match signed-in user." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        PlayerProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeLevelRecords(userId: String): Flow<List<LevelRecord>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Level records must match signed-in user." }
        val path = "users/$uid/levelRecords"
        emitAll(
            db.collection("users").document(uid).collection("levelRecords")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LevelRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.level }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeLeaderboard(board: LeaderboardBoard): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = "leaderboards"
        emitAll(
            db.collection("leaderboards")
                .whereEqualTo("board", board.name)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.score }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfileExists(defaultDisplayName: String): Result<PlayerProfile> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(
                    PlayerProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (existing != null) return Result.success(existing)
            }
            val safeName = defaultDisplayName.trim()
                .ifBlank { "Ascender" }
                .take(40)
            val friendCode = generateFriendCode(uid)
            val avatarHex = "#1CD8FF"
            val payload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "friendCode" to friendCode,
                "avatarColorHex" to avatarHex,
                "highestLevel" to 1L,
                "totalScore" to 0L,
                "bestSurvivalScore" to 0L,
                "bestCombo" to 0L,
                "bossesDefeated" to 0L,
                "blocksCleared" to 0L,
                "linesCleared" to 0L,
                "totalStars" to 0L,
                "achievementIds" to emptyList<String>(),
                "friendCodes" to emptyList<String>(),
                "soundEnabled" to true,
                "hapticsEnabled" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            val created = PlayerProfile(
                docId = uid,
                userId = uid,
                displayName = safeName,
                friendCode = friendCode,
                avatarColorHex = avatarHex
            )
            syncLeaderboardEntry(created, LeaderboardBoard.ASCENT, 0L)
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDisplaySettings(
        displayName: String? = null,
        avatarColorHex: String? = null,
        soundEnabled: Boolean? = null,
        hapticsEnabled: Boolean? = null,
        currentProfile: PlayerProfile
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            val newName = displayName?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
            if (newName != null) updates["displayName"] = newName
            if (avatarColorHex != null && avatarColorHex.length in 4..10) {
                updates["avatarColorHex"] = avatarColorHex
            }
            if (soundEnabled != null) updates["soundEnabled"] = soundEnabled
            if (hapticsEnabled != null) updates["hapticsEnabled"] = hapticsEnabled
            ref.update(updates).await()

            if (newName != null || avatarColorHex != null) {
                val updatedProfile = currentProfile.copy(
                    displayName = newName ?: currentProfile.displayName,
                    avatarColorHex = avatarColorHex ?: currentProfile.avatarColorHex
                )
                syncLeaderboardEntry(updatedProfile, LeaderboardBoard.ASCENT, updatedProfile.totalScore)
                if (updatedProfile.bestSurvivalScore > 0L) {
                    syncLeaderboardEntry(updatedProfile, LeaderboardBoard.SURVIVAL, updatedProfile.bestSurvivalScore)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addFriendCode(currentProfile: PlayerProfile, rawCode: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val code = rawCode.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")
            require(code.length in 4..12) { "Friend code must be 4–12 letters/numbers." }
            require(code != currentProfile.friendCode.uppercase()) { "That's already your own code!" }
            val updated = (currentProfile.friendCodes + code).distinct().take(50)
            val ref = db.collection("users").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "friendCodes" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordMatchResult(
        currentProfile: PlayerProfile,
        level: Int,
        mode: GameMode,
        won: Boolean,
        score: Long,
        stars: Int,
        blocksCleared: Int,
        linesCleared: Int,
        maxCombo: Int,
        existingLevelRecord: LevelRecord?
    ): Result<List<AchievementDef>> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val safeScore = score.coerceIn(0L, 10_000_000L)
            val safeStars = stars.coerceIn(0, 3).toLong()
            val safeLevel = level.coerceIn(1, 5000).toLong()

            var addedStars = 0L
            if (won && mode != GameMode.SURVIVAL) {
                val recRef = db.collection("users").document(uid)
                    .collection("levelRecords").document(safeLevel.toString())
                path = recRef.path
                if (existingLevelRecord == null) {
                    addedStars = safeStars
                    recRef.set(
                        mapOf(
                            "userId" to uid,
                            "level" to safeLevel,
                            "stars" to safeStars,
                            "bestScore" to safeScore,
                            "clearedCount" to 1L,
                            "mode" to mode.name,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    val newStars = maxOf(existingLevelRecord.stars, safeStars)
                    addedStars = (newStars - existingLevelRecord.stars).coerceAtLeast(0L)
                    recRef.update(
                        mapOf(
                            "stars" to newStars,
                            "bestScore" to maxOf(existingLevelRecord.bestScore, safeScore),
                            "clearedCount" to (existingLevelRecord.clearedCount + 1L).coerceAtMost(100_000L),
                            "mode" to mode.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            val nextHighestLevel = if (won && mode != GameMode.SURVIVAL) {
                maxOf(currentProfile.highestLevel, (safeLevel + 1L).coerceAtMost(5000L))
            } else {
                currentProfile.highestLevel
            }
            val newBossesDefeated = if (won && mode == GameMode.BOSS && existingLevelRecord == null) {
                (currentProfile.bossesDefeated + 1L).coerceAtMost(1000L)
            } else {
                currentProfile.bossesDefeated
            }
            val newTotalScore = if (mode != GameMode.SURVIVAL && won) {
                (currentProfile.totalScore + safeScore).coerceAtMost(1_000_000_000L)
            } else {
                currentProfile.totalScore
            }
            val newSurvivalBest = if (mode == GameMode.SURVIVAL) {
                maxOf(currentProfile.bestSurvivalScore, safeScore)
            } else {
                currentProfile.bestSurvivalScore
            }
            val newBestCombo = maxOf(currentProfile.bestCombo, maxCombo.toLong().coerceAtMost(500L))
            val newBlocks = (currentProfile.blocksCleared + blocksCleared.toLong().coerceAtLeast(0L))
                .coerceAtMost(100_000_000L)
            val newLines = (currentProfile.linesCleared + linesCleared.toLong().coerceAtLeast(0L))
                .coerceAtMost(10_000_000L)
            val newTotalStars = (currentProfile.totalStars + addedStars).coerceAtMost(15_000L)

            val candidate = currentProfile.copy(
                highestLevel = nextHighestLevel,
                totalScore = newTotalScore,
                bestSurvivalScore = newSurvivalBest,
                bestCombo = newBestCombo,
                bossesDefeated = newBossesDefeated,
                blocksCleared = newBlocks,
                linesCleared = newLines,
                totalStars = newTotalStars
            )
            val newlyUnlocked = AchievementsCatalog.evaluateNewUnlocks(candidate)
            val mergedAchievements = (currentProfile.achievementIds + newlyUnlocked.map { it.id })
                .distinct()
                .take(50)

            val profileRef = db.collection("users").document(uid)
            path = profileRef.path
            profileRef.update(
                mapOf(
                    "highestLevel" to nextHighestLevel,
                    "totalScore" to newTotalScore,
                    "bestSurvivalScore" to newSurvivalBest,
                    "bestCombo" to newBestCombo,
                    "bossesDefeated" to newBossesDefeated,
                    "blocksCleared" to newBlocks,
                    "linesCleared" to newLines,
                    "totalStars" to newTotalStars,
                    "achievementIds" to mergedAchievements,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val updatedProfile = candidate.copy(achievementIds = mergedAchievements)
            if (mode == GameMode.SURVIVAL) {
                syncLeaderboardEntry(updatedProfile, LeaderboardBoard.SURVIVAL, newSurvivalBest)
            } else if (won) {
                syncLeaderboardEntry(updatedProfile, LeaderboardBoard.ASCENT, newTotalScore)
            }
            Result.success(newlyUnlocked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun syncLeaderboardEntry(
        profile: PlayerProfile,
        board: LeaderboardBoard,
        score: Long
    ) {
        val uid = requireUserId()
        val entryId = "${uid}_${board.name}"
        val ref = db.collection("leaderboards").document(entryId)
        try {
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to profile.displayName.ifBlank { "Ascender" }.take(40),
                        "friendCode" to profile.friendCode.ifBlank { "ASCENT" }.take(12),
                        "avatarColorHex" to profile.avatarColorHex.ifBlank { "#1CD8FF" }.take(10),
                        "board" to board.name,
                        "score" to score.coerceIn(0L, 1_000_000_000L),
                        "highestLevel" to profile.highestLevel.coerceIn(1L, 5000L),
                        "bossesDefeated" to profile.bossesDefeated.coerceIn(0L, 1000L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "displayName" to profile.displayName.ifBlank { "Ascender" }.take(40),
                        "friendCode" to profile.friendCode.ifBlank { "ASCENT" }.take(12),
                        "avatarColorHex" to profile.avatarColorHex.ifBlank { "#1CD8FF" }.take(10),
                        "score" to score.coerceIn(0L, 1_000_000_000L),
                        "highestLevel" to profile.highestLevel.coerceIn(1L, 5000L),
                        "bossesDefeated" to profile.bossesDefeated.coerceIn(0L, 1000L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
        }
    }
}
