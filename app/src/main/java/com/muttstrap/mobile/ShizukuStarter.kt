package com.muttstrap.mobile

import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import java.io.ByteArrayOutputStream

/**
 * Shizuku UserService.
 *
 * Shizuku launches this class in its own process with the identity that Shizuku
 * itself runs as: UID 2000 (ADB shell) or UID 0 (root/Sui). Running the shell
 * here means the app never asks for root directly.
 */
class ShizukuStarter : Binder() {
    companion object {
        const val DESCRIPTOR = "com.muttstrap.mobile.ShizukuStarter"
        const val START = IBinder.FIRST_CALL_TRANSACTION
        const val DESTROY = 16777115
        private const val MAX_OUTPUT = 16_000
    }

    init {
        attachInterface(null, DESCRIPTOR)
    }

    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        if (code == START) {
            data.enforceInterface(DESCRIPTOR)
            val script = data.readString().orEmpty()
            val result = runShell(script)
            reply?.writeNoException()
            reply?.writeInt(result.exitCode)
            reply?.writeString(result.output.take(MAX_OUTPUT))
            return true
        }
        if (code == DESTROY) {
            System.exit(0)
            return true
        }
        return try {
            super.onTransact(code, data, reply, flags)
        } catch (_: Exception) {
            false
        }
    }

    private data class ShellResult(val exitCode: Int, val output: String)

    private fun runShell(script: String): ShellResult {
        return try {
            val process = ProcessBuilder("sh", "-c", script)
                .redirectErrorStream(true)
                .start()
            val output = ByteArrayOutputStream()
            process.inputStream.use { input ->
                val buffer = ByteArray(4096)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    if (output.size() < MAX_OUTPUT) output.write(buffer, 0, read)
                }
            }
            ShellResult(process.waitFor(), output.toString(Charsets.UTF_8.name()))
        } catch (e: Exception) {
            ShellResult(-1, e.message.orEmpty())
        }
    }
}
