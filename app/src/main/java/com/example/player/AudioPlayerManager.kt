package com.example.player

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.example.data.model.SleepTimerDuration
import com.example.data.model.Song
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

class AudioPlayerManager(
    private val context: Context,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
) {
    private var mediaPlayer: MediaPlayer? = null

    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentPositionMs = MutableStateFlow(0L)
    val currentPositionMs: StateFlow<Long> = _currentPositionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _queue = MutableStateFlow<List<Song>>(emptyList())
    val queue: StateFlow<List<Song>> = _queue.asStateFlow()

    private val _isShuffle = MutableStateFlow(false)
    val isShuffle: StateFlow<Boolean> = _isShuffle.asStateFlow()

    private val _isRepeat = MutableStateFlow(false)
    val isRepeat: StateFlow<Boolean> = _isRepeat.asStateFlow()

    // Sleep Timer State
    private val _sleepTimerPreset = MutableStateFlow(SleepTimerDuration.OFF)
    val sleepTimerPreset: StateFlow<SleepTimerDuration> = _sleepTimerPreset.asStateFlow()

    private val _sleepTimerRemainingSeconds = MutableStateFlow<Int?>(null)
    val sleepTimerRemainingSeconds: StateFlow<Int?> = _sleepTimerRemainingSeconds.asStateFlow()

    private var sleepTimerJob: Job? = null
    private var progressJob: Job? = null

    var onSleepTimerFinished: (() -> Unit)? = null

    init {
        startProgressTracker()
    }

    private fun startProgressTracker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                mediaPlayer?.let { mp ->
                    if (runCatching { mp.isPlaying }.getOrDefault(false)) {
                        _currentPositionMs.value = mp.currentPosition.toLong()
                        _durationMs.value = mp.duration.toLong().coerceAtLeast(1L)
                    }
                }
                delay(500)
            }
        }
    }

    fun playSong(song: Song, playlistQueue: List<Song> = emptyList()) {
        if (playlistQueue.isNotEmpty()) {
            _queue.value = playlistQueue
        } else if (!_queue.value.any { it.id == song.id }) {
            _queue.value = listOf(song) + _queue.value
        }

        _currentSong.value = song
        _currentPositionMs.value = 0L

        mediaPlayer?.release()
        mediaPlayer = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            setOnPreparedListener { mp ->
                mp.start()
                _isPlaying.value = true
                _durationMs.value = mp.duration.toLong()
            }
            setOnCompletionListener {
                if (_sleepTimerPreset.value == SleepTimerDuration.END_OF_TRACK) {
                    cancelSleepTimer()
                    pause()
                    onSleepTimerFinished?.invoke()
                } else if (_isRepeat.value) {
                    seekTo(0)
                    play()
                } else {
                    playNext()
                }
            }
            setOnErrorListener { _, _, _ ->
                _isPlaying.value = false
                true
            }
        }

        try {
            if (song.isOfflineDownloaded && song.localFilePath != null && File(song.localFilePath).exists()) {
                mediaPlayer?.setDataSource(song.localFilePath)
            } else {
                mediaPlayer?.setDataSource(song.audioUrl)
            }
            mediaPlayer?.prepareAsync()
        } catch (e: Exception) {
            // Simulated playback for demo endpoints
            _isPlaying.value = true
            _durationMs.value = (song.durationSeconds * 1000L).coerceAtLeast(180000L)
        }
    }

    fun togglePlayPause() {
        if (_isPlaying.value) {
            pause()
        } else {
            play()
        }
    }

    fun play() {
        mediaPlayer?.let { mp ->
            runCatching { mp.start() }
            _isPlaying.value = true
        } ?: run {
            _currentSong.value?.let { playSong(it) }
        }
    }

    fun pause() {
        mediaPlayer?.let { mp ->
            runCatching { if (mp.isPlaying) mp.pause() }
        }
        _isPlaying.value = false
    }

    fun seekTo(positionMs: Long) {
        _currentPositionMs.value = positionMs
        mediaPlayer?.let { mp ->
            runCatching { mp.seekTo(positionMs.toInt()) }
        }
    }

    fun playNext() {
        val q = _queue.value
        if (q.isEmpty()) return
        val currentIdx = q.indexOfFirst { it.id == _currentSong.value?.id }
        val nextIdx = if (_isShuffle.value) {
            q.indices.random()
        } else if (currentIdx != -1 && currentIdx + 1 < q.size) {
            currentIdx + 1
        } else {
            0
        }
        playSong(q[nextIdx], q)
    }

    fun playPrevious() {
        val q = _queue.value
        if (q.isEmpty()) return
        val currentIdx = q.indexOfFirst { it.id == _currentSong.value?.id }
        val prevIdx = if (currentIdx > 0) currentIdx - 1 else q.size - 1
        playSong(q[prevIdx], q)
    }

    fun toggleShuffle() {
        _isShuffle.value = !_isShuffle.value
    }

    fun toggleRepeat() {
        _isRepeat.value = !_isRepeat.value
    }

    // ==========================================
    // SLEEP TIMER IMPLEMENTATION
    // ==========================================

    fun setSleepTimer(preset: SleepTimerDuration, customMinutes: Int? = null) {
        sleepTimerJob?.cancel()
        _sleepTimerPreset.value = preset

        if (preset == SleepTimerDuration.OFF) {
            _sleepTimerRemainingSeconds.value = null
            return
        }

        if (preset == SleepTimerDuration.END_OF_TRACK) {
            // Timer activates upon track completion
            val duration = _durationMs.value
            val current = _currentPositionMs.value
            val remainSecs = ((duration - current) / 1000L).toInt().coerceAtLeast(1)
            _sleepTimerRemainingSeconds.value = remainSecs
            return
        }

        val totalMinutes = if (preset == SleepTimerDuration.CUSTOM) {
            customMinutes ?: 15
        } else {
            preset.minutes
        }

        val totalSeconds = totalMinutes * 60
        _sleepTimerRemainingSeconds.value = totalSeconds

        sleepTimerJob = scope.launch {
            var secsLeft = totalSeconds
            while (secsLeft > 0 && isActive) {
                delay(1000)
                secsLeft--
                _sleepTimerRemainingSeconds.value = secsLeft
            }
            if (isActive && secsLeft <= 0) {
                pause()
                _sleepTimerPreset.value = SleepTimerDuration.OFF
                _sleepTimerRemainingSeconds.value = null
                onSleepTimerFinished?.invoke()
            }
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _sleepTimerPreset.value = SleepTimerDuration.OFF
        _sleepTimerRemainingSeconds.value = null
    }

    fun release() {
        progressJob?.cancel()
        sleepTimerJob?.cancel()
        mediaPlayer?.release()
        mediaPlayer = null
    }
}
