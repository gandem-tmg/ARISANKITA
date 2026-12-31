package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActivityNotification
import com.example.data.Announcement
import com.example.data.ArisanMember
import com.example.data.ArisanRepository
import com.example.data.ChatMessage
import com.example.data.ChatThread
import com.example.data.CustomMenu
import com.example.data.DrawRecord
import com.example.data.DuesCategory
import com.example.data.DuesPayment
import com.example.data.FinanceTransaction
import com.example.data.JoinRequest
import com.example.data.MemberLoan
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.Workspace
import com.example.data.friendlyIndonesianError
import com.example.ui.components.MeetingScheduleConfig
import com.example.ui.components.computeNextMeetingMillis
import com.example.ui.components.formatMeetingDate
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ArisanViewModel(
    private val repository: ArisanRepository,
    val currentUserId: String,
    val currentUserName: String,
    val currentUserEmail: String,
    val currentUserPhotoUrl: String = "",
) : ViewModel() {

    private val _selectedWorkspaceId = MutableStateFlow<String?>(null)
    val selectedWorkspaceId: StateFlow<String?> = _selectedWorkspaceId.asStateFlow()

    private val _selectedChatThreadId = MutableStateFlow<String?>(null)
    val selectedChatThreadId: StateFlow<String?> = _selectedChatThreadId.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessage = _snackbarMessage.asSharedFlow()

    private val _newAnnouncementEvent = MutableSharedFlow<Announcement>(extraBufferCapacity = 4)
    val newAnnouncementEvent = _newAnnouncementEvent.asSharedFlow()

    private val _newActivityEvent = MutableSharedFlow<ActivityNotification>(extraBufferCapacity = 8)
    val newActivityEvent = _newActivityEvent.asSharedFlow()

    private var seenAnnouncementIds: Set<String>? = null
    private var seenNotificationIds: Set<String>? = null

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserName, currentUserEmail, currentUserPhotoUrl)
        }
    }

    private fun <T> Flow<T>.toUiState(tag: String, fallback: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(tag, "Stream error", rootError)
                emit(UiState.Error(friendlyIndonesianError(rootError).ifBlank { fallback }))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .toUiState("ProfileVM", "Gagal memuat profil.")

    val workspaces: StateFlow<UiState<List<Workspace>>> =
        repository.observeWorkspaces(currentUserId)
            .toUiState("WorkspaceVM", "Gagal memuat grup arisan.")

    val activeWorkspace: StateFlow<Workspace?> =
        combine(workspaces, _selectedWorkspaceId) { wsState, selectedId ->
            val list = (wsState as? UiState.Success)?.data.orEmpty()
            list.firstOrNull { it.id == selectedId } ?: list.firstOrNull()
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    val isWorkspaceOwner: StateFlow<Boolean> =
        activeWorkspace.map { ws -> ws?.ownerId == currentUserId }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    private fun <T> observeForActiveWorkspace(
        tag: String,
        fallback: String,
        provider: (Workspace) -> Flow<List<T>>,
    ): StateFlow<UiState<List<T>>> =
        activeWorkspace.flatMapLatest { ws ->
            if (ws == null) flowOf(emptyList())
            else provider(ws)
        }.toUiState(tag, fallback)

    val members: StateFlow<UiState<List<ArisanMember>>> =
        observeForActiveWorkspace("MembersVM", "Gagal memuat anggota.") { ws ->
            repository.observeMembers(ws.id, currentUserId)
        }

    val duesCategories: StateFlow<UiState<List<DuesCategory>>> =
        observeForActiveWorkspace("CatsVM", "Gagal memuat kategori iuran.") { ws ->
            repository.observeDuesCategories(ws.id, currentUserId)
        }

    val duesPayments: StateFlow<UiState<List<DuesPayment>>> =
        observeForActiveWorkspace("PaysVM", "Gagal memuat catatan iuran.") { ws ->
            repository.observeDuesPayments(ws.id, currentUserId)
        }

    val transactions: StateFlow<UiState<List<FinanceTransaction>>> =
        observeForActiveWorkspace("TxVM", "Gagal memuat laporan keuangan.") { ws ->
            repository.observeTransactions(ws.id, currentUserId)
        }

    val loans: StateFlow<UiState<List<MemberLoan>>> =
        observeForActiveWorkspace("LoansVM", "Gagal memuat catatan pinjaman.") { ws ->
            repository.observeLoans(ws.id, currentUserId)
        }

    val draws: StateFlow<UiState<List<DrawRecord>>> =
        observeForActiveWorkspace("DrawsVM", "Gagal memuat riwayat undian.") { ws ->
            repository.observeDraws(ws.id, currentUserId)
        }

    val announcements: StateFlow<UiState<List<Announcement>>> =
        activeWorkspace.flatMapLatest { ws ->
            if (ws == null) flowOf(emptyList())
            else repository.observeAnnouncements(ws.id, currentUserId)
                .map { list ->
                    val currentIds = list.map { it.id }.toSet()
                    val previous = seenAnnouncementIds
                    if (previous != null) {
                        list.firstOrNull { it.id !in previous && it.priority == "penting" }?.let { ann ->
                            _newAnnouncementEvent.tryEmit(ann)
                        }
                    }
                    seenAnnouncementIds = currentIds
                    list
                }
        }.toUiState("AnnVM", "Gagal memuat pengumuman.")

    val customMenus: StateFlow<UiState<List<CustomMenu>>> =
        observeForActiveWorkspace("MenusVM", "Gagal memuat menu tambahan.") { ws ->
            repository.observeCustomMenus(ws.id, currentUserId)
        }

    val notifications: StateFlow<UiState<List<ActivityNotification>>> =
        activeWorkspace.flatMapLatest { ws ->
            if (ws == null) flowOf(emptyList())
            else repository.observeNotifications(ws.id, currentUserId)
                .map { list ->
                    val currentIds = list.map { it.id }.toSet()
                    val previous = seenNotificationIds
                    if (previous != null) {
                        val linkedIds = (members.value as? UiState.Success)?.data
                            ?.filter { it.linkedUid == currentUserId }
                            ?.map { it.id }
                            ?.toSet()
                            .orEmpty()
                        list.firstOrNull { notif ->
                            notif.id !in previous && (
                                notif.targetUid.isBlank() ||
                                    notif.targetUid == currentUserId ||
                                    (notif.targetMemberId.isNotBlank() && notif.targetMemberId in linkedIds)
                                )
                        }?.let { notif ->
                            _newActivityEvent.tryEmit(notif)
                        }
                    }
                    seenNotificationIds = currentIds
                    list
                }
        }.toUiState("NotifVM", "Gagal memuat notifikasi.")

    val joinRequests: StateFlow<UiState<List<JoinRequest>>> =
        activeWorkspace.flatMapLatest { ws ->
            if (ws == null || ws.ownerId != currentUserId) flowOf(emptyList())
            else repository.observeJoinRequests(ws.id, currentUserId)
        }.toUiState("JoinReqVM", "Gagal memuat permintaan gabung.")

    val chatThreads: StateFlow<UiState<List<ChatThread>>> =
        activeWorkspace.flatMapLatest { ws ->
            if (ws == null) flowOf(emptyList())
            else repository.observeChatThreads(ws.id, currentUserId, ws.ownerId == currentUserId)
        }.toUiState("ChatThreadsVM", "Gagal memuat daftar pesan.")

    val activeChatMessages: StateFlow<UiState<List<ChatMessage>>> =
        combine(activeWorkspace, _selectedChatThreadId) { ws, threadId ->
            ws to (if (ws?.ownerId == currentUserId) threadId else currentUserId)
        }.flatMapLatest { (ws, threadId) ->
            if (ws == null || threadId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeChatMessages(ws.id, threadId, currentUserId, ws.ownerId == currentUserId)
        }.toUiState("ChatMsgVM", "Gagal memuat percakapan.")

    fun selectWorkspace(id: String) {
        seenAnnouncementIds = null
        seenNotificationIds = null
        _selectedWorkspaceId.value = id
        _selectedChatThreadId.value = null
    }

    fun selectChatThread(memberUid: String?) {
        _selectedChatThreadId.value = memberUid
    }

    fun notifyMessage(msg: String) {
        _snackbarMessage.tryEmit(msg)
    }

    fun updateUserProfile(
        displayName: String,
        phone: String,
        photoUrl: String,
        onDone: () -> Unit = {},
    ) {
        runMutation("Profil berhasil diperbarui.", onSuccess = onDone) {
            repository.updateUserProfile(displayName, phone, photoUrl)
        }
    }

    private fun runMutation(
        successMsg: String,
        onSuccess: (() -> Unit)? = null,
        action: suspend () -> Result<Unit>,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = action()
            _isBusy.value = false
            result.onSuccess {
                if (successMsg.isNotBlank()) _snackbarMessage.tryEmit(successMsg)
                onSuccess?.invoke()
            }.onFailure { err ->
                _snackbarMessage.tryEmit(friendlyIndonesianError(err))
            }
        }
    }

    fun createWorkspace(
        name: String,
        description: String,
        inviteCode: String,
        scheduleConfig: MeetingScheduleConfig,
        location: String,
        arisanAmount: Long,
        seedStarter: Boolean,
        iconUrl: String = "",
        onCreated: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createWorkspace(
                name = name,
                description = description,
                inviteCodeRaw = inviteCode,
                meetingSchedule = scheduleConfig.scheduleLabel,
                meetingLocation = location,
                meetingFrequency = scheduleConfig.frequency,
                meetingInterval = scheduleConfig.interval,
                meetingIntervalUnit = scheduleConfig.intervalUnit,
                nextMeetingDateMillis = scheduleConfig.nextMeetingDateMillis,
                nextMeetingTime = scheduleConfig.nextMeetingTime,
                nextMeetingHost = scheduleConfig.nextMeetingHost,
                nextMeetingNotes = scheduleConfig.nextMeetingNotes,
                arisanAmount = arisanAmount,
                ownerName = currentUserName,
                seedStarterData = seedStarter,
                iconUrl = iconUrl,
            )
            _isBusy.value = false
            res.onSuccess { wsId ->
                _selectedWorkspaceId.value = wsId
                _snackbarMessage.tryEmit("Grup arisan berhasil dibuat!")
                onCreated()
            }.onFailure { err ->
                _snackbarMessage.tryEmit(friendlyIndonesianError(err))
            }
        }
    }

    fun deleteWorkspace(
        workspace: Workspace,
        onDeleted: (deletedActive: Boolean) -> Unit = {},
    ) {
        val wasActive = activeWorkspace.value?.id == workspace.id
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteWorkspace(workspace)
            _isBusy.value = false
            res.onSuccess {
                if (_selectedWorkspaceId.value == workspace.id || wasActive) {
                    _selectedWorkspaceId.value = null
                    seenAnnouncementIds = null
                    seenNotificationIds = null
                    _selectedChatThreadId.value = null
                }
                _snackbarMessage.tryEmit("Grup \"${workspace.name}\" berhasil dihapus.")
                onDeleted(wasActive)
            }.onFailure { err ->
                _snackbarMessage.tryEmit(friendlyIndonesianError(err))
            }
        }
    }

    fun updateWorkspaceSettings(
        name: String,
        description: String,
        scheduleConfig: MeetingScheduleConfig,
        location: String,
        arisanAmount: Long,
        iconUrl: String? = null,
    ) {
        val ws = activeWorkspace.value ?: return
        runMutation("Pengaturan grup & jadwal disimpan.") {
            repository.updateWorkspaceSettings(
                workspaceId = ws.id,
                name = name,
                description = description,
                meetingSchedule = scheduleConfig.scheduleLabel,
                meetingLocation = location,
                meetingFrequency = scheduleConfig.frequency,
                meetingInterval = scheduleConfig.interval,
                meetingIntervalUnit = scheduleConfig.intervalUnit,
                nextMeetingDateMillis = scheduleConfig.nextMeetingDateMillis,
                nextMeetingTime = scheduleConfig.nextMeetingTime,
                nextMeetingHost = scheduleConfig.nextMeetingHost,
                nextMeetingNotes = scheduleConfig.nextMeetingNotes,
                arisanAmount = arisanAmount,
                iconUrl = iconUrl,
            )
        }
    }

    fun updateMeetingSchedule(
        scheduleConfig: MeetingScheduleConfig,
        location: String,
    ) {
        val ws = activeWorkspace.value ?: return
        runMutation("Jadwal pertemuan diperbarui.") {
            repository.updateWorkspaceSettings(
                workspaceId = ws.id,
                name = ws.name,
                description = ws.description,
                meetingSchedule = scheduleConfig.scheduleLabel,
                meetingLocation = location.ifBlank { ws.meetingLocation },
                meetingFrequency = scheduleConfig.frequency,
                meetingInterval = scheduleConfig.interval,
                meetingIntervalUnit = scheduleConfig.intervalUnit,
                nextMeetingDateMillis = scheduleConfig.nextMeetingDateMillis,
                nextMeetingTime = scheduleConfig.nextMeetingTime,
                nextMeetingHost = scheduleConfig.nextMeetingHost,
                nextMeetingNotes = scheduleConfig.nextMeetingNotes,
                arisanAmount = ws.arisanAmount,
            )
        }
    }

    fun advanceNextMeeting() {
        val ws = activeWorkspace.value ?: return
        val nextMillis = computeNextMeetingMillis(
            baseMillis = ws.nextMeetingDateMillis,
            frequency = ws.meetingFrequency,
            interval = ws.meetingInterval,
            unit = ws.meetingIntervalUnit,
        )
        runMutation("Pertemuan berikutnya dijadwalkan: ${formatMeetingDate(nextMillis)}") {
            repository.updateNextMeetingDate(ws.id, nextMillis)
        }
    }

    private var lastSyncedMemberUidsSignature: String? = null
    private var lastSelfSyncedWorkspaceId: String? = null

    fun syncMemberUidsIfNeeded(workspace: Workspace) {
        if (workspace.ownerId != currentUserId || workspace.memberUids.isEmpty()) return
        val sig = "${workspace.id}:${workspace.memberUids.sorted().joinToString(",")}"
        if (sig == lastSyncedMemberUidsSignature) return
        lastSyncedMemberUidsSignature = sig
        viewModelScope.launch {
            repository.syncMemberUidsAcrossSubcollections(workspace)
        }
    }

    fun syncSelfMemberUidsIfNeeded(workspace: Workspace) {
        if (workspace.ownerId == currentUserId || workspace.id == lastSelfSyncedWorkspaceId) return
        lastSelfSyncedWorkspaceId = workspace.id
        viewModelScope.launch {
            repository.syncSelfIntoWorkspaceSubcollections(workspace.id, workspace.ownerId)
        }
    }

    fun requestJoinWorkspace(code: String, onJoined: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.joinWorkspaceDirectly(code)
            _isBusy.value = false
            res.onSuccess { (wsId, wsName) ->
                seenAnnouncementIds = null
                seenNotificationIds = null
                lastSelfSyncedWorkspaceId = wsId
                _selectedWorkspaceId.value = wsId
                _selectedChatThreadId.value = null
                _snackbarMessage.tryEmit("Berhasil bergabung sebagai anggota grup \"$wsName\"!")
                onJoined(wsName)
            }.onFailure { err ->
                _snackbarMessage.tryEmit(friendlyIndonesianError(err))
            }
        }
    }

    fun approveJoinRequest(request: JoinRequest) {
        val ws = activeWorkspace.value ?: return
        runMutation("${request.displayName} berhasil disetujui & ditambahkan!") {
            repository.approveJoinRequest(ws, request)
        }
    }

    fun rejectJoinRequest(request: JoinRequest) {
        val ws = activeWorkspace.value ?: return
        runMutation("Permintaan ditolak.") {
            repository.rejectJoinRequest(ws.id, request.userId)
        }
    }

    fun addMember(
        name: String,
        contactLabel: String,
        role: String,
        slotNumber: Long,
        joinArisan: Boolean = true,
        committeeRole: String = "",
        treasurerCategoryIds: List<String> = emptyList(),
    ) {
        val ws = activeWorkspace.value ?: return
        runMutation(
            if (joinArisan) "Anggota ditambahkan."
            else "Anggota (hanya iuran) ditambahkan."
        ) {
            repository.addMember(
                workspace = ws,
                name = name,
                contactLabel = contactLabel,
                role = role,
                slotNumber = slotNumber,
                joinArisan = joinArisan,
                committeeRole = committeeRole,
                treasurerCategoryIds = treasurerCategoryIds,
            )
        }
    }

    fun updateMemberSettings(
        member: ArisanMember,
        joinArisan: Boolean,
        role: String,
        committeeRole: String,
        treasurerCategoryIds: List<String>,
    ) {
        val ws = activeWorkspace.value ?: return
        runMutation("Pengaturan anggota ${member.name} diperbarui.") {
            repository.updateMemberSettings(
                workspaceId = ws.id,
                memberId = member.id,
                joinArisan = joinArisan,
                role = role,
                committeeRole = committeeRole,
                treasurerCategoryIds = treasurerCategoryIds,
            )
        }
    }

    fun deleteItem(collection: String, docId: String, label: String) {
        val ws = activeWorkspace.value ?: return
        runMutation("$label dihapus.") {
            repository.deleteDoc(ws.id, collection, docId)
        }
    }

    fun recordDrawWinner(winner: ArisanMember, prizeAmount: Long, notes: String, onDone: () -> Unit = {}) {
        val ws = activeWorkspace.value ?: return
        runMutation("Hasil undian disimpan untuk ${winner.name}!", onSuccess = onDone) {
            repository.recordDrawWinner(ws, winner, prizeAmount, notes)
        }
    }

    fun resetCycle(memberList: List<ArisanMember>) {
        val ws = activeWorkspace.value ?: return
        runMutation("Siklus arisan baru dimulai! Semua anggota siap dikocok kembali.") {
            repository.resetArisanCycle(ws, memberList)
        }
    }

    fun setMemberClaim(member: ArisanMember, claim: Boolean) {
        val ws = activeWorkspace.value ?: return
        runMutation(
            if (claim) "${member.name} ditautkan ke akun Google Anda."
            else "Tautan ${member.name} dilepas dari akun Anda."
        ) {
            repository.setMemberClaim(ws.id, member.id, claim)
        }
    }

    fun markDrawReceived(draw: DrawRecord, received: Boolean, amount: Long, note: String) {
        val ws = activeWorkspace.value ?: return
        val winnerLinkedUid = (members.value as? UiState.Success)?.data
            ?.firstOrNull { it.id == draw.winnerMemberId }
            ?.linkedUid.orEmpty()
        runMutation(
            if (received) "Status diperbarui: sudah diterima oleh ${draw.winnerName}."
            else "Status penerimaan ${draw.winnerName} dikembalikan ke belum diterima."
        ) {
            repository.markDrawReceived(ws, draw, received, amount, note, winnerLinkedUid)
        }
    }

    fun updateArisanAmount(newAmount: Long, arisanCategoryId: String?) {
        val ws = activeWorkspace.value ?: return
        runMutation("Nominal arisan berhasil diperbarui.") {
            repository.updateArisanAmount(ws.id, newAmount, arisanCategoryId)
        }
    }

    fun addDuesCategory(
        name: String,
        defaultAmount: Long,
        customAmount: Boolean = false,
        mandatory: Boolean,
        categoryType: String,
        description: String,
    ) {
        val ws = activeWorkspace.value ?: return
        runMutation("Kategori iuran \"$name\" ditambahkan.") {
            repository.addDuesCategory(ws, name, defaultAmount, customAmount, mandatory, categoryType, description)
        }
    }

    fun recordDuesPayment(
        member: ArisanMember,
        category: DuesCategory,
        period: String,
        amount: Long,
        status: String,
        note: String,
        existingPaymentId: String? = null,
    ) {
        val ws = activeWorkspace.value ?: return
        val currentTxs = (transactions.value as? UiState.Success)?.data.orEmpty()
        val isArisan = category.categoryType == "arisan"
        runMutation(
            when {
                isArisan && status == "lunas" -> "Setoran arisan lunas tercatat (khusus Catatan Arisan)."
                isArisan -> "Setoran arisan diubah ke belum bayar."
                status == "lunas" -> "Pembayaran lunas tercatat & masuk laporan transparan!"
                else -> "Iuran diubah ke belum lunas & dihapus dari laporan transparan."
            }
        ) {
            repository.recordDuesPayment(
                workspace = ws,
                member = member,
                category = category,
                period = period,
                amount = amount,
                status = status,
                note = note,
                existingPaymentId = existingPaymentId,
                recorderName = currentUserName,
                currentTransactions = currentTxs,
            )
        }
    }

    private var lastCleanupSignature: String? = null

    fun deleteDuesCategory(category: DuesCategory) {
        val ws = activeWorkspace.value ?: return
        val currentTxs = (transactions.value as? UiState.Success)?.data.orEmpty()
        val currentPays = (duesPayments.value as? UiState.Success)?.data.orEmpty()
        runMutation("Kategori \"${category.name}\" dan transaksi terkait dihapus.") {
            repository.deleteDuesCategoryAndMatchingData(ws.id, category, currentTxs, currentPays)
        }
    }

    fun cleanupMismatchedTransactions() {
        val ws = activeWorkspace.value ?: return
        if (ws.ownerId != currentUserId) return
        val catsState = duesCategories.value as? UiState.Success ?: return
        val txsState = transactions.value as? UiState.Success ?: return
        if (catsState.data.isEmpty()) return
        val nonArisanKeys = catsState.data
            .filter { it.categoryType != "arisan" }
            .map { it.name.trim().lowercase(java.util.Locale.ROOT) }
            .toSet()
        val arisanKeys = catsState.data
            .filter { it.categoryType == "arisan" }
            .map { it.name.trim().lowercase(java.util.Locale.ROOT) }
            .toSet()
        val mismatchedIds = txsState.data
            .filter { tx ->
                val key = tx.categoryName.trim().lowercase(java.util.Locale.ROOT)
                key in arisanKeys || (nonArisanKeys.isNotEmpty() && key !in nonArisanKeys)
            }
            .map { it.id }
            .sorted()
        if (mismatchedIds.isEmpty()) return
        val sig = "${ws.id}:${mismatchedIds.joinToString(",")}"
        if (sig == lastCleanupSignature) return
        lastCleanupSignature = sig
        viewModelScope.launch {
            repository.deleteTransactionsByIds(ws.id, mismatchedIds)
        }
    }

    fun addTransaction(categoryName: String, description: String, amount: Long, isLoan: Boolean = false) {
        val ws = activeWorkspace.value ?: return
        runMutation(
            if (isLoan) "Peminjaman dana dicatat & notifikasi dikirim ke anggota."
            else "Pengeluaran dicatat & notifikasi dikirim ke anggota."
        ) {
            repository.addTransaction(ws, "pengeluaran", categoryName, description, amount, currentUserName, isLoan)
        }
    }

    fun recordMemberLoan(
        member: ArisanMember,
        categoryName: String,
        amount: Long,
        note: String,
    ) {
        val ws = activeWorkspace.value ?: return
        runMutation("Pinjaman ${member.name} dicatat & notifikasi dikirim.") {
            repository.recordMemberLoan(ws, member, categoryName, amount, note, currentUserName)
        }
    }

    fun recordLoanRepayment(
        loan: MemberLoan,
        repayAmount: Long,
        note: String,
    ) {
        val ws = activeWorkspace.value ?: return
        val borrowerLinkedUid = (members.value as? UiState.Success)?.data
            ?.firstOrNull { it.id == loan.memberId }
            ?.linkedUid.orEmpty()
        val remainingAfter = (loan.remainingAmount - repayAmount.coerceAtLeast(0L)).coerceAtLeast(0L)
        runMutation(
            if (remainingAfter == 0L) "Pengembalian dicatat — Pinjaman ${loan.memberName} LUNAS (Nihil)!"
            else "Pengembalian dicatat untuk ${loan.memberName}."
        ) {
            repository.recordLoanRepayment(ws, loan, repayAmount, note, currentUserName, borrowerLinkedUid)
        }
    }

    fun addAnnouncement(title: String, body: String, priority: String, onSent: () -> Unit = {}) {
        val ws = activeWorkspace.value ?: return
        runMutation("Pengumuman dikirim ke seluruh anggota.", onSuccess = onSent) {
            repository.addAnnouncement(ws, title, body, priority, currentUserName)
        }
    }

    fun addCustomMenu(title: String, subtitle: String, content: String, iconKey: String, menuType: String) {
        val ws = activeWorkspace.value ?: return
        runMutation("Menu baru \"$title\" berhasil ditambahkan.") {
            repository.addCustomMenu(ws, title, subtitle, content, iconKey, menuType)
        }
    }

    fun sendChatMessage(text: String, targetMemberUid: String?, targetMemberName: String?) {
        val ws = activeWorkspace.value ?: return
        val isOwner = ws.ownerId == currentUserId
        val memberUid = if (isOwner) (targetMemberUid ?: return) else currentUserId
        val memberName = if (isOwner) (targetMemberName ?: "Anggota") else currentUserName
        val role = if (isOwner) "pengurus" else "anggota"
        val existingThread = (chatThreads.value as? UiState.Success)?.data
            ?.firstOrNull { it.memberUid == memberUid }
        viewModelScope.launch {
            val res = repository.sendChatMessage(
                workspace = ws,
                threadMemberUid = memberUid,
                threadMemberName = memberName,
                senderName = currentUserName,
                senderRole = role,
                text = text,
                existingThread = existingThread,
            )
            res.onFailure { err ->
                _snackbarMessage.tryEmit(friendlyIndonesianError(err))
            }
        }
    }
}
