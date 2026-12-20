package com.personaliptv.player

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Screen = Color(0xFF071321)
private val Panel = Color(0xFF0D1D30)
private val PanelRaised = Color(0xFF122741)
private val Line = Color(0xFF1E3856)
private val Muted = Color(0xFF91A6BD)
private val Accent = Color(0xFF4AA8FF)
private val Live = Color(0xFFFF5F68)

@Composable
fun PlayerHome(
    player: ExoPlayer,
    initialPlaylistUrl: String,
    onLoadPlaylist: (String, (Result<List<Channel>>) -> Unit) -> Unit,
    onLoadPlaylistFile: (Uri, (Result<List<Channel>>) -> Unit) -> Unit,
    onLoadProgramGuide: (String, (Result<XmltvGuide>) -> Unit) -> Unit,
    onPlaylistLoaded: (String) -> Unit,
) {
    var playlistUrl by remember { mutableStateOf(initialPlaylistUrl) }
    var channels by remember { mutableStateOf(emptyList<Channel>()) }
    var selectedChannel by remember { mutableStateOf<Channel?>(null) }
    var selectedGroup by remember { mutableStateOf("All channels") }
    var searchQuery by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var isPlaying by remember { mutableStateOf(player.isPlaying) }
    var volume by remember { mutableFloatStateOf(player.volume) }
    var showPlaylistDialog by remember { mutableStateOf(initialPlaylistUrl.isBlank()) }
    var dialogUrl by remember { mutableStateOf(initialPlaylistUrl) }
    var programGuide by remember { mutableStateOf<XmltvGuide?>(null) }
    var guideLoading by remember { mutableStateOf(false) }
    var guideError by remember { mutableStateOf<String?>(null) }
    var guideRequestId by remember { mutableStateOf(0) }

    fun clearProgramGuide() {
        guideRequestId += 1
        programGuide = null
        guideLoading = false
        guideError = null
    }

    fun requestProgramGuide(channel: Channel) {
        guideRequestId += 1
        val requestId = guideRequestId
        programGuide = null
        guideError = null
        val channelId = channel.id?.takeIf(String::isNotBlank)
        if (channelId == null) {
            guideLoading = false
            guideError = "This channel has no EPG ID."
            return
        }
        if (!XmltvParser.normalizeChannelId(channelId).endsWith(".il")) {
            guideLoading = false
            guideError = "The Israeli guide is only available for .il channel IDs."
            return
        }

        guideLoading = true
        onLoadProgramGuide(channelId) { result ->
            if (guideRequestId == requestId && selectedChannel?.streamUrl == channel.streamUrl) {
                guideLoading = false
                result.onSuccess {
                    programGuide = it
                    guideError = null
                }.onFailure { error ->
                    guideError = error.message ?: "Couldn't load the program guide."
                }
            }
        }
    }

    fun load(url: String) {
        loading = true
        message = null
        onLoadPlaylist(url) { result ->
            loading = false
            result.onSuccess { loaded ->
                channels = loaded
                playlistUrl = url.trim()
                selectedChannel = null
                selectedGroup = "All channels"
                searchQuery = ""
                clearProgramGuide()
                onPlaylistLoaded(url.trim())
                message = "${loaded.size} channels ready"
                showPlaylistDialog = false
            }.onFailure { error ->
                message = error.message ?: "Couldn't load the playlist."
            }
        }
    }

    fun loadFile(uri: Uri) {
        loading = true
        message = null
        onLoadPlaylistFile(uri) { result ->
            loading = false
            result.onSuccess { loaded ->
                channels = loaded
                selectedChannel = null
                selectedGroup = "All channels"
                searchQuery = ""
                clearProgramGuide()
                message = "${loaded.size} channels loaded from file"
                showPlaylistDialog = false
            }.onFailure { error ->
                message = error.message ?: "Couldn't load the playlist file."
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(::loadFile) },
    )

    fun playChannel(channel: Channel) {
        selectedChannel = channel
        playbackError = null
        message = null
        requestProgramGuide(channel)
        player.setMediaItem(MediaItem.fromUri(channel.streamUrl))
        player.prepare()
        player.play()
    }

    LaunchedEffect(initialPlaylistUrl) {
        if (initialPlaylistUrl.isNotBlank()) load(initialPlaylistUrl)
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayerError(error: PlaybackException) {
                playbackError = error.message ?: "Playback failed. Try another channel."
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    val groups = remember(channels) {
        listOf("All channels") + channels.map(Channel::group).distinct().sorted()
    }
    val visibleChannels = remember(channels, selectedGroup, searchQuery) {
        channels.filter { channel ->
            (selectedGroup == "All channels" || channel.group == selectedGroup) &&
                (searchQuery.isBlank() || channel.name.contains(searchQuery, ignoreCase = true))
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Screen),
    ) {
        TopBar(
            channelCount = channels.size,
            loading = loading,
            message = message,
            onPlaylistClick = {
                dialogUrl = playlistUrl
                showPlaylistDialog = true
            },
        )

        Row(
            modifier = Modifier.weight(1f).fillMaxWidth()
                .padding(start = 28.dp, end = 28.dp, top = 18.dp, bottom = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(
                modifier = Modifier.weight(0.78f).fillMaxHeight()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Panel)
                    .border(1.dp, Line, RoundedCornerShape(18.dp))
                    .padding(15.dp),
            ) {
                SectionHeading(title = "YOUR LIBRARY", detail = "${groups.size - 1} GROUPS")
                Spacer(Modifier.height(13.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(groups, key = { it }) { group ->
                        val count = if (group == "All channels") channels.size else channels.count { it.group == group }
                        CategoryItem(
                            title = group,
                            count = count,
                            selected = selectedGroup == group,
                            onClick = {
                                selectedGroup = group
                                searchQuery = ""
                            },
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1.05f).fillMaxHeight()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Panel)
                    .border(1.dp, Line, RoundedCornerShape(18.dp))
                    .padding(15.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedGroup,
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${visibleChannels.size} CHANNELS",
                            color = Muted,
                            fontSize = 9.sp,
                            letterSpacing = 1.4.sp,
                        )
                    }
                    Text(
                        text = "●",
                        color = if (channels.isEmpty()) Muted else Accent,
                        fontSize = 9.sp,
                    )
                }
                Spacer(Modifier.height(11.dp))
                SearchField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                )
                Spacer(Modifier.height(10.dp))
                if (visibleChannels.isEmpty()) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                if (channels.isEmpty()) "No channels yet" else "No matching channels",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                if (channels.isEmpty()) "Add your M3U playlist to get started."
                                else "Try another search or group.",
                                color = Muted,
                                fontSize = 11.sp,
                            )
                            if (channels.isEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        dialogUrl = playlistUrl
                                        showPlaylistDialog = true
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Accent,
                                        contentColor = Screen,
                                    ),
                                ) {
                                    Text("Add playlist", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        itemsIndexed(
                            items = visibleChannels,
                            key = { index, channel -> "$index:${channel.streamUrl}" },
                        ) { _, channel ->
                            ChannelItem(
                                channel = channel,
                                selected = channel == selectedChannel,
                                onClick = { playChannel(channel) },
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1.95f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("PLAYER", color = Muted, fontSize = 9.sp, letterSpacing = 1.8.sp)
                        Text(
                            selectedChannel?.name ?: "Ready to watch",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (isPlaying) {
                        Row(
                            modifier = Modifier.clip(RoundedCornerShape(20.dp))
                                .background(Color(0xFF341B2B))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("●", color = Live, fontSize = 9.sp)
                            Spacer(Modifier.width(6.dp))
                            Text("LIVE", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black)
                        .border(1.dp, Line, RoundedCornerShape(18.dp)),
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { context ->
                            PlayerView(context).apply {
                                this.player = player
                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                useController = true
                                controllerAutoShow = true
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                            }
                        },
                        update = { it.player = player },
                    )
                    if (selectedChannel == null) {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier.size(52.dp).clip(CircleShape)
                                    .background(Color(0xFF102947)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("▶", color = Accent, fontSize = 19.sp)
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("Your screen is ready", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("Choose a channel to start streaming", color = Muted, fontSize = 11.sp)
                        }
                    }
                    if (playbackError != null) {
                        Text(
                            text = playbackError.orEmpty(),
                            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                                .background(Color(0xE6071321)).padding(12.dp),
                            color = Color(0xFFFF9A9F),
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                PlaybackControls(
                    isPlaying = isPlaying,
                    volume = volume,
                    canPlay = selectedChannel != null,
                    onTogglePlay = {
                        if (player.isPlaying) player.pause() else if (selectedChannel != null) player.play()
                    },
                    onVolumeChange = {
                        volume = if (volume > 0f) 0f else 1f
                        player.volume = volume
                    },
                    onPrevious = {
                        val index = visibleChannels.indexOf(selectedChannel)
                        if (index > 0) playChannel(visibleChannels[index - 1])
                    },
                    onNext = {
                        val index = visibleChannels.indexOf(selectedChannel)
                        if (index >= 0 && index < visibleChannels.lastIndex) {
                            playChannel(visibleChannels[index + 1])
                        }
                    },
                )

                ProgramDetails(
                    channel = selectedChannel,
                    guide = programGuide,
                    guideLoading = guideLoading,
                    guideError = guideError,
                )
            }
        }
    }

    if (showPlaylistDialog) {
        AlertDialog(
            onDismissRequest = { if (channels.isNotEmpty()) showPlaylistDialog = false },
            title = { Text("Add your playlist", color = Color.White) },
            text = {
                Column {
                    Text("Paste an M3U or M3U8 playlist URL. It stays on this device.", color = Muted, fontSize = 13.sp)
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = PanelRaised,
                    ) {
                        BasicTextField(
                            value = dialogUrl,
                            onValueChange = { dialogUrl = it },
                            modifier = Modifier.fillMaxWidth().padding(13.dp),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                            decorationBox = { inner ->
                                Box {
                                    if (dialogUrl.isEmpty()) Text("Playlist URL", color = Muted, fontSize = 13.sp)
                                    inner()
                                }
                            },
                        )
                    }
                    TextButton(
                        onClick = {
                            filePicker.launch(
                                arrayOf(
                                    "application/x-mpegURL",
                                    "application/vnd.apple.mpegurl",
                                    "audio/x-mpegurl",
                                    "text/plain",
                                    "application/octet-stream",
                                ),
                            )
                        },
                        enabled = !loading,
                    ) {
                        Text("Choose an M3U file", color = Accent, fontSize = 12.sp)
                    }
                    if (loading) {
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Accent)
                            Spacer(Modifier.width(9.dp))
                            Text("Loading channels…", color = Muted, fontSize = 12.sp)
                        }
                    } else if (message != null && channels.isEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(message.orEmpty(), color = Color(0xFFFF9A9F), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !loading && dialogUrl.isNotBlank(),
                    onClick = { load(dialogUrl) },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Screen),
                ) {
                    Text("Load playlist", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                if (channels.isNotEmpty()) {
                    TextButton(onClick = { showPlaylistDialog = false }) {
                        Text("Cancel", color = Muted)
                    }
                }
            },
            containerColor = Color(0xFF12243A),
        )
    }
}

@Composable
private fun TopBar(
    channelCount: Int,
    loading: Boolean,
    message: String?,
    onPlaylistClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(66.dp)
            .background(Color(0xFF0A192A))
            .padding(horizontal = 28.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(Accent),
            contentAlignment = Alignment.Center,
        ) {
            Text("▶", color = Screen, fontSize = 14.sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.width(11.dp))
        Column {
            Text("PERSONAL IPTV", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
            Text("YOUR CHANNELS, ONE PLACE", color = Muted, fontSize = 8.sp, letterSpacing = 1.2.sp)
        }
        Spacer(Modifier.width(27.dp))
        Box(Modifier.width(1.dp).height(30.dp).background(Line))
        Spacer(Modifier.width(20.dp))
        Text("LIVE TV", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Spacer(Modifier.weight(1f))
        Text(
            text = when {
                loading -> "Loading playlist…"
                message != null -> message
                channelCount > 0 -> "$channelCount channels"
                else -> "No playlist loaded"
            },
            color = Muted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(16.dp))
        OutlinedButton(
            onClick = onPlaylistClick,
            border = BorderStroke(1.dp, Color(0xFF315174)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
        ) {
            Text("＋  Playlist", fontSize = 11.sp)
        }
    }
}

@Composable
private fun SectionHeading(title: String, detail: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, modifier = Modifier.weight(1f), color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        Text(detail, color = Muted, fontSize = 8.sp, letterSpacing = 0.8.sp)
    }
}

@Composable
private fun SearchField(value: String, onValueChange: (String) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF091728),
        border = BorderStroke(1.dp, Line),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("⌕", color = Muted, fontSize = 17.sp)
            Spacer(Modifier.width(7.dp))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.White),
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty()) Text("Search channels", color = Muted, fontSize = 11.sp)
                        inner()
                    }
                },
            )
        }
    }
}

@Composable
private fun CategoryItem(title: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected || focused) Color(0xFF153250) else Color.Transparent)
            .border(
                width = if (focused) 2.dp else if (selected) 1.dp else 0.dp,
                color = if (focused || selected) Accent else Color.Transparent,
                shape = RoundedCornerShape(10.dp),
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(7.dp).clip(CircleShape)
                .background(if (selected) Accent else Color(0xFF45617D)),
        )
        Spacer(Modifier.width(9.dp))
        Text(
            title,
            modifier = Modifier.weight(1f),
            color = if (selected) Color.White else Color(0xFFD4DFEC),
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(4.dp))
        Text(
            count.toString(),
            color = if (selected) Color(0xFF9CCCFF) else Muted,
            fontSize = 9.sp,
        )
    }
}

@Composable
private fun ChannelItem(channel: Channel, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected || focused) Color(0xFF153250) else Color(0xFF102239))
            .border(
                width = if (focused) 2.dp else if (selected) 1.dp else 0.dp,
                color = if (focused || selected) Accent else Color.Transparent,
                shape = RoundedCornerShape(11.dp),
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF1B3A5C)),
            contentAlignment = Alignment.Center,
        ) {
            Text(channel.name.take(1).uppercase(), color = Color(0xFF8FC7FF), fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                channel.name,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                channel.group,
                color = Muted,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected) Text("▶", color = Accent, fontSize = 9.sp)
    }
}

@Composable
private fun PlaybackControls(
    isPlaying: Boolean,
    volume: Float,
    canPlay: Boolean,
    onTogglePlay: () -> Unit,
    onVolumeChange: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(Panel).border(1.dp, Line, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TextButton(onClick = onPrevious, enabled = canPlay) {
            Text("‹‹", color = if (canPlay) Color.White else Muted, fontSize = 16.sp)
        }
        Button(
            onClick = onTogglePlay,
            enabled = canPlay,
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Screen),
        ) {
            Text(if (isPlaying) "Ⅱ  Pause" else "▶  Play", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = onNext, enabled = canPlay) {
            Text("››", color = if (canPlay) Color.White else Muted, fontSize = 16.sp)
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onVolumeChange) {
            Text(if (volume > 0f) "◖))" else "×  Mute", color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ProgramDetails(
    channel: Channel?,
    guide: XmltvGuide?,
    guideLoading: Boolean,
    guideError: String?,
) {
    val current = guide?.current
    val next = guide?.next
    val guideTitle = when {
        channel == null -> "Select a channel for program details"
        guideLoading -> "Loading Israeli program guide…"
        guideError != null -> "Israeli program guide unavailable"
        current != null -> current.title
        next != null -> "Next: ${next.title}"
        else -> "No listings found for this channel"
    }
    val guideNote = when {
        channel == null -> "Program information appears for matching Israeli channels."
        guideLoading -> "Loading the XMLTV schedule."
        guideError != null -> guideError
        current != null -> "Now until ${formatProgramTime(current.stopMillis)}" +
            (next?.let { " · Next: ${it.title} (${formatProgramTime(it.startMillis)})" } ?: "")
        next != null -> "Starts at ${formatProgramTime(next.startMillis)}"
        else -> "No current or upcoming program is available."
    }
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp)).background(Panel)
            .border(1.dp, Line, RoundedCornerShape(14.dp))
            .padding(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(0.9f)) {
            Text("NOW PLAYING", color = Accent, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
            Spacer(Modifier.height(5.dp))
            Text(
                channel?.name ?: "Select a channel",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                channel?.let { it.id?.takeIf(String::isNotBlank) ?: it.group } ?: "Your personal library",
                color = Muted,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(Modifier.width(1.dp).height(35.dp).background(Line))
        Spacer(Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1.1f)) {
            Text("PROGRAM GUIDE", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(5.dp))
            Text(
                guideTitle,
                color = Color(0xFFD4DFEC),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(guideNote, color = Muted, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun formatProgramTime(timestampMillis: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestampMillis))
