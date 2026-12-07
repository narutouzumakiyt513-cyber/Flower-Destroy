package com.ak74.floweysdestruction

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var projectionManager: MediaProjectionManager

    private val screenCaptureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val serviceIntent = Intent(this, OverlayService::class.java).apply {
                putExtra("RESULT_CODE", result.resultCode)
                putExtra("DATA", result.data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
            moveTaskToBack(true)
            finish()
        } else {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager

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
                verificarPermissoesEIniciar()
            }
            .show()
    }

    private fun verificarPermissoesEIniciar() {
        if (!Settings.canDrawOverlays(this)) {
            AlertDialog.Builder(this)
                .setTitle("Permissão Necessária")
                .setMessage("Ative 'Sobrepor a outros apps' para o Flower-Destroy e volte ao aplicativo.")
                .setCancelable(false)
                .setPositiveButton("Abrir Configurações") { _, _ ->
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                }
                .show()
        } else {
            screenCaptureLauncher.launch(projectionManager.createScreenCaptureIntent())
        }
    }

    override fun onResume() {
        super.onResume()
        if (Settings.canDrawOverlays(this) && intent.getBooleanExtra("AGUARDANDO_OVERLAY", false)) {
            intent.removeExtra("AGUARDANDO_OVERLAY")
            screenCaptureLauncher.launch(projectionManager.createScreenCaptureIntent())
        }
    }
}
