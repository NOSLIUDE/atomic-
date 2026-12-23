package com.atomic.iptv.data

import android.content.Context
import com.atomic.iptv.model.AccountType
import com.atomic.iptv.model.IptvAccount
import com.atomic.iptv.model.PlayerSettings
import com.atomic.iptv.model.ScheduledProgram
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class AccountStorage(private val context: Context) {
    private val prefs = context.getSharedPreferences("atomic_iptv_prefs", Context.MODE_PRIVATE)

    fun saveLocalM3u(accountId: Long, content: String): String {
        val file = File(context.filesDir, "m3u_$accountId.m3u")
        file.writeText(content)
        return file.absolutePath
    }

    fun readLocalM3u(pathOrLegacyContent: String): String {
        if (pathOrLegacyContent.isBlank()) return ""
        val f = File(pathOrLegacyContent)
        return if (f.exists() && f.isFile) f.readText() else pathOrLegacyContent
    }

    fun saveAccounts(accounts: List<IptvAccount>, activeIndex: Int) {
        val arr = JSONArray()
        accounts.forEach { acc ->
            val safeLocalRef = if (acc.localContent.length > 2048 && !acc.localContent.startsWith("/")) {
                saveLocalM3u(acc.id, acc.localContent)
            } else {
                acc.localContent
            }
            arr.put(
                JSONObject().apply {
                    put("id", acc.id)
                    put("name", acc.name)
                    put("type", acc.type.name)
                    put("serverUrl", acc.serverUrl)
                    put("username", acc.username)
                    put("password", acc.password)
                    put("validity", acc.validity)
                    put("localContent", safeLocalRef)
                }
            )
        }
        prefs.edit()
            .putString("accounts_json", arr.toString())
            .putInt("active_index", activeIndex)
            .apply()
    }

    fun loadAccounts(): Pair<List<IptvAccount>, Int> {
        val raw = prefs.getString("accounts_json", null) ?: return emptyList<IptvAccount>() to 0
        val active = prefs.getInt("active_index", 0)
        val arr = JSONArray(raw)
        val list = mutableListOf<IptvAccount>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(
                IptvAccount(
                    id = o.optLong("id"),
                    name = o.optString("name"),
                    type = AccountType.valueOf(o.optString("type", AccountType.M3U_URL.name)),
                    serverUrl = o.optString("serverUrl"),
                    username = o.optString("username"),
                    password = o.optString("password"),
                    validity = o.optString("validity", "Sem expiração"),
                    localContent = o.optString("localContent", "")
                )
            )
        }
        return list to active
    }

    fun saveFavorites(ids: Set<Int>) {
        prefs.edit().putStringSet("fav_channels", ids.map { it.toString() }.toSet()).apply()
    }

    fun loadFavorites(): Set<Int> {
        return prefs.getStringSet("fav_channels", emptySet())?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet()
    }

    fun saveWatchlist(ids: Set<Int>) {
        prefs.edit().putStringSet("movie_watchlist", ids.map { it.toString() }.toSet()).apply()
    }

    fun loadWatchlist(): Set<Int> {
        return prefs.getStringSet("movie_watchlist", emptySet())?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet()
    }

    fun saveSettings(s: PlayerSettings) {
        prefs.edit()
            .putString("decoder", s.decoder)
            .putInt("bufferMs", s.bufferMs)
            .putInt("aspectMode", s.aspectMode)
            .putBoolean("autoSync", s.autoSyncOnLaunch)
            .putString("lastSync", s.lastSyncLabel)
            .putString("epgFallbackUrl", s.epgFallbackUrl)
            .putString("tmdbApiKey", s.tmdbApiKey)
            .apply()
    }

    fun loadSettings(): PlayerSettings {
        return PlayerSettings(
            decoder = prefs.getString("decoder", "Hardware (MediaCodec)") ?: "Hardware (MediaCodec)",
            bufferMs = prefs.getInt("bufferMs", 3000),
            aspectMode = prefs.getInt("aspectMode", 0),
            autoSyncOnLaunch = prefs.getBoolean("autoSync", true),
            lastSyncLabel = prefs.getString("lastSync", "Nunca sincronizado") ?: "Nunca sincronizado",
            epgFallbackUrl = prefs.getString("epgFallbackUrl", "") ?: "",
            tmdbApiKey = prefs.getString("tmdbApiKey", "") ?: ""
        )
    }

    fun saveSchedules(list: List<ScheduledProgram>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("channelId", s.channelId)
                    put("channelName", s.channelName)
                    put("channelStreamUrl", s.channelStreamUrl)
                    put("programTitle", s.programTitle)
                    put("timeLabel", s.timeLabel)
                    put("triggerAtMs", s.triggerAtMs)
                }
            )
        }
        prefs.edit().putString("scheduled_programs_json", arr.toString()).apply()
    }

    fun loadSchedules(): List<ScheduledProgram> {
        val raw = prefs.getString("scheduled_programs_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<ScheduledProgram>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    ScheduledProgram(
                        id = o.optString("id"),
                        channelId = o.optInt("channelId"),
                        channelName = o.optString("channelName"),
                        channelStreamUrl = o.optString("channelStreamUrl"),
                        programTitle = o.optString("programTitle"),
                        timeLabel = o.optString("timeLabel"),
                        triggerAtMs = o.optLong("triggerAtMs")
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }
}
