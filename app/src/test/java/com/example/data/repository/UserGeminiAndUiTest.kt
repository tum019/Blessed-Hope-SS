package com.example.data.repository

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.CloudParentLinkRequest
import com.example.data.model.DirectoryEntry
import com.example.data.model.ONLINE_HEARTBEAT_WINDOW_MS
import com.example.data.model.isUserPresenceActive
import com.example.ui.screens.AdminUserRoleFilter
import com.example.ui.screens.AdminUserSortOrder
import com.example.ui.screens.AssignAdminConfirmationDialog
import com.example.ui.screens.LinkifiedCaptionText
import com.example.ui.screens.OfficialBrandFooter
import com.example.ui.screens.OnlineStatusBadge
import com.example.ui.screens.SelectRegisteredLearnerDialog
import com.example.ui.screens.filterAndSortAdminMembers
import com.example.ui.screens.rankRegisteredLearnersForRequest
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AdminMemberDisplay
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UserGeminiAndUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun userGeminiPreferences_tracksPerUserDailyUsageAndResetsOnNewDay() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var fakeDate = "2026-11-15"
        val prefs = UserGeminiPreferences(context = context, dateProvider = { fakeDate })

        assertEquals(1, prefs.incrementQuestionsUsedToday("uid_student_1"))
        assertEquals(2, prefs.incrementQuestionsUsedToday("uid_student_1"))
        assertEquals(2, prefs.observeQuestionsUsedToday("uid_student_1").first())
        assertEquals(0, prefs.observeQuestionsUsedToday("uid_student_2").first())

        // Next day resets count for uid_student_1
        fakeDate = "2026-11-16"
        assertEquals(0, prefs.observeQuestionsUsedToday("uid_student_1").first())
    }

    @Test
    fun galleryLinkifiedCaption_andOfficialFooter_renderProperly() {
        composeTestRule.setContent {
            MyApplicationTheme {
                androidx.compose.foundation.layout.Column {
                    LinkifiedCaptionText(
                        text = "Check results at www.blessedhopess.ac.ug",
                        style = androidx.compose.material3.MaterialTheme.typography.bodyMedium
                    )
                    OfficialBrandFooter()
                }
            }
        }
        composeTestRule.onNodeWithText("Check results at www.blessedhopess.ac.ug").assertIsDisplayed()
        composeTestRule.onNodeWithText("BHSS Smart by Blessed Hope SS Nakaseke").assertIsDisplayed()
    }

    @Test
    fun rankRegisteredLearnersForRequest_filtersRolesAndBlockedAndRanksTypoMatchesFirst() {
        val directory = listOf(
            DirectoryEntry(userId = "t1", displayName = "Sarah Namukasa", role = "TEACHER", grade = "Senior 2"),
            DirectoryEntry(userId = "p1", displayName = "Sarah Parent", role = "PARENT", grade = "Parent"),
            DirectoryEntry(userId = "l_blocked", displayName = "Sarah Blocked", role = "LEARNER", grade = "Senior 2", isBlocked = true),
            DirectoryEntry(userId = "l_other", displayName = "John Okello", role = "LEARNER", grade = "Senior 4"),
            DirectoryEntry(userId = "l_sarah", displayName = "Sarah Namukasa", role = "LEARNER", grade = "Senior 2")
        )

        val ranked = rankRegisteredLearnersForRequest(
            directory = directory,
            requestedName = "Sara Namkasa",
            requestedClass = "Senior 2"
        )

        assertEquals(listOf("l_sarah", "l_other"), ranked.map { it.userId })

        val searched = rankRegisteredLearnersForRequest(
            directory = directory,
            requestedName = "Sara Namkasa",
            requestedClass = "Senior 2",
            searchQuery = "Okello"
        )
        assertEquals(listOf("l_other"), searched.map { it.userId })
    }

    @Test
    fun selectRegisteredLearnerDialog_requiresSelectingDatabaseStudentForMisspelledRequest() {
        val request = CloudParentLinkRequest(
            id = "req_1",
            parentUid = "parent_1",
            parentName = "Mrs. Kiiza",
            studentName = "Sara Namkasa",
            studentClass = "Senior 2"
        )
        val directory = listOf(
            DirectoryEntry(userId = "l_sarah", displayName = "Sarah Namukasa", role = "LEARNER", grade = "Senior 2"),
            DirectoryEntry(userId = "l_david", displayName = "David Kato", role = "LEARNER", grade = "Senior 4")
        )
        var approvedEntry: DirectoryEntry? = null

        composeTestRule.setContent {
            MyApplicationTheme {
                SelectRegisteredLearnerDialog(
                    request = request,
                    directory = directory,
                    onApprove = { approvedEntry = it },
                    onReject = {},
                    onDismiss = {}
                )
            }
        }

        // Because the parent misspelled the name, Admin must explicitly select a registered student before approving.
        composeTestRule.onNodeWithTag("confirm_attach_selected_learner_button").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("admin_learner_picker_search").performTextInput("Sarah")
        composeTestRule.onNodeWithTag("picker_learner_l_sarah").performClick()
        composeTestRule.onNodeWithTag("confirm_attach_selected_learner_button").assertIsEnabled().performClick()

        assertEquals("l_sarah", approvedEntry?.userId)
        assertEquals("Sarah Namukasa", approvedEntry?.displayName)
    }

    @Test
    fun selectRegisteredLearnerDialog_disablesApprovalWhenNoStudentsExistInDatabase() {
        val request = CloudParentLinkRequest(
            id = "req_2",
            parentUid = "parent_1",
            parentName = "Mrs. Kiiza",
            studentName = "Ghost Student",
            studentClass = "Senior 1"
        )
        val directory = listOf(
            DirectoryEntry(userId = "t1", displayName = "Teacher Robert", role = "TEACHER", grade = "Senior 1")
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                SelectRegisteredLearnerDialog(
                    request = request,
                    directory = directory,
                    onApprove = {},
                    onReject = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithText(
            "No registered student accounts exist in the database yet. Ask the student to sign in first or reject this request."
        ).assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_attach_selected_learner_button").assertIsNotEnabled()
        assertTrue(true)
    }

    @Test
    fun presenceHelper_respectsHeartbeatWindow() {
        val now = 1_700_000_000_000L
        val freshTs = Timestamp(Date(now - 30_000L))
        val staleTs = Timestamp(Date(now - ONLINE_HEARTBEAT_WINDOW_MS - 10_000L))

        assertTrue(isUserPresenceActive(isOnline = true, lastSeenAt = freshTs, nowMillis = now))
        assertTrue(isUserPresenceActive(isOnline = true, lastSeenAt = null, nowMillis = now))
        assertFalse(isUserPresenceActive(isOnline = false, lastSeenAt = freshTs, nowMillis = now))
        assertFalse(isUserPresenceActive(isOnline = true, lastSeenAt = staleTs, nowMillis = now))
    }

    @Test
    fun filterAndSortAdminMembers_filtersByTeacherLearnerParentOnlineAndSortsCleanly() {
        val now = 1_700_000_000_000L
        val freshTs = Timestamp(Date(now - 10_000L))
        val members = listOf(
            AdminMemberDisplay(
                entry = DirectoryEntry(userId = "a1", displayName = "Head Admin", role = "ADMIN", isOnline = true, lastSeenAt = freshTs),
                email = "tumdevy@gmail.com",
                lastSeenAt = freshTs
            ),
            AdminMemberDisplay(
                entry = DirectoryEntry(userId = "t1", displayName = "Teacher Kato", role = "TEACHER", isOnline = false, lastSeenAt = freshTs),
                email = "kato@bhss.edu",
                lastSeenAt = freshTs
            ),
            AdminMemberDisplay(
                entry = DirectoryEntry(userId = "l1", displayName = "Alice Namukasa", role = "LEARNER", grade = "Senior 4", isOnline = true, lastSeenAt = freshTs),
                email = "alice@bhss.edu",
                lastSeenAt = freshTs
            ),
            AdminMemberDisplay(
                entry = DirectoryEntry(userId = "p1", displayName = "Parent Kiiza", role = "PARENT", grade = "Parent", isOnline = true, lastSeenAt = freshTs),
                email = "kiiza@bhss.edu",
                linkedChildren = listOf("Alice Namukasa"),
                lastSeenAt = freshTs
            )
        )

        val adminsOnly = filterAndSortAdminMembers(
            members = members,
            roleFilter = AdminUserRoleFilter.ADMINS,
            onlineOnly = false,
            sortOrder = AdminUserSortOrder.NAME_AZ,
            searchQuery = "",
            nowMillis = now
        )
        assertEquals(listOf("a1"), adminsOnly.map { it.userId })

        val parentsOnly = filterAndSortAdminMembers(
            members = members,
            roleFilter = AdminUserRoleFilter.PARENTS,
            onlineOnly = false,
            sortOrder = AdminUserSortOrder.NAME_AZ,
            searchQuery = "",
            nowMillis = now
        )
        assertEquals(listOf("p1"), parentsOnly.map { it.userId })

        val teachersOnly = filterAndSortAdminMembers(
            members = members,
            roleFilter = AdminUserRoleFilter.TEACHERS,
            onlineOnly = false,
            sortOrder = AdminUserSortOrder.NAME_AZ,
            searchQuery = "",
            nowMillis = now
        )
        assertEquals(listOf("t1"), teachersOnly.map { it.userId })

        val learnersOnly = filterAndSortAdminMembers(
            members = members,
            roleFilter = AdminUserRoleFilter.LEARNERS,
            onlineOnly = false,
            sortOrder = AdminUserSortOrder.NAME_AZ,
            searchQuery = "",
            nowMillis = now
        )
        assertEquals(listOf("l1"), learnersOnly.map { it.userId })

        val onlineFirst = filterAndSortAdminMembers(
            members = members,
            roleFilter = AdminUserRoleFilter.ALL,
            onlineOnly = true,
            sortOrder = AdminUserSortOrder.ONLINE_FIRST,
            searchQuery = "",
            nowMillis = now
        )
        assertEquals(listOf("l1", "a1", "p1"), onlineFirst.map { it.userId })

        val searchByChild = filterAndSortAdminMembers(
            members = members,
            roleFilter = AdminUserRoleFilter.PARENTS,
            onlineOnly = false,
            sortOrder = AdminUserSortOrder.NAME_AZ,
            searchQuery = "Alice",
            nowMillis = now
        )
        assertEquals(listOf("p1"), searchByChild.map { it.userId })
    }

    @Test
    fun onlineStatusBadge_andNarrowWidthAnalyzeButtonFitProperly() {
        composeTestRule.setContent {
            MyApplicationTheme {
                Column(modifier = Modifier.width(300.dp).padding(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OnlineStatusBadge(isOnline = true)
                        OnlineStatusBadge(isOnline = false)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Smart Class Performance Digest",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(12.dp))
                        Button(
                            onClick = {},
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Analyze", maxLines = 1, softWrap = false)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Attached Learners",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = {}, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                            Text("Request Link", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        composeTestRule.onNodeWithText("Online").assertIsDisplayed()
        composeTestRule.onNodeWithText("Offline").assertIsDisplayed()
        composeTestRule.onNodeWithText("Smart Class Performance Digest").assertIsDisplayed()
        composeTestRule.onNodeWithText("Analyze").assertIsDisplayed()
        composeTestRule.onNodeWithText("Request Link").assertIsDisplayed()
    }

    @Test
    fun assignAdminConfirmationDialog_confirmsPromotionCleanly() {
        var confirmed = false
        val candidate = AdminMemberDisplay(
            entry = DirectoryEntry(userId = "t1", displayName = "Teacher Kato", role = "TEACHER", grade = "Senior 4"),
            email = "kato@bhss.edu"
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                AssignAdminConfirmationDialog(
                    candidate = candidate,
                    onConfirm = { confirmed = true },
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Assign Admin Access?").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_assign_admin_button").performClick()
        assertTrue(confirmed)
    }
}
