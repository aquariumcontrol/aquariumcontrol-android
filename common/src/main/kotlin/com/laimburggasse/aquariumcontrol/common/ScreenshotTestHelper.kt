/*
 * Copyright 2025 Uwe Martin
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package com.laimburggasse.aquariumcontrol.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import kotlin.math.abs

object ScreenshotTestHelper {
    private const val GOLDEN_IMAGE_ASSETS_PATH = "assets"

    /**
     * Per-channel (A/R/G/B, 0..255) tolerance to absorb 1-2 LSB non-determinism
     * from emulator GPU/Skia anti-aliasing and PixelCopy rounding.
     */
    const val DEFAULT_CHANNEL_TOLERANCE = 2

    /**
     * Maximum percentage of pixels (0.0..100.0) allowed to exceed [DEFAULT_CHANNEL_TOLERANCE].
     * 0.001% corresponds to ~25 pixels on a 1080x2340 screen — tight enough to catch any
     * real text/icon/layout regression while guarding against isolated anti-aliasing spikes.
     */
    const val DEFAULT_MAX_DIFF_PERCENT = 0.001

    private data class VerificationResult(
        val matches: Boolean,
        val detail: String
    )

    fun getDeviceOutputDirectory(): File {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = File(context.filesDir, "screenshots_output")

        if (!dir.exists()) {
            dir.mkdirs()
        }
        println("***** Recording to $dir *****")
        return dir
    }

    fun recordBitmap(bitmap: ImageBitmap, goldenName: String) {
        val outputFile = File(getDeviceOutputDirectory(), "$goldenName.png")
        try {
            FileOutputStream(outputFile).use { out ->
                bitmap.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, out)
                println("📸 Screenshot recorded: ${outputFile.absolutePath}")
                println("❗ IMPORTANT: Manually copy this to src/androidTest/assets/$GOLDEN_IMAGE_ASSETS_PATH/$goldenName.png for future verification runs.")
            }
        } catch (e: Exception) { // not recording with Firebase Crashlytics
            throw RuntimeException("Failed to save bitmap for $goldenName", e)
        }
    }

    /**
     * Checks if a given golden image asset exists within the test APK's assets.
     * @return True if the file exists, false otherwise.
     */
    private fun goldenImageExists(context: Context, goldenFileRelativePath: String): Boolean {
        return try {
            // The most reliable way to check for existence is to try to open it.
            // We must close it immediately to free up resources.
            context.assets.open(goldenFileRelativePath).close()
            println("✅ Golden image found at: $goldenFileRelativePath")
            true
        } catch (e: IOException) {
            // IOException (including FileNotFoundException) means the asset is not there.
            println("🚨 Golden image NOT FOUND at: $goldenFileRelativePath ({${e.message}})")
            false
        }
    }

    fun verifyBitmap(
        capturedBitmap: ImageBitmap,
        subfolder: String,
        goldenName: String,
        channelTolerance: Int = DEFAULT_CHANNEL_TOLERANCE,
        maxDiffPercent: Double = DEFAULT_MAX_DIFF_PERCENT
    ): Boolean = verifyBitmapDetailed(
        capturedBitmap = capturedBitmap,
        subfolder = subfolder,
        goldenName = goldenName,
        channelTolerance = channelTolerance,
        maxDiffPercent = maxDiffPercent
    ).matches

    private fun verifyBitmapDetailed(
        capturedBitmap: ImageBitmap,
        subfolder: String,
        goldenName: String,
        channelTolerance: Int,
        maxDiffPercent: Double
    ): VerificationResult {
        val context: Context = InstrumentationRegistry.getInstrumentation().context
        val goldenFileRelativePath = "screenshots/$subfolder/$goldenName.png"

        // Check for the golden image's existence first.
        if (!goldenImageExists(context, goldenFileRelativePath)) {
            val msg = "Golden image is missing at '$goldenFileRelativePath'."
            println("VERIFICATION FAILED: $msg If this is a new test, set recordMode=true to create the reference image.")
            // Save the captured bitmap for easy debugging and copying.
            recordBitmap(capturedBitmap, goldenName)
            return VerificationResult(matches = false, detail = msg)
        }

        try {
            val apkPath = context.packageResourcePath
            println("▶️ verifyBitmap: Attempting to open asset from APK: $apkPath")
            println("▶️ verifyBitmap: Using relative asset path: $goldenFileRelativePath")
            context.assets.open(goldenFileRelativePath).use { inputStream ->
                val decodeOptions = BitmapFactory.Options().apply {
                    inScaled = false
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val goldenBitmap = BitmapFactory.decodeStream(inputStream, null, decodeOptions)
                    ?: return VerificationResult(
                        matches = false,
                        detail = "Failed to decode golden bitmap '$goldenFileRelativePath'."
                    )
                val capturedAndroidBitmap = capturedBitmap.asAndroidBitmap()

                if (goldenBitmap.width != capturedAndroidBitmap.width || goldenBitmap.height != capturedAndroidBitmap.height) {
                    val msg =
                        "Dimensions differ: captured=${capturedAndroidBitmap.width}x${capturedAndroidBitmap.height}, " +
                        "golden=${goldenBitmap.width}x${goldenBitmap.height}."
                    println("▶️ verifyBitmap: $msg ($goldenName)")
                    saveDebugBitmaps(capturedAndroidBitmap, goldenBitmap, goldenName)
                    return VerificationResult(matches = false, detail = msg)
                }

                val width = goldenBitmap.width
                val height = goldenBitmap.height
                val totalPixels = width * height
                val goldenPixels = IntArray(totalPixels)
                val capturedPixels = IntArray(totalPixels)
                goldenBitmap.getPixels(goldenPixels, 0, width, 0, 0, width, height)
                capturedAndroidBitmap.getPixels(capturedPixels, 0, width, 0, 0, width, height)

                var differingPixels = 0
                var withinTolerancePixels = 0
                var maxChannelDelta = 0
                var firstMismatchIndex = -1

                for (i in 0 until totalPixels) {
                    val g = goldenPixels[i]
                    val c = capturedPixels[i]
                    if (g == c) continue

                    val da = abs(Color.alpha(g) - Color.alpha(c))
                    val dr = abs(Color.red(g) - Color.red(c))
                    val dg = abs(Color.green(g) - Color.green(c))
                    val db = abs(Color.blue(g) - Color.blue(c))
                    val pixelMaxDelta = maxOf(da, dr, dg, db)
                    if (pixelMaxDelta > maxChannelDelta) {
                        maxChannelDelta = pixelMaxDelta
                    }

                    if (pixelMaxDelta <= channelTolerance) {
                        withinTolerancePixels++
                    } else {
                        differingPixels++
                        if (firstMismatchIndex == -1) {
                            firstMismatchIndex = i
                        }
                    }
                }

                val diffPercent = if (totalPixels > 0) (differingPixels * 100.0) / totalPixels else 0.0
                if (diffPercent > maxDiffPercent) {
                    val fx = firstMismatchIndex % width
                    val fy = firstMismatchIndex / width
                    val gHex = String.format(Locale.US, "#%08X", goldenPixels[firstMismatchIndex])
                    val cHex = String.format(Locale.US, "#%08X", capturedPixels[firstMismatchIndex])
                    val msg = String.format(
                        Locale.US,
                        "%d / %d pixels (%.6f%%) exceeded per-channel tolerance %d " +
                            "(max allowed %.4f%%; maxChannelDelta=%d; first mismatch at (%d, %d): captured=%s vs golden=%s).",
                        differingPixels,
                        totalPixels,
                        diffPercent,
                        channelTolerance,
                        maxDiffPercent,
                        maxChannelDelta,
                        fx,
                        fy,
                        cHex,
                        gHex
                    )
                    println("▶️ verifyBitmap: Pixel mismatch for $goldenName: $msg")
                    saveDebugBitmaps(capturedAndroidBitmap, goldenBitmap, goldenName)
                    return VerificationResult(matches = false, detail = msg)
                }

                if (withinTolerancePixels > 0 || differingPixels > 0) {
                    println(
                        String.format(
                            Locale.US,
                            "✅ verifyBitmap: Golden image matches for %s " +
                                "(withinTolerance=%d, overTolerance=%d [%.6f%% <= %.4f%%], maxChannelDelta=%d)",
                            goldenName,
                            withinTolerancePixels,
                            differingPixels,
                            diffPercent,
                            maxDiffPercent,
                            maxChannelDelta
                        )
                    )
                } else {
                    println("✅ verifyBitmap: Golden image matches exactly for $goldenName")
                }
                return VerificationResult(matches = true, detail = "OK")
            }
        } catch (_: FileNotFoundException) {
            val msg = "Golden image not found: '$goldenFileRelativePath'."
            println("🚨 verifyBitmap: $msg If this is the first run or a new test, set recordMode=true to create it.")
            return VerificationResult(matches = false, detail = msg)
        } catch (e: Exception) {
            val msg = "Could not load or compare golden image '$goldenName' from assets: ${e.message}"
            println("verifyBitmap: $msg")
            return VerificationResult(matches = false, detail = msg)
        }
    }

    private fun saveDebugBitmaps(captured: Bitmap, golden: Bitmap?, goldenName: String) {
        val debugDir = File(getDeviceOutputDirectory(), "debug_diffs")
        if (!debugDir.exists()) debugDir.mkdirs()
        try {
            FileOutputStream(File(debugDir, "${goldenName}_captured.png")).use { out ->
                captured.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            golden?.let {
                FileOutputStream(File(debugDir, "${goldenName}_golden.png")).use { out ->
                    it.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
            }
            println("Saved debug bitmaps for $goldenName to ${debugDir.absolutePath}")
        } catch (e: Exception) {
            println("Error saving debug bitmaps: ${e.message}")
        }
    }

    fun performScreenshotTest(
        goldenName: String,
        recordMode: Boolean,
        subfolder: String,
        imageBitmap: ImageBitmap,
        channelTolerance: Int = DEFAULT_CHANNEL_TOLERANCE,
        maxDiffPercent: Double = DEFAULT_MAX_DIFF_PERCENT
    ) {
        if (recordMode) {
            recordBitmap(imageBitmap, goldenName)
            // After recording, we might want to fail the test to remind the user to copy the file
            // and switch back to verify mode, or handle this in a more sophisticated way.
            // For this example, we'll let it pass but print a strong reminder.
            println("RECORD MODE: Screenshot for '$goldenName' captured. Ensure it's copied to assets and switch recordMode to false.")
        } else {
            val result = verifyBitmapDetailed(
                capturedBitmap = imageBitmap,
                subfolder = subfolder,
                goldenName = goldenName,
                channelTolerance = channelTolerance,
                maxDiffPercent = maxDiffPercent
            )

            assert(value = result.matches) {
                "Screenshot '$goldenName' does not match the golden image (${result.detail}) " +
                "If this is an intentional change, re-record the screenshot by setting recordMode=true."
            }
        }
    }
}