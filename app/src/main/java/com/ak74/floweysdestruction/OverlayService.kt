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

    // Fases do Software Killer:
    // 0 = Aguardando 1s
    // 1 = Espiral/Vórtice puxando para dentro (1s -> 16.5s)
    // 2 = Frenético MEMZ + abertura controlada de apps reais (16.5s -> 187s)
    // 3 = Câmera ao vivo aberta (187s -> 192s)
    // 4 = Foto capturada + Bloco de Notas com nome do dispositivo (192s -> 198s)
    // 5 = tela_desligando.png sem música (198s -> 203s)
    // 6 = tela_tux.png + aviso Sandbox (após 203s)
    private var faseAtual = 0
    private var nomeDispositivo = "Vítima"
    private var listaAppsInstalados = listOf<Intent>()
    private var contadorAberturasApps = 0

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
                if (pkg != packageName && !pkg.contains("launcher") && !pkg.contains("systemui") && !pkg.contains("camera")) {
                    packageManager.getLaunchIntentForPackage(pkg)?.apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                    }
                } else {
                    null
                }
            }.shuffled().take(5)
        } catch (_: Exception) {
            listaAppsInstalados = emptyList()
        }
    }

    private val alternadorAppsRunnable = object : Runnable {
        override fun run() {
            if (faseAtual == 2 && listaAppsInstalados.isNotEmpty() && contadorAberturasApps < 8) {
                try {
                    val intentAleatorio = listaAppsInstalados[contadorAberturasApps % listaAppsInstalados.size]
                    startActivity(intentAleatorio)
                    contadorAberturasApps++
                } catch (_: Exception) {
                }
                handler.postDelayed(this, 4000L)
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

        // 00:01.000 -> Espiral/Vórtice
        handler.postDelayed({ faseAtual = 1 }, 1_000L)

        // 00:16.500 -> Modo Frenético MEMZ + abertura leve de apps reais
        handler.postDelayed({
            faseAtual = 2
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

        // 03:07.000 (+60s) -> Notificação Final + Abre o app de Câmera e a câmera ao vivo
        handler.postDelayed({
            handler.removeCallbacks(alternadorAppsRunnable)
            enviarNotificacaoAlerta(
                304,
                "⚠ Erro Crítico. Seu aparelho tem apenas 100% de Memória RAM e Todos os seus arquivos foram corrompidos. Reiniciando o sistema..."
            )
            abrirAppCameraNativo()
            faseAtual = 3
            iniciarCameraFrontalAoVivo()
        }, 187_000L)

        // 03:12.000 (+5s) -> Tira a foto ao vivo (com flash visual na tela) e mostra o Bloco de Notas
        handler.postDelayed({
            capturarFrameCameraEMostrarNota()
        }, 192_000L)

        // 03:18.000 (+6s) -> Para a música imediatamente, limpa notificações e mostra tela_desligando.png
        handler.postDelayed({
            pararMusicaImediatamente()
            notificationManager.cancelAll()
            ocultarBarrasSistemaTotalmente()
            faseAtual = 5
        }, 198_000L)

        // 03:23.000 (+5s) -> Mostra tela_tux.png + aviso Sandbox / Tkinter
        handler.postDelayed({
            faseAtual = 6
        }, 203_000L)
    }

    private fun abrirAppCameraNativo() {
        try {
            val camIntent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            }
            startActivity(camIntent)
        } catch (_: Exception) {
        }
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

    private fun iniciarCameraFrontalAoVivo() {
        val container = rootContainer ?: return
        val larguraCam = (resources.displayMetrics.widthPixels * 0.72).toInt()
        val alturaCam = (resources.displayMetrics.heightPixels * 0.44).toInt()

        val preview = PreviewView(this).apply {
            layoutParams = FrameLayout.LayoutParams(larguraCam, alturaCam, Gravity.CENTER)
            // TextureView permite capturar o bitmap real da câmera sem ficar preto/vazio
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
        cameraPreviewView = preview
        // Adiciona POR CIMA da chaosView para o vídeo ao vivo aparecer visível na tela!
        container.addView(preview)

        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()
                val previewUseCase = Preview.Builder().build().also {
                    it.setSurfaceProvider(preview.surfaceProvider)
                }
                val cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(this, cameraSelector, previewUseCase)
            } catch (_: Exception) {
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun capturarFrameCameraEMostrarNota() {
        try {
            val rawBmp = cameraPreviewView?.bitmap
            if (rawBmp != null && rawBmp.width > 0 && rawBmp.height > 0) {
                fotoCongeladaBitmap = rawBmp.copy(Bitmap.Config.ARGB_8888, false)
            }
            val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
            cameraProviderFuture.get().unbindAll()
        } catch (_: Exception) {
        }
        cameraPreviewView?.let { rootContainer?.removeView(it) }
        cameraPreviewView = null
        faseAtual = 4
    }

    private fun abrirCamadaFlutuante() {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getRealMetrics(metrics)

        rootContainer = object : FrameLayout(this) {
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
                return super.dispatchKeyEvent(event)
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

        rootContainer?.isFocusableInTouchMode = true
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
        private val spiralPath = Path()
        private val bmpDesligando: Bitmap? = carregarImagemDrawable("tela_desligando")
        private val bmpTux: Bitmap? = carregarImagemDrawable("tela_tux")

        private var faseVortice = 0f
        private var flashCameraAlpha = 255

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

        private fun desenharVorticeHardware(canvas: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            val maxR = maxOf(width, height) * 0.78f
            faseVortice += 0.16f

            val gradiente = RadialGradient(
                cx, cy, maxR,
                intArrayOf(
                    Color.argb(190, 0, 240, 255),
                    Color.argb(115, 130, 60, 255),
                    Color.argb(55, 0, 180, 255),
                    Color.argb(15, 255, 255, 255)
                ),
                floatArrayOf(0f, 0.35f, 0.7f, 1f),
                Shader.TileMode.CLAMP
            )
            paint.shader = gradiente
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            paint.shader = null

            paint.style = Paint.Style.STROKE
            for (braco in 0 until 14) {
                spiralPath.reset()
                val anguloBase = (braco * (2.0 * Math.PI / 14.0)).toFloat() - faseVortice
                var primeiro = true
                for (passo in 60 downTo 1) {
                    val prog = passo / 60f
                    val r = prog * maxR
                    val onda = sin(prog * 14f - faseVortice * 3f) * 0.28f
                    val theta = anguloBase + (1f - prog) * 5.2f + onda
                    val px = cx + cos(theta) * r
                    val py = cy + sin(theta) * r
                    if (primeiro) {
                        spiralPath.moveTo(px, py)
                        primeiro = false
                    } else {
                        spiralPath.lineTo(px, py)
                    }
                }
                paint.strokeWidth = 10f
                paint.color = if (braco % 2 == 0) {
                    Color.argb(135, 170, 245, 255)
                } else {
                    Color.argb(110, 210, 140, 255)
                }
                canvas.drawPath(spiralPath, paint)
            }

            for (anel in 1..8) {
                val ciclo = ((anel / 8f) - (faseVortice * 0.08f) % 1f + 1f) % 1f
                val raioAnel = ciclo * maxR
                paint.strokeWidth = 6f + (1f - ciclo) * 14f
                paint.color = Color.argb(((1f - ciclo) * 150).toInt(), 255, 255, 255)
                canvas.drawCircle(cx, cy, raioAnel, paint)
            }
            paint.style = Paint.Style.FILL
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val agora = System.currentTimeMillis()

            when (faseAtual) {
                1 -> {
                    desenharVorticeHardware(canvas)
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
                    // Câmera frontal ao vivo aberta na tela
                    canvas.drawColor(Color.argb(210, 0, 0, 0))
                    paint.color = Color.RED
                    paint.textSize = 36f
                    canvas.drawText("● CÂMERA ATIVA — CAPTURANDO...", width * 0.12f, height * 0.22f, paint)
                }

                4 -> {
                    // Flash branco rápido simulando o clique da foto + foto capturada + Bloco de Notas
                    canvas.drawColor(Color.rgb(15, 15, 20))

                    fotoCongeladaBitmap?.let { bmp ->
                        val dst = RectF(width * 0.15f, height * 0.08f, width * 0.85f, height * 0.48f)
                        canvas.drawBitmap(bmp, null, dst, null)
                        paint.style = Paint.Style.STROKE
                        paint.strokeWidth = 6f
                        paint.color = Color.RED
                        canvas.drawRect(dst, paint)
                        paint.style = Paint.Style.FILL
                    }

                    val fraseFinal = "É assim que você, minha vítima, na vida real?\nOu devo te chamar de...\n$nomeDispositivo..!"
                    if (indiceTextoNota < fraseFinal.length && agora - ultimoCharTempo >= 65L) {
                        indiceTextoNota++
                        ultimoCharTempo = agora
                    }

                    val topNota = height * 0.52f
                    val botNota = height * 0.85f
                    paint.color = Color.WHITE
                    canvas.drawRect(40f, topNota, width - 40f, botNota, paint)
                    paint.color = Color.LTGRAY
                    canvas.drawRect(40f, topNota, width - 40f, topNota + 55f, paint)

                    paint.color = Color.BLACK
                    paint.textSize = 30f
                    canvas.drawText("Bloco de Notas - Identidade Confirmada", 60f, topNota + 38f, paint)

                    val visivel = fraseFinal.substring(0, indiceTextoNota) +
                        if (indiceTextoNota < fraseFinal.length) "|" else ""
                    var yLinha = topNota + 110f
                    for (linha in visivel.split("\n")) {
                        canvas.drawText(linha, 60f, yLinha, paint)
                        yLinha += 46f
                    }

                    if (flashCameraAlpha > 0) {
                        canvas.drawColor(Color.argb(flashCameraAlpha, 255, 255, 255))
                        flashCameraAlpha = maxOf(0, flashCameraAlpha - 35)
                    }
                }

                5 -> {
                    // tela_desligando.png (sem música)
                    if (bmpDesligando != null) {
                        canvas.drawBitmap(bmpDesligando, 0f, 0f, null)
                    } else {
                        canvas.drawColor(Color.BLACK)
                        paint.color = Color.WHITE
                        paint.textSize = 42f
                        canvas.drawText("Desligando...", width * 0.32f, height * 0.5f, paint)
                    }
                }

                6 -> {
                    // tela_tux.png + aviso Sandbox / Tkinter
                    if (bmpTux != null) {
                        canvas.drawBitmap(bmpTux, 0f, 0f, null)
                    } else {
                        canvas.drawColor(Color.rgb(12, 12, 16))
                    }

                    val boxTop = height * 0.62f
                    paint.color = Color.argb(215, 0, 0, 0)
                    canvas.drawRect(40f, boxTop, width - 40f, height - 80f, paint)

                    paint.color = Color.GREEN
                    paint.textSize = 30f
                    canvas.drawText("[LINUX KERNEL / SANDBOX NOTICE]", 65f, boxTop + 55f, paint)

                    paint.color = Color.WHITE
                    paint.textSize = 26f
                    canvas.drawText("Para executar simulacoes visuais com", 65f, boxTop + 105f, paint)
                    canvas.drawText("seguranca, utilize uma Sandbox isolada", 65f, boxTop + 142f, paint)
                    canvas.drawText("ou ambiente grafico como Tkinter (Python).", 65f, boxTop + 179f, paint)

                    paint.color = Color.YELLOW
                    paint.textSize = 24f
                    canvas.drawText("Saida: Vol- e Vol+ (2x)", 65f, boxTop + 235f, paint)
                }
            }

            postInvalidateDelayed(33L)
        }
    }
}
