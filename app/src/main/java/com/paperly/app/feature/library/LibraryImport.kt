package com.paperly.app.feature.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.paperly.app.R
import com.paperly.app.core.ui.icons.ArticleGlyph
import com.paperly.app.core.ui.icons.CameraGlyph
import com.paperly.app.domain.document.LibraryType
import com.paperly.app.feature.common.EmptyIcon
import com.paperly.app.feature.common.EmptyState

/** What a Library tab can bring in: a PDF, an EPUB, or a Word file that is converted to EPUB. */
internal enum class ImportKind(val mimeTypes: Array<String>) {
    PDF(arrayOf("application/pdf")),
    EPUB(arrayOf("application/epub+zip")),
    WORD(arrayOf(DOCX_MIME)),

    /** Not an import: opens the "Open from phone" folder list (no file picker). */
    PHONE(emptyArray()),
}

/**
 * One system file picker for the tab; a Word file goes to the converter, anything else to the normal import.
 * [ImportKind.PHONE] opens the "Open from phone" dialog (shown from here); [onOpenReader] gets the opened file's id.
 */
@Composable
internal fun rememberImportStarter(
    viewModel: LibraryViewModel,
    onOpenReader: (String) -> Unit,
): (ImportKind) -> Unit {
    val context = LocalContext.current
    var phoneOpen by remember { mutableStateOf(false) }
    val phoneKind = viewModel.type.phoneKind()
    if (phoneOpen && phoneKind != null) PhoneFolderDialog(phoneKind, onOpenReader) { phoneOpen = false }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        when {
            uri == null -> Unit
            isDocx(context, uri) -> enqueueDocxConversion(context, uri) // Word file -> background EPUB conversion
            else -> viewModel.importDocument(uri.toString())
        }
    }
    return { kind -> if (kind == ImportKind.PHONE) phoneOpen = true else picker.launch(kind.mimeTypes) }
}

@StringRes
internal fun LibraryType.emptyRes(): Int = when (this) {
    LibraryType.SCAN -> R.string.library_empty_scan
    LibraryType.PDF -> R.string.library_empty_pdf
    LibraryType.EPUB -> R.string.library_empty_epub
}

private val PDF_ITEMS = listOf(R.string.import_pdf to ImportKind.PDF, R.string.phone_open_title to ImportKind.PHONE)
private val EPUB_ITEMS = listOf(
    R.string.import_epub to ImportKind.EPUB,
    R.string.import_doc_to_epub to ImportKind.WORD,
    R.string.phone_open_title to ImportKind.PHONE,
)

/**
 * Header action. Scanned: none (nothing is imported there). PDF: the import icon opens a menu, "Import PDF" and
 * "Open from phone". EPUB: the same icon, with "Import EPUB", "Doc to EPUB" and "Open from phone".
 */
@Composable
internal fun ImportAction(type: LibraryType, enabled: Boolean, onImport: (ImportKind) -> Unit) {
    when (type) {
        LibraryType.SCAN -> Unit
        LibraryType.PDF -> ImportMenu(PDF_ITEMS, enabled, onImport)
        LibraryType.EPUB -> ImportMenu(EPUB_ITEMS, enabled, onImport)
    }
}

@Composable
private fun ImportMenu(items: List<Pair<Int, ImportKind>>, enabled: Boolean, onImport: (ImportKind) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        ImportIcon(enabled) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            items.forEach { (label, kind) ->
                DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    onClick = {
                        open = false
                        onImport(kind)
                    },
                )
            }
        }
    }
}

@Composable
private fun ImportIcon(enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled) {
        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.library_add_file), style = MaterialTheme.typography.titleSmall)
    }
}

/** Empty tab: the message and the way in (Scan / Import PDF / the two EPUB buttons side by side). */
@Composable
internal fun EmptyWithActions(
    message: String,
    type: LibraryType,
    onImport: (ImportKind) -> Unit,
    onScan: () -> Unit,
) {
    when (type) {
        LibraryType.SCAN -> EmptyState(message, stringResource(R.string.scan_cta), CameraGlyph, onScan)
        LibraryType.PDF -> EmptyState(message, stringResource(R.string.import_pdf), ArticleGlyph) {
            onImport(ImportKind.PDF)
        }
        LibraryType.EPUB -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                EmptyIcon(ArticleGlyph)
                Text(message, style = MaterialTheme.typography.bodyLarge)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { onImport(ImportKind.EPUB) }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.import_epub), maxLines = 1)
                    }
                    FilledTonalButton(onClick = { onImport(ImportKind.WORD) }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.import_doc_to_epub), maxLines = 1)
                    }
                }
            }
        }
    }
}
