package com.thomasai.translator;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.net.Uri;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import com.google.mlkit.nl.languageid.LanguageIdentification;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {
    private WebView webView;
    private SpeechRecognizer recognizer;
    private TextToSpeech tts;
    private String pendingLanguage = "en-US";
    private static final int AUDIO_PERMISSION = 41;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        webView = new WebView(this);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setAllowFileAccessFromFileURLs(true);
        settings.setAllowUniversalAccessFromFileURLs(true);
        webView.setWebViewClient(new WebViewClient());
        webView.addJavascriptInterface(new NativeBridge(), "Android");
        setContentView(webView);
        webView.loadUrl("file:///android_asset/index.html");
        tts = new TextToSpeech(this, status -> { });
    }

    private class NativeBridge {
        @JavascriptInterface public boolean isFloatingMicRunning() { return FloatingMicService.running; }
        @JavascriptInterface public void showFloatingMic() {
            runOnUiThread(() -> {
                if (FloatingMicService.running) return;
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, AUDIO_PERMISSION);
                    Toast.makeText(MainActivity.this, "لومړی د مایکروفون اجازه ورکړئ، بیا تڼۍ فعاله کړئ", Toast.LENGTH_LONG).show();
                    return;
                }
                if (!Settings.canDrawOverlays(MainActivity.this)) {
                    startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
                    Toast.makeText(MainActivity.this, "د نورو اپونو پر سر د ښکاره کېدو اجازه فعاله کړئ", Toast.LENGTH_LONG).show();
                    return;
                }
                Intent service = new Intent(MainActivity.this, FloatingMicService.class);
                if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(service); else startService(service);
                Toast.makeText(MainActivity.this, "د THOMAS AI خوځنده مایکروفون فعال شو", Toast.LENGTH_SHORT).show();
                sendToPage("onFloatingMicState", "on");
            });
        }
        @JavascriptInterface public void hideFloatingMic() {
            runOnUiThread(() -> {
                stopService(new Intent(MainActivity.this, FloatingMicService.class));
                Toast.makeText(MainActivity.this, "د THOMAS AI خوځنده تڼۍ بنده شوه", Toast.LENGTH_SHORT).show();
                sendToPage("onFloatingMicState", "off");
            });
        }
        @JavascriptInterface public void identifyLanguage(String text) { LanguageIdentification.getClient().identifyLanguage(text).addOnSuccessListener(code -> sendToPage("onNativeLanguageDetected", code)).addOnFailureListener(e -> sendToPage("onNativeLanguageDetected", "und")); }
        @JavascriptInterface public void startListening(String language) { runOnUiThread(() -> beginRecognition(language)); }
        @JavascriptInterface public void stopListening() { runOnUiThread(() -> { if (recognizer != null) recognizer.stopListening(); }); }
        @JavascriptInterface public void speakText(String text, String language) {
            runOnUiThread(() -> { if (tts != null) { tts.setLanguage(Locale.forLanguageTag(language)); tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "thomas-translation"); } });
        }
        @JavascriptInterface public void copyText(String text) {
            runOnUiThread(() -> { ClipboardManager cb = (ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE); cb.setPrimaryClip(ClipData.newPlainText("THOMAS AI", text)); Toast.makeText(MainActivity.this, "متن کاپي شو", Toast.LENGTH_SHORT).show(); });
        }
    }

    private void beginRecognition(String language) {
        pendingLanguage = language;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, AUDIO_PERMISSION); return; }
        startRecognizer();
    }

    private void startRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { sendToPage("onNativeSpeechError", "speech_unavailable"); return; }
        if (recognizer != null) recognizer.destroy();
        recognizer = SpeechRecognizer.createSpeechRecognizer(this);
        recognizer.setRecognitionListener(new RecognitionListener() {
            public void onReadyForSpeech(Bundle b) { sendToPage("onNativeSpeechStatus", "listening"); }
            public void onBeginningOfSpeech() { }
            public void onRmsChanged(float v) { }
            public void onBufferReceived(byte[] b) { }
            public void onEndOfSpeech() { sendToPage("onNativeSpeechStatus", "finished"); }
            public void onError(int e) { sendToPage("onNativeSpeechError", String.valueOf(e)); }
            public void onResults(Bundle b) { deliver(b); }
            public void onPartialResults(Bundle b) { }
            public void onEvent(int e, Bundle b) { }
            private void deliver(Bundle b) { ArrayList<String> a=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION); if(a!=null&&!a.isEmpty()) sendToPage("onNativeSpeechResult",a.get(0)); }
        });
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, pendingLanguage);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, pendingLanguage);
        // Allow the installed system recognition provider (often Google) to use its online model when needed.
        i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false);
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        recognizer.startListening(i);
    }

    private void sendToPage(String fn, String value) {
        String safe = org.json.JSONObject.quote(value);
        runOnUiThread(() -> webView.evaluateJavascript("window." + fn + "(" + safe + ")", null));
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == AUDIO_PERMISSION && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) startRecognizer();
        else if (requestCode == AUDIO_PERMISSION) sendToPage("onNativeSpeechError", "permission_denied");
    }
    @Override public void onBackPressed() { if (webView != null && webView.canGoBack()) webView.goBack(); else super.onBackPressed(); }
    @Override protected void onDestroy() { if (recognizer != null) recognizer.destroy(); if (tts != null) tts.shutdown(); if (webView != null) webView.destroy(); super.onDestroy(); }
}
