package com.oyunceviri.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions

class MainActivity : AppCompatActivity() {

    private lateinit var mpManager: MediaProjectionManager

    private val ekranYakalamaIzni = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val servisIntent = Intent(this, OverlayCeviriService::class.java).apply {
                putExtra("RESULT_CODE", result.resultCode)
                putExtra("DATA", result.data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(servisIntent)
            } else {
                startService(servisIntent)
            }
            Toast.makeText(this, "Canlı Çeviri Başladı! Şimdi PS Remote Play açın.", Toast.LENGTH_LONG).show()
            moveTaskToBack(true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mpManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.ENGLISH)
            .setTargetLanguage(TranslateLanguage.TURKISH)
            .build()
        Translation.getClient(options).downloadModelIfNeeded()

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#121212"))
            setPadding(48, 48, 48, 48)
        }

        val baslik = TextView(this).apply {
            text = "PS5 Canlı Altyazı Sistemi v2.0"
            textSize = 26f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        val izinButonu = Button(this).apply {
            text = "1. Üstte Gösterme İzni Ver"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                    startActivity(intent)
                } else {
                    Toast.makeText(this@MainActivity, "İzin zaten verilmiş!", Toast.LENGTH_SHORT).show()
                }
            }
        }

        val baslatButonu = Button(this).apply {
            text = "2. Canlı Çeviriyi Başlat (PS5)"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    Toast.makeText(this@MainActivity, "Önce 1. butondan izin verin!", Toast.LENGTH_SHORT).show()
                } else {
                    ekranYakalamaIzni.launch(mpManager.createScreenCaptureIntent())
                }
            }
        }

        val durdurButonu = Button(this).apply {
            text = "Çeviriyi Durdur"
            setOnClickListener {
                stopService(Intent(this@MainActivity, OverlayCeviriService::class.java))
                Toast.makeText(this@MainActivity, "Canlı çeviri kapatıldı.", Toast.LENGTH_SHORT).show()
            }
        }

        layout.addView(baslik)
        layout.addView(izinButonu)
        layout.addView(baslatButonu)
        layout.addView(durdurButonu)
        setContentView(layout)
    }
}
