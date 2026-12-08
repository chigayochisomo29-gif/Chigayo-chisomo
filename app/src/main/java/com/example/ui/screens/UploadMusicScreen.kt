package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.AudioStorageValidator
import com.example.data.model.UploadJobState
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ZestAmber
import com.example.ui.theme.ZestOrange
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadMusicScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val currentUser by viewModel.currentUser.collectAsState()
    val activeUploadJob by viewModel.activeUploadJob.collectAsState()
    val artistUploadJobs by viewModel.artistUploadJobs.collectAsState()
    val isOwner = viewModel.isPlatformOwner(currentUser)
    val isArtist = currentUser?.isArtist == true || isOwner

    var title by remember { mutableStateOf("") }
    var selectedGenre by remember { mutableStateOf("Afro-Pop") }
    var releaseYear by remember { mutableStateOf("2026") }
    var lyrics by remember { mutableStateOf("") }

    var audioFileName by remember { mutableStateOf<String?>(null) }
    var audioUriString by remember { mutableStateOf<String?>(null) }
    var coverUriString by remember { mutableStateOf<String?>(null) }
    var isUploading by remember { mutableStateOf(false) }

    val genres = listOf("Afro-Pop", "Amapiano", "Dancehall", "Gospel", "Hip-Hop", "Acoustic", "Reggae")

    // Audio file picker
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            audioUriString = uri.toString()
            audioFileName = uri.lastPathSegment?.substringAfterLast('/') ?: "audio_track.mp3"
            viewModel.showToast("Audio track selected: $audioFileName")
        }
    }

    // Cover artwork picker
    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            coverUriString = uri.toString()
            viewModel.showToast("Cover artwork selected!")
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Upload New Music", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { viewModel.navigateBack() }) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!isArtist) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Artist or Admin Account Required",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Only verified artists and administrators can publish music to Zest Media. Please switch to an artist account or contact the admin.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // Cover Artwork Picker Box
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clickable {
                        coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    .testTag("upload_cover_picker")
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    if (coverUriString != null) {
                        AsyncImage(
                            model = coverUriString,
                            contentDescription = "Cover preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            color = Color.Black.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Change Artwork", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = "Upload cover",
                                tint = ZestOrange,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Choose Cover Artwork",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(shape = RoundedCornerShape(4.dp), color = ZestOrange.copy(alpha = 0.2f)) {
                                    Text(
                                        "REQUIRED",
                                        color = ZestOrange,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Every song on Zest Media must have a cover artwork",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Audio File Selector
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (audioUriString != null) NeonEmerald.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        audioPicker.launch("audio/*")
                    }
                    .testTag("upload_audio_picker")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = if (audioUriString != null) Icons.Default.CheckCircle else Icons.Default.AudioFile,
                            contentDescription = null,
                            tint = if (audioUriString != null) NeonEmerald else ElectricCyan,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = if (audioFileName != null) audioFileName!! else "Select Audio File (MP3, WAV, AAC)",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (audioUriString != null) "Ready for upload & streaming" else "Tap to browse local device storage",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = { audioPicker.launch("audio/*") },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (audioUriString != null) NeonEmerald else MaterialTheme.colorScheme.primary
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(if (audioUriString != null) "Replace" else "Browse")
                    }
                }
            }

            // Track Details
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Song Title *") },
                placeholder = { Text("e.g. Mtendere, Tsogolo, Dziko") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("upload_title_field"),
                shape = RoundedCornerShape(12.dp)
            )

            // Genre Selector
            Text(
                text = "Select Music Genre",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                genres.take(4).forEach { g ->
                    FilterChip(
                        selected = selectedGenre == g,
                        onClick = { selectedGenre = g },
                        label = { Text(g, fontSize = 12.sp) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                genres.drop(4).forEach { g ->
                    FilterChip(
                        selected = selectedGenre == g,
                        onClick = { selectedGenre = g },
                        label = { Text(g, fontSize = 12.sp) }
                    )
                }
            }

            OutlinedTextField(
                value = releaseYear,
                onValueChange = { releaseYear = it },
                label = { Text("Release Year") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = lyrics,
                onValueChange = { lyrics = it },
                label = { Text("Lyrics (Optional)") },
                placeholder = { Text("Write or paste lyrics here...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp),
                shape = RoundedCornerShape(12.dp)
            )

            // Artist credit info
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = ZestOrange)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Publishing Artist:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = currentUser?.fullName ?: "Artist",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Live Cloud Upload Progress Banner
            activeUploadJob?.let { job ->
                if (isUploading || (job.state != UploadJobState.COMPLETED && job.state != UploadJobState.FAILED)) {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = ElectricCyan.copy(alpha = 0.12f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${job.state.label}...",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = ElectricCyan
                                )
                                Text(
                                    text = "${(job.progress * 100).toInt()}%",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            LinearProgressIndicator(
                                progress = { job.progress.coerceIn(0f, 1f) },
                                color = ElectricCyan,
                                trackColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Text(
                                text = "Target bucket: ${job.audioBucket} • Path: ${job.audioObjectPath}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Submit Button
            Button(
                onClick = {
                    if (title.isBlank()) {
                        viewModel.showToast("Please enter song title")
                        return@Button
                    }
                    if (audioUriString.isNullOrBlank()) {
                        viewModel.showToast("Please select a real audio file (MP3, WAV, M4A, AAC, OGG, FLAC).")
                        return@Button
                    }
                    if (coverUriString.isNullOrBlank()) {
                        viewModel.showToast("Song cover artwork is mandatory. Please select a cover.")
                        return@Button
                    }
                    isUploading = true
                    viewModel.uploadSong(
                        title = title.trim(),
                        genre = selectedGenre,
                        releaseYear = releaseYear.trim().ifBlank { "2026" },
                        audioPath = audioUriString!!,
                        coverPath = coverUriString!!,
                        lyrics = lyrics.ifBlank { null }
                    ) { success, _ ->
                        isUploading = false
                        if (success) {
                            viewModel.navigateTo(Screen.Home)
                        }
                    }
                },
                enabled = !isUploading && isArtist,
                colors = ButtonDefaults.buttonColors(containerColor = ZestOrange),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("upload_submit_button")
            ) {
                if (isUploading) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Uploading & Verifying...", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
                } else {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isOwner) "Upload & Publish to Cloud Storage" else "Submit Upload for Approval",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 15.sp
                    )
                }
            }

            // Upload Queue & Retry History
            if (artistUploadJobs.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Cloud Upload Queue & Retry History (${artistUploadJobs.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                artistUploadJobs.take(8).forEach { job ->
                    val isFailed = job.state == UploadJobState.FAILED
                    val isCompleted = job.state == UploadJobState.COMPLETED
                    val isStoredQueued = job.state == UploadJobState.QUEUED && job.progress >= 0.99f
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = when {
                                isFailed -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                                isCompleted -> NeonEmerald.copy(alpha = 0.12f)
                                isStoredQueued -> ElectricCyan.copy(alpha = 0.10f)
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = job.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${job.audioFormat.uppercase()} • ${AudioStorageValidator.formatBytes(job.fileSizeBytes)} • Bucket: ${job.audioBucket}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = when {
                                        isCompleted -> NeonEmerald.copy(alpha = 0.2f)
                                        isStoredQueued -> ElectricCyan.copy(alpha = 0.2f)
                                        isFailed -> MaterialTheme.colorScheme.error.copy(alpha = 0.2f)
                                        else -> ZestAmber.copy(alpha = 0.2f)
                                    }
                                ) {
                                    Text(
                                        text = when {
                                            isCompleted && job.audioBucket == AudioStorageValidator.BUCKET_PRIVATE_UPLOADS -> "AWAITING APPROVAL"
                                            isCompleted -> "PUBLISHED"
                                            isStoredQueued -> "KEPT IN APP DB"
                                            isFailed -> "FAILED (RETRYABLE)"
                                            else -> job.state.name
                                        },
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            isCompleted -> NeonEmerald
                                            isStoredQueued -> ElectricCyan
                                            isFailed -> MaterialTheme.colorScheme.error
                                            else -> ZestAmber
                                        },
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            if (!job.errorMessage.isNullOrBlank()) {
                                Text(
                                    text = job.errorMessage,
                                    fontSize = 11.sp,
                                    color = if (isStoredQueued) ElectricCyan else MaterialTheme.colorScheme.error
                                )
                            }

                            if (isFailed || isStoredQueued) {
                                Button(
                                    onClick = {
                                        isUploading = true
                                        viewModel.retryUploadJob(job.id) { _, _ ->
                                            isUploading = false
                                        }
                                    },
                                    enabled = !isUploading,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isStoredQueued) ElectricCyan else ZestOrange
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("retry_upload_${job.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isStoredQueued) Icons.Default.CloudSync else Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = if (isStoredQueued) Color.Black else Color.White
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isStoredQueued) "Sync to Supabase Cloud" else "Retry Upload (Attempt #${job.retryCount + 1})",
                                        color = if (isStoredQueued) Color.Black else Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}
