package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

@Composable
fun UserAvatar(
    photoUrl: String?,
    displayName: String,
    sizeDp: Int = 40,
    modifier: Modifier = Modifier,
    fallbackPhotoUrl: String? = null,
    showBorder: Boolean = false,
) {
    val context = LocalContext.current
    val primary = photoUrl?.trim().orEmpty()
    val fallback = fallbackPhotoUrl?.trim().orEmpty()

    var useFallbackUrl by remember(primary, fallback) { mutableStateOf(false) }
    var imageFailed by remember(primary, fallback) { mutableStateOf(false) }

    val activeUrl = when {
        primary.isNotEmpty() && !useFallbackUrl -> primary
        fallback.isNotEmpty() -> fallback
        else -> ""
    }

    val containerModifier = modifier.size(sizeDp.dp)
    val content: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            InitialAvatar(
                name = displayName,
                sizeDp = sizeDp
            )
            if (activeUrl.isNotEmpty() && !imageFailed) {
                val request = remember(context, activeUrl) {
                    ImageRequest.Builder(context)
                        .data(activeUrl)
                        .crossfade(true)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = "Foto profil $displayName",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                    onError = {
                        if (!useFallbackUrl && fallback.isNotEmpty() && fallback != primary) {
                            useFallbackUrl = true
                        } else {
                            imageFailed = true
                        }
                    }
                )
            }
        }
    }

    if (showBorder) {
        Surface(
            modifier = containerModifier,
            shape = CircleShape,
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            content()
        }
    } else {
        Box(modifier = containerModifier) {
            content()
        }
    }
}

suspend fun savePickedSquareImageToInternalStorage(
    context: Context,
    filePrefix: String,
    sourceUri: Uri,
    maxDim: Int = 512,
): String? = withContext(Dispatchers.IO) {
    try {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val rawWidth = boundsOpts.outWidth
        val rawHeight = boundsOpts.outHeight
        if (rawWidth <= 0 || rawHeight <= 0) return@withContext null

        var sampleSize = 1
        while (rawWidth / sampleSize > maxDim * 2 || rawHeight / sampleSize > maxDim * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return@withContext null

        val rotationDegrees = try {
            resolver.openInputStream(sourceUri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (_: Exception) {
            0f
        }

        val oriented = if (rotationDegrees != 0f) {
            val matrix = Matrix().apply { postRotate(rotationDegrees) }
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val squareSize = min(oriented.width, oriented.height)
        val xOffset = (oriented.width - squareSize) / 2
        val yOffset = (oriented.height - squareSize) / 2
        val cropped = Bitmap.createBitmap(oriented, xOffset, yOffset, squareSize, squareSize).also {
            if (it !== oriented) oriented.recycle()
        }

        val finalSize = min(squareSize, maxDim)
        val scaled = if (cropped.width > finalSize) {
            Bitmap.createScaledBitmap(cropped, finalSize, finalSize, true).also {
                if (it !== cropped) cropped.recycle()
            }
        } else {
            cropped
        }

        val safePrefix = filePrefix.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(64)
        val outFile = File(context.filesDir, "${safePrefix}_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
        }
        scaled.recycle()

        // Clean up older files sharing the same prefix
        context.filesDir.listFiles { file ->
            file.name.startsWith("${safePrefix}_") && file.name != outFile.name
        }?.forEach { old ->
            try { old.delete() } catch (_: Exception) {}
        }

        "file://${outFile.absolutePath}"
    } catch (_: Exception) {
        null
    }
}

suspend fun savePickedAvatarToInternalStorage(
    context: Context,
    uid: String,
    sourceUri: Uri,
): String? = savePickedSquareImageToInternalStorage(
    context = context,
    filePrefix = "profile_avatar_${uid.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40)}",
    sourceUri = sourceUri,
)

@Composable
fun ProfileDialog(
    uid: String,
    userProfile: UserProfile?,
    fallbackName: String,
    email: String,
    googlePhotoUrl: String,
    isOwner: Boolean,
    isBusy: Boolean,
    linkedMemberNames: List<String> = emptyList(),
    onOpenClaimMembers: () -> Unit = {},
    onSaveProfile: (displayName: String, phone: String, photoUrl: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val savedPhotoUrl = userProfile?.photoUrl?.trim().orEmpty()
    val initialPhotoUrl = savedPhotoUrl.ifEmpty { googlePhotoUrl.trim() }

    var displayName by remember(userProfile?.displayName, fallbackName) {
        mutableStateOf(userProfile?.displayName?.takeIf { it.isNotBlank() } ?: fallbackName)
    }
    var phone by remember(userProfile?.phone) {
        mutableStateOf(userProfile?.phone.orEmpty())
    }
    var selectedPhotoUrl by remember(initialPhotoUrl) {
        mutableStateOf(initialPhotoUrl)
    }
    var pickedGalleryUri by remember { mutableStateOf<Uri?>(null) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var photoError by remember { mutableStateOf<String?>(null) }

    val previewPhotoModel = pickedGalleryUri?.toString() ?: selectedPhotoUrl
    val isUsingGoogleDefault = pickedGalleryUri == null &&
        googlePhotoUrl.isNotBlank() &&
        selectedPhotoUrl == googlePhotoUrl.trim()
    val isUsingCustom = pickedGalleryUri != null ||
        (selectedPhotoUrl.isNotBlank() && selectedPhotoUrl != googlePhotoUrl.trim())

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedGalleryUri = uri
            photoError = null
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isProcessingPhoto) onDismiss() },
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Profil Saya",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                RoleBadge(isOwner = isOwner)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Avatar with accessible 48.dp edit button overlay
                Box(
                    modifier = Modifier.size(108.dp),
                    contentAlignment = Alignment.Center
                ) {
                    UserAvatar(
                        photoUrl = previewPhotoModel,
                        displayName = displayName.ifBlank { fallbackName },
                        sizeDp = 96,
                        fallbackPhotoUrl = googlePhotoUrl,
                        showBorder = true
                    )
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isProcessingPhoto && !isBusy,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 4.dp, y = 4.dp)
                            .testTag("profile_pick_photo_icon_button")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            shadowElevation = 2.dp,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.PhotoCamera,
                                    contentDescription = "Ubah foto profil",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Photo source badge
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isUsingGoogleDefault) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    } else if (isUsingCustom) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = when {
                            isUsingGoogleDefault -> "Foto Akun Google (default)"
                            isUsingCustom -> "Foto Profil Kustom"
                            else -> "Inisial Nama"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                // Photo action buttons
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isProcessingPhoto && !isBusy,
                        modifier = Modifier.testTag("profile_pick_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Ubah Foto")
                    }
                    if (googlePhotoUrl.isNotBlank() && !isUsingGoogleDefault) {
                        TextButton(
                            onClick = {
                                pickedGalleryUri = null
                                selectedPhotoUrl = googlePhotoUrl.trim()
                                photoError = null
                            },
                            enabled = !isProcessingPhoto && !isBusy,
                            modifier = Modifier.testTag("profile_reset_google_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Foto Google")
                        }
                    }
                }

                if (photoError != null) {
                    Text(
                        text = photoError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(80) },
                    label = { Text("Nama Tampilan") },
                    leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                    singleLine = true,
                    enabled = !isProcessingPhoto && !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_input")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(30) },
                    label = { Text("Nomor HP / WhatsApp (opsional)") },
                    leadingIcon = { Icon(Icons.Outlined.Phone, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    enabled = !isProcessingPhoto && !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_phone_input")
                )

                if (email.isNotBlank()) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = {},
                        label = { Text("Email Akun Google") },
                        leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                        singleLine = true,
                        enabled = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Nama Anggota Milik Saya",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = if (linkedMemberNames.isNotEmpty()) {
                                    linkedMemberNames.joinToString(", ") + " (${linkedMemberNames.size} nama)"
                                } else {
                                    "Belum dipilih (bisa pilih > 1 nama)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        TextButton(
                            onClick = {
                                onDismiss()
                                onOpenClaimMembers()
                            },
                            modifier = Modifier.testTag("profile_claim_members_button")
                        ) {
                            Text("Pilih")
                        }
                    }
                }

                if (isUsingCustom) {
                    Text(
                        text = "Foto pilihan disimpan di perangkat ini. Anda bisa kembali ke foto akun Google kapan saja.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Text(
                        text = "Secara default menggunakan foto profil akun Google Anda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                if (isProcessingPhoto) {
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("Memproses foto...", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = displayName.trim()
                    if (trimmedName.isEmpty()) return@Button
                    val pendingUri = pickedGalleryUri
                    if (pendingUri != null) {
                        isProcessingPhoto = true
                        photoError = null
                        scope.launch {
                            val savedPath = savePickedAvatarToInternalStorage(context, uid, pendingUri)
                            isProcessingPhoto = false
                            if (savedPath != null) {
                                onSaveProfile(trimmedName, phone.trim(), savedPath)
                            } else {
                                photoError = "Gagal membaca foto. Silakan pilih foto lain."
                            }
                        }
                    } else {
                        onSaveProfile(trimmedName, phone.trim(), selectedPhotoUrl)
                    }
                },
                enabled = displayName.isNotBlank() && !isProcessingPhoto && !isBusy,
                modifier = Modifier.testTag("profile_save_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isProcessingPhoto,
                modifier = Modifier.testTag("profile_cancel_button")
            ) {
                Text("Tutup")
            }
        }
    )
}
