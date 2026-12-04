package com.muttstrap.mobile

import android.content.Context
import org.json.JSONObject

data class PresetItem(
    val gameTag: String,
    val gameName: String,
    val presetId: String,
    val label: String,
    val access: String,
    val assetPath: String,
)

data class PresetGame(
    val gameTag: String,
    val gameName: String,
    val items: List<PresetItem>,
)

object PresetCatalog {
    private const val CATALOG_PATH = "muttstrap/presets/preset_catalog.tsv"
    private const val PRESET_DIR = "muttstrap/presets/public/"

    fun load(context: Context): List<PresetGame> {
        val assets = context.assets
        val catalog = assets.open(CATALOG_PATH).bufferedReader().readText()
        val games = linkedMapOf<String, MutableList<PresetItem>>()
        val names = linkedMapOf<String, String>()

        catalog.lineSequence().drop(1).forEach { line ->
            if (line.isBlank()) return@forEach
            val parts = line.split('\t')
            if (parts.size < 4) return@forEach
            val gameTag = parts[0].trim()
            val gameName = parts[1].trim()
            val presetId = parts[2].trim()
            val label = parts[3].trim()
            val access = parts.getOrNull(4)?.trim().orEmpty()
            val fileName = presetId.replace(" ", "_") + ".json"
            val assetPath = PRESET_DIR + fileName
            names.getOrPut(gameTag) { gameName }
            games.getOrPut(gameTag) { mutableListOf() }.add(
                PresetItem(gameTag, gameName, presetId, label, access, assetPath),
            )
        }

        return games.map { (tag, items) -> PresetGame(tag, names[tag] ?: tag, items) }
    }

    fun readJson(context: Context, item: PresetItem): String {
        return context.assets.open(item.assetPath).bufferedReader().readText()
    }

    fun readAsFlagJson(context: Context, item: PresetItem): String {
        val raw = readJson(context, item)
        val obj = JSONObject(raw)
        val out = JSONObject()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            out.put(key, obj.opt(key))
        }
        return out.toString(2)
    }
}
