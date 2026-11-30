package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.curriculum.TimetableExportHelper
import com.example.data.curriculum.UgandaCbcTimetableDraft
import com.example.data.model.BHSS_SCHOOL_CODE
import com.example.data.model.CloudTimetableSlot
import com.example.data.model.DirectoryEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private const val TIMETABLE_ALL_CLASSES = "All Classes"
private const val TIMETABLE_ALL_DAYS = "All Week"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SchoolTimetableBoard(
    slots: List<CloudTimetableSlot>,
    availableClasses: List<String>,
    availableSubjects: List<String>,
    teachers: List<DirectoryEntry>,
    isAdmin: Boolean,
    defaultGrade: String,
    teacherAssignedSubjects: List<String> = emptyList(),
    teacherAssignedClasses: List<String> = emptyList(),
    onDraftStandardUgandaCbc: (String) -> Unit,
    onSaveSlot: (CloudTimetableSlot) -> Unit,
    onDeleteSlot: (String) -> Unit,
    onClearClass: (String) -> Unit,
    onStatusMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val classesList = remember(availableClasses) {
        availableClasses.ifEmpty {
            listOf("Senior 1", "Senior 2", "Senior 3", "Senior 4", "Senior 5", "Senior 6")
        }
    }
    var selectedGrade by remember(defaultGrade, classesList) {
        val initial = classesList.firstOrNull { it.equals(defaultGrade.trim(), ignoreCase = true) }
            ?: classesList.getOrElse(3) { classesList.first() }
        mutableStateOf(initial)
    }
    var selectedDay by remember { mutableStateOf(TIMETABLE_ALL_DAYS) }
    val isTeacherScoped = !isAdmin && (teacherAssignedSubjects.isNotEmpty() || teacherAssignedClasses.isNotEmpty())
    var myPeriodsOnly by remember { mutableStateOf(false) }

    var editingSlot by remember { mutableStateOf<CloudTimetableSlot?>(null) }
    var showDraftConfirm by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var exportBusy by remember { mutableStateOf(false) }
    var exportFeedback by remember { mutableStateOf<String?>(null) }

    val classSlots = remember(slots, selectedGrade) {
        if (selectedGrade == TIMETABLE_ALL_CLASSES) {
            slots
        } else {
            slots.filter { it.grade.equals(selectedGrade, ignoreCase = true) }
        }
    }

    val filteredSlots = remember(classSlots, selectedDay, myPeriodsOnly, teacherAssignedSubjects, teacherAssignedClasses) {
        classSlots
            .filter { slot ->
                val matchesDay = selectedDay == TIMETABLE_ALL_DAYS || slot.dayOfWeek.equals(selectedDay, ignoreCase = true)
                val matchesTeacher = !myPeriodsOnly || isTeacherMatchingSlot(slot, teacherAssignedSubjects, teacherAssignedClasses)
                matchesDay && matchesTeacher
            }
            .sortedWith(
                compareBy<CloudTimetableSlot> { it.dayOrder.takeIf { d -> d in 1..7 } ?: UgandaCbcTimetableDraft.dayOrderFor(it.dayOfWeek) }
                    .thenBy { it.startTime }
                    .thenBy { it.grade }
            )
    }

    val groupedByDay = remember(filteredSlots) {
        filteredSlots.groupBy { it.dayOfWeek }
    }

    val targetDraftGrade = if (selectedGrade == TIMETABLE_ALL_CLASSES) {
        classesList.getOrElse(3) { classesList.first() }
    } else {
        selectedGrade
    }

    val exportLabel = remember(selectedGrade, selectedDay) {
        if (selectedDay == TIMETABLE_ALL_DAYS) selectedGrade else "$selectedGrade ($selectedDay)"
    }

    val pdfCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val snapshot = filteredSlots.toList()
        val label = exportLabel
        exportBusy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        TimetableExportHelper.writeTimetablePdf(snapshot, label, stream)
                    } ?: error("Unable to open selected file destination.")
                }
            }
            exportBusy = false
            val msg = result.fold(
                onSuccess = { "Saved PDF timetable for $label" },
                onFailure = { err -> "PDF export failed: ${err.localizedMessage ?: "Unknown error"}" }
            )
            exportFeedback = msg
            onStatusMessage(msg)
        }
    }

    val csvCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val snapshot = filteredSlots.toList()
        val label = exportLabel
        exportBusy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val csv = TimetableExportHelper.buildTimetableCsv(snapshot, label)
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(csv.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    } ?: error("Unable to open selected file destination.")
                }
            }
            exportBusy = false
            val msg = result.fold(
                onSuccess = { "Saved CSV timetable for $label" },
                onFailure = { err -> "CSV export failed: ${err.localizedMessage ?: "Unknown error"}" }
            )
            exportFeedback = msg
            onStatusMessage(msg)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("school_timetable_lazy_column"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 88.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Uganda CBC School Timetable",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Mon–Fri • 07:45–16:00 • 40-min lessons & 80-min double practicals (NCDC CBC & UACE)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = "${filteredSlots.size} slots",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (isAdmin) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val existingForTarget = slots.any { it.grade.equals(targetDraftGrade, ignoreCase = true) }
                                    if (existingForTarget) {
                                        showDraftConfirm = true
                                    } else {
                                        onDraftStandardUgandaCbc(targetDraftGrade)
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("admin_draft_cbc_timetable_button")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Draft Standard CBC ($targetDraftGrade)", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = {
                                    val defaultDay = if (selectedDay == TIMETABLE_ALL_DAYS) "Monday" else selectedDay
                                    editingSlot = CloudTimetableSlot(
                                        id = "",
                                        grade = targetDraftGrade,
                                        dayOfWeek = defaultDay,
                                        dayOrder = UgandaCbcTimetableDraft.dayOrderFor(defaultDay),
                                        startTime = "08:00",
                                        endTime = "08:40",
                                        periodLabel = "Lesson 1",
                                        subject = availableSubjects.firstOrNull() ?: "Mathematics",
                                        teacherName = teachers.firstOrNull()?.displayName ?: "BHSS Faculty",
                                        room = "$targetDraftGrade Classroom",
                                        slotType = "LESSON",
                                        schoolCode = BHSS_SCHOOL_CODE
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("admin_add_timetable_slot_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add Period", maxLines = 1, softWrap = false)
                            }
                            if (slots.any { it.grade.equals(targetDraftGrade, ignoreCase = true) }) {
                                OutlinedButton(
                                    onClick = { showClearConfirm = true },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("admin_clear_timetable_button")
                                ) {
                                    Icon(
                                        Icons.Default.DeleteSweep,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Clear $targetDraftGrade", color = MaterialTheme.colorScheme.error, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                pdfCreateLauncher.launch(
                                    TimetableExportHelper.suggestTimetableFileName(exportLabel, "pdf")
                                )
                            },
                            enabled = filteredSlots.isNotEmpty() && !exportBusy,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("timetable_download_pdf_button")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (exportBusy) "Preparing..." else "Download PDF",
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                csvCreateLauncher.launch(
                                    TimetableExportHelper.suggestTimetableFileName(exportLabel, "csv")
                                )
                            },
                            enabled = filteredSlots.isNotEmpty() && !exportBusy,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("timetable_download_csv_button")
                        ) {
                            Icon(Icons.Default.TableView, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Download CSV", maxLines = 1, softWrap = false)
                        }
                        if (filteredSlots.isNotEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    val csvText = TimetableExportHelper.buildTimetableCsv(filteredSlots, exportLabel)
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/csv"
                                        putExtra(Intent.EXTRA_SUBJECT, "BHSS $exportLabel Timetable")
                                        putExtra(Intent.EXTRA_TEXT, csvText)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share $exportLabel Timetable CSV"))
                                },
                                enabled = !exportBusy,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("timetable_share_csv_button")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Share CSV", maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    exportFeedback?.let { feedback ->
                        Text(
                            text = feedback,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (feedback.contains("failed", ignoreCase = true)) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("timetable_export_feedback")
                        )
                    }
                }
            }
        }

        // Class selector
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = selectedGrade == TIMETABLE_ALL_CLASSES,
                        onClick = { selectedGrade = TIMETABLE_ALL_CLASSES },
                        label = { Text(TIMETABLE_ALL_CLASSES, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("timetable_class_all")
                    )
                }
                items(classesList) { cls ->
                    FilterChip(
                        selected = selectedGrade.equals(cls, ignoreCase = true),
                        onClick = { selectedGrade = cls },
                        label = { Text(cls, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("timetable_class_${cls.lowercase().replace(" ", "_")}")
                    )
                }
            }
        }

        // Weekday selector & optional teacher filter
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (isTeacherScoped) {
                    item {
                        FilterChip(
                            selected = myPeriodsOnly,
                            onClick = { myPeriodsOnly = !myPeriodsOnly },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.PersonPin,
                                    contentDescription = "My Teaching Periods",
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("My Periods", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("timetable_teacher_my_periods_chip")
                        )
                    }
                }
                item {
                    FilterChip(
                        selected = selectedDay == TIMETABLE_ALL_DAYS,
                        onClick = { selectedDay = TIMETABLE_ALL_DAYS },
                        label = { Text(TIMETABLE_ALL_DAYS, maxLines = 1, softWrap = false) }
                    )
                }
                items(UgandaCbcTimetableDraft.WEEKDAYS) { day ->
                    FilterChip(
                        selected = selectedDay.equals(day, ignoreCase = true),
                        onClick = { selectedDay = day },
                        label = { Text(day.take(3), maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("timetable_day_${day.lowercase()}")
                    )
                }
            }
        }

        if (filteredSlots.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.CalendarMonth,
                    title = if (isAdmin) "No Timetable Drafted for $targetDraftGrade Yet" else "Timetable Not Published Yet",
                    subtitle = if (isAdmin) {
                        "Tap 'Draft Standard CBC ($targetDraftGrade)' above to auto-populate a complete Monday–Friday Uganda CBC timetable, or tap 'Add Period'."
                    } else if (myPeriodsOnly) {
                        "No periods match your attached subjects/classes on this filter. Turn off 'My Periods' to view the full class schedule."
                    } else {
                        "Once the School Admin publishes the Uganda CBC timetable for $selectedGrade, every period will sync here."
                    }
                )
            }
        } else {
            groupedByDay.forEach { (day, daySlots) ->
                item(key = "header_$day") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = day,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${daySlots.size} sessions",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(daySlots, key = { it.id }) { slot ->
                    val highlightedForTeacher = isTeacherScoped &&
                        isTeacherMatchingSlot(slot, teacherAssignedSubjects, teacherAssignedClasses)
                    TimetableSlotCard(
                        slot = slot,
                        showGradeBadge = selectedGrade == TIMETABLE_ALL_CLASSES,
                        highlightedForTeacher = highlightedForTeacher,
                        isAdmin = isAdmin,
                        onEdit = { editingSlot = slot },
                        onDelete = { onDeleteSlot(slot.id) }
                    )
                }
            }
        }
    }

    if (showDraftConfirm) {
        AlertDialog(
            onDismissRequest = { showDraftConfirm = false },
            title = { Text("Replace $targetDraftGrade Timetable?") },
            text = {
                Text(
                    "Drafting a standard Uganda CBC timetable for $targetDraftGrade will overwrite existing periods for this class with a complete Monday–Friday schedule."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDraftStandardUgandaCbc(targetDraftGrade)
                        showDraftConfirm = false
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text("Draft & Publish", maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDraftConfirm = false }) {
                    Text("Cancel", maxLines = 1, softWrap = false)
                }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear $targetDraftGrade Timetable?") },
            text = { Text("All timetable periods for $targetDraftGrade will be removed for teachers and students.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearClass(targetDraftGrade)
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text("Clear Class", maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel", maxLines = 1, softWrap = false)
                }
            }
        )
    }

    editingSlot?.let { initialSlot ->
        EditTimetableSlotDialog(
            initialSlot = initialSlot,
            availableClasses = classesList,
            availableSubjects = availableSubjects,
            teachers = teachers,
            onSave = { updated ->
                onSaveSlot(updated)
                editingSlot = null
            },
            onDismiss = { editingSlot = null }
        )
    }
}

private fun isTeacherMatchingSlot(
    slot: CloudTimetableSlot,
    assignedSubjects: List<String>,
    assignedClasses: List<String>
): Boolean {
    if (slot.slotType in setOf("BREAK", "LUNCH", "ASSEMBLY")) return false
    val subjectHit = assignedSubjects.isEmpty() || assignedSubjects.any {
        slot.subject.contains(it, ignoreCase = true) || it.equals(slot.subject, ignoreCase = true)
    }
    val classHit = assignedClasses.isEmpty() || assignedClasses.any {
        it.equals(slot.grade, ignoreCase = true)
    }
    return subjectHit && classHit
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimetableSlotCard(
    slot: CloudTimetableSlot,
    showGradeBadge: Boolean,
    highlightedForTeacher: Boolean,
    isAdmin: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isBreakOrLunch = slot.slotType == "BREAK" || slot.slotType == "LUNCH"
    val isPractical = slot.slotType == "PRACTICAL"
    val isCoCurricular = slot.slotType == "CO_CURRICULAR" || slot.slotType == "ASSEMBLY"

    val containerColor = when {
        highlightedForTeacher -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        isBreakOrLunch -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
        isPractical -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f)
        isCoCurricular -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.surface
    }
    val borderStroke = if (highlightedForTeacher) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    } else null

    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = borderStroke,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("timetable_slot_${slot.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = if (isPractical) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                shape = MaterialTheme.shapes.small
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = slot.startTime,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isPractical) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = slot.endTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = (if (isPractical) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onPrimary).copy(alpha = 0.85f),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = slot.periodLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (showGradeBadge) {
                        Text(
                            text = "• ${slot.grade}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (isPractical) {
                        Text(
                            text = "• 80 min Double Practical",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    if (highlightedForTeacher) {
                        Text(
                            text = "• Your Class",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Text(
                    text = slot.subject,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        if (slot.teacherName.isNotBlank()) append(slot.teacherName)
                        if (slot.room.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(slot.room)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isAdmin) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit Period", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete Period", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun EditTimetableSlotDialog(
    initialSlot: CloudTimetableSlot,
    availableClasses: List<String>,
    availableSubjects: List<String>,
    teachers: List<DirectoryEntry>,
    onSave: (CloudTimetableSlot) -> Unit,
    onDismiss: () -> Unit
) {
    var grade by remember { mutableStateOf(initialSlot.grade) }
    var dayOfWeek by remember { mutableStateOf(initialSlot.dayOfWeek) }
    var periodLabel by remember { mutableStateOf(initialSlot.periodLabel) }
    var startTime by remember { mutableStateOf(initialSlot.startTime) }
    var endTime by remember { mutableStateOf(initialSlot.endTime) }
    var slotType by remember { mutableStateOf(initialSlot.slotType.ifBlank { "LESSON" }) }
    var subject by remember { mutableStateOf(initialSlot.subject) }
    var teacherName by remember { mutableStateOf(initialSlot.teacherName) }
    var room by remember { mutableStateOf(initialSlot.room) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialSlot.id.isBlank()) "Add Timetable Period" else "Edit Timetable Period",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Class", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableClasses) { cls ->
                        FilterChip(
                            selected = grade.equals(cls, ignoreCase = true),
                            onClick = { grade = cls },
                            label = { Text(cls, maxLines = 1, softWrap = false) }
                        )
                    }
                }

                Text("Day of Week", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(UgandaCbcTimetableDraft.WEEKDAYS) { day ->
                        FilterChip(
                            selected = dayOfWeek.equals(day, ignoreCase = true),
                            onClick = { dayOfWeek = day },
                            label = { Text(day.take(3), maxLines = 1, softWrap = false) }
                        )
                    }
                }

                Text("Session Type", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(UgandaCbcTimetableDraft.SLOT_TYPES) { kind ->
                        FilterChip(
                            selected = slotType == kind,
                            onClick = { slotType = kind },
                            label = { Text(kind.replace('_', ' '), maxLines = 1, softWrap = false) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it },
                        label = { Text("Start (HH:MM)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it },
                        label = { Text("End (HH:MM)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = periodLabel,
                    onValueChange = { periodLabel = it },
                    label = { Text("Period Label (e.g. Lesson 1, Lessons 4–5)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject / Activity") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (availableSubjects.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(availableSubjects) { subj ->
                            AssistChip(
                                onClick = { subject = subj },
                                label = { Text(subj, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = teacherName,
                    onValueChange = { teacherName = it },
                    label = { Text("Assigned Teacher / Patron") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (teachers.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(teachers, key = { it.userId }) { t ->
                            AssistChip(
                                onClick = { teacherName = t.displayName },
                                label = { Text(t.displayName, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Room / Venue") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanSubject = subject.trim()
                    val cleanStart = startTime.trim()
                    val cleanEnd = endTime.trim()
                    if (cleanSubject.isNotBlank() && cleanStart.isNotBlank() && cleanEnd.isNotBlank()) {
                        val finalId = initialSlot.id.ifBlank {
                            val gradeSlug = grade.lowercase().replace(Regex("[^a-z0-9]+"), "_")
                            val daySlug = dayOfWeek.take(3).lowercase()
                            "tt_${gradeSlug}_${daySlug}_${UUID.randomUUID().toString().take(6)}"
                        }
                        onSave(
                            initialSlot.copy(
                                id = finalId,
                                grade = grade.trim().ifBlank { "Senior 4" },
                                dayOfWeek = dayOfWeek,
                                dayOrder = UgandaCbcTimetableDraft.dayOrderFor(dayOfWeek),
                                startTime = cleanStart,
                                endTime = cleanEnd,
                                periodLabel = periodLabel.trim().ifBlank { "Lesson" },
                                subject = cleanSubject,
                                teacherName = teacherName.trim().ifBlank { "BHSS Faculty" },
                                room = room.trim().ifBlank { "$grade Classroom" },
                                slotType = slotType,
                                schoolCode = BHSS_SCHOOL_CODE
                            )
                        )
                    }
                },
                enabled = subject.isNotBlank() && startTime.isNotBlank() && endTime.isNotBlank(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.testTag("save_timetable_slot_button")
            ) {
                Text("Save Period", maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", maxLines = 1, softWrap = false)
            }
        }
    )
}
