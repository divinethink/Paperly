package com.paperly.app.feature.library

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.paperly.app.R
import com.paperly.app.core.ui.icons.ArticleGlyph
import com.paperly.app.core.ui.icons.FolderGlyph
import com.paperly.app.data.phone.PhoneDir
import com.paperly.app.data.phone.PhoneFile
import java.text.DateFormat
import java.util.Date

@Composable
internal fun FileList(
    listing: PhoneFiles.Ready,
    ui: PhoneUi,
    onEnter: (PhoneDir) -> Unit,
    onUp: () -> Boolean,
    onOpen: (PhoneFile) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize()) {
        if (ui.path.isNotEmpty()) {
            item(key = "up") { UpRow(ui.path.joinToString(" / ") { it.name }) { onUp() } }
        }
        items(listing.dirs, key = { "d:" + it.docId }) { dir ->
            DirRow(dir) { onEnter(dir) }
            Divider()
        }
        item {
            Text(
                stringResource(R.string.phone_sort_hint),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        items(listing.files, key = { it.uri }) { file ->
            FileRow(file, ui.opening, onOpen)
            Divider()
        }
    }
}

@Composable
private fun Divider() {
    Box(
        Modifier.fillMaxWidth().padding(start = 72.dp, end = 16.dp).height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    )
}

@Composable
private fun UpRow(path: String, onUp: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onUp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.phone_up_folder))
        Text(path, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DirRow(dir: PhoneDir, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(FolderGlyph, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Text(dir.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun FileRow(file: PhoneFile, opening: Boolean, onOpen: (PhoneFile) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(enabled = !opening) { onOpen(file) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FileBadge()
        Column(Modifier.weight(1f)) {
            Text(
                file.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                fileDetail(file),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FileBadge() {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(ArticleGlyph, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

@Composable
private fun fileDetail(file: PhoneFile): String {
    val size = Formatter.formatShortFileSize(LocalContext.current, file.size)
    if (file.modified <= 0L) return size
    return size + " · " + DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(file.modified))
}
