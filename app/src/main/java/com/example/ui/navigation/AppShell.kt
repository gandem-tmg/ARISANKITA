package com.example.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.GroupIcon
import com.example.ui.components.SyncStatusPill
import com.example.ui.components.UserAvatar

enum class AppRoute(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val isPrimaryTab: Boolean,
) {
    HOME("Beranda", Icons.Filled.Home, Icons.Outlined.Home, true),
    DRAW("Undian", Icons.Filled.Casino, Icons.Outlined.Casino, true),
    FINANCE("Keuangan", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, true),
    COMMUNITY("Info", Icons.Filled.Campaign, Icons.Outlined.Campaign, true),
    MEMBERS("Anggota", Icons.Outlined.Groups, Icons.Outlined.Groups, false),
    ADMIN("Pengurus", Icons.Outlined.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, false),
    SETTINGS("Pengaturan", Icons.Outlined.Settings, Icons.Outlined.Settings, false),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppShell(
    currentRoute: AppRoute,
    workspaceName: String,
    workspaceIconUrl: String,
    isOwner: Boolean,
    isOnline: Boolean,
    workspaceCount: Int = 1,
    userDisplayName: String,
    userPhotoUrl: String,
    googlePhotoUrl: String,
    unreadNotificationCount: Int = 0,
    snackbarHostState: SnackbarHostState,
    onSelectRoute: (AppRoute) -> Unit,
    onOpenGroupSelector: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenNotificationsHistory: () -> Unit = onOpenNotifications,
    onOpenProfile: () -> Unit,
    onSignOut: () -> Unit,
    content: @Composable (Modifier, AppRoute) -> Unit,
) {
    // Handle Android back button for secondary & non-home routes
    BackHandler(enabled = currentRoute != AppRoute.HOME) {
        onSelectRoute(AppRoute.HOME)
    }

    val primaryTabs = remember { AppRoute.entries.filter { it.isPrimaryTab } }
    val pagerState = rememberPagerState(
        initialPage = primaryTabs.indexOf(currentRoute).coerceAtLeast(0),
        pageCount = { primaryTabs.size }
    )
    var wasSecondary by remember { mutableStateOf(!currentRoute.isPrimaryTab) }

    LaunchedEffect(currentRoute) {
        if (currentRoute.isPrimaryTab) {
            val targetIndex = primaryTabs.indexOf(currentRoute)
            if (targetIndex >= 0 && pagerState.currentPage != targetIndex) {
                if (wasSecondary) {
                    pagerState.scrollToPage(targetIndex)
                } else {
                    pagerState.animateScrollToPage(targetIndex)
                }
            }
            wasSecondary = false
        } else {
            wasSecondary = true
        }
    }

    LaunchedEffect(pagerState, currentRoute.isPrimaryTab) {
        if (!currentRoute.isPrimaryTab) return@LaunchedEffect
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                val targetRoute = primaryTabs.getOrNull(page) ?: return@collect
                if (targetRoute != currentRoute) {
                    onSelectRoute(targetRoute)
                }
            }
    }

    var showMenu by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                    navigationIcon = {
                        if (!currentRoute.isPrimaryTab) {
                            IconButton(onClick = { onSelectRoute(AppRoute.HOME) }) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = "Kembali ke Beranda"
                                )
                            }
                        } else {
                            GroupIcon(
                                iconUrl = workspaceIconUrl,
                                groupName = workspaceName,
                                sizeDp = 32,
                                showBorder = true,
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp)
                            )
                        }
                    },
                    title = {
                        if (currentRoute == AppRoute.HOME && workspaceCount > 1) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable(onClick = onOpenGroupSelector)
                                    .testTag("topbar_switch_group_button")
                            ) {
                                Text(
                                    text = workspaceName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(Modifier.width(2.dp))
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = "Pilih grup arisan",
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        } else {
                            Text(
                                text = if (currentRoute == AppRoute.HOME) workspaceName else currentRoute.label,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        SyncStatusPill(isOnline = isOnline)
                        Spacer(Modifier.width(2.dp))
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.testTag("topbar_notifications_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadNotificationCount > 0) {
                                        Badge {
                                            Text(
                                                if (unreadNotificationCount > 9) "9+" else unreadNotificationCount.toString()
                                            )
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Outlined.Notifications,
                                    contentDescription = "Notifikasi aktivitas & iuran"
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenProfile,
                            modifier = Modifier.testTag("topbar_profile_button")
                        ) {
                            UserAvatar(
                                photoUrl = userPhotoUrl,
                                displayName = userDisplayName,
                                sizeDp = 30,
                                fallbackPhotoUrl = googlePhotoUrl,
                                showBorder = true
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier.testTag("topbar_more_button")
                            ) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = "Menu lainnya & pengaturan")
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (workspaceCount > 1) "Pilih / Kelola Grup ($workspaceCount)"
                                            else "Daftar & Buat Grup"
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Outlined.SwapHoriz, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        onOpenGroupSelector()
                                    },
                                    modifier = Modifier.testTag("topbar_group_list_menu_item")
                                )
                                DropdownMenuItem(
                                    text = { Text("Profil Saya") },
                                    leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        onOpenProfile()
                                    },
                                    modifier = Modifier.testTag("topbar_profile_menu_item")
                                )
                                DropdownMenuItem(
                                    text = { Text("Daftar Anggota") },
                                    leadingIcon = { Icon(Icons.Outlined.Groups, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        onSelectRoute(AppRoute.MEMBERS)
                                    },
                                    modifier = Modifier.testTag("topbar_members_button")
                                )
                                DropdownMenuItem(
                                    text = { Text("Notifikasi & Aktivitas") },
                                    leadingIcon = { Icon(Icons.Outlined.Notifications, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        onOpenNotificationsHistory()
                                    },
                                    modifier = Modifier.testTag("topbar_notifications_menu_item")
                                )
                                if (isOwner) {
                                    DropdownMenuItem(
                                        text = { Text("Dashboard Pengurus") },
                                        leadingIcon = { Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null) },
                                        onClick = {
                                            showMenu = false
                                            onSelectRoute(AppRoute.ADMIN)
                                        },
                                        modifier = Modifier.testTag("topbar_admin_button")
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text("Pengaturan")
                                            Text(
                                                text = "Tema, ukuran teks, & pembaruan",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        onSelectRoute(AppRoute.SETTINGS)
                                    },
                                    modifier = Modifier.testTag("topbar_settings_menu_item")
                                )
                                DropdownMenuItem(
                                    text = { Text("Keluar Akun") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        onSignOut()
                                    },
                                    modifier = Modifier.testTag("topbar_logout_button")
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { onSelectRoute(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            if (useRail) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { onSelectRoute(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        if (currentRoute.isPrimaryTab) {
                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 1,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("main_tabs_pager")
                            ) { page ->
                                content(Modifier.fillMaxSize(), primaryTabs[page])
                            }
                        } else {
                            Crossfade(targetState = currentRoute, label = "secondary_route_fade") { route ->
                                content(Modifier.fillMaxSize(), route)
                            }
                        }
                    }
                }
            } else {
                if (currentRoute.isPrimaryTab) {
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .testTag("main_tabs_pager")
                    ) { page ->
                        content(Modifier.fillMaxSize(), primaryTabs[page])
                    }
                } else {
                    Crossfade(
                        targetState = currentRoute,
                        label = "secondary_route_fade",
                        modifier = Modifier.padding(innerPadding)
                    ) { route ->
                        content(Modifier.fillMaxSize(), route)
                    }
                }
            }
        }
    }
}
