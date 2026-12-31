package com.example.ui.admin

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ArisanMember
import com.example.data.CustomMenu
import com.example.data.DrawRecord
import com.example.data.DuesCategory
import com.example.data.FcmTopicHelper
import com.example.data.FinanceTransaction
import com.example.data.JoinRequest
import com.example.data.LocalNotificationHelper
import com.example.data.Workspace
import com.example.data.isTreasurerTotalMode
import com.example.ui.components.AnimatedCountText
import com.example.ui.components.AnimatedRupiahText
import com.example.ui.components.CommitteeRoleEditor
import com.example.ui.components.GroupIcon
import com.example.ui.components.GroupIconPickerSection
import com.example.ui.components.GroupQrDialog
import com.example.ui.components.savePickedGroupIconToInternalStorage
import com.example.ui.components.MeetingInvitationDialog
import com.example.ui.components.MeetingScheduleConfig
import com.example.ui.components.MeetingScheduleEditor
import com.example.ui.components.formatMeetingDate
import com.example.ui.components.formatRupiah
import com.example.ui.components.frequencyDisplayLabel
import com.example.ui.components.scrollReveal
import com.example.ui.components.toMeetingConfig
import com.example.ui.components.treasurerCategoryNames
import com.example.ui.onboarding.DeleteWorkspaceConfirmDialog
import com.example.ui.theme.JetBrainsMono

@Composable
fun AdminDashboardScreen(
    workspace: Workspace,
    ownedWorkspaces: List<Workspace> = listOf(workspace),
    isBusy: Boolean = false,
    members: List<ArisanMember>,
    categories: List<DuesCategory>,
    transactions: List<FinanceTransaction>,
    draws: List<DrawRecord>,
    customMenus: List<CustomMenu>,
    joinRequests: List<JoinRequest>,
    onUpdateSettings: (name: String, desc: String, scheduleConfig: MeetingScheduleConfig, location: String, amount: Long, iconUrl: String?) -> Unit,
    onAdvanceNextMeeting: () -> Unit,
    onUpdateMemberSettings: (
        member: ArisanMember,
        joinArisan: Boolean,
        role: String,
        committeeRole: String,
        treasurerCategoryIds: List<String>,
    ) -> Unit,
    onAddCategory: (name: String, amount: Long, customAmount: Boolean, mandatory: Boolean, type: String, desc: String, entryMode: String) -> Unit,
    onDeleteCategory: (DuesCategory) -> Unit,
    onAddCustomMenu: (title: String, subtitle: String, content: String, iconKey: String, menuType: String) -> Unit,
    onDeleteCustomMenu: (CustomMenu) -> Unit,
    onBroadcastAnnouncement: (title: String, body: String, priority: String) -> Unit,
    onApproveRequest: (JoinRequest) -> Unit,
    onRejectRequest: (JoinRequest) -> Unit,
    onSelectWorkspace: (Workspace) -> Unit = {},
    onDeleteWorkspace: (Workspace) -> Unit = {},
    onOpenGroupList: () -> Unit = {},
    onOpenNewWorkspace: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val balance = remember(transactions) {
        transactions.sumOf { if (it.txType == "pemasukan") it.amount else -it.amount }
    }

    var showEditWorkspace by remember { mutableStateOf(false) }
    var showAddMenu by remember { mutableStateOf(false) }
    var showAddCategory by remember { mutableStateOf(false) }
    var showBroadcast by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }
    var showInviteDialog by remember { mutableStateOf(false) }
    var showCommitteePicker by remember { mutableStateOf(false) }
    var editingCommitteeMember by remember { mutableStateOf<ArisanMember?>(null) }
    var pendingDeleteWorkspace by remember { mutableStateOf<Workspace?>(null) }
    var notifGranted by remember { mutableStateOf(LocalNotificationHelper.canPostNotifications(context)) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGranted = granted
        if (granted) {
            FcmTopicHelper.subscribeToWorkspace(workspace.id)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Dashboard Pengurus / Admin",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Kelola anggota, jenis iuran, menu tambahan, pengaturan grup, dan pengumuman penting.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // KPI row
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.scrollReveal(index = 0)
            ) {
                AdminKpiCard(label = "Saldo Bersih", modifier = Modifier.weight(1.3f)) {
                    AnimatedRupiahText(
                        amount = balance,
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                AdminKpiCard(label = "Anggota", modifier = Modifier.weight(0.85f)) {
                    AnimatedCountText(
                        count = members.size,
                        suffix = " org",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                AdminKpiCard(label = "Menu", modifier = Modifier.weight(0.75f)) {
                    AnimatedCountText(
                        count = customMenus.size,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        // Invite code & group settings card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth().scrollReveal(index = 1)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GroupIcon(
                            iconUrl = workspace.iconUrl,
                            groupName = workspace.name,
                            sizeDp = 46,
                            showBorder = true
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(workspace.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (workspace.description.isNotBlank()) {
                                Text(
                                    workspace.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                    val freqText = frequencyDisplayLabel(
                        workspace.meetingFrequency,
                        workspace.meetingInterval,
                        workspace.meetingIntervalUnit
                    )
                    val nextDateText = if (workspace.nextMeetingDateMillis > 0L) {
                        formatMeetingDate(workspace.nextMeetingDateMillis) +
                            if (workspace.nextMeetingTime.isNotBlank()) " • ${workspace.nextMeetingTime}" else ""
                    } else "Belum dipilih"
                    Text(
                        buildString {
                            appendLine("Kode Undangan: ${workspace.inviteCode}")
                            appendLine("Frekuensi: $freqText")
                            appendLine("Jadwal Rutin: ${workspace.meetingSchedule}")
                            appendLine("Pertemuan Berikutnya: $nextDateText")
                            if (workspace.nextMeetingHost.isNotBlank()) appendLine("Tuan Rumah / PIC: ${workspace.nextMeetingHost}")
                            if (workspace.nextMeetingNotes.isNotBlank()) appendLine("Agenda: ${workspace.nextMeetingNotes}")
                            append("Lokasi: ${workspace.meetingLocation}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showEditWorkspace = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ubah Grup")
                        }
                        OutlinedButton(
                            onClick = onAdvanceNextMeeting,
                            modifier = Modifier.weight(1f).testTag("admin_advance_meeting_button")
                        ) {
                            Icon(Icons.Outlined.EventRepeat, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Majukan Jadwal")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { showQrDialog = true },
                            modifier = Modifier.weight(1f).testTag("admin_qr_button")
                        ) {
                            Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("QR Grup")
                        }
                        Button(
                            onClick = { showBroadcast = true },
                            modifier = Modifier.weight(1f).testTag("admin_broadcast_button")
                        ) {
                            Icon(Icons.Outlined.Campaign, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pengumuman")
                        }
                    }
                    Button(
                        onClick = { showInviteDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("admin_share_invitation_button")
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Undang Pertemuan ke WhatsApp")
                    }
                    OutlinedButton(
                        onClick = {
                            val text = buildString {
                                appendLine("Yuk bergabung ke grup arisan \"${workspace.name}\" di aplikasi ArisanKita!")
                                appendLine("Kode Undangan: ${workspace.inviteCode}")
                                appendLine("Frekuensi: $freqText")
                                appendLine("Jadwal: ${workspace.meetingSchedule} di ${workspace.meetingLocation}")
                                if (workspace.nextMeetingDateMillis > 0L) {
                                    append("Pertemuan Selanjutnya: $nextDateText")
                                }
                            }
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            context.startActivity(Intent.createChooser(intent, "Bagikan Kode Grup"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Bagikan Kode Undangan")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onOpenGroupList,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("admin_open_group_list_button")
                        ) {
                            Icon(Icons.Outlined.Groups, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Daftar Grup (${ownedWorkspaces.size})", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenNewWorkspace,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("admin_new_workspace_button")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Buat / Gabung", maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = { pendingDeleteWorkspace = workspace },
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("admin_delete_current_workspace_button")
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Hapus Grup Ini")
                    }
                }
            }
        }

        // Daftar Grup yang Dibuat Pembuat (jika lebih dari satu)
        if (ownedWorkspaces.size > 1) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth().scrollReveal(index = 1)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Grup yang Anda Buat (${ownedWorkspaces.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Ketuk grup untuk berpindah pengelolaan, atau ketuk ikon hapus untuk menghapus grup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ownedWorkspaces.forEach { owned ->
                            val isActive = owned.id == workspace.id
                            Surface(
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isActive && !isBusy) {
                                        onSelectWorkspace(owned)
                                    }
                                    .testTag("admin_owned_group_${owned.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    GroupIcon(
                                        iconUrl = owned.iconUrl,
                                        groupName = owned.name,
                                        sizeDp = 36,
                                        showBorder = true
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = owned.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isActive) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                        Text(
                                            text = if (isActive) {
                                                "Aktif • Kode ${owned.inviteCode}"
                                            } else {
                                                "Kode ${owned.inviteCode} • Putaran #${owned.currentRound}"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isActive) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                    IconButton(
                                        onClick = { pendingDeleteWorkspace = owned },
                                        enabled = !isBusy,
                                        modifier = Modifier.testTag("admin_delete_owned_${owned.id}")
                                    ) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = "Hapus grup ${owned.name}",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Struktur Pengurus (Ketua, Sekretaris, 1+ Bendahara per jenis iuran)
        item {
            val ketuaList = remember(members) { members.filter { it.committeeRole == "ketua" } }
            val sekretarisList = remember(members) { members.filter { it.committeeRole == "sekretaris" } }
            val bendaharaList = remember(members) { members.filter { it.committeeRole == "bendahara" } }
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth().scrollReveal(index = 2)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Struktur Pengurus",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(
                            onClick = { showCommitteePicker = true },
                            enabled = members.isNotEmpty(),
                            modifier = Modifier.testTag("admin_manage_committee_button")
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Atur")
                        }
                    }
                    Text(
                        text = "Ketua: " + if (ketuaList.isNotEmpty()) ketuaList.joinToString(", ") { it.name } else "Belum ditentukan",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Sekretaris: " + if (sekretarisList.isNotEmpty()) sekretarisList.joinToString(", ") { it.name } else "Belum ditentukan",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Bendahara (${bendaharaList.size} orang):",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (bendaharaList.isEmpty()) {
                        Text(
                            text = "• Belum ditentukan (bisa 1 orang bendahara atau lebih sesuai jenis iuran)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        bendaharaList.forEach { b ->
                            val cats = treasurerCategoryNames(b, categories)
                            val catLabel = if (cats.isNotEmpty()) cats.joinToString(", ") else "Belum pilih jenis iuran"
                            Text(
                                text = "• ${b.name} ($catLabel)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }

        // Join Requests
        if (joinRequests.isNotEmpty()) {
            item {
                Text(
                    "Permintaan Bergabung (${joinRequests.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            itemsIndexed(joinRequests, key = { _, req -> req.id }) { idx, req ->
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().scrollReveal(index = idx)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(req.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            if (req.note.isNotBlank()) Text(req.note, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { onApproveRequest(req) }) {
                            Icon(Icons.Outlined.Check, contentDescription = "Setujui", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { onRejectRequest(req) }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Tolak", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Manage Dues Categories
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Jenis Iuran (${categories.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = { showAddCategory = true },
                    modifier = Modifier.testTag("admin_add_category_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Tambah")
                }
            }
        }
        itemsIndexed(categories, key = { _, cat -> cat.id }) { idx, cat ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth().scrollReveal(index = idx)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cat.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "${
                                when {
                                    cat.isTreasurerTotalMode() -> "Input bendahara"
                                    cat.customAmount -> "Nominal custom"
                                    else -> formatRupiah(cat.defaultAmount)
                                }
                            } • ${if (cat.mandatory) "Wajib" else "Sukarela"} • ${cat.categoryType.uppercase()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDeleteCategory(cat) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus kategori")
                    }
                }
            }
        }

        // Manage Custom Menus
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Menu Kustom Pengurus (${customMenus.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = { showAddMenu = true },
                    modifier = Modifier.testTag("admin_add_menu_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Tambah Menu")
                }
            }
        }
        itemsIndexed(customMenus, key = { _, menu -> menu.id }) { idx, menu ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth().scrollReveal(index = idx)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Outlined.Extension, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(menu.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(menu.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onDeleteCustomMenu(menu) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus menu")
                    }
                }
            }
        }

        // Notification permission prompt card (shown only when permission is not yet active)
        if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().scrollReveal(index = 2)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Izin Notifikasi Belum Aktif",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Aktifkan agar pengumuman dan aktivitas grup langsung masuk ke perangkat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.testTag("enable_notif_permission_button")
                        ) {
                            Text("Aktifkan", maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    if (showCommitteePicker) {
        AlertDialog(
            onDismissRequest = { showCommitteePicker = false },
            title = { Text("Pilih Anggota untuk Diatur") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Pilih anggota yang ingin ditetapkan sebagai Ketua, Sekretaris, atau Bendahara (bisa lebih dari satu bendahara).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    members.forEach { member ->
                        OutlinedButton(
                            onClick = {
                                showCommitteePicker = false
                                editingCommitteeMember = member
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = buildString {
                                    append(member.name)
                                    val roleText = when (member.committeeRole) {
                                        "ketua" -> " • Ketua"
                                        "sekretaris" -> " • Sekretaris"
                                        "bendahara" -> " • Bendahara"
                                        else -> ""
                                    }
                                    append(roleText)
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCommitteePicker = false }) { Text("Tutup") }
            }
        )
    }

    editingCommitteeMember?.let { member ->
        var role by remember(member.id, member.role) { mutableStateOf(member.role) }
        var committeeRole by remember(member.id, member.committeeRole) { mutableStateOf(member.committeeRole) }
        var treasurerCatIds by remember(member.id, member.treasurerCategoryIds) {
            mutableStateOf(member.treasurerCategoryIds)
        }
        AlertDialog(
            onDismissRequest = { editingCommitteeMember = null },
            title = { Text("Jabatan • ${member.name}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CommitteeRoleEditor(
                        committeeRole = committeeRole,
                        selectedCategoryIds = treasurerCatIds,
                        categories = categories,
                        onRoleChange = { baseRole, cRole ->
                            role = baseRole
                            committeeRole = cRole
                            if (cRole != "bendahara") treasurerCatIds = emptyList()
                        },
                        onSelectedCategoriesChange = { treasurerCatIds = it }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateMemberSettings(
                            member,
                            member.joinArisan,
                            role,
                            committeeRole,
                            treasurerCatIds,
                        )
                        editingCommitteeMember = null
                    },
                    modifier = Modifier.testTag("admin_save_committee_button")
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { editingCommitteeMember = null }) { Text("Batal") }
            }
        )
    }

    if (showEditWorkspace) {
        var name by remember(workspace) { mutableStateOf(workspace.name) }
        var desc by remember(workspace) { mutableStateOf(workspace.description) }
        var scheduleConfig by remember(workspace) { mutableStateOf(workspace.toMeetingConfig()) }
        var location by remember(workspace) { mutableStateOf(workspace.meetingLocation) }
        var amtText by remember(workspace) { mutableStateOf(workspace.arisanAmount.toString()) }
        var iconUrl by remember(workspace) { mutableStateOf(workspace.iconUrl) }
        var pendingIconUri by remember { mutableStateOf<Uri?>(null) }
        var savingIcon by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!savingIcon) showEditWorkspace = false },
            title = { Text("Ubah Grup & Jadwal") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GroupIconPickerSection(
                        currentIconUrl = iconUrl,
                        pendingUri = pendingIconUri,
                        groupName = name,
                        enabled = !savingIcon,
                        onPickUri = { pendingIconUri = it },
                        onResetDefault = {
                            pendingIconUri = null
                            iconUrl = ""
                        }
                    )
                    OutlinedTextField(value = name, onValueChange = { name = it.take(100) }, label = { Text("Nama Grup") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it.take(280) }, label = { Text("Deskripsi") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = location, onValueChange = { location = it.take(160) }, label = { Text("Lokasi Pertemuan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = amtText,
                        onValueChange = { amtText = it.filter(Char::isDigit).take(9) },
                        label = { Text("Nominal Iuran Arisan (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    MeetingScheduleEditor(
                        config = scheduleConfig,
                        onConfigChange = { scheduleConfig = it }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val picked = pendingIconUri
                        val targetAmount = amtText.toLongOrNull() ?: workspace.arisanAmount
                        if (picked != null) {
                            savingIcon = true
                            scope.launch {
                                val savedPath = savePickedGroupIconToInternalStorage(context, workspace.id, picked)
                                savingIcon = false
                                onUpdateSettings(
                                    name,
                                    desc,
                                    scheduleConfig,
                                    location,
                                    targetAmount,
                                    savedPath ?: iconUrl
                                )
                                showEditWorkspace = false
                            }
                        } else {
                            onUpdateSettings(name, desc, scheduleConfig, location, targetAmount, iconUrl)
                            showEditWorkspace = false
                        }
                    },
                    enabled = !savingIcon && name.trim().length >= 2 && scheduleConfig.scheduleLabel.isNotBlank() && location.isNotBlank()
                ) { Text(if (savingIcon) "Menyimpan..." else "Simpan") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showEditWorkspace = false },
                    enabled = !savingIcon
                ) { Text("Batal") }
            }
        )
    }

    if (showAddCategory) {
        var name by remember { mutableStateOf("") }
        var entryMode by remember { mutableStateOf("per_member") }
        var isCustomAmount by remember { mutableStateOf(false) }
        var amtText by remember { mutableStateOf("25000") }
        var mandatory by remember { mutableStateOf(true) }
        var type by remember { mutableStateOf("sosial") }
        var desc by remember { mutableStateOf("") }
        val isTreasurerTotal = entryMode == "treasurer_total"
        AlertDialog(
            onDismissRequest = { showAddCategory = false },
            title = { Text("Tambah Jenis Iuran") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, label = { Text("Nama Iuran") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !isTreasurerTotal && !isCustomAmount,
                            onClick = {
                                entryMode = "per_member"
                                isCustomAmount = false
                            },
                            label = { Text("Nominal Tetap") }
                        )
                        FilterChip(
                            selected = !isTreasurerTotal && isCustomAmount,
                            onClick = {
                                entryMode = "per_member"
                                isCustomAmount = true
                            },
                            label = { Text("Custom / Berbeda") }
                        )
                        FilterChip(
                            selected = isTreasurerTotal,
                            onClick = {
                                entryMode = "treasurer_total"
                                isCustomAmount = true
                                mandatory = false
                                if (type == "arisan") type = "kas"
                            },
                            label = { Text("Input Bendahara") }
                        )
                    }
                    when {
                        isTreasurerTotal -> {
                            Text(
                                text = "Bukan per anggota: bendahara/pengurus langsung menginput total nominal yang terkumpul dan otomatis masuk ke Laporan Keuangan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        !isCustomAmount -> {
                            OutlinedTextField(
                                value = amtText,
                                onValueChange = { amtText = it.filter(Char::isDigit).take(9) },
                                label = { Text("Nominal Default (Rp)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        else -> {
                            Text(
                                text = "Nominal diisi manual untuk setiap anggota saat pencatatan pembayaran.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    val typeOptions = if (isTreasurerTotal) {
                        listOf("sosial" to "Sosial", "kas" to "Kas", "lainnya" to "Lainnya")
                    } else {
                        listOf("arisan" to "Arisan", "sosial" to "Sosial", "kas" to "Kas", "lainnya" to "Lainnya")
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        typeOptions.forEach { (k, label) ->
                            FilterChip(selected = type == k, onClick = { type = k }, label = { Text(label) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Iuran Wajib?", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = mandatory, onCheckedChange = { mandatory = it })
                    }
                    OutlinedTextField(value = desc, onValueChange = { desc = it.take(180) }, label = { Text("Keterangan (opsional)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val effectiveType = if (isTreasurerTotal && type == "arisan") "kas" else type
                        onAddCategory(
                            name,
                            if (isTreasurerTotal || isCustomAmount) 0L else (amtText.toLongOrNull() ?: 0L),
                            isTreasurerTotal || isCustomAmount,
                            mandatory,
                            effectiveType,
                            desc,
                            entryMode
                        )
                        showAddCategory = false
                    },
                    enabled = name.isNotBlank()
                ) { Text("Tambah") }
            },
            dismissButton = { TextButton(onClick = { showAddCategory = false }) { Text("Batal") } }
        )
    }

    if (showAddMenu) {
        var title by remember { mutableStateOf("") }
        var subtitle by remember { mutableStateOf("") }
        var content by remember { mutableStateOf("") }
        var menuType by remember { mutableStateOf("info") }
        var iconKey by remember { mutableStateOf("info") }
        AlertDialog(
            onDismissRequest = { showAddMenu = false },
            title = { Text("Tambah Menu Baru Pengurus") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it.take(60) }, label = { Text("Judul Menu (mis. Jadwal Tuan Rumah)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = subtitle, onValueChange = { subtitle = it.take(140) }, label = { Text("Subjudul Singkat") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("info" to "Info", "jadwal" to "Jadwal", "aturan" to "Aturan", "keuangan" to "Keuangan", "kegiatan" to "Kegiatan").forEach { (k, label) ->
                            FilterChip(
                                selected = menuType == k,
                                onClick = {
                                    menuType = k
                                    iconKey = when (k) {
                                        "jadwal" -> "event"
                                        "aturan" -> "rule"
                                        "keuangan" -> "finance"
                                        "kegiatan" -> "announcement"
                                        else -> "info"
                                    }
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                    OutlinedTextField(value = content, onValueChange = { content = it.take(1500) }, label = { Text("Isi Informasi Lengkap") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddCustomMenu(title, subtitle, content, iconKey, menuType)
                        showAddMenu = false
                    },
                    enabled = title.isNotBlank() && subtitle.isNotBlank() && content.isNotBlank()
                ) { Text("Tambah Menu") }
            },
            dismissButton = { TextButton(onClick = { showAddMenu = false }) { Text("Batal") } }
        )
    }

    if (showBroadcast) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBroadcast = false },
            title = { Text("Kirim Pengumuman Penting") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it.take(120) }, label = { Text("Judul") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = body, onValueChange = { body = it.take(1000) }, label = { Text("Pesan untuk seluruh anggota") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onBroadcastAnnouncement(title, body, "penting")
                        LocalNotificationHelper.showAnnouncementNotification(context, title, body)
                        showBroadcast = false
                    },
                    enabled = title.isNotBlank() && body.isNotBlank()
                ) { Text("Kirim Sekarang") }
            },
            dismissButton = { TextButton(onClick = { showBroadcast = false }) { Text("Batal") } }
        )
    }

    if (showQrDialog) {
        GroupQrDialog(
            workspace = workspace,
            onDismiss = { showQrDialog = false }
        )
    }

    if (showInviteDialog) {
        MeetingInvitationDialog(
            workspace = workspace,
            categories = categories,
            draws = draws,
            onDismiss = { showInviteDialog = false }
        )
    }

    pendingDeleteWorkspace?.let { target ->
        DeleteWorkspaceConfirmDialog(
            workspace = target,
            isBusy = isBusy,
            onConfirm = {
                pendingDeleteWorkspace = null
                onDeleteWorkspace(target)
            },
            onDismiss = { pendingDeleteWorkspace = null }
        )
    }
}

@Composable
private fun AdminKpiCard(
    label: String,
    modifier: Modifier = Modifier,
    valueContent: @Composable () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(2.dp))
            valueContent()
        }
    }
}
