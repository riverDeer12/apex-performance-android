package software.rdd.apexperformance.ui.trainings

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import software.rdd.apexperformance.R
import software.rdd.apexperformance.core.navigation.showError
import software.rdd.apexperformance.core.network.ApiClient
import software.rdd.apexperformance.core.network.ApiException
import software.rdd.apexperformance.core.network.HttpMethod
import software.rdd.apexperformance.core.network.mapError
import software.rdd.apexperformance.core.util.DateFormats
import software.rdd.apexperformance.core.util.ToastManager
import software.rdd.apexperformance.core.util.ToastType
import software.rdd.apexperformance.model.ExternalActivity
import software.rdd.apexperformance.model.Training
import software.rdd.apexperformance.ui.components.ApexLabel
import software.rdd.apexperformance.ui.components.ApexPrimaryButton
import software.rdd.apexperformance.ui.components.ApexSectionTitle
import software.rdd.apexperformance.ui.components.apexCard
import software.rdd.apexperformance.ui.theme.ApexColors
import software.rdd.apexperformance.ui.theme.ApexText
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// Month calendar of the trainings, like the iPhone Calendar app (Monday first).
object TrainingCalendar {

    // Weeks of the month, Monday to Sunday; days outside the month are null.
    fun weeks(month: YearMonth): List<List<LocalDate?>> {
        val leading = month.atDay(1).dayOfWeek.value - DayOfWeek.MONDAY.value
        val days: List<LocalDate?> = List(leading) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
        val padded = days + List((7 - days.size % 7) % 7) { null }
        return padded.chunked(7)
    }

    // "pon", "uto"... in the app's language, Monday first.
    fun weekdaySymbols(locale: Locale = Locale.getDefault()): List<String> =
        DayOfWeek.entries.map { it.getDisplayName(java.time.format.TextStyle.SHORT_STANDALONE, locale) }

    // "Prosinac 2026".
    fun monthTitle(month: YearMonth, locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofPattern("LLLL yyyy", locale).format(month)
            .replaceFirstChar { it.titlecase(locale) }

    // Items grouped by their day in the given time zone.
    fun <T> byDay(items: List<T>, zone: ZoneId, instant: (T) -> Instant): Map<LocalDate, List<T>> =
        items.groupBy { instant(it).atZone(zone).toLocalDate() }
}

// A training or an activity from another device, as one calendar entry.
sealed class CalendarEntry(val date: Instant) {
    class TrainingEntry(val training: Training) : CalendarEntry(training.date)
    class ActivityEntry(val activity: ExternalActivity) : CalendarEntry(activity.startedAt)

    val tint: Color
        get() = when (this) {
            is TrainingEntry -> if (training.isCompleted || training.isInProgress) ApexColors.accent else ApexColors.orange
            is ActivityEntry -> ApexColors.green
        }
}

@Composable
private fun CalendarEntry.title(): String = when (this) {
    is CalendarEntry.TrainingEntry -> training.name
    is CalendarEntry.ActivityEntry -> stringResource(activity.type.title)
}

@Composable
fun TrainingsMonthCalendar(
    entries: List<CalendarEntry>,
    selectedDay: LocalDate,
    onSelectDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    var month by remember { mutableStateOf(YearMonth.from(selectedDay)) }
    val today = LocalDate.now(DateFormats.zone)
    val byDay = remember(entries) { TrainingCalendar.byDay(entries, DateFormats.zone) { it.date } }
    val locale = Locale.getDefault()

    Column(
        modifier = modifier
            .testTag("trainings-calendar")
            .fillMaxWidth()
            .apexCard()
            .pointerInput(Unit) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        if (total < -80f) month = month.plusMonths(1)
                        else if (total > 80f) month = month.minusMonths(1)
                    }
                ) { _, amount -> total += amount }
            }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                TrainingCalendar.monthTitle(month, locale),
                style = ApexText.title3.copy(fontWeight = FontWeight.Bold),
                color = ApexColors.label,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { month = YearMonth.from(today); onSelectDay(today) }) {
                Text(stringResource(R.string.calendar_today), color = ApexColors.red, fontWeight = FontWeight.SemiBold)
            }
            IconButton(onClick = { month = month.minusMonths(1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.calendar_previous_month), tint = ApexColors.red)
            }
            IconButton(onClick = { month = month.plusMonths(1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.calendar_next_month), tint = ApexColors.red)
            }
        }

        Row {
            TrainingCalendar.weekdaySymbols(locale).forEach { symbol ->
                Text(
                    symbol.uppercase(locale),
                    style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                    color = ApexColors.secondaryLabel,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        TrainingCalendar.weeks(month).forEach { week ->
            HorizontalDivider(color = ApexColors.separator, thickness = 0.5.dp)
            Row {
                week.forEach { day ->
                    Box(modifier = Modifier.weight(1f)) {
                        if (day != null) {
                            DayCell(day, byDay[day].orEmpty(), isToday = day == today, isSelected = day == selectedDay) {
                                onSelectDay(day)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(day: LocalDate, entries: List<CalendarEntry>, isToday: Boolean, isSelected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp, horizontal = 1.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        val circle = when {
            isToday -> Modifier.background(ApexColors.red, CircleShape)
            isSelected -> Modifier.border(1.5.dp, ApexColors.label, CircleShape)
            else -> Modifier
        }
        Box(modifier = Modifier.size(26.dp).then(circle), contentAlignment = Alignment.Center) {
            Text(
                day.dayOfMonth.toString(),
                style = TextStyle(fontSize = 14.sp, fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium),
                color = if (isToday) Color.White else ApexColors.label
            )
        }
        entries.sortedBy { it.date }.take(2).forEach { entry ->
            Text(
                entry.title(),
                style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                color = entry.tint,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(entry.tint.copy(alpha = 0.15f), RoundedCornerShape(3.dp))
                    .padding(horizontal = 2.dp)
            )
        }
        if (entries.size > 2) {
            Text("+${entries.size - 2}", style = TextStyle(fontSize = 9.sp), color = ApexColors.secondaryLabel)
        }
    }
}

// MARK: - Import

@Serializable
data class TrainingImportResult(
    val createdTrainingsCount: Int = 0,
    val skippedTrainingsCount: Int = 0,
    val issues: List<Issue> = emptyList()
) {
    @Serializable
    data class Issue(val rowNumber: Int = 0, val training: String = "", val exercise: String = "", val reason: String = "")
}

object TrainingImportFiles {
    enum class Kind { XLSX, CSV, NUMBERS }

    const val XLSX_MIME_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    const val TEMPLATE_FILE_NAME = "Apex_predlozak_treninzi.xlsx"

    // Offered in the file picker; Numbers files too, so the app can say how to export them.
    val pickerTypes = arrayOf(
        XLSX_MIME_TYPE,
        "text/csv",
        "text/comma-separated-values",
        "application/csv",
        "application/vnd.apple.numbers",
        "application/x-iwork-numbers-sffnumbers",
        "application/octet-stream"
    )

    fun kind(fileName: String): Kind? = when (fileName.substringAfterLast('.', "").lowercase()) {
        "xlsx" -> Kind.XLSX
        "csv" -> Kind.CSV
        "numbers" -> Kind.NUMBERS
        else -> null
    }

    // The API's file errors come as "1001 Nedostaju stupci: ...", without the code here.
    fun message(text: String): String = text.replaceFirst(Regex("""^\d+\s+"""), "")
}

object TrainingImport {
    suspend fun upload(data: ByteArray, fileName: String): TrainingImportResult {
        val type = if (TrainingImportFiles.kind(fileName) == TrainingImportFiles.Kind.CSV) "text/csv" else TrainingImportFiles.XLSX_MIME_TYPE
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file", fileName, data.toRequestBody(type.toMediaType()))
            .build()
        return ApiClient.decode(ApiClient.requestData("trainings/import", HttpMethod.POST, body))
    }

    suspend fun template(): ByteArray = ApiClient.requestData("trainings/import/template")
}

private fun displayName(context: Context, uri: Uri): String =
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    } ?: uri.lastPathSegment.orEmpty()

// Sheet with the file import and the Excel template.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainingImportSheet(onDismiss: () -> Unit, onImported: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isImporting by remember { mutableStateOf(false) }
    var isDownloading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<TrainingImportResult?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var showsNumbersHelp by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val name = displayName(context, uri)
        when (TrainingImportFiles.kind(name)) {
            TrainingImportFiles.Kind.NUMBERS -> showsNumbersHelp = true
            null -> error = context.getString(R.string.training_import_unsupported)
            else -> scope.launch {
                isImporting = true
                error = null
                result = null
                try {
                    val data = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    } ?: throw IllegalStateException()
                    result = TrainingImport.upload(data, name)
                    onImported()
                } catch (e: ApiException.Validation) {
                    error = TrainingImportFiles.message(mapError(e))
                } catch (e: Exception) {
                    error = mapError(e)
                } finally {
                    isImporting = false
                }
            }
        }
    }

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(TrainingImportFiles.XLSX_MIME_TYPE)) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isDownloading = true
            try {
                val data = TrainingImport.template()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(data) }
                }
                ToastManager.show(R.string.training_import_template_saved, ToastType.SUCCESS)
            } catch (e: Exception) {
                showError(e)
            } finally {
                isDownloading = false
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = ApexColors.groupedBackground
    ) {
        Column(
            modifier = Modifier
                .testTag("training-import")
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(stringResource(R.string.training_import_title), style = ApexText.title2, color = ApexColors.label)
            Text(stringResource(R.string.training_import_intro), style = ApexText.subheadline, color = ApexColors.secondaryLabel)

            ApexPrimaryButton(
                stringResource(R.string.training_import_choose_file),
                icon = Icons.Outlined.FileUpload,
                isLoading = isImporting
            ) { picker.launch(TrainingImportFiles.pickerTypes) }

            error?.let { Text(it, style = ApexText.footnote, color = ApexColors.red) }

            result?.let { ImportResultCard(it) }

            Column(
                modifier = Modifier.fillMaxWidth().apexCard().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ApexSectionTitle(stringResource(R.string.training_import_template_title))
                Text(stringResource(R.string.training_import_template_text), style = ApexText.footnote, color = ApexColors.secondaryLabel)
                ApexPrimaryButton(
                    stringResource(R.string.training_import_template_download),
                    icon = Icons.Outlined.Download,
                    isLoading = isDownloading
                ) { saver.launch(TrainingImportFiles.TEMPLATE_FILE_NAME) }
            }
        }
    }

    if (showsNumbersHelp) {
        AlertDialog(
            onDismissRequest = { showsNumbersHelp = false },
            containerColor = ApexColors.background,
            title = { Text(stringResource(R.string.training_import_numbers_title), style = ApexText.headline) },
            text = { Text(stringResource(R.string.training_import_numbers_help), style = ApexText.subheadline, color = ApexColors.secondaryLabel) },
            confirmButton = {
                TextButton(onClick = { showsNumbersHelp = false }) {
                    Text(stringResource(R.string.close), color = ApexColors.main, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

@Composable
private fun ImportResultCard(result: TrainingImportResult) {
    Column(
        modifier = Modifier.fillMaxWidth().apexCard().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            stringResource(R.string.training_import_created, result.createdTrainingsCount),
            style = ApexText.headline,
            color = ApexColors.green
        )
        if (result.skippedTrainingsCount > 0) {
            Text(
                stringResource(R.string.training_import_skipped, result.skippedTrainingsCount),
                style = ApexText.subheadline,
                color = ApexColors.orange
            )
        }
        result.issues.take(50).forEach { issue ->
            Column {
                ApexLabel(
                    listOf(
                        if (issue.rowNumber > 0) stringResource(R.string.training_import_row, issue.rowNumber) else null,
                        issue.training.ifBlank { null },
                        issue.exercise.ifBlank { null }
                    ).filterNotNull().joinToString(" · ")
                )
                Text(issue.reason, style = ApexText.footnote, color = ApexColors.label)
            }
        }
    }
}
