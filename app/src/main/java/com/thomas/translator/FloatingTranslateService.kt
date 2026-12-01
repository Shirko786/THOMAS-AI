package com.thomas.translator

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.*
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private lateinit var inputBox: EditText
    private lateinit var outputBox: TextView
    private lateinit var statusText: TextView
    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val langCodes = arrayOf("ps", "en", "th")
    private val langLabels = arrayOf("پښتو (Pashto)", "English", "ไทย (Thai)")
    private val speechLocales = arrayOf("ps-AF", "en-US", "th-TH")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 101)
        }

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
            }
        }

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#071B16"))
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 50, 40, 60)
        }

        val title = TextView(this).apply {
            text = "THOMAS AI TRANSLATOR"
            textSize = 24f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        val subTitle = TextView(this).apply {
            text = "پښتو • English • ไทย"
            textSize = 14f
            setTextColor(Color.parseColor("#E7C46A"))
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 30)
        }

        val sourceSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, langLabels)
            setBackgroundColor(Color.parseColor("#12382B"))
        }

        val targetSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, langLabels)
            setSelection(1)
            setBackgroundColor(Color.parseColor("#12382B"))
        }

        inputBox = EditText(this).apply {
            hint = "دلته متن ولیکئ یا خبرې ثبت کړئ..."
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#0D2A21"))
            setPadding(30, 30, 30, 30)
            minLines = 3
        }

        outputBox = TextView(this).apply {
            text = "ژباړه به دلته ښکاره شي..."
            setTextColor(Color.parseColor("#20C486"))
            textSize = 18f
            setBackgroundColor(Color.parseColor("#0D2A21"))
            setPadding(30, 30, 30, 30)
            minLines = 3
        }

        statusText = TextView(this).apply {
            text = "چمتو دی"
            setTextColor(Color.parseColor("#A9C1B7"))
            setPadding(0, 15, 0, 15)
        }

        val micBtn = Button(this).apply {
            text = "🎙️ خبرې ثبت کړه (اتومات ژباړه)"
            setBackgroundColor(Color.parseColor("#20C486"))
            setTextColor(Color.BLACK)
            setOnClickListener {
                val fromIdx = sourceSpinner.selectedItemPosition
                val toIdx = targetSpinner.selectedItemPosition
                startVoiceInput(speechLocales[fromIdx], langCodes[fromIdx], langCodes[toIdx])
            }
        }

        val translateBtn = Button(this).apply {
            text = "ژباړه او غږ"
            setOnClickListener {
                val fromIdx = sourceSpinner.selectedItemPosition
                val toIdx = targetSpinner.selectedItemPosition
                translateText(inputBox.text.toString(), langCodes[fromIdx], langCodes[toIdx])
            }
        }

        val bubbleBtn = Button(this).apply {
            text = "🌐 ګرځېدونکی آیکون چالان کړه (د واټساپ ژباړه)"
            setBackgroundColor(Color.parseColor("#E7C46A"))
            setTextColor(Color.BLACK)
            setOnClickListener {
                val fromIdx = sourceSpinner.selectedItemPosition
                val toIdx = targetSpinner.selectedItemPosition
                FloatingTranslateService.sourceLang = langCodes[fromIdx]
                FloatingTranslateService.targetLang = langCodes[toIdx]

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                    startActivity(intent)
                    Toast.makeText(this@MainActivity, "لومړی پر نورو اپلیکیشنونو د ښکارېدو اجازه ورکړئ", Toast.LENGTH_LONG).show()
                } else {
                    startService(Intent(this@MainActivity, FloatingTranslateService::class.java))
                    Toast.makeText(this@MainActivity, "ګرځېدونکی آیکون چالان شو! په Accessibility کې THOMAS AI فعاله کړئ", Toast.LENGTH_LONG).show()
                }
            }
        }

        val accessBtn = Button(this).apply {
            text = "⚙️ د سکرین لوستلو اجازه (Accessibility)"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        layout.addView(title)
        layout.addView(subTitle)
        layout.addView(sourceSpinner)
        layout.addView(targetSpinner)
        layout.addView(inputBox)
        layout.addView(micBtn)
        layout.addView(translateBtn)
        layout.addView(statusText)
        layout.addView(outputBox)
        layout.addView(bubbleBtn)
        layout.addView(accessBtn)

        scroll.addView(layout)
        setContentView(scroll)
    }

    private fun startVoiceInput(locale: String, from: String, to: String) {
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale)
        }

        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { statusText.text = "غږ اورېدل کېږي... خبرې وکړئ" }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { statusText.text = "ژباړه روانه ده..." }
            override fun onError(error: Int) { statusText.text = "د غږ ستونزه؛ بیا هڅه وکړئ" }
            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    val spoken = matches[0]
                    inputBox.setText(spoken)
                    translateText(spoken, from, to)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        speechRecognizer?.startListening(intent)
    }

    private fun translateText(text: String, from: String, to: String) {
        if (text.isBlank()) return
        statusText.text = "ژباړه روانه ده..."
        thread {
            try {
                val pair = URLEncoder.encode("$from|$to", "UTF-8")
                val query = URLEncoder.encode(text, "UTF-8")
                val url = URL("https://translated.net")
                val conn = url.openConnection() as HttpURLConnection
                val response = conn.inputStream.bufferedReader().readText()
                val translated = JSONObject(response).getJSONObject("responseData").getString("translatedText")

                mainHandler.post {
                    outputBox.text = translated
                    statusText.text = "ژباړه بشپړه شوه"
                    tts?.language = Locale.forLanguageTag(to)
                    tts?.speak(translated, TextToSpeech.QUEUE_FLUSH, null, null)
                }
            } catch (e: Exception) {
                mainHandler.post { statusText.text = "د انټرنېټ ستونزه" }
            }
        }
