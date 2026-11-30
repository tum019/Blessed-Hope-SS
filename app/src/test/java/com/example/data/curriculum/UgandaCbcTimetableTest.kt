package com.example.data.curriculum

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.data.model.CloudLiveParticipant
import com.example.data.model.CloudLiveSession
import com.example.data.model.DirectoryEntry
import com.example.data.repository.AiSourceLink
import com.example.ui.screens.AiVerifiedSourcesRow
import com.example.ui.screens.LiveMeetControlBar
import com.example.ui.screens.LiveMeetStageAndTiles
import com.example.ui.screens.SchoolTimetableBoard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UgandaCbcTimetableTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun lowerSecondaryCbcDraft_coversMondayToFriday_40MinLessons_and80MinPracticals() {
        val teachers = listOf(
            DirectoryEntry(
                id = "t1",
                userId = "t1",
                displayName = "Mr. Kato",
                role = "TEACHER",
                grade = "Senior 4",
                assignedSubject = "Mathematics",
                assignedSubjects = listOf("Mathematics"),
                assignedClasses = listOf("Senior 4")
            ),
            DirectoryEntry(
                id = "t2",
                userId = "t2",
                displayName = "Ms. Namono",
                role = "TEACHER",
                grade = "Senior 4",
                assignedSubject = "Physics",
                assignedSubjects = listOf("Physics"),
                assignedClasses = listOf("Senior 4")
            )
        )

        val slots = UgandaCbcTimetableDraft.buildStandardUgandaCbcTimetable(
            grade = "Senior 4",
            teachers = teachers,
            updatedByUid = "admin_1"
        )

        assertEquals(UgandaCbcTimetableDraft.WEEKDAYS.toSet(), slots.map { it.dayOfWeek }.toSet())
        assertTrue(slots.any { it.slotType == "ASSEMBLY" })
        assertTrue(slots.any { it.slotType == "BREAK" })
        assertTrue(slots.any { it.slotType == "LUNCH" })
        assertTrue(slots.any { it.slotType == "CO_CURRICULAR" })
        assertTrue(slots.any { it.slotType == "PRACTICAL" && it.periodLabel.contains("Double") })

        val mathSlot = slots.first { it.subject == "Mathematics" }
        assertEquals("Mr. Kato", mathSlot.teacherName)
        assertEquals("08:00", mathSlot.startTime)
        assertEquals("08:40", mathSlot.endTime)
    }

    @Test
    fun upperSecondaryDraft_includesGeneralPaperAndPrincipals() {
        val slots = UgandaCbcTimetableDraft.buildStandardUgandaCbcTimetable(
            grade = "Senior 6",
            teachers = emptyList(),
            updatedByUid = "admin_1"
        )
        assertTrue(slots.any { it.subject.contains("General Paper") })
        assertTrue(slots.any { it.grade == "Senior 6" })
        assertEquals(5, slots.map { it.dayOfWeek }.distinct().size)
    }

    @Test
    fun schoolTimetableBoard_adminCanDraftAndStudentViewsClassSlots() {
        var draftedGrade: String? = null
        val s4Slots = UgandaCbcTimetableDraft.buildStandardUgandaCbcTimetable("Senior 4")
            .filter { it.dayOfWeek == "Monday" }

        composeRule.setContent {
            MaterialTheme {
                SchoolTimetableBoard(
                    slots = s4Slots,
                    availableClasses = listOf("Senior 1", "Senior 2", "Senior 3", "Senior 4"),
                    availableSubjects = listOf("Mathematics", "Physics"),
                    teachers = emptyList(),
                    isAdmin = true,
                    defaultGrade = "Senior 4",
                    onDraftStandardUgandaCbc = { draftedGrade = it },
                    onSaveSlot = {},
                    onDeleteSlot = {},
                    onClearClass = {}
                )
            }
        }

        composeRule.onNodeWithText("Uganda CBC School Timetable").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_draft_cbc_timetable_button").performClick()
        // Confirmation dialog appears since s4Slots already has items; confirm "Draft & Publish"
        composeRule.onNodeWithText("Draft & Publish").performClick()
        assertEquals("Senior 4", draftedGrade)
        composeRule.onNodeWithTag("school_timetable_lazy_column").performScrollToNode(hasText("Mathematics"))
        composeRule.onNodeWithText("Mathematics").assertIsDisplayed()
    }

    @Test
    fun liveMeetStageAndControlBar_renderTilesHandRaiseAndVerifiedSources() {
        var handRaisedClicked = false
        var lowerAllClicked = false
        val session = CloudLiveSession(
            id = "active_live_class",
            isLive = true,
            topic = "Waves & Sound",
            subject = "Physics",
            grade = "Senior 4",
            teacherUid = "t_1",
            teacherName = "Mr. Kato",
            meetingCode = "BHSS-SENI-2026",
            stageMode = "TILES"
        )
        val participants = listOf(
            CloudLiveParticipant(userId = "t_1", displayName = "Mr. Kato", role = "TEACHER", audioMuted = false, videoMuted = true, joined = true),
            CloudLiveParticipant(userId = "s_1", displayName = "Sarah N.", role = "LEARNER", audioMuted = true, videoMuted = true, handRaised = true, joined = true)
        )
        val sources = listOf(
            AiSourceLink("NCDC Curriculum", "https://ncdc.go.ug/"),
            AiSourceLink("UNEB Physics", "https://uneb.ac.ug/")
        )

        composeRule.setContent {
            MaterialTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier.verticalScroll(
                        androidx.compose.foundation.rememberScrollState()
                    )
                ) {
                    LiveMeetStageAndTiles(
                        session = session,
                        participants = participants,
                        currentUid = "t_1",
                        isStaff = true,
                        isFrontCamera = true,
                        activeStageTab = "TILES",
                        onSelectStageTab = {},
                        onToggleLens = {},
                        onPinParticipant = {},
                        onLowerHand = {},
                        onLowerAllHands = { lowerAllClicked = true },
                        onMuteStudent = { _, _ -> },
                        onRemoveParticipant = {},
                        onStopScreenShare = {}
                    )
                    LiveMeetControlBar(
                        isJoinedOrHost = true,
                        audioMuted = false,
                        videoMuted = true,
                        handRaised = false,
                        screenSharing = false,
                        micLockedByTeacher = false,
                        isStaff = true,
                        onToggleMic = {},
                        onToggleVideo = {},
                        onFlipCamera = {},
                        onToggleHandRaise = { handRaisedClicked = true },
                        onToggleScreenShare = {},
                        onLeaveOrEnd = {}
                    )
                    AiVerifiedSourcesRow(sources = sources)
                }
            }
        }

        composeRule.onNodeWithTag("meet_raised_hands_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("meet_lower_all_hands_button").performClick()
        assertTrue(lowerAllClicked)

        composeRule.onNodeWithTag("live_hand_raise_button").performScrollTo().performClick()
        assertTrue(handRaisedClicked)

        composeRule.onNodeWithText("Verified Sources (2)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("NCDC Curriculum").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun timetableExportHelper_buildsCsvAndValidPdfDocument() {
        val slots = UgandaCbcTimetableDraft.buildStandardUgandaCbcTimetable(
            grade = "Senior 4",
            teachers = emptyList(),
            updatedByUid = "admin_1"
        )

        assertEquals("BHSS_Senior_4_Timetable.pdf", TimetableExportHelper.suggestTimetableFileName("Senior 4", "pdf"))
        assertEquals("BHSS_All_Classes_Timetable.csv", TimetableExportHelper.suggestTimetableFileName("All Classes", "csv"))

        val csv = TimetableExportHelper.buildTimetableCsv(slots, "Senior 4")
        assertTrue(csv.startsWith("Class,Day,Start Time,End Time,Period,Type,Subject / Activity,Teacher / Patron,Room / Venue"))
        assertTrue(csv.contains("\"Senior 4\""))
        assertTrue(csv.contains("\"Mathematics\""))

        val pdfOut = java.io.ByteArrayOutputStream()
        TimetableExportHelper.writeTimetablePdf(slots, "Senior 4", pdfOut)
        val pdfBytes = pdfOut.toByteArray()
        assertTrue("Generated PDF should have non-trivial size", pdfBytes.size > 500)
        val pdfText = String(pdfBytes, Charsets.US_ASCII)
        assertTrue(pdfText.startsWith("%PDF-1.4"))
        assertTrue(pdfText.contains("/Type /Page"))
        assertTrue(pdfText.contains("xref"))
        assertTrue(pdfText.contains("%%EOF"))
        assertTrue(pdfText.contains("Mathematics"))
    }

    @Test
    fun schoolTimetableBoard_displaysDownloadPdfAndCsvButtonsForStudentsAndTeachers() {
        val s4Slots = UgandaCbcTimetableDraft.buildStandardUgandaCbcTimetable("Senior 4")
            .filter { it.dayOfWeek == "Monday" }

        composeRule.setContent {
            MaterialTheme {
                SchoolTimetableBoard(
                    slots = s4Slots,
                    availableClasses = listOf("Senior 1", "Senior 2", "Senior 3", "Senior 4"),
                    availableSubjects = listOf("Mathematics", "Physics"),
                    teachers = emptyList(),
                    isAdmin = false,
                    defaultGrade = "Senior 4",
                    onDraftStandardUgandaCbc = {},
                    onSaveSlot = {},
                    onDeleteSlot = {},
                    onClearClass = {}
                )
            }
        }

        composeRule.onNodeWithTag("timetable_download_pdf_button").assertIsDisplayed()
        composeRule.onNodeWithTag("timetable_download_csv_button").assertIsDisplayed()
        composeRule.onNodeWithTag("timetable_share_csv_button").assertIsDisplayed()
        composeRule.onNodeWithText("Download PDF").assertIsDisplayed()
        composeRule.onNodeWithText("Download CSV").assertIsDisplayed()
    }
}
