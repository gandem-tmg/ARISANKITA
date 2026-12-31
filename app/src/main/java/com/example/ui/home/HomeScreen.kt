package com.example.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Announcement
import com.example.data.ArisanMember
import com.example.data.CustomMenu
import com.example.data.DrawRecord
import com.example.data.DuesCategory
import com.example.data.FinanceTransaction
import com.example.data.Workspace
import com.example.ui.components.GroupIcon
import com.example.ui.components.GroupQrDialog
import com.example.ui.components.MeetingInvitationDialog
import com.example.ui.components.MeetingScheduleConfig
import com.example.ui.components.MeetingScheduleEditor
import com.example.ui.components.RoleBadge
import com.example.ui.components.daysUntilMeetingLabel
import com.example.ui.components.formatMeetingDate
import com.example.ui.components.AnimatedCountText
import com.example.ui.components.AnimatedRupiahText
import com.example.ui.components.frequencyShortBadge
import com.example.ui.components.scrollReveal
import com.example.ui.components.toMeetingConfig
import com.example.ui.theme.JetBrainsMono

@Composable
fun HomeScreen(
    workspace: Workspace,
    currentUserId: String,
    isOwner: Boolean,
    members: List<ArisanMember>,
    categories: List<DuesCategory>,
    transactions: List<FinanceTransaction>,
    draws: List<DrawRecord>,
    announcements: List<Announcement>,
    customMenus: List<CustomMenu>,
    pendingJoinCount: Int,
    onNavigateDraw: () -> Unit,
    onNavigateFinance: () -> Unit,
    onNavigateMembers: () -> Unit,
    onNavigateChat: () -> Unit,
    onNavigateCommunity: () -> Unit,
    onNavigateAdmin: () -> Unit,
    onOpenClaimMembers: () -> Unit,
    onUpdateMeetingSchedule: (MeetingScheduleConfig, location: String) -> Unit,
) {
    val myLinkedMembers = remember(members, currentUserId) {
        members.filter { it.linkedUid == currentUserId }
    }
    val totalIncome = remember(transactions) {
        transactions.filter { it.txType == "pemasukan" }.sumOf { it.amount }
    }
    val totalExpense = remember(transactions) {
        transactions.filter { it.txType == "pengeluaran" }.sumOf { it.amount }
    }
    val netBalance = totalIncome - totalExpense
    val eligibleCount = remember(members) { members.count { it.joinArisan && !it.wonCurrentCycle } }
    val latestAnnouncement = announcements.firstOrNull()
    val latestDraw = draws.firstOrNull()
    var selectedMenu by remember { mutableStateOf<CustomMenu?>(null) }
    var showEditSchedule by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }
    var showInviteDialog by remember { mutableStateOf(false) }

    val bannerPreview = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_home_banner)
    } else null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Balance & Meeting Card
        item {
            Surface(
                shape = RoundedCornerShape(26.dp),
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth().scrollReveal(index = 0)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = R.drawable.img_home_banner,
                        contentDescription = null,
                        placeholder = bannerPreview,
                        error = bannerPreview,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(Color(0x66042E21))
                    )
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GroupIcon(
                                    iconUrl = workspace.iconUrl,
                                    groupName = workspace.name,
                                    sizeDp = 42,
                                    borderColor = Color.White.copy(alpha = 0.85f),
                                    showBorder = true
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = workspace.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Kode Grup: ${workspace.inviteCode} • Putaran #${workspace.currentRound}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showQrDialog = true },
                                modifier = Modifier.testTag("home_qr_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.QrCode2,
                                    contentDescription = "Tampilkan QR grup",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            RoleBadge(isOwner = isOwner)
                        }

                        Spacer(Modifier.height(18.dp))

                        Text(
                            text = "Total Saldo Kas Transparan",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                        Spacer(Modifier.height(4.dp))
                        AnimatedRupiahText(
                            amount = netBalance,
                            style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMono),
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HeroMiniStatAnimated(
                                label = "Anggota",
                                count = members.size,
                                suffix = " org",
                                modifier = Modifier.weight(1f)
                            )
                            HeroMiniStatAnimated(
                                label = "Belum Dapat",
                                count = eligibleCount,
                                suffix = " org",
                                modifier = Modifier.weight(1f)
                            )
                            HeroMiniStatRupiah(
                                label = "Iuran Arisan",
                                amount = workspace.arisanAmount,
                                modifier = Modifier.weight(1.35f)
                            )
                        }
                    }
                }
            }
        }

        // Next Meeting Banner
        item {
            val freqBadge = frequencyShortBadge(
                workspace.meetingFrequency,
                workspace.meetingInterval,
                workspace.meetingIntervalUnit
            )
            val countdown = daysUntilMeetingLabel(workspace.nextMeetingDateMillis)
            val hasDate = workspace.nextMeetingDateMillis > 0L

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp),
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .scrollReveal(index = 1)
                    .clip(RoundedCornerShape(20.dp))
                    .then(if (isOwner) Modifier.clickable { showEditSchedule = true } else Modifier)
                    .testTag("home_next_meeting_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Pertemuan Selanjutnya",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = freqBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (hasDate) {
                                    buildString {
                                        append(formatMeetingDate(workspace.nextMeetingDateMillis))
                                        if (workspace.nextMeetingTime.isNotBlank()) {
                                            append(" • ${workspace.nextMeetingTime}")
                                        }
                                    }
                                } else workspace.meetingSchedule,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (hasDate && workspace.meetingSchedule.isNotBlank()) {
                                Text(
                                    text = "Jadwal rutin: ${workspace.meetingSchedule}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (isOwner) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Edit,
                                        contentDescription = "Ubah jadwal",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        "Ubah",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = workspace.meetingLocation,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (countdown != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = countdown,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    if (workspace.nextMeetingHost.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Outlined.PersonOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Tuan rumah / PIC: ${workspace.nextMeetingHost}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (workspace.nextMeetingNotes.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Notes,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = workspace.nextMeetingNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    androidx.compose.material3.OutlinedButton(
                        onClick = { showInviteDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("home_share_invitation_button")
                    ) {
                        Icon(
                            Icons.Outlined.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Bagikan Undangan ke WhatsApp")
                    }
                }
            }
        }

        // Prompt for group members who have not yet chosen an arisan name set by pengurus
        if (!isOwner && myLinkedMembers.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .scrollReveal(index = 2)
                        .testTag("home_claim_name_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Groups,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Anda Masuk sebagai Anggota Grup",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text(
                            text = if (members.isNotEmpty()) {
                                "Jika ingin ikut arisan, tetapkan nama Anda dari daftar yang sudah diatur oleh pengurus."
                            } else {
                                "Daftar peserta arisan belum dibuat pengurus. Anda tetap bisa memantau jadwal, pengumuman, keuangan, dan chat pengurus."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.9f)
                        )
                        if (members.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onOpenClaimMembers,
                                    modifier = Modifier.testTag("home_claim_name_button")
                                ) {
                                    Text("Tetapkan Nama Saya")
                                }
                                TextButton(onClick = onNavigateMembers) {
                                    Text("Lihat Daftar")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Urgent Announcement Preview
        if (latestAnnouncement != null) {
            item {
                val isUrgent = latestAnnouncement.priority == "penting"
                Surface(
                    color = if (isUrgent) MaterialTheme.colorScheme.tertiaryContainer
                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .scrollReveal(index = 2)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onNavigateCommunity() }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Campaign,
                            contentDescription = "Pengumuman",
                            tint = if (isUrgent) MaterialTheme.colorScheme.onTertiaryContainer
                            else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isUrgent) "PENGUMUMAN PENTING" else "INFO TERBARU",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isUrgent) MaterialTheme.colorScheme.onTertiaryContainer
                                else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = latestAnnouncement.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = latestAnnouncement.body,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Quick Actions Grid
        item {
            Column(modifier = Modifier.scrollReveal(index = 3)) {
                Text(
                    text = "Menu Utama",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionTile(
                        icon = Icons.Outlined.Casino,
                        title = "Kocokan Undian",
                        subtitle = "$eligibleCount siap dikocok",
                        onClick = onNavigateDraw,
                        modifier = Modifier.weight(1f).testTag("home_draw_card")
                    )
                    QuickActionTile(
                        icon = Icons.Outlined.AccountBalanceWallet,
                        title = "Iuran & Laporan",
                        subtitle = "Arisan, Iuran, Laporan",
                        onClick = onNavigateFinance,
                        modifier = Modifier.weight(1f).testTag("home_finance_card")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionTile(
                        icon = Icons.Outlined.Groups,
                        title = "Daftar Anggota",
                        subtitle = "${members.size} anggota aktif",
                        onClick = onNavigateMembers,
                        modifier = Modifier.weight(1f).testTag("home_members_card")
                    )
                    QuickActionTile(
                        icon = Icons.Outlined.Forum,
                        title = "Chat Pengurus",
                        subtitle = if (isOwner) "Balas pesan anggota" else "Tanya pengurus",
                        onClick = onNavigateChat,
                        modifier = Modifier.weight(1f).testTag("home_chat_card")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionTile(
                        icon = Icons.Outlined.Campaign,
                        title = "Pengumuman",
                        subtitle = "${announcements.size} info terbaru",
                        onClick = onNavigateCommunity,
                        modifier = Modifier.weight(1f)
                    )
                    if (isOwner) {
                        QuickActionTile(
                            icon = Icons.Outlined.AdminPanelSettings,
                            title = "Panel Pengurus",
                            subtitle = if (pendingJoinCount > 0) "$pendingJoinCount permintaan baru" else "Kelola grup & menu",
                            highlight = pendingJoinCount > 0,
                            onClick = onNavigateAdmin,
                            modifier = Modifier.weight(1f).testTag("home_admin_card")
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
            }
        }

        // Latest Winner Highlight
        if (latestDraw != null) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth().scrollReveal(index = 4)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.Casino,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pemenang Terakhir • Putaran #${latestDraw.roundNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = latestDraw.winnerName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        AnimatedRupiahText(
                            amount = latestDraw.prizeAmount,
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Dynamic Custom Menus added by Pengurus
        if (customMenus.isNotEmpty()) {
            item {
                Text(
                    text = "Informasi Tambahan Pengurus",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            itemsIndexed(customMenus, key = { _, menu -> menu.id }) { idx, menu ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .scrollReveal(index = idx)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { selectedMenu = menu }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = customMenuIcon(menu.iconKey),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(menu.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                menu.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    selectedMenu?.let { menu ->
        AlertDialog(
            onDismissRequest = { selectedMenu = null },
            icon = { Icon(customMenuIcon(menu.iconKey), contentDescription = null) },
            title = { Text(menu.title) },
            text = { Text(menu.content) },
            confirmButton = {
                TextButton(onClick = { selectedMenu = null }) {
                    Text("Tutup")
                }
            }
        )
    }

    if (showEditSchedule) {
        var config by remember(workspace) { mutableStateOf(workspace.toMeetingConfig()) }
        var location by remember(workspace) { mutableStateOf(workspace.meetingLocation) }
        AlertDialog(
            onDismissRequest = { showEditSchedule = false },
            title = { Text("Atur Jadwal & Pertemuan") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MeetingScheduleEditor(
                        config = config,
                        onConfigChange = { config = it }
                    )
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it.take(160) },
                        label = { Text("Lokasi Pertemuan") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateMeetingSchedule(config, location)
                        showEditSchedule = false
                    },
                    enabled = config.scheduleLabel.isNotBlank() && location.isNotBlank()
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showEditSchedule = false }) { Text("Batal") }
            }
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
}

@Composable
private fun HeroMiniStatAnimated(
    label: String,
    count: Int,
    suffix: String = "",
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1
            )
            AnimatedCountText(
                count = count,
                suffix = suffix,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HeroMiniStatRupiah(
    label: String,
    amount: Long,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1
            )
            AnimatedRupiahText(
                amount = amount,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    highlight: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (highlight) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 1.dp,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (highlight) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (highlight) Color.White else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

fun customMenuIcon(key: String): ImageVector = when (key) {
    "rule" -> Icons.Outlined.Gavel
    "event" -> Icons.Outlined.Event
    "finance" -> Icons.Outlined.AccountBalanceWallet
    "announcement" -> Icons.Outlined.Campaign
    "photo" -> Icons.Outlined.PhotoLibrary
    else -> Icons.Outlined.Info
}
