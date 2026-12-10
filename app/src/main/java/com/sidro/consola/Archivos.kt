package com.sidro.consola

import com.github.junrar.Archive
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import java.io.BufferedInputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.channels.SeekableByteChannel
import java.nio.file.StandardOpenOption
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.ZipFile

/** Lectura de archivos comprimidos: .zip, .7z, .rar, .tar, .tar.gz y .tgz */
object Archivos {
    class Entrada(val nombre: String, val tam: Long)

    fun esArchivo(nombre: String): Boolean {
        val n = nombre.lowercase()
        return n.endsWith(".zip") || n.endsWith(".7z") || n.endsWith(".rar") || n.endsWith(".tar") || n.endsWith(".tar.gz") || n.endsWith(".tgz")
    }

    /** Extensiones de juego que valen dentro de un comprimido */
    val extsJuego: Set<String> by lazy {
        Sistemas.todos.flatMap { it.exts }.toSet() +
            setOf("iso", "bin", "cue", "chd", "img", "ecm", "zso", "pbp", "cso", "m3u", "gdi", "cdi", "rvz", "wbfs", "nsp", "xci", "gcm", "ciso", "wia")
    }

    fun contieneJuego(l: List<Entrada>) = l.any { it.nombre.substringAfterLast('.', "").lowercase() in extsJuego }

    /** Lectura de disco en bloques grandes: la librería de 7z pide trozos diminutos y sin esto va muy lenta */
    private class CanalConCache(private val ch: FileChannel) : SeekableByteChannel {
        private var pos = 0L
        private val buf = ByteBuffer.allocate(8 shl 20)
        private var ini = -1L
        private var len = 0
        private val total = ch.size()
        override fun read(dst: ByteBuffer): Int {
            if (pos >= total) return -1
            if (ini < 0 || pos < ini || pos >= ini + len) {
                buf.clear(); ch.position(pos); len = ch.read(buf); ini = pos
                if (len <= 0) { len = 0; ini = -1; return -1 }
            }
            val off = (pos - ini).toInt()
            val n = minOf(dst.remaining(), len - off)
            dst.put(buf.array(), off, n)
            pos += n
            return n
        }
        override fun write(src: ByteBuffer): Int = throw UnsupportedOperationException()
        override fun position(): Long = pos
        override fun position(newPosition: Long): SeekableByteChannel { pos = newPosition; return this }
        override fun size(): Long = total
        override fun truncate(size: Long): SeekableByteChannel = throw UnsupportedOperationException()
        override fun isOpen(): Boolean = ch.isOpen
        override fun close() = ch.close()
    }

    private fun abrir7z(f: File): SevenZFile =
        SevenZFile.builder().setSeekableByteChannel(CanalConCache(FileChannel.open(f.toPath(), StandardOpenOption.READ))).get()

    private fun esRar(f: File) = f.name.lowercase().endsWith(".rar")
    private fun es7z(f: File) = f.name.lowercase().endsWith(".7z")
    private fun esZip(f: File) = f.name.lowercase().endsWith(".zip")
    private fun esTgz(f: File) = f.name.lowercase().let { it.endsWith(".tar.gz") || it.endsWith(".tgz") }

    fun listar(f: File): List<Entrada> = when {
        (es7z(f) || esRar(f)) && nativoListar(f) != null -> nativoListar(f)!!
        esZip(f) -> ZipFile(f).use { z -> z.entries().asSequence().filter { !it.isDirectory }.map { Entrada(it.name, maxOf(it.size, 0)) }.toList() }
        es7z(f) -> abrir7z(f).use { s -> s.entries.filter { !it.isDirectory }.map { Entrada(it.name, maxOf(it.size, 0)) } }
        esRar(f) -> abrirRar(f).use { a -> a.fileHeaders.filter { !it.isDirectory }.map { Entrada(it.fileName, it.fullUnpackSize) } }
        else -> {
            val l = ArrayList<Entrada>()
            abrirTar(f).use { t -> while (true) { val e = t.nextEntry ?: break; if (!e.isDirectory) l.add(Entrada(e.name, e.size)) } }
            l
        }
    }

    private var cacheLista: Pair<File, List<Entrada>?>? = null
    /** Lista con 7-Zip nativo; null si no se puede (se usa entonces el método de Java) */
    private fun nativoListar(f: File): List<Entrada>? {
        cacheLista?.let { if (it.first == f) return it.second }
        val r = try { Nativo.listar(f) } catch (_: Throwable) { null }
        cacheLista = f to r
        return r
    }

    private fun abrirRar(f: File): Archive = try { Archive(f) } catch (e: Exception) {
        throw RuntimeException(if (e.javaClass.simpleName.contains("V5")) "RAR de versión 5 no compatible; conviértelo a .zip o .7z" else "RAR dañado o protegido con contraseña")
    }

    private fun abrirTar(f: File): TarArchiveInputStream {
        val base: InputStream = BufferedInputStream(f.inputStream(), 1 shl 16)
        return TarArchiveInputStream(if (esTgz(f)) GZIPInputStream(base, 1 shl 16) else base)
    }

    private fun destinoSeguro(dir: File, nombre: String): File? {
        val f = File(dir, nombre.replace('\\', '/'))
        return if (f.canonicalPath.startsWith(dir.canonicalPath + File.separator)) f else null
    }

    private fun volcar(ins: InputStream, f: File, avance: (Long) -> Unit) {
        f.parentFile?.mkdirs()
        f.outputStream().buffered(1 shl 16).use { out -> copiar(ins, out, avance) }
    }

    private fun copiar(ins: InputStream, out: OutputStream, avance: (Long) -> Unit) {
        val buf = ByteArray(1 shl 16)
        while (true) { val n = ins.read(buf); if (n < 0) break; out.write(buf, 0, n); avance(n.toLong()) }
    }

    /** Descomprime en [dir]; [avance] recibe los bytes que se van escribiendo */
    fun extraer(f: File, dir: File, avance: (Long) -> Unit) {
        dir.mkdirs()
        if ((es7z(f) || esRar(f)) && nativoListar(f) != null) {
            Nativo.extraer(f, dir, avance) { destinoSeguro(dir, it) }
            return
        }
        when {
            esZip(f) -> ZipFile(f).use { z ->
                for (e in z.entries()) {
                    val d = destinoSeguro(dir, e.name) ?: continue
                    if (e.isDirectory) d.mkdirs() else z.getInputStream(e).use { volcar(it, d, avance) }
                }
            }
            es7z(f) -> abrir7z(f).use { s ->
                while (true) {
                    val e = s.nextEntry ?: break
                    val d = destinoSeguro(dir, e.name) ?: continue
                    if (e.isDirectory) { d.mkdirs(); continue }
                    d.parentFile?.mkdirs()
                    d.outputStream().buffered(1 shl 20).use { out ->
                        val buf = ByteArray(1 shl 20)
                        while (true) { val n = s.read(buf); if (n < 0) break; out.write(buf, 0, n); avance(n.toLong()) }
                    }
                }
            }
            esRar(f) -> abrirRar(f).use { a ->
                for (h in a.fileHeaders) {
                    if (h.isDirectory) continue
                    if (h.isEncrypted) throw RuntimeException("RAR protegido con contraseña")
                    val d = destinoSeguro(dir, h.fileName) ?: continue
                    d.parentFile?.mkdirs()
                    d.outputStream().buffered(1 shl 16).use { out ->
                        a.extractFile(h, object : OutputStream() {
                            override fun write(b: Int) { out.write(b); avance(1) }
                            override fun write(b: ByteArray, o: Int, l: Int) { out.write(b, o, l); avance(l.toLong()) }
                        })
                    }
                }
            }
            else -> abrirTar(f).use { t ->
                while (true) {
                    val e = t.nextEntry ?: break
                    val d = destinoSeguro(dir, e.name) ?: continue
                    if (e.isDirectory) d.mkdirs() else volcar(t, d, avance)
                }
            }
        }
    }
}
