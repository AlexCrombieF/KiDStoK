package com.kidstok.core.content

import android.content.Context
import com.kidstok.core.model.ContentPack
import com.kidstok.data.PackStore
import kotlinx.serialization.json.Json

/**
 * Loads ContentPacks: bundled JSON assets (files under assets/content) merged with
 * teacher-authored/imported packs from PackStore. The rest of the app only
 * sees a List<ContentPack>, not where it came from.
 */
class ContentRepository(
    private val context: Context,
    private val packStore: PackStore = PackStore(context)
) {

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

    /** Built-in packs plus everything the teacher has created or imported. */
    fun loadAllPacks(): List<ContentPack> = loadBuiltInPacks() + packStore.loadAll()
}
