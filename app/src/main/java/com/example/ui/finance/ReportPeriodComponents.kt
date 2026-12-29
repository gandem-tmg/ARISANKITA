package com.example.ui.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FinanceTransaction
import com.example.data.Workspace
import com.example.ui.components.frequencyShortBadge
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val ID_LOCALE: Locale = Locale.forLanguageTag("id-ID")

private val MONTH_NAMES_SHORT = listOf(
    "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
    "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
)

private val MONTH_NAMES_FULL = listOf(
    "Januari", "Februari", "Maret", "April", "Mei", "Juni",
    "Juli", "Agustus", "September", "Oktober", "November", "Desember"
)

enum class ReportPeriodMode {
    DAILY,
    WEEKLY,
    MONTHLY,
    CUSTOM_DAYS,
    CUSTOM_WEEKS,
    CUSTOM_MONTHS,
}

data class ReportPeriod(
    val mode: ReportPeriodMode,
    val startMillis: Long,
    val endMillis: Long,
    val label: String,
    val subtitle: String,
    val anchorMillis: Long,
    val isCurrent: Boolean,
)

fun Workspace.reportPeriodMode(): ReportPeriodMode {
    val freq = meetingFrequency.ifBlank { "bulanan" }
    val interval = meetingInterval.coerceIn(1L, 36L)
    val unit = meetingIntervalUnit.ifBlank { "bulan" }
    return when (freq) {
        "harian" -> ReportPeriodMode.DAILY
        "mingguan" -> ReportPeriodMode.WEEKLY
        "bulanan" -> ReportPeriodMode.MONTHLY
        "kustom" -> when (unit) {
            "hari" -> if (interval == 1L) ReportPeriodMode.DAILY else ReportPeriodMode.CUSTOM_DAYS
            "minggu" -> if (interval == 1L) ReportPeriodMode.WEEKLY else ReportPeriodMode.CUSTOM_WEEKS
            else -> if (interval == 1L) ReportPeriodMode.MONTHLY else ReportPeriodMode.CUSTOM_MONTHS
        }
        else -> ReportPeriodMode.MONTHLY
    }
}

private fun floorDiv(a: Long, b: Long): Long {
    var q = a / b
    if ((a xor b) < 0L && q * b != a) {
        q -= 1L
    }
    return q
}

private fun localStartOfDay(millis: Long): Calendar = Calendar.getInstance().apply {
    timeInMillis = millis
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}

private fun localEndOfDay(cal: Calendar): Long = (cal.clone() as Calendar).apply {
    set(Calendar.HOUR_OF_DAY, 23)
    set(Calendar.MINUTE, 59)
    set(Calendar.SECOND, 59)
    set(Calendar.MILLISECOND, 999)
}.timeInMillis

private fun startOfIsoWeek(millis: Long): Calendar = localStartOfDay(millis).apply {
    firstDayOfWeek = Calendar.MONDAY
    val dow = get(Calendar.DAY_OF_WEEK)
    val daysSinceMonday = if (dow == Calendar.SUNDAY) 6 else (dow - Calendar.MONDAY)
    add(Calendar.DAY_OF_YEAR, -daysSinceMonday)
}

private fun dayIndexFromCal(cal: Calendar): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        set(Calendar.YEAR, cal.get(Calendar.YEAR))
        set(Calendar.MONTH, cal.get(Calendar.MONTH))
        set(Calendar.DAY_OF_MONTH, cal.get(Calendar.DAY_OF_MONTH))
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return utc.timeInMillis / 86_400_000L
}

private fun formatDateRangeShort(startCal: Calendar, endCal: Calendar): String {
    val sYear = startCal.get(Calendar.YEAR)
    val eYear = endCal.get(Calendar.YEAR)
    val sMonth = startCal.get(Calendar.MONTH)
    val eMonth = endCal.get(Calendar.MONTH)
    val sDay = startCal.get(Calendar.DAY_OF_MONTH)
    val eDay = endCal.get(Calendar.DAY_OF_MONTH)
    return when {
        sYear == eYear && sMonth == eMonth && sDay == eDay ->
            "$sDay ${MONTH_NAMES_SHORT[sMonth]} $sYear"
        sYear == eYear && sMonth == eMonth ->
            "$sDay – $eDay ${MONTH_NAMES_SHORT[sMonth]} $sYear"
        sYear == eYear ->
            "$sDay ${MONTH_NAMES_SHORT[sMonth]} – $eDay ${MONTH_NAMES_SHORT[eMonth]} $sYear"
        else ->
            "$sDay ${MONTH_NAMES_SHORT[sMonth]} $sYear – $eDay ${MONTH_NAMES_SHORT[eMonth]} $eYear"
    }
}

private fun formatMonthRange(startYear: Int, startMonth: Int, endYear: Int, endMonth: Int): String {
    return when {
        startYear == endYear && startMonth == endMonth ->
            "${MONTH_NAMES_FULL[startMonth]} $startYear"
        startYear == endYear && startMonth == 0 && endMonth == 11 ->
            "Tahun $startYear"
        startYear == endYear ->
            "${MONTH_NAMES_SHORT[startMonth]} – ${MONTH_NAMES_SHORT[endMonth]} $startYear"
        else ->
            "${MONTH_NAMES_SHORT[startMonth]} $startYear – ${MONTH_NAMES_SHORT[endMonth]} $endYear"
    }
}

private fun monthIndex(year: Int, month: Int): Int = year * 12 + month

private fun calendarFromMonthIndex(idx: Int, day: Int = 1): Calendar {
    val y = Math.floorDiv(idx, 12)
    val m = idx - y * 12
    return Calendar.getInstance().apply {
        set(Calendar.YEAR, y)
        set(Calendar.MONTH, m)
        set(Calendar.DAY_OF_MONTH, day)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
}

fun buildReportPeriod(
    workspace: Workspace,
    referenceMillis: Long,
    nowMillis: Long = System.currentTimeMillis(),
): ReportPeriod {
    val mode = workspace.reportPeriodMode()
    val interval = workspace.meetingInterval.coerceIn(1L, 36L).toInt()
    val anchorBase = if (workspace.nextMeetingDateMillis > 0L) workspace.nextMeetingDateMillis else nowMillis

    return when (mode) {
        ReportPeriodMode.DAILY -> {
            val startCal = localStartOfDay(referenceMillis)
            val endMillis = localEndOfDay(startCal)
            val dayName = SimpleDateFormat("EEEE", ID_LOCALE).format(Date(startCal.timeInMillis))
            val label = SimpleDateFormat("d MMM yyyy", ID_LOCALE).format(Date(startCal.timeInMillis))
            val nowStart = localStartOfDay(nowMillis).timeInMillis
            ReportPeriod(
                mode = mode,
                startMillis = startCal.timeInMillis,
                endMillis = endMillis,
                label = label,
                subtitle = if (startCal.timeInMillis == nowStart) "Hari ini • $dayName" else dayName,
                anchorMillis = startCal.timeInMillis,
                isCurrent = nowMillis in startCal.timeInMillis..endMillis,
            )
        }

        ReportPeriodMode.WEEKLY -> {
            val startCal = startOfIsoWeek(referenceMillis)
            val endCal = (startCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, 6)
            }
            val endMillis = localEndOfDay(endCal)
            val thursday = (startCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, 3)
            }
            val weekOfMonth = ((thursday.get(Calendar.DAY_OF_MONTH) - 1) / 7) + 1
            val monthShort = MONTH_NAMES_SHORT[thursday.get(Calendar.MONTH)]
            val isCurrent = nowMillis in startCal.timeInMillis..endMillis
            val subtitlePrefix = if (isCurrent) "Minggu ini • " else ""
            ReportPeriod(
                mode = mode,
                startMillis = startCal.timeInMillis,
                endMillis = endMillis,
                label = formatDateRangeShort(startCal, endCal),
                subtitle = "${subtitlePrefix}Minggu ke-$weekOfMonth $monthShort",
                anchorMillis = startCal.timeInMillis,
                isCurrent = isCurrent,
            )
        }

        ReportPeriodMode.MONTHLY -> {
            val startCal = localStartOfDay(referenceMillis).apply {
                set(Calendar.DAY_OF_MONTH, 1)
            }
            val endCal = (startCal.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            }
            val endMillis = localEndOfDay(endCal)
            val monthName = MONTH_NAMES_FULL[startCal.get(Calendar.MONTH)]
            val year = startCal.get(Calendar.YEAR)
            val isCurrent = nowMillis in startCal.timeInMillis..endMillis
            ReportPeriod(
                mode = mode,
                startMillis = startCal.timeInMillis,
                endMillis = endMillis,
                label = "$monthName $year",
                subtitle = if (isCurrent) "Bulan ini • Ketuk untuk pilih bulan" else "Ketuk untuk pilih bulan",
                anchorMillis = startCal.timeInMillis,
                isCurrent = isCurrent,
            )
        }

        ReportPeriodMode.CUSTOM_DAYS -> {
            val anchorCal = localStartOfDay(anchorBase)
            val refCal = localStartOfDay(referenceMillis)
            val diffDays = dayIndexFromCal(refCal) - dayIndexFromCal(anchorCal)
            val bucket = floorDiv(diffDays, interval.toLong())
            val startCal = (anchorCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, (bucket * interval).toInt())
            }
            val endCal = (startCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, interval - 1)
            }
            val endMillis = localEndOfDay(endCal)
            val isCurrent = nowMillis in startCal.timeInMillis..endMillis
            ReportPeriod(
                mode = mode,
                startMillis = startCal.timeInMillis,
                endMillis = endMillis,
                label = formatDateRangeShort(startCal, endCal),
                subtitle = if (isCurrent) "Periode ini • Tiap $interval hari" else "Periode tiap $interval hari",
                anchorMillis = startCal.timeInMillis,
                isCurrent = isCurrent,
            )
        }

        ReportPeriodMode.CUSTOM_WEEKS -> {
            val anchorWeek = startOfIsoWeek(anchorBase)
            val refWeek = startOfIsoWeek(referenceMillis)
            val spanDays = (interval * 7).toLong()
            val diffDays = dayIndexFromCal(refWeek) - dayIndexFromCal(anchorWeek)
            val bucket = floorDiv(diffDays, spanDays)
            val startCal = (anchorWeek.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, (bucket * spanDays).toInt())
            }
            val endCal = (startCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, spanDays.toInt() - 1)
            }
            val endMillis = localEndOfDay(endCal)
            val isCurrent = nowMillis in startCal.timeInMillis..endMillis
            ReportPeriod(
                mode = mode,
                startMillis = startCal.timeInMillis,
                endMillis = endMillis,
                label = formatDateRangeShort(startCal, endCal),
                subtitle = if (isCurrent) "Periode ini • Tiap $interval minggu" else "Periode tiap $interval minggu",
                anchorMillis = startCal.timeInMillis,
                isCurrent = isCurrent,
            )
        }

        ReportPeriodMode.CUSTOM_MONTHS -> {
            val anchorCal = localStartOfDay(anchorBase)
            val refCal = localStartOfDay(referenceMillis)
            val anchorIdx = monthIndex(anchorCal.get(Calendar.YEAR), anchorCal.get(Calendar.MONTH))
            val refIdx = monthIndex(refCal.get(Calendar.YEAR), refCal.get(Calendar.MONTH))
            val bucket = floorDiv((refIdx - anchorIdx).toLong(), interval.toLong()).toInt()
            val startIdx = anchorIdx + bucket * interval
            val endIdx = startIdx + interval - 1
            val startCal = calendarFromMonthIndex(startIdx, 1)
            val endMonthCal = calendarFromMonthIndex(endIdx, 1)
            val endCal = (endMonthCal.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            }
            val endMillis = localEndOfDay(endCal)
            val isCurrent = nowMillis in startCal.timeInMillis..endMillis
            ReportPeriod(
                mode = mode,
                startMillis = startCal.timeInMillis,
                endMillis = endMillis,
                label = formatMonthRange(
                    startCal.get(Calendar.YEAR),
                    startCal.get(Calendar.MONTH),
                    endCal.get(Calendar.YEAR),
                    endCal.get(Calendar.MONTH),
                ),
                subtitle = if (isCurrent) "Periode ini • Tiap $interval bulan" else "Periode tiap $interval bulan",
                anchorMillis = startCal.timeInMillis,
                isCurrent = isCurrent,
            )
        }
    }
}

fun shiftReportPeriod(
    workspace: Workspace,
    current: ReportPeriod,
    direction: Int,
): ReportPeriod {
    val interval = workspace.meetingInterval.coerceIn(1L, 36L).toInt()
    val cal = localStartOfDay(current.anchorMillis)
    when (current.mode) {
        ReportPeriodMode.DAILY -> cal.add(Calendar.DAY_OF_YEAR, direction)
        ReportPeriodMode.WEEKLY -> cal.add(Calendar.DAY_OF_YEAR, direction * 7)
        ReportPeriodMode.MONTHLY -> cal.add(Calendar.MONTH, direction)
        ReportPeriodMode.CUSTOM_DAYS -> cal.add(Calendar.DAY_OF_YEAR, direction * interval)
        ReportPeriodMode.CUSTOM_WEEKS -> cal.add(Calendar.DAY_OF_YEAR, direction * interval * 7)
        ReportPeriodMode.CUSTOM_MONTHS -> cal.add(Calendar.MONTH, direction * interval)
    }
    return buildReportPeriod(workspace, cal.timeInMillis)
}

fun resolveTransactionDateMillis(tx: FinanceTransaction): Long? {
    tx.createdAt?.toDate()?.time?.let { return it }
    if (tx.dateLabel.isNotBlank()) {
        runCatching {
            SimpleDateFormat("d MMM yyyy", ID_LOCALE).parse(tx.dateLabel)?.time
        }.getOrNull()?.let { return it }
        runCatching {
            SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).parse(tx.dateLabel)?.time
        }.getOrNull()?.let { return it }
    }
    return null
}

private fun localMillisToUtcMillis(localMillis: Long): Long {
    val localCal = Calendar.getInstance().apply { timeInMillis = localMillis }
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

private fun utcMillisToLocalNoon(utcMillis: Long): Long {
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportPeriodSelectorCard(
    workspace: Workspace,
    activePeriod: ReportPeriod,
    showAll: Boolean,
    onSelectShowAll: (Boolean) -> Unit,
    onPeriodChange: (ReportPeriod) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showMonthPicker by remember { mutableStateOf(false) }

    val badge = frequencyShortBadge(
        workspace.meetingFrequency.ifBlank { "bulanan" },
        workspace.meetingInterval,
        workspace.meetingIntervalUnit.ifBlank { "bulan" },
    )
    val usesMonthPicker = activePeriod.mode == ReportPeriodMode.MONTHLY ||
        activePeriod.mode == ReportPeriodMode.CUSTOM_MONTHS
    val currentLabel = when (activePeriod.mode) {
        ReportPeriodMode.DAILY -> "Hari Ini"
        ReportPeriodMode.WEEKLY -> "Minggu Ini"
        ReportPeriodMode.MONTHLY -> "Bulan Ini"
        else -> "Periode Ini"
    }

    val chipPeriodLabel = when (activePeriod.mode) {
        ReportPeriodMode.DAILY -> "Harian"
        ReportPeriodMode.WEEKLY -> "Mingguan"
        ReportPeriodMode.MONTHLY -> "Bulanan"
        else -> "Periode"
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (usesMonthPicker) Icons.Outlined.CalendarMonth else Icons.Outlined.DateRange,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = !showAll,
                        onClick = { onSelectShowAll(false) },
                        label = { Text(chipPeriodLabel) },
                        modifier = Modifier.testTag("report_filter_period")
                    )
                    FilterChip(
                        selected = showAll,
                        onClick = { onSelectShowAll(true) },
                        label = { Text("Semua") },
                        modifier = Modifier.testTag("report_filter_all")
                    )
                }
            }

            if (!showAll) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = { onPeriodChange(shiftReportPeriod(workspace, activePeriod, -1)) },
                        modifier = Modifier.testTag("report_period_prev")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                            contentDescription = "Periode sebelumnya"
                        )
                    }

                    Surface(
                        onClick = {
                            if (usesMonthPicker) showMonthPicker = true else showDatePicker = true
                        },
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("report_period_picker")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = activePeriod.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activePeriod.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = { onPeriodChange(shiftReportPeriod(workspace, activePeriod, 1)) },
                        modifier = Modifier.testTag("report_period_next")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = "Periode berikutnya"
                        )
                    }
                }

                if (!activePeriod.isCurrent) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        TextButton(
                            onClick = {
                                onPeriodChange(buildReportPeriod(workspace, System.currentTimeMillis()))
                            },
                            modifier = Modifier.testTag("report_period_reset")
                        ) {
                            Icon(
                                Icons.Outlined.Today,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Kembali ke $currentLabel")
                        }
                    }
                }
            } else {
                Text(
                    text = "Menampilkan seluruh riwayat transaksi dari semua periode.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }

    if (showDatePicker) {
        val initialUtc = remember(activePeriod.anchorMillis) {
            localMillisToUtcMillis(activePeriod.anchorMillis)
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtc)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { utc ->
                            val pickedLocal = utcMillisToLocalNoon(utc)
                            onPeriodChange(buildReportPeriod(workspace, pickedLocal))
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

    if (showMonthPicker) {
        val initialCal = remember(activePeriod.anchorMillis) {
            localStartOfDay(activePeriod.anchorMillis)
        }
        MonthYearPickerDialog(
            initialYear = initialCal.get(Calendar.YEAR),
            initialMonth = initialCal.get(Calendar.MONTH),
            onDismiss = { showMonthPicker = false },
            onSelect = { year, month ->
                val picked = Calendar.getInstance().apply {
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, 15)
                    set(Calendar.HOUR_OF_DAY, 12)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                onPeriodChange(buildReportPeriod(workspace, picked))
                showMonthPicker = false
            }
        )
    }
}

@Composable
private fun MonthYearPickerDialog(
    initialYear: Int,
    initialMonth: Int,
    onDismiss: () -> Unit,
    onSelect: (year: Int, month: Int) -> Unit,
) {
    var year by remember { mutableIntStateOf(initialYear) }
    val todayCal = remember { Calendar.getInstance() }
    val currentYear = todayCal.get(Calendar.YEAR)
    val currentMonth = todayCal.get(Calendar.MONTH)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Bulan Laporan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { year -= 1 }) {
                        Icon(
                            Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                            contentDescription = "Tahun sebelumnya"
                        )
                    }
                    Text(
                        text = year.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { year += 1 }) {
                        Icon(
                            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = "Tahun berikutnya"
                        )
                    }
                }

                for (row in 0 until 4) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (col in 0 until 3) {
                            val monthIdx = row * 3 + col
                            val isSelected = year == initialYear && monthIdx == initialMonth
                            val isToday = year == currentYear && monthIdx == currentMonth
                            if (isSelected) {
                                Button(
                                    onClick = { onSelect(year, monthIdx) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(MONTH_NAMES_SHORT[monthIdx], maxLines = 1)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { onSelect(year, monthIdx) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = if (isToday) {
                                        ButtonDefaults.outlinedButtonColors(
                                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                        )
                                    } else {
                                        ButtonDefaults.outlinedButtonColors()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(MONTH_NAMES_SHORT[monthIdx], maxLines = 1)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSelect(currentYear, currentMonth) }
            ) {
                Text("Bulan Ini")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
