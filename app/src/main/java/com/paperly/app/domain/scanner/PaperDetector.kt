package com.paperly.app.domain.scanner

/**
 * Suggests where the paper is in a photo, as the starting crop frame: the largest bright area on a darker background.
 * Pure pixel maths on a small ARGB copy. null = not sure (the frame then stays on the whole picture).
 */
object PaperDetector {
    private const val LEVELS = 256
    private const val NEIGHBOURS = 4
    private const val MIN_AREA = 0.2f
    private const val MAX_AREA = 0.97f
    private const val MIN_FILL = 0.85f
    private const val MAX_FILL = 1.15f

    fun detect(px: IntArray, w: Int, h: Int): ScanQuad? {
        require(w > 0 && h > 0 && px.size == w * h) { "size mismatch" }
        val luma = IntArray(px.size) { PixelFilters.luma(px[it]) }
        val limit = threshold(luma)
        val area = largestArea(BooleanArray(px.size) { luma[it] > limit }, w)
        if (area.isEmpty()) return null
        val quad = corners(area, w, h)
        val size = quad.area()
        val fill = filled(area, w, h) / (size * px.size)
        val sure = size in MIN_AREA..MAX_AREA && fill in MIN_FILL..MAX_FILL
        return quad.takeIf { sure && it.isValid() }
    }

    /** Otsu: the grey level that best separates the dark and the bright pixels. */
    private fun threshold(luma: IntArray): Int {
        val histogram = IntArray(LEVELS)
        luma.forEach { histogram[it]++ }
        val total = luma.sumOf { it.toLong() }
        var count = 0
        var sum = 0L
        var best = 0.0
        var limit = 0
        for (level in 0 until LEVELS) {
            count += histogram[level]
            sum += level.toLong() * histogram[level]
            val rest = luma.size - count
            if (count == 0 || rest == 0) continue
            val gap = sum.toDouble() / count - (total - sum).toDouble() / rest
            val score = gap * gap * count * rest
            if (score > best) {
                best = score
                limit = level
            }
        }
        return limit
    }

    /** Pixel positions of the largest connected bright area. */
    private fun largestArea(bright: BooleanArray, w: Int): IntArray {
        var largest = IntArray(0)
        val queue = IntArray(bright.size)
        for (start in bright.indices) {
            if (!bright[start]) continue
            val count = flood(bright, w, start, queue)
            if (count > largest.size) largest = queue.copyOf(count)
        }
        return largest
    }

    /** Collects the area around [start] into [queue], clearing it in [bright]; returns its pixel count. */
    private fun flood(bright: BooleanArray, w: Int, start: Int, queue: IntArray): Int {
        var head = 0
        var tail = 0
        queue[tail++] = start
        bright[start] = false
        while (head < tail) {
            val at = queue[head++]
            for (side in 0 until NEIGHBOURS) {
                val next = neighbour(at, side, w, bright.size)
                if (next >= 0 && bright[next]) {
                    bright[next] = false
                    queue[tail++] = next
                }
            }
        }
        return tail
    }

    private fun neighbour(at: Int, side: Int, w: Int, size: Int): Int = when (side) {
        0 -> if (at % w > 0) at - 1 else -1
        1 -> if (at % w < w - 1) at + 1 else -1
        2 -> at - w
        else -> if (at + w < size) at + w else -1
    }

    /** The outermost pixel corner in each diagonal direction. */
    private fun corners(area: IntArray, w: Int, h: Int): ScanQuad {
        val xs = IntArray(area.size) { area[it] % w }
        val ys = IntArray(area.size) { area[it] / w }
        val all = area.indices
        val tl = all.minBy { xs[it] + ys[it] }
        val tr = all.maxBy { xs[it] - ys[it] }
        val br = all.maxBy { xs[it] + ys[it] }
        val bl = all.minBy { xs[it] - ys[it] }
        fun point(i: Int, dx: Int, dy: Int) = ScanPoint((xs[i] + dx).toFloat() / w, (ys[i] + dy).toFloat() / h)
        return ScanQuad(point(tl, 0, 0), point(tr, 1, 0), point(br, 1, 1), point(bl, 0, 1))
    }

    /** Pixels between the first and last bright pixel of every row, so text and pictures on the paper count. */
    private fun filled(area: IntArray, w: Int, h: Int): Int {
        val first = IntArray(h) { w }
        val last = IntArray(h) { -1 }
        area.forEach {
            val x = it % w
            val y = it / w
            first[y] = minOf(first[y], x)
            last[y] = maxOf(last[y], x)
        }
        return (0 until h).sumOf { maxOf(0, last[it] - first[it] + 1) }
    }
}
