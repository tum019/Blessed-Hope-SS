package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CloudQuizQuestion
import com.example.data.model.UserProfile
import com.example.data.model.effectiveClasses
import com.example.data.model.effectiveSubjects
import com.example.data.model.isCurrentlyOnline
import com.example.data.repository.AiUiState
import com.example.ui.viewmodel.SchoolViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TeacherDashboard(
    viewModel: SchoolViewModel,
    profile: UserProfile,
    onOpenAiAssistant: () -> Unit,
    onSignOut: () -> Unit
) {
    var selectedTab by remember { mutableStateOf("overview") }

    val tabs = remember {
        listOf(
            NavTabItem("overview", "Overview", Icons.Default.Dashboard, Icons.Default.Dashboard),
            NavTabItem("teach", "Teach", Icons.Default.MenuBook, Icons.Default.MenuBook),
            NavTabItem("attend", "Attend", Icons.Default.FactCheck, Icons.Default.FactCheck),
            NavTabItem("live", "Live", Icons.Default.LiveTv, Icons.Default.LiveTv),
            NavTabItem("messages", "Monitor", Icons.Default.Forum, Icons.Default.Forum)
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
                "overview" -> TeacherOverviewTab(viewModel, profile)
                "teach" -> TeacherTeachTab(viewModel, profile)
                "attend" -> TeacherAttendanceAndAlertsTab(viewModel, profile)
                "live" -> LiveClassAndChatSection(viewModel, profile)
                "messages" -> TeacherMonitorAndCommsTab(viewModel, profile)
            }
        }
    }
}

@Composable
private fun TeacherMonitorAndCommsTab(
    viewModel: SchoolViewModel,
    profile: UserProfile
) {
    var mode by remember { mutableIntStateOf(0) }
    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = mode) {
            Tab(selected = mode == 0, onClick = { mode = 0 }, text = { Text("Discussions") })
            Tab(selected = mode == 1, onClick = { mode = 1 }, text = { Text("Direct Chat") })
            Tab(selected = mode == 2, onClick = { mode = 2 }, text = { Text("Campus Gallery") })
        }
        when (mode) {
            0 -> DiscussionMonitorPanel(viewModel, profile)
            1 -> DirectMessagingPanel(viewModel, profile)
            else -> CampusGalleryAndEventsView(viewModel, profile)
        }
    }
}

@Composable
private fun TeacherUnassignedNoticeCard() {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Lock, contentDescription = "Restricted Access", tint = MaterialTheme.colorScheme.onErrorContainer)
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Your account has no attached subjects or classes yet. Ask the School Administrator to attach your subjects and classes in Admin User Controls.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
    }
}

@Composable
private fun TeacherOverviewTab(
    viewModel: SchoolViewModel,
    profile: UserProfile
) {
    val quizzes by viewModel.quizzes.collectAsStateWithLifecycle()
    val attempts by viewModel.quizAttempts.collectAsStateWithLifecycle()
    val attendance by viewModel.attendanceRecords.collectAsStateWithLifecycle()
    val schoolConfig by viewModel.schoolConfig.collectAsStateWithLifecycle()
    val aiInsights by viewModel.aiInsightsState.collectAsStateWithLifecycle()

    val attachedSubjects = remember(profile) { profile.effectiveSubjects() }
    val attachedClasses = remember(profile) { profile.effectiveClasses() }

    val scopedQuizzes = remember(quizzes, attachedSubjects, attachedClasses) {
        quizzes.filter { q ->
            (attachedSubjects.isEmpty() || attachedSubjects.any { it.equals(q.subject, ignoreCase = true) }) &&
                (attachedClasses.isEmpty() || attachedClasses.any { it.equals(q.grade, ignoreCase = true) })
        }
    }
    val scopedAttempts = remember(attempts, attachedSubjects, attachedClasses) {
        attempts.filter { att ->
            (attachedSubjects.isEmpty() || attachedSubjects.any { it.equals(att.subject, ignoreCase = true) }) &&
                (attachedClasses.isEmpty() || attachedClasses.any { it.equals(att.grade, ignoreCase = true) })
        }
    }
    val scopedAttendance = remember(attendance, attachedClasses) {
        attendance.filter { rec ->
            attachedClasses.isEmpty() || attachedClasses.any { it.equals(rec.grade, ignoreCase = true) }
        }
    }

    val avgScore = if (scopedAttempts.isNotEmpty()) {
        val totalPct = scopedAttempts.sumOf { if (it.totalQuestions > 0) (it.score * 100 / it.totalQuestions) else 0L }
        "${totalPct / scopedAttempts.size}%"
    } else "—"

    val badgeSummary = buildString {
        append("FACULTY • ")
        append(attachedSubjects.joinToString(", ").ifBlank { "UNASSIGNED SUBJECT" })
        if (attachedClasses.isNotEmpty()) {
            append(" • ")
            append(attachedClasses.joinToString(", "))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp)
    ) {
        item {
            CampusHeroBanner(
                badgeText = badgeSummary,
                headline = "Welcome, ${profile.displayName}",
                subtext = "BHSS Smart — manage your attached classes, live whiteboards, attendance, and learner discussions.",
                backgroundImageSource = schoolConfig.backgroundImageUrl
            )
        }

        if (attachedSubjects.isEmpty() || attachedClasses.isEmpty()) {
            item { TeacherUnassignedNoticeCard() }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatSummaryCard("My Quizzes", scopedQuizzes.size.toString(), Icons.Default.Quiz, modifier = Modifier.weight(1f))
                StatSummaryCard("Submissions", scopedAttempts.size.toString(), Icons.Default.AssignmentTurnedIn, modifier = Modifier.weight(1f))
                StatSummaryCard("Avg Score", avgScore, Icons.Default.Insights, modifier = Modifier.weight(1f))
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Smart Class Performance Digest",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(12.dp))
                        Button(
                            onClick = {
                                val summary = buildString {
                                    appendLine("Attached Subjects: ${attachedSubjects.joinToString()}")
                                    appendLine("Attached Classes: ${attachedClasses.joinToString()}")
                                    appendLine("Quizzes: ${scopedQuizzes.size}, Attempts: ${scopedAttempts.size}, Average Score: $avgScore")
                                    appendLine("Attendance Logs: ${scopedAttendance.size} (Present=${scopedAttendance.count { it.status == "Present" }}, Absent=${scopedAttendance.count { it.status == "Absent" }})")
                                    scopedAttempts.take(8).forEach {
                                        appendLine("- ${it.studentName} (${it.grade}): ${it.quizTitle} (${it.score}/${it.totalQuestions})")
                                    }
                                }
                                viewModel.generateRoleInsightsWithAi("Teacher Class Digest", summary)
                            },
                            enabled = aiInsights !is AiUiState.Loading && aiInsights !is AiUiState.Streaming,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("teacher_ai_digest_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "Generate Smart Digest", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Analyze", maxLines = 1, softWrap = false)
                        }
                    }

                    when (val st = aiInsights) {
                        AiUiState.Idle -> Text(
                            "Tap Analyze for a Smart performance digest across your attached classes, attendance trends, and next lesson focus.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
            OfficialBrandFooter()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeacherTeachTab(
    viewModel: SchoolViewModel,
    profile: UserProfile
) {
    val quizzes by viewModel.quizzes.collectAsStateWithLifecycle()
    val aiDraft by viewModel.aiNoteDraftState.collectAsStateWithLifecycle()
    val aiQuizGen by viewModel.aiQuizGenState.collectAsStateWithLifecycle()
    val schoolTimetable by viewModel.schoolTimetable.collectAsStateWithLifecycle()
    val schoolConfig by viewModel.schoolConfig.collectAsStateWithLifecycle()
    val directory by viewModel.schoolDirectory.collectAsStateWithLifecycle()
    val keyboardController = LocalSoftwareKeyboardController.current

    val attachedSubjects = remember(profile) { profile.effectiveSubjects() }
    val attachedClasses = remember(profile) { profile.effectiveClasses() }
    val hasAttachments = attachedSubjects.isNotEmpty() && attachedClasses.isNotEmpty()

    var subTab by remember { mutableIntStateOf(0) } // 0 = Smart Notes, 1 = Smart Quizzes, 2 = Homework, 3 = Timetable

    var selectedSubject by remember(attachedSubjects) {
        mutableStateOf(attachedSubjects.firstOrNull() ?: "")
    }
    var selectedGrade by remember(attachedClasses) {
        mutableStateOf(attachedClasses.firstOrNull() ?: "")
    }

    // Note form
    var noteTitle by remember { mutableStateOf("") }
    var noteContent by remember { mutableStateOf("") }

    // Smart Quiz form
    var smartQuizTopic by remember { mutableStateOf("") }
    // Manual Quiz quick form
    var manualQuizTitle by remember { mutableStateOf("") }
    var qText by remember { mutableStateOf("") }
    var optA by remember { mutableStateOf("") }
    var optB by remember { mutableStateOf("") }
    var optC by remember { mutableStateOf("") }
    var optD by remember { mutableStateOf("") }
    var correctLetter by remember { mutableStateOf("A") }
    var draftedQuestions by remember { mutableStateOf<List<CloudQuizQuestion>>(emptyList()) }

    // Homework form
    var hwTitle by remember { mutableStateOf("") }
    var hwDesc by remember { mutableStateOf("") }
    var hwDue by remember { mutableStateOf("Next Friday") }

    val scopedQuizzes = remember(quizzes, attachedSubjects, attachedClasses) {
        quizzes.filter { q ->
            attachedSubjects.any { it.equals(q.subject, ignoreCase = true) } &&
                attachedClasses.any { it.equals(q.grade, ignoreCase = true) }
        }
    }

    LaunchedEffect(aiDraft) {
        when (val st = aiDraft) {
            is AiUiState.Streaming -> noteContent = st.text
            is AiUiState.Success -> noteContent = st.data
            else -> Unit
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        ScrollableTabRow(selectedTabIndex = subTab, edgePadding = 0.dp) {
            Tab(selected = subTab == 0, onClick = { subTab = 0 }, text = { Text("Smart Notes", maxLines = 1, softWrap = false) })
            Tab(selected = subTab == 1, onClick = { subTab = 1 }, text = { Text("Smart Quizzes", maxLines = 1, softWrap = false) })
            Tab(selected = subTab == 2, onClick = { subTab = 2 }, text = { Text("Homework", maxLines = 1, softWrap = false) })
            Tab(
                selected = subTab == 3,
                onClick = { subTab = 3 },
                text = { Text("Timetable", maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("teacher_tab_timetable")
            )
        }
        Spacer(Modifier.height(8.dp))

        if (subTab == 3) {
            SchoolTimetableBoard(
                slots = schoolTimetable,
                availableClasses = schoolConfig.classes,
                availableSubjects = schoolConfig.subjects,
                teachers = directory.filter { it.role.equals("TEACHER", ignoreCase = true) },
                isAdmin = false,
                defaultGrade = attachedClasses.firstOrNull() ?: schoolConfig.classes.getOrElse(3) { "Senior 4" },
                teacherAssignedSubjects = attachedSubjects,
                teacherAssignedClasses = attachedClasses,
                onDraftStandardUgandaCbc = {},
                onSaveSlot = {},
                onDeleteSlot = {},
                onClearClass = {},
                onStatusMessage = { msg -> viewModel.showStatus(msg) }
            )
            return@Column
        }

        if (!hasAttachments) {
            TeacherUnassignedNoticeCard()
            return@Column
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(attachedSubjects) { subj ->
                FilterChip(selected = selectedSubject == subj, onClick = { selectedSubject = subj }, label = { Text(subj, maxLines = 1) })
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(attachedClasses) { cls ->
                FilterChip(selected = selectedGrade == cls, onClick = { selectedGrade = cls }, label = { Text(cls, maxLines = 1) })
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 88.dp)
        ) {
            when (subTab) {
                0 -> {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Publish Class Notes ($selectedGrade $selectedSubject)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = noteTitle,
                                    onValueChange = { noteTitle = it },
                                    label = { Text("Topic / Note Title") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedButton(
                                    onClick = {
                                        keyboardController?.hide()
                                        if (noteTitle.isNotBlank()) {
                                            viewModel.draftLessonNoteWithAi(noteTitle.trim(), selectedSubject, selectedGrade)
                                        } else {
                                            viewModel.showStatus("Enter a topic title first for Smart drafting")
                                        }
                                    },
                                    enabled = aiDraft !is AiUiState.Loading && aiDraft !is AiUiState.Streaming,
                                    modifier = Modifier.fillMaxWidth().testTag("teacher_ai_draft_notes_button")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = "Smart Draft", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        when (aiDraft) {
                                            is AiUiState.Loading, is AiUiState.Streaming -> "Drafting Smart Notes..."
                                            else -> "Smart Draft Notes"
                                        }
                                    )
                                }
                                if (aiDraft is AiUiState.Error) {
                                    Text(
                                        text = (aiDraft as AiUiState.Error).message,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                } else if (aiDraft is AiUiState.Success) {
                                    AiVerifiedSourcesRow(sources = (aiDraft as AiUiState.Success).sources)
                                }
                                OutlinedTextField(
                                    value = noteContent,
                                    onValueChange = { noteContent = it },
                                    label = { Text("Lesson Notes Content") },
                                    minLines = 5,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        if (noteTitle.isNotBlank() && noteContent.isNotBlank()) {
                                            viewModel.addStudyResource(noteTitle, selectedSubject, selectedGrade, noteContent)
                                            noteTitle = ""
                                            noteContent = ""
                                        }
                                    },
                                    enabled = noteTitle.isNotBlank() && noteContent.isNotBlank(),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Publish Notes to Students")
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("1-Tap Smart Quiz Builder", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = smartQuizTopic,
                                    onValueChange = { smartQuizTopic = it },
                                    label = { Text("Quiz Topic") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        keyboardController?.hide()
                                        if (smartQuizTopic.isNotBlank()) {
                                            viewModel.generateAiQuiz(smartQuizTopic.trim(), selectedSubject, selectedGrade, 5)
                                        }
                                    },
                                    enabled = smartQuizTopic.isNotBlank() && aiQuizGen !is AiUiState.Loading,
                                    modifier = Modifier.fillMaxWidth().testTag("teacher_generate_ai_quiz_button")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = "Generate Smart Quiz", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (aiQuizGen is AiUiState.Loading) "BHSS Smart is thinking..." else "Generate 5-Question Quiz")
                                }

                                if (aiQuizGen is AiUiState.Success) {
                                    val (genTitle, genQuestions) = (aiQuizGen as AiUiState.Success<Pair<String, List<CloudQuizQuestion>>>).data
                                    Text("Preview: $genTitle (${genQuestions.size} questions)", fontWeight = FontWeight.SemiBold)
                                    Button(
                                        onClick = {
                                            viewModel.createQuiz(genTitle, selectedSubject, selectedGrade, genQuestions)
                                            viewModel.resetAiQuizGen()
                                            smartQuizTopic = ""
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Publish Smart Quiz to Class")
                                    }
                                } else if (aiQuizGen is AiUiState.Error) {
                                    Text((aiQuizGen as AiUiState.Error).message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Manual Quiz Builder (${draftedQuestions.size} added)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                OutlinedTextField(value = manualQuizTitle, onValueChange = { manualQuizTitle = it }, label = { Text("Quiz Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = qText, onValueChange = { qText = it }, label = { Text("Question") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = optA, onValueChange = { optA = it }, label = { Text("Option A") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = optB, onValueChange = { optB = it }, label = { Text("Option B") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = optC, onValueChange = { optC = it }, label = { Text("Option C") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = optD, onValueChange = { optD = it }, label = { Text("Option D") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(listOf("A", "B", "C", "D")) { letter ->
                                        FilterChip(
                                            selected = correctLetter == letter,
                                            onClick = { correctLetter = letter },
                                            label = { Text("Ans $letter", maxLines = 1, softWrap = false) }
                                        )
                                    }
                                }
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            if (qText.isNotBlank() && optA.isNotBlank() && optB.isNotBlank()) {
                                                draftedQuestions = draftedQuestions + CloudQuizQuestion(
                                                    questionText = qText,
                                                    optionA = optA,
                                                    optionB = optB,
                                                    optionC = optC.ifBlank { "None of the above" },
                                                    optionD = optD.ifBlank { "All of the above" },
                                                    correctAnswer = correctLetter
                                                )
                                                qText = ""; optA = ""; optB = ""; optC = ""; optD = ""
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                                    ) { Text("Add Question", maxLines = 1, softWrap = false) }
                                    Button(
                                        onClick = {
                                            if (manualQuizTitle.isNotBlank() && draftedQuestions.isNotEmpty()) {
                                                viewModel.createQuiz(manualQuizTitle, selectedSubject, selectedGrade, draftedQuestions)
                                                manualQuizTitle = ""; draftedQuestions = emptyList()
                                            }
                                        },
                                        enabled = manualQuizTitle.isNotBlank() && draftedQuestions.isNotEmpty(),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                                    ) { Text("Publish Quiz", maxLines = 1, softWrap = false) }
                                }
                            }
                        }
                    }

                    items(scopedQuizzes, key = { it.id }) { q ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(q.title, fontWeight = FontWeight.Bold)
                                    Text("${q.subject} • ${q.grade} • ${q.questionCount} Qs", style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = { viewModel.deleteQuiz(q.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Quiz", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                else -> {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Assign Class Homework ($selectedGrade $selectedSubject)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                OutlinedTextField(value = hwTitle, onValueChange = { hwTitle = it }, label = { Text("Homework Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = hwDesc, onValueChange = { hwDesc = it }, label = { Text("Instructions") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = hwDue, onValueChange = { hwDue = it }, label = { Text("Due Date") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Button(
                                    onClick = {
                                        if (hwTitle.isNotBlank() && hwDesc.isNotBlank()) {
                                            viewModel.postHomework(hwTitle, selectedSubject, selectedGrade, hwDesc, hwDue)
                                            hwTitle = ""; hwDesc = ""
                                        }
                                    },
                                    enabled = hwTitle.isNotBlank() && hwDesc.isNotBlank(),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Post Homework & Auto-Notify Parents")
                                }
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
private fun TeacherAttendanceAndAlertsTab(
    viewModel: SchoolViewModel,
    profile: UserProfile
) {
    val directory by viewModel.schoolDirectory.collectAsStateWithLifecycle()
    val attendance by viewModel.attendanceRecords.collectAsStateWithLifecycle()

    val attachedClasses = remember(profile) { profile.effectiveClasses() }
    val todayStr = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()) }
    var dateInput by remember { mutableStateOf(todayStr) }
    var selectedGrade by remember(attachedClasses) { mutableStateOf(attachedClasses.firstOrNull() ?: "") }
    var customStudentName by remember { mutableStateOf("") }

    var alertStudent by remember { mutableStateOf("") }
    var alertType by remember { mutableStateOf("ACADEMIC") }
    var alertMsg by remember { mutableStateOf("") }

    val learners = remember(directory, attachedClasses) {
        directory.filter { entry ->
            entry.role == "LEARNER" &&
                attachedClasses.any { it.equals(entry.grade, ignoreCase = true) }
        }
    }

    if (attachedClasses.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            TeacherUnassignedNoticeCard()
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Mark Student Roll Call (Attached Classes)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = dateInput, onValueChange = { dateInput = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(attachedClasses) { cls ->
                            FilterChip(selected = selectedGrade == cls, onClick = { selectedGrade = cls }, label = { Text(cls, maxLines = 1) })
                        }
                    }
                    OutlinedTextField(
                        value = customStudentName,
                        onValueChange = { customStudentName = it },
                        label = { Text("Mark Student in $selectedGrade by Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Present", "Late", "Absent").forEach { status ->
                            Button(
                                onClick = {
                                    if (customStudentName.isNotBlank() && selectedGrade.isNotBlank()) {
                                        viewModel.markAttendance(customStudentName.trim(), selectedGrade, dateInput, status)
                                        customStudentName = ""
                                    }
                                },
                                enabled = customStudentName.isNotBlank() && selectedGrade.isNotBlank(),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f).testTag("mark_custom_${status.lowercase()}")
                            ) {
                                Text(status, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }

        if (learners.isNotEmpty()) {
            item {
                Text("Students in Your Attached Classes (${learners.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            items(learners, key = { it.userId }) { student ->
                val latest = attendance.firstOrNull { it.studentName == student.displayName && it.date == dateInput }?.status
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(student.displayName, fontWeight = FontWeight.Bold)
                            Text("${student.grade} • ${latest ?: "Unmarked"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Present", "Late", "Absent").forEach { st ->
                                FilterChip(
                                    selected = latest == st,
                                    onClick = { viewModel.markAttendance(student.displayName, student.grade, dateInput, st) },
                                    label = { Text(st, maxLines = 1, softWrap = false) },
                                    modifier = Modifier.testTag("att_chip_${student.userId}_${st.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Dispatch Parent Alert ($selectedGrade)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = alertStudent, onValueChange = { alertStudent = it }, label = { Text("Student Name or 'All $selectedGrade Parents'") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("ACADEMIC", "ATTENDANCE", "CONDUCT")) { t ->
                            FilterChip(selected = alertType == t, onClick = { alertType = t }, label = { Text(t, maxLines = 1, softWrap = false) })
                        }
                    }
                    OutlinedTextField(value = alertMsg, onValueChange = { alertMsg = it }, label = { Text("Alert Message") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            if (alertStudent.isNotBlank() && alertMsg.isNotBlank()) {
                                viewModel.sendParentAlert(alertStudent, selectedGrade, alertType, alertMsg)
                                alertStudent = ""; alertMsg = ""
                            }
                        },
                        enabled = alertStudent.isNotBlank() && alertMsg.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Broadcast Parent Alert")
                    }
                }
            }
        }
    }
}

@Composable
fun DirectMessagingPanel(
    viewModel: SchoolViewModel,
    profile: UserProfile
) {
    val directory by viewModel.schoolDirectory.collectAsStateWithLifecycle()
    val messages by viewModel.directMessages.collectAsStateWithLifecycle()

    val targets = remember(directory, profile.role) {
        directory.filter { entry ->
            entry.userId != profile.userId && when (profile.role) {
                "PARENT" -> entry.role == "TEACHER" || entry.role == "ADMIN"
                "TEACHER", "ADMIN" -> entry.role == "PARENT" || entry.role == "TEACHER" || entry.role == "ADMIN"
                else -> entry.role == "TEACHER"
            }
        }
    }

    var selectedRecipientUid by remember(targets) {
        mutableStateOf(targets.firstOrNull()?.userId ?: "")
    }
    val selectedRecipient = targets.firstOrNull { it.userId == selectedRecipientUid }
    var msgText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Real-Time Direct Messaging", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
        if (targets.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Default.MarkChatRead,
                title = "No Contacts Online Yet",
                subtitle = "Once Teachers, Parents, or Admins sign in with Google, they will appear here for real-time messaging."
            )
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(targets, key = { it.userId }) { person ->
                    val personOnline = person.isCurrentlyOnline()
                    FilterChip(
                        selected = person.userId == selectedRecipientUid,
                        onClick = { selectedRecipientUid = person.userId },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (personOnline) Color(0xFF16A34A) else Color(0xFF94A3B8))
                            )
                        },
                        label = { Text("${person.displayName.substringBefore(" ")} (${person.role.take(1)})", maxLines = 1, softWrap = false) }
                    )
                }
            }

            val convo = messages.filter {
                (it.senderUid == profile.userId && it.receiverUid == selectedRecipientUid) ||
                    (it.senderUid == selectedRecipientUid && it.receiverUid == profile.userId)
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (convo.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Chat,
                            title = "Start Conversation with ${selectedRecipient?.displayName ?: "Contact"}",
                            subtitle = "Messages sync securely between your devices in real time."
                        )
                    }
                }
                items(convo, key = { it.id }) { dm ->
                    val mine = dm.senderUid == profile.userId
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(dm.senderName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(dm.text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 78.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = msgText,
                    onValueChange = { msgText = it },
                    label = { Text("Message ${selectedRecipient?.displayName ?: ""}") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        val rec = selectedRecipient
                        if (rec != null && msgText.isNotBlank()) {
                            viewModel.sendDirectMessage(rec.userId, rec.displayName, msgText)
                            msgText = ""
                        }
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send Direct Message")
                }
            }
        }
    }
}
