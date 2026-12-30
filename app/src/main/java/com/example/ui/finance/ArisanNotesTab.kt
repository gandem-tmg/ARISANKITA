package com.example.ui.finance

import android.content.Intent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ArisanMember
import com.example.data.DrawRecord
import com.example.data.DuesCategory
import com.example.data.DuesPayment
import com.example.data.Workspace
import com.example.ui.components.AnimatedCountText
import com.example.ui.components.AnimatedRupiahText
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.currentPeriodLabel
import com.example.ui.components.formatRupiah
import com.example.ui.components.scrollReveal
import com.example.ui.components.treasurersForCategory
import com.example.ui.theme.JetBrainsMono

@Composable
fun ArisanNotesTab(
    workspace: Workspace,
    isOwner: Boolean,
    members: List<ArisanMember>,
    arisanCategory: DuesCategory?,
    payments: List<DuesPayment>,
    draws: List<DrawRecord>,
    onUpdateArisanAmount: (newAmount: Long, arisanCategoryId: String?) -> Unit,
    onEnsureArisanCategory: (amount: Long) -> Unit,
    onRecordPayment: (
        member: ArisanMember,
        category: DuesCategory,
        period: String,
        amount: Long,
        status: String,
        note: String,
        existingPaymentId: String?,
    ) -> Unit,
    onMarkDrawReceived: (draw: DrawRecord, received: Boolean, amount: Long, note: String) -> Unit,
    onNavigateDraw: () -> Unit,
) {
    val context = LocalContext.current
    val currentPeriod = remember { currentPeriodLabel() }
    val arisanParticipants = remember(members) { members.filter { it.joinArisan } }
    val nonArisanCount = members.size - arisanParticipants.size

    val paymentByMemberId = remember(payments, arisanCategory) {
        if (arisanCategory == null) emptyMap()
        else payments
            .filter { it.categoryId == arisanCategory.id }
            .associateBy { it.memberId }
    }

    val paidCount = remember(arisanParticipants, paymentByMemberId) {
        arisanParticipants.count { paymentByMemberId[it.id]?.status == "lunas" }
    }
    val totalCollected = remember(arisanParticipants, paymentByMemberId, workspace.arisanAmount) {
        arisanParticipants.sumOf { m ->
            val p = paymentByMemberId[m.id]
            if (p?.status == "lunas") p.amount else 0L
        }
    }
    val targetTotal = remember(arisanParticipants.size, workspace.arisanAmount) {
        arisanParticipants.size * workspace.arisanAmount
    }
    val progressTarget = if (targetTotal > 0L) (totalCollected.toFloat() / targetTotal.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "arisan_progress"
    )

    val unreceivedDraws = remember(draws) {
        draws.filter { !it.receivedByWinner }.sortedBy { it.roundNumber }
    }
    val activeRecipientDraw = unreceivedDraws.firstOrNull()
    val nextHostDraw = if (unreceivedDraws.size >= 2) unreceivedDraws.lastOrNull() else null
    val latestCompletedDraw = remember(draws) {
        draws.firstOrNull { it.receivedByWinner }
    }

    var showEditNominalDialog by remember { mutableStateOf(false) }
    var receiptTargetDraw by remember { mutableStateOf<DrawRecord?>(null) }
    var memberPayDialogTarget by remember { mutableStateOf<Pair<ArisanMember, DuesPayment?>?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Summary KPI Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth().scrollReveal(index = 0)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Catatan Arisan",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Khusus setoran arisan • Tidak masuk Laporan Transparan",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "Putaran #${activeRecipientDraw?.roundNumber ?: workspace.currentRound}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Nominal per participant + Adjust button
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Nominal Arisan / Peserta",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                                AnimatedRupiahText(
                                    amount = workspace.arisanAmount,
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            if (isOwner) {
                                OutlinedButton(
                                    onClick = { showEditNominalDialog = true },
                                    modifier = Modifier.testTag("arisan_edit_nominal_button")
                                ) {
                                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Ubah Nominal", maxLines = 1)
                                }
                            }
                        }
                    }

                    // Progress & KPIs
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ArisanMiniStat(
                            label = "Total Terkumpul",
                            modifier = Modifier.weight(1.25f)
                        ) {
                            AnimatedRupiahText(
                                amount = totalCollected,
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        ArisanMiniStat(
                            label = "Target",
                            modifier = Modifier.weight(1.1f)
                        ) {
                            AnimatedRupiahText(
                                amount = targetTotal,
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        ArisanMiniStat(
                            label = "Lunas",
                            modifier = Modifier.weight(0.75f)
                        ) {
                            AnimatedCountText(
                                count = paidCount,
                                suffix = "/${arisanParticipants.size}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp)),
                    )

                    if (arisanCategory != null) {
                        val catTreasurers = treasurersForCategory(members, arisanCategory.id)
                        if (catTreasurers.isNotEmpty()) {
                            Text(
                                text = "Bendahara Arisan: ${catTreasurers.joinToString(", ") { it.name }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (nonArisanCount > 0) {
                        Text(
                            text = "$nonArisanCount anggota hanya ikut iuran lainnya (tidak masuk daftar arisan).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val shareText = buildString {
                                appendLine("CATATAN ARISAN - ${workspace.name}")
                                appendLine("Putaran #${activeRecipientDraw?.roundNumber ?: workspace.currentRound} • Periode: $currentPeriod")
                                appendLine("Nominal / Peserta: ${formatRupiah(workspace.arisanAmount)}")
                                appendLine("Total Terkumpul: ${formatRupiah(totalCollected)} / ${formatRupiah(targetTotal)}")
                                appendLine("Peserta Lunas: $paidCount / ${arisanParticipants.size}")
                                val rec = activeRecipientDraw ?: latestCompletedDraw
                                if (rec != null) {
                                    val statusLabel = if (rec.receivedByWinner) {
                                        "Sudah diterima (${formatRupiah(rec.receivedAmount.takeIf { it > 0L } ?: totalCollected)})"
                                    } else {
                                        "Belum diterima"
                                    }
                                    appendLine("Penerima (Pemenang Sebelumnya): ${rec.winnerName} — $statusLabel")
                                    if (rec.receivedNote.isNotBlank()) appendLine("Keterangan: ${rec.receivedNote}")
                                }
                                if (nextHostDraw != null) {
                                    appendLine("Tempat / Penerima Bulan Depan: ${nextHostDraw.winnerName} (#${nextHostDraw.roundNumber})")
                                }
                                appendLine()
                                appendLine("Daftar Setoran:")
                                arisanParticipants.forEach { m ->
                                    val p = paymentByMemberId[m.id]
                                    val status = if (p?.status == "lunas") "Lunas (${formatRupiah(p.amount)})" else "Belum"
                                    appendLine("- ${m.name}: $status")
                                }
                            }
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(intent, "Bagikan Catatan Arisan"))
                        },
                        modifier = Modifier.fillMaxWidth().testTag("arisan_share_button")
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Bagikan Catatan Arisan")
                    }
                }
            }
        }

        // 2. Recipient / Previous Winner Card
        item {
            when {
                activeRecipientDraw != null -> {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth().scrollReveal(index = 1)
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Home,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Penerima & Tuan Rumah • #${activeRecipientDraw.roundNumber}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "Belum Diterima",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = activeRecipientDraw.winnerName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Uang arisan pertemuan ini diserahkan kepada pemenang sebelumnya (${activeRecipientDraw.winnerName}) sebagai tuan rumah / tempat arisan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.88f)
                            )
                            if (activeRecipientDraw.receivedNote.isNotBlank()) {
                                Text(
                                    text = "Catatan: ${activeRecipientDraw.receivedNote}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (isOwner) {
                                    Button(
                                        onClick = { receiptTargetDraw = activeRecipientDraw },
                                        modifier = Modifier.weight(1f).testTag("arisan_mark_received_button")
                                    ) {
                                        Icon(Icons.Outlined.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Sudah Diterima", maxLines = 1)
                                    }
                                }
                                OutlinedButton(
                                    onClick = onNavigateDraw,
                                    modifier = Modifier.weight(if (isOwner) 0.9f else 1f).testTag("arisan_open_draw_button")
                                ) {
                                    Icon(Icons.Outlined.Casino, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Kocok Lagi", maxLines = 1)
                                }
                            }
                        }
                    }
                }

                latestCompletedDraw != null -> {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth().scrollReveal(index = 1)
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
                                    text = "Terakhir Diterima • Putaran #${latestCompletedDraw.roundNumber}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "Sudah Diterima",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = latestCompletedDraw.winnerName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = buildString {
                                    append("Total diterima: ${formatRupiah(latestCompletedDraw.receivedAmount.takeIf { it > 0L } ?: latestCompletedDraw.prizeAmount)}")
                                    if (latestCompletedDraw.receivedDateLabel.isNotBlank()) {
                                        append(" • ${latestCompletedDraw.receivedDateLabel}")
                                    }
                                    if (latestCompletedDraw.receivedNote.isNotBlank()) {
                                        append("\n${latestCompletedDraw.receivedNote}")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f)
                            )
                            Text(
                                text = "Kocok pemenang berikutnya di menu Undian untuk menentukan tempat & penerima arisan bulan depan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onNavigateDraw,
                                    modifier = Modifier.weight(1f).testTag("arisan_open_draw_button")
                                ) {
                                    Icon(Icons.Outlined.Casino, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Kocok Tempat Berikutnya", maxLines = 1)
                                }
                                if (isOwner) {
                                    OutlinedButton(
                                        onClick = { receiptTargetDraw = latestCompletedDraw }
                                    ) {
                                        Text("Ubah")
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    Box(modifier = Modifier.scrollReveal(index = 1)) {
                        EmptyStateCard(
                            icon = Icons.Outlined.EmojiEvents,
                            title = "Belum Ada Pemenang Sebelumnya",
                            subtitle = "Kocok undian pertama terlebih dahulu untuk menentukan pemenang sebagai tempat arisan & penerima pertama.",
                            actionLabel = "Buka Undian",
                            onAction = onNavigateDraw
                        )
                    }
                }
            }
        }

        // Next month venue banner if already drawn
        if (nextHostDraw != null) {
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
                            Icons.Outlined.Casino,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tempat & Penerima Bulan Depan (#${nextHostDraw.roundNumber})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = nextHostDraw.winnerName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // 3. Checklist Setoran Peserta Arisan
        item {
            Text(
                text = "Setoran Peserta Arisan (${arisanParticipants.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (arisanCategory == null) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.CheckCircle,
                    title = "Daftar Setoran Belum Aktif",
                    subtitle = "Aktifkan kategori Arisan agar pengurus bisa mencentang setoran tiap peserta tanpa masuk Laporan Transparan.",
                    actionLabel = if (isOwner) "Aktifkan Daftar Setoran" else null,
                    onAction = if (isOwner) { { onEnsureArisanCategory(workspace.arisanAmount) } } else null
                )
            }
        } else if (arisanParticipants.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.CheckCircle,
                    title = "Belum Ada Peserta Arisan",
                    subtitle = "Aktifkan opsi \"Ikut Arisan\" pada anggota di menu Anggota untuk mencatat setoran arisan."
                )
            }
        } else {
            itemsIndexed(arisanParticipants, key = { _, m -> m.id }) { idx, member ->
                val payment = paymentByMemberId[member.id]
                val isPaid = payment?.status == "lunas"
                val displayNominal = if (isPaid) payment?.amount ?: workspace.arisanAmount else workspace.arisanAmount
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth().scrollReveal(index = idx)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isPaid) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = if (isPaid) "Lunas" else "Belum bayar",
                            tint = if (isPaid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(member.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = buildString {
                                    append(if (isPaid) "Lunas • ${formatRupiah(displayNominal)}" else "Belum • ${formatRupiah(displayNominal)}")
                                    if (!payment?.note.isNullOrBlank()) append("\n${payment?.note}")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isPaid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isOwner) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { memberPayDialogTarget = member to payment }
                                ) {
                                    Icon(
                                        Icons.Outlined.Edit,
                                        contentDescription = "Sesuaikan nominal ${member.name}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isPaid) {
                                    TextButton(
                                        onClick = {
                                            onRecordPayment(
                                                member,
                                                arisanCategory,
                                                payment?.period?.ifBlank { currentPeriod } ?: currentPeriod,
                                                payment?.amount ?: workspace.arisanAmount,
                                                "belum",
                                                payment?.note.orEmpty(),
                                                payment?.id,
                                            )
                                        }
                                    ) {
                                        Text("Batal")
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            onRecordPayment(
                                                member,
                                                arisanCategory,
                                                currentPeriod,
                                                workspace.arisanAmount,
                                                "lunas",
                                                "",
                                                payment?.id,
                                            )
                                        },
                                        modifier = Modifier.testTag("arisan_pay_${member.id}")
                                    ) {
                                        Text("Lunas")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Riwayat Penerima Arisan
        if (draws.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Riwayat Penerima Arisan (${draws.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            itemsIndexed(draws, key = { _, d -> "rec_${d.id}" }) { idx, draw ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth().scrollReveal(index = idx)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (draw.receivedByWinner) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.secondaryContainer
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "#${draw.roundNumber}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (draw.receivedByWinner) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(draw.winnerName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = if (draw.receivedByWinner) {
                                    "Sudah diterima • ${formatRupiah(draw.receivedAmount.takeIf { it > 0L } ?: draw.prizeAmount)}" +
                                        if (draw.receivedDateLabel.isNotBlank()) " (${draw.receivedDateLabel})" else ""
                                } else {
                                    "Belum diterima • Tempat / penerima arisan"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (draw.receivedByWinner) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.secondary
                            )
                            if (draw.receivedNote.isNotBlank()) {
                                Text(
                                    text = draw.receivedNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (isOwner) {
                            IconButton(onClick = { receiptTargetDraw = draw }) {
                                Icon(
                                    Icons.Outlined.Edit,
                                    contentDescription = "Ubah status penerimaan ${draw.winnerName}"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialog: Edit Nominal Arisan
    if (showEditNominalDialog) {
        var amountInput by remember(workspace.arisanAmount) {
            mutableStateOf(workspace.arisanAmount.toString())
        }
        val parsed = amountInput.toLongOrNull() ?: 0L
        AlertDialog(
            onDismissRequest = { showEditNominalDialog = false },
            title = { Text("Sesuaikan Nominal Arisan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Nominal ini berlaku per peserta arisan dan tidak masuk ke Laporan Transparan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it.filter(Char::isDigit).take(9) },
                        label = { Text("Nominal per Peserta (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("arisan_nominal_input")
                    )
                    Text(
                        text = "Perkiraan total (${arisanParticipants.size} peserta): ${formatRupiah(parsed * arisanParticipants.size)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateArisanAmount(parsed, arisanCategory?.id)
                        showEditNominalDialog = false
                    },
                    enabled = parsed >= 0L,
                    modifier = Modifier.testTag("arisan_nominal_save_button")
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showEditNominalDialog = false }) { Text("Batal") }
            }
        )
    }

    // Dialog: Mark Winner Received Status
    receiptTargetDraw?.let { draw ->
        var received by remember(draw.id, draw.receivedByWinner) {
            mutableStateOf(if (!draw.receivedByWinner) true else draw.receivedByWinner)
        }
        var amountInput by remember(draw.id, draw.receivedAmount, totalCollected) {
            val defaultAmt = when {
                draw.receivedAmount > 0L -> draw.receivedAmount
                totalCollected > 0L -> totalCollected
                else -> draw.prizeAmount
            }
            mutableStateOf(defaultAmt.toString())
        }
        var noteInput by remember(draw.id, draw.receivedNote) {
            mutableStateOf(draw.receivedNote)
        }
        AlertDialog(
            onDismissRequest = { receiptTargetDraw = null },
            title = { Text("Penerimaan • ${draw.winnerName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Putaran #${draw.roundNumber} — Konfirmasi bahwa uang arisan sudah diterima oleh pemenang sebelumnya / tuan rumah.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Sudah Diterima?", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Switch(
                            checked = received,
                            onCheckedChange = { received = it },
                            modifier = Modifier.testTag("arisan_received_switch")
                        )
                    }
                    if (received) {
                        OutlinedTextField(
                            value = amountInput,
                            onValueChange = { amountInput = it.filter(Char::isDigit).take(10) },
                            label = { Text("Total Diterima (Rp)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("arisan_received_amount_input")
                        )
                    }
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it.take(200) },
                        label = { Text("Keterangan (opsional)") },
                        placeholder = { Text("Mis. diserahkan tunai saat pertemuan") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onMarkDrawReceived(
                            draw,
                            received,
                            amountInput.toLongOrNull() ?: 0L,
                            noteInput
                        )
                        receiptTargetDraw = null
                    },
                    modifier = Modifier.testTag("arisan_received_save_button")
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { receiptTargetDraw = null }) { Text("Batal") }
            }
        )
    }

    // Dialog: Custom per-member arisan payment amount
    memberPayDialogTarget?.let { (member, existingPayment) ->
        if (arisanCategory != null) {
            var amountInput by remember(member.id, existingPayment?.id, workspace.arisanAmount) {
                val base = existingPayment?.amount?.takeIf { it > 0L } ?: workspace.arisanAmount
                mutableStateOf(base.toString())
            }
            var noteInput by remember(member.id, existingPayment?.id) {
                mutableStateOf(existingPayment?.note.orEmpty())
            }
            val parsed = amountInput.toLongOrNull() ?: 0L
            AlertDialog(
                onDismissRequest = { memberPayDialogTarget = null },
                title = { Text("Setoran Arisan • ${member.name}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = amountInput,
                            onValueChange = { amountInput = it.filter(Char::isDigit).take(10) },
                            label = { Text("Nominal Setoran (Rp)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("arisan_member_amount_input")
                        )
                        OutlinedTextField(
                            value = noteInput,
                            onValueChange = { noteInput = it.take(180) },
                            label = { Text("Catatan (opsional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onRecordPayment(
                                member,
                                arisanCategory,
                                existingPayment?.period?.ifBlank { currentPeriod } ?: currentPeriod,
                                parsed,
                                "lunas",
                                noteInput,
                                existingPayment?.id
                            )
                            memberPayDialogTarget = null
                        },
                        enabled = parsed > 0L,
                        modifier = Modifier.testTag("arisan_member_save_button")
                    ) { Text("Simpan Lunas") }
                },
                dismissButton = {
                    TextButton(onClick = { memberPayDialogTarget = null }) { Text("Batal") }
                }
            )
        }
    }
}

@Composable
private fun ArisanMiniStat(
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            content()
        }
    }
}
