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

class MainActivity : AppCompatActivity() {
    private data class Channel(val name: String, val detail: String, val url: String, val direct: Boolean = false)
    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var status: TextView
    private lateinit var channelList: ListView
    private lateinit var emptyState: TextView
    private var currentSection = "Deportes"

    // Catálogo inicial limitado a una emisión pública oficial. No se incluyen listas
    // de terceros ni señales de pago sin autorización verificable.
    private val sports = listOf(
        Channel("DeporTV Argentina", "Señal oficial · emisión en directo", "https://www.youtube.com/channel/UCSmh3DFxBwFurMttT60PQ1g/live"),
        Channel("TV Pública Argentina", "Canal público · emisión oficial", "https://www.youtube.com/tvpublicaargentina/live")
    )
    private val music = listOf(
        Channel("esLatino Radio · Bolivia", "Radio musical oficial · La Paz y Cochabamba", "https://eslatinoradio.com/")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildInterface()
        initializePlayer()
        showSection("Deportes")
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setBackgroundColor(0xFF101820.toInt())
        }
        root.addView(TextView(this).apply {
            text = "CHENTE IPTV"
            textSize = 25f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER_VERTICAL
        }, LinearLayout.LayoutParams(-1, dp(52)))

        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        tabs.addView(Button(this).apply {
            text = "DEPORTES"
            contentDescription = "Deportes"
            setOnClickListener { showSection("Deportes") }
        }, LinearLayout.LayoutParams(0, dp(52), 1f))
        tabs.addView(Button(this).apply {
            text = "MÚSICA"
            contentDescription = "Música"
            setOnClickListener { showSection("Música") }
        }, LinearLayout.LayoutParams(0, dp(52), 1f))
        root.addView(tabs)

        playerView = PlayerView(this).apply {
            useController = true
            setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
            setBackgroundColor(0xFF000000.toInt())
        }
        root.addView(playerView, LinearLayout.LayoutParams(-1, dp(210)))

        status = TextView(this).apply {
            text = "Selecciona una emisión del catálogo."
            textSize = 14f
            setTextColor(0xFFB9D2E8.toInt())
            gravity = Gravity.CENTER_VERTICAL
        }
        root.addView(status, LinearLayout.LayoutParams(-1, dp(42)))

        emptyState = TextView(this).apply {
            textSize = 16f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        root.addView(emptyState, LinearLayout.LayoutParams(-1, dp(90)))

        channelList = ListView(this).apply {
            setBackgroundColor(0xFF172431.toInt())
            divider = android.graphics.drawable.ColorDrawable(0xFF34495A.toInt())
            dividerHeight = dp(1)
        }
        root.addView(channelList, LinearLayout.LayoutParams(-1, 0, 1f))
        channelList.setOnItemClickListener { _, _, position, _ ->
            val items = if (currentSection == "Deportes") sports else music
            if (position in items.indices) openChannel(items[position])
        }
        setContentView(root)
    }

    private fun showSection(section: String) {
        currentSection = section
        val items = if (section == "Deportes") sports else music
        channelList.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, items.map { "▶  ${it.name}\n     ${it.detail}" })
        emptyState.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        emptyState.text = if (section == "Música")
            "Abre la radio oficial para escuchar su emisión en vivo. Pronto se añadirán más radios y conciertos autorizados."
        else "No hay emisiones disponibles en este momento."
        channelList.visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
        status.text = if (items.isEmpty()) "Catálogo de $section" else "${items.size} emisión disponible · $section"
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
                        else -> "Selecciona una emisión del catálogo."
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
        // Los enlaces oficiales de plataformas se abren en su aplicación/web:
        // no se presentan como streams directos reproducibles por ExoPlayer.
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(channel.url)))
            status.text = "Abriendo emisión oficial: ${channel.name}"
        }.onFailure {
            status.text = "No se pudo abrir la emisión. Comprueba tu conexión."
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
