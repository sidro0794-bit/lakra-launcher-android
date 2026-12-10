package com.sidro.consola

import android.os.Environment
import java.io.File
import java.util.zip.ZipInputStream

/** Carpeta "Juegos" con una subcarpeta por consola; descomprime los zip que se dejen dentro */
object Carpetas {
    /** Carpeta elegida por el usuario; si no hay, la que crea la app en el primer arranque */
    var elegida: File? = null

    fun porDefecto() = File(Environment.getExternalStorageDirectory(), "Juegos")

    fun raiz(): File = elegida ?: porDefecto()

    /** Convierte la carpeta que devuelve el selector de Android en una ruta normal */
    fun deUri(uri: android.net.Uri): File? {
        val id = try { android.provider.DocumentsContract.getTreeDocumentId(uri) } catch (_: Exception) { return null }
        val vol = id.substringBefore(':')
        val resto = id.substringAfter(':', "")
        val base = if (vol == "primary") Environment.getExternalStorageDirectory() else File("/storage/$vol")
        return if (resto.isEmpty()) base else File(base, resto)
    }

    fun hayArchivos(): Boolean = raiz().listFiles()?.any { d ->
        if (d.isDirectory) d.listFiles()?.any { it.isFile && Archivos.esArchivo(it.name) } == true else Archivos.esArchivo(d.name)
    } == true

    /** Crea «Juegos» y una subcarpeta por consola. Devuelve true si la carpeta Juegos no existía */
    fun preparar(): Boolean {
        val r = raiz()
        val creada = !r.isDirectory
        if (creada) r.mkdirs()
        // Una subcarpeta por consola solo en la carpeta por defecto; si el usuario eligió la suya, se respeta como está
        if (elegida == null) for (s in Sistemas.todos) File(r, s.nombre).let { if (!it.isDirectory) it.mkdirs() }
        return creada && elegida == null
    }
}
