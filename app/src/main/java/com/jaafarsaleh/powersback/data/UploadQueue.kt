package com.jaafarsaleh.powersback.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Anonymous outage records waiting to be sent to the server.
 * Each record holds only the outage start, its duration and the city (or null).
 */
object UploadQueue {
    private const val MAX_QUEUED = 1000
    private lateinit var file: File

    fun init(context: Context) {
        file = File(context.filesDir, "upload_queue.json")
    }

    @Synchronized
    fun add(outage: Outage, city: String?) {
        val arr = read()
        arr.put(
            JSONObject()
                .put("start", outage.start)
                .put("duration_sec", outage.durationMs / 1000)
                .put("city", city ?: JSONObject.NULL)
        )
        // Keep only the newest records if the server has been unreachable for ages.
        while (arr.length() > MAX_QUEUED) arr.remove(0)
        write(arr)
    }

    @Synchronized
    fun peek(max: Int): List<JSONObject> {
        val arr = read()
        return List(minOf(max, arr.length())) { arr.getJSONObject(it) }
    }

    @Synchronized
    fun removeFirst(count: Int) {
        val arr = read()
        repeat(minOf(count, arr.length())) { arr.remove(0) }
        write(arr)
    }

    @Synchronized
    fun clear() = write(JSONArray())

    private fun read(): JSONArray =
        runCatching { JSONArray(file.readText()) }.getOrDefault(JSONArray())

    private fun write(arr: JSONArray) {
        runCatching { file.writeText(arr.toString()) }
    }
}
