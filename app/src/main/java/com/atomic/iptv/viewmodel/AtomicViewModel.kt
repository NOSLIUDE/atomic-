package com.atomic.iptv.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.atomic.iptv.data.AccountStorage
import com.atomic.iptv.data.IptvNetworkService
import com.atomic.iptv.data.LoadedPlaylist
import com.atomic.iptv.model.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AtomicViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = AccountStorage(application)

    val accounts = mutableStateListOf<IptvAccount>()
    var activeAccountIndex by mutableStateOf(0)
    var selectedAccountDetailIndex by mutableStateOf(0)

    val channels = mutableStateListOf<LiveChannel>()
    val movies = mutableStateListOf<MovieItem>()
    val series = mutableStateListOf<SeriesItem>()

    val favoriteChannelIds = mutableStateListOf<Int>()
    val movieWatchlist = mutableStateListOf<Int>()

    var selectedMovieId by mutableStateOf(0)
    var selectedSeriesId by mutableStateOf(0)
    var selectedSeason by mutableStateOf(1)
    var selectedChannelId by mutableStateOf(0)

    var playerTitle by mutableStateOf("")
    var playerStreamUrl by mutableStateOf("")

    var isLoading by mutableStateOf(false)
    var isLoadingVod by mutableStateOf(false)
    var isLoadingSeries by mutableStateOf(false)
    var errorMessage by mutableStateOf<String?>(null)
    var syncStatusMessage by mutableStateOf<String?>(null)

    var showLoadListOverlay by mutableStateOf(false)
    var loadProgressLive by mutableStateOf(0f)
    var loadProgressVod by mutableStateOf(0f)
    var loadProgressSeries by mutableStateOf(0f)
    var loadProgressEpg by mutableStateOf(0f)
    var loadOverallPercent by mutableStateOf(0)
    var loadStatusText by mutableStateOf("Conectando ao servidor...")

    var settings by mutableStateOf(storage.loadSettings())
    var speedDownloadMbps by mutableStateOf<Double?>(null)
    var speedPingMs by mutableStateOf<Int?>(null)
    var speedJitterMs by mutableStateOf<Int?>(null)
    var isTestingSpeed by mutableStateOf(false)

    val txtExtractedUrls = mutableStateListOf<String>()

    val epgPrograms = mutableStateListOf<EpgProgramItem>()
    var isLoadingEpg by mutableStateOf(false)
    val scheduledPrograms = mutableStateListOf<ScheduledProgram>()
    var pendingAutoSwitch by mutableStateOf<ScheduledProgram?>(null)
    var autoSwitchBanner by mutableStateOf<String?>(null)
    private var epgListJob: Job? = null

    private var epgJob: Job? = null

    init {
        val (savedAccounts, savedIdx) = storage.loadAccounts()
        accounts.addAll(savedAccounts)
        activeAccountIndex = savedIdx.coerceIn(0, (accounts.size - 1).coerceAtLeast(0))
        favoriteChannelIds.addAll(storage.loadFavorites())
        scheduledPrograms.addAll(storage.loadSchedules().sortedBy { it.triggerAtMs })
        startScheduleWatcher()
        movieWatchlist.addAll(storage.loadWatchlist())

        if (accounts.isNotEmpty() && settings.autoSyncOnLaunch) {
            connectExistingAccount(activeAccountIndex) {}
        }
    }

    fun activeAccount(): IptvAccount? = accounts.getOrNull(activeAccountIndex)

    fun isNetworkConnected(): Boolean {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun isSystemVpnActive(): Boolean {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    }

    private fun beginLoadStages(status: String = "Carregando Canais ao Vivo...") {
        showLoadListOverlay = true
        loadProgressLive = 0.25f
        loadProgressVod = 0f
        loadProgressSeries = 0f
        loadProgressEpg = 0f
        loadOverallPercent = 10
        loadStatusText = status
    }

    private suspend fun finishLoadStages(loaded: LoadedPlaylist) {
        loadProgressLive = 1f
        loadOverallPercent = 30
        loadStatusText = "Canais carregados (${loaded.channels.size}) • Carregando Filmes..."
        delay(120)
        loadProgressVod = 1f
        loadOverallPercent = 60
        loadStatusText = "Filmes carregados (${loaded.movies.size}) • Carregando Séries..."
        delay(120)
        loadProgressSeries = 1f
        loadOverallPercent = 88
        loadStatusText = "Séries carregadas (${loaded.series.size}) • Preparando EPG..."
        delay(120)
        loadProgressEpg = 1f
        loadOverallPercent = 100
        loadStatusText = "Catálogo sincronizado!"
        delay(220)
    }

    fun connectXtream(host: String, user: String, pass: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            beginLoadStages("Conectando ao servidor Xtream...")
            try {
                val loaded = IptvNetworkService.loadXtreamAccount(host, user, pass)
                finishLoadStages(loaded)
                val acc = IptvAccount(
                    id = System.currentTimeMillis(),
                    name = user.ifBlank { "Xtream" },
                    type = AccountType.XTREAM,
                    serverUrl = host.trim().trimEnd('/'),
                    username = user.trim(),
                    password = pass.trim(),
                    validity = loaded.expiryFormatted
                )
                accounts.add(0, acc)
                activeAccountIndex = 0
                applyLoadedPlaylist(loaded)
                storage.saveAccounts(accounts, activeAccountIndex)
                onSuccess()
            } catch (t: Throwable) {
                errorMessage = t.message ?: "Falha ao conectar ao servidor Xtream."
            } finally {
                isLoading = false
                showLoadListOverlay = false
            }
        }
    }

    fun connectM3uUrl(url: String, listName: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            beginLoadStages("Baixando lista M3U...")
            try {
                val loaded = IptvNetworkService.loadM3uFromUrl(url)
                if (loaded.channels.isEmpty() && loaded.movies.isEmpty() && loaded.series.isEmpty()) {
                    throw IllegalStateException("Nenhum canal ou mídia encontrado nesta URL M3U.")
                }
                val meta = IptvNetworkService.parseIptvUrlMetadata(url)
                val realValidity = if (meta.username.isNotBlank() && meta.password.isNotBlank()) {
                    runCatching { IptvNetworkService.fetchXtreamValidity(meta.host, meta.username, meta.password) }
                        .getOrDefault("Sem expiração")
                } else "Sem expiração"
                val acc = IptvAccount(
                    id = System.currentTimeMillis(),
                    name = listName.ifBlank { "Lista M3U" },
                    type = AccountType.M3U_URL,
                    serverUrl = meta.fullUrl,
                    username = meta.username,
                    password = meta.password,
                    validity = realValidity
                )
                accounts.add(0, acc)
                activeAccountIndex = 0
                finishLoadStages(loaded)
                applyLoadedPlaylist(loaded)
                storage.saveAccounts(accounts, activeAccountIndex)
                onSuccess()
            } catch (t: Throwable) {
                errorMessage = t.message ?: "Erro ao baixar lista M3U."
            } finally {
                isLoading = false
                showLoadListOverlay = false
            }
        }
    }

    fun connectM3uFile(fileName: String, fileContent: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            beginLoadStages("Lendo arquivo M3U...")
            try {
                val loaded = IptvNetworkService.parseM3uText(fileContent)
                if (loaded.channels.isEmpty() && loaded.movies.isEmpty() && loaded.series.isEmpty()) {
                    throw IllegalStateException("Arquivo M3U vazio ou formato inválido.")
                }
                val id = System.currentTimeMillis()
                val savedPath = storage.saveLocalM3u(id, fileContent)
                val acc = IptvAccount(
                    id = id,
                    name = fileName.ifBlank { "Arquivo M3U" },
                    type = AccountType.M3U_FILE,
                    serverUrl = fileName,
                    localContent = savedPath
                )
                accounts.add(0, acc)
                activeAccountIndex = 0
                finishLoadStages(loaded)
                applyLoadedPlaylist(loaded)
                storage.saveAccounts(accounts, activeAccountIndex)
                onSuccess()
            } catch (t: Throwable) {
                errorMessage = t.message ?: "Erro ao ler arquivo M3U."
            } finally {
                isLoading = false
                showLoadListOverlay = false
            }
        }
    }

    fun parseTxtFile(content: String) {
        txtExtractedUrls.clear()
        txtExtractedUrls.addAll(IptvNetworkService.extractUrlsFromTxt(content))
    }

    fun importSelectedTxtUrls(urls: List<String>, onDone: () -> Unit) {
        val addedIds = mutableListOf<Long>()
        val baseTime = System.currentTimeMillis()
        urls.forEachIndexed { idx, u ->
            val meta = IptvNetworkService.parseIptvUrlMetadata(u)
            val id = baseTime + idx
            addedIds.add(id)
            val labelHost = meta.host.removePrefix("http://").removePrefix("https://").substringBefore("/")
            val displayName = if (meta.username.isNotBlank()) "${meta.username} • $labelHost" else "TXT • $labelHost"
            accounts.add(
                0,
                IptvAccount(
                    id = id,
                    name = displayName,
                    type = AccountType.M3U_TXT,
                    serverUrl = meta.fullUrl,
                    username = meta.username,
                    password = meta.password,
                    validity = if (meta.username.isNotBlank()) "Verificando..." else "Sem expiração"
                )
            )
        }
        storage.saveAccounts(accounts, activeAccountIndex)
        onDone()

        // Consulta a validade real de cada lista importada (limitando a 4 conexões simultâneas)
        viewModelScope.launch {
            val sem = Semaphore(4)
            addedIds.map { accId ->
                async {
                    sem.withPermit {
                        val idx = accounts.indexOfFirst { it.id == accId }
                        if (idx >= 0) {
                            val acc = accounts[idx]
                            if (acc.username.isNotBlank() && acc.password.isNotBlank()) {
                                val meta = IptvNetworkService.parseIptvUrlMetadata(acc.serverUrl)
                                val realValidity = runCatching {
                                    IptvNetworkService.fetchXtreamValidity(meta.host, meta.username, meta.password)
                                }.getOrElse { "Indisponível" }
                                val curIdx = accounts.indexOfFirst { it.id == accId }
                                if (curIdx >= 0) {
                                    accounts[curIdx] = accounts[curIdx].copy(validity = realValidity)
                                }
                            }
                        }
                    }
                }
            }.awaitAll()
            storage.saveAccounts(accounts, activeAccountIndex)
        }
    }

    fun connectExistingAccount(index: Int, onSuccess: () -> Unit) {
        val acc = accounts.getOrNull(index) ?: return
        activeAccountIndex = index
        storage.saveAccounts(accounts, activeAccountIndex)
        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            beginLoadStages("Sincronizando conta ${acc.name}...")
            try {
                val loaded = when (acc.type) {
                    AccountType.XTREAM -> IptvNetworkService.loadXtreamAccount(acc.serverUrl, acc.username, acc.password)
                    AccountType.M3U_URL, AccountType.M3U_TXT -> {
                        val meta = IptvNetworkService.parseIptvUrlMetadata(acc.serverUrl)
                        if (meta.username.isNotBlank() && meta.password.isNotBlank()) {
                            val valStr = runCatching {
                                IptvNetworkService.fetchXtreamValidity(meta.host, meta.username, meta.password)
                            }.getOrDefault(acc.validity)
                            accounts[index] = acc.copy(
                                username = meta.username,
                                password = meta.password,
                                validity = valStr
                            )
                            storage.saveAccounts(accounts, activeAccountIndex)
                        }
                        IptvNetworkService.loadM3uFromUrl(acc.serverUrl)
                    }
                    AccountType.M3U_FILE -> IptvNetworkService.parseM3uText(storage.readLocalM3u(acc.localContent))
                }
                finishLoadStages(loaded)
                applyLoadedPlaylist(loaded)
                onSuccess()
            } catch (t: Throwable) {
                errorMessage = t.message ?: "Erro ao sincronizar conta ${acc.name}."
            } finally {
                isLoading = false
                showLoadListOverlay = false
            }
        }
    }

    fun refreshActiveAccount() {
        val index = activeAccountIndex
        val acc = accounts.getOrNull(index)
        if (acc == null) {
            errorMessage = "Nenhuma conta ativa para atualizar."
            return
        }
        if (isLoading) return
        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            syncStatusMessage = "Atualizando lista..."
            beginLoadStages("Atualizando Canais ao Vivo...")
            try {
                val loaded = when (acc.type) {
                    AccountType.XTREAM -> {
                        loadProgressLive = 0.4f
                        val liveLoaded = IptvNetworkService.loadXtreamAccount(acc.serverUrl, acc.username, acc.password)
                        loadProgressLive = 1f
                        loadOverallPercent = 30
                        loadProgressVod = 0.35f
                        loadStatusText = "Carregando Filmes (VOD)..."
                        val loadedMovies = runCatching {
                            IptvNetworkService.loadXtreamVod(acc.serverUrl, acc.username, acc.password)
                        }.getOrDefault(emptyList())
                        loadProgressVod = 1f
                        loadOverallPercent = 60
                        loadProgressSeries = 0.35f
                        loadStatusText = "Carregando Séries..."
                        val loadedSeries = runCatching {
                            IptvNetworkService.loadXtreamSeries(acc.serverUrl, acc.username, acc.password)
                        }.getOrDefault(emptyList())
                        loadProgressSeries = 1f
                        loadOverallPercent = 88
                        loadProgressEpg = 0.5f
                        loadStatusText = "Atualizando EPG e validade..."
                        accounts[index] = acc.copy(validity = liveLoaded.expiryFormatted)
                        storage.saveAccounts(accounts, activeAccountIndex)
                        loadProgressEpg = 1f
                        loadOverallPercent = 100
                        loadStatusText = "Lista atualizada!"
                        delay(200)
                        liveLoaded.copy(movies = loadedMovies, series = loadedSeries)
                    }
                    AccountType.M3U_URL, AccountType.M3U_TXT -> {
                        loadProgressLive = 0.45f
                        val meta = IptvNetworkService.parseIptvUrlMetadata(acc.serverUrl)
                        if (meta.username.isNotBlank() && meta.password.isNotBlank()) {
                            val valStr = runCatching {
                                IptvNetworkService.fetchXtreamValidity(meta.host, meta.username, meta.password)
                            }.getOrDefault(acc.validity)
                            accounts[index] = acc.copy(
                                username = meta.username,
                                password = meta.password,
                                validity = valStr
                            )
                            storage.saveAccounts(accounts, activeAccountIndex)
                        }
                        val parsed = IptvNetworkService.loadM3uFromUrl(acc.serverUrl)
                        finishLoadStages(parsed)
                        parsed
                    }
                    AccountType.M3U_FILE -> {
                        val parsed = IptvNetworkService.parseM3uText(storage.readLocalM3u(acc.localContent))
                        finishLoadStages(parsed)
                        parsed
                    }
                }
                applyLoadedPlaylist(loaded)
                syncStatusMessage = "Lista atualizada: ${loaded.channels.size} canais"
            } catch (t: Throwable) {
                syncStatusMessage = null
                errorMessage = t.message ?: "Erro ao atualizar lista."
            } finally {
                isLoading = false
                showLoadListOverlay = false
            }
        }
    }

    fun clearSyncMessages() {
        syncStatusMessage = null
        errorMessage = null
    }

    fun ensureMoviesLoaded() {
        val acc = activeAccount() ?: return
        if (acc.type != AccountType.XTREAM || movies.isNotEmpty() || isLoadingVod) return
        viewModelScope.launch {
            isLoadingVod = true
            try {
                val loaded = IptvNetworkService.loadXtreamVod(acc.serverUrl, acc.username, acc.password)
                movies.clear()
                movies.addAll(loaded)
                selectedMovieId = movies.firstOrNull()?.id ?: 0
            } catch (t: Throwable) {
                errorMessage = "Erro ao carregar filmes: ${t.message}"
            } finally {
                isLoadingVod = false
            }
        }
    }

    fun ensureSeriesLoaded() {
        val acc = activeAccount() ?: return
        if (acc.type != AccountType.XTREAM || series.isNotEmpty() || isLoadingSeries) return
        viewModelScope.launch {
            isLoadingSeries = true
            try {
                val loaded = IptvNetworkService.loadXtreamSeries(acc.serverUrl, acc.username, acc.password)
                series.clear()
                series.addAll(loaded)
                selectedSeriesId = series.firstOrNull()?.id ?: 0
            } catch (t: Throwable) {
                errorMessage = "Erro ao carregar séries: ${t.message}"
            } finally {
                isLoadingSeries = false
            }
        }
    }

    fun removeAccount(index: Int) {
        if (index in accounts.indices) {
            accounts.removeAt(index)
            selectedAccountDetailIndex = 0
            activeAccountIndex = 0
            storage.saveAccounts(accounts, activeAccountIndex)
        }
    }

    private fun applyLoadedPlaylist(loaded: LoadedPlaylist) {
        channels.clear()
        channels.addAll(loaded.channels.map { it.copy(isFavorite = favoriteChannelIds.contains(it.id)) })
        movies.clear()
        movies.addAll(loaded.movies)
        series.clear()
        series.addAll(loaded.series)
        selectedChannelId = channels.firstOrNull()?.id ?: 0
        selectedMovieId = movies.firstOrNull()?.id ?: 0
        selectedSeriesId = series.firstOrNull()?.id ?: 0

        val nowStr = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date())
        settings = settings.copy(lastSyncLabel = "Sincronizado em $nowStr")
        storage.saveSettings(settings)
    }

    fun loadChannelEpg(channel: LiveChannel) {
        val acc = activeAccount() ?: return
        epgJob?.cancel()
        epgJob = viewModelScope.launch {
            try {
                var (now, next) = if (acc.type == AccountType.XTREAM) {
                    runCatching {
                        IptvNetworkService.fetchXtreamShortEpg(acc.serverUrl, acc.username, acc.password, channel.id)
                    }.getOrDefault("Ao Vivo" to "")
                } else {
                    "Ao Vivo" to ""
                }
                if (now == "Ao Vivo" && next.isBlank()) {
                    val xmltv = runCatching {
                        IptvNetworkService.fetchExternalXmltvEpgForChannel(
                            channelId = channel.id,
                            channelName = channel.name,
                            customEpgUrl = settings.epgFallbackUrl,
                            serverXmltvUrl = buildServerXmltvUrl(acc)
                        )
                    }.getOrDefault(emptyList())
                    if (xmltv.isNotEmpty()) {
                        val nowMs = System.currentTimeMillis()
                        val curIdx = xmltv.indexOfFirst { it.startEpochMs in 1..nowMs && it.endEpochMs > nowMs }
                            .takeIf { it >= 0 } ?: 0
                        val curItem = xmltv[curIdx]
                        now = "${curItem.startTimeLabel} • ${curItem.title}"
                        next = xmltv.getOrNull(curIdx + 1)?.let { "${it.startTimeLabel} • ${it.title}" } ?: ""
                    }
                }
                val idx = channels.indexOfFirst { it.id == channel.id }
                if (idx >= 0) {
                    channels[idx] = channels[idx].copy(epgNow = now, epgNext = next)
                }
            } catch (_: Throwable) { }
        }
    }

    fun loadMovieDetail(movieId: Int) {
        selectedMovieId = movieId
        val acc = activeAccount() ?: return
        val movie = movies.find { it.id == movieId } ?: return
        viewModelScope.launch {
            try {
                var detailed = if (acc.type == AccountType.XTREAM) {
                    runCatching {
                        IptvNetworkService.fetchXtreamMovieDetails(acc.serverUrl, acc.username, acc.password, movie)
                    }.getOrDefault(movie)
                } else {
                    movie
                }
                val needsSynopsis = detailed.synopsis.isBlank() ||
                    detailed.synopsis.contains("indisponível", ignoreCase = true) ||
                    detailed.synopsis.contains("carregado da lista", ignoreCase = true)
                if (needsSynopsis) {
                    detailed = runCatching {
                        IptvNetworkService.fetchMovieSynopsisFallback(detailed, settings.tmdbApiKey)
                    }.getOrDefault(detailed)
                }
                val idx = movies.indexOfFirst { it.id == movieId }
                if (idx >= 0) movies[idx] = detailed
            } catch (_: Throwable) { }
        }
    }

    fun loadSeriesDetail(seriesId: Int) {
        selectedSeriesId = seriesId
        selectedSeason = 1
        val acc = activeAccount() ?: return
        val sr = series.find { it.id == seriesId } ?: return
        viewModelScope.launch {
            try {
                var detailed = if (acc.type == AccountType.XTREAM) {
                    runCatching {
                        IptvNetworkService.fetchXtreamSeriesDetails(acc.serverUrl, acc.username, acc.password, sr)
                    }.getOrDefault(sr)
                } else {
                    sr
                }
                val needsSynopsis = detailed.synopsis.isBlank() ||
                    detailed.synopsis.contains("indisponível", ignoreCase = true) ||
                    detailed.synopsis.contains("temporada(s)", ignoreCase = true)
                if (needsSynopsis) {
                    detailed = runCatching {
                        IptvNetworkService.fetchSeriesSynopsisFallback(detailed, settings.tmdbApiKey)
                    }.getOrDefault(detailed)
                }
                val idx = series.indexOfFirst { it.id == seriesId }
                if (idx >= 0) {
                    series[idx] = detailed
                    selectedSeason = detailed.seasons.keys.minOrNull() ?: 1
                }
            } catch (_: Throwable) { }
        }
    }

    fun toggleChannelFavorite(id: Int) {
        if (favoriteChannelIds.contains(id)) favoriteChannelIds.remove(id) else favoriteChannelIds.add(id)
        storage.saveFavorites(favoriteChannelIds.toSet())
        val idx = channels.indexOfFirst { it.id == id }
        if (idx >= 0) {
            channels[idx] = channels[idx].copy(isFavorite = favoriteChannelIds.contains(id))
        }
    }

    fun toggleWatchlist(movieId: Int) {
        if (movieWatchlist.contains(movieId)) movieWatchlist.remove(movieId) else movieWatchlist.add(movieId)
        storage.saveWatchlist(movieWatchlist.toSet())
    }

    fun updateSettings(newSettings: PlayerSettings) {
        settings = newSettings
        storage.saveSettings(newSettings)
    }

    fun startPlayback(title: String, url: String) {
        playerTitle = title
        playerStreamUrl = url
    }

    private fun startScheduleWatcher() {
        viewModelScope.launch {
            while (true) {
                delay(2000L)
                val now = System.currentTimeMillis()
                val due = scheduledPrograms.firstOrNull { it.triggerAtMs <= now }
                if (due != null) {
                    scheduledPrograms.removeAll { it.id == due.id }
                    storage.saveSchedules(scheduledPrograms)
                    selectedChannelId = due.channelId
                    startPlayback(due.channelName, due.channelStreamUrl)
                    pendingAutoSwitch = due
                    autoSwitchBanner = "Mudando para ${due.channelName} • ${due.programTitle}"
                }
            }
        }
    }

    private fun buildServerXmltvUrl(acc: IptvAccount): String {
        if (acc.username.isNotBlank() && acc.password.isNotBlank()) {
            val meta = IptvNetworkService.parseIptvUrlMetadata(acc.serverUrl)
            val host = meta.host.ifBlank { acc.serverUrl }.trimEnd('/')
            if (host.startsWith("http")) {
                return "$host/xmltv.php?username=${android.net.Uri.encode(acc.username)}&password=${android.net.Uri.encode(acc.password)}"
            }
        }
        return ""
    }

    fun loadChannelEpgSchedule(channel: LiveChannel) {
        val acc = activeAccount()
        epgListJob?.cancel()
        epgPrograms.clear()
        if (acc == null) {
            isLoadingEpg = false
            return
        }
        epgListJob = viewModelScope.launch {
            isLoadingEpg = true
            try {
                var list = if (acc.type == AccountType.XTREAM) {
                    runCatching {
                        IptvNetworkService.fetchXtreamEpgList(acc.serverUrl, acc.username, acc.password, channel.id)
                    }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }
                if (list.isEmpty()) {
                    list = runCatching {
                        IptvNetworkService.fetchExternalXmltvEpgForChannel(
                            channelId = channel.id,
                            channelName = channel.name,
                            customEpgUrl = settings.epgFallbackUrl,
                            serverXmltvUrl = buildServerXmltvUrl(acc)
                        )
                    }.getOrDefault(emptyList())
                }
                epgPrograms.clear()
                epgPrograms.addAll(list)
            } catch (_: Throwable) {
                epgPrograms.clear()
            } finally {
                isLoadingEpg = false
            }
        }
    }

    fun scheduleProgram(channel: LiveChannel, program: EpgProgramItem) {
        val scheduleId = "${channel.id}_${program.startEpochMs}"
        if (scheduledPrograms.any { it.id == scheduleId }) {
            removeScheduledProgram(scheduleId)
            return
        }
        val triggerMs = if (program.startEpochMs > System.currentTimeMillis()) {
            program.startEpochMs
        } else {
            System.currentTimeMillis() + 5_000L
        }
        val item = ScheduledProgram(
            id = scheduleId,
            channelId = channel.id,
            channelName = channel.name,
            channelStreamUrl = channel.streamUrl,
            programTitle = program.title,
            timeLabel = program.timeRangeLabel,
            triggerAtMs = triggerMs
        )
        scheduledPrograms.add(item)
        scheduledPrograms.sortBy { it.triggerAtMs }
        storage.saveSchedules(scheduledPrograms)
    }

    fun scheduleCustomChannelTime(channel: LiveChannel, minutesFromNow: Int) {
        val triggerMs = System.currentTimeMillis() + minutesFromNow * 60_000L
        val hm = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(triggerMs))
        val item = ScheduledProgram(
            id = "${channel.id}_custom_$triggerMs",
            channelId = channel.id,
            channelName = channel.name,
            channelStreamUrl = channel.streamUrl,
            programTitle = "Agendado (+${minutesFromNow} min)",
            timeLabel = hm,
            triggerAtMs = triggerMs
        )
        scheduledPrograms.add(item)
        scheduledPrograms.sortBy { it.triggerAtMs }
        storage.saveSchedules(scheduledPrograms)
    }

    fun removeScheduledProgram(id: String) {
        scheduledPrograms.removeAll { it.id == id }
        storage.saveSchedules(scheduledPrograms)
    }

    fun consumeAutoSwitch() {
        pendingAutoSwitch = null
    }

    fun clearAutoSwitchBanner() {
        autoSwitchBanner = null
    }

    fun runSpeedTest() {
        if (isTestingSpeed) return
        isTestingSpeed = true
        errorMessage = null
        viewModelScope.launch {
            try {
                val (mbps, ping, jitter) = IptvNetworkService.runRealSpeedTest()
                speedDownloadMbps = mbps
                speedPingMs = ping
                speedJitterMs = jitter
            } catch (t: Throwable) {
                errorMessage = "Erro no teste de velocidade: ${t.message}"
            } finally {
                isTestingSpeed = false
            }
        }
    }
}
