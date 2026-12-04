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
    final ExecutorService folderWorker=Executors.newSingleThreadExecutor();
    boolean importingFolder=false;
    static final int FOLDER_LIMIT=1500;
    LinearLayout root,body,results,lyricsList;
    ScrollView page,lyricsScroll;
    TextView songLabel,clock,playButton,miniPlay;
    SeekBar seek;
    MediaPlayer player;
    boolean ready=false, dragging=false, visible=false;
    int audioGeneration=0;
    final ArrayList<Uri> queue=new ArrayList<>();
    final HashMap<String,JSONObject> onlineTracks=new HashMap<>();
    static final String AUDIUS="https://api.audius.co/v1/";
    static final String APP_NAME="GoMusicNext";
    final LinkedHashSet<String> favorites=new LinkedHashSet<>();
    final LinkedHashMap<String,ArrayList<String>> playlists=new LinkedHashMap<>();
    final ArrayList<String> history=new ArrayList<>();
    final HashMap<String,String> trackNames=new HashMap<>();
    int current=-1, repeat=0, resumePosition=0, volume=100;
    boolean shuffle=false, autoPlay=true;
    String screen="";
    long sleepDeadline=0;
    final Random random=new Random();
    int lyricRequest=0;
    String title="Sin canción", artist="Selecciona un archivo", album="";
    Bitmap art;
    int generation=0, lyricIndex=-1;
    long lastRequest=0;
    final ArrayList<Line> lyrics=new ArrayList<>();
    final ArrayList<TextView> lyricViews=new ArrayList<>();
    final LinkedHashMap<String,JSONObject> catalogCache=new LinkedHashMap<String,JSONObject>(32,.75f,true){protected boolean removeEldestEntry(Map.Entry<String,JSONObject> e){return size()>32;}};
    static class Line { final long ms; final String text; Line(long m,String s){ms=m;text=s;} }
    static class Track { String id,title,artist,album,releaseId,artistId,primaryName; int length; Track(String i,String t,String a,String b,String r,String aid,String name,int ms){id=i;title=t;artist=a;album=b;releaseId=r;artistId=aid;primaryName=name;length=ms;} }

    @Override public void onCreate(Bundle b){super.onCreate(b); restoreState(); home(); ui.post(ticker); if(current>=0&&current<queue.size()){autoPlay=false;loadAudio(queue.get(current));}}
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
        TextView v=text(label,15,WHITE,true);v.setPadding(dp(16),dp(14),dp(16),dp(14));v.setGravity(Gravity.CENTER);v.setMinHeight(dp(48));v.setBackground(bg(PANEL,16));v.setOnClickListener(w->r.run());return v;
    }
    void init(String heading){
        screen=heading; generation++; dragging=false; lyricsList=null;lyricsScroll=null;lyricViews.clear();lyricIndex=-1;seek=null;clock=null;playButton=null;
        root=col();root.setBackgroundColor(BG);setContentView(root);
        LinearLayout header=col();header.setPadding(dp(22),dp(20),dp(22),dp(16));
        add(header,text("GO  /  MUSIC NEXT",11,PINK,true));gap(header,8);add(header,text(heading,34,WHITE,true));add(root,header);
        page=new ScrollView(this);page.setFillViewport(true);body=col();body.setPadding(dp(20),dp(8),dp(20),dp(24));page.addView(body);root.addView(page,new LinearLayout.LayoutParams(-1,0,1));
        songLabel=text(title+"  •  "+artist,13,WHITE,true);songLabel.setPadding(dp(16),dp(13),dp(16),dp(13));songLabel.setBackground(bg(PANEL,12));songLabel.setOnClickListener(v->now());LinearLayout mini=row();mini.addView(songLabel,new LinearLayout.LayoutParams(0,-2,1));miniPlay=action(ready&&player!=null&&player.isPlaying()?"Ⅱ":"▶",()->{if(ready&&player!=null){if(player.isPlaying())player.pause();else player.start();initMiniRefresh();}else if(player==null){if(current>=0&&current<queue.size()&&isOnline(queue.get(current)))playIndex(current);else pick(1,"audio/*");}});miniPlay.setContentDescription("Reproducir o pausar");mini.addView(miniPlay,new LinearLayout.LayoutParams(dp(56),-2));add(root,mini);
        LinearLayout nav=row();nav.setPadding(dp(6),dp(8),dp(6),dp(8));
        String[] names={"Inicio","Buscar","Biblioteca","Ajustes"};Runnable[] runs={this::home,this::search,this::library,this::settings};
        for(int i=0;i<names.length;i++){final int j=i;TextView v=text(names[i],13,PINK,true);v.setGravity(Gravity.CENTER);v.setMinHeight(dp(48));v.setPadding(0,dp(13),0,dp(13));v.setOnClickListener(w->runs[j].run());nav.addView(v,new LinearLayout.LayoutParams(0,-2,1));}add(root,nav);
    }
    void home(){
        init("Escucha a tu manera");TextView hero=text("Tu música.\nTu mundo.",37,WHITE,true);hero.setPadding(dp(22),dp(35),dp(22),dp(35));
        GradientDrawable gradient=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff742a63,0xff32274b,0xff14141d});gradient.setCornerRadius(dp(24));hero.setBackground(gradient);add(body,hero);
        gap(body,24);add(body,text("Descubre artistas",22,WHITE,true));gap(body,8);
        add(body,text("Encuentra discografías comerciales y canales del artista con MusicBrainz y YouTube Data API v3. Escucha también canciones públicas de Audius.",15,DIM,false));gap(body,14);
        add(body,action("Buscar artistas y canciones oficiales",this::search));gap(body,10);add(body,action("Streaming independiente · Audius",this::searchOnline));gap(body,10);add(body,action("Abrir mi música",()->pick(1,"audio/*")));
        gap(body,24);add(body,text("Reproductor y letras",22,WHITE,true));gap(body,8);add(body,text("Importa una canción que tengas derecho a escuchar y su archivo LRC para probar el efecto de letras iluminadas.",15,DIM,false));
    }
    void library(){
        init("Biblioteca");
        add(body,action("Añadir canciones del dispositivo",()->pick(1,"audio/*")));gap(body,10);
        add(body,action("Importar carpeta de música (Soulseek / Nicotine+)",this::chooseMusicFolder));gap(body,10);
        String savedFolder=getSharedPreferences("library",MODE_PRIVATE).getString("music_folder","");if(!savedFolder.isEmpty()){add(body,action("Actualizar carpeta importada",()->scanMusicFolder(Uri.parse(savedFolder))));gap(body,10);}
        add(body,action("Cola de reproducción",this::queuePage));gap(body,10);
        add(body,action("Favoritos ("+favorites.size()+")",this::favoritesPage));gap(body,10);
        add(body,action("Playlists",this::playlistPage));gap(body,10);add(body,action("Historial",this::historyPage));gap(body,10);
        add(body,action("Abrir letras LRC",()->pick(2,"*/*")));gap(body,20);
        add(body,text("Canciones guardadas y cola",22,WHITE,true));gap(body,10);
        if(queue.isEmpty())add(body,text("Tu biblioteca está vacía. Añade canciones para empezar.",15,DIM,false));
        for(int j=0;j<queue.size();j++){final int n=j;add(body,action(trackName(queue.get(j)),()->playIndex(n)));gap(body,8);}
    }
    void pick(int code,String mime){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType(mime);i.addCategory(Intent.CATEGORY_OPENABLE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        if(code==1||code==3)i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
        startActivityForResult(i,code);
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK||data==null)return;
        if(request==4){
            Uri folder=data.getData();if(folder==null)return;
            try{getContentResolver().takePersistableUriPermission(folder,data.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(SecurityException e){toast("No se pudo conservar el acceso; elige otra carpeta.");return;}
            getSharedPreferences("library",MODE_PRIVATE).edit().putString("music_folder",folder.toString()).apply();
            scanMusicFolder(folder);return;
        }
        if(request==2){if(data.getData()!=null)loadLyrics(data.getData());return;}
        if(request!=1&&request!=3)return;
        ArrayList<Uri> selected=new ArrayList<>();
        if(data.getClipData()!=null){for(int j=0;j<data.getClipData().getItemCount();j++){Uri u=data.getClipData().getItemAt(j).getUri();if(u!=null)selected.add(u);}}
        else if(data.getData()!=null)selected.add(data.getData());
        int first=-1;
        for(Uri u:selected){
            try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(SecurityException ignored){}
            if(!queue.contains(u)){queue.add(u);trackNames.put(u.toString(),fileName(u));}
            if(first<0)first=queue.indexOf(u);
        }
        if(first>=0){saveState();if(request==1||current<0)playIndex(first);else queuePage();}
    }
    void chooseMusicFolder(){
        new android.app.AlertDialog.Builder(this)
            .setTitle("Importar música desde una carpeta")
            .setMessage("Selecciona una carpeta accesible en Android con música propia o archivos cuya reproducción esté autorizada. Si los tienes en Soulseek o Nicotine+, copia o sincroniza esos archivos al móvil primero. No se conectará a la red P2P ni se descargarán pistas.")
            .setNegativeButton("Cancelar",null)
            .setPositiveButton("Elegir carpeta",(d,w)->{
                try{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
                    startActivityForResult(i,4);
                }catch(Exception e){toast("El selector de carpetas no está disponible.");}
            }).show();
    }
    boolean isAudioDocument(String mime,String name){
        String lower=name.toLowerCase(Locale.ROOT);
        return (mime!=null&&mime.startsWith("audio/"))||lower.matches(".*\\.(mp3|flac|m4a|aac|ogg|opus|wav|wma|alac|aiff|aif|amr|m4b)$");
    }
    void scanMusicFolder(Uri tree){
        if(importingFolder){toast("Ya se está leyendo una carpeta.");return;}
        if(!"content".equals(tree.getScheme())||!android.provider.DocumentsContract.isTreeUri(tree)){toast("La carpeta no es válida.");return;}
        importingFolder=true;toast("Buscando archivos de audio…");
        folderWorker.execute(()->{
            LinkedHashMap<Uri,String> found=new LinkedHashMap<>();
            boolean truncated=false;int visited=0;
            try{
                String rootId=android.provider.DocumentsContract.getTreeDocumentId(tree);
                ArrayDeque<String> pending=new ArrayDeque<>();HashSet<String> dirs=new HashSet<>();pending.add(rootId);
                String[] columns={android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE};
                while(!pending.isEmpty()&&found.size()<FOLDER_LIMIT&&visited<10000&&!Thread.currentThread().isInterrupted()){
                    String dir=pending.removeFirst();if(!dirs.add(dir))continue;
                    Uri children=android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(tree,dir);
                    try(android.database.Cursor cursor=getContentResolver().query(children,columns,null,null,null)){
                        if(cursor==null)continue;
                        while(cursor.moveToNext()&&found.size()<FOLDER_LIMIT&&visited<10000&&!Thread.currentThread().isInterrupted()){
                            visited++;
                            String id=cursor.getString(0),name=cursor.getString(1),mime=cursor.getString(2);
                            if(id==null||name==null)continue;
                            if(android.provider.DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)){if(!dirs.contains(id))pending.addLast(id);}
                            else if(isAudioDocument(mime,name)){
                                Uri document=android.provider.DocumentsContract.buildDocumentUriUsingTree(tree,id);
                                found.put(document,name);
                            }
                        }
                    }
                }
                truncated=found.size()>=FOLDER_LIMIT||visited>=10000;
                final boolean limited=truncated;
                ui.post(()->{
                    importingFolder=false;if(isDestroyed()||isFinishing())return;
                    int added=0;
                    HashSet<Uri> existing=new HashSet<>(queue);
                    for(Map.Entry<Uri,String> entry:found.entrySet()){
                        if(existing.add(entry.getKey())){queue.add(entry.getKey());trackNames.put(entry.getKey().toString(),entry.getValue());added++;}
                    }
                    saveState();
                    if("Biblioteca".equals(screen))library();
                    toast(added+" archivos añadidos, "+found.size()+" encontrados"+(limited?". Límite de escaneo alcanzado.":"."));
                });
            }catch(Exception e){ui.post(()->{importingFolder=false;if(!isDestroyed())toast("No se pudo leer la carpeta. Comprueba los permisos y vuelve a elegirla.");});}
        });
    }
    String fileName(Uri u){
        try(android.database.Cursor c=getContentResolver().query(u,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst()){String n=c.getString(0);if(n!=null&&!n.isEmpty())return n;}}catch(Exception ignored){}
        return "Canción local";
    }
    String trackName(Uri u){String n=trackNames.get(u.toString());return n==null?fileName(u):n;}
    void playIndex(int index){if(index<0||index>=queue.size())return;current=index;resumePosition=0;autoPlay=true;loadAudio(queue.get(current));saveState();}
    void playUri(String value){Uri u=Uri.parse(value);if(!queue.contains(u))queue.add(u);playIndex(queue.indexOf(u));}
    void playlistPage(){
        init("Playlists");add(body,action("Crear playlist",this::createPlaylist));gap(body,12);
        if(playlists.isEmpty())add(body,text("Crea una playlist y añade canciones de tu dispositivo.",15,DIM,false));
        for(String name:playlists.keySet()){add(body,action(name+" · "+playlists.get(name).size()+" canciones",()->playlistDetail(name)));gap(body,8);}
    }
    void createPlaylist(){
        EditText field=new EditText(this);field.setSingleLine(true);field.setHint("Nombre de la playlist");
        android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this).setTitle("Crear playlist").setView(field).setNegativeButton("Cancelar",null).setPositiveButton("Crear",null).create();
        dialog.setOnShowListener(d->dialog.getButton(-1).setOnClickListener(v->{String name=field.getText().toString().trim();if(name.isEmpty()||playlists.containsKey(name)){field.setError("Usa un nombre nuevo");return;}playlists.put(name,new ArrayList<>());saveState();dialog.dismiss();playlistDetail(name);}));dialog.show();
    }
    void playlistDetail(String name){
        ArrayList<String> songs=playlists.get(name);if(songs==null){playlistPage();return;}
        init(name);add(body,action("Añadir canciones de la biblioteca",()->choosePlaylistSongs(name)));gap(body,10);
        add(body,action("Eliminar playlist",()->new android.app.AlertDialog.Builder(this).setTitle("Eliminar "+name).setMessage("No se eliminarán los archivos originales.").setNegativeButton("Cancelar",null).setPositiveButton("Eliminar playlist",(d,w)->{playlists.remove(name);saveState();playlistPage();}).show()));gap(body,12);
        if(songs.isEmpty())add(body,text("No hay canciones todavía.",15,DIM,false));
        for(String value:songs){add(body,action(trackName(Uri.parse(value)),()->playUri(value)));gap(body,8);}
    }
    void choosePlaylistSongs(String name){
        if(queue.isEmpty()){toast("Añade primero canciones a la biblioteca");return;}
        ArrayList<String> songs=playlists.get(name);if(songs==null)return;
        ArrayList<String> ids=new ArrayList<>();ArrayList<String> labels=new ArrayList<>();for(Uri u:queue){ids.add(u.toString());labels.add(trackName(u));}
        boolean[] checked=new boolean[ids.size()];for(int i=0;i<ids.size();i++)checked[i]=songs.contains(ids.get(i));
        new android.app.AlertDialog.Builder(this).setTitle("Seleccionar canciones").setMultiChoiceItems(labels.toArray(new String[0]),checked,(d,n,yes)->checked[n]=yes).setNegativeButton("Cancelar",null).setPositiveButton("Guardar",(d,w)->{songs.clear();for(int i=0;i<ids.size();i++)if(checked[i])songs.add(ids.get(i));saveState();playlistDetail(name);}).show();
    }
    void historyPage(){init("Historial");if(history.isEmpty())add(body,text("Todavía no hay reproducciones.",15,DIM,false));for(String value:history){add(body,action(trackName(Uri.parse(value)),()->playUri(value)));gap(body,8);}}

    String onlineOwner(Uri uri){JSONObject t=onlineTracks.get(uri.toString());JSONObject u=t==null?null:t.optJSONObject("user");return u==null?"":u.optString("id");}
    void advance(boolean completed){
        if(queue.isEmpty())return;
        if(completed&&repeat==1&&current>=0){player.seekTo(0);if(visible)player.start();return;}
        int next=current+1;
        if(current>=0&&current<queue.size()&&isOnline(queue.get(current))){
            String owner=onlineOwner(queue.get(current));ArrayList<Integer> eligible=new ArrayList<>();
            if(!owner.isEmpty())for(int i=0;i<queue.size();i++)if(owner.equals(onlineOwner(queue.get(i))))eligible.add(i);
            int pos=eligible.indexOf(current);if(pos<0)return;
            if(shuffle&&eligible.size()>1){int choice=random.nextInt(eligible.size()-1);if(choice>=pos)choice++;playIndex(eligible.get(choice));return;}
            if(pos+1<eligible.size()){playIndex(eligible.get(pos+1));return;}
            if(repeat==2&&!eligible.isEmpty()){playIndex(eligible.get(0));return;}initMiniRefresh();return;
        }
        if(shuffle&&queue.size()>1){next=random.nextInt(queue.size()-1);if(next>=current)next++;}
        if(next>=queue.size()){if(repeat==2)next=0;else{initMiniRefresh();return;}}
        playIndex(next);
    }
    void previous(){if(current<0)return;if(ready&&player.getCurrentPosition()>3000){player.seekTo(0);return;}if(isOnline(queue.get(current))){String owner=onlineOwner(queue.get(current));for(int i=current-1;i>=0;i--)if(!owner.isEmpty()&&owner.equals(onlineOwner(queue.get(i)))){playIndex(i);return;}if(ready)player.seekTo(0);return;}playIndex(Math.max(0,current-1));}
    void queuePage(){
        init("Cola");add(body,action("Añadir a la cola",()->pick(3,"audio/*")));gap(body,12);
        if(queue.isEmpty())add(body,text("No hay canciones en la cola.",16,DIM,false));
        for(int j=0;j<queue.size();j++){final int index=j;Uri u=queue.get(j);
            add(body,action((j==current?"▶  ":"")+trackName(u),()->playIndex(index)));
            LinearLayout buttons=row();
            for(TextView v:new TextView[]{action("↑",()->move(index,-1)),action("↓",()->move(index,1)),action("Quitar",()->remove(index))})buttons.addView(v,new LinearLayout.LayoutParams(0,-2,1));
            add(body,buttons);gap(body,10);
        }
    }
    void move(int index,int delta){int to=index+delta;if(to<0||to>=queue.size())return;Uri playing=current>=0&&current<queue.size()?queue.get(current):null;Collections.swap(queue,index,to);current=playing==null?-1:queue.indexOf(playing);saveState();queuePage();}
    void remove(int index){
        if(index<0||index>=queue.size())return;
        new android.app.AlertDialog.Builder(this).setTitle("Quitar de la cola").setMessage("El archivo original no se eliminará.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Quitar",(d,w)->{
                Uri playing=current>=0&&current<queue.size()?queue.get(current):null;Uri removed=queue.remove(index);
                if(removed.equals(playing)){audioGeneration++;lyricRequest++;if(player!=null){player.release();player=null;}ready=false;current=-1;title="Sin canción";artist="Selecciona un archivo";lyrics.clear();art=null;}
                else current=playing==null?-1:queue.indexOf(playing);
                saveState();queuePage();
            }).show();
    }
    void favoritesPage(){
        init("Favoritos");if(favorites.isEmpty())add(body,text("Marca el corazón de una canción para guardarla.",16,DIM,false));
        for(String value:favorites){Uri u=Uri.parse(value);add(body,action(trackName(u),()->{if(!queue.contains(u))queue.add(u);playIndex(queue.indexOf(u));}));gap(body,8);}
    }
    void toggleFavorite(){
        if(current<0||current>=queue.size()){toast("Selecciona una canción");return;}
        String id=queue.get(current).toString();if(favorites.remove(id))toast("Quitada de favoritos");else{favorites.add(id);toast("Guardada en favoritos");}saveState();now();
    }
    void settings(){
        init("Ajustes");
        add(body,text("Audio",22,WHITE,true));gap(body,10);add(body,text("Volumen del reproductor",16,WHITE,true));
        SeekBar vol=new SeekBar(this);vol.setMax(100);vol.setProgress(volume);add(body,vol);
        vol.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar v,int n,boolean user){volume=n;if(ready&&player!=null)player.setVolume(n/100f,n/100f);}public void onStartTrackingTouch(SeekBar v){}public void onStopTrackingTouch(SeekBar v){saveState();}});
        add(body,action("Temporizador de apagado",this::sleepTimer));gap(body,10);
        add(body,action("Aleatorio: "+(shuffle?"activado":"desactivado"),()->{shuffle=!shuffle;saveState();settings();}));gap(body,10);
        add(body,action("Repetir: "+repeatLabel(),()->{repeat=(repeat+1)%3;saveState();settings();}));
        gap(body,24);add(body,action("Configurar YouTube Data API v3",this::configureYoutube));gap(body,18);add(body,text("Acerca de Go Music Next",20,WHITE,true));gap(body,8);
        add(body,text("Versión de desarrollo. Audius, MusicBrainz, LRCLIB y reproducción oficial de vídeos de YouTube. La reproducción de audio comercial sin vídeo requiere una licencia y proveedor autorizado.",14,DIM,false));
    }
    String repeatLabel(){return repeat==1?"una canción":repeat==2?"toda la cola":"desactivado";}
    void sleepTimer(){
        String[] labels={"Desactivado","15 minutos","30 minutos","60 minutos"};
        int[] minutes={0,15,30,60};
        new android.app.AlertDialog.Builder(this).setTitle("Temporizador").setItems(labels,(d,n)->{sleepDeadline=minutes[n]==0?0:android.os.SystemClock.elapsedRealtime()+minutes[n]*60000L;toast(labels[n]);}).setNegativeButton("Cancelar",null).show();
    }
    void initMiniRefresh(){if(ready&&player!=null){boolean playing=player.isPlaying();if(playButton!=null)playButton.setText(playing?"Pausa":"Reproducir");if(miniPlay!=null)miniPlay.setText(playing?"Ⅱ":"▶");}}
    void saveState(){
        try{JSONArray q=new JSONArray();for(Uri u:queue)q.put(u.toString());JSONArray fav=new JSONArray();for(String v:favorites)fav.put(v);JSONObject names=new JSONObject(trackNames);JSONObject online=new JSONObject(onlineTracks);JSONObject lists=new JSONObject();for(Map.Entry<String,ArrayList<String>> e:playlists.entrySet())lists.put(e.getKey(),new JSONArray(e.getValue()));JSONArray recent=new JSONArray(history);
            int pos=ready&&player!=null?player.getCurrentPosition():resumePosition;
            getSharedPreferences("library",MODE_PRIVATE).edit().putString("queue",q.toString()).putString("favorites",fav.toString()).putString("names",names.toString()).putString("online",online.toString()).putString("playlists",lists.toString()).putString("history",recent.toString()).putInt("index",current).putInt("position",pos).putInt("repeat",repeat).putInt("volume",volume).putBoolean("shuffle",shuffle).apply();
        }catch(Exception ignored){}
    }
    void restoreState(){
        try{android.content.SharedPreferences p=getSharedPreferences("library",MODE_PRIVATE);JSONArray q=new JSONArray(p.getString("queue","[]"));for(int n=0;n<q.length();n++)queue.add(Uri.parse(q.getString(n)));JSONArray fav=new JSONArray(p.getString("favorites","[]"));for(int n=0;n<fav.length();n++)favorites.add(fav.getString(n));JSONObject online=new JSONObject(p.getString("online","{}"));Iterator<String> onlineKeys=online.keys();while(onlineKeys.hasNext()){String k=onlineKeys.next();JSONObject t=online.optJSONObject(k);if(t!=null&&isOnline(Uri.parse(k)))onlineTracks.put(k,t);}JSONObject names=new JSONObject(p.getString("names","{}"));Iterator<String> keys=names.keys();while(keys.hasNext()){String k=keys.next();trackNames.put(k,names.optString(k));}
            JSONObject lists=new JSONObject(p.getString("playlists","{}"));Iterator<String> listKeys=lists.keys();while(listKeys.hasNext()){String k=listKeys.next();JSONArray arr=lists.optJSONArray(k);ArrayList<String> items=new ArrayList<>();if(arr!=null)for(int i=0;i<arr.length();i++)items.add(arr.getString(i));playlists.put(k,items);}JSONArray recent=new JSONArray(p.getString("history","[]"));for(int i=0;i<recent.length();i++)history.add(recent.getString(i));
            current=p.getInt("index",-1);if(current<0||current>=queue.size())current=-1;resumePosition=p.getInt("position",0);repeat=Math.max(0,Math.min(2,p.getInt("repeat",0)));volume=Math.max(0,Math.min(100,p.getInt("volume",100)));shuffle=p.getBoolean("shuffle",false);
        }catch(Exception ignored){}
    }
    boolean validAudiusId(String id){return id!=null&&id.matches("[A-Za-z0-9]{1,64}");}
    Uri onlineUri(String id){return Uri.parse(AUDIUS+"tracks/"+id+"/stream?app_name="+APP_NAME+"&preview=false");}
    boolean isOnline(Uri u){return u!=null&&"https".equals(u.getScheme())&&"api.audius.co".equals(u.getHost())&&u.getPath()!=null&&u.getPath().matches("/v1/tracks/[A-Za-z0-9]{1,64}/stream");}
    JSONObject audius(String path)throws Exception{
        if(!path.startsWith("users/")&&!path.startsWith("tracks/"))throw new IOException("Ruta desconocida");
        String url=AUDIUS+path+(path.contains("?")?"&":"?")+"app_name="+APP_NAME;
        IOException last=null;
        for(int n=0;n<3;n++){
            HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(10000);c.setReadTimeout(15000);c.setRequestProperty("Accept","application/json");c.setRequestProperty("User-Agent","GoMusicNext/0.3");
            try{int status=c.getResponseCode();if(status==200){try(InputStream in=c.getInputStream()){return new JSONObject(read(in,4000000));}}
                if(status!=429&&status!=502&&status!=503&&status!=504)throw new IllegalStateException("HTTP "+status);
                last=new IOException("HTTP "+status);
            }catch(IOException e){last=e;}finally{c.disconnect();}
            if(n<2)Thread.sleep(1000L*(n+1));
        }
        throw last!=null?last:new IOException("Servicio no disponible");
    }
    void searchOnline(){
        init("Buscar online");
        EditText field=new EditText(this);field.setSingleLine(true);field.setHint("Nombre del artista");field.setTextColor(WHITE);field.setHintTextColor(DIM);field.setPadding(dp(16),dp(14),dp(16),dp(14));field.setBackground(bg(PANEL,14));field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);add(body,field);gap(body,10);
        Runnable go=()->{String name=field.getText().toString().trim();if(name.length()<2){toast("Escribe al menos dos letras");return;}onlineArtists(name);};
        add(body,action("Buscar artistas en Audius",go));field.setOnEditorActionListener((v,a,e)->{if(a==EditorInfo.IME_ACTION_SEARCH){go.run();return true;}return false;});
        gap(body,8);add(body,action("Catálogo general (sin streaming)",this::search));gap(body,16);results=col();add(body,results);add(results,text("Solo perfiles verificados. Las canciones dependen de los permisos del artista.",15,DIM,false));
    }
    void onlineArtists(String q){
        final int g=++generation;results.removeAllViews();add(results,text("Buscando perfiles verificados…",15,DIM,false));
        network.execute(()->{try{
            JSONArray data=audius("users/search?query="+enc(q)+"&limit=30").optJSONArray("data");
            ArrayList<JSONObject> artists=new ArrayList<>();HashSet<String> seen=new HashSet<>();
            if(data!=null)for(int i=0;i<data.length();i++){JSONObject u=data.optJSONObject(i);if(u!=null&&u.optBoolean("is_verified",false)&&validAudiusId(u.optString("id"))&&seen.add(u.optString("id")))artists.add(u);}
            ui.post(()->{if(g!=generation||isDestroyed())return;results.removeAllViews();
                if(artists.isEmpty()){add(results,text("No hay perfiles verificados disponibles para esta búsqueda en Audius.",15,DIM,false));gap(results,10);add(results,action("Buscar discografía en MusicBrainz",this::search));return;}
                for(JSONObject u:artists){String id=u.optString("id"),name=u.optString("name"),handle=u.optString("handle");add(results,action(name+"  ✓  @"+handle,()->onlineArtistPage(id,name,0)));gap(results,8);}
            });
        }catch(Exception e){ui.post(()->{if(g!=generation||isDestroyed())return;results.removeAllViews();add(results,text("No se pudo conectar a Audius.",15,DIM,false));add(results,action("Reintentar",()->onlineArtists(q)));});}});
    }
    boolean publicTrack(JSONObject t,String owner){
        if(t==null||!validAudiusId(t.optString("id")))return false;
        JSONObject u=t.optJSONObject("user");
        if(u==null||!owner.equals(u.optString("id"))||!u.optBoolean("is_verified",false))return false;
        JSONObject access=t.optJSONObject("access");
        if(!(t.optBoolean("is_streamable",false)||(access!=null&&access.optBoolean("stream",false)))||(access!=null&&!access.optBoolean("stream",false))||t.optBoolean("is_stream_gated",false)||t.optBoolean("is_unlisted",false)||t.optBoolean("is_delete",false)||t.optBoolean("is_cover",false))return false;
        if(t.has("is_available")&&!t.optBoolean("is_available",false))return false;
        if(t.optBoolean("is_scheduled_release",false))return false;
        if(!t.optString("cover_original_song_title","").isEmpty()&&!t.isNull("cover_original_song_title"))return false;
        JSONArray allowed=t.optJSONArray("allowed_api_keys"),authorities=t.optJSONArray("access_authorities");
        if((allowed!=null&&allowed.length()>0)||(authorities!=null&&authorities.length()>0))return false;
        JSONObject remix=t.optJSONObject("remix_of");if(remix!=null){JSONArray originals=remix.optJSONArray("tracks");if(originals!=null&&originals.length()>0)return false;}
        if(t.has("stream_conditions")&&!t.isNull("stream_conditions")){JSONObject c=t.optJSONObject("stream_conditions");if(c==null||c.length()>0)return false;}
        return true;
    }
    void onlineArtistPage(String id,String name,int offset){
        if(!validAudiusId(id))return;
        init(name);final int g=generation;add(body,action("← Buscar artistas",this::searchOnline));gap(body,12);add(body,text("Canciones online",23,WHITE,true));gap(body,8);add(body,text("Audius · perfil verificado · solo pistas públicas disponibles",14,DIM,false));gap(body,12);results=col();add(body,results);add(results,text("Cargando canciones…",15,DIM,false));
        network.execute(()->{try{
            JSONArray raw=audius("users/"+id+"/tracks?limit=50&offset="+offset).optJSONArray("data");
            ArrayList<JSONObject> found=new ArrayList<>();HashSet<String> seen=new HashSet<>();
            if(raw!=null)for(int i=0;i<raw.length();i++){JSONObject t=raw.optJSONObject(i);if(publicTrack(t,id)&&seen.add(t.optString("id")))found.add(t);}
            ui.post(()->{if(g!=generation||isDestroyed())return;results.removeAllViews();
                if(found.isEmpty())add(results,text("No hay pistas públicas reproducibles en esta página.",15,DIM,false));
                for(JSONObject t:found){String tid=t.optString("id");add(results,action("▶  "+t.optString("title")+" — "+name,()->queueOnline(found,t)));gap(results,8);}
                if(offset>0)add(results,action("Página anterior",()->onlineArtistPage(id,name,Math.max(0,offset-50))));
                if(raw!=null&&raw.length()>=50)add(results,action("Más canciones",()->onlineArtistPage(id,name,offset+50)));
            });
        }catch(Exception e){ui.post(()->{if(g!=generation||isDestroyed())return;results.removeAllViews();add(results,text("No se pudo cargar la lista de canciones.",15,DIM,false));add(results,action("Reintentar",()->onlineArtistPage(id,name,offset)));});}});
    }
    void queueOnline(ArrayList<JSONObject> tracks,JSONObject selected){
        for(JSONObject t:tracks){Uri u=onlineUri(t.optString("id"));String key=u.toString();onlineTracks.put(key,t);JSONObject owner=t.optJSONObject("user");trackNames.put(key,t.optString("title")+" — "+(owner==null?"":owner.optString("name")));if(!queue.contains(u))queue.add(u);}
        saveState();playIndex(queue.indexOf(onlineUri(selected.optString("id"))));
    }
    void loadOnlineAudio(Uri u){
        JSONObject record=onlineTracks.get(u.toString());if(record==null){toast("Vuelve a buscar la canción online");return;}
        JSONObject owner=record.optJSONObject("user");String ownerId=owner==null?"":owner.optString("id");
        if(!publicTrack(record,ownerId)){toast("Canción no disponible");return;}
        audioGeneration++;lyricRequest++;final int token=audioGeneration;if(player!=null){player.release();player=null;}ready=false;lyrics.clear();art=null;
        title=record.optString("title");artist=owner.optString("name");JSONObject release=record.optJSONObject("album_backlink");album=release==null?"":release.optString("playlist_name");now();toast("Conectando con Audius…");
        network.execute(()->{try{
            String tid=record.optString("id");JSONObject response=audius("tracks/"+tid);
            JSONObject updated=response.optJSONObject("data");JSONArray fresh=response.optJSONArray("data");
            if(updated==null&&fresh!=null&&fresh.length()>0)updated=fresh.optJSONObject(0);
            if(!publicTrack(updated,ownerId)||!tid.equals(updated.optString("id")))throw new IOException("Acceso restringido");
            final JSONObject validated=updated;
            ui.post(()->{if(token!=audioGeneration||isDestroyed())return;onlineTracks.put(u.toString(),validated);startOnlinePlayer(u,token);loadOnlineArtwork(validated,token);});
        }catch(Exception e){ui.post(()->{if(token==audioGeneration&&!isDestroyed())toast("La pista ya no está disponible o requiere autorización.");});}});
    }
    void loadOnlineArtwork(JSONObject record,int token){
        JSONObject artwork=record.optJSONObject("artwork");if(artwork==null)return;
        String address=artwork.optString("480x480");if(!address.startsWith("https://"))return;
        network.execute(()->{try{
            HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();c.setConnectTimeout(6000);c.setReadTimeout(8000);
            try{if(c.getResponseCode()!=200)return;try(InputStream in=c.getInputStream()){Bitmap image=BitmapFactory.decodeStream(in);if(image!=null)ui.post(()->{if(token==audioGeneration&&!isDestroyed()){art=image;if("Ahora suena".equals(screen))now();}});}}finally{c.disconnect();}
        }catch(Exception ignored){}});
    }
    void startOnlinePlayer(Uri uri,int token){
        try{
            player=new MediaPlayer();player.setAudioAttributes(new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build());
            player.setDataSource(uri.toString());
            player.setOnPreparedListener(p->{if(p!=player||token!=audioGeneration)return;ready=true;p.setVolume(volume/100f,volume/100f);if(resumePosition>0){p.seekTo(Math.min(resumePosition,p.getDuration()));resumePosition=0;}if(visible&&autoPlay){p.start();String key=uri.toString();history.remove(key);history.add(0,key);while(history.size()>100)history.remove(history.size()-1);}saveState();now();});
            player.setOnCompletionListener(p->{if(p==player)advance(true);});
            player.setOnErrorListener((p,w,x)->{if(p==player){ready=false;p.release();player=null;toast("No se pudo reproducir esta pista online. Selecciónala otra vez para reintentar.");}return true;});player.prepareAsync();
        }catch(Exception e){if(player!=null){player.release();player=null;}ready=false;toast("Error al iniciar la reproducción online");}
    }
    void search(){
        init("Buscar");EditText field=new EditText(this);field.setSingleLine(true);field.setHint("Nombre del artista");field.setTextColor(WHITE);field.setHintTextColor(DIM);field.setTextSize(17);field.setPadding(dp(16),dp(14),dp(16),dp(14));field.setBackground(bg(PANEL,14));field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);add(body,field);gap(body,10);
        results=col();Runnable go=()->{String q=field.getText().toString().trim();if(q.length()<2){toast("Escribe al menos dos letras");return;}searchArtist(q);};
        add(body,action("Buscar artistas",go));field.setOnEditorActionListener((v,a,e)->{if(a==EditorInfo.IME_ACTION_SEARCH){go.run();return true;}return false;});
        gap(body,8);add(body,action("Escuchar en Audius",this::searchOnline));gap(body,18);add(body,results);add(results,text("Selecciona el artista exacto para evitar canciones ajenas.",14,DIM,false));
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
        add(body,action("Abrir canal del artista en YouTube Music",()->openArtistChannel(id,name)));gap(body,10);add(body,text("Grabaciones oficiales",23,WHITE,true));gap(body,8);add(body,text("Solo resultados con el identificador de este artista en sus créditos. MusicBrainz · página "+(offset/50+1),14,DIM,false));gap(body,12);results=col();add(body,results);add(results,text("Cargando canciones…",15,DIM,false));
        network.execute(()->{try{
            JSONObject json=get("recording/?query="+enc("arid:"+id+" AND status:official")+"&limit=50&offset="+offset+"&fmt=json");
            JSONArray items=json.optJSONArray("recordings");ArrayList<Track> found=new ArrayList<>();HashSet<String> seen=new HashSet<>();int total=json.optInt("count");
            if(items!=null)for(int j=0;j<items.length();j++){JSONObject x=items.optJSONObject(j);if(x==null)continue;
                JSONArray credits=x.optJSONArray("artist-credit");boolean matches=false;StringBuilder a=new StringBuilder();
                if(credits!=null)for(int k=0;k<credits.length();k++){JSONObject c=credits.optJSONObject(k);if(c==null)continue;JSONObject ar=c.optJSONObject("artist");if(ar==null)continue;if(id.equals(ar.optString("id")))matches=true;a.append(c.optString("name",ar.optString("name"))).append(c.optString("joinphrase"));}
                if(!matches)continue;JSONArray releases=x.optJSONArray("releases");String rel="",releaseId="";
                if(releases!=null)for(int k=0;k<releases.length();k++){JSONObject r=releases.optJSONObject(k);if(r!=null&&"Official".equalsIgnoreCase(r.optString("status"))){rel=r.optString("title");releaseId=r.optString("id");break;}}
                String rid=x.optString("id");if(rel.isEmpty()||rid.isEmpty()||!seen.add(rid))continue;found.add(new Track(rid,x.optString("title"),a.toString(),rel,releaseId,id,name,x.optInt("length",0)));
            }
            ui.post(()->{if(g!=generation)return;results.removeAllViews();if(found.isEmpty())add(results,text("No hay grabaciones oficiales verificables en esta página.",16,DIM,false));
                for(Track t:found){LinearLayout card=row();card.setPadding(dp(12),dp(12),dp(12),dp(12));card.setBackground(bg(PANEL,12));TextView icon=text("♫",25,PINK,true);icon.setGravity(Gravity.CENTER);card.addView(icon,new LinearLayout.LayoutParams(dp(42),dp(42)));LinearLayout details=col();add(details,text(t.title,16,WHITE,true));gap(details,5);add(details,text(t.artist+" · "+t.album,12,DIM,false));card.addView(details,new LinearLayout.LayoutParams(0,-2,1));card.setOnClickListener(v->track(t));add(results,card);gap(results,8);}
                if(offset>0)add(results,action("Página anterior",()->artistPage(id,name,Math.max(0,offset-50))));if(total>offset+50){gap(results,8);add(results,action("Más canciones",()->artistPage(id,name,offset+50)));}
            });
        }catch(Exception e){failure(g,"No se pudo cargar la discografía. Inténtalo otra vez.");}});
    }
    void track(Track t){
        init(t.title);final int g=generation;ImageView artwork=new ImageView(this);artwork.setScaleType(ImageView.ScaleType.CENTER_CROP);artwork.setBackground(bg(PANEL,18));artwork.setContentDescription("Carátula del lanzamiento");body.addView(artwork,new LinearLayout.LayoutParams(-1,dp(230)));gap(body,16);loadReleaseArt(t.releaseId,artwork,g);add(body,text(t.artist,22,PINK,true));gap(body,12);add(body,text(t.album,16,DIM,false));gap(body,24);
        add(body,text("Grabación catalogada como oficial. Busca el vídeo de esta canción únicamente en los canales vinculados al artista.",16,WHITE,false));gap(body,16);
        add(body,action("▶ Reproducir en YouTube",()->findOfficialVideo(t)));gap(body,10);
        add(body,action("Ver ficha en MusicBrainz",()->open("https://musicbrainz.org/recording/"+t.id)));gap(body,10);
        add(body,action("Buscar en Apple Music",()->open("https://music.apple.com/pe/search?term="+enc(t.artist+" "+t.title))));gap(body,10);
        add(body,action("Reproducir mi archivo local",()->pick(1,"audio/*")));
    }
    String youtubeKey(){return getSharedPreferences("provider",MODE_PRIVATE).getString("youtube_key","");}
    void configureYoutube(){
        EditText field=new EditText(this);field.setSingleLine(true);field.setHint("Clave de YouTube Data API v3");field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);field.setText(youtubeKey());
        new android.app.AlertDialog.Builder(this).setTitle("YouTube Data API v3").setMessage("Activa YouTube Data API v3 en tu proyecto de Google Cloud. Usa una clave propia restringida a la API y a esta app Android. Se guarda solo en tu dispositivo. YouTube reproduce vídeos con sus reglas, anuncios y restricciones.")
            .setView(field).setNegativeButton("Cancelar",null).setNeutralButton("Google Cloud",(d,w)->open("https://console.cloud.google.com/apis/library/youtube.googleapis.com")).setPositiveButton("Guardar",(d,w)->{getSharedPreferences("provider",MODE_PRIVATE).edit().putString("youtube_key",field.getText().toString().trim()).apply();toast("Configuración guardada");}).show();
    }
    JSONObject yt(String path)throws Exception{
        if(!path.startsWith("channels?")&&!path.startsWith("search?")&&!path.startsWith("videos?"))throw new IOException("Ruta incorrecta");
        String key=youtubeKey();if(key.isEmpty())throw new IOException("Falta la clave");
        HttpURLConnection c=(HttpURLConnection)new URL("https://www.googleapis.com/youtube/v3/"+path+"&key="+enc(key)).openConnection();
        c.setConnectTimeout(10000);c.setReadTimeout(15000);c.setRequestProperty("Accept","application/json");
        c.setRequestProperty("X-Android-Package",getPackageName());
        try{
            android.content.pm.PackageInfo info=getPackageManager().getPackageInfo(getPackageName(),android.content.pm.PackageManager.GET_SIGNATURES);
            if(info.signatures!=null&&info.signatures.length>0){byte[] digest=java.security.MessageDigest.getInstance("SHA-1").digest(info.signatures[0].toByteArray());StringBuilder hex=new StringBuilder();for(byte v:digest)hex.append(String.format(Locale.US,"%02X",v&255));c.setRequestProperty("X-Android-Cert",hex.toString());}
        }catch(Exception ignored){}
        try{int status=c.getResponseCode();if(status!=200)throw new IOException("YouTube HTTP "+status);try(InputStream in=c.getInputStream()){return new JSONObject(read(in,4000000));}}finally{c.disconnect();}
    }
    boolean mbid(String id){return id!=null&&id.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");}
    boolean channelId(String id){return id!=null&&id.matches("UC[A-Za-z0-9_-]{22}");}
    boolean videoId(String id){return id!=null&&id.matches("[A-Za-z0-9_-]{11}");}
    boolean youtubeHost(String host){return "youtube.com".equals(host)||"www.youtube.com".equals(host)||"music.youtube.com".equals(host)||"m.youtube.com".equals(host);}
    ArrayList<Uri> artistChannels(String artistId)throws Exception{
        if(!mbid(artistId))throw new IOException("Artista desconocido");
        JSONArray rel=get("artist/"+artistId+"?inc=url-rels&fmt=json").optJSONArray("relations");
        ArrayList<Uri> found=new ArrayList<>();
        if(rel!=null)for(int i=0;i<rel.length();i++){
            JSONObject r=rel.optJSONObject(i);if(r==null||r.optBoolean("ended",false))continue;
            String type=r.optString("type-id");
            if(!type.equals("6a540e5b-58c6-4192-b6ba-dbc71ec8fcf0")&&!type.equals("631712a0-7525-42ba-b7a3-605aa7a238c4")&&!type.equals("d86c9450-b6d0-4760-a275-e7547495b48b"))continue;
            JSONObject link=r.optJSONObject("url");if(link==null)continue;Uri u=Uri.parse(link.optString("resource"));
            if(!"https".equals(u.getScheme())||!youtubeHost(u.getHost()))continue;
            List<String> p=u.getPathSegments();
            if((p.size()==2&&"channel".equals(p.get(0))&&channelId(p.get(1)))||(p.size()==1&&p.get(0).startsWith("@"))||(p.size()==2&&"user".equals(p.get(0)))){
                if(!found.contains(u))found.add(u);
            }
        }
        return found;
    }
    void openArtistChannel(String artistId,String name){
        final int g=generation;toast("Consultando canales vinculados…");
        network.execute(()->{try{ArrayList<Uri> channels=artistChannels(artistId);ui.post(()->{
            if(g!=generation||isDestroyed())return;
            if(channels.isEmpty()){toast("No se encontró un canal vinculado a este artista.");return;}
            String[] names=new String[channels.size()];for(int j=0;j<names.length;j++)names[j]=channels.get(j).toString();
            new android.app.AlertDialog.Builder(this).setTitle("Canales vinculados a "+name).setItems(names,(d,i)->open(channels.get(i).toString())).setNegativeButton("Cancelar",null).show();
        });}catch(Exception e){ui.post(()->{if(g==generation&&!isDestroyed())toast("No se pudo comprobar el canal.");});}});
    }
    LinkedHashSet<String> resolveChannels(String artistId)throws Exception{
        LinkedHashSet<String> channels=new LinkedHashSet<>();
        for(Uri u:artistChannels(artistId)){
            List<String> p=u.getPathSegments();if(p.size()==2&&"channel".equals(p.get(0))){channels.add(p.get(1));continue;}
            String parameter=p.size()==1?"forHandle="+enc(p.get(0)):"forUsername="+enc(p.get(1));
            JSONArray arr=yt("channels?part=id&"+parameter).optJSONArray("items");
            if(arr!=null)for(int j=0;j<arr.length();j++){JSONObject c=arr.optJSONObject(j);if(c!=null&&channelId(c.optString("id")))channels.add(c.optString("id"));}
        }
        return channels;
    }
    String musicTitle(String raw){
        String n=java.text.Normalizer.normalize(raw,java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT);
        n=n.replaceAll("\\s*[\\[(]\\s*(official (music )?video|official audio|official lyric video|video oficial|audio oficial|lyric video|visualizer|letra oficial)\\s*[\\])]\\s*$","");
        return n.replaceAll("[^\\p{L}\\p{N}]+"," ").trim().replaceAll("\\s+"," ");
    }
    long videoSeconds(String iso){
        Matcher m=Pattern.compile("^P(?:(\\d+)D)?T(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?$").matcher(iso);
        if(!m.matches())return -1;
        long result=0;long[] units={86400,3600,60,1};
        try{for(int i=1;i<=4;i++)if(m.group(i)!=null)result+=Long.parseLong(m.group(i))*units[i-1];return result;}catch(NumberFormatException e){return -1;}
    }
    boolean matchingTitle(String raw,Track t){
        String title=musicTitle(t.title),actual=musicTitle(raw);
        if(title.isEmpty())return false;
        if(actual.equals(title))return true;
        String artist=musicTitle(t.primaryName),credit=musicTitle(t.artist);
        return actual.equals(artist+" "+title)||actual.equals(credit+" "+title)||actual.equals(title+" "+artist)||actual.equals(title+" "+credit);
    }
    void findOfficialVideo(Track t){
        if(youtubeKey().isEmpty()){findLinkedVideo(t);return;}
        final int g=generation;toast("Comprobando canción y canal…");
        network.execute(()->{try{
            LinkedHashSet<String> channels=resolveChannels(t.artistId);
            LinkedHashSet<String> candidates=new LinkedHashSet<>();
            if(mbid(t.id)){
                JSONArray rel=get("recording/"+t.id+"?inc=url-rels&fmt=json").optJSONArray("relations");
                if(rel!=null)for(int j=0;j<rel.length();j++){JSONObject r=rel.optJSONObject(j);JSONObject link=r==null?null:r.optJSONObject("url");if(link==null)continue;Uri u=Uri.parse(link.optString("resource"));String id=null;
                    if("https".equals(u.getScheme())&&youtubeHost(u.getHost())&&"/watch".equals(u.getPath()))id=u.getQueryParameter("v");
                    if("https".equals(u.getScheme())&&"youtu.be".equals(u.getHost()))id=u.getLastPathSegment();
                    if(videoId(id))candidates.add(id);
                }
            }
            int checked=0;
            for(String channel:channels){
                if(checked++>=5||candidates.size()>=45)break;
                JSONObject response=yt("search?part=snippet&type=video&videoCategoryId=10&maxResults=8&regionCode=PE&channelId="+enc(channel)+"&q="+enc(t.title));
                JSONArray items=response.optJSONArray("items");if(items!=null)for(int j=0;j<items.length();j++){JSONObject item=items.optJSONObject(j);JSONObject id=item==null?null:item.optJSONObject("id");if(id!=null&&videoId(id.optString("videoId")))candidates.add(id.optString("videoId"));}
            }
            String chosen=null;boolean embedded=false;
            if(!channels.isEmpty()&&!candidates.isEmpty()){
                ArrayList<String> ids=new ArrayList<>(candidates);if(ids.size()>50)ids=new ArrayList<>(ids.subList(0,50));
                JSONArray videos=yt("videos?part=snippet,contentDetails,status&id="+enc(android.text.TextUtils.join(",",ids))).optJSONArray("items");
                if(videos!=null)for(int j=0;j<videos.length();j++){
                    JSONObject v=videos.optJSONObject(j);if(v==null)continue;JSONObject sn=v.optJSONObject("snippet"),cd=v.optJSONObject("contentDetails"),st=v.optJSONObject("status");
                    if(sn==null||cd==null||st==null||!channels.contains(sn.optString("channelId"))||!"10".equals(sn.optString("categoryId"))||!"public".equals(st.optString("privacyStatus"))||!cd.optBoolean("licensedContent",false)||!matchingTitle(sn.optString("title"),t))continue;
                    if(t.length>0){long seconds=videoSeconds(cd.optString("duration"));if(seconds<0||Math.abs(seconds*1000-t.length)>12000)continue;}
                    JSONObject region=cd.optJSONObject("regionRestriction");if(region!=null){JSONArray blocked=region.optJSONArray("blocked"),allowed=region.optJSONArray("allowed");if((blocked!=null&&blocked.toString().contains("\"PE\""))||(allowed!=null&&!allowed.toString().contains("\"PE\"")))continue;}
                    if(videoId(v.optString("id"))){chosen=v.optString("id");embedded=st.optBoolean("embeddable",false);break;}
                }
            }
            final String video=chosen;final boolean canEmbed=embedded;
            ui.post(()->{if(g!=generation||isDestroyed())return;if(video==null){new android.app.AlertDialog.Builder(this).setTitle("Sin coincidencia segura").setMessage("No encontramos una versión con título, canal y licencia compatibles. No se reproducirá una canción distinta.").setNegativeButton("Cerrar",null).setPositiveButton("Ver canales", (d,w)->openArtistChannel(t.artistId,t.primaryName)).show();}else showYoutubeVideo(t,video,canEmbed);});
        }catch(Exception e){ui.post(()->{if(g==generation&&!isDestroyed())new android.app.AlertDialog.Builder(this).setTitle("No se pudo consultar YouTube").setMessage("Revisa la clave, la cuota y tu conexión. No se ha seleccionado un vídeo alternativo sin verificar.").setNegativeButton("Cerrar",null).setPositiveButton("Configurar",(d,w)->configureYoutube()).show();});}});
    }
    String channelIdentity(Uri u){
        if(!"https".equals(u.getScheme())||!youtubeHost(u.getHost()))return "";
        List<String> p=u.getPathSegments();
        if(p.size()==2&&"channel".equals(p.get(0))&&channelId(p.get(1)))return "id:"+p.get(1);
        if(p.size()==1&&p.get(0).startsWith("@"))return "handle:"+p.get(0).toLowerCase(Locale.ROOT);
        if(p.size()==2&&"user".equals(p.get(0)))return "user:"+p.get(1).toLowerCase(Locale.ROOT);
        return "";
    }
    void findLinkedVideo(Track t){
        final int g=generation;toast("Buscando enlace oficial de la grabación…");
        network.execute(()->{String found=null;try{
            HashSet<String> authors=new HashSet<>();
            for(Uri u:artistChannels(t.artistId)){String k=channelIdentity(u);if(!k.isEmpty())authors.add(k);}
            if(!authors.isEmpty()&&mbid(t.id)){
                JSONArray rel=get("recording/"+t.id+"?inc=url-rels&fmt=json").optJSONArray("relations");
                if(rel!=null)for(int i=0;i<rel.length();i++){
                    JSONObject r=rel.optJSONObject(i);if(r==null||r.optBoolean("ended",false))continue;
                    JSONObject link=r.optJSONObject("url");if(link==null)continue;
                    Uri u=Uri.parse(link.optString("resource"));String id=null;
                    if("https".equals(u.getScheme())&&youtubeHost(u.getHost())&&"/watch".equals(u.getPath()))id=u.getQueryParameter("v");
                    if("https".equals(u.getScheme())&&"youtu.be".equals(u.getHost()))id=u.getLastPathSegment();
                    if(!videoId(id))continue;
                    HttpURLConnection c=(HttpURLConnection)new URL("https://www.youtube.com/oembed?format=json&url="+enc("https://www.youtube.com/watch?v="+id)).openConnection();
                    c.setConnectTimeout(6000);c.setReadTimeout(8000);c.setRequestProperty("Accept","application/json");
                    try{if(c.getResponseCode()!=200)continue;try(InputStream in=c.getInputStream()){
                        JSONObject data=new JSONObject(read(in,1000000));
                        if("YouTube".equals(data.optString("provider_name"))&&"video".equals(data.optString("type"))&&authors.contains(channelIdentity(Uri.parse(data.optString("author_url"))))&&matchingTitle(data.optString("title"),t)){found=id;break;}
                    }}finally{c.disconnect();}
                }
            }
        }catch(Exception ignored){}
        final String video=found;
        ui.post(()->{if(g!=generation||isDestroyed())return;
            if(video!=null){showYoutubeVideo(t,video,true);return;}
            new android.app.AlertDialog.Builder(this).setTitle("No hay enlace confirmado").setMessage("Activa YouTube Data API v3 para ampliar la búsqueda dentro de los canales vinculados. Sin clave solo se reproducen los enlaces directos de MusicBrainz cuyo canal y título coinciden.").setNegativeButton("Cerrar",null).setNeutralButton("Ver canal",(d,w)->openArtistChannel(t.artistId,t.primaryName)).setPositiveButton("Configurar API",(d,w)->configureYoutube()).show();
        });});
    }
    void showYoutubeVideo(Track t,String id,boolean embeddable){
        if(!videoId(id))return;
        if(player!=null&&ready&&player.isPlaying()){player.pause();initMiniRefresh();}
        if(embeddable){
            Intent i=new Intent(this,YoutubeActivity.class);i.putExtra("video",id);i.putExtra("title",t.title);i.putExtra("artist",t.artist);startActivity(i);
        }else new android.app.AlertDialog.Builder(this).setTitle(t.title).setMessage(t.artist+"\nYouTube no permite insertar este vídeo. Puedes abrirlo en su reproductor oficial.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Abrir YouTube",(d,w)->open("https://www.youtube.com/watch?v="+id)).show();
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
        if(isOnline(uri)){loadOnlineAudio(uri);return;}
        audioGeneration++; lyricRequest++; if(player!=null){player.release();player=null;}ready=false;lyrics.clear();art=null;title="Audio local";artist="Archivo del dispositivo";album="";
        MediaMetadataRetriever meta=new MediaMetadataRetriever();
        try{meta.setDataSource(this,uri);String t=meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),a=meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),b=meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM);if(t!=null&&!t.isEmpty())title=t;if(a!=null&&!a.isEmpty())artist=a;if(b!=null)album=b;byte[] cover=meta.getEmbeddedPicture();if(cover!=null){BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=2;art=BitmapFactory.decodeByteArray(cover,0,cover.length,opts);}}catch(Exception ignored){}finally{try{meta.release();}catch(Exception ignored){}}
        try{player=new MediaPlayer();player.setDataSource(this,uri);player.setOnPreparedListener(p->{if(p!=player)return;ready=true;p.setVolume(volume/100f,volume/100f);if(resumePosition>0){p.seekTo(Math.min(resumePosition,p.getDuration()));resumePosition=0;}if(visible&&autoPlay){p.start();String key=uri.toString();history.remove(key);history.add(0,key);while(history.size()>100)history.remove(history.size()-1);}trackNames.put(uri.toString(),title+" — "+artist);saveState();if(autoPlay)now();else home();});player.setOnCompletionListener(p->{if(p==player)advance(true);});player.setOnErrorListener((p,w,x)->{ready=false;toast("No se pudo reproducir el archivo");return true;});player.prepareAsync();now();}catch(Exception e){if(player!=null){player.release();player=null;}ready=false;toast("Formato de audio no compatible");}
    }
    void loadLyrics(Uri uri){
        lyricRequest++;
        try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException();String lrc=read(in,500_000);applyLyrics(lrc);}catch(Exception e){toast("No se pudieron leer las letras");}
    }
    void applyLyrics(String lrc){
        ArrayList<Lrc.Line> parsed=Lrc.parse(lrc);
        if(parsed.isEmpty()){toast("No hay tiempos LRC válidos");return;}
        lyrics.clear();
        for(Lrc.Line line:parsed)lyrics.add(new Line(line.ms,line.text));
        now();
    }
    void now(){
        init("Ahora suena");LinearLayout card=col();card.setPadding(dp(18),dp(22),dp(18),dp(20));GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff70294e,0xff342342,0xff12131c});d.setCornerRadius(dp(24));card.setBackground(d);add(body,card);
        ImageView cover=new ImageView(this);cover.setScaleType(ImageView.ScaleType.CENTER_CROP);if(art!=null){cover.setImageBitmap(art);card.addView(cover,new LinearLayout.LayoutParams(-1,dp(230)));}else{TextView v=text("♫",72,WHITE,true);v.setGravity(Gravity.CENTER);v.setBackground(bg(0xff4a3158,20));card.addView(v,new LinearLayout.LayoutParams(-1,dp(170)));}
        gap(card,18);add(card,text(title,25,WHITE,true));gap(card,5);add(card,text(artist,17,0xfff3bac9,false));seek=new SeekBar(this);add(card,seek);clock=text("0:00 / 0:00",12,DIM,false);add(card,clock);seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean user){}public void onStartTrackingTouch(SeekBar s){dragging=true;}public void onStopTrackingTouch(SeekBar s){dragging=false;if(ready&&player!=null)player.seekTo(s.getProgress());}});
        gap(card,8);LinearLayout controls=row();TextView back=action("Anterior",this::previous),forward=action("Siguiente",()->advance(false));playButton=action(ready&&player!=null&&player.isPlaying()?"Pausa":"Reproducir",()->{if(!ready||player==null){if(player==null){if(current>=0&&current<queue.size()&&isOnline(queue.get(current)))playIndex(current);else pick(1,"audio/*");}else toast("Preparando audio…");return;}if(player.isPlaying())player.pause();else player.start();initMiniRefresh();});for(TextView v:new TextView[]{back,playButton,forward})controls.addView(v,new LinearLayout.LayoutParams(0,-2,1));add(card,controls);gap(card,10);LinearLayout options=row();for(TextView v:new TextView[]{action(shuffle?"Aleatorio ✓":"Aleatorio",()->{shuffle=!shuffle;saveState();now();}),action("Repetir: "+repeatLabel(),()->{repeat=(repeat+1)%3;saveState();now();}),action(current>=0&&current<queue.size()&&favorites.contains(queue.get(current).toString())?"♥":"♡",this::toggleFavorite)})options.addView(v,new LinearLayout.LayoutParams(0,-2,1));add(card,options);gap(card,8);add(card,action("Ver cola",this::queuePage));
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
    final Runnable ticker=new Runnable(){public void run(){if(ready&&player!=null){try{if(sleepDeadline>0&&android.os.SystemClock.elapsedRealtime()>=sleepDeadline){sleepDeadline=0;player.pause();initMiniRefresh();saveState();}int p=player.getCurrentPosition(),dur=player.getDuration();if(seek!=null&&!dragging){seek.setMax(dur);seek.setProgress(p);}if(clock!=null)clock.setText(time(p)+" / "+time(dur));int ix=-1;for(int i=0;i<lyrics.size();i++){if(lyrics.get(i).ms<=p)ix=i;else break;}if(ix!=lyricIndex&&lyricsScroll!=null){lyricIndex=ix;for(int i=0;i<lyricViews.size();i++){TextView v=lyricViews.get(i);boolean active=i==ix;v.setTextColor(active?WHITE:0xff81758f);v.setShadowLayer(active?dp(9):0,0,0,active?0xffff77a5:Color.TRANSPARENT);v.animate().alpha(active?1f:.70f).setDuration(220).start();}if(ix>=0&&ix<lyricViews.size()){TextView v=lyricViews.get(ix);lyricsScroll.smoothScrollTo(0,Math.max(0,v.getTop()-dp(80)));}}}catch(Exception ignored){}}ui.postDelayed(this,150);}};
    @Override protected void onStart(){super.onStart();visible=true;}
    @Override protected void onStop(){super.onStop();visible=false;if(ready&&player!=null&&player.isPlaying())player.pause();saveState();}
    @Override public void onBackPressed(){if(!"Escucha a tu manera".equals(screen)){home();}else{saveState();moveTaskToBack(true);}}
    @Override protected void onDestroy(){ui.removeCallbacks(ticker);network.shutdownNow();folderWorker.shutdownNow();if(player!=null)player.release();super.onDestroy();}
}
