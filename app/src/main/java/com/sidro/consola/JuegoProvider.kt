package com.sidro.consola

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File

/**
 * Presta un archivo de juego a un emulador (que no tiene permiso de archivos) con un enlace content://.
 * Contesta a cualquier columna que pida el emulador para que no se quede sin datos.
 */
class JuegoProvider : ContentProvider() {

    companion object {
        const val AUTORIDAD = "com.sidro.consola.juego"
        fun uriDe(f: File): Uri = Uri.Builder().scheme("content").authority(AUTORIDAD).path(f.absolutePath).build()
    }

    private fun archivo(uri: Uri): File? {
        val f = File(uri.path ?: return null)
        return if (f.isFile) f else null
    }

    override fun onCreate() = true

    override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, orden: String?): Cursor? {
        val f = archivo(uri) ?: return null
        val cols = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE, "mime_type", "document_id", "last_modified", "flags")
        val fila = cols.map { c ->
            when (c) {
                OpenableColumns.DISPLAY_NAME -> f.name
                OpenableColumns.SIZE -> f.length()
                "mime_type" -> "application/octet-stream"
                "document_id" -> f.absolutePath
                "last_modified" -> f.lastModified()
                "flags" -> 0
                "_data" -> f.absolutePath
                else -> null
            }
        }.toTypedArray<Any?>()
        return MatrixCursor(cols, 1).apply { addRow(fila) }
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val f = archivo(uri) ?: return null
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri) = "application/octet-stream"
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0
}
