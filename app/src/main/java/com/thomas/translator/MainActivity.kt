package com.thomas.translator
import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.*
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlin.concurrent.thread
import java.util.Locale
class MainActivity:AppCompatActivity(){
 private lateinit var input:EditText;private lateinit var output:TextView;private lateinit var status:TextView
 private var tts:TextToSpeech?=null;private var recognizer:SpeechRecognizer?=null
 private val codes=arrayOf("ps","en","th");private val labels=arrayOf("پښتو","English","ไทย");private val locales=arrayOf("ps-AF","en-US","th-TH")
 override fun onCreate(saved:Bundle?){super.onCreate(saved)
  if(ContextCompat.checkSelfPermission(this,Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)ActivityCompat.requestPermissions(this,arrayOf(Manifest.permission.RECORD_AUDIO),4)
  tts=TextToSpeech(this){if(it==TextToSpeech.SUCCESS)tts?.language=Locale.US}
  val page=LinearLayout(this).apply{orientation=1;setPadding(24,32,24,32);setBackgroundColor(Color.rgb(7,27,22))}
  fun label(s:String,size:Float=16f)=TextView(this).apply{text=s;textSize=size;setTextColor(Color.WHITE);gravity=Gravity.CENTER;setPadding(4,12,4,12)}
  page.addView(label("THOMAS AI TRANSLATOR",24f));page.addView(label("پښتو • English • ไทย",15f))
  val from=Spinner(this).apply{adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,labels)}
  val to=Spinner(this).apply{adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,labels);setSelection(1)}
  page.addView(from);page.addView(label("ژباړه له"));page.addView(to);page.addView(label("ژباړه ته"))
  input=EditText(this).apply{hint="متن ولیکئ یا غږ ثبت کړئ";minLines=3;setTextColor(Color.WHITE);setHintTextColor(Color.LTGRAY);setPadding(12,12,12,12)}
  output=label("ژباړه دلته ښکاري");status=label("چمتو دی",14f)
  page.addView(input)
  val mic=Button(this).apply{text="🎙 غږ ثبت او وژباړه";setOnClickListener{val i=from.selectedItemPosition;startVoice(i,codes[i],codes[to.selectedItemPosition])}}
  val go=Button(this).apply{text="ژباړه او غږ";setOnClickListener{translate(input.text.toString(),codes[from.selectedItemPosition],codes[to.selectedItemPosition])}}
  val bubble=Button(this).apply{text="ګرځېدونکی آیکون فعال کړه";setOnClickListener{FloatingTranslateService.from=codes[from.selectedItemPosition];FloatingTranslateService.to=codes[to.selectedItemPosition];if(!Settings.canDrawOverlays(this@MainActivity)){startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName")))}else startService(Intent(this@MainActivity,FloatingTranslateService::class.java))}}
  val access=Button(this).apply{text="د سکرین لوستلو اجازه";setOnClickListener{startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))}}
  page.addView(mic);page.addView(go);page.addView(status);page.addView(output);page.addView(bubble);page.addView(access)
  setContentView(ScrollView(this).apply{addView(page)})
 }
 private fun startVoice(index:Int,from:String,to:String){if(!SpeechRecognizer.isRecognitionAvailable(this)){status.text="غږ پېژندنه په دې وسیله کې نشته";return};recognizer?.destroy();recognizer=SpeechRecognizer.createSpeechRecognizer(this)
  recognizer?.setRecognitionListener(object:RecognitionListener{
   override fun onReadyForSpeech(p:Bundle?){status.text="خبرې وکړئ..."};override fun onBeginningOfSpeech(){};override fun onRmsChanged(v:Float){};override fun onBufferReceived(b:ByteArray?){};override fun onEndOfSpeech(){status.text="ژباړه روانه ده"}
   override fun onError(e:Int){status.text="غږ ونه پېژندل شو؛ بیا هڅه وکړئ"};override fun onResults(b:Bundle?){val s=b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull();if(s!=null){input.setText(s);translate(s,from,to)}}
   override fun onPartialResults(b:Bundle?){};override fun onEvent(t:Int,b:Bundle?){} })
  recognizer?.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply{putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);putExtra(RecognizerIntent.EXTRA_LANGUAGE,locales[index])})
 }
 private fun translate(text:String,from:String,to:String){if(text.isBlank())return;status.text="ژباړه روانه ده...";thread{try{val translated=Translator.translate(text,from,to);runOnUiThread{output.text=translated;status.text="ژباړه بشپړه شوه";tts?.language=Locale.forLanguageTag(to);tts?.speak(translated,TextToSpeech.QUEUE_FLUSH,null,"thomas-tts")}}catch(e:Exception){runOnUiThread{status.text="ژباړه ناکامه شوه؛ انټرنېټ وګورئ"}}}}
 override fun onDestroy(){recognizer?.destroy();tts?.shutdown();super.onDestroy()}
}