package com.example

import android.app.Activity
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AppUpdateCheckResult
import com.example.data.AppUpdateChecker
import com.example.data.AppUpdateInfo
import com.example.data.ArisanRepository
import com.example.data.FcmTopicHelper
import com.example.data.FontScaleMode
import com.example.data.LocalNotificationHelper
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.data.UiState
import com.example.data.signOutUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.google.firebase.firestore.FirebaseFirestore
import com.example.ui.admin.AdminDashboardScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.community.CommunityScreen
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.MyLinkedMembersDialog
import com.example.ui.components.NotificationsDialog
import com.example.ui.components.ProfileDialog
import com.example.ui.components.openUpdateUrlInBrowser
import com.example.ui.components.rememberIsOnline
import com.example.ui.draw.DrawScreen
import com.example.ui.finance.FinanceScreen
import com.example.ui.home.HomeScreen
import com.example.ui.members.MembersScreen
import com.example.ui.navigation.AppRoute
import com.example.ui.navigation.AppShell
import com.example.ui.onboarding.WorkspaceSelectorScreen
import com.example.ui.onboarding.WorkspaceSetupScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.ArisanKitaTheme
import com.example.viewmodel.ArisanViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LaunchedEffect(Unit) {
                withContext(Dispatchers.IO) {
                    LocalNotificationHelper.ensureChannels(applicationContext)
                }
            }
            val themeMode by ThemePreferences.observeThemeMode(this)
                .collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val fontScaleMode by ThemePreferences.observeFontScaleMode(this)
                .collectAsStateWithLifecycle(initialValue = FontScaleMode.STANDARD)
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val view = LocalView.current
            if (!view.isInEditMode) {
                LaunchedEffect(darkTheme, view) {
                    val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !darkTheme
                    controller.isAppearanceLightNavigationBars = !darkTheme
                }
            }
            val appScope = rememberCoroutineScope()
            val onSelectThemeMode: (ThemeMode) -> Unit = { mode ->
                appScope.launch { ThemePreferences.setThemeMode(this@MainActivity, mode) }
            }
            val onSelectFontScaleMode: (FontScaleMode) -> Unit = { mode ->
                appScope.launch { ThemePreferences.setFontScaleMode(this@MainActivity, mode) }
            }
            ArisanKitaTheme(
                darkTheme = darkTheme,
                fontScale = fontScaleMode.scale
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ArisanKitaRoot(
                        themeMode = themeMode,
                        fontScaleMode = fontScaleMode,
                        onSelectThemeMode = onSelectThemeMode,
                        onSelectFontScaleMode = onSelectFontScaleMode,
                    )
                }
            }
        }
    }
}

@Composable
private fun ArisanKitaRoot(
    themeMode: ThemeMode,
    fontScaleMode: FontScaleMode,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectFontScaleMode: (FontScaleMode) -> Unit,
) {
    val context = LocalContext.current
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var pendingJoinCode by remember { mutableStateOf<String?>(null) }
    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var showReleasesPageDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        when (val result = AppUpdateChecker.checkForUpdate()) {
            is AppUpdateCheckResult.UpdateAvailable -> {
                if (!AppUpdateChecker.isVersionSkipped(context, result.info.tagName)) {
                    availableUpdate = result.info
                }
            }
            else -> Unit
        }
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            pendingJoinCode = pendingJoinCode,
            onPendingJoinCodeChange = { pendingJoinCode = it },
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        val displayName = user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore('@')
            ?: "Pengguna"
        val email = user.email.orEmpty()
        val googlePhotoUrl = user.photoUrl?.toString().orEmpty()
        key(uid) {
            AuthenticatedApp(
                currentUserId = uid,
                currentUserName = displayName,
                currentUserEmail = email,
                currentUserPhotoUrl = googlePhotoUrl,
                themeMode = themeMode,
                fontScaleMode = fontScaleMode,
                pendingJoinCode = pendingJoinCode,
                onClearPendingJoinCode = { pendingJoinCode = null },
                onSelectThemeMode = onSelectThemeMode,
                onSelectFontScaleMode = onSelectFontScaleMode,
                onShowUpdatePrompt = { availableUpdate = it },
                onShowReleasesFallback = { showReleasesPageDialog = true },
            )
        }
    }

    availableUpdate?.let { updateInfo ->
        AppUpdateDialog(
            update = updateInfo,
            onDismiss = { availableUpdate = null },
            onSkipVersion = {
                AppUpdateChecker.markVersionSkipped(context, updateInfo.tagName)
                availableUpdate = null
            }
        )
    }

    if (showReleasesPageDialog) {
        AlertDialog(
            onDismissRequest = { showReleasesPageDialog = false },
            title = { Text("Rilis APK GitHub") },
            text = {
                Text(
                    "Rilis publik terbaru belum terdeteksi otomatis (atau repositori bersifat privat). Anda dapat membuka halaman GitHub Releases langsung di browser untuk mengunduh versi terbaru."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showReleasesPageDialog = false
                        openUpdateUrlInBrowser(context, AppUpdateChecker.GITHUB_RELEASES_URL)
                    }
                ) {
                    Text("Buka GitHub")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReleasesPageDialog = false }) {
                    Text("Tutup")
                }
            }
        )
    }
}

@Composable
private fun AuthenticatedApp(
    currentUserId: String,
    currentUserName: String,
    currentUserEmail: String,
    currentUserPhotoUrl: String,
    themeMode: ThemeMode,
    fontScaleMode: FontScaleMode,
    pendingJoinCode: String?,
    onClearPendingJoinCode: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectFontScaleMode: (FontScaleMode) -> Unit,
    onShowUpdatePrompt: (AppUpdateInfo) -> Unit,
    onShowReleasesFallback: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val isOnline = rememberIsOnline()

    val firestoreDb by produceState<FirebaseFirestore?>(initialValue = null, context) {
        value = withContext(Dispatchers.IO) {
            ArisanRepository.provideFirestoreInstance(context.applicationContext)
        }
    }

    val db = firestoreDb
    if (db == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator()
                Text("Menyiapkan ArisanKita...")
            }
        }
        return
    }

    val viewModel: ArisanViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val repo = ArisanRepository(db)
                ArisanViewModel(
                    repository = repo,
                    currentUserId = currentUserId,
                    currentUserName = currentUserName,
                    currentUserEmail = currentUserEmail,
                    currentUserPhotoUrl = currentUserPhotoUrl,
                )
            }
        }
    )

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.newAnnouncementEvent.collect { ann ->
            LocalNotificationHelper.showAnnouncementNotification(
                context = context,
                title = ann.title,
                body = ann.body
            )
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.newActivityEvent.collect { notif ->
            LocalNotificationHelper.showActivityNotification(
                context = context,
                title = notif.title,
                body = notif.body,
                notificationId = notif.id.hashCode()
            )
        }
    }

    val userProfileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val workspacesState by viewModel.workspaces.collectAsStateWithLifecycle()
    val activeWorkspace by viewModel.activeWorkspace.collectAsStateWithLifecycle()
    val isOwner by viewModel.isWorkspaceOwner.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val membersState by viewModel.members.collectAsStateWithLifecycle()
    val categoriesState by viewModel.duesCategories.collectAsStateWithLifecycle()
    val paymentsState by viewModel.duesPayments.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactions.collectAsStateWithLifecycle()
    val loansState by viewModel.loans.collectAsStateWithLifecycle()
    val drawsState by viewModel.draws.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcements.collectAsStateWithLifecycle()
    val menusState by viewModel.customMenus.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notifications.collectAsStateWithLifecycle()
    val joinReqState by viewModel.joinRequests.collectAsStateWithLifecycle()

    val userProfile = (userProfileState as? UiState.Success)?.data
    val effectiveDisplayName = userProfile?.displayName?.takeIf { it.isNotBlank() } ?: currentUserName
    val effectivePhotoUrl = userProfile?.photoUrl?.takeIf { it.isNotBlank() } ?: currentUserPhotoUrl

    var currentRoute by remember { mutableStateOf(AppRoute.HOME) }
    var forceSetupScreen by remember { mutableStateOf(false) }
    var setupInitialMode by remember { mutableStateOf("pick") }
    var hasPickedWorkspace by remember { mutableStateOf(false) }
    var showGroupSelector by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var notificationsHistoryMode by remember { mutableStateOf(false) }
    var showClaimMembersDialog by remember { mutableStateOf(false) }
    var isCheckingUpdate by remember { mutableStateOf(false) }

    val handleSignOut: () -> Unit = {
        signOutUser(credentialManager, scope)
    }

    val workspacesList = (workspacesState as? UiState.Success)?.data.orEmpty()
    val ownedWorkspaces = remember(workspacesList, currentUserId) {
        workspacesList.filter { it.ownerId == currentUserId }
    }

    when {
        workspacesState is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator()
                    Text("Menyiapkan ArisanKita...")
                }
            }
        }

        workspacesState is UiState.Error -> {
            Box(
                Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = (workspacesState as UiState.Error).message,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        activeWorkspace == null || forceSetupScreen || !pendingJoinCode.isNullOrBlank() -> {
            WorkspaceSetupScreen(
                userName = currentUserName,
                isBusy = isBusy,
                initialJoinCode = pendingJoinCode,
                initialMode = setupInitialMode,
                canGoBack = activeWorkspace != null && forceSetupScreen && pendingJoinCode.isNullOrBlank(),
                snackbarHostState = snackbarHostState,
                onClearPendingJoinCode = onClearPendingJoinCode,
                onBack = {
                    forceSetupScreen = false
                    setupInitialMode = "pick"
                },
                onCreateWorkspace = { name, desc, code, schedConfig, loc, amt, seed, iconUrl ->
                    onClearPendingJoinCode()
                    viewModel.createWorkspace(name, desc, code, schedConfig, loc, amt, seed, iconUrl) {
                        forceSetupScreen = false
                        setupInitialMode = "pick"
                        hasPickedWorkspace = true
                        showGroupSelector = false
                        currentRoute = AppRoute.HOME
                    }
                },
                onRequestJoin = { code ->
                    viewModel.requestJoinWorkspace(code) {
                        forceSetupScreen = false
                        setupInitialMode = "pick"
                        hasPickedWorkspace = true
                        showGroupSelector = false
                        currentRoute = AppRoute.HOME
                    }
                },
                onSignOut = handleSignOut
            )
        }

        showGroupSelector || (workspacesList.size > 1 && !hasPickedWorkspace) -> {
            WorkspaceSelectorScreen(
                userName = effectiveDisplayName,
                currentUserId = currentUserId,
                workspaces = workspacesList,
                activeWorkspaceId = activeWorkspace?.id,
                isBusy = isBusy,
                canGoBack = hasPickedWorkspace && activeWorkspace != null,
                snackbarHostState = snackbarHostState,
                onSelectWorkspace = { selected ->
                    viewModel.selectWorkspace(selected.id)
                    hasPickedWorkspace = true
                    showGroupSelector = false
                    currentRoute = AppRoute.HOME
                },
                onDeleteWorkspace = { target ->
                    viewModel.deleteWorkspace(target) { deletedActive ->
                        val remainingCount = (workspacesList.size - 1).coerceAtLeast(0)
                        if (deletedActive) {
                            currentRoute = AppRoute.HOME
                            hasPickedWorkspace = false
                        }
                        showGroupSelector = remainingCount > 1 || (showGroupSelector && remainingCount >= 1)
                    }
                },
                onCreateNewGroup = {
                    setupInitialMode = "create"
                    forceSetupScreen = true
                },
                onJoinGroup = {
                    setupInitialMode = "join"
                    forceSetupScreen = true
                },
                onBack = { showGroupSelector = false },
                onSignOut = handleSignOut
            )
        }

        else -> {
            val ws = activeWorkspace!!
            LaunchedEffect(ws.id) {
                withContext(Dispatchers.IO) {
                    FcmTopicHelper.subscribeToWorkspace(ws.id)
                }
            }
            LaunchedEffect(ws.id, isOwner, ws.memberUids) {
                if (isOwner) {
                    viewModel.syncMemberUidsIfNeeded(ws)
                } else {
                    viewModel.syncSelfMemberUidsIfNeeded(ws)
                }
            }
            val members = (membersState as? UiState.Success)?.data.orEmpty()
            val categories = (categoriesState as? UiState.Success)?.data.orEmpty()
            val payments = (paymentsState as? UiState.Success)?.data.orEmpty()
            val allTransactions = (transactionsState as? UiState.Success)?.data.orEmpty()
            val validCategoryKeys = remember(categories) {
                categories
                    .filter { it.categoryType != "arisan" }
                    .map { it.name.trim().lowercase(java.util.Locale.ROOT) }
                    .toSet()
            }
            val transactions = remember(allTransactions, validCategoryKeys) {
                allTransactions.filter {
                    it.categoryName.trim().lowercase(java.util.Locale.ROOT) in validCategoryKeys
                }
            }
            val loans = (loansState as? UiState.Success)?.data.orEmpty()
            val draws = (drawsState as? UiState.Success)?.data.orEmpty()
            val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
            val menus = (menusState as? UiState.Success)?.data.orEmpty()
            val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
            val joinReqs = (joinReqState as? UiState.Success)?.data.orEmpty()

            val myLinkedMemberIds = remember(members, currentUserId) {
                members.filter { it.linkedUid == currentUserId }.map { it.id }.toSet()
            }
            val myLinkedMemberNames = remember(members, currentUserId) {
                members.filter { it.linkedUid == currentUserId }.map { it.name }
            }
            val notifPrefs = remember(context) {
                context.getSharedPreferences("arisankita_notif_prefs", Context.MODE_PRIVATE)
            }
            val seenKey = "seen_${currentUserId}_${ws.id}"
            val readIdsKey = "read_ids_${currentUserId}_${ws.id}"
            var lastSeenNotifSeconds by remember(seenKey) {
                mutableStateOf(notifPrefs.getLong(seenKey, 0L))
            }
            var readNotifIds by remember(readIdsKey) {
                mutableStateOf(notifPrefs.getStringSet(readIdsKey, emptySet())?.toSet().orEmpty())
            }
            val unreadCount = remember(notifications, readNotifIds, lastSeenNotifSeconds, currentUserId, myLinkedMemberIds) {
                notifications.count { n ->
                    val ts = n.createdAt?.seconds
                    val isRead = n.id in readNotifIds || (ts != null && ts <= lastSeenNotifSeconds)
                    val relevant = n.targetUid.isBlank() ||
                        n.targetUid == currentUserId ||
                        (n.targetMemberId.isNotBlank() && n.targetMemberId in myLinkedMemberIds)
                    relevant && !isRead
                }
            }
            val markNotificationRead: (String) -> Unit = { notifId ->
                if (notifId.isNotBlank() && notifId !in readNotifIds) {
                    val updated = readNotifIds + notifId
                    readNotifIds = updated
                    notifPrefs.edit().putStringSet(readIdsKey, HashSet(updated)).apply()
                    LocalNotificationHelper.cancelActivityNotification(context, notifId.hashCode())
                }
            }
            val markAllNotificationsRead: () -> Unit = {
                val maxTs = notifications.mapNotNull { it.createdAt?.seconds }.maxOrNull() ?: 0L
                val newSeen = maxOf(lastSeenNotifSeconds, maxTs)
                val updatedIds = readNotifIds + notifications.map { it.id }.filter { it.isNotBlank() }
                lastSeenNotifSeconds = newSeen
                readNotifIds = updatedIds
                notifPrefs.edit()
                    .putLong(seenKey, newSeen)
                    .putStringSet(readIdsKey, HashSet(updatedIds))
                    .apply()
                notifications.forEach { n ->
                    LocalNotificationHelper.cancelActivityNotification(context, n.id.hashCode())
                }
            }
            val openNotifications: () -> Unit = {
                notificationsHistoryMode = false
                showNotificationsDialog = true
            }
            val openNotificationsHistory: () -> Unit = {
                notificationsHistoryMode = true
                showNotificationsDialog = true
            }

            LaunchedEffect(ws.id, isOwner, categoriesState, transactionsState) {
                if (isOwner) {
                    viewModel.cleanupMismatchedTransactions()
                }
            }

            AppShell(
                currentRoute = currentRoute,
                workspaceName = ws.name,
                workspaceIconUrl = ws.iconUrl,
                isOwner = isOwner,
                isOnline = isOnline,
                workspaceCount = workspacesList.size,
                userDisplayName = effectiveDisplayName,
                userPhotoUrl = effectivePhotoUrl,
                googlePhotoUrl = currentUserPhotoUrl,
                unreadNotificationCount = unreadCount,
                snackbarHostState = snackbarHostState,
                onSelectRoute = { currentRoute = it },
                onOpenGroupSelector = {
                    hasPickedWorkspace = true
                    showGroupSelector = true
                },
                onOpenNotifications = openNotifications,
                onOpenNotificationsHistory = openNotificationsHistory,
                onOpenProfile = { showProfileDialog = true },
                onSignOut = handleSignOut
            ) { _, route ->
                when (route) {
                    AppRoute.HOME -> HomeScreen(
                        workspace = ws,
                        currentUserId = currentUserId,
                        isOwner = isOwner,
                        members = members,
                        categories = categories,
                        transactions = transactions,
                        draws = draws,
                        announcements = announcements,
                        customMenus = menus,
                        pendingJoinCount = joinReqs.size,
                        onNavigateDraw = { currentRoute = AppRoute.DRAW },
                        onNavigateFinance = { currentRoute = AppRoute.FINANCE },
                        onNavigateMembers = { currentRoute = AppRoute.MEMBERS },
                        onNavigateCommunity = { currentRoute = AppRoute.COMMUNITY },
                        onNavigateAdmin = { currentRoute = AppRoute.ADMIN },
                        onOpenClaimMembers = { showClaimMembersDialog = true },
                        onUpdateMeetingSchedule = { schedConfig, loc ->
                            viewModel.updateMeetingSchedule(schedConfig, loc)
                        },
                    )

                    AppRoute.DRAW -> DrawScreen(
                        workspace = ws,
                        isOwner = isOwner,
                        members = members,
                        draws = draws,
                        onSaveWinner = { winner, prize, notes ->
                            viewModel.recordDrawWinner(winner, prize, notes)
                        },
                        onUpdateCurrentRound = { newRound ->
                            viewModel.updateCurrentRound(newRound)
                        },
                        onResetCycle = { viewModel.resetCycle(members) },
                    )

                    AppRoute.FINANCE -> FinanceScreen(
                        workspace = ws,
                        isOwner = isOwner,
                        members = members,
                        categories = categories,
                        payments = payments,
                        transactions = transactions,
                        loans = loans,
                        draws = draws,
                        onAddExpense = { cat, desc, amt, isLoan ->
                            viewModel.addTransaction(cat, desc, amt, isLoan)
                        },
                        onRecordLoan = { member, cat, amt, note ->
                            viewModel.recordMemberLoan(member, cat, amt, note)
                        },
                        onRecordLoanRepayment = { loan, repayAmt, note ->
                            viewModel.recordLoanRepayment(loan, repayAmt, note)
                        },
                        onUpdateArisanAmount = { newAmount, arisanCatId ->
                            viewModel.updateArisanAmount(newAmount, arisanCatId)
                        },
                        onMarkDrawReceived = { draw, received, amount, note ->
                            viewModel.markDrawReceived(draw, received, amount, note)
                        },
                        onNavigateDraw = { currentRoute = AppRoute.DRAW },
                        onRecordPayment = { member, cat, period, amt, status, note, existingId ->
                            viewModel.recordDuesPayment(member, cat, period, amt, status, note, existingId)
                        },
                        onAddCategory = { name, amt, customAmt, mand, type, desc, entryMode ->
                            viewModel.addDuesCategory(name, amt, customAmt, mand, type, desc, entryMode)
                        },
                        onAddDirectDuesIncome = { cat, desc, amt ->
                            viewModel.addDirectDuesIncome(cat, desc, amt)
                        },
                        onDeleteTransaction = { tx, label ->
                            viewModel.deleteItem("transactions", tx.id, label)
                        },
                    )

                    AppRoute.COMMUNITY -> CommunityScreen(
                        isOwner = isOwner,
                        announcements = announcements,
                        onAddAnnouncement = { title, body, priority ->
                            viewModel.addAnnouncement(title, body, priority)
                        },
                        onDeleteAnnouncement = { ann ->
                            viewModel.deleteItem("announcements", ann.id, "Pengumuman")
                        },
                    )

                    AppRoute.MEMBERS -> MembersScreen(
                        isOwner = isOwner,
                        currentUserId = currentUserId,
                        members = members,
                        categories = categories,
                        draws = draws,
                        currentRound = ws.currentRound,
                        joinRequests = joinReqs,
                        onOpenClaimMembers = { showClaimMembersDialog = true },
                        onToggleClaim = { member, claim -> viewModel.setMemberClaim(member, claim) },
                        onAddMember = { name, label, role, slot, joinArisan, committeeRole, treasurerCatIds ->
                            viewModel.addMember(name, label, role, slot, joinArisan, committeeRole, treasurerCatIds)
                        },
                        onUpdateMemberSettings = { member, joinArisan, role, committeeRole, treasurerCatIds, wonCurrentCycle, lastWonRound, winCount, syncWorkspaceRoundTo ->
                            viewModel.updateMemberSettings(
                                member = member,
                                joinArisan = joinArisan,
                                role = role,
                                committeeRole = committeeRole,
                                treasurerCategoryIds = treasurerCatIds,
                                wonCurrentCycle = wonCurrentCycle,
                                lastWonRound = lastWonRound,
                                winCount = winCount,
                                syncWorkspaceRoundTo = syncWorkspaceRoundTo,
                            )
                        },
                        onDeleteMember = { member ->
                            viewModel.deleteItem("members", member.id, "Anggota")
                        },
                        onApproveRequest = { req -> viewModel.approveJoinRequest(req) },
                        onRejectRequest = { req -> viewModel.rejectJoinRequest(req) },
                    )

                    AppRoute.ADMIN -> AdminDashboardScreen(
                        workspace = ws,
                        ownedWorkspaces = ownedWorkspaces,
                        isBusy = isBusy,
                        members = members,
                        categories = categories,
                        transactions = transactions,
                        draws = draws,
                        customMenus = menus,
                        joinRequests = joinReqs,
                        onUpdateSettings = { name, desc, schedConfig, loc, amt, iconUrl ->
                            viewModel.updateWorkspaceSettings(name, desc, schedConfig, loc, amt, iconUrl)
                        },
                        onAdvanceNextMeeting = { viewModel.advanceNextMeeting() },
                        onUpdateMemberSettings = { member, joinArisan, role, committeeRole, treasurerCatIds ->
                            viewModel.updateMemberSettings(member, joinArisan, role, committeeRole, treasurerCatIds)
                        },
                        onAddCategory = { name, amt, customAmt, mand, type, desc, entryMode ->
                            viewModel.addDuesCategory(name, amt, customAmt, mand, type, desc, entryMode)
                        },
                        onDeleteCategory = { cat ->
                            viewModel.deleteDuesCategory(cat)
                        },
                        onAddCustomMenu = { title, subtitle, content, iconKey, menuType ->
                            viewModel.addCustomMenu(title, subtitle, content, iconKey, menuType)
                        },
                        onDeleteCustomMenu = { menu ->
                            viewModel.deleteItem("custom_menus", menu.id, "Menu tambahan")
                        },
                        onBroadcastAnnouncement = { title, body, priority ->
                            viewModel.addAnnouncement(title, body, priority)
                        },
                        onApproveRequest = { req -> viewModel.approveJoinRequest(req) },
                        onRejectRequest = { req -> viewModel.rejectJoinRequest(req) },
                        onSelectWorkspace = { selected ->
                            viewModel.selectWorkspace(selected.id)
                            hasPickedWorkspace = true
                            currentRoute = AppRoute.HOME
                        },
                        onDeleteWorkspace = { target ->
                            viewModel.deleteWorkspace(target) { deletedActive ->
                                val remainingCount = (workspacesList.size - 1).coerceAtLeast(0)
                                if (deletedActive) {
                                    currentRoute = AppRoute.HOME
                                    hasPickedWorkspace = false
                                    showGroupSelector = remainingCount > 1
                                }
                            }
                        },
                        onOpenGroupList = {
                            hasPickedWorkspace = true
                            showGroupSelector = true
                        },
                        onOpenNewWorkspace = {
                            setupInitialMode = "pick"
                            forceSetupScreen = true
                        },
                    )

                    AppRoute.SETTINGS -> SettingsScreen(
                        themeMode = themeMode,
                        fontScaleMode = fontScaleMode,
                        isCheckingUpdate = isCheckingUpdate,
                        onSelectThemeMode = onSelectThemeMode,
                        onSelectFontScaleMode = onSelectFontScaleMode,
                        onCheckUpdate = {
                            if (!isCheckingUpdate) {
                                scope.launch {
                                    isCheckingUpdate = true
                                    try {
                                        when (val res = AppUpdateChecker.checkForUpdate()) {
                                            is AppUpdateCheckResult.UpdateAvailable -> onShowUpdatePrompt(res.info)
                                            AppUpdateCheckResult.UpToDate -> {
                                                snackbarHostState.showSnackbar(
                                                    "Aplikasi sudah versi terbaru (v${BuildConfig.VERSION_NAME})."
                                                )
                                            }
                                            AppUpdateCheckResult.NoReleaseOrPrivate -> onShowReleasesFallback()
                                            is AppUpdateCheckResult.Error -> snackbarHostState.showSnackbar(res.message)
                                        }
                                    } finally {
                                        isCheckingUpdate = false
                                    }
                                }
                            }
                        },
                    )
                }
            }

            if (showProfileDialog) {
                ProfileDialog(
                    uid = currentUserId,
                    userProfile = userProfile,
                    fallbackName = effectiveDisplayName,
                    email = currentUserEmail,
                    googlePhotoUrl = currentUserPhotoUrl,
                    isOwner = isOwner,
                    isBusy = isBusy,
                    linkedMemberNames = myLinkedMemberNames,
                    onOpenClaimMembers = { showClaimMembersDialog = true },
                    onSaveProfile = { newName, newPhone, newPhotoUrl ->
                        viewModel.updateUserProfile(newName, newPhone, newPhotoUrl) {
                            showProfileDialog = false
                        }
                    },
                    onDismiss = { showProfileDialog = false }
                )
            }

            if (showClaimMembersDialog) {
                MyLinkedMembersDialog(
                    currentUserId = currentUserId,
                    members = members,
                    isBusy = isBusy,
                    onToggleClaim = { member, claim ->
                        viewModel.setMemberClaim(member, claim)
                    },
                    onDismiss = { showClaimMembersDialog = false }
                )
            }

            if (showNotificationsDialog) {
                NotificationsDialog(
                    currentUserId = currentUserId,
                    members = members,
                    categories = categories,
                    payments = payments,
                    loans = loans,
                    notifications = notifications,
                    isHistoryView = notificationsHistoryMode,
                    readNotificationIds = readNotifIds,
                    lastSeenNotifSeconds = lastSeenNotifSeconds,
                    onMarkNotificationRead = markNotificationRead,
                    onMarkAllRead = markAllNotificationsRead,
                    onSwitchToHistory = { notificationsHistoryMode = true },
                    onOpenClaimMembers = { showClaimMembersDialog = true },
                    onDismiss = { showNotificationsDialog = false }
                )
            }
        }
    }
}
