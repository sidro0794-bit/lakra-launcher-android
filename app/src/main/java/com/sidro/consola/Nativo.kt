package com.sidro.consola

import net.sf.sevenzipjbinding.ExtractAskMode
import net.sf.sevenzipjbinding.ExtractOperationResult
import net.sf.sevenzipjbinding.IArchiveExtractCallback
import net.sf.sevenzipjbinding.IInArchive
import net.sf.sevenzipjbinding.ISequentialOutStream
import net.sf.sevenzipjbinding.PropID
import net.sf.sevenzipjbinding.SevenZip
import net.sf.sevenzipjbinding.impl.RandomAccessFileInStream
import java.io.File
import java.io.OutputStream
import java.io.RandomAccessFile

/** 7-Zip nativo (7z, rar, rar5…): unas 10 veces más rápido que descomprimir en Java */
object Nativo {
    private fun abrir(raf: RandomAccessFile): IInArchive = SevenZip.openInArchive(null, RandomAccessFileInStream(raf))

    private fun archivos(a: IInArchive) = (0 until a.numberOfItems).filter { a.getProperty(it, PropID.IS_FOLDER) != true }

    /** Lanza excepción si no se puede abrir (para que se use el método de Java) */
    fun listar(f: File): List<Archivos.Entrada> = RandomAccessFile(f, "r").use { raf ->
        val a = abrir(raf)
        try {
            archivos(a).map { Archivos.Entrada(a.getProperty(it, PropID.PATH) as? String ?: "", (a.getProperty(it, PropID.SIZE) as? Number)?.toLong() ?: 0L) }
        } finally { a.close() }
    }

    fun extraer(f: File, dir: File, avance: (Long) -> Unit, destino: (String) -> File?) {
        RandomAccessFile(f, "r").use { raf ->
            val a = abrir(raf)
            try {
                var error: String? = null
                a.extract(archivos(a).toIntArray(), false, object : IArchiveExtractCallback {
                    private var out: OutputStream? = null
                    override fun getStream(index: Int, modo: ExtractAskMode?): ISequentialOutStream? {
                        if (modo != ExtractAskMode.EXTRACT) return null
                        val d = destino(a.getProperty(index, PropID.PATH) as? String ?: return null) ?: return null
                        d.parentFile?.mkdirs()
                        val o = d.outputStream().buffered(1 shl 20)
                        out = o
                        return ISequentialOutStream { data -> o.write(data); avance(data.size.toLong()); data.size }
                    }
                    override fun prepareOperation(modo: ExtractAskMode?) {}
                    override fun setOperationResult(r: ExtractOperationResult?) {
                        try { out?.close() } catch (_: Exception) {}
                        out = null
                        if (r != null && r != ExtractOperationResult.OK && error == null) error = r.name
                    }
                    override fun setTotal(total: Long) {}
                    override fun setCompleted(c: Long) {}
                })
                error?.let { throw RuntimeException(if (it.contains("WRONG_PASSWORD") || it.contains("DATA_ERROR")) "Archivo dañado o con contraseña ($it)" else "Error al descomprimir ($it)") }
            } finally { a.close() }
        }
    }
}
