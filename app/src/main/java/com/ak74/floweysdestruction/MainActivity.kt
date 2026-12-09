package com.ak74.floweysdestruction

import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private var aguardandoOverlay = false

    private val permissoesLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        verificarOverlayEIniciar()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        AlertDialog.Builder(this)
            .setTitle("Aviso!!")
            .setMessage("Você possui epilepsia?")
            .setCancelable(false)
            .setPositiveButton("Sim") { _, _ ->
                AlertDialog.Builder(this)
                    .setTitle("Aviso!!")
                    .setMessage("Execução do Software Killer cancelada.")
                    .setPositiveButton("OK") { _, _ -> finish() }
                    .show()
            }
            .setNegativeButton("Não") { _, _ ->
                pedirPermissoesNecessarias()
            }
            .show()
    }

    private fun pedirPermissoesNecessarias() {
        val listaPermissoes = mutableListOf(Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            listaPermissoes.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val faltando = listaPermissoes.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (faltando.isNotEmpty()) {
            permissoesLauncher.launch(faltando.toTypedArray())
        } else {
            verificarOverlayEIniciar()
        }
    }

    private fun verificarOverlayEIniciar() {
        if (!Settings.canDrawOverlays(this)) {
            aguardandoOverlay = true
            AlertDialog.Builder(this)
                .setTitle("Permissão Necessária")
                .setMessage("Ative 'Sobrepor a outros apps' para o Software Killer e volte.")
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
        if (aguardandoOverlay && Settings.canDrawOverlays(this)) {
            aguardandoOverlay = false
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
