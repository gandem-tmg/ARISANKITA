package com.example.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Workspace
import com.example.ui.components.GroupIcon
import com.example.ui.components.RoleBadge
import com.example.ui.components.formatRupiah
import com.example.ui.components.scrollReveal

@Composable
fun WorkspaceSelectorScreen(
    userName: String,
    currentUserId: String,
    workspaces: List<Workspace>,
    activeWorkspaceId: String?,
    isBusy: Boolean,
    canGoBack: Boolean,
    snackbarHostState: SnackbarHostState,
    onSelectWorkspace: (Workspace) -> Unit,
    onDeleteWorkspace: (Workspace) -> Unit,
    onCreateNewGroup: () -> Unit,
    onJoinGroup: () -> Unit,
    onBack: () -> Unit,
    onSignOut: () -> Unit,
) {
    BackHandler(enabled = canGoBack && !isBusy) {
        onBack()
    }

    val ownedWorkspaces = remember(workspaces, currentUserId) {
        workspaces.filter { it.ownerId == currentUserId }
    }
    val memberWorkspaces = remember(workspaces, currentUserId) {
        workspaces.filter { it.ownerId != currentUserId }
    }
    var pendingDeleteTarget by remember { mutableStateOf<Workspace?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (canGoBack) {
                            IconButton(
                                onClick = onBack,
                                enabled = !isBusy,
                                modifier = Modifier.testTag("selector_back_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = "Kembali"
                                )
                            }
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                shadowElevation = 2.dp,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.logo_arisankita),
                                    contentDescription = "Logo ArisanKita",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize().padding(3.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pilih Grup Arisan",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Halo, ${userName.substringBefore(' ')} • ${ownedWorkspaces.size} grup dikelola",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onSignOut,
                            enabled = !isBusy,
                            modifier = Modifier.testTag("selector_logout_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Outlined.Logout,
                                contentDescription = "Keluar akun"
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onCreateNewGroup,
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("selector_create_group_button")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Buat Grup", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onJoinGroup,
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("selector_join_group_button")
                        ) {
                            Icon(Icons.Outlined.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Gabung Grup", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            if (ownedWorkspaces.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                        Text(
                            text = "Grup yang Anda Buat (${ownedWorkspaces.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Pilih grup untuk mulai mengelola anggota, undian, dan iuran.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                itemsIndexed(ownedWorkspaces, key = { _, ws -> "owned_${ws.id}" }) { idx, ws ->
                    WorkspaceChoiceCard(
                        workspace = ws,
                        isOwner = true,
                        isCurrentlyActive = ws.id == activeWorkspaceId && canGoBack,
                        isBusy = isBusy,
                        index = idx,
                        onOpen = { onSelectWorkspace(ws) },
                        onDelete = { pendingDeleteTarget = ws },
                        modifier = Modifier.widthIn(max = 600.dp)
                    )
                }
            }

            if (memberWorkspaces.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Grup Lain yang Diikuti (${memberWorkspaces.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                itemsIndexed(memberWorkspaces, key = { _, ws -> "member_${ws.id}" }) { idx, ws ->
                    WorkspaceChoiceCard(
                        workspace = ws,
                        isOwner = false,
                        isCurrentlyActive = ws.id == activeWorkspaceId && canGoBack,
                        isBusy = isBusy,
                        index = idx + ownedWorkspaces.size,
                        onOpen = { onSelectWorkspace(ws) },
                        onDelete = null,
                        modifier = Modifier.widthIn(max = 600.dp)
                    )
                }
            }
        }
    }

    pendingDeleteTarget?.let { target ->
        DeleteWorkspaceConfirmDialog(
            workspace = target,
            isBusy = isBusy,
            onConfirm = {
                pendingDeleteTarget = null
                onDeleteWorkspace(target)
            },
            onDismiss = { pendingDeleteTarget = null }
        )
    }
}

@Composable
private fun WorkspaceChoiceCard(
    workspace: Workspace,
    isOwner: Boolean,
    isCurrentlyActive: Boolean,
    isBusy: Boolean,
    index: Int,
    onOpen: () -> Unit,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        tonalElevation = if (isCurrentlyActive) 3.dp else 1.dp,
        border = if (isCurrentlyActive) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else null,
        modifier = modifier
            .fillMaxWidth()
            .scrollReveal(index = index)
            .clickable(enabled = !isBusy, onClick = onOpen)
            .testTag("workspace_card_${workspace.id}")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GroupIcon(
                    iconUrl = workspace.iconUrl,
                    groupName = workspace.name,
                    sizeDp = 48,
                    showBorder = true
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = workspace.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RoleBadge(isOwner = isOwner)
                        if (isCurrentlyActive) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "Sedang Dibuka",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (workspace.description.isNotBlank()) {
                Text(
                    text = workspace.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Kode: ${workspace.inviteCode} • Putaran #${workspace.currentRound}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Iuran Arisan: ${formatRupiah(workspace.arisanAmount)} • ${workspace.memberUids.size} akun terhubung",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Jadwal: ${workspace.meetingSchedule}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpen,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1.4f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("open_workspace_${workspace.id}")
                ) {
                    Icon(Icons.Outlined.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isOwner) "Kelola Grup" else "Masuk Grup",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (onDelete != null) {
                    OutlinedButton(
                        onClick = onDelete,
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(0.95f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("delete_workspace_${workspace.id}")
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Hapus", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
fun DeleteWorkspaceConfirmDialog(
    workspace: Workspace,
    isBusy: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = {
            Text(
                text = "Hapus Grup \"${workspace.name}\"?",
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Tindakan ini akan menghapus permanen grup beserta seluruh data di dalamnya (daftar anggota, iuran, kas transparan, pinjaman, riwayat undian, pengumuman, dan pesan chat).",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Kode grup: ${workspace.inviteCode}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("confirm_delete_workspace_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text("Ya, Hapus Grup")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy
            ) {
                Text("Batal")
            }
        }
    )
}
