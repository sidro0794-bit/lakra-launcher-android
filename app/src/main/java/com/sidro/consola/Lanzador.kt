package com.sidro.consola

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import java.io.File

class Emu(
    val pkg: String,
    val nombre: String,
    val sistemas: Set<String>,
    val modo: String,          // view | boot | dolphin | drastic | xenolith
    val clase: String? = null,
)

object Catalogo {

    /** Emulador recomendado para una consola: paquete (si está en Google Play) y su página oficial */
    class Sugerido(val nombre: String, val pkg: String?, val web: String)

    private fun play(nombre: String, pkg: String, web: String) = Sugerido(nombre, pkg, web)
    private fun buscar(consola: String) = Sugerido("un emulador de $consola", null, "https://www.google.com/search?q=emulador+$consola+android")
    private val sugeridos = mapOf(
        "ps2" to play("Play!", "com.virtualapplications.play", "https://purei.org"),
        "psp" to play("PPSSPP", "org.ppsspp.ppsspp", "https://www.ppsspp.org/download/"),
        "ps1" to Sugerido("DuckStation", null, "https://www.duckstation.org/"),
        "gc" to Sugerido("Dolphin", null, "https://dolphin-emu.org/download/"),
        "wii" to Sugerido("Dolphin", null, "https://dolphin-emu.org/download/"),
        "nds" to play("melonDS", "me.magnum.melonds", "https://melonds.kuribo64.net/"),
        "3ds" to Sugerido("Lime3DS", null, "https://github.com/Lime3DS/lime3ds-archive/releases"),
        "switch" to Sugerido("Eden", null, "https://eden-emu.dev/"),
        "x360" to Sugerido("Xenolith", null, "https://www.google.com/search?q=Xenolith+Xbox+360+emulator+android"),
        "dc" to play("Flycast", "com.flycast.emulator", "https://flycast.github.io/"),
        "nes" to play("NES.emu", "com.explusalpha.NesEmu", "https://play.google.com/store/apps/details?id=com.explusalpha.NesEmu"),
        "snes" to play("Snes9x EX+", "com.explusalpha.Snes9xPlus", "https://play.google.com/store/apps/details?id=com.explusalpha.Snes9xPlus"),
        "n64" to play("Mupen64Plus FZ", "org.mupen64plusae.v3.fzurita", "https://play.google.com/store/apps/details?id=org.mupen64plusae.v3.fzurita"),
        "gb" to play("GBC.emu", "com.explusalpha.GbcEmu", "https://play.google.com/store/apps/details?id=com.explusalpha.GbcEmu"),
        "gbc" to play("GBC.emu", "com.explusalpha.GbcEmu", "https://play.google.com/store/apps/details?id=com.explusalpha.GbcEmu"),
        "gba" to play("Pizza Boy GBA", "it.dbtecno.pizzaboygba", "https://play.google.com/store/apps/details?id=it.dbtecno.pizzaboygba"),
        "md" to play("MD.emu", "com.explusalpha.MdEmu", "https://play.google.com/store/apps/details?id=com.explusalpha.MdEmu"),
        "sms" to play("MD.emu", "com.explusalpha.MdEmu", "https://play.google.com/store/apps/details?id=com.explusalpha.MdEmu"),
        "gg" to play("MD.emu", "com.explusalpha.MdEmu", "https://play.google.com/store/apps/details?id=com.explusalpha.MdEmu"),
        "scd" to play("MD.emu", "com.explusalpha.MdEmu", "https://play.google.com/store/apps/details?id=com.explusalpha.MdEmu"),
        "saturn" to play("Yaba Sanshiro 2", "com.devmiyax.yabasanshioro2", "https://play.google.com/store/apps/details?id=com.devmiyax.yabasanshioro2"),
        "pce" to play("PCE.emu", "com.explusalpha.PceEmu", "https://play.google.com/store/apps/details?id=com.explusalpha.PceEmu"),
        "a2600" to play("2600.emu", "com.explusalpha.A2600Emu", "https://play.google.com/store/apps/details?id=com.explusalpha.A2600Emu"),
        "arcade" to play("MAME4droid", "com.seleuco.mame4droid", "https://play.google.com/store/apps/details?id=com.seleuco.mame4droid"),
    )

    fun sugerido(sistema: String): Sugerido = sugeridos[sistema] ?: buscar(Sistemas.porId[sistema]?.nombre ?: sistema)

    /** Abre la página del emulador: Google Play si está allí y, si no, su web oficial */
    fun abrirPagina(ctx: Context, s: Sugerido) {
        val intents = listOfNotNull(
            s.pkg?.let { Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$it")) },
            Intent(Intent.ACTION_VIEW, Uri.parse(s.web)),
        )
        for (i in intents) { try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); break } catch (_: Exception) {} }
    }

    val emus: List<Emu> = listOf(
        Emu("org.ppsspp.ppsspp", "PPSSPP", setOf("psp"), "view", "org.ppsspp.ppsspp.PpssppActivity"),
        Emu("org.ppsspp.ppssppgold", "PPSSPP Gold", setOf("psp"), "view", "org.ppsspp.ppsspp.PpssppActivity"),
        Emu("com.github.stenzek.duckstation", "DuckStation", setOf("ps1"), "boot", "com.github.stenzek.duckstation.EmulationActivity"),
        Emu("xyz.aethersx2.android", "NetherSX2 / AetherSX2", setOf("ps2"), "boot", "xyz.aethersx2.android.EmulationActivity"),
        Emu("com.virtualapplications.play", "Play!", setOf("ps2"), "view"),
        Emu("org.dolphinemu.dolphinemu", "Dolphin", setOf("gc", "wii"), "dolphin", "org.dolphinemu.dolphinemu.ui.main.MainActivity"),
        Emu("org.dolphinemu.mmjr", "Dolphin MMJR", setOf("gc", "wii"), "dolphin", "org.dolphinemu.dolphinemu.ui.main.MainActivity"),
        Emu("com.dsemu.drastic", "DraStic", setOf("nds"), "drastic", "com.dsemu.drastic.DraSticActivity"),
        Emu("me.magnum.melonds", "melonDS", setOf("nds"), "view"),
        Emu("com.hydra.noods", "NooDS", setOf("nds"), "view"),
        Emu("org.citra.citra_emu", "Citra", setOf("3ds"), "view", "org.citra.citra_emu.activities.EmulationActivity"),
        Emu("io.github.lime3ds.android", "Lime3DS", setOf("3ds"), "view", "io.github.lime3ds.android.activities.EmulationActivity"),
        Emu("org.citra.emu", "Citra MMJR", setOf("3ds"), "view"),
        Emu("dev.eden.eden_emulator", "Eden", setOf("switch"), "view"),
        Emu("org.yuzu.yuzu_emu", "Yuzu", setOf("switch"), "view", "org.yuzu.yuzu_emu.activities.EmulationActivity"),
        Emu("org.sudachi.sudachi_emu", "Sudachi", setOf("switch"), "view"),
        Emu("skyline.emu", "Skyline", setOf("switch"), "view"),
        Emu("com.flycast.emulator", "Flycast", setOf("dc"), "view"),
        Emu("io.recompiled.redream", "Redream", setOf("dc"), "view"),
        Emu("org.mupen64plusae.v3.fzurita", "Mupen64Plus FZ", setOf("n64"), "view"),
        Emu("paulscode.android.mupen64plusae", "Mupen64Plus AE", setOf("n64"), "view"),
        Emu("com.johnemulators.johngba", "John GBA", setOf("gba"), "view"),
        Emu("it.dbtecno.pizzaboygbapro", "Pizza Boy GBA", setOf("gba"), "view"),
        Emu("com.explusalpha.Snes9xPlus", "Snes9x EX+", setOf("snes"), "view"),
        Emu("com.explusalpha.NesEmu", "NES.emu", setOf("nes"), "view"),
        Emu("com.explusalpha.MdEmu", "MD.emu", setOf("md", "sms", "gg", "scd"), "view"),
        Emu("com.explusalpha.GbcEmu", "GBC.emu", setOf("gb", "gbc"), "view"),
        Emu("it.dbtecno.pizzaboygba", "Pizza Boy GBA", setOf("gba"), "view"),
        Emu("com.devmiyax.yabasanshioro2", "Yaba Sanshiro 2", setOf("saturn"), "view"),
        Emu("com.explusalpha.PceEmu", "PCE.emu", setOf("pce"), "view"),
        Emu("com.explusalpha.A2600Emu", "2600.emu", setOf("a2600"), "view"),
        Emu("com.seleuco.mame4droid", "MAME4droid", setOf("arcade"), "view"),
        Emu("dev.dfd.xenolith", "Xenolith", setOf("x360"), "xenolith", "xendroid.compose.EmulatorHostActivity"),
    )

    private val paquetes = emus.map { it.pkg }.toSet() + setOf(
        "com.epsxe.ePSXe", "com.emulator.fpse", "com.fastemulator.gba", "com.fastemulator.gbc",
        "com.explusalpha.GbaEmu", "com.explusalpha.GbcEmu", "com.explusalpha.PceEmu", "com.drastic.nds",
        "com.ludashi.dualspace.emulator", "org.dolphinemu.dolphinemu.mmjr", "com.winlator", "com.mmjr.dolphin",
        "com.dsemu.drastic.pro", "info.cemu.cemu", "com.yuzu.yuzu_emu", "com.vita3k.emulator",
        "org.scummvm.scummvm", "com.github.stenzek.duckstation.pro", "com.dosbox.turbo", "net.dosbox.dosbox",
    )

    fun esEmulador(pkg: String, titulo: String): Boolean =
        pkg in paquetes || titulo.lowercase().let { it.contains("emulator") }

    fun instalado(ctx: Context, pkg: String): Boolean = try {
        ctx.packageManager.getPackageInfo(pkg, 0); true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    fun paraSistema(ctx: Context, sistema: String): List<Emu> =
        emus.filter { sistema in it.sistemas && instalado(ctx, it.pkg) }
}

object Lanzador {
    /** Verdadero mientras hay un juego/emulador abierto desde el launcher */
    @Volatile var enJuego = false

    fun lanzar(ctx: Context, item: Item, emu: Emu? = null) {
        when (item.tipo) {
            Tipo.ROM -> lanzarRom(ctx, item, emu)
            Tipo.ACCION -> {}
            else -> abrirApp(ctx, item.pkg ?: return)
        }
    }

    fun abrirApp(ctx: Context, pkg: String): Boolean {
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg)
        if (i == null) {
            Toast.makeText(ctx, "No se puede abrir esa app", Toast.LENGTH_SHORT).show()
            return false
        }
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }

    private fun lanzarRom(ctx: Context, item: Item, elegido: Emu?) {
        val ruta = item.ruta ?: return
        val sis = item.sistema ?: return
        if (!File(ruta).exists()) {
            Toast.makeText(ctx, "El archivo ya no está: " + File(ruta).name, Toast.LENGTH_LONG).show()
            return
        }
        val emu = elegido ?: Catalogo.paraSistema(ctx, sis.id).firstOrNull()
        if (emu == null) {
            val sug = Catalogo.sugerido(sis.id)
            android.app.AlertDialog.Builder(ctx, R.style.DialogoLakra)
                .setTitle("Te falta un emulador de ${sis.nombre}")
                .setMessage("Para jugar a «${item.titulo}» necesitas un emulador de ${sis.nombre}. Te recomiendo ${sug.nombre}.\n\n¿Quieres ir a su página de descarga?")
                .setPositiveButton("Instalar ${sug.nombre}") { _, _ -> Catalogo.abrirPagina(ctx, sug) }
                .setNegativeButton("Ahora no", null)
                .show()
            return
        }
        val intentos = listOfNotNull(
            crear(ctx, emu, ruta, sis, item.titulo),
            Intent(Intent.ACTION_VIEW).setPackage(emu.pkg).setDataAndType(Uri.fromFile(File(ruta)), "*/*"),
        )
        for (i in intentos) {
            try {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                ctx.startActivity(i)
                return
            } catch (_: Exception) {
            }
        }
        // Último recurso: abrir el emulador a secas
        if (abrirApp(ctx, emu.pkg)) {
            Toast.makeText(ctx, "${emu.nombre} no acepta abrir el juego directo; elígelo dentro", Toast.LENGTH_LONG).show()
        }
    }

    private fun crear(ctx: Context, emu: Emu, ruta: String, sis: Sistema, titulo: String): Intent? {
        // Los emuladores sin permiso de archivos solo pueden leer el juego si se lo prestamos con un enlace content://
        val uri = JuegoProvider.uriDe(File(ruta))
        val i = when (emu.modo) {
            "boot" -> Intent().setComponent(ComponentName(emu.pkg, emu.clase!!)).setData(uri).putExtra("bootPath", uri.toString())
            "dolphin" -> Intent(Intent.ACTION_VIEW).setComponent(ComponentName(emu.pkg, emu.clase!!)).setData(uri).putExtra("AutoStartFile", uri.toString())
            "xenolith" -> Intent("xendroid.intent.action.xendroid").setComponent(ComponentName(emu.pkg, emu.clase!!))
                .putExtra("game_uri", Uri.fromFile(File(ruta)).toString()).putExtra("game_name", titulo)
            "drastic" -> Intent().setComponent(ComponentName(emu.pkg, emu.clase!!)).putExtra("GAMEPATH", ruta)
            else -> {
                val v = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "*/*")
                if (emu.clase != null) v.setClassName(emu.pkg, emu.clase) else v.setPackage(emu.pkg)
                v
            }
        }
        i.clipData = android.content.ClipData.newRawUri("juego", uri)
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        return i
    }
}

