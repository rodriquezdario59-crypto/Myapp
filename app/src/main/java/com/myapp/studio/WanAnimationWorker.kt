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
    private fun open(url: String, method: String = "GET") = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = method; connectTimeout = 30000; readTimeout = 600000
        setRequestProperty("User-Agent", "MYAPP-AI-STUDIO-Android")
    }
    override suspend fun doWork() = withContext(Dispatchers.IO) {
        val uri = inputData.getString("imageUri") ?: return@withContext Result.failure(workDataOf("error" to "No se recibió la fotografía."))
        val prompt = inputData.getString("prompt")?.trim().orEmpty()
        if (prompt.length < 8) return@withContext Result.failure(workDataOf("error" to "Describe el movimiento con al menos 8 caracteres."))
        var c: HttpURLConnection? = null
        try {
            val base = "https://sujok59-myapp-ai-studio-motion.hf.space"
            val photoUri = Uri.parse(uri)
            val bytes = if (photoUri.scheme == "file") File(photoUri.path!!).readBytes()
                else applicationContext.contentResolver.openInputStream(photoUri)?.use { it.readBytes() }
            if (bytes == null || bytes.isEmpty()) return@withContext Result.failure(workDataOf("error" to "No se pudo leer la fotografía."))
            val boundary = "----Myapp" + UUID.randomUUID().toString().replace("-", "")
            c = open("$base/gradio_api/upload", "POST").apply { doOutput = true; setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary") }
            c.outputStream.use { o ->
                o.write("--$boundary\r\nContent-Disposition: form-data; name=\"files\"; filename=\"photo.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n".toByteArray())
                o.write(bytes); o.write("\r\n--$boundary--\r\n".toByteArray())
            }
            val us = c.responseCode
            val ut = (if (us in 200..299) c.inputStream else c.errorStream).bufferedReader().use { it.readText() }
            if (us !in 200..299) {
                if ((us == 408 || us == 429 || us >= 500) && runAttemptCount < 4) return@withContext Result.retry()
                return@withContext Result.failure(workDataOf("error" to "Hugging Face rechazó la foto (HTTP $us)."))
            }
            val uploaded = JSONArray(ut).optString(0)
            if (uploaded.isBlank()) return@withContext Result.failure(workDataOf("error" to "No se recibió la foto cargada."))
            c.disconnect(); c = null
            val data = JSONArray().put(JSONObject().put("path", uploaded).put("meta", JSONObject().put("_type", "gradio.FileData"))).put(prompt).put(inputData.getInt("seed", 12345))
            c = open("$base/gradio_api/call/animate_image", "POST").apply { doOutput = true; setRequestProperty("Content-Type", "application/json") }
            c.outputStream.use { it.write(JSONObject().put("data", data).toString().toByteArray()) }
            val cs = c.responseCode
            val ct = (if (cs in 200..299) c.inputStream else c.errorStream).bufferedReader().use { it.readText() }
            if (cs !in 200..299) {
                if ((cs == 408 || cs == 429 || cs >= 500) && runAttemptCount < 4) return@withContext Result.retry()
                return@withContext Result.failure(workDataOf("error" to "Wan 2.2 respondió HTTP $cs."))
            }
            val event = JSONObject(ct).optString("event_id")
            if (event.isBlank()) return@withContext Result.failure(workDataOf("error" to "No se recibió el identificador de generación."))
            c.disconnect(); c = null
            c = open("$base/gradio_api/call/animate_image/$event")
            val sse = c.inputStream.bufferedReader().use { it.readText() }
            val line = sse.lineSequence().lastOrNull { it.startsWith("data: ") }
                ?: return@withContext Result.failure(workDataOf("error" to "Wan 2.2 no devolvió resultado."))
            val arr = JSONArray(line.removePrefix("data: "))
            val obj = arr.optJSONObject(0) ?: return@withContext Result.failure(workDataOf("error" to "No se encontró el vídeo."))
            val p = obj.optString("path").ifBlank { obj.optString("url") }
            if (p.isBlank()) return@withContext Result.failure(workDataOf("error" to "La respuesta no contiene el archivo de vídeo."))
            c.disconnect(); c = null
            val url = if (p.startsWith("http")) p else "$base/file=$p"
            c = open(url)
            val file = File(applicationContext.cacheDir, "wan_" + UUID.randomUUID() + ".mp4")
            c.inputStream.use { input -> file.outputStream().use { input.copyTo(it) } }
            if (file.length() < 1024) return@withContext Result.failure(workDataOf("error" to "El MP4 está vacío o incompleto."))
            Result.success(workDataOf("videoPath" to file.absolutePath))
        } catch (e: IOException) {
            if (runAttemptCount < 4) Result.retry()
            else Result.failure(workDataOf("error" to ("Se perdió la conexión con Wan 2.2 después de varios intentos: " + (e.message ?: "error de red"))))
        } catch (e: Exception) {
            Result.failure(workDataOf("error" to ("Error procesando la respuesta de Wan 2.2: " + (e.message ?: "desconocido"))))
        } finally { c?.disconnect() }
    }
}