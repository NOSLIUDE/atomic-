package com.atomic.iptv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import com.atomic.iptv.player.AtomicPlayerFactory
import com.atomic.iptv.theme.AtomicColors
import com.atomic.iptv.ui.components.AtomicBackdrop
import com.atomic.iptv.ui.components.AtomicButton3D
import com.atomic.iptv.ui.components.AtomicPanel3D
import com.atomic.iptv.viewmodel.AtomicViewModel

@Composable
fun ChannelsScreen(vm: AtomicViewModel, onBack: () -> Unit, onFullscreenPlay: () -> Unit) {
    var selectedCat by remember { mutableStateOf("Todos") }
    var query by remember { mutableStateOf("") }
    val categories = remember(vm.channels.size) {
        listOf("Todos", "Favoritos") + vm.channels.map { it.category }.distinct()
    }

    val filtered = remember(vm.channels.size, vm.favoriteChannelIds.size, selectedCat, query) {
        vm.channels.filter { c ->
            val matchCat = selectedCat == "Todos" || (selectedCat == "Favoritos" && c.isFavorite) || c.category == selectedCat
            val matchQ = query.isBlank() || c.name.contains(query, ignoreCase = true)
            matchCat && matchQ
        }
    }
    val active = vm.channels.find { it.id == vm.selectedChannelId } ?: filtered.firstOrNull()

    val context = LocalContext.current
    var activeStreamUrl by remember(active?.id, active?.streamUrl) { mutableStateOf(active?.streamUrl ?: "") }
    var triedFallback by remember(active?.id) { mutableStateOf(false) }
    var previewError by remember(active?.id) { mutableStateOf<String?>(null) }

    val previewPlayer = remember(vm.settings.bufferMs) {
        AtomicPlayerFactory.create(context, vm.settings.bufferMs)
    }

    DisposableEffect(previewPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    previewError = null
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val alt = if (!triedFallback) AtomicPlayerFactory.alternateStreamUrl(activeStreamUrl) else null
                if (alt != null) {
                    triedFallback = true
                    activeStreamUrl = alt
                } else {
                    previewError = "Erro no stream (${error.errorCodeName})"
                }
            }
        }
        previewPlayer.addListener(listener)
        onDispose {
            previewPlayer.removeListener(listener)
            previewPlayer.release()
        }
    }

    LaunchedEffect(active?.id, activeStreamUrl) {
        active?.let {
            vm.loadChannelEpg(it)
            if (activeStreamUrl.isNotBlank()) {
                previewError = null
                previewPlayer.setMediaItem(MediaItem.fromUri(activeStreamUrl))
                previewPlayer.prepare()
                previewPlayer.playWhenReady = true
            }
        }
    }

    AtomicBackdrop {
        Column(modifier = Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onBack) { Text("← Voltar", color = Color.White, fontSize = 12.sp) }
                    Text("CANAIS AO VIVO (${filtered.size})", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
                }
                OutlinedTextField(value = query, onValueChange = { query = it }, placeholder = { Text("Buscar canal...", fontSize = 12.sp) }, modifier = Modifier.width(240.dp), singleLine = true)
            }

            if (active == null) {
                AtomicPanel3D(modifier = Modifier.fillMaxSize()) {
                    Text("Nenhum canal carregado. Conecte uma conta Xtream ou M3U8.", color = AtomicColors.TextSecondary)
                }
            } else {
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AtomicPanel3D(modifier = Modifier.weight(0.24f).fillMaxHeight()) {
                        Text("CATEGORIAS", color = AtomicColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(categories) { cat ->
                                val sel = cat == selectedCat
                                Surface(onClick = { selectedCat = cat }, shape = RoundedCornerShape(8.dp), color = if (sel) AtomicColors.PlasmaCyan else Color.Transparent) {
                                    Text(cat, color = if (sel) Color(0xFF020617) else Color.White, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp))
                                }
                            }
                        }
                    }

                    AtomicPanel3D(modifier = Modifier.weight(0.36f).fillMaxHeight()) {
                        Text("LISTA DE CANAIS", color = AtomicColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(filtered, key = { it.id }) { ch ->
                                val isSel = ch.id == active.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isSel) Color(0x2822D3EE) else Color(0xFF0F172A), RoundedCornerShape(8.dp))
                                        .clickable { vm.selectedChannelId = ch.id }
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${ch.number} • ${ch.name}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                                        Text(ch.category, color = AtomicColors.TextSecondary, fontSize = 10.sp)
                                    }
                                    TextButton(onClick = { vm.toggleChannelFavorite(ch.id) }) {
                                        Text(if (ch.isFavorite) "★" else "☆", color = AtomicColors.AmberStar, fontSize = 15.sp)
                                    }
                                }
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(0.40f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AtomicPanel3D(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                AndroidView(
                                    factory = { ctx ->
                                        PlayerView(ctx).apply {
                                            player = previewPlayer
                                            useController = false
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (previewError != null) {
                                    Text(
                                        previewError!!,
                                        color = AtomicColors.CrimsonError,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.align(Alignment.Center).padding(8.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            AtomicButton3D(
                                text = "▶ TELA CHEIA: ${active.name}",
                                onClick = {
                                    previewPlayer.pause()
                                    vm.startPlayback(active.name, activeStreamUrl.ifBlank { active.streamUrl })
                                    onFullscreenPlay()
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        AtomicPanel3D(modifier = Modifier.fillMaxWidth()) {
                            Text("EPG • AGORA NO AR", color = AtomicColors.PlasmaCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(active.epgNow, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                            if (active.epgNext.isNotBlank()) {
                                Text("A seguir: ${active.epgNext}", color = AtomicColors.TextSecondary, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}
