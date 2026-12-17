package com.myapp.studio

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.*
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class MainActivity : AppCompatActivity() {

    private var currentBitmap: Bitmap? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0B0E17"))
            isFillViewport = true
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 64)
        }

        val title = TextView(this).apply {
            text = "Myapp"
            textSize = 30f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#7CE8FF"))
        }

        val subtitle = TextView(this).apply {
            text = "AI CREATIVE STUDIO"
            textSize = 12f
            letterSpacing = 0.2f
            setTextColor(Color.parseColor("#A5B4FC"))
            setPadding(0, 4, 0, 40)
        }

        val promptInput = EditText(this).apply {
            hint = "Describe la imagen que quieres crear..."
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            minLines = 3
            gravity = Gravity.TOP or Gravity.START
            setPadding(36, 32, 36, 32)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#151B2B"))
                cornerRadius = 28f
                setStroke(2, Color.parseColor("#2E3A59"))
            }
        }

        val modelSpinner = Spinner(this).apply {
            val models = listOf("flux (Alta Calidad)", "turbo (Ultra Rápido)", "flux-realism (Fotorrealista)")
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, models)
            setPadding(16, 24, 16, 24)
        }

        val generateBtn = Button(this).apply {
            text = "✨ GENERAR IMAGEN"
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#00C6FF"), Color.parseColor("#9D50BB"))
            ).apply {
                cornerRadius = 30f
            }
        }

        val progressBar = ProgressBar(this).apply {
            visibility = View.GONE
            setPadding(0, 32, 0, 16)
        }

        val statusText = TextView(this).apply {
            text = ""
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 24)
        }

        val imagePreview = ImageView(this).apply {
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#111625"))
                cornerRadius = 28f
            }
        }

        val saveBtn = Button(this).apply {
            text = "💾 GUARDAR EN GALERÍA"
            visibility = View.GONE
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1E293B"))
                cornerRadius = 28f
                setStroke(2, Color.parseColor("#38BDF8"))
            }
        }

        val space = { h: Int -> View(this).apply { layoutParams = LinearLayout.LayoutParams(1, h) } }

        container.addView(title)
        container.addView(subtitle)
        container.addView(promptInput)
        container.addView(space(24))
        container.addView(modelSpinner)
        container.addView(space(24))
        container.addView(generateBtn)
        container.addView(progressBar)
        container.addView(statusText)
        container.addView(imagePreview)
        container.addView(space(24))
        container.addView(saveBtn)
        root.addView(container)
        setContentView(root)

        generateBtn.setOnClickListener {
            val prompt = promptInput.text.toString().trim()
            if (prompt.isEmpty()) {
                Toast.makeText(this, "Escribe una descripción primero", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val selectedModel = modelSpinner.selectedItem.toString().substringBefore(" ")
            generateBtn.isEnabled = false
            progressBar.visibility = View.VISIBLE
            saveBtn.visibility = View.GONE
            statusText.text = "Creando obra con IA..."

            scope.launch {
                val bitmap = fetchAiImage(prompt, selectedModel)
                progressBar.visibility = View.GONE
                generateBtn.isEnabled = true

                if (bitmap != null) {
                    currentBitmap = bitmap
                    imagePreview.setImageBitmap(bitmap)
                    saveBtn.visibility = View.VISIBLE
                    statusText.text = "¡Listo!"
                } else {
                    statusText.text = "Error al conectar con el servidor IA. Intenta de nuevo."
                }
            }
        }

        saveBtn.setOnClickListener {
            currentBitmap?.let { bmp ->
                if (saveToGallery(bmp)) {
                    Toast.makeText(this, "Imagen guardada en tu galería", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "No se pudo guardar", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private suspend fun fetchAiImage(prompt: String, model: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val encoded = URLEncoder.encode(prompt, "UTF-8")
            val seed = (1..999999).random()
            val host = "image" + "." + "pollinations" + "." + "ai"
            val query = "/prompt/$encoded?model=$model&width=1024&height=1024&seed=$seed&nologo=true"
            val urlStr = "https://" + host + query
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 30000
                readTimeout = 90000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Android)")
            }
            conn.inputStream.use { BitmapFactory.decodeStream(it) }
        } catch (e: Exception) {
            null
        }
    }

    private fun saveToGallery(bitmap: Bitmap): Boolean {
        return try {
            val filename = "Myapp_${System.currentTimeMillis()}.jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Myapp")
                }
            }
            val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            contentResolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }
}
