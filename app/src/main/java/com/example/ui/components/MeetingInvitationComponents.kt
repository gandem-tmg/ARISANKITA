package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DrawRecord
import com.example.data.DuesCategory
import com.example.data.isTreasurerTotalMode
import com.example.data.Workspace

fun buildMeetingInvitationText(
    workspace: Workspace,
    categories: List<DuesCategory>,
    draws: List<DrawRecord>,
    includeFinancialInfo: Boolean = true,
    includeInviteCode: Boolean = true,
    extraNote: String = "",
): String {
    val freqLabel = frequencyDisplayLabel(
        workspace.meetingFrequency,
        workspace.meetingInterval,
        workspace.meetingIntervalUnit,
    )
    val dateText = if (workspace.nextMeetingDateMillis > 0L) {
        formatMeetingDate(workspace.nextMeetingDateMillis)
    } else {
        workspace.meetingSchedule.ifBlank { "Sesuai jadwal rutin grup" }
    }
    val timeText = workspace.nextMeetingTime.trim()
    val currentHostDraw = draws.filter { !it.receivedByWinner }.minByOrNull { it.roundNumber }
    val hostName = workspace.nextMeetingHost.trim()
        .ifBlank { currentHostDraw?.winnerName.orEmpty() }
    val nonArisanFixed = categories.filter { it.categoryType != "arisan" }

    return buildString {
        appendLine("*UNDANGAN PERTEMUAN ARISAN*")
        appendLine("*${workspace.name}*")
        appendLine()
        appendLine("Assalamu'alaikum Wr. Wb. / Salam guyub Bapak/Ibu & seluruh anggota,")
        appendLine("Kami mengundang seluruh anggota untuk hadir pada pertemuan berikutnya:")
        appendLine()
        appendLine("📅 *Hari/Tanggal:* $dateText")
        if (timeText.isNotBlank()) {
            appendLine("⏰ *Waktu:* $timeText")
        }
        appendLine("🔁 *Jadwal Rutin:* $freqLabel")
        if (hostName.isNotBlank()) {
            appendLine("🏠 *Tuan Rumah / Tempat:* $hostName")
        }
        if (workspace.meetingLocation.isNotBlank()) {
            appendLine("📍 *Lokasi:* ${workspace.meetingLocation}")
        }
        appendLine("🎯 *Putaran:* #${currentHostDraw?.roundNumber ?: workspace.currentRound}")

        if (workspace.nextMeetingNotes.isNotBlank()) {
            appendLine()
            appendLine("📝 *Agenda:* ${workspace.nextMeetingNotes.trim()}")
        }

        if (includeFinancialInfo) {
            val hasArisanAmt = workspace.arisanAmount > 0L
            if (hasArisanAmt || nonArisanFixed.isNotEmpty()) {
                appendLine()
                appendLine("💰 *Info Setoran & Iuran:*")
                if (hasArisanAmt) {
                    val hostSuffix = if (currentHostDraw != null) {
                        " (diterima oleh ${currentHostDraw.winnerName})"
                    } else ""
                    appendLine("- Arisan: ${formatRupiah(workspace.arisanAmount)}/peserta$hostSuffix")
                }
                nonArisanFixed.forEach { cat ->
                    val nominalText = when {
                        cat.isTreasurerTotalMode() -> "input bendahara / sukarela"
                        cat.customAmount -> "nominal custom"
                        else -> formatRupiah(cat.defaultAmount)
                    }
                    appendLine("- ${cat.name}: $nominalText")
                }
            }
        }

        if (extraNote.isNotBlank()) {
            appendLine()
            appendLine("📌 *Catatan Tambahan:* ${extraNote.trim()}")
        }

        if (includeInviteCode && workspace.inviteCode.isNotBlank()) {
            appendLine()
            appendLine("🔑 *Kode Grup ArisanKita:* ${workspace.inviteCode}")
        }

        appendLine()
        append("Mohon kehadirannya tepat waktu. Atas perhatian dan kebersamaannya kami ucapkan terima kasih. 🙏")
    }
}

fun shareInvitationToWhatsApp(context: Context, message: String) {
    val packages = listOf("com.whatsapp", "com.whatsapp.w4b")
    for (pkg in packages) {
        try {
            val waIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                setPackage(pkg)
                putExtra(Intent.EXTRA_TEXT, message)
            }
            context.startActivity(waIntent)
            return
        } catch (_: ActivityNotFoundException) {
            // Try next WhatsApp package or fallback chooser
        }
    }
    shareInvitationChooser(context, message)
}

fun shareInvitationChooser(context: Context, message: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, message)
    }
    context.startActivity(Intent.createChooser(intent, "Bagikan Undangan Pertemuan"))
}

@Composable
fun MeetingInvitationDialog(
    workspace: Workspace,
    categories: List<DuesCategory>,
    draws: List<DrawRecord>,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var includeFinancial by remember { mutableStateOf(true) }
    var includeCode by remember { mutableStateOf(true) }
    var extraNote by remember { mutableStateOf("") }

    val message = remember(workspace, categories, draws, includeFinancial, includeCode, extraNote) {
        buildMeetingInvitationText(
            workspace = workspace,
            categories = categories,
            draws = draws,
            includeFinancialInfo = includeFinancial,
            includeInviteCode = includeCode,
            extraNote = extraNote,
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Undangan Pertemuan WhatsApp") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Format siap dikirim ke grup WhatsApp untuk pertemuan berikutnya.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                OutlinedTextField(
                    value = extraNote,
                    onValueChange = { extraNote = it.take(240) },
                    label = { Text("Catatan Tambahan (opsional)") },
                    placeholder = { Text("mis. Harap bawa uang pas / datang 15 menit lebih awal") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("invitation_extra_note_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sertakan info nominal & iuran", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = includeFinancial, onCheckedChange = { includeFinancial = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sertakan kode grup", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = includeCode, onCheckedChange = { includeCode = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cb?.setPrimaryClip(ClipData.newPlainText("Undangan Pertemuan", message))
                            Toast.makeText(context, "Teks undangan disalin!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f).testTag("invitation_copy_button")
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Salin", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { shareInvitationChooser(context, message) },
                        modifier = Modifier.weight(1f).testTag("invitation_share_other_button")
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Lainnya", maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    shareInvitationToWhatsApp(context, message)
                    onDismiss()
                },
                modifier = Modifier.testTag("invitation_send_wa_button")
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Kirim ke WA")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}
