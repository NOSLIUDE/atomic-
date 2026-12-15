package com.atomic.iptv.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atomic.iptv.theme.AtomicColors
import com.atomic.iptv.ui.components.*
import com.atomic.iptv.viewmodel.AtomicViewModel

@Composable
fun FilmesPrincipalScreen(vm: AtomicViewModel, onBack: () -> Unit, onOpenMovieDetail: (Int) -> Unit) {
    LaunchedEffect(Unit) {
        vm.ensureMoviesLoaded()
    }

    var selectedCat by remember { mutableStateOf("Todos") }
    var query by remember { mutableStateOf("") }
    val categories = remember(vm.movies.size) {
        listOf("Todos", "Minha Lista") + vm.movies.map { it.genre }.distinct()
    }

    val filtered = remember(vm.movies.size, vm.movieWatchlist.size, selectedCat, query) {
        vm.movies.filter { m ->
            val matchCat = selectedCat == "Todos"
                || (selectedCat == "Minha Lista" && vm.movieWatchlist.contains(m.id))
                || m.genre == selectedCat
            val matchQ = query.isBlank() || m.title.contains(query, ignoreCase = true)
            matchCat && matchQ
        }
    }

    AtomicBackdrop {
        Column(modifier = Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onBack) { Text("← Voltar", color = Color.White, fontSize = 12.sp) }
                    Text("FILMES (${filtered.size}) • CASES BLU-RAY 3D", color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp)
                }
                OutlinedTextField(value = query, onValueChange = { query = it }, placeholder = { Text("Buscar filme...", fontSize = 12.sp) }, modifier = Modifier.width(220.dp), singleLine = true)
            }

            if (vm.isLoadingVod && vm.movies.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AtomicBufferLoader(label = "CARREGANDO FILMES...")
                        Text("Carregando catálogo de filmes...", color = AtomicColors.TextSecondary, fontSize = 13.sp)
                    }
                }
            } else {
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    AtomicPanel3D(modifier = Modifier.weight(0.24f).fillMaxHeight()) {
                        Text("CATEGORIAS", color = AtomicColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(categories) { cat ->
                                val sel = cat == selectedCat
                                Surface(onClick = { selectedCat = cat }, shape = RoundedCornerShape(8.dp), color = if (sel) AtomicColors.QuantumIndigo else Color.Transparent) {
                                    Text(cat, color = Color.White, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp))
                                }
                            }
                        }
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 148.dp),
                        modifier = Modifier.weight(0.76f).fillMaxHeight(),
                        contentPadding = PaddingValues(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        items(filtered, key = { it.id }) { movie ->
                            BluRayCase3D(
                                title = movie.title,
                                subtitle = "${movie.genre} ${movie.year}".trim(),
                                topTagLeft = "BLU-RAY 3D",
                                topTagRight = movie.containerExtension.uppercase(),
                                rating = movie.rating,
                                posterUrl = movie.posterUrl,
                                isSeriesBox = false,
                                onClick = { onOpenMovieDetail(movie.id) },
                                modifier = Modifier.fillMaxWidth().aspectRatio(0.68f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FilmeDetalheScreen(vm: AtomicViewModel, onBack: () -> Unit, onPlayMovie: () -> Unit) {
    val movie = vm.movies.find { it.id == vm.selectedMovieId } ?: vm.movies.firstOrNull()
    val inList = movie != null && vm.movieWatchlist.contains(movie.id)

    AtomicBackdrop {
        if (movie == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                OutlinedButton(onClick = onBack) { Text("← Voltar", color = Color.White) }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = onBack) { Text("← Voltar aos Filmes", color = Color.White, fontSize = 12.sp) }
                        Text("Filmes > ${movie.title}", color = AtomicColors.TextSecondary, fontSize = 13.sp)
                    }
                    Text(movie.containerExtension.uppercase(), color = AtomicColors.PlasmaCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Column(modifier = Modifier.weight(0.34f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        BluRayCase3D(
                            title = movie.title,
                            subtitle = movie.genre,
                            topTagLeft = "ATOMIC BLU-RAY 3D",
                            topTagRight = movie.year.ifBlank { "VOD" },
                            rating = movie.rating,
                            posterUrl = movie.posterUrl,
                            onClick = {},
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        )
                        AtomicButton3D(
                            text = "▶ ASSISTIR FILME",
                            onClick = {
                                vm.startPlayback(movie.title, movie.streamUrl)
                                onPlayMovie()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = { vm.toggleWatchlist(movie.id) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (inList) "✓ Na Minha Lista" else "+ Minha Lista", color = Color.White, fontSize = 12.sp)
                        }
                    }

                    AtomicPanel3D(modifier = Modifier.weight(0.66f).fillMaxHeight()) {
                        Text(movie.title, color = Color.White, fontWeight = FontWeight.Black, fontSize = 22.sp)
                        Spacer(Modifier.height(6.dp))
                        Text("★ ${movie.rating}  •  ${movie.year}  •  ${movie.duration.ifBlank { "VOD" }}  •  ${movie.genre}", color = AtomicColors.PlasmaCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Spacer(Modifier.height(14.dp))
                        Text("SINOPSE", color = AtomicColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(movie.synopsis, color = Color.White, fontSize = 13.sp, lineHeight = 19.sp)
                        Spacer(Modifier.height(16.dp))
                        Text("DIREÇÃO: ${movie.director.ifBlank { "Consultando servidor..." }}", color = AtomicColors.TextSecondary, fontSize = 12.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("ELENCO: ${movie.cast.ifBlank { "Consultando servidor..." }}", color = AtomicColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun SeriesPrincipalScreen(vm: AtomicViewModel, onBack: () -> Unit, onOpenSeriesDetail: (Int) -> Unit) {
    LaunchedEffect(Unit) {
        vm.ensureSeriesLoaded()
    }

    var selectedCat by remember { mutableStateOf("Todas") }
    var query by remember { mutableStateOf("") }
    val categories = remember(vm.series.size) {
        listOf("Todas") + vm.series.map { it.genre }.distinct()
    }

    val filtered = remember(vm.series.size, selectedCat, query) {
        vm.series.filter { s ->
            val matchCat = selectedCat == "Todas" || s.genre == selectedCat
            val matchQ = query.isBlank() || s.title.contains(query, ignoreCase = true)
            matchCat && matchQ
        }
    }

    AtomicBackdrop {
        Column(modifier = Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onBack) { Text("← Voltar", color = Color.White, fontSize = 12.sp) }
                    Text("SÉRIES (${filtered.size}) • BOX BLU-RAY 3D", color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp)
                }
                OutlinedTextField(value = query, onValueChange = { query = it }, placeholder = { Text("Buscar série...", fontSize = 12.sp) }, modifier = Modifier.width(220.dp), singleLine = true)
            }

            if (vm.isLoadingSeries && vm.series.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AtomicBufferLoader(label = "CARREGANDO SÉRIES...")
                        Text("Carregando catálogo de séries...", color = AtomicColors.TextSecondary, fontSize = 13.sp)
                    }
                }
            } else {
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    AtomicPanel3D(modifier = Modifier.weight(0.24f).fillMaxHeight()) {
                        Text("CATEGORIAS", color = AtomicColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(categories) { cat ->
                                val sel = cat == selectedCat
                                Surface(onClick = { selectedCat = cat }, shape = RoundedCornerShape(8.dp), color = if (sel) AtomicColors.NebulaPurple else Color.Transparent) {
                                    Text(cat, color = Color.White, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp))
                                }
                            }
                        }
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 148.dp),
                        modifier = Modifier.weight(0.76f).fillMaxHeight(),
                        contentPadding = PaddingValues(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        items(filtered, key = { it.id }) { sr ->
                            BluRayCase3D(
                                title = sr.title,
                                subtitle = "${sr.genre} ${sr.year}".trim(),
                                topTagLeft = "BLU-RAY BOX",
                                topTagRight = if (sr.seasons.isNotEmpty()) "${sr.seasons.size} TEMP." else "SÉRIE",
                                rating = sr.rating,
                                posterUrl = sr.posterUrl,
                                isSeriesBox = true,
                                onClick = { onOpenSeriesDetail(sr.id) },
                                modifier = Modifier.fillMaxWidth().aspectRatio(0.68f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SerieDetalheScreen(vm: AtomicViewModel, onBack: () -> Unit, onPlayEpisode: () -> Unit) {
    val sr = vm.series.find { it.id == vm.selectedSeriesId } ?: vm.series.firstOrNull()

    AtomicBackdrop {
        if (sr == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                OutlinedButton(onClick = onBack) { Text("← Voltar", color = Color.White) }
            }
        } else {
            val seasonKeys = sr.seasons.keys.sorted()
            val curSeason = if (seasonKeys.contains(vm.selectedSeason)) vm.selectedSeason else (seasonKeys.firstOrNull() ?: 1)
            val episodes = sr.seasons[curSeason].orEmpty()

            Column(modifier = Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = onBack) { Text("← Voltar às Séries", color = Color.White, fontSize = 12.sp) }
                        Text("Séries > ${sr.title}", color = AtomicColors.TextSecondary, fontSize = 13.sp)
                    }
                    Text("★ ${sr.rating} • ${sr.genre}", color = AtomicColors.NebulaPurple, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(modifier = Modifier.weight(0.36f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        BluRayCase3D(
                            title = sr.title,
                            subtitle = sr.synopsis,
                            topTagLeft = "ATOMIC SERIES BOX",
                            topTagRight = "${seasonKeys.size} TEMP.",
                            rating = sr.rating,
                            posterUrl = sr.posterUrl,
                            isSeriesBox = true,
                            onClick = {},
                            modifier = Modifier.height(150.dp).fillMaxWidth()
                        )

                        AtomicPanel3D(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            Text("TEMPORADAS", color = AtomicColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(seasonKeys) { num ->
                                    val sel = num == curSeason
                                    Surface(onClick = { vm.selectedSeason = num }, shape = RoundedCornerShape(8.dp), color = if (sel) AtomicColors.NebulaPurple else Color(0xFF0F172A)) {
                                        Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Temporada $num", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            Text("${sr.seasons[num]?.size ?: 0} eps", color = Color(0xFFE9D5FF), fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AtomicPanel3D(modifier = Modifier.weight(0.64f).fillMaxHeight()) {
                        Text("Temporada $curSeason — Episódios (${episodes.size})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(episodes) { ep ->
                                Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF0F172A), border = BorderStroke(1.dp, Color(0xFF1E293B))) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Ep. ${ep.number} — ${ep.title}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            if (ep.duration.isNotBlank()) Text("Duração: ${ep.duration}", color = AtomicColors.TextSecondary, fontSize = 11.sp)
                                        }
                                        AtomicButton3D(
                                            text = "▶ Assistir",
                                            onClick = {
                                                vm.startPlayback("${sr.title} T$curSeason Ep.${ep.number}", ep.streamUrl)
                                                onPlayEpisode()
                                            }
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
