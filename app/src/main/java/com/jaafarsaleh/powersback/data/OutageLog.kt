package com.jaafarsaleh.powersback.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Outage(val start: Long, val end: Long) {
    val durationMs: Long get() = (end - start).coerceAtLeast(0)
}

/** Local outage history, newest first. Stored as a small JSON file. */
object OutageLog {
    private const val MAX_ENTRIES = 3000
    private lateinit var file: File
    private val _entries = MutableStateFlow<List<Outage>>(emptyList())
    val entries: StateFlow<List<Outage>> get() = _entries

    fun init(context: Context) {
        file = File(context.filesDir, "outages.json")
        _entries.value = runCatching {
            val arr = JSONArray(file.readText())
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                Outage(o.getLong("start"), o.getLong("end"))
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun add(outage: Outage) {
        val next = (listOf(outage) + _entries.value).take(MAX_ENTRIES)
        _entries.value = next
        save(next)
    }

    @Synchronized
    fun clear() {
        _entries.value = emptyList()
        save(emptyList())
    }

    private fun save(list: List<Outage>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("start", it.start).put("end", it.end)) }
        runCatching { file.writeText(arr.toString()) }
    }
}
