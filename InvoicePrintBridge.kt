import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream

class InvoicePrintBridge(
    private val context: Context,
    private val webView: WebView
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun saveHtml(htmlContent: String, fileName: String) {
        mainHandler.post {
            try {
                val safeName = if (fileName.endsWith(".html")) fileName else "$fileName.html"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                        put(MediaStore.Downloads.MIME_TYPE, "text/html")
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    }
                    val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    if (uri != null) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(htmlContent.toByteArray(Charsets.UTF_8))
                        }
                        Toast.makeText(context, "تم حفظ الملف في Downloads: $safeName", Toast.LENGTH_LONG).show()
                        return@post
                    }
                }
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!dir.exists()) dir.mkdirs()
                val file = File(dir, safeName)
                FileOutputStream(file).use { out ->
                    out.write(htmlContent.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "تم حفظ الملف: ${file.absolutePath}", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "فشل حفظ الملف: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    @JavascriptInterface
    fun printHtml(htmlContent: String) {
        mainHandler.post {
            val printWebView = WebView(context)
            printWebView.settings.javaScriptEnabled = true
            printWebView.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                    val adapter = printWebView.createPrintDocumentAdapter("ZR_Express_A5")
                    val attributes = PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.ISO_A5.asLandscape())
                        .setResolution(PrintAttributes.Resolution("A5_RES", "A5_RES", 300, 300))
                        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                        .build()
                    printManager.print("ZR_Express_Invoice", adapter, attributes)
                }
            }
            printWebView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
        }
    }
}
