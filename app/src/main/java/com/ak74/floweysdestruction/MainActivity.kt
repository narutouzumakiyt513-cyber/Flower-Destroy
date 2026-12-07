package com.ak74.floweysdestruction

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private var aguardandoPermissao = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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
                verificarEIniciarOverlay()
            }
            .show()
    }

    private fun verificarEIniciarOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            aguardandoPermissao = true
            AlertDialog.Builder(this)
                .setTitle("Permissão Necessária")
                .setMessage("Ative 'Sobrepor a outros apps' para o Flower-Destroy e volte.")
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
            iniciarServicoDireto()
        }
    }

    override fun onResume() {
        super.onResume()
        if (aguardandoPermissao && Settings.canDrawOverlays(this)) {
            aguardandoPermissao = false
            iniciarServicoDireto()
        }
    }

    private fun iniciarServicoDireto() {
        val serviceIntent = Intent(this, OverlayService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
        moveTaskToBack(true)
        finish()
    }
}
