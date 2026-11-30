package com.example.ui.screens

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CloudStudyResource
import com.example.data.model.UserProfile
import com.example.data.repository.AiUiState
import com.example.ui.viewmodel.SchoolViewModel
import com.example.ui.viewmodel.UiState

@Composable
fun LearnerDashboard(
    viewModel: SchoolViewModel,
    profile: UserProfile,
    onOpenAiAssistant: () -> Unit,
    onSignOut: () -> Unit
) {
    var selectedTab by remember { mutableStateOf("home") }
    var learnSubTab by remember { mutableIntStateOf(0) }

    val tabs = remember {
        listOf(
            NavTabItem("home", "Home", Icons.Default.Home, Icons.Default.Home),
            NavTabItem("learn", "Learn", Icons.Default.MenuBook, Icons.Default.MenuBook),
            NavTabItem("live", "Live", Icons.Default.LiveTv, Icons.Default.LiveTv),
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
                "home" -> LearnerHomeTab(
                    viewModel = viewModel,
                    profile = profile,
                    onOpenAiAssistant = onOpenAiAssistant,
                    onGoLearn = {
                        learnSubTab = 0
                        selectedTab = "learn"
                    },
                    onGoTimetable = {
                        learnSubTab = 3
                        selectedTab = "learn"
                    }
                )
                "learn" -> LearnerLearnTab(
                    viewModel = viewModel,
                    profile = profile,
                    subTab = learnSubTab,
                    onSelectSubTab = { learnSubTab = it }
                )
                "live" -> LiveClassAndChatSection(viewModel, profile)
                "campus" -> CampusGalleryAndEventsView(viewModel, profile)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LearnerHomeTab(
    viewModel: SchoolViewModel,
    profile: UserProfile,
    onOpenAiAssistant: () -> Unit,
    onGoLearn: () -> Unit,
    onGoTimetable: () -> Unit
) {
    val directory by viewModel.schoolDirectory.collectAsStateWithLifecycle()
    val attempts by viewModel.quizAttempts.collectAsStateWithLifecycle()
    val homeworks by viewModel.homeworks.collectAsStateWithLifecycle()
    val attendance by viewModel.attendanceRecords.collectAsStateWithLifecycle()
    val events by viewModel.schoolEvents.collectAsStateWithLifecycle()
    val schoolConfig by viewModel.schoolConfig.collectAsStateWithLifecycle()

    val myDir = directory.firstOrNull { it.userId == profile.userId }
    val myPoints = myDir?.points ?: 0L
    val myBadges = myDir?.badges ?: emptyList()
    val topLearners = directory.filter { it.role == "LEARNER" }.sortedByDescending { it.points }.take(5)
    val presentCount = attendance.count { it.status == "Present" }
    val attPct = if (attendance.isNotEmpty()) "${(presentCount * 100 / attendance.size)}%" else "100%"

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp)
    ) {
        item {
            CampusHeroBanner(
                badgeText = "${profile.grade} • BHSS SMART",
                headline = "Welcome back, ${profile.displayName.substringBefore(" ")}",
                subtext = "All 15 CBC subjects, offline notes, Smart quizzes, and live board synced.",
                backgroundImageSource = schoolConfig.backgroundImageUrl
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatSummaryCard(
                    label = "XP Points",
                    value = myPoints.toString(),
                    icon = Icons.Default.EmojiEvents,
                    modifier = Modifier.weight(1f)
                )
                StatSummaryCard(
                    label = "Attendance",
                    value = attPct,
                    icon = Icons.Default.FactCheck,
                    modifier = Modifier.weight(1f)
                )
                StatSummaryCard(
                    label = "Quizzes",
                    value = attempts.size.toString(),
                    icon = Icons.Default.Quiz,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Need Homework Help?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Ask BHSS Smart any text CBC question, build practice quizzes, or browse 15 subjects.", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onOpenAiAssistant,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("home_open_ai_button")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = "Open Smart Study", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Smart Study", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = onGoLearn,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text("Browse Notes", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = onGoTimetable,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("home_open_timetable_button")
                            ) {
                                Icon(Icons.Default.CalendarMonth, contentDescription = "Class Timetable", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Class Timetable", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }

        if (myBadges.isNotEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("My Earned Badges", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(myBadges) { badge ->
                                AssistChip(onClick = {}, label = { Text(badge) })
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Upcoming Homework (${homeworks.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (homeworks.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.AssignmentTurnedIn,
                    title = "No Pending Homework",
                    subtitle = "Assignments posted by your teachers will sync here automatically."
                )
            }
        } else {
            items(homeworks.take(4), key = { it.id }) { hw ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                        Text("${hw.subject} • ${hw.grade}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(hw.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(hw.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text("Due: ${hw.dueDate} • Posted by ${hw.postedByUser}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        if (topLearners.isNotEmpty()) {
            item {
                Text("School Leaderboard", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(topLearners, key = { it.userId }) { student ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(student.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(student.grade, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${student.points} XP", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        if (events.isNotEmpty()) {
            item {
                Text("Next Campus Event: ${events.first().title} (${events.first().date})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            OfficialBrandFooter()
        }
    }
}

private const val FILTER_ALL = "All"
private const val FILTER_OFFLINE = "__OFFLINE__"

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LearnerLearnTab(
    viewModel: SchoolViewModel,
    profile: UserProfile,
    subTab: Int,
    onSelectSubTab: (Int) -> Unit
) {
    val resourcesState by viewModel.studyResources.collectAsStateWithLifecycle()
    val offlineSaved by viewModel.offlineSavedResources.collectAsStateWithLifecycle()
    val offlineKeys by viewModel.offlineCachedTitles.collectAsStateWithLifecycle()
    val quizzes by viewModel.quizzes.collectAsStateWithLifecycle()
    val attempts by viewModel.quizAttempts.collectAsStateWithLifecycle()
    val homeworks by viewModel.homeworks.collectAsStateWithLifecycle()
    val schoolConfig by viewModel.schoolConfig.collectAsStateWithLifecycle()
    val schoolTimetable by viewModel.schoolTimetable.collectAsStateWithLifecycle()
    val directory by viewModel.schoolDirectory.collectAsStateWithLifecycle()
    val aiSummaryState by viewModel.aiNoteSummaryState.collectAsStateWithLifecycle()

    var selectedSubject by remember { mutableStateOf(FILTER_ALL) }
    var readerResource by remember { mutableStateOf<CloudStudyResource?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        ScrollableTabRow(selectedTabIndex = subTab, edgePadding = 0.dp) {
            Tab(selected = subTab == 0, onClick = { onSelectSubTab(0) }, text = { Text("Study Notes", maxLines = 1, softWrap = false) })
            Tab(selected = subTab == 1, onClick = { onSelectSubTab(1) }, text = { Text("Quizzes", maxLines = 1, softWrap = false) })
            Tab(selected = subTab == 2, onClick = { onSelectSubTab(2) }, text = { Text("Homework", maxLines = 1, softWrap = false) })
            Tab(
                selected = subTab == 3,
                onClick = { onSelectSubTab(3) },
                text = { Text("Timetable", maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("learner_tab_timetable")
            )
        }
        Spacer(Modifier.height(10.dp))

        // Scrollable all-subject filter row across every CBC subject (hidden on Timetable tab)
        if (subTab != 3) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (subTab == 0) {
                    item {
                        FilterChip(
                            selected = selectedSubject == FILTER_OFFLINE,
                            onClick = { selectedSubject = FILTER_OFFLINE },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.DownloadDone,
                                    contentDescription = "Offline Saved",
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Offline Saved (${offlineSaved.size})", maxLines = 1) },
                            modifier = Modifier.testTag("filter_offline_saved")
                        )
                    }
                }
                item {
                    FilterChip(
                        selected = selectedSubject == FILTER_ALL,
                        onClick = { selectedSubject = FILTER_ALL },
                        label = { Text("All Subjects", maxLines = 1) }
                    )
                }
                items(schoolConfig.subjects) { subj ->
                    FilterChip(
                        selected = selectedSubject == subj,
                        onClick = { selectedSubject = subj },
                        label = { Text(subj, maxLines = 1) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        when (subTab) {
            0 -> {
                if (selectedSubject == FILTER_OFFLINE) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 88.dp)
                    ) {
                        if (offlineSaved.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.DownloadForOffline,
                                    title = "No Offline Notes Saved Yet",
                                    subtitle = "Tap 'Save Offline' on any subject note to store it on your device for offline reading."
                                )
                            }
                        }
                        items(offlineSaved, key = { it.id }) { localRes ->
                            val asCloud = CloudStudyResource(
                                id = "local_${localRes.id}",
                                title = localRes.title,
                                subject = localRes.subject,
                                grade = localRes.grade,
                                content = localRes.content,
                                estimatedReadTime = localRes.estimatedReadTime,
                                authorName = "Saved on Device"
                            )
                            StudyResourceCard(
                                resource = asCloud,
                                isCached = true,
                                onRead = {
                                    viewModel.clearNoteSummary()
                                    readerResource = asCloud
                                },
                                onToggleOffline = { viewModel.toggleOfflineResource(asCloud, true) }
                            )
                        }
                    }
                } else {
                    when (val state = resourcesState) {
                        UiState.Loading -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                        is UiState.Error -> EmptyStateCard(
                            icon = Icons.Default.CloudOff,
                            title = "Could not sync cloud notes",
                            subtitle = "${state.message}. Switch to 'Offline Saved' to read downloaded lessons."
                        )
                        is UiState.Success -> {
                            val list = state.data.filter { selectedSubject == FILTER_ALL || it.subject == selectedSubject }
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 88.dp)
                            ) {
                                if (list.isEmpty()) {
                                    item {
                                        EmptyStateCard(
                                            icon = Icons.Default.MenuBook,
                                            title = "No Study Notes for $selectedSubject",
                                            subtitle = "Try 'All Subjects' or ask a Teacher to publish notes here."
                                        )
                                    }
                                }
                                items(list, key = { it.id }) { res ->
                                    val isCached = offlineKeys.contains("${res.subject}:${res.title}")
                                    StudyResourceCard(
                                        resource = res,
                                        isCached = isCached,
                                        onRead = {
                                            viewModel.clearNoteSummary()
                                            readerResource = res
                                        },
                                        onToggleOffline = { viewModel.toggleOfflineResource(res, isCached) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                val filteredQuizzes = quizzes.filter {
                    selectedSubject == FILTER_ALL || selectedSubject == FILTER_OFFLINE || it.subject == selectedSubject
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    if (filteredQuizzes.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.Quiz,
                                title = "No Quizzes in This Filter",
                                subtitle = "Select 'All Subjects' or tap Smart Study to generate an instant custom quiz."
                            )
                        }
                    }
                    items(filteredQuizzes, key = { it.id }) { quiz ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${quiz.subject} • ${quiz.grade}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    Text(quiz.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${quiz.questionCount} Questions • By ${quiz.authorName}", style = MaterialTheme.typography.bodySmall)
                                }
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = { viewModel.startCloudQuiz(quiz) },
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text("Start", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                    if (attempts.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(8.dp))
                            Text("My Recent Quiz Scores", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        items(attempts.take(6), key = { it.id }) { att ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(att.quizTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text("${att.score}/${att.totalQuestions}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                val filteredHomework = homeworks.filter {
                    selectedSubject == FILTER_ALL || selectedSubject == FILTER_OFFLINE || it.subject == selectedSubject
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    if (filteredHomework.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.Assignment,
                                title = "No Homework in This Filter",
                                subtitle = "Switch back to 'All Subjects' to view every CBC subject assignment."
                            )
                        }
                    }
                    items(filteredHomework, key = { it.id }) { hw ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                                Text("${hw.subject} • ${hw.grade}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Text(hw.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Text(hw.description, style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(6.dp))
                                Text("Due: ${hw.dueDate} • ${hw.postedByUser}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            else -> {
                SchoolTimetableBoard(
                    slots = schoolTimetable,
                    availableClasses = schoolConfig.classes,
                    availableSubjects = schoolConfig.subjects,
                    teachers = directory.filter { it.role.equals("TEACHER", ignoreCase = true) },
                    isAdmin = false,
                    defaultGrade = profile.grade.ifBlank { schoolConfig.classes.getOrElse(3) { "Senior 4" } },
                    onDraftStandardUgandaCbc = {},
                    onSaveSlot = {},
                    onDeleteSlot = {},
                    onClearClass = {},
                    onStatusMessage = { msg -> viewModel.showStatus(msg) }
                )
            }
        }
    }

    readerResource?.let { res ->
        val readerCached = offlineKeys.contains("${res.subject}:${res.title}")
        AlertDialog(
            onDismissRequest = { readerResource = null },
            title = { Text(res.title, fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 400.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Text("${res.subject} • ${res.grade} • ${res.estimatedReadTime}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.summarizeStudyResourceWithAi(res) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = "Smart Summary", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Smart Summary", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = { viewModel.toggleOfflineResource(res, readerCached) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("reader_save_offline_button")
                            ) {
                                Icon(
                                    if (readerCached) Icons.Default.DownloadDone else Icons.Default.Download,
                                    contentDescription = "Save Offline",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (readerCached) "Saved" else "Save", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    item {
                        when (val st = aiSummaryState) {
                            AiUiState.Idle -> Unit
                            AiUiState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("BHSS Smart is thinking...", style = MaterialTheme.typography.bodySmall)
                            }
                            is AiUiState.Streaming -> Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                                Text(st.text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                            }
                            is AiUiState.Success -> Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(st.data, style = MaterialTheme.typography.bodySmall)
                                    AiVerifiedSourcesRow(sources = st.sources)
                                }
                            }
                            is AiUiState.Error -> Text(st.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    item {
                        Text(res.content, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { readerResource = null }) {
                    Text("Close")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudyResourceCard(
    resource: CloudStudyResource,
    isCached: Boolean,
    onRead: () -> Unit,
    onToggleOffline: () -> Unit
) {
    val previewSnippet = remember(resource.content) {
        resource.content
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("BLESSED HOPE") && !it.startsWith("SSOMERO") && !it.startsWith("SHULE") }
            .take(3)
            .joinToString(" • ")
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${resource.subject} • ${resource.grade}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(resource.estimatedReadTime, style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.height(4.dp))
            Text(resource.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("By ${resource.authorName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (previewSnippet.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = previewSnippet,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRead,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("read_note_${resource.id}")
                ) {
                    Text("Read Notes", maxLines = 1, softWrap = false)
                }
                if (isCached) {
                    FilledTonalButton(
                        onClick = onToggleOffline,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("offline_toggle_${resource.id}")
                    ) {
                        Icon(
                            Icons.Default.DownloadDone,
                            contentDescription = "Saved Offline",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Saved Offline ✓", maxLines = 1, softWrap = false)
                    }
                } else {
                    OutlinedButton(
                        onClick = onToggleOffline,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("offline_toggle_${resource.id}")
                    ) {
                        Icon(
                            Icons.Default.Download,
                            contentDescription = "Save Offline",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Save Offline", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

