package com.partspicker.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val INSTAGRAM_URL = "https://www.instagram.com/abhim5yu"
private const val GITHUB_URL = "https://github.com/abhim5yu/partly-2"

/** Settings card: who made the app, with tappable Instagram and GitHub links. */
@Composable
fun AboutCard() {
    val c = LocalAppColors.current
    val context = LocalContext.current
    fun open(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
        }
    }

    Column(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .lift(RadiusXl)
            .clip(RadiusXl)
            .background(c.surface)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Made by", color = c.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Text(
            "Abhimanyu K K",
            color = c.text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp
        )
        LinkRow("Instagram", "@abhim5yu") { open(INSTAGRAM_URL) }
        LinkRow("GitHub", "abhim5yu/partly-2") { open(GITHUB_URL) }
        Text(
            "Parts Picker v${BuildConfig.VERSION_NAME}",
            color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun LinkRow(label: String, handle: String, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(Radius)
            .background(c.surface2)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(label, color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(handle, color = c.accent, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
        }
        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = c.accent, modifier = Modifier.size(20.dp))
    }
}
