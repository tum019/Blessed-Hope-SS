package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

const val BHSS_SCHOOL_CODE = "BHSS_NAKASEKE"
const val BOOTSTRAPPED_ADMIN_EMAIL = "tumdevy@gmail.com"
const val ACTIVE_LIVE_SESSION_ID = "active_live_class"
const val SCHOOL_CONFIG_DOC_ID = "main"
const val ONLINE_HEARTBEAT_WINDOW_MS = 180_000L

@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val role: String = "LEARNER", // "LEARNER", "TEACHER", "PARENT", "ADMIN"
    val grade: String = "Senior 4",
    val schoolPayCode: String = "",
    val phone: String = "",
    val assignedSubject: String = "Physics",
    val assignedSubjects: List<String> = emptyList(),
    val assignedClasses: List<String> = emptyList(),
    val linkedChildren: List<String> = emptyList(),
    val inviteCode: String? = null,
    @get:PropertyName("isBlocked")
    @set:PropertyName("isBlocked")
    var isBlocked: Boolean = false,
    @get:PropertyName("isOnline")
    @set:PropertyName("isOnline")
    var isOnline: Boolean = false,
    val schoolCode: String = BHSS_SCHOOL_CODE,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class DirectoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val role: String = "LEARNER",
    val grade: String = "Senior 4",
    val assignedSubject: String = "",
    val assignedSubjects: List<String> = emptyList(),
    val assignedClasses: List<String> = emptyList(),
    val points: Long = 0L,
    val badges: List<String> = emptyList(),
    @get:PropertyName("isBlocked")
    @set:PropertyName("isBlocked")
    var isBlocked: Boolean = false,
    @get:PropertyName("isOnline")
    @set:PropertyName("isOnline")
    var isOnline: Boolean = false,
    val schoolCode: String = BHSS_SCHOOL_CODE,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

fun isUserPresenceActive(
    isOnline: Boolean,
    lastSeenAt: Timestamp?,
    updatedAt: Timestamp? = null,
    nowMillis: Long = System.currentTimeMillis()
): Boolean {
    if (!isOnline) return false
    val seenMs = (lastSeenAt ?: updatedAt)?.toDate()?.time ?: return true
    return (nowMillis - seenMs) <= ONLINE_HEARTBEAT_WINDOW_MS
}

fun DirectoryEntry.isCurrentlyOnline(nowMillis: Long = System.currentTimeMillis()): Boolean =
    isUserPresenceActive(isOnline = isOnline, lastSeenAt = lastSeenAt, updatedAt = updatedAt, nowMillis = nowMillis)

fun UserProfile.isCurrentlyOnline(nowMillis: Long = System.currentTimeMillis()): Boolean =
    isUserPresenceActive(isOnline = isOnline, lastSeenAt = lastSeenAt, updatedAt = updatedAt, nowMillis = nowMillis)

@IgnoreExtraProperties
data class InviteCode(
    @DocumentId val code: String = "",
    val role: String = "TEACHER",
    val label: String = "",
    val active: Boolean = true,
    val createdByUid: String = "",
    val schoolCode: String = BHSS_SCHOOL_CODE,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class RoleRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val requestedRole: String = "TEACHER",
    val subject: String = "Physics",
    val assignedSubjects: List<String> = emptyList(),
    val assignedClasses: List<String> = emptyList(),
    val note: String = "",
    val status: String = "PENDING", // "PENDING", "APPROVED", "REJECTED"
    val schoolCode: String = BHSS_SCHOOL_CODE,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CloudStudyResource(
    @DocumentId val id: String = "",
    val title: String = "",
    val subject: String = "",
    val grade: String = "",
    val content: String = "",
    val estimatedReadTime: String = "10 mins",
    val authorUid: String = "",
    val authorName: String = "",
    val schoolCode: String = BHSS_SCHOOL_CODE,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CloudQuiz(
    @DocumentId val id: String = "",
    val title: String = "",
    val subject: String = "",
    val grade: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val questionCount: Long = 0L,
    val schoolCode: String = BHSS_SCHOOL_CODE,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CloudQuizQuestion(
    @DocumentId val id: String = "",
    val quizId: String = "",
    val questionText: String = "",
    val optionA: String = "",
    val optionB: String = "",
    val optionC: String = "",
    val optionD: String = "",
    val correctAnswer: String = "A",
    val schoolCode: String = BHSS_SCHOOL_CODE,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CloudQuizAttempt(
    @DocumentId val id: String = "",
    val studentUid: String = "",
    val studentName: String = "",
    val quizId: String = "",
    val quizTitle: String = "",
    val subject: String = "",
    val grade: String = "",
    val score: Long = 0L,
    val totalQuestions: Long = 1L,
    val schoolCode: String = BHSS_SCHOOL_CODE,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CloudHomework(
    @DocumentId val id: String = "",
    val title: String = "",
    val subject: String = "",
    val grade: String = "",
    val description: String = "",
    val dueDate: String = "",
    val authorUid: String = "",
    val postedByUser: String = "",
    val schoolCode: String = BHSS_SCHOOL_CODE,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CloudParentAlert(
    @DocumentId val id: String = "",
    val studentName: String = "",
    val targetGrade: String = "",
    val alertType: String = "GENERAL",
    val message: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val schoolCode: String = BHSS_SCHOOL_CODE,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CloudAttendanceRecord(
    @DocumentId val id: String = "",
    val studentName: String = "",
    val grade: String = "",
    val date: String = "",
    val status: String = "Present", // "Present", "Absent", "Late"
    val markedByUid: String = "",
    val schoolCode: String = BHSS_SCHOOL_CODE,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CloudFeeRecord(
    @DocumentId val id: String = "",
    val studentName: String = "",
    val grade: String = "",
    val totalRequired: Double = 0.0,
    val paidAmount: Double = 0.0,
    val lastPaymentDate: String = "",
    val updatedByUid: String = "",
    val schoolCode: String = BHSS_SCHOOL_CODE,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CloudClassMessage(
    @DocumentId val id: String = "",
    val subject: String = "",
    val grade: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val senderRole: String = "Learner",
    val messageText: String = "",
    val schoolCode: String = BHSS_SCHOOL_CODE,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CloudDirectMessage(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val receiverUid: String = "",
    val receiverName: String = "",
    val participantUids: List<String> = emptyList(),
    val text: String = "",
    val schoolCode: String = BHSS_SCHOOL_CODE,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CloudGalleryMedia(
    @DocumentId val id: String = "",
    val imageUrl: String = "",
    val description: String = "",
    val uploadedByUid: String = "",
    val uploadedBy: String = "",
    val schoolCode: String = BHSS_SCHOOL_CODE,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CloudSchoolEvent(
    @DocumentId val id: String = "",
    val title: String = "",
    val date: String = "",
    val type: String = "General",
    val description: String = "",
    val authorUid: String = "",
    val schoolCode: String = BHSS_SCHOOL_CODE,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CloudLiveSession(
    @DocumentId val id: String = "",
    @get:com.google.firebase.firestore.PropertyName("isLive")
    @set:com.google.firebase.firestore.PropertyName("isLive")
    var isLive: Boolean = false,
    val topic: String = "Electromagnetism & Induced Currents",
    val subject: String = "Physics",
    val grade: String = "Senior 4",
    val teacherUid: String = "",
    val teacherName: String = "",
    val quality: String = "720p (HD)",
    val audioMuted: Boolean = false,
    val videoMuted: Boolean = false,
    val screenSharing: Boolean = false,
    val screenShareOwnerUid: String = "",
    val screenShareOwnerName: String = "",
    val sharedScreenImage: String = "",
    val sharedScreenTitle: String = "",
    val muteAllStudents: Boolean = false,
    val meetingUrl: String = "",
    val meetingCode: String = "",
    val stageMode: String = "TILES", // "TILES", "WHITEBOARD", "SCREEN"
    val pinnedUid: String = "",
    val sessionNotice: String = "",
    val viewerCount: Long = 0L,
    val schoolCode: String = BHSS_SCHOOL_CODE,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CloudLiveParticipant(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionId: String = ACTIVE_LIVE_SESSION_ID,
    val displayName: String = "",
    val role: String = "LEARNER",
    val audioMuted: Boolean = true,
    val videoMuted: Boolean = true,
    val screenSharing: Boolean = false,
    val mutedByTeacher: Boolean = false,
    val handRaised: Boolean = false,
    val handRaisedAtMs: Long = 0L,
    val joined: Boolean = true,
    val schoolCode: String = BHSS_SCHOOL_CODE,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CloudTimetableSlot(
    @DocumentId val id: String = "",
    val grade: String = "Senior 4",
    val dayOfWeek: String = "Monday",
    val dayOrder: Int = 1,
    val startTime: String = "08:00",
    val endTime: String = "08:40",
    val periodLabel: String = "Lesson 1",
    val subject: String = "Mathematics",
    val teacherName: String = "BHSS Faculty",
    val room: String = "Senior 4 Classroom",
    val slotType: String = "LESSON", // "LESSON", "PRACTICAL", "BREAK", "LUNCH", "ASSEMBLY", "CO_CURRICULAR"
    val schoolCode: String = BHSS_SCHOOL_CODE,
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CloudLiveQuestion(
    @DocumentId val id: String = "",
    val sessionId: String = ACTIVE_LIVE_SESSION_ID,
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    val upvotes: Long = 0L,
    val schoolCode: String = BHSS_SCHOOL_CODE,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CloudWhiteboardStroke(
    @DocumentId val id: String = "",
    val sessionId: String = ACTIVE_LIVE_SESSION_ID,
    val authorUid: String = "",
    val colorHex: String = "#1E3A8A",
    val strokeWidth: Double = 6.0,
    val pointsEncoded: String = "",
    val schoolCode: String = BHSS_SCHOOL_CODE,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CloudSchoolConfig(
    @DocumentId val id: String = "",
    val subjects: List<String> = listOf(
        "English Language",
        "Mathematics",
        "Physics",
        "Chemistry",
        "Biology",
        "History & Political Education",
        "Geography",
        "CRE",
        "Entrepreneurship",
        "Agriculture",
        "Computer Studies",
        "Art and Design",
        "Luganda",
        "Kiswahili",
        "Physical Education"
    ),
    val classes: List<String> = listOf("Senior 1", "Senior 2", "Senior 3", "Senior 4", "Senior 5", "Senior 6"),
    val backgroundImageUrl: String = "",
    val schoolCode: String = BHSS_SCHOOL_CODE,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CloudParentLinkRequest(
    @DocumentId val id: String = "",
    val parentUid: String = "",
    val parentName: String = "",
    val parentEmail: String = "",
    val studentName: String = "",
    val studentClass: String = "",
    val matchedStudentUid: String = "",
    val matchedStudentName: String = "",
    val matchedStudentClass: String = "",
    val status: String = "PENDING", // "PENDING", "APPROVED", "REJECTED"
    val reviewedByUid: String = "",
    val schoolCode: String = BHSS_SCHOOL_CODE,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

fun UserProfile.effectiveSubjects(): List<String> =
    if (assignedSubjects.isNotEmpty()) assignedSubjects
    else assignedSubject.split(",").map { it.trim() }.filter { it.isNotBlank() }

fun UserProfile.effectiveClasses(): List<String> =
    if (assignedClasses.isNotEmpty()) assignedClasses
    else grade.split(",")
        .map { it.trim() }
        .filter { it.isNotBlank() && !it.equals("All Grades", ignoreCase = true) && !it.equals("Parent", ignoreCase = true) }

fun DirectoryEntry.effectiveSubjects(): List<String> =
    if (assignedSubjects.isNotEmpty()) assignedSubjects
    else assignedSubject.split(",").map { it.trim() }.filter { it.isNotBlank() }

fun DirectoryEntry.effectiveClasses(): List<String> =
    if (assignedClasses.isNotEmpty()) assignedClasses
    else grade.split(",")
        .map { it.trim() }
        .filter { it.isNotBlank() && !it.equals("All Grades", ignoreCase = true) && !it.equals("Parent", ignoreCase = true) }

fun RoleRequest.effectiveSubjects(): List<String> =
    if (assignedSubjects.isNotEmpty()) assignedSubjects
    else subject.split(",").map { it.trim() }.filter { it.isNotBlank() }

fun RoleRequest.effectiveClasses(): List<String> =
    assignedClasses.filter { it.isNotBlank() }

