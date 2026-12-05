package com.thomasai.translator;

import android.app.*;
import android.content.*;
import android.graphics.PixelFormat;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.speech.*;
import android.speech.tts.TextToSpeech;
import android.view.*;
import android.widget.*;
import org.json.JSONObject;
import java.net.*;
import java.io.*;
import java.util.*;

public class FloatingMicService extends Service {
    public static volatile boolean running = false;
    private WindowManager wm;
    private TextView bubble, result;
    private WindowManager.LayoutParams params;
    private SpeechRecognizer recognizer;
    private TextToSpeech tts;
    private boolean listening=false;
    private int pair=0;
    private final String[][] languages={{"ps-AF","ps","en","en-US"},{"en-US","en","ps","ps-AF"},{"th-TH","th","ps","ps-AF"},{"ps-AF","ps","th","th-TH"}};

    @Override public void onCreate(){
        super.onCreate();
        running = true;
        createChannel();
        Notification notification=new Notification.Builder(this,"thomas_mic")
          .setContentTitle("THOMAS AI").setContentText("د مایکروفون ژباړه فعاله ده")
          .setSmallIcon(android.R.drawable.ic_btn_speak_now).build();
        if(Build.VERSION.SDK_INT>=29) startForeground(77,notification,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        else startForeground(77,notification);
        wm=(WindowManager)getSystemService(WINDOW_SERVICE);
        tts=new TextToSpeech(this,status->{});
        showBubble();
    }
    private void createChannel(){
        if(Build.VERSION.SDK_INT>=26){
            NotificationChannel c=new NotificationChannel("thomas_mic","THOMAS AI microphone",NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(c);
        }
    }
    private void showBubble(){
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setGravity(Gravity.CENTER);
        bubble=new TextView(this); bubble.setText("🎙️"); bubble.setTextSize(27); bubble.setTextColor(Color.WHITE); bubble.setGravity(Gravity.CENTER);
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Color.rgb(72,244,177),Color.rgb(9,151,101),Color.rgb(2,61,43)}); bg.setShape(GradientDrawable.OVAL); bg.setStroke(3,Color.rgb(255,220,123)); bubble.setBackground(bg); bubble.setElevation(22f); bubble.setShadowLayer(13f,0f,7f,0xAA000000);
        bubble.setLayoutParams(new LinearLayout.LayoutParams(68,68));
        result=new TextView(this); result.setTextColor(Color.WHITE); result.setTextSize(14); result.setPadding(12,8,12,8); result.setMaxWidth(300); result.setBackgroundColor(Color.rgb(7,42,33)); result.setVisibility(View.GONE);
        box.addView(bubble); box.addView(result);
        int type=Build.VERSION.SDK_INT>=26?WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY:WindowManager.LayoutParams.TYPE_PHONE;
        params=new WindowManager.LayoutParams(-2,-2,type,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
        params.gravity=Gravity.TOP|Gravity.START; params.x=18; params.y=260;
        final int[] start={0,0}; final float[] touch={0,0}; final boolean[] longPressed={false}; final Handler holdHandler=new Handler(); final Runnable holdAction=()->{ longPressed[0]=true; pair=(pair+1)%languages.length; result.setText("ژبې بدلې شوې: "+languages[pair][0]+" → "+languages[pair][1]); result.setVisibility(View.VISIBLE); };
        bubble.setOnTouchListener((v,e)->{
            switch(e.getAction()){
                case MotionEvent.ACTION_DOWN: touch[0]=e.getRawX();touch[1]=e.getRawY();start[0]=params.x;start[1]=params.y;longPressed[0]=false;holdHandler.postDelayed(holdAction,650);return true;
                case MotionEvent.ACTION_MOVE: if(Math.abs(e.getRawX()-touch[0])+Math.abs(e.getRawY()-touch[1])>20) holdHandler.removeCallbacks(holdAction);params.x=start[0]+(int)(e.getRawX()-touch[0]);params.y=start[1]+(int)(e.getRawY()-touch[1]);wm.updateViewLayout(box,params);return true;
                case MotionEvent.ACTION_UP:
                    holdHandler.removeCallbacks(holdAction);
                    if(!longPressed[0] && Math.abs(e.getRawX()-touch[0])+Math.abs(e.getRawY()-touch[1])<18){ if(listening) stopListening(); else startListening(); }
                    return true;
            } return true;
        });
        
        wm.addView(box,params);
        bubble.setTag(box);
    }
    private void startListening(){
        if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED){showResult("د مایکروفون اجازه د THOMAS AI په اصلي اپ کې فعاله کړئ");return;}
        if(!SpeechRecognizer.isRecognitionAvailable(this)){showResult("په موبایل کې د غږ پېژندنې خدمت نشته");return;}
        try{
            if(recognizer!=null) recognizer.destroy();
            recognizer=SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(new RecognitionListener(){
                public void onReadyForSpeech(Bundle b){listening=true;showResult("غږ اورم... خبرې وکړئ");bubble.setText("⏹️");}
                public void onBeginningOfSpeech(){}
                public void onRmsChanged(float v){}
                public void onBufferReceived(byte[] b){}
                public void onEndOfSpeech(){showResult("ژباړه روانه ده...");}
                public void onError(int e){listening=false;bubble.setText("🎙️");showResult("غږ پېژندنه ونه شوه. بیا کېکاږئ.");}
                public void onResults(Bundle b){ArrayList<String>a=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(a!=null&&!a.isEmpty()) translate(a.get(0));else {listening=false;bubble.setText("🎙");}}
                public void onPartialResults(Bundle b){}
                public void onEvent(int e,Bundle b){}
            });
            Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,languages[pair][0]);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,languages[pair][0]);
            // Let the installed system provider (often Google) use online recognition if available.
            i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,false);
            i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,false);
            recognizer.startListening(i);
        }catch(Exception e){listening=false;bubble.setText("🎙");showResult("مایکروفون پیل نه شو");}
    }
    private void stopListening(){listening=false;if(recognizer!=null)recognizer.cancel();bubble.setText("🎙");showResult("مایکروفون بند شو");}
    private String readResponse(InputStream input) throws Exception { BufferedReader reader=new BufferedReader(new InputStreamReader(input,"UTF-8")); StringBuilder out=new StringBuilder(); String line; while((line=reader.readLine())!=null) out.append(line); reader.close(); return out.toString(); }
    private void translate(String text){
        new Thread(()->{
            String translated;
            try{
                String url="https://api.mymemory.translated.net/get?q="+URLEncoder.encode(text,"UTF-8")+"&langpair="+URLEncoder.encode(languages[pair][1]+"|"+languages[pair][2],"UTF-8");
                HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(12000);c.setReadTimeout(15000);
                try{JSONObject j=new JSONObject(readResponse(c.getInputStream()));translated=j.getJSONObject("responseData").getString("translatedText");}
                finally{c.disconnect();}
                final String out=translated;
                new Handler(Looper.getMainLooper()).post(()->{
                    showResult(out);
                    if(tts!=null){tts.setLanguage(Locale.forLanguageTag(languages[pair][3]));tts.speak(out,TextToSpeech.QUEUE_FLUSH,null,"thomas-overlay");}
                    listening=false;bubble.setText("🎙");
                });
            }catch(Exception e){new Handler(Looper.getMainLooper()).post(()->{showResult("ژباړه ونه شوه؛ انټرنېټ وګورئ");listening=false;bubble.setText("🎙");});}
        }).start();
    }
    private void showResult(String text){if(result!=null){result.setText(text);result.setVisibility(View.VISIBLE);}}
    @Override public int onStartCommand(Intent i,int flags,int startId){return START_STICKY;}
    @Override public IBinder onBind(Intent i){return null;}
    @Override public void onDestroy(){running=false;if(recognizer!=null)recognizer.destroy();if(tts!=null)tts.shutdown();if(wm!=null&&bubble!=null&&bubble.getTag() instanceof View){try{wm.removeView((View)bubble.getTag());}catch(Exception ignored){}}super.onDestroy();}
}