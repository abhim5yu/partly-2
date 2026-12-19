package com.partspicker.app

import android.content.Context
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * Base "how clear is the nav" value (0 = a little white veil for legibility, 1 = clearest).
 * Provided once at the app root from the saved setting.
 */
val LocalNavTransparency = compositionLocalOf { 0.5f }

// ---------------------------------------------------------------------------------------------
// Glass style (all the extra settings-screen sliders). Every field is 0..1 unless noted.
// Kept in its own tiny store so it needs no changes to the ViewModel/Storage.
// ---------------------------------------------------------------------------------------------

data class GlassStyle(
    val blur: Float = 0f,            // 0..40 dp of real blur on the backdrop (Android 13+)
    val radius: Float = 1f,          // 0 = square, 1 = full pill
    val borderOpacity: Float = 1f,
    val shadow: Float = 0.58f,       // 0..24 dp
    val tint: Float = 0f,            // -1 black .. 0 neutral .. +1 white
    val grain: Float = 0f,           // 0..15 %
    val refraction: Float = 0.57f,   // edge bend strength, 0..28 dp
    val specular: Float = 0.7f,
    val thickness: Float = 0f,       // inner edge shading
    val chromatic: Float = 0.5f,     // colour split at the rim
    val compact: Float = 0.5f,       // button height / padding
    val margin: Float = 0f,          // extra bottom offset, 0..40 dp
    val spacing: Float = 0.5f,       // gap between icon and label
    val shimmer: Boolean = false,    // light flare follows the finger
    val activeTabStyle: Float = 0.5f  // strength of the selected navigation item treatment
)

object GlassStyleStore {
    var style by mutableStateOf(GlassStyle())
    private var loaded = false
    private const val FILE = "glass_style"

    fun ensureLoaded(ctx: Context) {
        if (loaded) return
        loaded = true
        val p = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val d = GlassStyle()
        style = GlassStyle(
            blur = p.getFloat("blur", d.blur),
            radius = p.getFloat("radius", d.radius),
            borderOpacity = p.getFloat("borderOpacity", d.borderOpacity),
            shadow = p.getFloat("shadow", d.shadow),
            tint = p.getFloat("tint", d.tint),
            grain = p.getFloat("grain", d.grain),
            refraction = p.getFloat("refraction", d.refraction),
            specular = p.getFloat("specular", d.specular),
            thickness = p.getFloat("thickness", d.thickness),
            chromatic = p.getFloat("chromatic", d.chromatic),
            compact = p.getFloat("compact", d.compact),
            margin = p.getFloat("margin", d.margin),
            spacing = p.getFloat("spacing", d.spacing),
            shimmer = p.getBoolean("shimmer", d.shimmer),
            activeTabStyle = p.getFloat("activeTabStyle", d.activeTabStyle)
        )
    }

    fun save(ctx: Context) {
        val s = style
        ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putFloat("blur", s.blur)
            .putFloat("radius", s.radius)
            .putFloat("borderOpacity", s.borderOpacity)
            .putFloat("shadow", s.shadow)
            .putFloat("tint", s.tint)
            .putFloat("grain", s.grain)
            .putFloat("refraction", s.refraction)
            .putFloat("specular", s.specular)
            .putFloat("thickness", s.thickness)
            .putFloat("chromatic", s.chromatic)
            .putFloat("compact", s.compact)
            .putFloat("margin", s.margin)
            .putFloat("spacing", s.spacing)
            .putBoolean("shimmer", s.shimmer)
            .putFloat("activeTabStyle", s.activeTabStyle)
            .apply()
    }
}

/** The current glass style (loads the saved one on first use). */
@Composable
fun glassStyle(): GlassStyle {
    val ctx = LocalContext.current
    remember(ctx) { GlassStyleStore.ensureLoaded(ctx); true }
    return GlassStyleStore.style
}

/** Text/icon colour chosen by the glass for readability (null = use the normal theme text). */
val LocalGlassContent = compositionLocalOf<Color?> { null }

private fun Color.mulAlpha(f: Float): Color = copy(alpha = (alpha * f).coerceIn(0f, 1f))

// ---------------------------------------------------------------------------------------------
// Backdrop capture
// ---------------------------------------------------------------------------------------------

/**
 * The screen content that sits BEHIND the glass. A screen records its scrolling content into
 * [layer] with [glassBackdropSource]; [GlassPill] then redraws that same layer through an AGSL
 * shader, which is what produces the actual refraction.
 */
class GlassBackdrop internal constructor(val layer: GraphicsLayer) {
    /** Where the recorded content's top-left sits in the window (px). */
    var origin by mutableStateOf(Offset.Zero)
}

@Composable
fun rememberGlassBackdrop(): GlassBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdrop(layer) }
}

/** Null = no backdrop available here, so [GlassPill] uses its non-refractive fallback. */
val LocalGlassBackdrop = compositionLocalOf<GlassBackdrop?> { null }

/**
 * Marks the content that should appear behind the glass. It still draws normally; it is also
 * recorded into the backdrop layer. Must NOT contain the glass itself (that would feed back).
 */
fun Modifier.glassBackdropSource(backdrop: GlassBackdrop): Modifier = this
    .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
    .drawWithContent {
        backdrop.layer.record { this@drawWithContent.drawContent() }
        drawLayer(backdrop.layer)
    }

/**
 * AGSL (Android 13+). The backdrop arrives as `content` (already blurred if the Blur slider is
 * up). Inside a rounded-rect SDF of the pill:
 *  - near the edge, sample coordinates are pulled inward along the SDF normal with a smoothstep
 *    falloff, so the content behind visibly bends/magnifies at the rim (a convex-lens bezel);
 *  - the centre is left undistorted;
 *  - R, G and B are sampled at slightly different strengths (chromatic aberration);
 *  - a thin white specular line follows edges facing up-left (strong) / down-right (weak);
 *  - optional inner edge shading (thickness) and fine grain.
 */
private const val GLASS_AGSL = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float bend;
uniform float rimW;
uniform float specK;
uniform float thick;
uniform float ca;
uniform float grain;

float sdf(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

half4 main(float2 coord) {
    float2 hs = size * 0.5;
    float2 p = coord - hs;
    float d = sdf(p, hs, radius);
    float depth = max(-d, 0.0);
    float t = clamp(1.0 - depth / bend, 0.0, 1.0);
    float k = t * t * (3.0 - 2.0 * t);

    float e = 0.75;
    float2 g = float2(
        sdf(p + float2(e, 0.0), hs, radius) - sdf(p - float2(e, 0.0), hs, radius),
        sdf(p + float2(0.0, e), hs, radius) - sdf(p - float2(0.0, e), hs, radius)
    );
    float gl = length(g);
    g = gl > 0.0001 ? g / gl : float2(0.0, 0.0);

    float shift = k * bend * 0.9;
    float2 hi = size - float2(1.0, 1.0);
    float2 s0 = clamp(coord - g * shift, float2(0.0, 0.0), hi);
    float2 s1 = clamp(coord - g * shift * (1.0 + 0.14 * ca), float2(0.0, 0.0), hi);
    float2 s2 = clamp(coord - g * shift * (1.0 + 0.28 * ca), float2(0.0, 0.0), hi);
    half4 a = content.eval(s0);
    half4 b = content.eval(s1);
    half4 c2 = content.eval(s2);
    half3 rgb = half3(a.r, b.g, c2.b);

    float inner = 1.0 - smoothstep(0.0, bend, depth);
    rgb = rgb * half(1.0 - 0.35 * thick * inner);

    float band = 1.0 - smoothstep(0.0, rimW, depth);
    float2 L = normalize(float2(-0.6, -0.8));
    float sp = band * (0.75 * pow(max(dot(g, L), 0.0), 2.0) + 0.30 * pow(max(dot(g, -L), 0.0), 2.0)) * specK;
    rgb = rgb + half3(sp);

    float n = fract(sin(dot(coord, float2(12.9898, 78.233))) * 43758.5453);
    rgb = rgb + half3((n - 0.5) * grain);

    rgb = clamp(rgb, half3(0.0), half3(1.0));
    return half4(rgb, a.a);
}
"""

/**
 * Real refraction of the backdrop, Android 13+ only (RuntimeShader). If the shader fails to
 * compile on some device, falls back to [fallback].
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun Modifier.refractiveBackdrop(
    backdrop: GlassBackdrop,
    style: GlassStyle,
    fallback: Color,
    veil: Color
): Modifier {
    val shader = remember { runCatching { RuntimeShader(GLASS_AGSL) }.getOrNull() }
    val refractLayer = rememberGraphicsLayer()
    var pos by remember { mutableStateOf(Offset.Zero) }
    if (shader == null) return this.background(fallback)

    return this
        .onGloballyPositioned { pos = it.positionInRoot() }
        .drawBehind {
            val w = size.width
            val h = size.height
            shader.setFloatUniform("size", w, h)
            shader.setFloatUniform("radius", minOf(w, h) * style.radius * 0.5f)
            shader.setFloatUniform("bend", maxOf(1f, style.refraction * 28.dp.toPx()))
            shader.setFloatUniform("rimW", 1.6.dp.toPx())
            shader.setFloatUniform("specK", style.specular * 1.4f)
            shader.setFloatUniform("thick", style.thickness)
            shader.setFloatUniform("ca", style.chromatic)
            shader.setFloatUniform("grain", style.grain * 0.15f)
            val lens = RenderEffect.createRuntimeShaderEffect(shader, "content")
            val blurPx = style.blur * 40.dp.toPx()
            val effect = if (blurPx >= 0.5f) {
                // blur first (inner), then refract the blurred backdrop (outer)
                RenderEffect.createChainEffect(
                    lens,
                    RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                )
            } else lens
            refractLayer.renderEffect = effect.asComposeRenderEffect()
            refractLayer.record {
                val o = pos - backdrop.origin
                translate(-o.x, -o.y) { drawLayer(backdrop.layer) }
            }
            drawLayer(refractLayer)
            drawRect(veil)
        }
}

/**
 * Floating glass capsule for navigation controls only (never for cards or lists).
 *
 * Android 13+ with a backdrop provided: the content behind is actually refracted by an AGSL
 * shader (see [GLASS_AGSL]), with optional real blur, a thin specular rim and a float shadow.
 *
 * Otherwise (older Android, or a screen that provides no backdrop): NOT refraction and no blur.
 * A plain translucent pill with the same rim and shadow, so it stays legible.
 */
@Composable
fun GlassPill(
    modifier: Modifier = Modifier,
    transparency: Float = LocalNavTransparency.current,
    applyMargin: Boolean = true,
    content: @Composable () -> Unit
) {
    val c = LocalAppColors.current
    val style = glassStyle()
    val dark = c.bg.luminance() < 0.5f
    val t = transparency.coerceIn(0f, 1f)
    val shape = RoundedCornerShape(percent = (style.radius * 50f).roundToInt().coerceIn(0, 50))

    val tintAbs = abs(style.tint)
    val tintColor = if (style.tint < 0f) Color.Black else Color.White
    val base = if (dark) Color(0xFF1B1814) else Color.White
    val fallbackFill = lerp(base, tintColor, tintAbs)
        .copy(alpha = (0.78f - 0.64f * t + 0.12f * tintAbs).coerceIn(0f, 1f))
    val veilAlpha = ((0.16f - 0.12f * t) * (if (dark && style.tint >= 0f) 0.5f else 1f) + tintAbs * 0.35f)
        .coerceIn(0f, 1f)
    val veil = tintColor.copy(alpha = veilAlpha)

    val ba = style.borderOpacity
    val rim = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.70f else 1f).mulAlpha(ba),
            Color.White.copy(alpha = if (dark) 0.10f else 0.25f).mulAlpha(ba),
            (if (dark) Color.White.copy(alpha = 0.22f) else c.text.copy(alpha = 0.14f)).mulAlpha(ba)
        )
    )

    val activePreset = NAV_PRESETS.firstOrNull { it.style == style }?.name
    val neon = activePreset == "Neon Glow"
    val oled = activePreset == "OLED Obsidian"
    val matte = activePreset == "Solid Matte"
    val brutal = activePreset == "Neo-Brutalist"
    val solidFill = when {
        neon -> Color(0xFF141210)
        oled -> Color.Black
        matte -> Color(0xFF24211E)
        else -> null
    }
    // Choose content contrast from the actual solid preset fill first; tint alone
    // is not enough for presets such as Neon Glow, OLED Obsidian and Solid Matte.
    val textColor = when {
        solidFill != null && solidFill.luminance() < 0.5f -> Color(0xFFF5F1EA)
        solidFill != null -> Color(0xFF1B1814)
        style.tint > 0.35f -> Color(0xFF1B1814)
        style.tint < -0.35f -> Color(0xFFF5F1EA)
        else -> c.text
    }

    val backdrop = LocalGlassBackdrop.current
    val glassFill: Modifier = when {
        solidFill != null || brutal -> Modifier.background(solidFill ?: fallbackFill)
        backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
            Modifier.refractiveBackdrop(backdrop, style, fallbackFill, veil)
        else -> Modifier.background(fallbackFill)
    }

    var touch by remember { mutableStateOf<Offset?>(null) }
    val shimmerMod: Modifier = if (style.shimmer) {
        Modifier
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        touch = e.changes.firstOrNull { it.pressed }?.position
                    }
                }
            }
            .drawWithContent {
                drawContent()
                val p = touch
                if (p != null) {
                    val r = size.height * 1.1f
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color.White.copy(alpha = 0.38f), Color.Transparent),
                            center = p,
                            radius = r
                        ),
                        radius = r,
                        center = p
                    )
                }
            }
    } else Modifier

    Box(
        modifier
            .then(if (applyMargin) Modifier.padding(bottom = (style.margin * 40f).dp) else Modifier)
            .then(
                if (neon) Modifier.drawBehind {
                    drawRoundRect(
                        color = Color(0x55FF6B35),
                        topLeft = Offset(-3.dp.toPx(), 3.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(size.width + 6.dp.toPx(), size.height + 7.dp.toPx()),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2f)
                    )
                } else if (brutal) Modifier.drawBehind {
                    drawRoundRect(
                        color = Color(0x99000000),
                        topLeft = Offset(4.dp.toPx(), 4.dp.toPx()),
                        size = size,
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(if (style.radius < 0.5f) 8.dp.toPx() else size.height / 2f)
                    )
                } else Modifier.lift(shape, (style.shadow * 24f).dp)
            )
            .clip(shape)
            .then(glassFill)
            .then(
                when {
                    neon -> Modifier.border(1.5.dp, Color(0xFFFF6B35), shape)
                    brutal -> Modifier.border(2.dp, c.text, shape)
                    ba > 0.01f -> Modifier.border(1.dp, rim, shape)
                    else -> Modifier
                }
            )
            .then(shimmerMod)
            .padding(5.dp)
    ) {
        CompositionLocalProvider(LocalGlassContent provides textColor) {
            content()
        }
    }
}

/** A button inside a [GlassPill]: springs down and lights up while pressed. */
@Composable
fun GlassButton(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier, active: Boolean = false, showLabel: Boolean = true) {
    val c = LocalAppColors.current
    val style = glassStyle()
    val dark = c.bg.luminance() < 0.5f
    val content = LocalGlassContent.current ?: c.text
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "glassScale"
    )
    val glow by animateFloatAsState(targetValue = if (pressed) 1f else 0f, label = "glassGlow")
    Row(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(PillShape)
            .background(
                (if (content.luminance() > 0.5f) Color.Black else Color.White).copy(
                    alpha = if (active) (0.10f + style.activeTabStyle * 0.24f)
                    else glow * (if (dark) 0.16f else 0.55f)
                ),
                PillShape
            )
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .height(maxOf(48f, 40f + 16f * style.compact).dp)
            .padding(start = (8f + 16f * style.compact).dp, end = (12f + 16f * style.compact).dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((4f + 12f * style.spacing).dp)
    ) {
        Icon(icon, contentDescription = label, tint = content, modifier = Modifier.size(20.dp))
        if (showLabel) Text(label, color = content, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

// ---------------------------------------------------------------------------------------------
// Settings card
// ---------------------------------------------------------------------------------------------

@Composable
private fun PreviewWallpaper(index: Int) {
    val c = LocalAppColors.current
    val fg = when (index) {
        2 -> Color(0xFF1B1814)
        else -> Color.White
    }
    val bg: Modifier = when (index) {
        0 -> Modifier.background(Brush.horizontalGradient(listOf(c.accent, Color(0xFF6C8CFF), c.success)))
        1 -> Modifier.background(Color(0xFF0E0E0E))
        2 -> Modifier.background(Color(0xFFF4F1EA))
        else -> Modifier.background(Brush.verticalGradient(listOf(Color(0xFFFFB36B), Color(0xFF8E54E9))))
    }
    Box(Modifier.fillMaxSize().then(bg), contentAlignment = Alignment.Center) {
        if (index == 3) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(Color(0xFFFFF1C9)))
        }
        Text(
            "13A010101 · 13A010102 · 13A010103",
            color = fg.copy(alpha = 0.9f),
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            softWrap = false
        )
    }
}

private data class NavPreset(
    val name: String,
    val category: String,
    val transparency: Float,
    val style: GlassStyle
)

private val NAV_PRESETS = listOf(
    NavPreset("Clear", "Glass", 0.94f, GlassStyle(blur = 0f, radius = 1f, borderOpacity = 0.82f, shadow = 0.30f, refraction = 0.72f, specular = 0.72f, thickness = 0.12f, chromatic = 0.25f, compact = 0.55f, margin = 0.10f, spacing = 0.48f, activeTabStyle = 0.42f)),
    NavPreset("Frosted", "Glass", 0.58f, GlassStyle(blur = 0.48f, radius = 1f, borderOpacity = 0.90f, shadow = 0.48f, tint = 0.18f, grain = 0.10f, refraction = 0.34f, specular = 0.62f, thickness = 0.28f, chromatic = 0.10f, compact = 0.52f, margin = 0.12f, spacing = 0.50f, activeTabStyle = 0.58f)),
    NavPreset("Smoked", "Glass", 0.42f, GlassStyle(blur = 0.38f, radius = 1f, borderOpacity = 0.68f, shadow = 0.62f, tint = -0.62f, grain = 0.18f, refraction = 0.48f, specular = 0.48f, thickness = 0.52f, chromatic = 0.16f, compact = 0.50f, margin = 0.14f, spacing = 0.48f, activeTabStyle = 0.72f)),
    NavPreset("Liquid Glass", "Glass", 0.76f, GlassStyle(blur = 0.22f, radius = 1f, borderOpacity = 1f, shadow = 0.46f, tint = 0.08f, grain = 0.04f, refraction = 0.94f, specular = 1f, thickness = 0.22f, chromatic = 0.72f, compact = 0.58f, margin = 0.08f, spacing = 0.58f, shimmer = true, activeTabStyle = 0.80f)),
    NavPreset("Aurora Tint", "Ambient", 0.70f, GlassStyle(blur = 0.58f, radius = 1f, borderOpacity = 0.76f, shadow = 0.52f, tint = 0.36f, grain = 0.16f, refraction = 0.42f, specular = 0.82f, thickness = 0.18f, chromatic = 0.58f, compact = 0.54f, margin = 0.12f, spacing = 0.52f, shimmer = true, activeTabStyle = 0.86f)),
    NavPreset("Acrylic Noise", "Glass", 0.66f, GlassStyle(blur = 0.62f, radius = 0.88f, borderOpacity = 0.82f, shadow = 0.44f, tint = 0.10f, grain = 0.88f, refraction = 0.26f, specular = 0.58f, thickness = 0.24f, chromatic = 0.18f, compact = 0.48f, margin = 0.10f, spacing = 0.48f, activeTabStyle = 0.52f)),
    NavPreset("Prism Edge", "Glass", 0.72f, GlassStyle(blur = 0.30f, radius = 1f, borderOpacity = 1f, shadow = 0.50f, tint = 0.02f, grain = 0.06f, refraction = 0.86f, specular = 1f, thickness = 0.34f, chromatic = 1f, compact = 0.56f, margin = 0.10f, spacing = 0.54f, activeTabStyle = 0.92f)),
    NavPreset("Solid Matte", "Solid", 0.08f, GlassStyle(blur = 0f, radius = 0.78f, borderOpacity = 0.22f, shadow = 0.24f, tint = -0.12f, grain = 0f, refraction = 0f, specular = 0.08f, thickness = 0.08f, chromatic = 0f, compact = 0.48f, margin = 0.08f, spacing = 0.48f, activeTabStyle = 0.36f)),
    NavPreset("OLED Obsidian", "Solid", 0.02f, GlassStyle(blur = 0f, radius = 1f, borderOpacity = 0.34f, shadow = 0.16f, tint = -0.92f, grain = 0f, refraction = 0f, specular = 0.04f, thickness = 0.12f, chromatic = 0f, compact = 0.50f, margin = 0.06f, spacing = 0.50f, activeTabStyle = 0.90f)),
    NavPreset("Neomorphic", "Solid", 0.04f, GlassStyle(blur = 0f, radius = 0.92f, borderOpacity = 0.12f, shadow = 0.88f, tint = 0.22f, grain = 0f, refraction = 0f, specular = 0.20f, thickness = 0.52f, chromatic = 0f, compact = 0.52f, margin = 0.10f, spacing = 0.54f, activeTabStyle = 0.46f)),
    NavPreset("Neo-Brutalist", "Solid", 0f, GlassStyle(blur = 0f, radius = 0.18f, borderOpacity = 1f, shadow = 0.90f, tint = -0.04f, grain = 0f, refraction = 0f, specular = 0.10f, thickness = 0f, chromatic = 0f, compact = 0.42f, margin = 0.06f, spacing = 0.44f, activeTabStyle = 1f)),
    NavPreset("Ceramic", "Solid", 0.12f, GlassStyle(blur = 0f, radius = 0.82f, borderOpacity = 0.48f, shadow = 0.42f, tint = 0.28f, grain = 0.02f, refraction = 0f, specular = 0.48f, thickness = 0.24f, chromatic = 0f, compact = 0.58f, margin = 0.12f, spacing = 0.52f, activeTabStyle = 0.54f)),
    NavPreset("Paper", "Solid", 0.18f, GlassStyle(blur = 0f, radius = 0.62f, borderOpacity = 0.26f, shadow = 0.18f, tint = 0.52f, grain = 0.20f, refraction = 0f, specular = 0.10f, thickness = 0.06f, chromatic = 0f, compact = 0.46f, margin = 0.08f, spacing = 0.44f, activeTabStyle = 0.28f)),
    NavPreset("Brushed Metal", "Solid", 0.20f, GlassStyle(blur = 0f, radius = 0.72f, borderOpacity = 0.72f, shadow = 0.38f, tint = -0.18f, grain = 0.48f, refraction = 0.08f, specular = 0.78f, thickness = 0.42f, chromatic = 0.10f, compact = 0.50f, margin = 0.10f, spacing = 0.50f, activeTabStyle = 0.66f)),
    NavPreset("Leather", "Solid", 0.14f, GlassStyle(blur = 0f, radius = 0.72f, borderOpacity = 0.38f, shadow = 0.60f, tint = -0.32f, grain = 0.72f, refraction = 0f, specular = 0.12f, thickness = 0.24f, chromatic = 0f, compact = 0.52f, margin = 0.10f, spacing = 0.52f, activeTabStyle = 0.42f)),
    NavPreset("Neon Glow", "Ambient", 0.56f, GlassStyle(blur = 0.22f, radius = 1f, borderOpacity = 1f, shadow = 1f, tint = -0.34f, grain = 0.08f, refraction = 0.18f, specular = 1f, thickness = 0.08f, chromatic = 0.82f, compact = 0.54f, margin = 0.12f, spacing = 0.56f, shimmer = true, activeTabStyle = 1f)),
    NavPreset("Spotlight", "Ambient", 0.64f, GlassStyle(blur = 0.34f, radius = 1f, borderOpacity = 0.84f, shadow = 0.74f, tint = 0.08f, grain = 0.02f, refraction = 0.36f, specular = 0.92f, thickness = 0.18f, chromatic = 0.28f, compact = 0.54f, margin = 0.10f, spacing = 0.52f, shimmer = true, activeTabStyle = 0.94f)),
    NavPreset("Pulse Dot", "Ambient", 0.50f, GlassStyle(blur = 0.20f, radius = 1f, borderOpacity = 0.72f, shadow = 0.46f, tint = 0.02f, grain = 0f, refraction = 0.20f, specular = 0.54f, thickness = 0.10f, chromatic = 0.16f, compact = 0.44f, margin = 0.08f, spacing = 0.42f, activeTabStyle = 1f)),
    NavPreset("Outline", "Solid", 0.92f, GlassStyle(blur = 0f, radius = 0.82f, borderOpacity = 1f, shadow = 0.12f, tint = 0f, grain = 0f, refraction = 0f, specular = 0.18f, thickness = 0f, chromatic = 0f, compact = 0.48f, margin = 0.08f, spacing = 0.48f, activeTabStyle = 0.76f)),
    NavPreset("Minimal Dock", "Layout", 0.70f, GlassStyle(blur = 0.08f, radius = 1f, borderOpacity = 0.18f, shadow = 0.20f, tint = 0f, grain = 0f, refraction = 0.12f, specular = 0.18f, thickness = 0.04f, chromatic = 0f, compact = 0.20f, margin = 0.34f, spacing = 0.22f, activeTabStyle = 0.26f)),
    NavPreset("Split Action", "Layout", 0.62f, GlassStyle(blur = 0.28f, radius = 0.82f, borderOpacity = 0.62f, shadow = 0.48f, tint = 0.08f, grain = 0.04f, refraction = 0.28f, specular = 0.52f, thickness = 0.18f, chromatic = 0.12f, compact = 0.40f, margin = 0.18f, spacing = 0.86f, activeTabStyle = 0.72f)),
    NavPreset("Scroll-Shrink", "Layout", 0.66f, GlassStyle(blur = 0.24f, radius = 1f, borderOpacity = 0.72f, shadow = 0.38f, tint = 0.04f, grain = 0f, refraction = 0.24f, specular = 0.44f, thickness = 0.12f, chromatic = 0.10f, compact = 0.12f, margin = 0.22f, spacing = 0.34f, activeTabStyle = 0.62f)),
    NavPreset("Expanding Pill", "Layout", 0.74f, GlassStyle(blur = 0.32f, radius = 1f, borderOpacity = 0.90f, shadow = 0.52f, tint = 0.12f, grain = 0.02f, refraction = 0.46f, specular = 0.68f, thickness = 0.18f, chromatic = 0.22f, compact = 0.86f, margin = 0.12f, spacing = 0.78f, shimmer = true, activeTabStyle = 0.88f)),
    NavPreset("Full-Width Docked", "Layout", 0.44f, GlassStyle(blur = 0.36f, radius = 0.36f, borderOpacity = 0.52f, shadow = 0.42f, tint = 0.02f, grain = 0f, refraction = 0.20f, specular = 0.38f, thickness = 0.14f, chromatic = 0.08f, compact = 0.34f, margin = 0f, spacing = 0.60f, activeTabStyle = 0.68f))
)

/** True when the selected navigation preset uses the compact icon-only dock. */
fun isMinimalDockPreset(): Boolean =
    NAV_PRESETS.firstOrNull { it.style == GlassStyleStore.style }?.name == "Minimal Dock"

@Composable
private fun PresetChip(preset: NavPreset, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    Row(
        modifier.fillMaxWidth().heightIn(min = 46.dp).clip(RoundedCornerShape(15.dp))
            .background(if (selected) c.accent.copy(alpha = 0.13f) else c.surface2)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) c.accent else c.line, RoundedCornerShape(15.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (selected) c.accent else c.muted.copy(alpha = 0.55f)))
        Text(preset.name, modifier = Modifier.weight(1f), color = if (selected) c.accent else c.text, fontSize = 12.sp, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold, maxLines = 1)
        if (selected) Icon(Icons.Filled.Check, contentDescription = "Selected", tint = c.accent, modifier = Modifier.size(15.dp))
    }
}

@Composable
private fun PresetFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Box(
        Modifier.heightIn(min = 36.dp).clip(PillShape)
            .background(if (selected) c.accent.copy(alpha = 0.15f) else c.surface2)
            .border(if (selected) 1.dp else 0.dp, if (selected) c.accent.copy(alpha = 0.65f) else Color.Transparent, PillShape)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 13.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (selected) c.accent else c.muted, fontSize = 11.sp, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold)
    }
}
/**
 * Navigation appearance presets. Each selection applies the complete saved glass, opacity,
 * edge-lighting, spacing, sizing, and selected-item treatment in one tap.
 */
@Composable
fun NavGlassCard(transparency: Float, onChange: (Float) -> Unit, onChangeFinished: () -> Unit) {
    val c = LocalAppColors.current
    val ctx = LocalContext.current
    val style = glassStyle()
    var wall by remember { mutableIntStateOf(0) }
    var category by remember { mutableStateOf("All") }
    val backdrop = rememberGlassBackdrop()

    LaunchedEffect(style) {
        delay(400)
        GlassStyleStore.save(ctx)
    }

    val filtered = remember(category) {
        if (category == "All") NAV_PRESETS else NAV_PRESETS.filter { it.category == category }
    }
    val presetRows = filtered.chunked(2)
    val selectedName = NAV_PRESETS.firstOrNull {
        it.style == style && it.transparency == transparency
    }?.name

    Column(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .lift(RadiusXl)
            .clip(RadiusXl)
            .background(c.surface)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("LIVE PREVIEW", color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.3.sp)
        Box(Modifier.fillMaxWidth().height(84.dp).clip(Radius).border(1.dp, c.line.copy(alpha = 0.65f), Radius), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxSize().glassBackdropSource(backdrop)) { PreviewWallpaper(wall) }
            CompositionLocalProvider(LocalGlassBackdrop provides backdrop) {
                GlassPill(transparency = transparency, applyMargin = false) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        val minimalDock = selectedName == "Minimal Dock"
                        GlassButton("Sheets", Icons.Filled.TableChart, {}, active = true, showLabel = !minimalDock)
                        GlassButton("Settings", Icons.Filled.Settings, {}, showLabel = !minimalDock)
                        if (selectedName == "Split Action") {
                            Box(
                                Modifier.size(44.dp).clip(CircleShape)
                                    .background(c.accent)
                                    .clickable(role = Role.Button) {}
                                    .border(1.dp, Color.White.copy(alpha = 0.75f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("+", color = c.onAccent, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        ) {
            val swatches = listOf(
                Brush.horizontalGradient(listOf(c.accent, Color(0xFF6C8CFF), c.success)),
                Brush.linearGradient(listOf(Color(0xFF0E0E0E), Color(0xFF0E0E0E))),
                Brush.linearGradient(listOf(Color(0xFFF4F1EA), Color(0xFFF4F1EA))),
                Brush.verticalGradient(listOf(Color(0xFFFFB36B), Color(0xFF8E54E9)))
            )
            swatches.forEachIndexed { i, b ->
                Box(
                    Modifier.size(40.dp).clip(CircleShape)
                        .clickable(role = Role.Button) { wall = i }
                        .padding(7.dp).clip(CircleShape).background(b)
                        .border(if (wall == i) 2.dp else 1.dp, if (wall == i) c.accent else c.line, CircleShape)
                )
            }
        }

        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("PRESETS", color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.6.sp)
                Text(filtered.size.toString() + " styles", color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.Medium)
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("All", "Glass", "Solid", "Ambient", "Layout").forEach { filter ->
                    PresetFilterChip(filter, category == filter) { category = filter }
                }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presetRows.forEach { rowPresets ->
                    Column(
                        Modifier.width(174.dp).padding(horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowPresets.forEach { preset ->
                            PresetChip(
                                preset = preset,
                                selected = selectedName == preset.name,
                                onClick = {
                                    GlassStyleStore.style = preset.style
                                    onChange(preset.transparency)
                                    onChangeFinished()
                                }
                            )
                        }
                        if (rowPresets.size == 1) Box(Modifier.height(46.dp))
                    }
                }
            }
            Text(
                "Swipe sideways to explore · tap a preset to apply",
                color = c.muted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
