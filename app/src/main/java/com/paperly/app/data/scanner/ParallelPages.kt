package com.paperly.app.data.scanner

import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit

private const val MAX_WORKERS = 3

// the filter's working arrays for a 4:3 page: about 10 bytes x 3/4 of the long side squared
private const val BYTES_PER_SQUARE_SIDE_X2 = 15L
private const val HEAP_SHARE_NUM = 3L // pages may use 3/4 of the app heap
private const val HEAP_SHARE_DEN = 4L

/** How many pages may be processed at once: limited by the app heap and by the phone's cores. */
internal fun pageWorkers(maxSide: Int, maxHeap: Long, cores: Int): Int {
    val perPage = maxSide.toLong() * maxSide * BYTES_PER_SQUARE_SIDE_X2 / 2
    val byHeap = maxHeap * HEAP_SHARE_NUM / HEAP_SHARE_DEN / perPage
    return minOf(byHeap, (cores / 2).toLong(), MAX_WORKERS.toLong()).toInt().coerceAtLeast(1)
}

/**
 * Runs [work] for 0 until [count] on [workers] threads and hands the results to [consume] in order, on the calling
 * thread. At most [workers] pages are in flight. A failure of [work] is thrown here as it was; no thread is left
 * running when this returns.
 */
internal fun <T> inOrder(count: Int, workers: Int, work: (Int) -> T, consume: (Int, T, settle: () -> Unit) -> Unit) {
    val pool = Executors.newFixedThreadPool(workers)
    try {
        val running = ArrayDeque<Future<T>>()
        var next = 0
        for (index in 0 until count) {
            while (next < count && running.size < workers) {
                val page = next++
                running.addLast(pool.submit<T> { work(page) })
            }
            // [settle] waits until the other pages in flight are finished (to retry one page with all the memory)
            consume(index, running.removeFirst().value()) { running.forEach { it.value() } }
        }
    } finally {
        pool.shutdownNow()
        pool.awaitTermination(Long.MAX_VALUE, TimeUnit.NANOSECONDS)
    }
}

private fun <T> Future<T>.value(): T = try {
    get()
} catch (e: ExecutionException) {
    throw e.cause ?: e
}
