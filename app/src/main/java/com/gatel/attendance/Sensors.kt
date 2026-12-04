package com.gatel.attendance

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.location.LocationCompat
import androidx.core.location.LocationListenerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlin.math.sqrt

private const val MAX_FIX_AGE_MILLIS = 30_000L

fun Context.has(permission: String) =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

data class Permissions(val camera: Boolean, val location: Boolean, val request: () -> Unit)

@Composable
fun rememberPermissions(): Permissions {
    val context = LocalContext.current
    fun camera() = context.has(Manifest.permission.CAMERA)
    fun location() = context.has(Manifest.permission.ACCESS_FINE_LOCATION)
    var state by remember { mutableStateOf(camera() to location()) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        state = camera() to location()
    }
    // Re-check on resume, in case the user changed permissions in Settings.
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) { state = camera() to location() }
    }
    return Permissions(state.first, state.second) {
        launcher.launch(
            arrayOf(
                Manifest.permission.CAMERA,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            )
        )
    }
}

/** Ticks once a second. */
@Composable
fun rememberNow(): State<Long> {
    val now = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now.longValue = System.currentTimeMillis()
            delay(1000)
        }
    }
    return now
}

private fun Location.ageMillis() = (SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos) / 1_000_000

/**
 * Latest fresh location, or null. Uses the platform LocationManager (GPS, with the
 * network provider as a fallback), so Google Play services are not needed.
 */
@SuppressLint("MissingPermission")
@Composable
fun rememberLocation(granted: Boolean): Location? {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var fix by remember { mutableStateOf<Location?>(null) }
    val now by rememberNow()

    LaunchedEffect(granted, owner) {
        if (!granted) return@LaunchedEffect
        val manager = context.getSystemService(LocationManager::class.java)
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val listener = LocationListenerCompat { new ->
                val old = fix
                val better = old == null || old.ageMillis() > 10_000 ||
                    new.provider == LocationManager.GPS_PROVIDER || new.accuracy <= old.accuracy
                if (better) fix = new
            }
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .filter { it in manager.allProviders }
                .forEach { manager.requestLocationUpdates(it, 1000L, 0f, listener, Looper.getMainLooper()) }
            try {
                awaitCancellation()
            } finally {
                manager.removeUpdates(listener)
            }
        }
    }
    // Reading `now` makes a stale fix expire even when no new updates arrive.
    return fix?.takeIf { now > 0 && it.ageMillis() < MAX_FIX_AGE_MILLIS }
}

fun Location.toStamp(motionG: Float) = Stamp(
    timeMillis = System.currentTimeMillis(),
    latitude = latitude,
    longitude = longitude,
    accuracy = accuracy,
    mock = LocationCompat.isMock(this),
    motionG = motionG,
)

/** Movement over roughly the last second, in g. Null until enough samples have arrived. */
@Composable
fun rememberMotion(): Float? {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var deviation by remember { mutableStateOf<Float?>(null) }

    LaunchedEffect(owner) {
        val manager = context.getSystemService(SensorManager::class.java)
        val sensor = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return@LaunchedEffect
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val window = ArrayDeque<Float>()
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val (x, y, z) = event.values
                    window.addLast(sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH)
                    if (window.size > 50) window.removeFirst()
                    if (window.size >= 25) deviation = motionDeviation(window)
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
            try {
                awaitCancellation()
            } finally {
                manager.unregisterListener(listener)
                deviation = null
            }
        }
    }
    return deviation
}
