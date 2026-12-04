package com.gomusic.next;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.widget.*;
import java.util.Collections;

public class YoutubeActivity extends Activity {
    WebView video;
    String id;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        id=getIntent().getStringExtra("video");
        if(id==null||!id.matches("[A-Za-z0-9_-]{11}")){finish();return;}
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff0b0b11);
        Button back=new Button(this);back.setText("Cerrar reproductor");back.setOnClickListener(v->finish());root.addView(back);
        TextView title=new TextView(this);title.setText(getIntent().getStringExtra("title")+" — "+getIntent().getStringExtra("artist"));title.setTextColor(0xfffaf8fc);title.setTextSize(20);title.setPadding(16,16,16,16);root.addView(title);
        video=new WebView(this);video.setBackgroundColor(0xff000000);video.getSettings().setJavaScriptEnabled(true);video.getSettings().setDomStorageEnabled(true);video.getSettings().setAllowFileAccess(false);video.getSettings().setAllowContentAccess(false);video.getSettings().setMediaPlaybackRequiresUserGesture(true);video.setWebChromeClient(new WebChromeClient());
        video.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){
                if(!request.isForMainFrame())return false;
                Uri uri=request.getUrl();
                if("https".equals(uri.getScheme())&&"www.youtube.com".equals(uri.getHost())&&("/embed/"+id).equals(uri.getPath()))return false;
                if("https".equals(uri.getScheme())||"http".equals(uri.getScheme())){try{startActivity(new Intent(Intent.ACTION_VIEW,uri));}catch(Exception ignored){}}
                return true;
            }
        });
        root.addView(video,new LinearLayout.LayoutParams(-1,0,1));
        Button official=new Button(this);official.setText("Abrir en YouTube");official.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.youtube.com/watch?v="+id)));}catch(Exception ignored){}});root.addView(official);
        setContentView(root);
        video.loadUrl("https://www.youtube.com/embed/"+id+"?playsinline=1&controls=1&autoplay=0&fs=0",Collections.singletonMap("Referer","https://"+getPackageName()+"/"));
    }
    @Override protected void onPause(){super.onPause();if(video!=null){video.onPause();video.loadUrl("about:blank");}}
    @Override protected void onResume(){super.onResume();if(video!=null){video.onResume();video.loadUrl("https://www.youtube.com/embed/"+id+"?playsinline=1&controls=1&autoplay=0&fs=0",Collections.singletonMap("Referer","https://"+getPackageName()+"/"));}}
    @Override protected void onDestroy(){if(video!=null){video.stopLoading();video.destroy();video=null;}super.onDestroy();}
}
