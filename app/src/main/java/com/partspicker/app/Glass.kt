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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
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
    val shimmer: Boolean = false     // light flare follows the finger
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
            shimmer = p.getBoolean("shimmer", d.shimmer)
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

    // Adaptive text contrast: follows the frost tint.
    val textColor = when {
        style.tint > 0.35f -> Color(0xFF1B1814)
        style.tint < -0.35f -> Color(0xFFF5F1EA)
        else -> c.text
    }

    val ba = style.borderOpacity
    val rim = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.70f else 1f).mulAlpha(ba),
            Color.White.copy(alpha = if (dark) 0.10f else 0.25f).mulAlpha(ba),
            (if (dark) Color.White.copy(alpha = 0.22f) else c.text.copy(alpha = 0.14f)).mulAlpha(ba)
        )
    )

    val backdrop = LocalGlassBackdrop.current
    val glassFill: Modifier =
        if (backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Modifier.refractiveBackdrop(backdrop, style, fallbackFill, veil)
        } else {
            Modifier.background(fallbackFill)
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
            .lift(shape, (style.shadow * 24f).dp)
            .clip(shape)
            .then(glassFill)
            .then(if (ba > 0.01f) Modifier.border(1.dp, rim, shape) else Modifier)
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
fun GlassButton(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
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
            .background(Color.White.copy(alpha = glow * (if (dark) 0.16f else 0.55f)))
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .height(maxOf(48f, 40f + 16f * style.compact).dp)
            .padding(start = (8f + 16f * style.compact).dp, end = (12f + 16f * style.compact).dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((4f + 12f * style.spacing).dp)
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
        Text(label, color = content, fontWeight = FontWeight.Bold, fontSize = 16.sp)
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

@Composable
private fun PresetChip(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(PillShape)
            .background(c.surface2)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = c.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun GlassGroup(title: String, content: @Composable () -> Unit) {
    val c = LocalAppColors.current
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clip(Radius).background(c.surface2)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button) { open = !open }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, color = c.text, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            Box(
                Modifier.size(26.dp).clip(CircleShape).background(if (open) c.accent else c.surface),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (open) "–" else "+",
                    color = if (open) c.onAccent else c.muted,
                    fontSize = 16.sp, lineHeight = 16.sp
                )
            }
        }
        if (open) {
            Column(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun StyleSlider(
    label: String,
    valueText: String,
    value: Float,
    onChange: (Float) -> Unit,
    range: ClosedFloatingPointRange<Float> = 0f..1f
) {
    val c = LocalAppColors.current
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = c.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(valueText, color = c.muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = c.accent,
                activeTrackColor = c.accent,
                inactiveTrackColor = c.surface
            )
        )
    }
}

/**
 * Settings card: live preview over switchable wallpapers, quick presets, the transparency
 * slider, and collapsible groups of glass sliders. The preview pill uses the real shader.
 */
@Composable
fun NavGlassCard(transparency: Float, onChange: (Float) -> Unit, onChangeFinished: () -> Unit) {
    val c = LocalAppColors.current
    val ctx = LocalContext.current
    val style = glassStyle()
    val set: (GlassStyle) -> Unit = { GlassStyleStore.style = it }
    var wall by remember { mutableIntStateOf(0) }
    val backdrop = rememberGlassBackdrop()

    // Save shortly after the last change instead of on every slider tick.
    LaunchedEffect(style) {
        delay(400)
        GlassStyleStore.save(ctx)
    }

    val preset: (GlassStyle, Float) -> Unit = { s, tr ->
        set(s)
        onChange(tr)
        onChangeFinished()
    }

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
        // live preview
        Box(
            Modifier.fillMaxWidth().height(76.dp).clip(Radius),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.fillMaxSize().glassBackdropSource(backdrop)) { PreviewWallpaper(wall) }
            CompositionLocalProvider(LocalGlassBackdrop provides backdrop) {
                GlassPill(transparency = transparency, applyMargin = false) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        GlassButton("Sheets", Icons.Filled.TableChart, {})
                        GlassButton("Settings", Icons.Filled.Settings, {})
                    }
                }
            }
        }

        // wallpaper swatches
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
                    Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(b)
                        .border(if (wall == i) 2.dp else 1.dp, if (wall == i) c.accent else c.line, CircleShape)
                        .clickable { wall = i }
                )
            }
        }

        // presets
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PresetChip("Clear", {
                preset(
                    style.copy(
                        blur = 0f, tint = 0f, grain = 0f, refraction = 0.6f, specular = 0.8f,
                        thickness = 0.2f, chromatic = 0.4f, borderOpacity = 1f
                    ), 1f
                )
            }, Modifier.weight(1f))
            PresetChip("Frosted", {
                preset(
                    style.copy(
                        blur = 0.45f, tint = 0.25f, grain = 0.5f, refraction = 0.3f, specular = 0.6f,
                        thickness = 0.3f, chromatic = 0.1f, borderOpacity = 0.9f
                    ), 0.55f
                )
            }, Modifier.weight(1f))
            PresetChip("Smoked", {
                preset(
                    style.copy(
                        blur = 0.3f, tint = -0.6f, grain = 0.3f, refraction = 0.5f, specular = 0.5f,
                        thickness = 0.5f, chromatic = 0.2f, borderOpacity = 0.7f
                    ), 0.4f
                )
            }, Modifier.weight(1f))
        }

        // base slider (existing)
        StyleSlider(
            label = "Transparency",
            valueText = "${(transparency * 100).toInt()}%",
            value = transparency,
            onChange = onChange
        )

        GlassGroup("Glass") {
            StyleSlider("Blur (Android 13+)", "${(style.blur * 40).roundToInt()} dp", style.blur, { set(style.copy(blur = it)) })
            StyleSlider("Refraction (Android 13+)", "${(style.refraction * 100).roundToInt()}%", style.refraction, { set(style.copy(refraction = it)) })
            StyleSlider("Chromatic aberration", "${(style.chromatic * 100).roundToInt()}%", style.chromatic, { set(style.copy(chromatic = it)) })
            StyleSlider("Grain", "${(style.grain * 15).roundToInt()}%", style.grain, { set(style.copy(grain = it)) })
            StyleSlider(
                "Frost tint",
                if (style.tint == 0f) "Neutral" else "${(style.tint * 100).roundToInt()}%",
                style.tint, { set(style.copy(tint = it)) }, -1f..1f
            )
        }
        GlassGroup("Edge & light") {
            StyleSlider("Corner radius", if (style.radius >= 0.99f) "Pill" else "${(style.radius * 100).roundToInt()}%", style.radius, { set(style.copy(radius = it)) })
            StyleSlider("Border opacity", "${(style.borderOpacity * 100).roundToInt()}%", style.borderOpacity, { set(style.copy(borderOpacity = it)) })
            StyleSlider("Specular highlight", "${(style.specular * 100).roundToInt()}%", style.specular, { set(style.copy(specular = it)) })
            StyleSlider("Thickness (inner shadow)", "${(style.thickness * 100).roundToInt()}%", style.thickness, { set(style.copy(thickness = it)) })
            StyleSlider("Shadow", "${(style.shadow * 24).roundToInt()} dp", style.shadow, { set(style.copy(shadow = it)) })
        }
        GlassGroup("Layout") {
            StyleSlider("Compactness", "${(40 + 16 * style.compact).roundToInt()} dp", style.compact, { set(style.copy(compact = it)) })
            StyleSlider("Floating margin", "${(style.margin * 40).roundToInt()} dp", style.margin, { set(style.copy(margin = it)) })
            StyleSlider("Icon & label spacing", "${(4 + 12 * style.spacing).roundToInt()} dp", style.spacing, { set(style.copy(spacing = it)) })
        }
        GlassGroup("Interactive") {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Touch shimmer", color = c.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Switch(
                    checked = style.shimmer,
                    onCheckedChange = { set(style.copy(shimmer = it)) },
                    colors = SwitchDefaults.colors(checkedTrackColor = c.accent)
                )
            }
        }
    }
}
