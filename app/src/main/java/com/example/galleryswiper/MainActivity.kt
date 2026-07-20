package com.example.galleryswiper

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.galleryswiper.ui.BinScreen
import com.example.galleryswiper.ui.MainScreen
import com.example.galleryswiper.ui.theme.GalleryswiperTheme
import com.example.galleryswiper.viewmodel.GalleryViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity(), SensorEventListener {

    private val viewModel: GalleryViewModel by viewModels()
    private var hasPermission by mutableStateOf(false)

    // Accelerometer variables for robust side-to-side shake detection
    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null
    private var lastShakeTime: Long = 0
    private var lastX = 0f
    private var shakeCount = 0
    private var lastDirectionChangeTime: Long = 0
    private var lastDirection: Int = 0 // -1 for left, 1 for right, 0 for none

    // Launcher for Scoped Storage permanent deletion requests
    private val deleteLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            viewModel.onDeletionConfirmed()
        } else {
            viewModel.onDeletionCancelled()
        }
    }

    // Permission request launcher
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasPermission = isGranted
        if (isGranted) {
            viewModel.loadGalleryPhotos()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Check initial permission state
        hasPermission = checkPermissionState(this)

        // Initialize accelerometer
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        // Request permission on launch if not granted (unless in debug mode)
        if (!hasPermission && !viewModel.settingsManager.isDebugMode) {
            requestGalleryPermission()
        } else {
            viewModel.loadGalleryPhotos()
        }

        // Listen for Scoped Storage delete confirmation requests
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.deletePendingIntent.collect { pendingIntent ->
                    val intentSenderRequest = IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                    deleteLauncher.launch(intentSenderRequest)
                }
            }
        }

        setContent {
            GalleryswiperTheme {
                val navController = rememberNavController()

                // Refresh photos list whenever we return to main screen (e.g. if binned items restored)
                LaunchedEffect(navController.currentBackStackEntry) {
                    if ((hasPermission || viewModel.settingsManager.isDebugMode) && navController.currentDestination?.route == "main") {
                        viewModel.loadGalleryPhotos()
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = "main",
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable("main") {
                        MainScreen(
                            viewModel = viewModel,
                            onNavigateToBin = { navController.navigate("bin") },
                            onNavigateToSettings = { navController.navigate("settings") },
                            hasPermission = hasPermission,
                            onRequestPermission = { requestGalleryPermission() }
                        )
                    }
                    composable("settings") {
                        SettingsScreen(
                            viewModel = viewModel,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }
                    composable("bin") {
                        BinScreen(
                            viewModel = viewModel,
                            onNavigateBack = { navController.popBackStack() },
                            onRestartApp = {
                                val intent = packageManager.getLaunchIntentForPackage(packageName)
                                intent?.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or 
                                                 android.content.Intent.FLAG_ACTIVITY_NEW_TASK or 
                                                 android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
                                startActivity(intent)
                                Runtime.getRuntime().exit(0)
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        accelerometer?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || event.sensor.type != Sensor.TYPE_ACCELEROMETER) return

        val x = event.values[0]
        val now = System.currentTimeMillis()

        // Check if cooldown is active
        if (now - lastShakeTime < 1000) return

        // High threshold for side-to-side force on the X-axis (14.5f)
        if (Math.abs(x) > 14.5f) {
            val currentDirection = if (x > 0) 1 else -1
            if (currentDirection != lastDirection) {
                // Direction changed!
                if (now - lastDirectionChangeTime < 450) {
                    shakeCount++
                    // Failsafe: Require at least 3 distinct direction shifts in quick succession
                    if (shakeCount >= 3) {
                        lastShakeTime = now
                        shakeCount = 0
                        viewModel.onPhoneShaken()
                    }
                } else {
                    // Reset count if too slow
                    shakeCount = 1
                }
                lastDirection = currentDirection
                lastDirectionChangeTime = now
            }
        } else {
            // Reset shake count if shake force drops too low for over 500ms
            if (now - lastDirectionChangeTime > 500) {
                shakeCount = 0
                lastDirection = 0
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun checkPermissionState(context: Context): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestGalleryPermission() {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        requestPermissionLauncher.launch(permission)
    }
}