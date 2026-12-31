package com.example.ui.members

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import kotlinx.coroutines.launch
import androidx.compose.ui.text.input.KeyboardType
import com.example.data.ArisanMember
import com.example.data.DrawRecord
import com.example.data.DuesCategory
import com.example.data.JoinRequest
import com.example.ui.components.CommitteeRoleEditor
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InitialAvatar
import com.example.ui.components.effectiveRoleLabel
import com.example.ui.components.isCommitteeMember
import com.example.ui.components.scrollReveal
import com.example.ui.components.treasurerCategoryNames

@Composable
fun MembersScreen(
    isOwner: Boolean,
    currentUserId: String,
    members: List<ArisanMember>,
    categories: List<DuesCategory>,
    draws: List<DrawRecord> = emptyList(),
    currentRound: Long = 1L,
    joinRequests: List<JoinRequest>,
    onOpenClaimMembers: () -> Unit,
    onToggleClaim: (member: ArisanMember, claim: Boolean) -> Unit,
    onAddMember: (
        name: String,
        contactLabel: String,
        role: String,
        slotNumber: Long,
        joinArisan: Boolean,
        committeeRole: String,
        treasurerCategoryIds: List<String>,
    ) -> Unit,
    onUpdateMemberSettings: (
        member: ArisanMember,
        joinArisan: Boolean,
        role: String,
        committeeRole: String,
        treasurerCategoryIds: List<String>,
        wonCurrentCycle: Boolean?,
        lastWonRound: Long?,
        winCount: Long?,
        syncWorkspaceRoundTo: Long?,
    ) -> Unit,
    onDeleteMember: (member: ArisanMember) -> Unit,
    onApproveRequest: (JoinRequest) -> Unit,
    onRejectRequest: (JoinRequest) -> Unit,
) {
    val memberTabs = listOf(
        "semua" to "Semua (${members.size})",
        "arisan" to "Ikut Arisan (${members.count { it.joinArisan }})",
        "iuran" to "Hanya Iuran (${members.count { !it.joinArisan }})",
        "belum" to "Belum (${members.count { it.joinArisan && !it.wonCurrentCycle }})",
        "sudah" to "Menang (${members.count { it.joinArisan && it.wonCurrentCycle }})",
    )
    var search by remember { mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { memberTabs.size })
    val selectedTab = pagerState.currentPage
    var showAddDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ArisanMember?>(null) }
    var editParticipationTarget by remember { mutableStateOf<ArisanMember?>(null) }

    Scaffold(
        floatingActionButton = {
            if (isOwner) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_member_fab")
                ) {
                    Icon(Icons.Outlined.PersonAdd, contentDescription = "Tambah anggota")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Cari nama atau blok rumah...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)
            )

            PrimaryScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 16.dp
            ) {
                memberTabs.forEachIndexed { index, (key, label) ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { coroutineScope.launch { pagerState.animateScrollToPage(index) } },
                        text = {
                            Text(
                                text = label,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.testTag("members_tab_$key")
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("members_pager")
            ) { page ->
                val pageFilter = memberTabs[page].first
                val filtered = remember(members, search, pageFilter) {
                    members.filter { m ->
                        val matchQuery = search.isBlank() || m.name.contains(search, ignoreCase = true) ||
                            m.contactLabel.contains(search, ignoreCase = true)
                        val matchFilter = when (pageFilter) {
                            "arisan" -> m.joinArisan
                            "iuran" -> !m.joinArisan
                            "belum" -> m.joinArisan && !m.wonCurrentCycle
                            "sudah" -> m.joinArisan && m.wonCurrentCycle
                            else -> true
                        }
                        matchQuery && matchFilter
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isOwner && joinRequests.isNotEmpty() && page == 0) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth().scrollReveal(index = 0)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Permintaan Bergabung (${joinRequests.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    joinRequests.forEach { req ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(req.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                if (req.note.isNotBlank()) {
                                                    Text(req.note, style = MaterialTheme.typography.bodySmall)
                                                }
                                            }
                                            Row {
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
                            }
                        }
                    }

                    if (page == 0) {
                        item {
                            val myLinked = remember(members, currentUserId) {
                                members.filter { it.linkedUid == currentUserId }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth().scrollReveal(index = 0)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.ManageAccounts,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Nama Anggota Milik Akun Saya",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = if (myLinked.isNotEmpty()) {
                                                "Terhubung (${myLinked.size}): " + myLinked.joinToString(", ") { it.name }
                                            } else {
                                                "Anda terdaftar sebagai anggota grup. Jika ikut arisan, pilih nama yang sudah diatur oleh pengurus agar terhubung ke akun Anda."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = onOpenClaimMembers,
                                        modifier = Modifier.testTag("members_claim_banner_button")
                                    ) {
                                        Text(if (myLinked.isEmpty()) "Pilih" else "Atur")
                                    }
                                }
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Outlined.Groups,
                                title = "Anggota Tidak Ditemukan",
                                subtitle = if (members.isEmpty()) "Tambahkan daftar anggota arisan agar bisa ikut kocokan dan pencatatan iuran."
                                else "Coba ubah kata kunci pencarian atau geser ke tab status lain."
                            )
                        }
                    } else {
                        itemsIndexed(filtered, key = { _, member -> member.id }) { idx, member ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth().scrollReveal(index = idx)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            InitialAvatar(
                                name = member.name,
                                containerColor = if (member.wonCurrentCycle) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.primaryContainer,
                                contentColor = if (member.wonCurrentCycle) MaterialTheme.colorScheme.onSecondaryContainer
                                else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = member.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (member.linkedUid == currentUserId) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primary,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                "Saya",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (member.isCommitteeMember()) {
                                        Surface(
                                            color = if (member.committeeRole == "bendahara") MaterialTheme.colorScheme.secondaryContainer
                                            else MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                member.effectiveRoleLabel(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (member.committeeRole == "bendahara") MaterialTheme.colorScheme.onSecondaryContainer
                                                else MaterialTheme.colorScheme.onPrimaryContainer,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "No. ${member.slotNumber}" + if (member.contactLabel.isNotBlank()) " • ${member.contactLabel}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (member.committeeRole == "bendahara") {
                                    val catNames = treasurerCategoryNames(member, categories)
                                    Text(
                                        text = if (catNames.isNotEmpty()) "Tugas: ${catNames.joinToString(", ")}"
                                        else "Tugas bendahara: Belum dipilih",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                if (!member.joinArisan) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "Hanya Iuran • Tidak ikut arisan",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                } else if (member.wonCurrentCycle) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.EmojiEvents,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Sudah dapat" + if (member.lastWonRound > 0) " (Putaran #${member.lastWonRound})" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "Ikut Arisan • Siap dikocok",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (isOwner) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { editParticipationTarget = member },
                                        modifier = Modifier.testTag("edit_member_arisan_${member.id}")
                                    ) {
                                        Icon(
                                            Icons.Outlined.Edit,
                                            contentDescription = "Atur kepesertaan arisan",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(onClick = { deleteTarget = member }) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = "Hapus anggota",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else if (member.linkedUid.isBlank() || member.linkedUid == currentUserId) {
                                val isMine = member.linkedUid == currentUserId
                                TextButton(
                                    onClick = { onToggleClaim(member, !isMine) },
                                    modifier = Modifier.testTag("member_claim_toggle_${member.id}")
                                ) {
                                    Text(if (isMine) "Lepas" else "Ini Saya")
                                }
                            }
                        }
                    }
                }
            }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var label by remember { mutableStateOf("") }
        var role by remember { mutableStateOf("anggota") }
        var committeeRole by remember { mutableStateOf("") }
        var treasurerCatIds by remember { mutableStateOf<List<String>>(emptyList()) }
        var joinArisan by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Tambah Anggota Grup") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(80) },
                        label = { Text("Nama Lengkap") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it.take(40) },
                        label = { Text("Blok / Keterangan (opsional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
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
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = "Ikut Arisan",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (joinArisan) {
                                        "Ikut kocokan undian & iuran arisan serta iuran lainnya."
                                    } else {
                                        "Tidak ikut kocokan/iuran arisan, hanya ikut iuran grup lainnya."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = joinArisan,
                                onCheckedChange = { joinArisan = it },
                                modifier = Modifier.testTag("add_member_join_arisan_switch")
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val nextSlot = (members.maxOfOrNull { it.slotNumber } ?: 0L) + 1L
                        onAddMember(
                            name,
                            label,
                            role,
                            nextSlot,
                            joinArisan,
                            committeeRole,
                            treasurerCatIds,
                        )
                        showAddDialog = false
                    },
                    enabled = name.trim().isNotEmpty()
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Batal") }
            }
        )
    }

    editParticipationTarget?.let { member ->
        val maxDrawRound = remember(draws) { draws.maxOfOrNull { it.roundNumber } ?: 0L }
        val maxOtherMemberRound = remember(members, member.id) {
            members.filter { it.id != member.id && it.joinArisan && it.wonCurrentCycle && it.lastWonRound > 0L }
                .maxOfOrNull { it.lastWonRound } ?: 0L
        }
        val baseLastRecordedRound = maxOf(maxDrawRound, maxOtherMemberRound)
        val suggestedRound = (baseLastRecordedRound + 1L).coerceIn(1L, 1000L)

        var joinArisan by remember(member.id, member.joinArisan) { mutableStateOf(member.joinArisan) }
        var wonCurrentCycle by remember(member.id, member.wonCurrentCycle) { mutableStateOf(member.wonCurrentCycle) }
        var wonRoundText by remember(member.id, member.lastWonRound) {
            mutableStateOf(
                if (member.lastWonRound > 0L) member.lastWonRound.toString()
                else suggestedRound.toString()
            )
        }
        var syncNextRound by remember(member.id) { mutableStateOf(true) }
        var role by remember(member.id, member.role) { mutableStateOf(member.role) }
        var committeeRole by remember(member.id, member.committeeRole) { mutableStateOf(member.committeeRole) }
        var treasurerCatIds by remember(member.id, member.treasurerCategoryIds) {
            mutableStateOf(member.treasurerCategoryIds)
        }

        val parsedWonRound = wonRoundText.toLongOrNull()?.takeIf { it in 1L..1000L }
        val effectiveWon = joinArisan && wonCurrentCycle
        val effectiveMemberRound = if (effectiveWon) (parsedWonRound ?: 0L) else 0L
        val projectedLastRecorded = maxOf(baseLastRecordedRound, effectiveMemberRound)
        val projectedNextRound = (projectedLastRecorded + 1L).coerceIn(1L, 1000L)
        val canSave = !effectiveWon || parsedWonRound != null

        AlertDialog(
            onDismissRequest = { editParticipationTarget = null },
            title = { Text("Atur Anggota • ${member.name}") },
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
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = "Ikut Arisan",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (joinArisan) "Masuk kocokan & iuran arisan"
                                    else "Hanya iuran (tidak ikut kocokan & iuran arisan)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = joinArisan,
                                onCheckedChange = { checked ->
                                    joinArisan = checked
                                    if (!checked) wonCurrentCycle = false
                                },
                                modifier = Modifier.testTag("edit_member_join_arisan_switch")
                            )
                        }
                    }

                    if (joinArisan) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text(
                                            text = "Sudah Dapat Arisan",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = if (wonCurrentCycle) "Tercatat sudah menang pada siklus ini"
                                            else "Belum menang • tetap masuk kocokan",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = wonCurrentCycle,
                                        onCheckedChange = { checked ->
                                            wonCurrentCycle = checked
                                            if (checked && wonRoundText.toLongOrNull() !in 1L..1000L) {
                                                wonRoundText = suggestedRound.toString()
                                            }
                                        },
                                        modifier = Modifier.testTag("edit_member_won_switch")
                                    )
                                }

                                if (wonCurrentCycle) {
                                    OutlinedTextField(
                                        value = wonRoundText,
                                        onValueChange = { input ->
                                            wonRoundText = input.filter(Char::isDigit).take(4)
                                        },
                                        label = { Text("Putaran Dapat (Kustom 1–1000)") },
                                        placeholder = { Text(suggestedRound.toString()) },
                                        singleLine = true,
                                        isError = parsedWonRound == null,
                                        supportingText = {
                                            Text(
                                                if (parsedWonRound == null) "Masukkan angka 1 sampai 1000."
                                                else "Putaran terakhir tercatat lainnya: " +
                                                    if (baseLastRecordedRound > 0L) "#$baseLastRecordedRound" else "Belum ada"
                                            )
                                        },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("edit_member_won_round_input")
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text(
                                            text = "Sesuaikan Putaran Berikutnya",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = if (syncNextRound) {
                                                if (projectedLastRecorded > 0L) {
                                                    "Putaran terakhir #$projectedLastRecorded → selanjutnya #$projectedNextRound"
                                                } else {
                                                    "Putaran selanjutnya diatur ke #$projectedNextRound"
                                                }
                                            } else {
                                                "Biarkan putaran tetap di #$currentRound"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = syncNextRound,
                                        onCheckedChange = { syncNextRound = it },
                                        modifier = Modifier.testTag("edit_member_sync_round_switch")
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalWon = effectiveWon
                        val finalLastWonRound = if (finalWon) (parsedWonRound ?: 1L) else 0L
                        val finalWinCount = when {
                            finalWon && !member.wonCurrentCycle -> (member.winCount + 1L).coerceAtMost(500L)
                            !finalWon && member.wonCurrentCycle -> (member.winCount - 1L).coerceAtLeast(0L)
                            else -> member.winCount
                        }
                        val nextRoundUpdate = if (
                            joinArisan &&
                            syncNextRound &&
                            (wonCurrentCycle != member.wonCurrentCycle ||
                                finalLastWonRound != member.lastWonRound ||
                                projectedNextRound != currentRound)
                        ) {
                            projectedNextRound
                        } else {
                            null
                        }
                        onUpdateMemberSettings(
                            member,
                            joinArisan,
                            role,
                            committeeRole,
                            treasurerCatIds,
                            finalWon,
                            finalLastWonRound,
                            finalWinCount,
                            nextRoundUpdate,
                        )
                        editParticipationTarget = null
                    },
                    enabled = canSave,
                    modifier = Modifier.testTag("save_member_arisan_button")
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { editParticipationTarget = null }) { Text("Batal") }
            }
        )
    }

    deleteTarget?.let { member ->
        ConfirmActionDialog(
            title = "Hapus Anggota?",
            message = "Yakin ingin menghapus ${member.name} dari daftar anggota grup?",
            confirmText = "Hapus",
            isDestructive = true,
            onConfirm = { onDeleteMember(member) },
            onDismiss = { deleteTarget = null }
        )
    }
}
