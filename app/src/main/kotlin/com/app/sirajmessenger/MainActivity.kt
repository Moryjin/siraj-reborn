package com.app.sirajmessenger

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.app.sirajmessenger.data.calls.IncomingCallOffer
import com.app.sirajmessenger.data.model.AppLanguage
import com.app.sirajmessenger.data.model.AppThemeMode
import com.app.sirajmessenger.data.model.CallType
import com.app.sirajmessenger.data.qr.ParsedSirajInvite
import com.app.sirajmessenger.SirajNavTransitions.enterTransition
import com.app.sirajmessenger.SirajNavTransitions.exitTransition
import com.app.sirajmessenger.SirajNavTransitions.popEnterTransition
import com.app.sirajmessenger.SirajNavTransitions.popExitTransition
import com.app.sirajmessenger.ui.components.SirajBottomTab
import com.app.sirajmessenger.ui.components.SirajFloatingBottomBar
import com.app.sirajmessenger.ui.components.SirajLiquidBackdrop
import com.app.sirajmessenger.ui.components.SirajMotion
import com.app.sirajmessenger.ui.components.SirajSplashScreen
import com.app.sirajmessenger.ui.components.SirajTabletNavigationRail
import com.app.sirajmessenger.ui.screens.AccountScreen
import com.app.sirajmessenger.ui.screens.AddFriendScreen
import com.app.sirajmessenger.ui.screens.CallScreen
import com.app.sirajmessenger.ui.screens.ChatDetailScreen
import com.app.sirajmessenger.ui.screens.ChatsScreen
import com.app.sirajmessenger.ui.screens.CommunityScreen
import com.app.sirajmessenger.ui.screens.DataBackupScreen
import com.app.sirajmessenger.ui.screens.GlobalSearchScreen
import com.app.sirajmessenger.ui.screens.IncomingCallOverlay
import com.app.sirajmessenger.ui.screens.LanRoomScreen
import com.app.sirajmessenger.ui.screens.MessengerCallsScreen
import com.app.sirajmessenger.ui.screens.MessengerPeopleScreen
import com.app.sirajmessenger.ui.screens.MessengerSideDrawerContent
import com.app.sirajmessenger.ui.screens.MessengerStoriesGridScreen
import com.app.sirajmessenger.ui.screens.PrivacyScreen
import com.app.sirajmessenger.ui.screens.ProfileScreen
import com.app.sirajmessenger.ui.screens.ScreenshotRoastDialog
import com.app.sirajmessenger.ui.screens.SettingsScreen
import com.app.sirajmessenger.ui.screens.VaultScreen
import com.app.sirajmessenger.ui.screens.WelcomeScreen
import com.app.sirajmessenger.ui.theme.LocalSirajPalette
import com.app.sirajmessenger.ui.theme.SirajTheme

class MainActivity : ComponentActivity() {
    private lateinit var vm: SirajViewModel
    private var screenCaptureCallback: Any? = null

    override fun onStart() {
        super.onStart()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val cb = Activity.ScreenCaptureCallback {
                vm.recordScreenshotAttempt()
            }
            screenCaptureCallback = cb
            runCatching { registerScreenCaptureCallback(mainExecutor, cb) }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::vm.isInitialized) {
            vm.onAppResumed()
        }
    }

    override fun onStop() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val cb = screenCaptureCallback as? Activity.ScreenCaptureCallback
            if (cb != null) {
                runCatching { unregisterScreenCaptureCallback(cb) }
            }
            screenCaptureCallback = null
        }
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        vm = ViewModelProvider(this)[SirajViewModel::class.java]
        handleDeepLinkIntent(intent)
        enableEdgeToEdge()
        setContent {
            val state by vm.state.collectAsState()
            val isDark = state.themeMode != AppThemeMode.LIGHT &&
                state.themeMode != AppThemeMode.LIQUID_GLASS_LIGHT
            val isRtl = state.language == AppLanguage.ARABIC

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                )
            }

            // Enforce real OS-level FLAG_SECURE screenshot & recents protection
            LaunchedEffect(state.screenshotProtectionEnabled) {
                if (state.screenshotProtectionEnabled) {
                    window.setFlags(
                        WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE,
                    )
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            SirajTheme(
                themeMode = state.themeMode,
                accentPreset = state.accentPreset,
                isRtl = isRtl,
            ) {
                SirajAppRoot(vm = vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLinkIntent(intent)
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        val uri = intent?.dataString ?: return
        if (uri.startsWith("sirajreborn://chat/")) {
            val chatId = android.net.Uri.decode(uri.removePrefix("sirajreborn://chat/"))
            if (chatId.isNotBlank()) {
                vm.openChatSession(chatId)
            }
            return
        }
        vm.submitDeepLink(uri)
    }
}

@Composable
private fun SirajAppRoot(vm: SirajViewModel) {
    val palette = LocalSirajPalette.current
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    val hydrated by vm.hydrated.collectAsState()
    val pendingInvite by vm.pendingDeepLink.collectAsState()
    val incomingCall by vm.incomingCallState.collectAsState()
    val screenshotRoast by vm.activeScreenshotRoast.collectAsState()
    val navController = rememberNavController()
    var pendingAcceptOffer by remember { mutableStateOf<IncomingCallOffer?>(null) }

    val incomingCallPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val offer = pendingAcceptOffer
        pendingAcceptOffer = null
        if (offer != null && results[Manifest.permission.RECORD_AUDIO] == true) {
            vm.acceptIncomingCall(offer)
            navController.navigate("call")
        }
    }

    if (!hydrated) {
        SirajSplashScreen()
        return
    }

    LaunchedEffect(pendingInvite, state.profile.onboarded) {
        val invite = pendingInvite ?: return@LaunchedEffect
        if (!state.profile.onboarded) return@LaunchedEffect
        when (invite) {
            is ParsedSirajInvite.Handle -> {
                vm.consumeDeepLink()
                navController.navigate("add-friend")
            }
            is ParsedSirajInvite.LanRoom -> {
                vm.consumeDeepLink()
                vm.lanEngine.joinRoom(
                    hostIp = invite.host,
                    port = invite.port,
                    roomCode = invite.code,
                    guestName = state.profile.name.ifBlank { "ضيف سراج" },
                )
                navController.navigate("lan")
            }
            is ParsedSirajInvite.GroupInvite -> {
                vm.consumeDeepLink()
                val joinedId = vm.joinGroupByInvite(invite.code)
                if (joinedId != null) {
                    navController.navigate("chat/$joinedId")
                }
            }
            ParsedSirajInvite.Invalid -> vm.consumeDeepLink()
        }
    }

    val startDest = if (state.profile.onboarded) SirajBottomTab.CHATS.route else "welcome"
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val tabRoutes = setOf(
        SirajBottomTab.CHATS.route,
        SirajBottomTab.COMMUNITY.route,
        SirajBottomTab.CALLS.route,
        SirajBottomTab.PEOPLE.route,
    )
    val showBottomBar = currentRoute in tabRoutes
    val unreadTotal = state.chats.filter { !it.hidden && !it.muted }.sumOf { it.unreadCount }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()
    var chatsInitialFilter by remember { mutableStateOf("all") }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = showBottomBar,
        drawerContent = {
            MessengerSideDrawerContent(
                vm = vm,
                currentRoute = currentRoute,
                onCloseDrawer = { drawerScope.launch { drawerState.close() } },
                onNavigateRoute = { route ->
                    if (route != currentRoute) {
                        navController.navigate(route) {
                            launchSingleTop = true
                        }
                    }
                },
                onOpenArchivedFilter = { chatsInitialFilter = "archived" },
            )
        },
    ) {
    val modalRoutes = setOf("call", "search")
    val isRtlLayout = LocalLayoutDirection.current == LayoutDirection.Rtl
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTablet = maxWidth >= 600.dp
        SirajLiquidBackdrop()
        Row(modifier = Modifier.fillMaxSize()) {
            if (isTablet && showBottomBar) {
                SirajTabletNavigationRail(
                    currentRoute = currentRoute,
                    unreadChatsCount = unreadTotal,
                    onSelect = { tab ->
                        if (tab == SirajBottomTab.CHATS) chatsInitialFilter = "all"
                        if (currentRoute != tab.route) {
                            navController.navigate(tab.route) {
                                popUpTo(SirajBottomTab.CHATS.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                )
            }
            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                bottomBar = {
                    AnimatedVisibility(
                        visible = showBottomBar && !isTablet,
                        enter = slideInVertically(
                            animationSpec = tween(220, easing = SirajMotion.EaseOut),
                            initialOffsetY = { it / 2 },
                        ) + fadeIn(tween(180, easing = SirajMotion.EaseOut)),
                        exit = slideOutVertically(
                            animationSpec = tween(160, easing = SirajMotion.EaseOut),
                            targetOffsetY = { it / 2 },
                        ) + fadeOut(tween(140, easing = SirajMotion.EaseOut)),
                    ) {
                        SirajFloatingBottomBar(
                            currentRoute = currentRoute,
                            unreadChatsCount = unreadTotal,
                            onSelect = { tab ->
                                if (tab == SirajBottomTab.CHATS) chatsInitialFilter = "all"
                                if (currentRoute != tab.route) {
                                    navController.navigate(tab.route) {
                                        popUpTo(SirajBottomTab.CHATS.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                        )
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val contentModifier = if (isTablet) {
                        Modifier
                            .widthIn(max = 860.dp)
                            .fillMaxSize()
                    } else {
                        Modifier.fillMaxSize()
                    }
                    Box(modifier = contentModifier) {
                        NavHost(
                            navController = navController,
                            startDestination = startDest,
                            enterTransition = { enterTransition(tabRoutes, modalRoutes, isRtlLayout) },
                            exitTransition = { exitTransition(tabRoutes, modalRoutes, isRtlLayout) },
                            popEnterTransition = { popEnterTransition(tabRoutes, modalRoutes, isRtlLayout) },
                            popExitTransition = { popExitTransition(tabRoutes, modalRoutes, isRtlLayout) },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = if (showBottomBar && !isTablet) innerPadding.calculateBottomPadding() else innerPadding.calculateBottomPadding() * 0f),
                        ) {
            composable("welcome") {
                WelcomeScreen(
                    vm = vm,
                    onGoAccount = { navController.navigate("account") },
                    onContinueStandalone = {
                        navController.navigate(SirajBottomTab.CHATS.route) {
                            popUpTo("welcome") { inclusive = true }
                        }
                    },
                )
            }

            composable("account") {
                AccountScreen(
                    vm = vm,
                    onBack = { navController.popBackStack() },
                    onSignedIn = {
                        navController.navigate(SirajBottomTab.CHATS.route) {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                )
            }

            composable(SirajBottomTab.CHATS.route) {
                ChatsScreen(
                    vm = vm,
                    initialFilter = chatsInitialFilter,
                    onOpenDrawer = { drawerScope.launch { drawerState.open() } },
                    onOpenChat = { id -> navController.navigate("chat/$id") },
                    onOpenAddFriend = { navController.navigate("add-friend") },
                    onOpenLan = { navController.navigate("lan") },
                    onOpenVault = { navController.navigate("vault") },
                    onOpenProfile = { navController.navigate("profile") },
                    onOpenAccount = { navController.navigate("account") },
                    onOpenSearch = { navController.navigate("search") },
                )
            }

            composable("search") {
                GlobalSearchScreen(
                    vm = vm,
                    onBack = { navController.popBackStack() },
                    onOpenChat = { id ->
                        navController.navigate("chat/$id") {
                            popUpTo("search") { inclusive = true }
                        }
                    },
                )
            }

            composable(
                route = "chat/{chatId}",
                arguments = listOf(navArgument("chatId") { type = NavType.StringType }),
            ) { entry ->
                val id = entry.arguments?.getString("chatId").orEmpty()
                ChatDetailScreen(
                    vm = vm,
                    chatId = id,
                    onBack = { navController.popBackStack() },
                    onStartCall = { navController.navigate("call") },
                )
            }

            composable("call") {
                CallScreen(
                    vm = vm,
                    onCallEnded = { navController.popBackStack() },
                )
            }

            composable("add-friend") {
                AddFriendScreen(
                    vm = vm,
                    onBack = { navController.popBackStack() },
                    onChatOpened = { chatId ->
                        navController.navigate("chat/$chatId") {
                            popUpTo("add-friend") { inclusive = true }
                        }
                    },
                    onOpenLan = {
                        navController.navigate("lan") {
                            popUpTo("add-friend") { inclusive = true }
                        }
                    },
                )
            }

            composable("lan") {
                LanRoomScreen(vm = vm)
            }

            composable(SirajBottomTab.COMMUNITY.route) {
                MessengerStoriesGridScreen(
                    vm = vm,
                    onOpenDrawer = { drawerScope.launch { drawerState.open() } },
                )
            }

            composable(SirajBottomTab.CALLS.route) {
                MessengerCallsScreen(
                    vm = vm,
                    onOpenDrawer = { drawerScope.launch { drawerState.open() } },
                    onOpenActiveCall = { navController.navigate("call") },
                )
            }

            composable(SirajBottomTab.PEOPLE.route) {
                MessengerPeopleScreen(
                    vm = vm,
                    onOpenDrawer = { drawerScope.launch { drawerState.open() } },
                    onOpenChat = { id -> navController.navigate("chat/$id") },
                    onOpenAddFriend = { navController.navigate("add-friend") },
                )
            }

            composable("settings") {
                SettingsScreen(
                    vm = vm,
                    onOpenProfile = { navController.navigate("profile") },
                    onOpenAccount = { navController.navigate("account") },
                    onOpenDataBackup = { navController.navigate("data-backup") },
                    onOpenPrivacy = { navController.navigate("privacy") },
                    onOpenVault = { navController.navigate("vault") },
                    onOpenLan = { navController.navigate("lan") },
                )
            }

            composable("profile") {
                ProfileScreen(vm = vm, onBack = { navController.popBackStack() })
            }

            composable("vault") {
                VaultScreen(
                    vm = vm,
                    onBack = { navController.popBackStack() },
                    onOpenChat = { id -> navController.navigate("chat/$id") },
                    onGoPrivacy = { navController.navigate("privacy") },
                )
            }

            composable("privacy") {
                PrivacyScreen(
                    vm = vm,
                    onBack = { navController.popBackStack() },
                    onOpenVault = { navController.navigate("vault") },
                )
            }

            composable("data-backup") {
                DataBackupScreen(
                    vm = vm,
                    onBack = { navController.popBackStack() },
                    onWiped = {
                        navController.navigate("welcome") {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                )
            }
                        }
                    }
                }
            }
        }
    }
    }

    // Global Incoming Call Ringing Overlay (appears on any screen when a peer calls)
    incomingCall?.let { offer ->
        IncomingCallOverlay(
            offer = offer,
            onAccept = {
                val hasAudio = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
                val hasCam = offer.callType != CallType.VIDEO ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                if (hasAudio && hasCam) {
                    vm.acceptIncomingCall(offer)
                    navController.navigate("call")
                } else {
                    pendingAcceptOffer = offer
                    val perms = if (offer.callType == CallType.VIDEO) {
                        arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
                    } else {
                        arrayOf(Manifest.permission.RECORD_AUDIO)
                    }
                    incomingCallPermLauncher.launch(perms)
                }
            },
            onDecline = { vm.declineIncomingCall(offer) },
        )
    }

    // Sarcastic Arabic popup triggered after >3 screenshot attempts
    screenshotRoast?.let { event ->
        ScreenshotRoastDialog(
            event = event,
            onDismiss = { vm.dismissScreenshotRoast() },
        )
    }
}
