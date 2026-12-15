package com.personaliptv.player

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.lifecycleScope
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : ComponentActivity() {
    private lateinit var player: ExoPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        player = ExoPlayer.Builder(this).build()
        val preferences = getSharedPreferences("iptv", MODE_PRIVATE)
        val savedPlaylistUrl = preferences.getString("playlist_url", "").orEmpty()

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF4AA8FF),
                    background = Color(0xFF071321),
                    surface = Color(0xFF0D1D30),
                ),
            ) {
                PlayerHome(
                    player = player,
                    initialPlaylistUrl = savedPlaylistUrl,
                    onLoadPlaylist = ::loadPlaylist,
                    onPlaylistLoaded = { url -> preferences.edit().putString("playlist_url", url).apply() },
                )
            }
        }
    }

    private fun loadPlaylist(url: String, onResult: (Result<List<Channel>>) -> Unit) {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val playlistUrl = URL(url.trim())
                    require(playlistUrl.protocol.lowercase() in setOf("http", "https")) {
                        "Enter an HTTP or HTTPS playlist URL."
                    }

                    val connection = playlistUrl.openConnection() as HttpURLConnection
                    connection.connectTimeout = 15_000
                    connection.readTimeout = 20_000
                    connection.instanceFollowRedirects = true
                    connection.setRequestProperty("User-Agent", "PersonalIPTV/1.0")
                    try {
                        connection.connect()
                        check(connection.responseCode in 200..299) {
                            "Playlist request failed (HTTP ${connection.responseCode})."
                        }

                        val content = connection.inputStream.bufferedReader().use { reader ->
                            val output = StringBuilder()
                            val buffer = CharArray(8_192)
                            var total = 0
                            while (true) {
                                val count = reader.read(buffer)
                                if (count < 0) break
                                total += count
                                check(total <= MAX_PLAYLIST_CHARS) { "Playlist is larger than 5 MB." }
                                output.append(buffer, 0, count)
                            }
                            output.toString()
                        }
                        val channels = M3uParser.parse(content)
                        check(channels.isNotEmpty()) { "No HTTP video channels were found in this playlist." }
                        channels
                    } finally {
                        connection.disconnect()
                    }
                }.recoverCatching { error ->
                    throw IllegalArgumentException(
                        error.message ?: "Couldn't load the playlist. Check the URL and try again.",
                        error,
                    )
                }
            }
            onResult(result)
        }
    }

    override fun onStop() {
        super.onStop()
        if (::player.isInitialized) player.pause()
    }

    override fun onDestroy() {
        if (::player.isInitialized) player.release()
        super.onDestroy()
    }

    companion object {
        private const val MAX_PLAYLIST_CHARS = 5 * 1024 * 1024
    }
}
