package com.sidro.consola

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable

class Tema(val nombre: String, val fondo: Int, val velo: Int, val acento: Int, val boton: Int = acento)

/** Estilo visual elegido por el usuario (se guarda en las preferencias) */
object Estilo {
    val temas = listOf(
        Tema("Ciber (cian)", 0xFF081821.toInt(), 0xFF050F16.toInt(), 0xFF5FE6E3.toInt(), 0xFF35E58B.toInt()),
        Tema("Lakra (verde)", 0xFF0A171D.toInt(), 0xFF05100C.toInt(), 0xFF6EE79A.toInt()),
        Tema("Noche (azul)", 0xFF0B0E1A.toInt(), 0xFF070A14.toInt(), 0xFF8FA3FF.toInt()),
        Tema("Fuego (rojo)", 0xFF1A0B0E.toInt(), 0xFF140709.toInt(), 0xFFFF7A6B.toInt()),
        Tema("Violeta", 0xFF140B1A.toInt(), 0xFF0E0714.toInt(), 0xFFC792FF.toInt()),
        Tema("Océano (turquesa)", 0xFF08181A.toInt(), 0xFF041012.toInt(), 0xFF5CE1E6.toInt()),
        Tema("Oro (ámbar)", 0xFF1A140B.toInt(), 0xFF140E07.toInt(), 0xFFFFC857.toInt()),
        Tema("Negro puro", 0xFF000000.toInt(), 0xFF000000.toInt(), 0xFFFFFFFF.toInt()),
    )
    val tamanos = listOf("Pequeñas", "Normales", "Grandes")
    val esquinas = listOf("Rectas", "Redondeadas", "Muy redondeadas")
    val marcos = listOf("Sin marco", "Fino", "Color de acento", "Estuche (doble)", "Neón brillante", "Color de la consola")
    val brillos = listOf("Suave", "Normal", "Intenso")

    var tema = 0
    var tam = 1
    var esquina = 1
    var brillo = 1
    var marco = 3
    var difuminado = true
    var acentoPropio = 0 // 0 = usar el del tema

    fun cargar(ctx: Context) {
        val sp = ctx.getSharedPreferences("estilo", Context.MODE_PRIVATE)
        tema = sp.getInt("tema", 0).coerceIn(0, temas.size - 1)
        tam = sp.getInt("tam", 1)
        esquina = sp.getInt("esquina", 1)
        brillo = sp.getInt("brillo", 1)
        marco = sp.getInt("marco", 3).coerceIn(0, marcos.size - 1)
        difuminado = sp.getBoolean("difuminado", true)
        acentoPropio = sp.getInt("acento", 0)
    }

    fun guardar(ctx: Context) {
        ctx.getSharedPreferences("estilo", Context.MODE_PRIVATE).edit()
            .putInt("tema", tema).putInt("tam", tam).putInt("esquina", esquina)
            .putInt("brillo", brillo).putInt("marco", marco).putBoolean("difuminado", difuminado).putInt("acento", acentoPropio).apply()
    }

    fun restablecer(ctx: Context) {
        tema = 0; tam = 1; esquina = 1; brillo = 1; marco = 3; difuminado = true; acentoPropio = 0
        guardar(ctx)
    }

    val actual get() = temas[tema]
    val acento get() = if (acentoPropio != 0) acentoPropio else actual.acento
    val botonJugar get() = if (acentoPropio != 0) acentoPropio else actual.boton
    val ambar = 0xFFE0A93C.toInt()
    val escala get() = when (tam) { 0 -> 0.85f; 2 -> 1.2f; else -> 1f }
    val radioDp get() = when (esquina) { 0 -> 4f; 2 -> 22f; else -> 12f }
    val alfaFondo get() = when (brillo) { 0 -> 0.6f; 2 -> 1f; else -> 0.95f }

    /** Marco que se dibuja encima de la portada. [sel] = tarjeta seleccionada */
    fun marcoDe(d: Float, color: Int?, sel: Boolean): Drawable? {
        val r = radioDp * d
        fun trazo(ancho: Float, c: Int) = GradientDrawable().apply { setStroke((ancho * d).toInt().coerceAtLeast(1), c); cornerRadius = r; setColor(Color.TRANSPARENT) }
        val b = (4 * d).toInt()
        if (sel) {
            val capa = LayerDrawable(arrayOf(trazo(4f, 0xFF071A24.toInt()), trazo(2.5f, acento), trazo(1.3f, 0xCCFFFFFF.toInt())))
            capa.setLayerInset(2, b, b, b, b)
            return capa
        }
        val propio = color ?: acento
        return when (marco) {
            0 -> null
            1 -> trazo(1.5f, 0x55FFFFFF)
            2 -> trazo(2.5f, (acento and 0xFFFFFF) or (0xB0 shl 24))
            3 -> LayerDrawable(arrayOf(trazo(4f, 0xFF081C27.toInt()), trazo(1.5f, (acento and 0xFFFFFF) or (0x99 shl 24)), trazo(1.2f, (acento and 0xFFFFFF) or (0xD0 shl 24)))).apply {
                setLayerInset(2, b, b, b, b)
            }
            4 -> trazo(2f, acento)
            else -> trazo(3f, propio)
        }
    }
}
