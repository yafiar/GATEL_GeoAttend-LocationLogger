package com.gatel.attendance

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel

/** A photo stays usable for this long before it has to be retaken. */
const val PHOTO_VALID_MILLIS = 5 * 60_000L

data class Capture(val stamp: Stamp, val rearPhoto: String, val frontPhoto: String?)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val store = Store(app)
    val worker = Worker()

    var records by mutableStateOf(store.load())
        private set
    var site by mutableStateOf(store.site)
        private set
    var signedIn by mutableStateOf(store.signedIn)
        private set
    var avatar by mutableStateOf(store.avatar)
        private set

    var capture by mutableStateOf<Capture?>(null)
    var checkpoint by mutableStateOf(Checkpoint.ARRIVAL)
    var note by mutableStateOf("")

    fun record(): Record? {
        val c = capture ?: return null
        if (System.currentTimeMillis() - c.stamp.timeMillis > PHOTO_VALID_MILLIS) {
            discardCapture()
            return null
        }
        val record = Record(
            id = "GT-" + c.stamp.timeMillis.toString(36).uppercase(),
            siteName = site.name,
            gate = site.gate,
            distanceMeters = distanceMeters(c.stamp.latitude, c.stamp.longitude, site.latitude, site.longitude),
            stamp = c.stamp,
            checkpoint = checkpoint,
            note = note.trim(),
            rearPhoto = c.rearPhoto,
            frontPhoto = c.frontPhoto,
        )
        val updated = listOf(record) + records
        store.save(updated)
        records = updated
        capture = null
        note = ""
        return record
    }

    fun discardCapture() {
        capture?.let { c ->
            store.photo(c.rearPhoto).delete()
            c.frontPhoto?.let { store.photo(it).delete() }
        }
        capture = null
    }

    fun updateSite(new: Site?) {
        if (new == null) store.resetSite() else store.site = new
        site = store.site
    }

    fun updateSignedIn(value: Boolean) {
        if (!value) {
            discardCapture()
            note = ""
        }
        store.signedIn = value
        signedIn = value
    }

    fun updateAvatar(name: String) {
        avatar?.takeIf { it != name }?.let { store.photo(it).delete() }
        store.avatar = name
        avatar = name
    }
}
