package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.game.AiDifficulty
import com.example.game.GameMode
import com.example.ui.WhotViewModel
import com.example.ui.screens.CustomGameScreen
import com.example.ui.screens.CustomizeScreen
import com.example.ui.screens.GameTableScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.HowToPlayScreen
import com.example.ui.screens.LocalMultiplayerScreen
import com.example.ui.screens.OnlineMultiplayerScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.NaijaWhotTheme

object Routes {
    const val HOME = "home"
    const val GAME = "game"
    const val LOCAL_MULTIPLAYER = "local_multiplayer"
    const val ONLINE_MULTIPLAYER = "online_multiplayer"
    const val CUSTOM_GAME = "custom_game"
    const val HOW_TO_PLAY = "how_to_play"
    const val CUSTOMIZE = "customize"
    const val SETTINGS = "settings"
    const val PROFILE = "profile"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NaijaWhotTheme {
                NaijaWhotApp()
            }
        }
    }
}

@Composable
private fun NaijaWhotApp(viewModel: WhotViewModel = viewModel()) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val achievements by viewModel.achievements.collectAsStateWithLifecycle()
    val recentMatches by viewModel.recentMatches.collectAsStateWithLifecycle()
    val gameState by viewModel.activeGameState.collectAsStateWithLifecycle()
    val localPlayerId by viewModel.localPlayerId.collectAsStateWithLifecycle()
    val lanState by viewModel.lanState.collectAsStateWithLifecycle()
    val lobbyNotification by viewModel.lobbyNotification.collectAsStateWithLifecycle()
    val isLanSession by viewModel.isLanSession.collectAsStateWithLifecycle()
    val isOnlineSession by viewModel.isOnlineSession.collectAsStateWithLifecycle()
    val networkStatus by viewModel.networkStatus.collectAsStateWithLifecycle()
    val firebaseUser by viewModel.firebaseUser.collectAsStateWithLifecycle()
    val onlineBusy by viewModel.onlineBusy.collectAsStateWithLifecycle()
    val onlineError by viewModel.onlineError.collectAsStateWithLifecycle()
    val onlineRooms by viewModel.onlineRooms.collectAsStateWithLifecycle()
    val activeOnlineRoom by viewModel.activeOnlineRoom.collectAsStateWithLifecycle()
    val leaderboard by viewModel.leaderboard.collectAsStateWithLifecycle()
    val leaderboardRegion by viewModel.leaderboardRegion.collectAsStateWithLifecycle()
    val photoSyncStatus by viewModel.photoSyncStatus.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.feedbackMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Automatically jump into landscape GameTable when a LAN or Online match starts!
    LaunchedEffect(isLanSession, isOnlineSession, gameState?.gameId, activeOnlineRoom?.status) {
        val onlinePlaying = isOnlineSession && (activeOnlineRoom?.status == "PLAYING" || activeOnlineRoom?.status == "ROUND_OVER")
        if ((isLanSession || onlinePlaying) && gameState != null && navController.currentDestination?.route != Routes.GAME) {
            navController.navigate(Routes.GAME) { launchSingleTop = true }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = Routes.HOME
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        profile = profile,
                        networkStatus = networkStatus,
                        onPlayNow = {
                            viewModel.soundEngine.playButtonClick()
                            viewModel.startSinglePlayerGame(GameMode.QUICK_PLAY, 1, AiDifficulty.NORMAL)
                            navController.navigate(Routes.GAME)
                        },
                        onLocalMultiplayer = {
                            viewModel.soundEngine.playButtonClick()
                            navController.navigate(Routes.LOCAL_MULTIPLAYER)
                        },
                        onOnlineMultiplayer = {
                            viewModel.soundEngine.playButtonClick()
                            navController.navigate(Routes.ONLINE_MULTIPLAYER)
                        },
                        onTournament = {
                            viewModel.soundEngine.playButtonClick()
                            viewModel.startSinglePlayerGame(GameMode.TOURNAMENT, 3, AiDifficulty.NORMAL)
                            navController.navigate(Routes.GAME)
                        },
                        onPractice = {
                            viewModel.soundEngine.playButtonClick()
                            viewModel.startSinglePlayerGame(GameMode.PRACTICE, 1, AiDifficulty.EASY)
                            navController.navigate(Routes.GAME)
                        },
                        onCustomGame = {
                            viewModel.soundEngine.playButtonClick()
                            navController.navigate(Routes.CUSTOM_GAME)
                        },
                        onHowToPlay = {
                            viewModel.soundEngine.playButtonClick()
                            navController.navigate(Routes.HOW_TO_PLAY)
                        },
                        onCustomize = {
                            viewModel.soundEngine.playButtonClick()
                            navController.navigate(Routes.CUSTOMIZE)
                        },
                        onSettings = {
                            viewModel.soundEngine.playButtonClick()
                            navController.navigate(Routes.SETTINGS)
                        },
                        onProfile = {
                            viewModel.soundEngine.playButtonClick()
                            navController.navigate(Routes.PROFILE)
                        }
                    )
                }

                composable(Routes.GAME) {
                    val active = gameState
                    if (active != null) {
                        GameTableScreen(
                            state = active,
                            localPlayerId = localPlayerId,
                            preferences = preferences,
                            onPlayCard = viewModel::playCard,
                            onChooseWhotShape = viewModel::chooseWhotShape,
                            onDrawMarket = viewModel::drawMarket,
                            onAnnounce = viewModel::announce,
                            onToggleMute = { viewModel.updateAudioSettings(sfxEnabled = !preferences.sfxEnabled) },
                            onRematch = viewModel::rematchCurrentGame,
                            onReturnToLobby = {
                                val targetRoute = when {
                                    isOnlineSession -> Routes.ONLINE_MULTIPLAYER
                                    isLanSession -> Routes.LOCAL_MULTIPLAYER
                                    else -> Routes.HOME
                                }
                                viewModel.leaveGame()
                                if (targetRoute == Routes.HOME) {
                                    navController.popBackStack(Routes.HOME, inclusive = false)
                                } else {
                                    navController.navigate(targetRoute) {
                                        popUpTo(Routes.HOME) { inclusive = false }
                                        launchSingleTop = true
                                    }
                                }
                            },
                            onViewStats = {
                                viewModel.leaveGame()
                                navController.navigate(Routes.PROFILE) {
                                    popUpTo(Routes.HOME) { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                            onExit = {
                                viewModel.leaveGame()
                                navController.popBackStack(Routes.HOME, inclusive = false)
                            }
                        )
                    } else {
                        LaunchedEffect(Unit) {
                            navController.popBackStack(Routes.HOME, inclusive = false)
                        }
                    }
                }

                composable(Routes.LOCAL_MULTIPLAYER) {
                    LocalMultiplayerScreen(
                        profile = profile,
                        houseRules = preferences.houseRules,
                        lanState = lanState,
                        lobbyNotification = lobbyNotification,
                        onHostRoom = viewModel::hostLocalRoom,
                        onStartDiscovery = viewModel::startDiscovery,
                        onJoinRoom = { ip, password -> viewModel.joinLocalRoom(ip, password = password) },
                        onStartMatch = viewModel::startHostedMatch,
                        onCancelLan = viewModel::cancelLan,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.ONLINE_MULTIPLAYER) {
                    OnlineMultiplayerScreen(
                        profile = profile,
                        networkStatus = networkStatus,
                        firebaseUser = firebaseUser,
                        isBusy = onlineBusy,
                        errorMessage = onlineError,
                        openRooms = onlineRooms,
                        activeRoom = activeOnlineRoom,
                        leaderboard = leaderboard,
                        leaderboardRegion = leaderboardRegion,
                        onSignIn = { viewModel.signInOnline(context) },
                        onSignOut = { viewModel.signOutOnline(context) },
                        onQuickMatch = viewModel::startOnlineQuickMatch,
                        onCreateRoom = viewModel::createOnlineRoom,
                        onJoinByCode = viewModel::joinOnlineRoomByCode,
                        onJoinRoom = viewModel::joinOnlineRoom,
                        onStartMatch = { fill -> viewModel.startOnlineMatch(fill) },
                        onLeaveRoom = viewModel::leaveOnlineRoom,
                        onLeaderboardRegionChange = viewModel::setLeaderboardRegion,
                        onOpenLocalMultiplayer = {
                            navController.popBackStack()
                            navController.navigate(Routes.LOCAL_MULTIPLAYER)
                        },
                        onAttachListeners = viewModel::attachOnlineDirectoryListeners,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.CUSTOM_GAME) {
                    CustomGameScreen(
                        initialRules = preferences.houseRules,
                        onRulesChanged = viewModel::updateHouseRules,
                        onStartCustom = { oppCount, diff, rules ->
                            viewModel.startSinglePlayerGame(GameMode.CUSTOM, oppCount, diff, rules)
                            navController.navigate(Routes.GAME)
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.HOW_TO_PLAY) {
                    HowToPlayScreen(onBack = { navController.popBackStack() })
                }

                composable(Routes.CUSTOMIZE) {
                    CustomizeScreen(
                        profile = profile,
                        preferences = preferences,
                        onSelectCardBack = viewModel::selectOrBuyCardBack,
                        onSelectTable = viewModel::selectOrBuyTable,
                        onToggleCreamFace = viewModel::setCardFaceCream,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        preferences = preferences,
                        onUpdateAudio = viewModel::updateAudioSettings,
                        onTestVoice = viewModel::testVoiceAnnouncement,
                        onUpdateHouseRules = viewModel::updateHouseRules,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.PROFILE) {
                    ProfileScreen(
                        profile = profile,
                        achievements = achievements,
                        recentMatches = recentMatches,
                        photoSyncStatus = photoSyncStatus,
                        onRetryPhotoSync = viewModel::retryPendingPhotoUpload,
                        onSaveProfile = viewModel::updateProfile,
                        onSavePhoto = viewModel::saveCustomPhoto,
                        onRemovePhoto = viewModel::removeCustomPhoto,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
