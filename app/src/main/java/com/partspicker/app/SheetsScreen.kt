package com.partspicker.app

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

@Composable
fun SheetsScreen(vm: PartsViewModel, onBack: () -> Unit) {
    var openedId by rememberSaveable { mutableStateOf<String?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    val opened = vm.sheetLinks.firstOrNull { it.id == openedId }

    BackHandler(enabled = opened != null || adding || editingId != null) {
        when {
            opened != null -> openedId = null
            editingId != null -> editingId = null
            else -> adding = false
        }
    }

    if (opened != null) {
        EmbeddedGoogleSheet(
            sheet = opened,
            onBack = { openedId = null }
        )
        return
    }

    val c = LocalAppColors.current
    Column(
        Modifier.fillMaxSize().background(c.bg).statusBarsPadding()
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBtn(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack, tint = c.text)
            Text(
                "Sheets",
                Modifier.weight(1f).padding(start = 8.dp),
                color = c.text,
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1).sp
            )
        }

        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(vm.sheetLinks, key = { it.id }) { sheet ->
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(c.surface)
                        .padding(16.dp)
                ) {
                    if (editingId == sheet.id) {
                        var name by remember(sheet.id) { mutableStateOf(sheet.name) }
                        var url by remember(sheet.id) { mutableStateOf(sheet.url) }
                        PillField(name, { name = it }, "Sheet name", Modifier.fillMaxWidth(), forceUppercase = false)
                        PillField(url, { url = it }, "Google Sheets link", Modifier.fillMaxWidth(), forceUppercase = false)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PillButton("Cancel", { editingId = null }, Modifier.weight(1f), container = c.surface2, content = c.text)
                            PillButton("Save", {
                                vm.updateSheetLink(sheet.id, name, url)
                                editingId = null
                            }, Modifier.weight(1f))
                        }
                        PillButton("Delete sheet", { vm.deleteSheetLink(sheet.id); editingId = null },
                            Modifier.fillMaxWidth(), container = c.surface2, content = c.error)
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                sheet.name,
                                Modifier.weight(1f).clickable { openedId = sheet.id }.padding(vertical = 10.dp),
                                color = c.text,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            PillButton("Open", { openedId = sheet.id }, container = c.accent, content = c.onAccent)
                            Text(
                                "Edit",
                                Modifier.padding(start = 12.dp).clickable { editingId = sheet.id }.padding(8.dp),
                                color = c.muted,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            item {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(22.dp)).background(c.surface).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (adding) {
                        var name by rememberSaveable { mutableStateOf("") }
                        var url by rememberSaveable { mutableStateOf("") }
                        PillField(name, { name = it }, "Sheet name (optional)", Modifier.fillMaxWidth(), forceUppercase = false)
                        PillField(url, { url = it }, "Paste Google Sheets link", Modifier.fillMaxWidth(), forceUppercase = false)
                        StatusText(vm.sheetError, c.error)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PillButton("Cancel", { adding = false; vm.sheetError = "" },
                                Modifier.weight(1f), container = c.surface2, content = c.text)
                            PillButton("Add sheet", {
                                if (vm.addSheetLink(name, url)) adding = false
                            }, Modifier.weight(1f))
                        }
                    } else {
                        PillButton("+ Add Google Sheet", { adding = true },
                            Modifier.fillMaxWidth(), container = c.surface2, content = c.text)
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun EmbeddedGoogleSheet(sheet: SheetLink, onBack: () -> Unit) {
    val c = LocalAppColors.current
    var pageTitle by rememberSaveable(sheet.id) { mutableStateOf(sheet.name) }
    var webView: WebView? = null

    Column(Modifier.fillMaxSize().background(c.bg)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBtn(Icons.AutoMirrored.Filled.ArrowBack, "Back to sheets", onBack, tint = c.text)
            Text(
                pageTitle,
                Modifier.weight(1f).padding(start = 8.dp),
                color = c.text,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                "Reload",
                Modifier.clickable { webView?.reload() }.padding(10.dp),
                color = c.accent,
                fontWeight = FontWeight.Bold
            )
        }
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                WebView(context).apply {
                    webView = this
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.javaScriptCanOpenWindowsAutomatically = true
                    settings.setSupportMultipleWindows(false)
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webChromeClient = object : WebChromeClient() {
                        override fun onReceivedTitle(view: WebView?, title: String?) {
                            if (!title.isNullOrBlank()) pageTitle = title
                        }
                    }
                    webViewClient = WebViewClient()
                    loadUrl(sheet.url.trim())
                }
            },
            update = { webView = it }
        )
        DisposableEffect(Unit) {
            onDispose {
                webView?.stopLoading()
                webView?.destroy()
                webView = null
            }
        }
    }
}
