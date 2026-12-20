package com.myapp.studio

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

class WanAnimationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private fun open(url: String, method: String = "GET") =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 30000
            readTimeout = 600000
            setRequestProperty("User-Agent", "MYAPP-AI-STUDIO-Android")
        }

    override suspend fun doWork() = withContext(Dispatchers.IO) {
        val uri = inputData.getString("imageUri")
            ?: return@withContext Result.failure(workDataOf("error" to "No se recibió la fotografía."))
        val prompt = inputData.getString("prompt")?.trim().orEmpty()
        if (prompt.length < 8) {
            return@withContext Result.failure(workDataOf("error" to "Describe el movimiento con al menos 8 caracteres."))
        }

        var c: HttpURLConnection? = null
        var generationSubmitted = false
        try {
            val base = "https://sujok59-myapp-ai-studio-motion.hf.space"
            val photoUri = Uri.parse(uri)
            val bytes = if (photoUri.scheme == "file") {
                photoUri.path?.let { File(it).readBytes() }
            } else {
                applicationContext.contentResolver.openInputStream(photoUri)?.use { it.readBytes() }
            }
            if (bytes == null || bytes.isEmpty()) {
                return@withContext Result.failure(workDataOf("error" to "No se pudo leer la fotografía."))
            }

            val boundary = "----Myapp" + UUID.randomUUID().toString().replace("-", "")
            c = open("$base/gradio_api/upload", "POST").apply {
                doOutput = true
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            }
            c.outputStream.use { out ->
                out.write("--$boundary\r\nContent-Disposition: form-data; name=\"files\"; filename=\"photo.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n".toByteArray())
                out.write(bytes)
                out.write("\r\n--$boundary--\r\n".toByteArray())
            }
            val uploadStatus = c.responseCode
            val uploadBody = (if (uploadStatus in 200..299) c.inputStream else c.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (uploadStatus !in 200..299) {
                if ((uploadStatus == 408 || uploadStatus == 429 || uploadStatus >= 500) && runAttemptCount < 4) {
                    return@withContext Result.retry()
                }
                return@withContext Result.failure(workDataOf("error" to "Hugging Face rechazó la foto (HTTP $uploadStatus)."))
            }
            val uploaded = JSONArray(uploadBody).optString(0)
            if (uploaded.isBlank()) {
                return@withContext Result.failure(workDataOf("error" to "No se recibió la foto cargada."))
            }
            c.disconnect()
            c = null

            val data = JSONArray()
                .put(JSONObject()
                    .put("path", uploaded)
                    .put("meta", JSONObject().put("_type", "gradio.FileData"))
                    .put("orig_name", "photo.jpg"))
                .put(prompt)
                .put(inputData.getInt("seed", 12345))
            c = open("$base/gradio_api/call/animate_image", "POST").apply {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            c.outputStream.use {
                it.write(JSONObject().put("data", data).toString().toByteArray(Charsets.UTF_8))
            }
            val submitStatus = c.responseCode
            val submitBody = (if (submitStatus in 200..299) c.inputStream else c.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (submitStatus !in 200..299) {
                return@withContext Result.failure(workDataOf("error" to "Wan 2.2 rechazó la solicitud (HTTP $submitStatus). No se repitió para evitar generar vídeos duplicados."))
            }
            val event = JSONObject(submitBody).optString("event_id")
            if (event.isBlank()) {
                return@withContext Result.failure(workDataOf("error" to "Wan 2.2 no devolvió el identificador de generación."))
            }
            generationSubmitted = true
            c.disconnect()
            c = null

            c = open("$base/gradio_api/call/animate_image/$event")
            val sse = c.inputStream.bufferedReader().use { it.readText() }
            val payload = sse.lineSequence()
                .filter { it.startsWith("data:") }
                .map { it.removePrefix("data:").trim() }
                .lastOrNull { it.isNotEmpty() }
                ?: return@withContext Result.failure(workDataOf("error" to "Wan 2.2 no devolvió resultado."))
            val arr = JSONArray(payload)
            val result = arr.optJSONObject(0)
                ?: return@withContext Result.failure(workDataOf("error" to "La respuesta de Wan 2.2 no contiene un archivo válido."))

            // Gradio Video commonly wraps its FileData in a "video" property.
            val videoData = result.optJSONObject("video") ?: result
            val path = videoData.optString("path").ifBlank { videoData.optString("url") }
            if (path.isBlank()) {
                return@withContext Result.failure(workDataOf("error" to "La respuesta no contiene la ruta del vídeo."))
            }
            c.disconnect()
            c = null

            val videoUrl = when {
                path.startsWith("https://") || path.startsWith("http://") -> path
                path.startsWith("/") -> "$base$path"
                else -> "$base/file=$path"
            }
            c = open(videoUrl)
            val downloadStatus = c.responseCode
            if (downloadStatus !in 200..299) {
                return@withContext Result.failure(workDataOf("error" to "No se pudo descargar el MP4 (HTTP $downloadStatus)."))
            }
            val file = File(applicationContext.cacheDir, "wan_" + UUID.randomUUID() + ".mp4")
            c.inputStream.use { input -> file.outputStream().use { output -> input.copyTo(output) } }
            if (file.length() < 1024) {
                file.delete()
                return@withContext Result.failure(workDataOf("error" to "El MP4 está vacío o incompleto."))
            }
            Result.success(workDataOf("videoPath" to file.absolutePath))
        } catch (e: IOException) {
            if (!generationSubmitted && runAttemptCount < 4) {
                Result.retry()
            } else {
                val detail = e.message ?: "error de red"
                Result.failure(workDataOf("error" to if (generationSubmitted)
                    "Se perdió la conexión mientras Wan 2.2 procesaba la generación. No se repitió automáticamente para evitar consumir cuota dos veces. $detail"
                else
                    "No se pudo conectar con Hugging Face después de varios intentos: $detail"))
            }
        } catch (e: Exception) {
            Result.failure(workDataOf("error" to ("Error procesando la respuesta de Wan 2.2: " + (e.message ?: "desconocido"))))
        } finally {
            c?.disconnect()
        }
    }
}
