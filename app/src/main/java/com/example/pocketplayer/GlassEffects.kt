package com.example.pocketplayer

import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil

internal enum class GlassStyle(
    val label: String,
    val description: String
) {
    FROSTED("Frosted", "20dp soft blur · dark OLED frosted tint"),
    CLEAR("Clear", "0dp center · SDF liquid-glass rim lens"),
    BLUR("Blur", "32dp pure blur · vivid 1.18× contrast"),
    LIQUID("Liquid", "12dp soft blur · vivid 1.28× · edge lens")
}

private const val GLASS_PREFS_NAME = "pocketplayer_glass_prefs"
private const val KEY_MINI_PLAYER_GLASS_STYLE = "mini_player_glass_style"

internal fun loadGlassStyle(context: Context): GlassStyle {
    val saved = context
        .getSharedPreferences(GLASS_PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_MINI_PLAYER_GLASS_STYLE, null)
    return GlassStyle.entries.firstOrNull { it.name == saved } ?: GlassStyle.FROSTED
}

internal fun saveGlassStyle(context: Context, style: GlassStyle) {
    context
        .getSharedPreferences(GLASS_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_MINI_PLAYER_GLASS_STYLE, style.name)
        .apply()
}

internal class GlassBackdropState(
    val backdropLayer: GraphicsLayer
) {
    // Plain mutable holders updated in onGloballyPositioned (never read in composition phase).
    var sourceRootOffset: Offset = Offset.Zero
    var sourceSize: IntSize = IntSize.Zero

    // Read strictly inside drawWithContent to trigger draw-only realignment without recomposition.
    val layoutVersion = mutableIntStateOf(0)
}

private class TargetOffsetHolder {
    var rootOffset: Offset = Offset.Zero
}

private class GlassEffectCache {
    var style: GlassStyle? = null
    var widthPx: Int = -1
    var heightPx: Int = -1
    var cornerRadiusPx: Float = -1f
    var densityValue: Float = -1f
    var composeEffect: androidx.compose.ui.graphics.RenderEffect? = null
    var runtimeShader: Any? = null // Holds android.graphics.RuntimeShader on API 33+ only.
    var liquidRuntimeShader: Any? = null // Holds android.graphics.RuntimeShader for LIQUID on API 33+ only.
    var colorMatrix: android.graphics.ColorMatrix? = null
    var colorFilter: android.graphics.ColorMatrixColorFilter? = null
    var liquidColorMatrix: android.graphics.ColorMatrix? = null
    var liquidColorFilter: android.graphics.ColorMatrixColorFilter? = null
    var bleedPx: Int = 0
}

private class GlassStrokeCache(
    val frostedWidthPx: Float,
    val frostedStroke: Stroke,
    val clearOuterWidthPx: Float,
    val clearOuterStroke: Stroke,
    val clearInnerWidthPx: Float,
    val clearInnerStroke: Stroke,
    val blurWidthPx: Float,
    val blurStroke: Stroke,
    val liquidWidthPx: Float,
    val liquidStroke: Stroke,
    val frostedBlurPx: Float,
    val clearRefractionMarginPx: Float,
    val pureBlurPx: Float,
    val liquidBlurPx: Float,
    val liquidRefractionMarginPx: Float
)

internal val LocalGlassStyle = compositionLocalOf { GlassStyle.FROSTED }
internal val LocalGlassBackdropState = staticCompositionLocalOf<GlassBackdropState?> { null }

// Hoisted AMOLED glass overlays & rims to avoid per-frame allocations.
private val FrostedWhiteOverlay = Color.White.copy(alpha = 0.08f)
private val FrostedBlackOverlay = Color.Black.copy(alpha = 0.25f)
private val FrostedFallbackFill = Color(0xD8101015)
private val FrostedShadowAmbient = Color.Black.copy(alpha = 0.55f)
private val FrostedShadowSpot = Color.Black.copy(alpha = 0.65f)

private val ClearScrimOverlay = Color.Black.copy(alpha = 0.12f)
private val ClearFallbackScrim = Color.Black.copy(alpha = 0.20f)
private val ClearInnerBevelColor = Color.Black.copy(alpha = 0.28f)

private val BlurScrimOverlay = Color.Black.copy(alpha = 0.18f)
private val BlurFallbackFill = Color(0xCC0E0E14)

private val LiquidScrimOverlay = Color.Black.copy(alpha = 0.08f)
private val LiquidFallbackScrim = Color.Black.copy(alpha = 0.24f)

private val FrostedRimBrush = Brush.verticalGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.28f),
        Color.White.copy(alpha = 0.08f)
    )
)

private val ClearOuterSpecularRimBrush = Brush.linearGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.60f),
        Color.White.copy(alpha = 0.14f),
        Color.White.copy(alpha = 0.42f)
    ),
    start = Offset.Zero,
    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
)

private val BlurFadingRimBrush = Brush.verticalGradient(
    colorStops = arrayOf(
        0.0f to Color.White.copy(alpha = 0.28f),
        0.35f to Color.Transparent,
        0.65f to Color.Transparent,
        1.0f to Color.White.copy(alpha = 0.20f)
    )
)

private val LiquidRimBrush = Brush.verticalGradient(
    colorStops = arrayOf(
        0.0f to Color.White.copy(alpha = 0.62f),
        0.45f to Color.White.copy(alpha = 0.18f),
        0.55f to Color.White.copy(alpha = 0.18f),
        1.0f to Color.White.copy(alpha = 0.48f)
    )
)

private val GlassPickerAccent = Color.White
private val GlassClearIconScrim = Color.Black.copy(alpha = 0.12f)

private val LiquidGlassCardFill = Color(0xB8101014)
private val LiquidGlassPanelFill = Color(0xCC0E0E12)
private val LiquidGlassPanelElevatedFill = Color(0xDA121216)
private val LiquidGlassRowFill = Color.White.copy(alpha = 0.055f)
private val LiquidGlassRowActiveFill = Color.White.copy(alpha = 0.12f)
private val LiquidGlassCardRim = Brush.verticalGradient(
    listOf(Color.White.copy(alpha = 0.32f), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.20f))
)
private val LiquidGlassRowRim = Color.White.copy(alpha = 0.18f)
private val LiquidGlassRowActiveRim = Color.White.copy(alpha = 0.32f)
private val LiquidGlassPanelRim = Brush.verticalGradient(
    listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.16f))
)
private val LiquidGlassPillFill = Color.White.copy(alpha = 0.08f)
private val LiquidGlassPillSelectedFill = Color.White.copy(alpha = 0.16f)
private val LiquidGlassPillRim = Color.White.copy(alpha = 0.18f)
private val LiquidGlassPillSelectedRim = Color.White.copy(alpha = 0.34f)
private val LiquidGlassInputFill = Color.White.copy(alpha = 0.035f)
private val LiquidGlassInputRim = Color.White.copy(alpha = 0.20f)

internal fun Modifier.liquidGlassCard(shape: Shape): Modifier =
    clip(shape).background(LiquidGlassCardFill).border(0.8.dp, LiquidGlassCardRim, shape)

internal fun Modifier.liquidGlassRow(shape: Shape, isActive: Boolean): Modifier =
    clip(shape)
        .background(if (isActive) LiquidGlassRowActiveFill else LiquidGlassRowFill)
        .border(if (isActive) 0.9.dp else 0.7.dp, if (isActive) LiquidGlassRowActiveRim else LiquidGlassRowRim, shape)

internal fun Modifier.liquidGlassPill(shape: Shape, isSelected: Boolean): Modifier =
    clip(shape)
        .background(if (isSelected) LiquidGlassPillSelectedFill else LiquidGlassPillFill)
        .border(0.75.dp, if (isSelected) LiquidGlassPillSelectedRim else LiquidGlassPillRim, shape)

internal fun Modifier.liquidGlassInput(shape: Shape): Modifier =
    clip(shape).background(LiquidGlassInputFill).border(0.75.dp, LiquidGlassInputRim, shape)

internal fun Modifier.liquidGlassPanel(shape: Shape, elevated: Boolean = false): Modifier =
    clip(shape)
        .background(if (elevated) LiquidGlassPanelElevatedFill else LiquidGlassPanelFill)
        .border(0.8.dp, LiquidGlassPanelRim, shape)

private const val MAX_BLUR_BLEED_PX = 120
private const val BLUR_SATURATION_FACTOR = 1.18f
private const val LIQUID_BLUR_SATURATION_FACTOR = 1.28f

private const val LIQUID_GLASS_AGSL = """
uniform shader content;
uniform float2 size;
uniform float cornerRadius;
uniform float refractionMargin;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 fragCoord) {
    float2 safeSize = max(size, float2(1.0));
    float2 maxCoord = max(safeSize - float2(1.0), float2(0.0));
    float2 halfSize = safeSize * 0.5;
    float minHalf = max(min(halfSize.x, halfSize.y), 0.0);
    float r = clamp(cornerRadius, 0.0, minHalf);
    float margin = clamp(refractionMargin, 0.001, max(minHalf * 0.62, 0.001));

    float2 p = fragCoord - halfSize;
    float dist = sdRoundedBox(p, halfSize, r);

    // Keep the center crystal clear (0dp blur, no distortion).
    float inwardDist = -dist;
    if (inwardDist >= margin) {
        return content.eval(clamp(fragCoord, float2(0.0), maxCoord));
    }

    float eps = 1.0;
    float gx = sdRoundedBox(p + float2(eps, 0.0), halfSize, r) -
               sdRoundedBox(p - float2(eps, 0.0), halfSize, r);
    float gy = sdRoundedBox(p + float2(0.0, eps), halfSize, r) -
               sdRoundedBox(p - float2(0.0, eps), halfSize, r);
    float2 grad = float2(gx, gy);
    float gLen = length(grad);
    float2 normal = gLen > 0.0001 ? (grad / gLen) : float2(0.0);

    float edgeDepth = clamp(inwardDist, 0.0, margin);
    float t = clamp(1.0 - (edgeDepth / margin), 0.0, 1.0);
    float lens = smoothstep(0.0, 1.0, t);
    float curve = lens * lens;

    float2 refractOffset = -normal * (curve * margin * 0.42);
    float2 samplePos = clamp(fragCoord + refractOffset, float2(0.0), maxCoord);

    // Subtle edge-only dispersion to enhance the liquid glass meniscus.
    float2 dispOffset = normal * (curve * margin * 0.045);
    float2 rPos = clamp(samplePos - dispOffset, float2(0.0), maxCoord);
    float2 bPos = clamp(samplePos + dispOffset, float2(0.0), maxCoord);

    half4 baseSample = content.eval(samplePos);
    half rChan = content.eval(rPos).r;
    half bChan = content.eval(bPos).b;

    float sheenMask = smoothstep(0.60, 1.0, t);
    float lightDot = clamp(dot(normal, float2(-0.55, -0.835)) * 0.5 + 0.5, 0.0, 1.0);
    float spec = sheenMask * (0.04 + 0.09 * lightDot);

    float3 rgb = float3(float(rChan), float(baseSample.g), float(bChan)) + float3(spec);
    rgb = clamp(rgb, float3(0.0), float3(1.0));
    return half4(half(rgb.r), half(rgb.g), half(rgb.b), baseSample.a);
}
"""

private const val LIQUID_HYBRID_GLASS_AGSL = """
uniform shader content;
uniform float2 size;
uniform float2 contentOffset;
uniform float cornerRadius;
uniform float refractionMargin;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 fragCoord) {
    float2 safeSize = max(size, float2(1.0));
    float2 safeOffset = max(contentOffset, float2(0.0));
    float2 fullSize = safeSize + safeOffset * 2.0;
    float2 maxBufferCoord = max(fullSize - float2(1.0), float2(0.0));

    float2 halfSize = safeSize * 0.5;
    float minHalf = max(min(halfSize.x, halfSize.y), 0.0);
    float r = clamp(cornerRadius, 0.0, minHalf);
    float margin = clamp(refractionMargin, 0.001, max(minHalf * 0.62, 0.001));

    float2 localCoord = fragCoord - safeOffset;
    float2 p = localCoord - halfSize;
    float dist = sdRoundedBox(p, halfSize, r);

    float inwardDist = -dist;
    if (inwardDist >= margin) {
        return content.eval(clamp(fragCoord, float2(0.0), maxBufferCoord));
    }

    float eps = 1.0;
    float gx = sdRoundedBox(p + float2(eps, 0.0), halfSize, r) -
               sdRoundedBox(p - float2(eps, 0.0), halfSize, r);
    float gy = sdRoundedBox(p + float2(0.0, eps), halfSize, r) -
               sdRoundedBox(p - float2(0.0, eps), halfSize, r);
    float2 grad = float2(gx, gy);
    float gLen = length(grad);
    float2 normal = gLen > 0.0001 ? (grad / gLen) : float2(0.0);

    float edgeDepth = clamp(inwardDist, 0.0, margin);
    float t = clamp(1.0 - (edgeDepth / margin), 0.0, 1.0);
    float lens = smoothstep(0.0, 1.0, t);
    float curve = lens * lens;

    float2 refractOffset = -normal * (curve * margin * 0.58);
    float2 samplePos = clamp(fragCoord + refractOffset, float2(0.0), maxBufferCoord);

    float2 dispOffset = normal * (curve * margin * 0.06);
    float2 rPos = clamp(samplePos - dispOffset, float2(0.0), maxBufferCoord);
    float2 bPos = clamp(samplePos + dispOffset, float2(0.0), maxBufferCoord);

    half4 baseSample = content.eval(samplePos);
    half rChan = content.eval(rPos).r;
    half bChan = content.eval(bPos).b;

    float sheenMask = smoothstep(0.58, 1.0, t);
    float verticalAlign = abs(normal.y);
    float topBias = clamp(-normal.y * 0.5 + 0.5, 0.0, 1.0);
    float spec = sheenMask * verticalAlign * (0.04 + 0.08 * topBias);

    float3 rgb = float3(float(rChan), float(baseSample.g), float(bChan)) + float3(spec);
    rgb = clamp(rgb, float3(0.0), float3(1.0));
    return half4(half(rgb.r), half(rgb.g), half(rgb.b), baseSample.a);
}
"""

@RequiresApi(Build.VERSION_CODES.S)
private object GlassEffectApi31 {
    fun createFrostedEffect(radiusPx: Float): androidx.compose.ui.graphics.RenderEffect {
        val safeRadius = radiusPx.coerceAtLeast(1f)
        return android.graphics.RenderEffect
            .createBlurEffect(safeRadius, safeRadius, android.graphics.Shader.TileMode.CLAMP)
            .asComposeRenderEffect()
    }

    fun createPureBlurEffect(
        radiusPx: Float,
        cache: GlassEffectCache
    ): androidx.compose.ui.graphics.RenderEffect {
        val safeRadius = radiusPx.coerceAtLeast(1f)
        val matrix = cache.colorMatrix ?: android.graphics.ColorMatrix().apply {
            setSaturation(BLUR_SATURATION_FACTOR)
        }.also { cache.colorMatrix = it }
        val filter = cache.colorFilter ?: android.graphics.ColorMatrixColorFilter(matrix)
            .also { cache.colorFilter = it }
        val blurEffect = android.graphics.RenderEffect.createBlurEffect(
            safeRadius,
            safeRadius,
            android.graphics.Shader.TileMode.CLAMP
        )
        val colorEffect = android.graphics.RenderEffect.createColorFilterEffect(filter)
        return android.graphics.RenderEffect
            .createChainEffect(colorEffect, blurEffect)
            .asComposeRenderEffect()
    }

    fun createLiquidBlurColorEffect(
        radiusPx: Float,
        cache: GlassEffectCache
    ): android.graphics.RenderEffect {
        val safeRadius = radiusPx.coerceAtLeast(1f)
        val matrix = cache.liquidColorMatrix ?: android.graphics.ColorMatrix().apply {
            setSaturation(LIQUID_BLUR_SATURATION_FACTOR)
        }.also { cache.liquidColorMatrix = it }
        val filter = cache.liquidColorFilter ?: android.graphics.ColorMatrixColorFilter(matrix)
            .also { cache.liquidColorFilter = it }
        val blurEffect = android.graphics.RenderEffect.createBlurEffect(
            safeRadius,
            safeRadius,
            android.graphics.Shader.TileMode.CLAMP
        )
        val colorEffect = android.graphics.RenderEffect.createColorFilterEffect(filter)
        return android.graphics.RenderEffect.createChainEffect(colorEffect, blurEffect)
    }

    fun createLiquidFallbackEffect(
        radiusPx: Float,
        cache: GlassEffectCache
    ): androidx.compose.ui.graphics.RenderEffect =
        createLiquidBlurColorEffect(radiusPx, cache).asComposeRenderEffect()
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object GlassEffectApi33 {
    fun createClearEffect(
        cache: GlassEffectCache,
        widthPx: Int,
        heightPx: Int,
        cornerRadiusPx: Float,
        refractionMarginPx: Float
    ): androidx.compose.ui.graphics.RenderEffect {
        val shader = (cache.runtimeShader as? android.graphics.RuntimeShader)
            ?: android.graphics.RuntimeShader(LIQUID_GLASS_AGSL).also { cache.runtimeShader = it }
        val safeW = widthPx.coerceAtLeast(1).toFloat()
        val safeH = heightPx.coerceAtLeast(1).toFloat()
        val minHalf = minOf(safeW, safeH) * 0.5f
        val safeRadius = cornerRadiusPx.coerceIn(0f, minHalf)
        val adaptiveMaxMargin = (minHalf * 0.62f).coerceAtLeast(1f)
        val safeMargin = refractionMarginPx.coerceIn(1f, adaptiveMaxMargin)
        shader.setFloatUniform("size", safeW, safeH)
        shader.setFloatUniform("cornerRadius", safeRadius)
        shader.setFloatUniform("refractionMargin", safeMargin)
        return android.graphics.RenderEffect
            .createRuntimeShaderEffect(shader, "content")
            .asComposeRenderEffect()
    }

    fun createLiquidEffect(
        cache: GlassEffectCache,
        widthPx: Int,
        heightPx: Int,
        bleedPx: Int,
        cornerRadiusPx: Float,
        refractionMarginPx: Float,
        blurRadiusPx: Float
    ): androidx.compose.ui.graphics.RenderEffect {
        val shader = (cache.liquidRuntimeShader as? android.graphics.RuntimeShader)
            ?: android.graphics.RuntimeShader(LIQUID_HYBRID_GLASS_AGSL).also { cache.liquidRuntimeShader = it }
        val safeW = widthPx.coerceAtLeast(1).toFloat()
        val safeH = heightPx.coerceAtLeast(1).toFloat()
        val safeBleed = bleedPx.coerceAtLeast(0).toFloat()
        val minHalf = minOf(safeW, safeH) * 0.5f
        val safeRadius = cornerRadiusPx.coerceIn(0f, minHalf)
        val adaptiveMaxMargin = (minHalf * 0.62f).coerceAtLeast(1f)
        val safeMargin = refractionMarginPx.coerceIn(1f, adaptiveMaxMargin)
        // Snapshot all shader uniforms BEFORE createRuntimeShaderEffect.
        shader.setFloatUniform("size", safeW, safeH)
        shader.setFloatUniform("contentOffset", safeBleed, safeBleed)
        shader.setFloatUniform("cornerRadius", safeRadius)
        shader.setFloatUniform("refractionMargin", safeMargin)
        val blurAndColor = GlassEffectApi31.createLiquidBlurColorEffect(blurRadiusPx, cache)
        val shaderEffect = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content")
        return android.graphics.RenderEffect
            .createChainEffect(shaderEffect, blurAndColor)
            .asComposeRenderEffect()
    }
}

@Composable
internal fun rememberGlassBackdropState(): GlassBackdropState {
    val backdropLayer = rememberGraphicsLayer()
    return remember(backdropLayer) { GlassBackdropState(backdropLayer) }
}

internal fun Modifier.glassBackdropSource(state: GlassBackdropState): Modifier = this
    .onGloballyPositioned { coords ->
        val rootOffset = coords.positionInRoot()
        val newSize = coords.size
        if (rootOffset != state.sourceRootOffset || newSize != state.sourceSize) {
            state.sourceRootOffset = rootOffset
            state.sourceSize = newSize
            state.layoutVersion.intValue++
        }
    }
    .drawWithContent {
        val w = size.width.toInt()
        val h = size.height.toInt()
        if (w > 0 && h > 0) {
            state.backdropLayer.record(size = IntSize(w, h)) {
                drawRect(Color.Black)
                this@drawWithContent.drawContent()
            }
            drawLayer(state.backdropLayer)
        } else {
            drawContent()
        }
    }

internal fun Modifier.glassOuterShadow(style: GlassStyle, shape: Shape): Modifier =
    if (style == GlassStyle.FROSTED) {
        this.shadow(
            elevation = 10.dp,
            shape = shape,
            clip = false,
            ambientColor = FrostedShadowAmbient,
            spotColor = FrostedShadowSpot
        )
    } else {
        this
    }

@Composable
internal fun rememberClearTextShadow(style: GlassStyle): Shadow? {
    if (style != GlassStyle.CLEAR && style != GlassStyle.LIQUID) return null
    val density = LocalDensity.current
    return remember(density) {
        with(density) {
            Shadow(
                color = Color.Black.copy(alpha = 0.45f),
                offset = Offset(0f, 1.dp.toPx()),
                blurRadius = 2.dp.toPx()
            )
        }
    }
}

internal fun Modifier.clearGlassIconScrim(style: GlassStyle, shape: Shape): Modifier =
    if (style == GlassStyle.CLEAR || style == GlassStyle.LIQUID) {
        this.background(GlassClearIconScrim, shape)
    } else {
        this
    }

internal fun Modifier.experimentalGlassBackdrop(
    style: GlassStyle,
    shape: Shape,
    cornerRadius: Dp
): Modifier = composed {
    val backdropState = LocalGlassBackdropState.current
    val density = LocalDensity.current
    val localBackdropLayer = rememberGraphicsLayer()
    val effectCache = remember { GlassEffectCache() }
    val targetHolder = remember { TargetOffsetHolder() }
    val targetLayoutVersion = remember { mutableIntStateOf(0) }

    val strokes = remember(density) {
        with(density) {
            val frostedW = 1.dp.toPx()
            val clearOuterW = 1.dp.toPx()
            val clearInnerW = 0.9.dp.toPx()
            val blurW = 0.7.dp.toPx()
            val liquidW = 0.95.dp.toPx()
            GlassStrokeCache(
                frostedWidthPx = frostedW,
                frostedStroke = Stroke(width = frostedW),
                clearOuterWidthPx = clearOuterW,
                clearOuterStroke = Stroke(width = clearOuterW),
                clearInnerWidthPx = clearInnerW,
                clearInnerStroke = Stroke(width = clearInnerW),
                blurWidthPx = blurW,
                blurStroke = Stroke(width = blurW),
                liquidWidthPx = liquidW,
                liquidStroke = Stroke(width = liquidW),
                frostedBlurPx = 20.dp.toPx(),
                clearRefractionMarginPx = 12.dp.toPx(),
                pureBlurPx = 32.dp.toPx(),
                liquidBlurPx = 12.dp.toPx(),
                liquidRefractionMarginPx = 16.dp.toPx()
            )
        }
    }
    val requestedCornerPx = remember(density, cornerRadius) {
        with(density) { cornerRadius.toPx() }
    }

    fun updateEffect(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val safeCornerPx = minOf(requestedCornerPx, w * 0.5f, h * 0.5f).coerceAtLeast(0f)
        val sizeIndependent = style == GlassStyle.FROSTED || style == GlassStyle.BLUR
        if (sizeIndependent && effectCache.style == style && effectCache.densityValue == density.density) {
            effectCache.widthPx = w
            effectCache.heightPx = h
            return
        }

        run {
            val needsCacheUpdate = effectCache.style != style ||
                effectCache.widthPx != w ||
                effectCache.heightPx != h ||
                effectCache.cornerRadiusPx != safeCornerPx ||
                effectCache.densityValue != density.density

            if (needsCacheUpdate) {
                effectCache.style = style
                effectCache.widthPx = w
                effectCache.heightPx = h
                effectCache.cornerRadiusPx = safeCornerPx
                effectCache.densityValue = density.density
                when (style) {
                    GlassStyle.FROSTED -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            effectCache.composeEffect = GlassEffectApi31.createFrostedEffect(strokes.frostedBlurPx)
                            effectCache.bleedPx = ceil(strokes.frostedBlurPx).toInt().coerceIn(0, MAX_BLUR_BLEED_PX)
                        } else {
                            effectCache.composeEffect = null
                            effectCache.bleedPx = 0
                        }
                    }

                    GlassStyle.CLEAR -> {
                        effectCache.bleedPx = 0
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            effectCache.composeEffect = GlassEffectApi33.createClearEffect(
                                cache = effectCache,
                                widthPx = w,
                                heightPx = h,
                                cornerRadiusPx = safeCornerPx,
                                refractionMarginPx = strokes.clearRefractionMarginPx
                            )
                        } else {
                            effectCache.composeEffect = null
                        }
                    }

                    GlassStyle.BLUR -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            effectCache.composeEffect = GlassEffectApi31.createPureBlurEffect(
                                radiusPx = strokes.pureBlurPx,
                                cache = effectCache
                            )
                            effectCache.bleedPx = ceil(strokes.pureBlurPx).toInt().coerceIn(0, MAX_BLUR_BLEED_PX)
                        } else {
                            effectCache.composeEffect = null
                            effectCache.bleedPx = 0
                        }
                    }

                    GlassStyle.LIQUID -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val bleed = ceil(strokes.liquidBlurPx).toInt().coerceIn(0, MAX_BLUR_BLEED_PX)
                            effectCache.bleedPx = bleed
                            effectCache.composeEffect = GlassEffectApi33.createLiquidEffect(
                                cache = effectCache,
                                widthPx = w,
                                heightPx = h,
                                bleedPx = bleed,
                                cornerRadiusPx = safeCornerPx,
                                refractionMarginPx = strokes.liquidRefractionMarginPx,
                                blurRadiusPx = strokes.liquidBlurPx
                            )
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            effectCache.bleedPx = ceil(strokes.liquidBlurPx).toInt().coerceIn(0, MAX_BLUR_BLEED_PX)
                            effectCache.composeEffect = GlassEffectApi31.createLiquidFallbackEffect(
                                radiusPx = strokes.liquidBlurPx,
                                cache = effectCache
                            )
                        } else {
                            effectCache.composeEffect = null
                            effectCache.bleedPx = 0
                        }
                    }
                }
            }

        }
    }

    SideEffect { updateEffect(effectCache.widthPx, effectCache.heightPx) }
    this
        .clip(shape)
        .onSizeChanged { updateEffect(it.width, it.height) }
        .onGloballyPositioned { coords ->
            val rootOffset = coords.positionInRoot()
            if (rootOffset != targetHolder.rootOffset) {
                targetHolder.rootOffset = rootOffset
                targetLayoutVersion.intValue++
            }
        }
        .drawWithContent {
            // Observe geometry changes without invalidating composition.
            val sourceVersion = backdropState?.layoutVersion?.intValue ?: 0
            val localVersion = targetLayoutVersion.intValue
            @Suppress("UNUSED_EXPRESSION")
            sourceVersion + localVersion
            val w = size.width.toInt()
            val h = size.height.toInt()
            if (w <= 0 || h <= 0) {
                drawContent()
                return@drawWithContent
            }
            val safeCornerPx = minOf(requestedCornerPx, size.width * 0.5f, size.height * 0.5f)
                .coerceAtLeast(0f)
            val srcLayer = backdropState?.backdropLayer
            val srcSize = srcLayer?.size ?: IntSize.Zero
            if (backdropState != null &&
                srcLayer != null &&
                srcSize.width > 0 &&
                srcSize.height > 0 &&
                (style == GlassStyle.CLEAR || effectCache.composeEffect != null)
            ) {
                val bleedPx = effectCache.bleedPx
                val layerW = w + bleedPx * 2
                val layerH = h + bleedPx * 2
                if (layerW > 0 && layerH > 0) {
                    val offsetX = targetHolder.rootOffset.x - backdropState.sourceRootOffset.x
                    val offsetY = targetHolder.rootOffset.y - backdropState.sourceRootOffset.y
                    if (localBackdropLayer.renderEffect !== effectCache.composeEffect) {
                        localBackdropLayer.renderEffect = effectCache.composeEffect
                    }
                    localBackdropLayer.clip = false
                    localBackdropLayer.record(size = IntSize(layerW, layerH)) {
                        drawRect(Color.Black)
                        translate(
                            left = -(offsetX - bleedPx.toFloat()),
                            top = -(offsetY - bleedPx.toFloat())
                        ) {
                            drawLayer(srcLayer)
                        }
                    }
                    translate(left = -bleedPx.toFloat(), top = -bleedPx.toFloat()) {
                        drawLayer(localBackdropLayer)
                    }
                }
            } else {
                when (style) {
                    GlassStyle.FROSTED -> drawRect(FrostedFallbackFill)
                    GlassStyle.CLEAR -> drawRect(ClearFallbackScrim)
                    GlassStyle.BLUR -> drawRect(BlurFallbackFill)
                    GlassStyle.LIQUID -> drawRect(LiquidFallbackScrim)
                }
            }

            // Glass tints / scrims for AMOLED contrast.
            when (style) {
                GlassStyle.FROSTED -> {
                    drawRect(FrostedWhiteOverlay)
                    drawRect(FrostedBlackOverlay)
                }

                GlassStyle.CLEAR -> {
                    drawRect(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            ClearScrimOverlay
                        } else {
                            ClearFallbackScrim
                        }
                    )
                }

                GlassStyle.BLUR -> {
                    drawRect(BlurScrimOverlay)
                }

                GlassStyle.LIQUID -> {
                    drawRect(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            LiquidScrimOverlay
                        } else {
                            LiquidFallbackScrim
                        }
                    )
                }
            }

            // Glass borders & specular rims.
            when (style) {
                GlassStyle.FROSTED -> {
                    val bw = strokes.frostedWidthPx
                    val half = bw * 0.5f
                    drawRoundRect(
                        brush = FrostedRimBrush,
                        topLeft = Offset(half, half),
                        size = Size((size.width - bw).coerceAtLeast(0f), (size.height - bw).coerceAtLeast(0f)),
                        cornerRadius = CornerRadius((safeCornerPx - half).coerceAtLeast(0f)),
                        style = strokes.frostedStroke
                    )
                }

                GlassStyle.CLEAR -> {
                    val outerW = strokes.clearOuterWidthPx
                    val outerHalf = outerW * 0.5f
                    drawRoundRect(
                        brush = ClearOuterSpecularRimBrush,
                        topLeft = Offset(outerHalf, outerHalf),
                        size = Size((size.width - outerW).coerceAtLeast(0f), (size.height - outerW).coerceAtLeast(0f)),
                        cornerRadius = CornerRadius((safeCornerPx - outerHalf).coerceAtLeast(0f)),
                        style = strokes.clearOuterStroke
                    )
                    val innerW = strokes.clearInnerWidthPx
                    val innerInset = outerW + innerW * 0.5f
                    drawRoundRect(
                        color = ClearInnerBevelColor,
                        topLeft = Offset(innerInset, innerInset),
                        size = Size(
                            (size.width - innerInset * 2f).coerceAtLeast(0f),
                            (size.height - innerInset * 2f).coerceAtLeast(0f)
                        ),
                        cornerRadius = CornerRadius((safeCornerPx - innerInset).coerceAtLeast(0f)),
                        style = strokes.clearInnerStroke
                    )
                }

                GlassStyle.BLUR -> {
                    val bw = strokes.blurWidthPx
                    val half = bw * 0.5f
                    drawRoundRect(
                        brush = BlurFadingRimBrush,
                        topLeft = Offset(half, half),
                        size = Size((size.width - bw).coerceAtLeast(0f), (size.height - bw).coerceAtLeast(0f)),
                        cornerRadius = CornerRadius((safeCornerPx - half).coerceAtLeast(0f)),
                        style = strokes.blurStroke
                    )
                }

                GlassStyle.LIQUID -> {
                    val bw = strokes.liquidWidthPx
                    val half = bw * 0.5f
                    drawRoundRect(
                        brush = LiquidRimBrush,
                        topLeft = Offset(half, half),
                        size = Size((size.width - bw).coerceAtLeast(0f), (size.height - bw).coerceAtLeast(0f)),
                        cornerRadius = CornerRadius((safeCornerPx - half).coerceAtLeast(0f)),
                        style = strokes.liquidStroke
                    )
                }
            }

            drawContent()
        }
}

@Composable
internal fun GlassStyleSettingsButton(
    visible: Boolean = true,
    bottomOffset: Dp = 0.dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isFloating = bottomOffset > 0.dp
    val animatedBottom by animateDpAsState(
        targetValue = bottomOffset,
        animationSpec = tween(180),
        label = "glassSettingsOffset"
    )
    AnimatedVisibility(
        visible = visible,
        modifier = if (isFloating) {
            modifier
                .navigationBarsPadding()
                .padding(end = 16.dp, bottom = animatedBottom)
        } else {
            modifier
        },
        enter = fadeIn(tween(160)) + scaleIn(tween(160), initialScale = 0.85f),
        exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.85f)
    ) {
        val interaction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(34.dp)
                .liquidClickable(
                    interactionSource = interaction,
                    shape = CircleShape,
                    type = LiquidType.ICON,
                    onClick = onClick
                )
                .liquidGlassPanel(CircleShape, elevated = true),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = PocketIcons.Settings,
                contentDescription = "Glass style settings",
                tint = Color.White.copy(alpha = 0.86f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
internal fun GlassStylePickerOverlay(
    visible: Boolean,
    selectedStyle: GlassStyle,
    bottomOffset: Dp,
    checkingUpdate: Boolean,
    updateStatus: String,
    onAppUpdate: () -> Unit,
    onSelect: (GlassStyle) -> Unit,
    onScan: () -> Unit,
    onPick: () -> Unit,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(120))
    ) {
        val outsideInteraction = remember { MutableInteractionSource() }
        val cardInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.16f))
                .clickable(
                    interactionSource = outsideInteraction,
                    indication = null,
                    onClick = onDismiss
                )
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = bottomOffset)
                    .liquidGlassPanel(RoundedCornerShape(22.dp), elevated = true)
                    .clickable(
                        interactionSource = cardInteraction,
                        indication = null,
                        onClick = {}
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Glass Style",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "API ${Build.VERSION.SDK_INT}",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .liquidClickable(
                                shape = CircleShape,
                                type = LiquidType.ICON,
                                onClick = onDismiss
                            )
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = PocketIcons.Close,
                            contentDescription = "Close",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .liquidClickable(shape = CircleShape, type = LiquidType.PILL, onClick = onScan)
                            .liquidGlassPill(CircleShape, false)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(PocketIcons.Refresh, contentDescription = "Scan", tint = Color.White, modifier = Modifier.size(15.dp))
                        Text("Scan", color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                    Row(
                        modifier = Modifier
                            .liquidClickable(shape = CircleShape, type = LiquidType.PILL, onClick = onPick)
                            .liquidGlassPill(CircleShape, false)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(PocketIcons.FolderOpen, contentDescription = "Pick", tint = Color.White, modifier = Modifier.size(15.dp))
                        Text("Pick", color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    GlassStyle.entries.forEach { option ->
                        val selected = option == selectedStyle
                        val labelColor by animateColorAsState(
                            targetValue = if (selected) GlassPickerAccent else Color.White.copy(alpha = 0.72f),
                            animationSpec = tween(160),
                            label = "glassChipText_${option.name}"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .liquidClickable(
                                    shape = CircleShape,
                                    type = LiquidType.PILL,
                                    onClick = { onSelect(option) }
                                )
                                .liquidGlassPill(CircleShape, isSelected = selected)
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = option.label,
                                color = labelColor,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                val fallbackNote = when {
                    selectedStyle == GlassStyle.CLEAR && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ->
                        " · fallback (AGSL needs API 33+)"
                    selectedStyle == GlassStyle.LIQUID && Build.VERSION.SDK_INT < Build.VERSION_CODES.S ->
                        " · fallback (blur/AGSL need API 31+/33+)"
                    selectedStyle == GlassStyle.LIQUID && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ->
                        " · fallback (AGSL needs API 33+)"
                    (selectedStyle == GlassStyle.FROSTED || selectedStyle == GlassStyle.BLUR) &&
                        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ->
                        " · fallback (blur needs API 31+)"
                    else -> ""
                }
                Text(
                    text = selectedStyle.description + fallbackNote,
                    color = Color.White.copy(alpha = 0.62f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1
                )

                Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.10f)))
                val updateShape = RoundedCornerShape(14.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(updateShape)
                        .background(Color.Black)
                        .border(Dp.Hairline, Color.White.copy(alpha = 0.28f), updateShape)
                        .clickable(enabled = !checkingUpdate, role = Role.Button, onClick = onAppUpdate)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("App Update", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        Text(updateStatus, color = Color.White.copy(alpha = 0.70f), style = MaterialTheme.typography.labelSmall)
                    }
                    if (checkingUpdate) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(PocketIcons.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
