package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.geminiPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "bhss_user_gemini_prefs"
)

interface AiUsageStore {
    fun observeQuestionsUsedToday(uid: String): Flow<Int>
    suspend fun incrementQuestionsUsedToday(uid: String): Int
}

internal fun currentLocalDateKey(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

class UserGeminiPreferences(
    private val context: Context,
    private val dateProvider: () -> String = { currentLocalDateKey() }
) : AiUsageStore {

    private fun usageDatePref(uid: String) = stringPreferencesKey("gemini_usage_date_$uid")
    private fun usageCountPref(uid: String) = intPreferencesKey("gemini_usage_count_$uid")

    override fun observeQuestionsUsedToday(uid: String): Flow<Int> =
        context.geminiPrefsDataStore.data.map { prefs ->
            val today = dateProvider()
            if (prefs[usageDatePref(uid)] == today) {
                prefs[usageCountPref(uid)] ?: 0
            } else {
                0
            }
        }

    override suspend fun incrementQuestionsUsedToday(uid: String): Int {
        val today = dateProvider()
        var updatedCount = 1
        context.geminiPrefsDataStore.edit { prefs ->
            val currentDate = prefs[usageDatePref(uid)]
            val prevCount = if (currentDate == today) (prefs[usageCountPref(uid)] ?: 0) else 0
            updatedCount = prevCount + 1
            prefs[usageDatePref(uid)] = today
            prefs[usageCountPref(uid)] = updatedCount
        }
        return updatedCount
    }
}

class InMemoryAiUsageStore(
    private val dateProvider: () -> String = { currentLocalDateKey() }
) : AiUsageStore {

    private val mutex = Mutex()
    private val usageState = MutableStateFlow<Map<String, Pair<String, Int>>>(emptyMap())

    override fun observeQuestionsUsedToday(uid: String): Flow<Int> =
        usageState.map { map ->
            val today = dateProvider()
            val entry = map[uid]
            if (entry != null && entry.first == today) entry.second else 0
        }

    override suspend fun incrementQuestionsUsedToday(uid: String): Int = mutex.withLock {
        val today = dateProvider()
        val prev = usageState.value[uid]
        val next = if (prev != null && prev.first == today) prev.second + 1 else 1
        usageState.value = usageState.value + (uid to (today to next))
        next
    }
}
