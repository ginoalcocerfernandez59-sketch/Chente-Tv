package com.chente.iptv

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {
    private data class Channel(val name: String, val detail: String, val url: String, val direct: Boolean = false)
    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var status: TextView
    private lateinit var channelList: ListView
    private lateinit var emptyState: TextView
    private lateinit var footballButton: Button
    private lateinit var musicButton: Button
    private var currentSection = "Fútbol en vivo"

    // Catálogo de respaldo: enlaces oficiales, nunca señales premium no autorizadas.
    private var sports = listOf(
        Channel("DeporTV Argentina", "Emisión oficial · abrir señal del canal", "https://www.youtube.com/channel/UCSmh3DFxBwFurMttT60PQ1g/live"),
        Channel("TV Pública Argentina", "Canal público · emisión oficial", "https://www.youtube.com/tvpublicaargentina/live")
    )
    private var music = listOf(
        Channel("esLatino Radio", "Radio musical oficial · sitio de la emisora", "https://eslatinoradio.com/")
    )
    private val catalogUrl = "https://raw.githubusercontent.com/ginoalcocerfernandez59-sketch/Chente-Tv/main/channels.json"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildInterface()
        initializePlayer()
        showSection("Fútbol en vivo")
        refreshRemoteCatalog()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(12))
            setBackgroundColor(0xFF101820.toInt())
            isFocusableInTouchMode = true
        }
        root.addView(TextView(this).apply {
            text = "CHENTE IPTV"
            textSize = 26f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER_VERTICAL
            contentDescription = "Chente IPTV"
        }, LinearLayout.LayoutParams(-1, dp(54)))

        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        footballButton = makeTabButton("⚽  FÚTBOL EN VIVO") { showSection("Fútbol en vivo") }
        musicButton = makeTabButton("♫  MÚSICA") { showSection("Música") }
        tabs.addView(footballButton, LinearLayout.LayoutParams(0, dp(56), 1f).apply { marginEnd = dp(6) })
        tabs.addView(musicButton, LinearLayout.LayoutParams(0, dp(56), 1f).apply { marginStart = dp(6) })
        root.addView(tabs)

        playerView = PlayerView(this).apply {
            useController = true
            setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
            setBackgroundColor(0xFF000000.toInt())
            contentDescription = "Reproductor de video"
        }
        root.addView(playerView, LinearLayout.LayoutParams(-1, dp(220)))

        status = TextView(this).apply {
            text = "Cargando catálogo oficial…"
            textSize = 14f
            setTextColor(0xFFB9D2E8.toInt())
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), 0)
        }
        root.addView(status, LinearLayout.LayoutParams(-1, dp(44)))

        emptyState = TextView(this).apply {
            textSize = 16f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        root.addView(emptyState, LinearLayout.LayoutParams(-1, dp(100)))

        channelList = ListView(this).apply {
            setBackgroundColor(0xFF172431.toInt())
            divider = android.graphics.drawable.ColorDrawable(0xFF34495A.toInt())
            dividerHeight = dp(1)
            isFocusable = true
            isFocusableInTouchMode = true
        }
        root.addView(channelList, LinearLayout.LayoutParams(-1, 0, 1f))
        channelList.setOnItemClickListener { _, _, position, _ ->
            val items = if (currentSection == "Fútbol en vivo") sports else music
            if (position in items.indices) openChannel(items[position])
        }
        setContentView(root)
    }

    private fun makeTabButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            textSize = 13f
            isAllCaps = false
            setTextColor(0xFFFFFFFF.toInt())
            setBackgroundColor(0xFF1769AA.toInt())
            isFocusable = true
            isFocusableInTouchMode = true
            setOnClickListener { action() }
        }

    private fun showSection(section: String) {
        currentSection = section
        val items = if (section == "Fútbol en vivo") sports else music
        footballButton.alpha = if (section == "Fútbol en vivo") 1f else 0.68f
        musicButton.alpha = if (section == "Música") 1f else 0.68f
        channelList.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_list_item_1,
            items.map { "▶  ${it.name}\n     ${it.detail}" }
        )
        emptyState.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        emptyState.text = if (section == "Música")
            "No hay una señal de audio directa verificada. Puedes visitar la web oficial de la emisora."
        else "No hay emisiones disponibles en este momento."
        channelList.visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
        status.text = if (items.isEmpty()) "Catálogo de $section" else "${items.size} fuente(s) oficial(es) · $section"
    }

    // Actualiza el catálogo desde el JSON público del proyecto. Si no hay conexión,
    // conserva las fuentes de respaldo ya incluidas en la aplicación.
    private fun refreshRemoteCatalog() {
        thread(name = "chente-catalog") {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(catalogUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/json")
                }
                if (connection.responseCode !in 200..299) error("HTTP ${connection.responseCode}")
                val jsonText = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val array = JSONObject(jsonText).optJSONArray("channels") ?: error("Catálogo sin canales")
                val newSports = mutableListOf<Channel>()
                val newMusic = mutableListOf<Channel>()
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    if (!item.optBoolean("enabled", true)) continue
                    val sources = item.optJSONArray("sources") ?: continue
                    val source = sources.optJSONObject(0) ?: continue
                    val url = source.optString("url", "")
                    if (!url.startsWith("https://")) continue
                    val type = source.optString("type", "")
                    val direct = type == "authorized_hls" || type == "authorized_direct_stream"
                    val name = item.optString("name", "Emisión oficial")
                    val category = item.optString("section", item.optString("sectionId", "")).lowercase()
                    val isMusic = category.contains("music") || category.contains("música") ||
                        name.contains("radio", ignoreCase = true) ||
                        name.contains("music", ignoreCase = true) ||
                        name.contains("música", ignoreCase = true) ||
                        name.contains("concierto", ignoreCase = true)
                    val detail = if (direct) "Señal directa autorizada" else "Enlace oficial · abrir emisor"
                    val channel = Channel(name, detail, url, direct)
                    if (isMusic) newMusic.add(channel) else newSports.add(channel)
                }
                runOnUiThread {
                    if (newSports.isNotEmpty()) sports = newSports
                    if (newMusic.isNotEmpty()) music = newMusic
                    showSection(currentSection)
                    status.text = "Catálogo actualizado · ${sports.size + music.size} fuente(s) oficial(es)"
                }
            } catch (_: Exception) {
                runOnUiThread {
                    status.text = "Catálogo local disponible · no se pudo actualizar ahora"
                    showSection(currentSection)
                }
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun initializePlayer() {
        player = ExoPlayer.Builder(this).build().also { exo ->
            playerView.player = exo
            exo.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    status.text = when (state) {
                        Player.STATE_BUFFERING -> "Conectando y cargando señal…"
                        Player.STATE_READY -> "Señal reproduciéndose"
                        Player.STATE_ENDED -> "La reproducción terminó"
                        else -> "Selecciona una emisión oficial del catálogo."
                    }
                }
                override fun onPlayerError(error: PlaybackException) {
                    status.text = "No se pudo reproducir esta señal."
                }
            })
        }
    }

    private fun openChannel(channel: Channel) {
        if (channel.direct) {
            val uri = Uri.parse(channel.url)
            player?.let { exo ->
                exo.setMediaItem(MediaItem.fromUri(uri))
                exo.prepare()
                exo.playWhenReady = true
            }
            return
        }
        // Sitios oficiales externos no se presentan como streams directos internos.
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(channel.url)))
            status.text = "Abriendo fuente oficial: ${channel.name}"
        }.onFailure {
            status.text = "No se pudo abrir la fuente. Comprueba tu conexión."
        }
    }

    override fun onStop() {
        super.onStop()
        player?.pause()
    }

    override fun onDestroy() {
        playerView.player = null
        player?.release()
        player = null
        super.onDestroy()
    }
}
