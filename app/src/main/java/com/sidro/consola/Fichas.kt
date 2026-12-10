package com.sidro.consola

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

/** Descripción de cada juego (resumen de Wikipedia, guardado en el móvil) */
object Fichas {
    private val hilos = Executors.newFixedThreadPool(2)
    private val principal = Handler(Looper.getMainLooper())

    fun descripcion(ctx: Context, item: Item, alTerminar: (String) -> Unit) {
        val app = ctx.applicationContext
        hilos.execute {
            val carpeta = File(app.filesDir, "fichas").apply { mkdirs() }
            val f = File(carpeta, Integer.toHexString(item.id.hashCode()) + ".txt")
            var texto = if (f.exists()) f.readText() else null
            if (texto == null) {
                texto = buscar(item.titulo, item.sistema?.nombre)
                if (texto != null) f.writeText(texto)
            }
            val r = texto ?: ""
            principal.post { alTerminar(r) }
        }
    }

    private fun buscar(titulo: String, consola: String?): String? {
        val consultas = listOf(
            "es" to "$titulo videojuego", "es" to titulo,
            "en" to "$titulo ${consola ?: ""} video game", "en" to "$titulo video game",
        )
        for ((idioma, q) in consultas) {
            try {
                val url = "https://$idioma.wikipedia.org/w/api.php?format=json&action=query&generator=search&gsrlimit=1" +
                    "&prop=extracts&exintro=1&explaintext=1&exchars=600&gsrsearch=" + URLEncoder.encode(q.trim(), "UTF-8")
                val datos = descargar(url) ?: continue
                val pgs = JSONObject(String(datos)).optJSONObject("query")?.optJSONObject("pages") ?: continue
                for (k in pgs.keys()) {
                    val pg = pgs.getJSONObject(k)
                    val t = pg.optString("title")
                    val ex = pg.optString("extract").trim()
                    val tn = Sistemas.norm(titulo)
                    val a = Sistemas.norm(t)
                    val parecido = a.contains(tn) || tn.contains(a) || titulo.lowercase().split(" ").filter { it.length > 2 }.take(2).let { ws -> ws.isNotEmpty() && ws.all { w -> t.lowercase().contains(w) } }
                    if (ex.length > 60 && parecido) return ex + "\n\n(Fuente: Wikipedia)"
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun descargar(url: String): ByteArray? = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10000; c.readTimeout = 15000
        c.setRequestProperty("User-Agent", "LakraLauncher/1.0")
        if (c.responseCode == 200) c.inputStream.use { it.readBytes() } else null
    } catch (_: Exception) {
        null
    }
}
