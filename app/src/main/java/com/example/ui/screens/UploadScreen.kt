package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.UserRole
import com.example.ui.components.GlassBox
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentUser by viewModel.currentUser.collectAsState()
    val uploadState by viewModel.uploadFormState.collectAsState()

    var genreDropdownExpanded by remember { mutableStateOf(false) }

    val genres = remember {
        listOf("Afro-Pop", "Amapiano", "Gospel", "Hip-Hop", "Dancehall", "Reggae", "R&B", "Traditional", "Drill")
    }

    LaunchedEffect(currentUser) {
        val user = currentUser
        if (user != null && (user.role == UserRole.ARTIST || user.role == UserRole.ADMIN)) {
            viewModel.updateUploadArtist(user.fullName)
        }
    }

    // Audio file picker launcher
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val resolver = context.contentResolver
                var name = "track_${System.currentTimeMillis()}.mp3"
                resolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && nameIdx != -1) {
                        name = cursor.getString(nameIdx) ?: name
                    }
                }
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null && bytes.isNotEmpty()) {
                    val sizeMb = bytes.size.toFloat() / (1024f * 1024f)
                    viewModel.setUploadAudio(name, bytes, sizeMb)
                    viewModel.showToast("Selected audio: $name (${String.format("%.1f", sizeMb)} MB)")
                }
            } catch (e: Exception) {
                viewModel.showToast("Failed to read audio file: ${e.message}")
            }
        }
    }

    // Cover art image picker launcher
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val resolver = context.contentResolver
                var name = "cover_${System.currentTimeMillis()}.jpg"
                resolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && nameIdx != -1) {
                        name = cursor.getString(nameIdx) ?: name
                    }
                }
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null && bytes.isNotEmpty()) {
                    viewModel.setUploadCover(name, bytes)
                    viewModel.showToast("Selected cover artwork: $name")
                }
            } catch (e: Exception) {
                viewModel.showToast("Failed to read cover image: ${e.message}")
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0C2042),
                        ZestNavySurface,
                        ZestNavyDark
                    )
                )
            )
            .statusBarsPadding()
            .testTag("upload_screen")
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Artist Studio",
                    color = ZestWhite,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Publish Malawian music directly to Zest Media",
                    color = ZestCyan,
                    fontSize = 12.sp
                )
            }

            Surface(
                color = if (currentUser?.role == UserRole.ARTIST) ZestCyan.copy(alpha = 0.2f) else ZestNavySurfaceElevated,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = currentUser?.role?.name ?: "GUEST",
                    color = if (currentUser?.role == UserRole.ARTIST) ZestCyan else ZestTextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        // Check if user is logged in
        if (currentUser == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassBox(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            color = ZestBlueDark,
                            shape = CircleShape,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = ZestCyan,
                                modifier = Modifier.padding(16.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "Authentication Required",
                            color = ZestWhite,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Please log in to your artist account to upload music and distribute your Malawian catalogue.",
                            color = ZestTextSecondary,
                            fontSize = 13.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            lineHeight = 20.sp
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        Button(
                            onClick = { viewModel.navigateTo(Screen.Login) },
                            colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Login, null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sign In to Continue")
                        }
                    }
                }
            }
        } else if (currentUser?.role == UserRole.LISTENER) {
            // Upgrade prompt for listeners
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassBox(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            color = ZestBlueDark,
                            shape = CircleShape,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = null,
                                tint = ZestCyan,
                                modifier = Modifier.padding(16.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "Artist Account Required",
                            color = ZestWhite,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "You are currently signed in as a Music Listener. To upload original tracks, convert your account to an Artist profile.",
                            color = ZestTextSecondary,
                            fontSize = 13.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            lineHeight = 20.sp
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        Button(
                            onClick = {
                                val user = currentUser ?: return@Button
                                viewModel.updateProfile(user.fullName, user.username, "Malawian recording artist on Zest Media.", UserRole.ARTIST)
                                viewModel.updateUploadArtist(user.fullName)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Verified, null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Activate Artist Profile")
                        }
                    }
                }
            }
        } else {
            // Full Artist Upload Form
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 120.dp)
            ) {
                // Upload Progress Banner
                if (uploadState.isUploading) {
                    GlassBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Uploading Track...",
                                    color = ZestWhite,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = "${(uploadState.uploadProgress * 100).toInt()}%",
                                    color = ZestCyan,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { uploadState.uploadProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = ZestCyan,
                                trackColor = ZestNavyDark
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = uploadState.uploadStatusMessage,
                                color = ZestBlueLighter,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                if (uploadState.errorMessage != null) {
                    Surface(
                        color = Color(0xFFDC2626).copy(alpha = 0.2f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFDC2626)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.ErrorOutline, null, tint = Color(0xFFF87171))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = uploadState.errorMessage ?: "",
                                color = Color(0xFFF87171),
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                // Section 1: Track Details
                GlassBox(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "1. Song Information",
                            color = ZestCyan,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = uploadState.title,
                            onValueChange = { viewModel.updateUploadTitle(it) },
                            label = { Text("Song Title *") },
                            placeholder = { Text("e.g. Mtima Wanga") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ZestCyan,
                                unfocusedBorderColor = ZestBorderGlass,
                                focusedTextColor = ZestTextPrimary,
                                unfocusedTextColor = ZestTextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("upload_title_input")
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = uploadState.artistName,
                            onValueChange = { viewModel.updateUploadArtist(it) },
                            label = { Text("Artist / Stage Name *") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ZestCyan,
                                unfocusedBorderColor = ZestBorderGlass,
                                focusedTextColor = ZestTextPrimary,
                                unfocusedTextColor = ZestTextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("upload_artist_input")
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = uploadState.albumTitle,
                            onValueChange = { viewModel.updateUploadAlbum(it) },
                            label = { Text("Album / EP (Optional)") },
                            placeholder = { Text("e.g. Single Release") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ZestCyan,
                                unfocusedBorderColor = ZestBorderGlass,
                                focusedTextColor = ZestTextPrimary,
                                unfocusedTextColor = ZestTextPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Genre Dropdown
                        ExposedDropdownMenuBox(
                            expanded = genreDropdownExpanded,
                            onExpandedChange = { genreDropdownExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = uploadState.genre,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Music Genre *") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = genreDropdownExpanded) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ZestCyan,
                                    unfocusedBorderColor = ZestBorderGlass,
                                    focusedTextColor = ZestTextPrimary,
                                    unfocusedTextColor = ZestTextPrimary
                                ),
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = genreDropdownExpanded,
                                onDismissRequest = { genreDropdownExpanded = false },
                                modifier = Modifier.background(ZestNavySurfaceCard)
                            ) {
                                genres.forEach { genre ->
                                    DropdownMenuItem(
                                        text = { Text(genre, color = ZestWhite) },
                                        onClick = {
                                            viewModel.updateUploadGenre(genre)
                                            genreDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = uploadState.releaseDate,
                            onValueChange = { viewModel.updateUploadReleaseDate(it) },
                            label = { Text("Release Year") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ZestCyan,
                                unfocusedBorderColor = ZestBorderGlass,
                                focusedTextColor = ZestTextPrimary,
                                unfocusedTextColor = ZestTextPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = uploadState.description,
                            onValueChange = { viewModel.updateUploadDescription(it) },
                            label = { Text("Description & Lyrics") },
                            placeholder = { Text("Inspiration, story or Chichewa lyrics...") },
                            minLines = 3,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ZestCyan,
                                unfocusedBorderColor = ZestBorderGlass,
                                focusedTextColor = ZestTextPrimary,
                                unfocusedTextColor = ZestTextPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Section 2: Audio & Cover Files
                GlassBox(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "2. Master Media Assets",
                            color = ZestCyan,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Files will be stored in Supabase Storage ('music' and 'covers' buckets)",
                            color = ZestTextSecondary,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 2.dp, bottom = 12.dp)
                        )

                        // Audio File Picker Item
                        Surface(
                            color = if (uploadState.audioBytes != null) ZestBlueDark else ZestNavySurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (uploadState.audioBytes != null) ZestCyan else ZestBorderGlass
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { audioPickerLauncher.launch("audio/*") }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = if (uploadState.audioBytes != null) ZestCyan else ZestNavySurfaceCard,
                                    shape = CircleShape,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AudioFile,
                                        contentDescription = null,
                                        tint = if (uploadState.audioBytes != null) ZestNavyDark else ZestCyan,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = uploadState.audioFileName ?: "Select Master Audio File *",
                                        color = ZestWhite,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (uploadState.audioBytes != null)
                                            "Ready for Supabase Storage • ${String.format("%.1f", uploadState.audioFileSizeMb)} MB"
                                        else
                                            "Tap to browse device for MP3 / WAV",
                                        color = if (uploadState.audioBytes != null) ZestGreen else ZestTextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                Icon(
                                    imageVector = if (uploadState.audioBytes != null) Icons.Default.CheckCircle else Icons.Default.FileUpload,
                                    contentDescription = null,
                                    tint = if (uploadState.audioBytes != null) ZestGreen else ZestCyan
                                )
                            }
                        }

                        // Generator fallback if device has no MP3 stored
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Text(
                                text = "Or synthesize acoustic audio master",
                                color = ZestCyan,
                                fontSize = 11.sp,
                                modifier = Modifier
                                    .clickable {
                                        val sampleBytes = generateSyntheticAudioMasterBytes(uploadState.genre)
                                        viewModel.setUploadAudio("master_${System.currentTimeMillis()}.wav", sampleBytes, sampleBytes.size.toFloat() / (1024f * 1024f))
                                        viewModel.showToast("Synthesized 44.1kHz studio WAV audio master ready!")
                                    }
                                    .padding(4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Artwork Image Picker Item
                        Surface(
                            color = if (uploadState.coverBytes != null) ZestBlueDark else ZestNavySurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (uploadState.coverBytes != null) ZestCyan else ZestBorderGlass
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { imagePickerLauncher.launch("image/*") }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = if (uploadState.coverBytes != null) ZestCyan else ZestNavySurfaceCard,
                                    shape = CircleShape,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Image,
                                        contentDescription = null,
                                        tint = if (uploadState.coverBytes != null) ZestNavyDark else ZestCyan,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = uploadState.coverFileName ?: "Cover Artwork (Optional)",
                                        color = ZestWhite,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (uploadState.coverBytes != null) "Artwork loaded" else "Tap to choose JPEG/PNG artwork",
                                        color = if (uploadState.coverBytes != null) ZestGreen else ZestTextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                Icon(
                                    imageVector = if (uploadState.coverBytes != null) Icons.Default.CheckCircle else Icons.Default.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = if (uploadState.coverBytes != null) ZestGreen else ZestTextSecondary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = { viewModel.submitUpload() },
                    enabled = !uploadState.isUploading &&
                            uploadState.title.isNotBlank() &&
                            uploadState.artistName.isNotBlank() &&
                            uploadState.audioBytes != null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ZestBluePrimary,
                        contentColor = ZestWhite
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("upload_submit_button")
                ) {
                    if (uploadState.isUploading) {
                        CircularProgressIndicator(
                            color = ZestWhite,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Uploading to Supabase...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Default.CloudUpload, null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Publish Song to Zest Media",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }
}

private fun generateSyntheticAudioMasterBytes(genre: String): ByteArray {
    val sampleRate = 44100
    val durationSec = 15
    val totalSamples = sampleRate * durationSec
    val byteRate = sampleRate * 2
    val dataSize = totalSamples * 2
    val chunkSize = 36 + dataSize

    val out = ByteArrayOutputStream()
    out.write("RIFF".toByteArray())
    out.write(intToBytes(chunkSize))
    out.write("WAVE".toByteArray())

    out.write("fmt ".toByteArray())
    out.write(intToBytes(16))
    out.write(shortToBytes(1))
    out.write(shortToBytes(1))
    out.write(intToBytes(sampleRate))
    out.write(intToBytes(byteRate))
    out.write(shortToBytes(2))
    out.write(shortToBytes(16))

    out.write("data".toByteArray())
    out.write(intToBytes(dataSize))

    val baseFreq = when (genre.lowercase()) {
        "amapiano" -> 220.0
        "gospel" -> 261.63
        "dancehall" -> 246.94
        else -> 261.63
    }
    val freqs = doubleArrayOf(baseFreq, baseFreq * 1.25, baseFreq * 1.5, baseFreq * 1.667)
    val buffer = ByteArray(1024)
    var bufIdx = 0

    for (i in 0 until totalSamples) {
        val noteIdx = ((i / (sampleRate / 2)) % freqs.size)
        val freq = freqs[noteIdx]
        val t = i.toDouble() / sampleRate
        val sample = (kotlin.math.sin(2.0 * Math.PI * freq * t) * 0.7 +
                kotlin.math.sin(4.0 * Math.PI * freq * t) * 0.2) * 26000.0
        val shortVal = sample.toInt().coerceIn(-32768, 32767).toShort()

        buffer[bufIdx++] = (shortVal.toInt() and 0xFF).toByte()
        buffer[bufIdx++] = ((shortVal.toInt() shr 8) and 0xFF).toByte()

        if (bufIdx >= buffer.size) {
            out.write(buffer)
            bufIdx = 0
        }
    }
    if (bufIdx > 0) {
        out.write(buffer, 0, bufIdx)
    }

    return out.toByteArray()
}

private fun intToBytes(value: Int): ByteArray {
    return byteArrayOf(
        (value and 0xFF).toByte(),
        ((value shr 8) and 0xFF).toByte(),
        ((value shr 16) and 0xFF).toByte(),
        ((value shr 24) and 0xFF).toByte()
    )
}

private fun shortToBytes(value: Short): ByteArray {
    return byteArrayOf(
        (value.toInt() and 0xFF).toByte(),
        ((value.toInt() shr 8) and 0xFF).toByte()
    )
}
