package com.muttstrap.mobile

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * Android Layer 1 FastFlag writer.
 *
 * Roblox on Android reads the external settings file:
 *   /data/local/tmp/ClientAppSettings.json
 *
 * That path is outside the app sandbox. With Shizuku running as ADB shell
 * (uid 2000) or root (uid 0), the UserService can write it without the app
 * itself holding root.
 */
object Layer1Applier {
    data class Result(
        val ok: Boolean,
        val message: String,
        val targetPath: String,
        val exportedPath: String,
        val backupPath: String,
        val shizukuUid: Int,
    )

    private const val ROBLOX_PACKAGE = "com.roblox.client"
    private const val TARGET_DIR = "/data/local/tmp"
    private const val TARGET_FILE = "$TARGET_DIR/ClientAppSettings.json"
    private const val BACKUP_FILE = "$TARGET_FILE.muttstrap-backup"

    private val VALID_FLAG_PREFIXES = listOf(
        "SDFFlag", "SDFInt", "DFFlag", "SFFlag", "DFInt", "SFInt",
        "DFFloat", "DFString", "DFLog", "FFlag", "FInt", "FFloat",
        "FString", "FLog",
    )

    fun apply(context: Context, flagsJson: String, restartRoblox: Boolean = true): Result {
        val status = ShizukuRunner.status(context)

        val normalizedJson = try {
            normalizeFlags(flagsJson).toString(2)
        } catch (e: Exception) {
            val exported = exportOnly(context, "{\n}\n")
            return Result(
                ok = false,
                message = "Invalid FastFlag JSON: ${e.message}",
                targetPath = TARGET_FILE,
                exportedPath = exported.absolutePath,
                backupPath = BACKUP_FILE,
                shizukuUid = status.uid,
            )
        }

        val exported = exportOnly(context, normalizedJson)
        if (!status.ready) {
            return Result(
                ok = false,
                message = status.describe(),
                targetPath = TARGET_FILE,
                exportedPath = exported.absolutePath,
                backupPath = BACKUP_FILE,
                shizukuUid = status.uid,
            )
        }

        val script = buildWriteScript(normalizedJson, restartRoblox)
        val shell = ShizukuRunner.run(context, script)
        val detail = shell.output.trim()
        val uidText = when (status.uid) {
            0 -> "Shizuku root (uid 0)"
            2000 -> "Shizuku ADB shell (uid 2000)"
            else -> "Shizuku uid ${status.uid}"
        }

        return if (shell.exitCode == 0) {
            Result(
                ok = true,
                message = "FastFlags written through $uidText. Roblox will read $TARGET_FILE on next launch." +
                    if (detail.isEmpty()) "" else "\n$detail",
                targetPath = TARGET_FILE,
                exportedPath = exported.absolutePath,
                backupPath = BACKUP_FILE,
                shizukuUid = status.uid,
            )
        } else {
            Result(
                ok = false,
                message = "Shizuku shell write failed (exit ${shell.exitCode}) through $uidText. JSON was exported only." +
                    if (detail.isEmpty()) "" else "\n$detail",
                targetPath = TARGET_FILE,
                exportedPath = exported.absolutePath,
                backupPath = BACKUP_FILE,
                shizukuUid = status.uid,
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
            val name = normalizeFlagName(originalName)
            if (name.isEmpty() || !looksLikeFlagName(name)) continue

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
        if (trimmed.startsWith("DFlag") && trimmed.length > "DFlag".length) {
            return "DFFlag" + trimmed.removePrefix("DFlag")
        }
        return trimmed
    }

    fun looksLikeFlagName(name: String): Boolean {
        val t = name.trim()
        if (t.isEmpty()) return false
        if (VALID_FLAG_PREFIXES.any { t.startsWith(it) }) return true
        return t.firstOrNull()?.isUpperCase() == true
    }

    internal fun buildWriteScript(
        json: String,
        restartRoblox: Boolean,
        targetPath: String = TARGET_FILE,
        backupPath: String = BACKUP_FILE,
    ): String {
        val target = shellQuote(targetPath)
        val directory = shellQuote(targetPath.substringBeforeLast('/'))
        val backup = shellQuote(backupPath)
        val delimiter = safeDelimiter(json)
        // The heredoc body ends with the newline that terminates the last JSON
        // line, so the file is one byte longer than the JSON itself.
        val expectedBytes = json.toByteArray(Charsets.UTF_8).size + 1

        return buildString {
            append("set -e\n")
            append("T=").append(target).append("\n")
            append("B=").append(backup).append("\n")
            append("mkdir -p ").append(directory).append("\n")
            append("if [ -f \"\$T\" ] && [ ! -f \"\$B\" ]; then cp \"\$T\" \"\$B\"; fi\n")
            append("cat > \"\$T.new\" <<'").append(delimiter).append("'\n")
            append(json).append("\n")
            append(delimiter).append("\n")
            append("chmod 0644 \"\$T.new\"\n")
            append("chcon u:object_r:shell_data_file:s0 \"\$T.new\" 2>/dev/null || true\n")
            append("mv -f \"\$T.new\" \"\$T\"\n")
            append("chmod 0644 \"\$T\"\n")
            append("chcon u:object_r:shell_data_file:s0 \"\$T\" 2>/dev/null || true\n")
            append("[ -r \"\$T\" ]\n")
            append("[ \"\$(wc -c < \"\$T\" | tr -d ' ')\" -eq ").append(expectedBytes).append(" ]\n")
            if (restartRoblox) {
                append("am force-stop ").append(ROBLOX_PACKAGE).append(" 2>/dev/null || true\n")
                append("if command -v monkey >/dev/null 2>&1; then\n")
                append("  monkey -p ").append(ROBLOX_PACKAGE)
                    .append(" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1 || true\n")
                append("else\n")
                append("  am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p ")
                    .append(ROBLOX_PACKAGE).append(" >/dev/null 2>&1 || true\n")
                append("fi\n")
            }
            append("echo \"Wrote ").append(TARGET_FILE).append(" (")
                .append(expectedBytes).append(" bytes)\"\n")
        }
    }

    /**
     * A JSON string could theoretically contain a line that matches our
     * heredoc delimiter. Pick a delimiter that cannot occur in the payload.
     */
    private fun safeDelimiter(json: String): String {
        var delimiter = "MUTTSTRAP_LAYER1_EOF"
        while (json.lineSequence().any { it.trim() == delimiter }) {
            delimiter += "_"
        }
        return delimiter
    }

    private fun shellQuote(value: String): String {
        return "'" + value.replace("'", "'\\''") + "'"
    }
}
