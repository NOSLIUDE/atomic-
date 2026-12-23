package com.atomic.iptv.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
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
import com.atomic.iptv.theme.AtomicColors
import com.atomic.iptv.ui.components.AtomicBackdrop
import com.atomic.iptv.ui.components.AtomicButton3D
import com.atomic.iptv.ui.components.AtomicPanel3D
import com.atomic.iptv.viewmodel.AtomicViewModel

@Composable
fun ConfigScreen(
    vm: AtomicViewModel,
    onBack: () -> Unit,
    onOpenContas: () -> Unit,
    onAddAccount: () -> Unit
) {
    var activeTab by remember { mutableStateOf("Contas") }
    val tabs = listOf("Contas", "Player", "Teste de Velocidade", "VPN", "Atualização da Lista")
    val acc = vm.activeAccount()
    val context = LocalContext.current

    AtomicBackdrop {
        Column(modifier = Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onBack) { Text("← Voltar", color = Color.White, fontSize = 12.sp) }
                    Text("CONFIGURAÇÕES", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
                }
                Text(acc?.name ?: "Sem Conta", color = AtomicColors.EmeraldOk, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }

            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                AtomicPanel3D(modifier = Modifier.weight(0.32f).fillMaxHeight()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        tabs.forEach { t ->
                            val sel = t == activeTab
                            Surface(onClick = { activeTab = t }, shape = RoundedCornerShape(10.dp), color = if (sel) AtomicColors.PlasmaCyan else Color(0xFF0F172A)) {
                                Text(t, color = if (sel) Color(0xFF020617) else Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().padding(12.dp))
                            }
                        }
                    }
                }

                AtomicPanel3D(modifier = Modifier.weight(0.68f).fillMaxHeight()) {
                    when (activeTab) {
                        "Contas" -> {
                            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Contas Conectadas", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Text("Ativa: ${acc?.name ?: "Nenhuma"}", color = AtomicColors.PlasmaCyan, fontSize = 13.sp)
                                    Text("Servidor: ${acc?.serverUrl ?: "-"}", color = AtomicColors.TextSecondary, fontSize = 12.sp)
                                    Text("Validade: ${acc?.validity ?: "-"}", color = AtomicColors.EmeraldOk, fontSize = 12.sp)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    AtomicButton3D(text = "GERENCIAR CONTAS (${vm.accounts.size})", onClick = onOpenContas, modifier = Modifier.weight(1f))
                                    OutlinedButton(onClick = onAddAccount, modifier = Modifier.weight(1f), border = BorderStroke(1.dp, AtomicColors.PlasmaCyan)) {
                                        Text("+ NOVA CONTA", color = AtomicColors.PlasmaCyan, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        "Player" -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Configurações Reais do ExoPlayer", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text("Buffer de Reprodução", color = AtomicColors.TextSecondary, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(1500 to "Baixo (1.5s)", 3000 to "Médio (3s)", 8000 to "Alto (8s)").forEach { (ms, label) ->
                                        val sel = vm.settings.bufferMs == ms
                                        OutlinedButton(onClick = { vm.updateSettings(vm.settings.copy(bufferMs = ms)) }, border = BorderStroke(1.dp, if (sel) AtomicColors.PlasmaCyan else Color(0xFF334155))) {
                                            Text(label, color = if (sel) AtomicColors.PlasmaCyan else Color.White, fontSize = 11.sp)
                                        }
                                    }
                                }
                                Text("Proporção de Tela (Resize Mode)", color = AtomicColors.TextSecondary, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(0 to "Ajustar (16:9)", 3 to "Preencher", 4 to "Zoom").forEach { (mode, label) ->
                                        val sel = vm.settings.aspectMode == mode
                                        OutlinedButton(onClick = { vm.updateSettings(vm.settings.copy(aspectMode = mode)) }, border = BorderStroke(1.dp, if (sel) AtomicColors.PlasmaCyan else Color(0xFF334155))) {
                                            Text(label, color = if (sel) AtomicColors.PlasmaCyan else Color.White, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                        "Teste de Velocidade" -> {
                            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("Teste Real de Velocidade (Cloudflare 5MB)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        AtomicPanel3D(modifier = Modifier.weight(1f)) {
                                            Text("DOWNLOAD", color = AtomicColors.TextSecondary, fontSize = 10.sp)
                                            Text(if (vm.isTestingSpeed) "..." else "${vm.speedDownloadMbps ?: "--"} Mbps", color = AtomicColors.PlasmaCyan, fontSize = 18.sp, fontWeight = FontWeight.Black)
                                        }
                                        AtomicPanel3D(modifier = Modifier.weight(1f)) {
                                            Text("PING", color = AtomicColors.TextSecondary, fontSize = 10.sp)
                                            Text(if (vm.isTestingSpeed) "..." else "${vm.speedPingMs ?: "--"} ms", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                                        }
                                        AtomicPanel3D(modifier = Modifier.weight(1f)) {
                                            Text("JITTER", color = AtomicColors.TextSecondary, fontSize = 10.sp)
                                            Text(if (vm.isTestingSpeed) "..." else "${vm.speedJitterMs ?: "--"} ms", color = AtomicColors.EmeraldOk, fontSize = 18.sp, fontWeight = FontWeight.Black)
                                        }
                                    }
                                    vm.errorMessage?.let { Text(it, color = AtomicColors.RoseDanger, fontSize = 11.sp) }
                                }
                                AtomicButton3D(
                                    text = if (vm.isTestingSpeed) "MEDINDO CONEXÃO REAL..." else "▶ INICIAR TESTE DE VELOCIDADE",
                                    enabled = !vm.isTestingSpeed,
                                    onClick = { vm.runSpeedTest() },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        "VPN" -> {
                            val vpnActive = vm.isSystemVpnActive()
                            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Status de VPN do Sistema Android", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Text(
                                        if (vpnActive) "VPN Ativa (Túnel detectado pelo Android)" else "Nenhuma VPN ativa no dispositivo",
                                        color = if (vpnActive) AtomicColors.EmeraldOk else AtomicColors.TextSecondary,
                                        fontSize = 13.sp
                                    )
                                }
                                AtomicButton3D(
                                    text = "ABRIR CONFIGURAÇÕES DE VPN DO ANDROID →",
                                    onClick = {
                                        runCatching { context.startActivity(Intent(Settings.ACTION_VPN_SETTINGS)) }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        else -> {
                            var customEpg by remember(vm.settings.epgFallbackUrl) { mutableStateOf(vm.settings.epgFallbackUrl) }
                            var tmdbKey by remember(vm.settings.tmdbApiKey) { mutableStateOf(vm.settings.tmdbApiKey) }
                            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Atualização da Lista & EPG", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Text(vm.settings.lastSyncLabel, color = AtomicColors.PlasmaCyan, fontSize = 13.sp)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Atualizar automaticamente ao iniciar", color = Color.White, fontSize = 13.sp)
                                        Switch(checked = vm.settings.autoSyncOnLaunch, onCheckedChange = { vm.updateSettings(vm.settings.copy(autoSyncOnLaunch = it)) })
                                    }
                                    OutlinedTextField(
                                        value = customEpg,
                                        onValueChange = {
                                            customEpg = it
                                            vm.updateSettings(vm.settings.copy(epgFallbackUrl = it.trim()))
                                        },
                                        label = { Text("URL EPG XMLTV externa (opcional - padrão automático)", fontSize = 11.sp) },
                                        placeholder = { Text("https://.../guia.xml", fontSize = 11.sp) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = tmdbKey,
                                        onValueChange = {
                                            tmdbKey = it
                                            vm.updateSettings(vm.settings.copy(tmdbApiKey = it.trim()))
                                        },
                                        label = { Text("Chave API TMDB gratuita (opcional - sinopses PT-BR exatas)", fontSize = 11.sp) },
                                        placeholder = { Text("Cole sua API Key v3 do themoviedb.org", fontSize = 11.sp) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                AtomicButton3D(
                                    text = if (vm.isLoading) "SINCRONIZANDO..." else "↻ ATUALIZAR LISTA AGORA",
                                    enabled = !vm.isLoading && acc != null,
                                    onClick = { vm.refreshActiveAccount() },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
