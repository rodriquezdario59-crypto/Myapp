package com.myapp.studio

import android.animation.ValueAnimator
import android.content.ContentValues
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.media.*
import android.net.Uri
import android.os.*
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.*
import androidx.work.*
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.cos
import kotlin.math.sin

class MainActivity : AppCompatActivity() {

    private var currentBitmap: Bitmap? = null
    private var animBitmap: Bitmap? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var previewAnimator: ValueAnimator? = null
    private lateinit var animImageView: ImageView
    private lateinit var animVideoView: VideoView
    private var selectedPhotoUri: Uri? = null
    private var generatedVideoFile: File? = null
    private lateinit var animStatusText: TextView

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            selectedPhotoUri = it
            try {
                contentResolver.openInputStream(it)?.use { stream ->
                    val bmp = BitmapFactory.decodeStream(stream)
                    if (bmp != null) {
                        animBitmap = bmp
                        animImageView.setImageBitmap(bmp)
                        animImageView.visibility = View.VISIBLE
                        animVideoView.visibility = View.GONE
                        animStatusText.text = "Foto cargada. Elige un movimiento y presiona Previsualizar o Guardar Video."
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(this, "No se pudo cargar la foto", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0B0E17"))
            isFillViewport = true
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(44, 56, 44, 64)
        }

        val title = TextView(this).apply {
            text = "Myapp"
            textSize = 30f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#7CE8FF"))
        }

        val subtitle = TextView(this).apply {
            text = "AI IMAGE & MOTION STUDIO"
            textSize = 12f
            letterSpacing = 0.2f
            setTextColor(Color.parseColor("#A5B4FC"))
            setPadding(0, 4, 0, 32)
        }

        val tabRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 2f
        }

        val tabImgBtn = Button(this).apply {
            text = "🖼️ CREAR IMAGEN"
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, 10, 0)
            }
        }

        val tabAnimBtn = Button(this).apply {
            text = "🎬 ANIMAR FOTO"
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(10, 0, 0, 0)
            }
        }

        tabRow.addView(tabImgBtn)
        tabRow.addView(tabAnimBtn)

        val space = { h: Int -> View(this).apply { layoutParams = LinearLayout.LayoutParams(1, h) } }
        val makeCardBg = {
            GradientDrawable().apply {
                setColor(Color.parseColor("#151B2B"))
                cornerRadius = 26f
                setStroke(2, Color.parseColor("#2E3A59"))
            }
        }
        val imageSection = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val promptInput = EditText(this).apply {
            hint = "Describe la escena que quieres crear..."
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            minLines = 3
            gravity = Gravity.TOP or Gravity.START
            setPadding(34, 30, 34, 30)
            background = makeCardBg()
        }

        val modelLabel = TextView(this).apply {
            text = "Motor IA:"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 13f
        }
        val modelSpinner = Spinner(this).apply {
            val models = listOf("flux (Alta Calidad)", "turbo (Ultra Rápido)", "flux-realism (Fotorrealista)")
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, models)
            background = makeCardBg()
        }

        val styleLabel = TextView(this).apply {
            text = "Estilo creativo:"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 13f
        }
        val styleSpinner = Spinner(this).apply {
            val styles = listOf(
                "Natural (Según tu texto)",
                "Cinematográfico 8K",
                "Anime vibrante",
                "3D Pixar / Disney",
                "Neón Cyberpunk",
                "Pintura al óleo artística"
            )
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, styles)
            background = makeCardBg()
        }

        val ratioLabel = TextView(this).apply {
            text = "Formato de imagen:"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 13f
        }
        val ratioSpinner = Spinner(this).apply {
            val ratios = listOf(
                "1:1 Cuadrado (1024x1024)",
                "9:16 Vertical Historias (768x1344)",
                "16:9 Horizontal Cine (1344x768)"
            )
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, ratios)
            background = makeCardBg()
        }

        var protectedConnection = getSharedPreferences("myapp_ai", MODE_PRIVATE).getBoolean("protectedConnection", true)
        val connectionBtn = Button(this).apply {
            text = if (protectedConnection) "🛡️ MANTENER CONEXIÓN: ACTIVADO" else "🔌 MANTENER CONEXIÓN: DESACTIVADO"
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#173451"))
                cornerRadius = 24f
                setStroke(2, Color.parseColor("#38BDF8"))
            }
        }

        val generateBtn = Button(this).apply {
            text = "✨ GENERAR IMAGEN"
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#00C6FF"), Color.parseColor("#9D50BB"))
            ).apply { cornerRadius = 28f }
        }

        val progressBar = ProgressBar(this).apply {
            visibility = View.GONE
            setPadding(0, 24, 0, 12)
        }

        val statusText = TextView(this).apply {
            text = ""
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 18)
        }

        val imagePreview = ImageView(this).apply {
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#111625"))
                cornerRadius = 26f
            }
        }

        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 2f
            visibility = View.GONE
        }

        val saveBtn = Button(this).apply {
            text = "💾 GUARDAR"
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1E293B"))
                cornerRadius = 24f
                setStroke(2, Color.parseColor("#38BDF8"))
            }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, 10, 0)
            }
        }

        val sendToAnimBtn = Button(this).apply {
            text = "🎬 DAR MOVIMIENTO"
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#311042"))
                cornerRadius = 24f
                setStroke(2, Color.parseColor("#C084FC"))
            }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(10, 0, 0, 0)
            }
        }

        actionRow.addView(saveBtn)
        actionRow.addView(sendToAnimBtn)

        imageSection.addView(promptInput)
        imageSection.addView(space(20))
        imageSection.addView(modelLabel)
        imageSection.addView(modelSpinner)
        imageSection.addView(space(16))
        imageSection.addView(styleLabel)
        imageSection.addView(styleSpinner)
        imageSection.addView(space(16))
        imageSection.addView(ratioLabel)
        imageSection.addView(ratioSpinner)
        imageSection.addView(space(24))
        imageSection.addView(generateBtn)
        imageSection.addView(space(10))
        imageSection.addView(connectionBtn)
        imageSection.addView(progressBar)
        imageSection.addView(statusText)
        imageSection.addView(imagePreview)
        imageSection.addView(space(20))
        imageSection.addView(actionRow)
        val animSection = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }

        val pickPhotoBtn = Button(this).apply {
            text = "📂 ELEGIR FOTO DE MI GALERÍA"
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1E293B"))
                cornerRadius = 26f
                setStroke(2, Color.parseColor("#38BDF8"))
            }
        }

        val motionLabel = TextView(this).apply {
            text = "Describe el movimiento que quieres (prompt libre):"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 13f
        }

        val motionPromptInput = EditText(this).apply {
            hint = "Ejemplo: El caballo comienza a galopar, mueve sus patas y la crin al viento. Cámara fija; conserva su aspecto y el paisaje."
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            minLines = 4
            maxLines = 7
            filters = arrayOf(android.text.InputFilter.LengthFilter(2000))
            gravity = Gravity.TOP or Gravity.START
            setPadding(34, 30, 34, 30)
            background = makeCardBg()
        }

        val motionSpinner = Spinner(this).apply {
            val motions = listOf(
                "Zoom Cinematográfico (Acercamiento)",
                "Paneo Horizontal (Cámara deslizante)",
                "Respiración / Latido Vivo",
                "Flotación Aérea Suave",
                "Giro Dinámico 3D"
            )
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, motions)
            background = makeCardBg()
        }

        val animFrameContainer = FrameLayout(this).apply {
            clipChildren = true
            clipToPadding = true
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#111625"))
                cornerRadius = 26f
            }
        }

        animImageView = ImageView(this).apply {
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.CENTER_CROP
            minimumHeight = 650
        }
        animFrameContainer.addView(animImageView)
        animVideoView = VideoView(this).apply { visibility = View.GONE }
        animFrameContainer.addView(animVideoView, FrameLayout.LayoutParams(-1, -1))

        animStatusText = TextView(this).apply {
            text = "Genera una imagen o elige una foto de tu galería para animarla."
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 16)
        }

        val previewMotionBtn = Button(this).apply {
            text = "▶️ PREVISUALIZAR MOVIMIENTO"
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#00C6FF"), Color.parseColor("#0072FF"))
            ).apply { cornerRadius = 26f }
        }

        val exportVideoBtn = Button(this).apply {
            text = "🎥 EXPORTAR VIDEO MP4 A GALERÍA"
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#9D50BB"), Color.parseColor("#FF0080"))
            ).apply { cornerRadius = 26f }
        }

        val videoProgress = ProgressBar(this).apply {
            visibility = View.GONE
            setPadding(0, 16, 0, 8)
        }

        animSection.addView(pickPhotoBtn)
        animSection.addView(space(20))
        animSection.addView(motionLabel)
        animSection.addView(motionPromptInput)
        animSection.addView(space(12))
        val motionHint = TextView(this).apply {
            text = "Sugerencias opcionales (no sustituyen tu descripción):"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 12f
        }
        animSection.addView(motionHint)
        animSection.addView(motionSpinner)
        animSection.addView(space(20))
        animSection.addView(animFrameContainer)
        animSection.addView(animStatusText)
        animSection.addView(previewMotionBtn)
        animSection.addView(space(16))
        animSection.addView(exportVideoBtn)
        animSection.addView(videoProgress)

        container.addView(title)
        container.addView(subtitle)
        container.addView(tabRow)
        container.addView(space(28))
        container.addView(imageSection)
        container.addView(animSection)
        root.addView(container)
        setContentView(root)

        val savedPrefs = getSharedPreferences("myapp_ai", MODE_PRIVATE)
        savedPrefs.getString("lastImageUri", null)?.let { savedUri ->
            try {
                contentResolver.openInputStream(Uri.parse(savedUri))?.use { stream ->
                    BitmapFactory.decodeStream(stream)?.let { savedBitmap ->
                        currentBitmap = savedBitmap
                        imagePreview.setImageBitmap(savedBitmap)
                        actionRow.visibility = View.VISIBLE
                        statusText.text = "Última imagen recuperada desde Galería."
                    }
                }
            } catch (_: Exception) { }
        }

        fun selectTab(isImageTab: Boolean) {
            imageSection.visibility = if (isImageTab) View.VISIBLE else View.GONE
            animSection.visibility = if (isImageTab) View.GONE else View.VISIBLE
            tabImgBtn.background = GradientDrawable().apply {
                setColor(Color.parseColor(if (isImageTab) "#0284C7" else "#1E293B"))
                cornerRadius = 22f
            }
            tabAnimBtn.background = GradientDrawable().apply {
                setColor(Color.parseColor(if (!isImageTab) "#7E22CE" else "#1E293B"))
                cornerRadius = 22f
            }
            if (isImageTab) previewAnimator?.cancel()
        }
        selectTab(true)

        tabImgBtn.setOnClickListener { selectTab(true) }
        tabAnimBtn.setOnClickListener {
            if (animBitmap == null && currentBitmap != null) {
                animBitmap = currentBitmap
                animImageView.setImageBitmap(animBitmap)
                animImageView.visibility = View.VISIBLE
                animVideoView.visibility = View.GONE
            }
            selectTab(false)
        }

        sendToAnimBtn.setOnClickListener {
            currentBitmap?.let {
                animBitmap = it
                val photoFile = File(cacheDir, "myapp_source_${System.currentTimeMillis()}.jpg")
                photoFile.outputStream().use { out -> it.compress(Bitmap.CompressFormat.JPEG, 95, out) }
                selectedPhotoUri = Uri.fromFile(photoFile)
                animImageView.setImageBitmap(it)
                animImageView.visibility = View.VISIBLE
                animVideoView.visibility = View.GONE
                animStatusText.text = "¡Imagen lista para animación IA Wan 2.2!"
                selectTab(false)
            }
        }

        fun observeFluxWork(workId: UUID) {
            WorkManager.getInstance(this).getWorkInfoByIdLiveData(workId).observe(this) { info ->
                if (info == null) return@observe
                when (info.state) {
                    WorkInfo.State.RUNNING, WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> {
                        generateBtn.isEnabled = false
                        progressBar.visibility = View.VISIBLE
                        statusText.text = if (protectedConnection) "Generación protegida: conexión en segundo plano..." else "Generando con FLUX..."
                    }
                    WorkInfo.State.SUCCEEDED -> {
                        progressBar.visibility = View.GONE
                        generateBtn.isEnabled = true
                        val uriText = info.outputData.getString("imageUri")
                        val bitmap = try {
                            uriText?.let { contentResolver.openInputStream(Uri.parse(it))?.use { stream -> BitmapFactory.decodeStream(stream) } }
                        } catch (_: Exception) { null }
                        if (bitmap != null) {
                            currentBitmap = bitmap
                            imagePreview.setImageBitmap(bitmap)
                            actionRow.visibility = View.VISIBLE
                            statusText.text = "¡Imagen creada con FLUX y guardada en Galería!"
                            getSharedPreferences("myapp_ai", MODE_PRIVATE).edit().putString("lastImageUri", uriText).remove("pendingWorkId").apply()
                        } else {
                            statusText.text = "La imagen quedó guardada en Galería, pero no se pudo abrir la vista previa."
                        }
                    }
                    WorkInfo.State.FAILED, WorkInfo.State.CANCELLED -> {
                        progressBar.visibility = View.GONE
                        generateBtn.isEnabled = true
                        statusText.text = info.outputData.getString("error") ?: "No se pudo generar la imagen. Comprueba la conexión e inténtalo otra vez."
                        getSharedPreferences("myapp_ai", MODE_PRIVATE).edit().remove("pendingWorkId").apply()
                    }
                    else -> Unit
                }
            }
        }

        savedPrefs.getString("pendingWorkId", null)?.let { pendingId ->
            try { observeFluxWork(UUID.fromString(pendingId)) } catch (_: Exception) { }
        }

        connectionBtn.setOnClickListener {
            protectedConnection = !protectedConnection
            getSharedPreferences("myapp_ai", MODE_PRIVATE).edit().putBoolean("protectedConnection", protectedConnection).apply()
            connectionBtn.text = if (protectedConnection) "🛡️ MANTENER CONEXIÓN: ACTIVADO" else "🔌 MANTENER CONEXIÓN: DESACTIVADO"
            statusText.text = if (protectedConnection) "Protección activada: la generación continuará en segundo plano y reintentará si se corta la red." else "Protección desactivada: no habrá reintentos automáticos."
        }

        generateBtn.setOnClickListener {
            val prompt = promptInput.text.toString().trim()
            if (prompt.isEmpty()) {
                Toast.makeText(this, "Escribe una descripción primero", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val aspect = when (ratioSpinner.selectedItemPosition) {
                1 -> "9:16"
                2 -> "16:9"
                else -> "1:1"
            }
            generateBtn.isEnabled = false
            progressBar.visibility = View.VISIBLE
            statusText.text = "Enviando solicitud al motor FLUX de Cloudflare..."
            val request = OneTimeWorkRequestBuilder<FluxImageWorker>()
                .setInputData(workDataOf(
                    "prompt" to prompt,
                    "aspect" to aspect,
                    "autoReconnect" to protectedConnection
                ))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            getSharedPreferences("myapp_ai", MODE_PRIVATE).edit().putString("pendingWorkId", request.id.toString()).apply()
            WorkManager.getInstance(this).enqueue(request)
            observeFluxWork(request.id)
        }

        saveBtn.setOnClickListener {
            currentBitmap?.let { bmp ->
                if (saveImageToGallery(bmp)) {
                    Toast.makeText(this, "Imagen guardada en Galería", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "No se pudo guardar", Toast.LENGTH_SHORT).show()
                }
            }
        }

        pickPhotoBtn.setOnClickListener { pickImageLauncher.launch("image/*") }

        previewMotionBtn.setOnClickListener {
            val photo = selectedPhotoUri
            if (animBitmap == null || photo == null) {
                Toast.makeText(this, "Vuelve a elegir la fotografía de la galería.", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            val prompt = motionPromptInput.text.toString().trim()
            if (prompt.length < 8) {
                Toast.makeText(this, "Describe el movimiento con al menos 8 caracteres.", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            requestWanVideo(photo, prompt, false, videoProgress, previewMotionBtn, exportVideoBtn)
        }

        exportVideoBtn.setOnClickListener {
            val photo = selectedPhotoUri
            if (animBitmap == null || photo == null) {
                Toast.makeText(this, "Vuelve a elegir la fotografía de la galería.", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            val prompt = motionPromptInput.text.toString().trim()
            if (prompt.length < 8) {
                Toast.makeText(this, "Describe el movimiento con al menos 8 caracteres.", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            requestWanVideo(photo, prompt, true, videoProgress, previewMotionBtn, exportVideoBtn)
        }
    }

    private fun requestWanVideo(photo: Uri, prompt: String, saveToGallery: Boolean, progress: ProgressBar, preview: Button, export: Button) {
        preview.isEnabled = false
        export.isEnabled = false
        progress.visibility = View.VISIBLE
        animStatusText.text = "Enviando fotografía a Wan 2.2. La IA está generando movimiento real; puede tardar varios minutos."
        val request = OneTimeWorkRequestBuilder<WanAnimationWorker>()
            .setInputData(workDataOf("imageUri" to photo.toString(), "prompt" to prompt, "seed" to 12345))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(this).enqueue(request)
        WorkManager.getInstance(this).getWorkInfoByIdLiveData(request.id).observe(this) { info ->
            if (info == null) return@observe
            if (info.state == WorkInfo.State.SUCCEEDED) {
                progress.visibility = View.GONE
                preview.isEnabled = true
                export.isEnabled = true
                val path = info.outputData.getString("videoPath")
                val file = path?.let { File(it) }
                if (file == null || !file.exists()) {
                    animStatusText.text = "Wan 2.2 terminó, pero no se encontró el MP4."
                    return@observe
                }
                generatedVideoFile = file
                animImageView.visibility = View.GONE
                animVideoView.visibility = View.VISIBLE
                animVideoView.setVideoPath(file.absolutePath)
                animVideoView.setOnPreparedListener { it.isLooping = true; animVideoView.start() }
                if (saveToGallery) {
                    val ok = saveWanVideoToGallery(file)
                    animStatusText.text = if (ok) "Vídeo IA real guardado en Movies/Myapp." else "Vídeo generado, pero no se pudo guardar en Galería."
                } else {
                    animStatusText.text = "Vídeo generado por Wan 2.2. Reproduciendo movimiento real."
                }
            } else if (info.state == WorkInfo.State.FAILED || info.state == WorkInfo.State.CANCELLED) {
                progress.visibility = View.GONE
                preview.isEnabled = true
                export.isEnabled = true
                animStatusText.text = info.outputData.getString("error") ?: "No se pudo generar el vídeo. Comprueba la cuota de GPU de Hugging Face."
            } else {
                animStatusText.text = "Wan 2.2 está trabajando. Espera; no cierres la aplicación."
            }
        }
    }

    private fun saveWanVideoToGallery(file: File): Boolean {
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, "MYAPP_Wan2_2_${System.currentTimeMillis()}.mp4")
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Myapp")
            }
            val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } } ?: return false
            true
        } catch (_: Exception) { false }
    }

    private fun startLivePreview(motionType: Int) {
        previewAnimator?.cancel()
        animImageView.scaleX = 1f
        animImageView.scaleY = 1f
        animImageView.translationX = 0f
        animImageView.translationY = 0f
        animImageView.rotation = 0f

        previewAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 3500L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { anim ->
                val t = anim.animatedValue as Float
                when (motionType) {
                    0 -> {
                        val s = 1.0f + 0.25f * t
                        animImageView.scaleX = s
                        animImageView.scaleY = s
                    }
                    1 -> {
                        animImageView.scaleX = 1.25f
                        animImageView.scaleY = 1.25f
                        animImageView.translationX = -60f + 120f * t
                    }
                    2 -> {
                        val s = 1.05f + 0.12f * sin(t * Math.PI).toFloat()
                        animImageView.scaleX = s
                        animImageView.scaleY = s
                    }
                    3 -> {
                        animImageView.scaleX = 1.18f
                        animImageView.scaleY = 1.18f
                        animImageView.translationY = -30f * sin(t * Math.PI * 2).toFloat()
                        animImageView.translationX = 20f * cos(t * Math.PI * 2).toFloat()
                    }
                    4 -> {
                        animImageView.scaleX = 1.28f
                        animImageView.scaleY = 1.28f
                        animImageView.rotation = -4f + 8f * t
                    }
                }
            }
            start()
        }
    }

    private suspend fun fetchAiImage(prompt: String, model: String, width: Int, height: Int): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val encoded = URLEncoder.encode(prompt, "UTF-8")
                val seed = (1..9999999).random()
                val host = "image" + "." + "pollinations" + "." + "ai"
                val query = "/prompt/$encoded?model=$model&width=$width&height=$height&seed=$seed&nologo=true"
                val urlStr = "https://" + host + query
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 30000
                    readTimeout = 90000
                    useCaches = false
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Android)")
                }
                conn.inputStream.use { BitmapFactory.decodeStream(it) }
            } catch (e: Exception) {
                null
            }
        }

    private fun saveImageToGallery(bitmap: Bitmap): Boolean {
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

    private suspend fun renderAndSaveMp4(source: Bitmap, motionType: Int): Boolean = withContext(Dispatchers.IO) {
        val tempFile = File(cacheDir, "temp_motion_${System.currentTimeMillis()}.mp4")
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var inputSurface: android.view.Surface? = null

        try {
            val width = 720
            val height = 720
            val fps = 24
            val totalFrames = 96

            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, 3_500_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = encoder.createInputSurface()
            encoder.start()

            muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIndex = -1
            var muxerStarted = false
            val bufferInfo = MediaCodec.BufferInfo()

            val scaledBase = Bitmap.createScaledBitmap(source, 960, 960, true)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val matrix = Matrix()

            for (frame in 0 until totalFrames) {
                val t = frame.toFloat() / (totalFrames - 1)
                val canvas = inputSurface.lockCanvas(null)
                canvas.drawColor(Color.BLACK)

                matrix.reset()
                var scale = 1.0f
                var dx = 0f
                var dy = 0f
                var deg = 0f

                when (motionType) {
                    0 -> scale = 0.78f + 0.22f * t
                    1 -> { scale = 0.95f; dx = -70f + 140f * t }
                    2 -> scale = 0.80f + 0.14f * sin(t * Math.PI * 2).toFloat()
                    3 -> { scale = 0.92f; dy = -35f * sin(t * Math.PI * 2).toFloat(); dx = 25f * cos(t * Math.PI * 2).toFloat() }
                    4 -> { scale = 0.98f; deg = -5f + 10f * t }
                }

                matrix.postTranslate(-scaledBase.width / 2f, -scaledBase.height / 2f)
                matrix.postScale(scale, scale)
                matrix.postRotate(deg)
                matrix.postTranslate(width / 2f + dx, height / 2f + dy)

                canvas.drawBitmap(scaledBase, matrix, paint)
                inputSurface.unlockCanvasAndPost(canvas)

                while (true) {
                    val outIdx = encoder.dequeueOutputBuffer(bufferInfo, 5000)
                    if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) break
                    else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        trackIndex = muxer.addTrack(encoder.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    } else if (outIdx >= 0) {
                        val encodedData = encoder.getOutputBuffer(outIdx) ?: continue
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) bufferInfo.size = 0
                        if (bufferInfo.size != 0 && muxerStarted) {
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            bufferInfo.presentationTimeUs = (frame * 1_000_000L) / fps
                            muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    }
                }
            }

            encoder.signalEndOfInputStream()
            while (true) {
                val outIdx = encoder.dequeueOutputBuffer(bufferInfo, 10000)
                if (outIdx < 0) break
                val encodedData = encoder.getOutputBuffer(outIdx) ?: continue
                if (bufferInfo.size != 0 && muxerStarted) {
                    encodedData.position(bufferInfo.offset)
                    encodedData.limit(bufferInfo.offset + bufferInfo.size)
                    muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                }
                encoder.releaseOutputBuffer(outIdx, false)
                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
            }

            encoder.stop()
            encoder.release()
            inputSurface.release()
            if (muxerStarted) muxer.stop()
            muxer.release()

            val videoName = "Myapp_Motion_${System.currentTimeMillis()}.mp4"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, videoName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Myapp")
                }
            }
            val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext false
            contentResolver.openOutputStream(uri)?.use { out ->
                FileInputStream(tempFile).use { input -> input.copyTo(out) }
            }
            tempFile.delete()
            true
        } catch (e: Exception) {
            try { encoder?.release() } catch (_: Exception) {}
            try { inputSurface?.release() } catch (_: Exception) {}
            try { muxer?.release() } catch (_: Exception) {}
            false
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        previewAnimator?.cancel()
        scope.cancel()
    }
}

