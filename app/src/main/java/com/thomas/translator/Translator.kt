package com.thomas.translator
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
object Translator {
 fun translate(text:String, from:String, to:String):String {
  val q=URLEncoder.encode(text,"UTF-8")
  val pair=URLEncoder.encode("$from|$to","UTF-8")
  val c=URL("https://api.mymemory.translated.net/get?q=$q&langpair=$pair").openConnection() as HttpURLConnection
  c.connectTimeout=12000; c.readTimeout=15000
  try {
   val body=c.inputStream.bufferedReader().use{it.readText()}
   val json=JSONObject(body)
   if(json.optString("responseStatus")!="200") throw Exception(json.optString("responseDetails","Translation service error"))
   return json.getJSONObject("responseData").getString("translatedText")
  } finally { c.disconnect() }
 }
}