package `in`.bharatai.app

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * On-device document text extraction.
 *
 * Privacy: reads only a user-selected content:// URI, never uploads bytes or OCR text,
 * and does not persist extracted text. The default ML Kit recognizer is Latin-script;
 * Hindi/regional-script OCR must use a separately packaged and validated model.
 */
internal class LocalDocumentOcr(
    context: Context,
    private val maxBytes: Long = 8L * 1024L * 1024L,
    private val maxPdfPages: Int = 10,
) {
    data class PageText(val page: Int, val text: String)
    data class Result(
        val mimeType: String,
        val pages: List<PageText>,
        val characterCount: Int,
        val warnings: List<String>,
    ) {
        val text: String get() = pages.joinToString("\n\n") { it.text }
    }

    private val resolver: ContentResolver = context.applicationContext.contentResolver
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun read(uri: Uri): Result {
        require(uri.scheme == ContentResolver.SCHEME_CONTENT) {
            "केवल उपयोगकर्ता द्वारा चुनी गई सुरक्षित content URI स्वीकार है।"
        }
        val mime = resolver.getType(uri)?.lowercase()
            ?: throw IOException("फ़ाइल का प्रकार पहचाना नहीं गया।")
        require(mime in IMAGE_TYPES || mime == "application/pdf") {
            "केवल JPG, PNG, WebP और PDF फ़ाइलें समर्थित हैं।"
        }
        val size = resolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: -1L
        require(size in 1..maxBytes) { "फ़ाइल खाली है या 8 MB की सीमा से बड़ी है।" }

        val warnings = mutableListOf<String>()
        val pages = if (mime == "application/pdf") {
            readPdf(uri)
        } else {
            val bitmap = resolver.openInputStream(uri)?.use { input ->
                android.graphics.BitmapFactory.decodeStream(input)
            } ?: throw IOException("चित्र खोला नहीं जा सका।")
            try {
                listOf(PageText(1, recognize(bitmap)))
            } finally {
                bitmap.recycle()
            }
        }
        if (pages.any { it.text.isBlank() }) warnings += "कुछ पृष्ठों से पाठ नहीं पढ़ा जा सका।"
        warnings += "यह प्रारंभिक Latin-script OCR है; हिंदी/क्षेत्रीय भाषा और सभी नाम/तारीखें स्वयं जाँचें।"
        val count = pages.sumOf { it.text.length }
        return Result(mime, pages, count, warnings)
    }

    private suspend fun readPdf(uri: Uri): List<PageText> {
        val descriptor = resolver.openFileDescriptor(uri, "r")
            ?: throw IOException("PDF खोला नहीं जा सका।")
        descriptor.use { pfd ->
            PdfRenderer(pfd).use { pdf ->
                require(pdf.pageCount in 1..maxPdfPages) {
                    "PDF में 1 से $maxPdfPages पृष्ठ होने चाहिए।"
                }
                val result = ArrayList<PageText>(pdf.pageCount)
                for (index in 0 until pdf.pageCount) {
                    pdf.openPage(index).use { page ->
                        val scale = minOf(2f, 2200f / maxOf(page.width, page.height).coerceAtLeast(1))
                        val width = (page.width * scale).toInt().coerceAtLeast(1)
                        val height = (page.height * scale).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        try {
                            page.render(bitmap, null, Matrix(), PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            result += PageText(index + 1, recognize(bitmap))
                        } finally {
                            bitmap.recycle()
                        }
                    }
                }
                return result
            }
        }
    }

    private suspend fun recognize(bitmap: Bitmap): String {
        val image = InputImage.fromBitmap(bitmap, 0)
        val task = recognizer.process(image)
        return suspendCancellableCoroutine { continuation ->
            task.addOnSuccessListener { result ->
                if (continuation.isActive) continuation.resume(result.text.take(MAX_TEXT_CHARS))
            }.addOnFailureListener { error ->
                if (continuation.isActive) continuation.resumeWithException(error)
            }
        }
    }

    fun close() {
        recognizer.close()
    }

    companion object {
        private const val MAX_TEXT_CHARS = 100_000
        private val IMAGE_TYPES = setOf("image/jpeg", "image/png", "image/webp")
    }
}
