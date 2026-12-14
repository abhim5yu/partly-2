package com.partspicker.app

import android.os.Bundle
import android.util.Log
import android.widget.Toast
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
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode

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
                onScan = {
                    val options = GmsBarcodeScannerOptions.Builder()
                        .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
                        .enableAutoZoom()
                        .build()

                    GmsBarcodeScanning.getClient(this@MainActivity, options)
                        .startScan()
                        .addOnSuccessListener { barcode ->
                            val raw = barcode.rawValue
                            if (!raw.isNullOrBlank()) {
                                viewModel.saveScannedValue(raw)
                            } else {
                                Toast.makeText(
                                    this@MainActivity,
                                    "No barcode data found",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                        .addOnCanceledListener {
                            Log.d("BarcodeScan", "Scan cancelled by user")
                        }
                        .addOnFailureListener { error ->
                            Log.e("BarcodeScan", "Scan failed", error)
                            Toast.makeText(
                                this@MainActivity,
                                "Scanner unavailable. Check Google Play Services and try again.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                }
            )
        }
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
            var showSheets by rememberSaveable { mutableStateOf(false) }
            var showDatabase by rememberSaveable { mutableStateOf(false) }
            val completeOnboarding = {
                context.getSharedPreferences("parts_picker", android.content.Context.MODE_PRIVATE)
                    .edit().putBoolean("onboarding_complete", true).apply()
                showOnboarding = false
            }
            val listState = rememberLazyListState()

            BackHandler(enabled = showOnboarding || showSettings || showSheets || showDatabase || vm.searchQuery.isNotBlank()) {
                if (showOnboarding) completeOnboarding()
                else if (showSettings || showSheets || showDatabase) {
                    showSettings = false
                    showSheets = false
                    showDatabase = false
                } else {
                    vm.searchQuery = ""
                }
            }

            when {
                showOnboarding -> OnboardingScreen(onComplete = completeOnboarding)
                showSettings -> SettingsScreen(vm, onBack = { showSettings = false }, onExportBackup, onImportBackup)
                showSheets -> SheetsScreen(vm, onBack = { showSheets = false })
                showDatabase -> DatabaseScreen(vm, onBack = { showDatabase = false }, onScan = onScan)
                else -> MainScreen(
                    vm,
                    listState,
                    onOpenSheets = { showSheets = true },
                    onOpenSettings = { showSettings = true },
                    onOpenDatabase = { showDatabase = true }
                )
            }

            AppSheets(vm)
        }
    }
}
