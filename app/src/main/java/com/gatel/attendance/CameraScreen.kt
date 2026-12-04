package com.gatel.attendance

import android.content.Context
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private suspend fun cameraProvider(context: Context): ProcessCameraProvider = suspendCancellableCoroutine { c ->
    val future = ProcessCameraProvider.getInstance(context)
    future.addListener(
        { runCatching { future.get() }.fold(c::resume, c::resumeWithException) },
        ContextCompat.getMainExecutor(context),
    )
}

private suspend fun ImageCapture.takeTo(context: Context, file: File): Unit = suspendCancellableCoroutine { c ->
    takePicture(
        ImageCapture.OutputFileOptions.Builder(file).build(),
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(results: ImageCapture.OutputFileResults) = c.resume(Unit)
            override fun onError(exception: ImageCaptureException) = c.resumeWithException(exception)
        },
    )
}

/**
 * Takes the site photo with the rear camera, then switches and takes the worker's photo
 * with the front camera. Sequential because many phones cannot run both at once.
 */
@Composable
fun CameraScreen(vm: AppViewModel, onClose: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val permissions = rememberPermissions()
    val location = rememberLocation(permissions.location)
    val motion = rememberMotion()
    val now by rememberNow()

    val previewView = remember { PreviewView(context) }
    val imageCapture = remember { ImageCapture.Builder().build() }
    var front by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun bind(useFront: Boolean) {
        val provider = cameraProvider(context)
        val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
        val selector = if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        provider.unbindAll()
        provider.bindToLifecycle(owner, selector, preview, imageCapture)
    }

    LaunchedEffect(permissions.camera) {
        if (!permissions.camera) return@LaunchedEffect
        runCatching { bind(false) }
            .onSuccess { ready = true }
            .onFailure { error = "Camera unavailable: ${it.message}" }
    }
    DisposableEffect(Unit) {
        onDispose {
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({ future.get().unbindAll() }, ContextCompat.getMainExecutor(context))
        }
    }

    val canShoot = ready && !busy && location != null && motion != null

    fun shoot() {
        val stamp = location?.toStamp(motion ?: return) ?: return
        val siteName = vm.site.name
        busy = true
        error = null
        scope.launch {
            val rear = "rear-${stamp.timeMillis}.jpg"
            val selfie = "front-${stamp.timeMillis}.jpg"
            try {
                imageCapture.takeTo(context, vm.store.photo(rear))
                withContext(Dispatchers.Default) { stampPhoto(vm.store.photo(rear), stamp, siteName) }
                // The record can still be saved if there is no usable front camera.
                val selfieSaved = runCatching {
                    front = true
                    bind(true)
                    delay(1500) // let exposure settle and give the worker time to look
                    imageCapture.takeTo(context, vm.store.photo(selfie))
                }.isSuccess
                vm.discardCapture()
                vm.capture = Capture(stamp, rear, selfie.takeIf { selfieSaved })
                onClose()
            } catch (e: Exception) {
                vm.store.photo(rear).delete()
                error = "Capture failed: ${e.message}"
                front = false
                busy = false
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Color.White)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SquareButton(Icons.Outlined.Close, "Close camera", onClose)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Badge(location?.let { "±${it.accuracy.toInt()}m" } ?: "No GPS", Icons.Outlined.GpsFixed)
                Badge(
                    if (motion == null) "Reading" else if (motion <= STEADY_LIMIT_G) "Steady" else "Moving",
                    Icons.Outlined.Sensors,
                )
            }
            Badge("Stamp", Icons.Outlined.Lock)
        }
        Column(Modifier.weight(1f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.Center) {
            Column(Modifier.weight(1f, fill = false).clip(RoundedCornerShape(12.dp))) {
                Box(Modifier.weight(1f, fill = false).fillMaxWidth().height(460.dp).background(Color(0xFF0B1C30))) {
                    if (permissions.camera) {
                        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                    } else {
                        Box(Modifier.fillMaxSize().clickable(onClick = permissions.request), Alignment.Center) {
                            Text("Tap to allow camera and location", color = Color.White)
                        }
                    }
                    Box(Modifier.fillMaxSize().padding(16.dp).border(1.dp, Color(0x993E4947), RoundedCornerShape(6.dp)))
                    if (busy) CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
                }
                Row(
                    Modifier.fillMaxWidth().background(Gatel.Surface).padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(formatStampTime(now), fontSize = 10.sp, color = Gatel.Ink)
                    Text(
                        location?.let { formatCoords(it.latitude, it.longitude) } ?: "Waiting for GPS…",
                        fontSize = 10.sp, color = Gatel.Ink,
                    )
                }
            }
            Text(
                error ?: if (front) "Now look at the front camera." else
                    "Rear photo first, then front camera, with a locked timestamp.",
                Modifier.fillMaxWidth().padding(top = 8.dp),
                color = if (error != null) Gatel.Danger else Gatel.Muted,
                fontSize = 13.sp, textAlign = TextAlign.Center,
            )
        }
        Box(Modifier.fillMaxWidth().padding(24.dp, 20.dp)) {
            Column(Modifier.align(Alignment.CenterStart)) {
                Text("Dual-Cam", fontSize = 12.sp, color = Gatel.Ink)
                Text(if (canShoot) "Active" else "Waiting", fontSize = 12.sp, color = Gatel.Primary)
            }
            val tint = if (canShoot) Gatel.Primary else Gatel.Muted
            Box(
                Modifier.align(Alignment.Center).size(64.dp).border(4.dp, tint, CircleShape)
                    .padding(10.dp).clip(CircleShape).background(tint)
                    .clickable(enabled = canShoot) { shoot() },
                Alignment.Center,
            ) {
                Icon(Icons.Outlined.PhotoCamera, "Capture photos", tint = Color.White)
            }
        }
    }
}
