package com.de04.ung_dung_nghe_nhac

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val player = ExoPlayer.Builder(application).build()

    private val _songs = MutableStateFlow(MockData.songs)
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _progress = MutableStateFlow(0f)
    val progress: StateFlow<Float> = _progress.asStateFlow()

    private val _volume = MutableStateFlow(1f)
    val volume: StateFlow<Float> = _volume.asStateFlow()

    private val _currentPositionText = MutableStateFlow("0:00")
    val currentPositionText: StateFlow<String> = _currentPositionText.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<Song>>(emptyList())
    val searchResults: StateFlow<List<Song>> = _searchResults.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        if (query.isBlank()) {
            _searchResults.value = emptyList()
        } else {
            _searchResults.value = _songs.value.filter {
                it.title.contains(query, ignoreCase = true) ||
                it.artist.contains(query, ignoreCase = true) ||
                it.albumTitle.contains(query, ignoreCase = true)
            }
        }
    }

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isPlaying.value = isPlaying
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    playNext()
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                android.util.Log.e("MusicViewModel", "ExoPlayer playback error: ${error.message}", error)
            }
        })

        // Update progress coroutine
        viewModelScope.launch {
            while (true) {
                if (player.isPlaying && player.duration > 0) {
                    _progress.value = player.currentPosition.toFloat() / player.duration
                    _currentPositionText.value = formatTime(player.currentPosition)
                }
                delay(500)
            }
        }
    }

    private fun formatTime(ms: Long): String {
        val totalSeconds = ms / 1000
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return "%d:%02d".format(minutes, seconds)
    }

    fun selectSong(song: Song) {
        _currentSong.value = song
        val mediaItem = MediaItem.fromUri(song.musicUrl)
        player.setMediaItem(mediaItem)
        player.prepare()
        player.play()
        _progress.value = 0f
    }

    fun togglePlayPause() {
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0)
            }
            player.play()
        }
    }

    fun playNext() {
        val current = _currentSong.value
        val songs = _songs.value
        val currentIndex = songs.indexOfFirst { it.id == current?.id }
        if (currentIndex != -1 && currentIndex < songs.size - 1) {
            selectSong(songs[currentIndex + 1])
        }
    }

    fun playPrevious() {
        val current = _currentSong.value
        val songs = _songs.value
        val currentIndex = songs.indexOfFirst { it.id == current?.id }
        if (currentIndex > 0) {
            selectSong(songs[currentIndex - 1])
        }
    }

    fun seekTo(position: Float) {
        if (player.duration > 0) {
            val seekPos = (position * player.duration).toLong()
            player.seekTo(seekPos)
            _progress.value = position
        }
    }

    fun setVolume(value: Float) {
        _volume.value = value
        player.volume = value
    }

    fun toggleFavorite(songId: String) {
        _songs.value = _songs.value.map {
            if (it.id == songId) it.copy(isFavorite = !it.isFavorite) else it
        }
        _searchResults.value = _searchResults.value.map {
            if (it.id == songId) it.copy(isFavorite = !it.isFavorite) else it
        }
        if (_currentSong.value?.id == songId) {
            _currentSong.value = _currentSong.value?.copy(isFavorite = !(_currentSong.value?.isFavorite ?: false))
        }
    }

    override fun onCleared() {
        super.onCleared()
        player.release()
    }
}
