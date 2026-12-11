package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.SoundBoosterScreen
import com.example.ui.theme.ClearBoostTheme
import com.example.viewmodel.SoundBoosterViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            ClearBoostTheme {
                val context = LocalContext.current
                val viewModel: SoundBoosterViewModel = viewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                var hasBluetoothPermission by remember {
                    mutableStateOf(checkBluetoothConnectPermission(context))
                }
                var hasNotificationPermission by remember {
                    mutableStateOf(checkNotificationPermission(context))
                }

                val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    hasBluetoothPermission = granted
                    if (granted) {
                        viewModel.onRefreshHardwareDevices()
                    }
                }

                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    hasNotificationPermission = granted
                }

                SoundBoosterScreen(
                    uiState = uiState,
                    needsBluetoothPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        !hasBluetoothPermission,
                    onRequestBluetoothPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                        }
                    },
                    onToggleBoost = { enabled ->
                        if (enabled &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !hasNotificationPermission
                        ) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        viewModel.onToggleBoost(enabled)
                    },
                    onBoostPercentChanged = viewModel::onBoostPercentChanged,
                    onCautionModeChanged = viewModel::onCautionModeChanged,
                    onPresetSelected = viewModel::onPresetSelected,
                    onNoiseReductionChanged = viewModel::onNoiseReductionChanged,
                    onOutputModeSelected = viewModel::onOutputModeSelected,
                    onResetSafe = viewModel::onResetSafe,
                    onToggleTestAudio = viewModel::onToggleTestAudio,
                    onToggleDeviceAutoApply = viewModel::onToggleDeviceAutoApply,
                    onApplySavedProfile = viewModel::onApplySavedProfile,
                    onDeleteSavedProfile = viewModel::onDeleteSavedProfile,
                    onDismissAutoAppliedBanner = viewModel::onDismissAutoAppliedBanner
                )
            }
        }
    }

    private fun checkBluetoothConnectPermission(context: android.content.Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun checkNotificationPermission(context: android.content.Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}
