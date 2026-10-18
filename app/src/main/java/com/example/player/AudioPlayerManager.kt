package com.example.player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import com.example.data.model.Song
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import kotlin.math.sin

class AudioPlayerManager(private val context: Context) {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentPositionMs = MutableStateFlow(0L)
    val currentPositionMs: StateFlow<Long> = _currentPositionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(180_000L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _volume = MutableStateFlow(0.85f)
    val volume: StateFlow<Float> = _volume.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()
    private var previousVolumeBeforeMute: Float = 0.85f

    private val _isShuffling = MutableStateFlow(false)
    val isShuffling: StateFlow<Boolean> = _isShuffling.asStateFlow()

    private val _isRepeating = MutableStateFlow(false)
    val isRepeating: StateFlow<Boolean> = _isRepeating.asStateFlow()

    private val _isFullScreenOpen = MutableStateFlow(false)
    val isFullScreenOpen: StateFlow<Boolean> = _isFullScreenOpen.asStateFlow()

    private val _queue = MutableStateFlow<List<Song>>(emptyList())
    val queue: StateFlow<List<Song>> = _queue.asStateFlow()

    private val _queueIndex = MutableStateFlow(0)
    val queueIndex: StateFlow<Int> = _queueIndex.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var synthJob: Job? = null
    private var progressJob: Job? = null
    private var synthAudioTrack: AudioTrack? = null

    init {
        startProgressTicker()
    }

    fun playSong(song: Song, newQueue: List<Song> = listOf(song)) {
        stopPlayback()
        _currentSong.value = song
        _queue.value = newQueue
        val foundIndex = newQueue.indexOfFirst { it.id == song.id }
        _queueIndex.value = if (foundIndex != -1) foundIndex else 0
        _durationMs.value = (song.durationSec * 1000L).coerceAtLeast(10_000L)
        _currentPositionMs.value = 0L

        // Check if there's a valid local file or download
        val localPath = song.localFilePath
        if (localPath != null && File(localPath).exists()) {
            playLocalFile(File(localPath))
        } else if (!song.audioUrl.isNullOrBlank()) {
            playRemoteUrl(song.audioUrl)
        } else {
            // Synthesize melodic Chewa musical acoustic tones dynamically!
            playSynthesizedMelody(song)
        }

        _isPlaying.value = true
    }

    private fun playLocalFile(file: File) {
        try {
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setVolume(_volume.value, _volume.value)
                setOnErrorListener { _, _, _ ->
                    _currentSong.value?.let { playSynthesizedMelody(it) }
                    true
                }
                prepare()
                start()
                setOnCompletionListener {
                    handleTrackEnded()
                }
            }
        } catch (e: Exception) {
            // Fallback to synth if file decoding fails
            _currentSong.value?.let { playSynthesizedMelody(it) }
        }
    }

    private fun playRemoteUrl(url: String) {
        try {
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer().apply {
                setDataSource(url)
                setVolume(_volume.value, _volume.value)
                setOnErrorListener { _, _, _ ->
                    _currentSong.value?.let { playSynthesizedMelody(it) }
                    true
                }
                setOnPreparedListener { mp ->
                    mp.start()
                    _isPlaying.value = true
                }
                setOnCompletionListener {
                    handleTrackEnded()
                }
                prepareAsync()
            }
        } catch (e: Exception) {
            _currentSong.value?.let { playSynthesizedMelody(it) }
        }
    }

    private fun playSynthesizedMelody(song: Song) {
        synthJob?.cancel()
        synthJob = scope.launch(Dispatchers.Default) {
            val sampleRate = 22050
            val minBufSize = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )

            val audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBufSize.coerceAtLeast(4096))
                .build()

            synthAudioTrack = audioTrack
            try {
                audioTrack.setVolume(_volume.value)
                audioTrack.play()

                // Generate Malawian melodic chord progressions (C major / A minor pentatonic)
                val baseFreq = when (song.genre.lowercase()) {
                    "amapiano" -> 220.0 // A3 bass
                    "gospel" -> 261.63 // C4
                    "dancehall" -> 246.94 // B3
                    "traditional" -> 293.66 // D4 Kalimba
                    else -> 261.63
                }
                val notes = doubleArrayOf(baseFreq, baseFreq * 1.25, baseFreq * 1.5, baseFreq * 1.667, baseFreq * 2.0)
                val buffer = ShortArray(1024)

                var sampleIndex = 0L
                while (isActive && _isPlaying.value) {
                    val noteIdx = ((sampleIndex / (sampleRate / 2)) % notes.size).toInt()
                    val freq = notes[noteIdx]

                    for (i in buffer.indices) {
                        val t = (sampleIndex + i).toDouble() / sampleRate
                        // Rich acoustic harmonic mix with warm envelope
                        val sample = (sin(2.0 * Math.PI * freq * t) * 0.7 +
                                sin(4.0 * Math.PI * freq * t) * 0.2 +
                                sin(6.0 * Math.PI * freq * t) * 0.1) * 20000.0 * _volume.value
                        buffer[i] = sample.toInt().coerceIn(-32768, 32767).toShort()
                    }
                    audioTrack.write(buffer, 0, buffer.size)
                    sampleIndex += buffer.size
                }
            } catch (_: Exception) {
            } finally {
                try {
                    audioTrack.stop()
                    audioTrack.release()
                } catch (_: Exception) {}
            }
        }
    }

    fun togglePlayPause() {
        val song = _currentSong.value ?: return
        if (_isPlaying.value) {
            _isPlaying.value = false
            mediaPlayer?.pause()
            synthJob?.cancel()
        } else {
            _isPlaying.value = true
            if (mediaPlayer != null) {
                mediaPlayer?.start()
            } else {
                playSynthesizedMelody(song)
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, _durationMs.value)
        _currentPositionMs.value = clamped
        try {
            mediaPlayer?.seekTo(clamped.toInt())
        } catch (_: Exception) {}
    }

    fun skipNext() {
        val q = _queue.value
        if (q.isEmpty()) return
        val nextIdx = if (_isShuffling.value) {
            q.indices.random()
        } else {
            (_queueIndex.value + 1) % q.size
        }
        playSong(q[nextIdx], q)
    }

    fun skipPrevious() {
        val q = _queue.value
        if (q.isEmpty()) return
        if (_currentPositionMs.value > 3000L) {
            seekTo(0L)
            return
        }
        val prevIdx = if (_queueIndex.value - 1 < 0) q.size - 1 else _queueIndex.value - 1
        playSong(q[prevIdx], q)
    }

    fun toggleShuffle() {
        _isShuffling.value = !_isShuffling.value
    }

    fun toggleRepeat() {
        _isRepeating.value = !_isRepeating.value
    }

    fun setVolume(vol: Float) {
        val clamped = vol.coerceIn(0f, 1f)
        _volume.value = clamped
        _isMuted.value = clamped == 0f
        try {
            mediaPlayer?.setVolume(clamped, clamped)
            synthAudioTrack?.setVolume(clamped)
        } catch (_: Exception) {}
    }

    fun toggleMute() {
        if (_isMuted.value) {
            _isMuted.value = false
            setVolume(if (previousVolumeBeforeMute > 0.05f) previousVolumeBeforeMute else 0.85f)
        } else {
            previousVolumeBeforeMute = _volume.value
            _isMuted.value = true
            setVolume(0f)
        }
    }

    fun openFullScreen(open: Boolean) {
        _isFullScreenOpen.value = open
    }

    private fun handleTrackEnded() {
        if (_isRepeating.value) {
            seekTo(0L)
            _currentSong.value?.let { playSong(it, _queue.value) }
        } else {
            skipNext()
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                delay(1000)
                if (_isPlaying.value) {
                    if (mediaPlayer != null && mediaPlayer?.isPlaying == true) {
                        _currentPositionMs.value = mediaPlayer?.currentPosition?.toLong() ?: 0L
                        _durationMs.value = mediaPlayer?.duration?.toLong()?.coerceAtLeast(10_000L) ?: _durationMs.value
                    } else {
                        val nextPos = _currentPositionMs.value + 1000L
                        if (nextPos >= _durationMs.value) {
                            handleTrackEnded()
                        } else {
                            _currentPositionMs.value = nextPos
                        }
                    }
                }
            }
        }
    }

    fun stopPlayback() {
        _isPlaying.value = false
        mediaPlayer?.stop()
        mediaPlayer?.release()
        mediaPlayer = null
        synthJob?.cancel()
        try {
            synthAudioTrack?.stop()
            synthAudioTrack?.release()
        } catch (_: Exception) {}
        synthAudioTrack = null
    }

    fun release() {
        stopPlayback()
        progressJob?.cancel()
        scope.cancel()
    }
}
