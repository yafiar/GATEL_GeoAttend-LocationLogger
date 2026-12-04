package com.gatel.attendance

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.util.Locale

private enum class Filter(val label: String, val matches: (Record) -> Boolean) {
    ALL("All", { true }),
    VERIFIED("Verified", { it.verified }),
    MOTION("Motion Flagged", { Flag.MOTION in it.flags }),
    PENDING("Pending Sync", { !it.synced }),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecordBadges(record: Record) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Badge("GPS ±${record.stamp.accuracy.toInt()}m", Icons.Outlined.GpsFixed)
        if (record.verified) Badge("Verified", Icons.Outlined.CheckCircle)
        record.flags.forEach { Badge(it.label, Icons.Outlined.Warning, warn = true) }
        if (!record.synced) Badge("Pending Sync", Icons.Outlined.Cloud, warn = true)
    }
}

@Composable
fun HistoryScreen(vm: AppViewModel, open: (Record) -> Unit) {
    var filter by remember { mutableStateOf(Filter.ALL) }
    val shown = vm.records.filter(filter.matches)

    LazyColumn(Modifier.fillMaxSize()) {
        item {
            BrandHeader("Attendance Log")
            Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text("${vm.worker.name} · #${vm.worker.id}", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "${vm.records.size} Records Logged · ${vm.records.count { !it.synced }} Queued",
                        fontSize = 12.sp, color = Gatel.Muted,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Heading("Recent Logs", 26, Modifier.weight(1f))
                    Text("${shown.size} Entries", fontSize = 11.sp)
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Filter.entries.forEach { Chip(it.label, filter == it) { filter = it } }
                }
                if (shown.isEmpty()) Text("No records yet.", Modifier.padding(vertical = 24.dp), color = Gatel.Muted)
            }
        }
        items(shown, key = { it.id }) { record ->
            Column(
                Modifier.fillMaxWidth().clickable { open(record) }.padding(24.dp, 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row {
                    Text(record.siteName, Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(formatTime(record.stamp.timeMillis, "HH:mm"), fontSize = 11.sp)
                }
                Text(
                    "${formatTime(record.stamp.timeMillis, "MMM d")} · ${formatCoords(record.stamp.latitude, record.stamp.longitude)}",
                    fontSize = 12.sp,
                )
                RecordBadges(record)
            }
            HorizontalDivider(Modifier.padding(horizontal = 24.dp), color = Gatel.Line)
        }
    }
}

private fun share(context: Context, vm: AppViewModel, record: Record) {
    val text = buildString {
        appendLine("GATEL attendance record ${record.id}")
        appendLine("${vm.worker.name} #${vm.worker.id} — ${record.checkpoint.label}")
        appendLine(formatStampTime(record.stamp.timeMillis))
        appendLine("${record.siteName} ${record.gate}".trim())
        appendLine("${formatCoords(record.stamp.latitude, record.stamp.longitude)} (±${record.stamp.accuracy.toInt()}m)")
        appendLine("Status: " + if (record.verified) "Verified" else record.flags.joinToString { it.label })
        if (record.note.isNotEmpty()) appendLine("Note: ${record.note}")
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", vm.store.photo(record.rearPhoto))
    val send = Intent(Intent.ACTION_SEND).setType("image/jpeg")
        .putExtra(Intent.EXTRA_TEXT, text)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = android.content.ClipData.newRawUri("photo", uri)
    context.startActivity(Intent.createChooser(send, "Export record"))
}

@Composable
fun DetailScreen(vm: AppViewModel, record: Record, back: () -> Unit) {
    val context = LocalContext.current
    val stamp = record.stamp
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.padding(24.dp, 14.dp), verticalAlignment = Alignment.CenterVertically) {
            SquareButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back to history", back)
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text("Attendance Record", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text("ID #${record.id}", fontSize = 12.sp)
            }
            if (record.verified) Badge("Verified", Icons.Outlined.CheckCircle)
            else Badge("Flagged", Icons.Outlined.Warning, warn = true)
        }
        Box(Modifier.fillMaxWidth().height(260.dp)) {
            Photo(vm.store.photo(record.rearPhoto), "Site photo", Modifier.fillMaxSize(), 0.dp)
            Photo(
                record.frontPhoto?.let { vm.store.photo(it) }, "Worker photo",
                Modifier.align(Alignment.TopStart).padding(16.dp).size(96.dp), 12.dp, bordered = true,
            )
        }
        Column(Modifier.padding(24.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Heading("Verification Breakdown", 18, Modifier.weight(1f))
                Text(record.checkpoint.label, fontSize = 12.sp, color = Gatel.Primary)
            }
            RecordBadges(record)
            Field("Date & Time", formatStampTime(stamp.timeMillis))
            Field(
                "Site / Location Name",
                listOf(record.siteName, record.gate).filter { it.isNotEmpty() }.joinToString(" — "),
                if (record.distanceMeters <= GEOFENCE_METERS) "Inside assigned 50m geofence"
                else "${record.distanceMeters.toInt()} m from site (outside 50m geofence)",
            )
            Field("Latitude & Longitude", formatCoords(stamp.latitude, stamp.longitude), "Accuracy ±${stamp.accuracy.toInt()}m")
            Field(
                "Accelerometer at Capture",
                if (stamp.motionG <= STEADY_LIMIT_G) "Device Steady" else "Device Moving",
                String.format(Locale.US, "%.3fg variation", stamp.motionG),
            )
            Field("Field Note", record.note.ifEmpty { "—" })
            ActionButton("Export / Share", kind = ButtonKind.SECONDARY, icon = Icons.Outlined.Share) {
                share(context, vm, record)
            }
            ActionButton("Re-Sync Record", kind = ButtonKind.SECONDARY, icon = Icons.Outlined.Sync) {
                Toast.makeText(context, "No server is set up yet. The record is saved on this phone.", Toast.LENGTH_LONG).show()
            }
        }
    }
}
