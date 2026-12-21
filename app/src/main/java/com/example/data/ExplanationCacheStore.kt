package com.example.data

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * Persistent on-device cache of generated AI explanations so repeated views
 * and offline guest sessions return instantaneously with zero extra AI calls.
 */
class ExplanationCacheStore(context: Context) {

    private val cacheFile = File(context.applicationContext.filesDir, "ai_explanation_cache.json")
    private val lock = Any()
    private val memoryMap: MutableMap<String, String> = mutableMapOf()
    private var loaded = false

    private fun ensureLoadedLocked() {
        if (loaded) return
        loaded = true
        if (!cacheFile.exists()) return
        try {
            val json = JSONObject(cacheFile.readText())
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val text = json.optString(key, "").trim()
                if (text.isNotEmpty()) {
                    memoryMap[key] = text
                }
            }
        } catch (_: Exception) {
            // Corrupted cache file can safely be rebuilt on demand.
        }
    }

    fun get(cacheKey: String): String? = synchronized(lock) {
        ensureLoadedLocked()
        memoryMap[cacheKey]
    }

    fun put(cacheKey: String, explanation: String) {
        val clean = explanation.trim()
        if (clean.isEmpty()) return
        synchronized(lock) {
            ensureLoadedLocked()
            if (memoryMap[cacheKey] == clean) return
            memoryMap[cacheKey] = clean
            try {
                val json = JSONObject()
                memoryMap.forEach { (k, v) -> json.put(k, v) }
                cacheFile.writeText(json.toString())
            } catch (_: Exception) {
                // Keep in-memory entry even if disk write fails.
            }
        }
    }

    fun count(): Int = synchronized(lock) {
        ensureLoadedLocked()
        memoryMap.size
    }
}
