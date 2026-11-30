package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.data.model.UserProfile
import com.example.data.model.effectiveClasses
import com.example.data.model.effectiveSubjects
import com.example.ui.viewmodel.SchoolViewModel
import java.text.SimpleDateFormat
import java.util.Locale

data class NavTabItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BhssDashboardScaffold(
    viewModel: SchoolViewModel,
    profile: UserProfile,
    tabs: List<NavTabItem>,
    selectedTabId: String,
    onSelectTab: (String) -> Unit,
    onOpenAiAssistant: () -> Unit,
    onSignOut: () -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    val parentAlerts by viewModel.parentAlerts.collectAsStateWithLifecycle()
    val schoolEvents by viewModel.schoolEvents.collectAsStateWithLifecycle()
    val schoolConfig by viewModel.schoolConfig.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showAccountSheet by remember { mutableStateOf(false) }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    val totalNoticeCount = (parentAlerts.size + schoolEvents.size).coerceAtMost(99)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    header = {
                        Spacer(Modifier.height(8.dp))
                        FloatingActionButton(
                            onClick = onOpenAiAssistant,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.testTag("ai_assistant_fab")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "Open BHSS Smart Study")
                        }
                    }
                ) {
                    tabs.forEach { tab ->
                        val selected = selectedTabId == tab.id
                        NavigationRailItem(
                            selected = selected,
                            onClick = { onSelectTab(tab.id) },
                            icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1) },
                            modifier = Modifier.testTag("nav_tab_${tab.id}")
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SchoolLogoBadge(size = 44.dp, cornerRadius = 11.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "BHSS Smart",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = profile.displayName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        RoleTagBadge(profile.role)
                                    }
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { showNotificationsSheet = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("notifications_bell_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (totalNoticeCount > 0) {
                                            Badge { Text(totalNoticeCount.toString()) }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Notifications, contentDescription = "Campus Alerts & Events")
                                }
                            }
                            IconButton(
                                onClick = { showSettingsSheet = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("settings_menu_button")
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = "Settings & About")
                            }
                            IconButton(
                                onClick = { showAccountSheet = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("account_menu_button")
                            ) {
                                Icon(Icons.Default.AccountCircle, contentDescription = "Google Account & Sign Out")
                            }
                        }
                    )
                },
                floatingActionButton = {
                    if (!useRail) {
                        ExtendedFloatingActionButton(
                            onClick = onOpenAiAssistant,
                            icon = { Icon(Icons.Default.AutoAwesome, contentDescription = "Open Smart Study") },
                            text = { Text("Smart Study") },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("ai_assistant_fab")
                        )
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            tabs.forEach { tab ->
                                val selected = selectedTabId == tab.id
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { onSelectTab(tab.id) },
                                    icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag("nav_tab_${tab.id}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize()) {
                    if (schoolConfig.backgroundImageUrl.isNotBlank()) {
                        GalleryImage(
                            imageSource = schoolConfig.backgroundImageUrl,
                            contentDescription = "Blessed Hope Smart Campus Background",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(0.09f)
                        )
                    }
                    content(innerPadding)
                }
            }
        }
    }

    if (showNotificationsSheet) {
        ModalBottomSheet(onDismissRequest = { showNotificationsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(
                    "Campus Notifications & Notices",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(parentAlerts.take(8)) { alert ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(Modifier.padding(12.dp)) {
                                Text(
                                    "${alert.alertType} • ${alert.studentName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(alert.message, style = MaterialTheme.typography.bodySmall)
                                val timeStr = alert.createdAt?.toDate()?.let {
                                    SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(it)
                                } ?: "Just now"
                                Text(
                                    "By ${alert.authorName} • $timeStr",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    items(schoolEvents.take(5)) { ev ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Event, contentDescription = ev.title)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(ev.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${ev.date} • ${ev.type}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                GeminiCompanionSettingsCard(profile = profile, viewModel = viewModel)
                AboutBhssSmartCard()
                OfficialBrandFooter()
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showAccountSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAccountSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text("Google Account & Session", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = profile.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(Modifier.width(8.dp))
                            RoleTagBadge(profile.role)
                        }
                        if (profile.email.isNotBlank()) {
                            Text(profile.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (profile.role == "TEACHER") {
                            val teacherSubs = profile.effectiveSubjects()
                            val teacherCls = profile.effectiveClasses()
                            Text(
                                "Attached Subjects: ${teacherSubs.ifEmpty { listOf("Not attached yet") }.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "Attached Classes: ${teacherCls.ifEmpty { listOf("Not attached yet") }.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            if (profile.grade.isNotBlank()) {
                                Text("Class / Scope: ${profile.grade}", style = MaterialTheme.typography.bodySmall)
                            }
                            if (profile.assignedSubject.isNotBlank()) {
                                Text("Subject Focus: ${profile.assignedSubject}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        showAccountSheet = false
                        showSettingsSheet = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("account_open_settings_button")
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Settings & AI Companion")
                }

                if (viewModel.currentUserEmail.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "Administrator Portal Switcher",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "ADMIN" to "Admin",
                            "TEACHER" to "Teacher",
                            "LEARNER" to "Student",
                            "PARENT" to "Parent"
                        ).forEach { (roleKey, label) ->
                            FilterChip(
                                selected = profile.role == roleKey,
                                onClick = {
                                    viewModel.switchAdminOwnRole(roleKey)
                                    showAccountSheet = false
                                },
                                label = { Text(label, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("switch_portal_${roleKey.lowercase()}")
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                AboutBhssSmartCard()
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        showAccountSheet = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign Out")
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out & Switch Google Account", fontWeight = FontWeight.Bold)
                }
                OfficialBrandFooter()
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun GeminiCompanionSettingsCard(
    profile: UserProfile,
    viewModel: SchoolViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val questionsUsedToday by viewModel.geminiQuestionsUsedToday.collectAsStateWithLifecycle()

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "BHSS Smart AI Companion",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "Active",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(
                        text = "Questions used today: $questionsUsedToday",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Signed in: ${profile.email.ifBlank { profile.displayName }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = "BHSS Smart runs automatically in the background for every signed-in account — no API key or connect button is needed. Text questions only.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedButton(
                onClick = { openExternalUrlSafe(context, "https://gemini.google.com/") },
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("open_gemini_web_button")
            ) {
                Icon(Icons.Default.OpenInNew, contentDescription = "Open Gemini Web")
                Spacer(Modifier.width(8.dp))
                Text("Open Gemini Web (gemini.google.com)")
            }
        }
    }
}

@Composable
fun AboutBhssSmartCard(modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "About",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "BHSS Smart by Blessed Hope SS Nakaseke",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Every student. Every parent. Every day.",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "Connected Uganda CBC secondary school learning platform for students, teachers, parents, and school administrators at Blessed Hope SS Nakaseke.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
