package com.thomas.translator
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.view.*
import android.widget.*
import kotlin.concurrent.thread
class FloatingTranslateService:Service(){
 private lateinit var wm:WindowManager;private lateinit var root:LinearLayout;private lateinit var bubble:TextView;private lateinit var result:TextView
 private val main=Handler(Looper.getMainLooper())
 companion object{var from="en";var to="ps"}
 override fun onBind(i:Intent?)=null
 override fun onCreate(){super.onCreate();wm=getSystemService(WINDOW_SERVICE) as WindowManager
  root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER}
  bubble=TextView(this).apply{text="🌐";textSize=24f;gravity=Gravity.CENTER;background=GradientDrawable().apply{shape=1;setColor(Color.rgb(8,112,77));setStroke(3,Color.rgb(231,196,106))};layoutParams=LinearLayout.LayoutParams(58,58)}
  result=TextView(this).apply{setTextColor(Color.WHITE);textSize=15f;setPadding(12,10,12,10);setBackgroundColor(Color.rgb(7,42,33));visibility=View.GONE;maxWidth=280}
  root.addView(bubble);root.addView(result)
  val type=if(Build.VERSION.SDK_INT>=26)WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
  val p=WindowManager.LayoutParams(-2,-2,type,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT).apply{gravity=Gravity.TOP or Gravity.START;x=20;y=240}
  var sx=0f;var sy=0f;var ox=0;var oy=0
  bubble.setOnTouchListener{_,e->when(e.action){
   MotionEvent.ACTION_DOWN->{sx=e.rawX;sy=e.rawY;ox=p.x;oy=p.y;true}
   MotionEvent.ACTION_MOVE->{p.x=ox+(e.rawX-sx).toInt();p.y=oy+(e.rawY-sy).toInt();wm.updateViewLayout(root,p);true}
   MotionEvent.ACTION_UP->{val t=ScreenTextService.instance?.findTextAtPoint(e.rawX.toInt(),e.rawY.toInt());if(t.isNullOrBlank()){result.text="د سکرین لوستلو اجازه فعاله کړئ او پر متن یې کېږدئ";result.visibility=View.VISIBLE}else translate(t);true}
   else->true}}
  bubble.setOnClickListener{result.visibility=if(result.visibility==View.VISIBLE)View.GONE else View.VISIBLE}
  wm.addView(root,p)
 }
 private fun translate(t:String){result.text="ژباړه روانه ده...";result.visibility=View.VISIBLE;thread{try{val out=Translator.translate(t,from,to);main.post{result.text=out}}catch(e:Exception){main.post{result.text="ژباړه ناکامه شوه. انټرنېټ وګورئ."}}}}
 override fun onDestroy(){if(::root.isInitialized)try{wm.removeView(root)}catch(_:Exception){};super.onDestroy()}
}