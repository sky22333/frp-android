package com.sky22333.frpandroid.ui

import com.sky22333.frpandroid.R
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.sky22333.frpandroid.frp.FrpInstanceStatus
import com.sky22333.frpandroid.frp.FrpType
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Layers
import io.github.suqi8.coui.kmp.icon.extended.Link
import io.github.suqi8.coui.kmp.theme.COUITheme
import androidx.compose.ui.res.stringResource

@Composable
fun FrpInstanceStatus.label(): String = stringResource(
    when (this) {
        FrpInstanceStatus.Running -> R.string.status_running
        FrpInstanceStatus.Stopping -> R.string.status_stopping
        FrpInstanceStatus.Stopped -> R.string.status_stopped
        FrpInstanceStatus.Failed -> R.string.status_failed
    },
)

@Composable
fun FrpType.label(): String = stringResource(
    when (this) {
        FrpType.Client -> R.string.type_client
        FrpType.Server -> R.string.type_server
    },
)

fun FrpType.icon(): ImageVector = when (this) {
    FrpType.Client -> COUIIcons.Link
    FrpType.Server -> COUIIcons.Layers
}

@Composable
fun ProfileTypeIcon(
    type: FrpType,
    modifier: Modifier = Modifier,
    tint: Color = COUITheme.colorScheme.primary,
) {
    Icon(
        imageVector = type.icon(),
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(24.dp),
    )
}

tailrec fun Context.findActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
