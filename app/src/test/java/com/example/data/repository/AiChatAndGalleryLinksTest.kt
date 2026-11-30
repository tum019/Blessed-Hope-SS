package com.example.data.repository

import com.example.ui.screens.extractWebUrls
import com.example.ui.screens.normalizeExternalUrl
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class AiChatAndGalleryLinksTest {

    @Test
    fun zeroSetupAi_streamsReplyImmediatelyWithFastPrimaryModelAndTracksDailyUsage() = runBlocking {
        val usageStore = InMemoryAiUsageStore(dateProvider = { "2026-11-15" })
        val calls = mutableListOf<Triple<String, Int, String>>()
        val backend = object : GeminiBackend {
            override fun streamChat(
                modelName: String,
                systemPrompt: String,
                historyTurns: List<Pair<String, String>>,
                userMessage: String
            ): Flow<String> = flow {
                calls.add(Triple(modelName, historyTurns.size, userMessage))
                emit("Photosynthesis converts ")
                emit("sunlight into chemical energy.")
            }

            override fun streamText(
                modelName: String,
                systemPrompt: String,
                userPrompt: String
            ): Flow<String> = flow {
                calls.add(Triple(modelName, 0, userPrompt))
                emit("1. Attendance improved. ")
                emit("2. Focus on Physics revision.")
            }

            override suspend fun generateText(
                modelName: String,
                systemPrompt: String,
                userPrompt: String
            ): String = "Draft notes"

            override suspend fun generateStructuredQuizJson(
                modelName: String,
                systemPrompt: String,
                userPrompt: String
            ): String = """{"quizTitle":"Bio Quiz","questions":[]}"""
        }
        val repo = AiRepository(usageStore = usageStore, backend = backend, retryDelayMs = 0L)

        // 1. Smart Study streaming uses ultra-fast PRIMARY_MODEL (gemini-3.5-flash-lite)
        val aliceStates = repo.streamStudyAssistant(
            uid = "user_alice",
            prompt = "Explain photosynthesis briefly",
            subject = "Biology",
            grade = "Senior 2",
            roleLabel = "LEARNER",
            conversationHistory = listOf(
                "Turn 1 Q" to "Turn 1 A",
                "Turn 2 Q" to "Turn 2 A",
                "Turn 3 Q" to "Turn 3 A"
            )
        ).toList()

        assertTrue(aliceStates.first() is AiUiState.Loading)
        assertTrue(aliceStates.any { it is AiUiState.Streaming })
        val success = aliceStates.last() as AiUiState.Success
        assertEquals("Photosynthesis converts sunlight into chemical energy.", success.data)

        assertEquals(AiRepository.PRIMARY_MODEL, calls[0].first)
        assertEquals("gemini-3.5-flash-lite", AiRepository.PRIMARY_MODEL)
        assertEquals(AiRepository.MAX_HISTORY_TURNS, calls[0].second)
        assertTrue(calls[0].third.contains("Explain photosynthesis briefly"))

        // 2. Smart Executive School Report / Insights also stream in real time
        val reportStates = repo.streamOneShotText(
            uid = "user_alice",
            prompt = "Executive summary"
        ).toList()
        assertTrue(reportStates.first() is AiUiState.Loading)
        assertTrue(reportStates.any { it is AiUiState.Streaming })
        val reportSuccess = reportStates.last() as AiUiState.Success
        assertEquals("1. Attendance improved. 2. Focus on Physics revision.", reportSuccess.data)

        // Verify Alice's daily usage incremented to 2 while Bob remains isolated at 0
        assertEquals(2, usageStore.observeQuestionsUsedToday("user_alice").first())
        assertEquals(0, usageStore.observeQuestionsUsedToday("user_bob").first())
    }

    @Test
    fun primaryModelBusy429_automaticallyFallsBackWithoutBlockingUser() = runBlocking {
        val usageStore = InMemoryAiUsageStore(dateProvider = { "2026-11-15" })
        val attemptedModels = mutableListOf<String>()
        val backend = object : GeminiBackend {
            override fun streamChat(
                modelName: String,
                systemPrompt: String,
                historyTurns: List<Pair<String, String>>,
                userMessage: String
            ): Flow<String> = flow {
                attemptedModels.add(modelName)
                if (modelName == AiRepository.PRIMARY_MODEL) {
                    throw IllegalStateException("429 RESOURCE_EXHAUSTED")
                }
                emit("Newton's first law states an object stays at rest or uniform motion.")
            }

            override suspend fun generateText(
                modelName: String,
                systemPrompt: String,
                userPrompt: String
            ): String = "Fallback text"

            override suspend fun generateStructuredQuizJson(
                modelName: String,
                systemPrompt: String,
                userPrompt: String
            ): String = "{}"
        }
        val repo = AiRepository(usageStore = usageStore, backend = backend, retryDelayMs = 0L)

        val states = repo.streamStudyAssistant(
            uid = "user_bob",
            prompt = "State Newton's first law",
            subject = "Physics",
            grade = "Senior 4",
            roleLabel = "LEARNER"
        ).toList()

        assertEquals(listOf(AiRepository.PRIMARY_MODEL, AiRepository.FALLBACK_MODEL), attemptedModels)
        val reply = states.last() as AiUiState.Success
        assertEquals("Newton's first law states an object stays at rest or uniform motion.", reply.data)
        assertEquals(1, usageStore.observeQuestionsUsedToday("user_bob").first())
    }

    @Test
    fun galleryUrlDetection_detectsHttpHttpsAndWwwLinksSafely() {
        val caption = "Watch our Nakaseke Science Fair recap at www.blessedhopess.ac.ug/fair and photos at https://photos.example.com/album?id=9."
        val urls = extractWebUrls(caption)
        assertEquals(
            listOf(
                "https://www.blessedhopess.ac.ug/fair",
                "https://photos.example.com/album?id=9"
            ),
            urls
        )
        assertNull(normalizeExternalUrl("javascript:alert(1)"))
        assertEquals("https://www.google.com", normalizeExternalUrl("www.google.com"))
    }

    @Test
    fun groundedAiSources_accumulateAndDeduplicateVerifiedLinks() = runBlocking {
        val usageStore = InMemoryAiUsageStore(dateProvider = { "2026-11-16" })
        val backend = object : GeminiBackend {
            override fun streamChat(
                modelName: String,
                systemPrompt: String,
                historyTurns: List<Pair<String, String>>,
                userMessage: String
            ): Flow<String> = flow { }

            override fun streamChatWithSources(
                modelName: String,
                systemPrompt: String,
                historyTurns: List<Pair<String, String>>,
                userMessage: String
            ): Flow<AiStreamEvent> = flow {
                emit(
                    AiStreamEvent(
                        textDelta = "Ohm's Law: V = IR ",
                        sources = listOf(
                            AiSourceLink("NCDC Physics", "https://ncdc.go.ug/physics"),
                            AiSourceLink("Wikipedia Ohm", "https://en.wikipedia.org/wiki/Ohm%27s_law")
                        )
                    )
                )
                emit(
                    AiStreamEvent(
                        textDelta = "at constant temperature.",
                        sources = listOf(
                            AiSourceLink("NCDC Physics", "https://ncdc.go.ug/physics"),
                            AiSourceLink("UNEB Past Guide", "https://uneb.ac.ug/science")
                        )
                    )
                )
            }

            override suspend fun generateText(
                modelName: String,
                systemPrompt: String,
                userPrompt: String
            ): String = ""

            override suspend fun generateStructuredQuizJson(
                modelName: String,
                systemPrompt: String,
                userPrompt: String
            ): String = "{}"
        }
        val repo = AiRepository(usageStore = usageStore, backend = backend, retryDelayMs = 0L)

        val states = repo.streamStudyAssistant(
            uid = "user_grounded",
            prompt = "State Ohm's Law",
            subject = "Physics",
            grade = "Senior 4",
            roleLabel = "LEARNER"
        ).toList()

        val success = states.last() as AiUiState.Success
        assertEquals("Ohm's Law: V = IR at constant temperature.", success.data)
        assertEquals(3, success.sources.size)
        assertEquals(
            listOf(
                "https://ncdc.go.ug/physics",
                "https://en.wikipedia.org/wiki/Ohm%27s_law",
                "https://uneb.ac.ug/science"
            ),
            success.sources.map { it.url }
        )
    }
}
