package com.ak74.floweysdestruction

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.MediaPlayer
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import android.util.DisplayMetrics
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import kotlin.random.Random

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var overlayView: OverlayChaosView? = null
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    private var mediaPlayer1: MediaPlayer? = null
    private var mediaPlayer2: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())

    private var glitchAtivado = false
    private var tempoInicioGlitch = 0L
    private var screenshotBitmap: Bitmap? = null

    private val sequenciaSecreta = listOf(
        KeyEvent.KEYCODE_VOLUME_DOWN,
        KeyEvent.KEYCODE_VOLUME_UP,
        KeyEvent.KEYCODE_VOLUME_DOWN,
        KeyEvent.KEYCODE_VOLUME_UP
    )
    private val historicoTeclas = mutableListOf<Int>()
    private var ultimoToqueTempo = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP_SERVICE") {
            encerrarServico()
            return START_NOT_STICKY
        }

        criarNotificacaoForeground()

        val resultCode = intent?.getIntExtra("RESULT_CODE", Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra("DATA", Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra("DATA")
        }

        if (resultCode == Activity.RESULT_OK && data != null) {
            val mpManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            mediaProjection = mpManager.getMediaProjection(resultCode, data)

            handler.postDelayed({
                capturarTelaInicialEIniciar()
            }, 800L)
        } else {
            stopSelf()
        }

        return START_NOT_STICKY
    }

    private fun criarNotificacaoForeground() {
        val channelId = "flower_destroy_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Flower-Destroy Active",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        val stopIntent = Intent(this, OverlayService::class.java).apply { action = "STOP_SERVICE" }
        val stopPendingIntent = PendingIntent.getService(
            this, 0, stopIntent, PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Flower-Destroy em execução")
            .setContentText("Aperte Vol- e Vol+ 2x ou toque em Parar")
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Parar", stopPendingIntent)
            .build()

        startForeground(101, notification)
    }

    private fun capturarTelaInicialEIniciar() {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getRealMetrics(metrics)
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val density = metrics.densityDpi

        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        virtualDisplay = mediaProjection?.createVirtualDisplay(
            "ScreenCapture",
            width, height, density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface, null, null
        )

        handler.postDelayed({
            val image = imageReader?.acquireLatestImage()
            if (image != null) {
                val planes = image.planes
                val buffer = planes[0].buffer
                val pixelStride = planes[0].pixelStride
                val rowStride = planes[0].rowStride
                val rowPadding = rowStride - pixelStride * width

                val bmpTemp = Bitmap.createBitmap(
                    width + rowPadding / pixelStride, height, Bitmap.Config.ARGB_8888
                )
                bmpTemp.copyPixelsFromBuffer(buffer)
                screenshotBitmap = Bitmap.createBitmap(bmpTemp, 0, 0, width, height)
                bmpTemp.recycle()
                image.close()
            } else {
                screenshotBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                    eraseColor(Color.BLACK)
                }
            }

            virtualDisplay?.release()
            imageReader?.close()
            mediaProjection?.stop()

            abrirCamadaFlutuante(width, height)
        }, 400L)
    }

    private fun abrirCamadaFlutuante(width: Int, height: Int) {
        overlayView = OverlayChaosView(this, screenshotBitmap!!)

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            width,
            height,
            layoutType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_FULLSCREEN or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        )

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

        handler.postDelayed({
            glitchAtivado = true
            tempoInicioGlitch = System.currentTimeMillis()
        }, 24_000L)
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
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        super.onDestroy()
        encerrarServico()
    }

    inner class OverlayChaosView(context: Context, private val bmpFundo: Bitmap) : View(context) {
        private val canvasMutavel = Canvas(bmpFundo)
        private val paint = Paint()

        private val fraseCompleta = "Seu dispositivo foi infectado com Flowey's Destruction!!\n\nEm menos de 24 segundos, seu sistema será destruído!!!"
        private var indiceLetra = 0
        private var ultimoCharTempo = 0L

        private var ultimoPiscarTempo = 0L
        private var inverterAgora = false
        private val popupsErro = mutableListOf<RectF>()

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

            if (!glitchAtivado) {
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

            } else {
                if (agora - tempoInicioGlitch >= 180_000L) {
                    encerrarServico()
                    return
                }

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

            postInvalidateDelayed(33L)
        }
    }
}
