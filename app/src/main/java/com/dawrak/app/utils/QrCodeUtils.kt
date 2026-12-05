package com.dawrak.app.utils

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream

object QrCodeUtils {

    fun buildQrPayload(salonCode: String): String = "DAWRAK:${salonCode.trim().uppercase()}"

    fun extractSalonCode(rawQr: String): String {
        val trimmed = rawQr.trim()
        return if (trimmed.startsWith("DAWRAK:", ignoreCase = true)) {
            trimmed.substringAfter(":").trim().uppercase()
        } else {
            trimmed.uppercase()
        }
    }

    fun generateQrBitmap(salonCode: String, sizePx: Int = 512): Bitmap? {
        return try {
            val hints = mapOf(
                EncodeHintType.MARGIN to 2,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val bitMatrix = QRCodeWriter().encode(
                buildQrPayload(salonCode),
                BarcodeFormat.QR_CODE,
                sizePx,
                sizePx,
                hints
            )
            val width = bitMatrix.width
            val height = bitMatrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (bitMatrix[x, y]) Color.parseColor("#171717") else Color.WHITE
                }
            }
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun shareQrBitmap(context: Context, salonCode: String, salonName: String) {
        val bitmap = generateQrBitmap(salonCode, 768) ?: return
        val dir = File(context.cacheDir, "qr_shares").apply { mkdirs() }
        val file = File(dir, "dawrak_${salonCode.lowercase()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(
                Intent.EXTRA_TEXT,
                "$salonName — كود الصالون في تطبيق دورك (Dawrak): $salonCode"
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, salonName))
    }

    fun shareSalonCodeText(context: Context, salonCode: String, salonName: String) {
        val text = "$salonName\nكود الصالون في تطبيق دورك (Dawrak): $salonCode\nاعرف دورك قبل ما تنزل من البيت"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, salonName))
    }
}
