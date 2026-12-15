package com.atomic.iptv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.atomic.iptv.theme.AtomicColors
import com.atomic.iptv.theme.AtomicTheme
import com.atomic.iptv.ui.screens.*
import com.atomic.iptv.viewmodel.AtomicViewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AtomicTheme {
                val nav = rememberNavController()
                val vm: AtomicViewModel = viewModel()

                LaunchedEffect(vm.pendingAutoSwitch) {
                    val sw = vm.pendingAutoSwitch
                    if (sw != null) {
                        vm.consumeAutoSwitch()
                        val currentRoute = nav.currentBackStackEntry?.destination?.route
                        if (currentRoute != "player") {
                            nav.navigate("player")
                        }
                    }
                }

                LaunchedEffect(vm.autoSwitchBanner) {
                    if (vm.autoSwitchBanner != null) {
                        delay(4_500)
                        vm.clearAutoSwitchBanner()
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    NavHost(navController = nav, startDestination = "splash") {
                        composable("splash") {
                            SplashScreen(vm) { hasAccounts ->
                                nav.navigate(if (hasAccounts) "home" else "account_select") {
                                    popUpTo("splash") { inclusive = true }
                                }
                            }
                        }
                        composable("account_select") {
                            DashboardAccountScreen(
                                vm = vm,
                                onSelectXtream = { nav.navigate("xtream") },
                                onSelectM3uUrl = { nav.navigate("m3u_url") },
                                onSelectM3uFile = { nav.navigate("m3u_file") },
                                onSelectTxtListas = { nav.navigate("txt_listas") },
                                onOpenContas = { nav.navigate("contas") }
                            )
                        }
                        composable("xtream") {
                            XtreamConnectScreen(vm, onBack = { nav.popBackStack() }, onConnected = {
                                nav.navigate("home") { popUpTo("account_select") { inclusive = true } }
                            })
                        }
                        composable("m3u_url") {
                            M3uUrlConnectScreen(vm, onBack = { nav.popBackStack() }, onConnected = {
                                nav.navigate("home") { popUpTo("account_select") { inclusive = true } }
                            })
                        }
                        composable("m3u_file") {
                            M3uFileConnectScreen(vm, onBack = { nav.popBackStack() }, onConnected = {
                                nav.navigate("home") { popUpTo("account_select") { inclusive = true } }
                            })
                        }
                        composable("txt_listas") {
                            TxtListasConnectScreen(vm, onBack = { nav.popBackStack() }, onImported = { nav.navigate("contas") })
                        }
                        composable("contas") {
                            ContasScreen(vm, onNewAccount = { nav.navigate("account_select") }, onOpenHome = { nav.navigate("home") })
                        }
                        composable("home") {
                            MainHubScreen(
                                vm = vm,
                                onOpenCanais = { nav.navigate("canais") },
                                onOpenFilmes = { nav.navigate("filmes") },
                                onOpenSeries = { nav.navigate("series") },
                                onOpenEpg = { nav.navigate("epg") },
                                onOpenContas = { nav.navigate("contas") },
                                onOpenConfig = { nav.navigate("config") }
                            )
                        }
                        composable("canais") {
                            ChannelsScreen(vm, onBack = { nav.popBackStack() }, onFullscreenPlay = { nav.navigate("player") })
                        }
                        composable("epg") {
                            EpgScreen(vm, onBack = { nav.popBackStack() }, onFullscreenPlay = { nav.navigate("player") })
                        }
                        composable("filmes") {
                            FilmesPrincipalScreen(vm, onBack = { nav.popBackStack() }, onOpenMovieDetail = { id ->
                                vm.loadMovieDetail(id)
                                nav.navigate("filme_detalhe")
                            })
                        }
                        composable("filme_detalhe") {
                            FilmeDetalheScreen(vm, onBack = { nav.popBackStack() }, onPlayMovie = { nav.navigate("player") })
                        }
                        composable("series") {
                            SeriesPrincipalScreen(vm, onBack = { nav.popBackStack() }, onOpenSeriesDetail = { id ->
                                vm.loadSeriesDetail(id)
                                nav.navigate("serie_detalhe")
                            })
                        }
                        composable("serie_detalhe") {
                            SerieDetalheScreen(vm, onBack = { nav.popBackStack() }, onPlayEpisode = { nav.navigate("player") })
                        }
                        composable("config") {
                            ConfigScreen(
                                vm = vm,
                                onBack = { nav.popBackStack() },
                                onOpenContas = { nav.navigate("contas") },
                                onAddAccount = { nav.navigate("account_select") }
                            )
                        }
                        composable("player") {
                            PlayerScreen(vm, onBack = { nav.popBackStack() })
                        }
                    }

                    AnimatedVisibility(
                        visible = vm.isLoading && vm.showLoadListOverlay,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        LoadListHubScreen(vm = vm)
                    }

                    AnimatedVisibility(
                        visible = vm.autoSwitchBanner != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 18.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xE60C1222),
                            border = BorderStroke(1.dp, AtomicColors.PlasmaCyan),
                            shadowElevation = 12.dp
                        ) {
                            Text(
                                text = vm.autoSwitchBanner ?: "",
                                color = AtomicColors.PlasmaCyan,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
