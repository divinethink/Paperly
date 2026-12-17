package com.paperly.app.core.crash

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build

private const val MAX_EXITS = 5

/**
 * Copies a short technical report: the last crash lines plus why Android says the app's recent runs ended (this also
 * covers native, memory and "not responding" closes). Nothing is sent anywhere; no titles, paths or book text.
 */
fun copyCrashReport(context: Context) {
    val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
    val manager = context.getSystemService(ActivityManager::class.java)
    val exits = manager.getHistoricalProcessExitReasons(context.packageName, 0, MAX_EXITS)
    val report = buildString {
        appendLine("Paperly $version, Android ${Build.VERSION.RELEASE}, ${Build.MODEL}")
        appendLine("Recent exits:")
        exits.forEach { appendLine(exitLine(it)) }
        appendLine("Last crash:")
        append(CrashMarker.forApp(context.noBackupFilesDir).lastTrace() ?: "none recorded")
    }
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard.setPrimaryClip(ClipData.newPlainText(null, report))
}

private fun exitLine(exit: ApplicationExitInfo): String =
    "time=${exit.timestamp} reason=${reasonName(exit.reason)} status=${exit.status} " +
        "importance=${exit.importance} pssKb=${exit.pss} rssKb=${exit.rss}"

private fun reasonName(reason: Int): String = when (reason) {
    ApplicationExitInfo.REASON_CRASH -> "CRASH"
    ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
    ApplicationExitInfo.REASON_ANR -> "ANR"
    ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
    ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
    ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
    ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
    else -> "OTHER($reason)"
}
