package com.example.ui.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AssignmentReturn
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ArisanMember
import com.example.data.DuesCategory
import com.example.data.MemberLoan
import com.example.ui.components.AnimatedCountText
import com.example.ui.components.AnimatedRupiahText
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InitialAvatar
import com.example.ui.components.formatRupiah
import com.example.ui.components.scrollReveal
import com.example.ui.theme.JetBrainsMono
import java.util.Locale

@Composable
fun MemberAutocompleteField(
    members: List<ArisanMember>,
    selectedMember: ArisanMember?,
    onSelectMember: (ArisanMember?) -> Unit,
    label: String = "Ketik Nama Anggota Peminjam",
    placeholder: String = "Mulai ketik nama anggota...",
    modifier: Modifier = Modifier,
) {
    var query by remember(selectedMember?.id) {
        mutableStateOf(selectedMember?.name.orEmpty())
    }
    var showSuggestions by remember { mutableStateOf(false) }

    val matchingMembers = remember(query, members) {
        val trimmed = query.trim().lowercase(Locale.ROOT)
        if (trimmed.isEmpty()) {
            members.take(6)
        } else {
            val starts = members.filter {
                it.name.trim().lowercase(Locale.ROOT).startsWith(trimmed)
            }
            val contains = members.filter {
                !it.name.trim().lowercase(Locale.ROOT).startsWith(trimmed) && (
                    it.name.lowercase(Locale.ROOT).contains(trimmed) ||
                        it.contactLabel.lowercase(Locale.ROOT).contains(trimmed)
                    )
            }
            (starts + contains).take(8)
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { next ->
                query = next.take(80)
                showSuggestions = true
                if (selectedMember != null && !next.equals(selectedMember.name, ignoreCase = true)) {
                    onSelectMember(null)
                } else {
                    val exact = members.firstOrNull {
                        it.name.trim().equals(next.trim(), ignoreCase = true)
                    }
                    if (exact != null) onSelectMember(exact)
                }
            },
            label = { Text(label) },
            placeholder = { Text(placeholder) },
            leadingIcon = {
                Icon(Icons.Outlined.PersonSearch, contentDescription = null)
            },
            trailingIcon = {
                if (query.isNotEmpty() || selectedMember != null) {
                    IconButton(
                        onClick = {
                            query = ""
                            onSelectMember(null)
                            showSuggestions = true
                        },
                        modifier = Modifier.testTag("member_autocomplete_clear")
                    ) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = "Hapus pilihan anggota",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("member_autocomplete_input")
        )

        if (selectedMember != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InitialAvatar(name = selectedMember.name, sizeDp = 30)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedMember.name,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (selectedMember.linkedUid.isNotBlank()) {
                                "No. ${selectedMember.slotNumber} • Akun Google terhubung (notif otomatis)"
                            } else {
                                "No. ${selectedMember.slotNumber} • Belum terhubung ke akun Google"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    Icon(
                        Icons.Outlined.CheckCircle,
                        contentDescription = "Anggota dipilih",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else if (members.isEmpty()) {
            Text(
                text = "Belum ada data anggota. Tambahkan anggota terlebih dahulu.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        } else if (showSuggestions || query.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (matchingMembers.isEmpty()) {
                    Text(
                        text = "Tidak ada anggota yang cocok dengan \"$query\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        matchingMembers.forEachIndexed { idx, member ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        query = member.name
                                        onSelectMember(member)
                                        showSuggestions = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("member_suggestion_${member.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                InitialAvatar(name = member.name, sizeDp = 30)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = member.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = buildString {
                                        append("No. ${member.slotNumber}")
                                        if (member.contactLabel.isNotBlank()) append(" • ${member.contactLabel}")
                                        if (member.linkedUid.isNotBlank()) append(" • Terhubung")
                                    }
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (idx < matchingMembers.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Text(
                text = "Ketik huruf awal nama untuk menampilkan saran otomatis dari ${members.size} anggota.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ActiveLoanAutocompleteField(
    activeLoans: List<MemberLoan>,
    selectedLoan: MemberLoan?,
    onSelectLoan: (MemberLoan?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember(selectedLoan?.id) {
        mutableStateOf(selectedLoan?.memberName.orEmpty())
    }
    var showSuggestions by remember { mutableStateOf(selectedLoan == null) }

    val matchingLoans = remember(query, activeLoans) {
        val trimmed = query.trim().lowercase(Locale.ROOT)
        if (trimmed.isEmpty()) {
            activeLoans.take(8)
        } else {
            activeLoans.filter {
                it.memberName.lowercase(Locale.ROOT).contains(trimmed) ||
                    it.categoryName.lowercase(Locale.ROOT).contains(trimmed)
            }.take(8)
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { next ->
                query = next.take(80)
                showSuggestions = true
                if (selectedLoan != null && !next.equals(selectedLoan.memberName, ignoreCase = true)) {
                    onSelectLoan(null)
                }
            },
            label = { Text("Ketik Nama Anggota Peminjam") },
            placeholder = { Text("Cari pinjaman aktif...") },
            leadingIcon = {
                Icon(Icons.Outlined.PersonSearch, contentDescription = null)
            },
            trailingIcon = {
                if (query.isNotEmpty() || selectedLoan != null) {
                    IconButton(
                        onClick = {
                            query = ""
                            onSelectLoan(null)
                            showSuggestions = true
                        },
                        modifier = Modifier.testTag("loan_autocomplete_clear")
                    ) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = "Hapus pilihan pinjaman",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("loan_autocomplete_input")
        )

        if (selectedLoan != null) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InitialAvatar(name = selectedLoan.memberName, sizeDp = 30)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${selectedLoan.memberName} • ${selectedLoan.categoryName}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = "Kekurangan: ${formatRupiah(selectedLoan.remainingAmount)} (dari ${formatRupiah(selectedLoan.principalAmount)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }
        } else if (activeLoans.isEmpty()) {
            Text(
                text = "Saat ini tidak ada pinjaman aktif (semua nihil / lunas).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        } else if (showSuggestions || query.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (matchingLoans.isEmpty()) {
                    Text(
                        text = "Tidak ada pinjaman aktif atas nama \"$query\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        matchingLoans.forEachIndexed { idx, loan ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        query = loan.memberName
                                        onSelectLoan(loan)
                                        showSuggestions = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("loan_suggestion_${loan.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                InitialAvatar(name = loan.memberName, sizeDp = 30)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = loan.memberName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${loan.categoryName} • Kurang ${formatRupiah(loan.remainingAmount)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (idx < matchingLoans.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LoansTab(
    isOwner: Boolean,
    members: List<ArisanMember>,
    nonArisanCategories: List<DuesCategory>,
    loans: List<MemberLoan>,
    onRecordLoan: (member: ArisanMember, categoryName: String, amount: Long, note: String) -> Unit,
    onRecordRepayment: (loan: MemberLoan, repayAmount: Long, note: String) -> Unit,
) {
    var statusFilter by remember { mutableIntStateOf(0) } // 0 = Semua, 1 = Aktif, 2 = Lunas
    var showNewLoanDialog by remember { mutableStateOf(false) }
    var repayTargetLoan by remember { mutableStateOf<MemberLoan?>(null) }
    var showPickRepayDialog by remember { mutableStateOf(false) }

    val activeLoans = remember(loans) { loans.filter { it.remainingAmount > 0L } }
    val paidLoans = remember(loans) { loans.filter { it.remainingAmount <= 0L } }
    val totalPrincipal = remember(loans) { loans.sumOf { it.principalAmount } }
    val totalReturned = remember(loans) { loans.sumOf { it.returnedAmount } }
    val totalRemaining = remember(loans) { loans.sumOf { it.remainingAmount } }

    val displayedLoans = remember(loans, statusFilter) {
        val base = when (statusFilter) {
            1 -> loans.filter { it.remainingAmount > 0L }
            2 -> loans.filter { it.remainingAmount <= 0L }
            else -> loans
        }
        base.sortedByDescending { if (it.remainingAmount > 0L) 1 else 0 }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().scrollReveal(index = 0)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pinjaman & Pengembalian",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Otomatis tercatat di Buku Kas Transparan & mengirim notif kekurangan ke akun terkait.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (totalRemaining > 0L) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.primaryContainer
                        ) {
                            AnimatedCountText(
                                count = activeLoans.size,
                                suffix = " aktif",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (totalRemaining > 0L) MaterialTheme.colorScheme.onErrorContainer
                                else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LoanKpiPill(
                            label = "Total Pinjam",
                            amount = totalPrincipal,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        LoanKpiPill(
                            label = "Dikembalikan",
                            amount = totalReturned,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        LoanKpiPill(
                            label = "Kekurangan",
                            amount = totalRemaining,
                            color = if (totalRemaining > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (isOwner) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showNewLoanDialog = true },
                                modifier = Modifier.weight(1f).testTag("loans_add_button")
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pinjam")
                            }
                            OutlinedButton(
                                onClick = { showPickRepayDialog = true },
                                enabled = activeLoans.isNotEmpty(),
                                modifier = Modifier.weight(1f).testTag("loans_repay_header_button")
                            ) {
                                Icon(Icons.Outlined.AssignmentReturn, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Kembalikan")
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = statusFilter == 0,
                    onClick = { statusFilter = 0 },
                    label = { Text("Semua (${loans.size})") },
                    modifier = Modifier.testTag("loans_filter_all")
                )
                FilterChip(
                    selected = statusFilter == 1,
                    onClick = { statusFilter = 1 },
                    label = { Text("Aktif (${activeLoans.size})") },
                    modifier = Modifier.testTag("loans_filter_active")
                )
                FilterChip(
                    selected = statusFilter == 2,
                    onClick = { statusFilter = 2 },
                    label = { Text("Lunas (${paidLoans.size})") },
                    modifier = Modifier.testTag("loans_filter_paid")
                )
            }
        }

        if (displayedLoans.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.AccountBalance,
                    title = if (loans.isEmpty()) "Belum Ada Catatan Pinjaman" else "Tidak Ada Data di Filter Ini",
                    subtitle = if (loans.isEmpty()) {
                        "Jika ada anggota yang meminjam dari dana iuran, catat di sini agar pengembalian & sisa kekurangannya terpantau jelas."
                    } else {
                        "Pilih filter lain untuk melihat catatan pinjaman."
                    },
                    actionLabel = if (isOwner && loans.isEmpty()) "Catat Pinjaman" else null,
                    onAction = if (isOwner && loans.isEmpty()) ({ showNewLoanDialog = true }) else null
                )
            }
        } else {
            itemsIndexed(displayedLoans, key = { _, item -> item.id }) { idx, loan ->
                val isPaidOff = loan.remainingAmount <= 0L
                val progress = if (loan.principalAmount > 0L) {
                    (loan.returnedAmount.toFloat() / loan.principalAmount.toFloat()).coerceIn(0f, 1f)
                } else 1f

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth().scrollReveal(index = idx)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            InitialAvatar(name = loan.memberName, sizeDp = 40)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = loan.memberName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = buildString {
                                        append(loan.categoryName)
                                        if (loan.dateLabel.isNotBlank()) append(" • Pinjam ${loan.dateLabel}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isPaidOff) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    text = if (isPaidOff) "Nihil • Lunas" else "Belum Lunas",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPaidOff) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (loan.note.isNotBlank() || loan.lastReturnDateLabel.isNotBlank()) {
                            Text(
                                text = buildString {
                                    if (loan.note.isNotBlank()) append("Keperluan: ${loan.note}")
                                    if (loan.lastReturnDateLabel.isNotBlank()) {
                                        if (isNotEmpty()) append(" • ")
                                        append("Kembali terakhir: ${loan.lastReturnDateLabel}")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = if (isPaidOff) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Pinjaman",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatRupiah(loan.principalAmount),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Dikembalikan",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatRupiah(loan.returnedAmount),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Kekurangan",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (isPaidOff) "Nihil (Lunas)" else formatRupiah(loan.remainingAmount),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                    color = if (isPaidOff) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (isOwner && !isPaidOff) {
                            OutlinedButton(
                                onClick = { repayTargetLoan = loan },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("loan_repay_button_${loan.id}")
                            ) {
                                Icon(Icons.Outlined.AssignmentReturn, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Catat Pengembalian")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewLoanDialog) {
        RecordLoanDialog(
            members = members,
            nonArisanCategories = nonArisanCategories,
            onSave = { member, catName, amount, note ->
                onRecordLoan(member, catName, amount, note)
                showNewLoanDialog = false
            },
            onDismiss = { showNewLoanDialog = false }
        )
    }

    repayTargetLoan?.let { loan ->
        LoanRepaymentDialog(
            fixedLoan = loan,
            activeLoans = activeLoans,
            onSave = { target, repayAmt, note ->
                onRecordRepayment(target, repayAmt, note)
                repayTargetLoan = null
            },
            onDismiss = { repayTargetLoan = null }
        )
    }

    if (showPickRepayDialog) {
        LoanRepaymentDialog(
            fixedLoan = null,
            activeLoans = activeLoans,
            onSave = { target, repayAmt, note ->
                onRecordRepayment(target, repayAmt, note)
                showPickRepayDialog = false
            },
            onDismiss = { showPickRepayDialog = false }
        )
    }
}

@Composable
private fun LoanKpiPill(
    label: String,
    amount: Long,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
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
            AnimatedRupiahText(
                amount = amount,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                color = color,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordLoanDialog(
    members: List<ArisanMember>,
    nonArisanCategories: List<DuesCategory>,
    onSave: (member: ArisanMember, categoryName: String, amount: Long, note: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedMember by remember { mutableStateOf<ArisanMember?>(null) }
    var catName by remember(nonArisanCategories) { mutableStateOf(nonArisanCategories.firstOrNull()?.name.orEmpty()) }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val parsedAmount = amountText.toLongOrNull() ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catat Peminjaman Anggota") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Ketik nama anggota peminjam untuk memilih dari daftar. Akun Google terkait akan otomatis menerima notifikasi kekurangan pinjaman.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MemberAutocompleteField(
                    members = members,
                    selectedMember = selectedMember,
                    onSelectMember = { selectedMember = it }
                )
                if (nonArisanCategories.isEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Tambahkan minimal 1 kategori iuran non-arisan (mis. Dana Kas) terlebih dahulu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else {
                    Text(
                        text = "Sumber Dana (Kategori Iuran)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        nonArisanCategories.forEach { cat ->
                            FilterChip(
                                selected = catName == cat.name,
                                onClick = { catName = cat.name },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit).take(10) },
                    label = { Text("Nominal Pinjaman (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("record_loan_amount_input")
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(180) },
                    label = { Text("Keperluan / Catatan (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("record_loan_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val member = selectedMember ?: return@Button
                    onSave(member, catName, parsedAmount, note)
                },
                enabled = selectedMember != null && nonArisanCategories.isNotEmpty() && catName.isNotBlank() && parsedAmount > 0L,
                modifier = Modifier.testTag("record_loan_save_button")
            ) {
                Text("Simpan Pinjaman")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun LoanRepaymentDialog(
    fixedLoan: MemberLoan?,
    activeLoans: List<MemberLoan>,
    onSave: (loan: MemberLoan, repayAmount: Long, note: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedLoan by remember(fixedLoan?.id) { mutableStateOf(fixedLoan) }
    var repayText by remember(fixedLoan?.id) { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val currentLoan = selectedLoan
    val parsedPay = repayText.toLongOrNull() ?: 0L
    val isValidPay = currentLoan != null && parsedPay in 1L..currentLoan.remainingAmount
    val remainingAfter = if (currentLoan != null) {
        (currentLoan.remainingAmount - parsedPay.coerceAtLeast(0L)).coerceAtLeast(0L)
    } else 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catat Pengembalian Pinjaman") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (fixedLoan == null) {
                    ActiveLoanAutocompleteField(
                        activeLoans = activeLoans,
                        selectedLoan = selectedLoan,
                        onSelectLoan = { picked ->
                            selectedLoan = picked
                            repayText = ""
                        }
                    )
                }
                if (currentLoan != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${currentLoan.memberName} • ${currentLoan.categoryName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Total Pinjaman: ${formatRupiah(currentLoan.principalAmount)} • Sudah Kembali: ${formatRupiah(currentLoan.returnedAmount)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Kekurangan Saat Ini: ${formatRupiah(currentLoan.remainingAmount)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = parsedPay == currentLoan.remainingAmount,
                            onClick = { repayText = currentLoan.remainingAmount.toString() },
                            label = { Text("Lunasi Semua (${formatRupiah(currentLoan.remainingAmount)})") },
                            modifier = Modifier.testTag("repay_full_chip")
                        )
                    }

                    OutlinedTextField(
                        value = repayText,
                        onValueChange = { repayText = it.filter(Char::isDigit).take(10) },
                        label = { Text("Nominal Pengembalian (Rp)") },
                        placeholder = { Text("Maks. ${formatRupiah(currentLoan.remainingAmount)}") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = parsedPay > currentLoan.remainingAmount,
                        supportingText = {
                            when {
                                parsedPay > currentLoan.remainingAmount -> {
                                    Text("Melebihi sisa kekurangan (${formatRupiah(currentLoan.remainingAmount)})")
                                }
                                parsedPay > 0L && remainingAfter == 0L -> {
                                    Text(
                                        text = "Kekurangan menjadi: Nihil (Lunas)",
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                parsedPay > 0L -> {
                                    Text("Sisa kekurangan setelah bayar: ${formatRupiah(remainingAfter)}")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("repay_amount_input")
                    )

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(180) },
                        label = { Text("Catatan (opsional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("repay_note_input")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val loan = currentLoan ?: return@Button
                    onSave(loan, parsedPay, note)
                },
                enabled = isValidPay,
                modifier = Modifier.testTag("repay_save_button")
            ) {
                Text("Simpan Pengembalian")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
