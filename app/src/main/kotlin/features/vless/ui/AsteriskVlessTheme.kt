// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.vless.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.RuntimeShader
import android.os.Build
import android.os.PowerManager
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.R
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.blur.Backdrop

@Immutable
data class AsteriskVlessColors(
    val isDark: Boolean,
    val connectedEmerald: Color,
    val onConnectedEmerald: Color,
    val rootBlue: Color,
    val onRootBlue: Color,
    val latencyAmber: Color,
    val onLatencyAmber: Color,
    val errorRed: Color,
    val onErrorRed: Color,
    val background: Color,
    val surfaceContainerLowest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val outline: Color,
    val outlineVariant: Color,
    val glassBorder: Color,
    val specularEdge: Color,
    val hairlineDivider: Color,
    val primaryContainer: Color = connectedEmerald.copy(alpha = 0.2f),
    val onPrimaryContainer: Color = connectedEmerald,
    val secondary: Color = rootBlue,
    val secondaryContainer: Color = surfaceContainerHigh,
    val onSecondaryContainer: Color = onSurface,
    val tertiaryContainer: Color = latencyAmber.copy(alpha = 0.2f),
    val onTertiaryContainer: Color = latencyAmber,
    val errorContainer: Color = errorRed.copy(alpha = 0.2f),
    val onErrorContainer: Color = errorRed,
    val surfaceContainerHighest: Color = surfaceContainerHigh,
    val surfaceBright: Color = surfaceContainerHigh,
)

private val FlagshipDarkColors = AsteriskVlessColors(
    isDark = true,
    connectedEmerald = Color(0xFFAAD0AB),
    onConnectedEmerald = Color(0xFF27472C),
    rootBlue = Color(0xFFB9C8DE),
    onRootBlue = Color(0xFF334153),
    latencyAmber = Color(0xFFFFB148),
    onLatencyAmber = Color(0xFF573500),
    errorRed = Color(0xFFFF716A),
    onErrorRed = Color(0xFF490005),
    background = Color(0xFF0C0E10),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF111416),
    surfaceContainer = Color(0xFF171A1D),
    surfaceContainerHigh = Color(0xFF1C2023),
    surfaceContainerHighest = Color(0xFF22262A),
    surfaceBright = Color(0xFF282D31),
    onSurface = Color(0xFFE2E6EB),
    onSurfaceVariant = Color(0xFFA8ABB0),
    outline = Color(0xFF72767B),
    outlineVariant = Color(0xFF44484D),
    glassBorder = Color(0x6644484D),
    specularEdge = Color(0x00FFFFFF),
    hairlineDivider = Color(0x5244484D),
    primaryContainer = Color(0xFF395A3D),
    onPrimaryContainer = Color(0xFFC7EDC7),
    secondary = Color(0xFFB9C8DE),
    secondaryContainer = Color(0xFF2E3C4E),
    onSecondaryContainer = Color(0xFFB1C0D6),
    tertiaryContainer = Color(0xFF4A2C00),
    onTertiaryContainer = Color(0xFFFFD699),
    errorContainer = Color(0xFF5A161A),
    onErrorContainer = Color(0xFFFFB3AD),
)

private val FlagshipLightColors = AsteriskVlessColors(
    isDark = false,
    connectedEmerald = Color(0xFF3C6943),
    onConnectedEmerald = Color(0xFFE9FFE6),
    rootBlue = Color(0xFF526073),
    onRootBlue = Color(0xFFF7F9FF),
    latencyAmber = Color(0xFF865400),
    onLatencyAmber = Color(0xFFFFF7F3),
    errorRed = Color(0xFFBA1B24),
    onErrorRed = Color(0xFFFFF7F6),
    background = Color(0xFFF9F9FC),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F3F7),
    surfaceContainer = Color(0xFFECEEF2),
    surfaceContainerHigh = Color(0xFFE6E8ED),
    surfaceContainerHighest = Color(0xFFDFE3E8),
    surfaceBright = Color(0xFFF9F9FC),
    onSurface = Color(0xFF2F3337),
    onSurfaceVariant = Color(0xFF5B5F64),
    outline = Color(0xFF777B80),
    outlineVariant = Color(0xFFAFB2B7),
    glassBorder = Color(0x66AFB2B7),
    specularEdge = Color(0x00FFFFFF),
    hairlineDivider = Color(0x40AFB2B7),
    primaryContainer = Color(0xFFBDEFBF),
    onPrimaryContainer = Color(0xFF2F5B37),
    secondary = Color(0xFF526073),
    secondaryContainer = Color(0xFFD4E4FA),
    onSecondaryContainer = Color(0xFF445365),
    tertiaryContainer = Color(0xFFF8A010),
    onTertiaryContainer = Color(0xFF4A2C00),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF570007),
)

private val FlagshipDarkMaterialScheme = darkColorScheme(
    primary = FlagshipDarkColors.connectedEmerald,
    onPrimary = FlagshipDarkColors.onConnectedEmerald,
    primaryContainer = FlagshipDarkColors.primaryContainer,
    onPrimaryContainer = FlagshipDarkColors.onPrimaryContainer,
    secondary = FlagshipDarkColors.secondary,
    onSecondary = FlagshipDarkColors.onRootBlue,
    secondaryContainer = FlagshipDarkColors.secondaryContainer,
    onSecondaryContainer = FlagshipDarkColors.onSecondaryContainer,
    tertiary = FlagshipDarkColors.latencyAmber,
    onTertiary = FlagshipDarkColors.onLatencyAmber,
    tertiaryContainer = FlagshipDarkColors.tertiaryContainer,
    onTertiaryContainer = FlagshipDarkColors.onTertiaryContainer,
    error = FlagshipDarkColors.errorRed,
    onError = FlagshipDarkColors.onErrorRed,
    errorContainer = FlagshipDarkColors.errorContainer,
    onErrorContainer = FlagshipDarkColors.onErrorContainer,
    background = FlagshipDarkColors.background,
    onBackground = FlagshipDarkColors.onSurface,
    surface = FlagshipDarkColors.background,
    onSurface = FlagshipDarkColors.onSurface,
    surfaceVariant = FlagshipDarkColors.surfaceContainerHighest,
    onSurfaceVariant = FlagshipDarkColors.onSurfaceVariant,
    surfaceContainerLowest = FlagshipDarkColors.surfaceContainerLowest,
    surfaceContainerLow = FlagshipDarkColors.surfaceContainerLow,
    surfaceContainer = FlagshipDarkColors.surfaceContainer,
    surfaceContainerHigh = FlagshipDarkColors.surfaceContainerHigh,
    surfaceContainerHighest = FlagshipDarkColors.surfaceContainerHighest,
    outline = FlagshipDarkColors.outline,
    outlineVariant = FlagshipDarkColors.outlineVariant,
)

private val FlagshipLightMaterialScheme = lightColorScheme(
    primary = FlagshipLightColors.connectedEmerald,
    onPrimary = FlagshipLightColors.onConnectedEmerald,
    primaryContainer = FlagshipLightColors.primaryContainer,
    onPrimaryContainer = FlagshipLightColors.onPrimaryContainer,
    secondary = FlagshipLightColors.secondary,
    onSecondary = FlagshipLightColors.onRootBlue,
    secondaryContainer = FlagshipLightColors.secondaryContainer,
    onSecondaryContainer = FlagshipLightColors.onSecondaryContainer,
    tertiary = FlagshipLightColors.latencyAmber,
    onTertiary = FlagshipLightColors.onLatencyAmber,
    tertiaryContainer = FlagshipLightColors.tertiaryContainer,
    onTertiaryContainer = FlagshipLightColors.onTertiaryContainer,
    error = FlagshipLightColors.errorRed,
    onError = FlagshipLightColors.onErrorRed,
    errorContainer = FlagshipLightColors.errorContainer,
    onErrorContainer = FlagshipLightColors.onErrorContainer,
    background = FlagshipLightColors.background,
    onBackground = FlagshipLightColors.onSurface,
    surface = FlagshipLightColors.background,
    onSurface = FlagshipLightColors.onSurface,
    surfaceVariant = FlagshipLightColors.surfaceContainerHighest,
    onSurfaceVariant = FlagshipLightColors.onSurfaceVariant,
    surfaceContainerLowest = FlagshipLightColors.surfaceContainerLowest,
    surfaceContainerLow = FlagshipLightColors.surfaceContainerLow,
    surfaceContainer = FlagshipLightColors.surfaceContainer,
    surfaceContainerHigh = FlagshipLightColors.surfaceContainerHigh,
    surfaceContainerHighest = FlagshipLightColors.surfaceContainerHighest,
    outline = FlagshipLightColors.outline,
    outlineVariant = FlagshipLightColors.outlineVariant,
)

@OptIn(ExperimentalTextApi::class)
val WixMadeforDisplayFamily: FontFamily = FontFamily(
    Font(
        resId = R.font.wix_madefor_display,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
        resId = R.font.wix_madefor_display,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
)

@OptIn(ExperimentalTextApi::class)
val InstrumentSansFamily: FontFamily = FontFamily(
    Font(
        resId = R.font.instrument_sans,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        resId = R.font.instrument_sans,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        resId = R.font.instrument_sans,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
        resId = R.font.instrument_sans,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
)

@OptIn(ExperimentalTextApi::class)
val SourceCodeProFamily: FontFamily = FontFamily(
    Font(
        resId = R.font.source_code_pro,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        resId = R.font.source_code_pro,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
)

private val AsteriskVlessTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = WixMadeforDisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = WixMadeforDisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = WixMadeforDisplayFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = WixMadeforDisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = InstrumentSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = InstrumentSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = InstrumentSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = InstrumentSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = InstrumentSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = InstrumentSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.45.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = InstrumentSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp,
    ),
)

private val AsteriskVlessShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

val VlessMonoStyle = TextStyle(
    fontFamily = SourceCodeProFamily,
    fontWeight = FontWeight.SemiBold,
    fontFeatureSettings = "tnum",
)

val VlessMonoSmallStyle = TextStyle(
    fontFamily = SourceCodeProFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 11.5.sp,
    lineHeight = 16.sp,
    fontFeatureSettings = "tnum",
)

val LocalVlessColors = staticCompositionLocalOf { FlagshipDarkColors }

/**
 * Stitch 8608726843549178542 Material 3 Expressive Dark theme (default polarity is always dark).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AsteriskVlessTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) FlagshipDarkColors else FlagshipLightColors
    val colorScheme = if (darkTheme) FlagshipDarkMaterialScheme else FlagshipLightMaterialScheme
    CompositionLocalProvider(LocalVlessColors provides palette) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            typography = AsteriskVlessTypography,
            shapes = AsteriskVlessShapes,
            content = content,
        )
    }
}

@Composable
fun rememberBatterySaverEnabled(): Boolean {
    val context = LocalContext.current
    val powerManager = remember(context) {
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }
    var powerSaveMode by remember(powerManager) {
        mutableStateOf(powerManager?.isPowerSaveMode == true)
    }
    DisposableEffect(context, powerManager) {
        if (powerManager == null) {
            return@DisposableEffect onDispose {}
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                powerSaveMode = powerManager.isPowerSaveMode
            }
        }
        val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(receiver, filter)
        }
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: IllegalArgumentException) {
            }
        }
    }
    return powerSaveMode
}

/**
 * Solid Material 3 tonal surface container replacing legacy translucent glass boxes.
 * Kept named [LiquidGlassSurface] for call-site compatibility across secondary dialogs.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    @Suppress("UNUSED_PARAMETER") backdrop: Backdrop? = null,
    @Suppress("UNUSED_PARAMETER") blurRadius: Dp = 0.dp,
    containerColor: Color = LocalVlessColors.current.surfaceContainer,
    @Suppress("UNUSED_PARAMETER") glassAlpha: Float = 1f,
    borderColor: Color = LocalVlessColors.current.outlineVariant.copy(alpha = 0.42f),
    borderWidth: Dp = 1.dp,
    @Suppress("UNUSED_PARAMETER") showSpecularEdge: Boolean = false,
    @Suppress("UNUSED_PARAMETER") batterySaverEnabled: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalVlessColors.current
    val resolvedFill = if (containerColor.alpha < 0.99f) {
        containerColor.compositeOver(colors.surfaceContainer)
    } else {
        containerColor
    }
    Surface(
        modifier = modifier,
        shape = shape,
        color = resolvedFill,
        border = if (borderWidth > 0.dp && borderColor.alpha > 0f) {
            BorderStroke(borderWidth, borderColor)
        } else {
            null
        },
    ) {
        Box(content = content)
    }
}

/**
 * Canonical Stitch Material 3 tonal card container.
 */
@Composable
fun M3TonalCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    containerColor: Color = LocalVlessColors.current.surfaceContainer,
    borderColor: Color = LocalVlessColors.current.outlineVariant.copy(alpha = 0.4f),
    borderWidth: Dp = 1.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val resolvedBorder = if (borderWidth > 0.dp && borderColor.alpha > 0f) {
        BorderStroke(borderWidth, borderColor)
    } else {
        null
    }
    if (onClick != null) {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = resolvedBorder,
            onClick = onClick,
        ) {
            Box(content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = resolvedBorder,
        ) {
            Box(content = content)
        }
    }
}

/**
 * Tinted Material 3 rounded-square icon badge matching Stitch Settings / Routing / Connect rows.
 */
@Composable
fun M3IconBadge(
    @DrawableRes iconRes: Int,
    tint: Color,
    containerColor: Color = tint.copy(alpha = 0.16f),
    size: Dp = 36.dp,
    iconSize: Dp = 19.dp,
    cornerRadius: Dp = 10.dp,
    containerShape: Shape? = null,
    contentDescription: String? = null,
) {
    val shape = containerShape ?: RoundedCornerShape(cornerRadius)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Compact Material 3 tonal status badge pill (e.g. `ROOT OK`, `0 FPS IDLE`, `TUNNEL`, `68 ms`).
 */
@Composable
fun M3StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    dotColor: Color? = null,
    borderColor: Color = Color.Transparent,
    mono: Boolean = false,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .then(
                if (borderColor.alpha > 0f) {
                    Modifier.border(BorderStroke(0.8.dp, borderColor), CircleShape)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
        Text(
            text = text,
            style = if (mono) {
                VlessMonoSmallStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            } else {
                MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, letterSpacing = 0.45.sp)
            },
            color = contentColor,
            maxLines = 1,
        )
    }
}

/**
 * Tactile press scale combined with real Material 3 ripple feedback.
 */
fun Modifier.tactilePressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.975f,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium),
        label = "tactile-press-scale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Clickable helper combining subtle Material 3 press scale with genuine Material ripple indication.
 */
fun Modifier.tactileClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.978f,
    onClick: () -> Unit,
): Modifier = composed {
    val colors = LocalVlessColors.current
    val interactionSource = remember { MutableInteractionSource() }
    this
        .tactilePressScale(
            interactionSource = interactionSource,
            enabled = enabled,
            pressedScale = pressedScale,
        )
        .clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = ripple(color = colors.connectedEmerald.copy(alpha = 0.28f)),
            onClick = onClick,
        )
}

/**
 * Lightweight single-slot rolling readout (avoids spawning N nested AnimatedContent state machines).
 */
@Composable
fun RollingTickerText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (slideInVertically(
                animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
                initialOffsetY = { it / 3 },
            ) + fadeIn(tween(130))) togetherWith
                (slideOutVertically(
                    animationSpec = tween(100),
                    targetOffsetY = { -it / 3 },
                ) + fadeOut(tween(90)))
        },
        modifier = modifier,
        label = "rolling-ticker",
    ) { value ->
        Text(
            text = value,
            style = style,
            color = color,
            maxLines = 1,
        )
    }
}

/**
 * One-shot perimeter sweep triggered only on state activation. Settles to 0 FPS idle.
 */
@Composable
fun OneShotRimSweep(
    triggerKey: Int,
    accentColor: Color,
    secondaryColor: Color,
    cornerRadius: Dp,
    batterySaverEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    if (triggerKey <= 0 || batterySaverEnabled) return
    val progress = remember { Animatable(0f) }

    LaunchedEffect(triggerKey) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing),
        )
    }

    val p = progress.value
    if (p <= 0f || p >= 1f) return

    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                RuntimeShader(
                    """
                    uniform float2 uSize;
                    uniform float uProgress;
                    uniform float uRadius;
                    uniform float4 uAccent;
                    uniform float4 uSecondary;
                    half4 main(float2 fragCoord) {
                        float2 halfSize = max(uSize * 0.5, float2(1.0));
                        float r = min(uRadius, min(halfSize.x, halfSize.y));
                        float2 q = abs(fragCoord - halfSize) - max(halfSize - float2(r), float2(0.0));
                        float sdf = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
                        float edgeDist = sdf / 4.5;
                        float edge = exp(-(edgeDist * edgeDist));
                        float2 dir = fragCoord - halfSize;
                        float angle = atan(dir.y, dir.x) / 6.2831853 + 0.5;
                        float sweepCenter = fract(uProgress * 1.15);
                        float dist = min(abs(angle - sweepCenter), 1.0 - abs(angle - sweepCenter));
                        float arcDist = dist * 5.2;
                        float arc = exp(-(arcDist * arcDist));
                        float fade = sin(uProgress * 3.14159265);
                        float t = clamp(dist * 3.0, 0.0, 1.0);
                        float4 col = mix(uAccent, uSecondary, t);
                        float alpha = clamp(edge * arc * fade * 0.85, 0.0, 1.0);
                        return half4(half3(col.rgb * alpha), half(alpha));
                    }
                    """.trimIndent(),
                )
            }.getOrNull()
        } else {
            null
        }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) {
        Canvas(modifier = modifier) {
            shader.setFloatUniform("uSize", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
            shader.setFloatUniform("uProgress", p)
            shader.setFloatUniform("uRadius", cornerRadius.toPx().coerceAtLeast(1f))
            shader.setFloatUniform("uAccent", accentColor.red, accentColor.green, accentColor.blue, accentColor.alpha)
            shader.setFloatUniform("uSecondary", secondaryColor.red, secondaryColor.green, secondaryColor.blue, secondaryColor.alpha)
            drawRect(brush = ShaderBrush(shader), size = Size(size.width, size.height))
        }
    } else {
        Canvas(modifier = modifier) {
            val alpha = kotlin.math.sin(p * kotlin.math.PI).toFloat() * 0.65f
            val r = cornerRadius.toPx()
            drawRoundRect(
                brush = Brush.sweepGradient(
                    0f to accentColor.copy(alpha = alpha),
                    0.35f to secondaryColor.copy(alpha = alpha * 0.55f),
                    0.7f to Color.Transparent,
                    1f to accentColor.copy(alpha = alpha),
                ),
                cornerRadius = CornerRadius(r, r),
                style = Stroke(width = 2.dp.toPx()),
            )
        }
    }
}

/**
 * Exact Stitch Material 3 Expressive primary toggle switch (`52dp × 32dp`, checkmark inside thumb).
 */
@Composable
fun AppleCapsuleSwitch(
    checked: Boolean,
    isConnecting: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVlessColors.current
    val density = LocalDensity.current
    val interactionSource = remember { MutableInteractionSource() }
    val trackColor by animateColorAsState(
        targetValue = when {
            checked -> colors.connectedEmerald
            isConnecting -> colors.primaryContainer
            else -> colors.surfaceContainerHighest
        },
        animationSpec = tween(200),
        label = "hero-m3-switch-track",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            checked || isConnecting -> colors.connectedEmerald
            else -> colors.outline
        },
        animationSpec = tween(200),
        label = "hero-m3-switch-border",
    )
    val thumbProgress by animateFloatAsState(
        targetValue = if (checked || isConnecting) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "hero-m3-switch-progress",
    )
    val thumbSize by animateDpAsState(
        targetValue = if (checked || isConnecting) 24.dp else 16.dp,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMedium),
        label = "hero-m3-switch-thumb-size",
    )
    val startOffsetPx = with(density) { 6.dp.toPx() }
    val endOffsetPx = with(density) { 22.dp.toPx() }
    val thumbOffsetY = (28.dp - thumbSize) / 2f

    Box(
        modifier = modifier
            .width(56.dp)
            .height(34.dp)
            .tactilePressScale(
                interactionSource = interactionSource,
                enabled = !isConnecting,
                pressedScale = 0.94f,
            )
            .clip(CircleShape)
            .background(trackColor)
            .border(width = 2.dp, color = borderColor, shape = CircleShape)
            .clickable(
                enabled = !isConnecting,
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = colors.connectedEmerald),
                onClick = onToggle,
            )
            .padding(2.dp),
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    translationX = startOffsetPx + (endOffsetPx - startOffsetPx) * thumbProgress
                    translationY = with(density) { (thumbOffsetY - 1.dp).coerceAtLeast(0.dp).toPx() }
                }
                .size(thumbSize)
                .clip(CircleShape)
                .background(
                    when {
                        isConnecting -> colors.onConnectedEmerald
                        checked -> colors.onConnectedEmerald
                        else -> colors.outline
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            when {
                isConnecting -> CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    color = colors.connectedEmerald,
                    strokeWidth = 2.dp,
                )
                checked -> Icon(
                    painter = painterResource(R.drawable.ic_ms_check_bold),
                    contentDescription = "Connected",
                    tint = colors.connectedEmerald,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

/**
 * Exact Stitch Material 3 Expressive list switch (`52dp × 32dp`, 2dp border when off, checkmark thumb).
 */
@Composable
fun VlessM3Switch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVlessColors.current
    val density = LocalDensity.current
    val interactionSource = remember { MutableInteractionSource() }
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.connectedEmerald else colors.surfaceContainerHighest,
        animationSpec = tween(200),
        label = "m3-switch-track",
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) colors.connectedEmerald else colors.outline,
        animationSpec = tween(200),
        label = "m3-switch-border",
    )
    val thumbProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "m3-switch-progress",
    )
    val thumbSize by animateDpAsState(
        targetValue = if (checked) 24.dp else 16.dp,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium),
        label = "m3-switch-thumb",
    )
    val startPx = with(density) { 6.dp.toPx() }
    val endPx = with(density) { 22.dp.toPx() }
    val thumbOffsetY = (28.dp - thumbSize) / 2f

    Box(
        modifier = modifier
            .width(52.dp)
            .height(32.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(
                width = 2.dp,
                color = borderColor,
                shape = CircleShape,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = colors.connectedEmerald),
                onClick = { onCheckedChange(!checked) },
            )
            .padding(2.dp),
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    translationX = startPx + (endPx - startPx) * thumbProgress
                    translationY = with(density) { thumbOffsetY.toPx() }
                }
                .size(thumbSize)
                .clip(CircleShape)
                .background(if (checked) colors.onConnectedEmerald else colors.outline),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    painter = painterResource(R.drawable.ic_ms_check_bold),
                    contentDescription = null,
                    tint = colors.connectedEmerald,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

/**
 * One-shot Material 3 Expressive staggered entrance (fade + slideY + spring scale).
 * Settles immediately to 0 FPS idle once complete (zero ongoing GPU/battery cost).
 */
fun Modifier.m3StaggerEnter(
    index: Int,
    batterySaverEnabled: Boolean = false,
): Modifier = composed {
    if (batterySaverEnabled) return@composed this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        val staggerMs = (index.coerceIn(0, 8) * 38L)
        if (staggerMs > 0L) delay(staggerMs)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
        )
    }
    val p = progress.value
    if (p >= 0.999f) {
        this
    } else {
        graphicsLayer {
            alpha = p.coerceIn(0f, 1f)
            translationY = (1f - p) * 14.dp.toPx()
            val s = 0.975f + 0.025f * p
            scaleX = s
            scaleY = s
        }
    }
}
