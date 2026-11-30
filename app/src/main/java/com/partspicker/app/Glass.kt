package com.partspicker.app

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * How clear the floating nav bar is: 0 = a little white veil for legibility, 1 = clearest glass.
 * Provided once at the app root from the saved setting.
 */
val LocalNavTransparency = compositionLocalOf { 0.5f }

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

/** Null = no backdrop available on this screen, so [GlassPill] uses its non-refractive fallback. */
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
 * AGSL (Android 13+). The backdrop arrives as `content`. Inside a rounded-rect SDF of the pill:
 *  - near the edge, sample coordinates are pulled inward along the SDF normal with a smoothstep
 *    falloff, so the content behind visibly bends/magnifies at the rim (a convex-lens bezel);
 *  - the centre is left undistorted, so it stays crystal clear;
 *  - R, G and B are sampled at slightly different strengths for a faint dispersion at the rim;
 *  - a thin white specular line is added where the edge faces up-left (strong) / down-right (weak).
 * No blur and no colour tint.
 */
private const val GLASS_AGSL = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float bend;
uniform float rimW;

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
    float2 s1 = clamp(coord - g * shift * 1.07, float2(0.0, 0.0), hi);
    float2 s2 = clamp(coord - g * shift * 1.14, float2(0.0, 0.0), hi);
    half4 a = content.eval(s0);
    half4 b = content.eval(s1);
    half4 c2 = content.eval(s2);
    half3 rgb = half3(a.r, b.g, c2.b);

    float band = 1.0 - smoothstep(0.0, rimW, depth);
    float2 L = normalize(float2(-0.6, -0.8));
    float spec = band * (0.75 * pow(max(dot(g, L), 0.0), 2.0) + 0.30 * pow(max(dot(g, -L), 0.0), 2.0));
    rgb = min(rgb + half3(spec), half3(1.0));
    return half4(rgb, a.a);
}
"""

/**
 * Real refraction of the backdrop, Android 13+ only (RuntimeShader). If the shader fails to
 * compile on some device, falls back to [fallback].
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun Modifier.refractiveBackdrop(backdrop: GlassBackdrop, fallback: Color, veil: Color): Modifier {
    val shader = remember { runCatching { RuntimeShader(GLASS_AGSL) }.getOrNull() }
    val refractLayer = rememberGraphicsLayer()
    var pos by remember { mutableStateOf(Offset.Zero) }
    if (shader == null) return this.background(fallback)

    return this
        .onGloballyPositioned { pos = it.positionInRoot() }
        .drawBehind {
            shader.setFloatUniform("size", size.width, size.height)
            shader.setFloatUniform("radius", size.height / 2f)
            shader.setFloatUniform("bend", 16.dp.toPx())
            shader.setFloatUniform("rimW", 1.6.dp.toPx())
            refractLayer.renderEffect =
                RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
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
 * shader (see [GLASS_AGSL]), with a thin specular rim and a float shadow.
 *
 * Otherwise (older Android, or a screen that provides no backdrop): NOT refraction. A plain
 * translucent neutral pill with the same rim and shadow, so it stays legible.
 */
@Composable
fun GlassPill(
    modifier: Modifier = Modifier,
    transparency: Float = LocalNavTransparency.current,
    content: @Composable () -> Unit
) {
    val c = LocalAppColors.current
    val dark = c.bg.luminance() < 0.5f
    val t = transparency.coerceIn(0f, 1f)
    val base = if (dark) Color(0xFF1B1814) else Color.White
    val fallbackFill = base.copy(alpha = 0.78f - 0.64f * t)
    val veil = Color.White.copy(alpha = (0.16f - 0.12f * t) * (if (dark) 0.5f else 1f))
    val rim = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.70f else 1f),
            Color.White.copy(alpha = if (dark) 0.10f else 0.25f),
            if (dark) Color.White.copy(alpha = 0.22f) else c.text.copy(alpha = 0.14f)
        )
    )
    val backdrop = LocalGlassBackdrop.current
    val glassFill: Modifier =
        if (backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Modifier.refractiveBackdrop(backdrop, fallbackFill, veil)
        } else {
            Modifier.background(fallbackFill)
        }
    Box(
        modifier
            .lift(PillShape, 14.dp)
            .clip(PillShape)
            .then(glassFill)
            .border(1.dp, rim, PillShape)
            .padding(5.dp)
    ) {
        content()
    }
}

/** A button inside a [GlassPill]: springs down and lights up while pressed. */
@Composable
fun GlassButton(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    val dark = c.bg.luminance() < 0.5f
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
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .height(48.dp)
            .padding(start = 16.dp, end = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = c.text, modifier = Modifier.size(20.dp))
        Text(label, color = c.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

/** Settings card: live preview of the nav bar over a colourful strip + transparency slider. */
@Composable
fun NavGlassCard(transparency: Float, onChange: (Float) -> Unit, onChangeFinished: () -> Unit) {
    val c = LocalAppColors.current
    Column(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .lift(RadiusXl)
            .clip(RadiusXl)
            .background(c.surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(96.dp)
                .clip(Radius)
                .background(Brush.horizontalGradient(listOf(c.accent, Color(0xFF6C8CFF), c.success))),
            contentAlignment = Alignment.Center
        ) {
            GlassPill(transparency = transparency) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    GlassButton("Sheets", Icons.Filled.TableChart, {})
                    GlassButton("Settings", Icons.Filled.Settings, {})
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Transparency", color = c.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            Text("${(transparency * 100).toInt()}%", color = c.muted, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Slider(
            value = transparency,
            onValueChange = onChange,
            onValueChangeFinished = onChangeFinished,
            colors = SliderDefaults.colors(
                thumbColor = c.accent,
                activeTrackColor = c.accent,
                inactiveTrackColor = c.surface2
            )
        )
    }
}
