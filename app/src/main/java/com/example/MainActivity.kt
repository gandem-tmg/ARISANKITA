package com.example

import android.app.Activity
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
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
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ArisanRepository
import com.example.data.FcmTopicHelper
import com.example.data.LocalNotificationHelper
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.data.UiState
import com.example.data.signOutUser
import kotlinx.coroutines.launch
import com.example.ui.admin.AdminDashboardScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.chat.ChatScreen
import com.example.ui.community.CommunityScreen
import com.example.ui.components.rememberIsOnline
import com.example.ui.draw.DrawScreen
import com.example.ui.finance.FinanceScreen
import com.example.ui.home.HomeScreen
import com.example.ui.members.MembersScreen
import com.example.ui.navigation.AppRoute
import com.example.ui.navigation.AppShell
import com.example.ui.onboarding.WorkspaceSetupScreen
import com.example.ui.theme.ArisanKitaTheme
import com.example.viewmodel.ArisanViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        LocalNotificationHelper.ensureChannels(this)
        setContent {
            val themeMode by ThemePreferences.observeThemeMode(this)
                .collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val window = (view.context as? Activity)?.window ?: return@SideEffect
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !darkTheme
                    controller.isAppearanceLightNavigationBars = !darkTheme
                }
            }
            val appScope = rememberCoroutineScope()
            val onSelectThemeMode: (ThemeMode) -> Unit = { mode ->
                appScope.launch { ThemePreferences.setThemeMode(this@MainActivity, mode) }
            }
            ArisanKitaTheme(darkTheme = darkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ArisanKitaRoot(
                        themeMode = themeMode,
                        onSelectThemeMode = onSelectThemeMode
                    )
                }
            }
        }
    }
}

@Composable
private fun ArisanKitaRoot(
    themeMode: ThemeMode,
    onSelectThemeMode: (ThemeMode) -> Unit,
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var pendingJoinCode by remember { mutableStateOf<String?>(null) }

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
        key(uid) {
            AuthenticatedApp(
                currentUserId = uid,
                currentUserName = displayName,
                currentUserEmail = email,
                themeMode = themeMode,
                pendingJoinCode = pendingJoinCode,
                onClearPendingJoinCode = { pendingJoinCode = null },
                onSelectThemeMode = onSelectThemeMode,
            )
        }
    }
}

@Composable
private fun AuthenticatedApp(
    currentUserId: String,
    currentUserName: String,
    currentUserEmail: String,
    themeMode: ThemeMode,
    pendingJoinCode: String?,
    onClearPendingJoinCode: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val isOnline = rememberIsOnline()

    val viewModel: ArisanViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val repo = ArisanRepository(app)
                ArisanViewModel(
                    repository = repo,
                    currentUserId = currentUserId,
                    currentUserName = currentUserName,
                    currentUserEmail = currentUserEmail,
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

    val workspacesState by viewModel.workspaces.collectAsStateWithLifecycle()
    val activeWorkspace by viewModel.activeWorkspace.collectAsStateWithLifecycle()
    val isOwner by viewModel.isWorkspaceOwner.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val membersState by viewModel.members.collectAsStateWithLifecycle()
    val categoriesState by viewModel.duesCategories.collectAsStateWithLifecycle()
    val paymentsState by viewModel.duesPayments.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactions.collectAsStateWithLifecycle()
    val drawsState by viewModel.draws.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcements.collectAsStateWithLifecycle()
    val menusState by viewModel.customMenus.collectAsStateWithLifecycle()
    val joinReqState by viewModel.joinRequests.collectAsStateWithLifecycle()
    val threadsState by viewModel.chatThreads.collectAsStateWithLifecycle()
    val messagesState by viewModel.activeChatMessages.collectAsStateWithLifecycle()
    val selectedThreadId by viewModel.selectedChatThreadId.collectAsStateWithLifecycle()

    var currentRoute by remember { mutableStateOf(AppRoute.HOME) }
    var forceSetupScreen by remember { mutableStateOf(false) }

    val handleSignOut: () -> Unit = {
        signOutUser(credentialManager, scope)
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
                onClearPendingJoinCode = onClearPendingJoinCode,
                onCreateWorkspace = { name, desc, code, schedConfig, loc, amt, seed ->
                    onClearPendingJoinCode()
                    viewModel.createWorkspace(name, desc, code, schedConfig, loc, amt, seed) {
                        forceSetupScreen = false
                        currentRoute = AppRoute.HOME
                    }
                },
                onRequestJoin = { code, note ->
                    viewModel.requestJoinWorkspace(code, note)
                },
                onSignOut = handleSignOut
            )
        }

        else -> {
            val ws = activeWorkspace!!
            LaunchedEffect(ws.id) {
                FcmTopicHelper.subscribeToWorkspace(ws.id)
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
            val draws = (drawsState as? UiState.Success)?.data.orEmpty()
            val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
            val menus = (menusState as? UiState.Success)?.data.orEmpty()
            val joinReqs = (joinReqState as? UiState.Success)?.data.orEmpty()
            val threads = (threadsState as? UiState.Success)?.data.orEmpty()
            val messages = (messagesState as? UiState.Success)?.data.orEmpty()

            LaunchedEffect(ws.id, isOwner, categoriesState, transactionsState) {
                if (isOwner) {
                    viewModel.cleanupMismatchedTransactions()
                }
            }

            AppShell(
                currentRoute = currentRoute,
                workspaceName = ws.name,
                isOwner = isOwner,
                isOnline = isOnline,
                themeMode = themeMode,
                snackbarHostState = snackbarHostState,
                onSelectRoute = { currentRoute = it },
                onSelectThemeMode = onSelectThemeMode,
                onSignOut = handleSignOut
            ) { _ ->
                when (currentRoute) {
                    AppRoute.HOME -> HomeScreen(
                        workspace = ws,
                        isOwner = isOwner,
                        members = members,
                        transactions = transactions,
                        draws = draws,
                        announcements = announcements,
                        customMenus = menus,
                        pendingJoinCount = joinReqs.size,
                        onNavigateDraw = { currentRoute = AppRoute.DRAW },
                        onNavigateFinance = { currentRoute = AppRoute.FINANCE },
                        onNavigateMembers = { currentRoute = AppRoute.MEMBERS },
                        onNavigateChat = { currentRoute = AppRoute.CHAT },
                        onNavigateCommunity = { currentRoute = AppRoute.COMMUNITY },
                        onNavigateAdmin = { currentRoute = AppRoute.ADMIN },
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
                        onResetCycle = { viewModel.resetCycle(members) },
                    )

                    AppRoute.FINANCE -> FinanceScreen(
                        workspace = ws,
                        isOwner = isOwner,
                        members = members,
                        categories = categories,
                        payments = payments,
                        transactions = transactions,
                        draws = draws,
                        onAddExpense = { cat, desc, amt ->
                            viewModel.addTransaction(cat, desc, amt)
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
                        onAddCategory = { name, amt, customAmt, mand, type, desc ->
                            viewModel.addDuesCategory(name, amt, customAmt, mand, type, desc)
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

                    AppRoute.CHAT -> ChatScreen(
                        workspace = ws,
                        currentUserId = currentUserId,
                        isOwner = isOwner,
                        threads = threads,
                        selectedThreadId = selectedThreadId,
                        messages = messages,
                        onSelectThread = { viewModel.selectChatThread(it) },
                        onSendMessage = { text, targetUid, targetName ->
                            viewModel.sendChatMessage(text, targetUid, targetName)
                        },
                    )

                    AppRoute.MEMBERS -> MembersScreen(
                        isOwner = isOwner,
                        members = members,
                        categories = categories,
                        joinRequests = joinReqs,
                        onAddMember = { name, label, role, slot, joinArisan, committeeRole, treasurerCatIds ->
                            viewModel.addMember(name, label, role, slot, joinArisan, committeeRole, treasurerCatIds)
                        },
                        onUpdateMemberSettings = { member, joinArisan, role, committeeRole, treasurerCatIds ->
                            viewModel.updateMemberSettings(member, joinArisan, role, committeeRole, treasurerCatIds)
                        },
                        onDeleteMember = { member ->
                            viewModel.deleteItem("members", member.id, "Anggota")
                        },
                        onApproveRequest = { req -> viewModel.approveJoinRequest(req) },
                        onRejectRequest = { req -> viewModel.rejectJoinRequest(req) },
                    )

                    AppRoute.ADMIN -> AdminDashboardScreen(
                        workspace = ws,
                        members = members,
                        categories = categories,
                        transactions = transactions,
                        customMenus = menus,
                        joinRequests = joinReqs,
                        onUpdateSettings = { name, desc, schedConfig, loc, amt ->
                            viewModel.updateWorkspaceSettings(name, desc, schedConfig, loc, amt)
                        },
                        onAdvanceNextMeeting = { viewModel.advanceNextMeeting() },
                        onUpdateMemberSettings = { member, joinArisan, role, committeeRole, treasurerCatIds ->
                            viewModel.updateMemberSettings(member, joinArisan, role, committeeRole, treasurerCatIds)
                        },
                        onAddCategory = { name, amt, customAmt, mand, type, desc ->
                            viewModel.addDuesCategory(name, amt, customAmt, mand, type, desc)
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
                        onOpenNewWorkspace = { forceSetupScreen = true },
                    )
                }
            }
        }
    }
}
