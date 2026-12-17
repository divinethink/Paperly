package com.paperly.app.core.crash

import java.io.File
import java.io.IOException

data class CrashInfo(val timeMillis: Long, val exceptionClass: String)

/**
 * Best-effort "the app crashed last time" marker.
 * Stores only the time and the exception class name — never document content or messages.
 */
class CrashMarker(private val file: File) {
    /** Where the last crash happened; kept until the next crash, so it can be copied later. */
    private val trace = File(file.parentFile, "last_crash.trace")

    fun record(timeMillis: Long, throwable: Throwable) {
        try {
            file.writeText("$timeMillis\n${throwable.javaClass.name}")
            trace.writeText("time=$timeMillis\n${stackWithoutMessages(throwable)}")
        } catch (ignored: IOException) {
            // Best effort: a failed marker write must never mask the original crash.
        }
    }

    fun lastTrace(): String? = try {
        if (trace.exists()) trace.readText() else null
    } catch (ignored: IOException) {
        null
    }

    /** Returns the recorded crash (if any) and removes the marker, so the notice shows only once. */
    fun consume(): CrashInfo? {
        if (!file.exists()) return null
        val info = try {
            val lines = file.readLines()
            val time = lines.getOrNull(0)?.toLongOrNull()
            val name = lines.getOrNull(1)
            if (time != null && !name.isNullOrBlank()) CrashInfo(time, name) else null
        } catch (ignored: IOException) {
            null
        }
        file.delete()
        return info
    }

    companion object {
        fun forApp(dir: File) = CrashMarker(File(dir, "last_crash.marker"))
    }
}

private const val MAX_CAUSES = 4
private const val MAX_FRAMES = 40

/** Exception class names and code lines only: messages can carry file names or book text, so they are left out. */
internal fun stackWithoutMessages(throwable: Throwable): String =
    generateSequence(throwable) { it.cause }.take(MAX_CAUSES).joinToString("\ncaused by ") { cause ->
        val frames = cause.stackTrace.take(MAX_FRAMES).joinToString("") { "\n  at $it" }
        cause.javaClass.name + frames
    }

object CrashRecovery {
    /** Records the crash, then always hands over to the previous handler so Crashlytics reporting stays intact. */
    fun install(marker: CrashMarker) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            marker.record(System.currentTimeMillis(), throwable)
            previous?.uncaughtException(thread, throwable)
        }
    }
}
