package com.chente.iptv

import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

class MainActivity : AppCompatActivity() {
    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var urlInput: EditText
    private lateinit var status: TextView
    private lateinit var playlistInput: EditText
    private lateinit var channelSpinner: Spinner
    private val channels = mutableListOf<Pair<String, String>>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildInterface()
        initializePlayer()
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 16, 20, 12)
            setBackgroundColor(0xFF101820.toInt())
        }
        root.addView(TextView(this).apply {
            text = "CHENTE IPTV"; textSize = 25f
            setTextColor(0xFFFFFFFF.toInt()); gravity = Gravity.CENTER_VERTICAL
        }, LinearLayout.LayoutParams(-1, 54))

        playerView = PlayerView(this).apply {
            useController = true
            setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
            setBackgroundColor(0xFF000000.toInt())
        }
        root.addView(playerView, LinearLayout.LayoutParams(-1, 0, 1f))
        status = TextView(this).apply {
            text = "Reproductor listo. Usa una fuente autorizada."
            setTextColor(0xFFB9D2E8.toInt()); textSize = 14f
        }
        root.addView(status, LinearLayout.LayoutParams(-1, 36))

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        urlInput = EditText(this).apply {
            hint = "URL HLS/M3U8 autorizada"; setSingleLine(true)
            setTextColor(0xFFFFFFFF.toInt()); setHintTextColor(0xFF9AA9B8.toInt())
        }
        row.addView(urlInput, LinearLayout.LayoutParams(0, 58, 1f))
        row.addView(Button(this).apply {
            text = "REPRODUCIR"; setOnClickListener { playUrl(urlInput.text.toString().trim()) }
        }, LinearLayout.LayoutParams(-2, 58))
        root.addView(row)

        val listRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        playlistInput = EditText(this).apply {
            hint = "URL de lista M3U autorizada"; setSingleLine(true)
            setTextColor(0xFFFFFFFF.toInt()); setHintTextColor(0xFF9AA9B8.toInt())
        }
        listRow.addView(playlistInput, LinearLayout.LayoutParams(0, 54, 1f))
        listRow.addView(Button(this).apply {
            text = "CARGAR LISTA"; setOnClickListener { loadPlaylist(playlistInput.text.toString().trim()) }
        }, LinearLayout.LayoutParams(-2, 54))
        root.addView(listRow)

        channelSpinner = Spinner(this)
        channelSpinner.setBackgroundColor(0xFF263746.toInt())
        channelSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                if (position in channels.indices) { urlInput.setText(channels[position].second); playUrl(channels[position].second) }
            }
        }
        root.addView(channelSpinner, LinearLayout.LayoutParams(-1, 54))
        setContentView(root)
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
                        else -> "Reproductor listo"
                    }
                }
                override fun onPlayerError(error: PlaybackException) {
                    status.text = "No se pudo reproducir. Revisa fuente y conexión."
                }
            })
        }
    }

    private fun playUrl(raw: String) {
        val uri = runCatching { Uri.parse(raw) }.getOrNull()
        if (uri == null || uri.scheme !in listOf("https", "http") || uri.host.isNullOrBlank()) {
            status.text = "Introduce una dirección HTTP o HTTPS válida."; return
        }
        player?.let { exo ->
            status.text = "Conectando…"
            exo.setMediaItem(MediaItem.fromUri(uri)); exo.prepare(); exo.playWhenReady = true
        }
    }

    private fun loadPlaylist(raw: String) {
        val uri = runCatching { Uri.parse(raw) }.getOrNull()
        if (uri == null || uri.scheme !in listOf("https", "http") || uri.host.isNullOrBlank()) {
            status.text = "Introduce una URL HTTP/HTTPS válida para la lista."; return
        }
        status.text = "Descargando lista M3U…"
        Thread {
            try {
                val connection = java.net.URL(raw).openConnection()
                connection.connectTimeout = 12000; connection.readTimeout = 20000
                val body = connection.getInputStream().bufferedReader().use { it.readText() }
                val parsed = parseM3u(body)
                runOnUiThread {
                    channels.clear(); channels.addAll(parsed)
                    channelSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, channels.map { it.first })
                    status.text = if (channels.isEmpty()) "La lista no contiene canales válidos." else "Lista cargada: ${channels.size} canales."
                }
            } catch (_: Exception) {
                runOnUiThread { status.text = "No se pudo cargar la lista. Comprueba la URL." }
            }
        }.start()
    }

    private fun parseM3u(body: String): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        var name = "Canal"
        body.lineSequence().forEach { line ->
            val value = line.trim()
            if (value.startsWith("#EXTINF", true)) name = value.substringAfter(',', "Canal").trim().ifBlank { "Canal" }
            else if (value.startsWith("https://") || value.startsWith("http://")) { result.add(name to value); name = "Canal" }
        }
        return result
    }

    override fun onStop() { super.onStop(); player?.pause() }
    override fun onDestroy() { playerView.player = null; player?.release(); player = null; super.onDestroy() }
}
