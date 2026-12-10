package com.sidro.consola

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import java.util.concurrent.Executors

class Portada(val bmp: Bitmap?, val esIcono: Boolean)

object Portadas {
    private val principal = Handler(Looper.getMainLooper())
    private val hilos = Executors.newFixedThreadPool(3)
    private val memoria = object : LruCache<String, Portada>(48 * 1024 * 1024) {
        override fun sizeOf(k: String, v: Portada) = (v.bmp?.byteCount ?: 1)
    }
    private val indices = HashMap<String, Map<String, List<String>>>()
    private const val AGENTE = "MiConsola/1.0"

    fun cargar(ctx: Context, item: Item, alTerminar: (Portada) -> Unit) {
        memoria.get(item.id)?.let { alTerminar(it); return }
        val app = ctx.applicationContext
        hilos.execute {
            val p = try { obtener(app, item) } catch (_: Throwable) { Portada(null, false) }
            if (p.bmp != null) memoria.put(item.id, p)
            principal.post { alTerminar(p) }
        }
    }

    fun borrarDescargadas(ctx: Context) {
        File(ctx.filesDir, "portadas").deleteRecursively()
        memoria.evictAll()
    }

    // ---------- obtención ----------

    private fun carpeta(ctx: Context) = File(ctx.filesDir, "portadas").apply { mkdirs() }
    private fun claveItem(item: Item) = Integer.toHexString(item.id.hashCode())

    private fun obtener(ctx: Context, item: Item): Portada {
        val propia = File(carpeta(ctx), "c_${claveItem(item)}.png")
        if (propia.exists()) decodificar(propia)?.let { return Portada(it, false) }
        return obtenerAuto(ctx, item)
    }

    /** Buscar de nuevo en internet (ignora lo que había guardado) */
    fun buscarDeNuevo(ctx: Context, item: Item, alTerminar: (Portada) -> Unit) {
        val app = ctx.applicationContext
        hilos.execute {
            val clave = Integer.toHexString((item.sistemaId + item.ruta).hashCode())
            File(carpeta(app), "$clave.png").delete()
            File(carpeta(app), "$clave.no").delete()
            File(carpeta(app), "w_$clave.png").delete()
            memoria.remove(item.id)
            val p = try { obtener(app, item) } catch (_: Throwable) { Portada(null, false) }
            if (p.bmp != null) memoria.put(item.id, p)
            principal.post { alTerminar(p) }
        }
    }

    /** Poner una imagen del usuario (cualquier formato que lea Android: jpg, png, webp, gif, bmp, heic, avif…) */
    fun ponerPropia(ctx: Context, item: Item, uri: android.net.Uri, alTerminar: (Boolean) -> Unit) {
        val app = ctx.applicationContext
        hilos.execute {
            var ok = false
            try {
                val src = android.graphics.ImageDecoder.createSource(app.contentResolver, uri)
                val bmp = android.graphics.ImageDecoder.decodeBitmap(src) { dec, info, _ ->
                    val m = maxOf(info.size.width, info.size.height)
                    if (m > 900) { val k = 900f / m; dec.setTargetSize((info.size.width * k).toInt(), (info.size.height * k).toInt()) }
                    dec.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                }
                File(carpeta(app), "c_${claveItem(item)}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                memoria.remove(item.id)
                ok = true
            } catch (_: Throwable) {
            }
            principal.post { alTerminar(ok) }
        }
    }

    private fun obtenerAuto(ctx: Context, item: Item): Portada = when (item.tipo) {
        Tipo.ROM -> Portada(portadaRom(ctx, item), false)
        Tipo.ACCION -> Portada(null, false)
        else -> Portada(iconoApp(ctx, item.pkg ?: ""), true)
    }

    private fun iconoApp(ctx: Context, pkg: String): Bitmap? {
        val d: Drawable = ctx.packageManager.getApplicationIcon(pkg)
        val tam = 384
        val b = Bitmap.createBitmap(tam, tam, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        d.setBounds(0, 0, tam, tam)
        d.draw(c)
        return b
    }

    private fun portadaRom(ctx: Context, item: Item): Bitmap? {
        val carpeta = carpeta(ctx)
        val clave = Integer.toHexString((item.sistemaId + item.ruta).hashCode())
        val png = File(carpeta, "$clave.png")
        val falta = File(carpeta, "$clave.no")
        if (png.exists()) return decodificar(png)
        if (falta.exists() && System.currentTimeMillis() - falta.lastModified() < 7L * 24 * 3600 * 1000) return null
        val sis = item.sistema ?: return null
        val repo = sis.repo ?: return null
        val nombre = buscarNombre(ctx, sis, repo, File(item.ruta ?: "").name)
        if (nombre != null) {
            val url = "https://raw.githubusercontent.com/libretro-thumbnails/$repo/master/Named_Boxarts/" + codificar(nombre)
            val datos = descargar(url)
            if (datos != null && datos.size > 500) {
                png.writeBytes(datos)
                return decodificar(png)
            }
        }
        // Plan B: la imagen principal del artículo del juego en Wikipedia (suele ser la carátula)
        val datos = portadaWikipedia(item.titulo, sis.nombre)
        if (datos != null) {
            png.writeBytes(datos)
            return decodificar(png)
        }
        falta.writeText("x")
        return null
    }

    private fun portadaWikipedia(titulo: String, consola: String): ByteArray? {
        val api = "https://en.wikipedia.org/w/api.php?format=json&"
        for (consulta in listOf("$titulo $consola video game", "$titulo video game")) {
            try {
                val j = descargar(api + "action=query&list=search&srlimit=3&srsearch=" + codificar(consulta))?.let { JSONObject(String(it)) } ?: continue
                val res = j.optJSONObject("query")?.optJSONArray("search") ?: continue
                for (i in 0 until res.length()) {
                    val pagina = res.getJSONObject(i).optString("title")
                    val im = descargar(api + "action=query&prop=images&imlimit=40&titles=" + codificar(pagina))?.let { JSONObject(String(it)) } ?: continue
                    val pgs = im.optJSONObject("query")?.optJSONObject("pages") ?: continue
                    var archivo: String? = null
                    for (k in pgs.keys()) {
                        val arr = pgs.getJSONObject(k).optJSONArray("images") ?: continue
                        for (n in 0 until arr.length()) {
                            val t = arr.getJSONObject(n).optString("title")
                            val l = t.lowercase()
                            if ((l.contains("cover") || l.contains("boxart") || l.contains("box art") || l.contains("box-art")) && !l.endsWith(".svg")) { archivo = t; break }
                        }
                    }
                    if (archivo == null) continue
                    val info = descargar(api + "action=query&prop=imageinfo&iiprop=url&iiurlwidth=600&titles=" + codificar(archivo))?.let { JSONObject(String(it)) } ?: continue
                    val p2 = info.optJSONObject("query")?.optJSONObject("pages") ?: continue
                    for (k in p2.keys()) {
                        val ii = p2.getJSONObject(k).optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                        val u = ii.optString("thumburl").ifEmpty { ii.optString("url") }
                        val datos = if (u.isNotEmpty()) descargar(u) else null
                        if (datos != null && datos.size > 1000) return datos
                    }
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun codificar(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    private fun decodificar(f: File): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        var m = 1
        while (maxOf(o.outWidth, o.outHeight) / m > 700) m *= 2
        return BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = m })
    }

    // ---------- búsqueda por nombre en el catálogo de libretro ----------

    private fun normalizar(s: String): String {
        var t = s.replace(Regex("\\s*[\\(\\[][^\\)\\]]*[\\)\\]]"), "").replace('_', ' ').trim()
        val m = Regex("^(.+?), (The|A|An)( - .*)?$", RegexOption.IGNORE_CASE).find(t)
        if (m != null) t = m.groupValues[2] + " " + m.groupValues[1] + m.groupValues[3]
        t = Normalizer.normalize(t, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        return t.lowercase().filter { it.isLetterOrDigit() }
    }

    private fun puntuar(n: String): Int {
        var p = when {
            n.contains("(Spain") -> 0
            n.contains("(Europe") -> 1
            n.contains("(USA, Europe") -> 1
            n.contains("(World") -> 2
            n.contains("(USA") -> 3
            else -> 5
        }
        if (Regex("\\((Beta|Proto|Demo|Sample|Unl|Pirate)").containsMatchIn(n)) p += 10
        return p
    }

    private fun buscarNombre(ctx: Context, sis: Sistema, repo: String, archivo: String): String? {
        val indice = indice(ctx, sis, repo) ?: return null
        val sinExt = archivo.substringBeforeLast('.')
        val exacto = "$sinExt.png"
        indice[normalizar(sinExt)]?.let { lista ->
            if (exacto in lista) return exacto
            return lista.minByOrNull { puntuar(it) }
        }
        return null
    }

    private fun indice(ctx: Context, sis: Sistema, repo: String): Map<String, List<String>>? = synchronized(sis) {
        indices[sis.id]?.let { return it }
        val dir = File(ctx.filesDir, "catalogo").apply { mkdirs() }
        val f = File(dir, sis.id + ".txt")
        var nombres: List<String>? = null
        val vieja = !f.exists() || System.currentTimeMillis() - f.lastModified() > 30L * 24 * 3600 * 1000
        if (vieja) nombres = listadoGithub(repo)?.also { f.writeText(it.joinToString("\n")) }
        if (nombres == null && f.exists()) nombres = f.readLines()
        if (nombres == null) return null
        val mapa = HashMap<String, MutableList<String>>()
        for (n in nombres) mapa.getOrPut(normalizar(n.removeSuffix(".png"))) { ArrayList() }.add(n)
        indices[sis.id] = mapa
        return mapa
    }

    private fun listadoGithub(repo: String): List<String>? {
        val base = "https://api.github.com/repos/libretro-thumbnails/$repo/git/trees/"
        val raiz = descargar(base + "master")?.let { JSONObject(String(it)) } ?: return null
        val arr = raiz.getJSONArray("tree")
        var sha: String? = null
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.getString("path") == "Named_Boxarts") sha = o.getString("sha")
        }
        sha ?: return null
        val cajas = descargar(base + sha)?.let { JSONObject(String(it)) } ?: return null
        val t = cajas.getJSONArray("tree")
        return (0 until t.length()).map { t.getJSONObject(it).getString("path") }.filter { it.endsWith(".png") }
    }

    private fun descargar(url: String): ByteArray? = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10000
        c.readTimeout = 20000
        c.setRequestProperty("User-Agent", AGENTE)
        c.setRequestProperty("Accept", "application/vnd.github+json, */*")
        if (c.responseCode == 200) c.inputStream.use { it.readBytes() } else null
    } catch (_: Exception) {
        null
    }
}
