package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.UserProfile
import com.example.data.model.effectiveClasses
import com.example.data.model.effectiveSubjects
import com.example.data.repository.AiUiState
import com.example.ui.viewmodel.SchoolViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiAssistantSheet(
    viewModel: SchoolViewModel,
    profile: UserProfile,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val schoolConfig by viewModel.schoolConfig.collectAsStateWithLifecycle()
    val aiTutorState by viewModel.aiTutorState.collectAsStateWithLifecycle()
    val chatHistory by viewModel.aiChatHistory.collectAsStateWithLifecycle()
    val aiQuizGenState by viewModel.aiQuizGenState.collectAsStateWithLifecycle()
    val questionsUsedToday by viewModel.geminiQuestionsUsedToday.collectAsStateWithLifecycle()

    val availableSubjects = remember(profile, schoolConfig.subjects) {
        if (profile.role == "TEACHER") {
            profile.effectiveSubjects().ifEmpty { listOf("No Subject Attached") }
        } else {
            schoolConfig.subjects
        }
    }
    val availableClasses = remember(profile, schoolConfig.classes) {
        if (profile.role == "TEACHER") {
            profile.effectiveClasses().ifEmpty { listOf("No Class Attached") }
        } else {
            schoolConfig.classes
        }
    }

    val keyboardController = LocalSoftwareKeyboardController.current
    val scrollState = rememberScrollState()

    var modeTab by remember { mutableIntStateOf(0) } // 0 = Smart Study, 1 = Smart Quiz
    var selectedSubject by remember(availableSubjects) {
        mutableStateOf(
            profile.assignedSubject.takeIf { it in availableSubjects }
                ?: availableSubjects.firstOrNull()
                ?: "Physics"
        )
    }
    var selectedGrade by remember(availableClasses) {
        mutableStateOf(
            profile.grade.takeIf { it in availableClasses }
                ?: availableClasses.firstOrNull()
                ?: "Senior 4"
        )
    }
    var promptText by remember { mutableStateOf("") }
    var lastFailedPrompt by remember { mutableStateOf<String?>(null) }
    var quizTopic by remember { mutableStateOf("") }

    fun submitQuestion(rawQuestion: String) {
        val effectivePrompt = rawQuestion.trim()
        if (effectivePrompt.isBlank()) return
        keyboardController?.hide()
        lastFailedPrompt = effectivePrompt
        promptText = ""
        viewModel.askAiTutor(effectivePrompt, selectedSubject, selectedGrade)
    }

    LaunchedEffect(Unit) {
        viewModel.warmUpAi()
    }

    LaunchedEffect(chatHistory.size) {
        if (modeTab == 0 && chatHistory.isNotEmpty()) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    val streamingLen = (aiTutorState as? AiUiState.Streaming)?.text?.length ?: 0
    LaunchedEffect(aiTutorState::class, streamingLen) {
        if (modeTab == 0 && aiTutorState !is AiUiState.Idle) {
            scrollState.scrollTo(scrollState.maxValue)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Illustrated Banner
            Card(shape = MaterialTheme.shapes.large) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(108.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_ai_tutor_banner),
                        contentDescription = "BHSS Smart Study Assistant",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xDD0F2157), Color(0x880F2157))
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "BHSS Smart",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                "Ask any CBC text question or build a Smart practice quiz.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFE2E8F0)
                            )
                        }
                        if (chatHistory.isNotEmpty() && modeTab == 0) {
                            IconButton(
                                onClick = { viewModel.clearAiChat() },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("ai_clear_chat_button")
                            ) {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = "New Conversation",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Automatic Signed-In Session Status & Optional Gemini Web Shortcut
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Questions used today: $questionsUsedToday",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        val accountLabel = profile.email.ifBlank { profile.displayName }
                        Text(
                            text = "Auto-connected ($accountLabel) • Text questions only.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        onClick = { openExternalUrlSafe(context, "https://gemini.google.com/") },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("ai_open_gemini_web_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInNew,
                            contentDescription = "Open Gemini Web",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Gemini Web", maxLines = 1, softWrap = false)
                    }
                }
            }

            TabRow(selectedTabIndex = modeTab) {
                Tab(
                    selected = modeTab == 0,
                    onClick = { modeTab = 0 },
                    text = { Text("Smart Study") }
                )
                Tab(
                    selected = modeTab == 1,
                    onClick = { modeTab = 1 },
                    text = { Text("Smart Quiz") }
                )
            }

            // Scrollable Subjects Selector (Scoped for Teachers)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(availableSubjects) { subj ->
                    FilterChip(
                        selected = selectedSubject == subj,
                        onClick = { selectedSubject = subj },
                        label = { Text(subj, maxLines = 1) }
                    )
                }
            }

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(availableClasses) { cls ->
                    FilterChip(
                        selected = selectedGrade == cls,
                        onClick = { selectedGrade = cls },
                        label = { Text(cls, maxLines = 1) }
                    )
                }
            }

            if (modeTab == 0) {
                // Quick Starter Prompts for Instant Engagement
                if (chatHistory.isEmpty() && aiTutorState is AiUiState.Idle) {
                    Text(
                        "Quick CBC Starters for $selectedSubject:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val starters = listOf(
                            "Summarize key $selectedGrade $selectedSubject topics",
                            "Give me a real-life Nakaseke example in $selectedSubject",
                            "Ask me 3 short revision questions in $selectedSubject"
                        )
                        items(starters) { starter ->
                            AssistChip(
                                onClick = { submitQuestion(starter) },
                                label = { Text(starter, maxLines = 1) },
                                leadingIcon = {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                                }
                            )
                        }
                    }
                }

                // Multi-turn Conversation Transcript
                if (chatHistory.isNotEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        chatHistory.forEach { msg ->
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (msg.isUser) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    }
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = if (msg.isUser) {
                                            "You (${msg.subject})"
                                        } else {
                                            "BHSS Smart (${msg.subject})"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (msg.isUser) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        }
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (msg.isUser) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        }
                                    )
                                    if (!msg.isUser) {
                                        AiVerifiedSourcesRow(sources = msg.sources)
                                    }
                                }
                            }
                        }
                    }
                }

                // Live Loading / Streaming / Error Status for Current Turn
                when (val st = aiTutorState) {
                    AiUiState.Idle, is AiUiState.Success -> Unit
                    AiUiState.Loading -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_thinking_indicator")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(12.dp))
                                Text("BHSS Smart is thinking...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    is AiUiState.Streaming -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    "BHSS Smart (Typing...)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = st.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    is AiUiState.Error -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_error_banner")
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = st.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    lastFailedPrompt?.let { retryText ->
                                        Button(
                                            onClick = { submitQuestion(retryText) },
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                        ) {
                                            Text("Retry Question", maxLines = 1, softWrap = false)
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { openExternalUrlSafe(context, "https://gemini.google.com/") },
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Text("Open gemini.google.com", maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    label = { Text("Ask a text question in $selectedSubject") },
                    placeholder = { Text("Type your study question here (text questions only)...") },
                    supportingText = { Text("Text questions only. Answers flow automatically for your signed-in account.") },
                    minLines = 2,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submitQuestion(promptText) }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_tutor_prompt_input")
                )

                Button(
                    onClick = { submitQuestion(promptText) },
                    enabled = aiTutorState !is AiUiState.Loading &&
                        aiTutorState !is AiUiState.Streaming &&
                        promptText.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("ai_send_prompt_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send Question")
                    Spacer(Modifier.width(8.dp))
                    Text("Ask BHSS Smart", fontWeight = FontWeight.Bold)
                }
            } else {
                Text(
                    text = "Text questions only.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = quizTopic,
                    onValueChange = { quizTopic = it },
                    label = { Text("Topic for Smart Practice Quiz") },
                    placeholder = { Text("e.g. Crop Rotation / Colour Wheel / Logic Gates") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_quiz_topic_input")
                )

                Button(
                    onClick = {
                        if (quizTopic.isNotBlank()) {
                            keyboardController?.hide()
                            viewModel.generateAiQuiz(quizTopic.trim(), selectedSubject, selectedGrade, questionCount = 5)
                        }
                    },
                    enabled = quizTopic.isNotBlank() && aiQuizGenState !is AiUiState.Loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("generate_ai_practice_quiz_button")
                ) {
                    Icon(Icons.Default.Quiz, contentDescription = "Generate Practice Quiz")
                    Spacer(Modifier.width(8.dp))
                    Text("Generate 5-Question Smart Quiz")
                }

                when (val qst = aiQuizGenState) {
                    AiUiState.Idle -> Unit
                    AiUiState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("BHSS Smart is thinking...")
                        }
                    }
                    is AiUiState.Success -> {
                        val (title, questions) = qst.data
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${questions.size} questions ready for $selectedGrade $selectedSubject")
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = {
                                        viewModel.startLocalAiPracticeQuiz(title, selectedSubject, selectedGrade, questions)
                                        viewModel.resetAiQuizGen()
                                        onDismiss()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Start Practice Quiz Now")
                                }
                            }
                        }
                    }
                    is AiUiState.Error -> {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = qst.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (quizTopic.isNotBlank()) {
                                    Button(onClick = {
                                        viewModel.generateAiQuiz(quizTopic.trim(), selectedSubject, selectedGrade, questionCount = 5)
                                    }) {
                                        Text("Retry Quiz")
                                    }
                                }
                            }
                        }
                    }
                    is AiUiState.Streaming -> Unit
                }
            }
        }
    }
}
