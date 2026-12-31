package com.example.ui.draw

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.ArisanMember
import com.example.data.DrawRecord
import com.example.data.LocalNotificationHelper
import com.example.data.Workspace
import com.example.ui.components.AnimatedRupiahText
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.formatRupiah
import com.example.ui.components.scrollReveal
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun DrawScreen(
    workspace: Workspace,
    isOwner: Boolean,
    members: List<ArisanMember>,
    draws: List<DrawRecord>,
    onSaveWinner: (winner: ArisanMember, prizeAmount: Long, notes: String) -> Unit,
    onUpdateCurrentRound: (Long) -> Unit = {},
    onResetCycle: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val arisanParticipants = remember(members) { members.filter { it.joinArisan } }
    val nonArisanCount = members.size - arisanParticipants.size
    val eligibleMembers = remember(arisanParticipants) { arisanParticipants.filter { !it.wonCurrentCycle } }
    val prizePool = remember(workspace.arisanAmount, arisanParticipants.size) {
        workspace.arisanAmount * arisanParticipants.size.coerceAtLeast(1)
    }
    val lastRecordedRound = remember(draws, arisanParticipants) {
        val fromDraws = draws.maxOfOrNull { it.roundNumber } ?: 0L
        val fromMembers = arisanParticipants
            .filter { it.wonCurrentCycle && it.lastWonRound > 0L }
            .maxOfOrNull { it.lastWonRound } ?: 0L
        maxOf(fromDraws, fromMembers)
    }
    val suggestedNextRound = (lastRecordedRound + 1L).coerceIn(1L, 1000L)

    val rotation = remember { Animatable(0f) }
    var isSpinning by remember { mutableStateOf(false) }
    var pendingWinner by remember { mutableStateOf<ArisanMember?>(null) }
    var winnerNote by remember { mutableStateOf("") }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showEditRoundDialog by remember { mutableStateOf(false) }

    val wheelColors = listOf(
        Color(0xFF0B6B4F),
        Color(0xFFD9822B),
        Color(0xFF148A67),
        Color(0xFFC85A3A),
        Color(0xFF0E5340),
        Color(0xFFB36B1E),
    )

    val currentHostDraw = remember(draws) {
        draws.filter { !it.receivedByWinner }.minByOrNull { it.roundNumber } ?: draws.firstOrNull()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (currentHostDraw != null) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().scrollReveal(index = 0)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (!currentHostDraw.receivedByWinner) {
                                "TEMPAT & PENERIMA ARISAN SAAT INI • #${currentHostDraw.roundNumber}"
                            } else {
                                "PEMENANG TERAKHIR (SUDAH DITERIMA) • #${currentHostDraw.roundNumber}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = currentHostDraw.winnerName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = if (!currentHostDraw.receivedByWinner) {
                                "Uang arisan pertemuan ini diterima oleh ${currentHostDraw.winnerName}. Kocokan di bawah menentukan pemenang & tempat pertemuan berikutnya."
                            } else {
                                "Uang arisan putaran #${currentHostDraw.roundNumber} sudah diterima. Kocok pemenang baru untuk tempat pertemuan bulan depan."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.88f)
                        )
                    }
                }
            }
        }
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(24.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth().scrollReveal(index = 0)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Kocokan Undian Putaran #${workspace.currentRound}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    if (lastRecordedRound > 0L) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Putaran terakhir tercatat: #$lastRecordedRound",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isOwner) {
                        Spacer(Modifier.height(4.dp))
                        TextButton(
                            onClick = { showEditRoundDialog = true },
                            enabled = !isSpinning,
                            modifier = Modifier.testTag("draw_edit_round_button")
                        ) {
                            Icon(
                                Icons.Outlined.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Ubah Putaran")
                        }
                    } else {
                        Spacer(Modifier.height(4.dp))
                    }
                    AnimatedRupiahText(
                        amount = prizePool,
                        prefix = "Total perolehan arisan: ",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(14.dp))

                    if (eligibleMembers.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Outlined.EmojiEvents,
                            title = if (arisanParticipants.isEmpty()) "Belum Ada Peserta Arisan" else "Semua Peserta Sudah Menang!",
                            subtitle = if (arisanParticipants.isEmpty())
                                "Tambahkan atau aktifkan opsi \"Ikut Arisan\" pada anggota agar dapat mulai mengocok."
                            else "Seluruh peserta arisan sudah mendapatkan undian pada siklus ini. Pengurus dapat memulai siklus baru.",
                            actionLabel = if (isOwner && arisanParticipants.isNotEmpty()) "Mulai Siklus Baru" else null,
                            onAction = if (isOwner && arisanParticipants.isNotEmpty()) { { showResetConfirm = true } } else null
                        )
                    } else {
                        Box(
                            modifier = Modifier.size(270.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.size(256.dp)) {
                                val count = eligibleMembers.size
                                val sweep = 360f / count
                                val radius = size.minDimension / 2f
                                val center = Offset(size.width / 2f, size.height / 2f)

                                rotate(rotation.value, pivot = center) {
                                    eligibleMembers.forEachIndexed { index, member ->
                                        val startAngle = index * sweep - 90f
                                        drawArc(
                                            color = wheelColors[index % wheelColors.size],
                                            startAngle = startAngle,
                                            sweepAngle = sweep,
                                            useCenter = true,
                                            topLeft = Offset.Zero,
                                            size = Size(size.width, size.height)
                                        )
                                        drawArc(
                                            color = Color.White.copy(alpha = 0.35f),
                                            startAngle = startAngle,
                                            sweepAngle = sweep,
                                            useCenter = true,
                                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                                        )
                                        // Draw label along slice midpoint
                                        val midRad = ((startAngle + sweep / 2f) * PI / 180.0)
                                        val textRadius = radius * 0.62f
                                        val tx = center.x + (cos(midRad) * textRadius).toFloat()
                                        val ty = center.y + (sin(midRad) * textRadius).toFloat()
                                        val label = member.name.split(" ").take(2).joinToString(" ").take(12)
                                        drawContext.canvas.nativeCanvas.apply {
                                            save()
                                            translate(tx, ty)
                                            rotate(startAngle + sweep / 2f)
                                            val paint = Paint().apply {
                                                color = android.graphics.Color.WHITE
                                                textSize = if (count > 8) 26f else 32f
                                                textAlign = Paint.Align.CENTER
                                                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                                                isAntiAlias = true
                                            }
                                            drawText(label, 0f, 10f, paint)
                                            restore()
                                        }
                                    }
                                }

                                // Outer border ring
                                drawCircle(
                                    color = Color(0xFFF5B864),
                                    radius = radius,
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 6.dp.toPx())
                                )
                            }

                            // Center hub button
                            Surface(
                                color = Color(0xFFFBF9F5),
                                shape = CircleShape,
                                shadowElevation = 4.dp,
                                modifier = Modifier.size(54.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Outlined.Casino,
                                        contentDescription = null,
                                        tint = Color(0xFF0B6B4F),
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }

                            // Top pointer triangle
                            Canvas(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .size(width = 28.dp, height = 26.dp)
                            ) {
                                val path = Path().apply {
                                    moveTo(0f, 0f)
                                    lineTo(size.width, 0f)
                                    lineTo(size.width / 2f, size.height)
                                    close()
                                }
                                drawPath(path, color = Color(0xFFC85A3A))
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        Text(
                            text = buildString {
                                append("${eligibleMembers.size} dari ${arisanParticipants.size} peserta arisan siap dikocok")
                                if (nonArisanCount > 0) {
                                    append("\n$nonArisanCount anggota hanya ikut iuran (tidak masuk kocokan)")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(14.dp))

                        Button(
                            onClick = {
                                if (!isSpinning && eligibleMembers.isNotEmpty()) {
                                    isSpinning = true
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val winnerIndex = Random.nextInt(eligibleMembers.size)
                                    val sweep = 360f / eligibleMembers.size
                                    // Slice midpoint at rotation 0 sits at (winnerIndex * sweep + sweep/2) clockwise from top (-90 deg)
                                    val desiredMod = (360f - (winnerIndex * sweep + sweep / 2f)) % 360f
                                    val currentMod = ((rotation.value % 360f) + 360f) % 360f
                                    val deltaMod = ((desiredMod - currentMod) + 360f) % 360f
                                    val extraSpins = 360f * (5 + Random.nextInt(3))
                                    val target = rotation.value + extraSpins + deltaMod

                                    scope.launch {
                                        rotation.animateTo(
                                            targetValue = target,
                                            animationSpec = tween(
                                                durationMillis = 4200,
                                                easing = CubicBezierEasing(0.12f, 0.85f, 0.18f, 1.0f)
                                            )
                                        )
                                        isSpinning = false
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        winnerNote = ""
                                        pendingWinner = eligibleMembers[winnerIndex]
                                    }
                                }
                            },
                            enabled = !isSpinning,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("spin_wheel_button")
                        ) {
                            Icon(Icons.Outlined.Casino, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (isSpinning) "Sedang Mengocok..." else "Kocok Undian Sekarang!")
                        }

                        if (!isOwner) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Mode Anggota: Anda dapat mencoba simulasi putaran, sedangkan penyimpanan pemenang resmi dilakukan oleh Pengurus.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        } else if (draws.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { showResetConfirm = true },
                                enabled = !isSpinning,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Reset Siklus Undian")
                            }
                        }
                    }
                }
            }
        }

        // Draw History
        item {
            Text(
                text = "Riwayat Pemenang Arisan (${draws.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (draws.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.EmojiEvents,
                    title = "Belum Ada Riwayat Undian",
                    subtitle = "Hasil kocokan arisan akan tercatat secara transparan di sini beserta tanggal dan nominal."
                )
            }
        } else {
            itemsIndexed(draws, key = { _, draw -> draw.id }) { idx, draw ->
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
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "#${draw.roundNumber}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(draw.winnerName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = draw.dateLabel + if (draw.notes.isNotBlank()) " • ${draw.notes}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (draw.receivedByWinner) "Sudah diterima" else "Belum diterima • Tempat pertemuan",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (draw.receivedByWinner) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                            )
                        }
                        Text(
                            text = formatRupiah(
                                if (draw.receivedByWinner && draw.receivedAmount > 0L) draw.receivedAmount else draw.prizeAmount
                            ),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    pendingWinner?.let { winner ->
        AlertDialog(
            onDismissRequest = { pendingWinner = null },
            icon = {
                Icon(
                    Icons.Outlined.EmojiEvents,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = "Selamat, ${winner.name}!",
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Terpilih pada kocokan Putaran #${workspace.currentRound} sebagai tuan rumah / tempat pertemuan berikutnya dan penerima uang arisan (perkiraan ${formatRupiah(prizePool)}).",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (isOwner) {
                        OutlinedTextField(
                            value = winnerNote,
                            onValueChange = { winnerNote = it.take(180) },
                            label = { Text("Catatan (opsional, mis. tuan rumah berikut)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                if (isOwner) {
                    Button(
                        onClick = {
                            onSaveWinner(winner, prizePool, winnerNote)
                            LocalNotificationHelper.showDrawWinnerNotification(
                                context = context,
                                winnerName = winner.name,
                                roundNumber = workspace.currentRound,
                                prizeLabel = formatRupiah(prizePool)
                            )
                            pendingWinner = null
                        }
                    ) {
                        Text("Simpan Hasil Resmi")
                    }
                } else {
                    TextButton(onClick = { pendingWinner = null }) {
                        Text("Tutup")
                    }
                }
            },
            dismissButton = {
                if (isOwner) {
                    TextButton(onClick = { pendingWinner = null }) {
                        Text("Kocok Ulang")
                    }
                }
            }
        )
    }

    if (showResetConfirm) {
        ConfirmActionDialog(
            title = "Mulai Siklus Baru?",
            message = "Status \"Sudah Menang\" semua anggota pada siklus ini akan diatur ulang sehingga seluruh anggota bisa dikocok kembali. Riwayat undian lama tetap tersimpan.",
            confirmText = "Ya, Reset Siklus",
            onConfirm = onResetCycle,
            onDismiss = { showResetConfirm = false }
        )
    }

    if (showEditRoundDialog) {
        var roundText by remember(workspace.currentRound) {
            mutableStateOf(workspace.currentRound.toString())
        }
        val parsedRound = roundText.toLongOrNull()?.takeIf { it in 1L..1000L }
        AlertDialog(
            onDismissRequest = { showEditRoundDialog = false },
            title = { Text("Atur Putaran Arisan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Putaran aktif saat ini: #${workspace.currentRound}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (lastRecordedRound > 0L) {
                                    "Putaran terakhir tercatat: #$lastRecordedRound (disarankan #$suggestedNextRound)"
                                } else {
                                    "Belum ada putaran pemenang yang tercatat."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedTextField(
                        value = roundText,
                        onValueChange = { input ->
                            roundText = input.filter(Char::isDigit).take(4)
                        },
                        label = { Text("Nomor Putaran Selanjutnya (1–1000)") },
                        singleLine = true,
                        isError = parsedRound == null,
                        supportingText = {
                            if (parsedRound == null) {
                                Text("Masukkan angka 1 sampai 1000.")
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("draw_custom_round_input")
                    )
                    if (lastRecordedRound > 0L) {
                        OutlinedButton(
                            onClick = { roundText = suggestedNextRound.toString() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("draw_follow_last_round_button")
                        ) {
                            Text("Ikuti Putaran Terakhir (#$suggestedNextRound)")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val value = parsedRound ?: return@Button
                        onUpdateCurrentRound(value)
                        showEditRoundDialog = false
                    },
                    enabled = parsedRound != null,
                    modifier = Modifier.testTag("draw_save_round_button")
                ) {
                    Text("Simpan Putaran")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditRoundDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}
