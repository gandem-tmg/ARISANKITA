package com.example.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SystemUpdate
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.FontScaleMode
import com.example.data.ThemeMode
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
    CHAT("Chat", Icons.Filled.Forum, Icons.Outlined.Forum, true),
    MEMBERS("Anggota", Icons.Outlined.Groups, Icons.Outlined.Groups, false),
    ADMIN("Pengurus", Icons.Outlined.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, false),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppShell(
    currentRoute: AppRoute,
    workspaceName: String,
    workspaceIconUrl: String,
    isOwner: Boolean,
    isOnline: Boolean,
    themeMode: ThemeMode,
    fontScaleMode: FontScaleMode = FontScaleMode.STANDARD,
    userDisplayName: String,
    userPhotoUrl: String,
    googlePhotoUrl: String,
    unreadNotificationCount: Int = 0,
    snackbarHostState: SnackbarHostState,
    onSelectRoute: (AppRoute) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectFontScaleMode: (FontScaleMode) -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenProfile: () -> Unit,
    onCheckUpdate: () -> Unit = {},
    onSignOut: () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    // Handle Android back button for secondary & non-home routes
    BackHandler(enabled = currentRoute != AppRoute.HOME) {
        onSelectRoute(AppRoute.HOME)
    }

    val primaryTabs = AppRoute.entries.filter { it.isPrimaryTab }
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
                        Text(
                            text = if (currentRoute == AppRoute.HOME) workspaceName else currentRoute.label,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
                                Icon(Icons.Outlined.MoreVert, contentDescription = "Menu lainnya & tema")
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false }
                            ) {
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
                                        onOpenNotifications()
                                    },
                                    modifier = Modifier.testTag("topbar_notifications_menu_item")
                                )
                                HorizontalDivider()
                                ThemeMode.entries.forEach { mode ->
                                    val icon = when (mode) {
                                        ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
                                        ThemeMode.LIGHT -> Icons.Outlined.LightMode
                                        ThemeMode.DARK -> Icons.Outlined.DarkMode
                                    }
                                    DropdownMenuItem(
                                        text = { Text(mode.label) },
                                        leadingIcon = { Icon(icon, contentDescription = null) },
                                        trailingIcon = {
                                            if (themeMode == mode) {
                                                Icon(
                                                    Icons.Outlined.Check,
                                                    contentDescription = "Aktif",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        },
                                        onClick = {
                                            onSelectThemeMode(mode)
                                            showMenu = false
                                        },
                                        modifier = Modifier.testTag("theme_option_${mode.storageKey}")
                                    )
                                }
                                HorizontalDivider()
                                FontScaleMode.entries.forEach { scaleMode ->
                                    DropdownMenuItem(
                                        text = { Text(scaleMode.label) },
                                        leadingIcon = {
                                            Icon(Icons.Outlined.FormatSize, contentDescription = null)
                                        },
                                        trailingIcon = {
                                            if (fontScaleMode == scaleMode) {
                                                Icon(
                                                    Icons.Outlined.Check,
                                                    contentDescription = "Aktif",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        },
                                        onClick = {
                                            onSelectFontScaleMode(scaleMode)
                                            showMenu = false
                                        },
                                        modifier = Modifier.testTag("font_scale_option_${scaleMode.storageKey}")
                                    )
                                }
                                HorizontalDivider()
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
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text("Cek Pembaruan")
                                            Text(
                                                text = "Versi ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    leadingIcon = { Icon(Icons.Outlined.SystemUpdate, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        onCheckUpdate()
                                    },
                                    modifier = Modifier.testTag("topbar_check_update_menu_item")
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
                        Crossfade(targetState = currentRoute, label = "route_fade") {
                            content(Modifier.fillMaxSize())
                        }
                    }
                }
            } else {
                Crossfade(
                    targetState = currentRoute,
                    label = "route_fade",
                    modifier = Modifier.padding(innerPadding)
                ) {
                    content(Modifier.fillMaxSize())
                }
            }
        }
    }
}
