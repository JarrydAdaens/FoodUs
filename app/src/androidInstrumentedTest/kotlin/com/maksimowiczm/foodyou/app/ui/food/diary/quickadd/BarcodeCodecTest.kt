package com.maksimowiczm.foodyou.app.ui.food.diary.quickadd

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.oned.EAN13Writer
import com.google.zxing.oned.MultiFormatOneDReader
import org.junit.Assert.assertEquals
import org.junit.Test

class BarcodeCodecTest {
    @Test
    fun decodesProductBarcodeOnAndroid() {
        val code = "4006381333931"
        val matrix = EAN13Writer().encode(code, BarcodeFormat.EAN_13, 320, 96)
        val pixels = IntArray(matrix.width * matrix.height) { index ->
            if (matrix[index % matrix.width, index / matrix.width]) 0xff000000.toInt() else -1
        }
        val source = RGBLuminanceSource(matrix.width, matrix.height, pixels)
        val result = MultiFormatOneDReader(null).decode(BinaryBitmap(HybridBinarizer(source)))
        assertEquals(BarcodeFormat.EAN_13, result.barcodeFormat)
        assertEquals(code, result.text)
    }
}
