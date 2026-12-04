package com.gatel.attendance

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

const val GEOFENCE_METERS = 50.0
const val MAX_ACCURACY_METERS = 50f
/** Standard deviation of acceleration, in g, above which a capture is flagged. */
const val STEADY_LIMIT_G = 0.05f

data class Worker(
    val name: String = "Marcus Tan",
    val id: String = "TECH-408",
    val division: String = "High-Voltage Substation Ops",
    val shift: String = "07:00–15:30",
)

data class Site(val name: String, val gate: String, val latitude: Double, val longitude: Double)

val DefaultSite = Site("Jurong Substation North", "Gate B", 1.2897, 103.8501)

enum class Checkpoint(val label: String) { ARRIVAL("Arrival"), INSPECTION("Site Inspection"), DEPARTURE("Departure") }

enum class Flag(val label: String) {
    MOTION("Motion Flagged"),
    GEOFENCE("Outside Geofence"),
    ACCURACY("Low GPS Accuracy"),
    MOCK("Mock Location"),
}

/** Everything locked in at the moment the shutter is pressed. */
data class Stamp(
    val timeMillis: Long,
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    val mock: Boolean,
    val motionG: Float,
)

data class Record(
    val id: String,
    val siteName: String,
    val gate: String,
    val distanceMeters: Double,
    val stamp: Stamp,
    val checkpoint: Checkpoint,
    val note: String,
    val rearPhoto: String,
    val frontPhoto: String?,
    val synced: Boolean = false,
) {
    val flags: List<Flag> get() = flagsFor(stamp, distanceMeters)
    val verified: Boolean get() = flags.isEmpty()
}

fun flagsFor(stamp: Stamp, distanceMeters: Double): List<Flag> = buildList {
    if (stamp.motionG > STEADY_LIMIT_G) add(Flag.MOTION)
    if (distanceMeters > GEOFENCE_METERS) add(Flag.GEOFENCE)
    if (stamp.accuracy > MAX_ACCURACY_METERS) add(Flag.ACCURACY)
    if (stamp.mock) add(Flag.MOCK)
}

fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    return 2 * 6_371_000.0 * asin(sqrt(a.coerceIn(0.0, 1.0)))
}

/** Standard deviation of a window of acceleration magnitudes, in g. */
fun motionDeviation(samples: Collection<Float>): Float {
    if (samples.size < 2) return 0f
    val mean = samples.sum() / samples.size
    return sqrt(samples.sumOf { ((it - mean) * (it - mean)).toDouble() } / samples.size).toFloat()
}

fun formatCoords(lat: Double, lon: Double): String = String.format(
    Locale.US, "%.4f° %s, %.4f° %s",
    kotlin.math.abs(lat), if (lat >= 0) "N" else "S",
    kotlin.math.abs(lon), if (lon >= 0) "E" else "W",
)

fun formatTime(millis: Long, pattern: String, zone: ZoneId = ZoneId.systemDefault()): String =
    DateTimeFormatter.ofPattern(pattern, Locale.US).withZone(zone).format(Instant.ofEpochMilli(millis))

fun formatStampTime(millis: Long): String = formatTime(millis, "yyyy-MM-dd HH:mm:ss O")
