package com.example.ui.components

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R

/**
 * Displays a group icon automatically clipped to a perfect circle.
 * Falls back cleanly to the default ArisanKita app logo if no custom photo is set or fails to load.
 */
@Composable
fun GroupIcon(
    iconUrl: String?,
    groupName: String,
    sizeDp: Int = 36,
    modifier: Modifier = Modifier,
    borderColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
    showBorder: Boolean = true,
) {
    val context = LocalContext.current
    val cleanUrl = iconUrl?.trim().orEmpty()
    var imageFailed by remember(cleanUrl) { mutableStateOf(false) }

    val innerContent: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (cleanUrl.isNotEmpty() && !imageFailed) {
                val request = remember(context, cleanUrl) {
                    ImageRequest.Builder(context)
                        .data(cleanUrl)
                        .crossfade(true)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = "Ikon grup $groupName",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                    onError = { imageFailed = true }
                )
            } else {
                Image(
                    painter = painterResource(R.drawable.logo_arisankita),
                    contentDescription = "Ikon grup $groupName",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(2.dp)
                )
            }
        }
    }

    if (showBorder) {
        Surface(
            modifier = modifier.size(sizeDp.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, borderColor),
            shadowElevation = 1.dp
        ) {
            innerContent()
        }
    } else {
        Surface(
            modifier = modifier.size(sizeDp.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface
        ) {
            innerContent()
        }
    }
}

suspend fun savePickedGroupIconToInternalStorage(
    context: Context,
    key: String,
    sourceUri: Uri,
): String? = savePickedSquareImageToInternalStorage(
    context = context,
    filePrefix = "group_icon_${key.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40)}",
    sourceUri = sourceUri,
)

/**
 * Reusable zero-permission circular group photo picker row.
 * Previews selected photos immediately cropped into a circle before saving.
 */
@Composable
fun GroupIconPickerSection(
    currentIconUrl: String,
    pendingUri: Uri?,
    groupName: String,
    enabled: Boolean = true,
    onPickUri: (Uri) -> Unit,
    onResetDefault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickUri(uri)
    }

    val previewModel = pendingUri?.toString() ?: currentIconUrl
    val hasCustomIcon = previewModel.isNotBlank()

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier.size(92.dp),
            contentAlignment = Alignment.Center
        ) {
            GroupIcon(
                iconUrl = previewModel,
                groupName = groupName.ifBlank { "Grup Arisan" },
                sizeDp = 80,
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                showBorder = true
            )
            IconButton(
                onClick = {
                    pickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                enabled = enabled,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 4.dp, y = 4.dp)
                    .testTag("group_icon_camera_button")
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 2.dp,
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoCamera,
                            contentDescription = "Pilih foto ikon grup",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = {
                    pickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                enabled = enabled,
                modifier = Modifier.testTag("group_icon_pick_button")
            ) {
                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (hasCustomIcon) "Ganti Ikon Grup" else "Pilih Foto Grup")
            }
            if (hasCustomIcon) {
                TextButton(
                    onClick = onResetDefault,
                    enabled = enabled,
                    modifier = Modifier.testTag("group_icon_reset_button")
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Logo Default")
                }
            }
        }

        Text(
            text = "Foto otomatis dipotong berbentuk bulat sebagai ikon grup.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
