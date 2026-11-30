package com.paperly.app.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperly.app.R
import com.paperly.app.core.file.DeviceRecent
import kotlinx.coroutines.flow.StateFlow

/** What a tap does in "Continue from device": open the current file, open an older one, or remove an older one. */
internal class DeviceContinueActions(
    val onOpen: () -> Unit,
    val onOpenOlder: (String) -> Unit,
    val onForget: (String) -> Unit,
)

/** Wires [DeviceContinueSection] to the Library view model; [onOpenReader] gets the Reader id of the opened file. */
@Composable
internal fun DeviceContinueFor(viewModel: LibraryViewModel, query: String, onOpenReader: (String) -> Unit) {
    val actions = DeviceContinueActions(
        onOpen = { viewModel.openDeviceRecent(onOpenReader) },
        onOpenOlder = { viewModel.openDeviceRecent(onOpenReader, it) },
        onForget = viewModel::forgetDeviceRecent,
    )
    DeviceContinueSection(viewModel.deviceRecent, viewModel.deviceHistory, query, actions)
}

/**
 * "Continue from device": the last PDF/EPUB read straight from the phone as a card, and the files read before it as
 * a short list below; separate from the Library's card.
 */
@Composable
internal fun DeviceContinueSection(
    source: StateFlow<DeviceRecent?>,
    history: StateFlow<List<DeviceRecent>>,
    query: String,
    actions: DeviceContinueActions,
) {
    val recent by source.collectAsStateWithLifecycle()
    val older by history.collectAsStateWithLifecycle()
    if (query.isNotBlank()) return
    recent?.let { CurrentCard(it, actions.onOpen) }
    if (older.isNotEmpty()) OlderList(older, actions)
}

@Composable
private fun CurrentCard(current: DeviceRecent, onOpen: () -> Unit) {
    Surface(
        onClick = onOpen,
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(
            Modifier.padding(start = 20.dp, top = 16.dp, bottom = 16.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.device_continue_label).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    current.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
                current.page?.let { page ->
                    Text(
                        stringResource(R.string.device_continue_page, page + 1),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            PlayCircle()
        }
    }
}

@Composable
private fun PlayCircle() {
    Box(
        Modifier.padding(start = 12.dp).size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
    }
}

@Composable
private fun OlderList(items: List<DeviceRecent>, actions: DeviceContinueActions) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { open = !open },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.device_history_label) + " (" + items.size + ")",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Icon(
                if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (open) items.forEach { item -> key(item.checksum) { OlderRow(item, actions) } }
    }
}

@Composable
private fun OlderRow(item: DeviceRecent, actions: DeviceContinueActions) {
    Surface(
        onClick = { actions.onOpenOlder(item.checksum) },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
    ) {
        Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                item.page?.let { page ->
                    Text(
                        stringResource(R.string.device_continue_page, page + 1),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = { actions.onForget(item.checksum) }) {
                Icon(Icons.Filled.Close, stringResource(R.string.device_history_remove))
            }
        }
    }
}
