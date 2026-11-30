package com.paperly.app.core.file

import android.content.Context
import com.paperly.app.core.di.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val DEVICE_RECENT_DIR = "device-recent"

/** The two kinds kept for "Continue from device". [key] and [ext] are fixed file names. */
enum class RecentKind(val key: String, val ext: String) { PDF("pdf", "pdf"), EPUB("epub", "epub") }

/** The last PDF / EPUB read straight from the phone (not in the Library). [page] is 0-based, PDF only. */
data class DeviceRecent(
    val kind: RecentKind,
    val title: String,
    val checksum: String,
    val openedAt: Long,
    val page: Int?,
    val file: File,
)

private class Link(val kind: RecentKind, val inPlace: Boolean)

/**
 * Keeps the last PDF and the last EPUB opened from outside the Library (Open-With) as the current file, one copy each
 * in app-private storage, so "Continue from device" survives the app being closed. Files replaced by a newer one move
 * to [history]. The original file is never touched here.
 * A quick-view session is tied to its entry by its token; only the newest session of a kind may change the entry.
 */
@Singleton
class DeviceRecentStore @Inject constructor(
    @ApplicationContext context: Context,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val dir = File(context.filesDir, DEVICE_RECENT_DIR)
    private val state = RecentKind.entries.associateWith { MutableStateFlow(readRecent(dir, it)) }
    private val links = ConcurrentHashMap<String, Link>()
    private val owner = ConcurrentHashMap<RecentKind, String>()
    private val hidden = ConcurrentHashMap.newKeySet<String>()
    private val lock = Any()

    /** The older files (see [DeviceRecentHistory]). */
    val history = DeviceRecentHistory(dir, state)

    fun observe(kind: RecentKind): StateFlow<DeviceRecent?> = state.getValue(kind)

    /** A fresh Open-With file: [source] (the session's cache copy) replaces the kept one. Best-effort, blocking. */
    fun record(kind: RecentKind, token: String, source: File, title: String, checksum: String) {
        synchronized(lock) {
            val flow = state.getValue(kind)
            // the file being replaced is kept first; if that fails it simply stays the current one
            val replaced = flow.value?.takeIf { it.checksum != checksum }
            if (replaced != null && !history.keep(replaced)) return
            if (copyAtomic(source, dir, kind)) {
                val samePage = flow.value?.takeIf { it.checksum == checksum }?.page
                val now = System.currentTimeMillis()
                flow.publish(dir, DeviceRecent(kind, title, checksum, now, samePage, recentFile(dir, kind)))
                links[token] = Link(kind, inPlace = false)
                owner[kind] = token
                history.forget(kind, checksum) // now the current file, not an older one
            } else if (replaced != null) {
                history.forget(kind, replaced.checksum)
            }
        }
    }

    /** An older file becomes the current one again; the current one goes to the history. False when it is gone. */
    fun promote(kind: RecentKind, checksum: String): Boolean = synchronized(lock) {
        val entry = history.take(kind, checksum)
        if (entry == null) {
            history.forget(kind, checksum) // gone: off the list
            return@synchronized false
        }
        val flow = state.getValue(kind)
        val replaced = flow.value?.takeIf { it.checksum != checksum }
        if (replaced != null && !history.keep(replaced)) return@synchronized false
        if (!copyAtomic(entry.file, dir, kind)) {
            replaced?.let { history.forget(kind, it.checksum) }
            return@synchronized false
        }
        owner.remove(kind) // an older session of this kind must not write its page into the new entry
        flow.publish(dir, entry.copy(openedAt = System.currentTimeMillis(), file = recentFile(dir, kind)))
        history.forget(kind, checksum)
        true
    }

    /** A session opened from the kept copy itself: later writes go straight into that copy. */
    fun adopt(token: String, kind: RecentKind, checksum: String) {
        synchronized(lock) {
            links[token] = Link(kind, inPlace = true)
            owner[kind] = token
            val flow = state.getValue(kind)
            flow.value?.let { flow.publish(dir, it.copy(checksum = checksum, openedAt = System.currentTimeMillis())) }
        }
    }

    /** Where the PDF was left (0-based); null when unknown or this session no longer owns the entry. */
    fun page(token: String): Int? {
        val kind = links[token]?.kind ?: return null
        return state.getValue(kind).value?.takeIf { owner[kind] == token }?.page
    }

    fun savePage(token: String, page: Int) {
        val kind = links[token]?.kind?.takeIf { it == RecentKind.PDF } ?: return
        scope.launch(Dispatchers.IO) {
            synchronized(lock) {
                val flow = state.getValue(kind)
                val current = flow.value
                if (current != null && owner[kind] == token && current.page != page) {
                    flow.publish(dir, current.copy(page = page, openedAt = System.currentTimeMillis()))
                }
            }
        }
    }

    /** The original changed (our marks went in): keep the entry in step. [written] is the finished file. */
    suspend fun onWritten(token: String, checksum: String, written: File) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            val link = links[token] ?: return@synchronized
            val flow = state.getValue(link.kind)
            val current = flow.value
            if (current != null && owner[link.kind] == token) {
                val kept = link.inPlace || copyAtomic(written, dir, link.kind)
                if (kept) flow.publish(dir, current.copy(checksum = checksum))
            }
        }
    }

    /** The file now lives in the Library: hide the card at once, delete the kept copy when the session ends. */
    fun hide(token: String) {
        synchronized(lock) {
            val kind = links[token]?.kind
            if (kind != null && owner[kind] == token) {
                hidden.add(token)
                state.getValue(kind).value = null
            }
        }
    }

    /** The session is over (its cache copy is gone). */
    fun unlink(token: String) {
        synchronized(lock) {
            val link = links.remove(token)
            if (link != null && hidden.remove(token) && owner[link.kind] == token) {
                deleteRecent(dir, link.kind)
                owner.remove(link.kind)
            }
        }
    }

    /** Forgets the kept file of [kind] (it is in the Library, or it is gone). */
    fun drop(kind: RecentKind) {
        synchronized(lock) {
            deleteRecent(dir, kind)
            owner.remove(kind)
            state.getValue(kind).value = null
        }
    }
}
