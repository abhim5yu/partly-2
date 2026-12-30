package com.partspicker.app

import android.os.Bundle
import android.util.Log
import android.widget.Toast
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    private lateinit var vm: PartsViewModel

    private val exportLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            uri?.let { vm.exportBackup(it) }
        }
    private val importLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { vm.importBackup(it) }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val viewModel: PartsViewModel = viewModel()
            vm = viewModel
            PartsPickerApp(
                vm = viewModel,
                onExportBackup = { exportLauncher.launch("parts-picker-backup.json") },
                onImportBackup = { importLauncher.launch(arrayOf("application/json")) },
                onScan = {},
            )
        }
    }
}


private fun decodeBarcodeBytes(bytes: ByteArray?): String? {
    if (bytes == null || bytes.isEmpty()) return null
    return try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
            .toString()
            .takeIf { value -> value.isNotBlank() && value.none { it.isISOControl() && it.code != 29 } }
    } catch (_: Exception) {
        null
    }
}

@Composable
fun PartsPickerApp(
    vm: PartsViewModel = viewModel(),
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onScan: () -> Unit = {}
) {
    AppTheme(vm.themeMode) {
        CompositionLocalProvider(LocalNavTransparency provides vm.navTransparency) {
            val context = LocalContext.current
            var showOnboarding by rememberSaveable {
                mutableStateOf(!context.getSharedPreferences("parts_picker", android.content.Context.MODE_PRIVATE)
                    .getBoolean("onboarding_complete", false))
            }
            var showSettings by rememberSaveable { mutableStateOf(false) }
            var showDatabase by rememberSaveable { mutableStateOf(false) }
            var showLocations by rememberSaveable { mutableStateOf(false) }
            val completeOnboarding = {
                context.getSharedPreferences("parts_picker", android.content.Context.MODE_PRIVATE)
                    .edit().putBoolean("onboarding_complete", true).apply()
                showOnboarding = false
            }
            val listState = rememberLazyListState()

            BackHandler(enabled = showOnboarding || showSettings || showDatabase || showLocations || vm.searchQuery.isNotBlank()) {
                if (showOnboarding) completeOnboarding()
                else if (showSettings || showDatabase || showLocations) {
                    showSettings = false
                    showDatabase = false
                    showLocations = false
                } else {
                    vm.searchQuery = ""
                }
            }

            when {
                showOnboarding -> OnboardingScreen(onComplete = completeOnboarding)
                showSettings -> SettingsScreen(vm, onBack = { showSettings = false }, onExportBackup, onImportBackup)
                showDatabase -> DatabaseScreen(
                    vm,
                    onBack = { showDatabase = false },
                    onScan = onScan
                )
                showLocations -> LocationsScreen(vm, onBack = { showLocations = false })
                else -> MainScreen(
                    vm,
                    listState,
                    onOpenSettings = { showSettings = true },
                    onOpenDatabase = { showDatabase = true },
                    onEditPart = { partNumber -> vm.databaseEditTarget = partNumber; showDatabase = true },
                    onOpenLocations = { showLocations = true }
                )
            }

            AppSheets(vm)
        }
    }
}
