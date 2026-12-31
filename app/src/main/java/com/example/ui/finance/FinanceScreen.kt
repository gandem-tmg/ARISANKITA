package com.example.ui.finance

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.example.data.FinanceTransaction
import com.example.data.MemberLoan
import com.example.data.Workspace
import com.example.ui.components.CategorySlice
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FinanceSummaryChartCard
import com.example.ui.components.currentPeriodLabel
import com.example.ui.components.formatRupiah
import com.example.ui.components.scrollReveal
import com.example.ui.components.treasurersForCategory
import com.example.ui.theme.JetBrainsMono

@Composable
fun FinanceScreen(
    workspace: Workspace,
    isOwner: Boolean,
    members: List<ArisanMember>,
    categories: List<DuesCategory>,
    payments: List<DuesPayment>,
    transactions: List<FinanceTransaction>,
    loans: List<MemberLoan> = emptyList(),
    draws: List<DrawRecord>,
    onAddExpense: (categoryName: String, description: String, amount: Long, isLoan: Boolean) -> Unit,
    onRecordLoan: (member: ArisanMember, categoryName: String, amount: Long, note: String) -> Unit = { _, _, _, _ -> },
    onRecordLoanRepayment: (loan: MemberLoan, repayAmount: Long, note: String) -> Unit = { _, _, _ -> },
    onUpdateArisanAmount: (newAmount: Long, arisanCategoryId: String?) -> Unit,
    onMarkDrawReceived: (draw: DrawRecord, received: Boolean, amount: Long, note: String) -> Unit,
    onNavigateDraw: () -> Unit,
    onRecordPayment: (
        member: ArisanMember,
        category: DuesCategory,
        period: String,
        amount: Long,
        status: String,
        note: String,
        existingPaymentId: String?,
    ) -> Unit,
    onAddCategory: (name: String, defaultAmount: Long, customAmount: Boolean, mandatory: Boolean, type: String, desc: String) -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 4 })
    val selectedTab = pagerState.currentPage
    var showAddTxDialog by remember { mutableStateOf(false) }
    var showAddCatDialog by remember { mutableStateOf(false) }
    var showFabLoanDialog by remember { mutableStateOf(false) }
    var customPayTarget by remember { mutableStateOf<Pair<ArisanMember, DuesPayment?>?>(null) }

    var activePeriod by remember(
        workspace.id,
        workspace.meetingFrequency,
        workspace.meetingInterval,
        workspace.meetingIntervalUnit,
        workspace.nextMeetingDateMillis
    ) {
        mutableStateOf(buildReportPeriod(workspace, System.currentTimeMillis()))
    }
    var showAllPeriods by remember { mutableStateOf(false) }

    val filteredTransactions = remember(transactions, activePeriod, showAllPeriods) {
        if (showAllPeriods) {
            transactions
        } else {
            transactions.filter { tx ->
                val ts = resolveTransactionDateMillis(tx)
                ts != null && ts in activePeriod.startMillis..activePeriod.endMillis
            }
        }
    }

    val totalIncome = remember(filteredTransactions) {
        filteredTransactions.filter { it.txType == "pemasukan" }.sumOf { it.amount }
    }
    val totalExpense = remember(filteredTransactions) {
        filteredTransactions.filter { it.txType == "pengeluaran" }.sumOf { it.amount }
    }
    val slicePalette = listOf(
        Color(0xFF0B6B4F),
        Color(0xFFD9822B),
        Color(0xFF148A67),
        Color(0xFFC85A3A),
        Color(0xFF4F7CAC),
    )
    val categorySlices = remember(filteredTransactions) {
        filteredTransactions.groupBy { it.categoryName }
            .map { (name, list) ->
                val net = list.sumOf { if (it.txType == "pemasukan") it.amount else -it.amount }
                name to net.coerceAtLeast(0L)
            }
            .sortedByDescending { it.second }
            .mapIndexed { idx, (name, amt) ->
                CategorySlice(name, amt, slicePalette[idx % slicePalette.size])
            }
    }

    val arisanCategory = remember(categories) {
        categories.firstOrNull { it.categoryType == "arisan" }
    }
    val nonArisanCategories = remember(categories) {
        categories.filter { it.categoryType != "arisan" }
    }
    val reportPeriodLabel = if (showAllPeriods) "Semua Periode" else activePeriod.label
    val currentPeriod = remember { currentPeriodLabel() }
    var selectedCategoryId by remember(nonArisanCategories) {
        mutableStateOf(nonArisanCategories.firstOrNull()?.id)
    }
    val activeCategory = nonArisanCategories.firstOrNull { it.id == selectedCategoryId } ?: nonArisanCategories.firstOrNull()
    val categoryMembers = members

    Scaffold(
        floatingActionButton = {
            if (isOwner && selectedTab != 2) {
                FloatingActionButton(
                    onClick = {
                        when (selectedTab) {
                            0 -> showAddTxDialog = true
                            1 -> showAddCatDialog = true
                            3 -> showFabLoanDialog = true
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("finance_fab")
                ) {
                    Icon(
                        Icons.Outlined.Add,
                        contentDescription = when (selectedTab) {
                            0 -> "Catat kas atau pinjaman"
                            3 -> "Catat pinjaman anggota"
                            else -> "Tambah kategori iuran"
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { coroutineScope.launch { pagerState.animateScrollToPage(0) } },
                    text = { Text("Laporan", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("finance_tab_laporan")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { coroutineScope.launch { pagerState.animateScrollToPage(1) } },
                    text = { Text("Iuran", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("finance_tab_iuran")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { coroutineScope.launch { pagerState.animateScrollToPage(2) } },
                    text = { Text("Arisan", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("finance_tab_arisan")
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { coroutineScope.launch { pagerState.animateScrollToPage(3) } },
                    text = { Text("Pinjaman", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("finance_tab_pinjaman")
                )
            }

            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("finance_pager")
            ) { page ->
            when (page) {
                0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Box(modifier = Modifier.scrollReveal(index = 0)) {
                            ReportPeriodSelectorCard(
                                workspace = workspace,
                                activePeriod = activePeriod,
                                showAll = showAllPeriods,
                                onSelectShowAll = { showAllPeriods = it },
                                onPeriodChange = {
                                    activePeriod = it
                                    showAllPeriods = false
                                }
                            )
                        }
                    }
                    item {
                        FinanceSummaryChartCard(
                            totalIncome = totalIncome,
                            totalExpense = totalExpense,
                            categorySlices = categorySlices
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Buku Kas Transparan (${filteredTransactions.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedButton(
                                onClick = {
                                    val report = buildString {
                                        appendLine("LAPORAN KEUANGAN TRANSPARAN - ${workspace.name}")
                                        appendLine("Putaran #${workspace.currentRound} • Periode: $reportPeriodLabel")
                                        appendLine("Total Pemasukan: ${formatRupiah(totalIncome)}")
                                        appendLine("Total Pengeluaran: ${formatRupiah(totalExpense)}")
                                        appendLine("Saldo Bersih: ${formatRupiah(totalIncome - totalExpense)}")
                                        appendLine()
                                        appendLine("Rincian Kategori:")
                                        categorySlices.forEach {
                                            appendLine("- ${it.label}: ${formatRupiah(it.amount)}")
                                        }
                                    }
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, report)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Bagikan Laporan Keuangan"))
                                }
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Bagikan")
                            }
                        }
                    }
                    if (filteredTransactions.isEmpty()) {
                        item {
                            if (!showAllPeriods && transactions.isNotEmpty()) {
                                EmptyStateCard(
                                    icon = Icons.Outlined.AccountBalanceWallet,
                                    title = "Tidak Ada Transaksi di Periode Ini",
                                    subtitle = "Belum ada pemasukan atau pengeluaran yang tercatat untuk $reportPeriodLabel.",
                                    actionLabel = "Lihat Semua Periode",
                                    onAction = { showAllPeriods = true }
                                )
                            } else {
                                EmptyStateCard(
                                    icon = Icons.Outlined.AccountBalanceWallet,
                                    title = "Belum Ada Transaksi",
                                    subtitle = "Pemasukan otomatis masuk dari Catatan Iuran. Tekan tombol + untuk mencatat pengeluaran kas sesuai kategori iuran."
                                )
                            }
                        }
                    } else {
                        itemsIndexed(filteredTransactions, key = { _, tx -> tx.id }) { idx, tx ->
                            val isIncome = tx.txType == "pemasukan"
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
                                                if (isIncome) MaterialTheme.colorScheme.primaryContainer
                                                else MaterialTheme.colorScheme.tertiaryContainer
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isIncome) Icons.Outlined.ArrowDownward else Icons.Outlined.ArrowUpward,
                                            contentDescription = if (isIncome) "Pemasukan" else "Pengeluaran",
                                            tint = if (isIncome) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tx.description, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${tx.categoryName} • ${tx.dateLabel} • ${tx.recordedByName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = (if (isIncome) "+ " else "- ") + formatRupiah(tx.amount),
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                        color = if (isIncome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
                }
                1 -> {
                // Tab 1: Catatan Iuran Non-Arisan (Dana Sosial, Dana Kas, Kotak Infaq, dll.)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            nonArisanCategories.forEach { cat ->
                                FilterChip(
                                    selected = cat.id == activeCategory?.id,
                                    onClick = { selectedCategoryId = cat.id },
                                    label = { Text(cat.name) }
                                )
                            }
                        }
                    }
                    if (activeCategory != null) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().scrollReveal(index = 0)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = "${activeCategory.name} • $currentPeriod",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = buildString {
                                            append(if (activeCategory.mandatory) "Wajib" else "Sukarela")
                                            append(" • ")
                                            if (activeCategory.customAmount) {
                                                append("Nominal: Custom (diisi per anggota)")
                                            } else {
                                                append("Nominal: ${formatRupiah(activeCategory.defaultAmount)}")
                                            }
                                            val catTreasurers = treasurersForCategory(members, activeCategory.id)
                                            if (catTreasurers.isNotEmpty()) {
                                                append("\nBendahara: ${catTreasurers.joinToString(", ") { it.name }}")
                                            }
                                            if (activeCategory.description.isNotBlank()) {
                                                append("\n${activeCategory.description}")
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                        if (categoryMembers.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Outlined.AccountBalanceWallet,
                                    title = "Belum Ada Anggota",
                                    subtitle = "Tambahkan anggota terlebih dahulu untuk mulai mencatat status pembayaran iuran."
                                )
                            }
                        } else {
                            itemsIndexed(categoryMembers, key = { _, member -> member.id }) { idx, member ->
                                val payment = payments.firstOrNull {
                                    it.memberId == member.id && it.categoryId == activeCategory.id
                                }
                                val isPaid = payment?.status == "lunas"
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
                                        Icon(
                                            imageVector = if (isPaid) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                            contentDescription = if (isPaid) "Lunas" else "Belum bayar",
                                            tint = if (isPaid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(member.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                text = when {
                                                    isPaid -> "Lunas • ${formatRupiah(payment?.amount ?: activeCategory.defaultAmount)}" +
                                                        if (!payment?.note.isNullOrBlank()) "\n${payment?.note}" else ""
                                                    activeCategory.customAmount -> "Belum tercatat • Nominal custom"
                                                    else -> "Belum tercatat • ${formatRupiah(activeCategory.defaultAmount)}"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isPaid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (isOwner) {
                                            if (isPaid) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    if (activeCategory.customAmount) {
                                                        TextButton(
                                                            onClick = { customPayTarget = member to payment }
                                                        ) {
                                                            Text("Ubah")
                                                        }
                                                    }
                                                    TextButton(
                                                        onClick = {
                                                            onRecordPayment(
                                                                member, activeCategory,
                                                                payment?.period?.ifBlank { currentPeriod } ?: currentPeriod,
                                                                payment?.amount ?: activeCategory.defaultAmount,
                                                                "belum", "", payment?.id
                                                            )
                                                        }
                                                    ) {
                                                        Text("Batal")
                                                    }
                                                }
                                            } else {
                                                Button(
                                                    onClick = {
                                                        if (activeCategory.customAmount) {
                                                            customPayTarget = member to payment
                                                        } else {
                                                            onRecordPayment(
                                                                member, activeCategory, currentPeriod,
                                                                activeCategory.defaultAmount,
                                                                "lunas", "", payment?.id
                                                            )
                                                        }
                                                    }
                                                ) {
                                                    Text(if (activeCategory.customAmount) "Isi" else "Lunas")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        item {
                            EmptyStateCard(
                                icon = Icons.Outlined.AccountBalanceWallet,
                                title = "Belum Ada Kategori Iuran Non-Arisan",
                                subtitle = "Tambahkan kategori seperti Dana Sosial, Dana Kas, atau Kotak Infaq. Setoran arisan dikelola di tab Arisan."
                            )
                        }
                    }
                }
                }
                2 -> {
                // Tab 2: Catatan Arisan (terpisah dari Laporan Transparan)
                ArisanNotesTab(
                    workspace = workspace,
                    isOwner = isOwner,
                    members = members,
                    arisanCategory = arisanCategory,
                    payments = payments,
                    draws = draws,
                    onUpdateArisanAmount = onUpdateArisanAmount,
                    onEnsureArisanCategory = { amount ->
                        onAddCategory(
                            "Iuran Arisan Utama",
                            amount,
                            false,
                            true,
                            "arisan",
                            "Setoran rutin arisan (khusus Catatan Arisan, tidak masuk Laporan Transparan)."
                        )
                    },
                    onRecordPayment = onRecordPayment,
                    onMarkDrawReceived = onMarkDrawReceived,
                    onNavigateDraw = onNavigateDraw,
                )
                }
                else -> {
                // Tab 3: Pinjaman & Pengembalian Anggota
                LoansTab(
                    isOwner = isOwner,
                    members = members,
                    nonArisanCategories = nonArisanCategories,
                    loans = loans,
                    onRecordLoan = onRecordLoan,
                    onRecordRepayment = onRecordLoanRepayment,
                )
                }
            }
            }
        }
    }

    if (showFabLoanDialog) {
        RecordLoanDialog(
            members = members,
            nonArisanCategories = nonArisanCategories,
            onSave = { member, cat, amt, note ->
                onRecordLoan(member, cat, amt, note)
                showFabLoanDialog = false
            },
            onDismiss = { showFabLoanDialog = false }
        )
    }

    if (showAddTxDialog) {
        val activeLoans = remember(loans) { loans.filter { it.remainingAmount > 0L } }
        var txMode by remember { mutableIntStateOf(0) } // 0 = Penggunaan, 1 = Peminjaman, 2 = Pengembalian
        var catName by remember(nonArisanCategories) { mutableStateOf(nonArisanCategories.firstOrNull()?.name.orEmpty()) }
        var selectedLoanMember by remember { mutableStateOf<ArisanMember?>(null) }
        var selectedRepayLoan by remember { mutableStateOf<MemberLoan?>(null) }
        var desc by remember { mutableStateOf("") }
        var amountText by remember { mutableStateOf("") }
        val amt = amountText.toLongOrNull() ?: 0L

        AlertDialog(
            onDismissRequest = { showAddTxDialog = false },
            title = {
                Text(
                    when (txMode) {
                        1 -> "Catat Peminjaman Dana"
                        2 -> "Catat Pengembalian Pinjaman"
                        else -> "Catat Penggunaan Dana"
                    }
                )
            },
            text = {
                @OptIn(ExperimentalLayoutApi::class)
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = when (txMode) {
                            1 -> "Ketik nama anggota peminjam. Notifikasi kekurangan pinjaman dikirim otomatis ke akun terkait."
                            2 -> "Ketik nama peminjam yang mengembalikan dana. Status akan diperbarui menjadi Lunas (Nihil) atau sisa kekurangannya."
                            else -> "Setiap penggunaan dana dari iuran otomatis masuk laporan dan mengirim notifikasi ke grup."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = txMode == 0,
                            onClick = { txMode = 0 },
                            label = { Text("Penggunaan") },
                            modifier = Modifier.testTag("expense_type_usage_chip")
                        )
                        FilterChip(
                            selected = txMode == 1,
                            onClick = { txMode = 1 },
                            label = { Text("Peminjaman") },
                            modifier = Modifier.testTag("expense_type_loan_chip")
                        )
                        FilterChip(
                            selected = txMode == 2,
                            onClick = { txMode = 2 },
                            label = { Text("Pengembalian") },
                            modifier = Modifier.testTag("expense_type_repay_chip")
                        )
                    }

                    if (txMode == 2) {
                        ActiveLoanAutocompleteField(
                            activeLoans = activeLoans,
                            selectedLoan = selectedRepayLoan,
                            onSelectLoan = { picked ->
                                selectedRepayLoan = picked
                                amountText = ""
                            }
                        )
                        val curLoan = selectedRepayLoan
                        if (curLoan != null) {
                            FilterChip(
                                selected = amt == curLoan.remainingAmount,
                                onClick = { amountText = curLoan.remainingAmount.toString() },
                                label = { Text("Lunasi Semua (${formatRupiah(curLoan.remainingAmount)})") }
                            )
                            OutlinedTextField(
                                value = amountText,
                                onValueChange = { amountText = it.filter(Char::isDigit).take(10) },
                                label = { Text("Nominal Pengembalian (Rp)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                isError = amt > curLoan.remainingAmount,
                                supportingText = {
                                    when {
                                        amt > curLoan.remainingAmount ->
                                            Text("Melebihi sisa kekurangan (${formatRupiah(curLoan.remainingAmount)})")
                                        amt > 0L && amt == curLoan.remainingAmount ->
                                            Text("Kekurangan menjadi: Nihil (Lunas)", color = MaterialTheme.colorScheme.primary)
                                        amt > 0L ->
                                            Text("Sisa kekurangan: ${formatRupiah(curLoan.remainingAmount - amt)}")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = desc,
                                onValueChange = { desc = it.take(180) },
                                label = { Text("Catatan (opsional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        if (txMode == 1) {
                            MemberAutocompleteField(
                                members = members,
                                selectedMember = selectedLoanMember,
                                onSelectMember = { selectedLoanMember = it }
                            )
                        }
                        if (nonArisanCategories.isEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Belum ada kategori di Catatan Iuran (non-arisan). Tambahkan jenis iuran terlebih dahulu sebelum mencatat pengeluaran.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        } else {
                            Text(
                                text = "Kategori (sesuai Catatan Iuran)",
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
                                        label = { Text(cat.name) },
                                        modifier = Modifier.testTag("expense_cat_chip_${cat.id}")
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = desc,
                            onValueChange = { desc = it.take(200) },
                            label = { Text(if (txMode == 1) "Keperluan / Catatan (opsional)" else "Keterangan Penggunaan") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it.filter(Char::isDigit).take(10) },
                            label = { Text("Nominal (Rp)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                val canSave = when (txMode) {
                    1 -> selectedLoanMember != null && nonArisanCategories.isNotEmpty() && catName.isNotBlank() && amt > 0L
                    2 -> selectedRepayLoan != null && amt in 1L..(selectedRepayLoan?.remainingAmount ?: 0L)
                    else -> nonArisanCategories.isNotEmpty() && catName.isNotBlank() && desc.isNotBlank() && amt > 0L
                }
                Button(
                    onClick = {
                        when (txMode) {
                            1 -> selectedLoanMember?.let { onRecordLoan(it, catName, amt, desc) }
                            2 -> selectedRepayLoan?.let { onRecordLoanRepayment(it, amt, desc) }
                            else -> onAddExpense(catName, desc, amt, false)
                        }
                        showAddTxDialog = false
                    },
                    enabled = canSave,
                    modifier = Modifier.testTag("expense_save_button")
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showAddTxDialog = false }) { Text("Batal") }
            }
        )
    }

    if (showAddCatDialog) {
        var name by remember { mutableStateOf("") }
        var isCustomAmount by remember { mutableStateOf(false) }
        var amtText by remember { mutableStateOf("25000") }
        var catType by remember { mutableStateOf("sosial") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddCatDialog = false },
            title = { Text("Tambah Jenis Iuran Baru") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(60) },
                        label = { Text("Nama Iuran (mis. Iuran Kematian)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !isCustomAmount,
                            onClick = { isCustomAmount = false },
                            label = { Text("Nominal Tetap") }
                        )
                        FilterChip(
                            selected = isCustomAmount,
                            onClick = { isCustomAmount = true },
                            label = { Text("Custom / Berbeda") },
                            modifier = Modifier.testTag("cat_custom_amount_chip")
                        )
                    }
                    if (!isCustomAmount) {
                        OutlinedTextField(
                            value = amtText,
                            onValueChange = { amtText = it.filter(Char::isDigit).take(9) },
                            label = { Text("Nominal Default (Rp)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Nominal bebas/berbeda: pengurus wajib mengisi nominal secara manual pada setiap anggota saat mencatat pembayaran.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("arisan" to "Arisan", "sosial" to "Sosial", "kas" to "Kas", "lainnya" to "Lainnya")
                            .forEach { (k, label) ->
                                FilterChip(
                                    selected = catType == k,
                                    onClick = { catType = k },
                                    label = { Text(label) }
                                )
                            }
                    }
                    if (catType == "arisan") {
                        Text(
                            text = "Catatan Arisan dikelola di tab Arisan dan tidak masuk ke Laporan Transparan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it.take(180) },
                        label = { Text("Keterangan (opsional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddCategory(
                            name,
                            if (isCustomAmount) 0L else (amtText.toLongOrNull() ?: 0L),
                            isCustomAmount,
                            true,
                            catType,
                            desc
                        )
                        showAddCatDialog = false
                    },
                    enabled = name.isNotBlank() && (isCustomAmount || (amtText.toLongOrNull() ?: 0L) >= 0L)
                ) { Text("Tambah") }
            },
            dismissButton = {
                TextButton(onClick = { showAddCatDialog = false }) { Text("Batal") }
            }
        )
    }

    customPayTarget?.let { (member, existingPayment) ->
        val cat = activeCategory
        if (cat != null) {
            var amountInput by remember(member.id, existingPayment?.id) {
                mutableStateOf(
                    existingPayment?.amount?.takeIf { it > 0L }?.toString().orEmpty()
                )
            }
            var noteInput by remember(member.id, existingPayment?.id) {
                mutableStateOf(existingPayment?.note.orEmpty())
            }
            val parsedAmount = amountInput.toLongOrNull() ?: 0L
            AlertDialog(
                onDismissRequest = { customPayTarget = null },
                title = { Text("Nominal Iuran • ${member.name}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "${cat.name} • $currentPeriod",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = amountInput,
                            onValueChange = { amountInput = it.filter(Char::isDigit).take(10) },
                            label = { Text("Nominal Pembayaran (Rp)") },
                            placeholder = { Text("Masukkan nominal") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("custom_dues_amount_input")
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
                                cat,
                                existingPayment?.period?.ifBlank { currentPeriod } ?: currentPeriod,
                                parsedAmount,
                                "lunas",
                                noteInput,
                                existingPayment?.id
                            )
                            customPayTarget = null
                        },
                        enabled = parsedAmount > 0L,
                        modifier = Modifier.testTag("custom_dues_save_button")
                    ) { Text("Simpan Lunas") }
                },
                dismissButton = {
                    TextButton(onClick = { customPayTarget = null }) { Text("Batal") }
                }
            )
        }
    }
}
