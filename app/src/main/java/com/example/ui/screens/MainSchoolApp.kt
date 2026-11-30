package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import com.example.R
import com.example.data.database.SchoolDatabase
import com.example.data.model.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.data.repository.AiRepository
import com.example.data.repository.FirestoreSchoolRepository
import com.example.data.repository.UserGeminiPreferences
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOut
import com.example.ui.viewmodel.SchoolViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MainSchoolApp(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var authError by remember { mutableStateOf<String?>(null) }
    var preferAdminPortal by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { authError = null },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            authError = authError,
            onAuthSuccess = { isAdminFlow ->
                preferAdminPortal = isAdminFlow
                authError = null
            },
            onAuthError = { msg -> authError = msg }
        )
    } else {
        key(user.uid) {
            AuthenticatedSchoolRoot(
                currentUserId = user.uid,
                userEmail = user.email.orEmpty(),
                userName = user.displayName.orEmpty(),
                userPhotoUrl = user.photoUrl?.toString(),
                preferAdminPortal = preferAdminPortal,
                onAdminAutoRouted = { preferAdminPortal = false },
                onSignOut = {
                    preferAdminPortal = false
                    signOut(
                        credentialManager = credentialManager,
                        scope = scope
                    )
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedSchoolRoot(
    currentUserId: String,
    userEmail: String,
    userName: String,
    userPhotoUrl: String?,
    preferAdminPortal: Boolean,
    onAdminAutoRouted: () -> Unit,
    onSignOut: () -> Unit
) {
    val schoolViewModel: SchoolViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val roomDb = Room.databaseBuilder(
                    app.applicationContext,
                    SchoolDatabase::class.java,
                    "blessed_hope_school_db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build()
                val aiUsageStore = UserGeminiPreferences(app.applicationContext)
                SchoolViewModel(
                    repository = FirestoreSchoolRepository(db = db, localDb = roomDb),
                    aiRepository = AiRepository(usageStore = aiUsageStore),
                    aiUsageStore = aiUsageStore,
                    currentUserId = currentUserId,
                    currentUserEmail = userEmail,
                    currentUserPhotoUrl = userPhotoUrl,
                    currentUserDefaultName = userName
                )
            }
        }
    )

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val presenceScope = rememberCoroutineScope()

    val profileState by schoolViewModel.myProfile.collectAsStateWithLifecycle()
    val activeQuiz by schoolViewModel.activeQuiz.collectAsStateWithLifecycle()
    var showAiSheet by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, schoolViewModel) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_START -> schoolViewModel.setUserPresence(true)
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> schoolViewModel.setUserPresence(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val isSignedInActive = (profileState as? UiState.Success)?.data != null
    LaunchedEffect(isSignedInActive) {
        if (!isSignedInActive) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(60_000L)
            schoolViewModel.setUserPresenceNow(true)
        }
    }

    val handleSignOut: () -> Unit = remember(schoolViewModel, onSignOut) {
        {
            presenceScope.launch {
                kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                    schoolViewModel.setUserPresenceNow(false)
                }
                onSignOut()
            }
        }
    }

    LaunchedEffect(preferAdminPortal, profileState) {
        if (!preferAdminPortal) return@LaunchedEffect
        val isBootstrappedAdmin = userEmail.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
        when (val st = profileState) {
            is UiState.Success -> {
                val existing = st.data
                when {
                    existing?.role == "ADMIN" -> onAdminAutoRouted()
                    !isBootstrappedAdmin -> {
                        schoolViewModel.showStatus("Admin Console is restricted to assigned Administrators or $BOOTSTRAPPED_ADMIN_EMAIL")
                        onAdminAutoRouted()
                    }
                    existing == null -> {
                        schoolViewModel.completeOnboarding(
                            displayName = userName.ifBlank { "Head Administrator" },
                            role = "ADMIN",
                            grade = "All Grades"
                        )
                        onAdminAutoRouted()
                    }
                    else -> {
                        schoolViewModel.switchAdminOwnRole("ADMIN")
                        onAdminAutoRouted()
                    }
                }
            }
            else -> Unit
        }
    }

    when (val state = profileState) {
        UiState.Loading -> {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        SchoolLogoBadge(size = 84.dp, cornerRadius = 20.dp)
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "BHSS Smart",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Every student. Every parent. Every day.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(20.dp))
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text("Syncing your BHSS Smart account...", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        text = "BHSS Smart by Blessed Hope SS Nakaseke",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }

        is UiState.Error -> {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Connection Issue", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = handleSignOut) {
                        Text("Sign Out & Retry")
                    }
                }
            }
        }

        is UiState.Success -> {
            val profile = state.data
            if (profile == null) {
                RoleOnboardingScreen(
                    viewModel = schoolViewModel,
                    onSignOut = handleSignOut
                )
            } else if (profile.isBlocked) {
                BlockedAccountScreen(
                    displayName = profile.displayName,
                    onSignOut = handleSignOut
                )
            } else if (activeQuiz != null) {
                QuizActiveScreen(viewModel = schoolViewModel)
            } else {
                when (profile.role) {
                    "TEACHER" -> TeacherDashboard(
                        viewModel = schoolViewModel,
                        profile = profile,
                        onOpenAiAssistant = { showAiSheet = true },
                        onSignOut = handleSignOut
                    )
                    "PARENT" -> ParentDashboard(
                        viewModel = schoolViewModel,
                        profile = profile,
                        onOpenAiAssistant = { showAiSheet = true },
                        onSignOut = handleSignOut
                    )
                    "ADMIN" -> AdminDashboard(
                        viewModel = schoolViewModel,
                        profile = profile,
                        onOpenAiAssistant = { showAiSheet = true },
                        onSignOut = handleSignOut
                    )
                    else -> LearnerDashboard(
                        viewModel = schoolViewModel,
                        profile = profile,
                        onOpenAiAssistant = { showAiSheet = true },
                        onSignOut = handleSignOut
                    )
                }

                if (showAiSheet) {
                    AiAssistantSheet(
                        viewModel = schoolViewModel,
                        profile = profile,
                        onDismiss = { showAiSheet = false }
                    )
                }
            }
        }
    }
}
