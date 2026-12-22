package com.partspicker.app

import android.os.Bundle
import android.util.Log
import android.widget.Toast
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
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
                        .allowManualInput()
                        .build()
                    val scanner = GmsBarcodeScanning.getClient(this@MainActivity, options)
                    val installRequest = ModuleInstallRequest.newBuilder()
                        .addApi(scanner)
                        .build()

                    Toast.makeText(
                        this@MainActivity,
                        "Preparing scanner…",
                        Toast.LENGTH_SHORT
                    ).show()

                    ModuleInstall.getClient(this@MainActivity)
                        .installModules(installRequest)
                        .addOnSuccessListener {
                            scanner.startScan()
                                .addOnSuccessListener { barcode ->
                                    val raw = barcode.rawValue
                                        ?.takeIf { it.isNotBlank() }
                                        ?: barcode.displayValue?.takeIf { it.isNotBlank() }
                                        ?: decodeBarcodeBytes(barcode.rawBytes)

                                    if (raw.isNullOrBlank()) {
                                        Toast.makeText(
                                            this@MainActivity,
                                            "Code detected, but it contains no readable text.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    } else if (!viewModel.saveScannedValue(raw)) {
                                        Toast.makeText(
                                            this@MainActivity,
                                            "No clear part number found. Enter it manually.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    } else {
                                        Toast.makeText(
                                            this@MainActivity,
                                            "Scan ready. Review the part number and tap Add to save.",
                                            Toast.LENGTH_LONG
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
                                        "Scanner failed. Check Google Play Services and try again.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                        }
                        .addOnFailureListener { error ->
                            Log.e("BarcodeScan", "Scanner module installation failed", error)
                            Toast.makeText(
                                this@MainActivity,
                                "Could not prepare scanner. Check Google Play Services and internet access.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                }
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
            var showSheets by rememberSaveable { mutableStateOf(false) }
            var showDatabase by rememberSaveable { mutableStateOf(false) }
            var showBumperCatalog by rememberSaveable { mutableStateOf(false) }
            var showLocations by rememberSaveable { mutableStateOf(false) }
            val completeOnboarding = {
                context.getSharedPreferences("parts_picker", android.content.Context.MODE_PRIVATE)
                    .edit().putBoolean("onboarding_complete", true).apply()
                showOnboarding = false
            }
            val listState = rememberLazyListState()

            BackHandler(enabled = showOnboarding || showSettings || showSheets || showDatabase || showLocations || showBumperCatalog || vm.searchQuery.isNotBlank()) {
                if (showOnboarding) completeOnboarding()
                else if (showSettings || showSheets || showDatabase || showLocations || showBumperCatalog) {
                    showSettings = false
                    showSheets = false
                    showDatabase = false
                    showLocations = false
                    showBumperCatalog = false
                } else {
                    vm.searchQuery = ""
                }
            }

            when {
                showOnboarding -> OnboardingScreen(onComplete = completeOnboarding)
                showSettings -> SettingsScreen(vm, onBack = { showSettings = false }, onExportBackup, onImportBackup)
                showSheets -> SheetsScreen(vm, onBack = { showSheets = false })
                showDatabase -> DatabaseScreen(vm, onBack = { showDatabase = false }, onScan = onScan)
                showBumperCatalog -> BumperCatalogScreen(vm, onBack = { showBumperCatalog = false })
                showLocations -> LocationsScreen(vm, onBack = { showLocations = false })
                else -> MainScreen(
                    vm,
                    listState,
                    onOpenSheets = { showSheets = true },
                    onOpenSettings = { showSettings = true },
                    onOpenDatabase = { showDatabase = true },
                    onOpenLocations = { showLocations = true },
                    onOpenBumperCatalog = { showBumperCatalog = true }
                )
            }

            AppSheets(vm)
        }
    }
}
