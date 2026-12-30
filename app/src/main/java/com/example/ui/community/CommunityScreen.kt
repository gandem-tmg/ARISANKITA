package com.example.ui.community

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Announcement
import com.example.data.LocalNotificationHelper
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.scrollReveal

@Composable
fun CommunityScreen(
    isOwner: Boolean,
    announcements: List<Announcement>,
    onAddAnnouncement: (title: String, body: String, priority: String) -> Unit,
    onDeleteAnnouncement: (Announcement) -> Unit,
) {
    val context = LocalContext.current
    var showAddAnnouncement by remember { mutableStateOf(false) }
    var notifEnabled by remember { mutableStateOf(LocalNotificationHelper.canPostNotifications(context)) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifEnabled = granted
    }

    Scaffold(
        floatingActionButton = {
            if (isOwner) {
                FloatingActionButton(
                    onClick = { showAddAnnouncement = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_announcement_fab")
                ) {
                    Icon(
                        Icons.Outlined.Add,
                        contentDescription = "Buat pengumuman"
                    )
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!notifEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().scrollReveal(index = 0)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Outlined.NotificationsActive, contentDescription = null)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Aktifkan Notifikasi Pengumuman", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Agar informasi penting langsung muncul di perangkat Anda.", style = MaterialTheme.typography.bodySmall)
                            }
                            Button(onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                                Text("Izinkan")
                            }
                        }
                    }
                }
            }

            if (announcements.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Campaign,
                        title = "Belum Ada Pengumuman",
                        subtitle = "Pengumuman penting, perubahan jadwal, atau info pertemuan rutin akan muncul di sini."
                    )
                }
            } else {
                itemsIndexed(announcements, key = { _, ann -> ann.id }) { idx, ann ->
                    val isUrgent = ann.priority == "penting"
                    Surface(
                        color = if (isUrgent) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth().scrollReveal(index = idx)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = if (isUrgent) MaterialTheme.colorScheme.tertiary
                                    else MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = if (isUrgent) "PENTING" else "INFO",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isUrgent) MaterialTheme.colorScheme.onTertiary
                                        else MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                                if (isOwner) {
                                    IconButton(onClick = { onDeleteAnnouncement(ann) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus pengumuman")
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(ann.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(ann.body, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "${ann.authorName} • ${ann.dateLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddAnnouncement) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var priority by remember { mutableStateOf("penting") }
        AlertDialog(
            onDismissRequest = { showAddAnnouncement = false },
            title = { Text("Kirim Pengumuman Baru") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = priority == "penting",
                            onClick = { priority = "penting" },
                            label = { Text("Penting (Notifikasi)") }
                        )
                        FilterChip(
                            selected = priority == "info",
                            onClick = { priority = "info" },
                            label = { Text("Info Biasa") }
                        )
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(120) },
                        label = { Text("Judul Pengumuman") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it.take(1000) },
                        label = { Text("Isi Pengumuman") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddAnnouncement(title, body, priority)
                        if (priority == "penting") {
                            LocalNotificationHelper.showAnnouncementNotification(context, title, body)
                        }
                        showAddAnnouncement = false
                    },
                    enabled = title.isNotBlank() && body.isNotBlank()
                ) { Text("Kirim") }
            },
            dismissButton = {
                TextButton(onClick = { showAddAnnouncement = false }) { Text("Batal") }
            }
        )
    }
}
