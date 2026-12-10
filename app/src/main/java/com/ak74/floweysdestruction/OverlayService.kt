package com.ak74.floweysdestruction

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.media.MediaPlayer
import android.os.*
import android.provider.MediaStore
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.*
import android.widget.FrameLayout
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class OverlayService : LifecycleService() {

    private lateinit var windowManager: WindowManager
    private lateinit var notificationManager: NotificationManager
    private var rootContainer: FrameLayout? = null
    private var chaosView: SoftwareKillerView? = null
    private var cameraPreviewView: PreviewView? = null
    private var fotoCongeladaBitmap: Bitmap? = null

    private var mediaPlayer: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())

    // Fases:
    // 1 = Vórtice ondulado (1s -> 16.5s)
    // 2 = Modo Frenético MEMZ + 10 apps reais (16.5s -> 187s)
    // 3 = Câmera Frontal ao vivo (187s -> 191s)
    // 4 = Flash + Foto congelada + Bloco de Notas sem cortes (191s -> 206s [15 segundos])
    // 5 = Tela de Desligamento sem música + touch bloqueado (206s -> 211s)
    // 6 = Tela do Tux + aviso Sandbox + touch bloqueado (após 211s até Down->Up->Down->Up)
    private var faseAtual = 0
    private var nomeDispositivo = "Vítima"
    private var listaAppsInstalados = listOf<Intent>()
    private var contadorAberturasApps = 0
    private var flashAlpha = 0

    private val sequenciaSecreta = listOf(
        KeyEvent.KEYCODE_VOLUME_DOWN,
        KeyEvent.KEYCODE_VOLUME_UP,
        KeyEvent.KEYCODE_VOLUME_DOWN,
        KeyEvent.KEYCODE_VOLUME_UP
    )
    private val historicoTeclas = mutableListOf<Int>()
    private var ultimoToqueTempo = 0L

    private val channelAlertasId = "software_killer_alerts"
    private val channelServiceId = "software_killer_service"

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == "STOP_SERVICE") {
            encerrarServico()
            return START_NOT_STICKY
        }

        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nomeDispositivo = obterNomeRealDispositivo()
        carregarAppsInstaladosReais()

        criarCanaisNotificacao()
        iniciarNotificacaoForeground()
        abrirCamadaFlutuante()
        iniciarMusicaECoreografia()

        return START_NOT_STICKY
    }

    private fun carregarAppsInstaladosReais() {
        try {
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val apps = packageManager.queryIntentActivities(mainIntent, 0)
            listaAppsInstalados = apps.mapNotNull { resolveInfo ->
                val pkg = resolveInfo.activityInfo.packageName
                if (pkg != packageName &&
                    !pkg.contains("launcher") &&
                    !pkg.contains("systemui") &&
                    !pkg.contains("camera")
                ) {
                    packageManager.getLaunchIntentForPackage(pkg)?.apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_NO_ANIMATION
                        )
                    }
                } else {
                    null
                }
            }.shuffled().take(10)
        } catch (_: Exception) {
            listaAppsInstalados = emptyList()
        }
    }

    private val alternadorAppsRunnable = object : Runnable {
        override fun run() {
            if (faseAtual == 2 && listaAppsInstalados.isNotEmpty() && contadorAberturasApps < 10) {
                try {
                    val intentApp = listaAppsInstalados[contadorAberturasApps % listaAppsInstalados.size]
                    startActivity(intentApp)
                    contadorAberturasApps++
                } catch (_: Exception) {
                }
                handler.postDelayed(this, 2500L)
            }
        }
    }

    private fun obterNomeRealDispositivo(): String {
        return try {
            val nomeGlobal = Settings.Global.getString(contentResolver, Settings.Global.DEVICE_NAME)
            if (!nomeGlobal.isNullOrBlank()) {
                nomeGlobal
            } else {
                val nomeSecure = Settings.Secure.getString(contentResolver, "bluetooth_name")
                if (!nomeSecure.isNullOrBlank()) nomeSecure else "${Build.MANUFACTURER} ${Build.MODEL}"
            }
        } catch (_: Exception) {
            "${Build.MANUFACTURER} ${Build.MODEL}"
        }
    }

    private fun criarCanaisNotificacao() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canalServico = NotificationChannel(
                channelServiceId, "Serviço em Segundo Plano", NotificationManager.IMPORTANCE_MIN
            )
            val canalAlertas = NotificationChannel(
                channelAlertasId, "Alertas Críticos", NotificationManager.IMPORTANCE_HIGH
            ).apply { enableVibration(true) }
            notificationManager.createNotificationChannel(canalServico)
            notificationManager.createNotificationChannel(canalAlertas)
        }
    }

    private fun iniciarNotificacaoForeground() {
        val stopIntent = Intent(this, OverlayService::class.java).apply { action = "STOP_SERVICE" }
        val stopPendingIntent = PendingIntent.getService(
            this, 0, stopIntent, PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelServiceId)
            .setContentTitle("Software Killer ativo")
            .setContentText("Aperte Vol- e Vol+ 2x para sair")
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Parar", stopPendingIntent)
            .build()

        startForeground(101, notification)
    }

    private fun enviarNotificacaoAlerta(id: Int, mensagem: String) {
        val notif = NotificationCompat.Builder(this, channelAlertasId)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Sistema Android")
            .setContentText(mensagem)
            .setStyle(NotificationCompat.BigTextStyle().bigText(mensagem))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(id, notif)
    }

    private fun pararMusicaImediatamente() {
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }

    private fun iniciarMusicaECoreografia() {
        try {
            mediaPlayer = MediaPlayer.create(this, R.raw.death)?.apply {
                isLooping = true
                start()
            }
        } catch (_: Exception) {
        }

        // 00:01.000 -> Inicia Vórtice ondulado
        handler.postDelayed({ faseAtual = 1 }, 1_000L)

        // 00:16.500 -> Modo Frenético MEMZ + 10 apps reais a cada 2.5s
        handler.postDelayed({
            faseAtual = 2
            contadorAberturasApps = 0
            handler.post(alternadorAppsRunnable)
        }, 16_500L)

        // 00:17.000 -> Notificação 1
        handler.postDelayed({
            enviarNotificacaoAlerta(
                301,
                "⚠️Vírus Letal identificado no sistema! Necessário ativar ou instalar um antivírus imediatamente!"
            )
        }, 17_000L)

        // 01:07.000 (+50s) -> Notificação 2
        handler.postDelayed({
            enviarNotificacaoAlerta(
                302,
                "⚠ Erro Crítico. Seu aparelho tem apenas 57% de Memória RAM e 50% dos seus arquivos foram corrompidos."
            )
        }, 67_000L)

        // 02:07.000 (+60s) -> Notificação 3
        handler.postDelayed({
            enviarNotificacaoAlerta(
                303,
                "⚠ Erro Crítico. Seu aparelho tem apenas 75% de Memória RAM e 75% dos seus arquivos foram corrompidos."
            )
        }, 127_000L)

        // 03:07.000 (+60s) -> Notificação Final + Abre Câmera Frontal ao vivo forçada
        handler.postDelayed({
            handler.removeCallbacks(alternadorAppsRunnable)
            enviarNotificacaoAlerta(
                304,
                "⚠ Erro Crítico. Seu aparelho tem apenas 100% de Memória RAM e Todos os seus arquivos foram corrompidos. Reiniciando o sistema..."
            )
            faseAtual = 3
            abrirCameraFrontalForcada()
        }, 187_000L)

        // 03:11.000 (+4s) -> Flash da foto + Bloco de Notas sem cortes (dura 15 segundos)
        handler.postDelayed({
            capturarFrameCameraEMostrarNota()
        }, 191_000L)

        // 03:26.000 (+15s após foto/nota) -> Para a música imediatamente + Tela de Desligamento + Bloqueio total de touch
        handler.postDelayed({
            pararMusicaImediatamente()
            notificationManager.cancelAll()
            ocultarBarrasSistemaTotalmente()
            faseAtual = 5
        }, 206_000L)

        // 03:31.000 (+5s) -> Tela do Tux + Touch bloqueado até Down > Up > Down > Up
        handler.postDelayed({
            faseAtual = 6
        }, 211_000L)
    }

    private fun ocultarBarrasSistemaTotalmente() {
        val view = rootContainer ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.windowInsetsController?.let { controller ->
                controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                controller.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            view.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            )
        }
    }

    private fun abrirCameraFrontalForcada() {
        // Abre o app nativo da câmera forçando a lente frontal pelos extras padrão do Android/Samsung
        try {
            val camIntent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra("android.intent.extras.CAMERA_FACING", 1)
                putExtra("android.intent.extras.LENS_FACING_FRONT", 1)
                putExtra("android.intent.extra.USE_FRONT_CAMERA", true)
                putExtra("camerafacing", "front")
                putExtra("previous_mode", "front")
            }
            startActivity(camIntent)
        } catch (_: Exception) {
        }

        val container = rootContainer ?: return
        val preview = PreviewView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                (resources.displayMetrics.widthPixels * 0.78).toInt(),
                (resources.displayMetrics.heightPixels * 0.44).toInt(),
                Gravity.TOP or Gravity.CENTER_HORIZONTAL
            ).apply {
                topMargin = (resources.displayMetrics.heightPixels * 0.08).toInt()
            }
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
        cameraPreviewView = preview
        container.addView(preview)

        // Garante via CameraX que a lente frontal (LENS_FACING_FRONT) está ativa
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()
                val previewUseCase = Preview.Builder().build().also {
                    it.setSurfaceProvider(preview.surfaceProvider)
                }
                val selectorFrontal = CameraSelector.Builder()
                    .requireLensFacing(CameraSelector.LENS_FACING_FRONT)
                    .build()

                cameraProvider.unbindAll()
                if (cameraProvider.hasCamera(selectorFrontal)) {
                    cameraProvider.bindToLifecycle(this, selectorFrontal, previewUseCase)
                } else {
                    cameraProvider.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, previewUseCase)
                }
            } catch (_: Exception) {
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun capturarFrameCameraEMostrarNota() {
        try {
            val rawBmp = cameraPreviewView?.bitmap
            if (rawBmp != null) {
                fotoCongeladaBitmap = rawBmp.copy(Bitmap.Config.ARGB_8888, false)
            }
            val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
            cameraProviderFuture.get().unbindAll()
        } catch (_: Exception) {
        }
        cameraPreviewView?.let { rootContainer?.removeView(it) }
        cameraPreviewView = null
        flashAlpha = 255
        faseAtual = 4
    }

    private fun abrirCamadaFlutuante() {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getRealMetrics(metrics)

        rootContainer = object : FrameLayout(this) {
            // Bloqueia e cancela todos os toques na tela (touch screen inutilizável)
            override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean = true

            override fun onTouchEvent(event: MotionEvent?): Boolean = true

            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.action == KeyEvent.ACTION_DOWN &&
                    (event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || event.keyCode == KeyEvent.KEYCODE_VOLUME_UP)
                ) {
                    val agora = System.currentTimeMillis()
                    if (agora - ultimoToqueTempo > 2000L) {
                        historicoTeclas.clear()
                    }
                    ultimoToqueTempo = agora
                    historicoTeclas.add(event.keyCode)

                    if (historicoTeclas.size > sequenciaSecreta.size) {
                        historicoTeclas.removeAt(0)
                    }

                    if (historicoTeclas == sequenciaSecreta) {
                        encerrarServico()
                        return true
                    }
                    return true
                }
                // Cancela botão Voltar e outros botões físicos exceto sequência de volume
                return true
            }
        }

        chaosView = SoftwareKillerView(this, metrics.widthPixels, metrics.heightPixels)
        rootContainer?.addView(chaosView)

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        // Sem FLAG_NOT_FOCUSABLE nem FLAG_NOT_TOUCHABLE -> absorve e cancela 100% dos cliques na tela
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_FULLSCREEN or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        rootContainer?.isFocusable = true
        rootContainer?.isFocusableInTouchMode = true
        rootContainer?.isClickable = true
        rootContainer?.requestFocus()
        windowManager.addView(rootContainer, params)
    }

    private fun encerrarServico() {
        handler.removeCallbacksAndMessages(null)
        pararMusicaImediatamente()
        try {
            ProcessCameraProvider.getInstance(this).get().unbindAll()
        } catch (_: Exception) {
        }
        if (rootContainer != null) {
            try {
                windowManager.removeView(rootContainer)
            } catch (_: Exception) {
            }
            rootContainer = null
        }
        notificationManager.cancelAll()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        super.onDestroy()
        encerrarServico()
    }

    inner class SoftwareKillerView(context: Context, private val w: Int, private val h: Int) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val bmpDesligando: Bitmap? = carregarImagemDrawable("tela_desligando")
        private val bmpTux: Bitmap? = carregarImagemDrawable("tela_tux")

        private var faseVortice = 0f
        private val pathEspiral = Path()

        private val coresPiscando = listOf(
            Color.argb(128, 0, 100, 255),
            Color.argb(128, 255, 20, 20),
            Color.argb(128, 255, 255, 255),
            Color.argb(128, 0, 0, 0),
            Color.argb(128, 150, 0, 255),
            Color.argb(128, 0, 220, 60),
            Color.argb(128, 255, 230, 0),
            Color.argb(128, 130, 130, 130),
            Color.argb(128, 120, 65, 20)
        )

        private var indiceTextoNota = 0
        private var ultimoCharTempo = 0L

        private fun carregarImagemDrawable(nome: String): Bitmap? {
            return try {
                val resId = context.resources.getIdentifier(nome, "drawable", context.packageName)
                if (resId != 0) {
                    val original = BitmapFactory.decodeResource(context.resources, resId)
                    Bitmap.createScaledBitmap(original, w, h, true)
                } else {
                    null
                }
            } catch (_: Exception) {
                null
            }
        }

        private fun desenharTextoComQuebraAutomatica(
            canvas: Canvas,
            texto: String,
            x: Float,
            yInicial: Float,
            larguraMaxima: Float,
            alturaLinha: Float,
            pincel: Paint
        ) {
            var yAtual = yInicial
            val paragrafos = texto.split("\n")
            for (paragrafo in paragrafos) {
                val palavras = paragrafo.split(" ")
                var linhaAtual = ""
                for (palavra in palavras) {
                    val testeLinha = if (linhaAtual.isEmpty()) palavra else "$linhaAtual $palavra"
                    if (pincel.measureText(testeLinha) <= larguraMaxima) {
                        linhaAtual = testeLinha
                    } else {
                        if (linhaAtual.isNotEmpty()) {
                            canvas.drawText(linhaAtual, x, yAtual, pincel)
                            yAtual += alturaLinha
                        }
                        linhaAtual = palavra
                    }
                }
                if (linhaAtual.isNotEmpty()) {
                    canvas.drawText(linhaAtual, x, yAtual, pincel)
                    yAtual += alturaLinha
                }
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val agora = System.currentTimeMillis()

            when (faseAtual) {
                1 -> {
                    val cx = width / 2f
                    val cy = height / 2f
                    val maxRaio = maxOf(width, height) * 0.75f
                    faseVortice += 0.16f

                    val gradienteVortice = RadialGradient(
                        cx, cy, maxRaio,
                        intArrayOf(
                            Color.argb(195, 20, 0, 50),
                            Color.argb(145, 0, 180, 255),
                            Color.argb(135, 190, 0, 255),
                            Color.argb(45, 0, 255, 200)
                        ),
                        floatArrayOf(0.0f, 0.35f, 0.7f, 1.0f),
                        Shader.TileMode.CLAMP
                    )
                    paint.style = Paint.Style.FILL
                    paint.shader = gradienteVortice
                    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
                    paint.shader = null

                    paint.style = Paint.Style.STROKE
                    for (anel in 1..12) {
                        val progresso = ((anel / 12f) - (faseVortice * 0.08f) % 1f + 1f) % 1f
                        val raioAnel = progresso * maxRaio
                        val alpha = ((1f - progresso) * 160).toInt().coerceIn(20, 170)
                        paint.strokeWidth = 6f + (1f - progresso) * 14f
                        paint.color = if (anel % 2 == 0) {
                            Color.argb(alpha, 160, 240, 255)
                        } else {
                            Color.argb(alpha, 220, 130, 255)
                        }
                        canvas.drawCircle(cx, cy, raioAnel, paint)
                    }

                    val numBracos = 14
                    for (b in 0 until numBracos) {
                        pathEspiral.reset()
                        val anguloBase = (b * (2.0 * Math.PI / numBracos)).toFloat() - faseVortice
                        var primeiroPonto = true
                        var r = maxRaio
                        while (r > 8f) {
                            val torcao = (maxRaio - r) * 0.013f
                            val onda = sin(r * 0.04f + faseVortice * 3f) * 0.22f
                            val ang = anguloBase + torcao + onda
                            val px = cx + cos(ang) * r
                            val py = cy + sin(ang) * r
                            if (primeiroPonto) {
                                pathEspiral.moveTo(px, py)
                                primeiroPonto = false
                            } else {
                                pathEspiral.lineTo(px, py)
                            }
                            r -= 18f
                        }
                        paint.strokeWidth = 10f
                        paint.color = Color.argb(125, 255, 255, 255)
                        canvas.drawPath(pathEspiral, paint)
                    }
                    paint.style = Paint.Style.FILL
                }

                2 -> {
                    val corAleatoria = coresPiscando[Random.nextInt(coresPiscando.size)]
                    canvas.drawColor(corAleatoria)

                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 14f
                    for (t in 1..6) {
                        val inset = (t * 55f) + Random.nextInt(-15, 15)
                        paint.color = coresPiscando[Random.nextInt(coresPiscando.size)]
                        canvas.drawRect(inset, inset, width - inset, height - inset, paint)
                    }
                    paint.style = Paint.Style.FILL

                    for (b in 0 until 14) {
                        val bx = Random.nextFloat() * width
                        val by = Random.nextFloat() * height
                        val bw = Random.nextFloat() * 260f + 40f
                        val bh = Random.nextFloat() * 28f + 6f
                        paint.color = coresPiscando[Random.nextInt(coresPiscando.size)]
                        canvas.drawRect(bx, by, bx + bw, by + bh, paint)
                    }
                }

                3 -> {
                    // Câmera frontal ao vivo SEM blocos ou textos na frente tampando o rosto
                    canvas.drawColor(Color.argb(170, 0, 0, 0))
                    paint.color = Color.RED
                    paint.textSize = 32f
                    paint.textAlign = Paint.Align.CENTER
                    canvas.drawText("● CAPTURANDO ROSTO...", width / 2f, height * 0.055f, paint)
                    paint.textAlign = Paint.Align.LEFT
                }

                4 -> {
                    // Foto capturada limpa (sem bloco vermelho na frente) + Bloco de Notas com quebra automática
                    canvas.drawColor(Color.rgb(12, 12, 16))

                    fotoCongeladaBitmap?.let { bmp ->
                        val dst = RectF(width * 0.11f, height * 0.06f, width * 0.89f, height * 0.48f)
                        canvas.drawBitmap(bmp, null, dst, null)
                    }

                    val fraseFinal = "É assim que você, minha vítima, na vida real?\nOu devo te chamar de...\n$nomeDispositivo..!"
                    if (indiceTextoNota < fraseFinal.length && agora - ultimoCharTempo >= 65L) {
                        indiceTextoNota++
                        ultimoCharTempo = agora
                    }

                    val topNota = height * 0.51f
                    val botNota = height * 0.88f
                    paint.color = Color.WHITE
                    canvas.drawRect(36f, topNota, width - 36f, botNota, paint)
                    paint.color = Color.LTGRAY
                    canvas.drawRect(36f, topNota, width - 36f, topNota + 54f, paint)

                    paint.color = Color.BLACK
                    paint.textSize = 28f
                    canvas.drawText("Bloco de Notas - Identidade Confirmada", 56f, topNota + 37f, paint)

                    val visivel = fraseFinal.substring(0, indiceTextoNota) +
                        if (indiceTextoNota < fraseFinal.length) "|" else ""

                    paint.textSize = 29f
                    desenharTextoComQuebraAutomatica(
                        canvas = canvas,
                        texto = visivel,
                        x = 56f,
                        yInicial = topNota + 105f,
                        larguraMaxima = width - 112f,
                        alturaLinha = 44f,
                        pincel = paint
                    )

                    if (flashAlpha > 0) {
                        canvas.drawColor(Color.argb(flashAlpha, 255, 255, 255))
                        flashAlpha = (flashAlpha - 25).coerceAtLeast(0)
                    }
                }

                5 -> {
                    // Tela de desligamento (sem música + touch screen totalmente bloqueado)
                    if (bmpDesligando != null) {
                        canvas.drawBitmap(bmpDesligando, 0f, 0f, null)
                    } else {
                        canvas.drawColor(Color.BLACK)
                        paint.color = Color.WHITE
                        paint.textSize = 42f
                        paint.textAlign = Paint.Align.CENTER
                        canvas.drawText("Desligando...", width / 2f, height / 2f, paint)
                        paint.textAlign = Paint.Align.LEFT
                    }
                }

                6 -> {
                    // Tela do Tux + aviso Sandbox + touch screen totalmente bloqueado até Down > Up > Down > Up
                    if (bmpTux != null) {
                        canvas.drawBitmap(bmpTux, 0f, 0f, null)
                    } else {
                        canvas.drawColor(Color.rgb(12, 12, 16))
                    }

                    val boxTop = height * 0.62f
                    paint.color = Color.argb(220, 0, 0, 0)
                    canvas.drawRect(36f, boxTop, width - 36f, height - 70f, paint)

                    paint.color = Color.GREEN
                    paint.textSize = 28f
                    canvas.drawText("[LINUX KERNEL / SANDBOX NOTICE]", 56f, boxTop + 50f, paint)

                    paint.color = Color.WHITE
                    paint.textSize = 25f
                    desenharTextoComQuebraAutomatica(
                        canvas = canvas,
                        texto = "Para executar simulações visuais com segurança, utilize uma Sandbox isolada ou Tkinter (Python).",
                        x = 56f,
                        yInicial = boxTop + 98f,
                        larguraMaxima = width - 112f,
                        alturaLinha = 38f,
                        pincel = paint
                    )

                    paint.color = Color.YELLOW
                    paint.textSize = 24f
                    canvas.drawText("Desbloquear: Vol- > Vol+ > Vol- > Vol+", 56f, height - 95f, paint)
                }
            }

            postInvalidateDelayed(33L)
        }
    }
}
