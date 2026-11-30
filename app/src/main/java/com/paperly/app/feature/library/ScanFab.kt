package com.paperly.app.feature.library

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.paperly.app.R
import com.paperly.app.core.ui.icons.CameraGlyph

/** Space the Scanned lists keep free at the bottom so the Scan button never covers the last document. */
internal val ScanFabClearance = 88.dp

/** The Scanned tab's one big action: opens the camera (the same place "Scan here" goes to). */
@Composable
internal fun ScanFab(onScan: () -> Unit, modifier: Modifier = Modifier) {
    ExtendedFloatingActionButton(
        onClick = onScan,
        icon = { Icon(CameraGlyph, contentDescription = null) },
        text = { Text(stringResource(R.string.scan_cta), style = MaterialTheme.typography.titleMedium) },
        modifier = modifier.padding(16.dp),
    )
}
