@file:OptIn(ExperimentalScrollBarApi::class)

package com.sky22333.frpandroid.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import io.github.suqi8.coui.kmp.basic.COUIScrollBehavior
import io.github.suqi8.coui.kmp.basic.FloatingNavigationBarScrim
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.IconButton
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.ScrollBehavior
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.SnackbarHost
import io.github.suqi8.coui.kmp.basic.SnackbarHostState
import io.github.suqi8.coui.kmp.basic.TopAppBar
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.TopAppBarSearchState
import io.github.suqi8.coui.kmp.basic.VerticalScrollBar
import io.github.suqi8.coui.kmp.basic.rememberScrollBarAdapter
import io.github.suqi8.coui.kmp.blur.LayerBackdrop
import io.github.suqi8.coui.kmp.blur.TopAppBarGlow
import io.github.suqi8.coui.kmp.blur.layerBackdrop
import io.github.suqi8.coui.kmp.effect.LocalMaterialBackdrop
import io.github.suqi8.coui.kmp.effect.LocalPanelMaterialBlur
import io.github.suqi8.coui.kmp.effect.LocalPopupMaterialBlur
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Back
import io.github.suqi8.coui.kmp.interfaces.ExperimentalScrollBarApi
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import io.github.suqi8.coui.kmp.utils.rememberCOUIFlingBehavior
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic

/** What page content needs to lay out under the page chrome. */
@Stable
class CouiPageContentScope(
    val contentPadding: PaddingValues,
    val scrollBehavior: ScrollBehavior,
)

/** The scroll modifiers every page list uses: scroll-end haptic, COUI over-scroll, top bar nested scroll. */
fun Modifier.couiPageScroll(scope: CouiPageContentScope): Modifier = this
    .scrollEndHaptic()
    .overScrollVertical()
    .nestedScroll(scope.scrollBehavior.nestedScrollConnection)
    .fillMaxHeight()

/** Whether the window is wide enough for the pinned small top bar: 840dp, or 600dp in landscape. */
@Composable
fun isWideWindow(): Boolean {
    val size = LocalWindowInfo.current.containerSize
    return with(LocalDensity.current) {
        val width = size.width.toDp()
        val height = size.height.toDp()
        width >= 840.dp || (width >= 600.dp && height < width)
    }
}

/**
 * A COUI page: top bar with the COUI 17 glow, the page recorded into a backdrop (so overlays
 * blur it), and slots for the bar / FAB that receive the material backdrop.
 */
@Composable
fun CouiPageScaffold(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    onBack: (() -> Unit)? = null,
    wide: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
    topBarBottomContent: @Composable () -> Unit = {},
    topBarSearchState: TopAppBarSearchState? = null,
    snackbarHostState: SnackbarHostState? = null,
    bottomBar: @Composable () -> Unit = EmptySlot,
    floatingActionButton: @Composable () -> Unit = EmptySlot,
    content: @Composable (CouiPageContentScope) -> Unit,
) {
    val backdrop = rememberPageBackdrop()
    val scrollBehavior = COUIScrollBehavior()
    val materialBackdrop = rememberMaterialBackdropProvider(backdrop)
    val popupBlur = rememberPopupMaterialBlur(backdrop)
    // Scaffold's popup host renders dialogs and sheets; provide the panel blur above it.
    CompositionLocalProvider(LocalPanelMaterialBlur provides popupBlur) {
        Scaffold(
            modifier = modifier,
            topBar = {
                CouiPageTopBar(
                    title = title,
                    scrollBehavior = scrollBehavior,
                    backdrop = backdrop,
                    subtitle = subtitle,
                    onBack = onBack,
                    wide = wide,
                    actions = actions,
                    searchState = topBarSearchState,
                    bottomContent = topBarBottomContent,
                )
            },
            bottomBar = {
                CompositionLocalProvider(
                    LocalMaterialBackdrop provides materialBackdrop,
                ) { bottomBar() }
            },
            floatingActionButton = {
                CompositionLocalProvider(
                    LocalMaterialBackdrop provides materialBackdrop,
                ) { floatingActionButton() }
            },
            snackbarHost = { if (snackbarHostState != null) SnackbarHost(state = snackbarHostState) },
        ) { innerPadding ->
            val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val padding = remember(innerPadding, navBottom) { PageContentPadding(innerPadding, navBottom) }
            val scope = remember(padding, scrollBehavior) {
                CouiPageContentScope(padding, scrollBehavior)
            }
            // The backdrop paints the opaque page background while capturing, so the content
            // only needs the layer modifier.
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
            ) {
                CompositionLocalProvider(
                    LocalPopupMaterialBlur provides popupBlur,
                ) {
                    content(scope)
                }
            }
        }
    }
}

/** The page content padding: the scaffold padding plus a 12dp top gap, read lazily. */
@Stable
private class PageContentPadding(
    private val innerPadding: PaddingValues,
    private val navBottom: Dp,
) : PaddingValues {
    override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp = innerPadding.calculateLeftPadding(layoutDirection)
    override fun calculateTopPadding(): Dp = innerPadding.calculateTopPadding() + 12.dp
    override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp = innerPadding.calculateRightPadding(layoutDirection)
    override fun calculateBottomPadding(): Dp = max(innerPadding.calculateBottomPadding(), navBottom)
}

/** A [CouiPageScaffold] whose content is a lazy list with page scroll behaviour, scroll bar and tail spacer. */
@Composable
private fun CouiPageList(
    title: String,
    modifier: Modifier,
    subtitle: String,
    onBack: (() -> Unit)?,
    wide: Boolean,
    actions: @Composable RowScope.() -> Unit,
    topBarBottomContent: @Composable () -> Unit = EmptySlot,
    topBarSearchState: TopAppBarSearchState? = null,
    snackbarHostState: SnackbarHostState?,
    listState: LazyListState,
    bottomBar: @Composable () -> Unit,
    floatingActionButton: @Composable () -> Unit,
    overlays: @Composable () -> Unit,
    content: LazyListScope.() -> Unit,
) {
    CouiPageScaffold(
        title = title,
        modifier = modifier,
        subtitle = subtitle,
        onBack = onBack,
        wide = wide,
        actions = actions,
        topBarBottomContent = topBarBottomContent,
        topBarSearchState = topBarSearchState,
        snackbarHostState = snackbarHostState,
        bottomBar = bottomBar,
        floatingActionButton = floatingActionButton,
    ) { scope ->
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.couiPageScroll(scope),
                contentPadding = scope.contentPadding,
                flingBehavior = rememberCOUIFlingBehavior(),
            ) {
                content()
                item(key = "coui_page_tail") { Spacer(Modifier.height(32.dp)) }
            }
            VerticalScrollBar(
                adapter = rememberScrollBarAdapter(listState),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                trackPadding = scope.contentPadding,
            )
            if (bottomBar !== EmptySlot) {
                FloatingNavigationBarScrim(modifier = Modifier.align(Alignment.BottomCenter))
            }
            overlays()
        }
    }
}

/** A normal page: a lazy list with a back button and optional dialogs. */
@Composable
fun CouiPage(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    onBack: (() -> Unit)? = null,
    wide: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
    snackbarHostState: SnackbarHostState? = null,
    listState: LazyListState = rememberLazyListState(),
    overlays: @Composable () -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    CouiPageList(
        title = title,
        modifier = modifier,
        subtitle = subtitle,
        onBack = onBack,
        wide = wide,
        actions = actions,
        snackbarHostState = snackbarHostState,
        listState = listState,
        bottomBar = EmptySlot,
        floatingActionButton = EmptySlot,
        overlays = overlays,
        content = content,
    )
}

/** A tab page: a [CouiPage] with a floating bottom bar, its bottom fade and material backdrop. */
@Composable
fun CouiTabPage(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    wide: Boolean = false,
    snackbarHostState: SnackbarHostState? = null,
    listState: LazyListState = rememberLazyListState(),
    bottomBar: @Composable () -> Unit,
    floatingActionButton: @Composable () -> Unit = EmptySlot,
    overlays: @Composable () -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    CouiPageList(
        title = title,
        modifier = modifier,
        subtitle = subtitle,
        onBack = null,
        wide = wide,
        actions = {},
        snackbarHostState = snackbarHostState,
        listState = listState,
        bottomBar = bottomBar,
        floatingActionButton = floatingActionButton,
        overlays = overlays,
        content = content,
    )
}

private val EmptySlot: @Composable () -> Unit = {}

/** The page top bar, with the COUI 17 glow whenever the page is recorded into [backdrop]. */
@Composable
private fun CouiPageTopBar(
    title: String,
    scrollBehavior: ScrollBehavior,
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    onBack: (() -> Unit)? = null,
    wide: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
    searchState: TopAppBarSearchState? = null,
    bottomContent: @Composable () -> Unit = {},
) {
    val colors = COUITheme.colorScheme
    val barColor = if (backdrop != null) Color.Transparent else colors.backgroundWithCard
    val glow: (@Composable BoxScope.() -> Unit)? = if (backdrop != null) {
        {
            TopAppBarGlow(
                backdrop = backdrop,
                scrollOffsetPx = kotlin.math.abs(scrollBehavior.state.heightOffset),
                isDark = colors.isDark,
                baseColor = colors.backgroundWithCard,
                enabled = true,
            )
        }
    } else {
        null
    }
    val navigationIcon: @Composable () -> Unit = {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = COUIIcons.Back,
                    contentDescription = null,
                    tint = colors.labelPrimary,
                )
            }
        }
    }
    if (wide) {
        SmallTopAppBar(
            title = title,
            modifier = modifier,
            subtitle = subtitle,
            color = barColor,
            scrollBehavior = scrollBehavior,
            glow = glow,
            navigationIcon = navigationIcon,
            actions = actions,
            bottomContent = bottomContent,
        )
    } else {
        TopAppBar(
            title = title,
            modifier = modifier,
            subtitle = subtitle,
            color = barColor,
            scrollBehavior = scrollBehavior,
            expandedHeight = TopAppBarDefaults.ExpandedHeight,
            largeTitleFontSize = TopAppBarDefaults.largeTitleFontSize(),
            glow = glow,
            navigationIcon = navigationIcon,
            actions = actions,
            searchState = searchState,
            bottomContent = bottomContent,
        )
    }
}
