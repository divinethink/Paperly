package com.paperly.app.feature.reader

import com.paperly.app.domain.reader.MatchRect
import com.paperly.app.domain.reader.ReaderEngine
import com.paperly.app.domain.reader.TextReadability
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One match: its page and, when the page size is known, where on the page it sits. */
data class SearchHit(val page: Int, val rect: MatchRect?)

/** [id] changes on every jump so the UI scrolls again even when the target page is unchanged. */
data class SearchJump(val page: Int, val id: Int, val rect: MatchRect? = null)

data class SearchUiState(
    val available: Boolean = false, // text layer exists AND is readable (P2-E heuristic)
    val partialMatch: Boolean = false, // Unicode Bengali: extraction can be lossy
    val probed: Boolean = false, // the first pages have been sampled
    val open: Boolean = false,
    val query: String = "",
    val searching: Boolean = false,
    val failed: Boolean = false,
    val submitted: Boolean = false,
    val matches: List<SearchHit> = emptyList(),
    val rects: Map<Int, List<MatchRect>> = emptyMap(),
    val index: Int = 0,
    val jump: SearchJump? = null,
) {
    /** The match shown now (drawn stronger than the others). */
    val current: SearchHit? get() = matches.getOrNull(index)

    /** No readable non-Bengali text layer (scan, Bengali, broken font map): Reflow must read the page image (OCR). */
    val needsOcr: Boolean get() = probed && !(available && !partialMatch)
}

/** In-document search for one open [ReaderEngine]: every match counted on its own, in page order. */
class ReaderSearchController(
    private val scope: CoroutineScope,
    private val engine: () -> ReaderEngine?,
    private val pageCount: () -> Int,
    private val currentPage: () -> Int,
) {
    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()
    private var job: Job? = null

    /** Samples the first pages off the critical path; search is offered only for a readable text layer. */
    fun probe() {
        scope.launch {
            val pdf = engine() ?: return@launch
            val count = minOf(pageCount(), SAMPLE_PAGES)
            val sample = (0 until count).mapNotNull { pdf.pageText(it) }.joinToString("\n")
            val readable = TextReadability.isReadable(sample)
            val bengali = TextReadability.hasBengali(sample)
            _state.update { it.copy(available = readable, partialMatch = bengali, probed = true) }
        }
    }

    /** Plain text of one page for the Reflow view; null if unavailable. */
    suspend fun pageText(index: Int): String? = engine()?.pageText(index)

    fun toggle() {
        job?.cancel()
        _state.update {
            if (it.open) {
                SearchUiState(available = it.available, partialMatch = it.partialMatch, probed = it.probed)
            } else {
                it.copy(open = true)
            }
        }
    }

    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query, submitted = false, failed = false) }
    }

    fun submit() {
        val query = _state.value.query.trim()
        val pdf = engine()
        if (query.isEmpty() || pdf == null) return
        job?.cancel()
        _state.update {
            it.copy(
                searching = true,
                failed = false,
                submitted = false,
                matches = emptyList(),
                rects = emptyMap(),
                jump = null,
            )
        }
        job = scope.launch {
            val found = pdf.search(query) // engine maps failures to null; cancellation propagates
            val hits = found?.let(::hitsOf)
            _state.update { st ->
                if (hits == null) {
                    st.copy(searching = false, failed = true)
                } else {
                    val start = hits.indexOfFirst { it.page >= currentPage() }.takeIf { it >= 0 } ?: 0
                    st.copy(
                        searching = false,
                        submitted = true,
                        matches = hits,
                        rects = found.orEmpty(),
                        index = start,
                    ).jumpTo(start)
                }
            }
        }
    }

    fun next() = step(+1)

    fun previous() = step(-1)

    private fun step(delta: Int) {
        _state.update { st ->
            if (st.matches.isEmpty()) st else st.jumpTo(Math.floorMod(st.index + delta, st.matches.size))
        }
    }

    private fun SearchUiState.jumpTo(target: Int): SearchUiState {
        val hit = matches.getOrNull(target) ?: return this
        return copy(index = target, jump = SearchJump(hit.page, (jump?.id ?: 0) + 1, hit.rect))
    }

    /** Pages in order, each match top-to-bottom; a page without rectangles still counts once. */
    private fun hitsOf(found: Map<Int, List<MatchRect>>): List<SearchHit> =
        found.keys.sorted().flatMap { page ->
            val rects = found[page].orEmpty().sortedWith(compareBy({ it.top }, { it.left }))
            if (rects.isEmpty()) listOf(SearchHit(page, null)) else rects.map { SearchHit(page, it) }
        }

    private companion object {
        const val SAMPLE_PAGES = 5
    }
}
