package com.thomas.translator
import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
class ScreenTextService:AccessibilityService(){
 companion object { var instance:ScreenTextService?=null }
 override fun onServiceConnected(){super.onServiceConnected();instance=this}
 override fun onAccessibilityEvent(event:AccessibilityEvent?){}
 override fun onInterrupt(){}
 override fun onDestroy(){instance=null;super.onDestroy()}
 fun findTextAtPoint(x:Int,y:Int):String?=search(rootInActiveWindow,x,y)
 private fun search(node:AccessibilityNodeInfo?,x:Int,y:Int):String?{
  if(node==null)return null
  val rect=Rect();node.getBoundsInScreen(rect)
  if(!rect.contains(x,y))return null
  for(i in 0 until node.childCount){val found=search(node.getChild(i),x,y);if(!found.isNullOrBlank())return found}
  return node.text?.toString()?.takeIf{it.isNotBlank()}
 }
}