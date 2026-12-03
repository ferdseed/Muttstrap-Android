package com.muttstrap.mobile

import android.content.Context
import org.json.JSONObject
import java.io.File

/** Best-effort Android Layer 1 FastFlag writer. Requires root/su; not verified on stock Android Roblox. */
object Layer1Applier {
    data class Result(
        val ok: Boolean,
        val message: String,
        val targetPath: String,
        val exportedPath: String,
        val backupPath: String,
    )

    private data class SuResult(val exitCode: Int, val output: String)

    private const val ROBLOX_PACKAGE = "com.roblox.client"
    private const val TARGET_DIR = "/data/data/$ROBLOX_PACKAGE/files/exe/ClientSettings"
    private const val TARGET_FILE = "$TARGET_DIR/ClientAppSettings.json"
    private const val BACKUP_FILE = "$TARGET_FILE.muttstrap-backup"

    private val VALID_FLAG_PREFIXES = listOf(
        "SDFFlag", "SDFInt", "DFFlag", "SFFlag", "DFInt", "SFInt", "DFFloat", "DFString", "DFLog",
        "FFlag", "FInt", "FFloat", "FString", "FLog",
    )

    private val FPS_FLAGS = setOf(
        "TaskSchedulerTargetFps",
        "DFIntTaskSchedulerTargetFps",
        "TaskSchedulerLimitTargetFpsTo2402",
        "FFlagTaskSchedulerLimitTargetFpsTo2402",
        "FFlagGameBasicSettingsFramerateCap",
        "FFlagGameBasicSettingsFramerateCap5",
    ).map { it.uppercase() }.toSet()

    fun apply(context: Context, flagsJson: String, restartRoblox: Boolean = true): Result {
        val normalizedJson = try {
            normalizeFlags(flagsJson).toString(2)
        } catch (e: Exception) {
            val exported = exportOnly(context, "{\n}")
            return Result(
                ok = false,
                message = "Invalid FastFlag JSON: ${e.message}",
                targetPath = TARGET_FILE,
                exportedPath = exported.absolutePath,
                backupPath = BACKUP_FILE,
            )
        }

        val tempDir = File(context.filesDir, "layer1").apply { mkdirs() }
        val temp = File(tempDir, "ClientAppSettings.json").apply { writeText(normalizedJson) }
        val exported = exportOnly(context, normalizedJson)

        val targetDir = shellQuote(TARGET_DIR)
        val target = shellQuote(TARGET_FILE)
        val backup = shellQuote(BACKUP_FILE)
        val source = shellQuote(temp.absolutePath)

        val script = buildString {
            append("set -e; ")
            append("mkdir -p ").append(targetDir).append("; ")
            append("if [ -f ").append(target).append(" ]; then cp ").append(target).append(" ").append(backup).append("; fi; ")
            append("cp ").append(source).append(" ").append(target).append("; ")
            append("chmod 0644 ").append(target).append("; ")
            append("cmp -s ").append(source).append(" ").append(target).append("; ")
            if (restartRoblox) {
                append("am force-stop ").append(ROBLOX_PACKAGE).append("; ")
                append("monkey -p ").append(ROBLOX_PACKAGE)
                    .append(" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1 || true; ")
            }
        }

        val su = runSu(script)
        return if (su.exitCode == 0) {
            Result(
                ok = true,
                message = "Android Layer 1 JSON written and read back; Roblox restart requested. Current Roblox may still ignore it.",
                targetPath = TARGET_FILE,
                exportedPath = exported.absolutePath,
                backupPath = BACKUP_FILE,
            )
        } else {
            Result(
                ok = false,
                message = "Root write failed (exit ${su.exitCode}); JSON exported only. ${su.output.trim()}",
                targetPath = TARGET_FILE,
                exportedPath = exported.absolutePath,
                backupPath = BACKUP_FILE,
            )
        }
    }

    fun exportOnly(context: Context, normalizedJson: String): File {
        val dir = File(context.filesDir, "layer1").apply { mkdirs() }
        return File(dir, "ClientAppSettings.export.json").apply { writeText(normalizedJson) }
    }

    fun normalizeFlags(flagsJson: String): JSONObject {
        val input = JSONObject(flagsJson)
        val out = JSONObject()
        val keys = input.keys()
        while (keys.hasNext()) {
            val originalName = keys.next()
            val rawName = originalName.trim()
            val name = normalizeFlagName(rawName)
            if (name.isEmpty() || !looksLikeFlagName(name)) continue
            if (FPS_FLAGS.contains(name.uppercase())) continue

            val value = input.opt(originalName)
            val stringValue = when (value) {
                null, JSONObject.NULL -> null
                is String -> value
                is Boolean -> if (value) "True" else "False"
                is Number -> value.toString()
                else -> null
            } ?: continue

            if (stringValue.isNotEmpty()) out.put(name, stringValue)
        }
        return out
    }

    fun normalizeFlagName(raw: String): String {
        val trimmed = raw.trim()
        if (VALID_FLAG_PREFIXES.any { trimmed.startsWith(it) }) return trimmed
        if (trimmed.startsWith("DFlag") && trimmed.length > "DFlag".length) {
            return "DFFlag" + trimmed.removePrefix("DFlag")
        }
        return trimmed
    }

    fun looksLikeFlagName(name: String): Boolean {
        val t = name.trim()
        val lower = t.lowercase()
        return VALID_FLAG_PREFIXES.any { lower.startsWith(it.lowercase()) } ||
            t.firstOrNull()?.isUpperCase() == true
    }

    private fun runSu(script: String): SuResult {
        return try {
            val process = ProcessBuilder("su", "-c", script)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().readText()
            val exitCode = process.waitFor()
            SuResult(exitCode, output)
        } catch (e: Exception) {
            SuResult(-1, e.message ?: "su failed")
        }
    }

    private fun shellQuote(value: String): String {
        return "'" + value.replace("'", "'\\''") + "'"
    }
}
