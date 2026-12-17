package tv.chente.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.HorizontalScrollView;
import android.widget.TextView;
import android.content.SharedPreferences;
import android.content.Context;
import android.content.res.Configuration;
import android.view.ViewGroup;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private LinearLayout root, categories, channels;
    private TextView status;
    private PlayerView playerView;
    private ExoPlayer player;
    private Player.Listener playbackListener;
    private String currentChannelName="";
    private String activeSection="Todos";
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final List<Channel> allChannels = new ArrayList<>();
    private final Set<String> favoriteUrls = new HashSet<>();
    private SharedPreferences prefs;
    private String server="", username="", password="";
    private static class Channel {
        String name, category, url;
        Channel(String n,String c,String u){name=n;category=c;url=u;}
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs=getSharedPreferences("provider",MODE_PRIVATE);
        favoriteUrls.addAll(prefs.getStringSet("favorites",new HashSet<>()));
        server=prefs.getString("server",""); username=prefs.getString("user",""); password=prefs.getString("pass","");
        buildUi();
        if(server.isEmpty() || username.isEmpty() || password.isEmpty()) loadPublicCatalog();
        else connectProvider();
    }

    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+0.5f);}
    private TextView text(String value,int size){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(Color.WHITE);t.setPadding(dp(12),dp(8),dp(12),dp(8));return t;}
    private Button button(String value){Button b=new Button(this);b.setText(value);b.setTextSize(15);b.setAllCaps(false);b.setFocusable(true);b.setFocusableInTouchMode(true);return b;}

    private GradientDrawable panel(int color,int stroke,int radius){
        GradientDrawable d=new GradientDrawable();
        d.setColor(color);d.setCornerRadius(dp(radius));
        if(stroke!=0)d.setStroke(dp(1),stroke);
        return d;
    }
    private Button menuButton(String label,boolean selected){
        Button b=button(label);b.setTextColor(Color.WHITE);b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        b.setBackground(panel(selected?Color.rgb(9,105,190):Color.rgb(15,35,59),selected?Color.rgb(55,160,245):Color.rgb(31,65,98),12));
        b.setPadding(dp(12),dp(8),dp(8),dp(8));return b;
    }
    private void selectSection(String section){
        activeSection=section;
        renderCategories();
    }
    private void buildUi(){
        getWindow().getDecorView().setBackgroundColor(Color.rgb(5,13,27));
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(5,13,27));root.setPadding(dp(10),dp(8),dp(10),dp(8));

        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(14),dp(6),dp(14),dp(6));
        header.setBackground(panel(Color.rgb(10,30,54),Color.rgb(24,68,108),14));
        TextView brand=text("▶  CHENTE TV",24);brand.setTypeface(null,1);
        brand.setTextColor(Color.rgb(77,183,255));header.addView(brand,new LinearLayout.LayoutParams(0,dp(52),1));
        TextView live=text("●  TV EN VIVO",13);live.setTextColor(Color.rgb(104,220,165));live.setGravity(Gravity.CENTER);
        header.addView(live,new LinearLayout.LayoutParams(-2,dp(48)));
        Button refresh=button("↻ Actualizar");refresh.setOnClickListener(v->{if(server.isEmpty())loadPublicCatalog();else connectProvider();});
        header.addView(refresh);root.addView(header,new LinearLayout.LayoutParams(-1,-2));

        boolean compact=getResources().getConfiguration().orientation==Configuration.ORIENTATION_PORTRAIT;
        LinearLayout body=new LinearLayout(this);body.setOrientation(compact?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        LinearLayout sidebar=new LinearLayout(this);sidebar.setOrientation(compact?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        sidebar.setPadding(dp(5),dp(12),dp(7),dp(8));
        sidebar.setBackground(panel(Color.rgb(8,23,42),Color.rgb(20,53,83),14));
        String[][] nav={{"⌂  Inicio","Todos"},{"▣  TV en Vivo","Todos"},{"★  Favoritos","Favoritos"},{"⚽  Deportes","Deportes"},{"♫  Música","Música en vivo"},{"▤  Entretenimiento","Entretenimiento"},{"🔒  Adultos 18+","Adultos 18+"}};
        for(String[] item:nav){
            Button b=menuButton(item[0],item[1].equals(activeSection));
            b.setOnClickListener(v->{
                if("Favoritos".equals(item[1])){
                    activeSection="Favoritos";renderCategories();
                }else if("Adultos 18+".equals(item[1])){
                    activeSection="Adultos 18+";showAdultAccessNotice();
                }else selectSection(item[1]);
            });
            LinearLayout.LayoutParams lp=compact?new LinearLayout.LayoutParams(dp(145),dp(46)):new LinearLayout.LayoutParams(-1,dp(46));lp.setMargins(dp(2),dp(3),dp(2),dp(3));sidebar.addView(b,lp);
        }
        Button importList=menuButton("＋  Agregar lista M3U",false);
        importList.setOnClickListener(v->{Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT);pick.setType("*/*");pick.addCategory(Intent.CATEGORY_OPENABLE);pick.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"audio/x-mpegurl","application/vnd.apple.mpegurl","text/plain"});startActivityForResult(pick,4102);});
        sidebar.addView(importList,compact?new LinearLayout.LayoutParams(dp(175),dp(48)):new LinearLayout.LayoutParams(-1,dp(48)));
        Button connect=menuButton("⚙  Proveedor",false);connect.setOnClickListener(v->providerDialog());
        sidebar.addView(connect,compact?new LinearLayout.LayoutParams(dp(145),dp(48)):new LinearLayout.LayoutParams(-1,dp(48)));
        if(compact){
            HorizontalScrollView navScroll=new HorizontalScrollView(this);navScroll.setHorizontalScrollBarEnabled(false);navScroll.addView(sidebar);
            body.addView(navScroll,new LinearLayout.LayoutParams(-1,dp(58)));
        }else{
            body.addView(sidebar,new LinearLayout.LayoutParams(dp(190),-1));
        }

        LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(compact?0:dp(10),compact?dp(8):0,0,0);
        status=text("Cargando señales disponibles…",13);status.setTextColor(Color.rgb(177,202,226));
        status.setBackground(panel(Color.rgb(11,29,49),Color.rgb(22,57,89),10));
        content.addView(status,new LinearLayout.LayoutParams(-1,-2));

        LinearLayout quickActions=new LinearLayout(this);
        quickActions.setOrientation(LinearLayout.HORIZONTAL);
        Button quickImport=button("＋  Cargar lista M3U");
        quickImport.setTextSize(13);
        quickImport.setOnClickListener(v->{
            Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT);
            pick.setType("*/*");pick.addCategory(Intent.CATEGORY_OPENABLE);
            pick.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"audio/x-mpegurl","application/vnd.apple.mpegurl","text/plain"});
            startActivityForResult(pick,4102);
        });
        Button quickProvider=button("⚙  Mi proveedor");
        quickProvider.setTextSize(13);
        quickProvider.setOnClickListener(v->providerDialog());
        quickActions.addView(quickImport,new LinearLayout.LayoutParams(0,dp(48),1));
        quickActions.addView(quickProvider,new LinearLayout.LayoutParams(0,dp(48),1));
        content.addView(quickActions,new LinearLayout.LayoutParams(-1,-2));

        TextView featured=text("FÚTBOL EN VIVO\nTus canales deportivos en un solo lugar",20);
        featured.setTypeface(null,1);featured.setTextColor(Color.WHITE);
        featured.setBackground(panel(Color.rgb(13,57,99),Color.rgb(37,130,205),14));
        featured.setPadding(dp(18),dp(14),dp(18),dp(14));
        content.addView(featured,new LinearLayout.LayoutParams(-1,dp(82)));

        playerView=new PlayerView(this);playerView.setUseController(true);
        playerView.setBackgroundColor(Color.BLACK);
        content.addView(playerView,new LinearLayout.LayoutParams(-1,dp(compact?160:205)));

        TextView catTitle=text("EXPLORAR CATEGORÍAS",16);catTitle.setTypeface(null,1);
        catTitle.setTextColor(Color.rgb(118,196,255));content.addView(catTitle);
        HorizontalScrollView catScroll=new HorizontalScrollView(this);catScroll.setHorizontalScrollBarEnabled(false);
        categories=new LinearLayout(this);categories.setOrientation(LinearLayout.HORIZONTAL);
        catScroll.addView(categories);content.addView(catScroll,new LinearLayout.LayoutParams(-1,dp(58)));

        TextView chTitle=text("CANALES DISPONIBLES",16);chTitle.setTypeface(null,1);
        chTitle.setTextColor(Color.rgb(118,196,255));content.addView(chTitle);
        ScrollView chScroll=new ScrollView(this);channels=new LinearLayout(this);channels.setOrientation(LinearLayout.VERTICAL);
        chScroll.addView(channels);content.addView(chScroll,new LinearLayout.LayoutParams(-1,0,1));

        body.addView(content,compact?new LinearLayout.LayoutParams(-1,0,1):new LinearLayout.LayoutParams(0,-1,1));
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
    }

    private void providerDialog(){
        LinearLayout form=new LinearLayout(this);form.setPadding(dp(18),dp(8),dp(18),dp(8));form.setOrientation(LinearLayout.VERTICAL);
        EditText s=new EditText(this);s.setSingleLine(true);s.setHint("Servidor HTTPS (ej. https://proveedor.com:8080)");s.setText(server);form.addView(s);
        EditText u=new EditText(this);u.setSingleLine(true);u.setHint("Usuario");u.setText(username);form.addView(u);
        EditText p=new EditText(this);p.setSingleLine(true);p.setHint("Contraseña");p.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);p.setText(password);form.addView(p);
        new AlertDialog.Builder(this).setTitle("Conectar proveedor Xtream").setMessage("Usa los datos de prueba de un proveedor autorizado. Se guardan solo en este dispositivo y exige HTTPS.")
          .setView(form).setNegativeButton("Cancelar",null).setPositiveButton("Guardar y conectar",(d,w)->{
              String ns=s.getText().toString().trim().replaceAll("/+$","");
              String nu=u.getText().toString().trim(), np=p.getText().toString();
              if(!ns.startsWith("https://")||nu.isEmpty()||np.isEmpty()){status.setText("Se requiere servidor HTTPS, usuario y contraseña.");return;}
              server=ns;username=nu;password=np;
              prefs.edit().putString("server",server).putString("user",username).putString("pass",password).apply();
              connectProvider();
          }).show();
    }

    private String enc(String v)throws Exception{return URLEncoder.encode(v,"UTF-8");}
    private String get(String address)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();
        c.setInstanceFollowRedirects(true);
        c.setConnectTimeout(8000);c.setReadTimeout(12000);
        c.setRequestProperty("User-Agent","ChenteIPTV/1.2 Android");
        c.setRequestProperty("Accept","application/x-mpegURL, audio/x-mpegurl, text/plain, */*");
        try{
            int code=c.getResponseCode();
            if(code<200 || code>=300)throw new java.io.IOException("HTTP "+code);
            try(InputStream in=c.getInputStream();BufferedReader r=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))){
                StringBuilder out=new StringBuilder();String line;
                while((line=r.readLine())!=null){out.append(line).append('\n');}
                return out.toString();
            }
        }finally{c.disconnect();}
    }

    // Catálogos públicos de señales gratuitas. El agregador documenta que recoge
    // emisiones que los propios broadcasters ofrecen gratuitamente; la disponibilidad
    // geográfica y los derechos de cada señal siguen dependiendo del emisor.
    private void loadPublicCatalog(){
        status.setText("Cargando canales públicos de Bolivia, Argentina y deportes…");
        io.execute(()->{
            List<Channel> loaded=new ArrayList<>();
            String[][] sources={
                {"Bolivia","https://nexonic-technologies.github.io/nexonic-iptv/playlists/countries/bo.m3u"},
                {"Argentina","https://nexonic-technologies.github.io/nexonic-iptv/playlists/countries/ar.m3u"},
                {"Deportes abiertos","https://nexonic-technologies.github.io/nexonic-iptv/playlists/categories/sports.m3u"},
                {"Música","https://nexonic-technologies.github.io/nexonic-iptv/playlists/categories/music.m3u"}
            };
            int failed=0;
            for(String[] source:sources){
                try{
                    String playlist=get(source[1]);
                    int before=loaded.size();
                    parseM3u(playlist,source[0],loaded);
                    if(loaded.size()==before)failed++;
                }catch(Exception e){failed++;}
            }
            // Deduplicar URLs repetidas entre las listas por país y categoría.
            List<Channel> unique=new ArrayList<>();
            LinkedHashSet<String> seen=new LinkedHashSet<>();
            for(Channel channel:loaded)if(seen.add(channel.url))unique.add(channel);
            final int errors=failed;
            runOnUiThread(()->{
                allChannels.clear();allChannels.addAll(unique);renderCategories();
                if(unique.isEmpty())status.setText("No se pudo cargar ninguna lista. Comprueba Internet e inténtalo de nuevo.");
                else status.setText(unique.size()+" canales públicos encontrados. "+errors+" de 4 listas no respondieron. La disponibilidad depende de cada emisora y región.");
            });
        });
    }


    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode==4102 && resultCode==RESULT_OK && data!=null && data.getData()!=null){
            Uri uri=data.getData();
            try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}
            status.setText("Importando lista M3U…");
            io.execute(()->{
                List<Channel> imported=new ArrayList<>();
                try(InputStream in=getContentResolver().openInputStream(uri);
                    BufferedReader reader=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))){
                    StringBuilder content=new StringBuilder();String line;
                    while((line=reader.readLine())!=null)content.append(line).append('\n');
                    parseM3u(content.toString(),"Lista importada",imported);
                    runOnUiThread(()->{
                        if(imported.isEmpty()){status.setText("La lista no contiene enlaces HTTP/HTTPS reproducibles.");return;}
                        allChannels.clear();allChannels.addAll(imported);activeSection="Todos";renderCategories();
                        status.setText(imported.size()+" canales importados desde tu archivo M3U.");
                    });
                }catch(Exception e){runOnUiThread(()->status.setText("No se pudo leer la lista seleccionada."));}
            });
        }
    }

    private boolean isPlayableCandidate(String address){
        try{
            Uri uri=Uri.parse(address);
            String scheme=uri.getScheme();
            String host=uri.getHost();
            if(host==null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)))return false;
            String h=host.toLowerCase(java.util.Locale.ROOT);
            // No agregar páginas web de plataformas: no son enlaces de stream para ExoPlayer.
            String[] webOnly={"youtube.com","youtu.be","facebook.com","fb.watch","twitch.tv","instagram.com","tiktok.com"};
            for(String domain:webOnly)if(h.equals(domain)||h.endsWith("."+domain))return false;
            return true;
        }catch(Exception e){return false;}
    }

    private String m3uAttribute(String line,String key){
        java.util.regex.Matcher m=java.util.regex.Pattern
          .compile("(?:^|\\s)"+java.util.regex.Pattern.quote(key)+"\\s*=\\s*\"([^\"]*)\"|(?:^|\\s)"+java.util.regex.Pattern.quote(key)+"\\s*=\\s*([^\\s,]*)",java.util.regex.Pattern.CASE_INSENSITIVE)
          .matcher(line);
        if(!m.find())return "";
        return m.group(1)!=null?m.group(1):m.group(2);
    }

    private void parseM3u(String playlist,String fallbackCategory,List<Channel> target){
        String[] lines=playlist.replace("\uFEFF","").split("\\r?\\n");
        String name=null,category=fallbackCategory;
        for(String raw:lines){
            String line=raw.trim();
            if(line.isEmpty())continue;
            if(line.startsWith("#EXTINF")){
                int comma=line.indexOf(',');
                name=comma>=0?line.substring(comma+1).trim():m3uAttribute(line,"tvg-name");
                if(name.isEmpty())name=m3uAttribute(line,"tvg-name");
                if(name.isEmpty())name="Canal";
                String group=m3uAttribute(line,"group-title");
                category=group.isEmpty()?fallbackCategory:group;
            }else if(!line.startsWith("#") && name!=null){
                if(isPlayableCandidate(line))target.add(new Channel(name,category,line));
                name=null;category=fallbackCategory;
            }
        }
    }

    private void connectProvider(){
        if(server.isEmpty()){providerDialog();return;}
        status.setText("Conectando con el proveedor…");
        io.execute(()->{
            try{
                String base=server+"/player_api.php?username="+enc(username)+"&password="+enc(password);
                Map<String,String> categoryNames=new HashMap<>();
                try {
                    JSONArray cats=new JSONArray(get(base+"&action=get_live_categories"));
                    for(int j=0;j<cats.length();j++){
                        JSONObject category=cats.getJSONObject(j);
                        categoryNames.put(category.optString("category_id",""),category.optString("category_name","Otros"));
                    }
                } catch(Exception ignored) {}
                String response=get(base+"&action=get_live_streams");
                JSONArray arr=new JSONArray(response);List<Channel> loaded=new ArrayList<>();
                for(int i=0;i<arr.length();i++){
                    JSONObject o=arr.getJSONObject(i);
                    String name=o.optString("name","Canal");
                    String categoryId=o.optString("category_id","");
                    String cat=o.optString("category_name",categoryNames.getOrDefault(categoryId,"Otros"));
                    if(cat.isEmpty())cat=categoryNames.getOrDefault(categoryId,"Otros");
                    String id=o.optString("stream_id","");
                    String ext=o.optString("container_extension","m3u8");
                    if(id.isEmpty())continue;
                    String stream=server+"/live/"+enc(username)+"/"+enc(password)+"/"+enc(id)+"."+ext;
                    loaded.add(new Channel(name,cat,stream));
                }
                runOnUiThread(()->{allChannels.clear();allChannels.addAll(loaded);renderCategories();status.setText(loaded.size()+" canales cargados desde tu proveedor.");});
            }catch(Exception e){runOnUiThread(()->status.setText("No se pudo conectar. Revisa servidor, usuario, contraseña y que el proveedor permita conexiones HTTPS."));}
        });
    }


    // Acceso ESPN: reproduce señales ESPN presentes en una lista/proveedor conectado.
    // Si no existen, abre las páginas oficiales; los vídeos gratuitos pueden ser resúmenes,
    // entrevistas o programas y no sustituyen una suscripción para señales premium en vivo.
    private void showEspnAccess(){
        channels.removeAllViews();
        activeSection="Deportes";
        status.setText("Buscando señales ESPN en las fuentes cargadas…");
        List<Channel> espnChannels=new ArrayList<>();
        for(Channel c:allChannels){
            String key=(c.name+" "+c.category).toLowerCase(java.util.Locale.ROOT);
            if(key.matches(".*\\bespn\\b.*"))espnChannels.add(c);
        }
        if(!espnChannels.isEmpty()){
            channels.addView(text("SEÑALES ESPN EN TUS FUENTES",16));
            for(Channel c:espnChannels){
                Button playButton=button("▶  "+c.name);
                playButton.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
                playButton.setOnClickListener(v->play(c));
                channels.addView(playButton);
            }
            status.setText(espnChannels.size()+" señales con nombre ESPN encontradas. La reproducción depende de que la fuente esté activa y autorizada.");
        }else{
            status.setText("No se encontró una señal ESPN reproducible en tus listas. Para eventos en vivo, usa el acceso oficial de ESPN/Disney+ con una cuenta habilitada.");
            channels.addView(text("ESPN premium no está disponible como señal abierta gratuita. No instales APKs o listas que prometan ESPN gratis: pueden ser enlaces falsos o malware. El acceso oficial puede requerir una suscripción o un proveedor participante.",15));
            Button disneyLive=button("Abrir Disney+ – eventos ESPN en vivo");
            disneyLive.setOnClickListener(v->openExternal("https://www.disneyplus.com/"));
            channels.addView(disneyLive);
        }
        Button official=button("Abrir ESPN oficial");
        official.setOnClickListener(v->openExternal("https://www.espn.com/watch/"));
        channels.addView(official);
        Button youtube=button("ESPN Deportes – contenido gratuito");
        youtube.setOnClickListener(v->openExternal("https://www.youtube.com/@espndeportes"));
        channels.addView(youtube);
        Button guide=button("Volver a guía de partidos");
        guide.setOnClickListener(v->loadFootballFixtures());
        channels.addView(guide);
    }

    private void openExternal(String address){
        try{
            Intent intent=new Intent(Intent.ACTION_VIEW,Uri.parse(address));
            startActivity(intent);
        }catch(Exception e){
            status.setText("No se pudo abrir el enlace. Comprueba que haya un navegador instalado.");
        }
    }

    // Guía deportiva sin registro: consulta marcadores y calendarios públicos de ESPN.
    // Estos datos no son enlaces de vídeo ni habilitan canales premium.
    private void loadFootballFixtures(){
        status.setText("Consultando calendario deportivo público…");
        channels.removeAllViews();
        io.execute(()->{
            String[][] leagues={
                {"Premier League","https://site.api.espn.com/apis/site/v2/sports/soccer/eng.1/scoreboard"},
                {"Champions League","https://site.api.espn.com/apis/site/v2/sports/soccer/uefa.champions/scoreboard"},
                {"Fútbol argentino","https://site.api.espn.com/apis/site/v2/sports/soccer/arg.1/scoreboard"},
                {"Fútbol brasileño","https://site.api.espn.com/apis/site/v2/sports/soccer/bra.1/scoreboard"}
            };
            List<String[]> games=new ArrayList<>();
            int errors=0;
            for(String[] league:leagues){
                try{
                    JSONObject data=new JSONObject(get(league[1]));
                    JSONArray events=data.optJSONArray("events");
                    if(events==null)continue;
                    for(int i=0;i<events.length();i++){
                        JSONObject event=events.optJSONObject(i);
                        if(event==null)continue;
                        String name=event.optString("name","Partido");
                        String date=event.optString("date","");
                        String detail="";
                        JSONArray competitions=event.optJSONArray("competitions");
                        if(competitions!=null&&competitions.length()>0){
                            JSONObject competition=competitions.optJSONObject(0);
                            if(competition!=null){
                                JSONObject statusObj=competition.optJSONObject("status");
                                if(statusObj!=null){
                                    JSONObject type=statusObj.optJSONObject("type");
                                    if(type!=null)detail=type.optString("shortDetail",type.optString("detail",""));
                                }
                                JSONArray competitors=competition.optJSONArray("competitors");
                                if(competitors!=null&&competitors.length()>0){
                                    StringBuilder score=new StringBuilder();
                                    for(int k=0;k<competitors.length();k++){
                                        JSONObject team=competitors.optJSONObject(k);
                                        if(team==null)continue;
                                        if(score.length()>0)score.append("  ·  ");
                                        JSONObject teamInfo=team.optJSONObject("team");
                                        score.append(teamInfo!=null?teamInfo.optString("displayName","Equipo"):"Equipo");
                                        String points=team.optString("score","");
                                        if(!points.isEmpty())score.append(" ").append(points);
                                    }
                                    if(score.length()>0)detail=score.toString()+(detail.isEmpty()?"":"  |  "+detail);
                                }
                            }
                        }
                        games.add(new String[]{league[0],name,date,detail});
                    }
                }catch(Exception e){errors++;}
            }
            final int failed=errors;
            runOnUiThread(()->{
                channels.removeAllViews();
                if(games.isEmpty()){
                    status.setText("No se pudo obtener el calendario ahora. Comprueba Internet e inténtalo de nuevo.");
                    channels.addView(text("La guía deportiva pública no respondió. Los partidos no son transmisiones de vídeo.",15));
                    return;
                }
                status.setText(games.size()+" partidos/eventos encontrados. "+failed+" competiciones no respondieron. Datos deportivos, no señales de TV.");
                for(String[] game:games){
                    TextView item=text(game[0]+"\n"+game[1]+"\n"+game[3]+"\n"+game[2],15);
                    item.setBackgroundColor(Color.rgb(25,38,55));
                    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
                    lp.setMargins(dp(6),dp(4),dp(6),dp(4));
                    channels.addView(item,lp);
                    Button find=button("Buscar transmisión en canales disponibles");
                    find.setOnClickListener(v->{
                        String target=(game[0]+" "+game[1]).toLowerCase(java.util.Locale.ROOT);
                        Channel match=null;
                        for(Channel c:allChannels){
                            String candidate=(c.name+" "+c.category).toLowerCase(java.util.Locale.ROOT);
                            if(candidate.contains("espn")||candidate.contains("dsport")||candidate.contains("tnt")||candidate.contains("tyc")){
                                if(target.contains("argentin")&&candidate.contains("argentin")){match=c;break;}
                            }
                        }
                        final Channel selected=match;
                        if(selected!=null)play(selected);
                        else status.setText("No hay una transmisión gratuita y autorizada de este partido en el catálogo cargado. El calendario sí está disponible.");
                    });
                    channels.addView(find);
                }
            });
        });
    }

    private boolean belongsToSection(Channel c,String section){
        String value=(c.name+" "+c.category).toLowerCase(java.util.Locale.ROOT);
        if("Todos".equals(section))return true;
        if("Favoritos".equals(section))return favoriteUrls.contains(c.url);
        if("Deportes".equals(section))return value.matches(".*(sport|deport|futbol|fútbol|football|espn|dsport|tnt|tyc|liga|champions|premier|brasil|argentina|libertadores|sudamericana|bein|fox).*");
        if("Música en vivo".equals(section))return value.matches(".*(music|música|musica|concert|concierto|festival|radio|mtv|vevo).*");
        if("Entretenimiento".equals(section))return value.matches(".*(entertain|entreten|cine|movie|película|pelicula|series|tv pública|tv publica).*");
        return false;
    }
    private String pinHash(String pin){
        try{
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(pin.getBytes(StandardCharsets.UTF_8));
            StringBuilder out=new StringBuilder();
            for(byte b:digest)out.append(String.format(java.util.Locale.ROOT,"%02x",b));
            return out.toString();
        }catch(Exception e){return "";}
    }
    private void showAdultAccessNotice(){
        EditText pin=new EditText(this);
        pin.setSingleLine(true);
        pin.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        String saved=prefs.getString("adult_pin_hash","");
        boolean setup=saved.isEmpty();
        new AlertDialog.Builder(this)
          .setTitle(setup?"Crear PIN parental":"Acceso Adultos 18+")
          .setMessage(setup?"Crea un PIN de 4 a 8 dígitos. No lo compartas.":"Ingresa tu PIN parental para continuar.")
          .setView(pin).setNegativeButton("Cancelar",null)
          .setPositiveButton(setup?"Guardar PIN":"Entrar",(dialog,which)->{
              String entered=pin.getText().toString();
              if(entered.length()<4||entered.length()>8){
                  status.setText("El PIN debe tener entre 4 y 8 dígitos.");return;
              }
              if(setup){
                  prefs.edit().putString("adult_pin_hash",pinHash(entered)).apply();
                  adultSectionUnlocked();
              }else if(pinHash(entered).equals(saved)){
                  adultSectionUnlocked();
              }else status.setText("PIN incorrecto. Acceso denegado.");
          }).show();
    }
    private void adultSectionUnlocked(){
        channels.removeAllViews();
        TextView notice=text("ADULTOS 18+\\n\\nAcceso parental verificado. No hay señales adultas cargadas en esta versión. Solo se admitirán fuentes legales y autorizadas.",16);
        channels.addView(notice);
        status.setText("Acceso 18+ verificado. Catálogo adulto todavía no habilitado.");
    }
    private void renderCategories(){
        categories.removeAllViews();channels.removeAllViews();
        String[] sections={"Todos","Favoritos","Deportes","Música en vivo","Entretenimiento","Adultos 18+"};
        for(String section:sections){
            Button b=menuButton(section,section.equals(activeSection));b.setOnClickListener(v->{
                activeSection=section;
                if("Adultos 18+".equals(section)){showAdultAccessNotice();return;}
                renderCategories();
            });
            categories.addView(b);
        }
        if("Adultos 18+".equals(activeSection)){showAdultAccessNotice();return;}
        java.util.LinkedHashSet<String> names=new java.util.LinkedHashSet<>();
        for(Channel channel:allChannels)if(belongsToSection(channel,activeSection))names.add(channel.category);
        for(String name:names){
            Button b=menuButton(name,false);b.setOnClickListener(v->renderChannels(name));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-2,dp(46));cp.setMargins(dp(3),dp(2),dp(7),dp(2));categories.addView(b,cp);
        }
        if(names.isEmpty()){
            channels.addView(text("Todavía no hay canales disponibles en esta sección. Comprueba tu conexión, actualiza el catálogo o agrega una lista M3U autorizada.",15));
            return;
        }
        if("Todos".equals(activeSection)||"Favoritos".equals(activeSection)){
            renderAllChannels();
        }else{
            renderChannels(names.iterator().next());
        }
    }
    private void addChannelRow(Channel c){
        LinearLayout row=new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        Button playButton=menuButton("▶  "+c.name+"  ·  "+c.category,false);
        playButton.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        playButton.setOnClickListener(v->play(c));
        row.addView(playButton,new LinearLayout.LayoutParams(0,dp(50),1));
        Button star=button(favoriteUrls.contains(c.url)?"★":"☆");
        star.setTextColor(Color.rgb(255,211,77));
        star.setOnClickListener(v->{
            if(favoriteUrls.contains(c.url))favoriteUrls.remove(c.url);else favoriteUrls.add(c.url);
            prefs.edit().putStringSet("favorites",new HashSet<>(favoriteUrls)).apply();
            if("Favoritos".equals(activeSection))renderAllChannels();else star.setText(favoriteUrls.contains(c.url)?"★":"☆");
        });
        row.addView(star,new LinearLayout.LayoutParams(dp(52),dp(50)));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(54));
        lp.setMargins(dp(2),dp(3),dp(2),dp(3));
        channels.addView(row,lp);
    }
    private void renderAllChannels(){
        channels.removeAllViews();
        for(Channel c:allChannels)if(belongsToSection(c,activeSection))addChannelRow(c);
        if("Favoritos".equals(activeSection)&&channels.getChildCount()==0)
            channels.addView(text("Todavía no tienes canales favoritos. Pulsa ☆ junto a un canal para guardarlo.",15));
    }
    private void renderChannels(String category){
        channels.removeAllViews();
        for(Channel c:allChannels)if(c.category.equals(category)&&belongsToSection(c,activeSection))addChannelRow(c);
    }
    // Respaldo automático: solo prueba otras URLs anunciadas con el mismo nombre
    // normalizado; nunca cambia silenciosamente a un canal distinto.
    private final List<Channel> playbackAlternatives = new ArrayList<>();
    private int playbackAttempt = 0;
    private final Handler playbackHandler = new Handler(Looper.getMainLooper());
    private Runnable bufferingTimeout;

    private String channelKey(String value){
        return value.toLowerCase(java.util.Locale.ROOT)
          .replaceAll("\\b(hd|sd|fhd|uhd|4k|720p|1080p|live|en vivo)\\b","")
          .replaceAll("[^a-z0-9]","");
    }

    private void tryNextPlaybackSource(String reason){
        if(bufferingTimeout!=null)playbackHandler.removeCallbacks(bufferingTimeout);
        playbackAttempt++;
        if(playbackAttempt<playbackAlternatives.size()){
            status.setText(reason+" Probando respaldo "+(playbackAttempt+1)+" de "+playbackAlternatives.size()+"…");
            startPlaybackAttempt(playbackAlternatives.get(playbackAttempt));
        }else{
            status.setText("No hay otra fuente disponible para "+(playbackAlternatives.isEmpty()?"este canal":playbackAlternatives.get(0).name)+". Prueba más tarde o importa otra lista autorizada.");
        }
    }

    private void startPlaybackAttempt(Channel candidate){
        if(bufferingTimeout!=null)playbackHandler.removeCallbacks(bufferingTimeout);
        currentChannelName=candidate.name;
        status.setText("Probando fuente "+(playbackAttempt+1)+" de "+playbackAlternatives.size()+": "+candidate.name);
        player.setMediaItem(MediaItem.fromUri(Uri.parse(candidate.url)));
        player.prepare();
        player.play();
    }

    private void play(Channel c){
        if(player==null){player=new ExoPlayer.Builder(this).build();playerView.setPlayer(player);}
        playbackAlternatives.clear();
        playbackAlternatives.add(c);
        String key=channelKey(c.name);
        if(!key.isEmpty()){
            for(Channel candidate:allChannels){
                if(!candidate.url.equals(c.url) && channelKey(candidate.name).equals(key))
                    playbackAlternatives.add(candidate);
            }
        }
        playbackAttempt=0;
        if(playbackListener!=null)player.removeListener(playbackListener);
        playbackListener=new Player.Listener(){
            @Override public void onPlaybackStateChanged(int state){
                if(state==Player.STATE_READY){
                    if(bufferingTimeout!=null)playbackHandler.removeCallbacks(bufferingTimeout);
                    status.setText("EN VIVO · "+currentChannelName);
                }else if(state==Player.STATE_BUFFERING){
                    status.setText("Conectando: "+currentChannelName);
                    if(bufferingTimeout!=null)playbackHandler.removeCallbacks(bufferingTimeout);
                    bufferingTimeout=()->tryNextPlaybackSource("La señal tardó demasiado en cargar.");
                    playbackHandler.postDelayed(bufferingTimeout,20000);
                }
            }
            @Override public void onPlayerError(androidx.media3.common.PlaybackException error){
                tryNextPlaybackSource("La fuente falló.");
            }
        };
        player.addListener(playbackListener);
        startPlaybackAttempt(c);
    }
    @Override public boolean onKeyDown(int keyCode,KeyEvent event){
        if(keyCode==KeyEvent.KEYCODE_BACK && playerView!=null && playerView.getVisibility()==View.VISIBLE && player!=null && player.isPlaying()){player.pause();return true;}
        return super.onKeyDown(keyCode,event);
    }
    @Override protected void onStop(){super.onStop();if(player!=null)player.pause();}
    @Override protected void onDestroy(){if(bufferingTimeout!=null)playbackHandler.removeCallbacks(bufferingTimeout);if(player!=null){player.release();player=null;}io.shutdown();super.onDestroy();}
}
