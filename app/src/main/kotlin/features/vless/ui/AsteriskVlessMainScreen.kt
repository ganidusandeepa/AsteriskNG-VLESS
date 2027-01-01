// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.vless.ui

import android.annotation.SuppressLint
import android.app.Activity
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import app.LocalAppServices
import app.MainPagerState
import app.R
import app.rememberMainPagerState
import kotlin.math.roundToInt

private data class VlessDockTab(
    val title: String,
    @DrawableRes val iconRes: Int,
    @DrawableRes val activeIconRes: Int,
)

private val VlessDockTabs = listOf(
    VlessDockTab(
        title = "Connect",
        iconRes = R.drawable.ic_ms_power_settings_new,
        activeIconRes = R.drawable.ic_ms_power_settings_new_bold,
    ),
    VlessDockTab(
        title = "Nodes",
        iconRes = R.drawable.ic_ms_hub,
        activeIconRes = R.drawable.ic_ms_hub_fill,
    ),
    VlessDockTab(
        title = "Routing",
        iconRes = R.drawable.ic_ms_account_tree,
        activeIconRes = R.drawable.ic_ms_account_tree_fill,
    ),
    VlessDockTab(
        title = "Settings",
        iconRes = R.drawable.ic_ms_settings,
        activeIconRes = R.drawable.ic_ms_settings_fill,
    ),
)

@Composable
fun AsteriskVlessMainScreen(
    outerPadding: PaddingValues = PaddingValues(),
    mainPagerState: MainPagerState = rememberMainPagerState(
        rememberPagerState(initialPage = 0, pageCount = { VlessDockTabs.size }),
    ),
    modifier: Modifier = Modifier,
) {
    AsteriskVlessTheme(darkTheme = true) {
        val colors = LocalVlessColors.current
        val services = LocalAppServices.current
        @Suppress("UNUSED_VARIABLE")
        val controllerState by services.vlessRootController.uiState.collectAsState()
        val batterySaverEnabled = rememberBatterySaverEnabled()

        val view = LocalView.current
        if (!view.isInEditMode) {
            SideEffect {
                val window = (view.context as? Activity)?.window ?: return@SideEffect
                WindowCompat.getInsetsController(window, view).run {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }

        val pagerState = mainPagerState.pagerState
        val focusManager = LocalFocusManager.current
        val haptics = LocalHapticFeedback.current

        val topInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues()
        val bottomInsets = WindowInsets.navigationBars.union(WindowInsets.displayCutout).asPaddingValues()

        val pagePadding = PaddingValues(
            top = maxOf(topInsets.calculateTopPadding(), outerPadding.calculateTopPadding()),
            bottom = maxOf(bottomInsets.calculateBottomPadding(), outerPadding.calculateBottomPadding()),
        )

        val selectTab: (Int) -> Unit = { targetIndex ->
            if (targetIndex != mainPagerState.selectedPage) {
                focusManager.clearFocus()
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                mainPagerState.animateToPage(targetIndex)
            }
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(colors.background),
        ) {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 0,
                userScrollEnabled = false,
                modifier = Modifier.fillMaxSize(),
            ) { pageIndex ->
                when (pageIndex) {
                    0 -> VlessHomeScreen(
                        backdrop = null,
                        batterySaverEnabled = batterySaverEnabled,
                        contentPadding = pagePadding,
                        onNavigateToNodes = { selectTab(1) },
                        onNavigateToApps = { selectTab(2) },
                        onNavigateToSettings = { selectTab(3) },
                    )
                    1 -> VlessNodesScreen(
                        backdrop = null,
                        batterySaverEnabled = batterySaverEnabled,
                        contentPadding = pagePadding,
                    )
                    2 -> VlessAppsScreen(
                        backdrop = null,
                        batterySaverEnabled = batterySaverEnabled,
                        contentPadding = pagePadding,
                    )
                    3 -> VlessSettingsScreen(
                        backdrop = null,
                        batterySaverEnabled = batterySaverEnabled,
                        contentPadding = pagePadding,
                    )
                }
            }

            // Subtle bottom canvas fade behind floating M3 nav pill
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(bottomInsets.calculateBottomPadding() + 92.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                colors.background.copy(alpha = 0.86f),
                                colors.background,
                            ),
                        ),
                    ),
            )

            // Exact Stitch Material 3 Expressive Floating Navigation Bar
            StitchM3NavigationBar(
                selectedIndex = mainPagerState.selectedPage,
                onSelectTab = selectTab,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = bottomInsets.calculateBottomPadding() + 12.dp,
                    )
                    .widthIn(max = 460.dp)
                    .fillMaxWidth(),
            )
        }
    }
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
private fun StitchM3NavigationBar(
    selectedIndex: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVlessColors.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val currentOnSelectTab by rememberUpdatedState(onSelectTab)
    val lastTabIndex = VlessDockTabs.lastIndex.toFloat()

    var isDragging by remember { mutableStateOf(false) }
    var dragIndex by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    var lastHapticSlot by remember { mutableIntStateOf(selectedIndex) }

    Surface(
        modifier = modifier.height(66.dp),
        shape = CircleShape,
        color = colors.surfaceContainerHigh,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.48f)),
        shadowElevation = 6.dp,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .pointerInput(selectedIndex, lastTabIndex) {
                    val slotW = size.width.toFloat() / VlessDockTabs.size
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            if (slotW <= 1f) return@detectHorizontalDragGestures
                            isDragging = true
                            val raw = ((offset.x / slotW) - 0.5f).coerceIn(0f, lastTabIndex)
                            dragIndex = raw
                            lastHapticSlot = raw.roundToInt().coerceIn(0, VlessDockTabs.lastIndex)
                        },
                        onHorizontalDrag = { change, _ ->
                            if (slotW <= 1f) return@detectHorizontalDragGestures
                            change.consume()
                            val raw = ((change.position.x / slotW) - 0.5f)
                            dragIndex = raw.coerceIn(-0.08f, lastTabIndex + 0.08f)
                            val snapped = dragIndex.roundToInt().coerceIn(0, VlessDockTabs.lastIndex)
                            if (snapped != lastHapticSlot) {
                                lastHapticSlot = snapped
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onDragEnd = {
                            val target = dragIndex.roundToInt().coerceIn(0, VlessDockTabs.lastIndex)
                            isDragging = false
                            currentOnSelectTab(target)
                        },
                        onDragCancel = {
                            isDragging = false
                        },
                    )
                },
        ) {
            val slotWidth = maxWidth / VlessDockTabs.size
            val slotWidthPx = with(density) { slotWidth.toPx() }
            val springIndex by animateFloatAsState(
                targetValue = if (isDragging) dragIndex else selectedIndex.toFloat(),
                animationSpec = spring(
                    dampingRatio = if (isDragging) 1f else 0.78f,
                    stiffness = if (isDragging) Spring.StiffnessHigh else 440f,
                ),
                label = "m3-nav-indicator-index",
            )
            val activeIndex = if (isDragging) dragIndex else springIndex
            val activeSlot = activeIndex.roundToInt().coerceIn(0, VlessDockTabs.lastIndex)

            // Active Material 3 Expressive tonal indicator pill (`#2E3C4E`)
            Box(
                modifier = Modifier
                    .graphicsLayer { translationX = slotWidthPx * activeIndex }
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(colors.secondaryContainer)
                    .border(
                        width = 0.8.dp,
                        color = colors.secondary.copy(alpha = 0.22f),
                        shape = CircleShape,
                    ),
            )

            Row(modifier = Modifier.fillMaxSize()) {
                VlessDockTabs.forEachIndexed { index, tab ->
                    val isSelected = index == activeSlot
                    val iconTint by animateColorAsState(
                        targetValue = if (isSelected) colors.onSurface else colors.onSurfaceVariant,
                        animationSpec = tween(160),
                        label = "m3-nav-icon-tint",
                    )
                    val labelTint by animateColorAsState(
                        targetValue = if (isSelected) colors.onSurface else colors.onSurfaceVariant,
                        animationSpec = tween(160),
                        label = "m3-nav-label-tint",
                    )
                    val interactionSource = remember { MutableInteractionSource() }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(bounded = true, color = colors.secondary.copy(alpha = 0.28f)),
                            ) { onSelectTab(index) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                    ) {
                        Icon(
                            painter = painterResource(if (isSelected) tab.activeIconRes else tab.iconRes),
                            contentDescription = tab.title,
                            tint = iconTint,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = tab.title,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                letterSpacing = 0.1.sp,
                            ),
                            color = labelTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
