package com.paperly.app.feature.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.positions

/**
 * "14 / 220" for the bottom bar, counted in Readium positions (about 1 KB of text each): the total does not change
 * with the text size. Null until the book has been counted, or when it cannot be.
 */
@Composable
internal fun rememberPageNumber(publication: Publication?, locator: Locator?): String? {
    val total by produceState(0, publication) { value = publication?.positions()?.size ?: 0 }
    val locations = locator?.locations ?: return null
    return pageNumber(locations.position, total, locations.totalProgression)
}

/** The book's end ([totalProgression] 1.0, see [withBookEnd]) reads as the last page. */
internal fun pageNumber(position: Int?, total: Int, totalProgression: Double?): String? {
    if (position == null || total <= 0) return null
    val page = if ((totalProgression ?: 0.0) >= 1.0) total else position.coerceIn(1, total)
    return "$page / $total"
}
