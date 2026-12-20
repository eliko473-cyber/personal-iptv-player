package com.personaliptv.player

import android.net.Uri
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
import java.io.FilterInputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : ComponentActivity() {
    private lateinit var player: ExoPlayer
    @Volatile
    private var cachedEpgSchedule: Map<String, List<XmltvProgram>>? = null
    private val epgLock = Any()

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
                    onLoadPlaylistFile = ::loadPlaylistFile,
                    onLoadProgramGuide = ::loadProgramGuide,
                    onPlaylistLoaded = { url -> preferences.edit().putString("playlist_url", url).apply() },
                )
            }
        }
    }

    private fun loadProgramGuide(channelId: String, onResult: (Result<XmltvGuide>) -> Unit) {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val schedule = synchronized(epgLock) {
                        cachedEpgSchedule ?: downloadEpgSchedule().also { cachedEpgSchedule = it }
                    }
                    XmltvParser.findGuide(schedule, channelId)
                }
            }
            onResult(result)
        }
    }

    private fun downloadEpgSchedule(): Map<String, List<XmltvProgram>> {
        val connection = URL(EPG_URL).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 45_000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", "PersonalIPTV/1.0")
        try {
            connection.connect()
            check(connection.responseCode in 200..299) {
                "Program guide request failed (HTTP ${connection.responseCode})."
            }
            val contentLength = connection.contentLength.toLong()
            check(contentLength < 0L || contentLength <= MAX_EPG_BYTES) {
                "Program guide is larger than 50 MB."
            }
            val schedule = connection.inputStream.use { input ->
                XmltvParser.parse(LimitedInputStream(input, MAX_EPG_BYTES))
            }
            check(schedule.isNotEmpty()) { "The program guide contains no scheduled programs." }
            return schedule
        } finally {
            connection.disconnect()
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
                        connection.inputStream.bufferedReader().use(::readPlaylist)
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

    private fun loadPlaylistFile(uri: Uri, onResult: (Result<List<Channel>>) -> Unit) {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val input = contentResolver.openInputStream(uri)
                        ?: error("Couldn't open the selected playlist file.")
                    input.bufferedReader().use(::readPlaylist)
                }
            }
            onResult(result)
        }
    }

    private fun readPlaylist(reader: java.io.BufferedReader): List<Channel> {
        val content = StringBuilder()
        val buffer = CharArray(8_192)
        var total = 0
        while (true) {
            val count = reader.read(buffer)
            if (count < 0) break
            total += count
            check(total <= MAX_PLAYLIST_CHARS) { "Playlist is larger than 5 MB." }
            content.append(buffer, 0, count)
        }

        val channels = M3uParser.parse(content.toString())
        check(channels.isNotEmpty()) { "No HTTP video channels were found in this playlist." }
        return channels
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
        private const val MAX_EPG_BYTES = 50L * 1024 * 1024
        private const val EPG_URL = "https://iptv-epg.org/files/epg-il.xml"
    }

    private class LimitedInputStream(
        input: InputStream,
        private val maxBytes: Long,
    ) : FilterInputStream(input) {
        private var bytesRead = 0L

        override fun read(): Int {
            val value = super.read()
            if (value >= 0) recordBytes(1)
            return value
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            val count = super.read(buffer, offset, length)
            if (count > 0) recordBytes(count)
            return count
        }

        private fun recordBytes(count: Int) {
            bytesRead += count
            check(bytesRead <= maxBytes) { "Program guide is larger than 50 MB." }
        }
    }
}
