package com.partspicker.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Formats supported Kia-style part number lengths for display only.
 * The original value remains unchanged for storage, matching, and editing.
 */
@Composable
fun PartNumberText(
    value: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 15.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    softWrap: Boolean = false
) {
    val c = LocalAppColors.current
    val singleLineValue = value.replace("\n", " ").replace("\r", " ").trim()
    val compact = singleLineValue.filterNot(Char::isWhitespace)
    val groups = when {
        compact.length == 10 -> listOf(compact.substring(0, 5), compact.substring(5, 10))
        compact.length > 10 -> listOf(
            compact.substring(0, 5),
            compact.substring(5, 10),
            compact.substring(10)
        )
        else -> emptyList()
    }
    val styled = buildAnnotatedString {
        if (groups.isEmpty()) {
            append(singleLineValue)
        } else {
            groups.forEachIndexed { index, group ->
                if (index > 0) append("\u2009")
                val groupColor = when (index) {
                    0 -> c.accent
                    1 -> Color(0xFF3D83C6)
                    else -> c.success
                }
                withStyle(SpanStyle(color = groupColor)) { append(group) }
            }
        }
    }
    Text(
        styled,
        modifier = modifier,
        fontFamily = FontFamily.Monospace,
        fontWeight = fontWeight,
        fontSize = fontSize,
        maxLines = maxLines,
        softWrap = softWrap,
        overflow = overflow
    )
}

/** A short reference guide; these code meanings are conventions, not a guaranteed decoder. */
@Composable
fun PartNumberGuide() {
    val c = LocalAppColors.current
    var expanded by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .background(c.surface, RoundedCornerShape(22.dp))
            .clickable { expanded = !expanded }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Kia part number guide", color = c.text, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            Text(if (expanded) "−" else "+", color = c.accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        if (expanded) {
            Text("5–5 format: 87721 Q6000", color = c.accent, fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("5–5–3 format: 86841 Q6000 FFF", color = c.accent, fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            GuideLine("First 5 characters", "Component group and location/side. In the reference scheme, odd = LH and even = RH.")
            GuideLine("Middle block", "Model and generation information. The exact year mapping depends on Kia's code table.")
            GuideLine("Final 3 characters", "When numeric: 000–099 base trim; 100–499 higher or special trim; 500–899 facelift or regional specification. A one-step increase may indicate a minor revision.")
            GuideLine("Ending letters", "Optional colour or finish code, such as FFF.")
            Text(
                "Use this as a reference, not a guaranteed decoder. Confirm the meaning against the Kia parts catalogue or VIN.",
                color = c.muted, fontSize = 11.sp, lineHeight = 15.sp
            )
        }
    }
}

@Composable
private fun GuideLine(title: String, description: String) {
    val c = LocalAppColors.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, color = c.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text(description, color = c.muted, fontSize = 12.sp, lineHeight = 16.sp)
    }
}
