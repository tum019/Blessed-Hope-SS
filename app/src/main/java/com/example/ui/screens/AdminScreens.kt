package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.text.style.TextOverflow
import com.example.data.model.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.data.model.CloudParentLinkRequest
import com.example.data.model.DirectoryEntry
import com.example.data.model.UserProfile
import com.example.data.model.effectiveClasses
import com.example.data.model.effectiveSubjects
import com.example.data.repository.AiUiState
import com.example.ui.viewmodel.AdminMemberDisplay
import com.example.ui.viewmodel.SchoolViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.min

enum class AdminUserRoleFilter(val label: String) {
    ALL("All"),
    ADMINS("Admins"),
    TEACHERS("Teachers"),
    LEARNERS("Learners"),
    PARENTS("Parents")
}

enum class AdminUserSortOrder(val label: String) {
    ONLINE_FIRST("Online First"),
    NAME_AZ("Name A–Z"),
    ROLE("By Role")
}

internal fun filterAndSortAdminMembers(
    members: List<AdminMemberDisplay>,
    roleFilter: AdminUserRoleFilter,
    onlineOnly: Boolean,
    sortOrder: AdminUserSortOrder,
    searchQuery: String,
    nowMillis: Long = System.currentTimeMillis()
): List<AdminMemberDisplay> {
    val cleanQuery = searchQuery.trim()
    val filtered = members.filter { m ->
        val matchesRole = when (roleFilter) {
            AdminUserRoleFilter.ALL -> true
            AdminUserRoleFilter.ADMINS -> m.role.equals("ADMIN", ignoreCase = true)
            AdminUserRoleFilter.TEACHERS -> m.role.equals("TEACHER", ignoreCase = true)
            AdminUserRoleFilter.LEARNERS -> m.role.equals("LEARNER", ignoreCase = true)
            AdminUserRoleFilter.PARENTS -> m.role.equals("PARENT", ignoreCase = true)
        }
        val matchesOnline = !onlineOnly || m.isCurrentlyOnline(nowMillis)
        val matchesSearch = cleanQuery.isBlank() ||
            m.displayName.contains(cleanQuery, ignoreCase = true) ||
            m.email.contains(cleanQuery, ignoreCase = true) ||
            m.grade.contains(cleanQuery, ignoreCase = true) ||
            m.entry.assignedSubject.contains(cleanQuery, ignoreCase = true) ||
            m.phone.contains(cleanQuery, ignoreCase = true) ||
            m.linkedChildren.any { it.contains(cleanQuery, ignoreCase = true) }
        matchesRole && matchesOnline && matchesSearch
    }

    fun roleRank(role: String): Int = when (role.uppercase()) {
        "ADMIN" -> 0
        "TEACHER" -> 1
        "PARENT" -> 2
        else -> 3
    }

    return when (sortOrder) {
        AdminUserSortOrder.ONLINE_FIRST -> filtered.sortedWith(
            compareByDescending<AdminMemberDisplay> { it.isCurrentlyOnline(nowMillis) }
                .thenBy { it.displayName.lowercase() }
        )
        AdminUserSortOrder.NAME_AZ -> filtered.sortedBy { it.displayName.lowercase() }
        AdminUserSortOrder.ROLE -> filtered.sortedWith(
            compareBy<AdminMemberDisplay> { roleRank(it.role) }
                .thenByDescending { it.isCurrentlyOnline(nowMillis) }
                .thenBy { it.displayName.lowercase() }
        )
    }
}

@Composable
fun AdminDashboard(
    viewModel: SchoolViewModel,
    profile: UserProfile,
    onOpenAiAssistant: () -> Unit,
    onSignOut: () -> Unit
) {
    var selectedTab by remember { mutableStateOf("overview") }

    val tabs = remember {
        listOf(
            NavTabItem("overview", "Overview", Icons.Default.Dashboard, Icons.Default.Dashboard),
            NavTabItem("calendar", "Calendar", Icons.Default.EventNote, Icons.Default.EventNote),
            NavTabItem("users", "Users", Icons.Default.ManageAccounts, Icons.Default.ManageAccounts),
            NavTabItem("export", "Export", Icons.Default.FileDownload, Icons.Default.FileDownload),
            NavTabItem("campus", "Campus", Icons.Default.PhotoLibrary, Icons.Default.PhotoLibrary)
        )
    }

    BhssDashboardScaffold(
        viewModel = viewModel,
        profile = profile,
        tabs = tabs,
        selectedTabId = selectedTab,
        onSelectTab = { selectedTab = it },
        onOpenAiAssistant = onOpenAiAssistant,
        onSignOut = onSignOut
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (selectedTab) {
                "overview" -> AdminOverviewTab(viewModel, profile)
                "calendar" -> AdminCalendarControlTab(viewModel)
                "users" -> AdminUsersControlTab(viewModel, profile)
                "export" -> AdminExportTab(viewModel)
                "campus" -> AdminCampusAndLiveTab(viewModel, profile)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminOverviewTab(
    viewModel: SchoolViewModel,
    profile: UserProfile
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val directory by viewModel.schoolDirectory.collectAsStateWithLifecycle()
    val adminMembers by viewModel.adminMembers.collectAsStateWithLifecycle()
    val attempts by viewModel.quizAttempts.collectAsStateWithLifecycle()
    val attendance by viewModel.attendanceRecords.collectAsStateWithLifecycle()
    val pendingRequests by viewModel.pendingRoleRequests.collectAsStateWithLifecycle()
    val parentLinkRequests by viewModel.parentLinkRequests.collectAsStateWithLifecycle()
    val schoolConfig by viewModel.schoolConfig.collectAsStateWithLifecycle()
    val aiInsights by viewModel.aiInsightsState.collectAsStateWithLifecycle()

    var newSubject by remember { mutableStateOf("") }
    var newClass by remember { mutableStateOf("") }
    var bgUploading by remember { mutableStateOf(false) }
    var selectingLearnerForRequest by remember { mutableStateOf<CloudParentLinkRequest?>(null) }

    val membersForCounts = adminMembers
    val studentCount = membersForCounts.count { it.role == "LEARNER" }
    val teacherCount = membersForCounts.count { it.role == "TEACHER" }
    val parentCount = membersForCounts.count { it.role == "PARENT" }
    val onlineCount = membersForCounts.count { it.isCurrentlyOnline() }
    val pendingTeacherCount = pendingRequests.count { it.status == "PENDING" }
    val pendingParentRequests = parentLinkRequests.filter { it.status == "PENDING" }
    val pendingCount = pendingTeacherCount + pendingParentRequests.size

    val bgPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            bgUploading = true
            scope.launch {
                val dataUrl = compressPickedImageToDataUrl(context, uri)
                if (dataUrl != null) {
                    viewModel.updateSchoolBackground(dataUrl)
                } else {
                    viewModel.showStatus("Could not process background photo")
                }
                bgUploading = false
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp)
    ) {
        item {
            CampusHeroBanner(
                badgeText = "ADMIN CONSOLE • BHSS SMART",
                headline = "School Command Center",
                subtext = "Signed in as ${profile.displayName}. Manage calendar events, verify teachers, attach learners for parents, and export reports.",
                backgroundImageSource = schoolConfig.backgroundImageUrl
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatSummaryCard("Students", studentCount.toString(), Icons.Default.School, modifier = Modifier.weight(1f))
                    StatSummaryCard("Teachers", teacherCount.toString(), Icons.Default.CoPresent, modifier = Modifier.weight(1f))
                    StatSummaryCard("Parents", parentCount.toString(), Icons.Default.FamilyRestroom, modifier = Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatSummaryCard("Online Now", onlineCount.toString(), Icons.Default.Circle, modifier = Modifier.weight(1f))
                    StatSummaryCard("Pending Req", pendingCount.toString(), Icons.Default.PendingActions, modifier = Modifier.weight(1f))
                }
            }
        }

        if (pendingParentRequests.isNotEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Pending parent requests (${pendingParentRequests.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        pendingParentRequests.forEach { req ->
                            val dateStr = req.createdAt?.toDate()?.let {
                                SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault()).format(it)
                            } ?: "Just now"
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Parent: ${req.parentName}", fontWeight = FontWeight.Bold)
                                    Text("Learner: ${req.studentName} • Class: ${req.studentClass}", style = MaterialTheme.typography.bodySmall)
                                    Text("Date: $dateStr", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { selectingLearnerForRequest = req },
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("overview_attach_learner_${req.id}")
                                        ) {
                                            Text("Select Student", maxLines = 1, softWrap = false)
                                        }
                                        OutlinedButton(
                                            onClick = { viewModel.rejectParentLinkRequest(req.id) },
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Text("Reject", maxLines = 1, softWrap = false)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Admin App Background Photo Control for All Users
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("App Background Photo (All Users)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Upload a custom campus backdrop photo displayed across Student, Teacher, Parent, and Admin screens.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (schoolConfig.backgroundImageUrl.isNotBlank()) {
                        GalleryImage(
                            imageSource = schoolConfig.backgroundImageUrl,
                            contentDescription = "Current Blessed Hope Smart Campus Background",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .clip(MaterialTheme.shapes.medium)
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                bgPhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !bgUploading,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("admin_upload_background_button")
                        ) {
                            Icon(Icons.Default.Wallpaper, contentDescription = "Upload Background", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (bgUploading) "Uploading..." else "Upload Background Photo", maxLines = 1, softWrap = false)
                        }
                        if (schoolConfig.backgroundImageUrl.isNotBlank()) {
                            OutlinedButton(
                                onClick = { viewModel.updateSchoolBackground("") },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("admin_reset_background_button")
                            ) {
                                Text("Reset Default", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Smart Executive School Report",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(12.dp))
                        Button(
                            onClick = {
                                val summary = buildString {
                                    appendLine("Enrolled Google Accounts: ${membersForCounts.size} (Students=$studentCount, Teachers=$teacherCount, Parents=$parentCount, Online=$onlineCount)")
                                    appendLine("Pending Teacher & Parent Requests: $pendingCount")
                                    appendLine("Quiz Attempts Logged: ${attempts.size}")
                                    appendLine("Attendance Logs: ${attendance.size} (Present=${attendance.count { it.status == "Present" }}, Absent=${attendance.count { it.status == "Absent" }})")
                                    appendLine("Active Subjects: ${schoolConfig.subjects.joinToString()}")
                                }
                                viewModel.generateRoleInsightsWithAi("School Principal Executive Summary", summary)
                            },
                            enabled = aiInsights !is AiUiState.Loading && aiInsights !is AiUiState.Streaming,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("admin_ai_executive_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "Generate Smart Report", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Generate", maxLines = 1, softWrap = false)
                        }
                    }

                    when (val st = aiInsights) {
                        AiUiState.Idle -> Text(
                            "Tap Generate for a live BHSS Smart executive briefing across enrollment, attendance, and assessment performance.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        AiUiState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("BHSS Smart is thinking...", style = MaterialTheme.typography.bodySmall)
                        }
                        is AiUiState.Success -> Column {
                            Text(st.data, style = MaterialTheme.typography.bodyMedium)
                            AiVerifiedSourcesRow(sources = st.sources)
                        }
                        is AiUiState.Error -> Text(st.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        is AiUiState.Streaming -> Text(st.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        // Dynamic Curriculum Subjects & Classes Management
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Curriculum Subjects & Classes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newSubject,
                            onValueChange = { newSubject = it },
                            label = { Text("Add Subject") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = {
                            viewModel.addSubject(newSubject)
                            newSubject = ""
                        }) { Text("Add") }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(schoolConfig.subjects) { subj ->
                            InputChip(
                                selected = false,
                                onClick = { viewModel.removeSubject(subj) },
                                label = { Text(subj, maxLines = 1) },
                                trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Remove $subj", modifier = Modifier.size(14.dp)) }
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newClass,
                            onValueChange = { newClass = it },
                            label = { Text("Add Class / Stream") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = {
                            viewModel.addClass(newClass)
                            newClass = ""
                        }) { Text("Add") }
                    }
                }
            }
        }

        item {
            OfficialBrandFooter()
        }
    }

    selectingLearnerForRequest?.let { req ->
        SelectRegisteredLearnerDialog(
            request = req,
            directory = directory,
            onApprove = { selectedLearner ->
                viewModel.approveParentLinkRequest(req, selectedLearner)
                selectingLearnerForRequest = null
            },
            onReject = {
                viewModel.rejectParentLinkRequest(req.id)
                selectingLearnerForRequest = null
            },
            onDismiss = { selectingLearnerForRequest = null }
        )
    }
}

@Composable
private fun AdminCalendarControlTab(viewModel: SchoolViewModel) {
    val events by viewModel.schoolEvents.collectAsStateWithLifecycle()
    val schoolTimetable by viewModel.schoolTimetable.collectAsStateWithLifecycle()
    val schoolConfig by viewModel.schoolConfig.collectAsStateWithLifecycle()
    val directory by viewModel.schoolDirectory.collectAsStateWithLifecycle()

    var subMode by remember { mutableIntStateOf(0) } // 0 = School Events, 1 = CBC Timetable
    var title by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("General") }
    var description by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = subMode) {
            Tab(
                selected = subMode == 0,
                onClick = { subMode = 0 },
                text = { Text("School Events", maxLines = 1, softWrap = false) }
            )
            Tab(
                selected = subMode == 1,
                onClick = { subMode = 1 },
                text = { Text("CBC Timetable", maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("admin_tab_timetable")
            )
        }

        if (subMode == 1) {
            SchoolTimetableBoard(
                slots = schoolTimetable,
                availableClasses = schoolConfig.classes,
                availableSubjects = schoolConfig.subjects,
                teachers = directory.filter { it.role.equals("TEACHER", ignoreCase = true) },
                isAdmin = true,
                defaultGrade = schoolConfig.classes.getOrElse(3) { "Senior 4" },
                onDraftStandardUgandaCbc = { grade -> viewModel.draftStandardUgandaCbcTimetable(grade) },
                onSaveSlot = { slot -> viewModel.saveTimetableSlot(slot) },
                onDeleteSlot = { slotId -> viewModel.deleteTimetableSlot(slotId) },
                onClearClass = { grade -> viewModel.clearClassTimetable(grade) },
                onStatusMessage = { msg -> viewModel.showStatus(msg) }
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp)
            ) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Admin Event & Calendar Control", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text("Event Title") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("admin_event_title_input")
                            )
                            OutlinedTextField(
                                value = date,
                                onValueChange = { date = it },
                                label = { Text("Date (e.g. Dec 12, 2026)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf("General", "Exam", "Holiday", "Sports")) { t ->
                                    FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t, maxLines = 1, softWrap = false) })
                                }
                            }
                            OutlinedTextField(
                                value = description,
                                onValueChange = { description = it },
                                label = { Text("Event Description") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    if (title.isNotBlank() && date.isNotBlank()) {
                                        viewModel.addSchoolEvent(title, date, type, description)
                                        title = ""; date = ""; description = ""
                                    }
                                },
                                enabled = title.isNotBlank() && date.isNotBlank(),
                                modifier = Modifier.fillMaxWidth().testTag("admin_add_event_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Publish Event")
                                Spacer(Modifier.width(6.dp))
                                Text("Publish to School Calendar", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

                item {
                    Text("Scheduled Events (${events.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                items(events, key = { it.id }) { ev ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ev.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${ev.date} • ${ev.type}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                if (ev.description.isNotBlank()) {
                                    Text(ev.description, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            IconButton(onClick = { viewModel.deleteSchoolEvent(ev.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete Event", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminUsersControlTab(
    viewModel: SchoolViewModel,
    profile: UserProfile
) {
    val requests by viewModel.pendingRoleRequests.collectAsStateWithLifecycle()
    val parentRequests by viewModel.parentLinkRequests.collectAsStateWithLifecycle()
    val invites by viewModel.invites.collectAsStateWithLifecycle()
    val directory by viewModel.schoolDirectory.collectAsStateWithLifecycle()
    val adminMembers by viewModel.adminMembers.collectAsStateWithLifecycle()
    val schoolConfig by viewModel.schoolConfig.collectAsStateWithLifecycle()

    var inviteCode by remember { mutableStateOf("") }
    var inviteLabel by remember { mutableStateOf("BHSS Teacher Access") }
    var editingTeacher by remember { mutableStateOf<DirectoryEntry?>(null) }
    var selectingLearnerForRequest by remember { mutableStateOf<CloudParentLinkRequest?>(null) }
    var pendingAdminCandidate by remember { mutableStateOf<AdminMemberDisplay?>(null) }

    var roleFilter by remember { mutableStateOf(AdminUserRoleFilter.ALL) }
    var onlineOnly by remember { mutableStateOf(false) }
    var sortOrder by remember { mutableStateOf(AdminUserSortOrder.ONLINE_FIRST) }
    var userSearchQuery by remember { mutableStateOf("") }

    val pendingList = requests.filter { it.status == "PENDING" }
    val pendingParentList = parentRequests.filter { it.status == "PENDING" }

    val filteredMembers = remember(adminMembers, roleFilter, onlineOnly, sortOrder, userSearchQuery) {
        filterAndSortAdminMembers(
            members = adminMembers,
            roleFilter = roleFilter,
            onlineOnly = onlineOnly,
            sortOrder = sortOrder,
            searchQuery = userSearchQuery
        )
    }

    val adminsCount = adminMembers.count { it.role.equals("ADMIN", ignoreCase = true) }
    val teachersCount = adminMembers.count { it.role.equals("TEACHER", ignoreCase = true) }
    val learnersCount = adminMembers.count { it.role.equals("LEARNER", ignoreCase = true) }
    val parentsCount = adminMembers.count { it.role.equals("PARENT", ignoreCase = true) }
    val onlineCount = adminMembers.count { it.isCurrentlyOnline() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Teacher Invite Codes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Share an active invite code with teachers so they unlock Teacher access instantly upon Google Sign-In.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = inviteCode,
                        onValueChange = { inviteCode = it.uppercase() },
                        label = { Text("New Invite Code (e.g. BHSS-BIO-2026)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = inviteLabel,
                        onValueChange = { inviteLabel = it },
                        label = { Text("Department / Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (inviteCode.isNotBlank()) {
                                viewModel.createTeacherInvite(inviteCode, inviteLabel)
                                inviteCode = ""
                            }
                        },
                        enabled = inviteCode.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().testTag("admin_create_invite_button")
                    ) {
                        Text("Create Active Teacher Invite Code", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    invites.forEach { inv ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(inv.code, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                Text(inv.label, style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { viewModel.revokeInvite(inv.code) }) {
                                Text("Revoke", color = MaterialTheme.colorScheme.error, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Pending parent requests (${pendingParentList.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
        if (pendingParentList.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Text(
                        text = "No pending parent learner-link requests.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(pendingParentList, key = { it.id }) { req ->
                val dateStr = req.createdAt?.toDate()?.let {
                    SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault()).format(it)
                } ?: "Just now"
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Parent: ${req.parentName}", fontWeight = FontWeight.Bold)
                        if (req.parentEmail.isNotBlank()) {
                            Text(req.parentEmail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("Learner: ${req.studentName}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("Class: ${req.studentClass}", style = MaterialTheme.typography.bodySmall)
                        Text("Date: $dateStr", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { selectingLearnerForRequest = req },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("attach_learner_${req.id}")
                            ) {
                                Text("Select Student", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = { viewModel.rejectParentLinkRequest(req.id) },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("reject_parent_req_${req.id}")
                            ) {
                                Text("Reject", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }

        if (pendingList.isNotEmpty()) {
            item {
                Text("Pending Teacher Approvals (${pendingList.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            items(pendingList, key = { it.userId }) { req ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${req.displayName} (${req.email})", fontWeight = FontWeight.Bold)
                        Text(
                            "Subjects: ${req.effectiveSubjects().joinToString()} • Classes: ${req.effectiveClasses().ifEmpty { listOf("None specified") }.joinToString()}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (req.note.isNotBlank()) {
                            Text("Note: ${req.note}", style = MaterialTheme.typography.bodySmall)
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.approveTeacherRequest(req) },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("approve_teacher_${req.userId}")
                            ) {
                                Text("Approve Teacher", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = { viewModel.rejectTeacherRequest(req.userId) },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text("Decline", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "All Users (${filteredMembers.size}/${adminMembers.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    OnlineStatusBadge(isOnline = onlineCount > 0)
                }

                OutlinedTextField(
                    value = userSearchQuery,
                    onValueChange = { userSearchQuery = it },
                    label = { Text("Search users by name, class, email, or child") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_users_search_input")
                )

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        FilterChip(
                            selected = roleFilter == AdminUserRoleFilter.ALL,
                            onClick = { roleFilter = AdminUserRoleFilter.ALL },
                            label = { Text("All (${adminMembers.size})", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("filter_users_role_all")
                        )
                    }
                    item {
                        FilterChip(
                            selected = roleFilter == AdminUserRoleFilter.ADMINS,
                            onClick = { roleFilter = AdminUserRoleFilter.ADMINS },
                            label = { Text("Admins ($adminsCount)", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("filter_users_role_admins")
                        )
                    }
                    item {
                        FilterChip(
                            selected = roleFilter == AdminUserRoleFilter.TEACHERS,
                            onClick = { roleFilter = AdminUserRoleFilter.TEACHERS },
                            label = { Text("Teachers ($teachersCount)", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("filter_users_role_teachers")
                        )
                    }
                    item {
                        FilterChip(
                            selected = roleFilter == AdminUserRoleFilter.LEARNERS,
                            onClick = { roleFilter = AdminUserRoleFilter.LEARNERS },
                            label = { Text("Learners ($learnersCount)", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("filter_users_role_learners")
                        )
                    }
                    item {
                        FilterChip(
                            selected = roleFilter == AdminUserRoleFilter.PARENTS,
                            onClick = { roleFilter = AdminUserRoleFilter.PARENTS },
                            label = { Text("Parents ($parentsCount)", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("filter_users_role_parents")
                        )
                    }
                    item {
                        FilterChip(
                            selected = onlineOnly,
                            onClick = { onlineOnly = !onlineOnly },
                            label = { Text("Online ($onlineCount)", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("filter_users_online_only")
                        )
                    }
                }

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        FilterChip(
                            selected = sortOrder == AdminUserSortOrder.ONLINE_FIRST,
                            onClick = { sortOrder = AdminUserSortOrder.ONLINE_FIRST },
                            label = { Text("Sort: Online First", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("sort_users_online_first")
                        )
                    }
                    item {
                        FilterChip(
                            selected = sortOrder == AdminUserSortOrder.NAME_AZ,
                            onClick = { sortOrder = AdminUserSortOrder.NAME_AZ },
                            label = { Text("Sort: Name A–Z", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("sort_users_name_az")
                        )
                    }
                    item {
                        FilterChip(
                            selected = sortOrder == AdminUserSortOrder.ROLE,
                            onClick = { sortOrder = AdminUserSortOrder.ROLE },
                            label = { Text("Sort: By Role", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("sort_users_role")
                        )
                    }
                }
            }
        }

        if (filteredMembers.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.GroupOff,
                    title = "No Matching Users",
                    subtitle = "Try switching the role filter, turning off 'Online', or clearing the search query."
                )
            }
        } else {
            items(filteredMembers, key = { it.userId }) { member ->
                val isOnline = member.isCurrentlyOnline()
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.testTag("admin_user_card_${member.userId}")
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(member.displayName, fontWeight = FontWeight.Bold)
                                when (member.role.uppercase()) {
                                    "PARENT" -> {
                                        if (member.email.isNotBlank()) {
                                            Text(member.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (member.phone.isNotBlank()) {
                                            Text("Phone: ${member.phone}", style = MaterialTheme.typography.bodySmall)
                                        }
                                        val linkedSummary = if (member.linkedChildren.isNotEmpty()) {
                                            "Attached Learners: ${member.linkedChildren.joinToString(", ")}"
                                        } else {
                                            "Parent • No learners attached yet"
                                        }
                                        Text(linkedSummary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    "TEACHER" -> {
                                        val subs = member.entry.effectiveSubjects()
                                        val cls = member.entry.effectiveClasses()
                                        Text(
                                            "Attached: ${subs.ifEmpty { listOf("No Subject") }.joinToString()} | ${cls.ifEmpty { listOf("No Class") }.joinToString()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (member.email.isNotBlank()) {
                                            Text(member.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    "ADMIN" -> {
                                        Text(
                                            member.email.ifBlank { "School Administrator" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    else -> {
                                        Text("${member.grade} • ${member.entry.points} XP", style = MaterialTheme.typography.bodySmall)
                                        if (member.email.isNotBlank()) {
                                            Text(member.email, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                RoleTagBadge(member.role)
                                OnlineStatusBadge(isOnline = isOnline)
                            }
                        }
                        if (member.userId != profile.userId) {
                            val isBootstrappedOwner = member.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
                            val viewerIsBootstrapped = profile.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
                            if (isBootstrappedOwner && !viewerIsBootstrapped) {
                                Text(
                                    text = "Primary Head Administrator • Protected",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (!member.role.equals("ADMIN", ignoreCase = true) && !member.isBlocked) {
                                        item {
                                            FilledTonalButton(
                                                onClick = { pendingAdminCandidate = member },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("make_admin_${member.userId}")
                                            ) {
                                                Icon(
                                                    Icons.Default.AdminPanelSettings,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text("Make Admin", maxLines = 1, softWrap = false)
                                            }
                                        }
                                    }
                                    if (!member.role.equals("TEACHER", ignoreCase = true)) {
                                        item {
                                            OutlinedButton(
                                                onClick = { viewModel.updateMemberRoleOrBlock(member.userId, role = "TEACHER") },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Text("Make Teacher", maxLines = 1, softWrap = false)
                                            }
                                        }
                                    }
                                    if (!member.role.equals("LEARNER", ignoreCase = true)) {
                                        item {
                                            OutlinedButton(
                                                onClick = { viewModel.updateMemberRoleOrBlock(member.userId, role = "LEARNER") },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Text("Set Student", maxLines = 1, softWrap = false)
                                            }
                                        }
                                    }
                                    if (!member.role.equals("PARENT", ignoreCase = true)) {
                                        item {
                                            OutlinedButton(
                                                onClick = { viewModel.updateMemberRoleOrBlock(member.userId, role = "PARENT", grade = "Parent") },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Text("Set Parent", maxLines = 1, softWrap = false)
                                            }
                                        }
                                    }
                                    if (member.role.equals("TEACHER", ignoreCase = true)) {
                                        item {
                                            FilledTonalButton(
                                                onClick = { editingTeacher = member.entry },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("edit_teacher_scope_${member.userId}")
                                            ) {
                                                Text("Attach Subjects/Classes", maxLines = 1, softWrap = false)
                                            }
                                        }
                                    }
                                    item {
                                        OutlinedButton(
                                            onClick = { viewModel.updateMemberRoleOrBlock(member.userId, isBlocked = !member.isBlocked) },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Text(
                                                if (member.isBlocked) "Unblock" else "Block",
                                                color = if (member.isBlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                                maxLines = 1,
                                                softWrap = false
                                            )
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

    pendingAdminCandidate?.let { candidate ->
        AssignAdminConfirmationDialog(
            candidate = candidate,
            onConfirm = {
                viewModel.updateMemberRoleOrBlock(
                    targetUid = candidate.userId,
                    role = "ADMIN",
                    grade = "All Grades",
                    isBlocked = false
                )
                pendingAdminCandidate = null
            },
            onDismiss = { pendingAdminCandidate = null }
        )
    }

    editingTeacher?.let { teacher ->
        var pickedSubjects by remember(teacher.userId) {
            mutableStateOf(teacher.effectiveSubjects().toSet())
        }
        var pickedClasses by remember(teacher.userId) {
            mutableStateOf(teacher.effectiveClasses().toSet())
        }

        AlertDialog(
            onDismissRequest = { editingTeacher = null },
            title = { Text("Attach Subjects & Classes (${teacher.displayName})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Attached Subjects", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(schoolConfig.subjects) { subj ->
                            val selected = pickedSubjects.contains(subj)
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    pickedSubjects = if (selected) pickedSubjects - subj else pickedSubjects + subj
                                },
                                label = { Text(subj, maxLines = 1) }
                            )
                        }
                    }
                    Text("Attached Classes", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(schoolConfig.classes) { cls ->
                            val selected = pickedClasses.contains(cls)
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    pickedClasses = if (selected) pickedClasses - cls else pickedClasses + cls
                                },
                                label = { Text(cls, maxLines = 1) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateMemberRoleOrBlock(
                            targetUid = teacher.userId,
                            assignedSubjects = pickedSubjects.toList(),
                            assignedClasses = pickedClasses.toList()
                        )
                        editingTeacher = null
                    }
                ) {
                    Text("Save Attachments")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingTeacher = null }) { Text("Cancel") }
            }
        )
    }

    selectingLearnerForRequest?.let { req ->
        SelectRegisteredLearnerDialog(
            request = req,
            directory = directory,
            onApprove = { selectedLearner ->
                viewModel.approveParentLinkRequest(req, selectedLearner)
                selectingLearnerForRequest = null
            },
            onReject = {
                viewModel.rejectParentLinkRequest(req.id)
                selectingLearnerForRequest = null
            },
            onDismiss = { selectingLearnerForRequest = null }
        )
    }
}

@Composable
internal fun AssignAdminConfirmationDialog(
    candidate: AdminMemberDisplay,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Assign Admin Access?", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Grant ${candidate.displayName} (${candidate.email.ifBlank { candidate.role }}) full School Administrator privileges?",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "Assigned Admins can manage users, parent learner-link requests, teacher approvals, school fees, gallery photos, and the Uganda CBC timetable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.testTag("confirm_assign_admin_button")
            ) {
                Text("Assign Admin", maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text("Cancel", maxLines = 1, softWrap = false)
            }
        }
    )
}

internal fun rankRegisteredLearnersForRequest(
    directory: List<DirectoryEntry>,
    requestedName: String,
    requestedClass: String,
    searchQuery: String = ""
): List<DirectoryEntry> {
    val activeLearners = directory.filter { it.role == "LEARNER" && !it.isBlocked }
    val cleanQuery = searchQuery.trim()
    val filtered = if (cleanQuery.isBlank()) {
        activeLearners
    } else {
        activeLearners.filter { learner ->
            learner.displayName.contains(cleanQuery, ignoreCase = true) ||
                learner.grade.contains(cleanQuery, ignoreCase = true)
        }
    }

    val targetName = requestedName.trim().lowercase()
    val targetClass = requestedClass.trim().lowercase()
    val targetTokens = targetName.split(Regex("\\s+")).filter { it.length >= 2 }

    fun score(learner: DirectoryEntry): Int {
        val candidate = learner.displayName.trim().lowercase()
        val candidateClass = learner.grade.trim().lowercase()
        var s = 0
        if (candidate == targetName) s += 1000
        if (targetName.isNotBlank() && (candidate.contains(targetName) || targetName.contains(candidate))) s += 400
        val candidateTokens = candidate.split(Regex("\\s+")).filter { it.length >= 2 }
        val sharedTokens = targetTokens.count { t ->
            candidateTokens.any { c -> c == t || c.startsWith(t) || t.startsWith(c) || levenshteinDistance(c, t) <= 2 }
        }
        s += sharedTokens * 150
        if (targetClass.isNotBlank() && candidateClass == targetClass) s += 120
        val dist = levenshteinDistance(candidate, targetName)
        s += (30 - dist.coerceAtMost(30))
        return s
    }

    return filtered.sortedWith(
        compareByDescending<DirectoryEntry> { score(it) }
            .thenBy { it.displayName.lowercase() }
    )
}

private fun levenshteinDistance(a: String, b: String): Int {
    if (a == b) return 0
    if (a.isEmpty()) return b.length
    if (b.isEmpty()) return a.length
    var prev = IntArray(b.length + 1) { it }
    var curr = IntArray(b.length + 1)
    for (i in 1..a.length) {
        curr[0] = i
        for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
        }
        val tmp = prev
        prev = curr
        curr = tmp
    }
    return prev[b.length]
}

@Composable
fun SelectRegisteredLearnerDialog(
    request: CloudParentLinkRequest,
    directory: List<DirectoryEntry>,
    onApprove: (DirectoryEntry) -> Unit,
    onReject: () -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember(request.id) { mutableStateOf("") }
    val allActiveLearners = remember(directory) {
        directory.filter { it.role == "LEARNER" && !it.isBlocked }
    }
    val rankedLearners = remember(allActiveLearners, request.studentName, request.studentClass, searchQuery) {
        rankRegisteredLearnersForRequest(
            directory = allActiveLearners,
            requestedName = request.studentName,
            requestedClass = request.studentClass,
            searchQuery = searchQuery
        )
    }
    var selectedUid by remember(request.id, allActiveLearners) {
        val exactMatch = allActiveLearners.firstOrNull {
            it.displayName.equals(request.studentName.trim(), ignoreCase = true)
        }
        mutableStateOf(exactMatch?.userId)
    }
    val selectedLearner = remember(selectedUid, allActiveLearners) {
        allActiveLearners.firstOrNull { it.userId == selectedUid }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Verify & Select Student", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Parent: ${request.parentName}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Requested: ${request.studentName} (${request.studentClass})",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Text(
                    text = "Select the exact registered student from the database before approving to prevent spelling mistakes or linking students who do not use the app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search registered students") },
                    placeholder = { Text("Name or class (e.g. Senior 2)") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_learner_picker_search")
                )

                if (allActiveLearners.isEmpty()) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Text(
                            text = "No registered student accounts exist in the database yet. Ask the student to sign in first or reject this request.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else if (rankedLearners.isEmpty()) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Text(
                            text = "No registered student matches \"$searchQuery\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(rankedLearners, key = { it.userId }) { learner ->
                            val isSelected = selectedUid == learner.userId
                            val exactNameMatch = learner.displayName.equals(request.studentName.trim(), ignoreCase = true)
                            val classMatch = learner.grade.equals(request.studentClass.trim(), ignoreCase = true)
                            Surface(
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedUid = learner.userId }
                                    .testTag("picker_learner_${learner.userId}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = { selectedUid = learner.userId }
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = learner.displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${learner.grade} • ${learner.points} XP",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (exactNameMatch) {
                                        AssistChip(
                                            onClick = { selectedUid = learner.userId },
                                            label = { Text("Exact Match", maxLines = 1) }
                                        )
                                    } else if (classMatch) {
                                        AssistChip(
                                            onClick = { selectedUid = learner.userId },
                                            label = { Text("Same Class", maxLines = 1) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                selectedLearner?.let { chosen ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Will attach: ${chosen.displayName} (${chosen.grade})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { selectedLearner?.let(onApprove) },
                enabled = selectedLearner != null,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.testTag("confirm_attach_selected_learner_button")
            ) {
                Text("Approve & Attach", maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = onReject,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("dialog_reject_parent_req_button")
                ) {
                    Text("Reject", color = MaterialTheme.colorScheme.error, maxLines = 1, softWrap = false)
                }
                TextButton(
                    onClick = onDismiss,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text("Cancel", maxLines = 1, softWrap = false)
                }
            }
        }
    )
}

@Composable
private fun AdminExportTab(viewModel: SchoolViewModel) {
    val context = LocalContext.current
    var selectedDataset by remember { mutableStateOf("Attendance") }
    var previewCsv by remember { mutableStateOf("") }

    fun refreshCsv(kind: String): String {
        selectedDataset = kind
        val csv = when (kind) {
            "Attendance" -> viewModel.buildAttendanceCsv()
            "Performance" -> viewModel.buildPerformanceCsv()
            "Directory" -> viewModel.buildDirectoryCsv()
            else -> buildString {
                appendLine("=== ATTENDANCE ===")
                appendLine(viewModel.buildAttendanceCsv())
                appendLine("\n=== QUIZ PERFORMANCE ===")
                appendLine(viewModel.buildPerformanceCsv())
                appendLine("\n=== DIRECTORY ===")
                appendLine(viewModel.buildDirectoryCsv())
            }
        }
        previewCsv = csv
        return csv
    }

    LaunchedEffect(Unit) {
        refreshCsv("Attendance")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Admin-Only CSV & Report Exports", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Generate real live CSV datasets synced from Firestore and export via Android Share Sheet.", style = MaterialTheme.typography.bodySmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Attendance", "Performance", "Directory", "Full Bundle")) { kind ->
                            FilterChip(
                                selected = selectedDataset == kind,
                                onClick = { refreshCsv(kind) },
                                label = { Text(kind, maxLines = 1) }
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val csv = refreshCsv(selectedDataset)
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_SUBJECT, "BHSS $selectedDataset Export")
                                putExtra(Intent.EXTRA_TEXT, csv)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Export BHSS $selectedDataset CSV"))
                        },
                        modifier = Modifier.fillMaxWidth().testTag("admin_export_csv_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share CSV")
                        Spacer(Modifier.width(8.dp))
                        Text("Export & Share $selectedDataset CSV")
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Live CSV Preview ($selectedDataset)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = previewCsv.ifBlank { "No records yet." },
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminCampusAndLiveTab(
    viewModel: SchoolViewModel,
    profile: UserProfile
) {
    var mode by remember { mutableIntStateOf(0) }
    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = mode) {
            Tab(selected = mode == 0, onClick = { mode = 0 }, text = { Text("Gallery") })
            Tab(selected = mode == 1, onClick = { mode = 1 }, text = { Text("Live") })
            Tab(selected = mode == 2, onClick = { mode = 2 }, text = { Text("Monitor") })
            Tab(selected = mode == 3, onClick = { mode = 3 }, text = { Text("Chat") })
        }
        when (mode) {
            0 -> CampusGalleryAndEventsView(viewModel, profile)
            1 -> LiveClassAndChatSection(viewModel, profile)
            2 -> DiscussionMonitorPanel(viewModel, profile)
            else -> DirectMessagingPanel(viewModel, profile)
        }
    }
}
