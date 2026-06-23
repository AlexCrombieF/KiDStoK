package com.kidstok.core.content

import android.content.Context
import com.kidstok.core.model.ContentPack
import kotlinx.serialization.json.Json

/**
 * Loads ContentPacks from bundled JSON assets (assets/content/*.json).
 *
 * Kept deliberately simple for the MVP: synchronous read of the asset list,
 * decoded with kotlinx.serialization. Later this is where downloadable teacher
 * packs (Room-backed) would be merged in — the rest of the app only sees a
 * List<ContentPack>, not where it came from.
 */
class ContentRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true   // tolerate newer pack fields on older builds
        isLenient = true
    }

    fun loadBuiltInPacks(): List<ContentPack> {
        val dir = "content"
        val files = context.assets.list(dir)?.filter { it.endsWith(".json") } ?: emptyList()
        return files.mapNotNull { name ->
            runCatching {
                val text = context.assets.open("$dir/$name").bufferedReader().use { it.readText() }
                json.decodeFromString<ContentPack>(text)
            }.getOrNull()  // a malformed pack is skipped rather than crashing the service
        }
    }
}
