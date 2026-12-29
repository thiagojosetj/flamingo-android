package br.com.thiagojose.flamingo.health

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.com.thiagojose.flamingo.core.Field
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CompositionImageTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun readsASelectedScreenshotWithoutNetworkOrStorageAccess() {
        val result = readCompositionText(readCompositionImage(context, screenshot(dark = false)))
        assertEquals(75.5, result.values[Field.WEIGHT_KG])
        assertEquals(32.4, result.values[Field.MUSCLE_KG])
        assertEquals(18.5, result.values[Field.FAT_PERCENT])
        assertEquals(42.3, result.values[Field.WATER_KG])
    }

    @Test fun darkScreensAlsoPreserveUnits() {
        val result = readCompositionText(readCompositionImage(context, screenshot(dark = true)))
        assertEquals(32.4, result.values[Field.MUSCLE_KG])
        assertEquals(18.5, result.values[Field.FAT_PERCENT])
        assertEquals(42.3, result.values[Field.WATER_KG])
        assertTrue(result.ambiguous.isEmpty())
    }

    @Test fun rejectsMalformedInputInsteadOfInventingMeasurements() {
        val attempt = runCatching { readCompositionImage(context, byteArrayOf(3, 2, 1)) }
        assertTrue(attempt.isFailure)
    }

    private fun screenshot(dark: Boolean): ByteArray {
        val image = Bitmap.createBitmap(1080, 760, Bitmap.Config.ARGB_8888)
        return try {
            val canvas = Canvas(image)
            canvas.drawColor(if (dark) Color.rgb(26, 24, 34) else Color.WHITE)
            val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 47f
                color = if (dark) Color.WHITE else Color.rgb(34, 35, 32)
            }
            canvas.drawText("Composição corporal", 60f, 95f, ink)
            listOf(
                "Peso" to "75,5 kg",
                "Músculo esquelético" to "32,4 kg",
                "Gordura corporal" to "18,5 %",
                "Água corporal" to "42,3 kg",
            ).forEachIndexed { index, (label, value) ->
                val baseline = 230f + 135f * index
                canvas.drawText(label, 60f, baseline, ink)
                canvas.drawText(value, 770f, baseline, ink)
            }
            ByteArrayOutputStream().use { out ->
                check(image.compress(Bitmap.CompressFormat.PNG, 100, out))
                out.toByteArray()
            }
        } finally {
            image.recycle()
        }
    }
}
