package com.partspicker.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
