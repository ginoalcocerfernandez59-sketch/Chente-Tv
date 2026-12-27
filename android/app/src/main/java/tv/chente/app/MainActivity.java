package tv.chente.app;

import android.app.Activity;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

public class MainActivity extends Activity {
    private WebView web;
    private FrameLayout root;
    private FrameLayout playerLayer;
    private PlayerView playerView;
    private ExoPlayer player;
    private final ArrayList<Uri> streamUris = new ArrayList<>();
    private int streamIndex = 0;
    private String playbackTitle = "CHENTE EN VIVO";

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.rgb(16,19,27));
        getWindow().setNavigationBarColor(Color.BLACK);
        root = new FrameLayout(this);
        web = new WebView(this);
        web.setFocusable(true);
        web.setFocusableInTouchMode(true);
        web.setBackgroundColor(Color.rgb(11,14,20));
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        web.addJavascriptInterface(new ChenteBridge(), "ChentePlayer");
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if ("file".equals(uri.getScheme())) return false;
                if ("https".equals(uri.getScheme()) || "http".equals(uri.getScheme())) return false;
                return true;
            }
        });
        root.addView(web, new FrameLayout.LayoutParams(-1,-1));
        setContentView(root);
        web.requestFocus();
        web.loadUrl("file:///android_asset/index.html");
    }

    private class ChenteBridge {
        @JavascriptInterface public void playStreams(String json, String title) {
            runOnUiThread(() -> startAuthorizedStreams(json, title));
        }
    }

    private void startAuthorizedStreams(String json, String title) {
        try {
            JSONArray items = new JSONArray(json);
            streamUris.clear();
            for (int i=0; i<items.length(); i++) {
                JSONObject item = items.optJSONObject(i);
                if (item == null || !item.optBoolean("authorized", false)) continue;
                String raw = item.optString("watchUrl", "");
                Uri uri = Uri.parse(raw);
                if ("https".equalsIgnoreCase(uri.getScheme()) && uri.getHost()!=null) streamUris.add(uri);
            }
            if (streamUris.isEmpty()) {
                Toast.makeText(this, "No hay una señal autorizada disponible.", Toast.LENGTH_LONG).show();
                return;
            }
            playbackTitle = title == null ? "CHENTE EN VIVO" : title;
            streamIndex = 0;
            showPlayer();
            playCurrentStream();
        } catch (Exception e) {
            Toast.makeText(this, "No se pudo abrir la señal.", Toast.LENGTH_LONG).show();
        }
    }

    private void showPlayer() {
        if (playerLayer != null) return;
        playerLayer = new FrameLayout(this);
        playerLayer.setBackgroundColor(Color.BLACK);
        playerView = new PlayerView(this);
        playerView.setUseController(true);
        playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS);
        playerLayer.addView(playerView, new FrameLayout.LayoutParams(-1,-1));
        TextView close = new TextView(this);
        close.setText("  ‹ Volver  ");
        close.setTextColor(Color.WHITE);
        close.setTextSize(16);
        close.setGravity(Gravity.CENTER);
        close.setBackgroundColor(0xCC151A24);
        FrameLayout.LayoutParams closeParams = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, dp(44), Gravity.TOP|Gravity.START);
        closeParams.topMargin = dp(12);
        closeParams.leftMargin = dp(12);
        playerLayer.addView(close, closeParams);
        close.setOnClickListener(v -> closePlayer());
        root.addView(playerLayer, new FrameLayout.LayoutParams(-1,-1));
        playerLayer.setFocusable(true);
        playerLayer.requestFocus();
    }

    private void playCurrentStream() {
        if (streamIndex >= streamUris.size()) {
            Toast.makeText(this, "No fue posible reproducir las señales autorizadas disponibles.", Toast.LENGTH_LONG).show();
            closePlayer();
            return;
        }
        if (player == null) {
            player = new ExoPlayer.Builder(this).build();
            playerView.setPlayer(player);
            player.addListener(new Player.Listener() {
                @Override public void onPlayerError(PlaybackException error) {
                    streamIndex++;
                    if (streamIndex < streamUris.size()) {
                        Toast.makeText(MainActivity.this, "La señal falló. Probando otra señal autorizada…", Toast.LENGTH_SHORT).show();
                        playCurrentStream();
                    } else {
                        Toast.makeText(MainActivity.this, "No hay otra señal autorizada disponible.", Toast.LENGTH_LONG).show();
                        closePlayer();
                    }
                }
            });
        }
        player.setMediaItem(MediaItem.fromUri(streamUris.get(streamIndex)));
        player.prepare();
        player.play();
    }

    private int dp(int value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }

    private void closePlayer() {
        if (player != null) {
            player.release();
            player = null;
        }
        if (playerLayer != null) {
            root.removeView(playerLayer);
            playerLayer = null;
            playerView = null;
        }
        streamUris.clear();
        if (web != null) web.requestFocus();
    }

    @Override public void onBackPressed() {
        if (playerLayer != null) closePlayer();
        else if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        closePlayer();
        if (web != null) { web.destroy(); web = null; }
        super.onDestroy();
    }
}