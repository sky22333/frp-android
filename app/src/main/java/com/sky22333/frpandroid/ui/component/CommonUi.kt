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

/**
 * 全 App 唯一的间距节奏（M3 compact 断点）。
 * 页面里不允许再出现 4/6/8/12/16 这类散落数字，一律从这里取。
 */
object Spacing {
    /** 屏幕左右边距。 */
    val Screen = 16.dp

    /** 同级卡片/内容块之间的纵向间隔。 */
    val CardGap = 8.dp

    /** 不同分组之间的间隔。 */
    val SectionGap = 24.dp

    /** 卡片内边距。 */
    val CardPadding = 16.dp

    /** 行内元素间隔：图标与文字、并排控件之间。 */
    val Inner = 12.dp

    /** 分组标题的上留白（建立边界）。 */
    val HeaderTop = 20.dp

    /** 分组标题与下方容器的间隔。 */
    val HeaderBottom = 8.dp

    /** 分段列表组内行间隔：靠这 2dp 让每行的圆角可见，形成"分段"而非"一整块"。 */
    val SegmentGap = 2.dp

    /** 列表底部净空：浮动的 FAB 落在这里之外，不压住最后一行。 */
    val FloatingClearance = 96.dp
}

/** 行首图形块的尺寸；40dp 是 M3 list leading 的标准槽位。 */
val GlyphSize: Dp = 40.dp

/** 分组标题：结构性文本用 onSurfaceVariant，强调色只留给运行态与主操作。 */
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

/**
 * 统一的文本输入框：所有页面共用同一形状/字号/内边距。
 * 之前每个页面各写一遍 OutlinedTextField，圆角与高度各不相同，视觉上像来自不同 App。
 */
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

/**
 * 菜单锚点。
 *
 * DropdownMenu 的弹出位置取决于它在布局中的父容器：直接放进整行的 Box 里，
 * 菜单会从行的左上角长出来并盖住下一行。这里把触发元素和菜单关在同一个
 * 小 Box 里，菜单才贴着触发点出现。
 */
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

/** 统一确认弹窗：形状、按钮顺序、文案来源全部一致。 */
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
                // 破坏性操作用 error 色，否则"删除"和"取消"在视觉上是同一权重。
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

/**
 * 状态行：6dp 圆点 + 标签。
 *
 * 之前是带底色的胶囊（primaryContainer），在列表里它的面积和重量仅次于标题，
 * 一个几乎没有信息量的"运行中"被做成了色块。改成圆点后，行里唯一的有色块
 * 只剩行首的图形，状态本身靠颜色 + 文字表达，扫读时不会和数据抢注意力。
 */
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

/** 状态点色：只有运行/失败两态上色，停止态退成 outline，避免列表里到处是彩点。 */
@Composable
private fun FrpInstanceStatus.dotColor(): Color = when (this) {
    FrpInstanceStatus.Running -> MaterialTheme.colorScheme.primary
    FrpInstanceStatus.Stopping -> MaterialTheme.colorScheme.tertiary
    FrpInstanceStatus.Failed -> MaterialTheme.colorScheme.error
    FrpInstanceStatus.Stopped -> MaterialTheme.colorScheme.outline
}

/**
 * 行首图形块。运行中用主色填充作为唯一的"在线"信号，其余一律中性容器色，
 * 让整页只有一个强调色出现的位置。
 */
@Composable
fun GlyphTile(
    icon: ImageVector,
    active: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = GlyphSize,
) {
    // 非运行态用 secondaryContainer 而不是 surfaceContainerHigh：
    // 行底色本身就是 surfaceContainerLow，灰上再叠灰只剩一条几乎看不见的边，
    // 行首图形这一栏就"塌"了。淡色容器既不抢主色，又能把图形托起来。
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
            // 40dp 容器配 22dp 图标，与 M3 图标的视觉重量对齐。
            modifier = Modifier.size(size * 0.55f),
        )
    }
}

/** frpc = 出站隧道，frps = 监听服务端。 */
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

/**
 * 空状态：横向留白交给外层容器（列表已有 16dp 边距），避免二次缩进把内容挤窄。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    // 纯装饰的图形底座：M3E 形状库，只用在空状态这种图像位，不进文本容器。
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

/**
 * 分段列表行的容器色：M3E SegmentedListItem 默认容器色偏透明，
 * 落在页面底上会发虚；这里统一提到 surfaceContainerLow，与卡片同层。
 */
@Composable
fun segmentedRowColors(): ListItemColors = ListItemDefaults.segmentedColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
)
