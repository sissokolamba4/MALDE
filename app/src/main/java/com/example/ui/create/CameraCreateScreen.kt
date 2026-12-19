package com.example.ui.create

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.MidnightCanvas
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.MidnightSurfaceVariant
import com.example.ui.theme.NeonCyan
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun CameraCreateScreen(
    onPublishVideo: (
        videoUrl: String,
        thumbnailKey: String,
        caption: String,
        hasSound: Boolean,
        visibility: String,
        onResult: (Result<String>) -> Unit
    ) -> Unit,
    onStartLive: (String, (Result<String>) -> Unit) -> Unit,
    onEndLive: (String) -> Unit,
    onNavigateToFeed: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var mode by remember { mutableStateOf(0) } // 0 = Camera, 1 = Live
    var previewUri by remember { mutableStateOf<Uri?>(null) }
    var caption by remember { mutableStateOf("") }
    var visibility by remember { mutableStateOf("public") }
    var hasSound by remember { mutableStateOf(true) }
    var isPublishing by remember { mutableStateOf(false) }

    var liveTitle by remember { mutableStateOf("") }
    var activeLiveId by remember { mutableStateOf<String?>(null) }
    var liveSeconds by remember { mutableStateOf(0) }

    var useFrontCamera by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        hasCameraPermission = perms[Manifest.permission.CAMERA] == true &&
            perms[Manifest.permission.RECORD_AUDIO] == true
    }

    // Zero-permission Photo Picker for importing video clips cleanly
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            previewUri = uri
        }
    }

    LaunchedEffect(activeLiveId) {
        if (activeLiveId != null) {
            liveSeconds = 0
            while (activeLiveId != null) {
                delay(1000)
                liveSeconds++
            }
        }
    }

    Scaffold(
        containerColor = MidnightCanvas,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        if (previewUri != null) {
            // Preview & Publish Step
            val uri = previewUri!!
            val previewPlayer = remember(uri) {
                ExoPlayer.Builder(context).build().apply {
                    setMediaItem(MediaItem.fromUri(uri))
                    repeatMode = Player.REPEAT_MODE_ONE
                    prepare()
                    playWhenReady = true
                }
            }
            LaunchedEffect(hasSound) {
                previewPlayer.volume = if (hasSound) 1f else 0f
            }
            DisposableEffect(previewPlayer) {
                onDispose { previewPlayer.release() }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .background(MidnightSurface, RoundedCornerShape(20.dp))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                useController = true
                                player = previewPlayer
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it.take(300) },
                    label = { Text(strings.captionLabel) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("publish_caption_input")
                )

                Text(strings.visibilityLabel, style = MaterialTheme.typography.titleMedium, color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = visibility == "public",
                        onClick = { visibility = "public" },
                        label = { Text(strings.visibilityPublic) },
                        leadingIcon = { Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ElectricCoral.copy(alpha = 0.25f)),
                        modifier = Modifier.testTag("visibility_public_chip")
                    )
                    FilterChip(
                        selected = visibility == "followers_only",
                        onClick = { visibility = "followers_only" },
                        label = { Text(strings.visibilityFollowersOnly) },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonCyan.copy(alpha = 0.25f)),
                        modifier = Modifier.testTag("visibility_followers_chip")
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(strings.includeSoundLabel, color = Color.White, style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = hasSound, onCheckedChange = { hasSound = it })
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { previewUri = null },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(strings.cancel)
                    }
                    Button(
                        onClick = {
                            isPublishing = true
                            onPublishVideo(
                                uri.toString(),
                                "neon_dance",
                                caption,
                                hasSound,
                                visibility
                            ) { res ->
                                isPublishing = false
                                res.onSuccess {
                                    previewUri = null
                                    caption = ""
                                    onNavigateToFeed()
                                }.onFailure { err ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(err.message ?: "Error")
                                    }
                                }
                            }
                        },
                        enabled = !isPublishing,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("publish_video_button")
                    ) {
                        Text(strings.publishButton)
                    }
                }
            }
        } else {
            // Camera / Live Capture Surface
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                if (hasCameraPermission) {
                    val previewView = remember { PreviewView(context) }
                    LaunchedEffect(useFrontCamera) {
                        val cameraProvider = ProcessCameraProvider.getInstance(context).get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        val recorder = Recorder.Builder()
                            .setQualitySelector(QualitySelector.from(Quality.SD))
                            .build()
                        val capture = VideoCapture.withOutput(recorder)
                        videoCapture = capture
                        val selector = if (useFrontCamera) {
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        } else {
                            CameraSelector.DEFAULT_BACK_CAMERA
                        }
                        try {
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                        } catch (_: Exception) {
                        }
                    }

                    AndroidView(
                        factory = { previewView },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Surface(
                        color = MidnightSurface,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, MidnightSurfaceVariant),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                            .fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = null,
                                tint = ElectricCoral,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = strings.permissionCameraMicRequired,
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color.White
                            )
                            Button(
                                onClick = {
                                    permissionLauncher.launch(
                                        arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral)
                            ) {
                                Text(strings.grantPermissionButton)
                            }
                        }
                    }
                }

                // Top Mode Switcher: Caméra | Live
                Column(
                    modifier = Modifier
                        .statusBarsPadding()
                        .align(Alignment.TopCenter)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SingleChoiceSegmentedButtonRow {
                        SegmentedButton(
                            selected = mode == 0,
                            onClick = { mode = 0 },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            modifier = Modifier.testTag("camera_mode_tab")
                        ) {
                            Text(strings.cameraModeRecord)
                        }
                        SegmentedButton(
                            selected = mode == 1,
                            onClick = { mode = 1 },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            modifier = Modifier.testTag("live_mode_tab")
                        ) {
                            Text(strings.cameraModeLive)
                        }
                    }
                }

                // Bottom Controls
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(MidnightCanvas.copy(alpha = 0.72f))
                        .padding(horizontal = 20.dp, vertical = 20.dp)
                ) {
                    if (mode == 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    videoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                modifier = Modifier.testTag("pick_video_button")
                            ) {
                                Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.pickVideoFromGallery)
                            }

                            IconButton(
                                onClick = {
                                    val capture = videoCapture ?: return@IconButton
                                    if (isRecording) {
                                        activeRecording?.stop()
                                        activeRecording = null
                                        isRecording = false
                                    } else {
                                        val outFile = File(context.cacheDir, "klip_${System.currentTimeMillis()}.mp4")
                                        val outputOptions = FileOutputOptions.Builder(outFile).build()
                                        val pending = capture.output
                                            .prepareRecording(context, outputOptions)
                                            .let { prep ->
                                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                                    prep.withAudioEnabled()
                                                } else prep
                                            }
                                        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
                                            when (event) {
                                                is VideoRecordEvent.Start -> isRecording = true
                                                is VideoRecordEvent.Finalize -> {
                                                    isRecording = false
                                                    if (!event.hasError()) {
                                                        previewUri = Uri.fromFile(outFile)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                },
                                enabled = hasCameraPermission && videoCapture != null,
                                modifier = Modifier.testTag("record_video_button")
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isRecording) Color.White else ElectricCoral,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.FiberManualRecord,
                                            contentDescription = if (isRecording) strings.stopRecordingButton else strings.recordVideoButton,
                                            tint = if (isRecording) ElectricCoral else Color.White
                                        )
                                    }
                                }
                            }

                            IconButton(onClick = { useFrontCamera = !useFrontCamera }) {
                                Icon(
                                    imageVector = Icons.Default.Cameraswitch,
                                    contentDescription = "Switch Camera",
                                    tint = Color.White
                                )
                            }
                        }
                    } else {
                        // Live Broadcast Mode
                        if (activeLiveId == null) {
                            OutlinedTextField(
                                value = liveTitle,
                                onValueChange = { liveTitle = it.take(120) },
                                label = { Text(strings.liveTitleLabel) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("live_title_input")
                            )
                            Button(
                                onClick = {
                                    onStartLive(liveTitle) { res ->
                                        res.onSuccess { id -> activeLiveId = id }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("start_live_button")
                            ) {
                                Icon(Icons.Default.LiveTv, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.startLiveButton)
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(color = ElectricCoral, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        text = "${strings.liveBadge} • ${liveSeconds}s",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = liveTitle.ifBlank { "Live MALDE" },
                                    color = EmeraldLive,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Button(
                                onClick = {
                                    activeLiveId?.let(onEndLive)
                                    activeLiveId = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MidnightSurfaceVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("stop_live_button")
                            ) {
                                Text(strings.stopLiveButton, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}
