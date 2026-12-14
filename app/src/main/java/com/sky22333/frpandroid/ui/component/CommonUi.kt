package com.sky22333.frpandroid.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sky22333.frpandroid.R
import com.sky22333.frpandroid.frp.FrpInstanceStatus
import com.sky22333.frpandroid.frp.FrpType
import com.sky22333.frpandroid.ui.FrpMotion

/** 全 App 唯一的间距来源。 */
object Spacing {
    val Screen = 16.dp

    val CardGap = 8.dp

    val SectionGap = 24.dp

    val CardPadding = 16.dp

    val Inner = 12.dp

    val HeaderTop = 20.dp

    val HeaderBottom = 8.dp

    /** 组内 2dp 缝隙，正好露出每行圆角。 */
    val SegmentGap = 2.dp

    /** 列表底部净空，避开胶囊。 */
    val FloatingClearance = 96.dp
}

val GlyphSize: Dp = 40.dp

@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMediumEmphasized,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(top = Spacing.HeaderTop, bottom = Spacing.HeaderBottom),
    )
}

@Composable
fun FrpTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    monospace: Boolean = false,
    leadingIcon: ImageVector? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val body = MaterialTheme.typography.bodyLarge
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        label = label?.let { { Text(it) } },
        placeholder = placeholder?.let { { Text(it) } },
        singleLine = singleLine,
        minLines = minLines,
        textStyle = if (monospace) body.copy(fontFamily = FontFamily.Monospace) else body,
        leadingIcon = leadingIcon?.let { icon -> { Icon(icon, contentDescription = null) } },
        trailingIcon = trailingIcon,
    )
}

/** 菜单与触发元素同 Box，才能贴住触发点。 */
@Composable
fun AnchorMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    trigger: @Composable () -> Unit,
    menu: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier = modifier) {
        trigger()
        DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, content = menu)
    }
}

@Composable
fun FrpDialog(
    onDismissRequest: () -> Unit,
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    dismissLabel: String? = null,
    destructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text(text = title) },
        text = { Text(text = text) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                // 破坏性操作用 error 色，否则与"取消"同权重。
                colors = if (destructive) {
                    ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.textButtonColors()
                },
            ) { Text(confirmLabel) }
        },
        dismissButton = dismissLabel?.let { label ->
            { TextButton(onClick = onDismissRequest) { Text(label) } }
        },
    )
}

@Composable
fun StatusLine(
    status: FrpInstanceStatus,
    modifier: Modifier = Modifier,
) {
    val dot by animateColorAsState(
        targetValue = status.dotColor(),
        animationSpec = FrpMotion.effects(),
        label = "statusDot",
    )
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(dot, CircleShape),
        )
        Text(
            text = status.label(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FrpInstanceStatus.label(): String = when (this) {
    FrpInstanceStatus.Running -> stringResource(R.string.status_running)
    FrpInstanceStatus.Stopping -> stringResource(R.string.status_stopping)
    FrpInstanceStatus.Failed -> stringResource(R.string.status_failed)
    FrpInstanceStatus.Stopped -> stringResource(R.string.status_stopped)
}

/** 运行/失败上色，停止退成 outline。 */
@Composable
private fun FrpInstanceStatus.dotColor(): Color = when (this) {
    FrpInstanceStatus.Running -> MaterialTheme.colorScheme.primary
    FrpInstanceStatus.Stopping -> MaterialTheme.colorScheme.tertiary
    FrpInstanceStatus.Failed -> MaterialTheme.colorScheme.error
    FrpInstanceStatus.Stopped -> MaterialTheme.colorScheme.outline
}

@Composable
fun GlyphTile(
    icon: ImageVector,
    active: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = GlyphSize,
) {
    // 行底已是 Low，灰叠灰等于没有底。
    val container = if (active) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val content = if (active) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    Box(
        modifier = modifier
            .size(size)
            .background(container, MaterialTheme.shapes.small),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(size * 0.55f),
        )
    }
}

@Composable
fun ProfileTypeGlyph(
    type: FrpType,
    active: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = GlyphSize,
) {
    GlyphTile(
        icon = if (type == FrpType.Client) Icons.Rounded.Router else Icons.Rounded.Dns,
        active = active,
        modifier = modifier,
        size = size,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val decoration = MaterialShapes.Cookie9Sided.toShape()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, decoration),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp),
            )
        }
        Text(text = title, style = MaterialTheme.typography.titleMediumEmphasized)
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        action?.invoke()
    }
}

@Composable
fun ErrorLine(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodySmall,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(16.dp),
        )
        Text(text = text, color = MaterialTheme.colorScheme.error, style = style)
    }
}

/** 默认偏透明，落在页面上会发虚。 */
@Composable
fun segmentedRowColors(): ListItemColors = ListItemDefaults.segmentedColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
)
