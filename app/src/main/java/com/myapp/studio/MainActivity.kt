package com.myapp.studio

import android.app.Activity
import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream

class MainActivity : Activity() {

    private lateinit var webView: WebView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        webView = WebView(this)
        setContentView(webView)

        val settings: WebSettings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = true
        settings.allowContentAccess = true
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW

        webView.webChromeClient = WebChromeClient()

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString() ?: return false
                if (url.startsWith("data:image/")) {
                    guardarImagenBase64(url)
                    return true
                }
                return false
            }
        }

        webView.setDownloadListener { url, _, _, mimetype, _ ->
            if (url.startsWith("data:image/")) {
                guardarImagenBase64(url)
            } else {
                descargarDesdeUrl(url, mimetype)
            }
        }

        val urlApp = "https://" + "op-ai-studio" + ".vercel.app"
        webView.loadUrl(urlApp)
    }

    private fun guardarImagenBase64(dataUrl: String) {
        try {
            val base64Data = dataUrl.substringAfter(",")
            val bytes = Base64.decode(base64Data, Base64.DEFAULT)
            val extension = when {
                dataUrl.contains("image/png") -> "png"
                dataUrl.contains("image/jpeg") || dataUrl.contains("image/jpg") -> "jpg"
                else -> "webp"
            }
            val nombreArchivo = "mi-creacion-${System.currentTimeMillis()}.$extension"
            val mimeType = "image/$extension"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, nombreArchivo)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                uri?.let {
                    contentResolver.openOutputStream(it)?.use { output ->
                        output.write(bytes)
                    }
                }
            } else {
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!dir.exists()) dir.mkdirs()
                val file = File(dir, nombreArchivo)
                FileOutputStream(file).use { it.write(bytes) }
            }

            Toast.makeText(this, "Imagen guardada en Descargas: $nombreArchivo", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Error al guardar imagen: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun descargarDesdeUrl(url: String, mimetype: String?) {
        try {
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                setMimeType(mimetype ?: "image/webp")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_DOWNLOADS,
                    "mi-creacion-${System.currentTimeMillis()}.webp"
                )
            }
            val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(request)
            Toast.makeText(this, "Descargando imagen...", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Error en descarga: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }
}
