package br.com.renatoferraz.uappkit

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** As fotos anexadas: até duas, menores, e sem os dados da câmera (local, aparelho), que somem ao regravar. */
internal object UAPPImages {
    const val LIMIT = 2
    private const val MAX_BYTES = 512 * 1024
    private const val MAX_SIDE = 1600

    suspend fun load(resolver: ContentResolver, uri: Uri): ByteArray? = withContext(Dispatchers.IO) {
        try {
            val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val side = max(info.size.width, info.size.height)
                if (side > MAX_SIDE) {
                    val scale = MAX_SIDE.toDouble() / side
                    decoder.setTargetSize(
                        max(1, (info.size.width * scale).toInt()), max(1, (info.size.height * scale).toInt()),
                    )
                }
            }
            compress(bitmap)
        } catch (_: IOException) {
            null
        }
    }

    /** JPEG de até 512 KB: baixa a qualidade e, se não bastar, o tamanho. */
    fun compress(bitmap: Bitmap, maxBytes: Int = MAX_BYTES): ByteArray? {
        var image = bitmap
        repeat(5) {
            for (quality in listOf(85, 70, 55)) {
                val output = ByteArrayOutputStream()
                image.compress(Bitmap.CompressFormat.JPEG, quality, output)
                if (output.size() <= maxBytes) return output.toByteArray()
            }
            image = Bitmap.createScaledBitmap(image, max(1, image.width / 2), max(1, image.height / 2), true)
        }
        return null
    }
}
