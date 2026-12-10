package com.sidro.consola

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Environment
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile

object Escaneo {

    private val saltar = setOf(
        "android", "dcim", "pictures", "movies", "music", "podcasts", "alarms", "ringtones",
        "notifications", "audiobooks", "whatsapp", "telegram", "bios", "saves", "states", "savestates",
        "screenshots", "cheats", "shaders", "system", "config", "cache", "covers", "thumbnails",
        "lost.dir", "recordings", "sounds", "miui", "tencent",
    )

    // ---------- Apps instaladas ----------

    fun apps(ctx: Context): List<Item> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val vistos = HashSet<String>()
        val salida = ArrayList<Item>()
        for (ri in pm.queryIntentActivities(intent, 0)) {
            val pkg = ri.activityInfo.packageName
            if (pkg == ctx.packageName || !vistos.add(pkg)) continue
            val ai = ri.activityInfo.applicationInfo
            val titulo = ri.loadLabel(pm).toString()
            val juego = ai.category == ApplicationInfo.CATEGORY_GAME || (ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            val tipo = when {
                Catalogo.esEmulador(pkg, titulo) -> Tipo.EMULADOR
                juego -> Tipo.JUEGO_APP
                else -> Tipo.APP
            }
            salida.add(Item("app:$pkg", titulo, tipo, pkg = pkg))
        }
        return salida.sortedBy { it.titulo.lowercase() }
    }

    // ---------- Comprimidos con juegos ----------

    class Pendiente(val archivo: File, val destino: File, val entradas: List<Archivos.Entrada>) {
        val bytes get() = entradas.sumOf { it.tam }.coerceAtLeast(1)
    }

    /** Comprimidos nuevos que hay que descomprimir: los que están en una carpeta de consola o dentro de «Juegos» y llevan un juego dentro */
    fun comprimidos(ctx: Context): List<Pendiente> {
        val salida = ArrayList<Pendiente>()
        val juegos = Carpetas.raiz().absolutePath
        for (raiz in raices(ctx)) buscarComprimidos(raiz, null, false, juegos, 0, salida)
        return salida
    }

    /** ¿Está ya ese archivo fuera del comprimido? Se mira en la carpeta y en sus subcarpetas (otros programas crean una por comprimido), con el mismo nombre (da igual la extensión) y el mismo tamaño */
    private fun yaDescomprimido(destino: File, en: Archivos.Entrada): Boolean {
        val nombre = en.nombre.replace('\\', '/').substringAfterLast('/').substringBeforeLast('.').lowercase()
        fun vale(f: File) = f.isFile && f.nameWithoutExtension.lowercase() == nombre && (en.tam <= 0 || f.length() == en.tam)
        fun hay(d: File) = d.listFiles()?.any { vale(it) } == true
        if (hay(destino)) return true
        return destino.listFiles()?.any { d -> d.isDirectory && (hay(d) || d.listFiles()?.any { s -> s.isDirectory && hay(s) } == true) } == true
    }

    private fun buscarComprimidos(dir: File, pista: Sistema?, enJuegos: Boolean, juegos: String, prof: Int, salida: MutableList<Pendiente>) {
        val hijos = try { dir.listFiles() } catch (_: Exception) { null } ?: return
        for (f in hijos) {
            val nombre = f.name
            if (nombre.startsWith(".")) continue
            if (f.isDirectory) {
                if (prof >= 7 || nombre.lowercase() in saltar) continue
                buscarComprimidos(f, Sistemas.porCarpeta(nombre) ?: pista, enJuegos || f.absolutePath == juegos, juegos, prof + 1, salida)
            } else if (Archivos.esArchivo(nombre)) {
                if (pista?.id == "arcade") continue                       // MAME y FBNeo leen el zip tal cual
                if (pista == null && !enJuegos) continue
                if (nombre.lowercase().endsWith(".zip") && pista != null && !pista.disco && !enJuegos) continue // los emuladores de cartuchos leen zip
                val entradas = try { Archivos.listar(f) } catch (_: Exception) { continue }
                if (!Archivos.contieneJuego(entradas)) continue
                val destino = if (pista == null) File(f.parentFile, nombre.substringBeforeLast('.').removeSuffix(".tar")) else f.parentFile!!
                // Solo lo nuevo: si los juegos de dentro ya están descomprimidos (mismo nombre y tamaño), se deja tal cual
                val dentro = entradas.filter { it.nombre.substringAfterLast('.', "").lowercase() in Archivos.extsJuego }
                val yaEsta = dentro.all { en -> yaDescomprimido(destino, en) }
                if (yaEsta) continue
                salida.add(Pendiente(f, destino, entradas))
            }
        }
    }

    // ---------- ROMs de emuladores ----------

    fun raices(ctx: Context): List<File> {
        val r = LinkedHashSet<File>()
        Environment.getExternalStorageDirectory()?.let { r.add(it) }
        ctx.getExternalFilesDirs(null).forEach { d ->
            val p = d?.absolutePath ?: return@forEach
            val i = p.indexOf("/Android/")
            if (i > 0) r.add(File(p.substring(0, i)))
        }
        return r.filter { it.isDirectory }
    }

    fun roms(ctx: Context): List<Item> {
        val salida = ArrayList<Item>()
        val vistos = HashSet<String>()
        for (raiz in raices(ctx)) recorrer(raiz, null, 0, salida, vistos)
        // Mismo juego repetido (copias en otras carpetas): se queda el archivo más grande
        val unicos = salida.groupBy { it.sistemaId + "|" + Sistemas.norm(it.titulo) }
            .map { (_, v) -> v.maxByOrNull { File(it.ruta ?: "").length() }!! }
        // "MarioKart" y "Mario Kart Wii": si un título es el principio de otro de la misma consola, es el mismo juego
        val resultado = ArrayList<Item>()
        for (it in unicos.sortedByDescending { Sistemas.norm(it.titulo).length }) {
            val n = Sistemas.norm(it.titulo)
            if (resultado.none { r -> r.sistemaId == it.sistemaId && Sistemas.norm(r.titulo).startsWith(n) }) resultado.add(it)
        }
        return resultado.sortedBy { it.titulo.lowercase() }
    }

    private fun recorrer(dir: File, pista: Sistema?, prof: Int, salida: MutableList<Item>, vistos: MutableSet<String>) {
        val hijos = try { dir.listFiles() } catch (_: Exception) { null } ?: return
        for (f in hijos) {
            val nombre = f.name
            if (nombre.startsWith(".")) continue
            if (f.isDirectory) {
                if (prof >= 7 || nombre.lowercase() in saltar) continue
                recorrer(f, Sistemas.porCarpeta(nombre) ?: pista, prof + 1, salida, vistos)
            } else {
                val ext = nombre.substringAfterLast('.', "").lowercase()
                if (ext.isEmpty() || nombre.lowercase().contains("bios")) continue
                val sis = sistemaDe(f, ext, pista) ?: continue
                // Mismo juego copiado en varias carpetas: solo uno
                if (!vistos.add(nombre.lowercase() + "|" + f.length())) continue
                salida.add(Item("rom:" + f.absolutePath, limpiarTitulo(nombre), Tipo.ROM, sistemaId = sis.id, ruta = f.absolutePath))
            }
        }
    }

    private fun sistemaDe(f: File, ext: String, pista: Sistema?): Sistema? {
        if (pista != null && ext in pista.exts) return pista
        Sistemas.porExtension[ext]?.let { return it }
        return when (ext) {
            "iso" -> detectarIso(f).also { android.util.Log.w("Consola", "iso ${f.name} -> $it") }?.let { Sistemas.porId[it] }
            "cue", "chd", "img", "m3u" -> pista?.takeIf { it.disco }
            "zip", "bin" -> pista?.takeIf { !it.disco }
            else -> null
        }
    }

    private fun entero(b: ByteArray, p: Int) =
        (b[p].toInt() and 255) or ((b[p + 1].toInt() and 255) shl 8) or ((b[p + 2].toInt() and 255) shl 16) or ((b[p + 3].toInt() and 255) shl 24)

    /** Mira dentro del .iso para saber de qué consola es (GameCube, Wii, PS2, PS1 o PSP) */
    private fun detectarIso(f: File): String? = try {
        RandomAccessFile(f, "r").use { r ->
            if (r.length() < 0x9000) return null
            val cab = ByteArray(0x20)
            r.readFully(cab)
            val wii = cab[0x18].toInt() and 255 == 0x5D && cab[0x19].toInt() and 255 == 0x1C && cab[0x1A].toInt() and 255 == 0x9E && cab[0x1B].toInt() and 255 == 0xA3
            val gc = cab[0x1C].toInt() and 255 == 0xC2 && cab[0x1D].toInt() and 255 == 0x33 && cab[0x1E].toInt() and 255 == 0x9F && cab[0x1F].toInt() and 255 == 0x3D
            if (wii) return "wii"
            if (gc) return "gc"
            // Formatos comprimidos de Dolphin (RVZ / WIA): la cabecera dice si es GameCube o Wii
            val rvz = (cab[0] == 'R'.code.toByte() && cab[1] == 'V'.code.toByte() && cab[2] == 'Z'.code.toByte()) ||
                (cab[0] == 'W'.code.toByte() && cab[1] == 'I'.code.toByte() && cab[2] == 'A'.code.toByte())
            if (rvz) {
                val t = ByteArray(4)
                r.seek(0x48)
                r.readFully(t)
                return if (t[3].toInt() == 1) "gc" else "wii"
            }
            // Xbox 360: el disco lleva "MICROSOFT*XBOX*MEDIA" en uno de estos sitios
            val marca = ByteArray(20)
            for (off in longArrayOf(0x10000L, 0x20A0000L, 0xFDA0000L, 0x18310000L)) {
                if (r.length() < off + 20) continue
                r.seek(off)
                r.readFully(marca)
                if (String(marca) == "MICROSOFT*XBOX*MEDIA") return "x360"
            }
            val pvd = ByteArray(2048)
            r.seek(0x8000)
            r.readFully(pvd)
            if (pvd[0].toInt() != 1 || String(pvd, 1, 5) != "CD001") return null
            val lba = entero(pvd, 156 + 2).toLong()
            val tam = entero(pvd, 156 + 10).coerceIn(0, 32768)
            val dir = ByteArray(tam)
            r.seek(lba * 2048)
            r.readFully(dir)
            var p = 0
            while (p < tam) {
                val len = dir[p].toInt() and 255
                if (len == 0) { p = (p / 2048 + 1) * 2048; continue }
                val n = String(dir, p + 33, dir[p + 32].toInt() and 255)
                if (n.startsWith("PSP_GAME") || n.startsWith("UMD_DATA")) return "psp"
                if (n.startsWith("SYSTEM.CNF")) {
                    val l = entero(dir, p + 2).toLong()
                    val t = ByteArray(minOf(entero(dir, p + 10), 1024))
                    r.seek(l * 2048)
                    r.readFully(t)
                    val s = String(t)
                    return if (s.contains("BOOT2")) "ps2" else if (s.contains("BOOT")) "ps1" else null
                }
                p += len
            }
            null
        }
    } catch (e: Exception) {
        android.util.Log.w("Consola", "iso " + f.name + ": " + e)
        null
    }

    fun limpiarTitulo(archivo: String): String {
        var t = archivo.substringBeforeLast('.')
        t = t.replace(Regex("\\s*[\\(\\[][^\\)\\]]*[\\)\\]]"), "")
        t = t.replace('_', ' ').trim()
        val m = Regex("^(.+), (The|A|An|El|La|Los|Las)( - .*)?$").find(t)
        if (m != null) t = m.groupValues[2] + " " + m.groupValues[1] + m.groupValues[3]
        return t.ifBlank { archivo }
    }

    // ---------- Caché de la lista de ROMs ----------

    private fun archivoCache(ctx: Context) = File(ctx.filesDir, "roms.json")

    fun guardar(ctx: Context, roms: List<Item>) {
        val a = JSONArray()
        for (r in roms) a.put(JSONObject().put("t", r.titulo).put("s", r.sistemaId).put("r", r.ruta))
        archivoCache(ctx).writeText(a.toString())
    }

    fun cargar(ctx: Context): List<Item> {
        val f = archivoCache(ctx)
        if (!f.exists()) return emptyList()
        return try {
            val a = JSONArray(f.readText())
            (0 until a.length()).map {
                val o = a.getJSONObject(it)
                val ruta = o.getString("r")
                Item("rom:$ruta", o.getString("t"), Tipo.ROM, sistemaId = o.getString("s"), ruta = ruta)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun puedeLeerTodo(ctx: Context): Boolean =
        if (android.os.Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else ctx.checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
}
