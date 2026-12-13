package com.personaliptv.player

import android.view.ViewGroup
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

private val Screen = Color(0xFF090D14)
private val Panel = Color(0xFF111824)
private val Muted = Color(0xFF8A96A8)
private val Accent = Color(0xFF42D6A4)

@Composable
fun PlayerHome(
    player: ExoPlayer,
    initialPlaylistUrl: String,
    onLoadPlaylist: (String, (Result<List<Channel>>) -> Unit) -> Unit,
    onPlaylistLoaded: (String) -> Unit,
) {
    var playlistUrl by remember { mutableStateOf(initialPlaylistUrl) }
    var channels by remember { mutableStateOf(emptyList<Channel>()) }
    var selectedChannel by remember { mutableStateOf<Channel?>(null) }
    var selectedGroup by remember { mutableStateOf("All channels") }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var showPlaylistDialog by remember { mutableStateOf(initialPlaylistUrl.isBlank()) }
    var dialogUrl by remember { mutableStateOf(initialPlaylistUrl) }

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
                onPlaylistLoaded(url.trim())
                message = "${loaded.size} channels ready"
                showPlaylistDialog = false
            }.onFailure { error ->
                message = error.message ?: "Couldn't load the playlist."
            }
        }
    }

    LaunchedEffect(initialPlaylistUrl) {
        if (initialPlaylistUrl.isNotBlank()) load(initialPlaylistUrl)
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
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
    val visibleChannels = remember(channels, selectedGroup) {
        if (selectedGroup == "All channels") channels else channels.filter { it.group == selectedGroup }
    }

    Row(
        modifier = Modifier.fillMaxSize().background(Screen).padding(horizontal = 34.dp, vertical = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(26.dp),
    ) {
        Column(modifier = Modifier.weight(0.95f).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("▶", color = Screen, fontSize = 17.sp, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("PERSONAL IPTV", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("YOUR CHANNELS, YOUR SCREEN", color = Muted, fontSize = 9.sp, letterSpacing = 1.5.sp)
                }
                Spacer(Modifier.weight(1f))
                OutlinedButton(
                    onClick = {
                        dialogUrl = playlistUrl
                        showPlaylistDialog = true
                    },
                    border = BorderStroke(1.dp, Color(0xFF2A3544)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                ) {
                    Text(if (channels.isEmpty()) "＋  Add playlist" else "⚙  Playlist")
                }
            }

            Spacer(Modifier.height(26.dp))
            Text("BROWSE", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                items(groups, key = { it }) { group ->
                    val count = if (group == "All channels") channels.size else channels.count { it.group == group }
                    CategoryItem(
                        title = group,
                        count = count,
                        selected = selectedGroup == group,
                        onClick = { selectedGroup = group },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Panel).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(if (channels.isEmpty()) Muted else Accent))
                Spacer(Modifier.width(8.dp))
                Text(
                    message ?: if (channels.isEmpty()) "No playlist loaded" else "${channels.size} channels",
                    color = Muted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Column(modifier = Modifier.weight(1.25f).fillMaxHeight()) {
            Text(
                text = selectedGroup.uppercase(),
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text("${visibleChannels.size} CHANNELS", color = Muted, fontSize = 10.sp, letterSpacing = 1.8.sp)
            Spacer(Modifier.height(14.dp))
            if (visibleChannels.isEmpty()) {
                Box(
                    Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Panel),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (channels.isEmpty()) "Start with your playlist" else "No channels in this category",
                            color = Color.White,
                            fontSize = 17.sp,
                        )
                        Spacer(Modifier.height(7.dp))
                        Text(
                            if (channels.isEmpty()) "Add an M3U or M3U8 URL to see your channels here."
                            else "Choose another category to browse channels.",
                            color = Muted,
                            fontSize = 12.sp,
                        )
                        if (channels.isEmpty()) {
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = { dialogUrl = playlistUrl; showPlaylistDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Screen),
                            ) { Text("Add playlist", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    itemsIndexed(
                        items = visibleChannels,
                        key = { index, channel -> "$index:${channel.streamUrl}" },
                    ) { _, channel ->
                        ChannelItem(
                            channel = channel,
                            selected = channel == selectedChannel,
                            onClick = {
                                selectedChannel = channel
                                playbackError = null
                                message = null
                                player.setMediaItem(MediaItem.fromUri(channel.streamUrl))
                                player.prepare()
                                player.play()
                            },
                        )
                    }
                }
            }
        }

        Column(modifier = Modifier.weight(1.2f).fillMaxHeight()) {
            Box(
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f)
                    .clip(RoundedCornerShape(20.dp)).background(Color.Black),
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
                        Text("▶", color = Accent, fontSize = 34.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("Your screen is ready", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("Select a channel to start watching", color = Muted, fontSize = 11.sp)
                    }
                } else if (playbackError != null) {
                    Text(
                        text = playbackError.orEmpty(),
                        modifier = Modifier.align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color(0xCC090D14))
                            .padding(12.dp),
                        color = Color(0xFFFF8A80),
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(15.dp))
            Text("NOW PLAYING", color = Accent, fontSize = 9.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                selectedChannel?.name ?: "Choose a channel",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(selectedChannel?.group ?: "Your personal IPTV library", color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(17.dp))
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Panel).padding(15.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("✦", color = Accent, fontSize = 18.sp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(if (channels.isEmpty()) "Make it yours" else "Your playlist", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (channels.isEmpty()) "Only your own M3U / M3U8 source. Nothing bundled."
                        else "Loaded from your personal M3U source.",
                        color = Muted,
                        fontSize = 10.sp,
                        maxLines = 2,
                    )
                }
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
                        color = Panel,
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
                    if (loading) {
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Accent)
                            Spacer(Modifier.width(9.dp))
                            Text("Loading channels…", color = Muted, fontSize = 12.sp)
                        }
                    } else if (message != null && channels.isEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(message.orEmpty(), color = Color(0xFFFF8A80), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !loading && dialogUrl.isNotBlank(),
                    onClick = { load(dialogUrl) },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Screen),
                ) { Text("Load playlist", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                if (channels.isNotEmpty()) {
                    TextButton(onClick = { showPlaylistDialog = false }) { Text("Cancel", color = Muted) }
                }
            },
            containerColor = Color(0xFF151D29),
        )
    }
}

@Composable
private fun CategoryItem(title: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected || focused) Color(0xFF1A2B31) else Color.Transparent)
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) Accent else Color.Transparent,
                shape = RoundedCornerShape(11.dp),
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, modifier = Modifier.weight(1f), color = if (selected) Accent else Color(0xFFD8DEE8), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(count.toString(), color = Muted, fontSize = 10.sp)
    }
}

@Composable
private fun ChannelItem(channel: Channel, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected || focused) Color(0xFF1A2B31) else Panel)
            .border(
                width = if (focused) 2.dp else if (selected) 1.dp else 0.dp,
                color = if (focused || selected) Accent else Color.Transparent,
                shape = RoundedCornerShape(12.dp),
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF243247)),
            contentAlignment = Alignment.Center,
        ) {
            Text(channel.name.take(1).uppercase(), color = Accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(channel.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(channel.group, color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (selected) Text("▶", color = Accent, fontSize = 11.sp)
    }
}
