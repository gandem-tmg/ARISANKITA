package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Workspace
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToLong

data class MeetingScheduleConfig(
    val scheduleLabel: String = "Minggu ke-1, 16:00 WIB",
    val frequency: String = "bulanan", // harian | mingguan | bulanan | kustom
    val interval: Long = 1L,
    val intervalUnit: String = "bulan", // hari | minggu | bulan
    val nextMeetingDateMillis: Long = 0L,
    val nextMeetingTime: String = "16:00 WIB",
    val nextMeetingHost: String = "",
    val nextMeetingNotes: String = "",
)

fun Workspace.toMeetingConfig(): MeetingScheduleConfig = MeetingScheduleConfig(
    scheduleLabel = meetingSchedule.ifBlank { "Setiap bulan" },
    frequency = meetingFrequency.ifBlank { "bulanan" },
    interval = meetingInterval.coerceIn(1L, 36L),
    intervalUnit = meetingIntervalUnit.ifBlank { "bulan" },
    nextMeetingDateMillis = nextMeetingDateMillis.coerceAtLeast(0L),
    nextMeetingTime = nextMeetingTime,
    nextMeetingHost = nextMeetingHost,
    nextMeetingNotes = nextMeetingNotes,
)

fun frequencyShortBadge(frequency: String, interval: Long, unit: String): String {
    val safeInterval = interval.coerceIn(1L, 36L)
    val safeUnit = when (unit) {
        "hari", "minggu", "bulan" -> unit
        else -> "bulan"
    }
    return when (frequency) {
        "harian" -> "Harian"
        "mingguan" -> "Mingguan"
        "bulanan" -> "Bulanan"
        "kustom" -> if (safeInterval == 1L) "Tiap $safeUnit" else "$safeInterval $safeUnit sekali"
        else -> "Bulanan"
    }
}

fun frequencyDisplayLabel(frequency: String, interval: Long, unit: String): String {
    val safeInterval = interval.coerceIn(1L, 36L)
    val safeUnit = when (unit) {
        "hari", "minggu", "bulan" -> unit
        else -> "bulan"
    }
    return when (frequency) {
        "harian" -> "Setiap hari (Harian)"
        "mingguan" -> "Setiap minggu (Mingguan)"
        "bulanan" -> "Setiap bulan (Bulanan)"
        "kustom" -> if (safeInterval == 1L) "Setiap 1 $safeUnit sekali"
        else "Setiap $safeInterval $safeUnit sekali"
        else -> "Setiap bulan (Bulanan)"
    }
}

fun formatMeetingDate(millis: Long): String {
    if (millis <= 0L) return "Belum dijadwalkan"
    val formatter = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.forLanguageTag("id-ID"))
    return formatter.format(Date(millis))
}

fun formatMeetingDateShort(millis: Long): String {
    if (millis <= 0L) return "Pilih Tanggal"
    val formatter = SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("id-ID"))
    return formatter.format(Date(millis))
}

fun computeNextMeetingMillis(
    baseMillis: Long,
    frequency: String,
    interval: Long,
    unit: String,
): Long {
    val cal = Calendar.getInstance()
    if (baseMillis > 0L) {
        cal.timeInMillis = baseMillis
    } else {
        cal.set(Calendar.HOUR_OF_DAY, 12)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
    }
    val safeInterval = interval.coerceIn(1L, 36L).toInt()
    when (frequency) {
        "harian" -> cal.add(Calendar.DAY_OF_YEAR, 1)
        "mingguan" -> cal.add(Calendar.WEEK_OF_YEAR, 1)
        "bulanan" -> cal.add(Calendar.MONTH, 1)
        "kustom" -> when (unit) {
            "hari" -> cal.add(Calendar.DAY_OF_YEAR, safeInterval)
            "minggu" -> cal.add(Calendar.WEEK_OF_YEAR, safeInterval)
            else -> cal.add(Calendar.MONTH, safeInterval)
        }
        else -> cal.add(Calendar.MONTH, 1)
    }
    return cal.timeInMillis
}

fun daysUntilMeetingLabel(targetMillis: Long): String? {
    if (targetMillis <= 0L) return null
    val today = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val target = Calendar.getInstance().apply {
        timeInMillis = targetMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val diffDays = ((target.timeInMillis - today.timeInMillis) / 86_400_000.0).roundToLong()
    return when {
        diffDays == 0L -> "Hari ini"
        diffDays == 1L -> "Besok"
        diffDays > 1L -> "$diffDays hari lagi"
        diffDays == -1L -> "Kemarin"
        else -> "${-diffDays} hari lalu"
    }
}

private fun utcDatePickerMillisToLocalNoon(utcMillis: Long): Long {
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = utcMillis
    }
    return Calendar.getInstance().apply {
        set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
        set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
        set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

private fun localMillisToUtcDatePickerMillis(localMillis: Long): Long {
    val localCal = Calendar.getInstance().apply {
        timeInMillis = if (localMillis > 0L) localMillis else System.currentTimeMillis()
    }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        set(Calendar.YEAR, localCal.get(Calendar.YEAR))
        set(Calendar.MONTH, localCal.get(Calendar.MONTH))
        set(Calendar.DAY_OF_MONTH, localCal.get(Calendar.DAY_OF_MONTH))
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeetingScheduleEditor(
    config: MeetingScheduleConfig,
    onConfigChange: (MeetingScheduleConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var customIntervalText by remember(config.interval) {
        mutableStateOf(config.interval.coerceIn(1L, 36L).toString())
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                Icons.Outlined.EventRepeat,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Frekuensi Jadwal Pertemuan",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "harian" to "Harian",
                "mingguan" to "Mingguan",
                "bulanan" to "Bulanan",
                "kustom" to "Kustom",
            ).forEach { (key, label) ->
                FilterChip(
                    selected = config.frequency == key,
                    onClick = {
                        val updatedInterval = when (key) {
                            "kustom" -> if (config.interval <= 1L) 3L else config.interval
                            else -> 1L
                        }
                        val updatedUnit = when (key) {
                            "harian" -> "hari"
                            "mingguan" -> "minggu"
                            "bulanan" -> "bulan"
                            else -> config.intervalUnit.ifBlank { "bulan" }
                        }
                        onConfigChange(
                            config.copy(
                                frequency = key,
                                interval = updatedInterval,
                                intervalUnit = updatedUnit,
                            )
                        )
                    },
                    label = { Text(label) },
                    modifier = Modifier.testTag("freq_chip_$key")
                )
            }
        }

        if (config.frequency == "kustom") {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Pilihan Cepat",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            Triple(2L, "minggu", "2 Minggu"),
                            Triple(2L, "bulan", "2 Bulan"),
                            Triple(3L, "bulan", "3 Bulan"),
                            Triple(6L, "bulan", "6 Bulan"),
                            Triple(12L, "bulan", "1 Tahun"),
                        ).forEach { (iv, unit, label) ->
                            FilterChip(
                                selected = config.interval == iv && config.intervalUnit == unit,
                                onClick = {
                                    customIntervalText = iv.toString()
                                    onConfigChange(
                                        config.copy(
                                            frequency = "kustom",
                                            interval = iv,
                                            intervalUnit = unit,
                                        )
                                    )
                                },
                                label = { Text(label) }
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customIntervalText,
                            onValueChange = { raw ->
                                val digits = raw.filter(Char::isDigit).take(2)
                                customIntervalText = digits
                                val parsed = digits.toLongOrNull()
                                if (parsed != null && parsed in 1L..36L) {
                                    onConfigChange(config.copy(interval = parsed))
                                }
                            },
                            label = { Text("Setiap") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.width(88.dp).testTag("custom_interval_input")
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("hari" to "Hari", "minggu" to "Minggu", "bulan" to "Bulan").forEach { (uKey, uLabel) ->
                                FilterChip(
                                    selected = config.intervalUnit == uKey,
                                    onClick = { onConfigChange(config.copy(intervalUnit = uKey)) },
                                    label = { Text(uLabel) }
                                )
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Frekuensi: ${frequencyDisplayLabel(config.frequency, config.interval, config.intervalUnit)}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        OutlinedTextField(
            value = config.scheduleLabel,
            onValueChange = { onConfigChange(config.copy(scheduleLabel = it.take(120))) },
            label = { Text("Keterangan Jadwal Rutin") },
            placeholder = { Text("mis. Minggu ke-1, 16:00 WIB") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(top = 4.dp)
        ) {
            Icon(
                Icons.Outlined.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Informasi Pertemuan Selanjutnya",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.weight(1.25f).testTag("pick_next_meeting_date")
            ) {
                Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = formatMeetingDateShort(config.nextMeetingDateMillis),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = {
                    val nextMillis = computeNextMeetingMillis(
                        baseMillis = config.nextMeetingDateMillis,
                        frequency = config.frequency,
                        interval = config.interval,
                        unit = config.intervalUnit,
                    )
                    onConfigChange(config.copy(nextMeetingDateMillis = nextMillis))
                },
                modifier = Modifier.weight(0.75f).testTag("auto_next_meeting_date")
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Otomatis", maxLines = 1)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = config.nextMeetingTime,
                onValueChange = { onConfigChange(config.copy(nextMeetingTime = it.take(40))) },
                label = { Text("Jam (opsional)") },
                placeholder = { Text("16:00 WIB") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = config.nextMeetingHost,
                onValueChange = { onConfigChange(config.copy(nextMeetingHost = it.take(100))) },
                label = { Text("Tuan Rumah / PIC") },
                placeholder = { Text("Bu Sari Blok B2") },
                singleLine = true,
                modifier = Modifier.weight(1.3f)
            )
        }

        OutlinedTextField(
            value = config.nextMeetingNotes,
            onValueChange = { onConfigChange(config.copy(nextMeetingNotes = it.take(300))) },
            label = { Text("Agenda / Catatan Pertemuan Selanjutnya") },
            placeholder = { Text("mis. Kocokan putaran berikutnya & arisan kas") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showDatePicker) {
        val initialUtc = remember(config.nextMeetingDateMillis) {
            localMillisToUtcDatePickerMillis(config.nextMeetingDateMillis)
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtc)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { utcMillis ->
                            onConfigChange(
                                config.copy(
                                    nextMeetingDateMillis = utcDatePickerMillisToLocalNoon(utcMillis)
                                )
                            )
                        }
                        showDatePicker = false
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
