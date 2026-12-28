package com.billstracker.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.LruCache
import java.io.ByteArrayOutputStream
import kotlin.math.max

/** Turns a picked image into a small category icon, stored as Base64 WebP text on the category. */
object IconImage {
    private const val ICON_SIZE = 192
    private const val MAX_SOURCE = 1280
    private val cache = LruCache<String, Bitmap>(40)

    /** Reads a picked image, upright and scaled down to a workable size. Null if it can't be read. */
    fun load(context: Context, uri: Uri): Bitmap? =
        runCatching { if (Build.VERSION.SDK_INT >= 28) decode28(context, uri) else decodeLegacy(context, uri) }.getOrNull()

    @androidx.annotation.RequiresApi(28)
    private fun decode28(context: Context, uri: Uri): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
            val longest = max(info.size.width, info.size.height)
            if (longest > MAX_SOURCE) decoder.setTargetSize(
                (info.size.width.toLong() * MAX_SOURCE / longest).toInt().coerceAtLeast(1),
                (info.size.height.toLong() * MAX_SOURCE / longest).toInt().coerceAtLeast(1),
            )
        }

    private fun decodeLegacy(context: Context, uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        options.inJustDecodeBounds = false
        options.inSampleSize = 1
        while (max(options.outWidth, options.outHeight) / options.inSampleSize > MAX_SOURCE) options.inSampleSize *= 2
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        val orientation = runCatching {
            resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }
        }.getOrNull()
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(degrees) }, true)
    }

    /** Crops [source] to what [frame] shows. Transparent areas stay transparent. */
    fun encode(source: Bitmap, frame: CropFrame): String {
        // Draw large, then halve twice: one big reduction would leave jagged edges.
        val big = ICON_SIZE * 4
        var icon = Bitmap.createBitmap(big, big, Bitmap.Config.ARGB_8888)
        val left = frame.left * big
        val top = frame.top * big
        Canvas(icon).drawBitmap(
            source, null, RectF(left, top, left + frame.width * big, top + frame.height * big),
            Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG),
        )
        repeat(2) { icon = Bitmap.createScaledBitmap(icon, icon.width / 2, icon.height / 2, true) }
        val out = ByteArrayOutputStream()
        @Suppress("DEPRECATION") // WEBP_LOSSY needs Android 11; this is the same thing below quality 100.
        icon.compress(Bitmap.CompressFormat.WEBP, 90, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    /** Makes an icon from one of the app's own drawings, with a little space around it. */
    fun encodeDrawing(context: Context, drawing: Int): String {
        val size = ICON_SIZE * 4
        val margin = size / 6
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        context.getDrawable(drawing)!!.apply {
            setBounds(margin, margin, size - margin, size - margin)
            draw(Canvas(bitmap))
        }
        return encode(bitmap, CropFrame.cover(size, size))
    }

    /** The icon made by [encode], or null if the text is damaged. */
    fun decode(image: String): Bitmap? = cache.get(image) ?: runCatching {
        val bytes = Base64.decode(image, Base64.NO_WRAP)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()?.also { cache.put(image, it) }
}
