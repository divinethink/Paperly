package com.paperly.app.feature.common

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.paperly.app.R

private const val PLACEHOLDER_ROWS = 6
private const val SKELETON_ALPHA_LOW = 0.45f
private const val SKELETON_ALPHA_HIGH = 0.95f
private const val SKELETON_PULSE_MS = 900
private const val SKELETON_TITLE_WIDTH = 0.6f
private const val SKELETON_META_WIDTH = 0.35f
private const val EMPTY_ICON_ALPHA = 0.5f

/**
 * Skeleton rows (a thumbnail block and two text lines, softly pulsing) shown until the first data arrives;
 * never mistaken for "empty". Same row shape as a document row, so the list does not jump when data lands.
 */
@Composable
fun LoadingPlaceholder() {
    val description = stringResource(R.string.state_loading)
    val pulse by rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = SKELETON_ALPHA_LOW,
        targetValue = SKELETON_ALPHA_HIGH,
        animationSpec = infiniteRepeatable(tween(SKELETON_PULSE_MS), RepeatMode.Reverse),
        label = "skeletonAlpha",
    )
    Column(
        Modifier.fillMaxWidth().padding(16.dp).semantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        repeat(PLACEHOLDER_ROWS) { SkeletonRow(pulse) }
    }
}

@Composable
private fun SkeletonRow(alpha: Float) {
    val block = MaterialTheme.colorScheme.surfaceVariant
    Row(
        Modifier.fillMaxWidth().graphicsLayer { this.alpha = alpha },
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(width = 64.dp, height = 84.dp).background(block, RoundedCornerShape(8.dp)))
        Column(Modifier.weight(1f).padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.fillMaxWidth(SKELETON_TITLE_WIDTH).height(16.dp).background(block, RoundedCornerShape(8.dp)))
            Box(Modifier.fillMaxWidth(SKELETON_META_WIDTH).height(12.dp).background(block, RoundedCornerShape(8.dp)))
        }
    }
}

/** Inline load failure with a retry action (never a silent failure). */
@Composable
fun ErrorRetry(message: String, onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(message, color = MaterialTheme.colorScheme.error)
        TextButton(onClick = onRetry) { Text(stringResource(R.string.state_retry)) }
    }
}

/** Soft round badge with a line icon, shown above an empty-state message. */
@Composable
fun EmptyIcon(icon: ImageVector) {
    Box(
        Modifier.size(88.dp)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = EMPTY_ICON_ALPHA), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
    }
}

/** Centered message with an optional icon and call-to-action button. */
@Composable
fun EmptyState(
    message: String,
    actionLabel: String? = null,
    icon: ImageVector? = null,
    onAction: () -> Unit = {},
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (icon != null) EmptyIcon(icon)
            Text(message, style = MaterialTheme.typography.bodyLarge)
            if (actionLabel != null) Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}
