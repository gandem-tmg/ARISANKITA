package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AssignmentReturn
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ActivityNotification
import com.example.data.ArisanMember
import com.example.data.DuesCategory
import com.example.data.DuesPayment
import com.example.data.MemberLoan

@Composable
fun MyLinkedMembersDialog(
    currentUserId: String,
    members: List<ArisanMember>,
    isBusy: Boolean,
    onToggleClaim: (member: ArisanMember, claim: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val myCount = remember(members, currentUserId) {
        members.count { it.linkedUid == currentUserId }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Pilih Nama Anggota Saya",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Anda boleh memilih lebih dari 1 nama anggota (misalnya untuk keluarga). Akun Google ini akan menerima notifikasi pelunasan arisan, iuran, serta penggunaan atau peminjaman dana grup.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (myCount > 0) "$myCount nama anggota terhubung ke akun Anda."
                        else "Belum ada nama anggota yang dipilih.",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }

                if (members.isEmpty()) {
                    Text(
                        text = "Belum ada daftar nama peserta arisan yang diatur oleh pengurus di grup ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(members, key = { it.id }) { member ->
                            val isMine = member.linkedUid == currentUserId
                            val isClaimedByOther = member.linkedUid.isNotBlank() && !isMine
                            Surface(
                                color = when {
                                    isMine -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    isClaimedByOther -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    else -> MaterialTheme.colorScheme.surface
                                },
                                shape = RoundedCornerShape(12.dp),
                                tonalElevation = if (isMine) 1.dp else 0.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = !isClaimedByOther && !isBusy) {
                                        onToggleClaim(member, !isMine)
                                    }
                                    .testTag("claim_member_row_${member.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(
                                        checked = isMine,
                                        onCheckedChange = { checked ->
                                            onToggleClaim(member, checked)
                                        },
                                        enabled = !isClaimedByOther && !isBusy
                                    )
                                    InitialAvatar(name = member.name, sizeDp = 34)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = member.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = when {
                                                isMine -> "Terhubung ke akun Anda"
                                                isClaimedByOther -> "Sudah dipilih akun lain"
                                                else -> "No. ${member.slotNumber} • " +
                                                    if (member.joinArisan) "Ikut Arisan" else "Hanya Iuran"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when {
                                                isMine -> MaterialTheme.colorScheme.primary
                                                isClaimedByOther -> MaterialTheme.colorScheme.error
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("claim_members_done_button")
            ) {
                Text("Selesai")
            }
        }
    )
}

@Composable
fun NotificationsDialog(
    currentUserId: String,
    members: List<ArisanMember>,
    categories: List<DuesCategory>,
    payments: List<DuesPayment>,
    loans: List<MemberLoan> = emptyList(),
    notifications: List<ActivityNotification>,
    onOpenClaimMembers: () -> Unit,
    onDismiss: () -> Unit,
) {
    val myMembers = remember(members, currentUserId) {
        members.filter { it.linkedUid == currentUserId }
    }
    val myMemberIds = remember(myMembers) {
        myMembers.map { it.id }.toSet()
    }
    val currentPeriod = remember { currentPeriodLabel() }
    var filterMineOnly by remember { mutableStateOf(myMembers.isNotEmpty()) }

    val filteredNotifications = remember(notifications, filterMineOnly, currentUserId, myMemberIds) {
        if (!filterMineOnly) {
            notifications
        } else {
            notifications.filter { n ->
                n.targetUid.isBlank() ||
                    n.targetUid == currentUserId ||
                    (n.targetMemberId.isNotBlank() && n.targetMemberId in myMemberIds)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Notifikasi & Aktivitas",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Linked member payment summary strip
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Status Arisan & Iuran Saya",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            TextButton(
                                onClick = {
                                    onDismiss()
                                    onOpenClaimMembers()
                                },
                                modifier = Modifier.testTag("notif_manage_linked_button")
                            ) {
                                Icon(Icons.Outlined.ManageAccounts, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (myMembers.isEmpty()) "Pilih Nama" else "Atur (${myMembers.size})")
                            }
                        }
                        if (myMembers.isEmpty()) {
                            Text(
                                text = "Pilih nama anggota milik Anda (bisa lebih dari 1) agar status pelunasan arisan dan iuran tampil otomatis di sini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        } else {
                            Text(
                                text = "Periode $currentPeriod",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                            )
                            myMembers.forEach { member ->
                                val relevantCats = categories.filter { cat ->
                                    cat.categoryType != "arisan" || member.joinArisan
                                }
                                val summaryText = if (relevantCats.isEmpty()) {
                                    "Belum ada kategori iuran"
                                } else {
                                    relevantCats.joinToString(" • ") { cat ->
                                        val isPaid = payments.any { p ->
                                            p.memberId == member.id &&
                                                p.categoryId == cat.id &&
                                                p.period == currentPeriod &&
                                                p.status == "lunas"
                                        }
                                        "${cat.name}: ${if (isPaid) "Lunas" else "Belum"}"
                                    }
                                }
                                val memberLoans = loans.filter { it.memberId == member.id }
                                val totalKekurangan = memberLoans.sumOf { it.remainingAmount }
                                val activeLoanCount = memberLoans.count { it.remainingAmount > 0L }
                                val loanStatusText = when {
                                    totalKekurangan > 0L ->
                                        "Kekurangan Pinjaman: ${formatRupiah(totalKekurangan)} ($activeLoanCount aktif)"
                                    memberLoans.isNotEmpty() ->
                                        "Pinjaman / Kekurangan: Nihil (Lunas)"
                                    else ->
                                        "Pinjaman / Kekurangan: Nihil"
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = member.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = summaryText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f)
                                    )
                                    Text(
                                        text = loanStatusText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (totalKekurangan > 0L) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (totalKekurangan > 0L) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                // Filter chips
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filterMineOnly,
                        onClick = { filterMineOnly = true },
                        label = { Text("Untuk Saya") },
                        modifier = Modifier.testTag("notif_filter_mine")
                    )
                    FilterChip(
                        selected = !filterMineOnly,
                        onClick = { filterMineOnly = false },
                        label = { Text("Semua (${notifications.size})") },
                        modifier = Modifier.testTag("notif_filter_all")
                    )
                }

                if (filteredNotifications.isEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Notifications,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "Belum ada notifikasi aktivitas.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredNotifications, key = { it.id }) { notif ->
                            val isForMyName = notif.targetUid == currentUserId ||
                                (notif.targetMemberId.isNotBlank() && notif.targetMemberId in myMemberIds)
                            val visual = notificationVisualFor(notif.notifType)
                            Surface(
                                color = if (isForMyName) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                else MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(12.dp),
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(visual.bgColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = visual.icon,
                                            contentDescription = null,
                                            tint = visual.tintColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = notif.title,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (isForMyName) {
                                                Spacer(Modifier.width(4.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                                ) {
                                                    Text(
                                                        text = "Anda",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = notif.body,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = notif.dateLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("notifications_close_button")
            ) {
                Text("Tutup")
            }
        }
    )
}

private data class NotifVisual(
    val icon: ImageVector,
    val tintColor: Color,
    val bgColor: Color,
)

@Composable
private fun notificationVisualFor(notifType: String): NotifVisual = when (notifType) {
    "arisan_lunas", "iuran_lunas" -> NotifVisual(
        icon = Icons.Outlined.CheckCircle,
        tintColor = MaterialTheme.colorScheme.primary,
        bgColor = MaterialTheme.colorScheme.primaryContainer
    )
    "arisan_belum", "iuran_belum" -> NotifVisual(
        icon = Icons.Outlined.Schedule,
        tintColor = MaterialTheme.colorScheme.secondary,
        bgColor = MaterialTheme.colorScheme.secondaryContainer
    )
    "peminjaman" -> NotifVisual(
        icon = Icons.Outlined.AccountBalance,
        tintColor = MaterialTheme.colorScheme.tertiary,
        bgColor = MaterialTheme.colorScheme.tertiaryContainer
    )
    "pengembalian" -> NotifVisual(
        icon = Icons.Outlined.AssignmentReturn,
        tintColor = MaterialTheme.colorScheme.primary,
        bgColor = MaterialTheme.colorScheme.primaryContainer
    )
    "pengeluaran" -> NotifVisual(
        icon = Icons.Outlined.TrendingDown,
        tintColor = MaterialTheme.colorScheme.error,
        bgColor = MaterialTheme.colorScheme.errorContainer
    )
    "undian" -> NotifVisual(
        icon = Icons.Outlined.EmojiEvents,
        tintColor = MaterialTheme.colorScheme.primary,
        bgColor = MaterialTheme.colorScheme.primaryContainer
    )
    else -> NotifVisual(
        icon = Icons.Outlined.Notifications,
        tintColor = MaterialTheme.colorScheme.primary,
        bgColor = MaterialTheme.colorScheme.primaryContainer
    )
}
