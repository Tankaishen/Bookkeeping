package com.bookkeeping.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

object ImageCompressor {
    fun compress(context: Context, uri: Uri, maxDimension: Int = 1920, quality: Int = 80): File? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return null
            val bitmap = BitmapFactory.decodeStream(inputStream)
            inputStream.close()

            val scale = minOf(maxDimension.toFloat() / bitmap.width, maxDimension.toFloat() / bitmap.height, 1f)
            val scaled = if (scale < 1f) Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true) else bitmap

            val file = File(context.cacheDir, "attach_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { out -> scaled.compress(Bitmap.CompressFormat.JPEG, quality, out) }
            if (scaled != bitmap) scaled.recycle()
            bitmap.recycle()
            file
        } catch (e: Exception) { null }
    }
}
