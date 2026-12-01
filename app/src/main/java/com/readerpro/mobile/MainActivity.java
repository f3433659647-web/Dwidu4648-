package com.readerpro.mobile;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import android.util.Base64;
import android.webkit.*;
import androidx.webkit.WebViewAssetLoader;
import org.json.JSONObject;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
  private WebView web;
  private TextToSpeech tts;
  private volatile boolean ready=false;
  private volatile boolean closed=false;
  private final Map<String,File> audioFiles=new ConcurrentHashMap<>();
  private final Map<String,OutputStream> saveStreams=new HashMap<>();
  private final Map<String,Uri> saveUris=new HashMap<>();
  private ValueCallback<Uri[]> fileCallback;
  private static final String HOST="appassets.androidplatform.net";
  @Override public void onCreate(Bundle state){
    super.onCreate(state);web=new WebView(this);setContentView(web);
    WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setMediaPlaybackRequiresUserGesture(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setSupportMultipleWindows(false);
    WebViewAssetLoader loader=new WebViewAssetLoader.Builder().addPathHandler("/assets/",new WebViewAssetLoader.AssetsPathHandler(this)).build();
    web.setWebViewClient(new WebViewClient(){
      @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
        Uri u=r.getUrl();if("https".equals(u.getScheme())&&HOST.equals(u.getHost()))return loader.shouldInterceptRequest(u);
        return new WebResourceResponse("text/plain","UTF-8",403,"Blocked",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
      }
      @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){Uri u=r.getUrl();return !("https".equals(u.getScheme())&&HOST.equals(u.getHost()));}
    });
    web.setWebChromeClient(new WebChromeClient(){
      @Override public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> c,FileChooserParams p){if(fileCallback!=null)fileCallback.onReceiveValue(null);fileCallback=c;try{startActivityForResult(p.createIntent(),321);}catch(Exception e){fileCallback.onReceiveValue(null);fileCallback=null;}return true;}
    });
    web.addJavascriptInterface(new Bridge(),"ReaderNative");
    tts=new TextToSpeech(this,status->runOnUiThread(()->{if(closed)return;ready=status==TextToSpeech.SUCCESS;if(ready)tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
      public void onStart(String id){}
      public void onDone(String id){File f=audioFiles.remove(id);if(f==null)return;try{byte[] b=Files.readAllBytes(f.toPath());if(b.length==0)throw new IOException("Empty audio");reply(id,Base64.encodeToString(b,Base64.NO_WRAP),"");}catch(Exception e){reply(id,"",e.toString());}finally{f.delete();}}
      public void onError(String id){fail(id,"Android TTS synthesis failed");}
      public void onError(String id,int code){fail(id,"Android TTS error "+code);}
    });}));
    web.loadUrl("https://"+HOST+"/assets/index.html");
  }
  private void reply(String id,String data,String err){runOnUiThread(()->{if(!closed)web.evaluateJavascript("window.readerNativeReply("+JSONObject.quote(id)+","+JSONObject.quote(data)+","+JSONObject.quote(err)+")",null);});}
  private void fail(String id,String err){File f=audioFiles.remove(id);if(f!=null)f.delete();reply(id,"",err);}
  private class Bridge {
    @JavascriptInterface public boolean isReady(){return ready;}
    @JavascriptInterface public String engine(){return ready?tts.getDefaultEngine():"";}
    @JavascriptInterface public void settings(){runOnUiThread(()->{try{startActivity(new Intent("com.android.settings.TTS_SETTINGS"));}catch(Exception e){startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));}});}
    @JavascriptInterface public void lookup(String word){runOnUiThread(()->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://translate.google.com/?sl=en&tl=zh-CN&text="+Uri.encode(word)+"&op=translate")));}catch(Exception ignored){}});}
    @JavascriptInterface public void synth(String id,String text,String lang,double speed){runOnUiThread(()->{
      if(!ready){reply(id,"","语音引擎未就绪；请在系统设置安装离线英语语音后重开 App。");return;}
      if(!id.matches("[a-zA-Z0-9_-]{1,80}")||text.trim().isEmpty()||text.length()>TextToSpeech.getMaxSpeechInputLength()){reply(id,"","Invalid text or request");return;}
      try{
        Locale locale=Locale.forLanguageTag(lang);Set<Voice> voices=tts.getVoices();Voice chosen=null;Voice def=tts.getDefaultVoice();
        if(voices!=null){for(Voice v:voices){if(v.isNetworkConnectionRequired()||!v.getLocale().getLanguage().equals(locale.getLanguage())||(v.getFeatures()!=null&&v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)))continue;if(chosen==null||v.getLocale().equals(locale)&&!chosen.getLocale().equals(locale))chosen=v;}
          if(def!=null&&!def.isNetworkConnectionRequired()&&def.getLocale().getLanguage().equals(locale.getLanguage())&&!(def.getFeatures()!=null&&def.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))&&(chosen==null||!chosen.getLocale().equals(locale)||def.getLocale().equals(locale)))chosen=def;}
        if(chosen==null){reply(id,"","没有已安装的离线英语语音，请在 Android 文字转语音设置安装或选择 Kokoro 引擎。");return;}
        if(tts.setVoice(chosen)==TextToSpeech.ERROR)throw new IOException("Voice unavailable");
        tts.setSpeechRate((float)Math.max(.5,Math.min(2,speed)));File f=File.createTempFile("reader-",".wav",getCacheDir());audioFiles.put(id,f);
        if(tts.synthesizeToFile(text,new Bundle(),f,id)==TextToSpeech.ERROR)fail(id,"Android TTS rejected the request");
      }catch(Exception e){fail(id,e.toString());}
    });}
    @JavascriptInterface public synchronized String beginSave(String id,String name,String mime){
      if(!id.matches("[a-zA-Z0-9_-]{1,80}")||saveUris.containsKey(id)||(!mime.equals("audio/mpeg")&&!mime.equals("text/tab-separated-values")))return "Invalid save request";
      try{ContentValues cv=new ContentValues();cv.put(MediaStore.Downloads.DISPLAY_NAME,name.replaceAll("[\\\\/:*?\"<>|]","_"));cv.put(MediaStore.Downloads.MIME_TYPE,mime);cv.put(MediaStore.Downloads.RELATIVE_PATH,"Download/ReaderPro");cv.put(MediaStore.Downloads.IS_PENDING,1);Uri u=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,cv);if(u==null)throw new IOException("Cannot create download");saveUris.put(id,u);OutputStream out=getContentResolver().openOutputStream(u,"w");if(out==null)throw new IOException("Cannot open download");saveStreams.put(id,out);return "";}catch(Exception e){abortSave(id);return e.toString();}
    }
    @JavascriptInterface public synchronized String appendSave(String id,String b64){try{OutputStream out=saveStreams.get(id);if(out==null||b64.length()>400000)throw new IOException("Invalid chunk");out.write(Base64.decode(b64,Base64.DEFAULT));return "";}catch(Exception e){abortSave(id);return e.toString();}}
    @JavascriptInterface public synchronized String finishSave(String id){try{OutputStream out=saveStreams.remove(id);Uri u=saveUris.get(id);if(out==null||u==null)throw new IOException("Invalid save");out.close();ContentValues cv=new ContentValues();cv.put(MediaStore.Downloads.IS_PENDING,0);getContentResolver().update(u,cv,null,null);saveUris.remove(id);return "";}catch(Exception e){abortSave(id);return e.toString();}}
    @JavascriptInterface public synchronized void abortSave(String id){try{OutputStream out=saveStreams.remove(id);if(out!=null)out.close();}catch(Exception ignored){}Uri u=saveUris.remove(id);if(u!=null)try{getContentResolver().delete(u,null,null);}catch(Exception ignored){}}
  }
  @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==321&&fileCallback!=null){fileCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result,data));fileCallback=null;}}
  @Override protected void onDestroy(){closed=true;ready=false;if(tts!=null){tts.stop();tts.shutdown();}for(File f:audioFiles.values())f.delete();audioFiles.clear();for(String id:new ArrayList<>(saveUris.keySet()))new Bridge().abortSave(id);if(web!=null){web.removeJavascriptInterface("ReaderNative");web.destroy();}super.onDestroy();}
}
