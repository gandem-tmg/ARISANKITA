package com.example.ui.onboarding

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.GroupIconPickerSection
import com.example.ui.components.MeetingScheduleConfig
import com.example.ui.components.MeetingScheduleEditor
import com.example.ui.components.computeNextMeetingMillis
import com.example.ui.components.launchGroupQrScanner
import com.example.ui.components.savePickedGroupIconToInternalStorage

@Composable
fun WorkspaceSetupScreen(
    userName: String,
    isBusy: Boolean,
    initialJoinCode: String? = null,
    initialMode: String = "pick",
    canGoBack: Boolean = false,
    snackbarHostState: SnackbarHostState? = null,
    onClearPendingJoinCode: () -> Unit = {},
    onBack: () -> Unit = {},
    onCreateWorkspace: (
        name: String,
        description: String,
        inviteCode: String,
        scheduleConfig: MeetingScheduleConfig,
        location: String,
        arisanAmount: Long,
        seedStarter: Boolean,
        iconUrl: String,
    ) -> Unit,
    onRequestJoin: (code: String) -> Unit,
    onSignOut: () -> Unit,
) {
    BackHandler(enabled = canGoBack && !isBusy) {
        onBack()
    }
    var mode by remember(initialMode, initialJoinCode) {
        mutableStateOf(
            if (!initialJoinCode.isNullOrBlank()) "join"
            else if (initialMode in listOf("pick", "create", "join")) initialMode
            else "pick"
        )
    } // pick | create | join
    var groupName by remember { mutableStateOf("Arisan Guyub RT 05") }
    var description by remember { mutableStateOf("Arisan bulanan dan silaturahmi warga") }
    var inviteCode by remember { mutableStateOf("GUYUB${(10..99).random()}") }
    var scheduleConfig by remember {
        mutableStateOf(
            MeetingScheduleConfig(
                scheduleLabel = "Minggu ke-1, 16:00 WIB",
                frequency = "bulanan",
                interval = 1L,
                intervalUnit = "bulan",
                nextMeetingDateMillis = computeNextMeetingMillis(0L, "bulanan", 1L, "bulan"),
                nextMeetingTime = "16:00 WIB",
            )
        )
    }
    var location by remember { mutableStateOf("Balai Warga / Rumah Tuan Rumah") }
    var amountText by remember { mutableStateOf("100000") }
    var seedStarter by remember { mutableStateOf(true) }
    var pendingGroupIconUri by remember { mutableStateOf<Uri?>(null) }
    var savingGroupIcon by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var joinCode by remember { mutableStateOf(initialJoinCode.orEmpty()) }
    var scanStatusMessage by remember {
        mutableStateOf(
            if (!initialJoinCode.isNullOrBlank()) {
                "Kode grup \"$initialJoinCode\" sudah terisi otomatis. Tekan Gabung Grup untuk masuk."
            } else null
        )
    }
    var scanErrorMessage by remember { mutableStateOf<String?>(null) }

    androidx.compose.runtime.LaunchedEffect(initialJoinCode) {
        if (!initialJoinCode.isNullOrBlank()) {
            joinCode = initialJoinCode
            mode = "join"
            scanStatusMessage = "Kode grup \"$initialJoinCode\" sudah terisi otomatis. Tekan Gabung Grup untuk masuk."
            scanErrorMessage = null
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            if (snackbarHostState != null) {
                SnackbarHost(snackbarHostState)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (canGoBack) {
                        IconButton(
                            onClick = onBack,
                            enabled = !isBusy,
                            modifier = Modifier.testTag("setup_back_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Kembali"
                            )
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 2.dp,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Image(
                                painter = painterResource(R.drawable.logo_arisankita),
                                contentDescription = "Logo ArisanKita",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(3.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Halo, ${userName.substringBefore(' ')}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (canGoBack) "Tambah atau gabung grup arisan lainnya" else "Pilih peran Anda untuk mulai menggunakan ArisanKita",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onSignOut) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = "Keluar akun"
                        )
                    }
                }

            Spacer(Modifier.height(20.dp))

            when (mode) {
                "pick" -> {
                    RoleChoiceCard(
                        icon = Icons.Outlined.AdminPanelSettings,
                        title = "Kelola sebagai Pengurus / Admin",
                        subtitle = "Buat grup arisan baru, kelola daftar anggota, kocokan undian, catatan iuran, keuangan transparan, menu tambahan, dan kirim pengumuman.",
                        buttonLabel = "Buat Grup Arisan",
                        onClick = { mode = "create" },
                        testTag = "role_admin_button"
                    )
                    Spacer(Modifier.height(14.dp))
                    RoleChoiceCard(
                        icon = Icons.Outlined.GroupAdd,
                        title = "Masuk sebagai Anggota",
                        subtitle = "Gabung ke grup arisan yang sudah ada menggunakan kode undangan atau scan QR grup dari pengurus untuk melihat jadwal, laporan keuangan, pengumuman, dan chat.",
                        buttonLabel = "Gabung dengan Kode / QR",
                        onClick = { mode = "join" },
                        testTag = "role_member_button"
                    )
                }

                "create" -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(22.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Buat Grup Arisan Baru",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            GroupIconPickerSection(
                                currentIconUrl = "",
                                pendingUri = pendingGroupIconUri,
                                groupName = groupName,
                                enabled = !isBusy && !savingGroupIcon,
                                onPickUri = { pendingGroupIconUri = it },
                                onResetDefault = { pendingGroupIconUri = null }
                            )
                            OutlinedTextField(
                                value = groupName,
                                onValueChange = { groupName = it },
                                label = { Text("Nama Grup Arisan") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("workspace_name_input")
                            )
                            OutlinedTextField(
                                value = description,
                                onValueChange = { description = it },
                                label = { Text("Deskripsi Singkat") },
                                maxLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = inviteCode,
                                    onValueChange = { inviteCode = it.uppercase().take(12) },
                                    label = { Text("Kode Undangan") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = amountText,
                                    onValueChange = { amountText = it.filter(Char::isDigit).take(9) },
                                    label = { Text("Iuran Arisan (Rp)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            MeetingScheduleEditor(
                                config = scheduleConfig,
                                onConfigChange = { scheduleConfig = it }
                            )
                            OutlinedTextField(
                                value = location,
                                onValueChange = { location = it },
                                label = { Text("Lokasi Pertemuan") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = "Isi Data Awal Contoh",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Menambahkan contoh anggota, kategori Dana Sosial & Kas, dan tata tertib agar siap dicoba.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = seedStarter,
                                    onCheckedChange = { seedStarter = it }
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        if (canGoBack && initialMode == "create") onBack()
                                        else mode = "pick"
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Kembali")
                                }
                                Button(
                                    onClick = {
                                        val picked = pendingGroupIconUri
                                        val amountVal = amountText.toLongOrNull() ?: 100_000L
                                        if (picked != null) {
                                            savingGroupIcon = true
                                            scope.launch {
                                                val savedPath = savePickedGroupIconToInternalStorage(
                                                    context = context,
                                                    key = inviteCode.ifBlank { "new" },
                                                    sourceUri = picked
                                                )
                                                savingGroupIcon = false
                                                onCreateWorkspace(
                                                    groupName,
                                                    description,
                                                    inviteCode,
                                                    scheduleConfig,
                                                    location,
                                                    amountVal,
                                                    seedStarter,
                                                    savedPath.orEmpty()
                                                )
                                            }
                                        } else {
                                            onCreateWorkspace(
                                                groupName,
                                                description,
                                                inviteCode,
                                                scheduleConfig,
                                                location,
                                                amountVal,
                                                seedStarter,
                                                ""
                                            )
                                        }
                                    },
                                    enabled = !isBusy && !savingGroupIcon && groupName.trim().length >= 2 && scheduleConfig.scheduleLabel.isNotBlank() && location.isNotBlank(),
                                    modifier = Modifier.weight(1.4f).testTag("create_workspace_submit")
                                ) {
                                    if (isBusy || savingGroupIcon) {
                                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    Text("Simpan & Mulai")
                                }
                            }
                        }
                    }
                }

                "join" -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(22.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Gabung ke Grup Arisan",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Pindai QR grup dari pengurus atau masukkan kode undangan secara manual.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = {
                                    scanErrorMessage = null
                                    scanStatusMessage = null
                                    launchGroupQrScanner(
                                        context = context,
                                        onCodeScanned = { scannedCode ->
                                            joinCode = scannedCode
                                            scanStatusMessage = "Kode QR terbaca: $scannedCode. Tekan Gabung Grup untuk masuk."
                                        },
                                        onError = { err ->
                                            scanErrorMessage = err
                                        }
                                    )
                                },
                                enabled = !isBusy,
                                modifier = Modifier.fillMaxWidth().testTag("scan_group_qr_button")
                            ) {
                                Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Scan QR Grup")
                            }
                            if (scanStatusMessage != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = scanStatusMessage!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            if (scanErrorMessage != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = scanErrorMessage!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = joinCode,
                                onValueChange = {
                                    joinCode = it.uppercase().take(20)
                                    scanStatusMessage = null
                                },
                                label = { Text("Kode Undangan Grup") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("join_code_input")
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Setelah masuk, Anda terdaftar sebagai Anggota Grup. Jika ingin ikut arisan, pilih nama Anda yang sudah diatur oleh pengurus.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        onClearPendingJoinCode()
                                        if (canGoBack && initialMode == "join") onBack()
                                        else mode = "pick"
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Kembali")
                                }
                                Button(
                                    onClick = {
                                        onRequestJoin(joinCode)
                                        onClearPendingJoinCode()
                                    },
                                    enabled = !isBusy && joinCode.trim().length >= 4,
                                    modifier = Modifier.weight(1.4f).testTag("join_submit_button")
                                ) {
                                    if (isBusy) {
                                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    Text("Gabung Grup")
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

@Composable
private fun RoleChoiceCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    buttonLabel: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth().testTag(testTag)
            ) {
                Text(buttonLabel)
            }
        }
    }
}
