package tv.chente.app;

import android.app.Activity;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.graphics.BitmapFactory;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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
    private LinearLayout root, content;
    private TextView status;
    private PlayerView playerView;
    private ExoPlayer player;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final List<Channel> channels = new ArrayList<>();
    private String screen = "PARTIDOS";
    private String selectedCountry = null;

    private static class Channel {
        final String name, category, url, country, logo;
        Channel(String n, String c, String u, String countryName, String logoUrl) { name=n; category=c; url=u; country=countryName; logo=logoUrl; }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        buildUi();
        showMatches();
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
        b.setBackground(surface(Color.rgb(17,48,77),Color.rgb(42,78,112)));
        b.setPadding(dp(12),dp(5),dp(12),dp(5));
        b.setTextColor(Color.WHITE);
        return b;
    }

    private android.graphics.drawable.GradientDrawable surface(int color, int stroke) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(16));
        d.setStroke(dp(1), stroke); return d;
    }

    private void buildUi() {
        getWindow().getDecorView().setBackgroundColor(Color.rgb(5,10,20));
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14),dp(10),dp(14),dp(10));
        root.setBackgroundColor(Color.rgb(5,10,20));

        LinearLayout brandBar = new LinearLayout(this);
        brandBar.setGravity(Gravity.CENTER_VERTICAL);
        brandBar.setPadding(dp(6),dp(5),dp(6),dp(8));
        TextView mark = label("▶",25);
        mark.setTextColor(Color.rgb(33,166,255)); mark.setTypeface(null,1);
        brandBar.addView(mark,new LinearLayout.LayoutParams(dp(38),dp(48)));
        LinearLayout brandCopy = new LinearLayout(this); brandCopy.setOrientation(LinearLayout.VERTICAL);
        TextView brand = label("CHENTE IPTV",21); brand.setTypeface(null,1);
        brand.setTextColor(Color.WHITE); brand.setPadding(0,0,0,0);
        TextView sub = label("FÚTBOL EN VIVO  ·  TU CANAL DE PARTIDOS",10);
        sub.setTextColor(Color.rgb(139,169,202)); sub.setPadding(0,0,0,0);
        brandCopy.addView(brand); brandCopy.addView(sub);
        brandBar.addView(brandCopy,new LinearLayout.LayoutParams(0,-2,1));
        TextView live = label("● EN VIVO",10); live.setTextColor(Color.rgb(91,220,160));
        brandBar.addView(live);
        root.addView(brandBar,new LinearLayout.LayoutParams(-1,dp(58)));

        LinearLayout nav = new LinearLayout(this);
        nav.setPadding(dp(4),dp(4),dp(4),dp(4));
        nav.setBackground(surface(Color.rgb(13,27,45),Color.rgb(29,55,82)));
        Button matches = button("⚽  PARTIDOS");
        Button tv = button("▦  CANALES");
        matches.setBackground(surface(Color.rgb(0,119,210),Color.rgb(62,174,255)));
        tv.setBackground(surface(Color.rgb(20,43,68),Color.rgb(29,55,82)));
        nav.addView(matches,new LinearLayout.LayoutParams(0,dp(48),1));
        nav.addView(tv,new LinearLayout.LayoutParams(0,dp(48),1));
        matches.setOnClickListener(v -> { matches.setBackground(surface(Color.rgb(0,119,210),Color.rgb(62,174,255))); tv.setBackground(surface(Color.rgb(20,43,68),Color.rgb(29,55,82))); showMatches(); });
        tv.setOnClickListener(v -> { tv.setBackground(surface(Color.rgb(0,119,210),Color.rgb(62,174,255))); matches.setBackground(surface(Color.rgb(20,43,68),Color.rgb(29,55,82))); showChannels(); });
        root.addView(nav,new LinearLayout.LayoutParams(-1,dp(58)));

        Button refresh = button("↻  ACTUALIZAR");
        refresh.setTextSize(12); refresh.setBackground(surface(Color.rgb(15,34,55),Color.rgb(35,67,99)));
        refresh.setOnClickListener(v -> { if ("PARTIDOS".equals(screen)) showMatches(); else loadChannels(); });
        LinearLayout.LayoutParams refreshLp=new LinearLayout.LayoutParams(-1,dp(40));
        refreshLp.topMargin=dp(8); root.addView(refresh,refreshLp);

        status = label("Preparando fútbol…",12);
        status.setTextColor(Color.rgb(174,198,222));
        root.addView(status,new LinearLayout.LayoutParams(-1,dp(42)));

        LinearLayout playerPanel=new LinearLayout(this);
        playerPanel.setOrientation(LinearLayout.VERTICAL);
        playerPanel.setPadding(dp(7),dp(7),dp(7),dp(7));
        playerPanel.setBackground(surface(Color.rgb(11,20,33),Color.rgb(35,61,88)));
        TextView playerTitle=label("REPRODUCTOR  ·  SEÑAL SELECCIONADA",10);
        playerTitle.setTextColor(Color.rgb(127,163,198));
        playerPanel.addView(playerTitle);
        playerView = new PlayerView(this);
        playerView.setUseController(true);
        playerView.setBackgroundColor(Color.BLACK);
        playerPanel.addView(playerView,new LinearLayout.LayoutParams(-1,dp(178)));
        LinearLayout.LayoutParams playerLp=new LinearLayout.LayoutParams(-1,-2);
        playerLp.bottomMargin=dp(10); root.addView(playerPanel,playerLp);

        TextView listTitle=label("EXPLORAR FÚTBOL",16);
        listTitle.setTypeface(null,1); listTitle.setTextColor(Color.WHITE);
        root.addView(listTitle,new LinearLayout.LayoutParams(-1,dp(38)));
        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0,dp(2),0,dp(18));
        scroll.addView(content);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
    }

    private String get(String address) throws Exception {
        HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();
        c.setConnectTimeout(9000); c.setReadTimeout(14000);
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

    private void showMatches() {
        screen="PARTIDOS"; content.removeAllViews();
        status.setText("Consultando partidos y calendarios de América y Europa…");
        content.addView(label("PARTIDOS · EN VIVO Y PRÓXIMOS",19));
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
                if(!"PARTIDOS".equals(screen)) return;
                content.removeAllViews();
                if(games.isEmpty()) {
                    status.setText("El calendario no respondió. Vuelve a intentar más tarde.");
                    content.addView(label("No hay datos de partidos disponibles en este momento. No se inventan encuentros.",16));
                    return;
                }
                status.setText(games.size()+" partidos/eventos encontrados · "+errors+" ligas sin respuesta. Horarios según la fuente.");
                for(String[] game:games) {
                    TextView item=label(game[0]+"\n"+game[1]+"\n"+game[3]+"\n"+game[2],15);
                    item.setBackground(surface(Color.rgb(15,32,52),Color.rgb(32,62,91)));
                    item.setPadding(dp(16),dp(14),dp(16),dp(14));
                    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
                    lp.setMargins(0,dp(5),0,dp(5)); content.addView(item,lp);
                }
            });
        });
    }

    private boolean spanishOrLatinChannel(String name, String category, String country) {
        String s=(name+" "+category).toLowerCase(Locale.ROOT);
        String[] foreignLanguageMarkers = {
            "english", "deutsch", "german", "français", "francais", "french",
            "italiano", "italian", "português", "portugues", "portuguese",
            "arabic", "turkish", "türkçe", "russian", "polski", "polish",
            "nederland", "dutch", "日本", "中文", "한국", "uk sports", "sky uk"
        };
        for(String marker:foreignLanguageMarkers) if(s.contains(marker)) return false;
        if("Brasil".equals(country)) return false;
        return footballChannel(name, category);
    }

    private boolean footballChannel(String name, String category) {
        String s=(name+" "+category).toLowerCase(Locale.ROOT);
        // Priorizar señales deportivas en español solicitadas para Latinoamérica.
        // Solo se muestran si la lista pública contiene una URL real; no se crean
        // ni se sustituyen enlaces de señales premium.
        return s.matches(".*(sport|deportes|futbol|fútbol|football|soccer|espn|dsport|dsports|tnt|tyc|liga|champions|premier|libertadores|sudamericana|laliga|serie a|fifa|gol tv|goltv|deportv|tudn|telemundo|fox sports|fox argentina|copa).*");
    }

    private void loadChannels() {
        screen="CANALES"; content.removeAllViews();
        status.setText("Buscando fútbol y señales en español de Latinoamérica…");
        io.execute(() -> {
            List<Channel> loaded=new ArrayList<>();
            String[][] sources={
                
                {"Bolivia","https://nexonic-technologies.github.io/nexonic-iptv/playlists/countries/bo.m3u"},
                {"Argentina","https://nexonic-technologies.github.io/nexonic-iptv/playlists/countries/ar.m3u"},
                {"Chile","https://nexonic-technologies.github.io/nexonic-iptv/playlists/countries/cl.m3u"},
                {"Colombia","https://nexonic-technologies.github.io/nexonic-iptv/playlists/countries/co.m3u"},
                {"Ecuador","https://nexonic-technologies.github.io/nexonic-iptv/playlists/countries/ec.m3u"},
                {"Paraguay","https://nexonic-technologies.github.io/nexonic-iptv/playlists/countries/py.m3u"},
                {"Perú","https://nexonic-technologies.github.io/nexonic-iptv/playlists/countries/pe.m3u"},
                {"Uruguay","https://nexonic-technologies.github.io/nexonic-iptv/playlists/countries/uy.m3u"}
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
                            if(spanishOrLatinChannel(name,category,source[0])) loaded.add(new Channel(name,category,line,source[0],logo));
                            name="Canal"; category=source[0]; logo="";
                        }
                    }
                } catch(Exception e) { failed++; }
            }
            LinkedHashSet<String> seen=new LinkedHashSet<>();
            List<Channel> unique=new ArrayList<>();
            for(Channel c:loaded) if(seen.add(c.url)) unique.add(c);
            final int errors=failed;
            runOnUiThread(() -> {
                if(!"CANALES".equals(screen)) return;
                channels.clear(); channels.addAll(unique); content.removeAllViews();
                status.setText(unique.size()+" señales de fútbol en español · "+errors+" listas sin respuesta.");
                if(unique.isEmpty()) content.addView(label("No hay señales deportivas disponibles ahora. Las señales de pago requieren acceso autorizado.",16));
                else if(selectedCountry==null) renderCountryFolders(); else renderCountryChannels();
            });
        });
    }

    private void showChannels() { selectedCountry=null; loadChannels(); }

    private void renderCountryFolders() {
        content.removeAllViews();
        LinkedHashSet<String> countries=new LinkedHashSet<>();
        for(Channel c:channels) countries.add(c.country);
        for(String country:countries) {
            int count=0; for(Channel c:channels) if(c.country.equals(country)) count++;
            Button folder=button("📁  "+country+"  ·  "+count+" canales");
            folder.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            folder.setTextSize(15);
            folder.setBackground(surface(Color.rgb(15,35,58),Color.rgb(34,74,110)));
            folder.setOnClickListener(v -> { selectedCountry=country; renderCountryChannels(); });
            LinearLayout.LayoutParams folderLp=new LinearLayout.LayoutParams(-1,dp(60));
            folderLp.setMargins(0,dp(5),0,dp(5)); content.addView(folder,folderLp);
        }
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
            row.setBackground(surface(Color.rgb(13,29,47),Color.rgb(30,57,83)));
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
            LinearLayout.LayoutParams rowLp=new LinearLayout.LayoutParams(-1,dp(62));
            rowLp.setMargins(0,dp(4),0,dp(4)); content.addView(row,rowLp);
        }
    }

    private void play(Channel c) {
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
                        if(state==Player.STATE_READY) status.setText("EN VIVO · "+c.name);
                        else if(state==Player.STATE_BUFFERING) status.setText("Conectando · "+c.name);
                    }
                    @Override public void onPlayerError(androidx.media3.common.PlaybackException error) {
                        status.setText("No se pudo reproducir esta señal. Puede estar fuera de línea o restringida.");
                    }
                });
            }
            player.setMediaItem(MediaItem.fromUri(Uri.parse(c.url)));
            player.prepare(); player.play();
        } catch(Exception e) { status.setText("No se pudo abrir esta señal."); }
    }

    @Override protected void onStop() { super.onStop(); if(player!=null) player.pause(); }
    @Override protected void onDestroy() { if(player!=null) { player.release(); player=null; } io.shutdown(); super.onDestroy(); }
}
