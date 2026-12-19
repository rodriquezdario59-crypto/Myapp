package com.myapp.studio

import android.content.ContentValues
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class FluxImageWorker(
    appContext: android.content.Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val prompt = inputData.getString("prompt")?.trim().orEmpty()
        val aspect = inputData.getString("aspect") ?: "1:1"
        val autoReconnect = inputData.getBoolean("autoReconnect", true)
        if (prompt.isBlank()) return@withContext Result.failure(workDataOf("error" to "Escribe una descripción para la imagen."))
        if (prompt.length > 1800) return@withContext Result.failure(workDataOf("error" to "La descripción supera los 1.800 caracteres."))

        var connection: HttpURLConnection? = null
        try {
            connection = (URL("https://myapp-ai-studio.pages.dev/api/generate-image").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 30000
                readTimeout = 180000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }
            val payload = JSONObject().put("prompt", prompt).put("aspect", aspect).toString()
            connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val responseText = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val json = try { JSONObject(responseText) } catch (_: Exception) { JSONObject() }

            if (status !in 200..299) {
                val message = json.optString("error", "El motor FLUX respondió con error HTTP $status.")
                if (autoReconnect && (status == 429 || status >= 500)) return@withContext Result.retry()
                return@withContext Result.failure(workDataOf("error" to message))
            }

            val encoded = json.optString("image")
            if (encoded.isBlank()) return@withContext Result.failure(workDataOf("error" to "Cloudflare no devolvió una imagen."))
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: return@withContext Result.failure(workDataOf("error" to "La imagen recibida no se pudo leer."))

            val filename = "Myapp_FLUX_${System.currentTimeMillis()}.jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Myapp")
                }
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri: Uri = applicationContext.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext Result.failure(workDataOf("error" to "No se pudo guardar la imagen en Galería."))
            try {
                applicationContext.contentResolver.openOutputStream(uri)?.use { output ->
                    if (!bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, output)) {
                        throw IOException("No se pudo escribir la imagen.")
                    }
                } ?: throw IOException("No se pudo abrir el archivo de destino.")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                applicationContext.contentResolver.update(uri, values, null, null)
            } catch (e: Exception) {
                applicationContext.contentResolver.delete(uri, null, null)
                throw e
            }
            bitmap.recycle()
            Result.success(workDataOf("imageUri" to uri.toString()))
        } catch (e: IOException) {
            if (autoReconnect && runAttemptCount < 5) Result.retry()
            else Result.failure(workDataOf("error" to "No se pudo conectar con FLUX: ${e.message ?: "error de red"}"))
        } catch (e: Exception) {
            Result.failure(workDataOf("error" to "Error al generar la imagen: ${e.message ?: "desconocido"}"))
        } finally {
            connection?.disconnect()
        }
    }
}
