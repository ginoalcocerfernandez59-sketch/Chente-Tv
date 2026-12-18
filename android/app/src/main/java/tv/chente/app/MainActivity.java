package tv.chente.app;

import android.app.Activity;
import android.app.Dialog;
import android.content.pm.ActivityInfo;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import androidx.media3.ui.AspectRatioFrameLayout;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.graphics.BitmapFactory;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.content.SharedPreferences;
import android.widget.TextView;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private LinearLayout root, content, agendaContent;
    private TextView status;
    private PlayerView playerView;
    private LinearLayout playerParent;
    private ViewGroup.LayoutParams playerOriginalParams;
    private Dialog playerDialog;
    private int previousOrientation;
    private ExoPlayer player;
    private Channel activeChannel;
    private final List<Channel> activeAlternatives = new ArrayList<>();
    private final LinkedHashSet<String> failedUrls = new LinkedHashSet<>();
    private int alternativeIndex = 0;
    private final Handler playbackHandler = new Handler(Looper.getMainLooper());
    private Runnable bufferingTimeout;
    private int playbackAttempt = 0;
    private boolean resumePlaybackAfterStop = false;
    private final ExecutorService io = Executors.newFixedThreadPool(3);
    private final List<Channel> channels = new ArrayList<>();
    private final List<Channel> musicChannels = new ArrayList<>();
    private String screen = "PARTIDOS";
    private String selectedCountry = null;
    private String featuredTarget = null;
    private String selectedLanguage = "all";
    private SharedPreferences prefs;
    private final LinkedHashSet<String> favorites = new LinkedHashSet<>();
    private final List<String> recent = new ArrayList<>();

    private static class Channel {
        final String name, category, url, country, logo;
        Channel(String n, String c, String u, String countryName, String logoUrl) { name=n; category=c; url=u; country=countryName; logo=logoUrl; }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs=getSharedPreferences("chente_library",MODE_PRIVATE);
        favorites.addAll(prefs.getStringSet("favorites",new LinkedHashSet<>()));
        String savedRecent=prefs.getString("recent","");
        if(!savedRecent.isEmpty()) for(String u:savedRecent.split("\\n")) if(!u.isEmpty()) recent.add(u);
        buildUi();
        showMatches();
        loadChannels(false);
    }

    private int dp(float n) {
        return (int)(n * getResources().getDisplayMetrics().density + 0.5f);
    }

    private TextView label(String value, int size) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(Color.WHITE);
        t.setPadding(dp(12),dp(9),dp(12),dp(9));
        t.setLineSpacing(dp(3),1f);
        return t;
    }

    private Button button(String value) {
        Button b = new Button(this);
        b.setText(value); b.setTextColor(Color.WHITE); b.setAllCaps(false);
        b.setTextSize(15); b.setFocusable(true); b.setFocusableInTouchMode(true);
        b.setBackground(surface(Color.rgb(12,32,52),Color.rgb(22,139,255)));
        b.setPadding(dp(12),dp(5),dp(12),dp(5));
        b.setTextColor(Color.WHITE);
        return b;
    }

    private android.graphics.drawable.GradientDrawable surface(int color, int stroke) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(9));
        d.setStroke(dp(1), stroke); return d;
    }

    private void buildUi() {
        final int red=Color.rgb(18,116,205), brightRed=Color.rgb(66,215,255);
        final int black=Color.rgb(6,17,31), panel=Color.rgb(11,29,49);
        getWindow().getDecorView().setBackgroundColor(black);
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(10),dp(8),dp(10),dp(6)); root.setBackgroundColor(black);

        // Encabezado azul tecnológico de la maqueta aprobada.
        LinearLayout header=new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL); header.setPadding(dp(10),dp(2),dp(10),dp(4));
        TextView mark=label("▷",34); mark.setTextColor(brightRed); mark.setTypeface(null,1);
        header.addView(mark,new LinearLayout.LayoutParams(dp(48),dp(58)));
        TextView brand=label("Chente ",29); brand.setTypeface(null,1); brand.setPadding(0,0,0,0);
        brand.setTextColor(Color.WHITE);
        TextView iptv=label("IPTV",29); iptv.setTypeface(null,1); iptv.setTextColor(brightRed); iptv.setPadding(0,0,0,0);
        LinearLayout brandLine=new LinearLayout(this); brandLine.setGravity(Gravity.CENTER_VERTICAL);
        brandLine.addView(brand); brandLine.addView(iptv);
        header.addView(brandLine,new LinearLayout.LayoutParams(0,-2,1));
        TextView date=label("CHENTE IPTV  ·  FÚTBOL EN VIVO",11);
        date.setTextColor(Color.LTGRAY); header.addView(date);
        root.addView(header,new LinearLayout.LayoutParams(-1,dp(62)));
        View topLine=new View(this); topLine.setBackgroundColor(red);
        root.addView(topLine,new LinearLayout.LayoutParams(-1,dp(2)));

        boolean wide=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE
            && getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density>700;
        LinearLayout body=new LinearLayout(this); body.setOrientation(LinearLayout.HORIZONTAL);
        body.setPadding(0,dp(8),0,dp(6));
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));

        LinearLayout nav=new LinearLayout(this); nav.setOrientation(wide?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        nav.setPadding(dp(3),dp(4),dp(3),dp(4));
        if(wide) body.addView(nav,new LinearLayout.LayoutParams(dp(174),-1));
        else root.addView(nav,2,new LinearLayout.LayoutParams(-1,dp(58)));
        Button home=button("⌂  Inicio"), football=button("⚽  Fútbol en vivo"), music=button("♫  Música");
        Button[] navButtons={home,football,music};
        for(Button b:navButtons) {
            b.setTextSize(15); b.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
            b.setBackground(surface(Color.rgb(13,35,57),red));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(wide?-1:0,dp(54),wide?0:1);
            p.setMargins(dp(3),dp(4),dp(3),dp(4)); nav.addView(b,p);
        }
        home.setOnClickListener(v -> showMatches());
        football.setOnClickListener(v -> showMatches());
        music.setOnClickListener(v -> showMusic());
        LinearLayout center=new LinearLayout(this); center.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams centerLp=new LinearLayout.LayoutParams(0,-1,1);
        centerLp.setMargins(dp(5),0,dp(5),0); body.addView(center,centerLp);
        TextView hero=label("⚽   FÚTBOL\n       EN VIVO",25); hero.setTypeface(null,1);
        hero.setGravity(Gravity.CENTER); hero.setTextColor(Color.WHITE);
        hero.setBackground(surface(Color.rgb(9,28,48),brightRed));
        center.addView(hero,new LinearLayout.LayoutParams(-1,dp(wide?142:92)));
        status=label("Preparando eventos de fútbol…",12); status.setTextColor(Color.LTGRAY);
        center.addView(status,new LinearLayout.LayoutParams(-1,dp(34)));
        playerView=new PlayerView(this); playerView.setUseController(true); playerView.setBackgroundColor(Color.BLACK);
        playerParent=center;
        playerOriginalParams=new LinearLayout.LayoutParams(-1,dp(wide?190:170));
        center.addView(playerView,playerOriginalParams);
        LinearLayout videoActions=new LinearLayout(this);
        videoActions.setGravity(Gravity.CENTER);
        Button expandPlayer=button("⛶  AMPLIAR IMAGEN");
        Button fitPlayer=button("▣  AJUSTAR");
        Button fillPlayer=button("↔  LLENAR PANTALLA");
        LinearLayout.LayoutParams videoActionLp=new LinearLayout.LayoutParams(0,dp(46),1);
        videoActionLp.setMargins(dp(3),dp(3),dp(3),dp(5));
        videoActions.addView(expandPlayer,videoActionLp);
        videoActions.addView(fitPlayer,videoActionLp);
        videoActions.addView(fillPlayer,videoActionLp);
        center.addView(videoActions,new LinearLayout.LayoutParams(-1,dp(52)));
        expandPlayer.setOnClickListener(v -> openPlayerFullscreen());
        fitPlayer.setOnClickListener(v -> { if(playerView!=null) playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT); });
        fillPlayer.setOnClickListener(v -> { if(playerView!=null) playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_ZOOM); });
        TextView listTitle=label("FÚTBOL · EVENTOS Y CANALES",17); listTitle.setTypeface(null,1);
        listTitle.setTextColor(brightRed); center.addView(listTitle);
        Button channelsButton=button("VER CANALES DE FÚTBOL");
        channelsButton.setTextSize(15);
        channelsButton.setOnClickListener(v -> showChannels());
        LinearLayout.LayoutParams channelsLp=new LinearLayout.LayoutParams(-1,dp(52));
        channelsLp.setMargins(0,dp(4),0,dp(6));
        center.addView(channelsButton,channelsLp);
        LinearLayout libraryActions=new LinearLayout(this);
        Button favButton=button("★  Favoritos"), recentButton=button("◷  Últimos vistos");
        LinearLayout.LayoutParams actionLp=new LinearLayout.LayoutParams(0,dp(46),1);
        actionLp.setMargins(dp(3),dp(2),dp(3),dp(5));
        libraryActions.addView(favButton,actionLp); libraryActions.addView(recentButton,actionLp);
        favButton.setOnClickListener(v -> showSavedChannels(true));
        recentButton.setOnClickListener(v -> showSavedChannels(false));
        center.addView(libraryActions,new LinearLayout.LayoutParams(-1,dp(52)));
        ScrollView scroll=new ScrollView(this);
        content=new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(2),dp(2),dp(2),dp(14)); scroll.addView(content);
        center.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));

        if(wide) {
            LinearLayout agenda=new LinearLayout(this); agenda.setOrientation(LinearLayout.VERTICAL);
            agenda.setPadding(dp(8),dp(8),dp(8),dp(8));
            agenda.setBackground(surface(panel,red));
            TextView agendaTitle=label("⚽  Agenda de Partidos",18); agendaTitle.setTypeface(null,1);
            agendaTitle.setBackgroundColor(Color.rgb(8,91,158)); agenda.addView(agendaTitle);
            ScrollView agendaScroll=new ScrollView(this);
            agendaContent=new LinearLayout(this); agendaContent.setOrientation(LinearLayout.VERTICAL);
            agendaScroll.addView(agendaContent);
            agenda.addView(agendaScroll,new LinearLayout.LayoutParams(-1,0,1));
            agendaContent.addView(label("Cargando eventos de fútbol…",13));
            body.addView(agenda,new LinearLayout.LayoutParams(dp(270),-1));
        }
        LinearLayout footer=new LinearLayout(this); footer.setGravity(Gravity.CENTER_VERTICAL);
        footer.setPadding(dp(12),dp(7),dp(12),dp(7)); footer.setBackground(surface(Color.rgb(8,27,46),red));
        TextView foot=label("⚽  CHENTE IPTV   |   FÚTBOL · MÚSICA · CANALES",14);
        foot.setTypeface(null,1); foot.setTextColor(Color.WHITE); footer.addView(foot);
        root.addView(footer,new LinearLayout.LayoutParams(-1,dp(46)));
        setContentView(root);
    }

    private void openPlayerFullscreen() {
        if(playerView==null || playerParent==null || playerDialog!=null) return;
        previousOrientation=getRequestedOrientation();
        playerDialog=new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout stage=new FrameLayout(this);
        stage.setBackgroundColor(Color.BLACK);
        LinearLayout controls=new LinearLayout(this);
        controls.setGravity(Gravity.CENTER);
        controls.setPadding(dp(8),dp(6),dp(8),dp(6));
        controls.setBackgroundColor(Color.rgb(6,17,31));
        Button fit=button("▣  AJUSTAR");
        Button fill=button("↔  LLENAR");
        Button close=button("✕  CERRAR");
        LinearLayout.LayoutParams action=new LinearLayout.LayoutParams(0,dp(48),1);
        action.setMargins(dp(4),0,dp(4),0);
        controls.addView(fit,action); controls.addView(fill,action); controls.addView(close,action);
        fit.setOnClickListener(v -> playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT));
        fill.setOnClickListener(v -> playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_ZOOM));
        playerParent.removeView(playerView);
        FrameLayout.LayoutParams videoLp=new FrameLayout.LayoutParams(-1,-1);
        videoLp.bottomMargin=dp(60);
        stage.addView(playerView,videoLp);
        FrameLayout.LayoutParams controlsLp=new FrameLayout.LayoutParams(-1,dp(60),Gravity.BOTTOM);
        stage.addView(controls,controlsLp);
        close.setOnClickListener(v -> playerDialog.dismiss());
        playerDialog.setContentView(stage);
        playerDialog.setOnDismissListener(d -> {
            if(playerView.getParent() instanceof ViewGroup) ((ViewGroup)playerView.getParent()).removeView(playerView);
            playerParent.addView(playerView,playerOriginalParams);
            playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
            playerDialog=null;
            setRequestedOrientation(previousOrientation);
        });
        playerDialog.show();
        playerDialog.getWindow().setLayout(-1,-1);
        playerDialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
    }

    private String get(String address) throws Exception {
        HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();
        c.setConnectTimeout(3500); c.setReadTimeout(5000);
        c.setRequestProperty("User-Agent","ChenteTV/2.0 Android");
        try {
            int code=c.getResponseCode();
            if(code<200 || code>=300) throw new java.io.IOException("HTTP "+code);
            try(InputStream in=c.getInputStream();
                BufferedReader r=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))) {
                StringBuilder out=new StringBuilder(); String line;
                while((line=r.readLine())!=null) out.append(line).append('\n');
                return out.toString();
            }
        } finally { c.disconnect(); }
    }

    // Sección de radios y señales musicales en vivo.
    private void showMusic() {
        screen="MUSICA";
        selectedCountry=null;
        content.removeAllViews();
        TextView heading=label("♫  MÚSICA EN VIVO",22);
        heading.setTypeface(null,1);
        heading.setTextColor(Color.rgb(66,215,255));
        content.addView(heading);
        content.addView(label("Radios y señales musicales disponibles en la lista pública.",13));
        status.setText("Cargando radios y música en vivo…");
        Button retry=button("↻  ACTUALIZAR MÚSICA");
        retry.setOnClickListener(v -> showMusic());
        content.addView(retry,new LinearLayout.LayoutParams(-1,dp(48)));
        io.execute(() -> {
            List<Channel> loaded=new ArrayList<>();
            String error=null;
            try {
                String playlist=get("https://nexonic-technologies.github.io/nexonic-iptv/playlists/radio/countries/bo.m3u");
                String[] lines=playlist.replace("\uFEFF","").split("\\r?\\n");
                String name="Radio", category="Música", logo="";
                for(String raw:lines) {
                    String line=raw.trim();
                    if(line.isEmpty()) continue;
                    if(line.startsWith("#EXTINF")) {
                        int comma=line.indexOf(',');
                        name=comma>=0?line.substring(comma+1).trim():"Radio";
                        category="Música";
                        java.util.regex.Matcher group=java.util.regex.Pattern.compile("group-title=\"([^\"]*)\"").matcher(line);
                        if(group.find()) category=group.group(1);
                        java.util.regex.Matcher image=java.util.regex.Pattern.compile("tvg-logo=\"([^\"]*)\"").matcher(line);
                        logo=image.find()?image.group(1):"";
                    } else if(!line.startsWith("#") && (line.startsWith("http://") || line.startsWith("https://"))) {
                        loaded.add(new Channel(name,category,line,"Música",logo));
                        name="Radio"; category="Música"; logo="";
                    }
                }
            } catch(Exception e) { error=e.getMessage(); }
            final String failure=error;
            runOnUiThread(() -> {
                if(isFinishing() || isDestroyed() || !"MUSICA".equals(screen)) return;
                musicChannels.clear();
                musicChannels.addAll(loaded);
                while(content.getChildCount()>3) content.removeViewAt(3);
                if(loaded.isEmpty()) {
                    status.setText("No se pudo cargar la lista musical.");
                    content.addView(label("No hay radios disponibles ahora. Comprueba tu conexión e inténtalo de nuevo.",15));
                    return;
                }
                status.setText(loaded.size()+" radios y señales musicales encontradas.");
                for(Channel channel:loaded) {
                    Button item=button("▶  "+channel.name);
                    item.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
                    item.setOnClickListener(v -> {
                        status.setText("Conectando con "+channel.name+"…");
                        play(channel);
                    });
                    LinearLayout musicRow=new LinearLayout(this);
                    musicRow.setGravity(Gravity.CENTER_VERTICAL);
                    musicRow.addView(item,new LinearLayout.LayoutParams(0,dp(54),1));
                    Button star=button(favorites.contains(channel.url)?"★":"☆");
                    star.setTextSize(22);
                    star.setOnClickListener(v -> {
                        if(!favorites.add(channel.url)) favorites.remove(channel.url);
                        prefs.edit().putStringSet("favorites",new LinkedHashSet<>(favorites)).apply();
                        star.setText(favorites.contains(channel.url)?"★":"☆");
                    });
                    musicRow.addView(star,new LinearLayout.LayoutParams(dp(54),dp(54)));
                    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(58));
                    lp.setMargins(0,dp(4),0,dp(4));
                    content.addView(musicRow,lp);
                }
            });
        });
    }

    private void showMatches() {
        screen="PARTIDOS"; content.removeAllViews();
        status.setText("Consultando eventos de fútbol de América y Europa…");
        content.addView(label("EVENTOS DE FÚTBOL · EN VIVO Y PRÓXIMOS",19));
        addFeaturedTiles();
        io.execute(() -> {
            String[][] leagues = {
                {"Inglaterra · Premier League","eng.1"},
                {"España · LaLiga","esp.1"},
                {"Italia · Serie A","ita.1"},
                {"Argentina · Primera División","arg.1"},
                {"Brasil · Série A","bra.1"}
            };
            List<String[]> games=new ArrayList<>();
            int failed=0;
            for(String[] league:leagues) {
                try {
                    JSONObject data=new JSONObject(get("https://site.api.espn.com/apis/site/v2/sports/soccer/"+league[1]+"/scoreboard"));
                    JSONArray events=data.optJSONArray("events");
                    if(events==null) continue;
                    for(int i=0;i<events.length();i++) {
                        JSONObject event=events.optJSONObject(i); if(event==null) continue;
                        String name=event.optString("name","Partido");
                        String date=event.optString("date","");
                        String detail="";
                        JSONArray comps=event.optJSONArray("competitions");
                        if(comps!=null && comps.length()>0) {
                            JSONObject comp=comps.optJSONObject(0);
                            if(comp!=null) {
                                JSONObject st=comp.optJSONObject("status");
                                if(st!=null) { JSONObject type=st.optJSONObject("type"); if(type!=null) detail=type.optString("shortDetail",type.optString("detail","")); }
                                JSONArray teams=comp.optJSONArray("competitors");
                                if(teams!=null) {
                                    StringBuilder score=new StringBuilder();
                                    for(int j=0;j<teams.length();j++) {
                                        JSONObject team=teams.optJSONObject(j); if(team==null) continue;
                                        JSONObject info=team.optJSONObject("team");
                                        if(score.length()>0) score.append("  ·  ");
                                        score.append(info==null?"Equipo":info.optString("displayName","Equipo"));
                                        String points=team.optString("score","");
                                        if(!points.isEmpty()) score.append(" ").append(points);
                                    }
                                    if(score.length()>0) detail=score+(detail.isEmpty()?"":"  |  "+detail);
                                }
                            }
                        }
                        games.add(new String[]{league[0],name,date,detail});
                    }
                } catch(Exception e) { failed++; }
            }
            final int errors=failed;
            runOnUiThread(() -> {
                if(isFinishing() || isDestroyed()) return;
                if(!"PARTIDOS".equals(screen)) return;
                content.removeAllViews();
                content.addView(label("PARTIDOS · EN VIVO Y PRÓXIMOS",19));
                addFeaturedTiles();
                renderAgenda(games);
                if(games.isEmpty()) {
                    status.setText("El calendario no respondió. Vuelve a intentar más tarde.");
                    content.addView(label("No hay eventos de fútbol disponibles en este momento. No se inventan partidos.",16));
                    return;
                }
                status.setText(games.size()+" eventos de fútbol encontrados · "+errors+" ligas sin respuesta. Horarios según la fuente.");
                for(String[] game:games) {
                    TextView item=label(game[0]+"\n"+game[1]+"\n"+game[3]+"\n"+game[2],15);
                    item.setBackground(surface(Color.rgb(10,31,52),Color.rgb(10,105,180)));
                    item.setPadding(dp(16),dp(14),dp(16),dp(14));
                    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
                    lp.setMargins(0,dp(5),0,dp(5)); content.addView(item,lp);
                }
            });
        });
    }


    private void renderAgenda(List<String[]> games) {
        if(agendaContent==null) return;
        agendaContent.removeAllViews();
        if(games.isEmpty()) {
            agendaContent.addView(label("No hay eventos disponibles ahora.",13));
            return;
        }
        int limit=Math.min(games.size(),30);
        for(int i=0;i<limit;i++) {
            String[] game=games.get(i);
            TextView item=label(game[1]+"\n"+game[3]+"\n"+game[2],13);
            item.setBackground(surface(Color.rgb(12,35,57),Color.rgb(9,83,145)));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
            lp.setMargins(0,dp(4),0,dp(4));
            agendaContent.addView(item,lp);
        }
    }

    // Mosaicos de canales con tarjetas rojas/negras, adaptables a TV y móvil.
    private void addFeaturedTiles() {
        TextView heading=label("CANALES DE FÚTBOL",18);
        heading.setTypeface(null,1); heading.setTextColor(Color.rgb(66,215,255));
        content.addView(heading);
        LinearLayout languageRow=new LinearLayout(this);
        Button spanishChannels=button("CANALES EN ESPAÑOL");
        Button brazilChannels=button("CANALES EN PORTUGUÊS · BRASIL");
        LinearLayout.LayoutParams languageLp=new LinearLayout.LayoutParams(0,dp(44),1);
        languageLp.setMargins(dp(3),dp(4),dp(3),dp(4));
        languageRow.addView(spanishChannels,languageLp); languageRow.addView(brazilChannels,languageLp);
        spanishChannels.setOnClickListener(v -> showChannelsByLanguage("es"));
        brazilChannels.setOnClickListener(v -> showChannelsByLanguage("pt"));
        content.addView(languageRow,new LinearLayout.LayoutParams(-1,dp(52)));
        TextView languageNote=label("Catálogo filtrado por país de origen; el idioma de audio depende de cada señal.",11);
        languageNote.setTextColor(Color.LTGRAY);
        content.addView(languageNote);
        addBoliviaOfficialAccess();
        String[][] items = {
            {"ESPN","ESPN"}, {"ESPN 2","ESPN 2"},
            {"ESPN 3","ESPN 3"}, {"ESPN 4","ESPN 4"},
            {"ESPN 5","ESPN 5"}, {"ESPN 6","ESPN 6"},
            {"ESPN 7","ESPN 7"}, {"ESPN ARGENTINA","ESPN Argentina"},
            {"ESPN COLOMBIA","ESPN Colombia"}, {"ESPN BOLIVIA","ESPN Bolivia"},
            {"ESPN PERÚ","ESPN Perú"}, {"ESPN BRASIL","ESPN Brasil"},
            {"DSPORTS","DSports"}, {"DSPORTS 2","DSports 2"},
            {"TNT SPORTS","TNT Sports"}, {"TYC SPORTS","TyC Sports"}
        };
        LinearLayout row=null;
        for(int i=0;i<items.length;i++) {
            if(i%2==0) {
                row=new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,dp(72));
                rp.setMargins(0,dp(4),0,dp(4)); content.addView(row,rp);
            }
            final String title=items[i][0], query=items[i][1];
            LinearLayout tile=new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER);
            tile.setPadding(dp(5),dp(5),dp(5),dp(5));
            tile.setBackground(surface(Color.rgb(12,33,54),Color.rgb(22,139,255)));
            TextView logo=label(title.length()>12?title.substring(0,12):title,17);
            logo.setTypeface(null,1); logo.setTextColor(Color.WHITE); logo.setGravity(Gravity.CENTER);
            logo.setPadding(dp(3),dp(1),dp(3),dp(1));
            TextView caption=label("TOCAR PARA ABRIR",9);
            caption.setTextColor(Color.rgb(90,224,255)); caption.setGravity(Gravity.CENTER);
            caption.setPadding(0,0,0,0);
            tile.addView(logo); tile.addView(caption);
            LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(0,-1,1);
            tp.setMargins(dp(3),0,dp(3),0); row.addView(tile,tp);
            tile.setFocusable(true); tile.setClickable(true);
            tile.setOnClickListener(v -> openFeaturedChannel(query));
        }
    }

    private void addBoliviaOfficialAccess() {
        TextView bolivia=label("CANALES DE BOLIVIA · ACCESO OFICIAL",17);
        bolivia.setTypeface(null,1); bolivia.setTextColor(Color.rgb(66,215,255));
        content.addView(bolivia);
        content.addView(label("Unitel abre su señal oficial. Las señales de Entel se consultan en Entel TV y dependen del plan contratado.",12));
        String[][] local = {
            {"UNITEL SANTA CRUZ · EN VIVO","https://unitel.bo/television/vivo"},
            {"ENTEL GOL · CANAL 56","https://geo.play.entel.bo/web/enteltv/#spa/login"},
            {"ENTEL GOL+ · CANAL 57","https://geo.play.entel.bo/web/enteltv/#spa/login"},
            {"FÚTBOL CANAL · CANAL 59","https://geo.play.entel.bo/web/enteltv/#spa/login"}
        };
        for(String[] item:local) {
            Button b=button("▶  "+item[0]);
            b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            b.setOnClickListener(v -> {
                try {
                    startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,Uri.parse(item[1])));
                    status.setText(item[0]+" · plataforma oficial. Inicia sesión o verifica disponibilidad.");
                } catch(Exception e) {
                    status.setText("No se pudo abrir la plataforma oficial. Comprueba tu conexión.");
                }
            });
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(48));
            lp.setMargins(0,dp(3),0,dp(3)); content.addView(b,lp);
        }
    }

    private void openFeaturedChannel(String query) {
        // Al tocar un mosaico, buscar en el catálogo completo para no ocultar
        // ESPN Brasil si el usuario venía de la vista en español (o viceversa).
        featuredTarget=query;
        selectedLanguage=query.toLowerCase(Locale.ROOT).contains("brasil") ? "pt" : "all";
        selectedCountry=null;
        loadChannels();
    }

    private void openOfficialService(String query) {
        String key=query.toLowerCase(Locale.ROOT);
        String officialUrl=null;
        String provider=null;
        if(key.startsWith("espn")) {
            officialUrl="https://www.disneyplus.com/es-bo";
            provider="Disney+";
        } else if(key.contains("dsports")) {
            officialUrl="https://geo.play.entel.bo/web/enteltv/#spa/login";
            provider="Entel TV";
        }
        if(officialUrl==null) return;
        try {
            android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_VIEW,Uri.parse(officialUrl));
            startActivity(intent);
            status.setText("No hay una señal directa configurada para "+query+". Se abrió "+provider+"; necesitas una cuenta y un paquete que incluya ese canal.");
        } catch(Exception e) {
            status.setText("No hay señal directa para "+query+" y no se pudo abrir "+provider+". Verifica internet y la app/navegador.");
        }
    }

    private boolean spanishOrLatinChannel(String name, String category, String country) {
        String s=(name+" "+category).toLowerCase(Locale.ROOT);
        String[] foreignLanguageMarkers = {
            "english", "deutsch", "german", "français", "francais", "french",
            "italiano", "italian", "arabic", "turkish", "türkçe", "russian", "polski", "polish",
            "nederland", "dutch", "日本", "中文", "한국", "uk sports", "sky uk"
        };
        for(String marker:foreignLanguageMarkers) if(s.contains(marker)) return false;
        if("Brasil".equals(country)) return footballChannel(name, category);
        // Conservar Unitel (incluida la señal Santa Cruz) en el catálogo boliviano.
        if("Bolivia".equals(country)) {
            boolean bolivianNational = s.matches(".*(unitel|unitel scz|unitel santa cruz).*");
            return bolivianNational || footballChannel(name, category);
        }
        return footballChannel(name, category);
    }

    private boolean footballChannel(String name, String category) {
        String s=(name+" "+category).toLowerCase(Locale.ROOT);
        // Priorizar señales deportivas en español solicitadas para Latinoamérica.
        // Solo se muestran si la lista pública contiene una URL real; no se crean
        // ni se sustituyen enlaces de señales premium.
        return s.matches(".*(sport|deportes|futbol|fútbol|football|soccer|espn|dsport|dsports|tnt|tyc|liga|champions|premier|libertadores|sudamericana|laliga|serie a|fifa|gol tv|goltv|entel gol|deportv|tudn|telemundo|fox sports|fox argentina|copa).*");
    }

    private void loadChannels() { loadChannels(true); }

    private void loadChannels(boolean render) {
        if(render) { screen="CANALES"; content.removeAllViews(); status.setText("Buscando canales deportivos disponibles…"); }
        io.execute(() -> {
            List<Channel> loaded=new ArrayList<>();
            String[][] sources={
                
                {"Bolivia","https://nexonic-technologies.github.io/nexonic-iptv/playlists/countries/bo.m3u"},
                {"Argentina","https://nexonic-technologies.github.io/nexonic-iptv/playlists/countries/ar.m3u"},
                {"Brasil","https://nexonic-technologies.github.io/nexonic-iptv/playlists/countries/br.m3u"},
                {"Perú","https://nexonic-technologies.github.io/nexonic-iptv/playlists/countries/pe.m3u"},
                {"Colombia","https://nexonic-technologies.github.io/nexonic-iptv/playlists/countries/co.m3u"},
                {"México","https://nexonic-technologies.github.io/nexonic-iptv/playlists/countries/mx.m3u"},
                {"Deportes internacionales","https://nexonic-technologies.github.io/nexonic-iptv/playlists/categories/sports.m3u"}
            };
            int failed=0;
            for(String[] source:sources) {
                try {
                    String[] lines=get(source[1]).replace("\uFEFF","").split("\\r?\\n");
                    String name="Canal", category=source[0], logo="";
                    for(String raw:lines) {
                        String line=raw.trim(); if(line.isEmpty()) continue;
                        if(line.startsWith("#EXTINF")) {
                            int comma=line.indexOf(',');
                            name=comma>=0?line.substring(comma+1).trim():"Canal";
                            java.util.regex.Matcher lm=java.util.regex.Pattern.compile("tvg-logo=\"([^\"]*)\"").matcher(line);
                            logo=lm.find()?lm.group(1):"";
                            java.util.regex.Matcher m=java.util.regex.Pattern.compile("group-title=\"([^\"]*)\"").matcher(line);
                            if(m.find()) category=m.group(1);
                        } else if(!line.startsWith("#") && line.startsWith("http")) {
                            if("Deportes internacionales".equals(source[0]) ? footballChannel(name,category) : spanishOrLatinChannel(name,category,source[0])) loaded.add(new Channel(name,category,line,source[0],logo));
                            name="Canal"; category=source[0]; logo="";
                        }
                    }
                } catch(Exception e) { failed++; }
            }
            LinkedHashSet<String> seen=new LinkedHashSet<>();
            List<Channel> unique=new ArrayList<>();
            for(Channel c:loaded) {
                boolean languageOk="all".equals(selectedLanguage)
                    || ("es".equals(selectedLanguage) && !"Brasil".equals(c.country) && !"Deportes internacionales".equals(c.country))
                    || ("pt".equals(selectedLanguage) && "Brasil".equals(c.country));
                if(languageOk && seen.add(c.url)) unique.add(c);
            }
            final int errors=failed;
            runOnUiThread(() -> {
                if(isFinishing() || isDestroyed()) return;
                if(render && !"CANALES".equals(screen)) return;
                channels.clear(); channels.addAll(unique);
                if(render) content.removeAllViews();
                else content.addView(label("CANALES DEPORTIVOS DISPONIBLES",18));
                if(render) status.setText(unique.size()+" canales deportivos · "+errors+" listas sin respuesta.");
                if(unique.isEmpty()) {
                    content.addView(label("No hay señales deportivas disponibles ahora. Las señales de pago requieren acceso autorizado.",16));
                    if(featuredTarget!=null) content.addView(label(featuredTarget+" no tiene una fuente reproducible configurada.",15));
                    featuredTarget=null;
                } else if(render && featuredTarget!=null) {
                    String wanted=featuredTarget.toLowerCase(Locale.ROOT);
                    Channel match=null;
                    for(Channel c:unique) {
                        String n=c.name.toLowerCase(Locale.ROOT);
                        if(n.contains(wanted) || (wanted.equals("espn") && n.matches(".*espn([ ._-].*)?"))) { match=c; break; }
                    }
                    featuredTarget=null;
                    if(match!=null) {
                        content.addView(label("Abriendo "+match.name+" · "+match.country,16));
                        play(match);
                        renderCountryChannelsFor(match.country);
                    } else {
                        content.addView(label("No encontramos una señal directa para "+wanted.toUpperCase(Locale.ROOT)+".",15));
                        openOfficialService(wanted);
                        renderCountryFolders();
                    }
                } else if(render && selectedCountry==null) renderCountryFolders();
                else if(render) renderCountryChannels();
                else if("FAVORITOS".equals(screen)) showSavedChannels(true);
                else if("RECIENTES".equals(screen)) showSavedChannels(false);
                else if("CANALES".equals(screen)) renderInlineChannels();
            });
        });
    }

    private void showChannels() { selectedLanguage="all"; selectedCountry=null; loadChannels(); }

    private void showChannelsByLanguage(String language) {
        selectedLanguage=language;
        selectedCountry=null;
        featuredTarget=null;
        loadChannels();
        status.setText("Buscando canales de fútbol en "+("pt".equals(language)?"portugués de Brasil":"español")+"…");
    }

    private void renderInlineChannels() {
        for(Channel c:channels) {
            LinearLayout row=new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(5),dp(3),dp(5),dp(3));
            row.setBackground(surface(Color.rgb(7,22,38),Color.rgb(9,83,145)));
            ImageView badge=new ImageView(this);
            badge.setScaleType(ImageView.ScaleType.FIT_CENTER);
            badge.setBackgroundColor(Color.WHITE);
            LinearLayout.LayoutParams logoParams=new LinearLayout.LayoutParams(dp(54),dp(42));
            logoParams.setMargins(dp(5),dp(4),dp(8),dp(4));
            row.addView(badge,logoParams);
            if(!c.logo.isEmpty()) {
                io.execute(() -> {
                    try {
                        HttpURLConnection conn=(HttpURLConnection)new URL(c.logo).openConnection();
                        conn.setConnectTimeout(3500); conn.setReadTimeout(5000);
                        android.graphics.Bitmap bitmap;
                        try(InputStream in=conn.getInputStream()) { bitmap=BitmapFactory.decodeStream(in); }
                        finally { conn.disconnect(); }
                        if(bitmap!=null) runOnUiThread(() -> badge.setImageBitmap(bitmap));
                    } catch(Exception ignored) {}
                });
            } else badge.setImageResource(android.R.drawable.ic_media_play);
            Button b=button(c.name+" · "+c.country);
            b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            b.setOnClickListener(v -> play(c));
            row.addView(b,new LinearLayout.LayoutParams(0,dp(54),1));
            Button star=button(favorites.contains(c.url)?"★":"☆");
            star.setTextSize(22); star.setMinWidth(dp(48));
            star.setOnClickListener(v -> {
                if(!favorites.add(c.url)) favorites.remove(c.url);
                prefs.edit().putStringSet("favorites",new LinkedHashSet<>(favorites)).apply();
                star.setText(favorites.contains(c.url)?"★":"☆");
            });
            row.addView(star,new LinearLayout.LayoutParams(dp(52),dp(54)));
            LinearLayout.LayoutParams rowLp=new LinearLayout.LayoutParams(-1,dp(62));
            rowLp.setMargins(0,dp(4),0,dp(4)); content.addView(row,rowLp);
        }
        if(channels.isEmpty()) content.addView(label("No hay señales deportivas gratuitas verificadas en las fuentes disponibles. ESPN, DSports, TNT Sports y otras señales premium necesitan un proveedor autorizado.",15));
    }

    private void renderCountryFolders() {
        content.removeAllViews();
        LinkedHashSet<String> countries=new LinkedHashSet<>();
        for(Channel c:channels) countries.add(c.country);
        for(String country:countries) {
            int count=0; for(Channel c:channels) if(c.country.equals(country)) count++;
            Button folder=button("📁  "+country+"  ·  "+count+" canales");
            folder.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            folder.setTextSize(15);
            folder.setBackground(surface(Color.rgb(10,29,49),Color.rgb(22,139,255)));
            folder.setOnClickListener(v -> { selectedCountry=country; renderCountryChannels(); });
            LinearLayout.LayoutParams folderLp=new LinearLayout.LayoutParams(-1,dp(60));
            folderLp.setMargins(0,dp(5),0,dp(5)); content.addView(folder,folderLp);
        }
    }

    private void renderCountryChannelsFor(String country) {
        selectedCountry=country;
        renderCountryChannels();
    }

    private void renderCountryChannels() {
        content.removeAllViews();
        Button back=button("←  Todas las carpetas");
        back.setOnClickListener(v -> { selectedCountry=null; renderCountryFolders(); });
        content.addView(back);
        for(Channel c:channels) if(c.country.equals(selectedCountry)) {
            LinearLayout row=new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(5),dp(3),dp(5),dp(3));
            row.setBackground(surface(Color.rgb(7,22,38),Color.rgb(9,83,145)));
            ImageView badge=new ImageView(this);
            badge.setScaleType(ImageView.ScaleType.FIT_CENTER);
            badge.setBackgroundColor(Color.WHITE);
            LinearLayout.LayoutParams logoParams=new LinearLayout.LayoutParams(dp(54),dp(42));
            logoParams.setMargins(dp(5),dp(4),dp(8),dp(4));
            row.addView(badge,logoParams);
            if(!c.logo.isEmpty()) {
                io.execute(() -> {
                    try {
                        HttpURLConnection conn=(HttpURLConnection)new URL(c.logo).openConnection();
                        conn.setConnectTimeout(5000); conn.setReadTimeout(7000);
                        android.graphics.Bitmap bitmap;
                        try(InputStream in=conn.getInputStream()) { bitmap=BitmapFactory.decodeStream(in); }
                        finally { conn.disconnect(); }
                        if(bitmap!=null) runOnUiThread(() -> badge.setImageBitmap(bitmap));
                    } catch(Exception ignored) {}
                });
            } else {
                badge.setImageResource(android.R.drawable.ic_media_play);
            }
            Button b=button(c.name);
            b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            b.setOnClickListener(v -> play(c));
            row.addView(b,new LinearLayout.LayoutParams(0,dp(54),1));
            Button star=button(favorites.contains(c.url)?"★":"☆");
            star.setTextSize(22); star.setMinWidth(dp(48));
            star.setOnClickListener(v -> { if(!favorites.add(c.url)) favorites.remove(c.url); prefs.edit().putStringSet("favorites",new LinkedHashSet<>(favorites)).apply(); star.setText(favorites.contains(c.url)?"★":"☆"); });
            row.addView(star,new LinearLayout.LayoutParams(dp(52),dp(54)));
            LinearLayout.LayoutParams rowLp=new LinearLayout.LayoutParams(-1,dp(62));
            rowLp.setMargins(0,dp(4),0,dp(4)); content.addView(row,rowLp);
        }
    }

    private void showSavedChannels(boolean onlyFavorites) {
        screen=onlyFavorites?"FAVORITOS":"RECIENTES";
        content.removeAllViews();
        content.addView(label(onlyFavorites?"★  FAVORITOS":"◷  ÚLTIMOS VISTOS",19));
        List<String> urls=onlyFavorites?new ArrayList<>(favorites):new ArrayList<>(recent);
        int count=0;
        for(String url:urls) {
            Channel c=null;
            for(Channel candidate:channels) if(candidate.url.equals(url)) { c=candidate; break; }
            if(c==null) for(Channel candidate:musicChannels) if(candidate.url.equals(url)) { c=candidate; break; }
            if(c==null) continue;
            final Channel savedChannel=c;
            LinearLayout row=new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(surface(Color.rgb(10,31,52),Color.rgb(13,123,210)));
            TextView name=label(savedChannel.name+" · "+savedChannel.country,15);
            row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
            Button open=button("▶"); open.setOnClickListener(v -> play(savedChannel));
            row.addView(open);
            if(onlyFavorites) {
                Button remove=button("★"); remove.setOnClickListener(v -> {
                    favorites.remove(savedChannel.url); prefs.edit().putStringSet("favorites",new LinkedHashSet<>(favorites)).apply();
                    showSavedChannels(true);
                }); row.addView(remove);
            }
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
            lp.setMargins(0,dp(4),0,dp(4)); content.addView(row,lp); count++;
        }
        if(count==0) content.addView(label(onlyFavorites?"Todavía no agregaste canales favoritos.":"Todavía no hay canales vistos.",15));
    }

    private String channelIdentity(String name) {
        return name.toLowerCase(Locale.ROOT)
            .replaceAll("\\b(hd|fhd|uhd|4k|sd)\\b", "")
            .replaceAll("[^a-z0-9]+", " ")
            .trim().replaceAll("\\s+", " ");
    }

    private void play(Channel c) {
        activeChannel=c;
        activeAlternatives.clear();
        failedUrls.clear();
        alternativeIndex=0;
        String identity=channelIdentity(c.name);
        // Busca respaldo en ambas bibliotecas: deportes y radios.
        // Así una radio puede cambiar a otra URL de la misma emisora si falla.
        LinkedHashSet<String> alternativeUrls=new LinkedHashSet<>();
        for(Channel candidate:channels) {
            if(channelIdentity(candidate.name).equals(identity)
                && !candidate.url.equals(c.url) && alternativeUrls.add(candidate.url)) {
                activeAlternatives.add(candidate);
            }
        }
        for(Channel candidate:musicChannels) {
            if(channelIdentity(candidate.name).equals(identity)
                && !candidate.url.equals(c.url) && alternativeUrls.add(candidate.url)) {
                activeAlternatives.add(candidate);
            }
        }
        if(!recent.contains(c.url)) recent.add(0,c.url); else { recent.remove(c.url); recent.add(0,c.url); }
        while(recent.size()>30) recent.remove(recent.size()-1);
        prefs.edit().putString("recent",android.text.TextUtils.join("\n",recent)).apply();
        startPlayback(c);
    }

    private void startPlayback(Channel c) {
        activeChannel=c;
        playbackAttempt++;
        cancelBufferingTimeout();
        try {
            if(player==null) {
                DefaultHttpDataSource.Factory http=new DefaultHttpDataSource.Factory()
                    .setUserAgent("ChenteTV/2.0 Android")
                    .setConnectTimeoutMs(12000).setReadTimeoutMs(20000)
                    .setAllowCrossProtocolRedirects(true);
                player=new ExoPlayer.Builder(this)
                    .setMediaSourceFactory(new DefaultMediaSourceFactory(this).setDataSourceFactory(http))
                    .build();
                playerView.setPlayer(player);
                player.addListener(new Player.Listener() {
                    @Override public void onPlaybackStateChanged(int state) {
                        if(state==Player.STATE_READY) {
                            cancelBufferingTimeout();
                            status.setText("EN VIVO · "+(activeChannel==null?"CANAL":activeChannel.name));
                            status.setOnClickListener(null);
                        } else if(state==Player.STATE_BUFFERING) {
                            status.setText("Conectando · "+(activeChannel==null?"CANAL":activeChannel.name));
                            scheduleBufferingTimeout(playbackAttempt);
                        }
                    }
                    @Override public void onPlayerError(androidx.media3.common.PlaybackException error) {
                        cancelBufferingTimeout();
                        tryNextServer();
                    }
                });
            }
            player.setMediaItem(MediaItem.fromUri(Uri.parse(c.url)));
            player.prepare();
            player.play();
        } catch(Exception e) {
            tryNextServer();
        }
    }

    private void scheduleBufferingTimeout(int attempt) {
        cancelBufferingTimeout();
        bufferingTimeout = () -> {
            if(attempt == playbackAttempt && player != null
                && player.getPlaybackState() == Player.STATE_BUFFERING) {
                status.setText("La señal tarda demasiado. Probando otro servidor…");
                tryNextServer();
            }
        };
        playbackHandler.postDelayed(bufferingTimeout, 20000);
    }

    private void cancelBufferingTimeout() {
        if(bufferingTimeout != null) {
            playbackHandler.removeCallbacks(bufferingTimeout);
            bufferingTimeout = null;
        }
    }

    private void tryNextServer() {
        cancelBufferingTimeout();
        if(activeChannel!=null) failedUrls.add(activeChannel.url);
        while(alternativeIndex<activeAlternatives.size()) {
            Channel next=activeAlternatives.get(alternativeIndex++);
            if(failedUrls.contains(next.url)) continue;
            status.setText("Esta señal falló. Cambiando automáticamente a otro servidor…");
            startPlayback(next);
            return;
        }
        String name=activeChannel==null?"el canal":activeChannel.name;
        String key=name.toLowerCase(Locale.ROOT);
        if(key.contains("espn") || key.contains("dsports")) {
            status.setText("No quedan servidores disponibles. Toca aquí para abrir el servicio oficial de "+name+".");
            status.setOnClickListener(v -> openOfficialService(name));
        } else {
            status.setText("No hay más servidores disponibles para "+name+".");
            status.setOnClickListener(null);
        }
    }

    @Override public void onBackPressed() {
        if(playerDialog!=null && playerDialog.isShowing()) {
            playerDialog.dismiss();
            return;
        }
        if("CANALES".equals(screen) && selectedCountry!=null) {
            selectedCountry=null;
            renderCountryFolders();
            return;
        }
        if(!"PARTIDOS".equals(screen)) {
            selectedCountry=null;
            featuredTarget=null;
            showMatches();
            return;
        }
        super.onBackPressed();
    }

    @Override protected void onStart() {
        super.onStart();
        if(resumePlaybackAfterStop && player!=null && activeChannel!=null) {
            resumePlaybackAfterStop=false;
            player.play();
        }
    }

    @Override protected void onStop() {
        resumePlaybackAfterStop = player!=null && player.isPlaying();
        if(player!=null) player.pause();
        super.onStop();
    }
    @Override protected void onDestroy() { cancelBufferingTimeout(); if(player!=null) { player.release(); player=null; } io.shutdownNow(); super.onDestroy(); }
}
