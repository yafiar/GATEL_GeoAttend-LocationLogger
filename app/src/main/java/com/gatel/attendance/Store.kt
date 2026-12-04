package com.gatel.attendance

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** On-device storage: records in a JSON file, photos beside it. */
class Store(context: Context) {
    val photoDir = File(context.filesDir, "photos").apply { mkdirs() }
    private val file = AtomicFile(File(context.filesDir, "records.json"))
    private val prefs = context.getSharedPreferences("gatel", Context.MODE_PRIVATE)

    fun photo(name: String) = File(photoDir, name)

    fun load(): List<Record> {
        if (!file.baseFile.exists()) return emptyList()
        val array = JSONArray(String(file.readFully()))
        return (0 until array.length()).map { fromJson(array.getJSONObject(it)) }
    }

    fun save(records: List<Record>) {
        val bytes = JSONArray(records.map { toJson(it) }).toString().toByteArray()
        val out = file.startWrite()
        try {
            out.write(bytes)
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
    }

    var site: Site
        get() = if (!prefs.contains("lat")) DefaultSite else Site(
            prefs.getString("siteName", DefaultSite.name)!!,
            prefs.getString("gate", "")!!,
            prefs.getString("lat", null)!!.toDouble(),
            prefs.getString("lon", null)!!.toDouble(),
        )
        set(s) = prefs.edit().putString("siteName", s.name).putString("gate", s.gate)
            .putString("lat", s.latitude.toString()).putString("lon", s.longitude.toString()).apply()

    fun resetSite() = prefs.edit().remove("lat").remove("lon").remove("siteName").remove("gate").apply()

    var signedIn: Boolean
        get() = prefs.getBoolean("signedIn", true)
        set(v) = prefs.edit().putBoolean("signedIn", v).apply()

    var avatar: String?
        get() = prefs.getString("avatar", null)
        set(v) = prefs.edit().putString("avatar", v).apply()

    private fun toJson(r: Record) = JSONObject()
        .put("id", r.id).put("site", r.siteName).put("gate", r.gate).put("distance", r.distanceMeters)
        .put("time", r.stamp.timeMillis).put("lat", r.stamp.latitude).put("lon", r.stamp.longitude)
        .put("accuracy", r.stamp.accuracy.toDouble()).put("mock", r.stamp.mock)
        .put("motion", r.stamp.motionG.toDouble()).put("checkpoint", r.checkpoint.name)
        .put("note", r.note).put("rear", r.rearPhoto).put("front", r.frontPhoto ?: "")
        .put("synced", r.synced)

    private fun fromJson(o: JSONObject) = Record(
        id = o.getString("id"),
        siteName = o.getString("site"),
        gate = o.getString("gate"),
        distanceMeters = o.getDouble("distance"),
        stamp = Stamp(
            o.getLong("time"), o.getDouble("lat"), o.getDouble("lon"),
            o.getDouble("accuracy").toFloat(), o.getBoolean("mock"), o.getDouble("motion").toFloat(),
        ),
        checkpoint = Checkpoint.valueOf(o.getString("checkpoint")),
        note = o.getString("note"),
        rearPhoto = o.getString("rear"),
        frontPhoto = o.getString("front").ifEmpty { null },
        synced = o.getBoolean("synced"),
    )
}
