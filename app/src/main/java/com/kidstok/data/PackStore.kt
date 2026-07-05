package com.kidstok.data

import android.content.Context
import com.kidstok.core.model.ContentPack
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * On-device storage for teacher-authored and imported content packs
 * (brief §9 "teacher packs"), as one JSON file per pack in filesDir/packs.
 *
 * Files use the exact same schema as the bundled asset packs, so a pack
 * exported here can be shared (email/Drive/WhatsApp) and imported on another
 * device — no backend needed for the MVP.
 */
class PackStore(context: Context) {

    private val dir = File(context.filesDir, "packs").apply { mkdirs() }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        prettyPrint = true   // exported files should be human-editable
    }

    fun loadAll(): List<ContentPack> =
        dir.listFiles { f -> f.name.endsWith(".json") }
            ?.mapNotNull { f ->
                runCatching { json.decodeFromString<ContentPack>(f.readText()) }.getOrNull()
            }
            ?: emptyList()

    fun save(pack: ContentPack) {
        File(dir, fileNameFor(pack.id)).writeText(json.encodeToString(pack))
    }

    fun delete(id: String) {
        File(dir, fileNameFor(id)).delete()
    }

    /**
     * Cheap change marker so the AccessibilityService can re-read content only
     * when a pack was added/edited/removed (it checks this on every trigger).
     */
    fun stamp(): Long = dir.listFiles()?.sumOf { it.lastModified() + it.length() } ?: 0L

    // --- Import/export (SAF-friendly: caller handles the Uri IO) ---

    fun encode(pack: ContentPack): String = json.encodeToString(pack)

    /** @throws Exception if the text is not a valid pack. */
    fun decode(text: String): ContentPack = json.decodeFromString(text)

    private fun fileNameFor(id: String) =
        id.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".json"
}
