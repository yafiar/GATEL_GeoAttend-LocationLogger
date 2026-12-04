package com.gatel.attendance

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

@Composable
fun SitesScreen(vm: AppViewModel, goToCheckIn: () -> Unit) {
    val permissions = rememberPermissions()
    val location = rememberLocation(permissions.location)
    val site = vm.site
    val lastPhoto = vm.records.firstOrNull { it.siteName == site.name }?.rearPhoto
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        BrandHeader("Sites")
        Column(Modifier.padding(24.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Heading("Your assigned site", 26)
            Text(vm.worker.division, color = Gatel.Muted, fontSize = 14.sp)
            Photo(lastPhoto?.let { vm.store.photo(it) }, "Latest site photo", Modifier.fillMaxWidth().height(180.dp))
            Text("PRIMARY SITE", fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Heading(site.name, 20)
            Field("Coordinates", formatCoords(site.latitude, site.longitude), "${GEOFENCE_METERS.toInt()}m geofence")
            Field("Shift window", vm.worker.shift)
            Field("Assigned worker", "${vm.worker.name} · #${vm.worker.id}")
            ActionButton("Go to Check-In", onClick = goToCheckIn)

            // Lets you try geofencing away from the real site. Remove before real use.
            Text("Testing", Modifier.padding(top = 16.dp), fontSize = 12.sp, fontWeight = FontWeight.Medium)
            if (!permissions.location) {
                ActionButton("Allow precise location", kind = ButtonKind.SECONDARY) { permissions.request() }
            }
            ActionButton("Use my location as a test site", kind = ButtonKind.SECONDARY, enabled = location != null) {
                location?.let { vm.updateSite(Site("Test Site", "", it.latitude, it.longitude)) }
            }
            ActionButton("Restore assigned site", kind = ButtonKind.SECONDARY) { vm.updateSite(null) }
        }
    }
}

@Composable
private fun Avatar(vm: AppViewModel, modifier: Modifier) {
    Photo(vm.avatar?.let { vm.store.photo(it) }, "Profile picture", modifier.clip(CircleShape), 48.dp)
}

@Composable
fun ProfileScreen(vm: AppViewModel) {
    var editing by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    val worker = vm.worker

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        BrandHeader("Worker Profile")
        Column(Modifier.padding(24.dp, 28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Avatar(vm, Modifier.size(96.dp))
                Column {
                    Heading(worker.name)
                    Text(worker.division, fontSize = 13.sp, color = Gatel.Muted)
                    Text("ID #${worker.id}", fontSize = 12.sp, color = Gatel.Muted)
                    TextButton({ editing = true }, contentPadding = PaddingValues(0.dp)) {
                        Icon(Icons.Outlined.Edit, null, Modifier.size(18.dp))
                        Text("  Edit Profile Picture", fontSize = 12.sp)
                    }
                }
            }
            Heading("Field Assignment", 18, Modifier.padding(top = 24.dp))
            listOf(
                "Name" to worker.name, "Division" to worker.division,
                "Primary Site" to vm.site.name, "Shift Window" to worker.shift,
            ).forEach { (term, value) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(term, fontSize = 12.sp, color = Gatel.Muted)
                    Text(value, fontSize = 13.sp)
                }
                HorizontalDivider(color = Gatel.Line)
            }
            ActionButton(
                "Sign Out", Modifier.fillMaxWidth().padding(top = 24.dp),
                ButtonKind.DANGER, Icons.AutoMirrored.Outlined.Logout,
            ) { confirmSignOut = true }
        }
    }

    if (editing) EditPictureDialog(vm) { editing = false }
    if (confirmSignOut) AlertDialog(
        onDismissRequest = { confirmSignOut = false },
        title = { Text("Sign out?") },
        text = { Text("You’ll leave the worker profile. Saved records stay on this phone.") },
        confirmButton = { TextButton({ vm.updateSignedIn(false) }) { Text("Sign Out", color = Gatel.Danger) } },
        dismissButton = { TextButton({ confirmSignOut = false }) { Text("Stay signed in") } },
    )
}

@Composable
private fun EditPictureDialog(vm: AppViewModel, close: () -> Unit) {
    val context = LocalContext.current
    var picked by remember { mutableStateOf<File?>(null) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var failed by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        failed = runCatching {
            val temp = File.createTempFile("pick", ".jpg", context.cacheDir)
            context.contentResolver.openInputStream(uri)!!.use { input -> temp.outputStream().use { input.copyTo(it) } }
            picked = temp
        }.isFailure
    }
    val source = picked ?: vm.avatar?.let { vm.store.photo(it) }

    AlertDialog(
        onDismissRequest = close,
        title = { Text("Edit profile picture") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(192.dp).clip(CircleShape)) {
                    Photo(source, "Crop preview", Modifier.fillMaxSize().graphicsLayer(scaleX = zoom, scaleY = zoom), 0.dp)
                }
                ActionButton("Choose photo", kind = ButtonKind.SECONDARY) {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Original", zoom == 1f) { zoom = 1f }
                    Chip("Closer crop", zoom > 1f) { zoom = 1.4f }
                }
                if (failed) Text("Could not use that photo.", color = Gatel.Danger)
            }
        },
        confirmButton = {
            TextButton(
                enabled = source != null,
                onClick = {
                    val name = "avatar-${System.currentTimeMillis()}.jpg"
                    failed = runCatching { saveAvatar(source!!, vm.store.photo(name), zoom) }.isFailure
                    if (!failed) {
                        vm.updateAvatar(name)
                        close()
                    }
                },
            ) { Text("Save photo") }
        },
        dismissButton = { TextButton(close) { Text("Cancel") } },
    )
}

@Composable
fun SignedOutScreen(vm: AppViewModel) {
    Column(Modifier.fillMaxSize()) {
        BrandHeader("Signed out")
        Column(Modifier.padding(24.dp, 28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Heading("You’re signed out", 26)
            Text("GATEL worker attendance", color = Gatel.Muted)
            ActionButton("Return as ${vm.worker.name}") { vm.updateSignedIn(true) }
            Text("Prototype only · no authentication is performed.", fontSize = 12.sp, color = Gatel.Muted)
        }
    }
}
