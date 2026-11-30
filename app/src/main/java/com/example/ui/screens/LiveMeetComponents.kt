package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.CloudLiveParticipant
import com.example.data.model.CloudLiveSession
import com.example.ui.theme.SchoolNavy
import com.example.ui.theme.SchoolRed
import com.example.ui.theme.SchoolYellow

@Composable
fun CameraPreviewTile(
    isFrontCamera: Boolean,
    onToggleLens: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    var cameraError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(previewView, isFrontCamera, lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        val listener = Runnable {
            runCatching {
                val provider = providerFuture.get()
                provider.unbindAll()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val selector = if (isFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                provider.bindToLifecycle(lifecycleOwner, selector, preview)
                cameraError = null
            }.onFailure { err ->
                cameraError = err.localizedMessage ?: "Camera preview unavailable"
            }
        }
        providerFuture.addListener(listener, executor)
        onDispose {
            runCatching {
                if (providerFuture.isDone) {
                    providerFuture.get().unbindAll()
                }
            }
        }
    }

    Box(modifier = modifier.background(Color(0xFF0B1120))) {
        if (cameraError == null) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(12.dp)) {
                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = "Camera active",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Camera feed ready",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFE2E8F0)
                    )
                }
            }
        }

        IconButton(
            onClick = onToggleLens,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(48.dp)
                .testTag("meet_flip_camera_inline")
        ) {
            Surface(
                color = Color(0x99000000),
                shape = CircleShape,
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Cameraswitch,
                        contentDescription = "Switch Front/Back Camera",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveMeetHeaderBanner(
    session: CloudLiveSession?,
    participantCount: Int,
    isStaff: Boolean,
    onCopyCodeNotice: (String) -> Unit,
    onUpdateMeetingUrl: (String) -> Unit
) {
    val context = LocalContext.current
    var showMeetLinkDialog by remember { mutableStateOf(false) }
    var meetLinkDraft by remember(session?.meetingUrl) {
        mutableStateOf(session?.meetingUrl.orEmpty())
    }
    val roomCode = session?.meetingCode?.ifBlank { "BHSS-LIVE-2026" } ?: "BHSS-LIVE-2026"
    val externalMeetUrl = normalizeExternalUrl(session?.meetingUrl.orEmpty())

    Surface(
        color = Color(0xFF0F172A),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        color = if (session?.isLive == true) SchoolRed else Color(0xFF334155),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = if (session?.isLive == true) "MEET LIVE" else "ROOM READY",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = roomCode,
                        color = Color(0xFF93C5FD),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("meet_room_code_text")
                    )
                }
                Text(
                    text = "$participantCount joined",
                    color = Color(0xFFCBD5E1),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("BHSS Room Code", roomCode))
                        onCopyCodeNotice("Copied class room code: $roomCode")
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFF475569)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("meet_copy_code_button")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Room Code", modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Code", maxLines = 1, softWrap = false)
                }

                if (externalMeetUrl != null) {
                    Button(
                        onClick = { openExternalUrlSafe(context, externalMeetUrl) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A), contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("meet_open_google_meet_button")
                    ) {
                        Icon(Icons.Default.VideoCall, contentDescription = "Open Google Meet", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Join Google Meet", maxLines = 1, softWrap = false)
                    }
                }

                if (isStaff) {
                    OutlinedButton(
                        onClick = { showMeetLinkDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFEF08A)),
                        border = BorderStroke(1.dp, Color(0xFF64748B)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("meet_configure_link_button")
                    ) {
                        Icon(Icons.Default.Link, contentDescription = "Set Google Meet Link", modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (externalMeetUrl == null) "Attach Meet Link" else "Edit Meet Link", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }

    if (showMeetLinkDialog) {
        AlertDialog(
            onDismissRequest = { showMeetLinkDialog = false },
            title = { Text("Attach Google Meet Call Link") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Paste an external Google Meet room URL (e.g. https://meet.google.com/abc-defg-hij) so students can launch full external video/audio anytime alongside the BHSS Smart whiteboard.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = meetLinkDraft,
                        onValueChange = { meetLinkDraft = it },
                        label = { Text("Google Meet URL") },
                        placeholder = { Text("https://meet.google.com/...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("meet_url_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = meetLinkDraft.trim()
                        val valid = if (trimmed.isBlank()) "" else (normalizeExternalUrl(trimmed) ?: trimmed)
                        onUpdateMeetingUrl(valid)
                        showMeetLinkDialog = false
                    },
                    modifier = Modifier.testTag("save_meet_url_button")
                ) {
                    Text("Save Link", maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (session?.meetingUrl?.isNotBlank() == true) {
                        TextButton(onClick = {
                            meetLinkDraft = ""
                            onUpdateMeetingUrl("")
                            showMeetLinkDialog = false
                        }) {
                            Text("Clear", color = MaterialTheme.colorScheme.error, maxLines = 1, softWrap = false)
                        }
                    }
                    TextButton(onClick = { showMeetLinkDialog = false }) {
                        Text("Cancel", maxLines = 1, softWrap = false)
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveMeetStageAndTiles(
    session: CloudLiveSession?,
    participants: List<CloudLiveParticipant>,
    currentUid: String,
    isStaff: Boolean,
    isFrontCamera: Boolean,
    activeStageTab: String,
    onSelectStageTab: (String) -> Unit,
    onToggleLens: () -> Unit,
    onPinParticipant: (String) -> Unit,
    onLowerHand: (String) -> Unit,
    onLowerAllHands: () -> Unit,
    onMuteStudent: (String, Boolean) -> Unit,
    onRemoveParticipant: (String) -> Unit,
    onStopScreenShare: () -> Unit
) {
    val raisedHands = remember(participants) { participants.filter { it.handRaised } }
    val pinnedUid = session?.pinnedUid.orEmpty()
    val pinnedParticipant = remember(participants, pinnedUid) {
        participants.firstOrNull { it.userId == pinnedUid }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Stage Mode Switcher (Meet-style layout bar)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            listOf(
                Triple("TILES", "Tiles", Icons.Default.GridView),
                Triple("WHITEBOARD", "Board", Icons.Default.Draw),
                Triple("SCREEN", "Screen", Icons.Default.ScreenShare)
            ).forEach { (modeKey, label, icon) ->
                FilterChip(
                    selected = activeStageTab == modeKey,
                    onClick = { onSelectStageTab(modeKey) },
                    leadingIcon = {
                        Icon(icon, contentDescription = label, modifier = Modifier.size(16.dp))
                    },
                    label = { Text(label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("meet_stage_tab_${modeKey.lowercase()}")
                )
            }
        }

        // Raised Hands Notification Strip
        if (raisedHands.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)),
                border = BorderStroke(1.dp, SchoolYellow),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("meet_raised_hands_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.FrontHand,
                            contentDescription = "Raised Hands",
                            tint = Color(0xFFB45309),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${raisedHands.size} raised hand(s): ${raisedHands.joinToString(", ") { it.displayName.substringBefore(" ") }}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF78350F),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isStaff) {
                        Spacer(Modifier.width(8.dp))
                        TextButton(
                            onClick = onLowerAllHands,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("meet_lower_all_hands_button")
                        ) {
                            Text("Lower All", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        // Shared Screen Presentation Stage (if active and selected, or when SCREEN stage selected)
        if (session?.screenSharing == true && (activeStageTab == "SCREEN" || activeStageTab == "TILES")) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.ScreenShare, contentDescription = "Active Screen Share", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "${session.screenShareOwnerName.ifBlank { "Presenter" }} is presenting: ${session.sharedScreenTitle.ifBlank { "Live Stage" }}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (isStaff || session.screenShareOwnerUid == currentUid) {
                            TextButton(onClick = onStopScreenShare) {
                                Text("Stop Share", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    if (session.sharedScreenImage.isNotBlank()) {
                        GalleryImage(
                            imageSource = session.sharedScreenImage,
                            contentDescription = session.sharedScreenTitle.ifBlank { "Shared Screen Slide" },
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 160.dp, max = 260.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(Color.Black.copy(alpha = 0.08f))
                        )
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Live presentation stage projected across all joined participants.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        } else if (activeStageTab == "SCREEN") {
            EmptyStateCard(
                icon = Icons.Default.PresentToAll,
                title = "No Screen Currently Shared",
                subtitle = "Tap Share in the Meet dock below to project a lesson slide or your collaborative board."
            )
        }

        // Pinned Spotlight Tile
        if (pinnedParticipant != null && activeStageTab != "WHITEBOARD") {
            MeetParticipantTileCard(
                participant = pinnedParticipant,
                isSelf = pinnedParticipant.userId == currentUid,
                isPinned = true,
                isFrontCamera = isFrontCamera,
                isStaff = isStaff,
                tileHeightDp = 216,
                onToggleLens = onToggleLens,
                onTogglePin = { onPinParticipant("") },
                onLowerHand = { onLowerHand(pinnedParticipant.userId) },
                onMuteToggle = { muted -> onMuteStudent(pinnedParticipant.userId, muted) },
                onRemove = { onRemoveParticipant(pinnedParticipant.userId) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("meet_pinned_spotlight_${pinnedParticipant.userId}")
            )
        }

        // 2-Column Video / Avatar Participant Grid
        if (activeStageTab == "TILES" || pinnedParticipant == null) {
            val gridParticipants = participants.filter { it.userId != pinnedParticipant?.userId }
            if (gridParticipants.isEmpty() && pinnedParticipant == null) {
                Surface(
                    color = Color(0xFF0F172A),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = "Waiting for participants",
                            tint = Color(0xFF93C5FD),
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Meet Stage Ready",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Join the live room or turn on your camera/mic to appear on the video tile stage.",
                            color = Color(0xFFCBD5E1),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            } else {
                gridParticipants.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { p ->
                            MeetParticipantTileCard(
                                participant = p,
                                isSelf = p.userId == currentUid,
                                isPinned = p.userId == pinnedUid,
                                isFrontCamera = isFrontCamera,
                                isStaff = isStaff,
                                tileHeightDp = 160,
                                onToggleLens = onToggleLens,
                                onTogglePin = {
                                    onPinParticipant(if (p.userId == pinnedUid) "" else p.userId)
                                },
                                onLowerHand = { onLowerHand(p.userId) },
                                onMuteToggle = { muted -> onMuteStudent(p.userId, muted) },
                                onRemove = { onRemoveParticipant(p.userId) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("meet_tile_${p.userId}")
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MeetParticipantTileCard(
    participant: CloudLiveParticipant,
    isSelf: Boolean,
    isPinned: Boolean,
    isFrontCamera: Boolean,
    isStaff: Boolean,
    tileHeightDp: Int,
    onToggleLens: () -> Unit,
    onTogglePin: () -> Unit,
    onLowerHand: () -> Unit,
    onMuteToggle: (Boolean) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val borderColor = when {
        participant.handRaised -> SchoolYellow
        isPinned -> Color(0xFF38BDF8)
        !participant.audioMuted -> Color(0xFF22C55E)
        else -> Color(0xFF334155)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(if (participant.handRaised || isPinned) 2.dp else 1.dp, borderColor),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF111827)),
        modifier = modifier.height(tileHeightDp.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (isSelf && !participant.videoMuted) {
                CameraPreviewTile(
                    isFrontCamera = isFrontCamera,
                    onToggleLens = onToggleLens,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    if (participant.role == "TEACHER" || participant.role == "ADMIN") SchoolNavy else Color(0xFF1E293B),
                                    Color(0xFF0F172A)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            color = if (participant.role == "TEACHER" || participant.role == "ADMIN") Color(0xFF2563EB) else Color(0xFF475569),
                            shape = CircleShape,
                            modifier = Modifier.size(if (tileHeightDp >= 200) 64.dp else 46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = participant.displayName.trim().take(1).uppercase().ifBlank { "B" },
                                    color = Color.White,
                                    style = if (tileHeightDp >= 200) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (participant.videoMuted) "Camera off" else "Video active",
                            color = Color(0xFF94A3B8),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                }
            }

            // Top-left status badges (Pin + Hand Raised)
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isPinned) {
                    Surface(color = Color(0xCC0284C7), shape = RoundedCornerShape(50)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = Color.White, modifier = Modifier.size(11.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Pinned", color = Color.White, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                        }
                    }
                }
                if (participant.handRaised) {
                    Surface(
                        color = SchoolYellow,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("tile_hand_raised_${participant.userId}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.FrontHand, contentDescription = "Hand Raised", tint = Color(0xFF78350F), modifier = Modifier.size(11.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Hand", color = Color(0xFF78350F), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            // Top-right tile actions menu (Pin, Staff Mute/Lower Hand/Remove)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart.let { if (isSelf && !participant.videoMuted) Alignment.BottomEnd else Alignment.TopEnd })
                    .padding(2.dp)
            ) {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("meet_tile_menu_${participant.userId}")
                ) {
                    Surface(color = Color(0x88000000), shape = CircleShape, modifier = Modifier.size(28.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Tile Actions",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(if (isPinned) "Unpin Speaker" else "Pin to Spotlight") },
                        leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onTogglePin()
                        }
                    )
                    if (isStaff && participant.handRaised) {
                        DropdownMenuItem(
                            text = { Text("Lower Hand") },
                            leadingIcon = { Icon(Icons.Default.PanToolAlt, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onLowerHand()
                            }
                        )
                    }
                    if (isStaff && participant.role != "TEACHER" && participant.role != "ADMIN") {
                        DropdownMenuItem(
                            text = { Text(if (participant.mutedByTeacher) "Allow Student Mic" else "Mute Student") },
                            leadingIcon = { Icon(if (participant.mutedByTeacher) Icons.Default.Mic else Icons.Default.MicOff, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onMuteToggle(!participant.mutedByTeacher)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Remove from Room", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Default.PersonRemove, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                onRemove()
                            }
                        )
                    }
                }
            }

            // Bottom overlay bar with name + mic icon
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xCC020617))
                        )
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = buildString {
                        append(participant.displayName)
                        if (isSelf) append(" (You)")
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = if (participant.audioMuted) Icons.Default.MicOff else Icons.Default.Mic,
                    contentDescription = if (participant.audioMuted) "Muted" else "Mic Live",
                    tint = if (participant.audioMuted) Color(0xFFFCA5A5) else Color(0xFF4ADE80),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveMeetControlBar(
    isJoinedOrHost: Boolean,
    audioMuted: Boolean,
    videoMuted: Boolean,
    handRaised: Boolean,
    screenSharing: Boolean,
    micLockedByTeacher: Boolean,
    isStaff: Boolean,
    onToggleMic: () -> Unit,
    onToggleVideo: () -> Unit,
    onFlipCamera: () -> Unit,
    onToggleHandRaise: () -> Unit,
    onToggleScreenShare: () -> Unit,
    onLeaveOrEnd: () -> Unit
) {
    if (!isJoinedOrHost) return

    Surface(
        color = Color(0xFF0F172A),
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("meet_control_dock")
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = onToggleMic,
                enabled = !micLockedByTeacher,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (audioMuted) Color(0xFF334155) else Color(0xFF16A34A),
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("live_audio_mute_button")
            ) {
                Icon(if (audioMuted) Icons.Default.MicOff else Icons.Default.Mic, contentDescription = "Toggle Mic", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (audioMuted) "Mic Off" else "Mic On", maxLines = 1, softWrap = false)
            }

            FilledTonalButton(
                onClick = onToggleVideo,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (videoMuted) Color(0xFF334155) else Color(0xFF2563EB),
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("live_video_mute_button")
            ) {
                Icon(if (videoMuted) Icons.Default.VideocamOff else Icons.Default.Videocam, contentDescription = "Toggle Camera", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (videoMuted) "Cam Off" else "Cam On", maxLines = 1, softWrap = false)
            }

            if (!videoMuted) {
                FilledTonalButton(
                    onClick = onFlipCamera,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color(0xFF1E293B),
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("live_flip_camera_button")
                ) {
                    Icon(Icons.Default.Cameraswitch, contentDescription = "Flip Camera", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Flip", maxLines = 1, softWrap = false)
                }
            }

            FilledTonalButton(
                onClick = onToggleHandRaise,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (handRaised) SchoolYellow else Color(0xFF334155),
                    contentColor = if (handRaised) Color(0xFF1E293B) else Color.White
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("live_hand_raise_button")
            ) {
                Icon(Icons.Default.FrontHand, contentDescription = if (handRaised) "Lower Hand" else "Raise Hand", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (handRaised) "Lower" else "Hand", maxLines = 1, softWrap = false)
            }

            FilledTonalButton(
                onClick = onToggleScreenShare,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (screenSharing) Color(0xFF0284C7) else Color(0xFF334155),
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("live_screen_share_button")
            ) {
                Icon(if (screenSharing) Icons.Default.StopScreenShare else Icons.Default.ScreenShare, contentDescription = "Share Screen", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (screenSharing) "Stop Share" else "Share", maxLines = 1, softWrap = false)
            }

            Button(
                onClick = onLeaveOrEnd,
                colors = ButtonDefaults.buttonColors(containerColor = SchoolRed, contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("live_leave_or_end_button")
            ) {
                Icon(Icons.Default.CallEnd, contentDescription = if (isStaff) "End Live Class" else "Leave Call", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isStaff) "End" else "Leave", maxLines = 1, softWrap = false)
            }
        }
    }
}
