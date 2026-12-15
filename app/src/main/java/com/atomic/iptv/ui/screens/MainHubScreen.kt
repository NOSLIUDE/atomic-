package com.atomic.iptv.ui.screens

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.atomic.iptv.R
import com.atomic.iptv.theme.AtomicColors
import com.atomic.iptv.ui.components.AtomicBackdrop
import com.atomic.iptv.ui.components.AtomicEmblem
import com.atomic.iptv.viewmodel.AtomicViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun openDeviceWifiSettings(context: Context) {
    val intents = listOf(
        Intent(Settings.ACTION_WIFI_SETTINGS),
        Intent(Settings.ACTION_WIRELESS_SETTINGS),
        Intent(Settings.ACTION_SETTINGS)
    )
    for (intent in intents) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
            return
        } catch (_: Throwable) {
        }
    }
}

@Composable
fun MainHubScreen(
    vm: AtomicViewModel,
    onOpenCanais: () -> Unit,
    onOpenFilmes: () -> Unit,
    onOpenSeries: () -> Unit,
    onOpenEpg: () -> Unit,
    onOpenContas: () -> Unit,
    onOpenConfig: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val acc = vm.activeAccount()
    var nowTime by remember { mutableStateOf("") }
    var nowDate by remember { mutableStateOf("") }
    var isOnline by remember { mutableStateOf(vm.isNetworkConnected()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isOnline = vm.isNetworkConnected()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            val d = Date()
            nowTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(d)
            nowDate = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(d)
            isOnline = vm.isNetworkConnected()
            delay(15_000)
        }
    }

    LaunchedEffect(vm.syncStatusMessage, vm.errorMessage, vm.isLoading) {
        if (!vm.isLoading && (vm.syncStatusMessage != null || vm.errorMessage != null)) {
            delay(4_000)
            vm.clearSyncMessages()
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "syncSpin")
    val refreshRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "refreshRotation"
    )

    AtomicBackdrop {
        Column(modifier = Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(nowTime, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { openDeviceWifiSettings(context) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            if (isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                            contentDescription = "Configurações de Wi-Fi",
                            tint = if (isOnline) AtomicColors.PlasmaCyan else AtomicColors.RoseDanger
                        )
                    }
                    IconButton(onClick = onOpenContas, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.People, contentDescription = "Contas", tint = Color.White)
                    }
                    IconButton(
                        onClick = { vm.refreshActiveAccount() },
                        enabled = !vm.isLoading,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Atualizar lista",
                            tint = AtomicColors.PlasmaCyan,
                            modifier = Modifier.graphicsLayer {
                                rotationZ = if (vm.isLoading) refreshRotation else 0f
                            }
                        )
                    }
                }
                Text(nowDate, color = AtomicColors.TextSecondary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }

            AnimatedVisibility(
                visible = vm.isLoading || vm.syncStatusMessage != null || vm.errorMessage != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val isErr = vm.errorMessage != null && !vm.isLoading
                val msg = vm.errorMessage ?: vm.syncStatusMessage ?: "Atualizando lista..."
                val pillColor = if (isErr) Color(0x33FB7185) else Color(0x2822D3EE)
                val borderColor = if (isErr) AtomicColors.RoseDanger else AtomicColors.PlasmaCyan
                val textColor = if (isErr) AtomicColors.RoseDanger else AtomicColors.PlasmaCyan

                Box(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = pillColor,
                        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (vm.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    strokeWidth = 2.dp,
                                    color = AtomicColors.PlasmaCyan
                                )
                            }
                            Text(
                                text = msg,
                                color = textColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Row(modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                HubTile3D(
                    title = "CANAIS",
                    subtitle = "TV ao Vivo • ${vm.channels.size} canais",
                    icon = Icons.Rounded.Tv,
                    imageRes = R.drawable.hub_canais,
                    accent = AtomicColors.PlasmaCyan,
                    onClick = onOpenCanais,
                    modifier = Modifier.weight(0.38f).fillMaxHeight()
                )

                Column(modifier = Modifier.weight(0.35f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    HubTile3D(
                        title = "FILMES",
                        subtitle = "Catálogo • ${vm.movies.size} títulos",
                        icon = Icons.Rounded.Movie,
                        imageRes = R.drawable.hub_filmes,
                        accent = AtomicColors.QuantumIndigo,
                        onClick = onOpenFilmes,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                    HubTile3D(
                        title = "SÉRIES",
                        subtitle = "Acervo • ${vm.series.size} seriados",
                        icon = Icons.Rounded.VideoLibrary,
                        imageRes = R.drawable.hub_series,
                        accent = AtomicColors.NebulaPurple,
                        onClick = onOpenSeries,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                }

                Column(modifier = Modifier.weight(0.27f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    HubTile3D(
                        title = "EPG",
                        subtitle = if (vm.scheduledPrograms.isNotEmpty()) "${vm.scheduledPrograms.size} agendamento(s)" else "Guia de Programação",
                        icon = Icons.Rounded.CalendarMonth,
                        imageRes = R.drawable.hub_epg,
                        accent = AtomicColors.EmeraldOk,
                        onClick = onOpenEpg,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                    HubTile3D(
                        title = "CONFIGURAÇÕES",
                        subtitle = "Player, VPN & Rede",
                        icon = Icons.Rounded.Settings,
                        imageRes = R.drawable.hub_config,
                        accent = Color(0xFF94A3B8),
                        onClick = onOpenConfig,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = RoundedCornerShape(8.dp), color = Color(0x2522D3EE), border = BorderStroke(1.dp, AtomicColors.BorderGlow)) {
                        Text(acc?.name ?: "Sem Conta", color = AtomicColors.PlasmaCyan, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                    Text("EXPIRA EM: ${acc?.validity ?: "-"}", color = AtomicColors.TextSecondary, fontSize = 12.sp)
                    if (vm.settings.lastSyncLabel.isNotBlank()) {
                        Text("• ${vm.settings.lastSyncLabel}", color = AtomicColors.TextSecondary.copy(alpha = 0.8f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AtomicEmblem(size = 24.dp)
                    Text("ATOMIC", color = AtomicColors.PlasmaCyan, fontWeight = FontWeight.Black, fontSize = 15.sp, letterSpacing = 1.5.sp)
                }
            }
        }
    }
}

@Composable
private fun HubTile3D(
    title: String,
    subtitle: String,
    icon: ImageVector,
    @DrawableRes imageRes: Int,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.03f else 1.0f,
        animationSpec = tween(180),
        label = "hubTileScale"
    )

    Surface(
        onClick = onClick,
        modifier = modifier
            .onFocusChanged { isFocused = it.isFocused }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(18.dp),
        color = AtomicColors.SurfaceDark,
        border = BorderStroke(
            width = if (isFocused) 2.2.dp else 1.2.dp,
            color = if (isFocused) Color.White else accent.copy(alpha = 0.65f)
        ),
        shadowElevation = if (isFocused) 18.dp else 10.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x22040711),
                                Color(0x55040711),
                                Color(0xE6040711)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(shape = RoundedCornerShape(10.dp), color = Color.Black.copy(alpha = 0.45f)) {
                    Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.padding(8.dp).size(22.dp))
                }
                Column {
                    Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                    Text(subtitle, color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
