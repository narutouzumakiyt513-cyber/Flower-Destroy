package com.ak74.floweysdestruction

import android.app.AlertDialog
import android.content.Context
import android.graphics.*
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import kotlin.random.Random

class MainActivity : AppCompatActivity() {

    private var mediaPlayer1: MediaPlayer? = null
    private var mediaPlayer2: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())

    private var glitchAtivado = false
    private var tempoInicioGlitch: Long = 0L

    private val sequenciaSecreta = listOf(
        KeyEvent.KEYCODE_VOLUME_DOWN,
        KeyEvent.KEYCODE_VOLUME_UP,
        KeyEvent.KEYCODE_VOLUME_DOWN,
        KeyEvent.KEYCODE_VOLUME_UP
    )
    private val historicoTeclas = mutableListOf<Int>()
    private var ultimoToqueTempo = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        ativarTelaCheia()

        AlertDialog.Builder(this)
            .setTitle("Aviso!!")
            .setMessage("Você possui epilepsia?")
            .setCancelable(false)
            .setPositiveButton("Sim") { _, _ ->
                AlertDialog.Builder(this)
                    .setTitle("Aviso!!")
                    .setMessage("Código do Chao's Destruction foi cancelado")
                    .setPositiveButton("OK") { _, _ -> finish() }
                    .show()
            }
            .setNegativeButton("Não") { _, _ ->
                iniciarSimulador()
            }
            .show()
    }

    private fun ativarTelaCheia() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_FULLSCREEN
            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        )
    }

    private fun iniciarSimulador() {
        val chaosView = ChaosView(this)
        setContentView(chaosView)

        try {
            mediaPlayer1 = MediaPlayer.create(this, R.raw.audio_loop)?.apply {
                isLooping = true
                start()
            }
            mediaPlayer2 = MediaPlayer.create(this, R.raw.audio_loop2)?.apply {
                isLooping = true
                start()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        handler.postDelayed({
            glitchAtivado = true
            tempoInicioGlitch = System.currentTimeMillis()
        }, 24_000L)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            val agora = System.currentTimeMillis()
            if (agora - ultimoToqueTempo > 2000L) {
                historicoTeclas.clear()
            }
            ultimoToqueTempo = agora
            historicoTeclas.add(keyCode)

            if (historicoTeclas.size > sequenciaSecreta.size) {
                historicoTeclas.removeAt(0)
            }

            if (historicoTeclas == sequenciaSecreta) {
                encerrarTudoComSeguranca()
                return true
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun encerrarTudoComSeguranca() {
        handler.removeCallbacksAndMessages(null)
        try {
            mediaPlayer1?.stop()
            mediaPlayer1?.release()
            mediaPlayer2?.stop()
            mediaPlayer2?.release()
        } catch (_: Exception) {
        }
        mediaPlayer1 = null
        mediaPlayer2 = null
        finishAffinity()
    }

    override fun onDestroy() {
        super.onDestroy()
        encerrarTudoComSeguranca()
    }

    inner class ChaosView(context: Context) : View(context) {
        private var bitmapTela: Bitmap? = null
        private var canvasMutavel: Canvas? = null
        private val paint = Paint()

        private val fraseCompleta = "Seu dispositivo foi infectado com Flowey's Destruction!!\n\nEm menos de 24 segundos, seu sistema será destruído!!!"
        private var indiceLetra = 0
        private var ultimoCharTempo = 0L

        private var ultimoPiscarTempo = 0L
        private var inverterAgora = false
        private val popupsErro = mutableListOf<RectF>()

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w > 0 && h > 0) {
                bitmapTela = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                canvasMutavel = Canvas(bitmapTela!!).apply {
                    drawColor(Color.rgb(18, 18, 24))
                    paint.color = Color.rgb(40, 120, 200)
                    for (gx in 80 until w - 80 step 220) {
                        for (gy in 120 until h - 120 step 260) {
                            drawRoundRect(
                                gx.toFloat(),
                                gy.toFloat(),
                                (gx + 130).toFloat(),
                                (gy + 130).toFloat(),
                                25f,
                                25f,
                                paint
                            )
                        }
                    }
                }
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val bmp = bitmapTela ?: return
            val cMutavel = canvasMutavel ?: return
            val agora = System.currentTimeMillis()

            if (!glitchAtivado) {
                canvas.drawBitmap(bmp, 0f, 0f, null)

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
                    encerrarTudoComSeguranca()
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

                    val bloco = Bitmap.createBitmap(bmp, colX, linY, largBloco, altBloco)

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

                    cMutavel.drawBitmap(bloco, (colX + deslX).toFloat(), (linY + deslY).toFloat(), paint)
                    bloco.recycle()
                }

                paint.colorFilter = null
                canvas.drawBitmap(bmp, 0f, 0f, null)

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
