package com.thomas.translator

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.*
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {
    private lateinit var input: EditText
    private lateinit var output: TextView
    private lateinit var status: TextView
    private lateinit var from: Spinner
    private lateinit var to: Spinner
    private var tts: TextToSpeech? = null
    private var recognizer: SpeechRecognizer? = null
    private var autoListening = false
    private var selectedLocale = 0
    private var sourceCode = "ps"
    private var targetCode = "en"
    private val handler = Handler(Looper.getMainLooper())
    private val codes = arrayOf("ps", "en", "th")
    private val labels = arrayOf("پښتو", "English", "ไทย")
    private val locales = arrayOf("ps-AF", "en-US", "th-TH")

    private val restartListening = object : Runnable {
        override fun run() {
            if (autoListening) listenOnce()
        }
    }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 4)
        }
        tts = TextToSpeech(this) { result ->
            if (result == TextToSpeech.SUCCESS) tts?.language = Locale.US
        }

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 24, 22, 28)
            setBackgroundColor(Color.rgb(7, 27, 22))
        }
        fun label(value: String, size: Float = 16f) = TextView(this).apply {
            text = value
            textSize = size
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(4, 8, 4, 8)
        }

        val logo = ImageView(this).apply {
            setImageResource(R.drawable.thomas_launcher)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        page.addView(logo, LinearLayout.LayoutParams(88, 88).apply { gravity = Gravity.CENTER })
        page.addView(label("THOMAS AI", 25f))
        page.addView(label("پښتو  •  English  •  ไทย", 15f))

        from = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, labels)
        }
        to = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, labels)
            setSelection(1)
        }
        page.addView(label("ژباړه له"))
        page.addView(from)
        page.addView(label("ژباړه ته"))
        page.addView(to)

        input = EditText(this).apply {
            hint = "متن ولیکئ یا غږ ثبت کړئ"
            minLines = 3
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            setPadding(12, 12, 12, 12)
        }
        output = label("ژباړه دلته ښکاري")
        status = label("چمتو دی", 14f)
        page.addView(input)

        val mic = Button(this).apply {
            text = "🎙 اتومات غږیزه ژباړه پیل کړه"
            setOnClickListener {
                if (!hasMicPermission()) {
                    ActivityCompat.requestPermissions(this@MainActivity, arrayOf(Manifest.permission.RECORD_AUDIO), 4)
                } else if (!SpeechRecognizer.isRecognitionAvailable(this@MainActivity)) {
                    status.text = "په موبایل کې د غږ پېژندنې خدمت نشته"
                } else {
                    if (autoListening) {
                        stopAutoListening()
                        text = "🎙 اتومات غږیزه ژباړه پیل کړه"
                    } else {
                        val fromIndex = from.selectedItemPosition
                        sourceCode = codes[fromIndex]
                        targetCode = codes[to.selectedItemPosition]
                        selectedLocale = fromIndex
                        autoListening = true
                        text = "⏹ اتومات ژباړه بنده کړه"
                        status.text = "غږ ته غوږ یم؛ خبرې وکړئ..."
                        listenOnce()
                    }
                }
            }
        }
        val go = Button(this).apply {
            text = "متن وژباړه او په غږ یې واوره"
            setOnClickListener {
                sourceCode = codes[from.selectedItemPosition]
                targetCode = codes[to.selectedItemPosition]
                translate(input.text.toString(), sourceCode, targetCode)
            }
        }
        val bubble = Button(this).apply {
            text = "پر سکرین ګرځېدونکې تڼۍ فعاله کړه"
            setOnClickListener {
                FloatingTranslateService.from = codes[from.selectedItemPosition]
                FloatingTranslateService.to = codes[to.selectedItemPosition]
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                } else {
                    startService(Intent(this@MainActivity, FloatingTranslateService::class.java))
                    status.text = "ګرځېدونکې تڼۍ فعاله شوه؛ اوس بل اپ ته لاړ شئ"
                }
            }
        }
        val access = Button(this).apply {
            text = "د سکرین لوستلو اجازه فعاله کړه"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        page.addView(mic)
        page.addView(go)
        page.addView(status)
        page.addView(output)
        page.addView(bubble)
        page.addView(access)
        setContentView(ScrollView(this).apply { addView(page) })
    }

    private fun hasMicPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun listenOnce() {
        if (!autoListening || isFinishing) return
        if (recognizer == null) recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { status.text = "غږ اورم... خبرې وکړئ" }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { status.text = "ستاسو خبرې ثبت شوې؛ ژباړه روانه ده..." }
            override fun onError(error: Int) {
                if (autoListening) {
                    status.text = "غږ ونه پېژندل شو؛ بیا غوږ نیسم..."
                    handler.removeCallbacks(restartListening)
                    handler.postDelayed(restartListening, 900)
                }
            }
            override fun onResults(results: Bundle?) {
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!spoken.isNullOrBlank()) {
                    input.setText(spoken)
                    translate(spoken, sourceCode, targetCode)
                }
                if (autoListening) {
                    handler.removeCallbacks(restartListening)
                    handler.postDelayed(restartListening, 700)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, locales[selectedLocale])
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        try {
            recognizer?.startListening(intent)
        } catch (_: Exception) {
            if (autoListening) handler.postDelayed(restartListening, 1000)
        }
    }

    private fun stopAutoListening() {
        autoListening = false
        handler.removeCallbacks(restartListening)
        recognizer?.cancel()
        status.text = "اتومات غږیزه ژباړه بنده شوه"
    }

    private fun translate(text: String, fromCode: String, toCode: String) {
        if (text.isBlank()) return
        status.text = "ژباړه روانه ده..."
        thread {
            try {
                val translated = Translator.translate(text, fromCode, toCode)
                runOnUiThread {
                    output.text = translated
                    status.text = "ژباړه بشپړه شوه"
                    val language = when (toCode) {
                        "ps" -> Locale.forLanguageTag("ps-AF")
                        "th" -> Locale.forLanguageTag("th-TH")
                        else -> Locale.US
                    }
                    val available = tts?.setLanguage(language)
                    if (available != TextToSpeech.LANG_MISSING_DATA && available != TextToSpeech.LANG_NOT_SUPPORTED) {
                        tts?.speak(translated, TextToSpeech.QUEUE_FLUSH, null, "thomas-tts")
                    } else {
                        status.text = "ژباړه وشوه؛ د دې ژبې غږیز لوستل په موبایل کې نه شته"
                    }
                }
            } catch (_: Exception) {
                runOnUiThread { status.text = "ژباړه ناکامه شوه؛ انټرنېټ وګورئ" }
            }
        }
    }

    override fun onDestroy() {
        stopAutoListening()
        recognizer?.destroy()
        tts?.shutdown()
        super.onDestroy()
    }
}
