package com.scholar.learning.audit

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.scholar.learning.ui.components.PigeonState
import com.scholar.learning.ui.components.drawPigeon
import java.io.File
import java.io.FileOutputStream
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the redesigned mascot to PNGs for human review (user judged the old
 * one "awful"). Output: /tmp/pigeon-preview/ (png files). No assertions — visual QA.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class PigeonPreviewRendererTest {

    @Test
    fun renderPreviewPngs() {
        val dir = File("/tmp/pigeon-preview").apply { mkdirs() }
        listOf(
            "idle" to PigeonState.IDLE,
            "thinking" to PigeonState.THINKING,
            "wave" to PigeonState.WAVE,
            "celebrate" to PigeonState.CELEBRATE,
            "sleep" to PigeonState.SLEEP
        ).forEach { (name, state) ->
            val px = 320
            val bitmap = ImageBitmap(px, px)
            val canvas = Canvas(bitmap)
            CanvasDrawScope().draw(
                density = Density(1f),
                layoutDirection = LayoutDirection.Ltr,
                canvas = canvas,
                size = Size(px.toFloat(), px.toFloat())
            ) {
                drawPigeon(
                    w = size.width,
                    h = size.height,
                    state = state,
                    breathe = 1f,
                    bob = 0.5f,
                    wave = 0.5f,
                    eyeOpen = 1f,
                    reducedMotion = true
                )
            }
            val out = File(dir, "$name.png")
            FileOutputStream(out).use {
                bitmap.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }
}
