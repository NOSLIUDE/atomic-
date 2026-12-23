package com.atomic.iptv.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
fun EpgScreen(
    vm: AtomicViewModel,
    onBack: () -> Unit,
    onFullscreenPlay: () -> Unit
) {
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
            vm.loadChannelEpgSchedule(it)
            if (activeStreamUrl.isNotBlank()) {
                previewError = null
                previewPlayer.setMediaItem(MediaItem.fromUri(activeStreamUrl))
                previewPlayer.prepare()
                previewPlayer.playWhenReady = true
            }
        }
    }

    AtomicBackdrop {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onBack) { Text("← Voltar", color = Color.White, fontSize = 12.sp) }
                    Text("GUIA EPG & AGENDAMENTOS", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar canal...", fontSize = 12.sp) },
                    modifier = Modifier.width(230.dp),
                    singleLine = true
                )
            }

            if (active == null) {
                AtomicPanel3D(modifier = Modifier.fillMaxSize()) {
                    Text(
                        "Nenhum canal carregado. Conecte uma conta Xtream ou M3U para visualizar a prévia e o guia EPG.",
                        color = AtomicColors.TextSecondary,
                        fontSize = 13.sp
                    )
                }
            } else {
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Coluna 1: Canais
                    AtomicPanel3D(modifier = Modifier.weight(0.26f).fillMaxHeight()) {
                        Text("CANAIS (${filtered.size})", color = AtomicColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(categories) { cat ->
                                val sel = cat == selectedCat
                                Surface(
                                    onClick = { selectedCat = cat },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (sel) AtomicColors.PlasmaCyan else Color(0xFF0F172A)
                                ) {
                                    Text(
                                        cat,
                                        color = if (sel) Color(0xFF020617) else Color.White,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(filtered, key = { it.id }) { ch ->
                                val isSel = ch.id == active.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isSel) Color(0x2822D3EE) else Color(0xFF0F172A), RoundedCornerShape(8.dp))
                                        .clickable { vm.selectedChannelId = ch.id }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${ch.number} • ${ch.name}",
                                            color = if (isSel) AtomicColors.PlasmaCyan else Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(ch.category, color = AtomicColors.TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }

                    // Coluna 2: Prévia do Canal + Lista de Programação (Horário & Nome)
                    Column(modifier = Modifier.weight(0.46f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AtomicPanel3D(modifier = Modifier.weight(0.45f).fillMaxWidth()) {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth().background(Color.Black, RoundedCornerShape(10.dp))) {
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    active.name,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                AtomicButton3D(
                                    text = "▶ TELA CHEIA",
                                    onClick = {
                                        previewPlayer.pause()
                                        vm.startPlayback(active.name, activeStreamUrl.ifBlank { active.streamUrl })
                                        onFullscreenPlay()
                                    }
                                )
                            }
                        }

                        AtomicPanel3D(modifier = Modifier.weight(0.55f).fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("PROGRAMAÇÃO • ${active.name}", color = AtomicColors.EmeraldOk, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                if (vm.isLoadingEpg) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = AtomicColors.PlasmaCyan)
                                }
                            }
                            Spacer(Modifier.height(8.dp))

                            if (!vm.isLoadingEpg && vm.epgPrograms.isEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        "Sem grade EPG disponível para este canal.",
                                        color = AtomicColors.TextSecondary,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        "Agendar troca automática rápida para ${active.name}:",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(15, 30, 60).forEach { mins ->
                                            OutlinedButton(
                                                onClick = { vm.scheduleCustomChannelTime(active, mins) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Text("+${mins} min", color = AtomicColors.PlasmaCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            } else {
                                val nowMs = System.currentTimeMillis()
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(vm.epgPrograms, key = { it.id }) { prog ->
                                        val isNow = prog.startEpochMs in 1..nowMs && prog.endEpochMs > nowMs
                                        val isPast = prog.endEpochMs in 1 until nowMs
                                        val scheduleId = "${active.id}_${prog.startEpochMs}"
                                        val isScheduled = vm.scheduledPrograms.any { it.id == scheduleId }

                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isNow) Color(0x2234D399) else Color(0xFF0F172A),
                                            border = BorderStroke(
                                                1.dp,
                                                if (isScheduled) AtomicColors.PlasmaCyan else if (isNow) AtomicColors.EmeraldOk.copy(alpha = 0.6f) else Color(0x22FFFFFF)
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        Text(
                                                            prog.timeRangeLabel,
                                                            color = if (isNow) AtomicColors.EmeraldOk else AtomicColors.PlasmaCyan,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        if (isNow) {
                                                            Text("AO VIVO", color = AtomicColors.EmeraldOk, fontSize = 9.sp, fontWeight = FontWeight.Black)
                                                        }
                                                    }
                                                    Text(
                                                        prog.title,
                                                        color = Color.White,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (prog.description.isNotBlank()) {
                                                        Text(
                                                            prog.description,
                                                            color = AtomicColors.TextSecondary,
                                                            fontSize = 10.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }

                                                if (!isPast) {
                                                    Button(
                                                        onClick = { vm.scheduleProgram(active, prog) },
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = if (isScheduled) Color(0xFF1E293B) else AtomicColors.PlasmaCyan,
                                                            contentColor = if (isScheduled) AtomicColors.PlasmaCyan else Color(0xFF020617)
                                                        ),
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                        modifier = Modifier.height(32.dp)
                                                    ) {
                                                        Icon(
                                                            if (isScheduled) Icons.Rounded.NotificationsActive else Icons.Rounded.Schedule,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(
                                                            if (isScheduled) "Agendado" else "Agendar",
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Coluna 3: Lista de Agendamentos com opção Remover
                    AtomicPanel3D(modifier = Modifier.weight(0.28f).fillMaxHeight()) {
                        Text(
                            "AGENDAMENTOS (${vm.scheduledPrograms.size})",
                            color = AtomicColors.PlasmaCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black
                        )
                        Spacer(Modifier.height(8.dp))

                        if (vm.scheduledPrograms.isEmpty()) {
                            Text(
                                "Nenhum agendamento ativo.\n\nEscolha um programa na grade e toque em Agendar para trocar de canal automaticamente no horário.",
                                color = AtomicColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(vm.scheduledPrograms, key = { it.id }) { item ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFF0F172A),
                                        border = BorderStroke(1.dp, AtomicColors.BorderGlow)
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                item.timeLabel,
                                                color = AtomicColors.PlasmaCyan,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                item.channelName,
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                item.programTitle,
                                                color = AtomicColors.TextSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            OutlinedButton(
                                                onClick = { vm.removeScheduledProgram(item.id) },
                                                border = BorderStroke(1.dp, AtomicColors.RoseDanger.copy(alpha = 0.7f)),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                modifier = Modifier.fillMaxWidth().height(30.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Delete,
                                                    contentDescription = "Remover agendamento",
                                                    tint = AtomicColors.RoseDanger,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    "Remover",
                                                    color = AtomicColors.RoseDanger,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
