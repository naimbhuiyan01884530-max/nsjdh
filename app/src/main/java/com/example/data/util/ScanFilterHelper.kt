package com.example.data.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import com.example.data.model.ImageFilterMode

object ScanFilterHelper {

    fun applyFilterAndRotation(src: Bitmap, mode: ImageFilterMode, rotationDeg: Int): Bitmap {
        var working = src
        if (rotationDeg % 360 != 0) {
            val mat = Matrix().apply { postRotate(rotationDeg.toFloat()) }
            working = Bitmap.createBitmap(working, 0, 0, working.width, working.height, mat, true)
        }
        if (mode == ImageFilterMode.ORIGINAL) return working

        val out = Bitmap.createBitmap(working.width, working.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val cm = when (mode) {
            ImageFilterMode.GRAYSCALE -> ColorMatrix().apply { setSaturation(0f) }
            ImageFilterMode.BW_SCAN -> {
                val gray = ColorMatrix().apply { setSaturation(0f) }
                val contrast = 2.6f
                val translate = (-0.5f * contrast + 0.5f) * 255f + 22f
                val bc = ColorMatrix(floatArrayOf(
                    contrast, 0f, 0f, 0f, translate,
                    0f, contrast, 0f, 0f, translate,
                    0f, 0f, contrast, 0f, translate,
                    0f, 0f, 0f, 1f, 0f,
                ))
                gray.postConcat(bc)
                gray
            }
            ImageFilterMode.ENHANCE -> {
                ColorMatrix(floatArrayOf(
                    1.15f, 0f, 0f, 0f, 10f,
                    0f, 1.12f, 0f, 0f, 8f,
                    0f, 0f, 1.05f, 0f, 2f,
                    0f, 0f, 0f, 1f, 0f,
                ))
            }
            ImageFilterMode.ORIGINAL -> ColorMatrix()
        }
        paint.colorFilter = ColorMatrixColorFilter(cm)
        canvas.drawBitmap(working, 0f, 0f, paint)
        return out
    }
}
