package com.example.qr

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.nio.ByteBuffer
import java.util.EnumMap

class QrCameraAnalyzer(
    private val onQrCodeScanned: (String) -> Unit
) : ImageAnalysis.Analyzer {

    private val reader = MultiFormatReader().apply {
        val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
            put(DecodeHintType.POSSIBLE_FORMATS, listOf(com.google.zxing.BarcodeFormat.QR_CODE))
            put(DecodeHintType.CHARACTER_SET, "UTF-8")
            put(DecodeHintType.TRY_HARDER, true)
        }
        setHints(hints)
    }

    @Volatile
    private var isScanned = false

    override fun analyze(image: ImageProxy) {
        if (isScanned) {
            image.close()
            return
        }

        val planes = image.planes
        if (planes.isNotEmpty()) {
            val plane = planes[0]
            val yBuffer: ByteBuffer = plane.buffer
            val width = image.width
            val height = image.height
            val rowStride = plane.rowStride
            val pixelStride = plane.pixelStride

            val yArray = ByteArray(width * height)
            if (pixelStride == 1 && rowStride == width) {
                val len = minOf(yBuffer.remaining(), yArray.size)
                yBuffer.get(yArray, 0, len)
            } else {
                val rowData = ByteArray(rowStride)
                for (row in 0 until height) {
                    val remaining = yBuffer.remaining()
                    if (remaining <= 0) break
                    val toRead = minOf(rowStride, remaining)
                    yBuffer.get(rowData, 0, toRead)
                    if (pixelStride == 1) {
                        val copyLen = minOf(width, toRead)
                        System.arraycopy(rowData, 0, yArray, row * width, copyLen)
                    } else {
                        for (col in 0 until width) {
                            val idx = col * pixelStride
                            if (idx < toRead) {
                                yArray[row * width + col] = rowData[idx]
                            }
                        }
                    }
                }
            }

            val source = PlanarYUVLuminanceSource(
                yArray,
                width,
                height,
                0,
                0,
                width,
                height,
                false
            )

            try {
                val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
                val result = reader.decodeWithState(binaryBitmap)
                if (result != null && result.text.isNotBlank()) {
                    isScanned = true
                    onQrCodeScanned(result.text)
                    image.close()
                    return
                }
            } catch (_: Exception) {
                // Retry inverted QR (white-on-black theme QR screenshots)
                try {
                    reader.reset()
                    val inverted = BinaryBitmap(HybridBinarizer(source.invert()))
                    val invResult = reader.decodeWithState(inverted)
                    if (invResult != null && invResult.text.isNotBlank()) {
                        isScanned = true
                        onQrCodeScanned(invResult.text)
                        image.close()
                        return
                    }
                } catch (_: Exception) {
                    // Not found in this frame
                }
            } finally {
                reader.reset()
            }
        }

        image.close()
    }

    fun reset() {
        isScanned = false
    }
}
