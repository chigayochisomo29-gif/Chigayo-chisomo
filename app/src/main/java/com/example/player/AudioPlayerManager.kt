package com.example.player

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.media.PlaybackParams
import com.example.data.model.AudioModEffect
import com.example.data.model.SleepTimerDuration
import com.example.data.model.Song
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

enum class PlaybackState {
    IDLE,
    BUFFERING,
    PLAYING,
    PAUSED,
    ERROR
}

class AudioPlayerManager(
    private val context: Context,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
) {
    private var mediaPlayer: MediaPlayer? = null
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null

    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _playbackState = MutableStateFlow(PlaybackState.IDLE)
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    private val _playbackError = MutableStateFlow<String?>(null)
    val playbackError: StateFlow<String?> = _playbackError.asStateFlow()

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

    // Audiomod / Playback Speed & Pitch Effects (Slowed, Sped Up, Nightcore)
    private val _audioModEffect = MutableStateFlow(AudioModEffect.NORMAL)
    val audioModEffect: StateFlow<AudioModEffect> = _audioModEffect.asStateFlow()

    private val _volume = MutableStateFlow(1.0f)
    val volume: StateFlow<Float> = _volume.asStateFlow()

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
                delay(300)
            }
        }
    }

    private fun requestAudioFocus(): Boolean {
        if (audioManager == null) return true
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val playbackAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(playbackAttributes)
                .setAcceptsDelayedFocusGain(false)
                .setOnAudioFocusChangeListener { focusChange ->
                    when (focusChange) {
                        AudioManager.AUDIOFOCUS_LOSS,
                        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pause()
                        AudioManager.AUDIOFOCUS_GAIN -> play()
                    }
                }
                .build()
            audioFocusRequest = request
            audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                { focusChange ->
                    if (focusChange == AudioManager.AUDIOFOCUS_LOSS || focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                        pause()
                    }
                },
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager?.abandonAudioFocus(null)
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
        _playbackError.value = null
        _isBuffering.value = true
        _playbackState.value = PlaybackState.BUFFERING

        mediaPlayer?.release()
        val mp = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            setOnPreparedListener { player ->
                requestAudioFocus()
                applyPlaybackParams()
                val vol = _volume.value
                player.setVolume(vol, vol)
                player.start()
                _isPlaying.value = true
                _isBuffering.value = false
                _playbackState.value = PlaybackState.PLAYING
                _durationMs.value = player.duration.toLong().coerceAtLeast(1000L)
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
            setOnErrorListener { _, what, extra ->
                _isPlaying.value = false
                _isBuffering.value = false
                _playbackState.value = PlaybackState.ERROR
                _playbackError.value = "Playback error ($what, $extra). Could not load audio."
                true
            }
        }
        mediaPlayer = mp

        scope.launch(Dispatchers.IO) {
            var configured = false

            // 1. Try local downloaded file
            if (song.isOfflineDownloaded && song.localFilePath != null) {
                val localFile = File(song.localFilePath)
                if (localFile.exists() && localFile.length() > 0) {
                    try {
                        mp.setDataSource(localFile.absolutePath)
                        configured = true
                    } catch (e: Exception) {
                        configured = false
                    }
                }
            }

            // 2. Try bundled asset audio file
            if (!configured) {
                val assetTrackName = "tracks/${song.id}.wav"
                var afd: AssetFileDescriptor? = null
                try {
                    afd = context.assets.openFd(assetTrackName)
                    mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    configured = true
                } catch (e: Exception) {
                    configured = false
                } finally {
                    try { afd?.close() } catch (_: Exception) {}
                }
            }

            // 3. Try online streaming URL
            if (!configured && song.audioUrl.isNotBlank() && (song.audioUrl.startsWith("http://") || song.audioUrl.startsWith("https://"))) {
                try {
                    mp.setDataSource(song.audioUrl)
                    configured = true
                } catch (e: Exception) {
                    configured = false
                }
            }

            // 4. Final fallback to default asset track s_01.wav if available
            if (!configured) {
                var fallbackAfd: AssetFileDescriptor? = null
                try {
                    fallbackAfd = context.assets.openFd("tracks/s_01.wav")
                    mp.setDataSource(fallbackAfd.fileDescriptor, fallbackAfd.startOffset, fallbackAfd.length)
                    configured = true
                } catch (e: Exception) {
                    configured = false
                } finally {
                    try { fallbackAfd?.close() } catch (_: Exception) {}
                }
            }

            withContext(Dispatchers.Main) {
                if (configured) {
                    try {
                        mp.prepareAsync()
                    } catch (e: Exception) {
                        _isPlaying.value = false
                        _isBuffering.value = false
                        _playbackState.value = PlaybackState.ERROR
                        _playbackError.value = "Failed to prepare audio stream: ${e.message}"
                    }
                } else {
                    _isPlaying.value = false
                    _isBuffering.value = false
                    _playbackState.value = PlaybackState.ERROR
                    _playbackError.value = "Audio source not available for '${song.title}'."
                }
            }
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
            if (requestAudioFocus()) {
                val ok = runCatching {
                    mp.start()
                    true
                }.getOrDefault(false)
                if (ok) {
                    _isPlaying.value = true
                    _playbackState.value = PlaybackState.PLAYING
                }
            }
        } ?: run {
            _currentSong.value?.let { playSong(it) }
        }
    }

    fun pause() {
        mediaPlayer?.let { mp ->
            runCatching { if (mp.isPlaying) mp.pause() }
        }
        abandonAudioFocus()
        _isPlaying.value = false
        _playbackState.value = PlaybackState.PAUSED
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

    fun setAudioModEffect(effect: AudioModEffect) {
        _audioModEffect.value = effect
        applyPlaybackParams()
    }

    fun setVolume(vol: Float) {
        val clamped = vol.coerceIn(0f, 1f)
        _volume.value = clamped
        mediaPlayer?.let { mp ->
            runCatching { mp.setVolume(clamped, clamped) }
        }
    }

    private fun applyPlaybackParams() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            mediaPlayer?.let { mp ->
                runCatching {
                    val effect = _audioModEffect.value
                    val params = PlaybackParams()
                    params.speed = effect.speed
                    params.pitch = effect.pitch
                    mp.playbackParams = params
                }
            }
        }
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
        abandonAudioFocus()
        mediaPlayer?.release()
        mediaPlayer = null
        _isPlaying.value = false
        _playbackState.value = PlaybackState.IDLE
    }
}
