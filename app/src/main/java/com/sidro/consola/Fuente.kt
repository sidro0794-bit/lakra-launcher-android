package com.sidro.consola

import android.content.Context
import android.graphics.Typeface

/** Tipografía del launcher (Chakra Petch) para los textos creados por código */
object Fuente {
    private var base: Typeface = Typeface.DEFAULT
    val normal: Typeface get() = Typeface.create(base, 400, false)
    val media: Typeface get() = Typeface.create(base, 500, false)
    val negrita: Typeface get() = Typeface.create(base, 700, false)

    fun iniciar(ctx: Context) {
        try { base = ctx.resources.getFont(R.font.chakrapetch) } catch (_: Exception) {}
    }
}
