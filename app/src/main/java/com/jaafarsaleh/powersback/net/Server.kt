package com.jaafarsaleh.powersback.net

import com.jaafarsaleh.powersback.data.Prefs
import com.jaafarsaleh.powersback.data.UploadQueue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class RemoteConfig(
    val logEndpoint: String? = null,
    val switchOnJokes: Boolean = true,
)

/**
 * Remote config + anonymous outage upload.
 *
 * Server contact is expected to fail most of the time (no internet, app blocked,
 * laptop switched off). Every failure is swallowed silently; the last good config is
 * kept and queued records simply wait for the next attempt.
 *
 * Expected config file:
 * ```
 * {
 *   "config_url": "https://new.example/config.json",   // optional: move the config
 *   "log_endpoint": "https://example/outages",          // POST target for records
 *   "features": { "switch_on_jokes": false }
 * }
 * ```
 */
object Server {
    /** Served by the Cloudflare Worker in /server. */
    const val DEFAULT_CONFIG_URL = "https://powersback.jaafarsaleh.dev/config.json"

    private const val TIMEOUT_MS = 6_000
    private const val MIN_FETCH_INTERVAL_MS = 30 * 60_000L
    private const val BATCH = 100

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private var lastFetch = 0L
    private var laterJob: Job? = null

    private val _config = MutableStateFlow(RemoteConfig())
    val config: StateFlow<RemoteConfig> get() = _config

    fun init() {
        Prefs.cachedConfig?.let { cached -> runCatching { _config.value = parse(JSONObject(cached)) } }
    }

    /** Fetch config (rate limited) and try to flush queued records. Never throws. */
    fun sync(force: Boolean = false) {
        scope.launch {
            mutex.withLock {
                runCatching { fetchConfig(force) }
                runCatching { flushQueue() }
            }
        }
    }

    /** Sync after a delay, e.g. to give the router and ISP time to come back. */
    fun syncLater(delayMs: Long) {
        laterJob?.cancel()
        laterJob = scope.launch {
            delay(delayMs)
            sync(force = true)
        }
    }

    private fun fetchConfig(force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force && now - lastFetch < MIN_FETCH_INTERVAL_MS) return
        lastFetch = now

        var url = Prefs.configUrl ?: DEFAULT_CONFIG_URL
        // Follow at most two "config_url" hops per sync.
        repeat(2) {
            val body = get(url) ?: return
            val json = JSONObject(body)
            Prefs.cachedConfig = body
            _config.value = parse(json)
            val moved = json.optString("config_url", "")
            if (moved.startsWith("https://") && moved != url) {
                Prefs.configUrl = moved
                url = moved
            } else {
                return
            }
        }
    }

    private fun flushQueue() {
        if (!Prefs.settings.value.shareData) {
            UploadQueue.clear()
            return
        }
        val endpoint = _config.value.logEndpoint ?: return
        if (!endpoint.startsWith("https://")) return
        while (true) {
            val batch = UploadQueue.peek(BATCH)
            if (batch.isEmpty()) return
            val records = JSONArray()
            batch.forEach { r ->
                records.put(
                    JSONObject()
                        .put("start", iso(r.getLong("start")))
                        .put("duration_sec", r.getLong("duration_sec"))
                        .put("city", r.opt("city"))
                )
            }
            val ok = post(endpoint, JSONObject().put("records", records).toString())
            if (!ok) return
            UploadQueue.removeFirst(batch.size)
        }
    }

    private fun parse(json: JSONObject) = RemoteConfig(
        logEndpoint = json.optString("log_endpoint", "").ifBlank { null },
        switchOnJokes = json.optJSONObject("features")?.optBoolean("switch_on_jokes", false) ?: false,
    )

    private fun get(url: String): String? {
        val c = URL(url).openConnection() as HttpURLConnection
        return try {
            c.connectTimeout = TIMEOUT_MS
            c.readTimeout = TIMEOUT_MS
            c.useCaches = false
            if (c.responseCode in 200..299) c.inputStream.bufferedReader().use { it.readText() } else null
        } catch (_: Exception) {
            null
        } finally {
            c.disconnect()
        }
    }

    private fun post(url: String, body: String): Boolean {
        val c = URL(url).openConnection() as HttpURLConnection
        return try {
            c.connectTimeout = TIMEOUT_MS
            c.readTimeout = TIMEOUT_MS
            c.requestMethod = "POST"
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            c.outputStream.use { it.write(body.toByteArray()) }
            c.responseCode in 200..299
        } catch (_: Exception) {
            false
        } finally {
            c.disconnect()
        }
    }

    private fun iso(ms: Long): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date(ms))
}
