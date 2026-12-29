package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.VideogameAsset
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.data.GameMode
import com.example.data.GameRepository
import com.example.data.PlayerProfile
import com.example.data.UiState
import com.example.game.PlayStatus
import com.example.ui.screens.AchievementsScreen
import com.example.ui.screens.GameScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.AbyssIndigo
import com.example.ui.theme.BlockAscentTheme
import com.example.ui.theme.DeepTwilight
import com.example.ui.theme.ElevatedPlinth
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AppViewModel
import com.example.viewmodel.GameViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    PLAY(R.string.nav_play, Icons.Rounded.VideogameAsset, Icons.Outlined.VideogameAsset, "tab_play"),
    LEADERBOARD(R.string.nav_leaderboard, Icons.Rounded.Leaderboard, Icons.Outlined.Leaderboard, "tab_leaderboard"),
    ACHIEVEMENTS(R.string.nav_achievements, Icons.Rounded.EmojiEvents, Icons.Outlined.EmojiEvents, "tab_achievements"),
    PROFILE(R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person, "tab_profile")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BlockAscentTheme {
                BlockAscentRoot()
            }
        }
    }
}

@Composable
private fun BlockAscentRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedApp(
                currentUserId = user.uid,
                defaultDisplayName = user.displayName ?: "Ascender"
            )
        }
    }
}

@Composable
private fun AuthenticatedApp(
    currentUserId: String,
    defaultDisplayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val appViewModel: AppViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                AppViewModel(
                    repository = GameRepository(db),
                    currentUserId = currentUserId,
                    defaultDisplayName = defaultDisplayName
                )
            }
        }
    )

    val gameViewModel: GameViewModel = viewModel(key = "${currentUserId}_game")

    val profileState by appViewModel.profileState.collectAsState()
    val recordsState by appViewModel.levelRecordsState.collectAsState()
    val ascentBoardState by appViewModel.ascentLeaderboardState.collectAsState()
    val survivalBoardState by appViewModel.survivalLeaderboardState.collectAsState()
    val toastMessage by appViewModel.toastMessage.collectAsState()
    val recentUnlocks by appViewModel.recentUnlocks.collectAsState()

    var currentTab by remember { mutableStateOf(AppTab.PLAY) }
    var isPlaying by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        appViewModel.consumeToast()
    }

    val profile = (profileState as? UiState.Success)?.data ?: PlayerProfile(
        docId = currentUserId,
        userId = currentUserId,
        displayName = defaultDisplayName
    )
    LaunchedEffect(profile.soundEnabled, profile.hapticsEnabled) {
        gameViewModel.soundEngine.enabled = profile.soundEnabled
        gameViewModel.hapticsEnabled = profile.hapticsEnabled
    }

    val recordsMap = remember(recordsState) {
        (recordsState as? UiState.Success)?.data?.associateBy { it.level.toInt() }.orEmpty()
    }

    val launchLevel: (Int, GameMode?) -> Unit = { lvl, mode ->
        appViewModel.consumeUnlocks()
        gameViewModel.startLevel(lvl, mode) { finishedSnap ->
            appViewModel.recordMatchResult(
                level = finishedSnap.config.level,
                mode = finishedSnap.config.mode,
                won = finishedSnap.status == PlayStatus.VICTORY,
                score = finishedSnap.score.toLong(),
                stars = finishedSnap.starsEarned,
                blocksCleared = finishedSnap.blocksCleared,
                linesCleared = finishedSnap.linesCleared,
                maxCombo = finishedSnap.maxCombo
            )
        }
        isPlaying = true
    }

    if (isPlaying) {
        GameScreen(
            gameViewModel = gameViewModel,
            recentUnlocks = recentUnlocks,
            onExitToHome = {
                gameViewModel.stopLoop()
                isPlaying = false
            },
            onPlayNextLevel = { nextLevel -> launchLevel(nextLevel, null) },
            onDismissUnlocks = { appViewModel.consumeUnlocks() }
        )
        return
    }

    val bgBrush = Brush.verticalGradient(listOf(AbyssIndigo, DeepTwilight, Color(0xFF141840)))
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MidnightSurface.copy(alpha = 0.96f),
                        contentColor = TextPrimary,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = NeonCyan,
                                    selectedTextColor = NeonCyan,
                                    indicatorColor = ElevatedPlinth,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MidnightSurface.copy(alpha = 0.96f),
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = NeonCyan,
                                    selectedTextColor = NeonCyan,
                                    indicatorColor = ElevatedPlinth,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    if (profileState is UiState.Loading) {
                        CircularProgressIndicator(
                            color = NeonCyan,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        when (currentTab) {
                            AppTab.PLAY -> HomeScreen(
                                profile = profile,
                                levelRecords = recordsMap,
                                onStartLevel = launchLevel,
                                onOpenProfile = { currentTab = AppTab.PROFILE }
                            )
                            AppTab.LEADERBOARD -> LeaderboardScreen(
                                profile = profile,
                                ascentState = ascentBoardState,
                                survivalState = survivalBoardState,
                                onAddFriendCode = { appViewModel.addFriendCode(it) },
                                onCopiedFeedback = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                            AppTab.ACHIEVEMENTS -> AchievementsScreen(profile = profile)
                            AppTab.PROFILE -> ProfileScreen(
                                profile = profile,
                                onSaveDisplayName = { appViewModel.updateSettings(displayName = it) },
                                onSelectAvatarColor = { appViewModel.updateSettings(avatarColorHex = it) },
                                onToggleSound = { appViewModel.updateSettings(soundEnabled = it) },
                                onToggleHaptics = { appViewModel.updateSettings(hapticsEnabled = it) },
                                onCopiedFeedback = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onSignOut = {
                                    gameViewModel.stopLoop()
                                    signOut(credentialManager, scope)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
