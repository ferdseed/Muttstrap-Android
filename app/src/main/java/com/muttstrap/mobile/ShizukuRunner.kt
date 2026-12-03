package com.muttstrap.mobile

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import rikka.shizuku.Shizuku
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Small wrapper around Shizuku's UserService API.
 *
 * No root process is started by the app itself. Shizuku owns the privileged
 * process and this class only asks it to run a shell script.
 */
object ShizukuRunner {
    const val REQUEST_PERMISSION = 4201
    private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    private const val BIND_TIMEOUT_MS = 20_000L

    data class Status(
        val managerInstalled: Boolean,
        val binderRunning: Boolean,
        val preV11: Boolean,
        val permissionGranted: Boolean,
        val uid: Int,
    ) {
        val ready: Boolean get() = binderRunning && !preV11 && permissionGranted

        fun describe(): String = when {
            !managerInstalled && !binderRunning -> "Shizuku is not installed."
            !binderRunning -> "Shizuku is installed but not running. Start Shizuku, then tap Check again."
            preV11 -> "This Shizuku version is too old. Install Shizuku 13 or newer."
            !permissionGranted -> "Shizuku is running. Grant Muttstrap access to continue."
            uid == 0 -> "Ready via Shizuku root (uid 0)."
            uid == 2000 -> "Ready via Shizuku ADB shell (uid 2000)."
            uid > 0 -> "Ready via Shizuku (uid $uid)."
            else -> "Shizuku is ready."
        }
    }

    data class Result(val exitCode: Int, val output: String = "")

    fun status(context: Context): Status {
        val installed = try {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }

        val running = try {
            Shizuku.pingBinder()
        } catch (_: Exception) {
            false
        }
        if (!running) return Status(installed, false, false, false, -1)

        val preV11 = try {
            Shizuku.isPreV11()
        } catch (_: Exception) {
            true
        }
        val permission = if (preV11) {
            false
        } else {
            try {
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            } catch (_: Exception) {
                false
            }
        }
        val uid = try {
            Shizuku.getUid()
        } catch (_: Exception) {
            -1
        }
        return Status(installed, true, preV11, permission, uid)
    }

    fun requestPermission(): Boolean {
        val status = statusOrNull() ?: return false
        if (!status.binderRunning || status.preV11) return false
        return try {
            Shizuku.requestPermission(REQUEST_PERMISSION)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun removePermissionListener(listener: Shizuku.OnRequestPermissionResultListener) {
        try {
            Shizuku.removeRequestPermissionResultListener(listener)
        } catch (_: Exception) {
        }
    }

    /**
     * Runs [script] with Shizuku's shell identity.
     *
     * Prefers Shizuku's hidden `newProcess`, the same one-shot path used by
     * other Android flag tools. Falls back to a bound UserService if that
     * reflection is unavailable on the installed Shizuku version.
     *
     * Must not be called on the main thread: Shizuku delivers the service
     * connection on the main looper, so blocking the main thread here would
     * deadlock until the timeout.
     */
    fun run(context: Context, script: String, timeoutMs: Long = 60_000L): Result {
        check(Looper.myLooper() != Looper.getMainLooper()) {
            "ShizukuRunner.run must be called from a background thread"
        }
        val status = status(context)
        if (!status.ready) return Result(-1, status.describe())

        runViaNewProcess(script)?.let { return it }
        return runViaUserService(context, script, timeoutMs)
    }

    private fun runViaNewProcess(script: String): Result? {
        return try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java,
            )
            method.isAccessible = true
            val process = method.invoke(null, arrayOf("sh", "-c", script), null, null) as Process
            val output = process.inputStream.bufferedReader().readText()
            val error = process.errorStream.bufferedReader().readText()
            val code = process.waitFor()
            Result(code, (output + error).trim())
        } catch (_: Throwable) {
            null
        }
    }

    private fun runViaUserService(context: Context, script: String, timeoutMs: Long): Result {
        val app = context.applicationContext
        val args = Shizuku.UserServiceArgs(
            ComponentName(app.packageName, ShizukuStarter::class.java.name),
        )
            .daemon(false)
            .processNameSuffix("muttstrap")
            .debuggable(false)
            .version(1)

        val binder = AtomicReference<IBinder?>()
        val bindError = AtomicReference<String?>()
        val connected = CountDownLatch(1)
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, service: IBinder) {
                binder.set(service)
                connected.countDown()
            }

            override fun onServiceDisconnected(name: ComponentName) {
                connected.countDown()
            }
        }

        val main = Handler(Looper.getMainLooper())
        try {
            main.post {
                try {
                    Shizuku.bindUserService(args, connection)
                } catch (e: Throwable) {
                    bindError.set(e.message ?: e.javaClass.simpleName)
                    connected.countDown()
                }
            }

            if (!connected.await(timeoutMs.coerceAtMost(BIND_TIMEOUT_MS), TimeUnit.MILLISECONDS)) {
                return Result(-1, "Timed out waiting for the Shizuku service.")
            }
            val service = binder.get()
                ?: return Result(-1, bindError.get() ?: "Shizuku service did not connect.")

            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(ShizukuStarter.DESCRIPTOR)
                data.writeString(script)
                service.transact(ShizukuStarter.START, data, reply, 0)
                reply.readException()
                Result(reply.readInt(), reply.readString().orEmpty())
            } catch (e: Exception) {
                Result(-1, e.message.orEmpty())
            } finally {
                data.recycle()
                reply.recycle()
            }
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            return Result(-1, "Interrupted while waiting for Shizuku.")
        } catch (e: Exception) {
            return Result(-1, e.message.orEmpty())
        } finally {
            main.post {
                try {
                    Shizuku.unbindUserService(args, connection, true)
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun statusOrNull(): Status? = try {
        val running = Shizuku.pingBinder()
        if (!running) null else Status(
            managerInstalled = true,
            binderRunning = true,
            preV11 = Shizuku.isPreV11(),
            permissionGranted = Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED,
            uid = Shizuku.getUid(),
        )
    } catch (_: Exception) {
        null
    }
}
