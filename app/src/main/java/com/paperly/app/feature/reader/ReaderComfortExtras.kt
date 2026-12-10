package com.paperly.app.feature.reader

import android.widget.Toast
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.paperly.app.R
import com.paperly.app.domain.reader.ReaderComfort
import java.time.LocalTime
import kotlinx.coroutines.delay

private const val MINUTE_MS = 60_000L
private const val EYE_BREAK_MINUTES = 20L
private const val EYE_BREAK_MS = EYE_BREAK_MINUTES * MINUTE_MS
private const val FIRST_ON_LEVEL = 0.3f // strength used when the schedule is switched on with the filter at 0

/** Evening schedule for the blue-light filter: a switch, and the From / Until hours while it is on. */
@Composable
internal fun ColumnScope.BlueLightScheduleRows(comfort: ReaderComfort, onChange: (ReaderComfort) -> Unit) {
    SwitchRow(R.string.reader_blue_light_auto, comfort.blueLightAuto) { on ->
        val level = if (on && comfort.blueLight <= 0f) FIRST_ON_LEVEL else comfort.blueLight
        onChange(comfort.copy(blueLightAuto = on, blueLight = level))
    }
    if (comfort.blueLightAuto) {
        StepperRow(R.string.reader_blue_light_from, hourText(comfort.blueFromHour)) {
            onChange(comfort.stepFrom(it))
        }
        StepperRow(R.string.reader_blue_light_until, hourText(comfort.blueUntilHour)) {
            onChange(comfort.stepUntil(it))
        }
    }
}

/** Eye-break reminder (every reader) and the EPUB page-turn switches ([showPaging]). */
@Composable
internal fun ColumnScope.ReadingHabitRows(
    comfort: ReaderComfort,
    onChange: (ReaderComfort) -> Unit,
    showPaging: Boolean,
) {
    SwitchRow(R.string.reader_eye_break, comfort.eyeBreak) { onChange(comfort.copy(eyeBreak = it)) }
    if (showPaging) {
        SwitchRow(R.string.reader_edge_tap, comfort.edgeTapTurn) { onChange(comfort.copy(edgeTapTurn = it)) }
        SwitchRow(R.string.reader_volume_keys, comfort.volumeKeyTurn) { onChange(comfort.copy(volumeKeyTurn = it)) }
    }
}

private fun hourText(hour: Int): String = "%02d:00".format(hour)

/** The clock hour (0..23), refreshed every minute while [active]; only the schedule needs it. */
@Composable
internal fun rememberCurrentHour(active: Boolean): Int {
    var hour by remember { mutableStateOf(LocalTime.now().hour) }
    LaunchedEffect(active) {
        while (active) {
            hour = LocalTime.now().hour
            delay(MINUTE_MS)
        }
    }
    return hour
}

/**
 * Every 20 minutes of reading with the screen on, a short Toast asks for a look at something far away. The count
 * restarts when the app goes to the background; nothing is saved and nothing else changes.
 */
@Composable
internal fun EyeBreakEffect(enabled: Boolean) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(enabled, lifecycle) {
        if (!enabled) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(EYE_BREAK_MS)
                Toast.makeText(context, R.string.reader_eye_break_message, Toast.LENGTH_LONG).show()
            }
        }
    }
}
