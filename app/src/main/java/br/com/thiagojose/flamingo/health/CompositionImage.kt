package br.com.thiagojose.flamingo.health

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val MODEL_NAME = "por"
private const val MODEL_LENGTH = 1_982_756L
private const val MAX_SOURCE_PIXELS = 16_000_000L
private const val MAX_OCR_PIXELS = 3_300_000
private val engineLock = Any()

/** The selected image is decoded by Android. Only pixels, never a path or URI, reach the native engine. */
internal fun readCompositionImage(context: Context, bytes: ByteArray): String = synchronized(engineLock) {
    val source = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
    val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val width = info.size.width
        val height = info.size.height
        val area = width.toLong() * height
        require(!info.isAnimated && info.mimeType in setOf("image/png", "image/jpeg", "image/webp"))
        require(width in 100..8192 && height in 60..8192 && area <= MAX_SOURCE_PIXELS)
        val scale = min(1.0, sqrt(MAX_OCR_PIXELS.toDouble() / area))
        decoder.setTargetSize((width * scale).roundToInt(), (height * scale).roundToInt())
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
    }
    val width = bitmap.width
    val height = bitmap.height
    val pixels = try {
        bitmap.grayscale()
    } finally {
        bitmap.recycle()
    }
    // The engine isn't thread-safe. A fresh instance also prevents adaptation across diary entries.
    val directory = installModel(context)
    val engine = TessBaseAPI()
    try {
        check(engine.init(directory.absolutePath, MODEL_NAME, TessBaseAPI.OEM_LSTM_ONLY))
        engine.pageSegMode = TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK
        engine.setImage(pixels, width, height, 1, width)
        engine.getUTF8Text().orEmpty().trim()
    } finally {
        engine.recycle()
        pixels.fill(0)
    }
}

private fun Bitmap.grayscale(): ByteArray {
    val result = ByteArray(width * height)
    val row = IntArray(width)
    var total = 0L
    for (y in 0 until height) {
        getPixels(row, 0, width, 0, y, width, 1)
        for (x in row.indices) {
            val pixel = row[x]
            val red = (pixel ushr 16) and 255
            val green = (pixel ushr 8) and 255
            val blue = pixel and 255
            val shade = (red * 77 + green * 150 + blue * 29) ushr 8
            val value = 255 - (255 - shade) * (pixel ushr 24) / 255
            result[y * width + x] = value.toByte()
            total += value
        }
    }
    // Tesseract expects dark glyphs on light backgrounds, including when One UI is in dark mode.
    if (total < 128L * result.size) {
        for (i in result.indices) result[i] = result[i].toInt().inv().toByte()
    }
    return result
}

private fun installModel(context: Context): File {
    // Only the bundled language model is cached. No screenshot or recognized text is persisted.
    val directory = File(context.noBackupFilesDir, "ocr-c4932b93")
    val model = File(directory, "tessdata/por.traineddata")
    if (model.length() == MODEL_LENGTH) return directory
    val parent = requireNotNull(model.parentFile)
    check(parent.isDirectory || parent.mkdirs())
    val pending = File(parent, "por.tmp")
    try {
        context.assets.open("tessdata/por.traineddata").use { input ->
            pending.outputStream().use { output -> check(input.copyTo(output) == MODEL_LENGTH) }
        }
        check(pending.renameTo(model))
    } finally {
        if (pending.exists()) pending.delete()
    }
    return directory
}
