package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.data.model.CloudQuizQuestion
import com.example.data.model.DirectoryEntry
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.UUID

class SchoolRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun studentOnboarding_and_selfPromotionBlocked() = runBlocking {
        val suffix = UUID.randomUUID().toString().take(8)
        val studentUid = signInTestUser("student_$suffix@bhss.edu")
        val repo = FirestoreSchoolRepository(firestore, auth)

        val ok = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.registerUserProfile(
                displayName = "Sarah Namukasa",
                role = "LEARNER",
                grade = "Senior 4",
                schoolPayCode = "SP-2026-01"
            )
        }
        assertTrue("Student onboarding should succeed: ${ok.exceptionOrNull()}", ok.isSuccess)

        val profile = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeMyProfile(studentUid).first { it != null }
        }
        assertNotNull(profile)
        assertEquals("LEARNER", profile?.role)

        val badUid = signInTestUser("rogue_$suffix@bhss.edu")
        val rogueRepo = FirestoreSchoolRepository(firestore, auth)
        val escalated = withTimeout(DEFAULT_TIMEOUT_MS) {
            rogueRepo.registerUserProfile(
                displayName = "Rogue User $badUid",
                role = "ADMIN"
            )
        }
        assertTrue("Non-admin self-promotion to ADMIN must fail", escalated.isFailure)
        val fsEx = escalated.exceptionOrNull()?.unwrapFirestoreException()
        assertNotNull("Expected FirebaseFirestoreException", fsEx)
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx?.code)
    }

    @Test
    fun adminCreatesInvite_teacherOnboardsAndPublishesQuizAndResource() = runBlocking {
        val suffix = UUID.randomUUID().toString().take(8)
        val inviteCode = "INV_${suffix.uppercase()}"

        signInTestUser(BOOTSTRAPPED_ADMIN_EMAIL, verifyEmail = true)
        val adminRepo = FirestoreSchoolRepository(firestore, auth)
        val inviteRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.createTeacherInvite(inviteCode, "Physics Faculty")
        }
        assertTrue("Admin should create invite: ${inviteRes.exceptionOrNull()}", inviteRes.isSuccess)

        val teacherUid = signInTestUser("teacher_$suffix@bhss.edu")
        val teacherRepo = FirestoreSchoolRepository(firestore, auth)
        val teacherOnboard = withTimeout(DEFAULT_TIMEOUT_MS) {
            teacherRepo.registerUserProfile(
                displayName = "Mr. Kato",
                role = "TEACHER",
                grade = "All Grades",
                assignedSubject = "Physics",
                inviteCode = inviteCode
            )
        }
        assertTrue("Teacher with valid invite should onboard: ${teacherOnboard.exceptionOrNull()}", teacherOnboard.isSuccess)

        val resCreate = withTimeout(DEFAULT_TIMEOUT_MS) {
            teacherRepo.addStudyResource(
                title = "Electromagnetism $suffix",
                subject = "Physics",
                grade = "Senior 4",
                content = "Faraday law of electromagnetic induction.",
                authorName = "Mr. Kato"
            )
        }
        assertTrue("Teacher should publish study resource: ${resCreate.exceptionOrNull()}", resCreate.isSuccess)

        val quizCreate = withTimeout(DEFAULT_TIMEOUT_MS) {
            teacherRepo.createQuizWithQuestions(
                title = "Waves Quiz $suffix",
                subject = "Physics",
                grade = "Senior 4",
                authorName = "Mr. Kato",
                questions = listOf(
                    CloudQuizQuestion(
                        questionText = "Unit of frequency?",
                        optionA = "Hertz",
                        optionB = "Newton",
                        optionC = "Joule",
                        optionD = "Watt",
                        correctAnswer = "A"
                    )
                )
            )
        }
        assertTrue("Teacher should publish quiz batch: ${quizCreate.exceptionOrNull()}", quizCreate.isSuccess)

        val quizId = quizCreate.getOrThrow()
        val questions = withTimeout(DEFAULT_TIMEOUT_MS) {
            teacherRepo.getQuestionsForQuiz(quizId)
        }
        assertEquals(1, questions.size)

        // Student submits quiz attempt and earns points, but cannot view another student's attempt
        val student1Uid = signInTestUser("learner1_$suffix@bhss.edu")
        val student1Repo = FirestoreSchoolRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            student1Repo.registerUserProfile(displayName = "Learner One", role = "LEARNER", grade = "Senior 4")
        }
        val attemptRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            student1Repo.submitQuizAttempt(
                studentName = "Learner One",
                quizId = quizId,
                quizTitle = "Waves Quiz $suffix",
                subject = "Physics",
                grade = "Senior 4",
                score = 1,
                totalQuestions = 1
            )
        }
        assertTrue("Student should record quiz attempt: ${attemptRes.exceptionOrNull()}", attemptRes.isSuccess)

        val attemptId = attemptRes.getOrThrow()
        val student2Uid = signInTestUser("learner2_$suffix@bhss.edu")
        val student2Repo = FirestoreSchoolRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            student2Repo.registerUserProfile(displayName = "Learner Two", role = "LEARNER", grade = "Senior 4")
        }
        assertTrue(student1Uid != student2Uid && teacherUid.isNotEmpty())

        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                student2Repo.observeMyProfile(student1Uid).first()
            }
            fail("Cross-user profile read should be denied")
        } catch (e: Exception) {
            val fsEx = e.unwrapFirestoreException()
            assertNotNull("Expected FirebaseFirestoreException, got $e", fsEx)
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx?.code)
        }

        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("quiz_attempts").document(attemptId).get().await()
            }
            fail("Cross-user quiz attempt read should be denied")
        } catch (e: Exception) {
            val fsEx = e.unwrapFirestoreException()
            assertNotNull("Expected FirebaseFirestoreException for quiz_attempts, got $e", fsEx)
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx?.code)
        }
    }

    @Test
    fun unauthenticatedCaller_rejectedWithPermissionDenied() = runBlocking {
        auth.signOut()
        val repo = FirestoreSchoolRepository(firestore, auth)

        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                repo.observeStudyResources().first()
            }
            fail("Unauthenticated query should fail")
        } catch (e: Exception) {
            // Note: observeQuery requires signed-in user; verify direct Firestore query also fails
        }

        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                firestore.collection("study_resources")
                    .whereEqualTo("schoolCode", "BHSS_NAKASEKE")
                    .get()
                    .await()
            }
            fail("Direct unauthenticated Firestore query must fail with PERMISSION_DENIED")
        } catch (e: Exception) {
            val fsEx = e.unwrapFirestoreException()
            assertNotNull("Expected FirebaseFirestoreException, got $e", fsEx)
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx?.code)
        }
    }

    @Test
    fun galleryUpload_isAdminOnly_andLearnersTeachersAreViewers() = runBlocking {
        val suffix = UUID.randomUUID().toString().take(8)
        val inviteCode = "GAL_${suffix.uppercase()}"

        val adminUid = signInTestUser(BOOTSTRAPPED_ADMIN_EMAIL, verifyEmail = true)
        val adminRepo = FirestoreSchoolRepository(firestore, auth)
        if (!firestore.collection("users").document(adminUid).get().await().exists()) {
            adminRepo.registerUserProfile(displayName = "Head Admin", role = "ADMIN").getOrThrow()
        }
        adminRepo.createTeacherInvite(inviteCode, "Arts Dept").getOrThrow()

        signInTestUser("gal_learner_$suffix@bhss.edu")
        val learnerRepo = FirestoreSchoolRepository(firestore, auth)
        learnerRepo.registerUserProfile(displayName = "Learner Viewer", role = "LEARNER", grade = "Senior 3").getOrThrow()
        val learnerUpload = withTimeout(DEFAULT_TIMEOUT_MS) {
            learnerRepo.addGalleryMedia("data:image/jpeg;base64,/9j/4AAQ", "Campus walk", "Learner Viewer")
        }
        assertTrue("Learner gallery upload must be denied", learnerUpload.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            learnerUpload.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        signInTestUser("gal_teacher_$suffix@bhss.edu")
        val teacherRepo = FirestoreSchoolRepository(firestore, auth)
        teacherRepo.registerUserProfile(
            displayName = "Teacher Viewer",
            role = "TEACHER",
            grade = "Senior 3",
            assignedSubject = "History",
            inviteCode = inviteCode
        ).getOrThrow()
        val teacherUpload = withTimeout(DEFAULT_TIMEOUT_MS) {
            teacherRepo.addGalleryMedia("data:image/jpeg;base64,/9j/4AAQ", "Lab photo", "Teacher Viewer")
        }
        assertTrue("Teacher gallery upload must be denied", teacherUpload.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            teacherUpload.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        signInTestUser(BOOTSTRAPPED_ADMIN_EMAIL, verifyEmail = true)
        val adminUpload = withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.addGalleryMedia("data:image/jpeg;base64,/9j/4AAQ", "Official Campus Photo", "Head Admin")
        }
        assertTrue("Admin gallery upload should succeed: ${adminUpload.exceptionOrNull()}", adminUpload.isSuccess)
    }

    @Test
    fun teacherAssignments_andSchoolBackground_restrictedToAdmin() = runBlocking {
        val suffix = UUID.randomUUID().toString().take(8)
        val inviteCode = "ASG_${suffix.uppercase()}"

        val adminUid = signInTestUser(BOOTSTRAPPED_ADMIN_EMAIL, verifyEmail = true)
        val adminRepo = FirestoreSchoolRepository(firestore, auth)
        if (!firestore.collection("users").document(adminUid).get().await().exists()) {
            adminRepo.registerUserProfile(displayName = "Head Admin", role = "ADMIN").getOrThrow()
        }
        adminRepo.createTeacherInvite(inviteCode, "Science Dept").getOrThrow()

        val teacherUid = signInTestUser("asg_teacher_$suffix@bhss.edu")
        val teacherRepo = FirestoreSchoolRepository(firestore, auth)
        teacherRepo.registerUserProfile(
            displayName = "Mr. Mugisha",
            role = "TEACHER",
            grade = "Senior 4",
            assignedSubject = "Physics",
            assignedSubjects = listOf("Physics"),
            assignedClasses = listOf("Senior 4"),
            inviteCode = inviteCode
        ).getOrThrow()

        // Teacher cannot self-mutate assignedSubjects or grade directly
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("users").document(teacherUid)
                    .update("assignedSubjects", listOf("Mathematics", "Biology"))
                    .await()
            }
            fail("Teacher self-reassigning subjects must fail with PERMISSION_DENIED")
        } catch (e: Exception) {
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, e.unwrapFirestoreException()?.code)
        }

        // Teacher cannot update school_config background image
        val teacherBgAttempt = withTimeout(DEFAULT_TIMEOUT_MS) {
            teacherRepo.updateSchoolConfig(
                subjects = listOf("Physics"),
                classes = listOf("Senior 4"),
                backgroundImageUrl = "data:image/jpeg;base64,/9j/4AAQ"
            )
        }
        assertTrue("Non-admin updateSchoolConfig must fail", teacherBgAttempt.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            teacherBgAttempt.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        // Admin CAN attach multiple subjects & classes to Teacher and set background photo
        signInTestUser(BOOTSTRAPPED_ADMIN_EMAIL, verifyEmail = true)
        val adminAssign = withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.adminUpdateDirectoryMember(
                targetUid = teacherUid,
                assignedSubjects = listOf("Physics", "Mathematics"),
                assignedClasses = listOf("Senior 3", "Senior 4")
            )
        }
        assertTrue("Admin should assign teacher subjects/classes: ${adminAssign.exceptionOrNull()}", adminAssign.isSuccess)

        val adminBg = withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.updateSchoolConfig(
                subjects = listOf("Physics", "Mathematics"),
                classes = listOf("Senior 3", "Senior 4"),
                backgroundImageUrl = "data:image/jpeg;base64,/9j/4AAQ"
            )
        }
        assertTrue("Admin should update school background photo: ${adminBg.exceptionOrNull()}", adminBg.isSuccess)
    }

    @Test
    fun liveClass_teacherMuteLocksStudentUnmute() = runBlocking {
        val suffix = UUID.randomUUID().toString().take(8)
        val inviteCode = "LIVE_${suffix.uppercase()}"

        val adminUid = signInTestUser(BOOTSTRAPPED_ADMIN_EMAIL, verifyEmail = true)
        val adminRepo = FirestoreSchoolRepository(firestore, auth)
        if (!firestore.collection("users").document(adminUid).get().await().exists()) {
            adminRepo.registerUserProfile(displayName = "Head Admin", role = "ADMIN").getOrThrow()
        }
        adminRepo.createTeacherInvite(inviteCode, "Live Faculty").getOrThrow()

        signInTestUser("live_teacher_$suffix@bhss.edu")
        val teacherRepo = FirestoreSchoolRepository(firestore, auth)
        teacherRepo.registerUserProfile(
            displayName = "Teacher Kato",
            role = "TEACHER",
            grade = "Senior 4",
            assignedSubject = "Physics",
            inviteCode = inviteCode
        ).getOrThrow()

        withTimeout(DEFAULT_TIMEOUT_MS) {
            teacherRepo.upsertLiveSession(
                isLive = true,
                topic = "Electromagnetism",
                subject = "Physics",
                grade = "Senior 4",
                teacherName = "Teacher Kato",
                quality = "HD",
                audioMuted = false,
                videoMuted = false,
                viewerCount = 1
            )
        }.getOrThrow()

        val studentUid = signInTestUser("live_student_$suffix@bhss.edu")
        val studentRepo = FirestoreSchoolRepository(firestore, auth)
        studentRepo.registerUserProfile(displayName = "Student Sarah", role = "LEARNER", grade = "Senior 4").getOrThrow()

        withTimeout(DEFAULT_TIMEOUT_MS) {
            studentRepo.upsertMyLiveParticipantState(
                displayName = "Student Sarah",
                role = "LEARNER",
                audioMuted = false,
                videoMuted = false,
                screenSharing = false,
                joined = true
            )
        }.getOrThrow()

        // Teacher mutes the student
        signInTestUser("live_teacher_$suffix@bhss.edu")
        withTimeout(DEFAULT_TIMEOUT_MS) {
            teacherRepo.toggleMuteStudentInLive(studentUid, true)
        }.getOrThrow()

        // Student attempts to directly unmute or clear mutedByTeacher -> PERMISSION_DENIED
        signInTestUser("live_student_$suffix@bhss.edu")
        val participantDocId = "${com.example.data.model.ACTIVE_LIVE_SESSION_ID}_$studentUid"
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("live_participants").document(participantDocId)
                    .update("audioMuted", false)
                    .await()
            }
            fail("Teacher-muted student must not be able to unmute audio directly")
        } catch (e: Exception) {
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, e.unwrapFirestoreException()?.code)
        }

        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("live_participants").document(participantDocId)
                    .update("mutedByTeacher", false)
                    .await()
            }
            fail("Student must not be able to clear mutedByTeacher")
        } catch (e: Exception) {
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, e.unwrapFirestoreException()?.code)
        }

        // Student calling repository state sync stays muted
        val syncRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            studentRepo.upsertMyLiveParticipantState(
                displayName = "Student Sarah",
                role = "LEARNER",
                audioMuted = false,
                videoMuted = true,
                screenSharing = false,
                joined = true
            )
        }
        assertTrue("Repository participant sync should respect teacher mute lock: ${syncRes.exceptionOrNull()}", syncRes.isSuccess)
    }

    @Test
    fun parentLinkRequest_requiresAdminApproval_andSupportsMultipleLearners() = runBlocking {
        val suffix = UUID.randomUUID().toString().take(8)
        val adminUid = signInTestUser(BOOTSTRAPPED_ADMIN_EMAIL, verifyEmail = true)
        val adminRepo = FirestoreSchoolRepository(firestore, auth)
        if (!firestore.collection("users").document(adminUid).get().await().exists()) {
            adminRepo.registerUserProfile(displayName = "Head Admin", role = "ADMIN").getOrThrow()
        }

        val student1Uid = signInTestUser("sarah_$suffix@bhss.edu")
        val student1Repo = FirestoreSchoolRepository(firestore, auth)
        student1Repo.registerUserProfile(displayName = "Sarah Namukasa", role = "LEARNER", grade = "Senior 2").getOrThrow()

        val student2Uid = signInTestUser("david_$suffix@bhss.edu")
        val student2Repo = FirestoreSchoolRepository(firestore, auth)
        student2Repo.registerUserProfile(displayName = "David Kato", role = "LEARNER", grade = "Senior 4").getOrThrow()

        val parentUid = signInTestUser("parent_$suffix@bhss.edu")
        val parentRepo = FirestoreSchoolRepository(firestore, auth)
        parentRepo.registerUserProfile(
            displayName = "Mrs. Kiiza",
            role = "PARENT",
            grade = "Parent",
            linkedChildren = listOf("Should Be Ignored")
        ).getOrThrow()

        val initialProfile = withTimeout(FLOW_TIMEOUT_MS) {
            parentRepo.observeMyProfile(parentUid).first { it != null }
        }
        assertTrue("Parent cannot self-attach learners at registration", initialProfile?.linkedChildren.orEmpty().isEmpty())

        // Even if the parent misspells the learner's name, Admin attaches the exact student from the database.
        val req1Id = parentRepo.submitParentLinkRequest("Mrs. Kiiza", "Sara Namkasa", "Senior 2").getOrThrow()
        val req2Id = parentRepo.submitParentLinkRequest("Mrs. Kiiza", "David Kato", "Senior 4").getOrThrow()

        signInTestUser(BOOTSTRAPPED_ADMIN_EMAIL, verifyEmail = true)
        val pendingForAdmin = withTimeout(FLOW_TIMEOUT_MS) {
            adminRepo.observeParentLinkRequests("ADMIN", adminUid).first { list ->
                list.any { it.id == req1Id } && list.any { it.id == req2Id }
            }
        }
        val r1 = pendingForAdmin.first { it.id == req1Id }
        val r2 = pendingForAdmin.first { it.id == req2Id }

        val nonAppLearner = DirectoryEntry(
            id = "fake_nonexistent_uid",
            userId = "fake_nonexistent_uid",
            displayName = "Non App Child",
            role = "LEARNER",
            grade = "Senior 2"
        )
        val fakeResult = adminRepo.approveParentLinkRequest(r1, nonAppLearner)
        assertTrue("Attaching a student who does not exist in the database must fail", fakeResult.isFailure)

        val sarahDir = DirectoryEntry(id = student1Uid, userId = student1Uid, displayName = "Sarah Namukasa", role = "LEARNER", grade = "Senior 2")
        val davidDir = DirectoryEntry(id = student2Uid, userId = student2Uid, displayName = "David Kato", role = "LEARNER", grade = "Senior 4")
        adminRepo.approveParentLinkRequest(r1, sarahDir).getOrThrow()
        adminRepo.approveParentLinkRequest(r2, davidDir).getOrThrow()

        signInTestUser("parent_$suffix@bhss.edu")
        val updatedProfile = withTimeout(FLOW_TIMEOUT_MS) {
            parentRepo.observeMyProfile(parentUid).first { it != null && it.linkedChildren.size == 2 }
        }
        assertEquals(listOf("Sarah Namukasa", "David Kato"), updatedProfile?.linkedChildren)
    }

    @Test
    fun parentListedInAdminUsers_andPresenceSyncsOnlineOffline() = runBlocking {
        val suffix = UUID.randomUUID().toString().take(8)
        val adminUid = signInTestUser(BOOTSTRAPPED_ADMIN_EMAIL, verifyEmail = true)
        val adminRepo = FirestoreSchoolRepository(firestore, auth)
        if (!firestore.collection("users").document(adminUid).get().await().exists()) {
            adminRepo.registerUserProfile(displayName = "Head Admin", role = "ADMIN").getOrThrow()
        }

        val parentUid = signInTestUser("presence_parent_$suffix@bhss.edu")
        val parentRepo = FirestoreSchoolRepository(firestore, auth)
        parentRepo.registerUserProfile(
            displayName = "Parent Grace",
            role = "PARENT",
            grade = "Parent",
            phone = "+256772111222"
        ).getOrThrow()

        val parentProfile = withTimeout(FLOW_TIMEOUT_MS) {
            parentRepo.observeMyProfile(parentUid).first { it != null }!!
        }

        // Simulate a legacy parent account without a school_directory doc (Admin deletes dir doc)
        signInTestUser(BOOTSTRAPPED_ADMIN_EMAIL, verifyEmail = true)
        firestore.collection("school_directory").document(parentUid).delete().await()

        signInTestUser("presence_parent_$suffix@bhss.edu")
        parentRepo.updatePresenceAndSyncDirectory(parentProfile, online = true)

        signInTestUser(BOOTSTRAPPED_ADMIN_EMAIL, verifyEmail = true)
        val allUsers = withTimeout(FLOW_TIMEOUT_MS) {
            adminRepo.observeAllUsersForAdmin().first { list -> list.any { it.userId == parentUid } }
        }
        val dirEntries = withTimeout(FLOW_TIMEOUT_MS) {
            adminRepo.observeSchoolDirectory().first { list -> list.any { it.userId == parentUid } }
        }
        assertTrue(allUsers.first { it.userId == parentUid }.isOnline)
        assertTrue(dirEntries.first { it.userId == parentUid }.isOnline)
        assertEquals("PARENT", dirEntries.first { it.userId == parentUid }.role)

        // Parent goes offline
        signInTestUser("presence_parent_$suffix@bhss.edu")
        parentRepo.updatePresenceAndSyncDirectory(parentProfile, online = false)

        signInTestUser(BOOTSTRAPPED_ADMIN_EMAIL, verifyEmail = true)
        val offlineParent = withTimeout(FLOW_TIMEOUT_MS) {
            adminRepo.observeAllUsersForAdmin().first { list ->
                list.firstOrNull { it.userId == parentUid }?.isOnline == false
            }.first { it.userId == parentUid }
        }
        assertFalse(offlineParent.isOnline)
    }

    @Test
    fun schoolTimetable_adminBatchDraftAndEdit_nonAdminWriteDenied() = runBlocking {
        val suffix = UUID.randomUUID().toString().take(8)
        val adminUid = signInTestUser(BOOTSTRAPPED_ADMIN_EMAIL, verifyEmail = true)
        val adminRepo = FirestoreSchoolRepository(firestore, auth)
        if (!firestore.collection("users").document(adminUid).get().await().exists()) {
            adminRepo.registerUserProfile(displayName = "Head Admin", role = "ADMIN").getOrThrow()
        }

        val draftSlots = com.example.data.curriculum.UgandaCbcTimetableDraft.buildStandardUgandaCbcTimetable(
            grade = "Senior 4",
            teachers = emptyList(),
            updatedByUid = adminUid
        )
        val publishRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.batchPublishTimetable("Senior 4", draftSlots)
        }
        assertTrue("Admin should publish CBC timetable: ${publishRes.exceptionOrNull()}", publishRes.isSuccess)

        val firstSlot = draftSlots.first().copy(subject = "Uganda CBC Opening Assembly")
        val editRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.upsertTimetableSlot(firstSlot)
        }
        assertTrue("Admin should edit timetable slot: ${editRes.exceptionOrNull()}", editRes.isSuccess)

        // Re-drafting over existing timetable slots must also succeed without WriteBatch conflicts
        val republishRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.batchPublishTimetable("Senior 4", draftSlots)
        }
        assertTrue("Admin should re-publish CBC timetable over existing slots: ${republishRes.exceptionOrNull()}", republishRes.isSuccess)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.upsertTimetableSlot(firstSlot)
        }.getOrThrow()

        // Student can read timetable but cannot write/delete
        signInTestUser("tt_student_$suffix@bhss.edu")
        val studentRepo = FirestoreSchoolRepository(firestore, auth)
        studentRepo.registerUserProfile(displayName = "Student TT", role = "LEARNER", grade = "Senior 4").getOrThrow()

        val observedSlots = withTimeout(FLOW_TIMEOUT_MS) {
            studentRepo.observeSchoolTimetable().first { list -> list.any { it.grade == "Senior 4" } }
        }
        assertEquals(draftSlots.size, observedSlots.count { it.grade == "Senior 4" })
        assertTrue(observedSlots.any { it.subject == "Uganda CBC Opening Assembly" })

        val studentWriteAttempt = withTimeout(DEFAULT_TIMEOUT_MS) {
            studentRepo.upsertTimetableSlot(firstSlot.copy(subject = "Hacked Period"))
        }
        assertTrue("Student write to school_timetable must fail", studentWriteAttempt.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            studentWriteAttempt.exceptionOrNull()?.unwrapFirestoreException()?.code
        )
    }

    @Test
    fun liveMeetControls_handRaise_stageSettings_andRemoveParticipant() = runBlocking {
        val suffix = UUID.randomUUID().toString().take(8)
        val inviteCode = "MEET_${suffix.uppercase()}"

        val adminUid = signInTestUser(BOOTSTRAPPED_ADMIN_EMAIL, verifyEmail = true)
        val adminRepo = FirestoreSchoolRepository(firestore, auth)
        if (!firestore.collection("users").document(adminUid).get().await().exists()) {
            adminRepo.registerUserProfile(displayName = "Head Admin", role = "ADMIN").getOrThrow()
        }
        adminRepo.createTeacherInvite(inviteCode, "Meet Dept").getOrThrow()

        signInTestUser("meet_teacher_$suffix@bhss.edu")
        val teacherRepo = FirestoreSchoolRepository(firestore, auth)
        teacherRepo.registerUserProfile(
            displayName = "Teacher Kato",
            role = "TEACHER",
            grade = "Senior 4",
            assignedSubject = "Physics",
            inviteCode = inviteCode
        ).getOrThrow()

        withTimeout(DEFAULT_TIMEOUT_MS) {
            teacherRepo.upsertLiveSession(
                isLive = true,
                topic = "Refraction Lab",
                subject = "Physics",
                grade = "Senior 4",
                teacherName = "Teacher Kato",
                quality = "720p (HD)",
                audioMuted = false,
                videoMuted = false,
                viewerCount = 1,
                meetingUrl = "https://meet.google.com/bhss-nks-2026"
            )
        }.getOrThrow()

        val studentUid = signInTestUser("meet_student_$suffix@bhss.edu")
        val studentRepo = FirestoreSchoolRepository(firestore, auth)
        studentRepo.registerUserProfile(displayName = "Student Sarah", role = "LEARNER", grade = "Senior 4").getOrThrow()

        // Student joins and raises hand
        withTimeout(DEFAULT_TIMEOUT_MS) {
            studentRepo.upsertMyLiveParticipantState(
                displayName = "Student Sarah",
                role = "LEARNER",
                audioMuted = true,
                videoMuted = false,
                screenSharing = false,
                joined = true,
                handRaised = true
            )
        }.getOrThrow()

        // Student starts screen share (updates stageMode = SCREEN)
        val shareRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            studentRepo.updateLiveScreenShare(sharing = true, ownerName = "Student Sarah")
        }
        assertTrue("Student screen share with stageMode should succeed: ${shareRes.exceptionOrNull()}", shareRes.isSuccess)

        // Teacher lowers all hands, updates stage settings, and removes student if needed
        signInTestUser("meet_teacher_$suffix@bhss.edu")
        withTimeout(DEFAULT_TIMEOUT_MS) { teacherRepo.lowerAllHandsInLive() }.getOrThrow()
        withTimeout(DEFAULT_TIMEOUT_MS) { teacherRepo.updateLiveStageSettings(stageMode = "WHITEBOARD") }.getOrThrow()

        val liveSnap = withTimeout(FLOW_TIMEOUT_MS) {
            teacherRepo.observeLiveSession().first { it?.stageMode == "WHITEBOARD" }
        }
        assertEquals("https://meet.google.com/bhss-nks-2026", liveSnap?.meetingUrl)

        withTimeout(DEFAULT_TIMEOUT_MS) { teacherRepo.removeLiveParticipant(studentUid) }.getOrThrow()
        val participantsAfterRemove = withTimeout(FLOW_TIMEOUT_MS) {
            teacherRepo.observeLiveParticipants().first { list -> list.none { it.userId == studentUid } }
        }
        assertFalse(participantsAfterRemove.any { it.userId == studentUid })
    }

    @Test
    fun assignAdmin_grantsFullAdminPermissions_andProtectsHeadAdmin() = runBlocking {
        val suffix = UUID.randomUUID().toString().take(8)
        val inviteCode = "ADM_${suffix.uppercase()}"

        val headAdminUid = signInTestUser(BOOTSTRAPPED_ADMIN_EMAIL, verifyEmail = true)
        val headAdminRepo = FirestoreSchoolRepository(firestore, auth)
        if (!firestore.collection("users").document(headAdminUid).get().await().exists()) {
            headAdminRepo.registerUserProfile(displayName = "Head Admin", role = "ADMIN", grade = "All Grades").getOrThrow()
        }
        headAdminRepo.createTeacherInvite(inviteCode, "Admin Test Invite").getOrThrow()

        val promotedUid = signInTestUser("staff_$suffix@bhss.edu")
        val staffRepo = FirestoreSchoolRepository(firestore, auth)
        staffRepo.registerUserProfile(
            displayName = "Mr. Mukasa",
            role = "LEARNER",
            grade = "Senior 4"
        ).getOrThrow()

        // Head Admin assigns Admin role to attached user Mr. Mukasa
        signInTestUser(BOOTSTRAPPED_ADMIN_EMAIL, verifyEmail = true)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            headAdminRepo.adminUpdateDirectoryMember(
                targetUid = promotedUid,
                role = "ADMIN",
                grade = "All Grades"
            )
        }.getOrThrow()

        // Sign in as promoted Admin and verify full Admin read/write access
        signInTestUser("staff_$suffix@bhss.edu")
        val invitesList = withTimeout(FLOW_TIMEOUT_MS) {
            staffRepo.observeInvites().first { list -> list.any { it.code == inviteCode } }
        }
        assertTrue(invitesList.any { it.code == inviteCode })

        val usersList = withTimeout(FLOW_TIMEOUT_MS) {
            staffRepo.observeAllUsersForAdmin().first { list -> list.any { it.userId == headAdminUid } }
        }
        assertTrue(usersList.any { it.userId == promotedUid && it.role == "ADMIN" })

        val draftSlots = com.example.data.curriculum.UgandaCbcTimetableDraft.buildStandardUgandaCbcTimetable(
            grade = "Senior 3",
            teachers = emptyList(),
            updatedByUid = promotedUid
        )
        val publishByPromoted = withTimeout(DEFAULT_TIMEOUT_MS) {
            staffRepo.batchPublishTimetable("Senior 3", draftSlots)
        }
        assertTrue("Promoted Admin should publish timetable: ${publishByPromoted.exceptionOrNull()}", publishByPromoted.isSuccess)

        // Promoted Admin cannot demote or block Head Administrator
        val demoteHeadAttempt = withTimeout(DEFAULT_TIMEOUT_MS) {
            staffRepo.adminUpdateDirectoryMember(
                targetUid = headAdminUid,
                role = "LEARNER",
                isBlocked = true
            )
        }
        assertTrue("Demoting Head Administrator must fail", demoteHeadAttempt.isFailure)
    }

    private companion object {
        const val DEFAULT_TIMEOUT_MS = 8000L
        const val FLOW_TIMEOUT_MS = 5000L
    }
}
