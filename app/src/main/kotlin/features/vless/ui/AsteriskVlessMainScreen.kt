// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.vless.ui

import android.annotation.SuppressLint
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.LocalAppServices
import app.MainPagerState
import app.rememberMainPagerState
import kotlin.math.abs
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.GlobalVpn
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.Power
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter

private data class VlessDockTab(
    val title: String,
    val symbol: VariableSymbol,
)

private val VlessDockTabs = listOf(
    VlessDockTab(title = "Connect", symbol = MiuixIcons.Symbol.Power),
    VlessDockTab(title = "Nodes", symbol = MiuixIcons.Symbol.GlobalVpn),
    VlessDockTab(title = "Routing", symbol = MiuixIcons.Symbol.GridView),
    VlessDockTab(title = "Settings", symbol = MiuixIcons.Symbol.Settings),
)

@Composable
fun AsteriskVlessMainScreen(
    outerPadding: PaddingValues = PaddingValues(),
    mainPagerState: MainPagerState = rememberMainPagerState(
        rememberPagerState(initialPage = 0, pageCount = { VlessDockTabs.size }),
    ),
    modifier: Modifier = Modifier,
) {
    AsteriskVlessTheme {
        val colors = LocalVlessColors.current
        val services = LocalAppServices.current
        val controllerState by services.vlessRootController.uiState.collectAsState()
        val batterySaverEnabled = rememberBatterySaverEnabled()
        val useDockBlur = isRuntimeShaderSupported() && !batterySaverEnabled
        val dockBackdrop = if (useDockBlur) rememberLayerBackdrop() else null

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
            val backdropSourceModifier = if (dockBackdrop != null) {
                Modifier.layerBackdrop(dockBackdrop)
            } else {
                Modifier
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(backdropSourceModifier),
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
            }

            // Safari-style Progressive Top Edge Feather
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(topInsets.calculateTopPadding() + 18.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                colors.background.copy(alpha = 0.92f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )

            // Safari-style Progressive Bottom Edge Feather behind Floating Dock
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(bottomInsets.calculateBottomPadding() + 94.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                colors.background.copy(alpha = 0.80f),
                                colors.background.copy(alpha = 0.97f),
                            ),
                        ),
                    ),
            )

            // Draggable Single-Pass Liquid Glass Capsule Dock with Subtle Optical Refraction Lens
            MovingLiquidGlassDock(
                selectedIndex = mainPagerState.selectedPage,
                backdrop = dockBackdrop,
                batterySaverEnabled = batterySaverEnabled,
                onSelectTab = selectTab,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        start = 24.dp,
                        end = 24.dp,
                        bottom = bottomInsets.calculateBottomPadding() + 16.dp,
                    )
                    .widthIn(max = 460.dp)
                    .fillMaxWidth(),
            )
        }
    }
}

private const val LensRefractionAgsl = """
uniform shader content;
uniform float2 uSize;
uniform float uCornerRadius;
uniform float uRefractStrength;
uniform float uIsDark;

half4 main(float2 fragCoord) {
    float2 halfSize = max(uSize * 0.5, float2(1.0));
    float cr = min(uCornerRadius, min(halfSize.x, halfSize.y));
    float2 p = fragCoord - halfSize;
    float2 inner = max(halfSize - float2(cr), float2(0.0));
    float2 q = abs(p) - inner;
    float sdf = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - cr;

    // Smooth convex glass meniscus displacement strictly near the capsule rim
    float rimWidth = max(cr * 0.82, 1.5);
    float rimMask = smoothstep(-rimWidth, -0.5, sdf);
    float pLen = length(p);
    float2 dir = pLen > 0.001 ? (p / pLen) : float2(0.0, 0.0);

    // Subtle interior magnification + edge bending (monochrome, zero chromatic aberration)
    float2 centeredUv = halfSize + p * (1.0 - 0.032 * (1.0 - rimMask));
    float2 sampleCoord = clamp(
        centeredUv - dir * (rimMask * rimMask * uRefractStrength),
        float2(0.0),
        max(uSize, float2(1.0))
    );
    half4 col = content.eval(sampleCoord);

    // Delicate top-left / bottom-right specular glass fresnel rim (avoid pow on negative base)
    float edgeDist = (sdf + 1.1) / 1.5;
    float edgeBand = exp(-(edgeDist * edgeDist));
    float fresnelDir = clamp(0.5 - 0.35 * dir.y - 0.15 * dir.x, 0.0, 1.0);
    half rimAlpha = half(clamp(edgeBand * (0.06 + 0.16 * fresnelDir), 0.0, 1.0));
    half3 rimTone = uIsDark > 0.5 ? half3(1.0, 1.0, 1.0) : half3(0.0, 0.0, 0.0);
    col.rgb = mix(col.rgb, rimTone, rimAlpha);
    return col;
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun buildOpticalLensRenderEffect(
    shader: RuntimeShader,
    widthPx: Float,
    heightPx: Float,
    cornerRadiusPx: Float,
    refractStrengthPx: Float,
    isDark: Boolean,
) = runCatching {
    shader.setFloatUniform("uSize", widthPx.coerceAtLeast(1f), heightPx.coerceAtLeast(1f))
    shader.setFloatUniform("uCornerRadius", cornerRadiusPx.coerceAtLeast(1f))
    shader.setFloatUniform("uRefractStrength", refractStrengthPx)
    shader.setFloatUniform("uIsDark", if (isDark) 1f else 0f)
    AndroidRenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
}.getOrNull()

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
private fun MovingLiquidGlassDock(
    selectedIndex: Int,
    backdrop: Backdrop?,
    batterySaverEnabled: Boolean,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVlessColors.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val dockShape = RoundedCornerShape(50)
    val lensShape = RoundedCornerShape(50)
    val canBlur = backdrop != null && isRuntimeShaderSupported() && !batterySaverEnabled
    val lensShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(LensRefractionAgsl) }.getOrNull()
        } else {
            null
        }
    }
    val canRefract = canBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && lensShader != null

    val currentOnSelectTab by rememberUpdatedState(onSelectTab)
    val lastTabIndex = VlessDockTabs.lastIndex.toFloat()

    // Drag-to-scrub state (continuous lens tracking with rubber-band edges)
    var isDragging by remember { mutableStateOf(false) }
    var dragIndex by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    var dragStretch by remember { mutableFloatStateOf(0f) }
    var lastHapticSlot by remember { mutableIntStateOf(selectedIndex) }

    // Velocity-coupled horizontal droplet stretch on taps (settles cleanly to 0 idle)
    val dropletStretch = remember { Animatable(0f) }
    LaunchedEffect(selectedIndex) {
        if (!batterySaverEnabled && !isDragging) {
            dropletStretch.snapTo(0f)
            dropletStretch.animateTo(1f, tween(110, easing = FastOutSlowInEasing))
            dropletStretch.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium))
        }
    }

    // Single crisp 16dp GPU backdrop blur strictly on the floating dock capsule
    val outerBlurModifier = if (canBlur) {
        Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { dockShape },
            effects = { blur(16.dp.toPx()) },
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .height(62.dp)
            .clip(dockShape)
            .then(outerBlurModifier)
            .background(
                if (colors.isDark) Color(0xE0111111) else Color(0xF0FFFFFF),
                dockShape,
            )
            .border(
                width = 0.8.dp,
                color = if (colors.isDark) Color(0x28FFFFFF) else Color(0x1F000000),
                shape = dockShape,
            ),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp)
                .pointerInput(selectedIndex, lastTabIndex) {
                    val slotW = size.width.toFloat() / VlessDockTabs.size
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            if (slotW <= 1f) return@detectHorizontalDragGestures
                            isDragging = true
                            val raw = ((offset.x / slotW) - 0.5f).coerceIn(0f, lastTabIndex)
                            dragIndex = raw
                            dragStretch = 0.35f
                            lastHapticSlot = raw.roundToInt().coerceIn(0, VlessDockTabs.lastIndex)
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            if (slotW <= 1f) return@detectHorizontalDragGestures
                            change.consume()
                            val raw = ((change.position.x / slotW) - 0.5f)
                            dragIndex = when {
                                raw < 0f -> (raw * 0.25f).coerceAtLeast(-0.12f)
                                raw > lastTabIndex -> lastTabIndex + ((raw - lastTabIndex) * 0.25f).coerceAtMost(0.12f)
                                else -> raw
                            }
                            val speedFactor = (abs(dragAmount) / 28f).coerceIn(0.25f, 1.15f)
                            dragStretch = speedFactor
                            val snapped = dragIndex.roundToInt().coerceIn(0, VlessDockTabs.lastIndex)
                            if (snapped != lastHapticSlot) {
                                lastHapticSlot = snapped
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onDragEnd = {
                            val target = dragIndex.roundToInt().coerceIn(0, VlessDockTabs.lastIndex)
                            isDragging = false
                            dragStretch = 0f
                            currentOnSelectTab(target)
                        },
                        onDragCancel = {
                            isDragging = false
                            dragStretch = 0f
                        },
                    )
                },
        ) {
            val slotWidth = maxWidth / VlessDockTabs.size
            val slotWidthPx = with(density) { slotWidth.toPx() }
            val springIndex by animateFloatAsState(
                targetValue = if (isDragging) dragIndex else selectedIndex.toFloat(),
                animationSpec = spring(
                    dampingRatio = if (isDragging) 1.0f else 0.78f,
                    stiffness = if (isDragging) Spring.StiffnessHigh else 460f,
                ),
                label = "liquid-lens-index",
            )
            val activeLensIndex = if (isDragging) dragIndex else springIndex
            val activeSlot = activeLensIndex.roundToInt().coerceIn(0, VlessDockTabs.lastIndex)
            val dragLift by animateFloatAsState(
                targetValue = if (isDragging) 1f else 0f,
                animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMedium),
                label = "liquid-lens-lift",
            )

            // Subtle convex optical refraction of live blurred pixels behind the sliding lens (API 33+)
            val lensRefractionModifier = if (canRefract) {
                val refractStrengthPx = with(density) { (3.2f + 2.4f * dragLift).dp.toPx() }
                Modifier.drawBackdrop(
                    backdrop = backdrop,
                    shape = { lensShape },
                    effects = {
                        blur(10.dp.toPx())
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val optical = buildOpticalLensRenderEffect(
                                shader = lensShader,
                                widthPx = size.width,
                                heightPx = size.height,
                                cornerRadiusPx = size.height * 0.5f,
                                refractStrengthPx = refractStrengthPx,
                                isDark = colors.isDark,
                            )
                            if (optical != null) {
                                val previous = renderEffect
                                renderEffect = if (previous != null) {
                                    runCatching {
                                        AndroidRenderEffect.createChainEffect(
                                            optical.asAndroidRenderEffect(),
                                            previous.asAndroidRenderEffect(),
                                        ).asComposeRenderEffect()
                                    }.getOrElse { previous }
                                } else {
                                    optical
                                }
                            }
                        }
                    },
                )
            } else {
                Modifier
            }

            // Moving Monochrome Glass Lens animated purely on GPU RenderNode (0 layout passes)
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        val stretch = if (isDragging) dragStretch else dropletStretch.value
                        translationX = slotWidthPx * activeLensIndex
                        scaleX = 1f + (stretch * 0.12f) + (dragLift * 0.04f)
                        scaleY = 1f - (stretch * 0.05f) + (dragLift * 0.03f)
                    }
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(lensShape)
                    .then(lensRefractionModifier)
                    .background(
                        if (colors.isDark) {
                            Color.White.copy(alpha = 0.13f + 0.05f * dragLift)
                        } else {
                            Color.Black.copy(alpha = 0.08f + 0.04f * dragLift)
                        },
                        lensShape,
                    )
                    .border(
                        width = 0.75.dp,
                        color = if (colors.isDark) {
                            Color.White.copy(alpha = 0.18f + 0.10f * dragLift)
                        } else {
                            Color.Black.copy(alpha = 0.11f + 0.06f * dragLift)
                        },
                        shape = lensShape,
                    ),
            )

            Row(modifier = Modifier.fillMaxSize()) {
                VlessDockTabs.forEachIndexed { index, tab ->
                    val isSelected = index == activeSlot
                    val tintColor by animateColorAsState(
                        targetValue = when {
                            isSelected && colors.isDark -> Color.White
                            isSelected -> colors.onSurface
                            else -> colors.onSurfaceVariant
                        },
                        animationSpec = tween(140),
                        label = "dock-item-tint",
                    )
                    val interactionSource = remember { MutableInteractionSource() }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(lensShape)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                            ) { onSelectTab(index) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(tab.symbol),
                            contentDescription = tab.title,
                            tint = tintColor,
                            modifier = Modifier.size(19.dp),
                        )
                        Text(
                            text = tab.title,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = tintColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
