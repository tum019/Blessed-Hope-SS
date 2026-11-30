package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.curriculum.CbcCurriculumCatalog
import com.example.data.database.SchoolDatabase
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.*
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID

class FirestoreSchoolRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val localDb: SchoolDatabase? = null
) {
    constructor(context: Context, localDb: SchoolDatabase? = null) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        auth = Firebase.auth,
        localDb = localDb
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> observeQuery(
        path: String,
        flowProvider: () -> Flow<List<T>>
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        emitAll(
            flowProvider().catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val toLog = firestoreError ?: (error as? Exception)
                if (toLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(toLog, OperationType.LIST, path)
                }
                throw error
            }
        )
    }

    // ------------------------------------------------------------------
    // User Profile & Role Onboarding
    // ------------------------------------------------------------------
    fun observeMyProfile(uid: String): Flow<UserProfile?> = flow {
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeMyRoleRequest(uid: String): Flow<RoleRequest?> = flow {
        val docRef = db.collection("role_requests").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(RoleRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun registerUserProfile(
        displayName: String,
        role: String,
        grade: String = "Senior 4",
        schoolPayCode: String = "",
        phone: String = "",
        assignedSubject: String = "",
        assignedSubjects: List<String> = emptyList(),
        assignedClasses: List<String> = emptyList(),
        linkedChildren: List<String> = emptyList(),
        inviteCode: String? = null
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val user = auth.currentUser
        val email = user?.email ?: ""
        val photoUrl = user?.photoUrl?.toString()
        val userRef = db.collection("users").document(uid)
        val dirRef = db.collection("school_directory").document(uid)
        val cleanSubjects = assignedSubjects.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(20)
        val cleanClasses = assignedClasses.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(20)
        val primarySubject = cleanSubjects.firstOrNull() ?: assignedSubject.trim()

        val userPayload = mutableMapOf<String, Any>(
            "userId" to uid,
            "displayName" to displayName.trim().take(80),
            "email" to email.take(160),
            "role" to role,
            "grade" to grade.take(40),
            "schoolPayCode" to schoolPayCode.trim().take(40),
            "phone" to phone.trim().take(30),
            "assignedSubject" to primarySubject.take(60),
            "assignedSubjects" to cleanSubjects,
            "assignedClasses" to cleanClasses,
            "linkedChildren" to if (role == "PARENT") emptyList() else linkedChildren.take(10),
            "isBlocked" to false,
            "isOnline" to true,
            "schoolCode" to BHSS_SCHOOL_CODE,
            "lastSeenAt" to FieldValue.serverTimestamp(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!photoUrl.isNullOrBlank()) {
            userPayload["photoUrl"] = photoUrl.take(500)
        }
        if (!inviteCode.isNullOrBlank()) {
            userPayload["inviteCode"] = inviteCode.trim().take(64)
        }

        val dirPayload = mapOf(
            "userId" to uid,
            "displayName" to displayName.trim().take(80),
            "role" to role,
            "grade" to grade.take(40),
            "assignedSubject" to primarySubject.take(60),
            "assignedSubjects" to cleanSubjects,
            "assignedClasses" to cleanClasses,
            "points" to 0L,
            "badges" to listOf("First Steps Badge"),
            "isBlocked" to false,
            "isOnline" to true,
            "schoolCode" to BHSS_SCHOOL_CODE,
            "lastSeenAt" to FieldValue.serverTimestamp(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        try {
            userRef.set(userPayload).await()
            dirRef.set(dirPayload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, userRef.path)
            throw e
        }
    }

    suspend fun updatePresenceAndSyncDirectory(profile: UserProfile, online: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        if (profile.userId != uid || profile.isBlocked) return
        val userRef = db.collection("users").document(uid)
        val dirRef = db.collection("school_directory").document(uid)
        try {
            val presenceUpdate = mapOf(
                "isOnline" to online,
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            userRef.update(presenceUpdate).await()
            val dirSnap = dirRef.get().await()
            if (dirSnap.exists()) {
                dirRef.update(presenceUpdate).await()
            } else {
                val cleanSubjects = profile.effectiveSubjects().take(20)
                val cleanClasses = profile.effectiveClasses().take(20)
                dirRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to profile.displayName.ifBlank { "Member" }.take(80),
                        "role" to profile.role,
                        "grade" to profile.grade.ifBlank { if (profile.role == "PARENT") "Parent" else "Senior 4" }.take(40),
                        "assignedSubject" to (cleanSubjects.firstOrNull() ?: profile.assignedSubject).take(60),
                        "assignedSubjects" to cleanSubjects,
                        "assignedClasses" to cleanClasses,
                        "points" to 0L,
                        "badges" to listOf("First Steps Badge"),
                        "isBlocked" to false,
                        "isOnline" to online,
                        "schoolCode" to BHSS_SCHOOL_CODE,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Presence", "Presence sync skipped for $uid: ${e.message}")
        }
    }

    suspend fun submitTeacherRoleRequest(
        displayName: String,
        subject: String,
        assignedSubjects: List<String> = emptyList(),
        assignedClasses: List<String> = emptyList(),
        note: String
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val email = auth.currentUser?.email ?: ""
        val reqRef = db.collection("role_requests").document(uid)
        val cleanSubjects = assignedSubjects.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(20)
        val cleanClasses = assignedClasses.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(20)
        val primarySubject = cleanSubjects.firstOrNull() ?: subject.trim().ifBlank { "Physics" }
        val payload = mapOf(
            "userId" to uid,
            "displayName" to displayName.trim().take(80),
            "email" to email.take(160),
            "requestedRole" to "TEACHER",
            "subject" to primarySubject.take(60),
            "assignedSubjects" to cleanSubjects.ifEmpty { listOf(primarySubject) },
            "assignedClasses" to cleanClasses,
            "note" to note.trim().take(300),
            "status" to "PENDING",
            "schoolCode" to BHSS_SCHOOL_CODE,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            reqRef.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, reqRef.path)
            throw e
        }
    }

    fun observeParentLinkRequests(role: String, parentUid: String): Flow<List<CloudParentLinkRequest>> =
        observeQuery("parent_link_requests") {
            val col = db.collection("parent_link_requests")
            val query = if (role == "ADMIN") {
                col.whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            } else {
                col.whereEqualTo("parentUid", parentUid)
            }
            query.snapshots().map { snap ->
                snap.toObjects(CloudParentLinkRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        }

    suspend fun submitParentLinkRequest(
        parentName: String,
        studentName: String,
        studentClass: String
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val email = auth.currentUser?.email ?: ""
        val cleanStudent = studentName.trim().take(80)
        val cleanClass = studentClass.trim().take(40)
        require(cleanStudent.isNotBlank()) { "Please enter the learner's full name." }
        require(cleanClass.isNotBlank()) { "Please select the learner's class." }

        val id = "plr_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val ref = db.collection("parent_link_requests").document(id)
        val payload = mapOf(
            "parentUid" to uid,
            "parentName" to parentName.trim().ifBlank { "Parent" }.take(80),
            "parentEmail" to email.take(160),
            "studentName" to cleanStudent,
            "studentClass" to cleanClass,
            "status" to "PENDING",
            "reviewedByUid" to "",
            "schoolCode" to BHSS_SCHOOL_CODE,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            ref.set(payload).await()
            id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            throw e
        }
    }

    suspend fun approveParentLinkRequest(
        request: CloudParentLinkRequest,
        selectedLearner: DirectoryEntry
    ): Result<Unit> = runCatching {
        val adminUid = requireUserId()
        require(selectedLearner.userId.isNotBlank()) {
            "Select an existing student from the school database before approving."
        }
        require(selectedLearner.role == "LEARNER") {
            "Only registered student (LEARNER) accounts can be attached to a parent."
        }
        val reqRef = db.collection("parent_link_requests").document(request.id)
        val parentRef = db.collection("users").document(request.parentUid)
        val learnerDirRef = db.collection("school_directory").document(selectedLearner.userId)
        try {
            val learnerSnap = learnerDirRef.get().await()
            require(learnerSnap.exists()) {
                "Selected student account does not exist in the school database."
            }
            require(learnerSnap.getString("role") == "LEARNER") {
                "Selected account is not a registered learner."
            }
            require(learnerSnap.getBoolean("isBlocked") != true) {
                "Selected student account is currently blocked."
            }
            val verifiedName = learnerSnap.getString("displayName")?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: selectedLearner.displayName.trim()
            val verifiedClass = learnerSnap.getString("grade")?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: selectedLearner.grade.trim()

            val parentSnap = parentRef.get().await()
            val existingChildren = (parentSnap.get("linkedChildren") as? List<*>)
                ?.filterIsInstance<String>()
                .orEmpty()
            val updatedChildren = if (existingChildren.any { it.equals(verifiedName, ignoreCase = true) }) {
                existingChildren
            } else {
                (existingChildren + verifiedName).take(10)
            }
            val batch = db.batch()
            batch.update(
                reqRef,
                mapOf(
                    "status" to "APPROVED",
                    "reviewedByUid" to adminUid,
                    "matchedStudentUid" to selectedLearner.userId,
                    "matchedStudentName" to verifiedName,
                    "matchedStudentClass" to verifiedClass,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (parentSnap.exists()) {
                batch.update(
                    parentRef,
                    mapOf(
                        "linkedChildren" to updatedChildren,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reqRef.path)
            throw e
        }
    }

    suspend fun rejectParentLinkRequest(requestId: String): Result<Unit> = runCatching {
        val adminUid = requireUserId()
        val reqRef = db.collection("parent_link_requests").document(requestId)
        try {
            reqRef.update(
                mapOf(
                    "status" to "REJECTED",
                    "reviewedByUid" to adminUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reqRef.path)
            throw e
        }
    }

    suspend fun awardMyPoints(pointsToAdd: Long, extraBadge: String? = null) {
        val uid = requireUserId()
        val dirRef = db.collection("school_directory").document(uid)
        try {
            val snap = dirRef.get().await()
            if (!snap.exists()) return
            val entry = snap.toObject(DirectoryEntry::class.java) ?: return
            val newPoints = (entry.points + pointsToAdd).coerceAtMost(1_000_000L)
            val badges = entry.badges.toMutableList()
            if (!badges.contains("First Steps Badge")) badges.add("First Steps Badge")
            if (!extraBadge.isNullOrBlank() && !badges.contains(extraBadge) && badges.size < 25) {
                badges.add(extraBadge)
            }
            if (newPoints >= 1500L && !badges.contains("Class Expert Badge") && badges.size < 25) {
                badges.add("Class Expert Badge")
            }
            dirRef.update(
                mapOf(
                    "points" to newPoints,
                    "badges" to badges.take(25),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, dirRef.path)
        }
    }

    // ------------------------------------------------------------------
    // Directory, Invites, Role Requests & Admin Controls
    // ------------------------------------------------------------------
    fun observeSchoolDirectory(): Flow<List<DirectoryEntry>> = observeQuery("school_directory") {
        db.collection("school_directory")
            .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            .snapshots()
            .map { it.toObjects(DirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    }

    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> = observeQuery("users") {
        db.collection("users")
            .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            .snapshots()
            .map { it.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    }

    fun observeInvites(): Flow<List<InviteCode>> = observeQuery("invites") {
        db.collection("invites")
            .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            .snapshots()
            .map { it.toObjects(InviteCode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    }

    fun observePendingRoleRequests(): Flow<List<RoleRequest>> = observeQuery("role_requests") {
        db.collection("role_requests")
            .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            .snapshots()
            .map { it.toObjects(RoleRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    }

    suspend fun createTeacherInvite(code: String, label: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val cleanCode = code.trim().uppercase().replace(" ", "-")
        require(cleanCode.matches(Regex("^[A-Za-z0-9_\\-]+$"))) {
            "Invite code may only contain letters, numbers, '-' or '_'."
        }
        val ref = db.collection("invites").document(cleanCode)
        val payload = mapOf(
            "role" to "TEACHER",
            "label" to label.trim().ifBlank { "BHSS Faculty" }.take(80),
            "active" to true,
            "createdByUid" to uid,
            "schoolCode" to BHSS_SCHOOL_CODE,
            "createdAt" to FieldValue.serverTimestamp()
        )
        try {
            ref.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            throw e
        }
    }

    suspend fun revokeInvite(code: String): Result<Unit> = runCatching {
        requireUserId()
        val ref = db.collection("invites").document(code)
        try {
            ref.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            throw e
        }
    }

    suspend fun approveTeacherRequest(request: RoleRequest): Result<Unit> = runCatching {
        requireUserId()
        val reqRef = db.collection("role_requests").document(request.userId)
        val userRef = db.collection("users").document(request.userId)
        val dirRef = db.collection("school_directory").document(request.userId)
        val subjects = request.effectiveSubjects().ifEmpty { listOf(request.subject.ifBlank { "Physics" }) }.take(20)
        val classes = request.effectiveClasses().take(20)
        val primarySubject = subjects.firstOrNull() ?: request.subject
        val gradeSummary = classes.firstOrNull() ?: "Assigned Classes"
        try {
            val batch = db.batch()
            batch.update(
                reqRef,
                mapOf("status" to "APPROVED", "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.set(
                userRef,
                mapOf(
                    "userId" to request.userId,
                    "displayName" to request.displayName,
                    "email" to request.email,
                    "role" to "TEACHER",
                    "grade" to gradeSummary,
                    "schoolPayCode" to "",
                    "phone" to "",
                    "assignedSubject" to primarySubject,
                    "assignedSubjects" to subjects,
                    "assignedClasses" to classes,
                    "linkedChildren" to emptyList<String>(),
                    "isBlocked" to false,
                    "schoolCode" to BHSS_SCHOOL_CODE,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
            batch.set(
                dirRef,
                mapOf(
                    "userId" to request.userId,
                    "displayName" to request.displayName,
                    "role" to "TEACHER",
                    "grade" to gradeSummary,
                    "assignedSubject" to primarySubject,
                    "assignedSubjects" to subjects,
                    "assignedClasses" to classes,
                    "points" to 0L,
                    "badges" to listOf("Verified Faculty"),
                    "isBlocked" to false,
                    "schoolCode" to BHSS_SCHOOL_CODE,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reqRef.path)
            throw e
        }
    }

    suspend fun rejectTeacherRequest(userId: String): Result<Unit> = runCatching {
        requireUserId()
        val reqRef = db.collection("role_requests").document(userId)
        try {
            reqRef.update(
                mapOf("status" to "REJECTED", "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reqRef.path)
            throw e
        }
    }

    suspend fun adminUpdateDirectoryMember(
        targetUid: String,
        role: String? = null,
        assignedSubject: String? = null,
        assignedSubjects: List<String>? = null,
        assignedClasses: List<String>? = null,
        grade: String? = null,
        isBlocked: Boolean? = null
    ): Result<Unit> = runCatching {
        requireUserId()
        val userRef = db.collection("users").document(targetUid)
        val dirRef = db.collection("school_directory").document(targetUid)
        val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
        if (role != null) {
            updates["role"] = role
            if (role.equals("ADMIN", ignoreCase = true)) {
                if (grade == null && assignedClasses == null) updates["grade"] = "All Grades"
                if (isBlocked == null) updates["isBlocked"] = false
            }
        }
        if (assignedSubjects != null) {
            val cleanSubs = assignedSubjects.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(20)
            updates["assignedSubjects"] = cleanSubs
            updates["assignedSubject"] = (assignedSubject ?: cleanSubs.firstOrNull().orEmpty()).take(60)
        } else if (assignedSubject != null) {
            updates["assignedSubject"] = assignedSubject.take(60)
        }
        if (assignedClasses != null) {
            val cleanClasses = assignedClasses.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(20)
            updates["assignedClasses"] = cleanClasses
            updates["grade"] = (grade ?: cleanClasses.firstOrNull() ?: "Assigned Classes").take(40)
        } else if (grade != null) {
            updates["grade"] = grade.take(40)
        }
        if (isBlocked != null) updates["isBlocked"] = isBlocked

        try {
            val userSnapDoc = userRef.get().await()
            val targetEmail = userSnapDoc.getString("email").orEmpty()
            val callerEmail = auth.currentUser?.email.orEmpty()
            if (targetEmail.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) &&
                !callerEmail.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
            ) {
                throw IllegalArgumentException("The Head Administrator account cannot be modified or blocked.")
            }
            val dirSnap = dirRef.get().await()
            val batch = db.batch()
            batch.update(userRef, updates)
            if (dirSnap.exists()) {
                batch.update(dirRef, updates)
            } else {
                val userSnap = userSnapDoc.toObject(UserProfile::class.java)
                if (userSnap != null) {
                    val mergedSubjects = assignedSubjects ?: userSnap.effectiveSubjects()
                    val mergedClasses = assignedClasses ?: userSnap.effectiveClasses()
                    batch.set(
                        dirRef,
                        mapOf(
                            "userId" to targetUid,
                            "displayName" to userSnap.displayName.ifBlank { "Member" }.take(80),
                            "role" to (role ?: userSnap.role),
                            "grade" to (grade ?: userSnap.grade).take(40),
                            "assignedSubject" to (assignedSubject ?: mergedSubjects.firstOrNull() ?: userSnap.assignedSubject).take(60),
                            "assignedSubjects" to mergedSubjects.take(20),
                            "assignedClasses" to mergedClasses.take(20),
                            "points" to 0L,
                            "badges" to listOf("First Steps Badge"),
                            "isBlocked" to (isBlocked ?: userSnap.isBlocked),
                            "isOnline" to userSnap.isOnline,
                            "schoolCode" to BHSS_SCHOOL_CODE,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            throw e
        }
    }

    suspend fun switchOwnRoleForAdmin(targetRole: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val email = auth.currentUser?.email ?: ""
        require(email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)) {
            "Only the school administrator can switch portal views."
        }
        val safeRole = targetRole.uppercase().takeIf {
            it in listOf("ADMIN", "TEACHER", "LEARNER", "PARENT")
        } ?: "ADMIN"
        val defaultGrade = when (safeRole) {
            "ADMIN", "TEACHER" -> "All Grades"
            "PARENT" -> "Parent"
            else -> "Senior 4"
        }
        val userRef = db.collection("users").document(uid)
        val dirRef = db.collection("school_directory").document(uid)
        val displayName = auth.currentUser?.displayName?.ifBlank { "Head Administrator" } ?: "Head Administrator"
        try {
            val userSnap = userRef.get().await()
            val dirSnap = dirRef.get().await()
            if (!userSnap.exists()) {
                registerUserProfile(
                    displayName = displayName,
                    role = safeRole,
                    grade = defaultGrade
                ).getOrThrow()
            } else {
                userRef.update(
                    mapOf(
                        "role" to safeRole,
                        "grade" to defaultGrade,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (dirSnap.exists()) {
                    dirRef.update(
                        mapOf(
                            "role" to safeRole,
                            "grade" to defaultGrade,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            throw e
        }
    }

    // ------------------------------------------------------------------
    // School Config (Dynamic Subjects & Classes)
    // ------------------------------------------------------------------
    fun observeSchoolConfig(): Flow<CloudSchoolConfig?> = observeQuery("school_config") {
        db.collection("school_config")
            .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            .snapshots()
            .map { snap ->
                snap.toObjects(CloudSchoolConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
    }.map { it.firstOrNull() }

    suspend fun updateSchoolConfig(
        subjects: List<String>,
        classes: List<String>,
        backgroundImageUrl: String = ""
    ): Result<Unit> = runCatching {
        requireUserId()
        val ref = db.collection("school_config").document(SCHOOL_CONFIG_DOC_ID)
        try {
            ref.set(
                mapOf(
                    "subjects" to subjects.distinct().take(40),
                    "classes" to classes.distinct().take(20),
                    "backgroundImageUrl" to backgroundImageUrl.take(490000),
                    "schoolCode" to BHSS_SCHOOL_CODE,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            throw e
        }
    }

    // ------------------------------------------------------------------
    // Study Resources (Cloud Sync + Local Room Offline Cache)
    // ------------------------------------------------------------------
    fun observeStudyResources(): Flow<List<CloudStudyResource>> = observeQuery("study_resources") {
        db.collection("study_resources")
            .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            .snapshots()
            .map { snap ->
                snap.toObjects(CloudStudyResource::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.subject + it.title }
            }
    }

    fun observeOfflineCachedResources(): Flow<List<StudyResource>>? =
        localDb?.studyResourceDao()?.getAllResources()

    suspend fun cacheResourceOffline(resource: CloudStudyResource, downloaded: Boolean): Boolean {
        val dao = localDb?.studyResourceDao() ?: return false
        val rawHash = "${resource.id}:${resource.subject}:${resource.title}".hashCode() and 0x7FFFFFFF
        val localId = if (rawHash == 0) 1 else rawHash
        withContext(Dispatchers.IO) {
            dao.insertResource(
                StudyResource(
                    id = localId,
                    title = resource.title,
                    subject = resource.subject,
                    grade = resource.grade,
                    content = resource.content,
                    isDownloaded = downloaded,
                    estimatedReadTime = resource.estimatedReadTime
                )
            )
        }
        if (downloaded) {
            runCatching { awardMyPoints(150L, "Dedicated Reader Badge") }
        }
        return true
    }

    suspend fun addStudyResource(
        title: String,
        subject: String,
        grade: String,
        content: String,
        authorName: String
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val id = "res_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val ref = db.collection("study_resources").document(id)
        val estMins = (content.split(" ").size / 150).coerceAtLeast(2)
        val payload = mapOf(
            "title" to title.trim().take(160),
            "subject" to subject.trim().take(60),
            "grade" to grade.trim().take(40),
            "content" to content.trim().take(50000),
            "estimatedReadTime" to "$estMins mins",
            "authorUid" to uid,
            "authorName" to authorName.ifBlank { "BHSS Faculty" }.take(80),
            "schoolCode" to BHSS_SCHOOL_CODE,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            ref.set(payload).await()
            id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            throw e
        }
    }

    // ------------------------------------------------------------------
    // Quizzes, Questions & Attempts
    // ------------------------------------------------------------------
    fun observeQuizzes(): Flow<List<CloudQuiz>> = observeQuery("quizzes") {
        db.collection("quizzes")
            .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            .snapshots()
            .map { snap ->
                snap.toObjects(CloudQuiz::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    suspend fun getQuestionsForQuiz(quizId: String): List<CloudQuizQuestion> {
        requireUserId()
        val path = "quizzes/$quizId/questions"
        return try {
            val cloudQuestions = db.collection("quizzes").document(quizId).collection("questions")
                .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
                .get()
                .await()
                .toObjects(CloudQuizQuestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            if (cloudQuestions.isNotEmpty()) {
                cloudQuestions
            } else {
                CbcCurriculumCatalog.getQuestionsForBundledQuiz(quizId).orEmpty()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val bundled = CbcCurriculumCatalog.getQuestionsForBundledQuiz(quizId)
            if (!bundled.isNullOrEmpty()) return bundled
            handleFirestoreError(e, OperationType.LIST, path)
            throw e
        }
    }

    suspend fun createQuizWithQuestions(
        title: String,
        subject: String,
        grade: String,
        authorName: String,
        questions: List<CloudQuizQuestion>
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val quizId = "quiz_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val quizRef = db.collection("quizzes").document(quizId)
        try {
            val batch = db.batch()
            batch.set(
                quizRef,
                mapOf(
                    "title" to title.trim().take(160),
                    "subject" to subject.trim().take(60),
                    "grade" to grade.trim().take(40),
                    "authorUid" to uid,
                    "authorName" to authorName.ifBlank { "BHSS Faculty" }.take(80),
                    "questionCount" to questions.size,
                    "schoolCode" to BHSS_SCHOOL_CODE,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            questions.forEachIndexed { idx, q ->
                val qId = "q_${idx + 1}_${UUID.randomUUID().toString().replace("-", "").take(8)}"
                val qRef = quizRef.collection("questions").document(qId)
                batch.set(
                    qRef,
                    mapOf(
                        "quizId" to quizId,
                        "questionText" to q.questionText.trim().take(600),
                        "optionA" to q.optionA.trim().take(300),
                        "optionB" to q.optionB.trim().take(300),
                        "optionC" to q.optionC.trim().take(300),
                        "optionD" to q.optionD.trim().take(300),
                        "correctAnswer" to q.correctAnswer,
                        "schoolCode" to BHSS_SCHOOL_CODE,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            quizId
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, quizRef.path)
            throw e
        }
    }

    suspend fun deleteQuiz(quizId: String): Result<Unit> = runCatching {
        requireUserId()
        val quizRef = db.collection("quizzes").document(quizId)
        try {
            val qs = quizRef.collection("questions")
                .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
                .get()
                .await()
            val batch = db.batch()
            qs.documents.forEach { batch.delete(it.reference) }
            batch.delete(quizRef)
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, quizRef.path)
            throw e
        }
    }

    fun observeQuizAttempts(role: String, studentUid: String, linkedChildren: List<String>): Flow<List<CloudQuizAttempt>> =
        observeQuery("quiz_attempts") {
            val col = db.collection("quiz_attempts")
            val query = when (role) {
                "TEACHER", "ADMIN" -> col.whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
                "PARENT" -> if (linkedChildren.isNotEmpty()) {
                    col.whereIn("studentName", linkedChildren.take(10))
                } else {
                    col.whereEqualTo("studentUid", studentUid)
                }
                else -> col.whereEqualTo("studentUid", studentUid)
            }
            query.snapshots().map { snap ->
                snap.toObjects(CloudQuizAttempt::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        }

    suspend fun submitQuizAttempt(
        studentName: String,
        quizId: String,
        quizTitle: String,
        subject: String,
        grade: String,
        score: Int,
        totalQuestions: Int
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val id = "att_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val ref = db.collection("quiz_attempts").document(id)
        try {
            ref.set(
                mapOf(
                    "studentUid" to uid,
                    "studentName" to studentName.ifBlank { "Student" }.take(80),
                    "quizId" to quizId,
                    "quizTitle" to quizTitle.take(160),
                    "subject" to subject.take(60),
                    "grade" to grade.take(40),
                    "score" to score,
                    "totalQuestions" to totalQuestions.coerceAtLeast(1),
                    "schoolCode" to BHSS_SCHOOL_CODE,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val isPerfect = score == totalQuestions && totalQuestions > 0
            awardMyPoints(
                (score * 100L) + (if (isPerfect) 200L else 0L),
                if (isPerfect) "Star Scholar Badge" else null
            )
            id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            throw e
        }
    }

    // ------------------------------------------------------------------
    // Homework, Alerts, Attendance, Fees, Events
    // ------------------------------------------------------------------
    fun observeHomeworks(): Flow<List<CloudHomework>> = observeQuery("homeworks") {
        db.collection("homeworks")
            .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            .snapshots()
            .map { snap ->
                snap.toObjects(CloudHomework::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    suspend fun postHomework(
        title: String,
        subject: String,
        grade: String,
        description: String,
        dueDate: String,
        authorName: String
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val hwId = "hw_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val alertId = "al_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val hwRef = db.collection("homeworks").document(hwId)
        val alertRef = db.collection("parent_alerts").document(alertId)
        try {
            val batch = db.batch()
            batch.set(
                hwRef,
                mapOf(
                    "title" to title.trim().take(160),
                    "subject" to subject.trim().take(60),
                    "grade" to grade.trim().take(40),
                    "description" to description.trim().take(4000),
                    "dueDate" to dueDate.trim().take(60),
                    "authorUid" to uid,
                    "postedByUser" to authorName.ifBlank { "Teacher" }.take(80),
                    "schoolCode" to BHSS_SCHOOL_CODE,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                alertRef,
                mapOf(
                    "studentName" to "All $grade Students",
                    "targetGrade" to grade,
                    "alertType" to "HOMEWORK STATUS",
                    "message" to "New homework assigned for $grade in $subject: '$title' due on $dueDate.",
                    "authorUid" to uid,
                    "authorName" to authorName.ifBlank { "Teacher" }.take(80),
                    "schoolCode" to BHSS_SCHOOL_CODE,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, hwRef.path)
            throw e
        }
    }

    fun observeParentAlerts(): Flow<List<CloudParentAlert>> = observeQuery("parent_alerts") {
        db.collection("parent_alerts")
            .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            .snapshots()
            .map { snap ->
                snap.toObjects(CloudParentAlert::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    suspend fun sendParentAlert(
        studentName: String,
        targetGrade: String,
        alertType: String,
        message: String,
        authorName: String
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val id = "al_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val ref = db.collection("parent_alerts").document(id)
        try {
            ref.set(
                mapOf(
                    "studentName" to studentName.trim().take(80),
                    "targetGrade" to targetGrade.trim().take(40),
                    "alertType" to alertType.trim().take(40),
                    "message" to message.trim().take(1000),
                    "authorUid" to uid,
                    "authorName" to authorName.ifBlank { "Staff" }.take(80),
                    "schoolCode" to BHSS_SCHOOL_CODE,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            throw e
        }
    }

    fun observeAttendance(
        role: String,
        displayName: String,
        linkedChildren: List<String>
    ): Flow<List<CloudAttendanceRecord>> = observeQuery("attendance_records") {
        val col = db.collection("attendance_records")
        val query = when (role) {
            "TEACHER", "ADMIN" -> col.whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            "PARENT" -> if (linkedChildren.isNotEmpty()) {
                col.whereIn("studentName", linkedChildren.take(10))
            } else {
                col.whereEqualTo("studentName", displayName)
            }
            else -> col.whereEqualTo("studentName", displayName)
        }
        query.snapshots().map { snap ->
            snap.toObjects(CloudAttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.date }
        }
    }

    suspend fun markAttendance(
        studentName: String,
        grade: String,
        date: String,
        status: String
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val safeKey = "${studentName}_${date}".replace(Regex("[^A-Za-z0-9_\\-]"), "_").take(100)
        val ref = db.collection("attendance_records").document(safeKey)
        try {
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "status" to status,
                        "grade" to grade,
                        "markedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "studentName" to studentName.trim().take(80),
                        "grade" to grade.trim().take(40),
                        "date" to date.trim().take(20),
                        "status" to status,
                        "markedByUid" to uid,
                        "schoolCode" to BHSS_SCHOOL_CODE,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            throw e
        }
    }

    fun observeFeeRecords(
        role: String,
        displayName: String,
        linkedChildren: List<String>
    ): Flow<List<CloudFeeRecord>> = observeQuery("fee_records") {
        val col = db.collection("fee_records")
        val query = when (role) {
            "ADMIN" -> col.whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            "PARENT" -> if (linkedChildren.isNotEmpty()) {
                col.whereIn("studentName", linkedChildren.take(10))
            } else {
                col.whereEqualTo("studentName", displayName)
            }
            "LEARNER" -> col.whereEqualTo("studentName", displayName)
            else -> col.whereEqualTo("studentName", "__none__")
        }
        query.snapshots().map { snap ->
            snap.toObjects(CloudFeeRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
    }

    suspend fun upsertFeeRecord(
        studentName: String,
        grade: String,
        totalRequired: Double,
        paidAmount: Double,
        lastPaymentDate: String
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val id = "fee_${studentName.replace(Regex("[^A-Za-z0-9_\\-]"), "_").take(80)}"
        val ref = db.collection("fee_records").document(id)
        try {
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "grade" to grade,
                        "totalRequired" to totalRequired,
                        "paidAmount" to paidAmount,
                        "lastPaymentDate" to lastPaymentDate,
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "studentName" to studentName.trim().take(80),
                        "grade" to grade.trim().take(40),
                        "totalRequired" to totalRequired,
                        "paidAmount" to paidAmount,
                        "lastPaymentDate" to lastPaymentDate.take(40),
                        "updatedByUid" to uid,
                        "schoolCode" to BHSS_SCHOOL_CODE,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            throw e
        }
    }

    fun observeSchoolEvents(): Flow<List<CloudSchoolEvent>> = observeQuery("school_events") {
        db.collection("school_events")
            .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            .snapshots()
            .map { snap ->
                snap.toObjects(CloudSchoolEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.date }
            }
    }

    suspend fun addSchoolEvent(title: String, date: String, type: String, description: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val id = "ev_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val ref = db.collection("school_events").document(id)
        try {
            ref.set(
                mapOf(
                    "title" to title.trim().take(120),
                    "date" to date.trim().take(60),
                    "type" to type.trim().take(40),
                    "description" to description.trim().take(500),
                    "authorUid" to uid,
                    "schoolCode" to BHSS_SCHOOL_CODE,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            throw e
        }
    }

    suspend fun deleteSchoolEvent(eventId: String): Result<Unit> = runCatching {
        requireUserId()
        val ref = db.collection("school_events").document(eventId)
        try {
            ref.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            throw e
        }
    }

    // ------------------------------------------------------------------
    // Classroom Messages, Direct Messages & Gallery
    // ------------------------------------------------------------------
    fun observeClassMessages(subject: String, grade: String): Flow<List<CloudClassMessage>> = observeQuery("class_messages") {
        db.collection("class_messages")
            .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            .whereEqualTo("subject", subject)
            .whereEqualTo("grade", grade)
            .snapshots()
            .map { snap ->
                snap.toObjects(CloudClassMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.seconds ?: 0L }
            }
    }

    fun observeAllClassMessages(): Flow<List<CloudClassMessage>> = observeQuery("class_messages") {
        db.collection("class_messages")
            .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            .snapshots()
            .map { snap ->
                snap.toObjects(CloudClassMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    suspend fun deleteClassMessage(messageId: String): Result<Unit> = runCatching {
        requireUserId()
        val ref = db.collection("class_messages").document(messageId)
        try {
            ref.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            throw e
        }
    }

    suspend fun sendClassMessage(
        subject: String,
        grade: String,
        senderName: String,
        senderRole: String,
        messageText: String
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val id = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val ref = db.collection("class_messages").document(id)
        try {
            ref.set(
                mapOf(
                    "subject" to subject.take(60),
                    "grade" to grade.take(40),
                    "senderUid" to uid,
                    "senderName" to senderName.ifBlank { "Member" }.take(80),
                    "senderRole" to senderRole,
                    "messageText" to messageText.trim().take(2000),
                    "schoolCode" to BHSS_SCHOOL_CODE,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            throw e
        }
    }

    fun observeDirectMessages(myUid: String): Flow<List<CloudDirectMessage>> = observeQuery("direct_messages") {
        db.collection("direct_messages")
            .whereArrayContains("participantUids", myUid)
            .snapshots()
            .map { snap ->
                snap.toObjects(CloudDirectMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.seconds ?: 0L }
            }
    }

    suspend fun sendDirectMessage(
        senderName: String,
        receiverUid: String,
        receiverName: String,
        text: String
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val id = "dm_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val ref = db.collection("direct_messages").document(id)
        try {
            ref.set(
                mapOf(
                    "senderUid" to uid,
                    "senderName" to senderName.ifBlank { "User" }.take(80),
                    "receiverUid" to receiverUid,
                    "receiverName" to receiverName.take(80),
                    "participantUids" to listOf(uid, receiverUid).distinct().let {
                        if (it.size == 1) listOf(uid, receiverUid) else it
                    },
                    "text" to text.trim().take(2000),
                    "schoolCode" to BHSS_SCHOOL_CODE,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            throw e
        }
    }

    fun observeGalleryMedia(): Flow<List<CloudGalleryMedia>> = observeQuery("gallery_media") {
        db.collection("gallery_media")
            .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            .snapshots()
            .map { snap ->
                snap.toObjects(CloudGalleryMedia::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    suspend fun addGalleryMedia(imageUrl: String, description: String, uploadedBy: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val id = "gal_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val ref = db.collection("gallery_media").document(id)
        try {
            ref.set(
                mapOf(
                    "imageUrl" to imageUrl.take(490000),
                    "description" to description.trim().take(500),
                    "uploadedByUid" to uid,
                    "uploadedBy" to uploadedBy.ifBlank { "Member" }.take(80),
                    "schoolCode" to BHSS_SCHOOL_CODE,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            throw e
        }
    }

    suspend fun deleteGalleryMedia(mediaId: String): Result<Unit> = runCatching {
        requireUserId()
        val ref = db.collection("gallery_media").document(mediaId)
        try {
            ref.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            throw e
        }
    }

    // ------------------------------------------------------------------
    // Live Classroom, Q&A & Collaborative Whiteboard
    // ------------------------------------------------------------------
    fun observeLiveSession(): Flow<CloudLiveSession?> = observeQuery("live_sessions") {
        db.collection("live_sessions")
            .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            .snapshots()
            .map { snap ->
                snap.toObjects(CloudLiveSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
    }.map { list -> list.firstOrNull { it.id == ACTIVE_LIVE_SESSION_ID } }

    suspend fun upsertLiveSession(
        isLive: Boolean,
        topic: String,
        subject: String,
        grade: String,
        teacherName: String,
        quality: String,
        audioMuted: Boolean,
        videoMuted: Boolean,
        viewerCount: Long,
        screenSharing: Boolean = false,
        screenShareOwnerUid: String = "",
        screenShareOwnerName: String = "",
        sharedScreenImage: String = "",
        sharedScreenTitle: String = "",
        muteAllStudents: Boolean = false,
        meetingUrl: String = "",
        meetingCode: String = "",
        stageMode: String = "TILES",
        pinnedUid: String = "",
        sessionNotice: String = ""
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val ref = db.collection("live_sessions").document(ACTIVE_LIVE_SESSION_ID)
        try {
            val resolvedCode = if (isLive) {
                meetingCode.ifBlank { "BHSS-${grade.filter { it.isLetterOrDigit() }.take(4).uppercase().ifBlank { "LIVE" }}-2026" }
            } else {
                ""
            }
            ref.set(
                mapOf(
                    "isLive" to isLive,
                    "topic" to topic.ifBlank { "Live Class" }.take(160),
                    "subject" to subject.take(60),
                    "grade" to grade.take(40),
                    "teacherUid" to uid,
                    "teacherName" to teacherName.ifBlank { "Teacher" }.take(80),
                    "quality" to quality.take(30),
                    "audioMuted" to audioMuted,
                    "videoMuted" to videoMuted,
                    "screenSharing" to screenSharing,
                    "screenShareOwnerUid" to screenShareOwnerUid.take(128),
                    "screenShareOwnerName" to screenShareOwnerName.take(80),
                    "sharedScreenImage" to sharedScreenImage.take(455000),
                    "sharedScreenTitle" to sharedScreenTitle.take(160),
                    "muteAllStudents" to muteAllStudents,
                    "meetingUrl" to meetingUrl.trim().take(400),
                    "meetingCode" to resolvedCode.take(40),
                    "stageMode" to if (stageMode in listOf("TILES", "WHITEBOARD", "SCREEN")) stageMode else "TILES",
                    "pinnedUid" to pinnedUid.take(128),
                    "sessionNotice" to sessionNotice.take(300),
                    "viewerCount" to viewerCount.coerceAtLeast(0L),
                    "schoolCode" to BHSS_SCHOOL_CODE,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            throw e
        }
    }

    suspend fun updateLiveStageSettings(
        stageMode: String? = null,
        pinnedUid: String? = null,
        meetingUrl: String? = null,
        sessionNotice: String? = null
    ): Result<Unit> = runCatching {
        requireUserId()
        val ref = db.collection("live_sessions").document(ACTIVE_LIVE_SESSION_ID)
        val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
        if (stageMode != null && stageMode in listOf("TILES", "WHITEBOARD", "SCREEN")) {
            updates["stageMode"] = stageMode
        }
        if (pinnedUid != null) updates["pinnedUid"] = pinnedUid.take(128)
        if (meetingUrl != null) updates["meetingUrl"] = meetingUrl.trim().take(400)
        if (sessionNotice != null) updates["sessionNotice"] = sessionNotice.trim().take(300)
        try {
            ref.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            throw e
        }
    }

    suspend fun toggleLiveAudioVideo(audioMuted: Boolean, videoMuted: Boolean): Result<Unit> = runCatching {
        requireUserId()
        val ref = db.collection("live_sessions").document(ACTIVE_LIVE_SESSION_ID)
        try {
            ref.update(
                mapOf(
                    "audioMuted" to audioMuted,
                    "videoMuted" to videoMuted,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            throw e
        }
    }

    suspend fun updateLiveScreenShare(
        sharing: Boolean,
        ownerName: String,
        sharedImage: String = "",
        sharedTitle: String = ""
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val ref = db.collection("live_sessions").document(ACTIVE_LIVE_SESSION_ID)
        try {
            ref.update(
                mapOf(
                    "screenSharing" to sharing,
                    "screenShareOwnerUid" to if (sharing) uid else "",
                    "screenShareOwnerName" to if (sharing) ownerName.ifBlank { "Presenter" }.take(80) else "",
                    "sharedScreenImage" to if (sharing) sharedImage.take(455000) else "",
                    "sharedScreenTitle" to if (sharing) sharedTitle.take(160) else "",
                    "stageMode" to if (sharing) "SCREEN" else "TILES",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            throw e
        }
    }

    suspend fun toggleMuteAllStudentsInLive(muteAll: Boolean): Result<Unit> = runCatching {
        requireUserId()
        val sessionRef = db.collection("live_sessions").document(ACTIVE_LIVE_SESSION_ID)
        try {
            val participantsSnap = db.collection("live_participants")
                .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
                .get()
                .await()
            val batch = db.batch()
            batch.update(
                sessionRef,
                mapOf(
                    "muteAllStudents" to muteAll,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            participantsSnap.documents.forEach { doc ->
                val role = doc.getString("role") ?: "LEARNER"
                if (role != "TEACHER" && role != "ADMIN") {
                    batch.update(
                        doc.reference,
                        mapOf(
                            "mutedByTeacher" to muteAll,
                            "audioMuted" to if (muteAll) true else (doc.getBoolean("audioMuted") ?: true),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, sessionRef.path)
            throw e
        }
    }

    fun observeLiveParticipants(): Flow<List<CloudLiveParticipant>> = observeQuery("live_participants") {
        db.collection("live_participants")
            .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            .snapshots()
            .map { snap ->
                snap.toObjects(CloudLiveParticipant::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.sessionId == ACTIVE_LIVE_SESSION_ID && it.joined }
                    .sortedWith(
                        compareByDescending<CloudLiveParticipant> { it.handRaised }
                            .thenBy { if (it.role == "TEACHER" || it.role == "ADMIN") 0 else 1 }
                            .thenBy { it.displayName }
                    )
            }
    }

    suspend fun upsertMyLiveParticipantState(
        displayName: String,
        role: String,
        audioMuted: Boolean,
        videoMuted: Boolean,
        screenSharing: Boolean,
        joined: Boolean = true,
        handRaised: Boolean? = null
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val participantId = "${ACTIVE_LIVE_SESSION_ID}_$uid"
        val ref = db.collection("live_participants").document(participantId)
        try {
            val snap = ref.get().await()
            val lockedByTeacher = snap.exists() && (snap.getBoolean("mutedByTeacher") == true)
            val safeAudioMuted = if (lockedByTeacher) true else audioMuted
            val existingRaised = if (snap.exists()) (snap.getBoolean("handRaised") == true) else false
            val existingRaisedAt = if (snap.exists()) (snap.getLong("handRaisedAtMs") ?: 0L) else 0L
            val nextRaised = if (!joined) false else (handRaised ?: existingRaised)
            val nextRaisedAt = when {
                !joined || !nextRaised -> 0L
                nextRaised && !existingRaised -> System.currentTimeMillis()
                else -> existingRaisedAt
            }
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "displayName" to displayName.ifBlank { "Member" }.take(80),
                        "role" to role,
                        "audioMuted" to safeAudioMuted,
                        "videoMuted" to videoMuted,
                        "screenSharing" to screenSharing,
                        "handRaised" to nextRaised,
                        "handRaisedAtMs" to nextRaisedAt,
                        "joined" to joined,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "sessionId" to ACTIVE_LIVE_SESSION_ID,
                        "displayName" to displayName.ifBlank { "Member" }.take(80),
                        "role" to role,
                        "audioMuted" to safeAudioMuted,
                        "videoMuted" to videoMuted,
                        "screenSharing" to screenSharing,
                        "mutedByTeacher" to false,
                        "handRaised" to nextRaised,
                        "handRaisedAtMs" to nextRaisedAt,
                        "joined" to joined,
                        "schoolCode" to BHSS_SCHOOL_CODE,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            throw e
        }
    }

    suspend fun toggleMuteStudentInLive(targetUid: String, muted: Boolean): Result<Unit> = runCatching {
        requireUserId()
        val participantId = "${ACTIVE_LIVE_SESSION_ID}_$targetUid"
        val ref = db.collection("live_participants").document(participantId)
        try {
            val updates = mutableMapOf<String, Any>(
                "mutedByTeacher" to muted,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (muted) {
                updates["audioMuted"] = true
            }
            ref.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            throw e
        }
    }

    suspend fun lowerParticipantHand(targetUid: String): Result<Unit> = runCatching {
        requireUserId()
        val ref = db.collection("live_participants").document("${ACTIVE_LIVE_SESSION_ID}_$targetUid")
        ref.update(
            mapOf(
                "handRaised" to false,
                "handRaisedAtMs" to 0L,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun lowerAllHandsInLive(): Result<Unit> = runCatching {
        requireUserId()
        val snap = db.collection("live_participants")
            .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            .get()
            .await()
        val batch = db.batch()
        snap.documents.forEach { doc ->
            if (doc.getBoolean("handRaised") == true) {
                batch.update(
                    doc.reference,
                    mapOf(
                        "handRaised" to false,
                        "handRaisedAtMs" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }
        batch.commit().await()
    }

    suspend fun removeLiveParticipant(targetUid: String): Result<Unit> = runCatching {
        requireUserId()
        val ref = db.collection("live_participants").document("${ACTIVE_LIVE_SESSION_ID}_$targetUid")
        ref.update(
            mapOf(
                "joined" to false,
                "handRaised" to false,
                "handRaisedAtMs" to 0L,
                "audioMuted" to true,
                "videoMuted" to true,
                "screenSharing" to false,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    // ------------------------------------------------------------------
    // School Timetable (Admin Managed, Teacher & Student Views)
    // ------------------------------------------------------------------
    fun observeSchoolTimetable(): Flow<List<CloudTimetableSlot>> = observeQuery("school_timetable") {
        db.collection("school_timetable")
            .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            .snapshots()
            .map { snap ->
                snap.toObjects(CloudTimetableSlot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareBy<CloudTimetableSlot> { it.grade }
                            .thenBy { it.dayOrder }
                            .thenBy { it.startTime }
                    )
            }
    }

    suspend fun upsertTimetableSlot(slot: CloudTimetableSlot): Result<Unit> = runCatching {
        val uid = requireUserId()
        val slotId = slot.id.takeIf { it.isNotBlank() && it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) }
            ?: "tt_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val ref = db.collection("school_timetable").document(slotId)
        val dayOrder = com.example.data.curriculum.UgandaCbcTimetableDraft.dayOrderFor(slot.dayOfWeek)
        try {
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "grade" to slot.grade.trim().ifBlank { "Senior 4" }.take(40),
                        "dayOfWeek" to slot.dayOfWeek.trim().ifBlank { "Monday" },
                        "dayOrder" to dayOrder,
                        "startTime" to slot.startTime.trim().take(10),
                        "endTime" to slot.endTime.trim().take(10),
                        "periodLabel" to slot.periodLabel.trim().ifBlank { "Lesson" }.take(40),
                        "subject" to slot.subject.trim().ifBlank { "General Studies" }.take(80),
                        "teacherName" to slot.teacherName.trim().take(80),
                        "room" to slot.room.trim().take(60),
                        "slotType" to slot.slotType.ifBlank { "LESSON" },
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "grade" to slot.grade.trim().ifBlank { "Senior 4" }.take(40),
                        "dayOfWeek" to slot.dayOfWeek.trim().ifBlank { "Monday" },
                        "dayOrder" to dayOrder,
                        "startTime" to slot.startTime.trim().take(10),
                        "endTime" to slot.endTime.trim().take(10),
                        "periodLabel" to slot.periodLabel.trim().ifBlank { "Lesson" }.take(40),
                        "subject" to slot.subject.trim().ifBlank { "General Studies" }.take(80),
                        "teacherName" to slot.teacherName.trim().take(80),
                        "room" to slot.room.trim().take(60),
                        "slotType" to slot.slotType.ifBlank { "LESSON" },
                        "schoolCode" to BHSS_SCHOOL_CODE,
                        "updatedByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            throw e
        }
    }

    suspend fun batchPublishTimetable(grade: String, slots: List<CloudTimetableSlot>): Result<Unit> = runCatching {
        val uid = requireUserId()
        val targetGrade = grade.trim().ifBlank { "Senior 4" }
        try {
            val existing = db.collection("school_timetable")
                .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
                .get()
                .await()
                .documents
                .filter { it.getString("grade").equals(targetGrade, ignoreCase = true) }

            existing.chunked(400).forEach { chunk ->
                val deleteBatch = db.batch()
                chunk.forEach { deleteBatch.delete(it.reference) }
                deleteBatch.commit().await()
            }

            slots.chunked(400).forEach { chunk ->
                val writeBatch = db.batch()
                chunk.forEach { slot ->
                    val slotId = slot.id.takeIf { it.isNotBlank() && it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) }
                        ?: "tt_${UUID.randomUUID().toString().replace("-", "").take(14)}"
                    val ref = db.collection("school_timetable").document(slotId)
                    writeBatch.set(
                        ref,
                        mapOf(
                            "grade" to targetGrade.take(40),
                            "dayOfWeek" to slot.dayOfWeek,
                            "dayOrder" to com.example.data.curriculum.UgandaCbcTimetableDraft.dayOrderFor(slot.dayOfWeek),
                            "startTime" to slot.startTime.take(10),
                            "endTime" to slot.endTime.take(10),
                            "periodLabel" to slot.periodLabel.take(40),
                            "subject" to slot.subject.take(80),
                            "teacherName" to slot.teacherName.take(80),
                            "room" to slot.room.take(60),
                            "slotType" to slot.slotType,
                            "schoolCode" to BHSS_SCHOOL_CODE,
                            "updatedByUid" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                writeBatch.commit().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "school_timetable")
            throw e
        }
    }

    suspend fun deleteTimetableSlot(slotId: String): Result<Unit> = runCatching {
        requireUserId()
        val ref = db.collection("school_timetable").document(slotId)
        try {
            ref.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            throw e
        }
    }

    suspend fun clearClassTimetable(grade: String): Result<Unit> = runCatching {
        requireUserId()
        val targetGrade = grade.trim()
        try {
            val existing = db.collection("school_timetable")
                .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
                .get()
                .await()
                .documents
                .filter { it.getString("grade").equals(targetGrade, ignoreCase = true) }
            if (existing.isEmpty()) return@runCatching
            existing.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "school_timetable")
            throw e
        }
    }

    suspend fun adjustLiveViewerCount(delta: Long) {
        val ref = db.collection("live_sessions").document(ACTIVE_LIVE_SESSION_ID)
        try {
            val snap = ref.get().await()
            if (!snap.exists()) return
            val current = snap.getLong("viewerCount") ?: 0L
            val updated = (current + delta).coerceIn(0L, 10000L)
            ref.update(
                mapOf(
                    "viewerCount" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
        }
    }

    fun observeLiveQuestions(): Flow<List<CloudLiveQuestion>> = observeQuery("live_questions") {
        db.collection("live_questions")
            .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            .snapshots()
            .map { snap ->
                snap.toObjects(CloudLiveQuestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.upvotes }
            }
    }

    suspend fun addLiveQuestion(senderName: String, text: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val id = "lq_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val ref = db.collection("live_questions").document(id)
        try {
            ref.set(
                mapOf(
                    "sessionId" to ACTIVE_LIVE_SESSION_ID,
                    "senderUid" to uid,
                    "senderName" to senderName.ifBlank { "Student" }.take(80),
                    "text" to text.trim().take(500),
                    "upvotes" to 0L,
                    "schoolCode" to BHSS_SCHOOL_CODE,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            throw e
        }
    }

    suspend fun upvoteLiveQuestion(questionId: String): Result<Unit> = runCatching {
        requireUserId()
        val ref = db.collection("live_questions").document(questionId)
        try {
            ref.update("upvotes", FieldValue.increment(1L)).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            throw e
        }
    }

    fun observeWhiteboardStrokes(): Flow<List<CloudWhiteboardStroke>> = observeQuery("whiteboard_strokes") {
        db.collection("whiteboard_strokes")
            .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            .snapshots()
            .map { snap ->
                snap.toObjects(CloudWhiteboardStroke::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.seconds ?: 0L }
            }
    }

    suspend fun addWhiteboardStroke(
        colorHex: String,
        strokeWidth: Float,
        pointsEncoded: String
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val id = "wb_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val ref = db.collection("whiteboard_strokes").document(id)
        try {
            ref.set(
                mapOf(
                    "sessionId" to ACTIVE_LIVE_SESSION_ID,
                    "authorUid" to uid,
                    "colorHex" to colorHex.take(16),
                    "strokeWidth" to strokeWidth.toDouble(),
                    "pointsEncoded" to pointsEncoded.take(20000),
                    "schoolCode" to BHSS_SCHOOL_CODE,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            throw e
        }
    }

    suspend fun clearWhiteboard(): Result<Unit> = runCatching {
        requireUserId()
        val snap = db.collection("whiteboard_strokes")
            .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
            .get()
            .await()
        val batch = db.batch()
        snap.documents.forEach { batch.delete(it.reference) }
        batch.commit().await()
    }

    // ------------------------------------------------------------------
    // Staff Seed Helper (Idempotent CBC 15-Subject Catalog Seeding)
    // ------------------------------------------------------------------
    suspend fun seedSchoolIfEmpty(role: String, displayName: String) {
        if (role != "ADMIN" && role != "TEACHER") return
        val uid = requireUserId()
        val authorLabel = displayName.ifBlank { "BHSS Faculty" }.take(80)
        try {
            val existingResIds = db.collection("study_resources")
                .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
                .get()
                .await()
                .documents
                .map { it.id }
                .toSet()

            val existingQuizIds = db.collection("quizzes")
                .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
                .get()
                .await()
                .documents
                .map { it.id }
                .toSet()

            val existingHwIds = db.collection("homeworks")
                .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
                .get()
                .await()
                .documents
                .map { it.id }
                .toSet()

            for (pack in CbcCurriculumCatalog.subjectPacks) {
                val res = pack.resource
                if (!existingResIds.contains(res.id)) {
                    val estMins = (res.content.split(" ").size / 130).coerceAtLeast(3)
                    db.collection("study_resources").document(res.id).set(
                        mapOf(
                            "title" to res.title.take(160),
                            "subject" to res.subject.take(60),
                            "grade" to res.grade.take(40),
                            "content" to res.content.take(50000),
                            "estimatedReadTime" to "$estMins mins",
                            "authorUid" to uid,
                            "authorName" to res.authorName.ifBlank { authorLabel }.take(80),
                            "schoolCode" to BHSS_SCHOOL_CODE,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }

                val quiz = pack.quizPack.quiz
                val questions = pack.quizPack.questions
                if (!existingQuizIds.contains(quiz.id)) {
                    val quizRef = db.collection("quizzes").document(quiz.id)
                    val batch = db.batch()
                    batch.set(
                        quizRef,
                        mapOf(
                            "title" to quiz.title.take(160),
                            "subject" to quiz.subject.take(60),
                            "grade" to quiz.grade.take(40),
                            "authorUid" to uid,
                            "authorName" to quiz.authorName.ifBlank { authorLabel }.take(80),
                            "questionCount" to questions.size,
                            "schoolCode" to BHSS_SCHOOL_CODE,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    questions.forEach { q ->
                        val qRef = quizRef.collection("questions").document(q.id)
                        batch.set(
                            qRef,
                            mapOf(
                                "quizId" to quiz.id,
                                "questionText" to q.questionText.take(600),
                                "optionA" to q.optionA.take(300),
                                "optionB" to q.optionB.take(300),
                                "optionC" to q.optionC.take(300),
                                "optionD" to q.optionD.take(300),
                                "correctAnswer" to q.correctAnswer,
                                "schoolCode" to BHSS_SCHOOL_CODE,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    batch.commit().await()
                }

                val hw = pack.homework
                if (!existingHwIds.contains(hw.id)) {
                    db.collection("homeworks").document(hw.id).set(
                        mapOf(
                            "title" to hw.title.take(160),
                            "subject" to hw.subject.take(60),
                            "grade" to hw.grade.take(40),
                            "description" to hw.description.take(4000),
                            "dueDate" to hw.dueDate.take(60),
                            "authorUid" to uid,
                            "postedByUser" to hw.postedByUser.ifBlank { authorLabel }.take(80),
                            "schoolCode" to BHSS_SCHOOL_CODE,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            val existingEvents = db.collection("school_events")
                .whereEqualTo("schoolCode", BHSS_SCHOOL_CODE)
                .limit(1)
                .get()
                .await()
            if (existingEvents.isEmpty) {
                addSchoolEvent(
                    title = "End of Term CBC Innovation & Science Fair",
                    date = "Dec 04, 2026",
                    type = "Exam",
                    description = "School-wide exhibition across Science, Art & Design, Agriculture, and ICT at Nakaseke Main Hall."
                )
            }

            if (role == "ADMIN") {
                val cfgRef = db.collection("school_config").document(SCHOOL_CONFIG_DOC_ID)
                val cfgSnap = cfgRef.get().await()
                val existingSubjects = (cfgSnap.get("subjects") as? List<*>)
                    ?.filterIsInstance<String>()
                    .orEmpty()
                val existingClasses = (cfgSnap.get("classes") as? List<*>)
                    ?.filterIsInstance<String>()
                    .orEmpty()
                val mergedSubjects = (CbcCurriculumCatalog.compulsorySubjects + existingSubjects)
                    .map { if (it == "English") "English Language" else it }
                    .distinct()
                    .take(40)
                val mergedClasses = (CbcCurriculumCatalog.defaultClasses + existingClasses)
                    .distinct()
                    .take(20)
                val existingBgUrl = cfgSnap.getString("backgroundImageUrl") ?: ""
                if (!cfgSnap.exists() || existingSubjects.size < mergedSubjects.size) {
                    updateSchoolConfig(
                        subjects = mergedSubjects,
                        classes = mergedClasses,
                        backgroundImageUrl = existingBgUrl
                    )
                }

                val defaultInvite = db.collection("invites").document("BHSS-TEACH-2026").get().await()
                if (!defaultInvite.exists()) {
                    createTeacherInvite("BHSS-TEACH-2026", "Faculty Onboarding Code")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("FirestoreSeed", "Seed skipped or partial for $uid: ${e.message}")
        }
    }
}
