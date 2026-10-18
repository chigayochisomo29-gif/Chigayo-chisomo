package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artistId: String,
    val artistName: String,
    val albumId: String?,
    val albumTitle: String?,
    val coverUrl: String?,
    val audioUrl: String?,
    val durationSec: Int,
    val genre: String,
    val releaseDate: String,
    val playCount: Long,
    val likesCount: Int,
    val isLiked: Boolean,
    val isDownloaded: Boolean,
    val localFilePath: String?,
    val fileSizeMb: Float,
    val approved: Boolean,
    val isFeatured: Boolean,
    val lyrics: String?
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val description: String,
    val coverUrl: String?,
    val songCount: Int,
    val isPublic: Boolean,
    val createdAt: Long
)

@Entity(tableName = "playlist_songs", primaryKeys = ["playlistId", "songId"])
data class PlaylistSongCrossRef(
    val playlistId: String,
    val songId: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val songId: String,
    val songTitle: String,
    val artistName: String,
    val coverUrl: String?,
    val localFilePath: String,
    val fileSizeMb: Float,
    val downloadedAt: Long
)

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: String,
    val email: String,
    val fullName: String,
    val username: String = "",
    val avatarUrl: String?,
    val role: String,
    val bio: String,
    val authToken: String?,
    val createdAt: Long
)

fun SongEntity.toDomain() = com.example.data.model.Song(
    id = id,
    title = title,
    artistId = artistId,
    artistName = artistName,
    albumId = albumId,
    albumTitle = albumTitle,
    coverUrl = coverUrl,
    audioUrl = audioUrl,
    durationSec = durationSec,
    genre = genre,
    releaseDate = releaseDate,
    playCount = playCount,
    likesCount = likesCount,
    isLiked = isLiked,
    isDownloaded = isDownloaded,
    localFilePath = localFilePath,
    fileSizeMb = fileSizeMb,
    approved = approved,
    isFeatured = isFeatured,
    lyrics = lyrics
)

fun PlaylistEntity.toDomain() = com.example.data.model.Playlist(
    id = id,
    userId = userId,
    title = title,
    description = description,
    coverUrl = coverUrl,
    songCount = songCount,
    isPublic = isPublic,
    createdAt = createdAt
)

fun DownloadEntity.toDomain() = com.example.data.model.DownloadItem(
    id = id,
    songId = songId,
    songTitle = songTitle,
    artistName = artistName,
    coverUrl = coverUrl,
    localFilePath = localFilePath,
    fileSizeMb = fileSizeMb,
    downloadedAt = downloadedAt
)

fun UserEntity.toDomain(): com.example.data.model.User {
    val userRole = try {
        com.example.data.model.UserRole.valueOf(role)
    } catch (_: Exception) {
        com.example.data.model.UserRole.LISTENER
    }
    return com.example.data.model.User(
        id = id,
        email = email,
        fullName = fullName,
        username = username,
        avatarUrl = avatarUrl,
        role = userRole,
        bio = bio,
        authToken = authToken,
        createdAt = createdAt
    )
}
