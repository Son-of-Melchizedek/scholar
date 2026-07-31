package com.scholar.learning.ui.components

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Renders the pigeon into real bitmaps via CanvasDrawScope (no window pipeline
 * needed) so the mascot can be visually verified — the master prompt requires
 * it NOT to look like a baby chicken.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class PigeonScreenshotTest {

    private fun render(state: PigeonState, path: String) {
        val sizePx = 512
        val bitmap = ImageBitmap(sizePx, sizePx)
        val canvas = Canvas(bitmap)
        val scope = CanvasDrawScope()
        scope.draw(
            density = androidx.compose.ui.unit.Density(1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = canvas,
            size = androidx.compose.ui.geometry.Size(sizePx.toFloat(), sizePx.toFloat()),
            block = {
                drawPigeon(
                    w = sizePx.toFloat(),
                    h = sizePx.toFloat(),
                    state = state,
                    breathe = 1f,
                    bob = 0.5f,
                    wave = 0.3f,
                    eyeOpen = 1f,
                    celebrateScale = 1f,
                    reducedMotion = true
                )
            }
        )
        val out = File(path)
        FileOutputStream(out).use {
            bitmap.asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        check(out.exists() && out.length() > 0) { "Screenshot not written: $path" }
    }

    @Test
    fun renderAllPigeonStatesToPng() {
        render(PigeonState.IDLE, "/tmp/pigeon_idle.png")
        render(PigeonState.CELEBRATE, "/tmp/pigeon_celebrate.png")
        render(PigeonState.THINKING, "/tmp/pigeon_thinking.png")
        render(PigeonState.WAVE, "/tmp/pigeon_wave.png")
        render(PigeonState.SLEEP, "/tmp/pigeon_sleep.png")
    }
}
