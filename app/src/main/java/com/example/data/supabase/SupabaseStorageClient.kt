package com.example.data.supabase

import com.example.data.model.ApprovalStatus
import com.example.data.model.AudioStorageValidator
import com.example.data.model.PublicationStatus
import com.example.data.model.Song
import com.example.data.model.StorageBucketStatus
import com.example.data.model.StorageObjectRecord
import com.example.data.model.UploadJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.TimeUnit

class SupabaseStorageClient {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    companion object {
        const val BUCKET_MUSIC = AudioStorageValidator.BUCKET_MUSIC
        const val BUCKET_ARTWORK = AudioStorageValidator.BUCKET_ARTWORK
        const val BUCKET_ARTIST_PROFILES = AudioStorageValidator.BUCKET_ARTIST_PROFILES
        const val BUCKET_PRIVATE_UPLOADS = AudioStorageValidator.BUCKET_PRIVATE_UPLOADS
    }

    private fun authHeader(authToken: String?): String {
        val clean = authToken?.takeIf { it.isNotBlank() && !it.startsWith("local_") && !it.startsWith("google_oauth_token_") }
        return "Bearer ${clean ?: SupabaseConfig.supabaseAnonKey}"
    }

    fun getPublicUrl(bucket: String, objectPath: String): String {
        val base = SupabaseConfig.supabaseUrl.trimEnd('/')
        val cleanPath = objectPath.trimStart('/')
        return "$base/storage/v1/object/public/$bucket/$cleanPath"
    }

    suspend fun uploadFile(
        bucket: String,
        objectPath: String,
        file: File,
        contentType: String,
        authToken: String?,
        upsert: Boolean = true,
        onProgress: (Float) -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext Result.failure(
                IllegalStateException("Supabase Anon Key is not configured. Add your project key in Master Admin -> Supabase Live to upload to cloud storage.")
            )
        }
        if (!file.exists() || file.length() <= 0L) {
            return@withContext Result.failure(IllegalArgumentException("Source file is empty or missing."))
        }

        val cleanPath = objectPath.trimStart('/')
        val url = "${SupabaseConfig.supabaseUrl.trimEnd('/')}/storage/v1/object/$bucket/$cleanPath"

        try {
            val countingBody = CountingFileRequestBody(
                file = file,
                contentType = contentType.toMediaType(),
                onProgress = onProgress
            )
            val request = Request.Builder()
                .url(url)
                .addHeader("apikey", SupabaseConfig.supabaseAnonKey)
                .addHeader("Authorization", authHeader(authToken))
                .addHeader("x-upsert", upsert.toString())
                .post(countingBody)
                .build()

            httpClient.newCall(request).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    onProgress(1f)
                    Result.success(cleanPath)
                } else {
                    Result.failure(
                        IllegalStateException("Storage upload rejected (HTTP ${resp.code}): ${bodyStr.ifBlank { resp.message }}")
                    )
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun verifyObjectExists(
        bucket: String,
        objectPath: String,
        authToken: String?
    ): Result<Long> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext Result.failure(IllegalStateException("Supabase is not configured."))
        }
        val cleanPath = objectPath.trimStart('/')
        val base = SupabaseConfig.supabaseUrl.trimEnd('/')
        val targetUrl = if (bucket == BUCKET_PRIVATE_UPLOADS) {
            "$base/storage/v1/object/authenticated/$bucket/$cleanPath"
        } else {
            "$base/storage/v1/object/public/$bucket/$cleanPath"
        }

        try {
            val request = Request.Builder()
                .url(targetUrl)
                .addHeader("apikey", SupabaseConfig.supabaseAnonKey)
                .addHeader("Authorization", authHeader(authToken))
                .head()
                .build()

            httpClient.newCall(request).execute().use { resp ->
                if (resp.isSuccessful) {
                    val len = resp.header("Content-Length")?.toLongOrNull() ?: 1L
                    if (len > 0L) {
                        Result.success(len)
                    } else {
                        Result.failure(IllegalStateException("Verified object has 0 bytes."))
                    }
                } else {
                    Result.failure(IllegalStateException("Verification failed (HTTP ${resp.code}) for $bucket/$cleanPath"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createSignedUrl(
        bucket: String,
        objectPath: String,
        expiresInSeconds: Int = 3600,
        authToken: String?
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext Result.failure(IllegalStateException("Supabase is not configured."))
        }
        val base = SupabaseConfig.supabaseUrl.trimEnd('/')
        val cleanPath = objectPath.trimStart('/')
        val url = "$base/storage/v1/object/sign/$bucket/$cleanPath"
        try {
            val payload = JSONObject().apply {
                put("expiresIn", expiresInSeconds)
            }
            val req = Request.Builder()
                .url(url)
                .addHeader("apikey", SupabaseConfig.supabaseAnonKey)
                .addHeader("Authorization", authHeader(authToken))
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val obj = JSONObject(body)
                    val signedPath = obj.optString("signedURL")
                    if (signedPath.isBlank()) {
                        return@withContext Result.failure(IllegalStateException("Empty signedURL returned."))
                    }
                    val full = if (signedPath.startsWith("http")) signedPath else "$base/storage/v1$signedPath"
                    Result.success(full)
                } else {
                    Result.failure(IllegalStateException("Signed URL failed (HTTP ${resp.code}): $body"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun moveObject(
        sourceBucket: String,
        sourcePath: String,
        destinationBucket: String,
        destinationPath: String,
        authToken: String?
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext Result.failure(IllegalStateException("Supabase is not configured."))
        }
        val base = SupabaseConfig.supabaseUrl.trimEnd('/')
        val cleanSrc = sourcePath.trimStart('/')
        val cleanDst = destinationPath.trimStart('/')

        try {
            val url = "$base/storage/v1/object/move"
            val json = JSONObject().apply {
                put("bucketId", sourceBucket)
                put("sourceKey", cleanSrc)
                put("destinationBucketId", destinationBucket)
                put("destinationKey", cleanDst)
            }
            val request = Request.Builder()
                .url(url)
                .addHeader("apikey", SupabaseConfig.supabaseAnonKey)
                .addHeader("Authorization", authHeader(authToken))
                .addHeader("Content-Type", "application/json")
                .post(json.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    return@withContext Result.success(cleanDst)
                }
                if (sourceBucket == destinationBucket) {
                    return@withContext Result.failure(
                        IllegalStateException("Move object failed (HTTP ${resp.code}): ${body.ifBlank { resp.message }}")
                    )
                }
            }

            // Cross-bucket fallback: stream from source bucket -> upload to destination bucket -> verify -> delete source
            val downloadUrl = if (sourceBucket == BUCKET_PRIVATE_UPLOADS) {
                createSignedUrl(sourceBucket, cleanSrc, 300, authToken).getOrNull()
                    ?: "$base/storage/v1/object/authenticated/$sourceBucket/$cleanSrc"
            } else {
                getPublicUrl(sourceBucket, cleanSrc)
            }
            val tmpFile = File.createTempFile("zest_move_", ".tmp")
            try {
                val dl = downloadToFileWithProgress(downloadUrl, tmpFile, authToken)
                if (dl.isFailure) {
                    return@withContext Result.failure(dl.exceptionOrNull() ?: IllegalStateException("Failed to fetch source object"))
                }
                val ext = cleanDst.substringAfterLast('.', "mp3")
                val mime = AudioStorageValidator.audioMimeTypeForExtension(ext)
                val up = uploadFile(destinationBucket, cleanDst, tmpFile, mime, authToken, upsert = true)
                if (up.isFailure) {
                    return@withContext Result.failure(up.exceptionOrNull() ?: IllegalStateException("Failed to upload moved object"))
                }
                val verified = verifyObjectExists(destinationBucket, cleanDst, authToken)
                if (verified.isFailure) {
                    return@withContext Result.failure(verified.exceptionOrNull() ?: IllegalStateException("Moved object verification failed"))
                }
                deleteObjects(sourceBucket, listOf(cleanSrc), authToken)
                Result.success(cleanDst)
            } finally {
                if (tmpFile.exists()) tmpFile.delete()
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun listBucketObjects(
        bucket: String,
        prefix: String = "",
        authToken: String?
    ): Result<List<StorageObjectRecord>> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext Result.success(emptyList())
        }
        val collected = mutableListOf<StorageObjectRecord>()
        try {
            listRecursive(bucket, prefix.trim('/'), authToken, collected)
            Result.success(collected)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun listRecursive(
        bucket: String,
        prefix: String,
        authToken: String?,
        out: MutableList<StorageObjectRecord>
    ) {
        val base = SupabaseConfig.supabaseUrl.trimEnd('/')
        val url = "$base/storage/v1/object/list/$bucket"
        val json = JSONObject().apply {
            put("prefix", prefix)
            put("limit", 200)
            put("offset", 0)
            put("sortBy", JSONObject().apply {
                put("column", "name")
                put("order", "asc")
            })
        }
        val req = Request.Builder()
            .url(url)
            .addHeader("apikey", SupabaseConfig.supabaseAnonKey)
            .addHeader("Authorization", authHeader(authToken))
            .addHeader("Content-Type", "application/json")
            .post(json.toString().toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("List bucket '$bucket' HTTP ${resp.code}")
            }
            val arr = JSONArray(resp.body?.string().orEmpty().ifBlank { "[]" })
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                val name = item.optString("name")
                if (name.isBlank()) continue
                val id = item.optString("id")
                val fullPath = if (prefix.isBlank()) name else "$prefix/$name"
                val metadata = item.optJSONObject("metadata")
                if (metadata == null || id == "null" || id.isBlank()) {
                    // Folder entry -> recurse
                    listRecursive(bucket, fullPath, authToken, out)
                } else {
                    val size = metadata.optLong("size", 0L)
                    val mime = metadata.optString("mimetype", "")
                    val updatedAt = item.optString("updated_at", "")
                    out.add(
                        StorageObjectRecord(
                            bucket = bucket,
                            objectPath = fullPath,
                            sizeBytes = size,
                            mimeType = mime,
                            updatedAt = updatedAt
                        )
                    )
                }
            }
        }
    }

    suspend fun deleteObjects(
        bucket: String,
        objectPaths: List<String>,
        authToken: String?
    ): Result<Int> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || objectPaths.isEmpty()) {
            return@withContext Result.success(0)
        }
        val base = SupabaseConfig.supabaseUrl.trimEnd('/')
        val url = "$base/storage/v1/object/$bucket"
        try {
            val payload = JSONObject().apply {
                put("prefixes", JSONArray(objectPaths.map { it.trimStart('/') }))
            }
            val req = Request.Builder()
                .url(url)
                .addHeader("apikey", SupabaseConfig.supabaseAnonKey)
                .addHeader("Authorization", authHeader(authToken))
                .addHeader("Content-Type", "application/json")
                .delete(payload.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    Result.success(objectPaths.size)
                } else {
                    Result.failure(IllegalStateException("Delete failed HTTP ${resp.code}: ${resp.body?.string()}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun auditBuckets(authToken: String?): List<StorageBucketStatus> = withContext(Dispatchers.IO) {
        val specs = listOf(
            BUCKET_MUSIC to true,
            BUCKET_ARTWORK to true,
            BUCKET_ARTIST_PROFILES to true,
            BUCKET_PRIVATE_UPLOADS to false
        )
        specs.map { (bucketName, isPublic) ->
            if (!SupabaseConfig.isConfigured) {
                StorageBucketStatus(
                    bucketName = bucketName,
                    isPublic = isPublic,
                    existsRemotely = false,
                    objectCount = 0,
                    totalBytes = 0L,
                    statusNote = "Awaiting Supabase Anon Key"
                )
            } else {
                val listed = listBucketObjects(bucketName, "", authToken)
                if (listed.isSuccess) {
                    val items = listed.getOrThrow()
                    StorageBucketStatus(
                        bucketName = bucketName,
                        isPublic = isPublic,
                        existsRemotely = true,
                        objectCount = items.size,
                        totalBytes = items.sumOf { it.sizeBytes },
                        statusNote = "Active (${items.size} objects)"
                    )
                } else {
                    StorageBucketStatus(
                        bucketName = bucketName,
                        isPublic = isPublic,
                        existsRemotely = false,
                        objectCount = 0,
                        totalBytes = 0L,
                        statusNote = listed.exceptionOrNull()?.message ?: "Unreachable"
                    )
                }
            }
        }
    }

    suspend fun upsertSongRecord(song: Song, authToken: String?): Result<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext Result.failure(IllegalStateException("Supabase is not configured."))
        }
        val url = "${SupabaseConfig.supabaseUrl.trimEnd('/')}/rest/v1/songs"
        try {
            val json = JSONObject().apply {
                put("id", song.id)
                put("artist_id", song.artistId)
                put("artist_name", song.artistName)
                put("title", song.title)
                put("genre", song.genre)
                put("release_year", song.releaseYear)
                put("audio_bucket", song.audioBucket)
                put("audio_object_path", song.audioObjectPath)
                put("artwork_bucket", song.artworkBucket)
                put("artwork_object_path", song.artworkObjectPath)
                put("audio_url", song.audioUrl)
                put("cover_url", song.effectiveCoverUrl)
                put("file_size_bytes", song.fileSizeBytes)
                put("artwork_size_bytes", song.artworkSizeBytes)
                put("audio_format", song.audioFormat)
                put("duration_seconds", song.durationSeconds)
                put("content_hash", song.contentHash.ifBlank { JSONObject.NULL })
                put("approval_status", song.approvalStatus.name)
                put("publication_status", song.publicationStatus.name)
                put("approved", song.approved)
                put("plays_count", song.playsCount)
                put("likes_count", song.likesCount)
                put("lyrics", song.lyrics ?: JSONObject.NULL)
            }
            val req = Request.Builder()
                .url(url)
                .addHeader("apikey", SupabaseConfig.supabaseAnonKey)
                .addHeader("Authorization", authHeader(authToken))
                .addHeader("Prefer", "resolution=merge-duplicates")
                .addHeader("Content-Type", "application/json")
                .post(json.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalStateException("DB save failed (HTTP ${resp.code}): ${resp.body?.string()}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun upsertUploadJobRecord(job: UploadJob, authToken: String?): Result<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) return@withContext Result.success(Unit)
        val url = "${SupabaseConfig.supabaseUrl.trimEnd('/')}/rest/v1/upload_jobs"
        try {
            val json = JSONObject().apply {
                put("id", job.id)
                put("song_id", job.songId)
                put("artist_id", job.artistId)
                put("title", job.title)
                put("audio_bucket", job.audioBucket)
                put("audio_object_path", job.audioObjectPath)
                put("artwork_object_path", job.artworkObjectPath)
                put("content_hash", job.contentHash)
                put("file_size_bytes", job.fileSizeBytes)
                put("state", job.state.name)
                put("error_message", job.errorMessage ?: JSONObject.NULL)
                put("retry_count", job.retryCount)
            }
            val req = Request.Builder()
                .url(url)
                .addHeader("apikey", SupabaseConfig.supabaseAnonKey)
                .addHeader("Authorization", authHeader(authToken))
                .addHeader("Prefer", "resolution=merge-duplicates")
                .addHeader("Content-Type", "application/json")
                .post(json.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().close()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchPublishedSongs(authToken: String?): Result<List<Song>> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) return@withContext Result.success(emptyList())
        val url = "${SupabaseConfig.supabaseUrl.trimEnd('/')}/rest/v1/songs?approval_status=eq.APPROVED&publication_status=eq.PUBLISHED&order=plays_count.desc"
        try {
            val req = Request.Builder()
                .url(url)
                .addHeader("apikey", SupabaseConfig.supabaseAnonKey)
                .addHeader("Authorization", authHeader(authToken))
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Fetch songs HTTP ${resp.code}"))
                }
                val arr = JSONArray(resp.body?.string().orEmpty().ifBlank { "[]" })
                val list = mutableListOf<Song>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val audioBucket = o.optString("audio_bucket", BUCKET_MUSIC)
                    val audioObjPath = o.optString("audio_object_path", "")
                    val artworkBucket = o.optString("artwork_bucket", BUCKET_ARTWORK)
                    val artworkObjPath = o.optString("artwork_object_path", "")
                    val resolvedAudioUrl = o.optString("audio_url").ifBlank {
                        if (audioObjPath.isNotBlank()) getPublicUrl(audioBucket, audioObjPath) else ""
                    }
                    val resolvedCoverUrl = o.optString("cover_url").ifBlank {
                        if (artworkObjPath.isNotBlank()) getPublicUrl(artworkBucket, artworkObjPath) else null
                    }
                    list.add(
                        Song(
                            id = o.getString("id"),
                            title = o.getString("title"),
                            artistId = o.getString("artist_id"),
                            artistName = o.getString("artist_name"),
                            coverUrl = resolvedCoverUrl,
                            audioUrl = resolvedAudioUrl,
                            durationSeconds = o.optInt("duration_seconds", 180),
                            playsCount = o.optLong("plays_count", 0L),
                            likesCount = o.optInt("likes_count", 0),
                            genre = o.optString("genre", "Afro-Pop"),
                            releaseYear = o.optString("release_year", "2026"),
                            approved = o.optBoolean("approved", true),
                            lyrics = if (o.isNull("lyrics")) null else o.optString("lyrics"),
                            audioBucket = audioBucket,
                            audioObjectPath = audioObjPath,
                            artworkBucket = artworkBucket,
                            artworkObjectPath = artworkObjPath,
                            fileSizeBytes = o.optLong("file_size_bytes", 0L),
                            artworkSizeBytes = o.optLong("artwork_size_bytes", 0L),
                            audioFormat = o.optString("audio_format", "mp3"),
                            approvalStatus = runCatching {
                                ApprovalStatus.valueOf(o.optString("approval_status", "APPROVED"))
                            }.getOrDefault(ApprovalStatus.APPROVED),
                            publicationStatus = runCatching {
                                PublicationStatus.valueOf(o.optString("publication_status", "PUBLISHED"))
                            }.getOrDefault(PublicationStatus.PUBLISHED),
                            contentHash = if (o.isNull("content_hash")) "" else o.optString("content_hash", "")
                        )
                    )
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteSongRecord(songId: String, authToken: String?): Result<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) return@withContext Result.success(Unit)
        val url = "${SupabaseConfig.supabaseUrl.trimEnd('/')}/rest/v1/songs?id=eq.$songId"
        try {
            val req = Request.Builder()
                .url(url)
                .addHeader("apikey", SupabaseConfig.supabaseAnonKey)
                .addHeader("Authorization", authHeader(authToken))
                .delete()
                .build()
            httpClient.newCall(req).execute().close()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadToFileWithProgress(
        url: String,
        targetFile: File,
        authToken: String?,
        onProgress: (Float) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.part")
        try {
            val reqBuilder = Request.Builder().url(url).get()
            if (url.contains(SupabaseConfig.supabaseUrl) && SupabaseConfig.isConfigured) {
                reqBuilder.addHeader("apikey", SupabaseConfig.supabaseAnonKey)
                reqBuilder.addHeader("Authorization", authHeader(authToken))
            }

            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Download failed HTTP ${resp.code}: ${resp.message}"))
                }
                val body = resp.body ?: return@withContext Result.failure(IllegalStateException("Empty download body."))
                val contentLength = body.contentLength()
                body.byteStream().use { input ->
                    tempFile.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var bytesReadTotal = 0L
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            bytesReadTotal += read
                            if (contentLength > 0L) {
                                onProgress((bytesReadTotal.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                        output.flush()
                    }
                }
            }

            if (!tempFile.exists() || tempFile.length() <= 0L) {
                tempFile.delete()
                return@withContext Result.failure(IllegalStateException("Downloaded file was empty."))
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            onProgress(1f)
            Result.success(targetFile)
        } catch (e: Exception) {
            if (tempFile.exists()) tempFile.delete()
            Result.failure(e)
        }
    }

    private class CountingFileRequestBody(
        private val file: File,
        private val contentType: MediaType,
        private val onProgress: (Float) -> Unit
    ) : RequestBody() {
        override fun contentType(): MediaType = contentType
        override fun contentLength(): Long = file.length()

        override fun writeTo(sink: BufferedSink) {
            val total = file.length().coerceAtLeast(1L)
            val buffer = ByteArray(16 * 1024)
            var uploaded = 0L
            FileInputStream(file).use { input ->
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    sink.write(buffer, 0, read)
                    uploaded += read
                    onProgress((uploaded.toFloat() / total.toFloat()).coerceIn(0f, 0.99f))
                }
            }
        }
    }
}
