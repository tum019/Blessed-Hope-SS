package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.curriculum.CbcCurriculumCatalog
import com.example.data.curriculum.UgandaCbcTimetableDraft
import com.example.data.model.*
import com.example.data.repository.AiRepository
import com.example.data.repository.AiSourceLink
import com.example.data.repository.AiUiState
import com.example.data.repository.AiUsageStore
import com.example.data.repository.FirestoreSchoolRepository
import com.example.data.repository.InMemoryAiUsageStore
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Locale

enum class Role {
    INITIAL, LEARNER, TEACHER, ADMIN, PARENT
}

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val subject: String = "",
    val hasImage: Boolean = false,
    val sources: List<AiSourceLink> = emptyList()
)

data class AdminMemberDisplay(
    val entry: DirectoryEntry,
    val email: String = "",
    val phone: String = "",
    val linkedChildren: List<String> = emptyList(),
    val lastSeenAt: Timestamp? = entry.lastSeenAt
) {
    val userId: String get() = entry.userId
    val displayName: String get() = entry.displayName
    val role: String get() = entry.role
    val grade: String get() = entry.grade
    val isBlocked: Boolean get() = entry.isBlocked
    fun isCurrentlyOnline(nowMillis: Long = System.currentTimeMillis()): Boolean =
        isUserPresenceActive(
            isOnline = entry.isOnline,
            lastSeenAt = lastSeenAt ?: entry.lastSeenAt,
            updatedAt = entry.updatedAt,
            nowMillis = nowMillis
        )
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@OptIn(ExperimentalCoroutinesApi::class)
class SchoolViewModel(
    private val repository: FirestoreSchoolRepository,
    private val aiRepository: AiRepository,
    private val aiUsageStore: AiUsageStore = InMemoryAiUsageStore(),
    val currentUserId: String,
    val currentUserEmail: String = "",
    val currentUserPhotoUrl: String? = null,
    val currentUserDefaultName: String = ""
) : ViewModel() {

    val geminiQuestionsUsedToday: StateFlow<Int> = aiUsageStore.observeQuestionsUsedToday(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), 0)

    private val _selectedChatSubject = MutableStateFlow("Physics")
    val selectedChatSubject: StateFlow<String> = _selectedChatSubject.asStateFlow()

    private val _selectedChatGrade = MutableStateFlow("Senior 4")
    val selectedChatGrade: StateFlow<String> = _selectedChatGrade.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun showStatus(message: String) {
        _statusBanner.value = message
    }

    private fun <T> Flow<T>.toUiState(tag: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Stream error [$tag]", root)
                emit(UiState.Error(root.localizedMessage ?: "Failed to load $tag"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private fun <T> Flow<List<T>>.toSafeListState(tag: String): StateFlow<List<T>> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "List stream warning [$tag]", firestoreError ?: error)
            emit(emptyList())
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    // ------------------------------------------------------------------
    // User Profile & Role Request
    // ------------------------------------------------------------------
    val myProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeMyProfile(currentUserId).toUiState("profile")

    val myRoleRequest: StateFlow<RoleRequest?> =
        repository.observeMyRoleRequest(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(null)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = null
            )

    val currentRole: StateFlow<Role> = myProfile.map { state ->
        when (state) {
            is UiState.Success -> when (state.data?.role) {
                "LEARNER" -> Role.LEARNER
                "TEACHER" -> Role.TEACHER
                "PARENT" -> Role.PARENT
                "ADMIN" -> Role.ADMIN
                else -> Role.INITIAL
            }
            else -> Role.INITIAL
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), Role.INITIAL)

    // Seed starter academic content & sync online presence on sign-in
    private var seededForUid: String? = null
    private var syncedPresenceForUid: String? = null

    init {
        viewModelScope.launch {
            aiRepository.warmUp()
        }
        viewModelScope.launch {
            myProfile.collect { state ->
                val profile = (state as? UiState.Success)?.data ?: return@collect
                if (syncedPresenceForUid != currentUserId && !profile.isBlocked) {
                    syncedPresenceForUid = currentUserId
                    repository.updatePresenceAndSyncDirectory(profile, online = true)
                }
                if ((profile.role == "ADMIN" || profile.role == "TEACHER") && seededForUid != currentUserId) {
                    seededForUid = currentUserId
                    repository.seedSchoolIfEmpty(profile.role, profile.displayName)
                }
            }
        }
    }

    fun setUserPresence(online: Boolean) {
        val profile = (myProfile.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.updatePresenceAndSyncDirectory(profile, online = online)
        }
    }

    suspend fun setUserPresenceNow(online: Boolean) {
        val profile = (myProfile.value as? UiState.Success)?.data ?: return
        repository.updatePresenceAndSyncDirectory(profile, online = online)
    }

    // ------------------------------------------------------------------
    // Shared Cloud Streams (Auth-Gated via ViewModel Instantiation)
    // ------------------------------------------------------------------
    val schoolConfig: StateFlow<CloudSchoolConfig> = repository.observeSchoolConfig()
        .map { cfg ->
            if (cfg == null) {
                CloudSchoolConfig()
            } else {
                val mergedSubjects = (CbcCurriculumCatalog.compulsorySubjects + cfg.subjects)
                    .map { if (it == "English") "English Language" else it }
                    .distinct()
                cfg.copy(subjects = mergedSubjects)
            }
        }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(CloudSchoolConfig())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), CloudSchoolConfig())

    val studyResources: StateFlow<UiState<List<CloudStudyResource>>> =
        repository.observeStudyResources()
            .map { cloudList ->
                val seenIds = cloudList.map { it.id }.toSet()
                val seenKeys = cloudList.map { "${it.subject.lowercase()}:${it.title.lowercase()}" }.toSet()
                val missingBundled = CbcCurriculumCatalog.allResources.filter { res ->
                    res.id !in seenIds && "${res.subject.lowercase()}:${res.title.lowercase()}" !in seenKeys
                }
                (cloudList + missingBundled).sortedBy { "${it.subject}:${it.title}" }
            }
            .toUiState("study_resources")

    val offlineSavedResources: StateFlow<List<StudyResource>> =
        (repository.observeOfflineCachedResources() ?: flowOf(emptyList()))
            .map { list -> list.filter { it.isDownloaded }.sortedBy { "${it.subject}:${it.title}" } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val offlineCachedTitles: StateFlow<Set<String>> =
        offlineSavedResources
            .map { list -> list.map { "${it.subject}:${it.title}" }.toSet() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val quizzes: StateFlow<List<CloudQuiz>> =
        repository.observeQuizzes()
            .map { cloudList ->
                val seenIds = cloudList.map { it.id }.toSet()
                val seenKeys = cloudList.map { "${it.subject.lowercase()}:${it.title.lowercase()}" }.toSet()
                val missingBundled = CbcCurriculumCatalog.allQuizzes.filter { q ->
                    q.id !in seenIds && "${q.subject.lowercase()}:${q.title.lowercase()}" !in seenKeys
                }
                cloudList + missingBundled
            }
            .toSafeListState("quizzes")

    val homeworks: StateFlow<List<CloudHomework>> =
        repository.observeHomeworks()
            .map { cloudList ->
                val seenIds = cloudList.map { it.id }.toSet()
                val seenKeys = cloudList.map { "${it.subject.lowercase()}:${it.title.lowercase()}" }.toSet()
                val missingBundled = CbcCurriculumCatalog.allHomeworks.filter { hw ->
                    hw.id !in seenIds && "${hw.subject.lowercase()}:${hw.title.lowercase()}" !in seenKeys
                }
                cloudList + missingBundled
            }
            .toSafeListState("homeworks")

    val parentAlerts: StateFlow<List<CloudParentAlert>> =
        repository.observeParentAlerts().toSafeListState("parent_alerts")

    val schoolEvents: StateFlow<List<CloudSchoolEvent>> =
        repository.observeSchoolEvents().toSafeListState("school_events")

    val galleryMedia: StateFlow<List<CloudGalleryMedia>> =
        repository.observeGalleryMedia().toSafeListState("gallery_media")

    val schoolDirectory: StateFlow<List<DirectoryEntry>> =
        repository.observeSchoolDirectory().toSafeListState("school_directory")

    val allUserProfiles: StateFlow<List<UserProfile>> = myProfile.flatMapLatest { state ->
        val profile = (state as? UiState.Success)?.data
        val isBootstrappedAdmin = currentUserEmail.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
        if (profile?.role == "ADMIN" || isBootstrappedAdmin) {
            repository.observeAllUsersForAdmin()
        } else {
            flowOf(emptyList())
        }
    }.toSafeListState("all_users_admin")

    val adminMembers: StateFlow<List<AdminMemberDisplay>> = combine(
        schoolDirectory,
        allUserProfiles
    ) { dirList, usersList ->
        val dirByUid = dirList.associateBy { it.userId }
        val userByUid = usersList.associateBy { it.userId }
        val allUids = (dirByUid.keys + userByUid.keys).distinct()
        allUids.mapNotNull { uid ->
            val dir = dirByUid[uid]
            val user = userByUid[uid]
            val mergedEntry = when {
                dir != null && user != null -> {
                    val userSeenMs = (user.lastSeenAt ?: user.updatedAt)?.toDate()?.time ?: 0L
                    val dirSeenMs = (dir.lastSeenAt ?: dir.updatedAt)?.toDate()?.time ?: 0L
                    val useUserPresence = userSeenMs >= dirSeenMs && userSeenMs > 0L
                    dir.copy(
                        displayName = user.displayName.ifBlank { dir.displayName },
                        role = user.role.ifBlank { dir.role },
                        grade = user.grade.ifBlank { dir.grade },
                        assignedSubject = user.assignedSubject.ifBlank { dir.assignedSubject },
                        assignedSubjects = user.assignedSubjects.ifEmpty { dir.assignedSubjects },
                        assignedClasses = user.assignedClasses.ifEmpty { dir.assignedClasses },
                        isBlocked = user.isBlocked || dir.isBlocked,
                        isOnline = if (useUserPresence) user.isOnline else dir.isOnline,
                        lastSeenAt = if (useUserPresence) user.lastSeenAt else (dir.lastSeenAt ?: user.lastSeenAt)
                    )
                }
                dir != null -> dir
                user != null -> DirectoryEntry(
                    id = user.userId,
                    userId = user.userId,
                    displayName = user.displayName,
                    role = user.role,
                    grade = user.grade.ifBlank { if (user.role == "PARENT") "Parent" else "Senior 4" },
                    assignedSubject = user.assignedSubject,
                    assignedSubjects = user.assignedSubjects,
                    assignedClasses = user.assignedClasses,
                    points = 0L,
                    badges = emptyList(),
                    isBlocked = user.isBlocked,
                    isOnline = user.isOnline,
                    schoolCode = user.schoolCode,
                    lastSeenAt = user.lastSeenAt,
                    createdAt = user.createdAt,
                    updatedAt = user.updatedAt
                )
                else -> null
            } ?: return@mapNotNull null

            AdminMemberDisplay(
                entry = mergedEntry,
                email = user?.email.orEmpty(),
                phone = user?.phone.orEmpty(),
                linkedChildren = user?.linkedChildren.orEmpty(),
                lastSeenAt = user?.lastSeenAt ?: mergedEntry.lastSeenAt
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val liveSession: StateFlow<CloudLiveSession?> =
        repository.observeLiveSession()
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(null)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val liveParticipants: StateFlow<List<CloudLiveParticipant>> =
        repository.observeLiveParticipants().toSafeListState("live_participants")

    val myLiveParticipant: StateFlow<CloudLiveParticipant?> =
        liveParticipants.map { list -> list.firstOrNull { it.userId == currentUserId } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val liveQuestions: StateFlow<List<CloudLiveQuestion>> =
        repository.observeLiveQuestions().toSafeListState("live_questions")

    val whiteboardStrokes: StateFlow<List<CloudWhiteboardStroke>> =
        repository.observeWhiteboardStrokes().toSafeListState("whiteboard_strokes")

    val schoolTimetable: StateFlow<List<CloudTimetableSlot>> =
        repository.observeSchoolTimetable().toSafeListState("school_timetable")

    val directMessages: StateFlow<List<CloudDirectMessage>> =
        repository.observeDirectMessages(currentUserId).toSafeListState("direct_messages")

    val classMessages: StateFlow<List<CloudClassMessage>> =
        combine(_selectedChatSubject, _selectedChatGrade) { s, g -> s to g }
            .flatMapLatest { (subject, grade) ->
                repository.observeClassMessages(subject, grade)
            }
            .toSafeListState("class_messages")

    val allClassMessages: StateFlow<List<CloudClassMessage>> = myProfile.flatMapLatest { state ->
        val profile = (state as? UiState.Success)?.data
        if (profile?.role == "ADMIN" || profile?.role == "TEACHER") {
            repository.observeAllClassMessages()
        } else {
            flowOf(emptyList())
        }
    }.toSafeListState("all_class_messages")

    // Profile-scoped streams (prevents PERMISSION_DENIED on role-restricted collections)
    val quizAttempts: StateFlow<List<CloudQuizAttempt>> = myProfile.flatMapLatest { state ->
        val profile = (state as? UiState.Success)?.data ?: return@flatMapLatest flowOf(emptyList())
        if (profile.role == "PARENT" && profile.linkedChildren.isEmpty()) {
            flowOf(emptyList())
        } else {
            repository.observeQuizAttempts(profile.role, currentUserId, profile.linkedChildren)
        }
    }.toSafeListState("quiz_attempts")

    val attendanceRecords: StateFlow<List<CloudAttendanceRecord>> = myProfile.flatMapLatest { state ->
        val profile = (state as? UiState.Success)?.data ?: return@flatMapLatest flowOf(emptyList())
        if (profile.role == "PARENT" && profile.linkedChildren.isEmpty()) {
            flowOf(emptyList())
        } else {
            repository.observeAttendance(profile.role, profile.displayName, profile.linkedChildren)
        }
    }.toSafeListState("attendance_records")

    val invites: StateFlow<List<InviteCode>> = myProfile.flatMapLatest { state ->
        val profile = (state as? UiState.Success)?.data
        val isBootstrappedAdmin = currentUserEmail.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
        if (profile?.role == "ADMIN" || isBootstrappedAdmin) {
            repository.observeInvites()
        } else {
            flowOf(emptyList())
        }
    }.toSafeListState("invites")

    val pendingRoleRequests: StateFlow<List<RoleRequest>> = myProfile.flatMapLatest { state ->
        val profile = (state as? UiState.Success)?.data
        val isBootstrappedAdmin = currentUserEmail.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
        if (profile?.role == "ADMIN" || isBootstrappedAdmin) {
            repository.observePendingRoleRequests()
        } else {
            flowOf(emptyList())
        }
    }.toSafeListState("role_requests")

    val parentLinkRequests: StateFlow<List<CloudParentLinkRequest>> = myProfile.flatMapLatest { state ->
        val profile = (state as? UiState.Success)?.data
        val isBootstrappedAdmin = currentUserEmail.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
        when {
            profile?.role == "ADMIN" || isBootstrappedAdmin ->
                repository.observeParentLinkRequests("ADMIN", currentUserId)
            profile?.role == "PARENT" ->
                repository.observeParentLinkRequests("PARENT", currentUserId)
            else -> flowOf(emptyList())
        }
    }.toSafeListState("parent_link_requests")

    private var seenParentRequestStatuses: Map<String, String> = emptyMap()
    private var parentRequestWatchInitialized = false

    init {
        viewModelScope.launch {
            parentLinkRequests.collect { list ->
                val role = (myProfile.value as? UiState.Success)?.data?.role
                if (role != "PARENT") {
                    seenParentRequestStatuses = list.associate { it.id to it.status }
                    return@collect
                }
                if (!parentRequestWatchInitialized) {
                    seenParentRequestStatuses = list.associate { it.id to it.status }
                    parentRequestWatchInitialized = true
                    return@collect
                }
                list.forEach { req ->
                    val prev = seenParentRequestStatuses[req.id]
                    val attachedName = req.matchedStudentName.ifBlank { req.studentName }
                    val attachedClass = req.matchedStudentClass.ifBlank { req.studentClass }
                    if (prev == "PENDING" && req.status == "APPROVED") {
                        _statusBanner.value = "Approved! Admin attached $attachedName ($attachedClass) to your account."
                    } else if (prev == "PENDING" && req.status == "REJECTED") {
                        _statusBanner.value = "Request rejected: ${req.studentName} (${req.studentClass}) was declined by Admin."
                    }
                }
                seenParentRequestStatuses = list.associate { it.id to it.status }
            }
        }
    }

    // Ephemeral Live Reactions
    private val _reactionTriggers = MutableStateFlow<List<String>>(emptyList())
    val reactionTriggers: StateFlow<List<String>> = _reactionTriggers.asStateFlow()

    fun triggerReaction(emoji: String) {
        _reactionTriggers.value = (_reactionTriggers.value + emoji).takeLast(12)
    }

    fun selectChatRoom(subject: String, grade: String) {
        _selectedChatSubject.value = subject
        _selectedChatGrade.value = grade
    }

    // ------------------------------------------------------------------
    // Onboarding & Profile Updates
    // ------------------------------------------------------------------
    private val _onboardingBusy = MutableStateFlow(false)
    val onboardingBusy: StateFlow<Boolean> = _onboardingBusy.asStateFlow()

    private val _onboardingError = MutableStateFlow<String?>(null)
    val onboardingError: StateFlow<String?> = _onboardingError.asStateFlow()

    fun clearOnboardingError() {
        _onboardingError.value = null
    }

    fun completeOnboarding(
        displayName: String,
        role: String,
        grade: String = "Senior 4",
        schoolPayCode: String = "",
        phone: String = "",
        assignedSubject: String = "",
        assignedSubjects: List<String> = emptyList(),
        assignedClasses: List<String> = emptyList(),
        linkedChildren: List<String> = emptyList(),
        initialLearnerName: String = "",
        initialLearnerClass: String = "",
        inviteCode: String? = null
    ) {
        viewModelScope.launch {
            _onboardingBusy.value = true
            _onboardingError.value = null
            val effectiveSubs = assignedSubjects.ifEmpty {
                listOfNotNull(assignedSubject.takeIf { it.isNotBlank() })
            }
            val effectiveClasses = assignedClasses.ifEmpty {
                if (role == "TEACHER" && grade != "All Grades") listOf(grade) else emptyList()
            }
            val res = repository.registerUserProfile(
                displayName = displayName,
                role = role,
                grade = grade,
                schoolPayCode = schoolPayCode,
                phone = phone,
                assignedSubject = assignedSubject,
                assignedSubjects = effectiveSubs,
                assignedClasses = effectiveClasses,
                linkedChildren = if (role == "PARENT") emptyList() else linkedChildren,
                inviteCode = inviteCode
            )
            if (res.isSuccess && role == "PARENT" && initialLearnerName.isNotBlank() && initialLearnerClass.isNotBlank()) {
                repository.submitParentLinkRequest(
                    parentName = displayName,
                    studentName = initialLearnerName,
                    studentClass = initialLearnerClass
                )
            }
            _onboardingBusy.value = false
            res.onSuccess {
                _statusBanner.value = if (role == "PARENT" && initialLearnerName.isNotBlank()) {
                    "Welcome to BHSS Smart! Learner link request sent for Admin approval."
                } else {
                    "Welcome to BHSS Smart by Blessed Hope SS Nakaseke!"
                }
            }.onFailure { err ->
                _onboardingError.value = when {
                    role == "TEACHER" -> "Invalid or inactive Teacher Invite Code. Ask your Admin for a valid code or submit a verification request."
                    else -> err.localizedMessage ?: "Failed to create profile."
                }
            }
        }
    }

    fun requestTeacherApproval(
        displayName: String,
        subject: String,
        assignedSubjects: List<String> = emptyList(),
        assignedClasses: List<String> = emptyList(),
        note: String
    ) {
        viewModelScope.launch {
            _onboardingBusy.value = true
            _onboardingError.value = null
            val res = repository.submitTeacherRoleRequest(
                displayName = displayName,
                subject = subject,
                assignedSubjects = assignedSubjects,
                assignedClasses = assignedClasses,
                note = note
            )
            _onboardingBusy.value = false
            res.onSuccess {
                _statusBanner.value = "Teacher verification request sent to Admin."
            }.onFailure { err ->
                _onboardingError.value = err.localizedMessage ?: "Could not submit request."
            }
        }
    }

    fun requestChildLink(studentName: String, studentClass: String) {
        val cleanName = studentName.trim()
        val cleanClass = studentClass.trim()
        if (cleanName.isBlank() || cleanClass.isBlank()) {
            _statusBanner.value = "Enter both the learner's full name and class."
            return
        }
        val profile = (myProfile.value as? UiState.Success)?.data
        val existing = profile?.linkedChildren ?: emptyList()
        if (existing.any { it.equals(cleanName, ignoreCase = true) }) {
            _statusBanner.value = "$cleanName is already attached to your account."
            return
        }
        val alreadyPending = parentLinkRequests.value.any {
            it.status == "PENDING" && it.studentName.equals(cleanName, ignoreCase = true)
        }
        if (alreadyPending) {
            _statusBanner.value = "A link request for $cleanName is already pending Admin approval."
            return
        }
        val parentName = profile?.displayName?.ifBlank { currentUserDefaultName } ?: "Parent"
        viewModelScope.launch {
            repository.submitParentLinkRequest(parentName, cleanName, cleanClass)
                .onSuccess { _statusBanner.value = "Submitted link request for $cleanName ($cleanClass). Pending Admin approval." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to submit link request" }
        }
    }

    fun approveParentLinkRequest(request: CloudParentLinkRequest, selectedLearner: DirectoryEntry) {
        viewModelScope.launch {
            repository.approveParentLinkRequest(request, selectedLearner)
                .onSuccess {
                    _statusBanner.value = "Attached ${selectedLearner.displayName} (${selectedLearner.grade}) to ${request.parentName}"
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Failed to attach learner"
                }
        }
    }

    fun rejectParentLinkRequest(requestId: String) {
        viewModelScope.launch {
            repository.rejectParentLinkRequest(requestId)
                .onSuccess { _statusBanner.value = "Parent link request rejected" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to reject request" }
        }
    }

    // ------------------------------------------------------------------
    // Active Quiz Flow
    // ------------------------------------------------------------------
    private val _activeQuiz = MutableStateFlow<CloudQuiz?>(null)
    val activeQuiz: StateFlow<CloudQuiz?> = _activeQuiz.asStateFlow()

    private val _activeQuizQuestions = MutableStateFlow<List<CloudQuizQuestion>>(emptyList())
    val activeQuizQuestions: StateFlow<List<CloudQuizQuestion>> = _activeQuizQuestions.asStateFlow()

    private val _quizAnswers = MutableStateFlow<Map<Int, String>>(emptyMap())
    val quizAnswers: StateFlow<Map<Int, String>> = _quizAnswers.asStateFlow()

    private val _quizResult = MutableStateFlow<Pair<Int, Int>?>(null)
    val quizResult: StateFlow<Pair<Int, Int>?> = _quizResult.asStateFlow()

    private val _isQuizLoading = MutableStateFlow(false)
    val isQuizLoading: StateFlow<Boolean> = _isQuizLoading.asStateFlow()

    fun startCloudQuiz(quiz: CloudQuiz) {
        viewModelScope.launch {
            _isQuizLoading.value = true
            _activeQuiz.value = quiz
            _quizAnswers.value = emptyMap()
            _quizResult.value = null
            try {
                _activeQuizQuestions.value = repository.getQuestionsForQuiz(quiz.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusBanner.value = e.localizedMessage ?: "Failed to load quiz questions"
                _activeQuiz.value = null
            } finally {
                _isQuizLoading.value = false
            }
        }
    }

    fun startLocalAiPracticeQuiz(title: String, subject: String, grade: String, questions: List<CloudQuizQuestion>) {
        _activeQuiz.value = CloudQuiz(
            id = "ai_practice",
            title = title,
            subject = subject,
            grade = grade,
            authorName = "BHSS Smart",
            questionCount = questions.size.toLong()
        )
        _activeQuizQuestions.value = questions
        _quizAnswers.value = emptyMap()
        _quizResult.value = null
    }

    fun selectQuizAnswer(questionIndex: Int, answer: String) {
        _quizAnswers.value = _quizAnswers.value + (questionIndex to answer)
    }

    fun submitActiveQuiz() {
        val quiz = _activeQuiz.value ?: return
        val questions = _activeQuizQuestions.value
        if (questions.isEmpty()) return
        val answers = _quizAnswers.value
        var score = 0
        questions.forEachIndexed { idx, q ->
            if (answers[idx] == q.correctAnswer) score++
        }
        _quizResult.value = score to questions.size
        val profile = (myProfile.value as? UiState.Success)?.data
        val studentName = profile?.displayName?.ifBlank { currentUserDefaultName } ?: "Student"
        viewModelScope.launch {
            repository.submitQuizAttempt(
                studentName = studentName,
                quizId = quiz.id,
                quizTitle = quiz.title,
                subject = quiz.subject,
                grade = quiz.grade,
                score = score,
                totalQuestions = questions.size
            ).onSuccess {
                _statusBanner.value = "Score $score/${questions.size} saved & points awarded!"
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to submit quiz score"
            }
        }
    }

    fun closeQuiz() {
        _activeQuiz.value = null
        _activeQuizQuestions.value = emptyList()
        _quizAnswers.value = emptyMap()
        _quizResult.value = null
    }

    // ------------------------------------------------------------------
    // Study, Teacher, Admin, Attendance, Gallery, Events, Live Operations
    // ------------------------------------------------------------------
    fun toggleOfflineResource(resource: CloudStudyResource, currentlyDownloaded: Boolean) {
        viewModelScope.launch {
            val ok = repository.cacheResourceOffline(resource, !currentlyDownloaded)
            _statusBanner.value = when {
                !ok -> "Offline storage unavailable on this screen."
                !currentlyDownloaded -> "Saved '${resource.title}' offline! Tap 'Offline Saved' to read anytime."
                else -> "Removed '${resource.title}' from offline library"
            }
        }
    }

    fun switchAdminOwnRole(targetRole: String) {
        viewModelScope.launch {
            repository.switchOwnRoleForAdmin(targetRole)
                .onSuccess {
                    _statusBanner.value = "Switched portal view to ${targetRole.lowercase().replaceFirstChar { it.uppercase() }}"
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Could not switch portal role"
                }
        }
    }

    private fun checkTeacherAssignmentAllowed(subject: String, grade: String): Boolean {
        val profile = (myProfile.value as? UiState.Success)?.data ?: return true
        if (profile.role != "TEACHER") return true
        val allowedSubjects = profile.effectiveSubjects()
        val allowedClasses = profile.effectiveClasses()
        if (allowedSubjects.isNotEmpty() && allowedSubjects.none { it.equals(subject, ignoreCase = true) }) {
            _statusBanner.value = "Access restricted: you are only attached to ${allowedSubjects.joinToString(", ")}."
            return false
        }
        if (allowedClasses.isNotEmpty() && allowedClasses.none { it.equals(grade, ignoreCase = true) }) {
            _statusBanner.value = "Access restricted: you are only attached to ${allowedClasses.joinToString(", ")}."
            return false
        }
        return true
    }

    fun addStudyResource(title: String, subject: String, grade: String, content: String) {
        if (!checkTeacherAssignmentAllowed(subject, grade)) return
        val author = (myProfile.value as? UiState.Success)?.data?.displayName ?: "Teacher"
        viewModelScope.launch {
            repository.addStudyResource(title, subject, grade, content, author)
                .onSuccess { _statusBanner.value = "Published study notes '$title' to all devices" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to publish notes" }
        }
    }

    fun createQuiz(title: String, subject: String, grade: String, questions: List<CloudQuizQuestion>) {
        if (!checkTeacherAssignmentAllowed(subject, grade)) return
        val author = (myProfile.value as? UiState.Success)?.data?.displayName ?: "Teacher"
        viewModelScope.launch {
            repository.createQuizWithQuestions(title, subject, grade, author, questions)
                .onSuccess { _statusBanner.value = "Published quiz '$title' (${questions.size} questions)" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to publish quiz" }
        }
    }

    fun deleteQuiz(quizId: String) {
        viewModelScope.launch {
            repository.deleteQuiz(quizId)
                .onSuccess { _statusBanner.value = "Quiz deleted" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not delete quiz" }
        }
    }

    fun postHomework(title: String, subject: String, grade: String, description: String, dueDate: String) {
        if (!checkTeacherAssignmentAllowed(subject, grade)) return
        val author = (myProfile.value as? UiState.Success)?.data?.displayName ?: "Teacher"
        viewModelScope.launch {
            repository.postHomework(title, subject, grade, description, dueDate, author)
                .onSuccess { _statusBanner.value = "Homework posted & parent alert dispatched!" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to post homework" }
        }
    }

    fun sendParentAlert(studentName: String, targetGrade: String, alertType: String, message: String) {
        val author = (myProfile.value as? UiState.Success)?.data?.displayName ?: "Staff"
        viewModelScope.launch {
            repository.sendParentAlert(studentName, targetGrade, alertType, message, author)
                .onSuccess { _statusBanner.value = "Alert broadcast to parents" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to send alert" }
        }
    }

    fun markAttendance(studentName: String, grade: String, date: String, status: String) {
        viewModelScope.launch {
            repository.markAttendance(studentName, grade, date, status)
                .onSuccess { _statusBanner.value = "Marked $studentName as $status ($date)" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to mark attendance" }
        }
    }

    fun addSchoolEvent(title: String, date: String, type: String, description: String) {
        viewModelScope.launch {
            repository.addSchoolEvent(title, date, type, description)
                .onSuccess { _statusBanner.value = "Added calendar event '$title'" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to add event" }
        }
    }

    fun deleteSchoolEvent(eventId: String) {
        viewModelScope.launch {
            repository.deleteSchoolEvent(eventId)
                .onSuccess { _statusBanner.value = "Event removed from calendar" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to delete event" }
        }
    }

    fun sendClassMessage(messageText: String) {
        if (messageText.isBlank()) return
        val profile = (myProfile.value as? UiState.Success)?.data
        val roleTitle = when (profile?.role) {
            "TEACHER" -> "Teacher"
            "ADMIN" -> "Admin"
            "PARENT" -> "Parent"
            else -> "Learner"
        }
        viewModelScope.launch {
            repository.sendClassMessage(
                subject = _selectedChatSubject.value,
                grade = _selectedChatGrade.value,
                senderName = profile?.displayName?.ifBlank { currentUserDefaultName } ?: "Member",
                senderRole = roleTitle,
                messageText = messageText
            ).onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to send message" }
        }
    }

    fun deleteClassMessage(messageId: String) {
        viewModelScope.launch {
            repository.deleteClassMessage(messageId)
                .onSuccess { _statusBanner.value = "Discussion message removed" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Only Admin can moderate messages" }
        }
    }

    fun sendDirectMessage(receiverUid: String, receiverName: String, text: String) {
        if (text.isBlank()) return
        val senderName = (myProfile.value as? UiState.Success)?.data?.displayName ?: "Member"
        viewModelScope.launch {
            repository.sendDirectMessage(senderName, receiverUid, receiverName, text)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Message failed" }
        }
    }

    fun addGalleryPhoto(dataUrl: String, description: String) {
        val profile = (myProfile.value as? UiState.Success)?.data
        if (profile?.role != "ADMIN") {
            _statusBanner.value = "Only Admin can upload photos to the School Gallery."
            return
        }
        val uploader = profile.displayName.ifBlank { "Admin" }
        viewModelScope.launch {
            repository.addGalleryMedia(dataUrl, description, uploader)
                .onSuccess { _statusBanner.value = "Photo shared to BHSS School Gallery!" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to upload photo" }
        }
    }

    fun deleteGalleryPhoto(mediaId: String) {
        val profile = (myProfile.value as? UiState.Success)?.data
        if (profile?.role != "ADMIN") {
            _statusBanner.value = "Only Admin can remove photos from the School Gallery."
            return
        }
        viewModelScope.launch {
            repository.deleteGalleryMedia(mediaId)
                .onSuccess { _statusBanner.value = "Gallery photo deleted" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Delete denied" }
        }
    }

    // Live Class & Whiteboard
    fun startOrUpdateLiveSession(
        isLive: Boolean,
        topic: String,
        subject: String,
        grade: String,
        quality: String,
        audioMuted: Boolean,
        videoMuted: Boolean,
        meetingUrl: String? = null,
        sessionNotice: String? = null
    ) {
        if (isLive && !checkTeacherAssignmentAllowed(subject, grade)) return
        val profile = (myProfile.value as? UiState.Success)?.data
        val teacher = profile?.displayName ?: "Teacher"
        val current = liveSession.value
        val currentCount = current?.viewerCount ?: 0L
        viewModelScope.launch {
            repository.upsertLiveSession(
                isLive = isLive,
                topic = topic,
                subject = subject,
                grade = grade,
                teacherName = teacher,
                quality = quality,
                audioMuted = audioMuted,
                videoMuted = videoMuted,
                viewerCount = if (isLive) currentCount.coerceAtLeast(1L) else 0L,
                screenSharing = if (isLive) current?.screenSharing == true else false,
                screenShareOwnerUid = if (isLive) current?.screenShareOwnerUid.orEmpty() else "",
                screenShareOwnerName = if (isLive) current?.screenShareOwnerName.orEmpty() else "",
                sharedScreenImage = if (isLive) current?.sharedScreenImage.orEmpty() else "",
                sharedScreenTitle = if (isLive) current?.sharedScreenTitle.orEmpty() else "",
                muteAllStudents = if (isLive) current?.muteAllStudents == true else false,
                meetingUrl = if (isLive) (meetingUrl ?: current?.meetingUrl.orEmpty()) else "",
                meetingCode = if (isLive) current?.meetingCode.orEmpty() else "",
                stageMode = if (isLive) (current?.stageMode?.ifBlank { "TILES" } ?: "TILES") else "TILES",
                pinnedUid = if (isLive) current?.pinnedUid.orEmpty() else "",
                sessionNotice = if (isLive) (sessionNotice ?: current?.sessionNotice.orEmpty()) else ""
            ).onSuccess {
                if (profile != null) {
                    repository.upsertMyLiveParticipantState(
                        displayName = teacher,
                        role = profile.role,
                        audioMuted = audioMuted,
                        videoMuted = videoMuted,
                        screenSharing = if (isLive) current?.screenShareOwnerUid == currentUserId && current?.screenSharing == true else false,
                        joined = isLive,
                        handRaised = false
                    )
                }
                _statusBanner.value = if (isLive) "Live Class Active: $topic" else "Live Class Ended"
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to update live class"
            }
        }
    }

    fun joinLiveParticipant(audioMuted: Boolean = true, videoMuted: Boolean = true) {
        val profile = (myProfile.value as? UiState.Success)?.data ?: return
        val session = liveSession.value
        val isStaff = profile.role == "TEACHER" || profile.role == "ADMIN"
        val effectiveAudioMuted = if (!isStaff && session?.muteAllStudents == true) true else audioMuted
        viewModelScope.launch {
            repository.upsertMyLiveParticipantState(
                displayName = profile.displayName.ifBlank { currentUserDefaultName },
                role = profile.role,
                audioMuted = effectiveAudioMuted,
                videoMuted = videoMuted,
                screenSharing = session?.screenSharing == true && session.screenShareOwnerUid == currentUserId,
                joined = true
            )
        }
    }

    fun leaveLiveParticipant() {
        val profile = (myProfile.value as? UiState.Success)?.data ?: return
        val session = liveSession.value
        viewModelScope.launch {
            if (session?.screenSharing == true && session.screenShareOwnerUid == currentUserId) {
                repository.updateLiveScreenShare(sharing = false, ownerName = "")
            }
            repository.upsertMyLiveParticipantState(
                displayName = profile.displayName.ifBlank { currentUserDefaultName },
                role = profile.role,
                audioMuted = true,
                videoMuted = true,
                screenSharing = false,
                joined = false
            )
        }
    }

    fun updateMyLiveMedia(audioMuted: Boolean, videoMuted: Boolean) {
        val profile = (myProfile.value as? UiState.Success)?.data ?: return
        val session = liveSession.value
        val myState = myLiveParticipant.value
        val isStaff = profile.role == "TEACHER" || profile.role == "ADMIN"
        if (!isStaff && !audioMuted && (myState?.mutedByTeacher == true || session?.muteAllStudents == true)) {
            _statusBanner.value = "Your microphone has been muted by the Teacher."
            return
        }
        viewModelScope.launch {
            repository.upsertMyLiveParticipantState(
                displayName = profile.displayName.ifBlank { currentUserDefaultName },
                role = profile.role,
                audioMuted = audioMuted,
                videoMuted = videoMuted,
                screenSharing = myState?.screenSharing == true,
                joined = true
            ).onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to update audio/video state"
            }
            if (isStaff && session != null && session.teacherUid == currentUserId) {
                repository.toggleLiveAudioVideo(audioMuted = audioMuted, videoMuted = videoMuted)
            }
        }
    }

    fun toggleLiveScreenShare(
        sharing: Boolean,
        sharedImage: String = "",
        sharedTitle: String = ""
    ) {
        val profile = (myProfile.value as? UiState.Success)?.data ?: return
        val myState = myLiveParticipant.value
        val ownerName = profile.displayName.ifBlank { currentUserDefaultName }.ifBlank { "Presenter" }
        viewModelScope.launch {
            repository.updateLiveScreenShare(
                sharing = sharing,
                ownerName = ownerName,
                sharedImage = sharedImage,
                sharedTitle = sharedTitle.ifBlank { if (sharing) "Shared Screen • $ownerName" else "" }
            ).onSuccess {
                repository.upsertMyLiveParticipantState(
                    displayName = ownerName,
                    role = profile.role,
                    audioMuted = myState?.audioMuted ?: true,
                    videoMuted = myState?.videoMuted ?: true,
                    screenSharing = sharing,
                    joined = true
                )
                _statusBanner.value = if (sharing) "Screen sharing started" else "Screen sharing stopped"
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Unable to update screen sharing"
            }
        }
    }

    fun teacherMuteStudent(targetUid: String, muted: Boolean) {
        viewModelScope.launch {
            repository.toggleMuteStudentInLive(targetUid, muted)
                .onSuccess {
                    _statusBanner.value = if (muted) "Student microphone muted by teacher" else "Student allowed to unmute"
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Only staff can mute students"
                }
        }
    }

    fun toggleMuteAllStudents(muteAll: Boolean) {
        viewModelScope.launch {
            repository.toggleMuteAllStudentsInLive(muteAll)
                .onSuccess {
                    _statusBanner.value = if (muteAll) "All students muted" else "Students can now unmute"
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Failed to update student mute state"
                }
        }
    }

    fun joinOrLeaveLiveViewer(delta: Long) {
        viewModelScope.launch {
            repository.adjustLiveViewerCount(delta)
        }
    }

    fun toggleHandRaised() {
        val profile = (myProfile.value as? UiState.Success)?.data ?: return
        val myState = myLiveParticipant.value
        val nextRaised = !(myState?.handRaised ?: false)
        viewModelScope.launch {
            repository.upsertMyLiveParticipantState(
                displayName = profile.displayName.ifBlank { currentUserDefaultName },
                role = profile.role,
                audioMuted = myState?.audioMuted ?: true,
                videoMuted = myState?.videoMuted ?: true,
                screenSharing = myState?.screenSharing == true,
                joined = true,
                handRaised = nextRaised
            ).onSuccess {
                _statusBanner.value = if (nextRaised) "Hand raised — visible to teacher" else "Hand lowered"
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Could not update hand-raise state"
            }
        }
    }

    fun lowerParticipantHand(targetUid: String) {
        viewModelScope.launch {
            repository.lowerParticipantHand(targetUid)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to lower hand" }
        }
    }

    fun lowerAllHands() {
        viewModelScope.launch {
            repository.lowerAllHandsInLive()
                .onSuccess { _statusBanner.value = "Lowered all raised hands" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Only staff can lower all hands" }
        }
    }

    fun removeLiveParticipant(targetUid: String) {
        viewModelScope.launch {
            repository.removeLiveParticipant(targetUid)
                .onSuccess { _statusBanner.value = "Participant removed from live room" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Only staff can remove participants" }
        }
    }

    fun updateLiveStageSettings(
        stageMode: String? = null,
        pinnedUid: String? = null,
        meetingUrl: String? = null,
        sessionNotice: String? = null
    ) {
        viewModelScope.launch {
            repository.updateLiveStageSettings(
                stageMode = stageMode,
                pinnedUid = pinnedUid,
                meetingUrl = meetingUrl,
                sessionNotice = sessionNotice
            ).onSuccess {
                if (meetingUrl != null) {
                    _statusBanner.value = if (meetingUrl.isBlank()) "Google Meet link cleared" else "Google Meet link updated for class"
                }
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Unable to update live stage"
            }
        }
    }

    fun addLiveQuestion(text: String) {
        if (text.isBlank()) return
        val sender = (myProfile.value as? UiState.Success)?.data?.displayName ?: "Student"
        viewModelScope.launch {
            repository.addLiveQuestion(sender, text)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to send question" }
        }
    }

    fun upvoteLiveQuestion(questionId: String) {
        viewModelScope.launch {
            repository.upvoteLiveQuestion(questionId)
        }
    }

    fun addWhiteboardStroke(colorHex: String, strokeWidth: Float, points: List<Pair<Float, Float>>) {
        if (points.size < 2) return
        val encoded = points.joinToString(";") {
            String.format(Locale.US, "%.3f,%.3f", it.first, it.second)
        }
        viewModelScope.launch {
            repository.addWhiteboardStroke(colorHex, strokeWidth, encoded)
        }
    }

    fun clearWhiteboard() {
        viewModelScope.launch {
            repository.clearWhiteboard()
                .onSuccess { _statusBanner.value = "Whiteboard cleared for all students" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Only staff can clear the board" }
        }
    }

    // ------------------------------------------------------------------
    // School Timetable (Admin Draft/Edit, Teacher & Student Views)
    // ------------------------------------------------------------------
    fun draftStandardUgandaCbcTimetable(grade: String) {
        val profile = (myProfile.value as? UiState.Success)?.data
        if (profile?.role != "ADMIN") {
            _statusBanner.value = "Only Admin can draft or modify the school timetable."
            return
        }
        val teachers = schoolDirectory.value.filter { it.role.equals("TEACHER", ignoreCase = true) }
        val draftSlots = UgandaCbcTimetableDraft.buildStandardUgandaCbcTimetable(
            grade = grade,
            teachers = teachers,
            updatedByUid = currentUserId
        )
        viewModelScope.launch {
            repository.batchPublishTimetable(grade, draftSlots)
                .onSuccess {
                    _statusBanner.value = "Published Uganda CBC standard timetable for $grade (${draftSlots.size} slots)"
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Failed to publish CBC timetable"
                }
        }
    }

    fun saveTimetableSlot(slot: CloudTimetableSlot) {
        val profile = (myProfile.value as? UiState.Success)?.data
        if (profile?.role != "ADMIN") {
            _statusBanner.value = "Only Admin can save timetable periods."
            return
        }
        viewModelScope.launch {
            repository.upsertTimetableSlot(slot.copy(updatedByUid = currentUserId))
                .onSuccess {
                    _statusBanner.value = "Saved ${slot.dayOfWeek} ${slot.startTime} (${slot.subject}) for ${slot.grade}"
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Failed to save timetable slot"
                }
        }
    }

    fun deleteTimetableSlot(slotId: String) {
        val profile = (myProfile.value as? UiState.Success)?.data
        if (profile?.role != "ADMIN") {
            _statusBanner.value = "Only Admin can delete timetable periods."
            return
        }
        viewModelScope.launch {
            repository.deleteTimetableSlot(slotId)
                .onSuccess { _statusBanner.value = "Timetable slot removed" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to delete slot" }
        }
    }

    fun clearClassTimetable(grade: String) {
        val profile = (myProfile.value as? UiState.Success)?.data
        if (profile?.role != "ADMIN") {
            _statusBanner.value = "Only Admin can clear a class timetable."
            return
        }
        viewModelScope.launch {
            repository.clearClassTimetable(grade)
                .onSuccess { _statusBanner.value = "Cleared timetable for $grade" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to clear timetable" }
        }
    }

    // Admin Controls & Config
    fun createTeacherInvite(code: String, label: String) {
        viewModelScope.launch {
            repository.createTeacherInvite(code, label)
                .onSuccess { _statusBanner.value = "Created Teacher Invite: ${code.trim().uppercase()}" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to create invite" }
        }
    }

    fun revokeInvite(code: String) {
        viewModelScope.launch {
            repository.revokeInvite(code)
                .onSuccess { _statusBanner.value = "Revoked invite $code" }
        }
    }

    fun approveTeacherRequest(request: RoleRequest) {
        viewModelScope.launch {
            repository.approveTeacherRequest(request)
                .onSuccess { _statusBanner.value = "Approved ${request.displayName} as Teacher!" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to approve request" }
        }
    }

    fun rejectTeacherRequest(userId: String) {
        viewModelScope.launch {
            repository.rejectTeacherRequest(userId)
                .onSuccess { _statusBanner.value = "Request declined" }
        }
    }

    fun updateMemberRoleOrBlock(
        targetUid: String,
        role: String? = null,
        subject: String? = null,
        assignedSubjects: List<String>? = null,
        assignedClasses: List<String>? = null,
        grade: String? = null,
        isBlocked: Boolean? = null
    ) {
        viewModelScope.launch {
            repository.adminUpdateDirectoryMember(
                targetUid = targetUid,
                role = role,
                assignedSubject = subject,
                assignedSubjects = assignedSubjects,
                assignedClasses = assignedClasses,
                grade = grade,
                isBlocked = isBlocked
            )
                .onSuccess {
                    _statusBanner.value = when {
                        role.equals("ADMIN", ignoreCase = true) -> "Assigned Admin access to user"
                        role != null -> "Updated user role to ${role.lowercase().replaceFirstChar { it.uppercase() }}"
                        isBlocked == true -> "User access blocked"
                        isBlocked == false -> "User access restored"
                        else -> "Updated user access settings"
                    }
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Update failed" }
        }
    }

    fun addSubject(subject: String) {
        val clean = subject.trim()
        if (clean.isBlank()) return
        val cfg = schoolConfig.value
        if (cfg.subjects.contains(clean)) return
        viewModelScope.launch {
            repository.updateSchoolConfig(cfg.subjects + clean, cfg.classes, cfg.backgroundImageUrl)
                .onSuccess { _statusBanner.value = "Added subject '$clean'" }
        }
    }

    fun removeSubject(subject: String) {
        val cfg = schoolConfig.value
        if (cfg.subjects.size <= 1) return
        viewModelScope.launch {
            repository.updateSchoolConfig(cfg.subjects - subject, cfg.classes, cfg.backgroundImageUrl)
        }
    }

    fun addClass(gradeName: String) {
        val clean = gradeName.trim()
        if (clean.isBlank()) return
        val cfg = schoolConfig.value
        if (cfg.classes.contains(clean)) return
        viewModelScope.launch {
            repository.updateSchoolConfig(cfg.subjects, cfg.classes + clean, cfg.backgroundImageUrl)
                .onSuccess { _statusBanner.value = "Added class '$clean'" }
        }
    }

    fun removeClass(gradeName: String) {
        val cfg = schoolConfig.value
        if (cfg.classes.size <= 1) return
        viewModelScope.launch {
            repository.updateSchoolConfig(cfg.subjects, cfg.classes - gradeName, cfg.backgroundImageUrl)
        }
    }

    fun updateSchoolBackground(dataUrl: String) {
        val profile = (myProfile.value as? UiState.Success)?.data
        if (profile?.role != "ADMIN") {
            _statusBanner.value = "Only Admin can update the campus background photo."
            return
        }
        val cfg = schoolConfig.value
        viewModelScope.launch {
            repository.updateSchoolConfig(cfg.subjects, cfg.classes, dataUrl)
                .onSuccess {
                    _statusBanner.value = if (dataUrl.isBlank()) {
                        "Restored default Blessed Hope Smart Campus background"
                    } else {
                        "Updated campus background photo for all users!"
                    }
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to update background photo" }
        }
    }

    // ------------------------------------------------------------------
    // Real Admin CSV Export Builders
    // ------------------------------------------------------------------
    fun buildAttendanceCsv(): String {
        val header = "Student Name,Class/Grade,Date,Status"
        val rows = attendanceRecords.value.map { rec ->
            listOf(rec.studentName, rec.grade, rec.date, rec.status)
                .joinToString(",") { "\"${it.replace("\"", "\"\"")}\"" }
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    fun buildPerformanceCsv(): String {
        val header = "Student Name,Quiz Title,Subject,Class,Score,Total Questions,Percentage"
        val rows = quizAttempts.value.map { att ->
            val pct = if (att.totalQuestions > 0) (att.score * 100 / att.totalQuestions) else 0L
            listOf(
                att.studentName,
                att.quizTitle,
                att.subject,
                att.grade,
                att.score.toString(),
                att.totalQuestions.toString(),
                "$pct%"
            ).joinToString(",") { "\"${it.replace("\"", "\"\"")}\"" }
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    fun buildDirectoryCsv(): String {
        val header = "Display Name,Role,Class/Grade,Assigned Subject,XP Points,Blocked"
        val entries = adminMembers.value.map { it.entry }.ifEmpty { schoolDirectory.value }
        val rows = entries.map { m ->
            listOf(
                m.displayName,
                m.role,
                m.grade,
                m.assignedSubject,
                m.points.toString(),
                m.isBlocked.toString()
            ).joinToString(",") { "\"${it.replace("\"", "\"\"")}\"" }
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    // ------------------------------------------------------------------
    // Seamless Zero-Setup BHSS Smart AI Companion
    // ------------------------------------------------------------------

    private val _aiTutorState = MutableStateFlow<AiUiState<String>>(AiUiState.Idle)
    val aiTutorState: StateFlow<AiUiState<String>> = _aiTutorState.asStateFlow()

    private val _aiChatHistory = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiChatHistory: StateFlow<List<AiChatMessage>> = _aiChatHistory.asStateFlow()

    private val _aiNoteSummaryState = MutableStateFlow<AiUiState<String>>(AiUiState.Idle)
    val aiNoteSummaryState: StateFlow<AiUiState<String>> = _aiNoteSummaryState.asStateFlow()

    private val _aiQuizGenState = MutableStateFlow<AiUiState<Pair<String, List<CloudQuizQuestion>>>>(AiUiState.Idle)
    val aiQuizGenState: StateFlow<AiUiState<Pair<String, List<CloudQuizQuestion>>>> = _aiQuizGenState.asStateFlow()

    private val _aiInsightsState = MutableStateFlow<AiUiState<String>>(AiUiState.Idle)
    val aiInsightsState: StateFlow<AiUiState<String>> = _aiInsightsState.asStateFlow()

    private val _aiNoteDraftState = MutableStateFlow<AiUiState<String>>(AiUiState.Idle)
    val aiNoteDraftState: StateFlow<AiUiState<String>> = _aiNoteDraftState.asStateFlow()

    private var aiTutorJob: Job? = null
    private var aiSummaryJob: Job? = null
    private var aiDraftJob: Job? = null
    private var aiInsightsJob: Job? = null

    fun warmUpAi() {
        viewModelScope.launch {
            aiRepository.warmUp()
        }
    }

    fun clearAiChat() {
        aiTutorJob?.cancel()
        _aiChatHistory.value = emptyList()
        _aiTutorState.value = AiUiState.Idle
    }

    fun askAiTutor(prompt: String, subject: String, grade: String) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) return
        val role = (myProfile.value as? UiState.Success)?.data?.role ?: "LEARNER"
        val userMsgId = "u_${System.currentTimeMillis()}"
        val priorHistory = _aiChatHistory.value.zipWithNext()
            .filter { (a, b) -> a.isUser && !b.isUser }
            .map { (a, b) -> a.text to b.text }
            .takeLast(AiRepository.MAX_HISTORY_TURNS)

        _aiChatHistory.value = _aiChatHistory.value + AiChatMessage(
            id = userMsgId,
            isUser = true,
            text = cleanPrompt,
            subject = subject,
            hasImage = false
        )

        aiTutorJob?.cancel()
        aiTutorJob = viewModelScope.launch {
            aiRepository.streamStudyAssistant(
                uid = currentUserId,
                prompt = cleanPrompt,
                subject = subject,
                grade = grade,
                roleLabel = role,
                conversationHistory = priorHistory
            ).collect { state ->
                if (state is AiUiState.Success) {
                    _aiChatHistory.value = _aiChatHistory.value + AiChatMessage(
                        id = "m_${System.currentTimeMillis()}",
                        isUser = false,
                        text = state.data,
                        subject = subject,
                        sources = state.sources
                    )
                    _aiTutorState.value = AiUiState.Idle
                } else {
                    _aiTutorState.value = state
                }
            }
        }
    }

    fun summarizeStudyResourceWithAi(resource: CloudStudyResource) {
        aiSummaryJob?.cancel()
        aiSummaryJob = viewModelScope.launch {
            val prompt = "Summarize these ${resource.grade} ${resource.subject} notes titled '${resource.title}' " +
                "into 4 concise bullet points, key formulas/terms, and 2 quick self-check questions:\n\n${resource.content.take(2400)}"
            aiRepository.streamStudyAssistant(
                uid = currentUserId,
                prompt = prompt,
                subject = resource.subject,
                grade = resource.grade,
                roleLabel = "LEARNER"
            ).collect { state -> _aiNoteSummaryState.value = state }
        }
    }

    fun clearNoteSummary() {
        aiSummaryJob?.cancel()
        _aiNoteSummaryState.value = AiUiState.Idle
    }

    fun generateAiQuiz(topic: String, subject: String, grade: String, questionCount: Int = 5) {
        viewModelScope.launch {
            _aiQuizGenState.value = AiUiState.Loading
            val res = aiRepository.generateStructuredQuiz(currentUserId, topic, subject, grade, questionCount)
            res.onSuccess { pair ->
                _aiQuizGenState.value = AiUiState.Success(pair)
            }.onFailure { err ->
                _aiQuizGenState.value = AiUiState.Error(err.localizedMessage ?: "Quiz generation failed")
            }
        }
    }

    fun resetAiQuizGen() {
        _aiQuizGenState.value = AiUiState.Idle
    }

    fun draftLessonNoteWithAi(topic: String, subject: String, grade: String) {
        aiDraftJob?.cancel()
        aiDraftJob = viewModelScope.launch {
            val prompt = "Write concise Ugandan CBC secondary school revision notes for $grade $subject on '$topic'. " +
                "Include: Learning Objectives, Core Concepts, 1 Worked Example, and Key Takeaways. Plain clear formatting."
            aiRepository.streamOneShotText(
                uid = currentUserId,
                prompt = prompt
            ).collect { state -> _aiNoteDraftState.value = state }
        }
    }

    fun generateRoleInsightsWithAi(scopeLabel: String, contextSummary: String) {
        aiInsightsJob?.cancel()
        aiInsightsJob = viewModelScope.launch {
            val prompt = "You are BHSS Smart ($scopeLabel). Analyze this live school data and give 4 concrete, actionable recommendations:\n\n$contextSummary"
            aiRepository.streamOneShotText(
                uid = currentUserId,
                prompt = prompt
            ).collect { state -> _aiInsightsState.value = state }
        }
    }

    private companion object {
        const val TAG = "SchoolViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
