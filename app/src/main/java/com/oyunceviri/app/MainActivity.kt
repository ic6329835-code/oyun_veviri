package com.oyunceviri.app

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#121212"))
            setPadding(48, 48, 48, 48)
        }

        val baslik = TextView(this).apply {
            text = "PS5 Canlı Altyazı Sistemi v1.0"
            textSize = 24f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        val altyaziKutusu = TextView(this).apply {
            text = "Test Altyazısı: Press X to start the mission."
            textSize = 20f
            setTextColor(Color.YELLOW)
            setBackgroundColor(Color.parseColor("#CC000000"))
            setPadding(32, 24, 32, 24)
            gravity = Gravity.CENTER
        }

        val cevirButonu = Button(this).apply {
            text = "Çeviri Motorunu Test Et (İngilizce -> Türkçe)"
        }

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.ENGLISH)
            .setTargetLanguage(TranslateLanguage.TURKISH)
            .build()
        val translator = Translation.getClient(options)

        cevirButonu.setOnClickListener {
            altyaziKutusu.text = "Türkçe dil paketi indiriliyor / çevriliyor..."
            translator.downloadModelIfNeeded()
                .addOnSuccessListener {
                    translator.translate("Press X to start the mission.")
                        .addOnSuccessListener { cevrilenMetin ->
                            altyaziKutusu.text = cevrilenMetin
                        }
                }
                .addOnFailureListener {
                    altyaziKutusu.text = "Hata: İnternet bağlantısını kontrol edin."
                }
        }

        layout.addView(baslik)
        layout.addView(altyaziKutusu)
        layout.addView(cevirButonu)
        setContentView(layout)
    }
}
