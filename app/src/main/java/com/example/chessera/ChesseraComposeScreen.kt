package com.example.chessera

import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.graphics.Canvas as AndroidCanvas
import android.graphics.LinearGradient as AndroidLinearGradient
import android.graphics.Paint as AndroidPaint
import android.graphics.Shader as AndroidShader
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.palette.graphics.Palette
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

object ChesseraComposeHost {
    @JvmStatic
    fun createComposeView(
        activity: MainActivity,
        game: chessGame,
        settingsManager: SoundAndSettingsManager,
        chessBoardView: ChessBoardView,
        chessBoard3DView: ChessBoard3DView,
        uiController: ComposeUiController
    ): ComposeView {
        return ComposeView(activity).apply {
            setContent {
                ChesseraLiquidGlassApp(
                    game = game,
                    settingsManager = settingsManager,
                    chessBoardView = chessBoardView,
                    chessBoard3DView = chessBoard3DView,
                    controller = uiController
                )
            }
        }
    }
}

data class PendingPromotionMove(
    val fromR: Int,
    val fromC: Int,
    val toR: Int,
    val toC: Int,
    val isWhite: Boolean
)

private data class HomeNavState(
    val tab: Int,
    val settingsCard: String?,
    val profilePreferred: Boolean,
    val profileManage: Boolean = false,
    val profileFriends: Boolean = false
) {
    val isSubPage: Boolean
        get() = (tab == 3 && settingsCard != null) ||
            (tab == 2 && (profilePreferred || profileManage || profileFriends))
}

private enum class NavTransitionMode {
    NONE,
    PAGER_NEXT,
    PAGER_PREV,
    SUBPAGE_POP,
    SUBPAGE_PUSH
}

class ComposeUiController(
    val onStartMode: (String) -> Unit,
    val onResumeMatch: () -> Unit,
    val onLoadHistoryMatch: (String) -> Unit,
    val onReturnHome: () -> Unit,
    val onUndoMove: () -> Unit,
    val onSaveMatch: () -> Unit,
    val onNewGame: () -> Unit,
    val onSwitchLiveFromFreestyle: (String) -> Unit,
    val onPreviewAnalysisBoardStep: (String, String, String) -> Unit,
    val onReviewFirst: () -> Unit = {},
    val onReviewPrev: () -> Unit = {},
    val onReviewNext: () -> Unit = {},
    val onReviewLive: () -> Unit = {},
    val onSelectReviewPly: (Int) -> Unit = {},
    val onAnalyzeGamePass: () -> Unit = {},
    val onResumeFromReviewPly: () -> Unit = {},
    val onOpenPreviousGameReviewOnBoard: () -> Unit = {},
    val onSelectChessEngine: (String) -> Unit = {},
    val onDownloadChessEngine: (String) -> Unit = {},
    val onSystemBarThemeChanged: (Boolean) -> Unit = {},
    val onDeleteChessEngine: (String) -> Unit = {},
    val onPauseChessEngine: (String) -> Unit = {},
    val onToggleBoard3D: (Boolean) -> Unit = {},
    val onDownloadBoard3D: () -> Unit = {},
    val onPauseBoard3D: () -> Unit = {},
    val onDeleteBoard3D: () -> Unit = {}
) {
    var isPlayingGame by mutableStateOf(false)
    var is3DBoardMode by mutableStateOf(false)

    // Optional Downloadable & Deletable 3D Chessboard Pack State
    var isBoard3DInstalled by mutableStateOf(false)
    var isDownloadingBoard3D by mutableStateOf(false)
    var isBoard3DConnecting by mutableStateOf(false)
    var board3DDownloadProgressText by mutableStateOf("")
    var board3DDownloadProgressFraction by mutableFloatStateOf(0f)
    var isBoard3DDownloadPaused by mutableStateOf(false)
    var board3DPausedProgressText by mutableStateOf("")
    var board3DPausedProgressFraction by mutableFloatStateOf(0f)
    var board3DDownloadError by mutableStateOf<String?>(null)
    var showBoard3DDownloadSheet by mutableStateOf(false)
    var board3DVersion by mutableIntStateOf(0)
    var turnStatusText by mutableStateOf("Your Turn")
    var engineStatusText by mutableStateOf("Stockfish 19 Ready")
    var gameOverMessage by mutableStateOf<String?>(null)
    var unlockNoticeMessage by mutableStateOf<String?>(null)
    var hasUsedUndoInCurrentMatch by mutableStateOf(false)
    var pendingPromotion by mutableStateOf<PendingPromotionMove?>(null)
    var refreshTrigger by mutableIntStateOf(0)
    var boardMoveVersion by mutableIntStateOf(0)

    fun bumpBoardMoveVersion() {
        boardMoveVersion++
    }

    // Downloadable & Selectable Multi-Engine State (Connecting / Downloading / Paused)
    var downloadingEngineId by mutableStateOf<String?>(null)
    var isEngineDownloadConnecting by mutableStateOf(false)
    var engineDownloadProgressText by mutableStateOf("")
    var engineDownloadProgressFraction by mutableFloatStateOf(0f)
    var pausedDownloadEngineId by mutableStateOf<String?>(null)
    var pausedDownloadProgressFraction by mutableFloatStateOf(0f)
    var pausedDownloadProgressText by mutableStateOf("")
    var engineCatalogVersion by mutableIntStateOf(0)

    // Move-by-Move Game Review & Evaluation Bar State (Shown ONLY after game ends or in History Review)
    var isPostGameReviewMode by mutableStateOf(false)
    var reviewMoveRecords by mutableStateOf<List<chessGame.MoveAnalysisRecord>>(emptyList())
    var currentReviewPlyIndex by mutableIntStateOf(-1)
    var isViewingStartOfGame by mutableStateOf(false)
    var isInHistoricalReview by mutableStateOf(false)
    var evalScoreText by mutableStateOf("0.0")
    var evalWhiteFraction by mutableFloatStateOf(0.50f)
    var activeMoveSummary by mutableStateOf("Starting Position")
    var activeMoveBadgeSymbol by mutableStateOf("")
    var activeMoveBadgeColorHex by mutableStateOf("#81B64C")
    var lastMoveActorTag by mutableStateOf("")
    var lastMoveDisplayText by mutableStateOf("")

    // Sequential Background Stockfish Game Analysis & Accuracy % State
    var isAnalyzingGame by mutableStateOf(false)
    var analysisProgressText by mutableStateOf("")
    var hasCompletedGameAnalysis by mutableStateOf(false)

    // Step-by-step device back handler registered by Compose UI
    var onConsumeDeviceBackStep: (() -> Boolean)? = null
    var onStartOnlineMultiplayer: ((String, Boolean, String, String) -> Unit)? = null

    fun consumeDeviceBackStep(): Boolean {
        return onConsumeDeviceBackStep?.invoke() == true
    }
    var whiteAccuracyPercent by mutableIntStateOf(100)
    var blackAccuracyPercent by mutableIntStateOf(100)

    // Local Profile, Local SQLite Match History & Lichess OAuth/Multiplayer State
    var localProfileSnapshot by mutableStateOf<LocalProfileManager.ProfileSnapshot?>(null)
    var localHistoryGames by mutableStateOf<List<LocalHistoryDb.GameRecord>>(emptyList())
    var isLichessLinked by mutableStateOf(false)
    var isMissingLichessChallengeScope by mutableStateOf(false)
    var lichessAccountSummary by mutableStateOf<TokenVault.LichessAccountSummary?>(null)
    var isLichessAuthBusy by mutableStateOf(false)
    var lichessAuthStatusMessage by mutableStateOf<String?>(null)
    var isLichessSearching by mutableStateOf(false)
    var lichessSearchStatus by mutableStateOf<String?>(null)
    var isLichessFairPlayLocked by mutableStateOf(false)
    var lichessOpponentRating by mutableIntStateOf(0)
    var lichessMatchSpeed by mutableStateOf("rapid")
    var lichessMatchRated by mutableStateOf(true)
    var lichessWhiteTimeMs by mutableLongStateOf(0L)
    var lichessBlackTimeMs by mutableLongStateOf(0L)
    var lichessOpponentOfferedDraw by mutableStateOf(false)
    var lichessNonBlockingNotice by mutableStateOf<String?>(null)
    var showOnlineMultiplayerModal by mutableStateOf(false)
    var multiplayerInitialTab by mutableIntStateOf(0)
    var showAccountAuthModal by mutableStateOf(false)
    var activeAchievementToast by mutableStateOf<AchievementToastBanner?>(null)

    // Friends, Direct Invites & Room Code Multiplayer State
    var lichessFriendsList by mutableStateOf<List<LichessFriendManager.FriendEntry>>(emptyList())
    var isLoadingLichessFriends by mutableStateOf(false)
    var lichessFriendsStatusMessage by mutableStateOf<String?>(null)
    var challengeSetupTargetUsername by mutableStateOf<String?>(null)
    var waitingChallengeId by mutableStateOf<String?>(null)
    var waitingChallengeOpponent by mutableStateOf<String?>(null)
    var incomingLichessInvite by mutableStateOf<LichessChallengeManager.IncomingChallenge?>(null)
    var hostedRoomPayload by mutableStateOf<LichessRoomManager.RoomPayload?>(null)
    var hostedRoomAutoAccept by mutableStateOf(true)
    var pendingJoinRoomCodeInput by mutableStateOf("")
    var openChallengeResult by mutableStateOf<LichessRoomManager.OpenChallengeResult?>(null)
    var roomStatusMessage by mutableStateOf<String?>(null)

    var onSaveLocalProfile: (String, Int, String) -> Unit = { _, _, _ -> }
    var onLaunchLichessLogin: () -> Unit = {}
    var onRefreshLichessProfile: () -> Unit = {}
    var onDisconnectLichess: () -> Unit = {}
    var onStartLichessSearch: (Int, Int, Boolean) -> Unit = { _, _, _ -> }
    var onCancelLichessSearch: () -> Unit = {}
    var onRefreshLichessFriends: () -> Unit = {}
    var onFollowLichessFriend: (String) -> Unit = {}
    var onUnfollowLichessFriend: (String) -> Unit = {}
    var onSendDirectLichessChallenge: (String, Int, Int, String, Boolean) -> Unit = { _, _, _, _, _ -> }
    var onCancelWaitingLichessChallenge: () -> Unit = {}
    var onAcceptIncomingLichessInvite: () -> Unit = {}
    var onDeclineIncomingLichessInvite: () -> Unit = {}
    var onCreateHostedRoom: (Int, Int, String, Boolean, Boolean) -> Unit = { _, _, _, _, _ -> }
    var onHostedRoomAutoAcceptChanged: (Boolean) -> Unit = {}
    var onCloseHostedRoom: () -> Unit = {}
    var onJoinRoomCode: (String) -> Unit = {}
    var onCreateOpenWebLink: (Int, Int) -> Unit = { _, _ -> }
    var onClearOpenWebLink: () -> Unit = {}
    var onOpenExternalWebUrl: (String) -> Unit = {}
    var onLichessResign: () -> Unit = {}
    var onLichessAbort: () -> Unit = {}
    var onLichessDraw: () -> Unit = {}
    var onLoadLocalHistoryGame: (Long) -> Unit = {}
    var onDeleteLocalHistoryGame: (Long) -> Unit = {}
    var onClearLocalHistory: () -> Unit = {}
}

data class ExtractedPaletteColors(
    val dominant: Color,
    val vibrant: Color,
    val secondaryVibrant: Color,
    val tertiaryAccent: Color
)

/**
 * Generates an artwork Bitmap for the active 3D Wood theme & 3D Table Lighting Ambience
 * and extracts warm wooden & amber lighting swatches using `androidx.palette.graphics.Palette`.
 */
fun extractDynamicWoodPalette(
    appearanceMode: Int,
    activeTab: Int,
    woodStyle: Int
): ExtractedPaletteColors {
    val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG)

    val (c1, c2, c3) = when (appearanceMode) {
        2 -> {
            // Crimson Rosewood Ambience
            Triple(0xFF9E2A2B.toInt(), 0xFFF43F5E.toInt(), 0xFF561B15.toInt())
        }
        1 -> {
            // Golden Oak Ambience
            Triple(0xFFB4690E.toInt(), 0xFFF59E0B.toInt(), 0xFF3A2818.toInt())
        }
        else -> {
            // Warm Maple Ambience (adapts to selected board finish)
            when (woodStyle) {
                1 -> Triple(0xFF8B332A.toInt(), 0xFFE5A454.toInt(), 0xFF561B15.toInt())
                2 -> Triple(0xFF7D562A.toInt(), 0xFFE5A454.toInt(), 0xFF3A2818.toInt())
                3 -> Triple(0xFF476930.toInt(), 0xFFA3C962.toInt(), 0xFF233617.toInt())
                4 -> Triple(0xFF9C6D49.toInt(), 0xFFE8C99B.toInt(), 0xFF4E331F.toInt())
                5 -> Triple(0xFF3C6387.toInt(), 0xFF7BB3E0.toInt(), 0xFF1A2D42.toInt())
                6 -> Triple(0xFF2B6951.toInt(), 0xFF66C29C.toInt(), 0xFF123024.toInt())
                7 -> Triple(0xFF3D4B5E.toInt(), 0xFF8EA1BA.toInt(), 0xFF1A2029.toInt())
                else -> Triple(0xFF9A562C.toInt(), 0xFFE5A454.toInt(), 0xFF5E3016.toInt())
            }
        }
    }

    paint.shader = AndroidLinearGradient(
        0f, 0f, 64f, 64f,
        intArrayOf(c1, c2, c3),
        floatArrayOf(0f, 0.5f, 1f),
        AndroidShader.TileMode.CLAMP
    )
    canvas.drawRect(0f, 0f, 64f, 64f, paint)

    val palette = Palette.from(bmp).generate()
    val vibrant = Color(palette.getVibrantColor(c1))
    val lightVibrant = Color(palette.getLightVibrantColor(c2))
    val darkVibrant = Color(palette.getDarkVibrantColor(c3))
    val dominant = Color(palette.getDominantColor(c1))

    return ExtractedPaletteColors(
        dominant = dominant,
        vibrant = vibrant,
        secondaryVibrant = lightVibrant,
        tertiaryAccent = darkVibrant
    )
}

@Composable
fun isNothingLightTheme(): Boolean = LocalLowProcessorAmoledMode.current && LocalNothingLightMode.current

@Composable
fun uiPrimaryText(): Color = if (isNothingLightTheme()) Color(0xFF111114) else Color.White

@Composable
fun uiSecondaryText(): Color = if (isNothingLightTheme()) Color(0xFF60606A) else Color.White.copy(alpha = 0.72f)

@Composable
fun uiIconColorInt(): Int = if (isNothingLightTheme()) android.graphics.Color.parseColor("#111114") else android.graphics.Color.WHITE

@Composable
fun uiChipBg(): Color = if (isNothingLightTheme()) Color(0xFFEAEAEF) else Color.White.copy(alpha = 0.14f)

fun Modifier.blockBackgroundTouches(): Modifier = this.pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            event.changes.forEach { it.consume() }
        }
    }
}

private var hasPlayedColdStartIntro = false
private var hasCheckedStartupUpdateSession = false

@Composable
fun ChesseraLiquidGlassApp(
    game: chessGame,
    settingsManager: SoundAndSettingsManager,
    chessBoardView: ChessBoardView,
    chessBoard3DView: ChessBoard3DView,
    controller: ComposeUiController
) {
    val trigger = controller.refreshTrigger

    // Bottom Tray Tabs: 0 = Play, 1 = History, 2 = Profile, 3 = Settings
    var selectedTrayTab by remember { mutableIntStateOf(0) }
    var activeSettingsCard by remember { mutableStateOf<String?>(null) }
    var showPreferredSetupInProfile by remember { mutableStateOf(false) }
    var showManageProfileInProfile by remember { mutableStateOf(false) }
    var showAiPickerModal by remember { mutableStateOf(false) }
    var isAiEngineDropdownExpanded by remember { mutableStateOf(false) }
    var showFreestyleSwitcherModal by remember { mutableStateOf(false) }
    var showPvpSettingsModal by remember { mutableStateOf(false) }
    var showOpponentProfilePopup by remember { mutableStateOf(false) }
    var showNewGameConfirmModal by remember { mutableStateOf(false) }
    var showLeaveMidGameModal by remember { mutableStateOf(false) }
    var showExitAppConfirmModal by remember { mutableStateOf(false) }
    var showFirstUndoWarningModal by remember { mutableStateOf(false) }
    var pendingDeleteEngineSpec by remember { mutableStateOf<EngineDownloader.EngineSpec?>(null) }
    var pendingDownloadConsentEngineSpec by remember { mutableStateOf<EngineDownloader.EngineSpec?>(null) }
    var pendingDeleteBoard3D by remember { mutableStateOf(false) }
    var activeAnalysisRecords by remember { mutableStateOf<List<chessGame.MoveAnalysisRecord>?>(null) }
    val authContext = LocalContext.current
    var showProfileBannerModal by remember { mutableStateOf(false) }
    var showAppLogoModal by remember { mutableStateOf(false) }
    var selectedAchievementMedal by remember { mutableStateOf<AchievementMedalProgress?>(null) }
    var pendingAppUpdateRelease by remember { mutableStateOf<ChesseraReleaseUpdate?>(null) }
    var showOpeningAnimation by remember {
        val playNow = !hasPlayedColdStartIntro
        hasPlayedColdStartIntro = true
        mutableStateOf(playNow)
    }
    val localProfileSnapshot = controller.localProfileSnapshot
        ?: remember(trigger) { LocalProfileManager(authContext).snapshot }
    val lichessAccountSummary = controller.lichessAccountSummary
    val isLichessLinked = controller.isLichessLinked

    var lowProcessorAmoledMode by remember(trigger) { mutableStateOf(settingsManager.isLowProcessorAmoledMode) }
    var nothingLightMode by remember(trigger) { mutableStateOf(settingsManager.isNothingLightMode) }
    var reduceAnimations by remember(trigger) { mutableStateOf(settingsManager.isReduceAnimations) }
    var reduceGlassEffect by remember(trigger) { mutableStateOf(settingsManager.isReduceGlassEffect) }
    var pauseAmbientLighting by remember(trigger) { mutableStateOf(settingsManager.isPauseAmbientLighting) }
    var useBitChordTabTray by remember(trigger) { mutableStateOf(settingsManager.isUseBitChordTabTray) }
    var minimalSwipeableTray by remember(trigger) { mutableStateOf(settingsManager.isMinimalSwipeableTray) }
    var appearanceMode by remember(trigger) { mutableIntStateOf(settingsManager.uiAppearanceMode) }
    var fontStyle by remember(trigger) { mutableIntStateOf(settingsManager.appleFontStyle) }
    var woodStyle by remember(trigger) { mutableIntStateOf(settingsManager.woodStyle) }
    var pieceStyle by remember(trigger) { mutableIntStateOf(settingsManager.pieceStyle) }
    var profileBannerBg by remember(trigger) { mutableIntStateOf(settingsManager.profileBannerBg) }
    var profileBannerPiece by remember(trigger) { mutableIntStateOf(settingsManager.profileBannerPiece) }
    var profileBannerPieceWhite by remember(trigger) { mutableStateOf(settingsManager.isProfileBannerPieceWhite) }
    var profileBannerPieceStyle by remember(trigger) { mutableIntStateOf(settingsManager.profileBannerPieceStyle) }
    var appLogoSyncBanner by remember(trigger) { mutableStateOf(settingsManager.isAppLogoSyncWithBanner) }
    var appLogoCustomBg by remember(trigger) { mutableIntStateOf(settingsManager.appLogoBg) }
    var appLogoCustomPiece by remember(trigger) { mutableIntStateOf(settingsManager.appLogoPiece) }
    var appLogoCustomPieceWhite by remember(trigger) { mutableStateOf(settingsManager.isAppLogoPieceWhite) }
    var appLogoCustomPieceStyle by remember(trigger) { mutableIntStateOf(settingsManager.appLogoPieceStyle) }
    val effectiveLogoBg = if (appLogoSyncBanner) SoundAndSettingsManager.resolveLogoBgForBoardStyle(woodStyle) else appLogoCustomBg
    val effectiveLogoPiece = appLogoCustomPiece
    val effectiveLogoPieceWhite = appLogoCustomPieceWhite
    val effectiveLogoPieceStyle = if (appLogoSyncBanner) pieceStyle else appLogoCustomPieceStyle
    var aiDifficulty by remember(trigger) { mutableIntStateOf(settingsManager.aiDifficulty) }
    var selectedEngineId by remember(trigger, controller.engineCatalogVersion) {
        mutableStateOf(settingsManager.selectedEngineId)
    }

    val isAnyGameplayModalOpen = showFreestyleSwitcherModal ||
        showPvpSettingsModal ||
        showOpponentProfilePopup ||
        showNewGameConfirmModal ||
        showLeaveMidGameModal ||
        showFirstUndoWarningModal ||
        controller.showBoard3DDownloadSheet ||
        controller.pendingPromotion != null ||
        controller.gameOverMessage != null ||
        activeAnalysisRecords != null ||
        selectedAchievementMedal != null

    LaunchedEffect(showOpeningAnimation) {
        if (BuildConfig.ENABLE_SELF_UPDATE && !showOpeningAnimation && !hasCheckedStartupUpdateSession) {
            hasCheckedStartupUpdateSession = true
            delay(1400L)
            if (!controller.isPlayingGame) {
                val res = ChesseraUpdateManager.checkForUpdates(authContext, manualCheck = false)
                if (res is UpdateCheckOutcome.UpdateAvailable) {
                    pendingAppUpdateRelease = res.release
                }
            }
        }
    }

    LaunchedEffect(selectedEngineId, trigger) {
        if (!settingsManager.isLevelUnlocked(selectedEngineId, aiDifficulty)) {
            val maxLvl = settingsManager.getMaxUnlockedLevel(selectedEngineId)
            aiDifficulty = maxLvl
            settingsManager.aiDifficulty = maxLvl
        }
    }

    LaunchedEffect(isAnyGameplayModalOpen, controller.isPlayingGame) {
        chessBoardView.setTouchLocked(isAnyGameplayModalOpen)
        chessBoard3DView.setTouchLocked(isAnyGameplayModalOpen)
    }

    LaunchedEffect(selectedTrayTab) {
        if (selectedTrayTab != 3) {
            activeSettingsCard = null
        }
        if (selectedTrayTab != 2) {
            showPreferredSetupInProfile = false
            showManageProfileInProfile = false
        }
    }

    LaunchedEffect(lowProcessorAmoledMode, nothingLightMode, controller.isPlayingGame) {
        controller.onSystemBarThemeChanged(lowProcessorAmoledMode && nothingLightMode)
    }

    val fontFamily = remember(fontStyle, lowProcessorAmoledMode) {
        if (lowProcessorAmoledMode) {
            FontFamily.Monospace
        } else {
            when (fontStyle) {
                1 -> FontFamily.SansSerif
                2 -> FontFamily.Serif
                else -> FontFamily.Default
            }
        }
    }

    // Pure, tint-free Apple Soft Clear Glass accent (Nothing Red #D71921 in Nothing Minimal Mode)
    val accentColor = if (lowProcessorAmoledMode) Color(0xFFD71921) else Color.White

    val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    // Dual `io.github.kyant0:backdrop` capture controllers:
    // - `backdrop`: captures Layer 1 (3D Wood Table + ChessBoard) for scrollable cards & gameplay HUD
    // - `chromeBackdrop`: captures Layer 1 + Layer 2 (Wood Table + Scrollable Cards) so the Top Heading,
    //   Bottom Tray & Modals visibly blur and refract the actual cards scrolling underneath them!
    val backdrop = rememberLayerBackdrop()
    val chromeBackdrop = rememberLayerBackdrop()
    val mainScrollState = rememberScrollState()
    val overscrollScope = rememberCoroutineScope()
    val topPlatePullPx = remember { Animatable(0f) }

    // Smooth 2D <-> 3D Depth-of-Field Frosted Blur + Perspective Tilt Transition
    val transitionCtx = LocalContext.current
    val boardSwitchVeil = remember { Animatable(0f) }
    var boardSwitchTarget3D by remember { mutableStateOf(false) }
    var isBoardSwitching by remember { mutableStateOf(false) }

    // Live Dual-Layer Instagram Pager (Main Tabs) + Telegram/Snapchat Peek-Under (Sub-Pages)
    var navTransitionMode by remember { mutableStateOf(NavTransitionMode.NONE) }
    var previewNavState by remember { mutableStateOf<HomeNavState?>(null) }
    var pendingCommittedTab by remember { mutableStateOf<Int?>(null) }
    var isBodySwipeControllingTray by remember { mutableStateOf(false) }
    var isTrayHoldSwiping by remember { mutableStateOf(false) }
    val navProgress = remember { Animatable(0f) }
    val previewScrollState = rememberScrollState(0)
    var rubberBandOffsetPx by remember { mutableFloatStateOf(0f) }
    var swipeBackScreenWidthPx by remember { mutableFloatStateOf(1080f) }
    var isNavAnimating by remember { mutableStateOf(false) }
    var activeNavAnimJob by remember { mutableStateOf<Job?>(null) }
    var navAnimToken by remember { mutableIntStateOf(0) }
    val swipeDensity = LocalDensity.current

    val homeNavState = HomeNavState(
        tab = selectedTrayTab,
        settingsCard = if (selectedTrayTab == 3) activeSettingsCard else null,
        profilePreferred = (selectedTrayTab == 2 && showPreferredSetupInProfile),
        profileManage = (selectedTrayTab == 2 && showManageProfileInProfile)
    )
    val isInsideSubPageNow = homeNavState.isSubPage

    val commitNavStateImmediate: (HomeNavState) -> Unit = { target ->
        selectedTrayTab = target.tab
        activeSettingsCard = if (target.tab == 3) target.settingsCard else null
        showPreferredSetupInProfile = (target.tab == 2 && target.profilePreferred)
        showManageProfileInProfile = (target.tab == 2 && target.profileManage)
    }

    // Instant zero-animation tab switch used when tapping tabs directly on the tray (eliminates dual-page lag)
    val switchNavStateImmediate: (HomeNavState) -> Unit = { target ->
        if (isNavAnimating) {
            navAnimToken++
            activeNavAnimJob?.cancel()
            activeNavAnimJob = null
        }
        pendingCommittedTab = null
        isBodySwipeControllingTray = false
        previewNavState = null
        navTransitionMode = NavTransitionMode.NONE
        rubberBandOffsetPx = 0f
        isNavAnimating = false
        commitNavStateImmediate(target)
        overscrollScope.launch {
            navProgress.snapTo(0f)
            mainScrollState.scrollTo(0)
        }
    }

    val animateToNavState: (HomeNavState) -> Unit = { target ->
        // If a previous tab transition is still finishing (rapid tap/hold-swipe), settle it cleanly first
        if (isNavAnimating) {
            val prevTarget = previewNavState
            navAnimToken++
            activeNavAnimJob?.cancel()
            activeNavAnimJob = null
            if (prevTarget != null && pendingCommittedTab != null) {
                commitNavStateImmediate(prevTarget)
            }
            isBodySwipeControllingTray = false
            previewNavState = null
            navTransitionMode = NavTransitionMode.NONE
            rubberBandOffsetPx = 0f
            isNavAnimating = false
        }
        val cur = HomeNavState(
            tab = selectedTrayTab,
            settingsCard = if (selectedTrayTab == 3) activeSettingsCard else null,
            profilePreferred = (selectedTrayTab == 2 && showPreferredSetupInProfile),
            profileManage = (selectedTrayTab == 2 && showManageProfileInProfile)
        )
        if (target != cur) {
            if (reduceAnimations) {
                pendingCommittedTab = null
                commitNavStateImmediate(target)
                overscrollScope.launch { mainScrollState.scrollTo(0) }
            } else {
                val mode = when {
                    target.tab == cur.tab && !cur.isSubPage && target.isSubPage -> NavTransitionMode.SUBPAGE_PUSH
                    target.tab == cur.tab && cur.isSubPage && !target.isSubPage -> NavTransitionMode.SUBPAGE_POP
                    target.tab > cur.tab -> NavTransitionMode.PAGER_NEXT
                    else -> NavTransitionMode.PAGER_PREV
                }
                val myToken = ++navAnimToken
                // Immediately lock bottom tray & top header to the committed tab so hold-swipe never snaps back!
                pendingCommittedTab = target.tab
                isBodySwipeControllingTray = false
                isNavAnimating = true
                activeNavAnimJob = overscrollScope.launch {
                    try {
                        previewScrollState.scrollTo(0)
                        previewNavState = target
                        navTransitionMode = mode
                        navProgress.snapTo(0f)
                        navProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 215, easing = FastOutSlowInEasing)
                        )
                        if (navAnimToken == myToken) {
                            commitNavStateImmediate(target)
                            mainScrollState.scrollTo(0)
                        }
                    } finally {
                        if (navAnimToken == myToken) {
                            pendingCommittedTab = null
                            previewNavState = null
                            navTransitionMode = NavTransitionMode.NONE
                            navProgress.snapTo(0f)
                            rubberBandOffsetPx = 0f
                            isNavAnimating = false
                            activeNavAnimJob = null
                        }
                    }
                }
            }
        } else {
            pendingCommittedTab = null
        }
    }

    val isSwipeNavAllowed = !controller.isPlayingGame &&
        !controller.showOnlineMultiplayerModal &&
        !showAiPickerModal &&
        !controller.showAccountAuthModal &&
        !showProfileBannerModal &&
        !showAppLogoModal &&
        pendingAppUpdateRelease == null &&
        !showOpeningAnimation &&
        !showExitAppConfirmModal &&
        pendingDeleteEngineSpec == null &&
        pendingDownloadConsentEngineSpec == null &&
        !pendingDeleteBoard3D &&
        !isNavAnimating
    val latestSwipeNavAllowed by rememberUpdatedState(isSwipeNavAllowed)
    val latestHomeNavState by rememberUpdatedState(homeNavState)
    val latestCommitImmediate by rememberUpdatedState(commitNavStateImmediate)

    val appleEdgeSwipeBackModifier = Modifier
        .onSizeChanged { sz ->
            if (sz.width > 0) swipeBackScreenWidthPx = sz.width.toFloat()
        }
        .pointerInput(Unit) {
            val slopPx = with(swipeDensity) { 11.dp.toPx() }
            val fastFlingMinDragPx = with(swipeDensity) { 30.dp.toPx() }
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!latestSwipeNavAllowed) return@awaitEachGesture

                val startNav = latestHomeNavState
                val startedInSubPage = startNav.isSubPage

                var trackingHorizontal = false
                var totalDx = 0f
                var totalDy = 0f
                var lastDeltaX = 0f
                var crossedHaptic = false
                var activeTarget: HomeNavState? = null
                var activeMode = NavTransitionMode.NONE

                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break

                    if (!trackingHorizontal && change.isConsumed) {
                        break
                    }

                    val dx = change.position.x - change.previousPosition.x
                    val dy = change.position.y - change.previousPosition.y
                    totalDx += dx
                    totalDy += dy

                    if (!trackingHorizontal) {
                        if (abs(totalDy) > slopPx && abs(totalDy) > abs(totalDx)) {
                            break
                        }
                        if (abs(totalDx) > slopPx && abs(totalDx) > abs(totalDy) * 1.15f) {
                            if (startedInSubPage && totalDx < 0f) {
                                break
                            }
                            trackingHorizontal = true
                            isBodySwipeControllingTray = !startedInSubPage
                            overscrollScope.launch { previewScrollState.scrollTo(0) }
                        }
                    }

                    if (trackingHorizontal) {
                        change.consume()
                        lastDeltaX = dx
                        val width = swipeBackScreenWidthPx.coerceAtLeast(1f)

                        if (startedInSubPage) {
                            val clampedDx = totalDx.coerceAtLeast(0f)
                            val p = (clampedDx / width).coerceIn(0f, 1f)
                            activeMode = NavTransitionMode.SUBPAGE_POP
                            activeTarget = HomeNavState(startNav.tab, null, false)
                            navTransitionMode = activeMode
                            previewNavState = activeTarget
                            rubberBandOffsetPx = 0f

                            val nowCrossed = p >= 0.22f
                            if (nowCrossed && !crossedHaptic) {
                                crossedHaptic = true
                                settingsManager.vibrate(10)
                            } else if (!nowCrossed) {
                                crossedHaptic = false
                            }
                            overscrollScope.launch { navProgress.snapTo(p) }
                        } else {
                            if (totalDx < -0.5f) {
                                if (startNav.tab < 3) {
                                    val p = (-totalDx / width).coerceIn(0f, 1f)
                                    activeMode = NavTransitionMode.PAGER_NEXT
                                    activeTarget = HomeNavState(startNav.tab + 1, null, false)
                                    navTransitionMode = activeMode
                                    previewNavState = activeTarget
                                    rubberBandOffsetPx = 0f

                                    val nowCrossed = p >= 0.20f
                                    if (nowCrossed && !crossedHaptic) {
                                        crossedHaptic = true
                                        settingsManager.vibrate(10)
                                    } else if (!nowCrossed) {
                                        crossedHaptic = false
                                    }
                                    overscrollScope.launch { navProgress.snapTo(p) }
                                } else {
                                    activeMode = NavTransitionMode.NONE
                                    activeTarget = null
                                    navTransitionMode = NavTransitionMode.NONE
                                    previewNavState = null
                                    rubberBandOffsetPx = (totalDx * 0.16f).coerceAtLeast(-width * 0.10f)
                                    overscrollScope.launch { navProgress.snapTo(0f) }
                                }
                            } else if (totalDx > 0.5f) {
                                if (startNav.tab > 0) {
                                    val p = (totalDx / width).coerceIn(0f, 1f)
                                    activeMode = NavTransitionMode.PAGER_PREV
                                    activeTarget = HomeNavState(startNav.tab - 1, null, false)
                                    navTransitionMode = activeMode
                                    previewNavState = activeTarget
                                    rubberBandOffsetPx = 0f

                                    val nowCrossed = p >= 0.20f
                                    if (nowCrossed && !crossedHaptic) {
                                        crossedHaptic = true
                                        settingsManager.vibrate(10)
                                    } else if (!nowCrossed) {
                                        crossedHaptic = false
                                    }
                                    overscrollScope.launch { navProgress.snapTo(p) }
                                } else {
                                    activeMode = NavTransitionMode.NONE
                                    activeTarget = null
                                    navTransitionMode = NavTransitionMode.NONE
                                    previewNavState = null
                                    rubberBandOffsetPx = (totalDx * 0.16f).coerceAtMost(width * 0.10f)
                                    overscrollScope.launch { navProgress.snapTo(0f) }
                                }
                            }
                        }
                    }
                }

                if (trackingHorizontal) {
                    val targetToCommit = activeTarget
                    val curP = navProgress.value
                    if (targetToCommit != null && activeMode != NavTransitionMode.NONE) {
                        val threshold = if (startedInSubPage) 0.22f else 0.20f
                        val fastFlick = when (activeMode) {
                            NavTransitionMode.SUBPAGE_POP, NavTransitionMode.PAGER_PREV ->
                                lastDeltaX > 9f && totalDx >= fastFlingMinDragPx
                            NavTransitionMode.PAGER_NEXT ->
                                lastDeltaX < -9f && totalDx <= -fastFlingMinDragPx
                            else -> false
                        }
                        val shouldCommit = curP >= threshold || (fastFlick && curP >= 0.05f)
                        val myToken = ++navAnimToken
                        isNavAnimating = true
                        activeNavAnimJob = overscrollScope.launch {
                            try {
                                if (shouldCommit) {
                                    settingsManager.playClickSound()
                                    pendingCommittedTab = targetToCommit.tab
                                    val remMs = ((1f - curP) * 230f).roundToInt().coerceIn(85, 230)
                                    navProgress.animateTo(
                                        targetValue = 1f,
                                        animationSpec = tween(durationMillis = remMs, easing = FastOutSlowInEasing)
                                    )
                                    if (navAnimToken == myToken) {
                                        latestCommitImmediate(targetToCommit)
                                        isBodySwipeControllingTray = false
                                        pendingCommittedTab = null
                                        previewNavState = null
                                        navTransitionMode = NavTransitionMode.NONE
                                        navProgress.snapTo(0f)
                                        mainScrollState.scrollTo(0)
                                    }
                                } else {
                                    val backMs = (curP * 210f).roundToInt().coerceIn(80, 200)
                                    navProgress.animateTo(
                                        targetValue = 0f,
                                        animationSpec = tween(durationMillis = backMs, easing = FastOutSlowInEasing)
                                    )
                                }
                            } finally {
                                if (navAnimToken == myToken) {
                                    isBodySwipeControllingTray = false
                                    pendingCommittedTab = null
                                    previewNavState = null
                                    navTransitionMode = NavTransitionMode.NONE
                                    navProgress.snapTo(0f)
                                    rubberBandOffsetPx = 0f
                                    isNavAnimating = false
                                    activeNavAnimJob = null
                                }
                            }
                        }
                    } else {
                        isBodySwipeControllingTray = false
                        rubberBandOffsetPx = 0f
                        previewNavState = null
                        navTransitionMode = NavTransitionMode.NONE
                    }
                }
            }
        }
    // Override device Back step to animate smoothly using the same dual-layer transition
    controller.onConsumeDeviceBackStep = {
        when {
            showExitAppConfirmModal -> {
                settingsManager.playClickSound()
                showExitAppConfirmModal = false
                true
            }
            controller.waitingChallengeOpponent != null -> {
                settingsManager.playClickSound()
                controller.onCancelWaitingLichessChallenge()
                true
            }
            controller.challengeSetupTargetUsername != null -> {
                settingsManager.playClickSound()
                controller.challengeSetupTargetUsername = null
                true
            }
            controller.gameOverMessage != null -> {
                settingsManager.playClickSound()
                controller.gameOverMessage = null
                true
            }
            selectedAchievementMedal != null -> {
                settingsManager.playClickSound()
                selectedAchievementMedal = null
                true
            }
            controller.showOnlineMultiplayerModal && !controller.isPlayingGame -> {
                settingsManager.playClickSound()
                controller.onCancelLichessSearch()
                controller.showOnlineMultiplayerModal = false
                true
            }
            controller.showAccountAuthModal && !controller.isPlayingGame -> {
                settingsManager.playClickSound()
                controller.showAccountAuthModal = false
                true
            }
            showProfileBannerModal && !controller.isPlayingGame -> {
                settingsManager.playClickSound()
                showProfileBannerModal = false
                true
            }
            showAppLogoModal && !controller.isPlayingGame -> {
                settingsManager.playClickSound()
                showAppLogoModal = false
                true
            }
            pendingAppUpdateRelease != null -> {
                settingsManager.playClickSound()
                ChesseraUpdateManager.cancelActiveDownload()
                pendingAppUpdateRelease = null
                true
            }
            pendingDownloadConsentEngineSpec != null -> {
                settingsManager.playClickSound()
                pendingDownloadConsentEngineSpec = null
                true
            }
            showAiPickerModal && !controller.isPlayingGame -> {
                settingsManager.playClickSound()
                if (isAiEngineDropdownExpanded) {
                    isAiEngineDropdownExpanded = false
                } else {
                    showAiPickerModal = false
                }
                true
            }
            controller.isPlayingGame -> {
                settingsManager.playClickSound()
                val isMidGame = !game.isGameOver &&
                    !controller.isPostGameReviewMode &&
                    game.moveAnalysisLog.isNotEmpty()
                if (isMidGame) {
                    showLeaveMidGameModal = true
                } else {
                    if (settingsManager.isAutoSaveEnabled && !game.isGameOver) {
                        settingsManager.saveGame(game)
                    }
                    controller.onReturnHome()
                }
                true
            }
            selectedTrayTab == 3 && activeSettingsCard != null -> {
                animateToNavState(HomeNavState(3, null, false))
                true
            }
            selectedTrayTab == 2 && (showPreferredSetupInProfile || showManageProfileInProfile) -> {
                animateToNavState(HomeNavState(2, null, false, false))
                true
            }
            selectedTrayTab != 0 -> {
                animateToNavState(HomeNavState(0, null, false))
                true
            }
            else -> {
                settingsManager.playClickSound()
                showExitAppConfirmModal = true
                true
            }
        }
    }

    val displaySelectedTab = pendingCommittedTab ?: selectedTrayTab
    // Deferred provider read ONLY inside graphicsLayer / draw scope so root app never recomposes per frame!
    val liveTabSwipeFractionProvider: () -> Float? = {
        if (isBodySwipeControllingTray) {
            val targetTab = previewNavState?.tab
            if (targetTab != null && (navTransitionMode == NavTransitionMode.PAGER_NEXT || navTransitionMode == NavTransitionMode.PAGER_PREV)) {
                val fromF = homeNavState.tab.toFloat()
                val toF = targetTab.toFloat()
                (fromF + (toF - fromF) * navProgress.value).coerceIn(0f, 3f)
            } else {
                null
            }
        } else {
            null
        }
    }

    val appleOverscrollConnection = remember(lowProcessorAmoledMode, reduceAnimations) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (lowProcessorAmoledMode || reduceAnimations) return Offset.Zero
                // Unwind rubber-band pull when dragging back up
                if (available.y < 0f && topPlatePullPx.value > 0f) {
                    val consumedY = maxOf(available.y, -topPlatePullPx.value)
                    overscrollScope.launch {
                        topPlatePullPx.snapTo((topPlatePullPx.value + consumedY).coerceAtLeast(0f))
                    }
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (lowProcessorAmoledMode || reduceAnimations) return Offset.Zero
                if (source == NestedScrollSource.UserInput && available.y > 0f && mainScrollState.value == 0) {
                    // Authentic Apple rubber-band damping curve
                    val current = topPlatePullPx.value
                    val resistance = 1f / (1f + current / 140f)
                    val next = (current + available.y * 0.55f * resistance).coerceIn(0f, 150f)
                    overscrollScope.launch {
                        topPlatePullPx.snapTo(next)
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (topPlatePullPx.value > 0.5f) {
                    overscrollScope.launch {
                        topPlatePullPx.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                }
                return Velocity.Zero
            }
        }
    }

    @Composable
    fun RenderSingleNavPage(
        nav: HomeNavState,
        pageScrollState: ScrollState,
        isLowProcessor: Boolean,
        enableOverscrollPull: Boolean,
        modifier: Modifier = Modifier
    ) {
        val screenWidthDp = LocalConfiguration.current.screenWidthDp
        val horizontalSidePad = if (screenWidthDp >= 600) {
            ((screenWidthDp - 640) / 2).coerceAtLeast(24).dp
        } else if (isLowProcessor) {
            16.dp
        } else {
            18.dp
        }
        Column(
            modifier = modifier
                .fillMaxSize()
                .imePadding()
                .then(
                    if (enableOverscrollPull && !isLowProcessor) {
                        Modifier
                            .nestedScroll(appleOverscrollConnection)
                            .pointerInput(isLowProcessor, reduceAnimations) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Final)
                                        if (event.changes.none { it.pressed } && topPlatePullPx.value > 0.5f) {
                                            overscrollScope.launch {
                                                topPlatePullPx.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                        stiffness = Spring.StiffnessMediumLow
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                    } else {
                        Modifier
                    }
                )
                .verticalScroll(pageScrollState)
                .graphicsLayer {
                    if (enableOverscrollPull && !isLowProcessor && !reduceAnimations) {
                        translationY = topPlatePullPx.value * 0.42f
                    }
                }
                .then(
                    if (isLowProcessor) {
                        Modifier.padding(
                            start = horizontalSidePad,
                            end = horizontalSidePad,
                            top = 14.dp,
                            bottom = if (nav.isSubPage) navBarBottomPadding + 20.dp else if (minimalSwipeableTray) navBarBottomPadding + 104.dp else 14.dp
                        )
                    } else {
                        Modifier.padding(
                            start = horizontalSidePad,
                            end = horizontalSidePad,
                            top = statusBarTopPadding + 84.dp,
                            bottom = navBarBottomPadding + if (nav.isSubPage) 28.dp else 116.dp
                        )
                    }
                )
        ) {
            when (nav.tab) {
                0 -> PlayTabContent(
                    backdrop = backdrop,
                    settingsManager = settingsManager,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    aiDifficulty = aiDifficulty,
                    selectedEngineId = selectedEngineId,
                    engineCatalogVersion = controller.engineCatalogVersion,
                    hasSavedGame = settingsManager.hasSavedGame(),
                    savedGameSummary = settingsManager.savedGameSummary,
                    onOpenAiPicker = {
                        settingsManager.playClickSound()
                        showAiPickerModal = true
                    },
                    onOpenOnlineMultiplayer = {
                        settingsManager.playClickSound()
                        controller.multiplayerInitialTab = 0
                        controller.showOnlineMultiplayerModal = true
                    },
                    onStartQuickVsBot = { controller.onStartMode("standard") },
                    onStartPassAndPlay = { controller.onStartMode("pass_and_play") },
                    onStartFreestyle = { controller.onStartMode("freestyle") },
                    onResumeSavedMatch = { controller.onResumeMatch() }
                )

                1 -> HistoryTabContent(
                    backdrop = backdrop,
                    settingsManager = settingsManager,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    trigger = trigger,
                    localHistoryGames = controller.localHistoryGames,
                    onLoadLocalHistoryGame = { id -> controller.onLoadLocalHistoryGame(id) },
                    onDeleteLocalHistoryGame = { id -> controller.onDeleteLocalHistoryGame(id) },
                    onLoadHistoryState = { serialized ->
                        controller.onLoadHistoryMatch(serialized)
                    },
                    onAnalyzePreviousGame = {
                        controller.onOpenPreviousGameReviewOnBoard()
                    },
                    onClearHistory = {
                        settingsManager.clearMatchHistory()
                        controller.onClearLocalHistory()
                        controller.refreshTrigger++
                    }
                )

                2 -> ProfileTabContent(
                    backdrop = backdrop,
                    settingsManager = settingsManager,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    trigger = trigger,
                    lowProcessorAmoledMode = isLowProcessor,
                    nothingLightMode = nothingLightMode,
                    woodStyle = woodStyle,
                    pieceStyle = pieceStyle,
                    bannerBgId = profileBannerBg,
                    bannerPieceId = profileBannerPiece,
                    bannerPieceWhite = profileBannerPieceWhite,
                    bannerPieceStyle = profileBannerPieceStyle,
                    onOpenBannerCustomizer = {
                        settingsManager.playClickSound()
                        showProfileBannerModal = true
                    },
                    aiDifficulty = aiDifficulty,
                    selectedEngineId = selectedEngineId,
                    showPreferredSetup = nav.profilePreferred,
                    showManageProfile = nav.profileManage,
                    localProfile = localProfileSnapshot,
                    isLichessLinked = isLichessLinked,
                    isMissingChallengeScope = controller.isMissingLichessChallengeScope,
                    lichessAccount = lichessAccountSummary,
                    lichessStatusMessage = controller.lichessAuthStatusMessage,
                    isAuthBusy = controller.isLichessAuthBusy,
                    onOpenManageProfile = {
                        animateToNavState(HomeNavState(2, null, profilePreferred = false, profileManage = true))
                    },
                    onShowManageProfileChanged = { show ->
                        animateToNavState(HomeNavState(2, null, profilePreferred = false, profileManage = show))
                    },
                    onOpenPlayLichess = {
                        settingsManager.playClickSound()
                        controller.multiplayerInitialTab = 1
                        controller.showOnlineMultiplayerModal = true
                    },
                    onSaveLocalProfile = { name, colorArgb, boardMode ->
                        controller.onSaveLocalProfile(name, colorArgb, boardMode)
                    },
                    onLoginWithLichess = { controller.onLaunchLichessLogin() },
                    onRefreshLichessAccount = { controller.onRefreshLichessProfile() },
                    onDisconnectLichess = { controller.onDisconnectLichess() },
                    onShowPreferredSetupChanged = { show ->
                        animateToNavState(HomeNavState(2, null, profilePreferred = show, profileManage = false))
                    },
                    onOpenEnginePicker = {
                        settingsManager.playClickSound()
                        showAiPickerModal = true
                    },
                    onWoodChanged = {
                        woodStyle = it
                        settingsManager.woodStyle = it
                        chessBoardView.invalidate()
                    },
                    onPieceStyleChanged = {
                        pieceStyle = it
                        settingsManager.pieceStyle = it
                        chessBoardView.invalidate()
                    },
                    onNothingLightModeChanged = { light ->
                        nothingLightMode = light
                        settingsManager.isNothingLightMode = light
                        chessBoardView.invalidate()
                    },
                    onDifficultyChanged = {
                        aiDifficulty = it
                        settingsManager.aiDifficulty = it
                    },
                    onQuickStartMatch = { controller.onStartMode("standard") },
                    onSelectAchievementMedal = { medal -> selectedAchievementMedal = medal }
                )

                3 -> SettingsTabContent(
                    backdrop = backdrop,
                    settingsManager = settingsManager,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    trigger = trigger,
                    activeSettingsCard = nav.settingsCard,
                    onActiveSettingsCardChanged = { cardId ->
                        animateToNavState(HomeNavState(3, cardId, false))
                    },
                    localProfile = localProfileSnapshot,
                    isLichessLinked = isLichessLinked,
                    lichessAccount = lichessAccountSummary,
                    onOpenAccountAuth = {
                        settingsManager.playClickSound()
                        controller.showAccountAuthModal = true
                    },
                    lowProcessorAmoledMode = isLowProcessor,
                    nothingLightMode = nothingLightMode,
                    reduceAnimations = reduceAnimations,
                    reduceGlassEffect = reduceGlassEffect,
                    pauseAmbientLighting = pauseAmbientLighting,
                    useBitChordTabTray = useBitChordTabTray,
                    onUseBitChordTabTrayChanged = { enabled ->
                        useBitChordTabTray = enabled
                        settingsManager.isUseBitChordTabTray = enabled
                    },
                    minimalSwipeableTray = minimalSwipeableTray,
                    onMinimalSwipeableTrayChanged = { enabled ->
                        minimalSwipeableTray = enabled
                        settingsManager.isMinimalSwipeableTray = enabled
                    },
                    appearanceMode = appearanceMode,
                    fontStyle = fontStyle,
                    woodStyle = woodStyle,
                    pieceStyle = pieceStyle,
                    aiDifficulty = aiDifficulty,
                    selectedEngineId = selectedEngineId,
                    downloadingEngineId = controller.downloadingEngineId,
                    isDownloadConnecting = controller.isEngineDownloadConnecting,
                    downloadProgressText = controller.engineDownloadProgressText,
                    downloadProgressFraction = controller.engineDownloadProgressFraction,
                    pausedDownloadEngineId = controller.pausedDownloadEngineId,
                    pausedDownloadProgressText = controller.pausedDownloadProgressText,
                    pausedDownloadProgressFraction = controller.pausedDownloadProgressFraction,
                    engineCatalogVersion = controller.engineCatalogVersion,
                    onDownloadEngine = { engId ->
                        val spec = EngineDownloader.findEngineById(engId)
                        if (!spec.isBuiltIn &&
                            !EngineDownloader.isEngineInstalled(authContext, spec) &&
                            controller.pausedDownloadEngineId != engId
                        ) {
                            pendingDownloadConsentEngineSpec = spec
                        } else {
                            controller.onDownloadChessEngine(engId)
                        }
                    },
                    onPauseEngine = { engId -> controller.onPauseChessEngine(engId) },
                    onRequestDeleteEngine = { spec -> pendingDeleteEngineSpec = spec },
                    isBoard3DInstalled = controller.isBoard3DInstalled,
                    isDownloadingBoard3D = controller.isDownloadingBoard3D,
                    isBoard3DConnecting = controller.isBoard3DConnecting,
                    board3DProgressText = controller.board3DDownloadProgressText,
                    board3DProgressFraction = controller.board3DDownloadProgressFraction,
                    isBoard3DPaused = controller.isBoard3DDownloadPaused,
                    board3DPausedProgressText = controller.board3DPausedProgressText,
                    board3DPausedProgressFraction = controller.board3DPausedProgressFraction,
                    board3DError = controller.board3DDownloadError,
                    board3DVersion = controller.board3DVersion,
                    onDownloadBoard3D = { controller.onDownloadBoard3D() },
                    onPauseBoard3D = { controller.onPauseBoard3D() },
                    onRequestDeleteBoard3D = { pendingDeleteBoard3D = true },
                    onWoodenPieces3DChanged = { enabled ->
                        chessBoard3DView.setWoodenPieces(enabled)
                    },
                    onCameraLocked3DChanged = { locked ->
                        chessBoard3DView.setCameraLocked(locked)
                    },
                    onLowProcessorAmoledChanged = { enabled ->
                        lowProcessorAmoledMode = enabled
                        settingsManager.isLowProcessorAmoledMode = enabled
                        chessBoardView.invalidate()
                    },
                    onNothingLightModeChanged = { light ->
                        nothingLightMode = light
                        settingsManager.isNothingLightMode = light
                        chessBoardView.invalidate()
                    },
                    onReduceAnimationsChanged = { reduce ->
                        reduceAnimations = reduce
                        settingsManager.isReduceAnimations = reduce
                    },
                    onReduceGlassEffectChanged = { reduce ->
                        reduceGlassEffect = reduce
                        settingsManager.isReduceGlassEffect = reduce
                    },
                    onPauseAmbientLightingChanged = { pause ->
                        pauseAmbientLighting = pause
                        settingsManager.isPauseAmbientLighting = pause
                    },
                    onAppearanceChanged = {
                        appearanceMode = it
                        settingsManager.uiAppearanceMode = it
                    },
                    onFontChanged = {
                        fontStyle = it
                        settingsManager.appleFontStyle = it
                    },
                    onWoodChanged = {
                        woodStyle = it
                        settingsManager.woodStyle = it
                        chessBoardView.invalidate()
                    },
                    onPieceStyleChanged = {
                        pieceStyle = it
                        settingsManager.pieceStyle = it
                        chessBoardView.invalidate()
                    },
                    onDifficultyChanged = {
                        aiDifficulty = it
                        settingsManager.aiDifficulty = it
                    },
                    logoBgId = effectiveLogoBg,
                    logoPieceId = effectiveLogoPiece,
                    logoPieceWhite = effectiveLogoPieceWhite,
                    logoPieceStyle = effectiveLogoPieceStyle,
                    onOpenLogoCustomizer = {
                        showAppLogoModal = true
                    },
                    onReplayIntro = {
                        showAppLogoModal = false
                        showOpeningAnimation = true
                    },
                    onUpdateAvailableFound = { release ->
                        pendingAppUpdateRelease = release
                    },
                    onSettingsImported = {
                        controller.localProfileSnapshot = LocalProfileManager(chessBoardView.context).getSnapshot()
                        chessBoardView.invalidate()
                        chessBoard3DView.setWoodenPieces(settingsManager.isWoodenPieces3D)
                        chessBoard3DView.setCameraLocked(settingsManager.isBoard3DLockCamera)
                        controller.refreshTrigger++
                    }
                )
            }
            if (isLowProcessor) {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    @Composable
    fun RenderDualLayerNavViewport(
        isLowProcessor: Boolean,
        modifier: Modifier = Modifier
    ) {
        val targetPreview = previewNavState
        val mode = navTransitionMode
        val widthPx = swipeBackScreenWidthPx.coerceAtLeast(1f)
        val allowSmallBlur = !isLowProcessor && !reduceAnimations && !reduceGlassEffect && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

        // Pre-cached 3-step GPU BlurEffects (zero per-frame RenderEffect allocation & zero recomposition!)
        val cachedBlurSteps = remember(swipeDensity, allowSmallBlur) {
            if (allowSmallBlur) {
                val r1 = with(swipeDensity) { 1.4.dp.toPx() }
                val r2 = with(swipeDensity) { 2.8.dp.toPx() }
                val r3 = with(swipeDensity) { 4.2.dp.toPx() }
                arrayOf(
                    BlurEffect(r1, r1, TileMode.Decal),
                    BlurEffect(r2, r2, TileMode.Decal),
                    BlurEffect(r3, r3, TileMode.Decal)
                )
            } else {
                emptyArray()
            }
        }
        val pickCachedBlur: (Float) -> BlurEffect? = { strength ->
            if (cachedBlurSteps.isEmpty() || strength <= 0.14f) {
                null
            } else if (strength <= 0.42f) {
                cachedBlurSteps[0]
            } else if (strength <= 0.72f) {
                cachedBlurSteps[1]
            } else {
                cachedBlurSteps[2]
            }
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(0.dp))
                .then(appleEdgeSwipeBackModifier)
        ) {
            if (targetPreview == null || mode == NavTransitionMode.NONE) {
                key(homeNavState) {
                    RenderSingleNavPage(
                        nav = homeNavState,
                        pageScrollState = mainScrollState,
                        isLowProcessor = isLowProcessor,
                        enableOverscrollPull = true,
                        modifier = Modifier.graphicsLayer {
                            val rb = rubberBandOffsetPx
                            if (abs(rb) > 0.5f) {
                                translationX = rb
                            }
                        }
                    )
                }
            } else {
                when (mode) {
                    NavTransitionMode.PAGER_NEXT, NavTransitionMode.PAGER_PREV -> {
                        val dirSign = if (mode == NavTransitionMode.PAGER_NEXT) 1f else -1f

                        // Outgoing current tab (sharp, moves purely on GPU graphicsLayer — zero recompositions!)
                        key(homeNavState) {
                            RenderSingleNavPage(
                                nav = homeNavState,
                                pageScrollState = mainScrollState,
                                isLowProcessor = isLowProcessor,
                                enableOverscrollPull = false,
                                modifier = Modifier.graphicsLayer {
                                    val p = navProgress.value.coerceIn(0f, 1f)
                                    translationX = -dirSign * p * widthPx
                                }
                            )
                        }

                        // Incoming neighbor tab right beside it (crisp Instagram-style slide, zero blur!)
                        key(targetPreview) {
                            RenderSingleNavPage(
                                nav = targetPreview,
                                pageScrollState = previewScrollState,
                                isLowProcessor = isLowProcessor,
                                enableOverscrollPull = false,
                                modifier = Modifier.graphicsLayer {
                                    val p = navProgress.value.coerceIn(0f, 1f)
                                    translationX = dirSign * (1f - p) * widthPx
                                }
                            )
                        }
                    }

                    NavTransitionMode.SUBPAGE_POP -> {
                        // Bottom Layer: Parent Settings / Profile clipped cleanly to [0 .. topX] so it peeks ONLY on the left
                        // while the real Layer 1 Wooden 3D Table stays 100% continuous behind the transparent sub-page (zero black backing!)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawWithContent {
                                    val clipRight = (navProgress.value.coerceIn(0f, 1f) * widthPx)
                                        .coerceIn(0f, size.width)
                                    if (clipRight > 0.5f) {
                                        clipRect(left = 0f, top = 0f, right = clipRight, bottom = size.height) {
                                            this@drawWithContent.drawContent()
                                        }
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val p = navProgress.value.coerceIn(0f, 1f)
                                        translationX = -widthPx * 0.28f * (1f - p)
                                        renderEffect = pickCachedBlur(1f - p)
                                    }
                            ) {
                                key(targetPreview) {
                                    RenderSingleNavPage(
                                        nav = targetPreview,
                                        pageScrollState = previewScrollState,
                                        isLowProcessor = isLowProcessor,
                                        enableOverscrollPull = false
                                    )
                                }
                            }
                        }

                        // Subtle edge separation strip immediately to the left of the sliding sub-page
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(14.dp)
                                .graphicsLayer {
                                    val p = navProgress.value.coerceIn(0f, 1f)
                                    translationX = p * widthPx - size.width
                                    alpha = (1f - p * 0.70f).coerceIn(0f, 1f)
                                }
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.22f))
                                    )
                                )
                        )

                        // Top Layer: Current inner sub-page sliding right 1:1 over the real background (ZERO dark/black backing!)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val p = navProgress.value.coerceIn(0f, 1f)
                                    translationX = p * widthPx
                                }
                        ) {
                            key(homeNavState) {
                                RenderSingleNavPage(
                                    nav = homeNavState,
                                    pageScrollState = mainScrollState,
                                    isLowProcessor = isLowProcessor,
                                    enableOverscrollPull = false
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(1.dp)
                                    .align(Alignment.CenterStart)
                                    .background(Color.White.copy(alpha = 0.14f))
                            )
                        }
                    }

                    NavTransitionMode.SUBPAGE_PUSH -> {
                        // Bottom Layer: Parent Settings / Profile shifting left and clipped cleanly to [0 .. topX]
                        // so zero black box is needed behind the incoming sub-page!
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawWithContent {
                                    val clipRight = ((1f - navProgress.value.coerceIn(0f, 1f)) * widthPx)
                                        .coerceIn(0f, size.width)
                                    if (clipRight > 0.5f) {
                                        clipRect(left = 0f, top = 0f, right = clipRight, bottom = size.height) {
                                            this@drawWithContent.drawContent()
                                        }
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val p = navProgress.value.coerceIn(0f, 1f)
                                        translationX = -widthPx * 0.28f * p
                                    }
                            ) {
                                key(homeNavState) {
                                    RenderSingleNavPage(
                                        nav = homeNavState,
                                        pageScrollState = mainScrollState,
                                        isLowProcessor = isLowProcessor,
                                        enableOverscrollPull = false
                                    )
                                }
                            }
                        }

                        // Subtle edge separation strip along incoming sub-page's left edge
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(14.dp)
                                .graphicsLayer {
                                    val p = navProgress.value.coerceIn(0f, 1f)
                                    translationX = (1f - p) * widthPx - size.width
                                    alpha = (1f - p * 0.55f).coerceIn(0f, 1f)
                                }
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.22f))
                                    )
                                )
                        )

                        // Top Layer: New sub-page gliding in cleanly over the real Wooden 3D Table (ZERO black backing!)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val p = navProgress.value.coerceIn(0f, 1f)
                                    translationX = (1f - p) * widthPx
                                    renderEffect = pickCachedBlur(1f - p)
                                }
                        ) {
                            key(targetPreview) {
                                RenderSingleNavPage(
                                    nav = targetPreview,
                                    pageScrollState = previewScrollState,
                                    isLowProcessor = isLowProcessor,
                                    enableOverscrollPull = false
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(1.dp)
                                    .align(Alignment.CenterStart)
                                    .background(Color.White.copy(alpha = 0.14f))
                            )
                        }
                    }

                    else -> Unit
                }
            }
        }
    }

    val triggerAnimatedBoardModeSwitch: (Boolean) -> Unit = { target3D ->
        if (!isBoardSwitching) {
            val packReady = !target3D || Board3DDownloader.isInstalled(transitionCtx)
            if (!packReady || lowProcessorAmoledMode || reduceAnimations) {
                controller.onToggleBoard3D(target3D)
            } else {
                isBoardSwitching = true
                boardSwitchTarget3D = target3D
                overscrollScope.launch {
                    try {
                        boardSwitchVeil.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 175, easing = FastOutLinearInEasing)
                        )
                        controller.onToggleBoard3D(target3D)
                        delay(135L)
                        boardSwitchVeil.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                        )
                    } finally {
                        boardSwitchVeil.snapTo(0f)
                        isBoardSwitching = false
                    }
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalLowProcessorAmoledMode provides lowProcessorAmoledMode,
        LocalNothingLightMode provides nothingLightMode,
        LocalReduceAnimations provides reduceAnimations,
        LocalReduceGlassEffect provides reduceGlassEffect
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val captureBackdrop = !lowProcessorAmoledMode && !reduceGlassEffect && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            val captureChromeBackdrop = (!lowProcessorAmoledMode || minimalSwipeableTray) && !reduceGlassEffect && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            // =================================================================
            // CAPTURE GROUP FOR FLOATING TOP HEADING, BOTTOM TRAY & MODALS
            // Captures BOTH Layer 1 (3D Wooden Table) AND Layer 2 (Scrollable Cards)
            // =================================================================
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (captureChromeBackdrop) Modifier.layerBackdrop(chromeBackdrop) else Modifier)
            ) {
                // =================================================================
                // LAYER 1: CAPTURED BACKDROP LAYER (3D Wooden Table OR Nothing Minimal Dark/Light)
                // =================================================================
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (captureBackdrop) Modifier.layerBackdrop(backdrop) else Modifier)
                ) {
                if (lowProcessorAmoledMode) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(if (nothingLightMode) Color(0xFFF2F2F5) else Color.Black)
                    )
                } else {
                    Wooden3DTableBackground(
                        woodStyle = woodStyle,
                        appearanceMode = appearanceMode,
                        selectedTab = selectedTrayTab,
                        reduceAnimations = reduceAnimations,
                        scrollOffsetPxProvider = { mainScrollState.value.toFloat() },
                        pauseAmbient = pauseAmbientLighting || reduceAnimations || isNavAnimating || isTrayHoldSwiping
                    )
                }

                // When playing or reviewing a match, place the ChessBoardView (2D) & ChessBoard3DView (3D) in the same container slot
                if (controller.isPlayingGame) {
                    val show3DBoard = controller.is3DBoardMode
                    val boardHorizontalPad = when {
                        show3DBoard -> 0.dp
                        controller.isPostGameReviewMode -> 10.dp
                        else -> 12.dp
                    }
                    val boardVerticalPad = when {
                        show3DBoard -> 0.dp
                        controller.isPostGameReviewMode -> 136.dp
                        else -> 96.dp
                    }
                    val veil = boardSwitchVeil.value
                    val switchTilt = if (boardSwitchTarget3D) 13f * veil else -10f * veil
                    val switchScale = 1f - 0.065f * veil
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = boardHorizontalPad, vertical = boardVerticalPad)
                            .graphicsLayer {
                                scaleX = switchScale
                                scaleY = switchScale
                                rotationX = switchTilt
                                alpha = (1f - veil * 0.72f).coerceIn(0.20f, 1f)
                                cameraDistance = 14f * density
                            }
                            .then(if (veil > 0.01f && !reduceGlassEffect) Modifier.blur((veil * 18f).dp) else Modifier),
                        contentAlignment = Alignment.Center
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                android.widget.FrameLayout(ctx).apply {
                                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                    clipChildren = false
                                    clipToPadding = false
                                    (chessBoardView.parent as? android.view.ViewGroup)?.removeView(chessBoardView)
                                    (chessBoard3DView.parent as? android.view.ViewGroup)?.removeView(chessBoard3DView)
                                    addView(
                                        chessBoardView,
                                        android.widget.FrameLayout.LayoutParams(
                                            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                            android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                                            android.view.Gravity.CENTER
                                        )
                                    )
                                    addView(
                                        chessBoard3DView,
                                        android.widget.FrameLayout.LayoutParams(
                                            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                            android.view.Gravity.CENTER
                                        )
                                    )
                                }
                            },
                            update = { _ ->
                                chessBoardView.visibility = if (show3DBoard) android.view.View.GONE else android.view.View.VISIBLE
                                chessBoard3DView.visibility = if (show3DBoard) android.view.View.VISIBLE else android.view.View.GONE
                                chessBoardView.setTouchLocked(isAnyGameplayModalOpen)
                                chessBoard3DView.setTouchLocked(isAnyGameplayModalOpen)
                                if (!show3DBoard) {
                                    chessBoardView.invalidate()
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // =================================================================
            // LAYER 2: EDGE-TO-EDGE SCROLLABLE CONTENT OR GAMEPLAY HUD (Zero-account offline-first)
            // =================================================================
            if (!controller.isPlayingGame) {
                run {
                    if (lowProcessorAmoledMode) {
                        // Nothing Minimal Mode: Strict non-overlapping layout (Top Header -> Dual-Layer Swipe Body -> Matte Footer Dock)
                        Column(modifier = Modifier.fillMaxSize()) {
                            FloatingTopLiquidGlassBar(
                                backdrop = backdrop,
                                selectedTab = displaySelectedTab,
                                lowProcessorAmoled = true,
                                accentColor = accentColor,
                                fontFamily = fontFamily,
                                topInset = statusBarTopPadding,
                                logoBgId = effectiveLogoBg,
                                logoPieceId = effectiveLogoPiece,
                                logoPieceWhite = effectiveLogoPieceWhite,
                                logoPieceStyle = effectiveLogoPieceStyle,
                                onLogoClick = {
                                    settingsManager.playClickSound()
                                    showAppLogoModal = true
                                }
                            )

                            RenderDualLayerNavViewport(
                                isLowProcessor = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )

                            // Opaque Static Minimal Footer Backing (only when Swipeable Glass Tray is turned OFF in Minimal Appearance)
                            val showStaticMinimalFooter = !minimalSwipeableTray && when (navTransitionMode) {
                                NavTransitionMode.SUBPAGE_POP -> true
                                NavTransitionMode.SUBPAGE_PUSH -> false
                                else -> !isInsideSubPageNow
                            }
                            if (showStaticMinimalFooter) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (nothingLightMode) Color(0xFFF2F2F5) else Color.Black)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(1.dp)
                                            .background(if (nothingLightMode) Color(0xFFDCDCE2) else Color(0xFF1E1E22))
                                    )
                                    FloatingBottomLiquidGlassTray(
                                        backdrop = backdrop,
                                        selectedTab = displaySelectedTab,
                                        accentColor = accentColor,
                                        fontFamily = fontFamily,
                                        bottomInset = navBarBottomPadding,
                                        externalSwipeFractionProvider = liveTabSwipeFractionProvider,
                                        isExternalSwipeActive = isBodySwipeControllingTray,
                                        onHoldSwipingChanged = { isTrayHoldSwiping = it },
                                        onHoverTick = { settingsManager.vibrate(12) },
                                        onTabCommittedOnRelease = { committedTabIdx, isQuickTap ->
                                            if (displaySelectedTab != committedTabIdx) {
                                                val target = HomeNavState(committedTabIdx, null, false)
                                                if (isQuickTap) {
                                                    switchNavStateImmediate(target)
                                                } else {
                                                    animateToNavState(target)
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        RenderDualLayerNavViewport(
                            isLowProcessor = false,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            } else {
                // GAMEPLAY & MOVE-BY-MOVE REVIEW FLOATING HUD (Fullscreen, Evaluation Bar, Move Strip, Review Controls)
                val localPlayerAvatarStyle = ProfileAvatarStyle(
                    bannerBgId = profileBannerBg,
                    bannerPieceId = profileBannerPiece,
                    bannerPieceWhite = profileBannerPieceWhite,
                    bannerPieceStyle = profileBannerPieceStyle
                )
                val localPlayerShortName = (if (game.isOnlineMultiplayerMode && isLichessLinked && !lichessAccountSummary?.username.isNullOrBlank()) {
                    lichessAccountSummary?.username
                } else {
                    localProfileSnapshot.displayName.takeIf { it.isNotBlank() } ?: settingsManager.playerName
                }).orEmpty().trim().take(12).ifBlank { "Player" }
                val activeBotShortName = remember(selectedEngineId) {
                    EngineDownloader.findEngineById(selectedEngineId)
                        .displayName
                        .split(" ")
                        .firstOrNull()
                        .orEmpty()
                        .take(10)
                        .ifBlank { "Bot" }
                }
                GameplayFloatingLiquidGlassHUD(
                    backdrop = backdrop,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    controller = controller,
                    game = game,
                    pieceStyle = pieceStyle,
                    playerAvatarStyle = localPlayerAvatarStyle,
                    playerDisplayName = localPlayerShortName,
                    botDisplayName = activeBotShortName,
                    isFreestyleMode = game.isFreestyleMode,
                    isPassAndPlayMode = game.isPassAndPlayMode,
                    onHomeClick = {
                        showPvpSettingsModal = false
                        val isMidGame = !game.isGameOver &&
                            !controller.isPostGameReviewMode &&
                            game.moveAnalysisLog.isNotEmpty()
                        if (isMidGame) {
                            settingsManager.playClickSound()
                            showLeaveMidGameModal = true
                        } else {
                            controller.onReturnHome()
                        }
                    },
                    onToggleBoard3DClick = { target3D -> triggerAnimatedBoardModeSwitch(target3D) },
                    onFreestyleGearClick = {
                        settingsManager.playClickSound()
                        showFreestyleSwitcherModal = true
                    },
                    onPvpSettingsClick = {
                        settingsManager.playClickSound()
                        showPvpSettingsModal = true
                    },
                    onOpponentProfileClick = {
                        settingsManager.playClickSound()
                        showOpponentProfilePopup = true
                    },
                    onUndoClick = {
                        if (controller.isLichessFairPlayLocked) {
                            controller.onUndoMove()
                        } else {
                            val isVsBotMatch = !game.isFreestyleMode && !game.isPassAndPlayMode && !game.isOnlineMultiplayerMode
                            val maxUnlocked = settingsManager.getMaxUnlockedLevel(selectedEngineId)
                            val wouldForfeitUnlock = isVsBotMatch &&
                                !game.isGameOver &&
                                !controller.isPostGameReviewMode &&
                                game.moveAnalysisLog.isNotEmpty() &&
                                !controller.hasUsedUndoInCurrentMatch &&
                                maxUnlocked < SoundAndSettingsManager.DIFFICULTY_COUNT &&
                                aiDifficulty >= maxUnlocked
                            if (wouldForfeitUnlock) {
                                settingsManager.playClickSound()
                                showFirstUndoWarningModal = true
                            } else {
                                controller.onUndoMove()
                            }
                        }
                    },
                    onSaveClick = { controller.onSaveMatch() },
                    onNewGameClick = {
                        if (!game.isGameOver && !controller.isPostGameReviewMode && game.moveAnalysisLog.isNotEmpty()) {
                            settingsManager.playClickSound()
                            showNewGameConfirmModal = true
                        } else {
                            controller.onNewGame()
                        }
                    }
                )
            }
            } // End of `chromeBackdrop` capture group (captures Layer 1 + Layer 2)

            // =================================================================
            // FLOATING GLASS CHROME (SAMPLES `chromeBackdrop` SO CARDS REFRACT THROUGH!)
            // Also renders the Floating Swipeable Glass Bottom Tray in Minimal Mode when enabled!
            // =================================================================
            if (!controller.isPlayingGame && (!lowProcessorAmoledMode || minimalSwipeableTray)) {
                if (!lowProcessorAmoledMode) {
                    // Subtle Bottom Fade Scrim behind Floating Pill & Android 3-Button Navigation Bar
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(navBarBottomPadding + 88.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.24f),
                                        Color.Black.copy(alpha = 0.62f)
                                    )
                                )
                            )
                    )

                    // FLOATING TOP LIQUID GLASS APP BAR (Centered title + pull-down stretch animation)
                    FloatingTopLiquidGlassBar(
                        backdrop = chromeBackdrop,
                        selectedTab = displaySelectedTab,
                        lowProcessorAmoled = false,
                        accentColor = accentColor,
                        fontFamily = fontFamily,
                        topInset = statusBarTopPadding,
                        pullDownOverscrollPxProvider = { topPlatePullPx.value },
                        logoBgId = effectiveLogoBg,
                        logoPieceId = effectiveLogoPiece,
                        logoPieceWhite = effectiveLogoPieceWhite,
                        logoPieceStyle = effectiveLogoPieceStyle,
                        onLogoClick = {
                            settingsManager.playClickSound()
                            showAppLogoModal = true
                        },
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }

                // FLOATING SWIPEABLE GLASS BOTTOM PILL NAVIGATION TRAY
                val shouldMountGlassTray = !isInsideSubPageNow ||
                    navTransitionMode == NavTransitionMode.SUBPAGE_POP ||
                    navTransitionMode == NavTransitionMode.SUBPAGE_PUSH
                if (shouldMountGlassTray) {
                    val trayVisibilityModifier = Modifier
                        .align(Alignment.BottomCenter)
                        .graphicsLayer {
                            val vis = when (navTransitionMode) {
                                NavTransitionMode.SUBPAGE_POP -> navProgress.value.coerceIn(0f, 1f)
                                NavTransitionMode.SUBPAGE_PUSH -> (1f - navProgress.value).coerceIn(0f, 1f)
                                else -> if (isInsideSubPageNow) 0f else 1f
                            }
                            alpha = vis
                            translationY = (1f - vis) * 36f
                        }
                    val onCommitTab: (Int, Boolean) -> Unit = { committedTabIdx, isQuickTap ->
                        if (displaySelectedTab != committedTabIdx) {
                            val target = HomeNavState(committedTabIdx, null, false)
                            if (isQuickTap) {
                                switchNavStateImmediate(target)
                            } else {
                                animateToNavState(target)
                            }
                        }
                    }
                    CompositionLocalProvider(LocalLowProcessorAmoledMode provides false) {
                        if (useBitChordTabTray) {
                            BitChordLiquidGlassTabTray(
                                backdrop = chromeBackdrop,
                                selectedTab = displaySelectedTab,
                                fontFamily = fontFamily,
                                bottomInset = navBarBottomPadding,
                                externalSwipeFractionProvider = liveTabSwipeFractionProvider,
                                isExternalSwipeActive = isBodySwipeControllingTray,
                                onHoldSwipingChanged = { isTrayHoldSwiping = it },
                                onHoverTick = { settingsManager.vibrate(12) },
                                onTabCommittedOnRelease = onCommitTab,
                                modifier = trayVisibilityModifier
                            )
                        } else {
                            FloatingBottomLiquidGlassTray(
                                backdrop = chromeBackdrop,
                                selectedTab = displaySelectedTab,
                                accentColor = accentColor,
                                fontFamily = fontFamily,
                                bottomInset = navBarBottomPadding,
                                externalSwipeFractionProvider = liveTabSwipeFractionProvider,
                                isExternalSwipeActive = isBodySwipeControllingTray,
                                onHoldSwipingChanged = { isTrayHoldSwiping = it },
                                onHoverTick = { settingsManager.vibrate(12) },
                                onTabCommittedOnRelease = onCommitTab,
                                allowSwipeInMinimal = true,
                                modifier = trayVisibilityModifier
                            )
                        }
                    }
                }
            }

            // =================================================================
            // LAYER 3: MODAL LIQUID GLASS SHEETS (Lichess Matchmaking, Local Account, AI Picker, Promotion)
            // =================================================================
            if (controller.showOnlineMultiplayerModal && !controller.isPlayingGame) {
                LichessMatchmakingSheet(
                    backdrop = chromeBackdrop,
                    settingsManager = settingsManager,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    isLichessLinked = isLichessLinked,
                    isMissingChallengeScope = controller.isMissingLichessChallengeScope,
                    lichessAccount = lichessAccountSummary,
                    isSearching = controller.isLichessSearching,
                    searchStatusText = controller.lichessSearchStatus,
                    initialTab = controller.multiplayerInitialTab,
                    friendsList = controller.lichessFriendsList,
                    isLoadingFriends = controller.isLoadingLichessFriends,
                    friendsStatusMessage = controller.lichessFriendsStatusMessage,
                    hostedRoom = controller.hostedRoomPayload,
                    hostedRoomAutoAccept = controller.hostedRoomAutoAccept,
                    initialJoinRoomCode = controller.pendingJoinRoomCodeInput,
                    openChallengeResult = controller.openChallengeResult,
                    roomStatusMessage = controller.roomStatusMessage,
                    onLoginWithLichess = {
                        controller.onLaunchLichessLogin()
                    },
                    onStartSearch = { timeMinutes, incSeconds, rated ->
                        controller.onStartLichessSearch(timeMinutes, incSeconds, rated)
                    },
                    onCancelSearch = {
                        controller.onCancelLichessSearch()
                    },
                    onRefreshFriends = {
                        controller.onRefreshLichessFriends()
                    },
                    onFollowFriend = { username ->
                        controller.onFollowLichessFriend(username)
                    },
                    onUnfollowFriend = { username ->
                        controller.onUnfollowLichessFriend(username)
                    },
                    onOpenChallengeSetup = { username ->
                        controller.challengeSetupTargetUsername = username
                    },
                    onCreateHostedRoom = { limitSec, incSec, hostColor, rated, autoAccept ->
                        controller.onCreateHostedRoom(limitSec, incSec, hostColor, rated, autoAccept)
                    },
                    onHostedRoomAutoAcceptChanged = { auto ->
                        controller.onHostedRoomAutoAcceptChanged(auto)
                    },
                    onCloseHostedRoom = {
                        controller.onCloseHostedRoom()
                    },
                    onJoinRoomCode = { code ->
                        controller.onJoinRoomCode(code)
                    },
                    onCreateOpenWebLink = { limitSec, incSec ->
                        controller.onCreateOpenWebLink(limitSec, incSec)
                    },
                    onClearOpenWebLink = {
                        controller.onClearOpenWebLink()
                    },
                    onOpenWebSeatUrl = { url ->
                        controller.onOpenExternalWebUrl(url)
                    },
                    onDismiss = {
                        controller.showOnlineMultiplayerModal = false
                    }
                )
            }

            if (controller.challengeSetupTargetUsername != null && !controller.isPlayingGame) {
                ChallengeSetupDialog(
                    backdrop = chromeBackdrop,
                    settingsManager = settingsManager,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    targetUsername = controller.challengeSetupTargetUsername!!,
                    onSendChallenge = { target, limitSec, incSec, color, rated ->
                        controller.challengeSetupTargetUsername = null
                        controller.onSendDirectLichessChallenge(target, limitSec, incSec, color, rated)
                    },
                    onDismiss = {
                        controller.challengeSetupTargetUsername = null
                    }
                )
            }

            if (controller.waitingChallengeOpponent != null && !controller.isPlayingGame) {
                WaitingChallengeDialog(
                    backdrop = chromeBackdrop,
                    settingsManager = settingsManager,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    opponentUsername = controller.waitingChallengeOpponent!!,
                    onCancelChallenge = {
                        controller.onCancelWaitingLichessChallenge()
                    }
                )
            }

            if (controller.incomingLichessInvite != null && !controller.isPlayingGame) {
                LiveIncomingLichessInviteBanner(
                    backdrop = chromeBackdrop,
                    settingsManager = settingsManager,
                    fontFamily = fontFamily,
                    challenge = controller.incomingLichessInvite!!,
                    onAccept = {
                        controller.onAcceptIncomingLichessInvite()
                    },
                    onDecline = {
                        controller.onDeclineIncomingLichessInvite()
                    },
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }

            if (showProfileBannerModal && !controller.isPlayingGame) {
                ProfileBannerCustomizerSheet(
                    backdrop = chromeBackdrop,
                    settingsManager = settingsManager,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    bannerBgId = profileBannerBg,
                    bannerPieceId = profileBannerPiece,
                    bannerPieceWhite = profileBannerPieceWhite,
                    bannerPieceStyle = profileBannerPieceStyle,
                    onBannerBgChanged = { bgId ->
                        profileBannerBg = bgId
                        settingsManager.profileBannerBg = bgId
                    },
                    onBannerPieceChanged = { pieceId ->
                        profileBannerPiece = pieceId
                        settingsManager.profileBannerPiece = pieceId
                    },
                    onBannerPieceWhiteChanged = { isWhite ->
                        profileBannerPieceWhite = isWhite
                        settingsManager.isProfileBannerPieceWhite = isWhite
                    },
                    onBannerPieceStyleChanged = { styleId ->
                        profileBannerPieceStyle = styleId
                        settingsManager.profileBannerPieceStyle = styleId
                    },
                    onDismiss = {
                        showProfileBannerModal = false
                    }
                )
            }

            if (controller.showAccountAuthModal && !controller.isPlayingGame) {
                AccountAuthLiquidGlassSheet(
                    backdrop = chromeBackdrop,
                    settingsManager = settingsManager,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    localProfile = localProfileSnapshot,
                    isLichessLinked = isLichessLinked,
                    lichessAccount = lichessAccountSummary,
                    isMissingChallengeScope = controller.isMissingLichessChallengeScope,
                    lichessStatusMessage = controller.lichessAuthStatusMessage,
                    isBusy = controller.isLichessAuthBusy,
                    onSaveDisplayNameAndColor = { name, colorArgb, boardMode ->
                        controller.onSaveLocalProfile(name, colorArgb, boardMode)
                    },
                    onLoginWithLichess = {
                        controller.onLaunchLichessLogin()
                    },
                    onRefreshLichessAccount = {
                        controller.onRefreshLichessProfile()
                    },
                    onDisconnectLichess = {
                        controller.onDisconnectLichess()
                    },
                    onDismiss = {
                        controller.showAccountAuthModal = false
                    }
                )
            }

            if (showAiPickerModal && !controller.isPlayingGame) {
                AiDifficultyLiquidGlassSheet(
                    backdrop = chromeBackdrop,
                    settingsManager = settingsManager,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    selectedEngineId = selectedEngineId,
                    selectedDifficulty = aiDifficulty,
                    downloadingEngineId = controller.downloadingEngineId,
                    isDownloadConnecting = controller.isEngineDownloadConnecting,
                    downloadProgressText = controller.engineDownloadProgressText,
                    downloadProgressFraction = controller.engineDownloadProgressFraction,
                    pausedDownloadEngineId = controller.pausedDownloadEngineId,
                    pausedDownloadProgressText = controller.pausedDownloadProgressText,
                    pausedDownloadProgressFraction = controller.pausedDownloadProgressFraction,
                    engineCatalogVersion = controller.engineCatalogVersion,
                    isEngineDropdownExpanded = isAiEngineDropdownExpanded,
                    onEngineDropdownExpandedChange = { isAiEngineDropdownExpanded = it },
                    onSelectEngine = { engId ->
                        selectedEngineId = engId
                        controller.onSelectChessEngine(engId)
                    },
                    onDownloadEngine = { engId ->
                        val spec = EngineDownloader.findEngineById(engId)
                        if (!spec.isBuiltIn &&
                            !EngineDownloader.isEngineInstalled(authContext, spec) &&
                            controller.pausedDownloadEngineId != engId
                        ) {
                            pendingDownloadConsentEngineSpec = spec
                        } else {
                            controller.onDownloadChessEngine(engId)
                        }
                    },
                    onPauseEngine = { engId ->
                        controller.onPauseChessEngine(engId)
                    },
                    onSelectLevelOnly = { level ->
                        settingsManager.aiDifficulty = level
                        aiDifficulty = level
                    },
                    onStartMatch = { engineId, level ->
                        settingsManager.selectedEngineId = engineId
                        settingsManager.aiDifficulty = level
                        selectedEngineId = engineId
                        aiDifficulty = level
                        isAiEngineDropdownExpanded = false
                        showAiPickerModal = false
                        controller.onSelectChessEngine(engineId)
                        controller.onStartMode("standard")
                    },
                    onDismiss = {
                        settingsManager.playClickSound()
                        isAiEngineDropdownExpanded = false
                        showAiPickerModal = false
                    }
                )
            }

            if (showNewGameConfirmModal && controller.isPlayingGame) {
                NewGameWarningLiquidGlassSheet(
                    backdrop = chromeBackdrop,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    onCancel = {
                        settingsManager.playClickSound()
                        showNewGameConfirmModal = false
                    },
                    onConfirmNewGame = {
                        showNewGameConfirmModal = false
                        controller.onNewGame()
                    }
                )
            }

            if (showLeaveMidGameModal && controller.isPlayingGame) {
                LeaveMidGameWarningLiquidGlassSheet(
                    backdrop = chromeBackdrop,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    isAutoSaveEnabled = settingsManager.isAutoSaveEnabled,
                    onKeepPlaying = {
                        settingsManager.playClickSound()
                        showLeaveMidGameModal = false
                    },
                    onConfirmLeaveGame = {
                        settingsManager.playClickSound()
                        showLeaveMidGameModal = false
                        showPvpSettingsModal = false
                        if (settingsManager.isAutoSaveEnabled && !game.isGameOver) {
                            settingsManager.saveGame(game)
                        }
                        controller.onReturnHome()
                    }
                )
            }

            if (showExitAppConfirmModal && !controller.isPlayingGame) {
                ExitAppWarningLiquidGlassSheet(
                    backdrop = chromeBackdrop,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    onStay = {
                        settingsManager.playClickSound()
                        showExitAppConfirmModal = false
                    },
                    onConfirmExitApp = {
                        settingsManager.playClickSound()
                        showExitAppConfirmModal = false
                        var ctx: android.content.Context? = authContext
                        while (ctx is android.content.ContextWrapper && ctx !is android.app.Activity) {
                            ctx = ctx.baseContext
                        }
                        (ctx as? android.app.Activity)?.finish()
                    }
                )
            }

            if (showFirstUndoWarningModal && controller.isPlayingGame) {
                val activeEngSpec = EngineDownloader.findEngineById(selectedEngineId)
                val nextLevelLabel = SoundAndSettingsManager.getDifficultyLabel(
                    (settingsManager.getMaxUnlockedLevel(selectedEngineId) + 1)
                        .coerceAtMost(SoundAndSettingsManager.DIFFICULTY_COUNT)
                )
                FirstUndoWarningLiquidGlassSheet(
                    backdrop = chromeBackdrop,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    engineName = activeEngSpec.displayName,
                    nextLevelLabel = nextLevelLabel,
                    onCancel = {
                        settingsManager.playClickSound()
                        showFirstUndoWarningModal = false
                    },
                    onConfirmUndo = {
                        showFirstUndoWarningModal = false
                        controller.onUndoMove()
                    }
                )
            }

            // Apple iOS Destructive Delete Bot Confirmation Alert
            pendingDeleteEngineSpec?.let { specToDelete ->
                AppleDeleteBotConfirmSheet(
                    backdrop = chromeBackdrop,
                    spec = specToDelete,
                    fontFamily = fontFamily,
                    onCancel = {
                        settingsManager.playClickSound()
                        pendingDeleteEngineSpec = null
                    },
                    onConfirmDelete = {
                        settingsManager.playClickSound()
                        pendingDeleteEngineSpec = null
                        controller.onDeleteChessEngine(specToDelete.id)
                    }
                )
            }

            // Explicit F-Droid Consent Dialog Before Downloading Optional External UCI Engines
            pendingDownloadConsentEngineSpec?.let { specToDownload ->
                AppleEngineDownloadConsentSheet(
                    backdrop = chromeBackdrop,
                    spec = specToDownload,
                    fontFamily = fontFamily,
                    onCancel = {
                        settingsManager.playClickSound()
                        pendingDownloadConsentEngineSpec = null
                    },
                    onConfirmDownload = {
                        settingsManager.playClickSound()
                        pendingDownloadConsentEngineSpec = null
                        controller.onDownloadChessEngine(specToDownload.id)
                    }
                )
            }

            // Apple iOS Destructive Delete 3D Chessboard Confirmation Alert
            if (pendingDeleteBoard3D) {
                AppleDeleteBoard3DConfirmSheet(
                    backdrop = chromeBackdrop,
                    fontFamily = fontFamily,
                    onCancel = {
                        settingsManager.playClickSound()
                        pendingDeleteBoard3D = false
                    },
                    onConfirmDelete = {
                        settingsManager.playClickSound()
                        pendingDeleteBoard3D = false
                        controller.onDeleteBoard3D()
                    }
                )
            }

            // On-Demand 3D Chessboard Download Prompt (when tapping 3D toggle before pack is downloaded)
            if (controller.showBoard3DDownloadSheet) {
                Board3DDownloadLiquidGlassSheet(
                    backdrop = chromeBackdrop,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    isDownloading = controller.isDownloadingBoard3D,
                    isConnecting = controller.isBoard3DConnecting,
                    progressText = controller.board3DDownloadProgressText,
                    progressFraction = controller.board3DDownloadProgressFraction,
                    isPaused = controller.isBoard3DDownloadPaused,
                    pausedProgressText = controller.board3DPausedProgressText,
                    pausedProgressFraction = controller.board3DPausedProgressFraction,
                    errorMessage = controller.board3DDownloadError,
                    onDownloadClick = {
                        settingsManager.playClickSound()
                        controller.onDownloadBoard3D()
                    },
                    onPauseClick = {
                        settingsManager.playClickSound()
                        controller.onPauseBoard3D()
                    },
                    onDismiss = {
                        settingsManager.playClickSound()
                        controller.showBoard3DDownloadSheet = false
                    }
                )
            }

            if (showFreestyleSwitcherModal && controller.isPlayingGame && game.isFreestyleMode) {
                FreestyleModeSwitcherLiquidGlassSheet(
                    backdrop = chromeBackdrop,
                    game = game,
                    settingsManager = settingsManager,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    onSwitchMode = { targetMode ->
                        showFreestyleSwitcherModal = false
                        controller.onSwitchLiveFromFreestyle(targetMode)
                    },
                    onDismiss = {
                        settingsManager.playClickSound()
                        showFreestyleSwitcherModal = false
                    }
                )
            }

            if (showPvpSettingsModal && controller.isPlayingGame && game.isPassAndPlayMode) {
                PvpQuickSettingsLiquidGlassSheet(
                    backdrop = chromeBackdrop,
                    settingsManager = settingsManager,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    is3DPackInstalled = controller.isBoard3DInstalled,
                    board3DVersion = controller.board3DVersion,
                    is3DBoardActive = controller.is3DBoardMode,
                    onInvalidate2DBoard = { chessBoardView.invalidate() },
                    onWoodenPieces3DChanged = { enabled ->
                        chessBoard3DView.setWoodenPieces(enabled)
                    },
                    onCameraLocked3DChanged = { locked ->
                        chessBoard3DView.setCameraLocked(locked)
                    },
                    onCameraSettingsChanged = {
                        val faceWhite = !settingsManager.isPvp3DAutoRotate || game.isWhiteTurn
                        chessBoard3DView.setCameraForTurn(faceWhite, false, settingsManager.board3DRotationMode)
                    },
                    onResetCamera3D = {
                        settingsManager.playClickSound()
                        chessBoard3DView.resetCamera()
                    },
                    onDismiss = {
                        settingsManager.playClickSound()
                        showPvpSettingsModal = false
                    }
                )
            }

            if (showOpponentProfilePopup && controller.isPlayingGame && game.isOnlineMultiplayerMode) {
                LichessOpponentInfoDialog(
                    backdrop = chromeBackdrop,
                    settingsManager = settingsManager,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    opponentName = game.onlineOpponentName.orEmpty().ifBlank { "Lichess Opponent" },
                    opponentRating = controller.lichessOpponentRating,
                    speedLabel = controller.lichessMatchSpeed,
                    rated = controller.lichessMatchRated,
                    gameId = game.onlineRoomCode.orEmpty(),
                    onDismiss = {
                        showOpponentProfilePopup = false
                    }
                )
            }

            // Interactive Pawn Promotion Picker (Queen, Rook, Bishop, Knight)
            controller.pendingPromotion?.let { promo ->
                PawnPromotionLiquidGlassSheet(
                    backdrop = chromeBackdrop,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    isWhite = promo.isWhite,
                    onSelectPiece = { pieceChar ->
                        settingsManager.playClickSound()
                        controller.pendingPromotion = null
                        chessBoardView.completePawnPromotion(promo.fromR, promo.fromC, promo.toR, promo.toC, pieceChar)
                    }
                )
            }

            // Post-Game Result Sheet with "Analyze Moves & Best Move" Button
            controller.gameOverMessage?.let { resultMsg ->
                GameOverLiquidGlassSheet(
                    backdrop = chromeBackdrop,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    resultMessage = resultMsg,
                    unlockNoticeMessage = controller.unlockNoticeMessage,
                    canAnalyze = game.moveAnalysisLog.isNotEmpty() || settingsManager.hasLastGameAnalysisLog(),
                    onAnalyzeGame = {
                        settingsManager.playClickSound()
                        controller.gameOverMessage = null
                        if (game.moveAnalysisLog.isNotEmpty()) {
                            controller.isPostGameReviewMode = true
                            controller.onAnalyzeGamePass()
                        } else {
                            controller.onOpenPreviousGameReviewOnBoard()
                        }
                    },
                    onHome = {
                        controller.gameOverMessage = null
                        controller.onReturnHome()
                    },
                    onPlayAgain = {
                        controller.gameOverMessage = null
                        controller.onNewGame()
                    }
                )
            }

            // Post-Game Move Analyzer & Best Move Coach Modal
            activeAnalysisRecords?.let { recordsToAnalyze ->
                MatchAnalysisLiquidGlassModal(
                    backdrop = chromeBackdrop,
                    rawRecords = recordsToAnalyze,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    onViewStepOn3DBoard = { stateAfter, playedUci, bestUci ->
                        settingsManager.playClickSound()
                        activeAnalysisRecords = null
                        controller.onPreviewAnalysisBoardStep(stateAfter, playedUci, bestUci)
                    },
                    onClose = {
                        settingsManager.playClickSound()
                        activeAnalysisRecords = null
                    }
                )
            }

            // Frosted Depth-of-Field Transition Overlay during 2D <-> 3D Morph & Rotation
            val transitionVeil = boardSwitchVeil.value
            if (transitionVeil > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = transitionVeil * 0.34f))
                        .blockBackgroundTouches(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                alpha = transitionVeil
                                val s = 0.88f + 0.12f * transitionVeil
                                scaleX = s
                                scaleY = s
                            }
                            .ios26LiquidGlass(
                                backdrop = chromeBackdrop,
                                shape = RoundedCornerShape(50.dp),
                                cornerRadius = 50.dp,
                                tintColor = accentColor,
                                surfaceAlpha = 0.24f,
                                blurRadius = 20.dp,
                                refractionHeight = 14.dp,
                                refractionAmount = 28.dp
                            )
                            .padding(horizontal = 22.dp, vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (boardSwitchTarget3D) "3D Board" else "2D Board",
                            color = uiPrimaryText(),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily,
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }

            if (showAppLogoModal && !controller.isPlayingGame) {
                ChesseraAppLogoCustomizerSheet(
                    backdrop = chromeBackdrop,
                    settingsManager = settingsManager,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    syncWithBanner = appLogoSyncBanner,
                    effectiveBgId = effectiveLogoBg,
                    effectivePieceId = effectiveLogoPiece,
                    effectivePieceWhite = effectiveLogoPieceWhite,
                    effectivePieceStyle = effectiveLogoPieceStyle,
                    onSyncWithBannerChanged = { synced ->
                        appLogoSyncBanner = synced
                        settingsManager.isAppLogoSyncWithBanner = synced
                        if (!synced) {
                            appLogoCustomBg = effectiveLogoBg
                            appLogoCustomPieceStyle = effectiveLogoPieceStyle
                            settingsManager.appLogoBg = appLogoCustomBg
                            settingsManager.appLogoPieceStyle = appLogoCustomPieceStyle
                        }
                    },
                    onLogoBgChanged = { bgId ->
                        appLogoCustomBg = bgId
                        settingsManager.appLogoBg = bgId
                    },
                    onLogoPieceChanged = { pieceId ->
                        appLogoCustomPiece = pieceId
                        settingsManager.appLogoPiece = pieceId
                    },
                    onLogoPieceWhiteChanged = { isWhite ->
                        appLogoCustomPieceWhite = isWhite
                        settingsManager.isAppLogoPieceWhite = isWhite
                    },
                    onLogoPieceStyleChanged = { styleId ->
                        appLogoCustomPieceStyle = styleId
                        settingsManager.appLogoPieceStyle = styleId
                    },
                    onReplayOpeningAnimation = {
                        showAppLogoModal = false
                        showOpeningAnimation = true
                    },
                    onDismiss = {
                        showAppLogoModal = false
                    }
                )
            }

            pendingAppUpdateRelease?.let { updateRelease ->
                ChesseraAppUpdatePopupSheet(
                    backdrop = chromeBackdrop,
                    settingsManager = settingsManager,
                    release = updateRelease,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    logoBgId = effectiveLogoBg,
                    logoPieceId = effectiveLogoPiece,
                    logoPieceWhite = effectiveLogoPieceWhite,
                    logoPieceStyle = effectiveLogoPieceStyle,
                    onSkipVersion = {
                        ChesseraUpdateManager.skipReleaseTag(authContext, updateRelease.tagName)
                        pendingAppUpdateRelease = null
                    },
                    onDismiss = {
                        ChesseraUpdateManager.cancelActiveDownload()
                        pendingAppUpdateRelease = null
                    }
                )
            }

            selectedAchievementMedal?.let { medal ->
                AchievementMedalDetailDialog(
                    backdrop = chromeBackdrop,
                    medal = medal,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    onDismiss = {
                        settingsManager.playClickSound()
                        selectedAchievementMedal = null
                    }
                )
            }

            AchievementUnlockBannerOverlay(
                backdrop = chromeBackdrop,
                toast = controller.activeAchievementToast,
                accentColor = accentColor,
                fontFamily = fontFamily,
                onDismiss = { controller.activeAchievementToast = null },
                modifier = Modifier.align(Alignment.TopCenter)
            )

            if (showOpeningAnimation) {
                ChesseraOpeningAnimationOverlay(
                    logoBgId = effectiveLogoBg,
                    logoPieceId = effectiveLogoPiece,
                    logoPieceWhite = effectiveLogoPieceWhite,
                    logoPieceStyle = effectiveLogoPieceStyle,
                    fontFamily = fontFamily,
                    lowProcessorMode = lowProcessorAmoledMode,
                    nothingLightMode = nothingLightMode,
                    reduceAnimations = reduceAnimations,
                    onAnimationFinished = {
                        showOpeningAnimation = false
                    }
                )
            }
        }
    }
}

// =============================================================================
// 3D WOODEN TABLE BACKGROUND
// =============================================================================

@Composable
fun Wooden3DTableBackground(
    woodStyle: Int,
    appearanceMode: Int,
    selectedTab: Int,
    reduceAnimations: Boolean,
    scrollOffsetPxProvider: () -> Float,
    pauseAmbient: Boolean = false
) {
    val rawPalette = remember(appearanceMode, selectedTab, woodStyle) {
        extractDynamicWoodPalette(appearanceMode, selectedTab, woodStyle)
    }
    val highlightWood1 = if (reduceAnimations) rawPalette.vibrant else animateColorAsState(rawPalette.vibrant, tween(550), label = "woodOrb1").value
    val highlightWood2 = if (reduceAnimations) rawPalette.secondaryVibrant else animateColorAsState(rawPalette.secondaryVibrant, tween(550), label = "woodOrb2").value
    val deepWood3 = if (reduceAnimations) rawPalette.tertiaryAccent else animateColorAsState(rawPalette.tertiaryAccent, tween(550), label = "woodOrb3").value
    val ambientWood4 = if (reduceAnimations) rawPalette.dominant else animateColorAsState(rawPalette.dominant, tween(550), label = "woodOrb4").value

    val lightPhaseState = if (pauseAmbient) {
        null
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "woodTableAmbientLight")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "woodLampPhase"
        )
    }

    val grainPath = remember { Path() }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val maxDim = maxOf(w, h)
        val scrollOffsetPx = scrollOffsetPxProvider()
        val lightPhase = lightPhaseState?.value ?: 0.55f

        val basePlankColors = when {
            appearanceMode == 2 || woodStyle == 1 -> listOf(
                Color(0xFF280D0B),
                Color(0xFF3E1612),
                Color(0xFF220A08),
                Color(0xFF150504)
            )
            woodStyle == 3 -> listOf(
                Color(0xFF132010),
                Color(0xFF1F331A),
                Color(0xFF111C0E),
                Color(0xFF0A1108)
            )
            woodStyle == 5 -> listOf(
                Color(0xFF0E1A27),
                Color(0xFF182C40),
                Color(0xFF0D1722),
                Color(0xFF080E16)
            )
            woodStyle == 6 -> listOf(
                Color(0xFF0C2019),
                Color(0xFF16362A),
                Color(0xFF0B1C16),
                Color(0xFF06110D)
            )
            woodStyle == 7 -> listOf(
                Color(0xFF131820),
                Color(0xFF202834),
                Color(0xFF11161D),
                Color(0xFF0A0D12)
            )
            woodStyle == 2 || appearanceMode == 1 -> listOf(
                Color(0xFF1A1410),
                Color(0xFF2A2018),
                Color(0xFF16110D),
                Color(0xFF0D0A07)
            )
            else -> listOf(
                Color(0xFF2B150A),
                Color(0xFF422110),
                Color(0xFF241107),
                Color(0xFF140903)
            )
        }

        drawRect(
            brush = Brush.linearGradient(
                colors = basePlankColors,
                start = Offset.Zero,
                end = Offset(w, h)
            )
        )

        val plankCount = 7
        val plankHeight = h / plankCount
        val scrollShift = (scrollOffsetPx * 0.25f) % plankHeight

        for (i in 0..plankCount) {
            val seamY = i * plankHeight - scrollShift
            val plankShade = if (i % 2 == 0) {
                highlightWood1.copy(alpha = 0.10f)
            } else {
                deepWood3.copy(alpha = 0.14f)
            }
            drawRect(
                color = plankShade,
                topLeft = Offset(0f, seamY),
                size = Size(w, plankHeight)
            )

            drawLine(
                color = Color(0xCC0A0401),
                start = Offset(0f, seamY),
                end = Offset(w, seamY),
                strokeWidth = 4.5f
            )
            drawLine(
                color = Color(0x40FFD699),
                start = Offset(0f, seamY + 3.5f),
                end = Offset(w, seamY + 3.5f),
                strokeWidth = 2.2f
            )

            for (g in 1..3) {
                val gy = seamY + (plankHeight * g / 4f)
                val curveAmp = ((i * 11 + g * 7) % 18) - 9f
                grainPath.reset()
                grainPath.moveTo(0f, gy)
                grainPath.quadraticTo(w * 0.35f, gy + curveAmp, w * 0.68f, gy - curveAmp * 0.7f)
                grainPath.quadraticTo(w * 0.85f, gy + curveAmp * 0.5f, w, gy)
                drawPath(
                    path = grainPath,
                    color = Color(0x24120602),
                    style = Stroke(width = 2.0f)
                )
            }
        }

        val dx = cos(lightPhase) * (w * 0.06f)
        val dy = sin(lightPhase) * (h * 0.05f)

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(highlightWood2.copy(alpha = 0.44f), Color.Transparent),
                center = Offset(w * 0.22f + dx, h * 0.20f + dy),
                radius = maxDim * 0.56f
            )
        )

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(highlightWood1.copy(alpha = 0.42f), Color.Transparent),
                center = Offset(w * 0.80f - dx, h * 0.48f + dy),
                radius = maxDim * 0.58f
            )
        )

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(ambientWood4.copy(alpha = 0.38f), Color.Transparent),
                center = Offset(w * 0.45f + dy, h * 0.84f - dx),
                radius = maxDim * 0.52f
            )
        )

        val frameInset = 10f
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0x55FFD28A),
                    Color(0x18D4A359),
                    Color(0x448A5322)
                ),
                start = Offset.Zero,
                end = Offset(w, h)
            ),
            topLeft = Offset(frameInset, frameInset),
            size = Size(w - frameInset * 2f, h - frameInset * 2f),
            cornerRadius = CornerRadius(36f, 36f),
            style = Stroke(width = 3f)
        )
    }
}

// =============================================================================
// FLOATING TOP iOS 26 APP BAR (NO SETTINGS ICON ON HOMEPAGE) & BOTTOM TRAY
// =============================================================================

@Composable
fun FloatingTopLiquidGlassBar(
    backdrop: Backdrop,
    selectedTab: Int,
    lowProcessorAmoled: Boolean,
    accentColor: Color,
    fontFamily: FontFamily,
    topInset: Dp,
    pullDownOverscrollPxProvider: () -> Float = { 0f },
    logoBgId: Int = 0,
    logoPieceId: Int = 0,
    logoPieceWhite: Boolean = true,
    logoPieceStyle: Int = 0,
    onLogoClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tabTitle = when (selectedTab) {
        1 -> if (lowProcessorAmoled) "HISTORY" else "History"
        2 -> if (lowProcessorAmoled) "PROFILE" else "Profile"
        3 -> if (lowProcessorAmoled) "SETTINGS" else "Settings"
        else -> if (lowProcessorAmoled) "CHESSERA" else "Chessera"
    }

    val isReducedMotion = LocalReduceAnimations.current

    Row(
        modifier = modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .padding(
                top = topInset + 8.dp,
                bottom = if (lowProcessorAmoled) 4.dp else 0.dp,
                start = 16.dp,
                end = 16.dp
            )
            .graphicsLayer {
                if (!lowProcessorAmoled && !isReducedMotion) {
                    val pullPx = pullDownOverscrollPxProvider()
                    val pullFrac = (pullPx / 130f).coerceIn(0f, 1.15f)
                    if (pullFrac > 0.001f) {
                        translationY = pullPx * 0.34f
                        scaleX = 1f + pullFrac * 0.032f
                        scaleY = 1f + pullFrac * 0.095f
                    }
                }
            }
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = RoundedCornerShape(if (lowProcessorAmoled) 20.dp else 26.dp),
                cornerRadius = if (lowProcessorAmoled) 20.dp else 26.dp,
                tintColor = accentColor,
                surfaceAlpha = 0.09f,
                blurRadius = 12.dp,
                refractionHeight = 10.dp,
                refractionAmount = 18.dp,
                isActiveLens = false
            )
            .padding(horizontal = 20.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectedTab == 0) {
            ChesseraBrandLogoEmblem(
                logoBgId = logoBgId,
                logoPieceId = logoPieceId,
                logoPieceWhite = logoPieceWhite,
                logoPieceStyle = logoPieceStyle,
                size = 28.dp,
                cornerRadius = 9.dp,
                onClick = onLogoClick
            )
            Spacer(modifier = Modifier.width(9.dp))
        } else if (lowProcessorAmoled) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(Color(0xFFD71921), CircleShape)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = tabTitle,
            color = uiPrimaryText(),
            fontSize = if (lowProcessorAmoled) 21.sp else 23.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = fontFamily,
            textAlign = TextAlign.Center,
            letterSpacing = if (lowProcessorAmoled) 1.2.sp else (-0.6).sp,
            modifier = Modifier.graphicsLayer {
                if (!lowProcessorAmoled && !isReducedMotion) {
                    val pullFrac = (pullDownOverscrollPxProvider() / 130f).coerceIn(0f, 1.15f)
                    if (pullFrac > 0.001f) {
                        val s = 1f + pullFrac * 0.06f
                        scaleX = s
                        scaleY = s
                    }
                }
            }
        )
    }
}

@Composable
fun FloatingBottomLiquidGlassTray(
    backdrop: Backdrop,
    selectedTab: Int,
    accentColor: Color,
    fontFamily: FontFamily,
    bottomInset: Dp,
    externalSwipeFractionProvider: () -> Float? = { null },
    isExternalSwipeActive: Boolean = false,
    onHoldSwipingChanged: (Boolean) -> Unit = {},
    onHoverTick: () -> Unit,
    onTabCommittedOnRelease: (Int, Boolean) -> Unit,
    allowSwipeInMinimal: Boolean = false,
    modifier: Modifier = Modifier
) {
    val tabs = listOf(
        Triple(0, "Play", AppleSymbolView.SYM_PLAY),
        Triple(1, "History", AppleSymbolView.SYM_HISTORY),
        Triple(2, "Profile", AppleSymbolView.SYM_PROFILE),
        Triple(3, "Settings", AppleSymbolView.SYM_GEAR)
    )

    // STATIC MINIMAL DOCK (only when Swipeable Glass Tray is turned OFF in Minimal Appearance)
    if (LocalLowProcessorAmoledMode.current && !allowSwipeInMinimal) {
        val isLight = isNothingLightTheme()
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = bottomInset + 10.dp, start = 24.dp, end = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .background(if (isLight) Color.White else Color(0xFF111113), RoundedCornerShape(26.dp))
                    .border(1.dp, if (isLight) Color(0xFFD8D8E0) else Color(0xFF2D2D32), RoundedCornerShape(26.dp))
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { (idx, _, symbol) ->
                    val isSelected = (selectedTab == idx)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(
                                color = if (isSelected) {
                                    if (isLight) Color(0xFFEAEAEF) else Color(0xFF222226)
                                } else Color.Transparent,
                                shape = RoundedCornerShape(22.dp)
                            )
                            .liquidBouncyClick { onTabCommittedOnRelease(idx, true) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        AndroidSymbolIcon(
                            symbolName = symbol,
                            size = 20.dp,
                            iconColor = if (isSelected) {
                                if (isLight) android.graphics.Color.parseColor("#111114") else android.graphics.Color.WHITE
                            } else {
                                if (isLight) android.graphics.Color.parseColor("#8A8A94") else android.graphics.Color.parseColor("#7A7A82")
                            }
                        )
                        if (isSelected) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .background(Color(0xFFD71921), CircleShape)
                            )
                        }
                    }
                }
            }
        }
        return
    }
    val tabCount = tabs.size
    val currentOnTabCommitted by rememberUpdatedState(onTabCommittedOnRelease)
    val currentOnHoverTick by rememberUpdatedState(onHoverTick)
    val currentOnHoldSwipingChanged by rememberUpdatedState(onHoldSwipingChanged)
    val currentSelectedTab by rememberUpdatedState(selectedTab)
    val currentExternalSwipeProvider by rememberUpdatedState(externalSwipeFractionProvider)
    val coroutineScope = rememberCoroutineScope()

    var trayWidthPx by remember { mutableFloatStateOf(0f) }
    // Expands tray & reveals tab names ONLY when hold-swiping (GPU-only scale & alpha — ZERO relayouts!)
    var isExpandedHoldSwipe by remember { mutableStateOf(false) }
    var hoveredTabPreview by remember { mutableIntStateOf(selectedTab) }
    val dragPillFraction = remember { mutableFloatStateOf(selectedTab.toFloat()) }
    var isDraggingPill by remember { mutableStateOf(false) }
    val lastRenderedExtFrac = remember { FloatArray(1) { selectedTab.toFloat() } }
    // Synchronous handoff lock: holds pill at lastRenderedExtFrac[0] across the exact frame
    // externalSwipeFraction turns null before LaunchedEffect snaps pillFractionAnim (prevents 1-frame jump to prev tab!)
    val externalHoldLock = remember { BooleanArray(1) { false } }

    // Pure GPU Animatables read ONLY inside graphicsLayer{} (zero per-frame recompositions during drag or slide!)
    val pillFractionAnim = remember { Animatable(selectedTab.toFloat()) }
    val expandAnim = remember { Animatable(0f) }

    LaunchedEffect(isExpandedHoldSwipe) {
        currentOnHoldSwipingChanged(isExpandedHoldSwipe)
        expandAnim.animateTo(
            targetValue = if (isExpandedHoldSwipe) 1f else 0f,
            animationSpec = tween(
                durationMillis = if (isExpandedHoldSwipe) 165 else 145,
                easing = FastOutSlowInEasing
            )
        )
    }

    LaunchedEffect(selectedTab, isExpandedHoldSwipe, isExternalSwipeActive, isDraggingPill) {
        val maxIdx = (tabCount - 1).coerceAtLeast(0).toFloat()
        if (isExternalSwipeActive) {
            return@LaunchedEffect
        }
        if (externalHoldLock[0] && !isExpandedHoldSwipe && !isDraggingPill) {
            pillFractionAnim.snapTo(lastRenderedExtFrac[0].coerceIn(0f, maxIdx))
            externalHoldLock[0] = false
        }
        if (!isExpandedHoldSwipe && !isDraggingPill) {
            val target = selectedTab.toFloat().coerceIn(0f, maxIdx)
            if (abs(pillFractionAnim.value - target) < 0.002f) {
                pillFractionAnim.snapTo(target)
            } else {
                pillFractionAnim.animateTo(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    val density = LocalDensity.current
    val horizontalPadPx = with(density) { 7.dp.toPx() }
    val dragThresholdPx = with(density) { 10.dp.toPx() }
    val collapsedIconShiftPx = with(density) { 5.5.dp.toPx() }
    val innerTrackWidthPx = (trayWidthPx - horizontalPadPx * 2f).coerceAtLeast(0f)
    val singleTabWidthPx = if (tabCount > 0) innerTrackWidthPx / tabCount else 0f
    val singleTabWidthDp = with(density) { singleTabWidthPx.toDp() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                bottom = bottomInset + 14.dp,
                start = 24.dp,
                end = 24.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .graphicsLayer {
                    val e = expandAnim.value
                    scaleX = 0.90f + 0.10f * e
                    scaleY = 0.87f + 0.13f * e
                }
                .onSizeChanged { sz ->
                    val w = sz.width.toFloat()
                    if (w > 0f && abs(trayWidthPx - w) > 0.5f) {
                        trayWidthPx = w
                    }
                }
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(50.dp),
                    cornerRadius = 50.dp,
                    tintColor = Color.White,
                    surfaceAlpha = 0.10f,
                    blurRadius = 12.dp,
                    refractionHeight = 10.dp,
                    refractionAmount = 18.dp,
                    isActiveLens = false
                )
                .pointerInput(tabCount) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startX = down.position.x
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val startScaleX = 0.90f + 0.10f * expandAnim.value
                        // Screen-space center-relative X stays 100% invariant during GPU scale expansion!
                        val startVisualRelX = (startX - w / 2f) * startScaleX
                        var isStillPressed = true
                        var hasEnteredHoldSwipe = false
                        var hasFingerMoved = false
                        var committedNormally = false

                        val innerW = (w - horizontalPadPx * 2f).coerceAtLeast(1f)
                        val slotW = innerW / tabCount
                        val tappedTab = ((startX - horizontalPadPx) / slotW).toInt().coerceIn(0, tabCount - 1)
                        var candidateTab = tappedTab
                        // Keep the pill parked on the CURRENT tab while holding (no jump to another tab)
                        val anchorTab = currentSelectedTab
                        hoveredTabPreview = anchorTab
                        dragPillFraction.floatValue = anchorTab.toFloat()
                        isDraggingPill = true

                        // Only expand & reveal tab names if held >= 165ms (NOT on a quick single tap!)
                        val holdTimerJob = coroutineScope.launch {
                            delay(165)
                            if (isStillPressed && !hasEnteredHoldSwipe) {
                                hasEnteredHoldSwipe = true
                                isExpandedHoldSwipe = true
                                currentOnHoverTick()
                            }
                        }

                        try {
                            do {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull()
                                if (change != null && change.pressed) {
                                    val x = change.position.x
                                    val curScaleX = 0.90f + 0.10f * expandAnim.value
                                    val curVisualRelX = (x - w / 2f) * curScaleX
                                    if (!hasFingerMoved && abs(curVisualRelX - startVisualRelX) >= dragThresholdPx) {
                                        hasFingerMoved = true
                                        if (!hasEnteredHoldSwipe) {
                                            hasEnteredHoldSwipe = true
                                            isExpandedHoldSwipe = true
                                            holdTimerJob.cancel()
                                            currentOnHoverTick()
                                        }
                                    }

                                    val innerX = (x - horizontalPadPx).coerceIn(0f, innerW)
                                    val newHovered = (innerX / slotW).toInt().coerceIn(0, tabCount - 1)
                                    if (hasFingerMoved) {
                                        // 1:1 synchronous float write read ONLY inside graphicsLayer (0 allocs, 0 recompositions!)
                                        dragPillFraction.floatValue = ((innerX - slotW / 2f) / slotW)
                                            .coerceIn(0f, (tabCount - 1).toFloat())
                                        if (newHovered != candidateTab || hoveredTabPreview != newHovered) {
                                            if (newHovered != hoveredTabPreview) currentOnHoverTick()
                                            candidateTab = newHovered
                                            hoveredTabPreview = newHovered
                                        }
                                    } else {
                                        candidateTab = newHovered
                                    }
                                    change.consume()
                                }
                            } while (event.changes.any { it.pressed })

                            // Holding still without sliding = stay on current tab; quick tap = instant switch (no animation); hold-swipe = smooth slide
                            val isQuickTap = !hasEnteredHoldSwipe && !hasFingerMoved
                            val commitTab = if (hasEnteredHoldSwipe && !hasFingerMoved) anchorTab else candidateTab
                            val targetSnapFrac = if (isQuickTap) commitTab.toFloat() else dragPillFraction.floatValue
                            if (isQuickTap) {
                                dragPillFraction.floatValue = targetSnapFrac
                            }
                            committedNormally = true
                            // Commit FIRST so displaySelectedTab locks onto commitTab on the exact same frame!
                            currentOnTabCommitted(commitTab, isQuickTap)
                            isExpandedHoldSwipe = false
                            coroutineScope.launch {
                                pillFractionAnim.snapTo(targetSnapFrac)
                                isDraggingPill = false
                            }
                        } finally {
                            isStillPressed = false
                            holdTimerJob.cancel()
                            if (!committedNormally) {
                                val fallbackFrac = dragPillFraction.floatValue
                                isExpandedHoldSwipe = false
                                coroutineScope.launch {
                                    pillFractionAnim.snapTo(fallbackFrac)
                                    isDraggingPill = false
                                }
                            }
                        }
                    }
                }
                .padding(horizontal = 7.dp, vertical = 5.dp)
        ) {
            if (singleTabWidthPx > 0f) {
                // Lightweight pure-GPU Liquid Glass active capsule (sits inside the already-refracted tray —
                // avoids stacking a second heavy drawBackdrop blur pass on every moving frame!)
                val pillShape = remember { RoundedCornerShape(30.dp) }
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            val ext = if (!isExpandedHoldSwipe && !isDraggingPill) currentExternalSwipeProvider() else null
                            val frac = when {
                                isDraggingPill -> {
                                    externalHoldLock[0] = false
                                    dragPillFraction.floatValue
                                }
                                ext != null -> {
                                    lastRenderedExtFrac[0] = ext
                                    externalHoldLock[0] = true
                                    ext
                                }
                                externalHoldLock[0] -> lastRenderedExtFrac[0]
                                else -> pillFractionAnim.value
                            }.coerceIn(0f, (tabCount - 1).toFloat())
                            translationX = frac * singleTabWidthPx
                        }
                        .width(singleTabWidthDp)
                        .fillMaxHeight()
                        .clip(pillShape)
                        .drawBehind {
                            val e = expandAnim.value
                            drawRect(Color.White.copy(alpha = 0.17f + 0.06f * e))
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.24f + 0.08f * e),
                                        Color.White.copy(alpha = 0.04f),
                                        Color.White.copy(alpha = 0.12f + 0.05f * e)
                                    ),
                                    start = Offset.Zero,
                                    end = Offset(size.width, size.height)
                                )
                            )
                        }
                        .specularLiquidRim(
                            cornerRadius = 30.dp,
                            tintColor = Color.White,
                            isActiveLens = true
                        )
                )
            }

            val activeHighlightIdx = if (isExpandedHoldSwipe) hoveredTabPreview else selectedTab
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { (idx, label, symbol) ->
                    val isHighlighted = (activeHighlightIdx == idx)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier.graphicsLayer {
                                translationY = (1f - expandAnim.value) * collapsedIconShiftPx
                            }
                        ) {
                            AndroidSymbolIcon(
                                symbolName = symbol,
                                size = 20.dp,
                                iconColor = if (isHighlighted) android.graphics.Color.WHITE else android.graphics.Color.parseColor("#B8B8C0")
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = label,
                            color = if (isHighlighted) Color.White else Color.White.copy(alpha = 0.72f),
                            fontSize = 10.5.sp,
                            fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Medium,
                            fontFamily = fontFamily,
                            maxLines = 1,
                            modifier = Modifier.graphicsLayer {
                                val e = expandAnim.value
                                alpha = e
                                scaleX = 0.88f + 0.12f * e
                                scaleY = 0.88f + 0.12f * e
                            }
                        )
                    }
                }
            }
        }
    }
}

// =============================================================================
// TAB 0: PLAY TAB
// =============================================================================

@Composable
fun PlayTabContent(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    aiDifficulty: Int,
    selectedEngineId: String,
    engineCatalogVersion: Int,
    hasSavedGame: Boolean,
    savedGameSummary: String,
    onOpenAiPicker: () -> Unit,
    onOpenOnlineMultiplayer: () -> Unit = {},
    onStartQuickVsBot: () -> Unit,
    onStartPassAndPlay: () -> Unit,
    onStartFreestyle: () -> Unit,
    onResumeSavedMatch: () -> Unit
) {
    val context = LocalContext.current
    val activeEngine = remember(selectedEngineId) { EngineDownloader.findEngineById(selectedEngineId) }
    val installedCount = remember(engineCatalogVersion) { EngineDownloader.countInstalledEngines(context) }
    val totalCatalogCount = remember { EngineDownloader.getEngineCatalog().size }

    LiquidSectionLabel(text = "CONTINUE PLAYING", fontFamily = fontFamily)

    // Full-Width Apple Soft Clear Glass Rectangle Card for Resume Game
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidBouncyClick(pressedScale = 0.96f) {
                if (hasSavedGame) onResumeSavedMatch() else onStartQuickVsBot()
            }
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = RoundedCornerShape(24.dp),
                cornerRadius = 24.dp,
                tintColor = Color.White,
                surfaceAlpha = 0.13f,
                blurRadius = 22.dp,
                refractionHeight = 10.dp,
                refractionAmount = 18.dp
            )
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(uiChipBg(), RoundedCornerShape(15.dp)),
            contentAlignment = Alignment.Center
        ) {
            AndroidSymbolIcon(symbolName = AppleSymbolView.SYM_PLAY, size = 23.dp, iconColor = uiIconColorInt())
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Resume Game",
                color = uiPrimaryText(),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily,
                letterSpacing = (-0.3).sp
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = if (hasSavedGame) savedGameSummary else "No saved match yet • Tap to quick start",
                color = uiSecondaryText(),
                fontSize = 12.sp,
                fontFamily = fontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Box(
            modifier = Modifier
                .background(uiChipBg(), RoundedCornerShape(50.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (hasSavedGame) "Resume" else "Start",
                color = uiPrimaryText(),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily
            )
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    LiquidSectionLabel(text = "PLAY CHESS", fontFamily = fontFamily)

    // Full-Width Online Multiplayer "Play on Lichess" Card (iPhone System Colors)
    val lichessCardBlue = iosBlue()
    val lichessCardGreen = iosGreen()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidBouncyClick(pressedScale = 0.96f, onClick = onOpenOnlineMultiplayer)
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = RoundedCornerShape(24.dp),
                cornerRadius = 24.dp,
                tintColor = lichessCardBlue,
                surfaceAlpha = 0.16f,
                blurRadius = 22.dp,
                refractionHeight = 10.dp,
                refractionAmount = 18.dp
            )
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .background(lichessCardGreen, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            AndroidSymbolIcon(
                symbolName = AppleSymbolView.SYM_PERSONS,
                size = 23.dp,
                iconColor = android.graphics.Color.WHITE
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Play on Lichess",
                color = uiPrimaryText(),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .background(iosControlBg(), RoundedCornerShape(50.dp))
                        .border(0.8.dp, iosHairlineBorder(), RoundedCornerShape(50.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.5.dp)
                            .background(lichessCardGreen, CircleShape)
                    )
                    Text(
                        text = "LICHESS",
                        color = lichessCardGreen,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Text(
                    text = "Rapid & Classical",
                    color = uiSecondaryText(),
                    fontSize = 11.5.sp,
                    fontFamily = fontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box(
            modifier = Modifier
                .background(lichessCardBlue, RoundedCornerShape(50.dp))
                .padding(horizontal = 11.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Matchmaking",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily,
                maxLines = 1,
                softWrap = false
            )
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    val shortEngineName = remember(activeEngine) {
        when {
            activeEngine.displayName.startsWith("Stockfish 19") -> "Stockfish 19"
            activeEngine.displayName.startsWith("Stockfish 10") -> "Stockfish 10"
            activeEngine.displayName.startsWith("Lozza") -> "Lozza UCI"
            else -> activeEngine.displayName
        }
    }

    // Row 1: Play vs Bot (Square) + Player vs Player (Square)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        LiquidGlassSquareCard(
            backdrop = backdrop,
            symbolName = AppleSymbolView.SYM_CPU,
            title = "Play vs Bot",
            smallDetail = "$shortEngineName • ${SoundAndSettingsManager.getDifficultyLabel(aiDifficulty)}",
            fontFamily = fontFamily,
            onClick = onOpenAiPicker,
            modifier = Modifier.weight(1f)
        )
        LiquidGlassSquareCard(
            backdrop = backdrop,
            symbolName = AppleSymbolView.SYM_PERSONS,
            title = "Player vs Player",
            smallDetail = "2P Offline",
            fontFamily = fontFamily,
            onClick = onStartPassAndPlay,
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Row 2: Freestyle (Square) + Quick Match (Square)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        LiquidGlassSquareCard(
            backdrop = backdrop,
            symbolName = AppleSymbolView.SYM_SPARKLES,
            title = "Freestyle",
            smallDetail = "Free Setup",
            fontFamily = fontFamily,
            onClick = onStartFreestyle,
            modifier = Modifier.weight(1f)
        )
        LiquidGlassSquareCard(
            backdrop = backdrop,
            symbolName = AppleSymbolView.SYM_PLAY,
            title = "Quick Match",
            smallDetail = "Instant Game",
            fontFamily = fontFamily,
            onClick = onStartQuickVsBot,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun LiquidGlassSquareCard(
    backdrop: Backdrop,
    symbolName: String? = null,
    glyphText: String? = null,
    title: String,
    smallDetail: String? = null,
    fontFamily: FontFamily,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .aspectRatio(1f)
            .liquidBouncyClick(pressedScale = 0.94f, onClick = onClick)
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = RoundedCornerShape(28.dp),
                cornerRadius = 28.dp,
                tintColor = Color.White,
                surfaceAlpha = 0.11f,
                blurRadius = 18.dp,
                refractionHeight = 10.dp,
                refractionAmount = 18.dp
            )
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .background(uiChipBg(), RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (glyphText != null) {
                Text(text = glyphText, fontSize = 28.sp, color = uiPrimaryText())
            } else if (symbolName != null) {
                AndroidSymbolIcon(symbolName = symbolName, size = 27.dp, iconColor = uiIconColorInt())
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = title,
            color = uiPrimaryText(),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = fontFamily,
            letterSpacing = (-0.3).sp,
            textAlign = TextAlign.Center,
            maxLines = 1
        )

        if (!smallDetail.isNullOrEmpty()) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = smallDetail,
                color = uiSecondaryText(),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = fontFamily,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

// =============================================================================
// TAB 1: HISTORY TAB (WITH ANALYZE TOOL ON MOST RECENT PREVIOUS GAME ONLY)
// =============================================================================

@Composable
fun HistoryTabContent(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    trigger: Int,
    localHistoryGames: List<LocalHistoryDb.GameRecord> = emptyList(),
    onLoadLocalHistoryGame: (Long) -> Unit = {},
    onDeleteLocalHistoryGame: (Long) -> Unit = {},
    onLoadHistoryState: (String) -> Unit,
    onAnalyzePreviousGame: () -> Unit,
    onClearHistory: () -> Unit
) {
    val historyList = remember(trigger) { settingsManager.matchHistoryList }
    val hasPrevGameAnalysis = remember(trigger) { settingsManager.hasLastGameAnalysisLog() }
    val reduceMotion = LocalReduceAnimations.current
    val scope = rememberCoroutineScope()
    var isClearingHistory by remember { mutableStateOf(false) }
    val clearAnim = remember { Animatable(0f) }
    val emptyAppearAnim = remember { Animatable(1f) }
    val clearParticles = remember {
        List(28) { i ->
            val fx = ((i * 37 + 19) % 100) / 100f
            val fy = ((i * 53 + 11) % 100) / 100f
            val delay = ((i * 17) % 35) / 100f
            val speedY = 0.22f + ((i * 29) % 30) / 100f
            val driftX = (((i * 41) % 24) - 12) / 100f
            val rDp = 1.8f + ((i * 13) % 3) * 0.9f
            floatArrayOf(fx, fy, delay, speedY, driftX, rDp)
        }
    }

    val startClearAnimation: () -> Unit = {
        if (!isClearingHistory && (localHistoryGames.isNotEmpty() || historyList.isNotEmpty())) {
            settingsManager.playClickSound()
            settingsManager.vibrate(14)
            isClearingHistory = true
            scope.launch {
                clearAnim.snapTo(0f)
                val clearMs = if (reduceMotion) 140 else 420
                clearAnim.animateTo(1f, tween(durationMillis = clearMs, easing = FastOutSlowInEasing))
                emptyAppearAnim.snapTo(0f)
                onClearHistory()
                isClearingHistory = false
                clearAnim.snapTo(0f)
                emptyAppearAnim.animateTo(
                    1f,
                    tween(durationMillis = if (reduceMotion) 120 else 280, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    if (settingsManager.hasSavedGame()) {
        LiquidSectionLabel(text = "CURRENT SAVED MATCH", fontFamily = fontFamily)
        LiquidGlassNavigationCard(
            backdrop = backdrop,
            symbolName = AppleSymbolView.SYM_PLAY,
            tintColor = accentColor,
            title = "Active Auto-Saved Match",
            subtitle = settingsManager.savedGameSummary,
            fontFamily = fontFamily,
            onClick = { onLoadHistoryState("") }
        )
        Spacer(modifier = Modifier.height(10.dp))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val p = clearAnim.value
                alpha = (1f - p * 1.4f).coerceIn(0f, 1f)
                translationY = -p * 10f
            },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val totalShown = if (localHistoryGames.isNotEmpty()) localHistoryGames.size else historyList.size
        LiquidSectionLabel(text = "COMPLETED GAMES ($totalShown)", fontFamily = fontFamily)
        if (localHistoryGames.isNotEmpty() || historyList.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .liquidBouncyClick(pressedScale = if (isClearingHistory) 1f else 0.94f) {
                        startClearAnimation()
                    }
                    .ios26LiquidGlass(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(50.dp),
                        cornerRadius = 50.dp,
                        tintColor = Color(0xFFF43F5E),
                        surfaceAlpha = 0.18f
                    )
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (isClearingHistory) "Clearing..." else "Clear All",
                    color = uiPrimaryText(),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
            }
        }
    }

    if (localHistoryGames.isEmpty() && historyList.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .graphicsLayer {
                    val e = emptyAppearAnim.value
                    alpha = e
                    val s = 0.94f + 0.06f * e
                    scaleX = s
                    scaleY = s
                }
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(24.dp),
                    cornerRadius = 24.dp,
                    tintColor = accentColor,
                    surfaceAlpha = 0.15f
                )
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AndroidSymbolIcon(symbolName = AppleSymbolView.SYM_HISTORY, size = 38.dp, iconColor = uiIconColorInt())
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "No Games Yet",
                color = uiPrimaryText(),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Finish any offline or Lichess match to save it to local SQLite storage for post-game Stockfish review.",
                color = uiSecondaryText(),
                fontSize = 13.sp,
                fontFamily = fontFamily,
                textAlign = TextAlign.Center
            )
        }
    } else {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                var cardIdx = 0
                if (localHistoryGames.isNotEmpty()) {
                    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
                    localHistoryGames.forEach { rec ->
                        val animOrder = cardIdx++
                        val modeBadge = when (rec.mode) {
                            LocalProfileManager.MODE_LICHESS -> "LICHESS"
                            LocalProfileManager.MODE_PASS_AND_PLAY -> "PASS & PLAY"
                            LocalProfileManager.MODE_FREESTYLE -> "FREESTYLE"
                            else -> "VS STOCKFISH"
                        }
                        val dateLabel = remember(rec.timestamp) { dateFmt.format(Date(rec.timestamp)) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                                .graphicsLayer {
                                    val p = clearAnim.value
                                    val delayFrac = (animOrder.coerceAtMost(5)) * 0.075f
                                    val span = (1f - delayFrac).coerceAtLeast(0.35f)
                                    val localT = ((p - delayFrac) / span).coerceIn(0f, 1f)
                                    val eased = localT * (2f - localT)
                                    alpha = 1f - eased
                                    translationX = eased * (if (animOrder % 2 == 0) 64f else 48f)
                                    translationY = -eased * 22f
                                    scaleX = 1f - 0.08f * eased
                                    scaleY = 1f - 0.12f * eased
                                }
                                .liquidBouncyClick {
                                    if (!isClearingHistory) onLoadLocalHistoryGame(rec.id)
                                }
                                .ios26LiquidGlass(
                                    backdrop = backdrop,
                                    shape = RoundedCornerShape(22.dp),
                                    cornerRadius = 22.dp,
                                    tintColor = if (rec.mode == LocalProfileManager.MODE_LICHESS) Color(0xFF30D158) else accentColor,
                                    surfaceAlpha = 0.16f
                                )
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .ios26LiquidGlass(
                                        backdrop = backdrop,
                                        shape = RoundedCornerShape(14.dp),
                                        cornerRadius = 14.dp,
                                        tintColor = accentColor,
                                        surfaceAlpha = 0.24f
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = rec.result,
                                    color = uiPrimaryText(),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = fontFamily
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${rec.whiteName} vs ${rec.blackName}",
                                    color = uiPrimaryText(),
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = fontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "$modeBadge  •  ${rec.moveCount} plies  •  $dateLabel",
                                    color = uiSecondaryText(),
                                    fontSize = 11.5.sp,
                                    fontFamily = fontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Tap to load & analyze with Stockfish",
                                    color = Color(0xFF30D158),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = fontFamily
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            LiquidGlassSymbolCircleButton(
                                backdrop = backdrop,
                                symbolName = AppleSymbolView.SYM_CLOSE,
                                tintColor = Color(0xFFF43F5E),
                                size = 30.dp,
                                enabled = !isClearingHistory,
                                onClick = { onDeleteLocalHistoryGame(rec.id) }
                            )
                        }
                    }
                }

                historyList.forEachIndexed { index, item ->
                    val animOrder = cardIdx++
                    val isMostRecentPreviousGame = (index == 0)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                            .graphicsLayer {
                                val p = clearAnim.value
                                val delayFrac = (animOrder.coerceAtMost(5)) * 0.075f
                                val span = (1f - delayFrac).coerceAtLeast(0.35f)
                                val localT = ((p - delayFrac) / span).coerceIn(0f, 1f)
                                val eased = localT * (2f - localT)
                                alpha = 1f - eased
                                translationX = eased * (if (animOrder % 2 == 0) 64f else 48f)
                                translationY = -eased * 22f
                                scaleX = 1f - 0.08f * eased
                                scaleY = 1f - 0.12f * eased
                            }
                            .ios26LiquidGlass(
                                backdrop = backdrop,
                                shape = RoundedCornerShape(24.dp),
                                cornerRadius = 24.dp,
                                tintColor = accentColor,
                                surfaceAlpha = 0.16f
                            )
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidBouncyClick {
                                    if (!isClearingHistory) onLoadHistoryState(item.serializedState)
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .ios26LiquidGlass(
                                        backdrop = backdrop,
                                        shape = RoundedCornerShape(15.dp),
                                        cornerRadius = 15.dp,
                                        tintColor = accentColor,
                                        surfaceAlpha = 0.26f
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                AndroidSymbolIcon(symbolName = AppleSymbolView.SYM_HISTORY, size = 24.dp, iconColor = uiIconColorInt())
                            }

                            Spacer(modifier = Modifier.width(15.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${item.title}  •  ${item.badge}",
                                    color = uiPrimaryText(),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = fontFamily
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = item.subtitle,
                                    color = uiSecondaryText(),
                                    fontSize = 12.5.sp,
                                    fontFamily = fontFamily
                                )
                            }

                            AndroidSymbolIcon(symbolName = AppleSymbolView.SYM_CHEVRON_RIGHT, size = 18.dp, iconColor = uiIconColorInt())
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Analyze Tool ONLY active on the Most Recent Previous Game (index == 0)
                        if (isMostRecentPreviousGame && hasPrevGameAnalysis) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidBouncyClick {
                                        if (!isClearingHistory) onAnalyzePreviousGame()
                                    }
                                    .ios26LiquidGlass(
                                        backdrop = backdrop,
                                        shape = RoundedCornerShape(16.dp),
                                        cornerRadius = 16.dp,
                                        tintColor = Color(0xFF30D158),
                                        surfaceAlpha = 0.25f
                                    )
                                    .padding(vertical = 10.dp, horizontal = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Analyze Previous Game",
                                    color = uiPrimaryText(),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = fontFamily
                                )
                            }
                        } else {
                            Text(
                                text = "Move Analysis available for most recent previous game only",
                                color = uiSecondaryText().copy(alpha = 0.72f),
                                fontSize = 11.sp,
                                fontFamily = fontFamily
                            )
                        }
                    }
                }
            }

            if (isClearingHistory && !reduceMotion) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val p = clearAnim.value
                    val w = size.width
                    val h = size.height
                    for (pt in clearParticles) {
                        val localT = ((p - pt[2]) / (1f - pt[2]).coerceAtLeast(0.25f)).coerceIn(0f, 1f)
                        if (localT <= 0f || localT >= 1f) continue
                        val particleAlpha = sin(localT * Math.PI).toFloat() * 0.78f
                        val px = (pt[0] + pt[4] * localT) * w
                        val py = (pt[1] - pt[3] * localT) * h
                        val radius = pt[5].dp.toPx() * (1f - localT * 0.45f)
                        drawCircle(
                            color = Color(0xFFF43F5E).copy(alpha = particleAlpha),
                            radius = radius,
                            center = Offset(px, py)
                        )
                    }
                }
            }
        }
    }
}

// =============================================================================
// TAB 2: PROFILE TAB
// =============================================================================

@Composable
fun ProfileTabContent(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    trigger: Int,
    lowProcessorAmoledMode: Boolean,
    nothingLightMode: Boolean,
    woodStyle: Int,
    pieceStyle: Int = 0,
    bannerBgId: Int = 0,
    bannerPieceId: Int = 0,
    bannerPieceWhite: Boolean = true,
    bannerPieceStyle: Int = 0,
    onOpenBannerCustomizer: () -> Unit = {},
    aiDifficulty: Int,
    selectedEngineId: String,
    showPreferredSetup: Boolean,
    showManageProfile: Boolean = false,
    localProfile: LocalProfileManager.ProfileSnapshot,
    isLichessLinked: Boolean = false,
    isMissingChallengeScope: Boolean = false,
    lichessAccount: TokenVault.LichessAccountSummary? = null,
    lichessStatusMessage: String? = null,
    isAuthBusy: Boolean = false,
    onOpenManageProfile: () -> Unit = {},
    onShowManageProfileChanged: (Boolean) -> Unit = {},
    onOpenPlayLichess: () -> Unit = {},
    onSaveLocalProfile: (String, Int, String) -> Unit = { _, _, _ -> },
    onLoginWithLichess: () -> Unit = {},
    onRefreshLichessAccount: () -> Unit = {},
    onDisconnectLichess: () -> Unit = {},
    onShowPreferredSetupChanged: (Boolean) -> Unit,
    onOpenEnginePicker: () -> Unit,
    onWoodChanged: (Int) -> Unit,
    onPieceStyleChanged: (Int) -> Unit = {},
    onNothingLightModeChanged: (Boolean) -> Unit,
    onDifficultyChanged: (Int) -> Unit,
    onQuickStartMatch: () -> Unit,
    onSelectAchievementMedal: (AchievementMedalProgress) -> Unit = {}
) {
    val activeEngine = remember(selectedEngineId) { EngineDownloader.findEngineById(selectedEngineId) }
    val primaryText = uiPrimaryText()
    val secondaryText = uiSecondaryText()
    val cardRadius = if (lowProcessorAmoledMode) 20.dp else 24.dp

    if (showManageProfile) {
        ManageProfileSubPageContent(
            backdrop = backdrop,
            settingsManager = settingsManager,
            accentColor = accentColor,
            fontFamily = fontFamily,
            lowProcessorAmoledMode = lowProcessorAmoledMode,
            localProfile = localProfile,
            isLichessLinked = isLichessLinked,
            lichessAccount = lichessAccount,
            isMissingChallengeScope = isMissingChallengeScope,
            lichessStatusMessage = lichessStatusMessage,
            isBusy = isAuthBusy,
            onBackToProfile = { onShowManageProfileChanged(false) },
            onSaveLocalProfile = onSaveLocalProfile,
            onLoginWithLichess = onLoginWithLichess,
            onRefreshLichessAccount = onRefreshLichessAccount,
            onDisconnectLichess = onDisconnectLichess
        )
        return
    }

    // =========================================================================
    // PREFERRED SETUP SUB-PAGE (WHEN "PREFERRED SETUP" CARD IS TAPPED)
    // =========================================================================
    if (showPreferredSetup) {
        val backTintColor = if (lowProcessorAmoledMode) Color(0xFFD71921) else Color(0xFF4AA8FF)
        val backTintInt = if (lowProcessorAmoledMode) {
            android.graphics.Color.parseColor("#D71921")
        } else {
            android.graphics.Color.parseColor("#4AA8FF")
        }

        // Apple iOS 26 Style Navigation Header (< Profile + Preferred Setup)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .liquidBouncyClick(pressedScale = 0.90f, highlightCornerRadius = 50.dp) {
                        onShowPreferredSetupChanged(false)
                    }
                    .ios26LiquidGlass(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(50.dp),
                        cornerRadius = 50.dp,
                        tintColor = Color.White,
                        surfaceAlpha = 0.16f,
                        blurRadius = 18.dp,
                        refractionHeight = 8.dp,
                        refractionAmount = 16.dp
                    )
                    .padding(start = 10.dp, end = 14.dp, top = 9.dp, bottom = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AndroidSymbolIcon(
                    symbolName = AppleSymbolView.SYM_BACK,
                    size = 18.dp,
                    iconColor = backTintInt
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "Profile",
                    color = backTintColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = "Preferred Setup",
                color = primaryText,
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
        }

        // Preferred Engine Selector Card
        LiquidSectionLabel(text = "CHESS ENGINE", fontFamily = fontFamily)
        LiquidGlassNavigationCard(
            backdrop = backdrop,
            symbolName = AppleSymbolView.SYM_CPU,
            tintColor = accentColor,
            title = activeEngine.displayName,
            subtitle = "${activeEngine.thinkingStyle} • ${activeEngine.eloRange} • Tap to change",
            fontFamily = fontFamily,
            onClick = onOpenEnginePicker
        )

        // Board & AI Thinking Rank Card
        LiquidSectionLabel(text = "BOARD & THINKING RANK", fontFamily = fontFamily)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(cardRadius),
                    cornerRadius = cardRadius,
                    tintColor = accentColor,
                    surfaceAlpha = 0.16f
                )
                .padding(16.dp)
        ) {
            LiveBoardStylePreviewCard(
                boardStyle = woodStyle,
                pieceStyle = pieceStyle,
                lowProcessorAmoledMode = lowProcessorAmoledMode,
                nothingLightMode = nothingLightMode,
                accentColor = accentColor,
                fontFamily = fontFamily
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (lowProcessorAmoledMode) {
                Text("Minimal Theme", color = primaryText, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                Spacer(modifier = Modifier.height(6.dp))
                LiquidSegmentedPicker(
                    backdrop = backdrop,
                    options = listOf("Dark Mode", "Light Mode"),
                    selectedIndex = if (nothingLightMode) 1 else 0,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    onSelect = { idx ->
                        settingsManager.playClickSound()
                        onNothingLightModeChanged(idx == 1)
                    }
                )
            } else {
                Text("Board Style", color = primaryText, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                Spacer(modifier = Modifier.height(8.dp))
                BoardStyleSwatchPicker(
                    selectedBoardStyle = woodStyle,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    onSelectBoardStyle = {
                        settingsManager.playClickSound()
                        onWoodChanged(it)
                    }
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text("Chess Pieces Style", color = primaryText, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
            Spacer(modifier = Modifier.height(8.dp))
            PieceStyleShowcasePicker(
                selectedPieceStyle = pieceStyle,
                boardStyle = woodStyle,
                lowProcessorAmoledMode = lowProcessorAmoledMode,
                nothingLightMode = nothingLightMode,
                accentColor = accentColor,
                fontFamily = fontFamily,
                onSelectPieceStyle = {
                    settingsManager.playClickSound()
                    onPieceStyleChanged(it)
                }
            )

            Spacer(modifier = Modifier.height(16.dp))
            Text("Preferred Opponent Rank", color = primaryText, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
            Text(
                text = SoundAndSettingsManager.getDifficultySubtitle(aiDifficulty),
                color = secondaryText,
                fontSize = 12.sp,
                fontFamily = fontFamily
            )
            Spacer(modifier = Modifier.height(8.dp))

            IceGlassDifficultyPicker(
                backdrop = backdrop,
                settingsManager = settingsManager,
                engineId = selectedEngineId,
                selectedDifficulty = aiDifficulty,
                accentColor = accentColor,
                fontFamily = fontFamily,
                onSelectUnlocked = { level ->
                    settingsManager.playClickSound()
                    onDifficultyChanged(level)
                }
            )

            Spacer(modifier = Modifier.height(18.dp))
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                AppleBlueLiquidPlayButton(
                    backdrop = backdrop,
                    label = "Play",
                    showPlayIcon = true,
                    fontFamily = fontFamily,
                    onClick = {
                        settingsManager.playClickSound()
                        onQuickStartMatch()
                    }
                )
            }
        }
        return
    }

    val played = remember(trigger) { settingsManager.gamesPlayed }
    val won = remember(trigger) { settingsManager.gamesWon }
    val lost = remember(trigger) { settingsManager.gamesLost }
    val drawn = remember(trigger) { settingsManager.gamesDrawn }
    val streak = remember(trigger) { settingsManager.winStreak }
    val elo = remember(trigger) { settingsManager.playerElo }
    val rankBadge = remember(trigger) { settingsManager.playerTitleBadge }
    val winRate = if (played > 0) ((won * 100) / played) else 100
    val progression = remember(localProfile, trigger) {
        ChesseraProgressionEngine.evaluate(localProfile, settingsManager)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = RoundedCornerShape(24.dp),
                cornerRadius = 24.dp,
                tintColor = accentColor,
                surfaceAlpha = 0.17f
            )
            .clip(RoundedCornerShape(24.dp)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ProfileBannerArtwork(
            bannerBgId = bannerBgId,
            bannerPieceId = bannerPieceId,
            bannerPieceWhite = bannerPieceWhite,
            bannerPieceStyle = bannerPieceStyle,
            fontFamily = fontFamily,
            badgePillText = "ELO $elo",
            showEditButton = true,
            onEditClick = onOpenBannerCustomizer,
            bannerHeight = 138.dp,
            cornerShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LocalProfileAvatarCircle(
                    initials = localProfile.initials,
                    accentColorArgb = localProfile.accentColorArgb,
                    size = 40.dp,
                    fontFamily = fontFamily
                )
                Text(
                    text = localProfile.displayName,
                    color = uiPrimaryText(),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    letterSpacing = (-0.5).sp
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "$rankBadge  •  ELO $elo  •  ${localProfile.preferredBoardMode} Preferred",
                color = accentColor,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily
            )
            ProfileAccountActionSection(
                localProfile = localProfile,
                isLichessLinked = isLichessLinked,
                lichessAccount = lichessAccount,
                isMissingChallengeScope = isMissingChallengeScope,
                isBusy = isAuthBusy,
                accentColor = accentColor,
                fontFamily = fontFamily,
                onOpenManageProfile = onOpenManageProfile,
                onOpenPlayLichess = onOpenPlayLichess,
                onLoginWithLichess = onLoginWithLichess,
                onDisconnectLichess = onDisconnectLichess
            )
        }
    }

    ProfileLevelAndAchievementsSection(
        backdrop = backdrop,
        settingsManager = settingsManager,
        progression = progression,
        accentColor = accentColor,
        fontFamily = fontFamily,
        lowProcessorAmoledMode = lowProcessorAmoledMode,
        nothingLightMode = nothingLightMode,
        onSelectMedal = onSelectAchievementMedal
    )

    Spacer(modifier = Modifier.height(18.dp))
    LiquidSectionLabel(text = "LICHESS ONLINE", fontFamily = fontFamily)

    val lichessCardSubtitle = if (isLichessLinked && lichessAccount != null) {
        "${lichessAccount.username} • ${buildLichessRatingSummary(lichessAccount)} • Tap to Play"
    } else {
        "Optional OAuth2 PKCE • Rapid (10+5, 15+10) & Classical (20+0)"
    }

    LiquidGlassNavigationCard(
        backdrop = backdrop,
        symbolName = AppleSymbolView.SYM_PERSONS,
        tintColor = iosGreen(),
        title = "Play on Lichess",
        subtitle = lichessCardSubtitle,
        fontFamily = fontFamily,
        onClick = onOpenPlayLichess
    )

    Spacer(modifier = Modifier.height(18.dp))
    LiquidSectionLabel(text = "CAREER STATISTICS", fontFamily = fontFamily)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ProfileStatBentoCard(
            backdrop = backdrop,
            title = "ELO Rating",
            value = "$elo",
            subtitle = rankBadge,
            tintColor = accentColor,
            fontFamily = fontFamily,
            modifier = Modifier.weight(1f)
        )
        ProfileStatBentoCard(
            backdrop = backdrop,
            title = "Win Rate",
            value = "$winRate%",
            subtitle = "$won Wins / $played Played",
            tintColor = Color(0xFF30D158),
            fontFamily = fontFamily,
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(modifier = Modifier.height(12.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ProfileStatBentoCard(
            backdrop = backdrop,
            title = "Win Streak",
            value = "$streak",
            subtitle = "Consecutive Wins",
            tintColor = Color(0xFFFF9F0A),
            fontFamily = fontFamily,
            modifier = Modifier.weight(1f)
        )
        ProfileStatBentoCard(
            backdrop = backdrop,
            title = "Draws & Losses",
            value = "$drawn / $lost",
            subtitle = "Draws / Defeats",
            tintColor = Color(0xFFD97706),
            fontFamily = fontFamily,
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(modifier = Modifier.height(18.dp))
    LiquidSectionLabel(text = "EQUIPMENT & ENGINE", fontFamily = fontFamily)

    val boardFinishLabel = if (lowProcessorAmoledMode) {
        if (nothingLightMode) "Nothing Light" else "Nothing Dark"
    } else {
        "${settingsManager.woodStyleLabel} Board"
    }

    LiquidGlassNavigationCard(
        backdrop = backdrop,
        symbolName = AppleSymbolView.SYM_CPU,
        tintColor = accentColor,
        title = "Preferred Setup",
        subtitle = "$boardFinishLabel • ${settingsManager.pieceStyleLabel} • ${activeEngine.displayName}",
        fontFamily = fontFamily,
        onClick = {
            onShowPreferredSetupChanged(true)
        }
    )
}

@Composable
fun ProfileStatBentoCard(
    backdrop: Backdrop,
    title: String,
    value: String,
    subtitle: String,
    tintColor: Color,
    fontFamily: FontFamily,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = RoundedCornerShape(24.dp),
                cornerRadius = 24.dp,
                tintColor = tintColor,
                surfaceAlpha = 0.16f
            )
            .padding(18.dp)
    ) {
        Text(
            text = title,
            color = if (isNothingLightTheme()) Color(0xFF555560) else Color(0xFFF5D7B2),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = fontFamily
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            color = uiPrimaryText(),
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = fontFamily,
            letterSpacing = (-0.6).sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            color = uiSecondaryText(),
            fontSize = 11.5.sp,
            fontFamily = fontFamily
        )
    }
}

// =============================================================================
// TAB 3: SETTINGS TAB IN TRAY (AUTO TINT BY 3D LIGHTING AMBIENCE)
// =============================================================================

@Composable
fun SettingsTabContent(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    trigger: Int = 0,
    activeSettingsCard: String?,
    onActiveSettingsCardChanged: (String?) -> Unit,
    localProfile: LocalProfileManager.ProfileSnapshot,
    isLichessLinked: Boolean = false,
    lichessAccount: TokenVault.LichessAccountSummary? = null,
    onOpenAccountAuth: () -> Unit = {},
    lowProcessorAmoledMode: Boolean,
    nothingLightMode: Boolean,
    reduceAnimations: Boolean,
    reduceGlassEffect: Boolean,
    pauseAmbientLighting: Boolean,
    useBitChordTabTray: Boolean = true,
    onUseBitChordTabTrayChanged: (Boolean) -> Unit = {},
    minimalSwipeableTray: Boolean = true,
    onMinimalSwipeableTrayChanged: (Boolean) -> Unit = {},
    appearanceMode: Int,
    fontStyle: Int,
    woodStyle: Int,
    pieceStyle: Int = 0,
    aiDifficulty: Int,
    selectedEngineId: String,
    downloadingEngineId: String?,
    isDownloadConnecting: Boolean,
    downloadProgressText: String,
    downloadProgressFraction: Float,
    pausedDownloadEngineId: String?,
    pausedDownloadProgressText: String,
    pausedDownloadProgressFraction: Float,
    engineCatalogVersion: Int,
    onDownloadEngine: (String) -> Unit,
    onPauseEngine: (String) -> Unit,
    onRequestDeleteEngine: (EngineDownloader.EngineSpec) -> Unit,
    isBoard3DInstalled: Boolean,
    isDownloadingBoard3D: Boolean,
    isBoard3DConnecting: Boolean,
    board3DProgressText: String,
    board3DProgressFraction: Float,
    isBoard3DPaused: Boolean,
    board3DPausedProgressText: String,
    board3DPausedProgressFraction: Float,
    board3DError: String?,
    board3DVersion: Int,
    onDownloadBoard3D: () -> Unit,
    onPauseBoard3D: () -> Unit,
    onRequestDeleteBoard3D: () -> Unit,
    onWoodenPieces3DChanged: (Boolean) -> Unit = {},
    onCameraLocked3DChanged: (Boolean) -> Unit = {},
    onLowProcessorAmoledChanged: (Boolean) -> Unit,
    onNothingLightModeChanged: (Boolean) -> Unit,
    onReduceAnimationsChanged: (Boolean) -> Unit,
    onReduceGlassEffectChanged: (Boolean) -> Unit,
    onPauseAmbientLightingChanged: (Boolean) -> Unit,
    onAppearanceChanged: (Int) -> Unit,
    onFontChanged: (Int) -> Unit,
    onWoodChanged: (Int) -> Unit,
    onPieceStyleChanged: (Int) -> Unit = {},
    onDifficultyChanged: (Int) -> Unit,
    logoBgId: Int = 0,
    logoPieceId: Int = 0,
    logoPieceWhite: Boolean = true,
    logoPieceStyle: Int = 0,
    onOpenLogoCustomizer: () -> Unit = {},
    onReplayIntro: () -> Unit = {},
    onUpdateAvailableFound: (ChesseraReleaseUpdate) -> Unit = {},
    onSettingsImported: () -> Unit = {}
) {
    var soundVolume by remember(trigger) { mutableIntStateOf(settingsManager.soundVolume) }
    var soundEnabled by remember(trigger) { mutableStateOf(settingsManager.isSoundEnabled) }
    var vibrationEnabled by remember(trigger) { mutableStateOf(settingsManager.isVibrationEnabled) }
    var hapticIntensity by remember(trigger) { mutableIntStateOf(settingsManager.hapticIntensity) }
    var autoSaveEnabled by remember(trigger) { mutableStateOf(settingsManager.isAutoSaveEnabled) }
    var showLegalMoves by remember(trigger) { mutableStateOf(settingsManager.isShowLegalMoves) }
    var showCoordinates by remember(trigger) { mutableStateOf(settingsManager.isShowCoordinates) }
    var pvpOppositePieces by remember(trigger) { mutableStateOf(settingsManager.isPvpOppositePieces) }
    var pvp3DAutoRotate by remember(trigger) { mutableStateOf(settingsManager.isPvp3DAutoRotate) }
    var woodenPieces3D by remember(trigger) { mutableStateOf(settingsManager.isWoodenPieces3D) }
    var board3DRotationMode by remember(trigger) { mutableIntStateOf(settingsManager.board3DRotationMode) }
    var board3DLockCamera by remember(trigger) { mutableStateOf(settingsManager.isBoard3DLockCamera) }

    val settingsContext = LocalContext.current
    val localProfileManager = remember(settingsContext) { LocalProfileManager(settingsContext) }
    var backupStatusText by remember { mutableStateOf<String?>(null) }
    var backupStatusError by remember { mutableStateOf(false) }

    val exportSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                val json = settingsManager.exportSettingsToJson(localProfileManager)
                settingsContext.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                } ?: throw IllegalStateException("Unable to open destination file.")
                backupStatusError = false
                backupStatusText = "Settings exported successfully."
            } catch (e: Exception) {
                backupStatusError = true
                backupStatusText = "Export failed: ${e.message ?: "Unable to write file"}"
            }
        }
    }

    val importSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val raw = settingsContext.contentResolver.openInputStream(uri)?.use { input ->
                    val bytes = input.readBytes()
                    if (bytes.size > SettingsBackupCodec.MAX_JSON_BYTES) {
                        throw IllegalArgumentException("File exceeds 256 KB limit.")
                    }
                    String(bytes, Charsets.UTF_8)
                } ?: throw IllegalStateException("Unable to read selected file.")
                val importedCount = settingsManager.importSettingsFromJson(raw, localProfileManager)
                onSettingsImported()
                backupStatusError = false
                backupStatusText = "Imported $importedCount settings successfully."
            } catch (e: Exception) {
                backupStatusError = true
                backupStatusText = e.message ?: "Invalid Chessera settings file."
            }
        }
    }
    val is3DPackDownloaded = remember(board3DVersion, isBoard3DInstalled) {
        Board3DDownloader.isInstalled(settingsContext)
    }

    val cardRadius = if (lowProcessorAmoledMode) 20.dp else 24.dp
    val primaryText = uiPrimaryText()
    val secondaryText = uiSecondaryText()

    // =========================================================================
    // SUB-PAGE VIEW (WHEN A RECTANGULAR SETTINGS CARD IS TAPPED)
    // =========================================================================
    if (activeSettingsCard != null) {
        val pageTitle = when (activeSettingsCard) {
            "appearance" -> if (lowProcessorAmoledMode) "Nothing Appearance" else "Appearance & 3D Wood"
            "downloads", "bots", "board3d" -> "Downloads"
            "sound" -> "Sound & Haptics"
            "gameplay" -> "Gameplay & Auto-Save"
            else -> "About Chessera"
        }

        // Apple iOS 26 Style Navigation Header: Floating Glass Back Pill (< Settings) + Page Title
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val backTintColor = if (lowProcessorAmoledMode) Color(0xFFD71921) else Color(0xFF4AA8FF)
            val backTintInt = if (lowProcessorAmoledMode) {
                android.graphics.Color.parseColor("#D71921")
            } else {
                android.graphics.Color.parseColor("#4AA8FF")
            }

            Row(
                modifier = Modifier
                    .liquidBouncyClick(pressedScale = 0.90f, highlightCornerRadius = 50.dp) {
                        onActiveSettingsCardChanged(null)
                    }
                    .ios26LiquidGlass(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(50.dp),
                        cornerRadius = 50.dp,
                        tintColor = Color.White,
                        surfaceAlpha = 0.16f,
                        blurRadius = 18.dp,
                        refractionHeight = 8.dp,
                        refractionAmount = 16.dp
                    )
                    .padding(start = 10.dp, end = 14.dp, top = 9.dp, bottom = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AndroidSymbolIcon(
                    symbolName = AppleSymbolView.SYM_BACK,
                    size = 18.dp,
                    iconColor = backTintInt
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "Settings",
                    color = backTintColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = pageTitle,
                color = primaryText,
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(cardRadius),
                    cornerRadius = cardRadius,
                    tintColor = accentColor,
                    surfaceAlpha = 0.16f
                )
                .padding(16.dp)
        ) {
            when (activeSettingsCard) {
                "appearance" -> {
                    // Live interactive board preview updates immediately on any board/piece/theme change!
                    LiveBoardStylePreviewCard(
                        boardStyle = woodStyle,
                        pieceStyle = pieceStyle,
                        lowProcessorAmoledMode = lowProcessorAmoledMode,
                        nothingLightMode = nothingLightMode,
                        accentColor = accentColor,
                        fontFamily = fontFamily
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    // Customizable App Logo & Opening Animation Banner Row inside Appearance
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidBouncyClick(pressedScale = 0.97f, highlightCornerRadius = 16.dp) {
                                settingsManager.playClickSound()
                                onOpenLogoCustomizer()
                            }
                            .background(
                                if (lowProcessorAmoledMode && nothingLightMode) Color(0xFFF3F3F7)
                                else Color.White.copy(alpha = 0.08f),
                                RoundedCornerShape(16.dp)
                            )
                            .border(
                                1.dp,
                                if (lowProcessorAmoledMode && nothingLightMode) Color(0xFFD6D6E0)
                                else Color.White.copy(alpha = 0.18f),
                                RoundedCornerShape(16.dp)
                            )
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChesseraBrandLogoEmblem(
                            logoBgId = logoBgId,
                            logoPieceId = logoPieceId,
                            logoPieceWhite = logoPieceWhite,
                            logoPieceStyle = logoPieceStyle,
                            size = 42.dp,
                            cornerRadius = 12.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "App Logo & Opening Animation",
                                color = primaryText,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily
                            )
                            Text(
                                text = "Customize theme, piece & style or preview intro",
                                color = secondaryText,
                                fontSize = 11.5.sp,
                                fontFamily = fontFamily
                            )
                        }
                        AndroidSymbolIcon(
                            symbolName = AppleSymbolView.SYM_CHEVRON_RIGHT,
                            size = 15.dp,
                            iconColor = uiIconColorInt()
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))

                    if (lowProcessorAmoledMode) {
                        // Nothing Minimal UI: Dark Mode / Light Mode + Chess Pieces Style
                        Text("Minimal Theme", color = primaryText, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                        Spacer(modifier = Modifier.height(6.dp))
                        LiquidSegmentedPicker(
                            backdrop = backdrop,
                            options = listOf("Dark Mode", "Light Mode"),
                            selectedIndex = if (nothingLightMode) 1 else 0,
                            accentColor = accentColor,
                            fontFamily = fontFamily,
                            onSelect = { idx ->
                                settingsManager.playClickSound()
                                onNothingLightModeChanged(idx == 1)
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (nothingLightMode) {
                                "Clean matte light theme with reduced blur."
                            } else {
                                "Pure AMOLED dark theme with reduced blur."
                            },
                            color = secondaryText,
                            fontSize = 12.sp,
                            fontFamily = fontFamily,
                            lineHeight = 17.sp
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        LiquidSwitchRow(
                            label = "Swipeable Glass Tray",
                            checked = minimalSwipeableTray,
                            accentColor = accentColor,
                            fontFamily = fontFamily
                        ) { enabled ->
                            settingsManager.playClickSound()
                            onMinimalSwipeableTrayChanged(enabled)
                        }
                        Text(
                            text = if (minimalSwipeableTray) {
                                "Hold and swipe across the floating glass tray to switch tabs."
                            } else {
                                "Static tap-only dock with zero animations."
                            },
                            color = secondaryText,
                            fontSize = 11.5.sp,
                            fontFamily = fontFamily,
                            lineHeight = 15.sp
                        )

                        if (minimalSwipeableTray) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Bottom Tab Tray Style", color = primaryText, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                            Spacer(modifier = Modifier.height(6.dp))
                            LiquidSegmentedPicker(
                                backdrop = backdrop,
                                options = listOf("Classic", "Liquid Lens"),
                                selectedIndex = if (useBitChordTabTray) 1 else 0,
                                accentColor = accentColor,
                                fontFamily = fontFamily,
                                onSelect = { idx ->
                                    settingsManager.playClickSound()
                                    onUseBitChordTabTrayChanged(idx == 1)
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text("Chess Pieces Style", color = primaryText, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                        Spacer(modifier = Modifier.height(8.dp))
                        PieceStyleShowcasePicker(
                            selectedPieceStyle = pieceStyle,
                            boardStyle = woodStyle,
                            lowProcessorAmoledMode = true,
                            nothingLightMode = nothingLightMode,
                            accentColor = accentColor,
                            fontFamily = fontFamily,
                            onSelectPieceStyle = {
                                settingsManager.playClickSound()
                                onPieceStyleChanged(it)
                            }
                        )
                    } else {
                        // Glass UI Appearance Settings: 8 Board Styles + 9 Piece Styles + Lighting + Typography + Optimization
                        Text("Board Style", color = primaryText, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                        Spacer(modifier = Modifier.height(8.dp))
                        BoardStyleSwatchPicker(
                            selectedBoardStyle = woodStyle,
                            accentColor = accentColor,
                            fontFamily = fontFamily,
                            onSelectBoardStyle = {
                                settingsManager.playClickSound()
                                onWoodChanged(it)
                            }
                        )

                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Chess Pieces Style", color = primaryText, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                        Text(
                            text = "Neo • Staunton • Classic • Royal Gold & more",
                            color = secondaryText,
                            fontSize = 11.5.sp,
                            fontFamily = fontFamily
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        PieceStyleShowcasePicker(
                            selectedPieceStyle = pieceStyle,
                            boardStyle = woodStyle,
                            lowProcessorAmoledMode = false,
                            nothingLightMode = false,
                            accentColor = accentColor,
                            fontFamily = fontFamily,
                            onSelectPieceStyle = {
                                settingsManager.playClickSound()
                                onPieceStyleChanged(it)
                            }
                        )

                        Spacer(modifier = Modifier.height(16.dp))
                        Text("3D Table Lighting Ambience", color = primaryText, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                        Spacer(modifier = Modifier.height(6.dp))
                        LiquidSegmentedPicker(
                            backdrop = backdrop,
                            options = listOf("Warm Maple", "Golden Oak", "Crimson"),
                            selectedIndex = appearanceMode,
                            accentColor = accentColor,
                            fontFamily = fontFamily,
                            onSelect = {
                                settingsManager.playClickSound()
                                onAppearanceChanged(it)
                            }
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        Text("Font Style", color = primaryText, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                        Spacer(modifier = Modifier.height(6.dp))
                        LiquidSegmentedPicker(
                            backdrop = backdrop,
                            options = listOf("Default", "Rounded", "Serif"),
                            selectedIndex = fontStyle,
                            accentColor = accentColor,
                            fontFamily = fontFamily,
                            onSelect = {
                                settingsManager.playClickSound()
                                onFontChanged(it)
                            }
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        Text("Bottom Tab Tray Style", color = primaryText, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                        Spacer(modifier = Modifier.height(6.dp))
                        LiquidSegmentedPicker(
                            backdrop = backdrop,
                            options = listOf("Classic", "Liquid Lens"),
                            selectedIndex = if (useBitChordTabTray) 1 else 0,
                            accentColor = accentColor,
                            fontFamily = fontFamily,
                            onSelect = { idx ->
                                settingsManager.playClickSound()
                                onUseBitChordTabTrayChanged(idx == 1)
                            }
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = if (useBitChordTabTray) {
                                "Lifted glass lens pill with smooth spring swipe physics."
                            } else {
                                "Hold-to-expand glass bar with smooth sliding capsule."
                            },
                            color = secondaryText,
                            fontSize = 11.5.sp,
                            fontFamily = fontFamily,
                            lineHeight = 15.sp
                        )

                        Spacer(modifier = Modifier.height(18.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(Color.White.copy(alpha = 0.14f))
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "OPTIMIZATION & GLASS EFFECTS",
                            color = secondaryText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily,
                            letterSpacing = 1.2.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        LiquidSwitchRow("Reduce Animations", reduceAnimations, accentColor, fontFamily) { enabled ->
                            settingsManager.playClickSound()
                            onReduceAnimationsChanged(enabled)
                        }
                        Text(
                            text = "Disables spring bounces, switch stretch & piece slide animations for snappier response.",
                            color = secondaryText,
                            fontSize = 11.5.sp,
                            fontFamily = fontFamily,
                            lineHeight = 15.sp,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )

                        LiquidSwitchRow("Reduce Glass Effect", reduceGlassEffect, accentColor, fontFamily) { enabled ->
                            settingsManager.playClickSound()
                            onReduceGlassEffectChanged(enabled)
                        }
                        Text(
                            text = "Replaces heavy GPU blur & refraction shaders with lightweight frosted glass for higher FPS.",
                            color = secondaryText,
                            fontSize = 11.5.sp,
                            fontFamily = fontFamily,
                            lineHeight = 15.sp,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )

                        LiquidSwitchRow("Pause Ambient Lighting", pauseAmbientLighting, accentColor, fontFamily) { enabled ->
                            settingsManager.playClickSound()
                            onPauseAmbientLightingChanged(enabled)
                        }
                        Text(
                            text = "Freezes continuous 3D table lamp glow drift to reduce idle GPU & battery usage.",
                            color = secondaryText,
                            fontSize = 11.5.sp,
                            fontFamily = fontFamily,
                            lineHeight = 15.sp
                        )
                    }
                }

                "sound" -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Sound Volume", color = primaryText, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                        Text(
                            text = "$soundVolume%",
                            color = if (lowProcessorAmoledMode) Color(0xFFD71921) else Color(0xFF4AA8FF),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }
                    Slider(
                        value = soundVolume.toFloat(),
                        onValueChange = {
                            soundVolume = it.toInt()
                            settingsManager.soundVolume = soundVolume
                        },
                        onValueChangeFinished = {
                            settingsManager.playMoveSound()
                        },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = if (isNothingLightTheme()) Color(0xFF111114) else Color.White,
                            activeTrackColor = if (lowProcessorAmoledMode) Color(0xFFD71921) else Color(0xFF0A84FF)
                        )
                    )

                    LiquidSwitchRow("Sound Effects", soundEnabled, accentColor, fontFamily) {
                        soundEnabled = it
                        settingsManager.isSoundEnabled = it
                        if (it) settingsManager.playMoveSound()
                    }
                    LiquidSwitchRow("System Haptics", vibrationEnabled, accentColor, fontFamily) {
                        vibrationEnabled = it
                        settingsManager.isVibrationEnabled = it
                        if (it) settingsManager.vibrate(25)
                    }

                    if (vibrationEnabled) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(Color.White.copy(alpha = 0.12f))
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Haptic Intensity",
                                color = primaryText,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily
                            )
                            Text(
                                text = "$hapticIntensity% • ${settingsManager.hapticIntensityLabel}",
                                color = if (lowProcessorAmoledMode) Color(0xFFD71921) else Color(0xFF4AA8FF),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily
                            )
                        }
                        Slider(
                            value = hapticIntensity.toFloat(),
                            onValueChange = {
                                val next = it.roundToInt().coerceIn(10, 100)
                                hapticIntensity = next
                                settingsManager.hapticIntensity = next
                            },
                            onValueChangeFinished = {
                                settingsManager.vibrate(24)
                            },
                            valueRange = 10f..100f,
                            colors = SliderDefaults.colors(
                                thumbColor = if (isNothingLightTheme()) Color(0xFF111114) else Color.White,
                                activeTrackColor = if (lowProcessorAmoledMode) Color(0xFFD71921) else Color(0xFF0A84FF)
                            )
                        )

                        Spacer(modifier = Modifier.height(4.dp))
                        val hapticPresetIdx = when {
                            hapticIntensity <= 40 -> 0
                            hapticIntensity <= 75 -> 1
                            else -> 2
                        }
                        LiquidSegmentedPicker(
                            backdrop = backdrop,
                            options = listOf("Light", "Medium", "Strong"),
                            selectedIndex = hapticPresetIdx,
                            accentColor = accentColor,
                            fontFamily = fontFamily,
                            onSelect = { idx ->
                                val presetVal = when (idx) {
                                    0 -> 30
                                    1 -> 65
                                    else -> 100
                                }
                                hapticIntensity = presetVal
                                settingsManager.hapticIntensity = presetVal
                                settingsManager.vibrate(24)
                            }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Controls vibration strength for moves, captures, checks, and UI taps.",
                            color = secondaryText,
                            fontSize = 11.5.sp,
                            fontFamily = fontFamily,
                            lineHeight = 16.sp
                        )
                    }
                }

                "gameplay" -> {
                    LiquidSwitchRow("Auto-Save Match Progress", autoSaveEnabled, accentColor, fontFamily) {
                        autoSaveEnabled = it
                        settingsManager.isAutoSaveEnabled = it
                        settingsManager.playClickSound()
                    }
                    LiquidSwitchRow("Legal Move Indicators", showLegalMoves, accentColor, fontFamily) {
                        showLegalMoves = it
                        settingsManager.isShowLegalMoves = it
                        settingsManager.playClickSound()
                    }
                    LiquidSwitchRow("Board Frame Coordinates", showCoordinates, accentColor, fontFamily) {
                        showCoordinates = it
                        settingsManager.isShowCoordinates = it
                        settingsManager.playClickSound()
                    }
                    LiquidSwitchRow("PvP Opposite-Side Pieces (2D)", pvpOppositePieces, accentColor, fontFamily) {
                        pvpOppositePieces = it
                        settingsManager.isPvpOppositePieces = it
                        settingsManager.playClickSound()
                    }
                    // 3D Chessboard visual & camera settings appear automatically once the 3D pack is downloaded
                    if (is3DPackDownloaded) {
                        LiquidSwitchRow("3D Wooden Piece Texture", woodenPieces3D, accentColor, fontFamily) {
                            woodenPieces3D = it
                            settingsManager.isWoodenPieces3D = it
                            onWoodenPieces3DChanged(it)
                            settingsManager.playClickSound()
                        }
                        LiquidSwitchRow("3D PvP Auto-Rotate Camera", pvp3DAutoRotate, accentColor, fontFamily) {
                            pvp3DAutoRotate = it
                            settingsManager.isPvp3DAutoRotate = it
                            settingsManager.playClickSound()
                        }
                        LiquidSwitchRow("Lock 3D Camera Angle", board3DLockCamera, accentColor, fontFamily) {
                            board3DLockCamera = it
                            settingsManager.isBoard3DLockCamera = it
                            onCameraLocked3DChanged(it)
                            settingsManager.playClickSound()
                        }
                        if (pvp3DAutoRotate) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "3D PvP Camera Mode",
                                color = primaryText,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = fontFamily
                            )
                            Text(
                                text = when (board3DRotationMode) {
                                    SoundAndSettingsManager.ROTATION_MODE_ONE_WAY ->
                                        "One-Way Spin (+180° → +180° continuous orbit)"
                                    SoundAndSettingsManager.ROTATION_MODE_FACE_TO_FACE ->
                                        "Face-to-Face Tilt (friend across table • tilts camera over top without rotating board)"
                                    else ->
                                        "Back & Forth (+180° ↔ -180° alternating orbit)"
                                },
                                color = secondaryText,
                                fontSize = 11.5.sp,
                                fontFamily = fontFamily
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LiquidSegmentedPicker(
                                backdrop = backdrop,
                                options = listOf("Back & Forth", "One-Way", "Face-to-Face"),
                                selectedIndex = board3DRotationMode,
                                accentColor = accentColor,
                                fontFamily = fontFamily,
                                onSelect = { mode ->
                                    board3DRotationMode = mode
                                    settingsManager.board3DRotationMode = mode
                                    settingsManager.playClickSound()
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Default Opponent Rank", color = primaryText, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                    Text(
                        text = SoundAndSettingsManager.getDifficultySubtitle(aiDifficulty),
                        color = secondaryText,
                        fontSize = 12.sp,
                        fontFamily = fontFamily
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    IceGlassDifficultyPicker(
                        backdrop = backdrop,
                        settingsManager = settingsManager,
                        engineId = selectedEngineId,
                        selectedDifficulty = aiDifficulty,
                        accentColor = accentColor,
                        fontFamily = fontFamily,
                        onSelectUnlocked = { level ->
                            settingsManager.playClickSound()
                            onDifficultyChanged(level)
                        }
                    )
                }

                "downloads", "bots", "board3d" -> {
                    val context = LocalContext.current
                    val catalog = remember { EngineDownloader.getEngineCatalog() }
                    val downloadableBots = remember(catalog) { catalog.filter { !it.isBuiltIn } }
                    val builtInBots = remember(catalog) { catalog.filter { it.isBuiltIn } }
                    val isLight = isNothingLightTheme()
                    val installedNow = remember(board3DVersion, isBoard3DInstalled) {
                        Board3DDownloader.isInstalled(context)
                    }
                    val installedSizeLabel = remember(board3DVersion, isBoard3DInstalled) {
                        Board3DDownloader.getInstalledSizeLabel(context)
                    }

                    // ---------------------------------------------------------
                    // SECTION 1: OPTIONAL 3D CHESSBOARD PACK
                    // ---------------------------------------------------------
                    Text(
                        text = "3D CHESSBOARD PACK",
                        color = secondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    val liveLabel = when {
                        isDownloadingBoard3D && !isBoard3DConnecting && board3DProgressText.isNotEmpty() -> board3DProgressText
                        isBoard3DPaused && board3DPausedProgressText.isNotEmpty() -> "Paused • $board3DPausedProgressText"
                        else -> ""
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "3D Chessboard",
                                color = primaryText,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily
                            )
                            if (installedNow) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .background(
                                            if (lowProcessorAmoledMode) Color(0xFFD71921).copy(alpha = 0.20f)
                                            else Color(0xFF30D158).copy(alpha = 0.22f),
                                            RoundedCornerShape(50.dp)
                                        )
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Installed",
                                        color = if (isLight) Color(0xFF15803D) else Color(0xFF30D158),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = fontFamily,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "3D pieces • 360° orbit camera",
                                color = secondaryText,
                                fontSize = 11.5.sp,
                                fontFamily = fontFamily
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            if (liveLabel.isNotEmpty()) {
                                Text(
                                    text = liveLabel,
                                    color = Color(0xFF4AA8FF),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = fontFamily
                                )
                            } else if (board3DError != null && !installedNow) {
                                Text(
                                    text = "Download failed: $board3DError",
                                    color = Color(0xFFFF453A),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = fontFamily
                                )
                            } else if (installedNow && installedSizeLabel.isNotEmpty()) {
                                Text(
                                    text = "$installedSizeLabel • Offline ready",
                                    color = if (isLight) Color(0xFF15803D) else Color(0xFF30D158),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = fontFamily
                                )
                            } else {
                                Text(
                                    text = "~${Board3DDownloader.ESTIMATED_TOTAL_KB} KB • Keeps app light until needed",
                                    color = secondaryText,
                                    fontSize = 11.sp,
                                    fontFamily = fontFamily
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        val is3DBundled = remember(context) { Board3DDownloader.isBundledInApk(context) }
                        if (isDownloadingBoard3D || isBoard3DPaused) {
                            AppleDownloadActionButton(
                                isDownloading = isDownloadingBoard3D,
                                isConnecting = isBoard3DConnecting,
                                isPaused = isBoard3DPaused,
                                progressFraction = if (isBoard3DPaused) board3DPausedProgressFraction else board3DProgressFraction,
                                fontFamily = fontFamily,
                                onDownloadClick = {
                                    settingsManager.playClickSound()
                                    onDownloadBoard3D()
                                },
                                onPauseClick = {
                                    settingsManager.playClickSound()
                                    onPauseBoard3D()
                                }
                            )
                        } else if (is3DBundled) {
                            Text(
                                text = "Built-in",
                                color = if (isLight) Color(0xFF15803D) else Color(0xFF30D158),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = fontFamily,
                                maxLines = 1,
                                softWrap = false
                            )
                        } else if (installedNow) {
                            Row(
                                modifier = Modifier
                                    .liquidBouncyClick(pressedScale = 0.90f, highlightCornerRadius = 50.dp) {
                                        settingsManager.playClickSound()
                                        onRequestDeleteBoard3D()
                                    }
                                    .background(
                                        color = Color(0xFFFF3B30).copy(alpha = if (isLight) 0.12f else 0.20f),
                                        shape = RoundedCornerShape(50.dp)
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = Color(0xFFFF3B30).copy(alpha = 0.45f),
                                        shape = RoundedCornerShape(50.dp)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppleTrashIcon(color = Color(0xFFFF3B30), size = 15.dp)
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Delete",
                                    color = Color(0xFFFF3B30),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = fontFamily,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        } else {
                            AppleDownloadActionButton(
                                isDownloading = false,
                                isConnecting = false,
                                isPaused = false,
                                progressFraction = 0f,
                                fontFamily = fontFamily,
                                useCloudIconOnly = false,
                                onDownloadClick = {
                                    settingsManager.playClickSound()
                                    onDownloadBoard3D()
                                },
                                onPauseClick = {}
                            )
                        }
                    }

                    // 3D appearance & camera settings unlock automatically with the downloaded 3D pack
                    if (installedNow) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "3D APPEARANCE & CAMERA",
                            color = secondaryText,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily,
                            letterSpacing = 1.1.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))

                        LiquidSwitchRow("Wooden Texture on 3D Pieces", woodenPieces3D, accentColor, fontFamily) {
                            woodenPieces3D = it
                            settingsManager.isWoodenPieces3D = it
                            onWoodenPieces3DChanged(it)
                            settingsManager.playClickSound()
                        }
                        LiquidSwitchRow("PvP Auto-Rotate Camera", pvp3DAutoRotate, accentColor, fontFamily) {
                            pvp3DAutoRotate = it
                            settingsManager.isPvp3DAutoRotate = it
                            settingsManager.playClickSound()
                        }
                        LiquidSwitchRow("Lock 3D Camera Angle", board3DLockCamera, accentColor, fontFamily) {
                            board3DLockCamera = it
                            settingsManager.isBoard3DLockCamera = it
                            onCameraLocked3DChanged(it)
                            settingsManager.playClickSound()
                        }
                        if (pvp3DAutoRotate) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "3D PvP Camera Mode",
                                color = primaryText,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = fontFamily
                            )
                            Text(
                                text = when (board3DRotationMode) {
                                    SoundAndSettingsManager.ROTATION_MODE_ONE_WAY ->
                                        "One-Way Spin (+180° → +180° continuous orbit)"
                                    SoundAndSettingsManager.ROTATION_MODE_FACE_TO_FACE ->
                                        "Face-to-Face Tilt (friend across table • tilts camera over top without rotating board)"
                                    else ->
                                        "Back & Forth (+180° ↔ -180° alternating orbit)"
                                },
                                color = secondaryText,
                                fontSize = 11.5.sp,
                                fontFamily = fontFamily
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LiquidSegmentedPicker(
                                backdrop = backdrop,
                                options = listOf("Back & Forth", "One-Way", "Face-to-Face"),
                                selectedIndex = board3DRotationMode,
                                accentColor = accentColor,
                                fontFamily = fontFamily,
                                onSelect = { mode ->
                                    board3DRotationMode = mode
                                    settingsManager.board3DRotationMode = mode
                                    settingsManager.playClickSound()
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(if (isLight) Color(0xFFDCDCE4) else Color.White.copy(alpha = 0.16f))
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    // ---------------------------------------------------------
                    // SECTION 2: DOWNLOADABLE CHESS BOTS / ENGINES
                    // ---------------------------------------------------------
                    Text(
                        text = "DOWNLOADABLE CHESS BOTS",
                        color = secondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    downloadableBots.forEachIndexed { idx, spec ->
                        val isInstalled = remember(spec.id, engineCatalogVersion) {
                            EngineDownloader.isEngineInstalled(context, spec)
                        }
                        val sizeLabel = remember(spec.id, engineCatalogVersion) {
                            EngineDownloader.getInstalledEngineSizeLabel(context, spec)
                        }
                        val isDownloadingThis = (downloadingEngineId == spec.id)
                        val isConnectingThis = isDownloadingThis && isDownloadConnecting
                        val isPausedThis = !isDownloadingThis && (pausedDownloadEngineId == spec.id)
                        val isActiveBot = (selectedEngineId == spec.id)
                        val liveProgressLabel = when {
                            isDownloadingThis && !isConnectingThis -> downloadProgressText
                            isPausedThis -> pausedDownloadProgressText
                            else -> ""
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = spec.displayName,
                                    color = primaryText,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = fontFamily
                                )
                                if (isActiveBot && isInstalled) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .background(
                                                if (lowProcessorAmoledMode) Color(0xFFD71921).copy(alpha = 0.20f)
                                                else Color(0xFF0A84FF).copy(alpha = 0.24f),
                                                RoundedCornerShape(50.dp)
                                            )
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "Active",
                                            color = if (lowProcessorAmoledMode) Color(0xFFD71921) else Color(0xFF4AA8FF),
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = fontFamily,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "${spec.thinkingStyle} • ${spec.eloRange}",
                                    color = secondaryText,
                                    fontSize = 11.5.sp,
                                    fontFamily = fontFamily
                                )
                                if (liveProgressLabel.isNotEmpty()) {
                                    Text(
                                        text = liveProgressLabel,
                                        color = Color(0xFF4AA8FF),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = fontFamily
                                    )
                                } else if (isInstalled && sizeLabel.isNotEmpty()) {
                                    Text(
                                        text = sizeLabel,
                                        color = if (isLight) Color(0xFF15803D) else Color(0xFF30D158),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = fontFamily
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            if (isDownloadingThis || isPausedThis) {
                                AppleDownloadActionButton(
                                    isDownloading = isDownloadingThis,
                                    isConnecting = isConnectingThis,
                                    isPaused = isPausedThis,
                                    progressFraction = if (isPausedThis) pausedDownloadProgressFraction else downloadProgressFraction,
                                    fontFamily = fontFamily,
                                    onDownloadClick = {
                                        settingsManager.playClickSound()
                                        onDownloadEngine(spec.id)
                                    },
                                    onPauseClick = {
                                        settingsManager.playClickSound()
                                        onPauseEngine(spec.id)
                                    }
                                )
                            } else if (isInstalled) {
                                Row(
                                    modifier = Modifier
                                        .liquidBouncyClick(pressedScale = 0.90f, highlightCornerRadius = 50.dp) {
                                            settingsManager.playClickSound()
                                            onRequestDeleteEngine(spec)
                                        }
                                        .background(
                                            color = Color(0xFFFF3B30).copy(alpha = if (isLight) 0.12f else 0.20f),
                                            shape = RoundedCornerShape(50.dp)
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = Color(0xFFFF3B30).copy(alpha = 0.45f),
                                            shape = RoundedCornerShape(50.dp)
                                        )
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AppleTrashIcon(color = Color(0xFFFF3B30), size = 15.dp)
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Delete",
                                        color = Color(0xFFFF3B30),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = fontFamily,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            } else {
                                AppleDownloadActionButton(
                                    isDownloading = false,
                                    isConnecting = false,
                                    isPaused = false,
                                    progressFraction = 0f,
                                    fontFamily = fontFamily,
                                    useCloudIconOnly = false,
                                    onDownloadClick = {
                                        settingsManager.playClickSound()
                                        onDownloadEngine(spec.id)
                                    },
                                    onPauseClick = {}
                                )
                            }
                        }

                        if (idx < downloadableBots.size - 1) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(if (isLight) Color(0xFFE2E2EA) else Color.White.copy(alpha = 0.12f))
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(if (isLight) Color(0xFFDCDCE4) else Color.White.copy(alpha = 0.16f))
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    // ---------------------------------------------------------
                    // SECTION 3: BUILT-IN OFFLINE BOTS
                    // ---------------------------------------------------------
                    Text(
                        text = "BUILT-IN OFFLINE BOTS",
                        color = secondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    builtInBots.forEachIndexed { idx, spec ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = spec.displayName,
                                    color = primaryText,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = fontFamily
                                )
                                Text(
                                    text = "${spec.thinkingStyle} • ${spec.eloRange}",
                                    color = secondaryText,
                                    fontSize = 11.sp,
                                    fontFamily = fontFamily
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .background(uiChipBg(), RoundedCornerShape(50.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Built-in",
                                    color = secondaryText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = fontFamily,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        if (idx < builtInBots.size - 1) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(if (isLight) Color(0xFFE6E6EE) else Color.White.copy(alpha = 0.09f))
                            )
                        }
                    }
                }

                "about" -> {
                    ChesseraAboutSectionContent(
                        backdrop = backdrop,
                        settingsManager = settingsManager,
                        accentColor = accentColor,
                        fontFamily = fontFamily,
                        lowProcessorAmoledMode = lowProcessorAmoledMode,
                        nothingLightMode = nothingLightMode,
                        logoBgId = logoBgId,
                        logoPieceId = logoPieceId,
                        logoPieceWhite = logoPieceWhite,
                        logoPieceStyle = logoPieceStyle,
                        onOpenLogoCustomizer = onOpenLogoCustomizer,
                        onReplayIntro = onReplayIntro,
                        onUpdateAvailableFound = onUpdateAvailableFound
                    )
                }
            }
        }
        return
    }

    // =========================================================================
    // MAIN SETTINGS MENU: ALL RECTANGULAR CARDS
    // =========================================================================
    LiquidSectionLabel(text = "PERFORMANCE & UI MODE", fontFamily = fontFamily)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = RoundedCornerShape(cardRadius),
                cornerRadius = cardRadius,
                tintColor = accentColor,
                surfaceAlpha = 0.16f
            )
            .padding(16.dp)
    ) {
        LiquidSwitchRow(
            label = "Minimal Mode",
            checked = lowProcessorAmoledMode,
            accentColor = if (lowProcessorAmoledMode) Color(0xFFD71921) else Color(0xFF30D158),
            fontFamily = fontFamily
        ) { enabled ->
            settingsManager.playClickSound()
            onLowProcessorAmoledChanged(enabled)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (lowProcessorAmoledMode) {
                "Matte minimal theme with blur and animations turned off."
            } else {
                "Standard 3D wood and glass theme."
            },
            color = secondaryText,
            fontSize = 12.sp,
            fontFamily = fontFamily,
            lineHeight = 17.sp
        )
    }

    Spacer(modifier = Modifier.height(16.dp))
    LiquidSectionLabel(text = "SETTINGS", fontFamily = fontFamily)

    // 0. LOCAL PROFILE & LICHESS ACCOUNT CARD (Zero-account offline-first + Optional Lichess OAuth2 PKCE)
    val accountSubtitle = if (isLichessLinked && lichessAccount != null) {
        "Lichess: ${lichessAccount.username} • ${buildLichessRatingSummary(lichessAccount)}"
    } else {
        "Local Profile (${localProfile.totalGames()} games) • Optional Login with Lichess"
    }
    LiquidGlassNavigationCard(
        backdrop = backdrop,
        symbolName = AppleSymbolView.SYM_PROFILE,
        tintColor = if (isLichessLinked) Color(0xFF30D158) else accentColor,
        title = localProfile.displayName,
        subtitle = accountSubtitle,
        fontFamily = fontFamily,
        onClick = onOpenAccountAuth
    )

    // 1. APPEARANCE RECTANGULAR CARD (Board & Pieces + Lighting + Optimization, or Nothing Theme + Pieces)
    if (!lowProcessorAmoledMode) {
        LiquidGlassNavigationCard(
            backdrop = backdrop,
            symbolName = AppleSymbolView.SYM_SPARKLES,
            tintColor = accentColor,
            title = "Appearance",
            subtitle = "${settingsManager.woodStyleLabel} Board • ${settingsManager.pieceStyleLabel} Pieces • Lighting",
            fontFamily = fontFamily,
            onClick = {
                onActiveSettingsCardChanged("appearance")
            }
        )
    } else {
        LiquidGlassNavigationCard(
            backdrop = backdrop,
            symbolName = AppleSymbolView.SYM_SPARKLES,
            tintColor = accentColor,
            title = "Appearance",
            subtitle = "${if (nothingLightMode) "Nothing Light" else "Nothing Dark"} • ${settingsManager.pieceStyleLabel} Pieces",
            fontFamily = fontFamily,
            onClick = {
                onActiveSettingsCardChanged("appearance")
            }
        )
    }

    // 2. UNIFIED DOWNLOADS CARD (Chess Bots + 3D Chessboard Pack in one sub-tab)
    val settingsCtx = LocalContext.current
    val downloadedExtBots = remember(engineCatalogVersion) {
        EngineDownloader.countDownloadedExternalEngines(settingsCtx)
    }
    val totalExtBots = remember { EngineDownloader.countDownloadableCatalogEngines() }
    val is3DPackInstalled = remember(board3DVersion, isBoard3DInstalled) {
        Board3DDownloader.isInstalled(settingsCtx)
    }
    val board3DSizeLabel = remember(board3DVersion, isBoard3DInstalled) {
        Board3DDownloader.getInstalledSizeLabel(settingsCtx)
    }
    val downloadsSubtitle = when {
        isDownloadingBoard3D && !isBoard3DConnecting && board3DProgressText.isNotEmpty() ->
            "Downloading 3D Board • $board3DProgressText"
        isDownloadingBoard3D -> "Downloading 3D Board • Connecting..."
        downloadingEngineId != null && !isDownloadConnecting && downloadProgressText.isNotEmpty() ->
            "Downloading Bot • $downloadProgressText"
        downloadingEngineId != null -> "Downloading Bot • Connecting..."
        else -> {
            val boardStatus = if (is3DPackInstalled) {
                if (board3DSizeLabel.isNotEmpty()) "3D Board ($board3DSizeLabel)" else "3D Board Ready"
            } else {
                "3D Board Optional"
            }
            "$downloadedExtBots/$totalExtBots Bots • $boardStatus"
        }
    }
    LiquidGlassNavigationCard(
        backdrop = backdrop,
        symbolName = AppleSymbolView.SYM_SAVE,
        tintColor = accentColor,
        title = "Downloads",
        subtitle = downloadsSubtitle,
        fontFamily = fontFamily,
        onClick = {
            onActiveSettingsCardChanged("downloads")
        }
    )

    // 3. SOUND & HAPTICS RECTANGULAR CARD
    LiquidGlassNavigationCard(
        backdrop = backdrop,
        symbolName = AppleSymbolView.SYM_PLAY,
        tintColor = accentColor,
        title = "Sound & Haptics",
        subtitle = "Volume $soundVolume% • ${if (soundEnabled) "Audio On" else "Muted"} • ${if (vibrationEnabled) "Haptics $hapticIntensity%" else "Haptics Off"}",
        fontFamily = fontFamily,
        onClick = {
            onActiveSettingsCardChanged("sound")
        }
    )

    // 3. GAMEPLAY & AUTO-SAVE RECTANGULAR CARD
    LiquidGlassNavigationCard(
        backdrop = backdrop,
        symbolName = AppleSymbolView.SYM_CPU,
        tintColor = accentColor,
        title = "Gameplay & Auto-Save",
        subtitle = "${if (autoSaveEnabled) "Auto-Save On" else "Auto-Save Off"} • Hints • Coordinates • Bot Rank",
        fontFamily = fontFamily,
        onClick = {
            onActiveSettingsCardChanged("gameplay")
        }
    )

    // 4. BACKUP & RESTORE (EXPORT / IMPORT SETTINGS)
    LiquidSectionLabel(text = "BACKUP & RESTORE", fontFamily = fontFamily)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = RoundedCornerShape(cardRadius),
                cornerRadius = cardRadius,
                tintColor = accentColor,
                surfaceAlpha = 0.16f
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Export or import your board theme, chess pieces, 3D camera, sound, haptics, and profile settings as a JSON file.",
            color = secondaryText,
            fontSize = 12.sp,
            fontFamily = fontFamily,
            lineHeight = 16.5.sp
        )
        val iosBlue = if (isNothingLightTheme()) Color(0xFF007AFF) else Color(0xFF0A84FF)
        val isLightTheme = isNothingLightTheme()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .liquidBouncyClick(pressedScale = 0.95f) {
                        settingsManager.playClickSound()
                        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                        exportSettingsLauncher.launch("chessera-settings-$stamp.json")
                    }
                    .background(iosBlue, RoundedCornerShape(12.dp))
                    .padding(vertical = 11.dp, horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Export Settings",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .liquidBouncyClick(pressedScale = 0.95f) {
                        settingsManager.playClickSound()
                        importSettingsLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    }
                    .background(
                        if (isLightTheme) Color(0xFFE5E5EA) else Color.White.copy(alpha = 0.14f),
                        RoundedCornerShape(12.dp)
                    )
                    .border(
                        width = 1.dp,
                        color = if (isLightTheme) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(vertical = 11.dp, horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Import Settings",
                    color = primaryText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (backupStatusText != null) {
            Text(
                text = backupStatusText ?: "",
                color = if (backupStatusError) Color(0xFFFF453A) else Color(0xFF30D158),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = fontFamily
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // 5. ABOUT RECTANGULAR CARD
    val (aboutVersionName, _) = remember(settingsCtx) { resolveAppVersionInfo(settingsCtx) }
    LiquidGlassNavigationCard(
        backdrop = backdrop,
        symbolName = AppleSymbolView.SYM_TROPHY,
        tintColor = accentColor,
        title = "About",
        subtitle = "Chessera v$aboutVersionName • @$CHESSERA_DEVELOPER_HANDLE • Updates & Terms",
        fontFamily = fontFamily,
        onClick = {
            onActiveSettingsCardChanged("about")
        }
    )
}

// =============================================================================
// POST-GAME MOVE ANALYZER & BEST MOVE COACH MODAL
// =============================================================================

@Composable
fun MatchAnalysisLiquidGlassModal(
    backdrop: Backdrop,
    rawRecords: List<chessGame.MoveAnalysisRecord>,
    accentColor: Color,
    fontFamily: FontFamily,
    onViewStepOn3DBoard: (String, String, String) -> Unit,
    onClose: () -> Unit
) {
    var analyzedList by remember { mutableStateOf<List<chessGame.MoveAnalysisRecord>>(emptyList()) }
    var isComputing by remember { mutableStateOf(true) }
    var selectedStepIdx by remember { mutableIntStateOf(0) }

    LaunchedEffect(rawRecords) {
        isComputing = true
        val computed = withContext(Dispatchers.Default) {
            chessGame.computeAnalysisForRecords(ArrayList(rawRecords))
        }
        analyzedList = computed
        selectedStepIdx = (computed.size - 1).coerceAtLeast(0)
        isComputing = false
    }

    val useInvertedGlass = !LocalLowProcessorAmoledMode.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .blockBackgroundTouches()
            .padding(horizontal = 16.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalInvertedModalGlass provides useInvertedGlass) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(26.dp),
                    cornerRadius = 26.dp,
                    tintColor = accentColor,
                    blurRadius = 24.dp,
                    refractionHeight = 18.dp,
                    refractionAmount = 34.dp,
                    isDarkModal = true
                )
                .padding(20.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "GAME ANALYSIS",
                        color = accentColor,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = "Move Analysis & Best Moves",
                        color = uiPrimaryText(),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily
                    )
                }
                LiquidGlassSymbolCircleButton(
                    backdrop = backdrop,
                    symbolName = AppleSymbolView.SYM_CLOSE,
                    tintColor = accentColor,
                    size = 36.dp,
                    onClick = onClose
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (isComputing) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Analyzing moves & computing best engine lines...",
                        color = uiPrimaryText(),
                        fontSize = 14.sp,
                        fontFamily = fontFamily,
                        textAlign = TextAlign.Center
                    )
                }
            } else if (analyzedList.isEmpty()) {
                Text(
                    text = "No moves were recorded in this match.",
                    color = uiSecondaryText(),
                    fontSize = 14.sp,
                    fontFamily = fontFamily
                )
            } else {
                // Chess.com-Style White & Black Accuracy Summary Row
                val whiteAcc = remember(analyzedList) { chessGame.computePlayerAccuracy(analyzedList, true) }
                val blackAcc = remember(analyzedList) { chessGame.computePlayerAccuracy(analyzedList, false) }
                val brilliantOrGreatCount = analyzedList.count {
                    it.badgeSymbol == "!!" || it.badgeSymbol == "!" || it.badgeSymbol == "★"
                }
                val blunderOrMistakeCount = analyzedList.count {
                    it.badgeSymbol == "??" || it.badgeSymbol == "?" || it.badgeSymbol == "?!"
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .ios26LiquidGlass(
                            backdrop = backdrop,
                            shape = RoundedCornerShape(18.dp),
                            cornerRadius = 18.dp,
                            tintColor = accentColor,
                            surfaceAlpha = 0.18f
                        )
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("WHITE ACCURACY ♔", color = Color(0xFFF5D7B2), fontSize = 10.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                        Text("$whiteAcc%", color = Color(0xFF81B64C), fontSize = 21.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("BLACK ACCURACY ♚", color = Color(0xFFF5D7B2), fontSize = 10.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                        Text("$blackAcc%", color = Color(0xFF5C8BB0), fontSize = 21.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Top Moves: $brilliantOrGreatCount", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                        Text("Inacc/Blunders: $blunderOrMistakeCount", color = Color(0xFFE6D5C3), fontSize = 11.5.sp, fontFamily = fontFamily)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Selected Move Spotlight Card + Best Move Comparison
                val currentRec = analyzedList[selectedStepIdx.coerceIn(0, analyzedList.size - 1)]
                val moveNum = currentRec.moveNumber
                val sideName = if (currentRec.isWhiteMove) "White ♔" else "Black ♚"
                val badgeColor = parseBadgeColor(currentRec.badgeColorHex)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .ios26LiquidGlass(
                            backdrop = backdrop,
                            shape = RoundedCornerShape(20.dp),
                            cornerRadius = 20.dp,
                            tintColor = badgeColor,
                            surfaceAlpha = 0.20f
                        )
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Move #$moveNum ($sideName) • Eval ${currentRec.formattedEvalText}",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ChessMoveBadgePill(
                                symbol = currentRec.badgeSymbol,
                                colorHex = currentRec.badgeColorHex,
                                fontFamily = fontFamily
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = currentRec.classification,
                                color = badgeColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("PLAYED MOVE", color = Color(0xFFD8C6B4), fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                            Text(
                                text = "${currentRec.sanNotation} (${formatUciReadable(currentRec.playedMoveUci)})",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("STOCKFISH BEST MOVE", color = Color(0xFF81B64C), fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                            Text(
                                text = formatUciReadable(currentRec.bestMoveUci),
                                color = Color(0xFF81B64C),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Step Controls (Prev Move / Show on 3D Board / Next Move)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .liquidBouncyClick {
                                    if (selectedStepIdx > 0) selectedStepIdx--
                                }
                                .ios26LiquidGlass(
                                    backdrop = backdrop,
                                    shape = RoundedCornerShape(14.dp),
                                    cornerRadius = 14.dp,
                                    tintColor = accentColor,
                                    surfaceAlpha = 0.22f
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("◀ Prev", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .liquidBouncyClick {
                                    onViewStepOn3DBoard(
                                        currentRec.afterStateSerialized,
                                        currentRec.playedMoveUci,
                                        if (currentRec.shouldShowBestMoveArrow()) currentRec.bestMoveUci else ""
                                    )
                                }
                                .ios26LiquidGlass(
                                    backdrop = backdrop,
                                    shape = RoundedCornerShape(14.dp),
                                    cornerRadius = 14.dp,
                                    tintColor = Color(0xFF81B64C),
                                    surfaceAlpha = 0.28f
                                )
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Inspect on Board", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                        }

                        Box(
                            modifier = Modifier
                                .liquidBouncyClick {
                                    if (selectedStepIdx < analyzedList.size - 1) selectedStepIdx++
                                }
                                .ios26LiquidGlass(
                                    backdrop = backdrop,
                                    shape = RoundedCornerShape(14.dp),
                                    cornerRadius = 14.dp,
                                    tintColor = accentColor,
                                    surfaceAlpha = 0.22f
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Next ▶", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                LiquidSectionLabel(text = "ALL MOVES IN MATCH (TAP TO INSPECT)", fontFamily = fontFamily)

                // Scrollable Move List
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    analyzedList.forEachIndexed { idx, rec ->
                        val isSelectedRow = (idx == selectedStepIdx)
                        val rowMoveNum = rec.moveNumber
                        val sidePrefix = if (rec.isWhiteMove) "$rowMoveNum." else "$rowMoveNum..."
                        val rowBadgeColor = parseBadgeColor(rec.badgeColorHex)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .liquidBouncyClick { selectedStepIdx = idx }
                                .ios26LiquidGlass(
                                    backdrop = backdrop,
                                    shape = RoundedCornerShape(14.dp),
                                    cornerRadius = 14.dp,
                                    tintColor = if (isSelectedRow) rowBadgeColor else Color.White,
                                    surfaceAlpha = if (isSelectedRow) 0.28f else 0.12f
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "$sidePrefix ${rec.sanNotation}",
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = fontFamily
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                ChessMoveBadgePill(
                                    symbol = rec.badgeSymbol,
                                    colorHex = rec.badgeColorHex,
                                    fontFamily = fontFamily
                                )
                            }
                            Text(
                                text = "${rec.classification} (${rec.formattedEvalText})",
                                color = rowBadgeColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = fontFamily
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

private fun formatUciReadable(uci: String?): String {
    if (uci == null || uci.length < 4) return "-"
    val from = uci.substring(0, 2)
    val to = uci.substring(2, 4)
    val promo = if (uci.length >= 5) "=${uci[4].uppercaseChar()}" else ""
    return "$from → $to$promo"
}

// =============================================================================
// PAWN PROMOTION PICKER SHEET (QUEEN, ROOK, BISHOP, KNIGHT)
// =============================================================================

@Composable
fun PawnPromotionLiquidGlassSheet(
    backdrop: Backdrop,
    accentColor: Color,
    fontFamily: FontFamily,
    isWhite: Boolean,
    onSelectPiece: (Char) -> Unit
) {
    val options = listOf(
        Triple('q', "Queen", "♛"),
        Triple('r', "Rook", "♜"),
        Triple('b', "Bishop", "♝"),
        Triple('n', "Knight", "♞")
    )

    val useInvertedGlass = !LocalLowProcessorAmoledMode.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .blockBackgroundTouches()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalInvertedModalGlass provides useInvertedGlass) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(24.dp),
                    cornerRadius = 24.dp,
                    tintColor = accentColor,
                    blurRadius = 22.dp,
                    isDarkModal = true
                )
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Promote Pawn",
                color = uiPrimaryText(),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Choose a piece for your promoted ${if (isWhite) "White" else "Black"} pawn",
                color = uiSecondaryText(),
                fontSize = 13.sp,
                fontFamily = fontFamily
            )
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                options.forEach { (code, name, glyph) ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick { onSelectPiece(code) }
                            .ios26LiquidGlass(
                                backdrop = backdrop,
                                shape = RoundedCornerShape(18.dp),
                                cornerRadius = 18.dp,
                                tintColor = accentColor,
                                surfaceAlpha = 0.24f
                            )
                            .padding(vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(text = glyph, fontSize = 30.sp, color = uiPrimaryText())
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = uiPrimaryText(), fontFamily = fontFamily)
                    }
                }
            }
        }
        }
    }
}

// =============================================================================
// REUSABLE iOS 26 LIQUID GLASS CARDS, BUTTONS & HUD
// =============================================================================

@Composable
fun LiquidSectionLabel(text: String, fontFamily: FontFamily) {
    Text(
        text = text,
        color = if (isNothingLightTheme()) Color(0xFF555560) else Color.White.copy(alpha = 0.66f),
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = fontFamily,
        letterSpacing = 1.4.sp,
        modifier = Modifier.padding(start = 8.dp, bottom = 8.dp, top = 4.dp)
    )
}

@Composable
fun LiquidGlassNavigationCard(
    backdrop: Backdrop,
    symbolName: String,
    tintColor: Color,
    title: String,
    subtitle: String,
    fontFamily: FontFamily,
    onClick: () -> Unit
) {
    val cardShape = RoundedCornerShape(24.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 13.dp)
            .liquidBouncyClick(pressedScale = 0.95f, onClick = onClick)
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = cardShape,
                cornerRadius = 24.dp,
                tintColor = tintColor,
                surfaceAlpha = 0.16f,
                blurRadius = 14.dp,
                refractionHeight = 14.dp,
                refractionAmount = 28.dp
            )
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(15.dp),
                    cornerRadius = 15.dp,
                    tintColor = tintColor,
                    surfaceAlpha = 0.26f,
                    blurRadius = 8.dp,
                    refractionHeight = 8.dp,
                    refractionAmount = 16.dp
                ),
            contentAlignment = Alignment.Center
        ) {
            AndroidSymbolIcon(symbolName = symbolName, size = 24.dp, iconColor = uiIconColorInt())
        }

        Spacer(modifier = Modifier.width(15.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = uiPrimaryText(),
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily,
                letterSpacing = (-0.3).sp
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                color = uiSecondaryText(),
                fontSize = 12.5.sp,
                fontFamily = fontFamily
            )
        }

        Spacer(modifier = Modifier.width(8.dp))
        AndroidSymbolIcon(symbolName = AppleSymbolView.SYM_CHEVRON_RIGHT, size = 18.dp, iconColor = uiIconColorInt())
    }
}

fun parseBadgeColor(hex: String?): Color {
    if (hex.isNullOrEmpty()) return Color(0xFF81B64C)
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (e: Exception) {
        Color(0xFF81B64C)
    }
}

@Composable
fun ChessMoveBadgePill(
    symbol: String?,
    colorHex: String?,
    fontFamily: FontFamily,
    sizeDp: Dp = 20.dp
) {
    if (symbol.isNullOrEmpty()) return
    val bgColor = parseBadgeColor(colorHex)
    Box(
        modifier = Modifier
            .size(sizeDp)
            .background(bgColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            color = Color.White,
            fontSize = if (symbol.length >= 2) 10.sp else 11.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = fontFamily,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun ChessEvaluationBar(
    backdrop: Backdrop,
    evalScoreText: String,
    evalWhiteFraction: Float,
    activeMoveSummary: String,
    activeBadgeSymbol: String,
    activeBadgeColorHex: String,
    accentColor: Color,
    fontFamily: FontFamily
) {
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isReducedMotion = LocalReduceAnimations.current
    val targetFraction = evalWhiteFraction.coerceIn(0.05f, 0.95f)
    val animatedWhiteFraction = if (isNothingMinimal || isReducedMotion) {
        targetFraction
    } else {
        animateFloatAsState(
            targetValue = targetFraction,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "evalBarFill"
        ).value
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = RoundedCornerShape(18.dp),
                cornerRadius = 18.dp,
                tintColor = accentColor,
                surfaceAlpha = 0.18f,
                blurRadius = 14.dp,
                refractionHeight = 10.dp,
                refractionAmount = 20.dp
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Evaluation Score Pill (e.g. +1.4 or M3)
            Box(
                modifier = Modifier
                    .background(
                        color = if (animatedWhiteFraction >= 0.5f) Color(0xFFF5F0E6) else Color(0xFF1E140D),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = evalScoreText,
                    color = if (animatedWhiteFraction >= 0.5f) Color(0xFF1B0E05) else Color(0xFFF5F0E6),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = fontFamily
                )
            }

            // Active Move Classification Badge + Summary
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (activeBadgeSymbol.isNotEmpty()) {
                    ChessMoveBadgePill(
                        symbol = activeBadgeSymbol,
                        colorHex = activeBadgeColorHex,
                        fontFamily = fontFamily,
                        sizeDp = 19.dp
                    )
                }
                Text(
                    text = activeMoveSummary,
                    color = uiPrimaryText(),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Animated White/Black Advantage Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .background(Color(0xFF1D130B), RoundedCornerShape(6.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedWhiteFraction)
                    .fillMaxHeight()
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color(0xFFFFFBF2), Color(0xFFE6D4B8))
                        ),
                        shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp)
                    )
            )
            // Center equality tick mark (0.0)
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(Color(0x99D8A657))
            )
        }
    }
}

@Composable
fun HorizontalScrollableMoveStrip(
    backdrop: Backdrop,
    records: List<chessGame.MoveAnalysisRecord>,
    currentPlyIndex: Int,
    isViewingStart: Boolean,
    accentColor: Color,
    fontFamily: FontFamily,
    onSelectPly: (Int) -> Unit
) {
    val scrollState = rememberScrollState()

    LaunchedEffect(records.size, currentPlyIndex) {
        if (records.isNotEmpty() && currentPlyIndex >= records.size - 1) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = RoundedCornerShape(16.dp),
                cornerRadius = 16.dp,
                tintColor = accentColor,
                surfaceAlpha = 0.16f,
                blurRadius = 12.dp,
                refractionHeight = 10.dp,
                refractionAmount = 18.dp
            )
            .horizontalScroll(scrollState)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (records.isEmpty()) {
            Text(
                text = "Make a move to record game history",
                color = uiSecondaryText(),
                fontSize = 11.5.sp,
                fontFamily = fontFamily,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        } else {
            records.forEachIndexed { idx, rec ->
                val isSelected = !isViewingStart && (idx == currentPlyIndex)
                val badgeColor = parseBadgeColor(rec.badgeColorHex)
                val movePrefix = if (rec.isWhiteMove) "${rec.moveNumber}." else ""

                Row(
                    modifier = Modifier
                        .liquidBouncyClick(pressedScale = 0.92f) { onSelectPly(idx) }
                        .background(
                            color = if (isSelected) badgeColor.copy(alpha = 0.34f) else uiChipBg(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (movePrefix.isNotEmpty()) {
                        Text(
                            text = movePrefix,
                            color = uiSecondaryText(),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = fontFamily
                        )
                    }
                    Text(
                        text = rec.sanNotation ?: rec.playedMoveUci,
                        color = uiPrimaryText(),
                        fontSize = 12.5.sp,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        fontFamily = fontFamily
                    )
                    ChessMoveBadgePill(
                        symbol = rec.badgeSymbol,
                        colorHex = rec.badgeColorHex,
                        fontFamily = fontFamily,
                        sizeDp = 17.dp
                    )
                }
            }
        }
    }
}

@Composable
fun DynamicIslandStatusPill(
    backdrop: Backdrop,
    statusText: String,
    isReviewing: Boolean,
    fontFamily: FontFamily,
    modifier: Modifier = Modifier
) {
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isNothingLight = isNothingLightTheme()
    if (isNothingMinimal) {
        // Nothing Minimal Status Pill: Zero glass, zero spring morph animations
        Row(
            modifier = modifier
                .background(if (isNothingLight) Color.White else Color(0xFF121214), RoundedCornerShape(50.dp))
                .border(1.dp, if (isNothingLight) Color(0xFFD8D8E0) else Color(0xFF2D2D32), RoundedCornerShape(50.dp))
                .padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(Color(0xFFD71921), CircleShape)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = statusText,
                color = if (isNothingLight) Color(0xFF111114) else Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    // Previous clean Apple Soft Clear Glass status pill UI, with smooth spring size animation (disabled when Reduce Animations is ON)
    val isReducedMotion = LocalReduceAnimations.current
    Box(
        modifier = modifier
            .then(
                if (isReducedMotion) Modifier
                else Modifier.animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            )
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = RoundedCornerShape(50.dp),
                cornerRadius = 50.dp,
                tintColor = Color.White,
                surfaceAlpha = 0.16f,
                blurRadius = 20.dp,
                refractionHeight = 10.dp,
                refractionAmount = 18.dp
            )
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = statusText,
            color = Color.White,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = fontFamily,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun GameplayFloatingLiquidGlassHUD(
    backdrop: Backdrop,
    accentColor: Color,
    fontFamily: FontFamily,
    controller: ComposeUiController,
    game: chessGame,
    pieceStyle: Int,
    playerAvatarStyle: ProfileAvatarStyle = ProfileAvatarStyle(),
    playerDisplayName: String = "You",
    botDisplayName: String = "Bot",
    isFreestyleMode: Boolean,
    isPassAndPlayMode: Boolean,
    onHomeClick: () -> Unit,
    onToggleBoard3DClick: (Boolean) -> Unit,
    onFreestyleGearClick: () -> Unit,
    onPvpSettingsClick: () -> Unit,
    onOpponentProfileClick: () -> Unit = {},
    onUndoClick: () -> Unit,
    onSaveClick: () -> Unit,
    onNewGameClick: () -> Unit
) {
    val isLandscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val isLandscape3DCompact = isLandscape && controller.is3DBoardMode && !controller.isPostGameReviewMode

    val capturedSnap = remember(
        controller.boardMoveVersion,
        controller.currentReviewPlyIndex,
        controller.isInHistoricalReview,
        controller.isViewingStartOfGame,
        controller.isPostGameReviewMode
    ) {
        computeCapturedPiecesSnapshot(
            game = game,
            isInHistoricalReview = controller.isInHistoricalReview,
            isViewingStartOfGame = controller.isViewingStartOfGame,
            reviewRecords = controller.reviewMoveRecords,
            currentReviewPlyIndex = controller.currentReviewPlyIndex
        )
    }
    val isBottomWhite = !(game.isOnlineMultiplayerMode && !game.isOnlinePlayerWhite)
    val topIsWhite = !isBottomWhite
    val isVsBotOffline = !game.isOnlineMultiplayerMode && !isPassAndPlayMode && !isFreestyleMode
    val topLabel = when {
        game.isOnlineMultiplayerMode -> {
            val rawOpp = game.onlineOpponentName.orEmpty().trim()
            val withRating = if (controller.lichessOpponentRating > 0 && rawOpp.isNotBlank()) {
                "$rawOpp (${controller.lichessOpponentRating})"
            } else {
                rawOpp
            }
            withRating.take(20).ifBlank { if (topIsWhite) "White" else "Black" }
        }
        isVsBotOffline -> botDisplayName
        else -> "Black"
    }
    val bottomLabel = playerDisplayName.ifBlank { if (isBottomWhite) "White" else "Black" }
    val bottomAvatarStyle = playerAvatarStyle
    val topAvatarStyle = when {
        game.isOnlineMultiplayerMode -> ProfileAvatarStyle(
            bannerBgId = 3,
            bannerPieceId = 5,
            bannerPieceWhite = topIsWhite,
            bannerPieceStyle = pieceStyle
        )
        isVsBotOffline -> ProfileAvatarStyle(
            bannerBgId = 2,
            bannerPieceId = 4,
            bannerPieceWhite = false,
            bannerPieceStyle = pieceStyle
        )
        else -> ProfileAvatarStyle(
            bannerBgId = 7,
            bannerPieceId = 0,
            bannerPieceWhite = false,
            bannerPieceStyle = pieceStyle
        )
    }
    val topPieces = if (topIsWhite) capturedSnap.takenByWhite else capturedSnap.takenByBlack
    val topAdvantage = if (topIsWhite) {
        capturedSnap.whiteAdvantage.coerceAtLeast(0)
    } else {
        (-capturedSnap.whiteAdvantage).coerceAtLeast(0)
    }
    val bottomPieces = if (isBottomWhite) capturedSnap.takenByWhite else capturedSnap.takenByBlack
    val bottomAdvantage = if (isBottomWhite) {
        capturedSnap.whiteAdvantage.coerceAtLeast(0)
    } else {
        (-capturedSnap.whiteAdvantage).coerceAtLeast(0)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // TOP STACK: Floating Top Bar + Evaluation Bar + Horizontal Scrollable Move Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(
                    horizontal = if (isLandscape3DCompact) 16.dp else 14.dp,
                    vertical = if (isLandscape3DCompact) 8.dp else 12.dp
                ),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassSymbolCircleButton(
                    backdrop = backdrop,
                    symbolName = AppleSymbolView.SYM_HOME,
                    tintColor = accentColor,
                    size = 42.dp,
                    onClick = onHomeClick
                )

                // Interactive Morphing iOS Dynamic Island Status Pill
                DynamicIslandStatusPill(
                    backdrop = backdrop,
                    statusText = when {
                        controller.isInHistoricalReview && !controller.isPostGameReviewMode ->
                            "View Only • Tap >| for Live"
                        controller.isInHistoricalReview ->
                            "Reviewing History • Tap >| for Live"
                        else -> controller.turnStatusText
                    },
                    isReviewing = controller.isInHistoricalReview,
                    fontFamily = fontFamily,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(horizontal = 8.dp)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Subtle 2D / 3D board toggle matching existing Liquid Glass HUD button style
                    Box(
                        modifier = Modifier
                            .height(42.dp)
                            .liquidBouncyClick(pressedScale = 0.90f) {
                                onToggleBoard3DClick(!controller.is3DBoardMode)
                            }
                            .ios26LiquidGlass(
                                backdrop = backdrop,
                                shape = CircleShape,
                                cornerRadius = 21.dp,
                                tintColor = accentColor,
                                surfaceAlpha = 0.22f,
                                blurRadius = 12.dp,
                                refractionHeight = 12.dp,
                                refractionAmount = 24.dp
                            )
                            .padding(horizontal = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "2D",
                                color = if (!controller.is3DBoardMode) uiPrimaryText() else uiSecondaryText().copy(alpha = 0.55f),
                                fontSize = 11.5.sp,
                                fontWeight = if (!controller.is3DBoardMode) FontWeight.Bold else FontWeight.Medium,
                                fontFamily = fontFamily
                            )
                            Text(
                                text = "/",
                                color = uiSecondaryText().copy(alpha = 0.45f),
                                fontSize = 11.sp,
                                fontFamily = fontFamily
                            )
                            Text(
                                text = "3D",
                                color = if (controller.is3DBoardMode) uiPrimaryText() else uiSecondaryText().copy(alpha = 0.55f),
                                fontSize = 11.5.sp,
                                fontWeight = if (controller.is3DBoardMode) FontWeight.Bold else FontWeight.Medium,
                                fontFamily = fontFamily
                            )
                        }
                    }

                    if (isFreestyleMode) {
                        LiquidGlassSymbolCircleButton(
                            backdrop = backdrop,
                            symbolName = AppleSymbolView.SYM_GEAR,
                            tintColor = accentColor,
                            size = 42.dp,
                            onClick = onFreestyleGearClick
                        )
                    } else if (isPassAndPlayMode) {
                        LiquidGlassSymbolCircleButton(
                            backdrop = backdrop,
                            symbolName = AppleSymbolView.SYM_GEAR,
                            tintColor = accentColor,
                            size = 42.dp,
                            onClick = onPvpSettingsClick
                        )
                    } else if (game.isOnlineMultiplayerMode) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .liquidBouncyClick(pressedScale = 0.90f, highlightCornerRadius = 21.dp) {
                                    onOpponentProfileClick()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            ProfileBannerAvatarIcon(
                                avatarStyle = topAvatarStyle,
                                size = 40.dp,
                                showOnlineDot = true,
                                isOnline = true
                            )
                        }
                    }
                }
            }

            if (!controller.isPostGameReviewMode && controller.lastMoveActorTag.isNotEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CurrentMoveOwnerPill(
                        backdrop = backdrop,
                        actorTag = controller.lastMoveActorTag,
                        moveText = controller.lastMoveDisplayText,
                        isViewingHistory = controller.isInHistoricalReview,
                        stepIndex = controller.currentReviewPlyIndex,
                        totalMoves = controller.reviewMoveRecords.size,
                        fontFamily = fontFamily
                    )
                }
            }

            if (controller.isPostGameReviewMode && !controller.isLichessFairPlayLocked) {
                // Post-Game Animated White/Black Evaluation Bar (Fair-Play: disabled during live Lichess match)
                ChessEvaluationBar(
                    backdrop = backdrop,
                    evalScoreText = controller.evalScoreText,
                    evalWhiteFraction = controller.evalWhiteFraction,
                    activeMoveSummary = controller.activeMoveSummary,
                    activeBadgeSymbol = controller.activeMoveBadgeSymbol,
                    activeBadgeColorHex = controller.activeMoveBadgeColorHex,
                    accentColor = accentColor,
                    fontFamily = fontFamily
                )

                // Post-Game Horizontal Scrollable Move Strip (1. e4 ★  e5 ★  2. Nf3 👍  Nc6 ?!)
                HorizontalScrollableMoveStrip(
                    backdrop = backdrop,
                    records = controller.reviewMoveRecords,
                    currentPlyIndex = controller.currentReviewPlyIndex,
                    isViewingStart = controller.isViewingStartOfGame,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    onSelectPly = { plyIdx -> controller.onSelectReviewPly(plyIdx) }
                )
            } else if (!isLandscape3DCompact) {
                // Live Taken Pieces Strip (Top Player — shows profile/bot icon in both Multiplayer & Offline modes)
                CapturedPiecesStripPill(
                    backdrop = backdrop,
                    sideLabel = topLabel,
                    isWhiteSideOwner = topIsWhite,
                    capturedPieces = topPieces,
                    materialAhead = topAdvantage,
                    pieceStyle = pieceStyle,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    compactLandscape = isLandscape,
                    showProfileIcon = true,
                    avatarStyle = topAvatarStyle,
                    showOnlineDot = game.isOnlineMultiplayerMode,
                    onProfileIconClick = if (game.isOnlineMultiplayerMode) onOpponentProfileClick else null
                )
            }

            if (game.isOnlineMultiplayerMode && (controller.lichessWhiteTimeMs > 0L || controller.lichessBlackTimeMs > 0L)) {
                val topClockMs = if (topIsWhite) controller.lichessWhiteTimeMs else controller.lichessBlackTimeMs
                val botClockMs = if (isBottomWhite) controller.lichessWhiteTimeMs else controller.lichessBlackTimeMs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .ios26LiquidGlass(
                                backdrop = backdrop,
                                shape = RoundedCornerShape(14.dp),
                                cornerRadius = 14.dp,
                                tintColor = accentColor,
                                surfaceAlpha = 0.16f
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${topLabel.take(10)}: ${formatLichessClock(topClockMs)}",
                            color = uiPrimaryText(),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Box(
                        modifier = Modifier
                            .ios26LiquidGlass(
                                backdrop = backdrop,
                                shape = RoundedCornerShape(14.dp),
                                cornerRadius = 14.dp,
                                tintColor = Color(0xFF30D158),
                                surfaceAlpha = 0.18f
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${bottomLabel.take(10)}: ${formatLichessClock(botClockMs)}",
                            color = uiPrimaryText(),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            if (game.isOnlineMultiplayerMode && !controller.lichessNonBlockingNotice.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .ios26LiquidGlass(
                            backdrop = backdrop,
                            shape = RoundedCornerShape(14.dp),
                            cornerRadius = 14.dp,
                            tintColor = Color(0xFFFFD60A),
                            surfaceAlpha = 0.22f
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = controller.lichessNonBlockingNotice!!,
                        color = uiPrimaryText(),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = fontFamily,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // SIDE OR BOTTOM ACTION DOCK:
        // In Landscape 3D mode, dock Undo/Save/New vertically on the right edge to free 100% vertical height for the 3D board,
        // and anchor compact Taken Pieces pills cleanly along the open left corners!
        if (isLandscape3DCompact) {
            CapturedPiecesStripPill(
                backdrop = backdrop,
                sideLabel = topLabel,
                isWhiteSideOwner = topIsWhite,
                capturedPieces = topPieces,
                materialAhead = topAdvantage,
                pieceStyle = pieceStyle,
                accentColor = accentColor,
                fontFamily = fontFamily,
                compactLandscape = true,
                showProfileIcon = true,
                avatarStyle = topAvatarStyle,
                showOnlineDot = game.isOnlineMultiplayerMode,
                onProfileIconClick = if (game.isOnlineMultiplayerMode) onOpponentProfileClick else null,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 56.dp, start = 16.dp)
            )
            CapturedPiecesStripPill(
                backdrop = backdrop,
                sideLabel = bottomLabel,
                isWhiteSideOwner = isBottomWhite,
                capturedPieces = bottomPieces,
                materialAhead = bottomAdvantage,
                pieceStyle = pieceStyle,
                accentColor = accentColor,
                fontFamily = fontFamily,
                compactLandscape = true,
                showProfileIcon = true,
                avatarStyle = bottomAvatarStyle,
                showOnlineDot = game.isOnlineMultiplayerMode,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 14.dp, start = 16.dp)
            )
            if (!controller.isPostGameReviewMode &&
                !game.isPassAndPlayMode &&
                controller.reviewMoveRecords.isNotEmpty()
            ) {
                ViewOnlyMoveHistoryBar(
                    backdrop = backdrop,
                    accentColor = accentColor,
                    currentPlyIndex = controller.currentReviewPlyIndex,
                    totalMoves = controller.reviewMoveRecords.size,
                    isViewingStart = controller.isViewingStartOfGame,
                    isInHistoricalReview = controller.isInHistoricalReview,
                    fontFamily = fontFamily,
                    onFirst = { controller.onReviewFirst() },
                    onPrev = { controller.onReviewPrev() },
                    onNext = { controller.onReviewNext() },
                    onLive = { controller.onReviewLive() },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp)
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 14.dp)
                    .ios26LiquidGlass(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(50.dp),
                        cornerRadius = 50.dp,
                        tintColor = accentColor,
                        surfaceAlpha = 0.16f,
                        blurRadius = 16.dp,
                        refractionHeight = 16.dp,
                        refractionAmount = 32.dp
                    )
                    .padding(horizontal = 7.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!controller.isLichessFairPlayLocked) {
                    val canUndoLive = !controller.isInHistoricalReview || controller.isPostGameReviewMode
                    LiquidGlassSymbolCircleButton(
                        backdrop = backdrop,
                        symbolName = AppleSymbolView.SYM_UNDO,
                        tintColor = accentColor,
                        size = 42.dp,
                        enabled = canUndoLive,
                        onClick = onUndoClick
                    )
                }
                LiquidGlassSymbolCircleButton(
                    backdrop = backdrop,
                    symbolName = AppleSymbolView.SYM_SAVE,
                    tintColor = accentColor,
                    size = 42.dp,
                    onClick = onSaveClick
                )
                LiquidGlassSymbolCircleButton(
                    backdrop = backdrop,
                    symbolName = AppleSymbolView.SYM_NEW_GAME,
                    tintColor = accentColor,
                    size = 42.dp,
                    onClick = onNewGameClick
                )
            }
        } else {
        // BOTTOM STACK: Taken Pieces + Post-Game Review Controls (only after game ends / History review) + Quick Match Dock
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = if (controller.isPostGameReviewMode) 12.dp else 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (controller.isPostGameReviewMode && !controller.isLichessFairPlayLocked) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CapturedPiecesStripPill(
                        backdrop = backdrop,
                        sideLabel = bottomLabel,
                        isWhiteSideOwner = isBottomWhite,
                        capturedPieces = bottomPieces,
                        materialAhead = bottomAdvantage,
                        pieceStyle = pieceStyle,
                        accentColor = accentColor,
                        fontFamily = fontFamily,
                        compactLandscape = true,
                        showProfileIcon = true,
                        avatarStyle = bottomAvatarStyle,
                        showOnlineDot = game.isOnlineMultiplayerMode
                    )
                    CapturedPiecesStripPill(
                        backdrop = backdrop,
                        sideLabel = topLabel,
                        isWhiteSideOwner = topIsWhite,
                        capturedPieces = topPieces,
                        materialAhead = topAdvantage,
                        pieceStyle = pieceStyle,
                        accentColor = accentColor,
                        fontFamily = fontFamily,
                        compactLandscape = true,
                        showProfileIcon = true,
                        avatarStyle = topAvatarStyle,
                        showOnlineDot = game.isOnlineMultiplayerMode,
                        onProfileIconClick = if (game.isOnlineMultiplayerMode) onOpponentProfileClick else null
                    )
                }

                // Review Navigation Bar: |<  <  >  >|  +  Analyze Game (Stockfish Sequential Pass & Accuracy %)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .ios26LiquidGlass(
                            backdrop = backdrop,
                            shape = RoundedCornerShape(22.dp),
                            cornerRadius = 22.dp,
                            tintColor = accentColor,
                            surfaceAlpha = 0.18f,
                            blurRadius = 16.dp,
                            refractionHeight = 14.dp,
                            refractionAmount = 26.dp
                        )
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ReviewStepNavButton(
                        label = "|<",
                        enabled = controller.reviewMoveRecords.isNotEmpty() && !controller.isViewingStartOfGame,
                        fontFamily = fontFamily,
                        onClick = { controller.onReviewFirst() }
                    )
                    ReviewStepNavButton(
                        label = "<",
                        enabled = controller.reviewMoveRecords.isNotEmpty() && !controller.isViewingStartOfGame,
                        fontFamily = fontFamily,
                        onClick = { controller.onReviewPrev() }
                    )
                    ReviewStepNavButton(
                        label = ">",
                        enabled = controller.reviewMoveRecords.isNotEmpty() &&
                                (controller.isViewingStartOfGame || controller.currentReviewPlyIndex < controller.reviewMoveRecords.size - 1),
                        fontFamily = fontFamily,
                        onClick = { controller.onReviewNext() }
                    )
                    ReviewStepNavButton(
                        label = ">|",
                        enabled = controller.isInHistoricalReview,
                        fontFamily = fontFamily,
                        onClick = { controller.onReviewLive() }
                    )

                    // Analyze Game Button (Sequential Background Stockfish Pass + White/Black Accuracy % Summary)
                    val analyzeBtnTint = when {
                        controller.isAnalyzingGame -> Color(0xFF5C8BB0)
                        controller.hasCompletedGameAnalysis -> Color(0xFF1BACA6)
                        else -> Color(0xFF81B64C)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.94f) {
                                controller.onAnalyzeGamePass()
                            }
                            .background(
                                color = analyzeBtnTint.copy(alpha = 0.32f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val btnText = when {
                            controller.isAnalyzingGame -> controller.analysisProgressText.ifEmpty { "Analyzing..." }
                            controller.hasCompletedGameAnalysis ->
                                "W:${controller.whiteAccuracyPercent}% • B:${controller.blackAccuracyPercent}%"
                            else -> "Analyze Game"
                        }
                        Text(
                            text = btnText,
                            color = uiPrimaryText(),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = fontFamily,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                // Live Taken Pieces Strip (Bottom Player — works in both 2D & 3D)
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    CapturedPiecesStripPill(
                        backdrop = backdrop,
                        sideLabel = bottomLabel,
                        isWhiteSideOwner = isBottomWhite,
                        capturedPieces = bottomPieces,
                        materialAhead = bottomAdvantage,
                        pieceStyle = pieceStyle,
                        accentColor = accentColor,
                        fontFamily = fontFamily,
                        compactLandscape = isLandscape,
                        showProfileIcon = true,
                        avatarStyle = bottomAvatarStyle,
                        showOnlineDot = game.isOnlineMultiplayerMode
                    )
                }
            }

            // Live View-Only History Back/Forward Pill (2D & 3D, excluded from Offline PvP)
            if (!controller.isPostGameReviewMode &&
                !game.isPassAndPlayMode &&
                controller.reviewMoveRecords.isNotEmpty()
            ) {
                ViewOnlyMoveHistoryBar(
                    backdrop = backdrop,
                    accentColor = accentColor,
                    currentPlyIndex = controller.currentReviewPlyIndex,
                    totalMoves = controller.reviewMoveRecords.size,
                    isViewingStart = controller.isViewingStartOfGame,
                    isInHistoricalReview = controller.isInHistoricalReview,
                    fontFamily = fontFamily,
                    onFirst = { controller.onReviewFirst() },
                    onPrev = { controller.onReviewPrev() },
                    onNext = { controller.onReviewNext() },
                    onLive = { controller.onReviewLive() }
                )
            }

            // Quick Match Action Dock (Undo, Save, New Game + Resume Here when scrubbing history)
            Row(
                modifier = Modifier
                    .ios26LiquidGlass(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(50.dp),
                        cornerRadius = 50.dp,
                        tintColor = accentColor,
                        surfaceAlpha = 0.16f,
                        blurRadius = 16.dp,
                        refractionHeight = 16.dp,
                        refractionAmount = 32.dp
                    )
                    .padding(horizontal = 16.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(if (controller.isPostGameReviewMode) 14.dp else 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (controller.isLichessFairPlayLocked) {
                    val canAbort = game.moveAnalysisLog.size < 2
                    var confirmResign by remember { mutableStateOf(false) }

                    if (canAbort) {
                        Box(
                            modifier = Modifier
                                .liquidBouncyClick(pressedScale = 0.94f) {
                                    controller.onLichessAbort()
                                }
                                .background(iosOrange(), RoundedCornerShape(18.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "Abort",
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .liquidBouncyClick(pressedScale = 0.94f) {
                                confirmResign = false
                                controller.onLichessDraw()
                            }
                            .background(
                                color = if (controller.lichessOpponentOfferedDraw) iosGreen() else iosBlue(),
                                shape = RoundedCornerShape(18.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = if (controller.lichessOpponentOfferedDraw) "Accept Draw" else "Draw",
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }

                    Box(
                        modifier = Modifier
                            .liquidBouncyClick(pressedScale = 0.94f) {
                                if (!confirmResign) {
                                    confirmResign = true
                                } else {
                                    confirmResign = false
                                    controller.onLichessResign()
                                }
                            }
                            .background(
                                if (confirmResign) iosRed() else iosRed().copy(alpha = 0.88f),
                                RoundedCornerShape(18.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = if (confirmResign) "Tap to Resign" else "Resign",
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }
                } else {
                    if (controller.isPostGameReviewMode &&
                        controller.isInHistoricalReview &&
                        !game.isOnlineMultiplayerMode
                    ) {
                        Box(
                            modifier = Modifier
                                .liquidBouncyClick(pressedScale = 0.93f) {
                                    controller.onResumeFromReviewPly()
                                }
                                .background(
                                    color = Color(0xFF1BACA6).copy(alpha = 0.36f),
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "▶ Resume Here",
                                color = uiPrimaryText(),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = fontFamily
                            )
                        }
                    }
                    val canUndoLive = !controller.isInHistoricalReview || controller.isPostGameReviewMode
                    LiquidGlassSymbolCircleButton(
                        backdrop = backdrop,
                        symbolName = AppleSymbolView.SYM_UNDO,
                        tintColor = accentColor,
                        size = if (controller.isPostGameReviewMode) 42.dp else 46.dp,
                        enabled = canUndoLive,
                        onClick = onUndoClick
                    )
                    LiquidGlassSymbolCircleButton(
                        backdrop = backdrop,
                        symbolName = AppleSymbolView.SYM_SAVE,
                        tintColor = accentColor,
                        size = if (controller.isPostGameReviewMode) 42.dp else 46.dp,
                        onClick = onSaveClick
                    )
                    LiquidGlassSymbolCircleButton(
                        backdrop = backdrop,
                        symbolName = AppleSymbolView.SYM_NEW_GAME,
                        tintColor = accentColor,
                        size = if (controller.isPostGameReviewMode) 42.dp else 46.dp,
                        onClick = onNewGameClick
                    )
                }
            }
        }
        }
    }
}

private fun formatLichessClock(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

@Composable
fun ReviewStepNavButton(
    label: String,
    enabled: Boolean,
    fontFamily: FontFamily,
    onClick: () -> Unit
) {
    val isLight = isNothingLightTheme()
    Box(
        modifier = Modifier
            .liquidBouncyClick(pressedScale = 0.90f) {
                if (enabled) onClick()
            }
            .background(
                color = if (isLight) {
                    if (enabled) Color(0xFFEAEAEF) else Color(0xFFF3F3F7)
                } else {
                    if (enabled) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f)
                },
                shape = RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 11.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (enabled) uiPrimaryText() else uiPrimaryText().copy(alpha = 0.38f),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = fontFamily
        )
    }
}

@Composable
fun CurrentMoveOwnerPill(
    backdrop: Backdrop,
    actorTag: String,
    moveText: String,
    isViewingHistory: Boolean,
    stepIndex: Int,
    totalMoves: Int,
    fontFamily: FontFamily,
    modifier: Modifier = Modifier
) {
    val (tintColor, symbolChar, ownerLabel) = when (actorTag) {
        "YOU" -> Triple(Color(0xFF0A84FF), "▲", "Moved by You")
        "OPP" -> Triple(Color(0xFFFF9F0A), "▼", "Moved by Opponent")
        "W" -> Triple(Color(0xFFE5E5EA), "●", "White")
        "B" -> Triple(Color(0xFF8E8E93), "●", "Black")
        else -> return
    }
    val stepPrefix = if (isViewingHistory && stepIndex >= 0 && totalMoves > 0) {
        "Move ${stepIndex + 1}/$totalMoves • "
    } else {
        ""
    }
    Row(
        modifier = modifier
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = RoundedCornerShape(50.dp),
                cornerRadius = 50.dp,
                tintColor = tintColor,
                surfaceAlpha = 0.22f,
                blurRadius = 14.dp,
                refractionHeight = 10.dp,
                refractionAmount = 18.dp
            )
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .background(tintColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = symbolChar,
                color = if (actorTag == "W") Color(0xFF1C1C1E) else Color.White,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Black,
                fontFamily = fontFamily
            )
        }
        Text(
            text = "$stepPrefix$moveText • $ownerLabel",
            color = uiPrimaryText(),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = fontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ViewOnlyMoveHistoryBar(
    backdrop: Backdrop,
    accentColor: Color,
    currentPlyIndex: Int,
    totalMoves: Int,
    isViewingStart: Boolean,
    isInHistoricalReview: Boolean,
    fontFamily: FontFamily,
    onFirst: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onLive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusText = when {
        isViewingStart -> "Start"
        isInHistoricalReview && currentPlyIndex >= 0 -> "${currentPlyIndex + 1}/$totalMoves"
        else -> "Live"
    }
    Row(
        modifier = modifier
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = RoundedCornerShape(50.dp),
                cornerRadius = 50.dp,
                tintColor = if (isInHistoricalReview) Color(0xFFFF9F0A) else accentColor,
                surfaceAlpha = 0.18f,
                blurRadius = 16.dp,
                refractionHeight = 14.dp,
                refractionAmount = 24.dp
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ReviewStepNavButton(
            label = "|<",
            enabled = totalMoves > 0 && !isViewingStart,
            fontFamily = fontFamily,
            onClick = onFirst
        )
        ReviewStepNavButton(
            label = "<",
            enabled = totalMoves > 0 && !isViewingStart,
            fontFamily = fontFamily,
            onClick = onPrev
        )
        Text(
            text = statusText,
            color = if (isInHistoricalReview) Color(0xFFFFB340) else uiPrimaryText(),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = fontFamily,
            modifier = Modifier.padding(horizontal = 6.dp),
            maxLines = 1,
            softWrap = false
        )
        ReviewStepNavButton(
            label = ">",
            enabled = isInHistoricalReview && (isViewingStart || currentPlyIndex < totalMoves - 1),
            fontFamily = fontFamily,
            onClick = onNext
        )
        ReviewStepNavButton(
            label = ">|",
            enabled = isInHistoricalReview,
            fontFamily = fontFamily,
            onClick = onLive
        )
    }
}

@Composable
fun LiquidGlassSymbolCircleButton(
    backdrop: Backdrop,
    symbolName: String,
    tintColor: Color,
    size: Dp,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer { alpha = if (enabled) 1f else 0.36f }
            .liquidBouncyClick(pressedScale = if (enabled) 0.88f else 1f) {
                if (enabled) onClick()
            }
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = CircleShape,
                cornerRadius = size / 2,
                tintColor = tintColor,
                surfaceAlpha = 0.22f,
                blurRadius = 12.dp,
                refractionHeight = 12.dp,
                refractionAmount = 24.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        AndroidSymbolIcon(symbolName = symbolName, size = size * 0.52f, iconColor = uiIconColorInt())
    }
}

@Composable
fun AndroidSymbolIcon(symbolName: String, size: Dp, iconColor: Int = android.graphics.Color.WHITE) {
    AndroidView(
        factory = { ctx ->
            AppleSymbolView(ctx, symbolName, iconColor, 2.15f)
        },
        update = { view ->
            view.setSymbolName(symbolName)
            view.setIconColor(iconColor)
        },
        modifier = Modifier.size(size)
    )
}

@Composable
fun AppleCloudDownloadIcon(
    color: Color = Color(0xFF0A84FF),
    size: Dp = 22.dp
) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.095f, cap = StrokeCap.Round)

        // Cloud silhouette (authentic iOS icloud.and.arrow.down style)
        val cloudPath = Path().apply {
            moveTo(w * 0.28f, h * 0.64f)
            cubicTo(w * 0.12f, h * 0.64f, w * 0.10f, h * 0.42f, w * 0.25f, h * 0.39f)
            cubicTo(w * 0.27f, h * 0.19f, w * 0.56f, h * 0.14f, w * 0.66f, h * 0.32f)
            cubicTo(w * 0.84f, h * 0.31f, w * 0.90f, h * 0.62f, w * 0.72f, h * 0.64f)
        }
        drawPath(path = cloudPath, color = color, style = stroke)

        // Downward arrow stem
        drawLine(
            color = color,
            start = Offset(w * 0.50f, h * 0.44f),
            end = Offset(w * 0.50f, h * 0.84f),
            strokeWidth = w * 0.095f,
            cap = StrokeCap.Round
        )
        // Arrow head
        drawLine(
            color = color,
            start = Offset(w * 0.36f, h * 0.70f),
            end = Offset(w * 0.50f, h * 0.85f),
            strokeWidth = w * 0.095f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(w * 0.64f, h * 0.70f),
            end = Offset(w * 0.50f, h * 0.85f),
            strokeWidth = w * 0.095f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun AppleTrashIcon(
    color: Color = Color(0xFFFF3B30),
    size: Dp = 17.dp
) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.10f
        // Top lid bar
        drawLine(color, Offset(w * 0.18f, h * 0.26f), Offset(w * 0.82f, h * 0.26f), strokeWidth = sw, cap = StrokeCap.Round)
        // Handle
        drawLine(color, Offset(w * 0.38f, h * 0.16f), Offset(w * 0.62f, h * 0.16f), strokeWidth = sw, cap = StrokeCap.Round)
        // Bin body
        val body = Path().apply {
            moveTo(w * 0.26f, h * 0.28f)
            lineTo(w * 0.31f, h * 0.84f)
            lineTo(w * 0.69f, h * 0.84f)
            lineTo(w * 0.74f, h * 0.28f)
        }
        drawPath(body, color = color, style = Stroke(width = sw, cap = StrokeCap.Round))
        // Vertical ribs
        drawLine(color, Offset(w * 0.43f, h * 0.42f), Offset(w * 0.45f, h * 0.70f), strokeWidth = sw * 0.85f, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.57f, h * 0.42f), Offset(w * 0.55f, h * 0.70f), strokeWidth = sw * 0.85f, cap = StrokeCap.Round)
    }
}

/**
 * Authentic Apple App Store Download Button & Circular Progress Animation:
 * - Idle: Apple "Get" pill (with Apple System Blue #0A84FF text) or Blue Cloud-Download icon
 * - Downloading: Morphs smoothly into the circular Apple progress ring (dark track + animated #0A84FF arc + center blue pause bars)
 */
@Composable
fun AppleDownloadActionButton(
    isDownloading: Boolean,
    isConnecting: Boolean = false,
    isPaused: Boolean = false,
    progressFraction: Float,
    fontFamily: FontFamily,
    useCloudIconOnly: Boolean = false,
    onDownloadClick: () -> Unit,
    onPauseClick: () -> Unit = {}
) {
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isLight = isNothingLightTheme()
    val isReducedMotion = LocalReduceAnimations.current
    val noMotion = isNothingMinimal || isReducedMotion
    val appleBlue = Color(0xFF0A84FF)

    Box(
        modifier = Modifier.then(
            if (noMotion) Modifier
            else Modifier.animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        ),
        contentAlignment = Alignment.Center
    ) {
        if (isDownloading && isConnecting) {
            // Connecting / Preparing: Apple open-gap rotating ring (no pause bars, no comment)
            val spinAngle = if (noMotion) {
                0f
            } else {
                val inf = rememberInfiniteTransition(label = "applePreparingRingSpin")
                inf.animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 900, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "applePreparingAngle"
                ).value
            }

            val ringColor = if (isLight) Color(0xFF8E8E93) else Color.White.copy(alpha = 0.42f)

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .liquidBouncyClick(pressedScale = 0.88f, highlightCornerRadius = 17.dp, onClick = onPauseClick),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(32.dp)) {
                    val strokePx = 3.dp.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    drawArc(
                        color = ringColor,
                        startAngle = -90f + spinAngle,
                        sweepAngle = 285f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
            }
        } else if (isDownloading || isPaused) {
            // Actively Downloading (clickable Pause ❚❚) OR Paused (clickable Resume ▶)
            val clampedProgress = progressFraction.coerceIn(0.02f, 0.99f)
            val animatedProgress = if (noMotion) {
                clampedProgress
            } else {
                animateFloatAsState(
                    targetValue = clampedProgress,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessLow
                    ),
                    label = "appleDownloadRingProgress"
                ).value
            }

            val ringTrackColor = if (isLight) Color(0xFFD6D6DE) else Color(0xFF3A3A40)

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .liquidBouncyClick(
                        pressedScale = 0.88f,
                        highlightCornerRadius = 17.dp,
                        onClick = { if (isPaused) onDownloadClick() else onPauseClick() }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(32.dp)) {
                    val strokePx = 3.dp.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)

                    // Background Circular Track
                    drawArc(
                        color = ringTrackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )

                    // Live Apple System Blue Progress Arc
                    drawArc(
                        color = appleBlue,
                        startAngle = -90f,
                        sweepAngle = animatedProgress * 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )

                    if (isPaused) {
                        // Center Apple Blue Play/Resume Triangle (▶)
                        val triPath = Path().apply {
                            moveTo(size.width * 0.42f, size.height * 0.34f)
                            lineTo(size.width * 0.67f, size.height * 0.50f)
                            lineTo(size.width * 0.42f, size.height * 0.66f)
                            close()
                        }
                        drawPath(path = triPath, color = appleBlue)
                    } else {
                        // Center Iconic Apple Blue Pause Bars (❚❚)
                        val barW = size.width * 0.11f
                        val barH = size.height * 0.30f
                        val gap = size.width * 0.09f
                        val topY = (size.height - barH) / 2f
                        val leftBarX = size.width / 2f - gap / 2f - barW
                        val rightBarX = size.width / 2f + gap / 2f
                        val cr = CornerRadius(barW * 0.45f, barW * 0.45f)

                        drawRoundRect(
                            color = appleBlue,
                            topLeft = Offset(leftBarX, topY),
                            size = Size(barW, barH),
                            cornerRadius = cr
                        )
                        drawRoundRect(
                            color = appleBlue,
                            topLeft = Offset(rightBarX, topY),
                            size = Size(barW, barH),
                            cornerRadius = cr
                        )
                    }
                }
            }
        } else if (useCloudIconOnly) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .liquidBouncyClick(pressedScale = 0.88f, highlightCornerRadius = 17.dp, onClick = onDownloadClick)
                    .background(
                        color = if (isLight) Color(0xFFE6F0FF) else appleBlue.copy(alpha = 0.16f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                AppleCloudDownloadIcon(color = appleBlue, size = 20.dp)
            }
        } else {
            // Iconic Apple App Store "Get" Pill Button
            Box(
                modifier = Modifier
                    .liquidBouncyClick(pressedScale = 0.90f, highlightCornerRadius = 50.dp, onClick = onDownloadClick)
                    .background(
                        color = when {
                            isLight -> Color(0xFFE8E8EE)
                            isNothingMinimal -> Color(0xFF222228)
                            else -> Color(0xFFF2F2F7)
                        },
                        shape = RoundedCornerShape(50.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Get",
                    color = appleBlue,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
            }
        }
    }
}

@Composable
fun AiDifficultyLiquidGlassSheet(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    selectedEngineId: String,
    selectedDifficulty: Int,
    downloadingEngineId: String?,
    isDownloadConnecting: Boolean,
    downloadProgressText: String,
    downloadProgressFraction: Float,
    pausedDownloadEngineId: String?,
    pausedDownloadProgressText: String,
    pausedDownloadProgressFraction: Float,
    engineCatalogVersion: Int,
    isEngineDropdownExpanded: Boolean,
    onEngineDropdownExpandedChange: (Boolean) -> Unit,
    onSelectEngine: (String) -> Unit,
    onDownloadEngine: (String) -> Unit,
    onPauseEngine: (String) -> Unit,
    onSelectLevelOnly: (Int) -> Unit,
    onStartMatch: (String, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val catalog = remember { EngineDownloader.getEngineCatalog() }
    val activeSpec = remember(selectedEngineId) { EngineDownloader.findEngineById(selectedEngineId) }
    val activeInstalled = remember(selectedEngineId, engineCatalogVersion) {
        EngineDownloader.isEngineInstalled(context, activeSpec)
    }
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isLight = isNothingLightTheme()
    val isReducedMotion = LocalReduceAnimations.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.36f))
            .blockBackgroundTouches()
            .padding(horizontal = 16.dp, vertical = 22.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalInvertedModalGlass provides !isNothingMinimal) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .ios26LiquidGlass(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(28.dp),
                        cornerRadius = 28.dp,
                        tintColor = Color.White,
                        blurRadius = 14.dp,
                        refractionHeight = 10.dp,
                        refractionAmount = 18.dp,
                        isDarkModal = true
                    )
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Bot vs Player",
                            color = uiPrimaryText(),
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                        Text(
                            text = "Select chess engine & thinking level",
                            color = uiSecondaryText(),
                            fontSize = 12.5.sp,
                            fontFamily = fontFamily
                        )
                    }
                    LiquidGlassSymbolCircleButton(
                        backdrop = backdrop,
                        symbolName = AppleSymbolView.SYM_CLOSE,
                        tintColor = Color.White,
                        size = 36.dp,
                        onClick = onDismiss
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                LiquidSectionLabel(text = "CHESS ENGINE", fontFamily = fontFamily)

                val dropdownBg = when {
                    isLight -> Color(0xFFF3F3F7)
                    isNothingMinimal -> Color(0xFF16161A)
                    else -> Color(0xFF0E0E13).copy(alpha = 0.56f)
                }
                val dropdownBorder = when {
                    isLight -> Color(0xFFD4D4DC)
                    isNothingMinimal -> Color(0xFF2C2C32)
                    else -> Color.White.copy(alpha = 0.24f)
                }

                // Compact Dropdown Trigger Bar (Opens Floating Glassy Popover Menu Above)
                val activeDownloading = (downloadingEngineId == activeSpec.id)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidBouncyClick(pressedScale = 0.97f, highlightCornerRadius = 20.dp) {
                            settingsManager.playClickSound()
                            onEngineDropdownExpandedChange(!isEngineDropdownExpanded)
                        }
                        .background(dropdownBg, RoundedCornerShape(20.dp))
                        .border(1.dp, dropdownBorder, RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(uiChipBg(), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        AndroidSymbolIcon(
                            symbolName = AppleSymbolView.SYM_CPU,
                            size = 19.dp,
                            iconColor = uiIconColorInt()
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeSpec.displayName,
                            color = uiPrimaryText(),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                        Text(
                            text = "${activeSpec.thinkingStyle} • ${activeSpec.eloRange}",
                            color = uiSecondaryText(),
                            fontSize = 11.sp,
                            fontFamily = fontFamily
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    if (activeDownloading || pausedDownloadEngineId == activeSpec.id) {
                        val activePaused = !activeDownloading && pausedDownloadEngineId == activeSpec.id
                        AppleDownloadActionButton(
                            isDownloading = activeDownloading,
                            isConnecting = activeDownloading && isDownloadConnecting,
                            isPaused = activePaused,
                            progressFraction = if (activePaused) pausedDownloadProgressFraction else downloadProgressFraction,
                            fontFamily = fontFamily,
                            onDownloadClick = {
                                settingsManager.playClickSound()
                                onDownloadEngine(activeSpec.id)
                            },
                            onPauseClick = {
                                settingsManager.playClickSound()
                                onPauseEngine(activeSpec.id)
                            }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    } else if (!activeSpec.isBuiltIn && activeInstalled) {
                        Box(
                            modifier = Modifier
                                .background(Color(0xFF30D158).copy(alpha = if (isLight) 0.16f else 0.24f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Ready ✓",
                                color = if (isLight) Color(0xFF15803D) else Color(0xFF8EF0A6),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }

                    // Dropdown Chevron Indicator
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(uiChipBg(), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isEngineDropdownExpanded) "▴" else "▾",
                            color = uiPrimaryText(),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                LiquidSectionLabel(text = "THINKING LEVEL", fontFamily = fontFamily)

                Text(
                    text = SoundAndSettingsManager.getDifficultySubtitle(selectedDifficulty),
                    color = uiSecondaryText(),
                    fontSize = 12.sp,
                    fontFamily = fontFamily,
                    modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
                )

                IceGlassDifficultyPicker(
                    backdrop = backdrop,
                    settingsManager = settingsManager,
                    engineId = selectedEngineId,
                    selectedDifficulty = selectedDifficulty,
                    accentColor = Color.White,
                    fontFamily = fontFamily,
                    onSelectUnlocked = { level ->
                        settingsManager.playClickSound()
                        onSelectLevelOnly(level)
                    }
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Compact iPhone Blue Liquid Glass Play Button
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val buttonTitle = when {
                        activeInstalled -> "Play"
                        downloadingEngineId == selectedEngineId -> downloadProgressText.ifEmpty { "Loading..." }
                        else -> "Get"
                    }
                    AppleBlueLiquidPlayButton(
                        backdrop = backdrop,
                        label = buttonTitle,
                        showPlayIcon = activeInstalled,
                        fontFamily = fontFamily,
                        onClick = {
                            settingsManager.playClickSound()
                            if (activeInstalled) {
                                onStartMatch(selectedEngineId, selectedDifficulty)
                            } else if (downloadingEngineId == null) {
                                onDownloadEngine(selectedEngineId)
                            }
                        }
                    )
                }
            }
        }

        // =====================================================================
        // FLOATING GLASSY POPOVER DROPDOWN MENU (HOVERS ABOVE MODAL SHEET)
        // =====================================================================
        if (isEngineDropdownExpanded) {
            val noMotion = isNothingMinimal || isReducedMotion
            var entered by remember { mutableStateOf(noMotion) }
            LaunchedEffect(Unit) { entered = true }

            val popoverScale = if (noMotion) {
                1f
            } else {
                animateFloatAsState(
                    targetValue = if (entered) 1f else 0.90f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "floatingDropdownScale"
                ).value
            }
            val popoverAlpha = if (noMotion) {
                1f
            } else {
                animateFloatAsState(
                    targetValue = if (entered) 1f else 0f,
                    animationSpec = tween(durationMillis = 160),
                    label = "floatingDropdownAlpha"
                ).value
            }

            // Tap-outside backdrop to dismiss the floating popover
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        settingsManager.playClickSound()
                        onEngineDropdownExpandedChange(false)
                    },
                contentAlignment = Alignment.Center
            ) {
                // Floating Glassy Popover Card (Apple macOS/iOS Popover Style)
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.94f)
                        .graphicsLayer {
                            scaleX = popoverScale
                            scaleY = popoverScale
                            alpha = popoverAlpha
                        }
                        .shadow(
                            elevation = if (isNothingMinimal) 10.dp else 26.dp,
                            shape = RoundedCornerShape(24.dp),
                            clip = false
                        )
                        .then(
                            if (isNothingMinimal) {
                                Modifier
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(if (isLight) Color.White else Color(0xFF16161A))
                                    .border(1.dp, if (isLight) Color(0xFFD0D0DA) else Color(0xFF34343C), RoundedCornerShape(24.dp))
                            } else {
                                Modifier
                                    .ios26LiquidGlass(
                                        backdrop = backdrop,
                                        shape = RoundedCornerShape(24.dp),
                                        cornerRadius = 24.dp,
                                        tintColor = Color.White,
                                        surfaceAlpha = 0.14f,
                                        blurRadius = 26.dp,
                                        refractionHeight = 10.dp,
                                        refractionAmount = 18.dp,
                                        isDarkModal = false
                                    )
                                    .background(Color(0xFF141418).copy(alpha = 0.78f), RoundedCornerShape(24.dp))
                            }
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { /* absorb inner taps */ }
                        .padding(vertical = 10.dp)
                ) {
                    // Subtle Popover Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Select Chess Engine",
                            color = uiSecondaryText(),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = "Tap outside to close",
                            color = uiSecondaryText().copy(alpha = 0.65f),
                            fontSize = 10.5.sp,
                            fontFamily = fontFamily
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(if (isLight) Color(0xFFE2E2EA) else Color.White.copy(alpha = 0.10f))
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 4.dp)
                    ) {
                        catalog.forEachIndexed { idx, spec ->
                            val isInstalled = remember(spec.id, engineCatalogVersion) {
                                EngineDownloader.isEngineInstalled(context, spec)
                            }
                            val isSelected = (spec.id == selectedEngineId)
                            val isDownloadingThis = (downloadingEngineId == spec.id)
                            val isConnectingThis = isDownloadingThis && isDownloadConnecting
                            val isPausedThis = !isDownloadingThis && (pausedDownloadEngineId == spec.id)
                            val rowProgressText = when {
                                isDownloadingThis && !isConnectingThis -> downloadProgressText
                                isPausedThis -> pausedDownloadProgressText
                                else -> ""
                            }

                            // Divider separating Built-in from Downloadable UCI Engines
                            if (idx > 0 && catalog[idx - 1].isBuiltIn && !spec.isBuiltIn) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 6.dp)
                                        .height(1.dp)
                                        .background(if (isLight) Color(0xFFDCDCE4) else Color.White.copy(alpha = 0.14f))
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .liquidBouncyClick(pressedScale = 0.97f, highlightCornerRadius = 14.dp) {
                                        settingsManager.playClickSound()
                                        if (isInstalled) {
                                            onSelectEngine(spec.id)
                                            onEngineDropdownExpandedChange(false)
                                        } else if (isDownloadingThis) {
                                            onPauseEngine(spec.id)
                                        } else {
                                            onDownloadEngine(spec.id)
                                        }
                                    }
                                    .background(
                                        if (isSelected) {
                                            if (isLight) Color(0xFFECECF2) else Color.White.copy(alpha = 0.12f)
                                        } else Color.Transparent
                                    )
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Left Gutter Checkmark / Cloud Icon (matches Apple Popover Menu)
                                Box(
                                    modifier = Modifier.width(26.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected && isInstalled) {
                                        Text(
                                            text = "✓",
                                            color = if (isLight) Color(0xFF111114) else Color.White,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else if (!isInstalled && !spec.isBuiltIn) {
                                        AppleCloudDownloadIcon(
                                            color = Color(0xFF0A84FF),
                                            size = 18.dp
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(6.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = spec.displayName,
                                        color = uiPrimaryText(),
                                        fontSize = 14.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                        fontFamily = fontFamily
                                    )
                                    Text(
                                        text = if (rowProgressText.isNotEmpty()) rowProgressText else "${spec.thinkingStyle} • ${spec.eloRange}",
                                        color = if (rowProgressText.isNotEmpty()) Color(0xFF4AA8FF) else uiSecondaryText(),
                                        fontSize = 11.5.sp,
                                        fontWeight = if (rowProgressText.isNotEmpty()) FontWeight.SemiBold else FontWeight.Normal,
                                        fontFamily = fontFamily
                                    )
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                // Right Status or Apple Animated Download / Pause / Resume Button
                                if (isDownloadingThis || isPausedThis) {
                                    AppleDownloadActionButton(
                                        isDownloading = isDownloadingThis,
                                        isConnecting = isConnectingThis,
                                        isPaused = isPausedThis,
                                        progressFraction = if (isPausedThis) pausedDownloadProgressFraction else downloadProgressFraction,
                                        fontFamily = fontFamily,
                                        onDownloadClick = {
                                            settingsManager.playClickSound()
                                            onDownloadEngine(spec.id)
                                        },
                                        onPauseClick = {
                                            settingsManager.playClickSound()
                                            onPauseEngine(spec.id)
                                        }
                                    )
                                } else if (spec.isBuiltIn) {
                                    Text(
                                        text = "Built-in",
                                        color = uiSecondaryText(),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        fontFamily = fontFamily
                                    )
                                } else if (isInstalled) {
                                    Text(
                                        text = "Ready",
                                        color = if (isLight) Color(0xFF15803D) else Color(0xFF30D158),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = fontFamily
                                    )
                                } else {
                                    AppleDownloadActionButton(
                                        isDownloading = false,
                                        isConnecting = false,
                                        isPaused = false,
                                        progressFraction = 0f,
                                        fontFamily = fontFamily,
                                        useCloudIconOnly = false,
                                        onDownloadClick = {
                                            settingsManager.playClickSound()
                                            onDownloadEngine(spec.id)
                                        },
                                        onPauseClick = {}
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FreestyleModeSwitcherLiquidGlassSheet(
    backdrop: Backdrop,
    game: chessGame,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    onSwitchMode: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var whiteToMove by remember { mutableStateOf(game.isWhiteTurn) }
    val useInvertedGlass = !LocalLowProcessorAmoledMode.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.34f))
            .blockBackgroundTouches()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalInvertedModalGlass provides useInvertedGlass) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(24.dp),
                    cornerRadius = 24.dp,
                    tintColor = accentColor,
                    blurRadius = 14.dp,
                    refractionHeight = 10.dp,
                    refractionAmount = 18.dp,
                    isDarkModal = true
                )
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Freestyle Mode",
                    color = uiPrimaryText(),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
                LiquidGlassSymbolCircleButton(
                    backdrop = backdrop,
                    symbolName = AppleSymbolView.SYM_CLOSE,
                    tintColor = accentColor,
                    size = 36.dp,
                    onClick = onDismiss
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Continue from this custom board position in Vs Computer or Vs Player mode",
                color = uiSecondaryText(),
                fontSize = 13.sp,
                fontFamily = fontFamily
            )

            Spacer(modifier = Modifier.height(16.dp))
            LiquidSectionLabel(text = "NEXT TURN TO MOVE", fontFamily = fontFamily)

            LiquidSegmentedPicker(
                backdrop = backdrop,
                options = listOf("White to Move", "Black to Move"),
                selectedIndex = if (whiteToMove) 0 else 1,
                accentColor = accentColor,
                fontFamily = fontFamily,
                onSelect = { idx ->
                    settingsManager.playClickSound()
                    whiteToMove = (idx == 0)
                    game.isWhiteTurn = whiteToMove
                }
            )

            Spacer(modifier = Modifier.height(16.dp))
            LiquidSectionLabel(text = "SWITCH GAMEPLAY MODE", fontFamily = fontFamily)

            LiquidGlassNavigationCard(
                backdrop = backdrop,
                symbolName = AppleSymbolView.SYM_CPU,
                tintColor = Color(0xFFE5A454),
                title = "Play vs Computer",
                subtitle = "Continue position vs ${settingsManager.difficultyLabel}",
                fontFamily = fontFamily,
                onClick = {
                    settingsManager.playClickSound()
                    onSwitchMode("standard")
                }
            )

            LiquidGlassNavigationCard(
                backdrop = backdrop,
                symbolName = AppleSymbolView.SYM_PERSONS,
                tintColor = Color(0xFFD97706),
                title = "Play vs Player (2P)",
                subtitle = "Continue position in 2-Player Pass & Play",
                fontFamily = fontFamily,
                onClick = {
                    settingsManager.playClickSound()
                    onSwitchMode("pass_and_play")
                }
            )
        }
        }
    }
}

@Composable
fun LiquidSwitchRow(
    label: String,
    checked: Boolean,
    accentColor: Color,
    fontFamily: FontFamily,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = uiPrimaryText(),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = fontFamily,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        AppleLiquidSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

/**
 * Authentic Apple iOS 26 Toggle Switch:
 * - Glass UI ON: Vibrant Apple System Blue (#0A84FF) track + crisp White thumb (never washed-out white-on-white)
 * - Glass UI OFF: Frosted translucent track + crisp White thumb
 * - Apple iOS Liquid Press Animation: thumb stretches smoothly into a pill while pressed and spring-glides on toggle
 * - Nothing Minimal / Reduce Animations: crisp instant state transition with zero spring/stretch overhead
 */
@Composable
fun AppleLiquidSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isLight = isNothingLightTheme()
    val isReducedMotion = LocalReduceAnimations.current
    val noMotion = isNothingMinimal || isReducedMotion

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val trackWidth = 54.dp
    val trackHeight = 32.dp
    val thumbPad = 3.dp
    val baseThumbSize = 26.dp

    val targetThumbWidth = if (!noMotion && isPressed) 33.dp else baseThumbSize
    val thumbWidth = if (noMotion) {
        baseThumbSize
    } else {
        animateDpAsState(
            targetValue = targetThumbWidth,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "appleSwitchThumbStretch"
        ).value
    }

    val targetOffsetX = if (checked) (trackWidth - thumbWidth - thumbPad) else thumbPad
    val thumbOffsetX = if (noMotion) {
        targetOffsetX
    } else {
        animateDpAsState(
            targetValue = targetOffsetX,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "appleSwitchThumbSlide"
        ).value
    }

    val pressScale = if (noMotion) {
        1f
    } else {
        animateFloatAsState(
            targetValue = if (isPressed) 0.95f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "appleSwitchPressScale"
        ).value
    }

    val targetTrackColor = when {
        isNothingMinimal && checked -> Color(0xFFD71921)
        isNothingMinimal && isLight -> Color(0xFFD8D8E0)
        isNothingMinimal -> Color(0xFF232328)
        checked -> Color(0xFF0A84FF) // Authentic Apple iOS System Blue
        else -> Color.White.copy(alpha = 0.22f)
    }
    val trackColor = if (noMotion) {
        targetTrackColor
    } else {
        animateColorAsState(
            targetValue = targetTrackColor,
            animationSpec = tween(durationMillis = 220),
            label = "appleSwitchTrackColor"
        ).value
    }

    val trackBorderColor = when {
        isNothingMinimal && checked -> Color(0xFFD71921)
        isNothingMinimal && isLight -> Color(0xFFC2C2CC)
        isNothingMinimal -> Color(0xFF3A3A42)
        checked -> Color(0xFF5AC8FA).copy(alpha = 0.72f)
        else -> Color.White.copy(alpha = 0.34f)
    }

    Box(
        modifier = Modifier
            .size(width = trackWidth, height = trackHeight)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .background(trackColor, CircleShape)
            .border(1.dp, trackBorderColor, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.CenterStart
    ) {
        // Subtle Apple glass top gloss sheen on the track in Glass UI mode
        if (!isNothingMinimal) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (checked) 0.22f else 0.14f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        // Crisp Pure White iOS Thumb with soft drop shadow & liquid stretch on press
        Box(
            modifier = Modifier
                .offset(x = thumbOffsetX)
                .size(width = thumbWidth, height = baseThumbSize)
                .then(
                    if (isNothingMinimal) Modifier
                    else Modifier.shadow(elevation = 4.dp, shape = CircleShape, clip = false)
                )
                .background(Color.White, CircleShape)
        )
    }
}

@Composable
fun LiquidSegmentedPicker(
    backdrop: Backdrop,
    options: List<String>,
    selectedIndex: Int,
    accentColor: Color,
    fontFamily: FontFamily,
    onSelect: (Int) -> Unit
) {
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isLight = isNothingLightTheme()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = when {
                    isLight -> Color(0xFFEAEAEF)
                    isNothingMinimal -> Color(0xFF0A0A0C)
                    else -> Color.Black.copy(alpha = 0.25f)
                },
                shape = RoundedCornerShape(14.dp)
            )
            .then(
                if (isNothingMinimal) {
                    Modifier.border(
                        1.dp,
                        if (isLight) Color(0xFFD4D4DC) else Color(0xFF26262B),
                        RoundedCornerShape(14.dp)
                    )
                } else Modifier
            )
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { idx, text ->
            val selected = (idx == selectedIndex)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .liquidBouncyClick(pressedScale = 0.94f) { onSelect(idx) }
                    .then(
                        if (selected) {
                            if (isNothingMinimal) {
                                Modifier
                                    .background(if (isLight) Color.White else Color(0xFF242429), RoundedCornerShape(10.dp))
                                    .border(1.dp, if (isLight) Color(0xFFC4C4CE) else Color(0xFF4A4A52), RoundedCornerShape(10.dp))
                            } else {
                                Modifier.ios26LiquidGlass(
                                    backdrop = backdrop,
                                    shape = RoundedCornerShape(11.dp),
                                    cornerRadius = 11.dp,
                                    tintColor = accentColor,
                                    surfaceAlpha = 0.30f,
                                    blurRadius = 8.dp,
                                    refractionHeight = 8.dp,
                                    refractionAmount = 16.dp
                                )
                            }
                        } else {
                            Modifier
                        }
                    )
                    .padding(vertical = 9.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = text,
                    color = if (isLight) {
                        if (selected) Color(0xFF111114) else Color(0xFF60606A)
                    } else {
                        if (selected) Color.White else Color.White.copy(alpha = 0.65f)
                    },
                    fontSize = if (isNothingMinimal) 11.5.sp else 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    fontFamily = fontFamily,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun GameOverLiquidGlassSheet(
    backdrop: Backdrop,
    accentColor: Color,
    fontFamily: FontFamily,
    resultMessage: String,
    unlockNoticeMessage: String? = null,
    canAnalyze: Boolean,
    onAnalyzeGame: () -> Unit,
    onHome: () -> Unit,
    onPlayAgain: () -> Unit
) {
    val useInvertedGlass = !LocalLowProcessorAmoledMode.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.36f))
            .blockBackgroundTouches()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalInvertedModalGlass provides useInvertedGlass) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(24.dp),
                    cornerRadius = 24.dp,
                    tintColor = accentColor,
                    blurRadius = 14.dp,
                    refractionHeight = 10.dp,
                    refractionAmount = 18.dp,
                    isDarkModal = true
                )
                .padding(26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = resultMessage,
                color = uiPrimaryText(),
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily,
                textAlign = TextAlign.Center
            )

            if (!unlockNoticeMessage.isNullOrEmpty()) {
                val isPositiveUnlock = unlockNoticeMessage.startsWith("Unlocked")
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = if (isPositiveUnlock) Color(0xFF0A84FF).copy(alpha = 0.22f) else uiChipBg(),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .border(
                            width = 1.dp,
                            color = if (isPositiveUnlock) Color(0xFF7DD3FC).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = unlockNoticeMessage,
                        color = if (isPositiveUnlock) Color(0xFFE0F7FF) else uiSecondaryText(),
                        fontSize = 12.5.sp,
                        fontWeight = if (isPositiveUnlock) FontWeight.Bold else FontWeight.Medium,
                        fontFamily = fontFamily,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (canAnalyze) {
                Spacer(modifier = Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidBouncyClick(onClick = onAnalyzeGame)
                        .ios26LiquidGlass(
                            backdrop = backdrop,
                            shape = RoundedCornerShape(16.dp),
                            cornerRadius = 16.dp,
                            tintColor = Color(0xFF30D158),
                            surfaceAlpha = 0.28f
                        )
                        .padding(vertical = 12.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Analyze Game",
                        color = uiPrimaryText(),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassSymbolCircleButton(
                    backdrop = backdrop,
                    symbolName = AppleSymbolView.SYM_HOME,
                    tintColor = accentColor,
                    size = 50.dp,
                    onClick = onHome
                )
                LiquidGlassSymbolCircleButton(
                    backdrop = backdrop,
                    symbolName = AppleSymbolView.SYM_NEW_GAME,
                    tintColor = accentColor,
                    size = 50.dp,
                    onClick = onPlayAgain
                )
            }
        }
        }
    }
}

@Composable
fun NewGameWarningLiquidGlassSheet(
    backdrop: Backdrop,
    accentColor: Color,
    fontFamily: FontFamily,
    onCancel: () -> Unit,
    onConfirmNewGame: () -> Unit
) {
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val useInvertedGlass = !isNothingMinimal
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.36f))
            .blockBackgroundTouches()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalInvertedModalGlass provides useInvertedGlass) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(24.dp),
                    cornerRadius = 24.dp,
                    tintColor = accentColor,
                    blurRadius = 14.dp,
                    refractionHeight = 10.dp,
                    refractionAmount = 18.dp,
                    isDarkModal = true
                )
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Start New Game?",
                color = uiPrimaryText(),
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Your current match is still in progress. Starting a new game will reset the board.",
                color = uiSecondaryText(),
                fontSize = 13.sp,
                fontFamily = fontFamily,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .liquidBouncyClick(pressedScale = 0.94f, onClick = onCancel)
                        .background(
                            if (useInvertedGlass) Color(0xFF0E0E13).copy(alpha = 0.60f) else uiChipBg(),
                            RoundedCornerShape(16.dp)
                        )
                        .then(
                            if (useInvertedGlass) Modifier.border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(16.dp))
                            else Modifier
                        )
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cancel",
                        color = uiPrimaryText(),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = fontFamily
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .liquidBouncyClick(pressedScale = 0.94f, onClick = onConfirmNewGame)
                        .background(Color(0xFFD71921), RoundedCornerShape(16.dp))
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "New Game",
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily
                    )
                }
            }
        }
        }
    }
}

@Composable
fun LeaveMidGameWarningLiquidGlassSheet(
    backdrop: Backdrop,
    accentColor: Color,
    fontFamily: FontFamily,
    isAutoSaveEnabled: Boolean,
    onKeepPlaying: () -> Unit,
    onConfirmLeaveGame: () -> Unit
) {
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val useInvertedGlass = !isNothingMinimal
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.36f))
            .blockBackgroundTouches()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalInvertedModalGlass provides useInvertedGlass) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .ios26LiquidGlass(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(24.dp),
                        cornerRadius = 24.dp,
                        tintColor = accentColor,
                        blurRadius = 14.dp,
                        refractionHeight = 10.dp,
                        refractionAmount = 18.dp,
                        isDarkModal = true
                    )
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Leave Current Match?",
                    color = uiPrimaryText(),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (isAutoSaveEnabled) {
                        "Your game is still in progress. Your match will be auto-saved so you can resume anytime from Play."
                    } else {
                        "Your game is still in progress. Auto-Save is turned off, so leaving now will lose unsaved moves."
                    },
                    color = uiSecondaryText(),
                    fontSize = 13.sp,
                    fontFamily = fontFamily,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.94f, onClick = onKeepPlaying)
                            .background(
                                if (useInvertedGlass) Color(0xFF0E0E13).copy(alpha = 0.60f) else uiChipBg(),
                                RoundedCornerShape(16.dp)
                            )
                            .then(
                                if (useInvertedGlass) Modifier.border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(16.dp))
                                else Modifier
                            )
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Keep Playing",
                            color = uiPrimaryText(),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = fontFamily
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.94f, onClick = onConfirmLeaveGame)
                            .background(Color(0xFFD71921), RoundedCornerShape(16.dp))
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Leave Match",
                            color = Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExitAppWarningLiquidGlassSheet(
    backdrop: Backdrop,
    accentColor: Color,
    fontFamily: FontFamily,
    onStay: () -> Unit,
    onConfirmExitApp: () -> Unit
) {
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val useInvertedGlass = !isNothingMinimal
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.36f))
            .blockBackgroundTouches()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalInvertedModalGlass provides useInvertedGlass) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .ios26LiquidGlass(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(24.dp),
                        cornerRadius = 24.dp,
                        tintColor = accentColor,
                        blurRadius = 14.dp,
                        refractionHeight = 10.dp,
                        refractionAmount = 18.dp,
                        isDarkModal = true
                    )
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Exit Chessera?",
                    color = uiPrimaryText(),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Are you sure you want to leave and close the chess app?",
                    color = uiSecondaryText(),
                    fontSize = 13.sp,
                    fontFamily = fontFamily,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.94f, onClick = onStay)
                            .background(
                                if (useInvertedGlass) Color(0xFF0E0E13).copy(alpha = 0.60f) else uiChipBg(),
                                RoundedCornerShape(16.dp)
                            )
                            .then(
                                if (useInvertedGlass) Modifier.border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(16.dp))
                                else Modifier
                            )
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Stay",
                            color = uiPrimaryText(),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = fontFamily
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.94f, onClick = onConfirmExitApp)
                            .background(Color(0xFFD71921), RoundedCornerShape(16.dp))
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Exit App",
                            color = Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }
                }
            }
        }
    }
}

/**
 * Authentic Apple iOS Destructive Delete Confirmation Alert Dialog
 * Confirms before removing any downloaded chess bot engine from device storage.
 */
@Composable
fun AppleDeleteBotConfirmSheet(
    backdrop: Backdrop,
    spec: EngineDownloader.EngineSpec,
    fontFamily: FontFamily,
    onCancel: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val context = LocalContext.current
    val sizeLabel = remember(spec.id) { EngineDownloader.getInstalledEngineSizeLabel(context, spec) }
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isLight = isNothingLightTheme()
    val useInvertedGlass = !isNothingMinimal
    val dividerColor = if (isLight) Color(0xFFD8D8E0) else Color.White.copy(alpha = 0.16f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.34f))
            .blockBackgroundTouches()
            .padding(horizontal = 34.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalInvertedModalGlass provides useInvertedGlass) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .ios26LiquidGlass(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(26.dp),
                        cornerRadius = 26.dp,
                        tintColor = Color.White,
                        blurRadius = 14.dp,
                        refractionHeight = 10.dp,
                        refractionAmount = 18.dp,
                        isDarkModal = true
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Apple Red Warning Trash Badge
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .background(Color(0xFFFF3B30).copy(alpha = 0.18f), CircleShape)
                            .border(1.dp, Color(0xFFFF3B30).copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        AppleTrashIcon(color = Color(0xFFFF3B30), size = 22.dp)
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Delete “${spec.displayName}”?",
                        color = uiPrimaryText(),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(7.dp))

                    val sizePart = if (sizeLabel.isNotEmpty()) " ($sizeLabel)" else ""
                    Text(
                        text = "This will permanently remove the downloaded chess bot engine$sizePart from your device. You can download it again anytime.",
                        color = uiSecondaryText(),
                        fontSize = 13.sp,
                        fontFamily = fontFamily,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                }

                // Authentic Apple Alert Horizontal Hairline Divider
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(dividerColor)
                )

                // Apple Alert Split Action Row (Cancel | Destructive Red Delete)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.94f, highlightCornerRadius = 16.dp, onClick = onCancel)
                            .background(
                                color = if (useInvertedGlass) Color(0xFF0E0E13).copy(alpha = 0.60f) else uiChipBg(),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .then(
                                if (useInvertedGlass) Modifier.border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
                                else Modifier
                            )
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Cancel",
                            color = if (isNothingMinimal) uiPrimaryText() else Color(0xFF4AA8FF),
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = fontFamily
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.94f, highlightCornerRadius = 16.dp, onClick = onConfirmDelete)
                            .background(
                                color = Color(0xFFFF3B30),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Delete Bot",
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }
                }
            }
        }
    }
}

/**
 * Explicit F-Droid-friendly user consent modal before downloading optional open-source UCI engines.
 */
@Composable
fun AppleEngineDownloadConsentSheet(
    backdrop: Backdrop,
    spec: EngineDownloader.EngineSpec,
    fontFamily: FontFamily,
    onCancel: () -> Unit,
    onConfirmDownload: () -> Unit
) {
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isLight = isNothingLightTheme()
    val useInvertedGlass = !isNothingMinimal
    val dividerColor = if (isLight) Color(0xFFD8D8E0) else Color.White.copy(alpha = 0.16f)
    val licenseName = if (spec.id == EngineDownloader.ENGINE_ID_LOZZA) "MIT License" else "GNU GPL v3"
    val sizeMbLabel = if (spec.estimatedSizeKb >= 1024) {
        String.format(Locale.US, "~%.1f MB", spec.estimatedSizeKb / 1024.0)
    } else {
        "~${spec.estimatedSizeKb} KB"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.36f))
            .blockBackgroundTouches()
            .padding(horizontal = 30.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalInvertedModalGlass provides useInvertedGlass) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .ios26LiquidGlass(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(26.dp),
                        cornerRadius = 26.dp,
                        tintColor = Color(0xFF0A84FF),
                        blurRadius = 16.dp,
                        refractionHeight = 10.dp,
                        refractionAmount = 18.dp,
                        isDarkModal = true
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Download ${spec.displayName}?",
                        color = uiPrimaryText(),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Built-in bots run completely offline. Downloading this optional open-source UCI engine ($licenseName • $sizeMbLabel) fetches JavaScript engine code from:\n${spec.downloadUrl}",
                        color = uiSecondaryText(),
                        fontSize = 12.sp,
                        fontFamily = fontFamily,
                        textAlign = TextAlign.Center,
                        lineHeight = 17.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(dividerColor)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.94f, highlightCornerRadius = 16.dp, onClick = onCancel)
                            .background(
                                color = if (useInvertedGlass) Color(0xFF0E0E13).copy(alpha = 0.60f) else uiChipBg(),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .then(
                                if (useInvertedGlass) Modifier.border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
                                else Modifier
                            )
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Cancel",
                            color = if (isNothingMinimal) uiPrimaryText() else Color(0xFF4AA8FF),
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = fontFamily
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.94f, highlightCornerRadius = 16.dp, onClick = onConfirmDownload)
                            .background(
                                color = Color(0xFF0A84FF),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Download",
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }
                }
            }
        }
    }
}

/**
 * Apple iOS Destructive Confirmation Alert for removing the optional 3D Chessboard pack.
 */
@Composable
fun AppleDeleteBoard3DConfirmSheet(
    backdrop: Backdrop,
    fontFamily: FontFamily,
    onCancel: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val context = LocalContext.current
    val sizeLabel = remember { Board3DDownloader.getInstalledSizeLabel(context) }
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isLight = isNothingLightTheme()
    val useInvertedGlass = !isNothingMinimal
    val dividerColor = if (isLight) Color(0xFFD8D8E0) else Color.White.copy(alpha = 0.16f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.34f))
            .blockBackgroundTouches()
            .padding(horizontal = 34.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalInvertedModalGlass provides useInvertedGlass) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .ios26LiquidGlass(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(26.dp),
                        cornerRadius = 26.dp,
                        tintColor = Color.White,
                        blurRadius = 14.dp,
                        refractionHeight = 10.dp,
                        refractionAmount = 18.dp,
                        isDarkModal = true
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .background(Color(0xFFFF3B30).copy(alpha = 0.18f), CircleShape)
                            .border(1.dp, Color(0xFFFF3B30).copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        AppleTrashIcon(color = Color(0xFFFF3B30), size = 22.dp)
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Delete “3D Chessboard”?",
                        color = uiPrimaryText(),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(7.dp))

                    val sizePart = if (sizeLabel.isNotEmpty()) " ($sizeLabel)" else ""
                    Text(
                        text = "This will permanently remove the 3D board engine$sizePart from your device to save storage. Your 2D board stays ready, and you can re-download 3D anytime.",
                        color = uiSecondaryText(),
                        fontSize = 13.sp,
                        fontFamily = fontFamily,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(dividerColor)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.94f, highlightCornerRadius = 16.dp, onClick = onCancel)
                            .background(
                                color = if (useInvertedGlass) Color(0xFF0E0E13).copy(alpha = 0.60f) else uiChipBg(),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .then(
                                if (useInvertedGlass) Modifier.border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
                                else Modifier
                            )
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Cancel",
                            color = if (isNothingMinimal) uiPrimaryText() else Color(0xFF4AA8FF),
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = fontFamily
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.94f, highlightCornerRadius = 16.dp, onClick = onConfirmDelete)
                            .background(
                                color = Color(0xFFFF3B30),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Delete 3D",
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }
                }
            }
        }
    }
}

/**
 * On-demand Apple Liquid Glass download sheet shown when tapping "3D" during a match
 * while the optional 3D Chessboard pack has not been downloaded yet.
 */
@Composable
fun Board3DDownloadLiquidGlassSheet(
    backdrop: Backdrop,
    accentColor: Color,
    fontFamily: FontFamily,
    isDownloading: Boolean,
    isConnecting: Boolean,
    progressText: String,
    progressFraction: Float,
    isPaused: Boolean,
    pausedProgressText: String,
    pausedProgressFraction: Float,
    errorMessage: String?,
    onDownloadClick: () -> Unit,
    onPauseClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isLight = isNothingLightTheme()
    val useInvertedGlass = !isNothingMinimal
    val dividerColor = if (isLight) Color(0xFFD8D8E0) else Color.White.copy(alpha = 0.16f)

    val statusLine = when {
        isDownloading && !isConnecting && progressText.isNotEmpty() -> progressText
        isPaused && pausedProgressText.isNotEmpty() -> "Paused • $pausedProgressText"
        errorMessage != null -> "Download failed: $errorMessage"
        else -> "~${Board3DDownloader.ESTIMATED_TOTAL_KB} KB • Offline after download • Deletable anytime"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.36f))
            .blockBackgroundTouches()
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalInvertedModalGlass provides useInvertedGlass) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .ios26LiquidGlass(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(26.dp),
                        cornerRadius = 26.dp,
                        tintColor = accentColor,
                        blurRadius = 16.dp,
                        refractionHeight = 12.dp,
                        refractionAmount = 22.dp,
                        isDarkModal = true
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Download 3D Chessboard",
                        color = uiPrimaryText(),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(7.dp))

                    Text(
                        text = "Studio-lit 3D board with sculpted Staunton pieces and 360° orbit camera. Download once to play offline, or delete anytime in Settings.",
                        color = uiSecondaryText(),
                        fontSize = 13.sp,
                        fontFamily = fontFamily,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = statusLine,
                        color = when {
                            errorMessage != null && !isDownloading -> Color(0xFFFF453A)
                            isDownloading || isPaused -> Color(0xFF4AA8FF)
                            else -> uiSecondaryText()
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = fontFamily,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    AppleDownloadActionButton(
                        isDownloading = isDownloading,
                        isConnecting = isConnecting,
                        isPaused = isPaused,
                        progressFraction = if (isPaused) pausedProgressFraction else progressFraction,
                        fontFamily = fontFamily,
                        useCloudIconOnly = false,
                        onDownloadClick = onDownloadClick,
                        onPauseClick = onPauseClick
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(dividerColor)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 18.dp, onClick = onDismiss)
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isDownloading) "Continue in Background" else "Not Now",
                        color = if (isNothingMinimal) uiPrimaryText() else Color(0xFF4AA8FF),
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = fontFamily
                    )
                }
            }
        }
    }
}

/**
 * In-game Apple Liquid Glass Settings sheet for Pass & Play (PvP) mode, exposing all 2D,
 * 3D board, camera rotation, camera lock, and audio/haptics toggles live mid-match.
 */
@Composable
fun PvpQuickSettingsLiquidGlassSheet(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    is3DPackInstalled: Boolean,
    board3DVersion: Int,
    is3DBoardActive: Boolean,
    onInvalidate2DBoard: () -> Unit,
    onWoodenPieces3DChanged: (Boolean) -> Unit,
    onCameraLocked3DChanged: (Boolean) -> Unit,
    onCameraSettingsChanged: () -> Unit,
    onResetCamera3D: () -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val is3DReady = remember(board3DVersion, is3DPackInstalled) {
        Board3DDownloader.isInstalled(ctx)
    }
    val isLandscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val useInvertedGlass = !isNothingMinimal
    val sheetScroll = rememberScrollState()

    var pvpOppositePieces by remember { mutableStateOf(settingsManager.isPvpOppositePieces) }
    var showLegalMoves by remember { mutableStateOf(settingsManager.isShowLegalMoves) }
    var showCoordinates by remember { mutableStateOf(settingsManager.isShowCoordinates) }
    var woodenPieces3D by remember { mutableStateOf(settingsManager.isWoodenPieces3D) }
    var pvp3DAutoRotate by remember { mutableStateOf(settingsManager.isPvp3DAutoRotate) }
    var board3DRotationMode by remember { mutableIntStateOf(settingsManager.board3DRotationMode) }
    var board3DLockCamera by remember { mutableStateOf(settingsManager.isBoard3DLockCamera) }
    var soundEnabled by remember { mutableStateOf(settingsManager.isSoundEnabled) }
    var vibrationEnabled by remember { mutableStateOf(settingsManager.isVibrationEnabled) }
    var hapticIntensity by remember { mutableIntStateOf(settingsManager.hapticIntensity) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.44f))
            .blockBackgroundTouches()
            .padding(
                horizontal = if (isLandscape) 86.dp else 20.dp,
                vertical = if (isLandscape) 16.dp else 36.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalInvertedModalGlass provides useInvertedGlass) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .ios26LiquidGlass(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(26.dp),
                        cornerRadius = 26.dp,
                        tintColor = accentColor,
                        blurRadius = 18.dp,
                        refractionHeight = 14.dp,
                        refractionAmount = 26.dp,
                        isDarkModal = true
                    )
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "PASS & PLAY",
                            color = if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF4AA8FF),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = "PvP Match Settings",
                            color = uiPrimaryText(),
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }
                    LiquidGlassSymbolCircleButton(
                        backdrop = backdrop,
                        symbolName = AppleSymbolView.SYM_CLOSE,
                        tintColor = accentColor,
                        size = 36.dp,
                        onClick = onDismiss
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(sheetScroll)
                ) {
                    Text(
                        text = "BOARD & 2D PVP",
                        color = uiSecondaryText(),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                        letterSpacing = 1.1.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    LiquidSwitchRow("Opposite-Side Pieces (2D)", pvpOppositePieces, accentColor, fontFamily) {
                        pvpOppositePieces = it
                        settingsManager.isPvpOppositePieces = it
                        onInvalidate2DBoard()
                        settingsManager.playClickSound()
                    }
                    LiquidSwitchRow("Legal Move Indicators", showLegalMoves, accentColor, fontFamily) {
                        showLegalMoves = it
                        settingsManager.isShowLegalMoves = it
                        onInvalidate2DBoard()
                        settingsManager.playClickSound()
                    }
                    LiquidSwitchRow("Board Coordinates", showCoordinates, accentColor, fontFamily) {
                        showCoordinates = it
                        settingsManager.isShowCoordinates = it
                        onInvalidate2DBoard()
                        settingsManager.playClickSound()
                    }

                    if (is3DReady) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(Color.White.copy(alpha = 0.14f))
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "3D CHESSBOARD & CAMERA",
                            color = uiSecondaryText(),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily,
                            letterSpacing = 1.1.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))

                        LiquidSwitchRow("Wooden Texture on 3D Pieces", woodenPieces3D, accentColor, fontFamily) {
                            woodenPieces3D = it
                            settingsManager.isWoodenPieces3D = it
                            onWoodenPieces3DChanged(it)
                            settingsManager.playClickSound()
                        }
                        LiquidSwitchRow("Auto-Rotate Camera on Turn", pvp3DAutoRotate, accentColor, fontFamily) {
                            pvp3DAutoRotate = it
                            settingsManager.isPvp3DAutoRotate = it
                            onCameraSettingsChanged()
                            settingsManager.playClickSound()
                        }
                        if (pvp3DAutoRotate) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = when (board3DRotationMode) {
                                    SoundAndSettingsManager.ROTATION_MODE_ONE_WAY ->
                                        "One-Way Spin (+180° → +180° continuous)"
                                    SoundAndSettingsManager.ROTATION_MODE_FACE_TO_FACE ->
                                        "Face-to-Face Tilt (friend across table • top tilt, fixed board)"
                                    else ->
                                        "Back & Forth (+180° ↔ -180° alternating)"
                                },
                                color = uiSecondaryText(),
                                fontSize = 11.5.sp,
                                fontFamily = fontFamily
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LiquidSegmentedPicker(
                                backdrop = backdrop,
                                options = listOf("Back & Forth", "One-Way", "Face-to-Face"),
                                selectedIndex = board3DRotationMode,
                                accentColor = accentColor,
                                fontFamily = fontFamily,
                                onSelect = { mode ->
                                    board3DRotationMode = mode
                                    settingsManager.board3DRotationMode = mode
                                    onCameraSettingsChanged()
                                    settingsManager.playClickSound()
                                }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        LiquidSwitchRow("Lock 3D Camera Angle", board3DLockCamera, accentColor, fontFamily) {
                            board3DLockCamera = it
                            settingsManager.isBoard3DLockCamera = it
                            onCameraLocked3DChanged(it)
                            settingsManager.playClickSound()
                        }
                        Text(
                            text = if (board3DLockCamera) {
                                "Camera angle locked — taps only, manual drag disabled."
                            } else {
                                "Free rotation — orbit and zoom freely anytime after auto-rotate."
                            },
                            color = uiSecondaryText(),
                            fontSize = 11.sp,
                            fontFamily = fontFamily
                        )

                        if (is3DBoardActive) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 14.dp) {
                                        onResetCamera3D()
                                    }
                                    .background(uiChipBg(), RoundedCornerShape(14.dp))
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "↺  Reset 3D Camera View",
                                    color = uiPrimaryText(),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = fontFamily
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Color.White.copy(alpha = 0.14f))
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "AUDIO & HAPTICS",
                        color = uiSecondaryText(),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                        letterSpacing = 1.1.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    LiquidSwitchRow("Sound Effects", soundEnabled, accentColor, fontFamily) {
                        soundEnabled = it
                        settingsManager.isSoundEnabled = it
                        if (it) settingsManager.playClickSound()
                    }
                    LiquidSwitchRow("Haptic Vibration", vibrationEnabled, accentColor, fontFamily) {
                        vibrationEnabled = it
                        settingsManager.isVibrationEnabled = it
                        if (it) settingsManager.vibrate(20)
                    }
                    if (vibrationEnabled) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Haptic Intensity",
                                color = uiPrimaryText(),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = fontFamily
                            )
                            Text(
                                text = "$hapticIntensity% • ${settingsManager.hapticIntensityLabel}",
                                color = if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF4AA8FF),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily
                            )
                        }
                        Slider(
                            value = hapticIntensity.toFloat(),
                            onValueChange = {
                                val next = it.roundToInt().coerceIn(10, 100)
                                hapticIntensity = next
                                settingsManager.hapticIntensity = next
                            },
                            onValueChangeFinished = {
                                settingsManager.vibrate(22)
                            },
                            valueRange = 10f..100f,
                            colors = SliderDefaults.colors(
                                thumbColor = if (isNothingLightTheme()) Color(0xFF111114) else Color.White,
                                activeTrackColor = if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF0A84FF)
                            )
                        )
                        val pvpHapticPreset = when {
                            hapticIntensity <= 40 -> 0
                            hapticIntensity <= 75 -> 1
                            else -> 2
                        }
                        LiquidSegmentedPicker(
                            backdrop = backdrop,
                            options = listOf("Light", "Medium", "Strong"),
                            selectedIndex = pvpHapticPreset,
                            accentColor = accentColor,
                            fontFamily = fontFamily,
                            onSelect = { idx ->
                                val presetVal = when (idx) {
                                    0 -> 30
                                    1 -> 65
                                    else -> 100
                                }
                                hapticIntensity = presetVal
                                settingsManager.hapticIntensity = presetVal
                                settingsManager.vibrate(22)
                            }
                        )
                    }
                }
            }
        }
    }
}

// =============================================================================
// COMPACT iPHONE BLUE LIQUID GLASS PLAY BUTTON
// =============================================================================

@Composable
fun AppleBlueLiquidPlayButton(
    backdrop: Backdrop,
    label: String,
    showPlayIcon: Boolean,
    fontFamily: FontFamily,
    onClick: () -> Unit
) {
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isLight = isNothingLightTheme()

    Row(
        modifier = Modifier
            .liquidBouncyClick(pressedScale = 0.91f, highlightCornerRadius = 50.dp, onClick = onClick)
            .then(
                if (isNothingMinimal) {
                    Modifier
                        .clip(RoundedCornerShape(50.dp))
                        .background(if (isLight) Color(0xFF111114) else Color(0xFFD71921))
                } else {
                    Modifier
                        .shadow(
                            elevation = 14.dp,
                            shape = RoundedCornerShape(50.dp),
                            ambientColor = Color(0xFF0A84FF),
                            spotColor = Color(0xFF0A84FF)
                        )
                        .ios26LiquidGlass(
                            backdrop = backdrop,
                            shape = RoundedCornerShape(50.dp),
                            cornerRadius = 50.dp,
                            tintColor = Color(0xFF0A84FF),
                            surfaceAlpha = 0.14f,
                            blurRadius = 14.dp,
                            refractionHeight = 8.dp,
                            refractionAmount = 14.dp
                        )
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xE02997FF),
                                    Color(0xE80A84FF),
                                    Color(0xF00066E0)
                                )
                            ),
                            shape = RoundedCornerShape(50.dp)
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xCCFFFFFF),
                                    Color(0x6680CCFF),
                                    Color(0x88FFFFFF)
                                )
                            ),
                            shape = RoundedCornerShape(50.dp)
                        )
                }
            )
            .padding(horizontal = 30.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (showPlayIcon) {
            AndroidSymbolIcon(
                symbolName = AppleSymbolView.SYM_PLAY,
                size = 14.dp,
                iconColor = android.graphics.Color.WHITE
            )
            Spacer(modifier = Modifier.width(7.dp))
        }
        Text(
            text = label,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = fontFamily,
            letterSpacing = (-0.2).sp,
            maxLines = 1
        )
    }
}

// =============================================================================
// ICE CUBE + LIQUID GLASS LOCKED LEVEL PICKER & MINECRAFT LONG-HOLD EASTER EGG
// =============================================================================

@Composable
fun AppleLockIcon(
    color: Color = Color(0xFFE0F7FF),
    size: Dp = 13.dp
) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.13f

        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.28f, h * 0.12f),
            size = Size(w * 0.44f, h * 0.44f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
        drawLine(color, Offset(w * 0.28f, h * 0.34f), Offset(w * 0.28f, h * 0.46f), strokeWidth = sw)
        drawLine(color, Offset(w * 0.72f, h * 0.34f), Offset(w * 0.72f, h * 0.46f), strokeWidth = sw)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.18f, h * 0.44f),
            size = Size(w * 0.64f, h * 0.46f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
        )
    }
}

/**
 * Per-engine 6-tier difficulty picker where locked upper levels are encased in
 * Frosted Ice Cube + Liquid Glass blocks.
 * Easter egg: Long-holding a locked Ice Cube breaks it through 10 Minecraft-style
 * block-breaking stages and temporarily unlocks that level for ONE match!
 */
@Composable
fun IceGlassDifficultyPicker(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    engineId: String,
    selectedDifficulty: Int,
    accentColor: Color,
    fontFamily: FontFamily,
    onSelectUnlocked: (Int) -> Unit
) {
    var tempUnlockNonce by remember(engineId) { mutableIntStateOf(0) }
    val maxUnlockedLevel = remember(engineId, selectedDifficulty, tempUnlockNonce) {
        settingsManager.getMaxUnlockedLevel(engineId)
    }
    val tempUnlockedLevel = remember(engineId, selectedDifficulty, tempUnlockNonce) {
        settingsManager.getTemporaryUnlockedLevel(engineId)
    }
    var lockedHintText by remember(engineId) { mutableStateOf<String?>(null) }

    val row1 = listOf(1 to "Bot", 2 to "Rookie", 3 to "Warrior")
    val row2 = listOf(4 to "Master", 5 to "GM", 6 to "GOD")

    Column(modifier = Modifier.fillMaxWidth()) {
        IceGlassDifficultyRow(
            backdrop = backdrop,
            settingsManager = settingsManager,
            items = row1,
            selectedDifficulty = selectedDifficulty,
            maxUnlockedLevel = maxUnlockedLevel,
            tempUnlockedLevel = tempUnlockedLevel,
            accentColor = accentColor,
            fontFamily = fontFamily,
            onSelectUnlocked = { lvl ->
                if (lvl != tempUnlockedLevel) lockedHintText = null
                onSelectUnlocked(lvl)
            },
            onTapLocked = { lvl ->
                val reqLabel = SoundAndSettingsManager.getDifficultyLabel((lvl - 1).coerceAtLeast(1))
                val targetLabel = SoundAndSettingsManager.getDifficultyLabel(lvl)
                lockedHintText = "Win $reqLabel without Undo to unlock $targetLabel"
            },
            onIceBrokenTempUnlock = { lvl ->
                settingsManager.grantTemporaryLevelUnlock(engineId, lvl)
                tempUnlockNonce++
                val targetLabel = SoundAndSettingsManager.getDifficultyLabel(lvl)
                lockedHintText = "$targetLabel unlocked for 1 match"
                onSelectUnlocked(lvl)
            }
        )

        Spacer(modifier = Modifier.height(6.dp))

        IceGlassDifficultyRow(
            backdrop = backdrop,
            settingsManager = settingsManager,
            items = row2,
            selectedDifficulty = selectedDifficulty,
            maxUnlockedLevel = maxUnlockedLevel,
            tempUnlockedLevel = tempUnlockedLevel,
            accentColor = accentColor,
            fontFamily = fontFamily,
            onSelectUnlocked = { lvl ->
                if (lvl != tempUnlockedLevel) lockedHintText = null
                onSelectUnlocked(lvl)
            },
            onTapLocked = { lvl ->
                val reqLabel = SoundAndSettingsManager.getDifficultyLabel((lvl - 1).coerceAtLeast(1))
                val targetLabel = SoundAndSettingsManager.getDifficultyLabel(lvl)
                lockedHintText = "Win $reqLabel without Undo to unlock $targetLabel"
            },
            onIceBrokenTempUnlock = { lvl ->
                settingsManager.grantTemporaryLevelUnlock(engineId, lvl)
                tempUnlockNonce++
                val targetLabel = SoundAndSettingsManager.getDifficultyLabel(lvl)
                lockedHintText = "$targetLabel unlocked for 1 match"
                onSelectUnlocked(lvl)
            }
        )

        lockedHintText?.let { hint ->
            val isLight = isNothingLightTheme()
            val isShatteredBanner = hint.startsWith("🧊")
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = when {
                            isShatteredBanner && isLight -> Color(0xFFDBEAFE)
                            isShatteredBanner -> Color(0xFF0A84FF).copy(alpha = 0.24f)
                            isLight -> Color(0xFFE6F4FA)
                            else -> Color(0xFF38BDF8).copy(alpha = 0.16f)
                        },
                        shape = RoundedCornerShape(12.dp)
                    )
                    .border(
                        width = 1.dp,
                        color = if (isLight) Color(0xFF93C5FD) else Color(0xFFBAE6FD).copy(alpha = if (isShatteredBanner) 0.70f else 0.42f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = hint,
                    color = if (isLight) Color(0xFF0369A1) else Color(0xFFE0F7FF),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun IceGlassDifficultyRow(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    items: List<Pair<Int, String>>,
    selectedDifficulty: Int,
    maxUnlockedLevel: Int,
    tempUnlockedLevel: Int,
    accentColor: Color,
    fontFamily: FontFamily,
    onSelectUnlocked: (Int) -> Unit,
    onTapLocked: (Int) -> Unit,
    onIceBrokenTempUnlock: (Int) -> Unit
) {
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isLight = isNothingLightTheme()
    val isReducedMotion = LocalReduceAnimations.current
    val noMotion = isNothingMinimal || isReducedMotion

    val hasAnyLocked = items.any { it.first > maxUnlockedLevel && it.first != tempUnlockedLevel }
    val iceShimmerPhase = if (hasAnyLocked && !noMotion) {
        val inf = rememberInfiniteTransition(label = "iceCubeLiquidShimmer")
        inf.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "iceShimmerSweep"
        ).value
    } else 0.45f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = when {
                    isLight -> Color(0xFFEAEAEF)
                    isNothingMinimal -> Color(0xFF0A0A0C)
                    else -> Color.Black.copy(alpha = 0.25f)
                },
                shape = RoundedCornerShape(14.dp)
            )
            .then(
                if (isNothingMinimal) {
                    Modifier.border(
                        1.dp,
                        if (isLight) Color(0xFFD4D4DC) else Color(0xFF26262B),
                        RoundedCornerShape(14.dp)
                    )
                } else Modifier
            )
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEach { (level, label) ->
            val isTempUnlocked = (level == tempUnlockedLevel && level > maxUnlockedLevel)
            val isLocked = level > maxUnlockedLevel && !isTempUnlocked
            val isSelected = !isLocked && (level == selectedDifficulty)

            if (isLocked) {
                IceCubeLockedLevelTile(
                    level = level,
                    label = label,
                    shimmerPhase = iceShimmerPhase,
                    fontFamily = fontFamily,
                    settingsManager = settingsManager,
                    onTapLocked = { onTapLocked(level) },
                    onIceShattered = { onIceBrokenTempUnlock(level) },
                    modifier = Modifier.weight(1f)
                )
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .liquidBouncyClick(pressedScale = 0.94f) { onSelectUnlocked(level) }
                        .then(
                            if (isSelected) {
                                if (isNothingMinimal) {
                                    Modifier
                                        .background(if (isLight) Color.White else Color(0xFF242429), RoundedCornerShape(10.dp))
                                        .border(1.dp, if (isTempUnlocked) Color(0xFF38BDF8) else if (isLight) Color(0xFFC4C4CE) else Color(0xFF4A4A52), RoundedCornerShape(10.dp))
                                } else {
                                    Modifier
                                        .ios26LiquidGlass(
                                            backdrop = backdrop,
                                            shape = RoundedCornerShape(11.dp),
                                            cornerRadius = 11.dp,
                                            tintColor = if (isTempUnlocked) Color(0xFF38BDF8) else accentColor,
                                            surfaceAlpha = 0.30f,
                                            blurRadius = 8.dp,
                                            refractionHeight = 8.dp,
                                            refractionAmount = 16.dp
                                        )
                                        .then(
                                            if (isTempUnlocked) Modifier.border(1.2.dp, Color(0xAA7DD3FC), RoundedCornerShape(11.dp))
                                            else Modifier
                                        )
                                }
                            } else if (isTempUnlocked) {
                                Modifier
                                    .background(Color(0xFF38BDF8).copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                                    .border(1.dp, Color(0x887DD3FC), RoundedCornerShape(10.dp))
                            } else {
                                Modifier
                            }
                        )
                        .padding(vertical = 9.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (isLight) {
                            if (isSelected) Color(0xFF111114) else Color(0xFF60606A)
                        } else {
                            if (isSelected) Color.White else Color.White.copy(alpha = 0.72f)
                        },
                        fontSize = if (isNothingMinimal) 11.sp else 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        fontFamily = fontFamily,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/**
 * Frosted Ice Cube + Liquid Glass Locked Tile with Minecraft Block-Breaking Easter Egg:
 * - Visuals: Deep cool sapphire-ice translucent center + dense frosty white-cyan crystalline
 *   frost rim around all 4 inner edges & corners + drifting glacial light shimmer.
 * - Quick Tap: Frozen shiver + frost-crack flash + unlock hint.
 * - Long Hold (~2.2s): 10-stage Minecraft-style pixelated spiderweb block-breaking animation
 *   with rhythmic chip vibrations, blocky ice tremor, and flying square ice-cube particles!
 *   Reaching 100% shatters the ice and grants a 1-time temporary unlock for that level!
 */
@Composable
private fun IceCubeLockedLevelTile(
    level: Int,
    label: String,
    shimmerPhase: Float,
    fontFamily: FontFamily,
    settingsManager: SoundAndSettingsManager,
    onTapLocked: () -> Unit,
    onIceShattered: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isLight = isNothingLightTheme()
    val isReducedMotion = LocalReduceAnimations.current
    val noMotion = isNothingMinimal || isReducedMotion

    val scope = rememberCoroutineScope()
    val shakeOffsetPx = remember { Animatable(0f) }
    val frostCrackAlpha = remember { Animatable(0f) }
    val breakProgress = remember { Animatable(0f) } // 0f..1f (Minecraft 10 stages)

    val currentOnTapLocked by rememberUpdatedState(onTapLocked)
    val currentOnIceShattered by rememberUpdatedState(onIceShattered)

    Box(
        modifier = modifier
            .graphicsLayer {
                translationX = shakeOffsetPx.value
            }
            .clip(RoundedCornerShape(11.dp))
            .pointerInput(level) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var shattered = false
                    var reachedMiningStage = false

                    val miningJob = scope.launch {
                        // Secret easter-egg hold delay (1.6s) before Minecraft block breaking begins
                        delay(1600)
                        reachedMiningStage = true
                        val totalStages = 10
                        for (stage in 1..totalStages) {
                            val targetProg = stage / totalStages.toFloat()
                            breakProgress.snapTo(targetProg)
                            settingsManager.vibrate(if (stage == totalStages) 55L else 14L)
                            if (stage % 2 == 1) settingsManager.playClickSound()
                            if (stage == totalStages) {
                                shattered = true
                                currentOnIceShattered()
                                break
                            }
                            delay(220)
                        }
                    }

                    try {
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed } && !shattered)
                    } finally {
                        miningJob.cancel()
                        if (!shattered) {
                            scope.launch {
                                if (!reachedMiningStage) {
                                    // Normal tap / short press: frozen shiver + frost-crack flash + unlock hint
                                    settingsManager.vibrate(22)
                                    settingsManager.playClickSound()
                                    currentOnTapLocked()
                                    if (!noMotion) {
                                        frostCrackAlpha.snapTo(1f)
                                        launch { frostCrackAlpha.animateTo(0f, tween(460)) }
                                        shakeOffsetPx.animateTo(-10f, tween(42))
                                        shakeOffsetPx.animateTo(9f, tween(46))
                                        shakeOffsetPx.animateTo(-5f, tween(46))
                                        shakeOffsetPx.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                                    }
                                } else {
                                    // Released mid-break: Minecraft cracks smoothly heal back to 0
                                    breakProgress.animateTo(0f, tween(260))
                                }
                            }
                        } else {
                            scope.launch { breakProgress.snapTo(0f) }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (isNothingMinimal) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(if (isLight) Color(0xFFDFDFE7) else Color(0xFF141418), RoundedCornerShape(10.dp))
                    .border(1.dp, if (isLight) Color(0xFFC8C8D2) else Color(0xFF282830), RoundedCornerShape(10.dp))
            )
        } else {
            // Frosted Ice Cube Texture (Deep Cool Translucent Interior + Frosty White-Cyan Edge Bloom)
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                val cr = CornerRadius(11.dp.toPx(), 11.dp.toPx())

                // 1. Deep Cool Translucent Sapphire-Ice Core (matches Frosted Ice Cube reference)
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x66122B54),
                            Color(0x781B4378),
                            Color(0x883882B8)
                        ),
                        center = Offset(w * 0.50f, h * 0.50f),
                        radius = maxOf(w, h) * 0.72f
                    ),
                    cornerRadius = cr
                )

                // 2. Dense Frosted Crystalline Edge Glow on ALL 4 Inner Borders (Ice Cube Frost Perimeter)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xAAECFBFF), Color(0x3893E1FF), Color.Transparent),
                        startY = 0f,
                        endY = h * 0.42f
                    ),
                    cornerRadius = cr
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0x4580D8FF), Color(0xB8E0F7FF)),
                        startY = h * 0.56f,
                        endY = h
                    ),
                    cornerRadius = cr
                )
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color(0x99E0F7FF), Color(0x3080D8FF), Color.Transparent),
                        startX = 0f,
                        endX = w * 0.28f
                    ),
                    cornerRadius = cr
                )
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, Color(0x3080D8FF), Color(0x99E0F7FF)),
                        startX = w * 0.72f,
                        endX = w
                    ),
                    cornerRadius = cr
                )

                // Organic Frosted Corner Ice Blooms
                val cornerRadiusPx = minOf(w, h) * 0.55f
                val cornerOffsets = listOf(
                    Offset(0f, 0f),
                    Offset(w, 0f),
                    Offset(0f, h),
                    Offset(w, h)
                )
                cornerOffsets.forEach { pt ->
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x99FFFFFF), Color(0x44A5F3FC), Color.Transparent),
                            center = pt,
                            radius = cornerRadiusPx
                        ),
                        radius = cornerRadiusPx,
                        center = pt
                    )
                }

                // 3. Drifting Liquid-Glass Glacial Shimmer Band
                val bandCenterX = w * shimmerPhase
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0x42FFFFFF),
                            Color(0x28BAE6FD),
                            Color.Transparent
                        ),
                        start = Offset(bandCenterX - w * 0.34f, 0f),
                        end = Offset(bandCenterX + w * 0.22f, h)
                    ),
                    cornerRadius = cr
                )

                // 4. Bright Frosted White-Ice Outer Cube Rim
                val rimStroke = 1.5.dp.toPx()
                val half = rimStroke / 2f
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xF0FFFFFF),
                            Color(0xB8BAE6FD),
                            Color(0x997DD3FC),
                            Color(0xF0FFFFFF)
                        ),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    ),
                    topLeft = Offset(half, half),
                    size = Size(w - rimStroke, h - rimStroke),
                    cornerRadius = cr,
                    style = Stroke(width = rimStroke)
                )

                // 5. Quick-Tap Frost Crack Flash
                val crackA = frostCrackAlpha.value
                if (crackA > 0.02f) {
                    drawRoundRect(color = Color(0xFFE0F7FF).copy(alpha = crackA * 0.34f), cornerRadius = cr)
                    val cColor = Color.White.copy(alpha = crackA * 0.90f)
                    val cW = 1.2.dp.toPx()
                    drawLine(cColor, Offset(w * 0.50f, h * 0.50f), Offset(w * 0.16f, h * 0.14f), strokeWidth = cW)
                    drawLine(cColor, Offset(w * 0.50f, h * 0.50f), Offset(w * 0.84f, h * 0.20f), strokeWidth = cW)
                    drawLine(cColor, Offset(w * 0.50f, h * 0.50f), Offset(w * 0.78f, h * 0.86f), strokeWidth = cW)
                }
            }
        }

        // Frosted Lock + Level Label Encased Inside the Ice Cube
        Row(
            modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            AppleLockIcon(
                color = if (isLight) Color(0xFF555562) else Color(0xFFF0FCFF),
                size = 11.5.dp
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = label,
                color = if (isLight) Color(0xFF6A6A76) else Color(0xFFF0FCFF).copy(alpha = 0.92f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = fontFamily,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false
            )
        }

        // =====================================================================
        // MINECRAFT BLOCK-BREAKING PROGRESSIVE PIXEL CRACK OVERLAY (STAGES 1..10)
        // =====================================================================
        val prog = breakProgress.value
        if (prog > 0.01f) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                val stage = (prog * 10f).toInt().coerceIn(1, 10)
                val darkCrack = Color(0xCC061121)
                val iceEdgeCrack = Color(0xD8E0FAFF)
                val pxW = (1.6f + stage * 0.16f).dp.toPx()

                // Minecraft blocky stepped fracture segments expanding outward by stage
                val segments = listOf(
                    // Stage 1: Center impact
                    Pair(Offset(w * 0.48f, h * 0.46f), Offset(w * 0.54f, h * 0.54f)),
                    // Stage 2: Upper-left stepped crack
                    Pair(Offset(w * 0.48f, h * 0.46f), Offset(w * 0.36f, h * 0.34f)),
                    // Stage 3: Lower-right stepped crack
                    Pair(Offset(w * 0.54f, h * 0.54f), Offset(w * 0.68f, h * 0.68f)),
                    // Stage 4: Upper-right jagged branch
                    Pair(Offset(w * 0.52f, h * 0.44f), Offset(w * 0.72f, h * 0.24f)),
                    // Stage 5: Lower-left jagged branch
                    Pair(Offset(w * 0.44f, h * 0.56f), Offset(w * 0.24f, h * 0.78f)),
                    // Stage 6: Far left horizontal split
                    Pair(Offset(w * 0.36f, h * 0.34f), Offset(w * 0.12f, h * 0.42f)),
                    // Stage 7: Far right horizontal split
                    Pair(Offset(w * 0.68f, h * 0.68f), Offset(w * 0.90f, h * 0.56f)),
                    // Stage 8: Top edge fracture
                    Pair(Offset(w * 0.72f, h * 0.24f), Offset(w * 0.64f, h * 0.04f)),
                    // Stage 9: Bottom edge fracture + cross-web
                    Pair(Offset(w * 0.24f, h * 0.78f), Offset(w * 0.42f, h * 0.96f)),
                    // Stage 10: Full shatter web across corners
                    Pair(Offset(w * 0.14f, h * 0.12f), Offset(w * 0.88f, h * 0.88f))
                )

                for (i in 0 until stage) {
                    val (a, b) = segments[i]
                    val mid = Offset(a.x, b.y) // Blocky 90-degree Minecraft pixel-stepped crack!
                    drawLine(iceEdgeCrack, Offset(a.x + 1.2f, a.y + 1.2f), Offset(mid.x + 1.2f, mid.y + 1.2f), strokeWidth = pxW)
                    drawLine(iceEdgeCrack, Offset(mid.x + 1.2f, mid.y + 1.2f), Offset(b.x + 1.2f, b.y + 1.2f), strokeWidth = pxW)
                    drawLine(darkCrack, a, mid, strokeWidth = pxW)
                    drawLine(darkCrack, mid, b, strokeWidth = pxW)
                }

                // Flying square Minecraft Ice Chip particles while mining
                val chipSize = 3.2.dp.toPx()
                for (p in 0 until (stage * 2)) {
                    val px = ((p * 37 + stage * 19) % 86 + 7) / 100f * w
                    val py = ((p * 53 + stage * 29) % 78 + 11) / 100f * h
                    drawRect(
                        color = if (p % 2 == 0) Color(0xDDE0FAFF) else Color(0xBB38BDF8),
                        topLeft = Offset(px, py),
                        size = Size(chipSize, chipSize)
                    )
                }

                // Bright icy break progress glow on edges near shatter
                if (stage >= 7) {
                    drawRoundRect(
                        color = Color(0xFFE0FAFF).copy(alpha = (stage - 6) * 0.08f),
                        cornerRadius = CornerRadius(11.dp.toPx(), 11.dp.toPx())
                    )
                }
            }
        }
    }
}

/**
 * First-Undo Warning Dialog:
 * Warns the player on their first Undo in an eligible Bot match that using Undo
 * will prevent unlocking the next chess engine level upon winning.
 */
@Composable
fun FirstUndoWarningLiquidGlassSheet(
    backdrop: Backdrop,
    accentColor: Color,
    fontFamily: FontFamily,
    engineName: String,
    nextLevelLabel: String,
    onCancel: () -> Unit,
    onConfirmUndo: () -> Unit
) {
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isLight = isNothingLightTheme()
    val useInvertedGlass = !isNothingMinimal
    val dividerColor = if (isLight) Color(0xFFD8D8E0) else Color.White.copy(alpha = 0.16f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.36f))
            .blockBackgroundTouches()
            .padding(horizontal = 30.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalInvertedModalGlass provides useInvertedGlass) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .ios26LiquidGlass(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(26.dp),
                        cornerRadius = 26.dp,
                        tintColor = accentColor,
                        blurRadius = 14.dp,
                        refractionHeight = 10.dp,
                        refractionAmount = 18.dp,
                        isDarkModal = true
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Frosted Ice / Lock Warning Badge
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .background(Color(0xFF38BDF8).copy(alpha = 0.22f), CircleShape)
                            .border(1.dp, Color(0xFFBAE6FD).copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        AppleLockIcon(color = Color(0xFFE0F7FF), size = 21.dp)
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Use Undo?",
                        color = uiPrimaryText(),
                        fontSize = 18.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(7.dp))

                    Text(
                        text = "If you use Undo in this match, winning will NOT unlock $nextLevelLabel for $engineName. Win without Undo to melt the next level.",
                        color = uiSecondaryText(),
                        fontSize = 13.sp,
                        fontFamily = fontFamily,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(dividerColor)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.94f, highlightCornerRadius = 16.dp, onClick = onCancel)
                            .background(
                                color = if (useInvertedGlass) Color(0xFF0E0E13).copy(alpha = 0.62f) else uiChipBg(),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .then(
                                if (useInvertedGlass) Modifier.border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
                                else Modifier
                            )
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Keep Playing",
                            color = if (isNothingMinimal) uiPrimaryText() else Color(0xFF4AA8FF),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = fontFamily
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.94f, highlightCornerRadius = 16.dp, onClick = onConfirmUndo)
                            .background(
                                color = Color(0xFFFF9F0A),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Undo Anyway",
                            color = Color(0xFF141418),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }
                }
            }
        }
    }
}
