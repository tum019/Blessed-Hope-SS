package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.data.model.effectiveSubjects
import com.example.ui.auth.GoogleSignInButton
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.theme.*
import com.example.ui.viewmodel.SchoolViewModel

@Composable
fun AuthScreen(
    authError: String?,
    onAuthSuccess: (preferAdminPortal: Boolean) -> Unit,
    onAuthError: (String) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var adminSigningIn by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .widthIn(max = 560.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                // Hero Campus Banner
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_campus_hero),
                            contentDescription = "Blessed Hope S.S Nakaseke Campus",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0x440F2157), Color(0xE60B1120))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(20.dp)
                        ) {
                            Surface(
                                color = SchoolYellow.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "BHSS SMART",
                                    color = Color(0xFFFEF08A),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "BHSS Smart",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Every student. Every parent. Every day.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFE2E8F0)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
                SchoolEmblemHeader(
                    title = "BHSS Smart",
                    subtitle = "Every student. Every parent. Every day."
                )
                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Sign in with your Google account to sync classes, live whiteboards, attendance, Smart Study tools, and parent-teacher messaging in real time.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Role capability highlights
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AuthRoleRow(
                        icon = Icons.Default.AutoAwesome,
                        title = "Students",
                        subtitle = "Offline notes, Smart Study text Q&A, CBC quizzes, XP leaderboard"
                    )
                    AuthRoleRow(
                        icon = Icons.Default.CoPresent,
                        title = "Teachers",
                        subtitle = "Smart quiz & note builder, live streaming, collaborative whiteboard, attendance"
                    )
                    AuthRoleRow(
                        icon = Icons.Default.FamilyRestroom,
                        title = "Parents",
                        subtitle = "Admin-verified child progress, attendance tracking, instant teacher alerts & chat"
                    )
                    AuthRoleRow(
                        icon = Icons.Default.AdminPanelSettings,
                        title = "School Admin",
                        subtitle = "Calendar & events control, parent/faculty approvals, real CSV reports & exports"
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Column {
                if (!authError.isNullOrBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Text(
                            text = authError,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                GoogleSignInButton(
                    onAuthSuccess = { onAuthSuccess(false) },
                    onAuthError = onAuthError,
                    label = "Sign in with Google (Students, Teachers, Parents)"
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = {
                        adminSigningIn = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                adminSigningIn = false
                                onAuthSuccess(true)
                            },
                            onAuthError = { msg ->
                                adminSigningIn = false
                                onAuthError(msg)
                            },
                            scope = coroutineScope,
                            onAuthCancelled = {
                                adminSigningIn = false
                                onAuthError("Admin sign-in cancelled. Choose $BOOTSTRAPPED_ADMIN_EMAIL to open the Admin Console.")
                            }
                        )
                    },
                    enabled = !adminSigningIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("admin_google_sign_in_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    if (adminSigningIn) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Opening Admin Sign-In...", fontWeight = FontWeight.SemiBold)
                    } else {
                        Icon(
                            imageVector = Icons.Default.AdminPanelSettings,
                            contentDescription = "Admin Sign-In",
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Admin Login (Google)", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Head Administrator: Sign in with $BOOTSTRAPPED_ADMIN_EMAIL via Admin Login to jump straight to the Admin Console.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                OfficialBrandFooter()
            }
        }
    }
}

@Composable
private fun AuthRoleRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoleOnboardingScreen(
    viewModel: SchoolViewModel,
    onSignOut: () -> Unit
) {
    val schoolConfig by viewModel.schoolConfig.collectAsStateWithLifecycle()
    val myRoleRequest by viewModel.myRoleRequest.collectAsStateWithLifecycle()
    val busy by viewModel.onboardingBusy.collectAsStateWithLifecycle()
    val error by viewModel.onboardingError.collectAsStateWithLifecycle()

    val isAdminEmail = viewModel.currentUserEmail.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)

    var selectedRole by remember { mutableStateOf(if (isAdminEmail) "ADMIN" else "LEARNER") }
    var displayName by remember {
        mutableStateOf(viewModel.currentUserDefaultName.ifBlank { viewModel.currentUserEmail.substringBefore("@") })
    }
    var selectedGrade by remember { mutableStateOf(schoolConfig.classes.getOrElse(3) { "Senior 4" }) }
    var schoolPayCode by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var learnerFullName by remember { mutableStateOf("") }
    var learnerClass by remember { mutableStateOf(schoolConfig.classes.getOrElse(3) { "Senior 4" }) }
    var selectedTeacherSubjects by remember {
        mutableStateOf(setOf(schoolConfig.subjects.firstOrNull() ?: "Physics"))
    }
    var selectedTeacherClasses by remember {
        mutableStateOf(setOf(schoolConfig.classes.getOrElse(3) { "Senior 4" }))
    }
    var inviteCode by remember { mutableStateOf("") }
    var teacherNote by remember { mutableStateOf("") }
    var useInviteCode by remember { mutableStateOf(true) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .widthIn(max = 600.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SchoolEmblemHeader(
                    title = "BHSS Smart Setup",
                    subtitle = viewModel.currentUserEmail.ifBlank { "Every student. Every parent. Every day." },
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("onboarding_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign Out")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (isAdminEmail) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Verified School Administrator Detected",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Signed in as ${viewModel.currentUserEmail}. Unlock full school calendar, faculty invite codes, CSV exports, and moderation controls.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                viewModel.completeOnboarding(
                                    displayName = displayName.ifBlank { "Head Administrator" },
                                    role = "ADMIN",
                                    grade = "All Grades"
                                )
                            },
                            enabled = !busy,
                            modifier = Modifier.testTag("unlock_admin_button")
                        ) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = "Unlock Admin")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Unlock Admin Console")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Show live Teacher Request Status if already submitted
            myRoleRequest?.let { req ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = when (req.status) {
                            "REJECTED" -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.tertiaryContainer
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Teacher Verification Status: ${req.status}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = when (req.status) {
                                "PENDING" -> "Your request to teach ${req.effectiveSubjects().joinToString()} is waiting for Admin approval. As soon as the Admin approves it on their device, your Teacher Portal will open automatically!"
                                "APPROVED" -> "Approved! Syncing your Teacher Portal..."
                                else -> "Your request was declined. You may use an Admin-issued Teacher Invite Code instead."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Text(
                text = "Choose Your School Role",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Triple("LEARNER", "Student", Icons.Default.School),
                    Triple("TEACHER", "Teacher", Icons.Default.CoPresent),
                    Triple("PARENT", "Parent", Icons.Default.FamilyRestroom)
                ).forEach { (roleKey, label, icon) ->
                    val active = selectedRole == roleKey
                    Surface(
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        contentColor = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .border(
                                1.dp,
                                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                MaterialTheme.shapes.medium
                            )
                            .clip(MaterialTheme.shapes.medium)
                            .clickable {
                                selectedRole = roleKey
                                viewModel.clearOnboardingError()
                            }
                            .testTag("select_role_${roleKey.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(icon, contentDescription = label)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("Full Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_name_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            when (selectedRole) {
                "LEARNER" -> {
                    Text("Select Your Class", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(schoolConfig.classes) { cls ->
                            FilterChip(
                                selected = selectedGrade == cls,
                                onClick = { selectedGrade = cls },
                                label = { Text(cls, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = schoolPayCode,
                        onValueChange = { schoolPayCode = it },
                        label = { Text("Student / SchoolPay Code (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                "PARENT" -> {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Parent Phone Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = learnerFullName,
                        onValueChange = { learnerFullName = it },
                        label = { Text("Learner's Full Name (for Admin approval)") },
                        placeholder = { Text("e.g., Sarah Namukasa") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_children_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Learner's Class", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(schoolConfig.classes) { cls ->
                            FilterChip(
                                selected = learnerClass == cls,
                                onClick = { learnerClass = cls },
                                label = { Text(cls, maxLines = 1) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Your learner link request is sent to the School Admin for approval before learner details become visible.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                "TEACHER" -> {
                    Text("Attached Teaching Subject(s)", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(schoolConfig.subjects) { subj ->
                            val picked = selectedTeacherSubjects.contains(subj)
                            FilterChip(
                                selected = picked,
                                onClick = {
                                    selectedTeacherSubjects = if (picked && selectedTeacherSubjects.size > 1) {
                                        selectedTeacherSubjects - subj
                                    } else {
                                        selectedTeacherSubjects + subj
                                    }
                                },
                                label = { Text(subj, maxLines = 1) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Attached Class(es)", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(schoolConfig.classes) { cls ->
                            val picked = selectedTeacherClasses.contains(cls)
                            FilterChip(
                                selected = picked,
                                onClick = {
                                    selectedTeacherClasses = if (picked && selectedTeacherClasses.size > 1) {
                                        selectedTeacherClasses - cls
                                    } else {
                                        selectedTeacherClasses + cls
                                    }
                                },
                                label = { Text(cls, maxLines = 1) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = useInviteCode,
                            onClick = { useInviteCode = true },
                            label = { Text("I Have Invite Code", maxLines = 1, softWrap = false) }
                        )
                        FilterChip(
                            selected = !useInviteCode,
                            onClick = { useInviteCode = false },
                            label = { Text("Request Admin Approval", maxLines = 1, softWrap = false) }
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (useInviteCode) {
                        OutlinedTextField(
                            value = inviteCode,
                            onValueChange = { inviteCode = it.uppercase() },
                            label = { Text("Teacher Invite Code (from Admin)") },
                            placeholder = { Text("e.g. BHSS-TEACH-2026") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_invite_code_input")
                        )
                    } else {
                        OutlinedTextField(
                            value = teacherNote,
                            onValueChange = { teacherNote = it },
                            label = { Text("Verification Note for School Admin") },
                            placeholder = { Text("Department / Classes taught") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (!error.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text(
                        text = error!!,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = {
                    val cleanName = displayName.trim()
                    if (cleanName.isBlank()) {
                        viewModel.showStatus("Please enter your full name")
                        return@Button
                    }
                    when (selectedRole) {
                        "LEARNER" -> viewModel.completeOnboarding(
                            displayName = cleanName,
                            role = "LEARNER",
                            grade = selectedGrade,
                            schoolPayCode = schoolPayCode
                        )
                        "PARENT" -> {
                            viewModel.completeOnboarding(
                                displayName = cleanName,
                                role = "PARENT",
                                grade = "Parent",
                                phone = phone,
                                initialLearnerName = learnerFullName.trim(),
                                initialLearnerClass = learnerClass
                            )
                        }
                        "TEACHER" -> {
                            val subList = selectedTeacherSubjects.toList()
                            val clsList = selectedTeacherClasses.toList()
                            val primarySub = subList.firstOrNull() ?: "Physics"
                            val primaryCls = clsList.firstOrNull() ?: "Senior 4"
                            if (useInviteCode) {
                                viewModel.completeOnboarding(
                                    displayName = cleanName,
                                    role = "TEACHER",
                                    grade = primaryCls,
                                    assignedSubject = primarySub,
                                    assignedSubjects = subList,
                                    assignedClasses = clsList,
                                    inviteCode = inviteCode.trim().uppercase()
                                )
                            } else {
                                viewModel.requestTeacherApproval(
                                    displayName = cleanName,
                                    subject = primarySub,
                                    assignedSubjects = subList,
                                    assignedClasses = clsList,
                                    note = teacherNote
                                )
                            }
                        }
                        else -> viewModel.completeOnboarding(
                            displayName = cleanName,
                            role = "ADMIN",
                            grade = "All Grades"
                        )
                    }
                },
                enabled = !busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("complete_onboarding_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = if (selectedRole == "TEACHER" && !useInviteCode) {
                        "Send Teacher Approval Request"
                    } else {
                        "Enter BHSS Smart"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            OfficialBrandFooter()
        }
    }
}

@Composable
fun BlockedAccountScreen(
    displayName: String,
    onSignOut: () -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Block,
                contentDescription = "Account Blocked",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(64.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Account Temporarily Suspended",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Hi $displayName, your access to BHSS Smart by Blessed Hope SS Nakaseke has been paused by the School Administrator.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(onClick = onSignOut, modifier = Modifier.minimumInteractiveComponentSize()) {
                Text("Sign Out")
            }
        }
    }
}
