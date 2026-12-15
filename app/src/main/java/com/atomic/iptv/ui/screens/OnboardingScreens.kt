package com.atomic.iptv.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atomic.iptv.theme.AtomicColors
import com.atomic.iptv.ui.components.*
import com.atomic.iptv.viewmodel.AtomicViewModel

@Composable
fun SplashScreen(vm: AtomicViewModel, onDone: (Boolean) -> Unit) {
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(900)
        onDone(vm.accounts.isNotEmpty())
    }

    AtomicBackdrop {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                listOf("LIVE", "VOD", "SÉRIES").forEach { tag ->
                    Surface(shape = RoundedCornerShape(50), color = AtomicColors.SurfaceElevated, border = BorderStroke(1.dp, AtomicColors.BorderGlow)) {
                        Text(tag, color = AtomicColors.PlasmaCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AtomicEmblem(size = 112.dp)
                Spacer(Modifier.height(10.dp))
                Text("ATOMIC PLAYER", color = Color(0xFFBAE6FD), fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
                Text("IPTV", color = AtomicColors.PlasmaCyan, fontSize = 54.sp, fontWeight = FontWeight.Black)
            }

            LinearProgressIndicator(modifier = Modifier.width(240.dp).height(6.dp), color = AtomicColors.PlasmaCyan, trackColor = Color(0xFF1E293B))
        }
    }
}

@Composable
fun DashboardAccountScreen(
    vm: AtomicViewModel,
    onSelectXtream: () -> Unit,
    onSelectM3uUrl: () -> Unit,
    onSelectM3uFile: () -> Unit,
    onSelectTxtListas: () -> Unit,
    onOpenContas: () -> Unit
) {
    AtomicBackdrop {
        Row(modifier = Modifier.fillMaxSize().padding(28.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(modifier = Modifier.weight(0.42f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                BrandSidebarColumn(subtitle = "Selecione o método de conexão")
                Surface(
                    onClick = onOpenContas,
                    shape = RoundedCornerShape(12.dp),
                    color = AtomicColors.SurfaceElevated,
                    border = BorderStroke(1.dp, AtomicColors.BorderGlow)
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Gerenciar Contas Salvas (${vm.accounts.size})", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("→", color = AtomicColors.PlasmaCyan, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Column(modifier = Modifier.weight(0.58f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
                val options = listOf(
                    Triple("XTREAM CODE", "Autenticação real via API (Host, Usuário e Senha)", onSelectXtream),
                    Triple("M3U8 URL", "Download real de lista remota via HTTP/HTTPS", onSelectM3uUrl),
                    Triple("M3U8 FILE", "Importar arquivo .m3u ou .m3u8 do dispositivo", onSelectM3uFile),
                    Triple(".TXT LISTAS", "Extrair URLs reais de arquivos .TXT", onSelectTxtListas)
                )
                options.forEach { (title, desc, action) ->
                    Surface(onClick = action, shape = RoundedCornerShape(14.dp), color = AtomicColors.SurfaceDark, border = BorderStroke(1.dp, AtomicColors.BorderGlow)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                                Text(desc, color = AtomicColors.TextSecondary, fontSize = 11.sp)
                            }
                            Text("→", color = AtomicColors.PlasmaCyan, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun XtreamConnectScreen(vm: AtomicViewModel, onBack: () -> Unit, onConnected: () -> Unit) {
    var host by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }

    AtomicBackdrop {
        Row(modifier = Modifier.fillMaxSize().padding(28.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            BrandSidebarColumn(subtitle = "Conexão Xtream Codes API", onBack = onBack, modifier = Modifier.weight(0.35f))
            Column(modifier = Modifier.weight(0.65f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
                Text("DASHBOARD > SELECT XTREAM CODE", color = AtomicColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("HOST (ex: http://servidor.com:8080)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("USERNAME") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = pass, onValueChange = { pass = it }, label = { Text("PASSWORD") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.weight(1f), singleLine = true)
                }
                vm.errorMessage?.let { Text(it, color = AtomicColors.RoseDanger, fontSize = 12.sp) }
                AtomicButton3D(
                    text = if (vm.isLoading) "CONECTANDO E CARREGANDO..." else "CONECTAR",
                    enabled = !vm.isLoading && host.isNotBlank() && user.isNotBlank() && pass.isNotBlank(),
                    onClick = { vm.connectXtream(host, user, pass, onConnected) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun M3uUrlConnectScreen(vm: AtomicViewModel, onBack: () -> Unit, onConnected: () -> Unit) {
    var url by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }

    AtomicBackdrop {
        Row(modifier = Modifier.fillMaxSize().padding(28.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            BrandSidebarColumn(subtitle = "Conexão via M3U8 URL", onBack = onBack, modifier = Modifier.weight(0.35f))
            Column(modifier = Modifier.weight(0.65f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
                Text("DASHBOARD > SELECT M3U8 URL", color = AtomicColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("M3U8 URL (http:// ou https://)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("NOME DA LISTA") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                vm.errorMessage?.let { Text(it, color = AtomicColors.RoseDanger, fontSize = 12.sp) }
                AtomicButton3D(
                    text = if (vm.isLoading) "BAIXANDO LISTA..." else "CONECTAR",
                    enabled = !vm.isLoading && url.isNotBlank(),
                    onClick = { vm.connectM3uUrl(url, name, onConnected) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun M3uFileConnectScreen(vm: AtomicViewModel, onBack: () -> Unit, onConnected: () -> Unit) {
    val context = LocalContext.current
    var fileName by remember { mutableStateOf("") }
    var fileContent by remember { mutableStateOf("") }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            fileName = it.lastPathSegment?.substringAfterLast("/") ?: "lista_local.m3u8"
            fileContent = context.contentResolver.openInputStream(it)?.bufferedReader()?.use { r -> r.readText() } ?: ""
        }
    }

    AtomicBackdrop {
        Row(modifier = Modifier.fillMaxSize().padding(28.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            BrandSidebarColumn(subtitle = "Arquivo M3U / M3U8 Local", onBack = onBack, modifier = Modifier.weight(0.35f))
            Column(modifier = Modifier.weight(0.65f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
                Text("DASHBOARD > SELECT M3U8 FILE", color = AtomicColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { launcher.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth().height(54.dp), border = BorderStroke(1.dp, AtomicColors.PlasmaCyan)) {
                    Text("SELECIONAR ARQUIVO (.M3U / .M3U8)", color = AtomicColors.PlasmaCyan, fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(value = fileName, onValueChange = { fileName = it }, label = { Text("NOME DO ARQUIVO") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                vm.errorMessage?.let { Text(it, color = AtomicColors.RoseDanger, fontSize = 12.sp) }
                AtomicButton3D(
                    text = if (vm.isLoading) "PROCESSANDO..." else "CARREGAR E CONECTAR",
                    enabled = !vm.isLoading && fileContent.isNotBlank(),
                    onClick = { vm.connectM3uFile(fileName, fileContent, onConnected) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun TxtListasConnectScreen(vm: AtomicViewModel, onBack: () -> Unit, onImported: () -> Unit) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            val content = context.contentResolver.openInputStream(it)?.bufferedReader()?.use { r -> r.readText() } ?: ""
            vm.parseTxtFile(content)
        }
    }

    AtomicBackdrop {
        Row(modifier = Modifier.fillMaxSize().padding(28.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(modifier = Modifier.weight(0.38f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                BrandSidebarColumn(subtitle = "Importação em Lote (.TXT)", onBack = onBack, modifier = Modifier.weight(1f))
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = { launcher.launch(arrayOf("text/plain", "*/*")) }, modifier = Modifier.fillMaxWidth(), border = BorderStroke(1.dp, AtomicColors.PlasmaCyan)) {
                    Text("SELECIONAR .TXT", color = AtomicColors.PlasmaCyan, fontWeight = FontWeight.Bold)
                }
            }

            Column(modifier = Modifier.weight(0.62f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                Text("LISTAS ENCONTRADAS (${vm.txtExtractedUrls.size})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                LazyColumn(modifier = Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(vm.txtExtractedUrls) { _, url ->
                        AtomicPanel3D { Text(url, color = AtomicColors.PlasmaCyan, fontSize = 11.sp, maxLines = 1) }
                    }
                }
                AtomicButton3D(
                    text = "IMPORTAR TODAS PARA CONTAS",
                    enabled = vm.txtExtractedUrls.isNotEmpty(),
                    onClick = { vm.importSelectedTxtUrls(vm.txtExtractedUrls.toList(), onImported) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun ContasScreen(vm: AtomicViewModel, onNewAccount: () -> Unit, onOpenHome: () -> Unit) {
    val selected = vm.accounts.getOrNull(vm.selectedAccountDetailIndex)

    AtomicBackdrop {
        Row(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(modifier = Modifier.weight(0.36f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AtomicEmblem(size = 34.dp)
                        Text("ATOMIC", color = AtomicColors.PlasmaCyan, fontWeight = FontWeight.Black, fontSize = 18.sp)
                    }
                    if (vm.channels.isNotEmpty() || vm.movies.isNotEmpty()) {
                        TextButton(onClick = onOpenHome) { Text("Abrir →", color = AtomicColors.PlasmaCyan, maxLines = 1) }
                    }
                }

                if (selected != null) {
                    AtomicPanel3D {
                        Text("DADOS: ${selected.name}", color = AtomicColors.PlasmaCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Spacer(Modifier.height(6.dp))
                        val hostOnly = remember(selected.serverUrl) { selected.serverUrl.removePrefix("http://").removePrefix("https://").substringBefore("/") }
                        Text("Servidor: $hostOnly", color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Usuário: ${selected.username.ifBlank { "N/A" }}", color = AtomicColors.TextSecondary, fontSize = 11.sp)
                        Text("Validade: ${selected.validity}", color = AtomicColors.EmeraldOk, fontSize = 11.sp)
                    }
                } else {
                    AtomicPanel3D { Text("Nenhuma conta salva.", color = AtomicColors.TextSecondary, fontSize = 12.sp) }
                }

                vm.errorMessage?.let { Text(it, color = AtomicColors.RoseDanger, fontSize = 11.sp) }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AtomicButton3D(
                        text = if (vm.isLoading) "CARREGANDO..." else "CONECTAR CONTA",
                        enabled = selected != null && !vm.isLoading,
                        onClick = { vm.connectExistingAccount(vm.selectedAccountDetailIndex, onOpenHome) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { vm.removeAccount(vm.selectedAccountDetailIndex) }, enabled = selected != null, modifier = Modifier.weight(1f), border = BorderStroke(1.dp, AtomicColors.RoseDanger)) {
                            Text("REMOVER", color = AtomicColors.RoseDanger, fontSize = 11.sp)
                        }
                        OutlinedButton(onClick = onNewAccount, modifier = Modifier.weight(1f), border = BorderStroke(1.dp, Color(0xFF475569))) {
                            Text("+ NOVA", color = Color.White, fontSize = 11.sp)
                        }
                    }
                }
            }

            Column(modifier = Modifier.weight(0.64f).fillMaxHeight()) {
                Row(modifier = Modifier.fillMaxWidth().background(AtomicColors.SurfaceElevated).padding(10.dp)) {
                    Text("LISTA", color = AtomicColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("TIPO", color = AtomicColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("VALIDADE", color = AtomicColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                }
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(vm.accounts) { idx, acc ->
                        val isSel = idx == vm.selectedAccountDetailIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isSel) Color(0x2822D3EE) else Color.Transparent)
                                .clickable { vm.selectedAccountDetailIndex = idx }
                                .padding(10.dp)
                        ) {
                            Text(acc.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(acc.type.label, color = AtomicColors.PlasmaCyan, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Text(acc.validity, color = AtomicColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        }
                        HorizontalDivider(color = Color(0xFF1E293B))
                    }
                }
            }
        }
    }
}
