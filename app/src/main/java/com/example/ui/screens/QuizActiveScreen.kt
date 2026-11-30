package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.viewmodel.SchoolViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizActiveScreen(viewModel: SchoolViewModel) {
    val quiz by viewModel.activeQuiz.collectAsStateWithLifecycle()
    val questions by viewModel.activeQuizQuestions.collectAsStateWithLifecycle()
    val answers by viewModel.quizAnswers.collectAsStateWithLifecycle()
    val result by viewModel.quizResult.collectAsStateWithLifecycle()
    val loading by viewModel.isQuizLoading.collectAsStateWithLifecycle()

    BackHandler {
        viewModel.closeQuiz()
    }

    val currentQuiz = quiz ?: return

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(currentQuiz.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${currentQuiz.subject} • ${currentQuiz.grade}", style = MaterialTheme.typography.bodySmall)
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.closeQuiz() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("quiz_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Exit Quiz")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .widthIn(max = 680.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (loading) {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (questions.isEmpty()) {
                EmptyStateCard(
                    title = "No Questions Yet",
                    subtitle = "This assessment has no questions uploaded yet."
                )
            } else {
                result?.let { (score, total) ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.EmojiEvents,
                                contentDescription = "Score",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Quiz Complete: $score / $total",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold
                            )
                            val pct = if (total > 0) (score * 100 / total) else 0
                            Text("Accuracy: $pct% • Saved to your school record")
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = { viewModel.closeQuiz() }) {
                                Text("Back to Studies")
                            }
                        }
                    }
                }

                questions.forEachIndexed { idx, q ->
                    val chosen = answers[idx]
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "Question ${idx + 1} of ${questions.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(q.questionText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(12.dp))

                            listOf(
                                "A" to q.optionA,
                                "B" to q.optionB,
                                "C" to q.optionC,
                                "D" to q.optionD
                            ).forEach { (letter, optText) ->
                                val isSelected = chosen == letter
                                val isRevealed = result != null
                                val isCorrect = q.correctAnswer == letter

                                val containerColor = when {
                                    isRevealed && isCorrect -> MaterialTheme.colorScheme.primaryContainer
                                    isRevealed && isSelected && !isCorrect -> MaterialTheme.colorScheme.errorContainer
                                    isSelected -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }

                                Surface(
                                    color = containerColor,
                                    shape = MaterialTheme.shapes.small,
                                    border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .minimumInteractiveComponentSize()
                                        .clickable(enabled = result == null) {
                                            viewModel.selectQuizAnswer(idx, letter)
                                        }
                                        .testTag("quiz_q${idx}_opt_$letter")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "$letter.",
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.width(28.dp)
                                        )
                                        Text(optText, modifier = Modifier.weight(1f))
                                        if (isRevealed && isCorrect) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = "Correct", tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (result == null) {
                    Button(
                        onClick = { viewModel.submitActiveQuiz() },
                        enabled = answers.size == questions.size,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("submit_quiz_button")
                    ) {
                        Text(
                            text = if (answers.size == questions.size) {
                                "Submit Quiz & Earn Points"
                            } else {
                                "Answer All Questions (${answers.size}/${questions.size})"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
