package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phone: String = "",
    val photoUrl: String = "",
    val role: String = "anggota",
    val activeWorkspaceId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Workspace(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val iconUrl: String = "",
    val inviteCode: String = "",
    val meetingSchedule: String = "",
    val meetingLocation: String = "",
    val meetingFrequency: String = "bulanan",
    val meetingInterval: Long = 1L,
    val meetingIntervalUnit: String = "bulan",
    val nextMeetingDateMillis: Long = 0L,
    val nextMeetingTime: String = "",
    val nextMeetingHost: String = "",
    val nextMeetingNotes: String = "",
    val arisanAmount: Long = 0L,
    val currentRound: Long = 1L,
    val ownerId: String = "",
    val ownerName: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class JoinRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ownerId: String = "",
    val displayName: String = "",
    val note: String = "",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ArisanMember(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val contactLabel: String = "",
    val role: String = "anggota",
    val committeeRole: String = "",
    val treasurerCategoryIds: List<String> = emptyList(),
    val slotNumber: Long = 1L,
    val winCount: Long = 0L,
    val wonCurrentCycle: Boolean = false,
    val joinArisan: Boolean = true,
    val linkedUid: String = "",
    val lastWonRound: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DuesCategory(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val defaultAmount: Long = 0L,
    val customAmount: Boolean = false,
    val mandatory: Boolean = true,
    val categoryType: String = "lainnya",
    val description: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DuesPayment(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val memberId: String = "",
    val memberName: String = "",
    val categoryId: String = "",
    val categoryName: String = "",
    val period: String = "",
    val amount: Long = 0L,
    val status: String = "lunas",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FinanceTransaction(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val txType: String = "pemasukan",
    val categoryName: String = "",
    val description: String = "",
    val amount: Long = 0L,
    val recordedByName: String = "",
    val dateLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DrawRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val roundNumber: Long = 1L,
    val winnerMemberId: String = "",
    val winnerName: String = "",
    val prizeAmount: Long = 0L,
    val dateLabel: String = "",
    val notes: String = "",
    val receivedByWinner: Boolean = false,
    val receivedAmount: Long = 0L,
    val receivedDateLabel: String = "",
    val receivedNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val title: String = "",
    val body: String = "",
    val priority: String = "info",
    val authorName: String = "",
    val dateLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CustomMenu(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val title: String = "",
    val subtitle: String = "",
    val content: String = "",
    val iconKey: String = "info",
    val menuType: String = "info",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val memberUid: String = "",
    val ownerId: String = "",
    val memberName: String = "",
    val lastMessage: String = "",
    val unreadForAdmin: Long = 0L,
    val unreadForMember: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val memberUid: String = "",
    val ownerId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val senderRole: String = "anggota",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class InviteCodeIndex(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val workspaceName: String = "",
    val ownerId: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ActivityNotification(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val notifType: String = "info",
    val title: String = "",
    val body: String = "",
    val targetMemberId: String = "",
    val targetMemberName: String = "",
    val targetUid: String = "",
    val amount: Long = 0L,
    val dateLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MemberLoan(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val memberId: String = "",
    val memberName: String = "",
    val categoryName: String = "",
    val principalAmount: Long = 0L,
    val returnedAmount: Long = 0L,
    val remainingAmount: Long = 0L,
    val status: String = "aktif",
    val note: String = "",
    val dateLabel: String = "",
    val lastReturnDateLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
