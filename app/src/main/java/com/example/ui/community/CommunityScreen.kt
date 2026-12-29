package com.example.ui.community

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Announcement
import com.example.data.GalleryItem
import com.example.data.LocalNotificationHelper
import com.example.ui.components.EmptyStateCard

@Composable
fun CommunityScreen(
    isOwner: Boolean,
    announcements: List<Announcement>,
    galleryItems: List<GalleryItem>,
    onAddAnnouncement: (title: String, body: String, priority: String) -> Unit,
    onDeleteAnnouncement: (Announcement) -> Unit,
    onAddGalleryItem: (title: String, caption: String, photoUri: String, presetKey: String) -> Unit,
    onDeleteGalleryItem: (GalleryItem) -> Unit,
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddAnnouncement by remember { mutableStateOf(false) }
    var showAddPhoto by remember { mutableStateOf(false) }
    var pickedPhotoUri by remember { mutableStateOf("") }
    var notifEnabled by remember { mutableStateOf(LocalNotificationHelper.canPostNotifications(context)) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifEnabled = granted
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedPhotoUri = uri.toString()
        }
    }

    Scaffold(
        floatingActionButton = {
            if (isOwner) {
                FloatingActionButton(
                    onClick = {
                        if (selectedTab == 0) showAddAnnouncement = true else showAddPhoto = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(
                        if (selectedTab == 0) Icons.Outlined.Add else Icons.Outlined.AddPhotoAlternate,
                        contentDescription = if (selectedTab == 0) "Buat pengumuman" else "Tambah foto galeri"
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
                    onClick = { selectedTab = 0 },
                    text = { Text("Pengumuman") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Galeri Foto") }
                )
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!notifEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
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
                        items(announcements, key = { it.id }) { ann ->
                            val isUrgent = ann.priority == "penting"
                            Surface(
                                color = if (isUrgent) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f)
                                else MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(18.dp),
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth()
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
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (galleryItems.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Outlined.PhotoLibrary,
                                title = "Galeri Masih Kosong",
                                subtitle = "Abadikan momen pertemuan rutin dan kocokan arisan di galeri bersama."
                            )
                        }
                    } else {
                        items(galleryItems, key = { it.id }) { item ->
                            val drawableRes = when (item.presetKey) {
                                "gallery_1" -> R.drawable.img_gallery_1
                                "gallery_2" -> R.drawable.img_gallery_2
                                else -> null
                            }
                            val model: Any? = if (item.photoUri.isNotBlank()) item.photoUri else drawableRes
                            val previewPainter = if (LocalInspectionMode.current && drawableRes != null) {
                                painterResource(drawableRes)
                            } else null

                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(20.dp),
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    if (model != null) {
                                        AsyncImage(
                                            model = model,
                                            contentDescription = item.title,
                                            placeholder = previewPainter,
                                            error = previewPainter,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(4f / 3f)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            if (item.caption.isNotBlank()) {
                                                Text(item.caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(item.dateLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                        if (isOwner) {
                                            IconButton(onClick = { onDeleteGalleryItem(item) }) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus foto")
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

    if (showAddPhoto) {
        var title by remember { mutableStateOf("") }
        var caption by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddPhoto = false; pickedPhotoUri = "" },
            title = { Text("Tambah Dokumentasi Galeri") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (pickedPhotoUri.isBlank()) "Pilih Foto dari Perangkat" else "Foto Dipilih (Ganti)")
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(100) },
                        label = { Text("Judul Kegiatan") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it.take(280) },
                        label = { Text("Keterangan (opsional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Catatan: Foto dari perangkat disimpan sebagai referensi lokal. Untuk berbagi foto lintas perangkat, unggah ke Firebase Storage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddGalleryItem(
                            title,
                            caption,
                            pickedPhotoUri,
                            if (pickedPhotoUri.isBlank()) "gallery_1" else ""
                        )
                        pickedPhotoUri = ""
                        showAddPhoto = false
                    },
                    enabled = title.isNotBlank()
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showAddPhoto = false; pickedPhotoUri = "" }) { Text("Batal") }
            }
        )
    }
}
