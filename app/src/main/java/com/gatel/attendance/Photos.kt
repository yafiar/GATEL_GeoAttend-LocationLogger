package com.gatel.attendance

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import androidx.exifinterface.media.ExifInterface
import java.io.File

/** Decodes a photo, downscaled and turned upright according to its EXIF data. */
fun loadUpright(file: File, maxSide: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
    val bitmap = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
        ?: return null
    val exif = ExifInterface(file)
    val matrix = Matrix()
    if (exif.isFlipped) matrix.postScale(-1f, 1f)
    matrix.postRotate(exif.rotationDegrees.toFloat())
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}

private fun Bitmap.writeJpeg(file: File) =
    file.outputStream().use { check(compress(Bitmap.CompressFormat.JPEG, 90, it)) }

/** Burns the time, site and coordinates into the picture itself. */
fun stampPhoto(file: File, stamp: Stamp, siteName: String) {
    val source = requireNotNull(loadUpright(file, 2000)) { "Could not read photo" }
    val bitmap = source.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = Canvas(bitmap)
    val size = bitmap.width / 34f
    val lines = listOf(
        formatStampTime(stamp.timeMillis),
        "${formatCoords(stamp.latitude, stamp.longitude)}  ±${stamp.accuracy.toInt()}m",
        siteName,
    )
    val background = Paint().apply { color = Color.argb(160, 0, 0, 0) }
    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = size }
    val top = bitmap.height - size * (lines.size * 1.4f + 1f)
    canvas.drawRect(0f, top, bitmap.width.toFloat(), bitmap.height.toFloat(), background)
    lines.forEachIndexed { i, line -> canvas.drawText(line, size, top + size * 1.4f * (i + 1), text) }
    bitmap.writeJpeg(file)
}

/** Centre square crop of a picked photo; zoom above 1 crops closer. */
fun saveAvatar(source: File, target: File, zoom: Float) {
    val bitmap = requireNotNull(loadUpright(source, 1200)) { "Could not read photo" }
    val side = (minOf(bitmap.width, bitmap.height) / zoom).toInt()
    Bitmap.createBitmap(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side)
        .writeJpeg(target)
}
