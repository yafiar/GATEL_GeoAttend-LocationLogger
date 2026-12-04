package com.gatel.attendance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

@Composable
private fun SensorTitle(icon: ImageVector, title: String, trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(20.dp), Gatel.Primary)
        Text(title, Modifier.padding(start = 6.dp).weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Medium)
        trailing()
    }
}

@Composable
fun CheckInScreen(vm: AppViewModel, openCamera: () -> Unit, onRecorded: (Record) -> Unit) {
    val permissions = rememberPermissions()
    val location = rememberLocation(permissions.location)
    val motion = rememberMotion()
    val now by rememberNow()
    var message by remember { mutableStateOf<String?>(null) }
    val site = vm.site
    val capture = vm.capture
    val distance = location?.let { distanceMeters(it.latitude, it.longitude, site.latitude, site.longitude) }

    LaunchedEffect(Unit) {
        if (!permissions.camera || !permissions.location) permissions.request()
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        BrandHeader("Field Check-In")
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${vm.worker.name} · #${vm.worker.id}", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text(listOf(site.name, site.gate).filter { it.isNotEmpty() }.joinToString(" — "), fontSize = 12.sp, color = Gatel.Muted)
                }
                Badge(vm.worker.shift, Icons.Outlined.Schedule)
            }
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Heading("Live Verification", 24, Modifier.weight(1f))
                Text(formatTime(now, "HH:mm:ss O"), fontSize = 10.sp)
            }
            if (!permissions.camera || !permissions.location) {
                ActionButton("Allow camera and precise location", kind = ButtonKind.SECONDARY) { permissions.request() }
                Text("If nothing happens, enable them in Android Settings.", fontSize = 11.sp, color = Gatel.Muted)
            }

            SensorTitle(Icons.Outlined.GpsFixed, "GPS Lock") {
                when {
                    distance == null -> Badge("Searching", Icons.Outlined.HourglassEmpty, warn = true)
                    distance <= GEOFENCE_METERS -> Badge("Geofence Matched", Icons.Outlined.CheckCircle)
                    else -> Badge("${distance.toInt()} m from site", Icons.Outlined.Warning, warn = true)
                }
            }
            Row(Modifier.fillMaxWidth().background(Gatel.Surface, RoundedCornerShape(8.dp)).padding(12.dp, 8.dp)) {
                Text(
                    location?.let { formatCoords(it.latitude, it.longitude) } ?: "Waiting for a GPS fix…",
                    Modifier.weight(1f), fontSize = 13.sp,
                )
                if (location != null) Text("±${location.accuracy.toInt()}m", fontSize = 12.sp)
            }

            val steady = motion != null && motion <= STEADY_LIMIT_G
            SensorTitle(Icons.Outlined.Sensors, "Accelerometer") {
                Text(motion?.let { String.format(Locale.US, "%.2fg · 3-Axis", it) } ?: "—", fontSize = 11.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (motion == null) "Reading sensor…" else if (steady) "Device Steady — Ready" else "Device Moving — Hold still",
                    Modifier.weight(1f), fontSize = 13.sp, color = if (steady) Gatel.Primary else Gatel.Muted,
                )
                repeat(4) {
                    Box(Modifier.size(12.dp, 8.dp).background(if (steady) Color(0xFF0F766E) else Gatel.Line, RoundedCornerShape(6.dp)))
                }
            }

            SensorTitle(Icons.Outlined.PhotoCamera, "Photo Evidence") {
                ActionButton(
                    if (capture == null) "Open Camera" else "Retake", Modifier,
                    ButtonKind.SECONDARY, Icons.Outlined.PhotoCamera, onClick = openCamera,
                )
            }
            Box(Modifier.fillMaxWidth().height(180.dp)) {
                Photo(capture?.let { vm.store.photo(it.rearPhoto) }, "Site photo", Modifier.fillMaxSize())
                Photo(
                    capture?.frontPhoto?.let { vm.store.photo(it) }, "Worker photo",
                    Modifier.align(Alignment.BottomStart).padding(12.dp).size(80.dp), 12.dp, bordered = true,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    capture?.let { "Stamped ${formatTime(it.stamp.timeMillis, "HH:mm:ss")} · valid for 5 minutes" }
                        ?: "Timestamp & GPS stamp lock at capture",
                    Modifier.weight(1f), fontSize = 11.sp, color = Gatel.Muted,
                )
                Badge("Required", Icons.Outlined.Lock)
            }

            Text("Shift Checkpoint", fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Checkpoint.entries.forEach { Chip(it.label, vm.checkpoint == it) { vm.checkpoint = it } }
            }
            OutlinedTextField(
                vm.note, { vm.note = it.take(300) }, Modifier.fillMaxWidth(),
                label = { Text("Field Notes (Optional)") },
            )
            message?.let { Text(it, fontSize = 12.sp, color = Gatel.Danger) }
            ActionButton(
                "Record Verified Attendance", Modifier.fillMaxWidth().padding(bottom = 24.dp),
                icon = Icons.Outlined.VerifiedUser, enabled = capture != null,
            ) {
                val result = runCatching { vm.record() }
                val record = result.getOrNull()
                message = when {
                    result.isFailure -> "Could not save the record. Check free storage and try again."
                    record == null -> "The photo is more than 5 minutes old. Please retake it."
                    else -> null
                }
                record?.let(onRecorded)
            }
        }
    }
}
