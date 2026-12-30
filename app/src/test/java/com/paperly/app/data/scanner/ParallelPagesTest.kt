package com.paperly.app.data.scanner

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

private const val MB = 1024L * 1024L

class ParallelPagesTest {
    @Test
    fun workersFollowHeapAndCores() {
        assertEquals(1, pageWorkers(3508, 128 * MB, 8))
        assertEquals(1, pageWorkers(4677, 256 * MB, 8))
        assertEquals(2, pageWorkers(4677, 512 * MB, 8))
        assertEquals(3, pageWorkers(3508, 512 * MB, 8))
        assertEquals(1, pageWorkers(3508, 512 * MB, 2))
    }

    @Test
    fun resultsArriveInOrder() {
        val seen = mutableListOf<Int>()
        inOrder(
            20,
            3,
            { index ->
                Thread.sleep((index % 3).toLong())
                index
            },
        ) { _, value, _ -> seen.add(value) }
        assertEquals((0 until 20).toList(), seen)
    }

    @Test
    fun failureKeepsItsType() {
        assertThrows(IOException::class.java) {
            inOrder(4, 2, { if (it == 2) throw IOException("bad page") else it }) { _, _, _ -> }
        }
    }
}
