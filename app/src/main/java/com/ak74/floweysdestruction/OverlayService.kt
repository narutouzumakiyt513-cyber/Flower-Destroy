package com.ak74.floweysdestruction

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.media.MediaPlayer
import android.os.*
import android.util.DisplayMetrics
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import kotlin.random.Random

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var notificationManager: NotificationManager
    private var overlayView: OverlayChaosView? = null

    private var mediaPlayer1: MediaPlayer? = null
    private var mediaPlayer2: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())

    private var etapaAtual = 0
    private var tempoInicioGlitch = 0L

    private val sequenciaSecreta = listOf(
        KeyEvent.KEYCODE_VOLUME_DOWN,
        KeyEvent.KEYCODE_VOLUME_UP,
        KeyEvent.KEYCODE_VOLUME_DOWN,
        KeyEvent.KEYCODE_VOLUME_UP
    )
    private val historicoTeclas = mutableListOf<Int>()
    private var ultimoToqueTempo = 0L

    private val channelAlertasId = "flower_destroy_alerts"
    private val channelServiceId = "flower_destroy_service"

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP_SERVICE") {
            encerrarServico()
            return START_NOT_STICKY
        }

        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        criarCanaisNotificacao()
        iniciarNotificacaoForeground()
        abrirCamadaFlutuante()
        agendarEventosPlanoT()

        return START_NOT_STICKY
    }

    private fun criarCanaisNotificacao() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canalServico = NotificationChannel(
                channelServiceId,
                "Serviço em Segundo Plano",
                NotificationManager.IMPORTANCE_MIN
            )
            val canalAlertas = NotificationChannel(
                channelAlertasId,
                "Alertas Críticos do Sistema",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                enableVibration(true)
                description = "Notificações simuladas de sistema"
            }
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
            .setContentTitle("Flower-Destroy ativo")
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

    private fun agendarEventosPlanoT() {
        handler.postDelayed({
            etapaAtual = 1
            tempoInicioGlitch = System.currentTimeMillis()
        }, 24_000L)

        handler.postDelayed({
            enviarNotificacaoAlerta(
                201,
                "⚠ Erro Crítico. Seu aparelho tem apenas 57% de Memória RAM e 50% dos seus arquivos foram corrompidos."
            )
        }, 40_000L)

        handler.postDelayed({
            enviarNotificacaoAlerta(
                202,
                "⚠ Erro Crítico. Seu aparelho tem apenas 75% de Memória RAM e 75% dos seus arquivos foram corrompidos."
            )
        }, 60_000L)

        handler.postDelayed({
            enviarNotificacaoAlerta(
                203,
                "⚠ Erro Crítico. Seu aparelho tem apenas 100% de Memória RAM e Todos os seus arquivos foram corrompidos. Reiniciando o sistema..."
            )
        }, 80_000L)

        handler.postDelayed({
            notificationManager.cancelAll()
            etapaAtual = 2
            ocultarBarrasSistemaTotalmente()
        }, 83_000L)

        handler.postDelayed({
            etapaAtual = 3
        }, 88_000L)
    }

    private fun ocultarBarrasSistemaTotalmente() {
        val view = overlayView ?: return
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

    private fun abrirCamadaFlutuante() {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getRealMetrics(metrics)
        val width = metrics.widthPixels
        val height = metrics.heightPixels

        overlayView = OverlayChaosView(this, width, height)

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

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        overlayView?.isFocusableInTouchMode = true
        overlayView?.requestFocus()
        windowManager.addView(overlayView, params)

        try {
            mediaPlayer1 = MediaPlayer.create(this, R.raw.audio_loop)?.apply {
                isLooping = true
                start()
            }
            mediaPlayer2 = MediaPlayer.create(this, R.raw.audio_loop2)?.apply {
                isLooping = true
                start()
            }
        } catch (_: Exception) {
        }
    }

    private fun encerrarServico() {
        handler.removeCallbacksAndMessages(null)
        try {
            mediaPlayer1?.stop()
            mediaPlayer1?.release()
            mediaPlayer2?.stop()
            mediaPlayer2?.release()
        } catch (_: Exception) {
        }
        if (overlayView != null) {
            try {
                windowManager.removeView(overlayView)
            } catch (_: Exception) {
            }
            overlayView = null
        }
        notificationManager.cancelAll()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        super.onDestroy()
        encerrarServico()
    }

    inner class OverlayChaosView(context: Context, private val w: Int, private val h: Int) : View(context) {
        private val bmpFundo = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        private val canvasMutavel = Canvas(bmpFundo)
        private val paint = Paint()

        private val bmpDesligando: Bitmap? = carregarImagemDrawable("tela_desligando")
        private val bmpTux: Bitmap? = carregarImagemDrawable("tela_tux")

        private val fraseCompleta = "Seu dispositivo foi infectado com Flowey's Destruction!!\n\nEm menos de 24 segundos, seu sistema será destruído!!!"
        private var indiceLetra = 0
        private var ultimoCharTempo = 0L

        private var ultimoPiscarTempo = 0L
        private var inverterAgora = false
        private val popupsErro = mutableListOf<RectF>()

        init {
            canvasMutavel.drawColor(Color.argb(180, 15, 15, 22))
            paint.color = Color.rgb(40, 130, 220)
            for (gx in 70 until w - 70 step 210) {
                for (gy in 120 until h - 120 step 250) {
                    canvasMutavel.drawRoundRect(
                        gx.toFloat(), gy.toFloat(),
                        (gx + 120).toFloat(), (gy + 120).toFloat(),
                        24f, 24f, paint
                    )
                }
            }
        }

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

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val agora = System.currentTimeMillis()

            when (etapaAtual) {
                0 -> {
                    if (indiceLetra < fraseCompleta.length && agora - ultimoCharTempo >= 70L) {
                        indiceLetra++
                        ultimoCharTempo = agora
                    }

                    val larguraNp = width * 0.85f
                    val alturaNp = height * 0.32f
                    val left = (width - larguraNp) / 2f
                    val top = (height - alturaNp) / 2f

                    paint.color = Color.WHITE
                    canvas.drawRect(left, top, left + larguraNp, top + alturaNp, paint)
                    paint.color = Color.LTGRAY
                    canvas.drawRect(left, top, left + larguraNp, top + 60f, paint)

                    paint.color = Color.BLACK
                    paint.textSize = 34f
                    canvas.drawText("Sem título - Bloco de Notas", left + 20f, top + 42f, paint)

                    val textoVisivel = fraseCompleta.substring(0, indiceLetra) +
                        if (indiceLetra < fraseCompleta.length) "|" else ""
                    var linhaY = top + 120f
                    for (linha in textoVisivel.split("\n")) {
                        canvas.drawText(linha, left + 25f, linhaY, paint)
                        linhaY += 48f
                    }
                }

                1 -> {
                    if (agora - ultimoPiscarTempo >= 1000L) {
                        ultimoPiscarTempo = agora
                        inverterAgora = !inverterAgora
                    }

                    for (i in 0 until 25) {
                        val colX = Random.nextInt(0, maxOf(1, width - 120))
                        val linY = Random.nextInt(0, maxOf(1, height - 200))
                        val largBloco = Random.nextInt(50, 120)
                        val altBloco = Random.nextInt(80, 200)
                        val deslX = Random.nextInt(-15, 16)
                        val deslY = Random.nextInt(10, 31)

                        val bloco = Bitmap.createBitmap(bmpFundo, colX, linY, largBloco, altBloco)

                        if (inverterAgora) {
                            val matrizInversao = ColorMatrix(
                                floatArrayOf(
                                    -1f, 0f, 0f, 0f, 255f,
                                    0f, -1f, 0f, 0f, 255f,
                                    0f, 0f, -1f, 0f, 255f,
                                    0f, 0f, 0f, 1f, 0f
                                )
                            )
                            paint.colorFilter = ColorMatrixColorFilter(matrizInversao)
                        } else {
                            paint.colorFilter = null
                        }

                        canvasMutavel.drawBitmap(bloco, (colX + deslX).toFloat(), (linY + deslY).toFloat(), paint)
                        bloco.recycle()
                    }

                    paint.colorFilter = null
                    canvas.drawBitmap(bmpFundo, 0f, 0f, null)

                    if (popupsErro.size < 100 && Random.nextFloat() < 0.35f) {
                        val wErr = 620f
                        val hErr = 210f
                        val ex = Random.nextFloat() * maxOf(1f, width - wErr)
                        val ey = Random.nextFloat() * maxOf(1f, height - hErr)
                        popupsErro.add(RectF(ex, ey, ex + wErr, ey + hErr))
                    }

                    for (rect in popupsErro.takeLast(30)) {
                        paint.color = Color.rgb(240, 240, 240)
                        canvas.drawRect(rect, paint)
                        paint.color = Color.rgb(0, 80, 180)
                        canvas.drawRect(rect.left, rect.top, rect.right, rect.top + 50f, paint)

                        paint.color = Color.WHITE
                        paint.textSize = 28f
                        canvas.drawText("Aviso do Sistema", rect.left + 15f, rect.top + 35f, paint)

                        paint.color = Color.RED
                        paint.textSize = 36f
                        canvas.drawText("X", rect.left + 20f, rect.top + 125f, paint)

                        paint.color = Color.BLACK
                        paint.textSize = 26f
                        canvas.drawText("PeGaDinHa CrIaDa PeLo Ak74", rect.left + 85f, rect.top + 110f, paint)
                        canvas.drawText("KKKkKKkKjjjjjJJ   [ OK ]", rect.left + 85f, rect.top + 150f, paint)
                    }
                }

                2 -> {
                    paint.colorFilter = null
                    if (bmpDesligando != null) {
                        canvas.drawBitmap(bmpDesligando, 0f, 0f, null)
                    } else {
                        canvas.drawColor(Color.BLACK)
                        paint.color = Color.WHITE
                        paint.textSize = 42f
                        canvas.drawText("Desligando...", width * 0.32f, height * 0.5f, paint)
                    }
                }

                3 -> {
                    paint.colorFilter = null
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
