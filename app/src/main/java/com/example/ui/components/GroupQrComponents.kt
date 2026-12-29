package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.Workspace
import com.example.ui.theme.JetBrainsMono
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

private const val QR_PAYLOAD_PREFIX = "ARISANKITA:JOIN:"
private val INVITE_CODE_REGEX = Regex("^[A-Z0-9_\\-]{4,20}$")

fun buildGroupQrPayload(inviteCode: String): String {
    val clean = inviteCode.trim().uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9_\\-]"), "").take(20)
    return "$QR_PAYLOAD_PREFIX$clean"
}

fun parseGroupQrPayload(rawValue: String): String? {
    val trimmed = rawValue.trim()
    val candidate = if (trimmed.startsWith(QR_PAYLOAD_PREFIX, ignoreCase = true)) {
        trimmed.substring(QR_PAYLOAD_PREFIX.length).trim()
    } else {
        trimmed
    }.uppercase(Locale.ROOT)
    return candidate.takeIf { INVITE_CODE_REGEX.matches(it) }
}

fun generateQrBitmap(payload: String, sizePx: Int = 720): Bitmap? {
    if (payload.isBlank()) return null
    return try {
        val hints = mapOf(
            EncodeHintType.MARGIN to 2,
            EncodeHintType.CHARACTER_SET to "UTF-8",
        )
        val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE
            }
        }
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    } catch (e: Exception) {
        Log.w("GroupQr", "Failed to generate QR bitmap", e)
        null
    }
}

fun shareQrCodeImage(context: Context, workspace: Workspace, bitmap: Bitmap?) {
    val shareText = buildString {
        appendLine("Yuk bergabung ke grup arisan \"${workspace.name}\" di aplikasi ArisanKita!")
        appendLine("Kode Undangan: ${workspace.inviteCode}")
        appendLine("Jadwal: ${workspace.meetingSchedule} di ${workspace.meetingLocation}")
        append("Scan QR ini atau masukkan kode undangan di aplikasi.")
    }
    try {
        if (bitmap != null) {
            val dir = File(context.cacheDir, "qr_codes").apply { mkdirs() }
            val safeName = workspace.inviteCode.replace(Regex("[^A-Za-z0-9_\\-]"), "_").ifBlank { "grup" }
            val file = File(dir, "qr_$safeName.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, shareText)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Bagikan QR Grup"))
            return
        }
    } catch (e: Exception) {
        Log.w("GroupQr", "Image share failed, falling back to text share", e)
    }

    val fallback = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(Intent.createChooser(fallback, "Bagikan Kode Grup"))
}

fun launchGroupQrScanner(
    context: Context,
    onCodeScanned: (String) -> Unit,
    onError: (String) -> Unit,
    onCancelled: () -> Unit = {},
) {
    try {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()
        val scanner = GmsBarcodeScanning.getClient(context, options)
        scanner.startScan()
            .addOnSuccessListener { barcode ->
                val raw = barcode.rawValue.orEmpty()
                val parsed = parseGroupQrPayload(raw)
                if (parsed != null) {
                    onCodeScanned(parsed)
                } else {
                    onError("Kode QR bukan kode grup ArisanKita yang valid.")
                }
            }
            .addOnCanceledListener {
                onCancelled()
            }
            .addOnFailureListener { err ->
                Log.w("GroupQr", "QR scan unavailable or failed", err)
                onError("Pemindai QR belum tersedia di perangkat ini. Silakan ketik kode grup secara manual.")
            }
    } catch (e: Exception) {
        Log.w("GroupQr", "Unable to start QR scanner", e)
        onError("Pemindai QR tidak dapat dibuka. Silakan ketik kode grup secara manual.")
    }
}

@Composable
fun GroupQrDialog(
    workspace: Workspace,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val qrPayload = remember(workspace.inviteCode) { buildGroupQrPayload(workspace.inviteCode) }
    val qrBitmap = remember(qrPayload) { generateQrBitmap(qrPayload, 720) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.QrCode2, contentDescription = null) },
        title = {
            Text(
                text = "QR Undangan Grup",
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = workspace.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                // Always render QR on pure white surface so cameras can scan reliably in Dark Theme too
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth(0.86f)
                        .aspectRatio(1f)
                ) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "Kode QR untuk bergabung ke ${workspace.name}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.padding(14.dp)
                        )
                    } else {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "Gagal membuat gambar QR. Gunakan kode di bawah ini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.DarkGray,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = workspace.inviteCode,
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                    )
                }
                Text(
                    text = "Minta anggota memindai kode QR ini dari menu \"Gabung dengan Kode / QR\" untuk bergabung ke grup.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cb?.setPrimaryClip(ClipData.newPlainText("Kode Grup ArisanKita", workspace.inviteCode))
                            Toast.makeText(context, "Kode grup disalin!", Toast.LENGTH_SHORT).show()
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).testTag("copy_group_code_button")
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Salin", maxLines = 1)
                    }
                    Button(
                        onClick = { shareQrCodeImage(context, workspace, qrBitmap) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).testTag("share_group_qr_button")
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Bagikan", maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}
