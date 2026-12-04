package com.gomusic.next;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

public class MainActivity extends Activity {
    static final int BG=0xff0b0b11, PANEL=0xff181822, WHITE=0xfffaf8fc, DIM=0xff9c9bab, PINK=0xffff577d;
    final Handler ui=new Handler(Looper.getMainLooper());
    final ExecutorService network=Executors.newSingleThreadExecutor();
    LinearLayout root,body,results,lyricsList;
    ScrollView page,lyricsScroll;
    TextView songLabel,clock,playButton;
    SeekBar seek;
    MediaPlayer player;
    boolean ready=false, dragging=false, visible=false;
    int audioGeneration=0;
    int lyricRequest=0;
    String title="Sin canción", artist="Selecciona un archivo", album="";
    Bitmap art;
    int generation=0, lyricIndex=-1;
    long lastRequest=0;
    final ArrayList<Line> lyrics=new ArrayList<>();
    final ArrayList<TextView> lyricViews=new ArrayList<>();
    final LinkedHashMap<String,JSONObject> catalogCache=new LinkedHashMap<String,JSONObject>(32,.75f,true){protected boolean removeEldestEntry(Map.Entry<String,JSONObject> e){return size()>32;}};
    static class Line { final long ms; final String text; Line(long m,String s){ms=m;text=s;} }
    static class Track { String id,title,artist,album,releaseId; Track(String i,String t,String a,String b,String r){id=i;title=t;artist=a;album=b;releaseId=r;} }

    @Override public void onCreate(Bundle b){super.onCreate(b); home(); ui.post(ticker);}
    int dp(float n){return (int)(getResources().getDisplayMetrics().density*n+.5f);}
    LinearLayout col(){LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL);return l;}
    LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    TextView text(String s,int size,int color,boolean bold){
        TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);
        if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setIncludeFontPadding(false);return v;
    }
    GradientDrawable bg(int c,float radius){GradientDrawable g=new GradientDrawable();g.setColor(c);g.setCornerRadius(dp(radius));return g;}
    void gap(LinearLayout l,int h){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(h)));}
    void add(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    TextView action(String label,Runnable r){
        TextView v=text(label,15,WHITE,true);v.setPadding(dp(16),dp(14),dp(16),dp(14));v.setGravity(Gravity.CENTER);v.setBackground(bg(PANEL,16));v.setOnClickListener(w->r.run());return v;
    }
    void init(String heading){
        generation++; dragging=false; lyricsList=null;lyricsScroll=null;lyricViews.clear();lyricIndex=-1;seek=null;clock=null;playButton=null;
        root=col();root.setBackgroundColor(BG);setContentView(root);
        LinearLayout header=col();header.setPadding(dp(22),dp(20),dp(22),dp(16));
        add(header,text("GO  /  MUSIC NEXT",11,PINK,true));gap(header,8);add(header,text(heading,34,WHITE,true));add(root,header);
        page=new ScrollView(this);page.setFillViewport(true);body=col();body.setPadding(dp(20),dp(8),dp(20),dp(24));page.addView(body);root.addView(page,new LinearLayout.LayoutParams(-1,0,1));
        songLabel=text(title+"  •  "+artist,13,WHITE,true);songLabel.setPadding(dp(16),dp(13),dp(16),dp(13));songLabel.setBackground(bg(PANEL,12));songLabel.setOnClickListener(v->now());add(root,songLabel);
        LinearLayout nav=row();nav.setPadding(dp(6),dp(8),dp(6),dp(8));
        String[] names={"Inicio","Buscar","Biblioteca","Letras"};Runnable[] runs={this::home,this::search,this::library,this::now};
        for(int i=0;i<names.length;i++){final int j=i;TextView v=text(names[i],13,PINK,true);v.setGravity(Gravity.CENTER);v.setPadding(0,dp(13),0,dp(13));v.setOnClickListener(w->runs[j].run());nav.addView(v,new LinearLayout.LayoutParams(0,-2,1));}add(root,nav);
    }
    void home(){
        init("Escucha a tu manera");TextView hero=text("Tu música.\nTu mundo.",37,WHITE,true);hero.setPadding(dp(22),dp(35),dp(22),dp(35));
        GradientDrawable gradient=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff742a63,0xff32274b,0xff14141d});gradient.setCornerRadius(dp(24));hero.setBackground(gradient);add(body,hero);
        gap(body,24);add(body,text("Descubre artistas",22,WHITE,true));gap(body,8);
        add(body,text("Encuentra grabaciones con créditos y lanzamientos oficiales en MusicBrainz. El catálogo no incluye audio comercial.",15,DIM,false));gap(body,14);
        add(body,action("Buscar un artista",this::search));gap(body,10);add(body,action("Abrir mi música",()->pick(1,"audio/*")));
        gap(body,24);add(body,text("Reproductor y letras",22,WHITE,true));gap(body,8);add(body,text("Importa una canción que tengas derecho a escuchar y su archivo LRC para probar el efecto de letras iluminadas.",15,DIM,false));
    }
    void library(){init("Biblioteca");add(body,text("Archivos de tu dispositivo",19,WHITE,true));gap(body,14);add(body,action("Seleccionar canción",()->pick(1,"audio/*")));gap(body,10);add(body,action("Abrir letras LRC",()->pick(2,"*/*")));gap(body,20);add(body,text("Reproducción actual",18,WHITE,true));gap(body,12);add(body,action(title+" — "+artist,this::now));}
    void pick(int code,String mime){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType(mime);i.addCategory(Intent.CATEGORY_OPENABLE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivityForResult(i,code);}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;Uri u=data.getData();if(request==1)loadAudio(u);if(request==2)loadLyrics(u);}
    void search(){
        init("Buscar");EditText field=new EditText(this);field.setSingleLine(true);field.setHint("Nombre del artista");field.setTextColor(WHITE);field.setHintTextColor(DIM);field.setTextSize(17);field.setPadding(dp(16),dp(14),dp(16),dp(14));field.setBackground(bg(PANEL,14));field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);add(body,field);gap(body,10);
        results=col();Runnable go=()->{String q=field.getText().toString().trim();if(q.length()<2){toast("Escribe al menos dos letras");return;}searchArtist(q);};
        add(body,action("Buscar artistas",go));field.setOnEditorActionListener((v,a,e)->{if(a==EditorInfo.IME_ACTION_SEARCH){go.run();return true;}return false;});
        gap(body,18);add(body,results);add(results,text("Selecciona el artista exacto para evitar canciones ajenas.",14,DIM,false));
    }
    void searchArtist(String name){
        final int g=++generation;results.removeAllViews();add(results,text("Buscando artistas…",15,DIM,false));
        network.execute(()->{try{
            JSONObject json=get("artist/?query="+enc("artist:\""+name.replace("\\","\\\\").replace("\"","\\\"")+"\"")+"&limit=20&fmt=json");
            JSONArray items=json.optJSONArray("artists");ui.post(()->{if(g!=generation||isDestroyed())return;results.removeAllViews();if(items==null||items.length()==0){add(results,text("No se encontraron artistas.",16,DIM,false));return;}
                for(int j=0;j<items.length();j++){JSONObject x=items.optJSONObject(j);if(x==null)continue;String id=x.optString("id"),n=x.optString("name"),d=x.optString("disambiguation");if(id.isEmpty())continue;
                    add(results,action(n+(d.isEmpty()?"":" · "+d),()->artistPage(id,n,0)));gap(results,8);}
            });
        }catch(Exception e){failure(g,"No se pudo consultar el catálogo. Comprueba tu conexión y vuelve a buscar.");}});
    }
    void artistPage(String id,String name,int offset){
        init(name);final int g=generation;add(body,action("← Volver a buscar",this::search));gap(body,14);
        add(body,text("Grabaciones oficiales",23,WHITE,true));gap(body,8);add(body,text("Solo resultados con el identificador de este artista en sus créditos. MusicBrainz · página "+(offset/50+1),14,DIM,false));gap(body,12);results=col();add(body,results);add(results,text("Cargando canciones…",15,DIM,false));
        network.execute(()->{try{
            JSONObject json=get("recording/?query="+enc("arid:"+id+" AND status:official")+"&limit=50&offset="+offset+"&fmt=json");
            JSONArray items=json.optJSONArray("recordings");ArrayList<Track> found=new ArrayList<>();HashSet<String> seen=new HashSet<>();int total=json.optInt("count");
            if(items!=null)for(int j=0;j<items.length();j++){JSONObject x=items.optJSONObject(j);if(x==null)continue;
                JSONArray credits=x.optJSONArray("artist-credit");boolean matches=false;StringBuilder a=new StringBuilder();
                if(credits!=null)for(int k=0;k<credits.length();k++){JSONObject c=credits.optJSONObject(k);if(c==null)continue;JSONObject ar=c.optJSONObject("artist");if(ar==null)continue;if(id.equals(ar.optString("id")))matches=true;a.append(c.optString("name",ar.optString("name"))).append(c.optString("joinphrase"));}
                if(!matches)continue;JSONArray releases=x.optJSONArray("releases");String rel="",releaseId="";
                if(releases!=null)for(int k=0;k<releases.length();k++){JSONObject r=releases.optJSONObject(k);if(r!=null&&"Official".equalsIgnoreCase(r.optString("status"))){rel=r.optString("title");releaseId=r.optString("id");break;}}
                String rid=x.optString("id");if(rel.isEmpty()||rid.isEmpty()||!seen.add(rid))continue;found.add(new Track(rid,x.optString("title"),a.toString(),rel,releaseId));
            }
            ui.post(()->{if(g!=generation)return;results.removeAllViews();if(found.isEmpty())add(results,text("No hay grabaciones oficiales verificables en esta página.",16,DIM,false));
                for(Track t:found){LinearLayout card=row();card.setPadding(dp(12),dp(12),dp(12),dp(12));card.setBackground(bg(PANEL,12));TextView icon=text("♫",25,PINK,true);icon.setGravity(Gravity.CENTER);card.addView(icon,new LinearLayout.LayoutParams(dp(42),dp(42)));LinearLayout details=col();add(details,text(t.title,16,WHITE,true));gap(details,5);add(details,text(t.artist+" · "+t.album,12,DIM,false));card.addView(details,new LinearLayout.LayoutParams(0,-2,1));card.setOnClickListener(v->track(t));add(results,card);gap(results,8);}
                if(offset>0)add(results,action("Página anterior",()->artistPage(id,name,Math.max(0,offset-50))));if(total>offset+50){gap(results,8);add(results,action("Más canciones",()->artistPage(id,name,offset+50)));}
            });
        }catch(Exception e){failure(g,"No se pudo cargar la discografía. Inténtalo otra vez.");}});
    }
    void track(Track t){
        init(t.title);final int g=generation;ImageView artwork=new ImageView(this);artwork.setScaleType(ImageView.ScaleType.CENTER_CROP);artwork.setBackground(bg(PANEL,18));artwork.setContentDescription("Carátula del lanzamiento");body.addView(artwork,new LinearLayout.LayoutParams(-1,dp(230)));gap(body,16);loadReleaseArt(t.releaseId,artwork,g);add(body,text(t.artist,22,PINK,true));gap(body,12);add(body,text(t.album,16,DIM,false));gap(body,24);
        add(body,text("Grabación catalogada como oficial. La reproducción comercial dentro de la app necesita un proveedor autorizado.",16,WHITE,false));gap(body,16);
        add(body,action("Ver ficha en MusicBrainz",()->open("https://musicbrainz.org/recording/"+t.id)));gap(body,10);
        add(body,action("Buscar en Apple Music",()->open("https://music.apple.com/pe/search?term="+enc(t.artist+" "+t.title))));gap(body,10);
        add(body,action("Reproducir mi archivo local",()->pick(1,"audio/*")));
    }
    void loadReleaseArt(String id,ImageView target,int g){
        if(!id.matches("[0-9a-fA-F-]{36}"))return;
        network.execute(()->{try{
            HttpURLConnection c=(HttpURLConnection)new URL("https://coverartarchive.org/release/"+id+"/front-250").openConnection();
            c.setConnectTimeout(7000);c.setReadTimeout(8000);c.setRequestProperty("User-Agent","GoMusicNext/0.2 (https://github.com/giancarlopaul12-ux/GO-MUSICv)");
            try{if(c.getResponseCode()!=200)return;try(InputStream in=c.getInputStream()){Bitmap image=BitmapFactory.decodeStream(in);if(image!=null)ui.post(()->{if(g==generation&&!isDestroyed())target.setImageBitmap(image);});}}finally{c.disconnect();}
        }catch(Exception ignored){}});
    }
    void open(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){toast("No hay navegador disponible");}}
    String enc(String s){try{return URLEncoder.encode(s,"UTF-8");}catch(Exception e){return "";}}
    JSONObject get(String path)throws Exception{
        JSONObject cached=catalogCache.get(path);if(cached!=null)return cached;
        IOException last=null;
        for(int attempt=0;attempt<3;attempt++){
            long elapsed=System.currentTimeMillis()-lastRequest;if(elapsed<1100)Thread.sleep(1100-elapsed);lastRequest=System.currentTimeMillis();
            HttpURLConnection c=(HttpURLConnection)new URL("https://musicbrainz.org/ws/2/"+path).openConnection();
            c.setConnectTimeout(10000);c.setReadTimeout(12000);c.setRequestProperty("User-Agent","GoMusicNext/0.2 (https://github.com/giancarlopaul12-ux/GO-MUSICv)");c.setRequestProperty("Accept","application/json");
            try{
                int status=c.getResponseCode();
                if(status==200){try(InputStream in=c.getInputStream()){JSONObject data=new JSONObject(read(in,6_000_000));catalogCache.put(path,data);return data;}}
                if(status!=429&&status!=503&&status!=502&&status!=504)throw new IllegalStateException("HTTP "+status);
                last=new IOException("HTTP "+status);
            }catch(IOException e){last=e;}finally{c.disconnect();}
            if(attempt<2)Thread.sleep(1500L*(attempt+1));
        }
        throw last!=null?last:new IOException("No se pudo cargar el catálogo");
    }
    String read(InputStream in,int max)throws IOException{ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>max)throw new IOException("Archivo demasiado grande");out.write(b,0,n);}return out.toString("UTF-8");}
    void failure(int g,String msg){ui.post(()->{if(g!=generation)return;results.removeAllViews();add(results,text(msg,16,DIM,false));});}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void loadAudio(Uri uri){
        audioGeneration++; lyricRequest++; if(player!=null){player.release();player=null;}ready=false;lyrics.clear();art=null;title="Audio local";artist="Archivo del dispositivo";album="";
        MediaMetadataRetriever meta=new MediaMetadataRetriever();
        try{meta.setDataSource(this,uri);String t=meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),a=meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),b=meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM);if(t!=null&&!t.isEmpty())title=t;if(a!=null&&!a.isEmpty())artist=a;if(b!=null)album=b;byte[] cover=meta.getEmbeddedPicture();if(cover!=null){BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=2;art=BitmapFactory.decodeByteArray(cover,0,cover.length,opts);}}catch(Exception ignored){}finally{try{meta.release();}catch(Exception ignored){}}
        try{player=new MediaPlayer();player.setDataSource(this,uri);player.setOnPreparedListener(p->{if(p!=player)return;ready=true;if(visible)p.start();now();});player.setOnCompletionListener(p->{if(p==player&&playButton!=null)playButton.setText("Reproducir");});player.setOnErrorListener((p,w,x)->{ready=false;toast("No se pudo reproducir el archivo");return true;});player.prepareAsync();now();}catch(Exception e){toast("Formato de audio no compatible");}
    }
    void loadLyrics(Uri uri){
        lyricRequest++;
        try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException();String lrc=read(in,500_000);applyLyrics(lrc);}catch(Exception e){toast("No se pudieron leer las letras");}
    }
    void applyLyrics(String lrc){
        Pattern pattern=Pattern.compile("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?\\]");ArrayList<Line> parsed=new ArrayList<>();
            for(String s:lrc.split("\\r?\\n")){Matcher m=pattern.matcher(s);ArrayList<Long> stamps=new ArrayList<>();int end=0;while(m.find()){long ms=Long.parseLong(m.group(1))*60000+Long.parseLong(m.group(2))*1000;String f=m.group(3);if(f!=null)ms+=Long.parseLong((f+"000").substring(0,3));stamps.add(ms);end=m.end();}String words=s.substring(end).trim();if(!words.isEmpty())for(long ms:stamps)parsed.add(new Line(ms,words));}
            parsed.sort(Comparator.comparingLong(x->x.ms));if(parsed.isEmpty()){toast("No hay tiempos LRC válidos");return;}lyrics.clear();lyrics.addAll(parsed);now();
    }
    void now(){
        init("Ahora suena");LinearLayout card=col();card.setPadding(dp(18),dp(22),dp(18),dp(20));GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff70294e,0xff342342,0xff12131c});d.setCornerRadius(dp(24));card.setBackground(d);add(body,card);
        ImageView cover=new ImageView(this);cover.setScaleType(ImageView.ScaleType.CENTER_CROP);if(art!=null){cover.setImageBitmap(art);card.addView(cover,new LinearLayout.LayoutParams(-1,dp(230)));}else{TextView v=text("♫",72,WHITE,true);v.setGravity(Gravity.CENTER);v.setBackground(bg(0xff4a3158,20));card.addView(v,new LinearLayout.LayoutParams(-1,dp(170)));}
        gap(card,18);add(card,text(title,25,WHITE,true));gap(card,5);add(card,text(artist,17,0xfff3bac9,false));seek=new SeekBar(this);add(card,seek);clock=text("0:00 / 0:00",12,DIM,false);add(card,clock);seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean user){}public void onStartTrackingTouch(SeekBar s){dragging=true;}public void onStopTrackingTouch(SeekBar s){dragging=false;if(ready&&player!=null)player.seekTo(s.getProgress());}});
        gap(card,8);LinearLayout controls=row();TextView back=action("−10 s",()->skip(-10000)),forward=action("+10 s",()->skip(10000));playButton=action(ready&&player!=null&&player.isPlaying()?"Pausa":"Reproducir",()->{if(!ready||player==null){if(player==null)pick(1,"audio/*");else toast("Preparando audio…");return;}if(player.isPlaying())player.pause();else player.start();playButton.setText(player.isPlaying()?"Pausa":"Reproducir");});for(TextView v:new TextView[]{back,playButton,forward})controls.addView(v,new LinearLayout.LayoutParams(0,-2,1));add(card,controls);
        gap(body,20);add(body,text("Letras sincronizadas",23,WHITE,true));gap(body,10);add(body,action("Importar archivo LRC",()->pick(2,"*/*")));gap(body,8);add(body,action("Buscar letras sincronizadas",this::confirmLyrics));gap(body,14);
        lyricsScroll=new ScrollView(this);lyricsScroll.setFillViewport(true);lyricsList=col();lyricsList.setPadding(dp(10),dp(20),dp(10),dp(70));lyricsScroll.addView(lyricsList);body.addView(lyricsScroll,new LinearLayout.LayoutParams(-1,dp(350)));lyricViews.clear();
        if(lyrics.isEmpty())add(lyricsList,text("Añade letras con tiempos para verlas brillar al ritmo de tu canción.",21,DIM,true));else for(Line l:lyrics){TextView v=text(l.text,29,0xff81758f,true);v.setPadding(0,dp(10),0,dp(13));v.setOnClickListener(w->{if(ready&&player!=null)player.seekTo((int)l.ms);});add(lyricsList,v);lyricViews.add(v);}
    }
    void confirmLyrics(){
        if(!ready||player==null||album.isEmpty()||"Archivo del dispositivo".equals(artist)||"Audio local".equals(title)){toast("Se necesita una canción con título, artista, álbum y duración.");return;}
        new android.app.AlertDialog.Builder(this).setTitle("Buscar letras en LRCLIB")
            .setMessage("Se enviarán título, artista, álbum y duración a LRCLIB. Usa letras que tengas derecho a consultar. La disponibilidad y exactitud dependen del proveedor.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Buscar",(d,w)->fetchLyrics()).show();
    }
    void fetchLyrics(){
        if(!ready||player==null)return;
        final int a=audioGeneration,r=++lyricRequest;
        final String t=title,ar=artist,al=album; final int seconds=Math.round(player.getDuration()/1000f);
        toast("Buscando coincidencia exacta…");
        network.execute(()->{try{
            String query="track_name="+enc(t)+"&artist_name="+enc(ar)+"&album_name="+enc(al)+"&duration="+seconds;
            HttpURLConnection c=(HttpURLConnection)new URL("https://lrclib.net/api/get-cached?"+query).openConnection();
            c.setConnectTimeout(10000);c.setReadTimeout(12000);c.setRequestProperty("User-Agent","GoMusicNext/0.2 (https://github.com/giancarlopaul12-ux/GO-MUSICv)");c.setRequestProperty("Accept","application/json");
            JSONObject data;
            try {if(c.getResponseCode()!=200)throw new IOException("Sin coincidencia");try(InputStream in=c.getInputStream()){data=new JSONObject(read(in,500000));}}finally{c.disconnect();}
            String lrc=data.optString("syncedLyrics","");
            if(lrc.isEmpty()||"null".equals(lrc)||!t.equalsIgnoreCase(data.optString("trackName").trim())||!ar.equalsIgnoreCase(data.optString("artistName").trim())||!al.equalsIgnoreCase(data.optString("albumName").trim())||Math.abs(data.optDouble("duration",-1000)-seconds)>2)throw new IOException("No hay coincidencia fiable");
            ui.post(()->{if(a==audioGeneration&&r==lyricRequest&&!isFinishing()&&!isDestroyed()){applyLyrics(lrc);toast("Letras de LRCLIB");}});
        }catch(Exception ex){ui.post(()->{if(a==audioGeneration&&r==lyricRequest&&!isDestroyed())toast("No hay letras sincronizadas exactas disponibles. Puedes importar un LRC.");});}});
    }
    void skip(int delta){if(ready&&player!=null)player.seekTo(Math.max(0,Math.min(player.getDuration(),player.getCurrentPosition()+delta)));}
    String time(int ms){int s=Math.max(0,ms/1000);return String.format(Locale.US,"%d:%02d",s/60,s%60);}
    final Runnable ticker=new Runnable(){public void run(){if(ready&&player!=null){try{int p=player.getCurrentPosition(),dur=player.getDuration();if(seek!=null&&!dragging){seek.setMax(dur);seek.setProgress(p);}if(clock!=null)clock.setText(time(p)+" / "+time(dur));int ix=-1;for(int i=0;i<lyrics.size();i++){if(lyrics.get(i).ms<=p)ix=i;else break;}if(ix!=lyricIndex&&lyricsScroll!=null){lyricIndex=ix;for(int i=0;i<lyricViews.size();i++){TextView v=lyricViews.get(i);boolean active=i==ix;v.setTextColor(active?WHITE:0xff81758f);v.setShadowLayer(active?dp(9):0,0,0,active?0xffff77a5:Color.TRANSPARENT);v.animate().alpha(active?1f:.70f).setDuration(220).start();}if(ix>=0&&ix<lyricViews.size()){TextView v=lyricViews.get(ix);lyricsScroll.smoothScrollTo(0,Math.max(0,v.getTop()-dp(80)));}}}catch(Exception ignored){}}ui.postDelayed(this,150);}};
    @Override protected void onStart(){super.onStart();visible=true;}
    @Override protected void onStop(){super.onStop();visible=false;if(ready&&player!=null&&player.isPlaying())player.pause();}
    @Override protected void onDestroy(){ui.removeCallbacks(ticker);network.shutdownNow();if(player!=null)player.release();super.onDestroy();}
}
