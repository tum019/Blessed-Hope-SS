package com.example.data.repository

import android.util.Log
import com.example.data.model.CloudQuizQuestion
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.IOException

data class AiSourceLink(
    val title: String,
    val url: String
)

data class AiStreamEvent(
    val textDelta: String = "",
    val sources: List<AiSourceLink> = emptyList()
)

sealed interface AiUiState<out T> {
    data object Idle : AiUiState<Nothing>
    data object Loading : AiUiState<Nothing>
    data class Streaming(val text: String) : AiUiState<Nothing>
    data class Success<T>(
        val data: T,
        val sources: List<AiSourceLink> = emptyList()
    ) : AiUiState<T>
    data class Error(val message: String) : AiUiState<Nothing>
}

interface GeminiBackend {
    suspend fun warmUp() {}

    fun streamChat(
        modelName: String,
        systemPrompt: String,
        historyTurns: List<Pair<String, String>>,
        userMessage: String
    ): Flow<String>

    fun streamChatWithSources(
        modelName: String,
        systemPrompt: String,
        historyTurns: List<Pair<String, String>>,
        userMessage: String
    ): Flow<AiStreamEvent> = streamChat(modelName, systemPrompt, historyTurns, userMessage)
        .map { AiStreamEvent(textDelta = it) }

    fun streamText(
        modelName: String,
        systemPrompt: String,
        userPrompt: String
    ): Flow<String> = flow {
        emit(generateText(modelName, systemPrompt, userPrompt))
    }

    fun streamTextWithSources(
        modelName: String,
        systemPrompt: String,
        userPrompt: String
    ): Flow<AiStreamEvent> = streamText(modelName, systemPrompt, userPrompt)
        .map { AiStreamEvent(textDelta = it) }

    suspend fun generateText(
        modelName: String,
        systemPrompt: String,
        userPrompt: String
    ): String

    suspend fun generateStructuredQuizJson(
        modelName: String,
        systemPrompt: String,
        userPrompt: String
    ): String
}

class FirebaseAiBackend : GeminiBackend {

    private val chatPrimaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiRepository.PRIMARY_MODEL,
            generationConfig = generationConfig {
                temperature = 0.15f
                maxOutputTokens = 1000
            },
            tools = listOf(Tool.googleSearch()),
            systemInstruction = content {
                text(AiRepository.STUDY_SYSTEM_INSTRUCTION)
            }
        )
    }

    private val chatFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiRepository.FALLBACK_MODEL,
            generationConfig = generationConfig {
                temperature = 0.15f
                maxOutputTokens = 1000
            },
            tools = listOf(Tool.googleSearch()),
            systemInstruction = content {
                text(AiRepository.STUDY_SYSTEM_INSTRUCTION)
            }
        )
    }

    private val chatUngroundedFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiRepository.FALLBACK_MODEL,
            generationConfig = generationConfig {
                temperature = 0.15f
                maxOutputTokens = 1000
            },
            systemInstruction = content {
                text(AiRepository.STUDY_SYSTEM_INSTRUCTION)
            }
        )
    }

    private val oneShotPrimaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiRepository.PRIMARY_MODEL,
            generationConfig = generationConfig {
                temperature = 0.15f
                maxOutputTokens = 1000
            },
            tools = listOf(Tool.googleSearch()),
            systemInstruction = content {
                text(AiRepository.ONE_SHOT_SYSTEM_INSTRUCTION)
            }
        )
    }

    private val oneShotFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiRepository.FALLBACK_MODEL,
            generationConfig = generationConfig {
                temperature = 0.15f
                maxOutputTokens = 1000
            },
            tools = listOf(Tool.googleSearch()),
            systemInstruction = content {
                text(AiRepository.ONE_SHOT_SYSTEM_INSTRUCTION)
            }
        )
    }

    private val oneShotUngroundedFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiRepository.FALLBACK_MODEL,
            generationConfig = generationConfig {
                temperature = 0.15f
                maxOutputTokens = 1000
            },
            systemInstruction = content {
                text(AiRepository.ONE_SHOT_SYSTEM_INSTRUCTION)
            }
        )
    }

    private val quizPrimaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiRepository.PRIMARY_MODEL,
            generationConfig = generationConfig {
                temperature = 0.15f
                maxOutputTokens = 1200
                responseMimeType = "application/json"
                responseSchema = QUIZ_RESPONSE_SCHEMA
            },
            systemInstruction = content {
                text(
                    "You are BHSS Smart, generating strictly accurate Ugandan NCDC Competency-Based Curriculum (CBC) & UNEB secondary school multiple-choice quizzes. " +
                        "Verify every scientific constant, historical fact, formula, and distractor carefully. Return valid JSON only."
                )
            }
        )
    }

    private val quizFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiRepository.FALLBACK_MODEL,
            generationConfig = generationConfig {
                temperature = 0.15f
                maxOutputTokens = 1200
                responseMimeType = "application/json"
                responseSchema = QUIZ_RESPONSE_SCHEMA
            },
            systemInstruction = content {
                text(
                    "You are BHSS Smart, generating strictly accurate Ugandan NCDC Competency-Based Curriculum (CBC) & UNEB secondary school multiple-choice quizzes. " +
                        "Verify every scientific constant, historical fact, formula, and distractor carefully. Return valid JSON only."
                )
            }
        )
    }

    override suspend fun warmUp() {
        withContext(Dispatchers.IO) {
            runCatching {
                chatPrimaryModel
                oneShotPrimaryModel
                quizPrimaryModel
                FirebaseAppCheck.getInstance().getAppCheckToken(false).await()
            }
        }
    }

    override fun streamChat(
        modelName: String,
        systemPrompt: String,
        historyTurns: List<Pair<String, String>>,
        userMessage: String
    ): Flow<String> = streamChatWithSources(modelName, systemPrompt, historyTurns, userMessage)
        .map { it.textDelta }

    override fun streamChatWithSources(
        modelName: String,
        systemPrompt: String,
        historyTurns: List<Pair<String, String>>,
        userMessage: String
    ): Flow<AiStreamEvent> = flow {
        val model = if (modelName == AiRepository.FALLBACK_MODEL) chatFallbackModel else chatPrimaryModel
        val history = buildList {
            historyTurns.forEach { (userTurn, modelTurn) ->
                add(content("user") { text(userTurn.take(400)) })
                add(content("model") { text(modelTurn.take(550)) })
            }
        }
        try {
            val chat = model.startChat(history = history)
            chat.sendMessageStream(userMessage).collect { chunk ->
                val piece = chunk.text.orEmpty()
                val sources = extractGroundingSources(chunk)
                if (piece.isNotEmpty() || sources.isNotEmpty()) {
                    emit(AiStreamEvent(textDelta = piece, sources = sources))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isSearchToolUnsupported(e)) {
                val fallbackChat = chatUngroundedFallbackModel.startChat(history = history)
                fallbackChat.sendMessageStream(userMessage).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        emit(AiStreamEvent(textDelta = piece))
                    }
                }
            } else {
                throw e
            }
        }
    }.flowOn(Dispatchers.IO)

    override fun streamText(
        modelName: String,
        systemPrompt: String,
        userPrompt: String
    ): Flow<String> = streamTextWithSources(modelName, systemPrompt, userPrompt)
        .map { it.textDelta }

    override fun streamTextWithSources(
        modelName: String,
        systemPrompt: String,
        userPrompt: String
    ): Flow<AiStreamEvent> = flow {
        val model = if (modelName == AiRepository.FALLBACK_MODEL) oneShotFallbackModel else oneShotPrimaryModel
        try {
            model.generateContentStream(userPrompt).collect { chunk ->
                val piece = chunk.text.orEmpty()
                val sources = extractGroundingSources(chunk)
                if (piece.isNotEmpty() || sources.isNotEmpty()) {
                    emit(AiStreamEvent(textDelta = piece, sources = sources))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isSearchToolUnsupported(e)) {
                oneShotUngroundedFallbackModel.generateContentStream(userPrompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        emit(AiStreamEvent(textDelta = piece))
                    }
                }
            } else {
                throw e
            }
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun generateText(
        modelName: String,
        systemPrompt: String,
        userPrompt: String
    ): String = withContext(Dispatchers.IO) {
        val model = if (modelName == AiRepository.FALLBACK_MODEL) oneShotFallbackModel else oneShotPrimaryModel
        try {
            model.generateContent(userPrompt).text.orEmpty().trim()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isSearchToolUnsupported(e)) {
                oneShotUngroundedFallbackModel.generateContent(userPrompt).text.orEmpty().trim()
            } else {
                throw e
            }
        }
    }

    override suspend fun generateStructuredQuizJson(
        modelName: String,
        systemPrompt: String,
        userPrompt: String
    ): String = withContext(Dispatchers.IO) {
        val model = if (modelName == AiRepository.FALLBACK_MODEL) quizFallbackModel else quizPrimaryModel
        model.generateContent(userPrompt).text.orEmpty().trim()
    }

    private fun extractGroundingSources(response: GenerateContentResponse): List<AiSourceLink> {
        val chunks = response.candidates.firstOrNull()
            ?.groundingMetadata
            ?.groundingChunks
            .orEmpty()
        val seenUrls = linkedSetOf<String>()
        val result = mutableListOf<AiSourceLink>()
        chunks.forEach { chunk ->
            val web = chunk.web ?: return@forEach
            val rawUri = web.uri?.trim().orEmpty()
            if (rawUri.startsWith("http://", ignoreCase = true) || rawUri.startsWith("https://", ignoreCase = true)) {
                if (seenUrls.add(rawUri)) {
                    val label = web.title?.trim()?.takeIf { it.isNotBlank() }
                        ?: web.domain?.trim()?.takeIf { it.isNotBlank() }
                        ?: rawUri.removePrefix("https://").removePrefix("http://").substringBefore("/")
                    result.add(AiSourceLink(title = label.take(64), url = rawUri))
                }
            }
        }
        return result
    }

    private fun isSearchToolUnsupported(e: Exception): Boolean {
        val msg = (e.message ?: e.localizedMessage ?: "").uppercase()
        return msg.contains("GOOGLE_SEARCH") ||
            msg.contains("SEARCH_GROUNDING") ||
            (msg.contains("TOOL") && (msg.contains("UNSUPPORTED") || msg.contains("INVALID_ARGUMENT")))
    }

    private companion object {
        val QUIZ_RESPONSE_SCHEMA = Schema.obj(
            properties = mapOf(
                "quizTitle" to Schema.string(description = "Concise quiz title"),
                "questions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "questionText" to Schema.string(description = "Multiple-choice question text"),
                            "optionA" to Schema.string(description = "Choice A"),
                            "optionB" to Schema.string(description = "Choice B"),
                            "optionC" to Schema.string(description = "Choice C"),
                            "optionD" to Schema.string(description = "Choice D"),
                            "correctAnswer" to Schema.enumeration(
                                values = listOf("A", "B", "C", "D"),
                                description = "Exact correct option letter"
                            )
                        )
                    ),
                    description = "List of multiple-choice questions"
                )
            )
        )
    }
}

class AiRepository(
    private val usageStore: AiUsageStore = InMemoryAiUsageStore(),
    private val backend: GeminiBackend = FirebaseAiBackend(),
    private val retryDelayMs: Long = 200L
) {

    suspend fun warmUp() {
        runCatching { backend.warmUp() }
    }

    fun streamStudyAssistant(
        uid: String,
        prompt: String,
        subject: String,
        grade: String,
        roleLabel: String,
        conversationHistory: List<Pair<String, String>> = emptyList()
    ): Flow<AiUiState<String>> {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return flow {
                emit(AiUiState.Loading)
                emit(AiUiState.Error("Please enter a question first."))
            }
        }

        val cappedHistory = conversationHistory.takeLast(MAX_HISTORY_TURNS)
        val contextualQuestion = "[Role=$roleLabel | Subject=$subject | Class=$grade | Curriculum=Uganda NCDC CBC / UNEB]\n$cleanPrompt"

        return executeStreamingWithFallback(uid) { modelName ->
            backend.streamChatWithSources(
                modelName = modelName,
                systemPrompt = STUDY_SYSTEM_INSTRUCTION,
                historyTurns = cappedHistory,
                userMessage = contextualQuestion
            )
        }
    }

    fun streamOneShotText(uid: String, prompt: String): Flow<AiUiState<String>> {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return flow {
                emit(AiUiState.Loading)
                emit(AiUiState.Error("Please enter a prompt first."))
            }
        }

        return executeStreamingWithFallback(uid) { modelName ->
            backend.streamTextWithSources(
                modelName = modelName,
                systemPrompt = ONE_SHOT_SYSTEM_INSTRUCTION,
                userPrompt = cleanPrompt
            )
        }
    }

    suspend fun generateStructuredQuiz(
        uid: String,
        topic: String,
        subject: String,
        grade: String,
        questionCount: Int = 5
    ): Result<Pair<String, List<CloudQuizQuestion>>> {
        val cleanTopic = topic.trim()
        if (cleanTopic.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter a quiz topic first."))
        }
        val prompt = "Generate $questionCount factually verified Ugandan NCDC CBC / UNEB multiple-choice questions for $grade $subject on '$cleanTopic'. " +
            "Double-check every formula, date, biological/chemical/physical law, and historical name. " +
            "Each question needs 4 distinct options (A-D) and 1 unambiguous correctAnswer (A, B, C, or D)."

        val rawRes = executeWithFallbackRetry(uid) { modelName ->
            backend.generateStructuredQuizJson(
                modelName = modelName,
                systemPrompt = "You are BHSS Smart, generating strictly accurate Ugandan CBC secondary school multiple-choice quizzes. Return valid JSON only.",
                userPrompt = prompt
            )
        }

        return rawRes.mapCatching { rawText ->
            val sanitized = stripCodeFences(rawText)
            val json = JSONObject(sanitized)
            val title = json.optString("quizTitle", "$grade $subject: $cleanTopic")
                .ifBlank { "$grade $subject: $cleanTopic" }
            val arr = json.getJSONArray("questions")
            val parsed = (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                CloudQuizQuestion(
                    questionText = obj.getString("questionText"),
                    optionA = obj.getString("optionA"),
                    optionB = obj.getString("optionB"),
                    optionC = obj.getString("optionC"),
                    optionD = obj.getString("optionD"),
                    correctAnswer = obj.getString("correctAnswer").uppercase().take(1)
                        .let { if (it in listOf("A", "B", "C", "D")) it else "A" }
                )
            }
            if (parsed.isEmpty()) {
                throw IllegalStateException("BHSS Smart could not build quiz questions for that topic. Please try a clearer topic.")
            }
            usageStore.incrementQuestionsUsedToday(uid)
            title to parsed
        }
    }

    suspend fun generateOneShotText(uid: String, prompt: String): Result<String> {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter a prompt first."))
        }
        val res = executeWithFallbackRetry(uid) { modelName ->
            backend.generateText(
                modelName = modelName,
                systemPrompt = ONE_SHOT_SYSTEM_INSTRUCTION,
                userPrompt = cleanPrompt
            )
        }
        return res.onSuccess {
            usageStore.incrementQuestionsUsedToday(uid)
        }
    }

    private fun executeStreamingWithFallback(
        uid: String,
        streamFactory: (modelName: String) -> Flow<AiStreamEvent>
    ): Flow<AiUiState<String>> = flow {
        emit(AiUiState.Loading)
        var activeModel = PRIMARY_MODEL
        var retriedWithFallback = false

        while (true) {
            val accumulated = StringBuilder()
            val collectedSources = linkedMapOf<String, AiSourceLink>()
            try {
                withTimeout(TIMEOUT_MS) {
                    streamFactory(activeModel).collect { event ->
                        if (event.sources.isNotEmpty()) {
                            event.sources.forEach { src ->
                                collectedSources.putIfAbsent(src.url, src)
                            }
                        }
                        if (event.textDelta.isNotEmpty()) {
                            accumulated.append(event.textDelta)
                            val snapshot = accumulated.toString()
                            if (snapshot.isNotBlank()) {
                                emit(AiUiState.Streaming(snapshot))
                            }
                        }
                    }
                }

                val finalReply = accumulated.toString().trim()
                if (finalReply.isBlank()) {
                    emit(AiUiState.Error("BHSS Smart returned an empty reply. Please rephrase and tap Retry."))
                } else {
                    usageStore.incrementQuestionsUsedToday(uid)
                    emit(AiUiState.Success(finalReply, sources = collectedSources.values.toList()))
                }
                return@flow
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI stream timed out for uid=$uid", e)
                emit(AiUiState.Error("BHSS Smart took too long to reply. Please check your internet connection and tap Retry."))
                return@flow
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!retriedWithFallback && accumulated.isEmpty() && isRetryableModelOrQuotaError(e)) {
                    retriedWithFallback = true
                    activeModel = FALLBACK_MODEL
                    if (retryDelayMs > 0L && !isInstantModelNotFoundError(e)) {
                        delay(retryDelayMs)
                    }
                    continue
                }
                Log.e(TAG, "AI stream failed for uid=$uid", e)
                emit(AiUiState.Error(mapFriendlyAiError(e)))
                return@flow
            }
        }
    }

    private suspend fun executeWithFallbackRetry(
        uid: String,
        block: suspend (modelName: String) -> String
    ): Result<String> {
        var activeModel = PRIMARY_MODEL
        var retried = false
        while (true) {
            try {
                val raw = withTimeout(TIMEOUT_MS) {
                    block(activeModel)
                }.trim()
                if (raw.isBlank()) {
                    return Result.failure(IllegalStateException("BHSS Smart returned an empty response. Please try again."))
                }
                return Result.success(raw)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI request timed out for uid=$uid", e)
                return Result.failure(IllegalStateException("BHSS Smart timed out. Please check your connection and try again."))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!retried && isRetryableModelOrQuotaError(e)) {
                    retried = true
                    activeModel = FALLBACK_MODEL
                    if (retryDelayMs > 0L && !isInstantModelNotFoundError(e)) {
                        delay(retryDelayMs)
                    }
                    continue
                }
                Log.e(TAG, "AI request failed for uid=$uid", e)
                return Result.failure(IllegalStateException(mapFriendlyAiError(e)))
            }
        }
    }

    private fun isInstantModelNotFoundError(e: Exception): Boolean {
        val msg = (e.message ?: e.localizedMessage ?: "").uppercase()
        return msg.contains("NOT_FOUND") || msg.contains("404")
    }

    private fun isRetryableModelOrQuotaError(e: Exception): Boolean {
        val msg = (e.message ?: e.localizedMessage ?: "").uppercase()
        return msg.contains("429") ||
            msg.contains("RESOURCE_EXHAUSTED") ||
            msg.contains("RATE_LIMIT") ||
            msg.contains("QUOTA") ||
            msg.contains("UNAVAILABLE") ||
            msg.contains("BUSY") ||
            msg.contains("503") ||
            msg.contains("NOT_FOUND") ||
            msg.contains("404")
    }

    private fun mapFriendlyAiError(e: Exception): String {
        if (e is IOException) {
            return "Unable to reach BHSS Smart right now. Please check your internet connection and tap Retry."
        }
        val msg = e.localizedMessage.orEmpty()
        val upper = msg.uppercase()
        return when {
            upper.contains("429") || upper.contains("RESOURCE_EXHAUSTED") || upper.contains("RATE_LIMIT") || upper.contains("QUOTA") ->
                RATE_LIMIT_MESSAGE
            upper.contains("403") || upper.contains("APP CHECK") || upper.contains("ATTESTATION") ->
                "BHSS Smart security check could not be verified right now. Please update or restart the app and try again."
            upper.contains("NETWORK") || upper.contains("UNABLE TO RESOLVE") || upper.contains("CONNECT") ->
                "Unable to reach BHSS Smart right now. Please check your internet connection and tap Retry."
            msg.isNotBlank() -> msg
            else -> "Unable to get a response from BHSS Smart right now. Please tap Retry."
        }
    }

    private fun stripCodeFences(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("```")) {
            trimmed.removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
        } else {
            trimmed
        }
    }

    companion object {
        private const val TAG = "AiRepository"
        const val PRIMARY_MODEL = "gemini-3.5-flash-lite"
        const val FALLBACK_MODEL = "gemini-3.8-flash"
        const val MAX_HISTORY_TURNS = 2
        const val TIMEOUT_MS = 30_000L

        const val STUDY_SYSTEM_INSTRUCTION =
            "You are BHSS Smart, the academic study assistant for Blessed Hope SS Nakaseke (Uganda NCDC Competency-Based Curriculum & UNEB standards). " +
                "Verify facts using grounded authoritative academic sources (e.g. NCDC, UNEB, standard textbooks, peer-reviewed encyclopedias). " +
                "Never guess facts, formulas, dates, historical events, or definitions—state only verified facts and step-by-step derivations. " +
                "Cite reliable textbook or curriculum frameworks concisely, include relevant Ugandan examples, and use clear bullet points."

        const val ONE_SHOT_SYSTEM_INSTRUCTION =
            "You are BHSS Smart by Blessed Hope SS Nakaseke (Uganda NCDC Competency-Based Curriculum & UNEB standards). " +
                "Verify academic facts and school-level data accurately; never fabricate figures or claims. " +
                "Provide crisp, factual, actionable notes or executive analysis in clean bullet points."

        const val RATE_LIMIT_MESSAGE =
            "BHSS Smart is busy right now or your daily quota was reached. Please wait a moment and tap Retry."
    }
}
