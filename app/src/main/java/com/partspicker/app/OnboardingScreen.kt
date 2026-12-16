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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
            .padding(horizontal = 22.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Eyebrow("A quick start")
        Spacer(Modifier.height(18.dp))
        Text(
            "Keep every part\nin its place.",
            color = c.text,
            fontSize = 40.sp,
            lineHeight = 43.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-1.5).sp
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "Parts Picker connects part numbers to the locations where you store them.",
            color = c.muted,
            fontSize = 17.sp,
            lineHeight = 24.sp
        )
        Spacer(Modifier.height(30.dp))

        OnboardingStep("01", "Add a part", "Enter a part number and its location. Keep adding to build your inventory.")
        OnboardingStep("02", "Find it fast", "Search by part number or location, then tap a location to see what’s stored there.")
        OnboardingStep("03", "Make it yours", "Use the Locations and Model codes cards on the home screen to manage saved codes. Open Sheets whenever you want to connect a spreadsheet.")

        Spacer(Modifier.height(30.dp))
        PillButton(
            text = "Get started",
            onClick = onComplete,
            modifier = Modifier.fillMaxWidth(),
            height = 58.dp
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Sheets and Settings are available from the home screen whenever you need them.",
            Modifier.fillMaxWidth().padding(bottom = 8.dp),
            color = c.muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun OnboardingStep(number: String, title: String, description: String) {
    val c = LocalAppColors.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(c.surface2),
            contentAlignment = Alignment.Center
        ) {
            Text(number, color = c.accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = c.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(3.dp))
            Text(description, color = c.muted, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}
