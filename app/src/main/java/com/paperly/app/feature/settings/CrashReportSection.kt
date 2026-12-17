package com.paperly.app.feature.settings

import android.widget.Toast
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.paperly.app.R
import com.paperly.app.core.crash.copyCrashReport

/** Settings > Privacy: copies the crash report so the reader can paste it to whoever fixes the app. */
@Composable
fun CrashReportSection() {
    val context = LocalContext.current
    val copied = stringResource(R.string.crash_report_copied)
    Text(stringResource(R.string.crash_report_title), style = MaterialTheme.typography.titleSmall)
    Text(
        stringResource(R.string.crash_report_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    TextButton(
        onClick = {
            copyCrashReport(context)
            Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
        },
    ) {
        Text(stringResource(R.string.crash_report_copy))
    }
}
