package com.oyunceviri.app

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import android.view.*
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.google.mlkit.nl.translate.*
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

class OverlayCeviriService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var altyaziView: TextView
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    private val handler = Handler(Looper.getMainLooper())
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private lateinit var translator: Translator

    private var sonOkunanMetin = ""
    private var islemSuruyor = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        bildirimOlustur()

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.ENGLISH)
            .setTargetLanguage(TranslateLanguage.TURKISH)
            .build()
        translator = Translation.getClient(options)
        translator.downloadModelIfNeeded()

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        altyaziView = TextView(this).apply {
            text = "PS5 Altyazı Bekleniyor... (Sürükleyerek taşıyabilirsiniz)"
            textSize = 20f
            setTextColor(Color.parseColor("#FFD700"))
            setBackgroundColor(Color.parseColor("#B3000000"))
            setPadding(36, 20, 36, 20)
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = 60
        }

        var ilkX = 0; var ilkY = 0; var ilkDokunusX = 0f; var ilkDokunusY = 0f

        altyaziView.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    ilkX = params.x; ilkY = params.y
                    ilkDokunusX = event.rawX; ilkDokunusY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = ilkX + (event.rawX - ilkDokunusX).toInt()
                    params.y = ilkY - (event.rawY - ilkDokunusY).toInt()
                    windowManager.updateViewLayout(altyaziView, params)
                    true
                }
                else -> false
            }
        }

        windowManager.addView(altyaziView, params)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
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
            ekranYakalamayiBaslat()
        }
        return START_NOT_STICKY
    }

    private fun ekranYakalamayiBaslat() {
        val metrics = resources.displayMetrics
        val genislik = metrics.widthPixels
        val yukseklik = metrics.heightPixels
        val yogunluk = metrics.densityDpi

        imageReader = ImageReader.newInstance(genislik, yukseklik, PixelFormat.RGBA_8888, 2)
        virtualDisplay = mediaProjection?.createVirtualDisplay(
            "PS5CeviriEkrani",
            genislik, yukseklik, yogunluk,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface, null, null
        )

        handler.postDelayed(object : Runnable {
            override fun run() {
                ekraniTara()
                handler.postDelayed(this, 600)
            }
        }, 1000)
    }

    private fun ekraniTara() {
        if (islemSuruyor) return
        val image = imageReader?.acquireLatestImage() ?: return
        islemSuruyor = true

        try {
            val planes = image.planes
            val buffer = planes[0].buffer
            val pixelStride = planes[0].pixelStride
            val rowStride = planes[0].rowStride
            val rowPadding = rowStride - pixelStride * image.width

            val tamBitmap = Bitmap.createBitmap(
                image.width + rowPadding / pixelStride,
                image.height,
                Bitmap.Config.ARGB_8888
            )
            tamBitmap.copyPixelsFromBuffer(buffer)
            image.close()

            val baslangicY = (tamBitmap.height * 0.72).toInt()
            val kirpilmisYukseklik = (tamBitmap.height * 0.22).toInt()
            val altyaziBolgesi = Bitmap.createBitmap(
                tamBitmap,
                (tamBitmap.width * 0.15).toInt(),
                baslangicY,
                (tamBitmap.width * 0.70).toInt(),
                kirpilmisYukseklik
            )
            tamBitmap.recycle()

            val inputImage = InputImage.fromBitmap(altyaziBolgesi, 0)
            recognizer.process(inputImage)
                .addOnSuccessListener { visionText ->
                    val okunan = visionText.text.replace("\n", " ").trim()
                    if (okunan.length > 3 && okunan != sonOkunanMetin) {
                        sonOkunanMetin = okunan
                        translator.translate(okunan)
                            .addOnSuccessListener { ceviri ->
                                altyaziView.text = ceviri
                            }
                    }
                    altyaziBolgesi.recycle()
                    islemSuruyor = false
                }
                .addOnFailureListener {
                    altyaziBolgesi.recycle()
                    islemSuruyor = false
                }
        } catch (e: Exception) {
            image.close()
            islemSuruyor = false
        }
    }

    private fun bildirimOlustur() {
        val kanalId = "ps5_ceviri_kanal"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val kanal = NotificationChannel(kanalId, "PS5 Canlı Çeviri", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(kanal)
        }
        val bildirim = NotificationCompat.Builder(this, kanalId)
            .setContentTitle("PS5 Canlı Çeviri Aktif")
            .setContentText("PS Remote Play ekranındaki altyazılar çevriliyor...")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
        startForeground(1, bildirim)
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        virtualDisplay?.release()
        mediaProjection?.stop()
        if (::altyaziView.isInitialized) windowManager.removeView(altyaziView)
    }
}
