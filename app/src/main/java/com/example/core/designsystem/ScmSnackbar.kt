package com.example.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ScmTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

enum class ScmSnackbarTone {
    INFO,
    SUCCESS,
    WARNING,
    ERROR,
}

data class ScmSnackbarVisuals(
    override val message: String,
    val tone: ScmSnackbarTone = ScmSnackbarTone.INFO,
    override val actionLabel: String? = null,
    override val withDismissAction: Boolean = false,
    override val duration: SnackbarDuration = SnackbarDuration.Short,
) : SnackbarVisuals

@Stable
class ScmSnackbarController(
    val hostState: SnackbarHostState,
    private val scope: CoroutineScope,
) {
    fun show(
        message: String,
        tone: ScmSnackbarTone = ScmSnackbarTone.INFO,
        actionLabel: String? = null,
        duration: SnackbarDuration = SnackbarDuration.Short,
    ) {
        scope.launch {
            hostState.currentSnackbarData?.dismiss()
            hostState.showSnackbar(
                ScmSnackbarVisuals(
                    message = message,
                    tone = tone,
                    actionLabel = actionLabel,
                    duration = duration,
                ),
            )
        }
    }
}

@Composable
fun rememberScmSnackbarController(): ScmSnackbarController {
    val hostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    return remember(hostState, scope) {
        ScmSnackbarController(hostState = hostState, scope = scope)
    }
}

@Composable
fun ScmSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier.padding(horizontal = ScmSpacing.md, vertical = ScmSpacing.sm),
    ) { data: SnackbarData ->
        val customVisuals = data.visuals as? ScmSnackbarVisuals
        val tone = customVisuals?.tone ?: ScmSnackbarTone.INFO

        val (bg, fg, icon) = when (tone) {
            ScmSnackbarTone.INFO -> Triple(
                MaterialTheme.colorScheme.inverseSurface,
                MaterialTheme.colorScheme.inverseOnSurface,
                Icons.Rounded.Info,
            )
            ScmSnackbarTone.SUCCESS -> Triple(
                ScmTheme.semanticColors.successContainer,
                ScmTheme.semanticColors.success,
                Icons.Rounded.CheckCircle,
            )
            ScmSnackbarTone.WARNING -> Triple(
                ScmTheme.semanticColors.warningContainer,
                ScmTheme.semanticColors.warning,
                Icons.Rounded.WarningAmber,
            )
            ScmSnackbarTone.ERROR -> Triple(
                ScmTheme.semanticColors.dangerContainer,
                ScmTheme.semanticColors.danger,
                Icons.Rounded.ErrorOutline,
            )
        }

        Surface(
            color = bg,
            shape = MaterialTheme.shapes.medium,
            shadowElevation = 4.dp,
            border = BorderStroke(1.dp, fg.copy(alpha = 0.22f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("scm_snackbar"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = fg,
                    modifier = Modifier.weight(1f),
                )
                data.visuals.actionLabel?.let { action ->
                    TextButton(onClick = { data.performAction() }) {
                        Text(text = action, color = fg)
                    }
                }
            }
        }
    }
}
