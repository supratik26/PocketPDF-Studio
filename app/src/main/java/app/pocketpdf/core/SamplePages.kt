package app.pocketpdf.core

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import java.io.File

/** Draws plain "paper" pages so the library can be tried before the scanner exists. */
object SamplePages {
    private const val WIDTH = 1240 // A4 at 150 dpi
    private const val HEIGHT = 1754

    fun render(number: Int, total: Int, dir: File): File {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF14384D.toInt()
            textSize = 64f
            isFakeBoldText = true
        }
        canvas.drawText("Sample page $number of $total", 100f, 200f, ink)

        val line = Paint().apply { color = 0xFFD3D9DF.toInt() }
        for (i in 0 until 30) {
            val right = WIDTH - 100f - (i % 4) * 90f
            val top = 300f + i * 46f
            canvas.drawRect(100f, top, right, top + 20f, line)
        }

        val file = File(dir, "sample_$number.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        bitmap.recycle()
        return file
    }
}
