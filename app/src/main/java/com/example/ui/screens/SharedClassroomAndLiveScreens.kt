package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CloudGalleryMedia
import com.example.data.model.UserProfile
import com.example.data.model.effectiveClasses
import com.example.data.model.effectiveSubjects
import com.example.ui.theme.SchoolNavy
import com.example.ui.theme.SchoolRed
import com.example.ui.theme.SchoolYellow
import com.example.ui.viewmodel.SchoolViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveClassAndChatSection(
    viewModel: SchoolViewModel,
    profile: UserProfile
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val liveSession by viewModel.liveSession.collectAsStateWithLifecycle()
    val liveParticipants by viewModel.liveParticipants.collectAsStateWithLifecycle()
    val myParticipant by viewModel.myLiveParticipant.collectAsStateWithLifecycle()
    val liveQuestions by viewModel.liveQuestions.collectAsStateWithLifecycle()
    val whiteboardStrokes by viewModel.whiteboardStrokes.collectAsStateWithLifecycle()
    val reactions by viewModel.reactionTriggers.collectAsStateWithLifecycle()
    val classMessages by viewModel.classMessages.collectAsStateWithLifecycle()
    val schoolConfig by viewModel.schoolConfig.collectAsStateWithLifecycle()
    val selectedSubject by viewModel.selectedChatSubject.collectAsStateWithLifecycle()
    val selectedGrade by viewModel.selectedChatGrade.collectAsStateWithLifecycle()

    val isStaff = profile.role == "TEACHER" || profile.role == "ADMIN"
    val isTeacher = profile.role == "TEACHER"

    val allowedSubjects = remember(profile, schoolConfig.subjects) {
        if (isTeacher) profile.effectiveSubjects() else schoolConfig.subjects
    }
    val allowedClasses = remember(profile, schoolConfig.classes) {
        if (isTeacher) profile.effectiveClasses() else schoolConfig.classes
    }

    LaunchedEffect(allowedSubjects, allowedClasses) {
        if (isTeacher && allowedSubjects.isNotEmpty() && allowedClasses.isNotEmpty()) {
            val validSub = if (selectedSubject in allowedSubjects) selectedSubject else allowedSubjects.first()
            val validCls = if (selectedGrade in allowedClasses) selectedGrade else allowedClasses.first()
            if (validSub != selectedSubject || validCls != selectedGrade) {
                viewModel.selectChatRoom(validSub, validCls)
            }
        }
    }

    var subTab by remember { mutableIntStateOf(0) } // 0 = Live & Whiteboard, 1 = Class Discussion
    var questionInput by remember { mutableStateOf("") }
    var chatInput by remember { mutableStateOf("") }
    var topicDraft by remember(liveSession?.topic) {
        mutableStateOf(liveSession?.topic ?: "Electromagnetism & Induced Currents")
    }
    var joinedViewer by remember { mutableStateOf(false) }
    var wasJoinedOnServer by remember { mutableStateOf(false) }
    var localAudioMuted by remember { mutableStateOf(true) }
    var localVideoMuted by remember { mutableStateOf(true) }
    var isFrontCamera by remember { mutableStateOf(true) }
    var activeStageTab by remember { mutableStateOf("TILES") }
    var showScreenShareChooser by remember { mutableStateOf(false) }

    LaunchedEffect(liveSession?.stageMode) {
        val remoteStage = liveSession?.stageMode
        if (!remoteStage.isNullOrBlank()) {
            activeStageTab = remoteStage
        }
    }

    LaunchedEffect(myParticipant?.joined, liveSession?.isLive) {
        if (liveSession?.isLive != true) {
            joinedViewer = false
            wasJoinedOnServer = false
        } else {
            val serverJoined = myParticipant?.joined == true
            if (serverJoined) {
                joinedViewer = true
                wasJoinedOnServer = true
            } else if (wasJoinedOnServer) {
                joinedViewer = false
                wasJoinedOnServer = false
            }
        }
    }

    // Keep local mute synced with teacher lock
    val lockedByTeacher = !isStaff && (
        myParticipant?.mutedByTeacher == true || liveSession?.muteAllStudents == true
    )
    val effectiveAudioMuted = if (lockedByTeacher) true else (myParticipant?.audioMuted ?: localAudioMuted)
    val effectiveVideoMuted = myParticipant?.videoMuted ?: localVideoMuted
    val amSharingScreen = liveSession?.screenSharing == true && liveSession?.screenShareOwnerUid == profile.userId

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            localAudioMuted = false
            viewModel.updateMyLiveMedia(audioMuted = false, videoMuted = effectiveVideoMuted)
        } else {
            viewModel.showStatus("Microphone permission is needed to unmute audio in live class.")
        }
    }

    val camPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            localVideoMuted = false
            viewModel.updateMyLiveMedia(audioMuted = effectiveAudioMuted, videoMuted = false)
        } else {
            viewModel.showStatus("Camera permission is needed to enable live video.")
        }
    }

    val screenSlidePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val dataUrl = compressPickedImageToDataUrl(context, uri)
                if (dataUrl != null) {
                    viewModel.toggleLiveScreenShare(
                        sharing = true,
                        sharedImage = dataUrl,
                        sharedTitle = "Shared Slide • ${profile.displayName}"
                    )
                } else {
                    viewModel.showStatus("Could not process selected screen/slide image")
                }
            }
        }
    }

    fun handleToggleMic() {
        if (lockedByTeacher) {
            viewModel.showStatus("Your microphone is muted by the Teacher.")
            return
        }
        if (!effectiveAudioMuted) {
            localAudioMuted = true
            viewModel.updateMyLiveMedia(audioMuted = true, videoMuted = effectiveVideoMuted)
        } else {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                localAudioMuted = false
                viewModel.updateMyLiveMedia(audioMuted = false, videoMuted = effectiveVideoMuted)
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    fun handleToggleVideo() {
        if (!effectiveVideoMuted) {
            localVideoMuted = true
            viewModel.updateMyLiveMedia(audioMuted = effectiveAudioMuted, videoMuted = true)
        } else {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                localVideoMuted = false
                viewModel.updateMyLiveMedia(audioMuted = effectiveAudioMuted, videoMuted = false)
            } else {
                camPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    // Whiteboard drawing state
    var selectedColorHex by remember { mutableStateOf("#1E3A8A") }
    var currentDragPoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }

    DisposableEffect(Unit) {
        onDispose {
            if (joinedViewer) {
                viewModel.joinOrLeaveLiveViewer(-1L)
                viewModel.leaveLiveParticipant()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TabRow(selectedTabIndex = subTab) {
            Tab(selected = subTab == 0, onClick = { subTab = 0 }, text = { Text("Live & Meet") })
            Tab(selected = subTab == 1, onClick = { subTab = 1 }, text = { Text("Class Discussion") })
        }

        if (isTeacher && (allowedSubjects.isEmpty() || allowedClasses.isEmpty())) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Text(
                    text = "No subjects or classes are attached to your teacher account yet. Ask the School Admin to attach your subjects and classes.",
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(allowedSubjects) { subj ->
                    FilterChip(
                        selected = selectedSubject == subj,
                        onClick = { viewModel.selectChatRoom(subj, selectedGrade) },
                        label = { Text(subj, maxLines = 1) }
                    )
                }
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(allowedClasses) { cls ->
                    FilterChip(
                        selected = selectedGrade == cls,
                        onClick = { viewModel.selectChatRoom(selectedSubject, cls) },
                        label = { Text(cls, maxLines = 1) }
                    )
                }
            }
        }

        if (subTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 88.dp)
            ) {
                item {
                    LiveMeetHeaderBanner(
                        session = liveSession,
                        participantCount = liveParticipants.size.coerceAtLeast((liveSession?.viewerCount ?: 0L).toInt()),
                        isStaff = isStaff,
                        onCopyCodeNotice = { msg -> viewModel.showStatus(msg) },
                        onUpdateMeetingUrl = { url -> viewModel.updateLiveStageSettings(meetingUrl = url) }
                    )
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (liveSession?.isLive == true) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                        ),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = liveSession?.topic ?: "No live broadcast currently active",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Host: ${liveSession?.teacherName?.ifBlank { "BHSS Faculty" } ?: "BHSS Faculty"} • ${liveSession?.subject ?: selectedSubject} (${liveSession?.grade ?: selectedGrade})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (isStaff) {
                                val canHostLive = !isTeacher || (allowedSubjects.isNotEmpty() && allowedClasses.isNotEmpty())
                                OutlinedTextField(
                                    value = topicDraft,
                                    onValueChange = { topicDraft = it },
                                    label = { Text("Live Lesson Topic") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            val nextLive = !(liveSession?.isLive ?: false)
                                            localAudioMuted = !nextLive
                                            localVideoMuted = !nextLive
                                            viewModel.startOrUpdateLiveSession(
                                                isLive = nextLive,
                                                topic = topicDraft,
                                                subject = selectedSubject,
                                                grade = selectedGrade,
                                                quality = liveSession?.quality ?: "720p (HD)",
                                                audioMuted = !nextLive,
                                                videoMuted = !nextLive
                                            )
                                        },
                                        enabled = canHostLive,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        modifier = Modifier.testTag("toggle_live_stream_button")
                                    ) {
                                        Icon(
                                            if (liveSession?.isLive == true) Icons.Default.Stop else Icons.Default.LiveTv,
                                            contentDescription = "Toggle Live"
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (liveSession?.isLive == true) "End Class" else "Go Live", maxLines = 1, softWrap = false)
                                    }

                                    OutlinedButton(
                                        onClick = { viewModel.clearWhiteboard() },
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        Icon(Icons.Default.DeleteSweep, contentDescription = "Clear Board")
                                        Spacer(Modifier.width(4.dp))
                                        Text("Clear Board", maxLines = 1, softWrap = false)
                                    }
                                }
                            } else {
                                Button(
                                    onClick = {
                                        joinedViewer = !joinedViewer
                                        viewModel.joinOrLeaveLiveViewer(if (joinedViewer) 1L else -1L)
                                        if (joinedViewer) {
                                            viewModel.joinLiveParticipant(
                                                audioMuted = true,
                                                videoMuted = true
                                            )
                                        } else {
                                            viewModel.leaveLiveParticipant()
                                        }
                                    },
                                    enabled = liveSession?.isLive == true,
                                    modifier = Modifier.testTag("student_join_live_button")
                                ) {
                                    Text(
                                        text = if (joinedViewer) "Leave Live Session" else "Join Live Session",
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            if (liveSession?.isLive == true && (isStaff || joinedViewer)) {
                                HorizontalDivider()
                                if (lockedByTeacher) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Default.MicOff,
                                                contentDescription = "Muted by Teacher",
                                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                "Your microphone has been muted by the Teacher.",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                }

                                LiveMeetControlBar(
                                    isJoinedOrHost = true,
                                    audioMuted = effectiveAudioMuted,
                                    videoMuted = effectiveVideoMuted,
                                    handRaised = myParticipant?.handRaised == true,
                                    screenSharing = amSharingScreen,
                                    micLockedByTeacher = lockedByTeacher,
                                    isStaff = isStaff,
                                    onToggleMic = { handleToggleMic() },
                                    onToggleVideo = { handleToggleVideo() },
                                    onFlipCamera = { isFrontCamera = !isFrontCamera },
                                    onToggleHandRaise = { viewModel.toggleHandRaised() },
                                    onToggleScreenShare = {
                                        if (amSharingScreen) {
                                            viewModel.toggleLiveScreenShare(sharing = false)
                                        } else {
                                            showScreenShareChooser = true
                                        }
                                    },
                                    onLeaveOrEnd = {
                                        if (isStaff) {
                                            localAudioMuted = true
                                            localVideoMuted = true
                                            viewModel.startOrUpdateLiveSession(
                                                isLive = false,
                                                topic = topicDraft,
                                                subject = selectedSubject,
                                                grade = selectedGrade,
                                                quality = liveSession?.quality ?: "720p (HD)",
                                                audioMuted = true,
                                                videoMuted = true
                                            )
                                        } else {
                                            joinedViewer = false
                                            viewModel.joinOrLeaveLiveViewer(-1L)
                                            viewModel.leaveLiveParticipant()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                // Meet Participant Tiles, Pinned Spotlight, Raised Hands & Screen Stage
                if (liveSession?.isLive == true || liveParticipants.isNotEmpty()) {
                    item {
                        LiveMeetStageAndTiles(
                            session = liveSession,
                            participants = liveParticipants,
                            currentUid = profile.userId,
                            isStaff = isStaff,
                            isFrontCamera = isFrontCamera,
                            activeStageTab = activeStageTab,
                            onSelectStageTab = { mode ->
                                activeStageTab = mode
                                if (isStaff && liveSession?.isLive == true) {
                                    viewModel.updateLiveStageSettings(stageMode = mode)
                                }
                            },
                            onToggleLens = { isFrontCamera = !isFrontCamera },
                            onPinParticipant = { targetUid ->
                                if (isStaff) {
                                    viewModel.updateLiveStageSettings(pinnedUid = targetUid)
                                } else {
                                    viewModel.showStatus("Speaker spotlight synced by Host")
                                }
                            },
                            onLowerHand = { uid -> viewModel.lowerParticipantHand(uid) },
                            onLowerAllHands = { viewModel.lowerAllHands() },
                            onMuteStudent = { uid, muted -> viewModel.teacherMuteStudent(uid, muted) },
                            onRemoveParticipant = { uid -> viewModel.removeLiveParticipant(uid) },
                            onStopScreenShare = { viewModel.toggleLiveScreenShare(sharing = false) }
                        )
                    }
                }

                // Teacher Classroom Controls (Mute All + Per-Student Mute) & Live Participants Roster
                if (liveSession?.isLive == true && (isStaff || liveParticipants.isNotEmpty())) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Live Participants (${liveParticipants.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isStaff) {
                                        Spacer(Modifier.width(8.dp))
                                        val allMuted = liveSession?.muteAllStudents == true
                                        FilledTonalButton(
                                            onClick = { viewModel.toggleMuteAllStudents(!allMuted) },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            modifier = Modifier.testTag("teacher_mute_all_students_button")
                                        ) {
                                            Icon(
                                                if (allMuted) Icons.Default.VolumeUp else Icons.Default.VoiceOverOff,
                                                contentDescription = "Mute All Students",
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (allMuted) "Allow Students Mic" else "Mute All Students", maxLines = 1, softWrap = false)
                                        }
                                    }
                                }

                                if (liveParticipants.isEmpty()) {
                                    Text(
                                        "Participants will appear here as students and teachers join the live class.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    liveParticipants.forEach { participant ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        participant.displayName,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    RoleTagBadge(participant.role)
                                                    if (participant.handRaised) {
                                                        Spacer(Modifier.width(6.dp))
                                                        Icon(
                                                            imageVector = Icons.Default.FrontHand,
                                                            contentDescription = "Hand Raised",
                                                            tint = Color(0xFFB45309),
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    buildString {
                                                        append(if (participant.audioMuted) "Mic Muted" else "Mic Live")
                                                        append(" • ")
                                                        append(if (participant.videoMuted) "Cam Off" else "Cam On")
                                                        if (participant.screenSharing) append(" • Sharing")
                                                        if (participant.mutedByTeacher) append(" • Locked by Teacher")
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (participant.mutedByTeacher) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (isStaff && participant.role != "TEACHER" && participant.role != "ADMIN") {
                                                Spacer(Modifier.width(8.dp))
                                                OutlinedButton(
                                                    onClick = {
                                                        viewModel.teacherMuteStudent(
                                                            targetUid = participant.userId,
                                                            muted = !participant.mutedByTeacher
                                                        )
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                    modifier = Modifier.testTag("teacher_mute_student_${participant.userId}")
                                                ) {
                                                    Text(if (participant.mutedByTeacher) "Unmute" else "Mute", maxLines = 1, softWrap = false)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Real-time Collaborative Whiteboard synced across all devices via Firestore
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Real-Time Shared Whiteboard",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        "#1E3A8A" to SchoolNavy,
                                        "#D21F3C" to SchoolRed,
                                        "#EAB308" to SchoolYellow,
                                        "#15803D" to Color(0xFF15803D)
                                    ).forEach { (hex, col) ->
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(col)
                                                .border(
                                                    width = if (selectedColorHex == hex) 3.dp else 1.dp,
                                                    color = if (selectedColorHex == hex) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                                    shape = CircleShape
                                                )
                                                .clickable { selectedColorHex = hex }
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .clip(MaterialTheme.shapes.medium)
                                    .background(Color.White)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                            ) {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .pointerInput(selectedColorHex) {
                                            detectDragGestures(
                                                onDragStart = { offset ->
                                                    val nx = (offset.x / size.width).coerceIn(0f, 1f)
                                                    val ny = (offset.y / size.height).coerceIn(0f, 1f)
                                                    currentDragPoints = listOf(nx to ny)
                                                },
                                                onDrag = { change, _ ->
                                                    change.consume()
                                                    val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                                                    val ny = (change.position.y / size.height).coerceIn(0f, 1f)
                                                    currentDragPoints = currentDragPoints + (nx to ny)
                                                },
                                                onDragEnd = {
                                                    if (currentDragPoints.size >= 2) {
                                                        viewModel.addWhiteboardStroke(selectedColorHex, 6f, currentDragPoints)
                                                    }
                                                    currentDragPoints = emptyList()
                                                },
                                                onDragCancel = { currentDragPoints = emptyList() }
                                            )
                                        }
                                ) {
                                    whiteboardStrokes.forEach { stroke ->
                                        val pts = stroke.pointsEncoded.split(";").mapNotNull { pair ->
                                            val parts = pair.split(",")
                                            if (parts.size == 2) {
                                                val x = parts[0].toFloatOrNull()
                                                val y = parts[1].toFloatOrNull()
                                                if (x != null && y != null) {
                                                    val px = if (x <= 1.5f) x * size.width else x.coerceIn(0f, size.width)
                                                    val py = if (y <= 1.5f) y * size.height else y.coerceIn(0f, size.height)
                                                    Offset(px, py)
                                                } else null
                                            } else null
                                        }
                                        if (pts.size >= 2) {
                                            val path = Path().apply {
                                                moveTo(pts.first().x, pts.first().y)
                                                pts.drop(1).forEach { lineTo(it.x, it.y) }
                                            }
                                            val strokeColor = runCatching {
                                                Color(android.graphics.Color.parseColor(stroke.colorHex))
                                            }.getOrDefault(SchoolNavy)
                                            drawPath(
                                                path = path,
                                                color = strokeColor,
                                                style = Stroke(
                                                    width = stroke.strokeWidth.toFloat(),
                                                    cap = StrokeCap.Round,
                                                    join = StrokeJoin.Round
                                                )
                                            )
                                        }
                                    }

                                    if (currentDragPoints.size >= 2) {
                                        val path = Path().apply {
                                            moveTo(currentDragPoints.first().first * size.width, currentDragPoints.first().second * size.height)
                                            currentDragPoints.drop(1).forEach {
                                                lineTo(it.first * size.width, it.second * size.height)
                                            }
                                        }
                                        val activeColor = runCatching {
                                            Color(android.graphics.Color.parseColor(selectedColorHex))
                                        }.getOrDefault(SchoolNavy)
                                        drawPath(
                                            path = path,
                                            color = activeColor,
                                            style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("👏", "💡", "✋", "🔥").forEach { emoji ->
                                        AssistChip(
                                            onClick = { viewModel.triggerReaction(emoji) },
                                            label = { Text(emoji) }
                                        )
                                    }
                                }
                                if (reactions.isNotEmpty()) {
                                    Text(reactions.takeLast(4).joinToString(" "))
                                }
                            }
                        }
                    }
                }

                // Live Q&A
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = questionInput,
                            onValueChange = { questionInput = it },
                            label = { Text("Ask a Live Question") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                if (questionInput.isNotBlank()) {
                                    viewModel.addLiveQuestion(questionInput)
                                    questionInput = ""
                                }
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Submit Live Question")
                        }
                    }
                }

                items(liveQuestions, key = { it.id }) { q ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(q.senderName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text(q.text, style = MaterialTheme.typography.bodyMedium)
                            }
                            TextButton(onClick = { viewModel.upvoteLiveQuestion(q.id) }) {
                                Icon(Icons.Default.ThumbUp, contentDescription = "Upvote question", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(q.upvotes.toString())
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (classMessages.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Forum,
                            title = "Start $selectedGrade $selectedSubject Discussion",
                            subtitle = "Messages sync across every signed-in student and teacher device."
                        )
                    }
                }
                items(classMessages, key = { it.id }) { msg ->
                    val isMine = msg.senderUid == profile.userId
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    msg.senderName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(Modifier.width(6.dp))
                                RoleTagBadge(msg.senderRole)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(msg.messageText, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 76.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = chatInput,
                    onValueChange = { chatInput = it },
                    label = { Text("Message $selectedGrade $selectedSubject") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (chatInput.isNotBlank()) {
                            viewModel.sendClassMessage(chatInput)
                            chatInput = ""
                        }
                    },
                    enabled = !isTeacher || (allowedSubjects.isNotEmpty() && allowedClasses.isNotEmpty()),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send Class Message")
                }
            }
        }
    }

    if (showScreenShareChooser) {
        AlertDialog(
            onDismissRequest = { showScreenShareChooser = false },
            title = { Text("Share Screen to Live Class") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Project your live whiteboard workspace or pick a lesson slide, diagram, or screenshot from your device.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = {
                            showScreenShareChooser = false
                            screenSlidePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Share Screen / Slide Photo")
                    }
                    OutlinedButton(
                        onClick = {
                            showScreenShareChooser = false
                            viewModel.toggleLiveScreenShare(
                                sharing = true,
                                sharedImage = "",
                                sharedTitle = "Live Whiteboard • ${profile.displayName}"
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Draw, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Project Live Whiteboard")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showScreenShareChooser = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun DiscussionMonitorPanel(
    viewModel: SchoolViewModel,
    profile: UserProfile
) {
    val allMessages by viewModel.allClassMessages.collectAsStateWithLifecycle()
    val schoolConfig by viewModel.schoolConfig.collectAsStateWithLifecycle()

    val isAdmin = profile.role == "ADMIN"
    val isTeacher = profile.role == "TEACHER"

    val allowedSubjects = remember(profile, schoolConfig.subjects) {
        if (isTeacher) profile.effectiveSubjects() else schoolConfig.subjects
    }
    val allowedClasses = remember(profile, schoolConfig.classes) {
        if (isTeacher) profile.effectiveClasses() else schoolConfig.classes
    }

    var selectedSubjectFilter by remember { mutableStateOf("ALL") }
    var selectedClassFilter by remember { mutableStateOf("ALL") }
    var learnersOnly by remember { mutableStateOf(true) }

    val filteredMessages = remember(
        allMessages,
        allowedSubjects,
        allowedClasses,
        selectedSubjectFilter,
        selectedClassFilter,
        learnersOnly,
        isTeacher
    ) {
        allMessages.filter { msg ->
            val inTeacherScope = if (isTeacher) {
                (allowedSubjects.isEmpty() || allowedSubjects.any { it.equals(msg.subject, ignoreCase = true) }) &&
                    (allowedClasses.isEmpty() || allowedClasses.any { it.equals(msg.grade, ignoreCase = true) })
            } else true
            val matchSubj = selectedSubjectFilter == "ALL" || msg.subject.equals(selectedSubjectFilter, ignoreCase = true)
            val matchClass = selectedClassFilter == "ALL" || msg.grade.equals(selectedClassFilter, ignoreCase = true)
            val matchRole = !learnersOnly || msg.senderRole.equals("Learner", ignoreCase = true) || msg.senderRole.equals("LEARNER", ignoreCase = true)
            inTeacherScope && matchSubj && matchClass && matchRole
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isAdmin) "School-Wide Discussion Monitor" else "Attached Class Discussion Monitor",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isAdmin) {
                            "Review and moderate all learner class discussions across Blessed Hope Smart Campus."
                        } else {
                            "Monitoring learner discussions in your attached subjects & classes (${allowedSubjects.joinToString().ifBlank { "None" }})."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = learnersOnly,
                            onClick = { learnersOnly = !learnersOnly },
                            label = { Text("Learners Only") }
                        )
                        Text(
                            text = "${filteredMessages.size} message(s)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = selectedSubjectFilter == "ALL",
                        onClick = { selectedSubjectFilter = "ALL" },
                        label = { Text("All Attached Subjects") }
                    )
                }
                items(allowedSubjects) { subj ->
                    FilterChip(
                        selected = selectedSubjectFilter == subj,
                        onClick = { selectedSubjectFilter = subj },
                        label = { Text(subj, maxLines = 1) }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = selectedClassFilter == "ALL",
                        onClick = { selectedClassFilter = "ALL" },
                        label = { Text("All Attached Classes") }
                    )
                }
                items(allowedClasses) { cls ->
                    FilterChip(
                        selected = selectedClassFilter == cls,
                        onClick = { selectedClassFilter = cls },
                        label = { Text(cls, maxLines = 1) }
                    )
                }
            }
        }

        if (isTeacher && (allowedSubjects.isEmpty() || allowedClasses.isEmpty())) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Lock,
                    title = "No Classes or Subjects Attached",
                    subtitle = "Ask your School Administrator to attach your subjects and classes to monitor learner discussions."
                )
            }
        } else if (filteredMessages.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Forum,
                    title = "No Discussions Recorded Yet",
                    subtitle = "Learner discussion posts across matching subjects and classes appear here in real time."
                )
            }
        } else {
            items(filteredMessages, key = { it.id }) { msg ->
                val timeStr = msg.createdAt?.toDate()?.let {
                    SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(it)
                } ?: "Just now"
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Text(
                                    msg.senderName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(Modifier.width(6.dp))
                                RoleTagBadge(msg.senderRole)
                            }
                            Text(timeStr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            "${msg.subject} • ${msg.grade}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(msg.messageText, style = MaterialTheme.typography.bodyMedium)
                        if (isAdmin) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(
                                    onClick = { viewModel.deleteClassMessage(msg.id) },
                                    modifier = Modifier.testTag("delete_discussion_msg_${msg.id}")
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove Message", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Remove Message", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CampusGalleryAndEventsView(
    viewModel: SchoolViewModel,
    profile: UserProfile
) {
    val gallery by viewModel.galleryMedia.collectAsStateWithLifecycle()
    val events by viewModel.schoolEvents.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAdmin = profile.role == "ADMIN"

    var campusTab by remember { mutableIntStateOf(0) } // 0 = Photo Gallery, 1 = School Calendar
    var selectedMedia by remember { mutableStateOf<CloudGalleryMedia?>(null) }
    var captionText by remember { mutableStateOf("") }
    var isUploading by remember { mutableStateOf(false) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isUploading = true
            scope.launch {
                val dataUrl = compressPickedImageToDataUrl(context, uri)
                if (dataUrl != null) {
                    val caption = captionText.trim().ifBlank { "Campus moment shared by ${profile.displayName}" }
                    viewModel.addGalleryPhoto(dataUrl, caption)
                    captionText = ""
                } else {
                    viewModel.showStatus("Could not process selected photo")
                }
                isUploading = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TabRow(selectedTabIndex = campusTab) {
            Tab(selected = campusTab == 0, onClick = { campusTab = 0 }, text = { Text("Photo Gallery") })
            Tab(selected = campusTab == 1, onClick = { campusTab = 1 }, text = { Text("School Calendar") })
        }

        if (campusTab == 0) {
            if (isAdmin) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Attach Photo to School Gallery (Admin)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = captionText,
                            onValueChange = { captionText = it },
                            label = { Text("Photo Caption / Description (URLs become clickable links)") },
                            placeholder = { Text("e.g., Sports Day highlights https://example.com") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                imagePickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isUploading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gallery_pick_photo_button")
                        ) {
                            if (isUploading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Compressing & Uploading...")
                            } else {
                                Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Pick Photo")
                                Spacer(Modifier.width(8.dp))
                                Text("Choose Photo from Device")
                            }
                        }
                    }
                }
            } else {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = "School Gallery Viewer", tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "BHSS Smart Campus Gallery (View Only). Official campus photos are published by the School Administrator.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 88.dp)
            ) {
                if (gallery.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.PhotoLibrary,
                            title = "School Gallery",
                            subtitle = if (isAdmin) {
                                "Attach campus, lab, and sports images directly from your device."
                            } else {
                                "Official campus photos uploaded by the School Admin appear here."
                            }
                        )
                    }
                }
                items(gallery, key = { it.id }) { media ->
                    val detectedLinks = remember(media.description, media.imageUrl) {
                        val fromCaption = extractWebUrls(media.description)
                        val fromPhoto = if (!media.imageUrl.startsWith("data:image", ignoreCase = true)) {
                            normalizeExternalUrl(media.imageUrl)
                        } else null
                        (fromCaption + listOfNotNull(fromPhoto)).distinct()
                    }
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedMedia = media }
                    ) {
                        Column {
                            GalleryImage(
                                imageSource = media.imageUrl,
                                contentDescription = media.description,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        LinkifiedCaptionText(
                                            text = media.description,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            "By ${media.uploadedBy}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isAdmin) {
                                        IconButton(
                                            onClick = { viewModel.deleteGalleryPhoto(media.id) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete Photo", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                                detectedLinks.forEach { linkUrl ->
                                    FilledTonalButton(
                                        onClick = { openExternalUrlSafe(context, linkUrl) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .testTag("gallery_open_link_${media.id}")
                                    ) {
                                        Icon(Icons.Default.OpenInNew, contentDescription = "Open link", modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Open Link: $linkUrl",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    OfficialBrandFooter()
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 88.dp)
            ) {
                if (events.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.CalendarMonth,
                            title = "No Scheduled Events",
                            subtitle = "School events posted by Admin or Teachers appear here immediately."
                        )
                    }
                }
                items(events, key = { it.id }) { ev ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Event, contentDescription = ev.title, tint = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ev.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${ev.date} • ${ev.type}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                if (ev.description.isNotBlank()) {
                                    LinkifiedCaptionText(
                                        text = ev.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    OfficialBrandFooter()
                }
            }
        }
    }

    selectedMedia?.let { media ->
        val dialogLinks = remember(media.description, media.imageUrl) {
            val fromCaption = extractWebUrls(media.description)
            val fromPhoto = if (!media.imageUrl.startsWith("data:image", ignoreCase = true)) {
                normalizeExternalUrl(media.imageUrl)
            } else null
            (fromCaption + listOfNotNull(fromPhoto)).distinct()
        }
        Dialog(onDismissRequest = { selectedMedia = null }) {
            Card(shape = MaterialTheme.shapes.large) {
                Column(modifier = Modifier.padding(14.dp)) {
                    GalleryImage(
                        imageSource = media.imageUrl,
                        contentDescription = media.description,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 220.dp, max = 380.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .let { mod ->
                                val photoUrl = if (!media.imageUrl.startsWith("data:image", ignoreCase = true)) {
                                    normalizeExternalUrl(media.imageUrl)
                                } else null
                                if (photoUrl != null) {
                                    mod.clickable { openExternalUrlSafe(context, photoUrl) }
                                } else mod
                            }
                    )
                    Spacer(Modifier.height(10.dp))
                    LinkifiedCaptionText(
                        text = media.description,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text("Shared by ${media.uploadedBy}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    dialogLinks.forEach { linkUrl ->
                        Spacer(Modifier.height(8.dp))
                        FilledTonalButton(
                            onClick = { openExternalUrlSafe(context, linkUrl) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.OpenInNew, contentDescription = "Open link", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(text = "Open Link: $linkUrl", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { selectedMedia = null }, modifier = Modifier.align(Alignment.End)) {
                        Text("Close")
                    }
                }
            }
        }
    }
}
