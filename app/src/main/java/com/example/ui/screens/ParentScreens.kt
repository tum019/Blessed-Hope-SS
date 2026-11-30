package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UserProfile
import com.example.data.repository.AiUiState
import com.example.ui.viewmodel.SchoolViewModel
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ParentDashboard(
    viewModel: SchoolViewModel,
    profile: UserProfile,
    onOpenAiAssistant: () -> Unit,
    onSignOut: () -> Unit
) {
    var selectedTab by remember { mutableStateOf("overview") }

    val tabs = remember {
        listOf(
            NavTabItem("overview", "Child", Icons.Default.FamilyRestroom, Icons.Default.FamilyRestroom),
            NavTabItem("alerts", "Alerts", Icons.Default.NotificationsActive, Icons.Default.NotificationsActive),
            NavTabItem("chat", "Messages", Icons.Default.Chat, Icons.Default.Chat),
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
                "overview" -> ParentOverviewTab(viewModel, profile)
                "alerts" -> ParentAlertsTab(viewModel, profile)
                "chat" -> DirectMessagingPanel(viewModel, profile)
                "campus" -> CampusGalleryAndEventsView(viewModel, profile)
            }
        }
    }
}

@Composable
private fun ParentOverviewTab(
    viewModel: SchoolViewModel,
    profile: UserProfile
) {
    val attendance by viewModel.attendanceRecords.collectAsStateWithLifecycle()
    val attempts by viewModel.quizAttempts.collectAsStateWithLifecycle()
    val homeworks by viewModel.homeworks.collectAsStateWithLifecycle()
    val alerts by viewModel.parentAlerts.collectAsStateWithLifecycle()
    val schoolConfig by viewModel.schoolConfig.collectAsStateWithLifecycle()
    val aiInsights by viewModel.aiInsightsState.collectAsStateWithLifecycle()
    val parentLinkRequests by viewModel.parentLinkRequests.collectAsStateWithLifecycle()

    var selectedChild by remember(profile.linkedChildren) {
        mutableStateOf(profile.linkedChildren.firstOrNull() ?: "")
    }
    var newChildName by remember { mutableStateOf("") }
    var selectedChildClass by remember(schoolConfig.classes) {
        mutableStateOf(schoolConfig.classes.getOrElse(3) { schoolConfig.classes.firstOrNull() ?: "Senior 4" })
    }
    var showLinkDialog by remember { mutableStateOf(false) }

    val hasAttachedLearners = profile.linkedChildren.isNotEmpty()
    val childAttendance = if (!hasAttachedLearners) {
        emptyList()
    } else if (selectedChild.isBlank()) {
        attendance
    } else {
        attendance.filter { it.studentName.equals(selectedChild, ignoreCase = true) }
    }
    val presentCount = childAttendance.count { it.status == "Present" }
    val attPct = if (childAttendance.isNotEmpty()) "${(presentCount * 100 / childAttendance.size)}%" else "—"

    val childAttempts = if (!hasAttachedLearners) {
        emptyList()
    } else if (selectedChild.isBlank()) {
        attempts
    } else {
        attempts.filter { it.studentName.equals(selectedChild, ignoreCase = true) }
    }
    val quizAvg = if (childAttempts.isNotEmpty()) {
        val sum = childAttempts.sumOf { if (it.totalQuestions > 0) (it.score * 100 / it.totalQuestions) else 0L }
        "${sum / childAttempts.size}%"
    } else "—"

    val childAlerts = remember(alerts, profile.linkedChildren) {
        if (profile.linkedChildren.isEmpty()) {
            alerts.filter { it.studentName.startsWith("All", ignoreCase = true) }
        } else {
            alerts.filter { al ->
                al.studentName.startsWith("All", ignoreCase = true) ||
                    profile.linkedChildren.any { child -> al.studentName.contains(child, ignoreCase = true) }
            }
        }
    }

    val latestReviewedRequest = remember(parentLinkRequests) {
        parentLinkRequests.firstOrNull { it.status == "APPROVED" || it.status == "REJECTED" }
    }
    val pendingRequestsCount = remember(parentLinkRequests) {
        parentLinkRequests.count { it.status == "PENDING" }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp)
    ) {
        item {
            CampusHeroBanner(
                badgeText = "PARENT PORTAL • BHSS SMART",
                headline = "Welcome, ${profile.displayName}",
                subtext = "Request learner linking, track Admin approval, and monitor attached learners.",
                backgroundImageSource = schoolConfig.backgroundImageUrl
            )
        }

        // In-app notification card for latest Admin decision on link request
        latestReviewedRequest?.let { req ->
            item {
                val approved = req.status == "APPROVED"
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (approved) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (approved) Icons.Default.CheckCircle else Icons.Default.Cancel,
                            contentDescription = req.status,
                            tint = if (approved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (approved) "Learner Attached by Admin" else "Link Request Rejected",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            val displayStudentName = req.matchedStudentName.ifBlank { req.studentName }
                            val displayStudentClass = req.matchedStudentClass.ifBlank { req.studentClass }
                            Text(
                                text = if (approved) {
                                    "$displayStudentName ($displayStudentClass) is now attached to your parent account."
                                } else {
                                    "Your request to link ${req.studentName} (${req.studentClass}) was rejected by the School Admin."
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        // Attached Learners & Link Request Action
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Attached Learners",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        TextButton(
                            onClick = { showLinkDialog = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("request_learner_link_button")
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = "Request Learner Link", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Request Link", maxLines = 1, softWrap = false)
                        }
                    }
                    if (!hasAttachedLearners) {
                        Text(
                            text = if (pendingRequestsCount > 0) {
                                "Pending approval: Your request is with the School Admin. Learner details will appear here once attached."
                            } else {
                                "No learner attached yet. Tap 'Request Link' and enter the learner's full name and class for Admin approval."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(profile.linkedChildren) { child ->
                                FilterChip(
                                    selected = selectedChild == child,
                                    onClick = { selectedChild = child },
                                    label = { Text(child, maxLines = 1) },
                                    leadingIcon = {
                                        Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Link Requests Status History (Pending approval / Approved / Rejected)
        if (parentLinkRequests.isNotEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Learner Link Requests", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        parentLinkRequests.forEach { req ->
                            val dateStr = req.createdAt?.toDate()?.let {
                                SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(it)
                            } ?: "Submitted today"
                            val (statusText, statusColor) = when (req.status) {
                                "APPROVED" -> "Approved" to MaterialTheme.colorScheme.primary
                                "REJECTED" -> "Rejected" to MaterialTheme.colorScheme.error
                                else -> "Pending approval" to MaterialTheme.colorScheme.tertiary
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${req.studentName} • ${req.studentClass}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text("Requested: $dateStr", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    color = statusColor.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = statusText,
                                        color = statusColor,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!hasAttachedLearners) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.HourglassTop,
                    title = if (pendingRequestsCount > 0) "Pending Approval" else "Learner Information Locked",
                    subtitle = "Only learners attached to your account by the School Admin can be viewed here. Submit a request with your learner's full name and class."
                )
            }
        } else {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatSummaryCard("Attendance", attPct, Icons.Default.FactCheck, modifier = Modifier.weight(1f))
                    StatSummaryCard("Quiz Avg", quizAvg, Icons.Default.EmojiEvents, modifier = Modifier.weight(1f))
                    StatSummaryCard("Alerts", childAlerts.size.toString(), Icons.Default.Notifications, modifier = Modifier.weight(1f))
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Smart Progress Coach",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(12.dp))
                            Button(
                                onClick = {
                                    val summary = buildString {
                                        appendLine("Student: ${selectedChild.ifBlank { profile.linkedChildren.joinToString() }}")
                                        appendLine("Attendance rate: $attPct (${childAttendance.size} logs)")
                                        appendLine("Quiz average: $quizAvg (${childAttempts.size} attempts)")
                                        childAttempts.take(5).forEach {
                                            appendLine("- Quiz ${it.quizTitle}: ${it.score}/${it.totalQuestions}")
                                        }
                                        homeworks.take(4).forEach {
                                            appendLine("- Homework ${it.subject}: ${it.title} (Due ${it.dueDate})")
                                        }
                                    }
                                    viewModel.generateRoleInsightsWithAi("Parent Support Coach", summary)
                                },
                                enabled = aiInsights !is AiUiState.Loading && aiInsights !is AiUiState.Streaming,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("parent_ai_coach_button")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = "Smart Summary", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Summarize", maxLines = 1, softWrap = false)
                            }
                        }
                        when (val st = aiInsights) {
                            AiUiState.Idle -> Text(
                                "Tap Summarize for practical home-study tips tailored to ${selectedChild.ifBlank { "your learner" }}'s latest quiz and attendance data.",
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

            item {
                Text("Recent Attendance (${childAttendance.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            if (childAttendance.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.FactCheck,
                        title = "No Attendance Logs Yet",
                        subtitle = "Attendance marked by teachers for ${selectedChild.ifBlank { "your learner" }} will sync here."
                    )
                }
            } else {
                items(childAttendance.take(6), key = { it.id }) { rec ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${rec.studentName} • ${rec.date}", style = MaterialTheme.typography.bodyMedium)
                            Text(rec.status, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        item {
            OfficialBrandFooter()
        }
    }

    if (showLinkDialog) {
        AlertDialog(
            onDismissRequest = { showLinkDialog = false },
            title = { Text("Request Learner Link") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Enter the learner's full name and class. Your request goes to the School Admin for approval.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = newChildName,
                        onValueChange = { newChildName = it },
                        label = { Text("Learner's Full Name") },
                        placeholder = { Text("e.g. Sarah Namukasa") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("parent_request_learner_name_input")
                    )
                    Text("Learner's Class", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(schoolConfig.classes) { cls ->
                            FilterChip(
                                selected = selectedChildClass == cls,
                                onClick = { selectedChildClass = cls },
                                label = { Text(cls, maxLines = 1) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.requestChildLink(newChildName, selectedChildClass)
                        newChildName = ""
                        showLinkDialog = false
                    },
                    enabled = newChildName.trim().isNotBlank() && selectedChildClass.isNotBlank(),
                    modifier = Modifier.testTag("parent_submit_link_request_button")
                ) {
                    Text("Submit Request")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLinkDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ParentAlertsTab(
    viewModel: SchoolViewModel,
    profile: UserProfile
) {
    val alerts by viewModel.parentAlerts.collectAsStateWithLifecycle()
    val filtered = remember(alerts, profile.linkedChildren) {
        if (profile.linkedChildren.isEmpty()) {
            alerts.filter { it.studentName.startsWith("All", ignoreCase = true) }
        } else {
            alerts.filter { al ->
                al.studentName.startsWith("All", ignoreCase = true) ||
                    profile.linkedChildren.any { child -> al.studentName.contains(child, ignoreCase = true) }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp)
    ) {
        if (profile.linkedChildren.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.HourglassTop,
                    title = "Pending Approval",
                    subtitle = "Learner-specific teacher alerts appear here once the School Admin attaches your learner."
                )
            }
        } else if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.NotificationsNone,
                    title = "No Alerts Yet",
                    subtitle = "Teacher notices, homework alerts, and school updates appear here."
                )
            }
        }
        items(filtered, key = { it.id }) { alert ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Text("${alert.alertType} • ${alert.studentName}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                    Text(alert.message, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(4.dp))
                    Text("From ${alert.authorName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
