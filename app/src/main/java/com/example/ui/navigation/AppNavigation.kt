package com.example.ui.navigation

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.R
import com.example.data.model.CallSession
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.notification.NotificationDeepLinkRouter
import com.example.notification.TheaterNotificationHelper
import com.example.ui.components.ActiveCallOverlay
import com.example.ui.components.AddFriendDialog
import com.example.ui.components.IncomingCallDialog
import com.example.ui.components.OfflineBanner
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatRoomScreen
import com.example.ui.screens.HomeSidebarPane
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.StatusFeedScreen
import com.example.ui.screens.attemptAutoSignIn
import com.example.ui.theme.CurtainRed
import com.example.ui.theme.CurtainRedContainer
import com.example.ui.theme.CurtainRedSoft
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianStage
import com.example.ui.theme.SpotlightAmber
import com.example.ui.theme.StageIndigo
import com.example.ui.theme.StageIndigoSoft
import com.example.ui.theme.StageIndigoTint
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VelvetSurface
import com.example.ui.viewmodel.ChatViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.StatusViewModel
import com.example.util.ChatLogic
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.serialization.Serializable

@Serializable
object HomeRoute

@Serializable
object StatusRoute

@Serializable
object ProfileRoute

@Serializable
data class ChatRoute(
    val chatId: String,
    val partnerUid: String? = null
)

private sealed interface ExpandedDetailPane {
    data class Chat(val chatId: String, val partnerUid: String? = null) : ExpandedDetailPane
    data object Status : ExpandedDetailPane
    data object Profile : ExpandedDetailPane
}

private class UidViewModelFactory(
    private val application: Application,
    private val uid: String
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(MainViewModel::class.java) -> MainViewModel(application, uid) as T
            modelClass.isAssignableFrom(ChatViewModel::class.java) -> ChatViewModel(application, uid) as T
            modelClass.isAssignableFrom(StatusViewModel::class.java) -> StatusViewModel(application, uid) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

@Composable
fun TheaterFulldayApp(windowSizeClass: WindowSizeClass) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    var autoSignInSettled by remember { mutableStateOf(Firebase.auth.currentUser != null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                autoSignInSettled = true
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    autoSignInSettled = true
                },
                onUnauthenticated = {
                    autoSignInSettled = true
                },
                scope = scope
            )
        }
    }

    val signedInUser = currentUser
    when {
        signedInUser == null && !autoSignInSettled -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianStage),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = StageIndigo)
            }
        }
        signedInUser == null -> {
            AuthScreen(
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                }
            )
        }
        else -> {
            key(signedInUser.uid) {
                AuthenticatedAppShell(
                    uid = signedInUser.uid,
                    userEmail = signedInUser.email,
                    fallbackDisplayName = signedInUser.displayName,
                    windowSizeClass = windowSizeClass
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    uid: String,
    userEmail: String?,
    fallbackDisplayName: String?,
    windowSizeClass: WindowSizeClass
) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val factory = remember(application, uid) { UidViewModelFactory(application, uid) }

    val mainViewModel: MainViewModel = viewModel(key = "main_$uid", factory = factory)
    val chatViewModel: ChatViewModel = viewModel(key = "chat_$uid", factory = factory)
    val statusViewModel: StatusViewModel = viewModel(key = "status_$uid", factory = factory)

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, uid) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mainViewModel.setOnlineStatus(true)
                Lifecycle.Event.ON_STOP -> mainViewModel.setOnlineStatus(false)
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val isOnline by mainViewModel.isOnline.collectAsStateWithLifecycle()
    val profileState by mainViewModel.profileState.collectAsStateWithLifecycle()
    val friendsState by mainViewModel.friendsState.collectAsStateWithLifecycle()
    val incomingRequests by mainViewModel.incomingRequests.collectAsStateWithLifecycle()
    val outgoingRequests by mainViewModel.outgoingRequests.collectAsStateWithLifecycle()
    val blockedUsers by mainViewModel.blockedUsers.collectAsStateWithLifecycle()
    val stageSoundOption by mainViewModel.stageSoundOption.collectAsStateWithLifecycle()
    val isSoundMuted by mainViewModel.isSoundMuted.collectAsStateWithLifecycle()
    val privatePushEnabled by mainViewModel.privatePushEnabled.collectAsStateWithLifecycle()
    val incomingCall by mainViewModel.incomingCall.collectAsStateWithLifecycle()
    val activeCall by mainViewModel.activeCall.collectAsStateWithLifecycle()
    val callBannerError by mainViewModel.callBannerError.collectAsStateWithLifecycle()
    val pendingNotificationTarget by NotificationDeepLinkRouter.pendingTarget.collectAsStateWithLifecycle()

    val postNotificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && privatePushEnabled) {
            mainViewModel.syncFcmToken()
        }
    }

    LaunchedEffect(uid, privatePushEnabled) {
        if (privatePushEnabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !TheaterNotificationHelper.hasNotificationPermission(context)
            ) {
                postNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                mainViewModel.syncFcmToken()
            }
        }
    }

    val myProfile = remember(profileState, uid, fallbackDisplayName) {
        (profileState as? UiState.Success)?.data ?: UserProfile(
            uid = uid,
            name = fallbackDisplayName?.takeIf { it.isNotBlank() } ?: "Penonton",
            online = true
        )
    }
    val friends = remember(friendsState) {
        (friendsState as? UiState.Success)?.data.orEmpty()
    }
    val friendUids = remember(friends) { friends.map { it.profile.uid }.toSet() }
    val blockedUids = remember(blockedUsers) { blockedUsers.map { it.uid }.toSet() }

    var showAddFriendDialog by remember { mutableStateOf(false) }
    var pendingAcceptCall by remember { mutableStateOf<CallSession?>(null) }
    var callMicPermissionNotice by remember { mutableStateOf<String?>(null) }

    val callAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val call = pendingAcceptCall
        pendingAcceptCall = null
        if (granted && call != null) {
            callMicPermissionNotice = null
            mainViewModel.acceptIncomingCall(call)
        } else if (!granted) {
            callMicPermissionNotice = "Izin mikrofon diperlukan untuk menerima panggilan suara."
        }
    }

    fun acceptCallWithPermission(call: CallSession) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            mainViewModel.acceptIncomingCall(call)
        } else {
            pendingAcceptCall = call
            callAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val isExpanded = windowSizeClass.widthSizeClass == WindowWidthSizeClass.Expanded

    if (isExpanded) {
        var detailPane by remember(uid) {
            mutableStateOf<ExpandedDetailPane>(ExpandedDetailPane.Chat(ChatLogic.MAIN_STAGE_CHAT_ID, null))
        }

        LaunchedEffect(pendingNotificationTarget) {
            val target = pendingNotificationTarget ?: return@LaunchedEffect
            detailPane = ExpandedDetailPane.Chat(
                chatId = target.chatId,
                partnerUid = target.partnerUid
            )
            NotificationDeepLinkRouter.clear()
        }

        fun openFriendChat(friendUid: String) {
            detailPane = ExpandedDetailPane.Chat(
                chatId = ChatLogic.getPrivateChatId(uid, friendUid),
                partnerUid = friendUid
            )
        }

        Scaffold(
            containerColor = ObsidianStage,
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                GlobalBanners(
                    isOnline = isOnline,
                    callError = callMicPermissionNotice ?: callBannerError,
                    onDismissCallError = {
                        callMicPermissionNotice = null
                        mainViewModel.clearCallError()
                    }
                )

                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val activeKey = when (val pane = detailPane) {
                        is ExpandedDetailPane.Chat -> pane.partnerUid ?: pane.chatId
                        ExpandedDetailPane.Status -> "status"
                        ExpandedDetailPane.Profile -> "profile"
                    }

                    HomeSidebarPane(
                        profile = myProfile,
                        friendsState = friendsState,
                        incomingRequests = incomingRequests,
                        outgoingRequests = outgoingRequests,
                        activeDestinationKey = activeKey,
                        onOpenMainStage = {
                            detailPane = ExpandedDetailPane.Chat(ChatLogic.MAIN_STAGE_CHAT_ID, null)
                        },
                        onOpenStatusFeed = { detailPane = ExpandedDetailPane.Status },
                        onOpenPrivateChat = { partner -> openFriendChat(partner.uid) },
                        onOpenProfile = { detailPane = ExpandedDetailPane.Profile },
                        onOpenAddFriend = { showAddFriendDialog = true },
                        onAcceptRequest = { mainViewModel.acceptFriendRequest(it) },
                        onDeclineOrCancelRequest = { mainViewModel.declineOrCancelRequest(it) },
                        modifier = Modifier
                            .width(360.dp)
                            .fillMaxHeight()
                    )

                    VerticalDivider(color = HairlineBorder)

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        when (val pane = detailPane) {
                            is ExpandedDetailPane.Chat -> {
                                val partnerProfile = pane.partnerUid?.let { pUid ->
                                    friends.firstOrNull { it.profile.uid == pUid }?.profile
                                        ?: UserProfile(uid = pUid, name = "Teman")
                                }
                                ChatRoomScreen(
                                    chatId = pane.chatId,
                                    myProfile = myProfile,
                                    partnerProfile = partnerProfile,
                                    friendUids = friendUids,
                                    blockedUids = blockedUids,
                                    soundOption = stageSoundOption,
                                    soundMuted = isSoundMuted,
                                    showBackButton = false,
                                    chatViewModel = chatViewModel,
                                    onBack = {},
                                    onToggleSoundMute = { mainViewModel.toggleSoundMuted() },
                                    onStartVoiceCall = { partner ->
                                        mainViewModel.startVoiceCall(partner.uid, partner.name, partner.photoUrl)
                                    },
                                    onOpenFriendChatByUid = { targetUid -> openFriendChat(targetUid) },
                                    onBlockUser = { targetUid, targetName, cb ->
                                        mainViewModel.blockUser(targetUid, targetName, cb)
                                    }
                                )
                            }
                            ExpandedDetailPane.Status -> {
                                StatusFeedScreen(
                                    myProfile = myProfile,
                                    friendUids = friendUids,
                                    blockedUids = blockedUids,
                                    showBackButton = false,
                                    statusViewModel = statusViewModel,
                                    onBack = {},
                                    onOpenFriendChat = { targetUid -> openFriendChat(targetUid) }
                                )
                            }
                            ExpandedDetailPane.Profile -> {
                                ProfileScreen(
                                    profile = myProfile,
                                    email = userEmail,
                                    stageSoundOption = stageSoundOption,
                                    privatePushEnabled = privatePushEnabled,
                                    blockedUsers = blockedUsers,
                                    showBackButton = false,
                                    onBack = {},
                                    onUpdateProfileInfo = { n, s, cb -> mainViewModel.updateProfileInfo(n, s, cb) },
                                    onUpdateQuickStatus = { s -> mainViewModel.updateQuickStatus(s) },
                                    onUpdateAvatar = { uri, cb -> mainViewModel.updateAvatarFromUri(uri, cb) },
                                    onRemoveAvatar = { cb -> mainViewModel.removeAvatar(cb) },
                                    onSelectStageSound = { opt -> mainViewModel.setStageSound(opt) },
                                    onTogglePrivatePush = { enabled -> mainViewModel.setPrivatePushEnabled(enabled) },
                                    onUnblockUser = { targetUid -> mainViewModel.unblockUser(targetUid) },
                                    onSignOut = { cm -> mainViewModel.signOut(cm) },
                                    onDeleteAccount = { cm, cb -> mainViewModel.deleteAccount(cm, cb) }
                                )
                            }
                        }
                    }
                }
            }
        }
    } else {
        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination
        val isChatDestination = currentDestination?.hasRoute<ChatRoute>() == true

        fun navigateTopLevel(route: Any) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        fun openChatRoute(chatId: String, partnerUid: String?) {
            navController.navigate(ChatRoute(chatId = chatId, partnerUid = partnerUid)) {
                launchSingleTop = true
            }
        }

        LaunchedEffect(pendingNotificationTarget) {
            val target = pendingNotificationTarget ?: return@LaunchedEffect
            openChatRoute(target.chatId, target.partnerUid)
            NotificationDeepLinkRouter.clear()
        }

        Scaffold(
            containerColor = ObsidianStage,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!isChatDestination) {
                    NavigationBar(
                        containerColor = VelvetSurface,
                        tonalElevation = 0.dp
                    ) {
                        NavigationBarItem(
                            selected = currentDestination?.hasRoute<HomeRoute>() == true,
                            onClick = { navigateTopLevel(HomeRoute) },
                            icon = {
                                if (incomingRequests.isNotEmpty()) {
                                    BadgedBox(
                                        badge = {
                                            Badge(containerColor = SpotlightAmber) {
                                                Text(incomingRequests.size.toString())
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Home, contentDescription = null)
                                    }
                                } else {
                                    Icon(Icons.Rounded.Home, contentDescription = null)
                                }
                            },
                            label = { Text(stringResource(R.string.nav_home)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = StageIndigoSoft,
                                selectedTextColor = StageIndigoSoft,
                                indicatorColor = StageIndigoTint,
                                unselectedIconColor = TextMuted,
                                unselectedTextColor = TextMuted
                            ),
                            modifier = Modifier.testTag("nav_home_tab")
                        )

                        NavigationBarItem(
                            selected = currentDestination?.hasRoute<StatusRoute>() == true,
                            onClick = { navigateTopLevel(StatusRoute) },
                            icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_status)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = StageIndigoSoft,
                                selectedTextColor = StageIndigoSoft,
                                indicatorColor = StageIndigoTint,
                                unselectedIconColor = TextMuted,
                                unselectedTextColor = TextMuted
                            ),
                            modifier = Modifier.testTag("nav_status_tab")
                        )

                        NavigationBarItem(
                            selected = currentDestination?.hasRoute<ProfileRoute>() == true,
                            onClick = { navigateTopLevel(ProfileRoute) },
                            icon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_profile)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = StageIndigoSoft,
                                selectedTextColor = StageIndigoSoft,
                                indicatorColor = StageIndigoTint,
                                unselectedIconColor = TextMuted,
                                unselectedTextColor = TextMuted
                            ),
                            modifier = Modifier.testTag("nav_profile_tab")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                GlobalBanners(
                    isOnline = isOnline,
                    callError = callMicPermissionNotice ?: callBannerError,
                    onDismissCallError = {
                        callMicPermissionNotice = null
                        mainViewModel.clearCallError()
                    }
                )

                NavHost(
                    navController = navController,
                    startDestination = HomeRoute,
                    modifier = Modifier.weight(1f)
                ) {
                    composable<HomeRoute> {
                        HomeSidebarPane(
                            profile = myProfile,
                            friendsState = friendsState,
                            incomingRequests = incomingRequests,
                            outgoingRequests = outgoingRequests,
                            activeDestinationKey = null,
                            onOpenMainStage = {
                                openChatRoute(ChatLogic.MAIN_STAGE_CHAT_ID, null)
                            },
                            onOpenStatusFeed = { navigateTopLevel(StatusRoute) },
                            onOpenPrivateChat = { partner ->
                                openChatRoute(
                                    ChatLogic.getPrivateChatId(uid, partner.uid),
                                    partner.uid
                                )
                            },
                            onOpenProfile = { navigateTopLevel(ProfileRoute) },
                            onOpenAddFriend = { showAddFriendDialog = true },
                            onAcceptRequest = { mainViewModel.acceptFriendRequest(it) },
                            onDeclineOrCancelRequest = { mainViewModel.declineOrCancelRequest(it) }
                        )
                    }

                    composable<StatusRoute> {
                        StatusFeedScreen(
                            myProfile = myProfile,
                            friendUids = friendUids,
                            blockedUids = blockedUids,
                            showBackButton = false,
                            statusViewModel = statusViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenFriendChat = { targetUid ->
                                openChatRoute(ChatLogic.getPrivateChatId(uid, targetUid), targetUid)
                            }
                        )
                    }

                    composable<ProfileRoute> {
                        ProfileScreen(
                            profile = myProfile,
                            email = userEmail,
                            stageSoundOption = stageSoundOption,
                            privatePushEnabled = privatePushEnabled,
                            blockedUsers = blockedUsers,
                            showBackButton = false,
                            onBack = { navController.popBackStack() },
                            onUpdateProfileInfo = { n, s, cb -> mainViewModel.updateProfileInfo(n, s, cb) },
                            onUpdateQuickStatus = { s -> mainViewModel.updateQuickStatus(s) },
                            onUpdateAvatar = { uri, cb -> mainViewModel.updateAvatarFromUri(uri, cb) },
                            onRemoveAvatar = { cb -> mainViewModel.removeAvatar(cb) },
                            onSelectStageSound = { opt -> mainViewModel.setStageSound(opt) },
                            onTogglePrivatePush = { enabled -> mainViewModel.setPrivatePushEnabled(enabled) },
                            onUnblockUser = { targetUid -> mainViewModel.unblockUser(targetUid) },
                            onSignOut = { cm -> mainViewModel.signOut(cm) },
                            onDeleteAccount = { cm, cb -> mainViewModel.deleteAccount(cm, cb) }
                        )
                    }

                    composable<ChatRoute> { backStackEntry ->
                        val route = backStackEntry.toRoute<ChatRoute>()
                        val partnerProfile = route.partnerUid?.let { pUid ->
                            friends.firstOrNull { it.profile.uid == pUid }?.profile
                                ?: UserProfile(uid = pUid, name = "Teman")
                        }
                        ChatRoomScreen(
                            chatId = route.chatId,
                            myProfile = myProfile,
                            partnerProfile = partnerProfile,
                            friendUids = friendUids,
                            blockedUids = blockedUids,
                            soundOption = stageSoundOption,
                            soundMuted = isSoundMuted,
                            showBackButton = true,
                            chatViewModel = chatViewModel,
                            onBack = { navController.popBackStack() },
                            onToggleSoundMute = { mainViewModel.toggleSoundMuted() },
                            onStartVoiceCall = { partner ->
                                mainViewModel.startVoiceCall(partner.uid, partner.name, partner.photoUrl)
                            },
                            onOpenFriendChatByUid = { targetUid ->
                                openChatRoute(ChatLogic.getPrivateChatId(uid, targetUid), targetUid)
                            },
                            onBlockUser = { targetUid, targetName, cb ->
                                mainViewModel.blockUser(targetUid, targetName, cb)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAddFriendDialog) {
        AddFriendDialog(
            myPin = myProfile.pin,
            onSendRequest = { pin -> mainViewModel.sendFriendRequest(pin) },
            onDismiss = { showAddFriendDialog = false }
        )
    }

    if (activeCall == null) {
        incomingCall?.let { call ->
            IncomingCallDialog(
                call = call,
                onAccept = { acceptCallWithPermission(call) },
                onDecline = { mainViewModel.declineIncomingCall(call.id) }
            )
        }
    }

    activeCall?.let { callState ->
        ActiveCallOverlay(
            callState = callState,
            myUid = uid,
            onToggleMute = { mainViewModel.toggleCallMute() },
            onToggleSpeaker = { mainViewModel.toggleSpeaker() },
            onEndCall = {
                val terminal = if (callState.session.status == "ringing" && callState.isOutgoing) {
                    "missed"
                } else {
                    "ended"
                }
                mainViewModel.endActiveCall(terminal)
            }
        )
    }
}

@Composable
private fun GlobalBanners(
    isOnline: Boolean,
    callError: String?,
    onDismissCallError: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        OfflineBanner(
            isOnline = isOnline,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )

        if (!callError.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CurtainRedContainer,
                border = BorderStroke(1.dp, CurtainRed.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("call_error_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = callError,
                        style = MaterialTheme.typography.bodySmall,
                        color = CurtainRedSoft,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismissCallError,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = CurtainRedSoft,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
