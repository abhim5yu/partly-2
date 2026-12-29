package com.partspicker.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun OnboardingScreen(onComplete: () -> Unit) {
    val c = LocalAppColors.current

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Eyebrow("PARTS · INVENTORY")
        Spacer(Modifier.height(18.dp))

        // A compact product preview gives the first-run screen a clear identity
        // without introducing artwork, gradients, or another asset dependency.
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RadiusXl)
                .background(c.ink)
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "PARTS PICKER",
                        color = c.onInk.copy(alpha = 0.72f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.8.sp
                    )
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(c.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("P", color = c.onAccent, fontSize = 17.sp, fontWeight = FontWeight.Black)
                    }
                }
                Text(
                    "Every part.\nRight where it belongs.",
                    color = c.onInk,
                    fontSize = 29.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-1).sp
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(Radius)
                        .background(c.onInk.copy(alpha = 0.08f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("PART NUMBER", color = c.onInk.copy(alpha = 0.58f), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text("86511-XXXX", color = c.onInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("LOCATION", color = c.onInk.copy(alpha = 0.58f), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text("13A · SHELF 02", color = c.onInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(Modifier.height(26.dp))
        Text(
            "Know what you have.\nKnow where it is.",
            color = c.text,
            fontSize = 30.sp,
            lineHeight = 34.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-1.1).sp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "A simple, searchable inventory for parts, locations and model details.",
            color = c.muted,
            fontSize = 15.sp,
            lineHeight = 22.sp
        )
        Spacer(Modifier.height(20.dp))

        OnboardingStep("01", "Add with less typing", "Enter a part number and location. Known values can help complete the other field.")
        OnboardingStep("02", "Find parts quickly", "Search by part number or location, then open an entry to view or edit its details.")
        OnboardingStep("03", "Keep your inventory tidy", "Manage saved part details, model codes and locations. Review duplicate warnings and keep a backup.")

        Spacer(Modifier.height(24.dp))
        PillButton(
            text = "Open my inventory",
            onClick = onComplete,
            modifier = Modifier.fillMaxWidth(),
            height = 58.dp
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Your inventory is stored on this device.",
            Modifier.fillMaxWidth().padding(bottom = 8.dp),
            color = c.muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun OnboardingStep(number: String, title: String, description: String) {
    val c = LocalAppColors.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(c.surface2),
            contentAlignment = Alignment.Center
        ) {
            Text(number, color = c.accent, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(3.dp))
            Text(description, color = c.muted, fontSize = 13.sp, lineHeight = 19.sp)
        }
    }
}
