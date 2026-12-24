package com.rar.hearth.diag

import android.os.Process
import android.os.SystemClock
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Wires the app's existing logging into a [FileLog] that survives a reboot.
 *
 * Rather than route ~400 `Log.*` call sites through a new sink, this tails logcat
 * filtered to our own PID. An app may always read its own logs without
 * `READ_LOGS`, and doing it this way also captures what the call sites can't —
 * native and framework messages logged against this process, and the ART crash
 * dump — which is exactly the material a device-side fault leaves behind.
 *
 * Nothing here is on a hot path: one reader thread, one line at a time, appended
 * to a size-capped file.
 */
object DiagLog {

    /**
     * Priority floors for the two tags that would otherwise crowd everything else out.
     *
     * Measured on an Echo Show 5: the vendored SendSpin engine's per-frame and
     * time-sync lines are 66% of all log volume (~21 KB/min total), which would cycle
     * the whole file in about six minutes and defeat the point of writing to disk.
     * Raising just these two to I keeps their warnings and errors — the part that
     * matters when the audio path misbehaves — while dropping routine frame traffic.
     * The trailing `*:D` sets the floor for every other tag; without it, supplying any
     * filterspec would silently raise the default.
     */
    private val FILTERS = arrayOf("SendSpin:I", "WebSocketTransport:I", "*:D")

    /**
     * Start tailing this process's logcat into [log]. Idempotent — a second call is
     * ignored, so re-entering from a restarted Activity can't spawn a second pump.
     *
     * `-T 1` starts from the newest line instead of replaying the whole ring buffer,
     * which would otherwise re-copy pre-restart output into the file on every launch.
     */
    @Volatile private var pump: Thread? = null

    @Synchronized
    fun startLogcatPump(log: FileLog) {
        if (pump != null) return
        val pid = Process.myPid()
        pump = Thread({
            var delayMs = MIN_RESTART_MS
            while (true) {
                val startedAt = SystemClock.elapsedRealtime()
                val error = runCatching { pumpOnce(log, pid) }.exceptionOrNull()
                if (error != null) {
                    // No logcat binary, or the ROM refuses it. The file log still works for
                    // the crash handler and the banner; just note why it looks sparse.
                    log.append("!! logcat pump unavailable: ${error.javaClass.simpleName}: ${error.message}")
                    return@Thread
                }
                // logcat exits when logd restarts or drops a slow reader. Without a restart the
                // file silently stops recording for the rest of the process's life.
                delayMs = nextRestartDelayMs(delayMs, SystemClock.elapsedRealtime() - startedAt)
                log.append("!! logcat pump ended; restarting in ${delayMs / 1000}s")
                Thread.sleep(delayMs)
            }
        }, "hearth-logcat").apply {
            isDaemon = true
            // Below normal: diagnostics must never compete with audio or UI work.
            priority = Thread.MIN_PRIORITY
            start()
        }
    }

    /** Copy one logcat process's output into [log] until it exits. */
    private fun pumpOnce(log: FileLog, pid: Int) {
        val proc = ProcessBuilder(
            "logcat", "-v", "time", "-T", "1", "--pid=$pid", *FILTERS,
        )
            .redirectErrorStream(true)
            .start()
        try {
            BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    if (!isNoise(line)) log.append(line)
                }
            }
        } finally {
            proc.destroy()
        }
    }

    /**
     * The Echo graphics HAL stamps vsync slightly ahead of the clock, and Choreographer complains
     * each time: up to 64% of the retained log, none of it actionable. Matched on content rather
     * than filtered by tag, because the same tag's "Skipped N frames" is real evidence of jank.
     */
    internal fun isNoise(line: String): Boolean =
        line.contains("/Choreographer(") && line.contains("ms in the future!")

    /** Double the wait after a quick exit, up to a cap; start over once a run proved healthy. */
    internal fun nextRestartDelayMs(previousMs: Long, ranMs: Long): Long =
        if (ranMs >= HEALTHY_RUN_MS) MIN_RESTART_MS else minOf(previousMs * 2, MAX_RESTART_MS)

    private const val MIN_RESTART_MS = 5_000L
    private const val MAX_RESTART_MS = 300_000L
    private const val HEALTHY_RUN_MS = 60_000L

    /**
     * Record uncaught exceptions to [log] before the process dies, then hand off to
     * whatever handler was already installed so the crash still behaves normally.
     *
     * The logcat pump would usually catch the ART dump too, but not reliably: the
     * process can be gone before the pump thread is scheduled. Writing it here
     * synchronously on the crashing thread is what makes a crash-restart readable.
     */
    fun installCrashHandler(log: FileLog) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                log.append("!! FATAL on thread '${thread.name}'")
                log.append(stackTraceOf(error))
            }
            previous?.uncaughtException(thread, error)
        }
    }

    private fun stackTraceOf(error: Throwable): String {
        val sw = StringWriter()
        PrintWriter(sw).use { error.printStackTrace(it) }
        return sw.toString().trimEnd()
    }
}
