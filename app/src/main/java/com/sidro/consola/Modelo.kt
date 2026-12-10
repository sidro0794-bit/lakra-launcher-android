package com.sidro.consola

import android.content.Context
import android.content.SharedPreferences

enum class Tipo { JUEGO_APP, ROM, EMULADOR, APP, ACCION }

data class Item(
    val id: String,
    val titulo: String,
    val tipo: Tipo,
    val sistemaId: String? = null,
    val pkg: String? = null,
    val ruta: String? = null,
) {
    val sistema: Sistema? get() = sistemaId?.let { Sistemas.porId[it] }
}

class Estante(val titulo: String, val items: List<Item>)

class Sistema(
    val id: String,
    val nombre: String,
    val repo: String?,
    val exts: Set<String>,
    val carpetas: Set<String>,
    val color: Int,
    val disco: Boolean = false,
)

object Sistemas {
    val todos = listOf(
        Sistema("nes", "NES", "Nintendo_-_Nintendo_Entertainment_System", setOf("nes", "unf", "unif", "fds", "nez"), setOf("nes", "famicom", "fc"), 0xFFB71C1C.toInt()),
        Sistema("snes", "Super Nintendo", "Nintendo_-_Super_Nintendo_Entertainment_System", setOf("sfc", "smc", "fig", "swc"), setOf("snes", "sfc", "supernintendo", "superfamicom", "supernes"), 0xFF6A1B9A.toInt()),
        Sistema("n64", "Nintendo 64", "Nintendo_-_Nintendo_64", setOf("z64", "n64", "v64", "ndd", "u64"), setOf("n64", "nintendo64"), 0xFF2E7D32.toInt()),
        Sistema("gb", "Game Boy", "Nintendo_-_Game_Boy", setOf("gb", "sgb"), setOf("gb", "gameboy"), 0xFF546E7A.toInt()),
        Sistema("gbc", "Game Boy Color", "Nintendo_-_Game_Boy_Color", setOf("gbc", "cgb"), setOf("gbc", "gameboycolor"), 0xFF00897B.toInt()),
        Sistema("gba", "Game Boy Advance", "Nintendo_-_Game_Boy_Advance", setOf("gba", "agb"), setOf("gba", "gameboyadvance"), 0xFF3949AB.toInt()),
        Sistema("nds", "Nintendo DS", "Nintendo_-_Nintendo_DS", setOf("nds", "dsi"), setOf("nds", "ds", "nintendods"), 0xFF5D4037.toInt()),
        Sistema("3ds", "Nintendo 3DS", "Nintendo_-_Nintendo_3DS", setOf("3ds", "cci", "cxi", "cia", "3dsx"), setOf("3ds", "n3ds", "nintendo3ds"), 0xFFC62828.toInt()),
        Sistema("gc", "GameCube", "Nintendo_-_GameCube", setOf("gcm", "gcz", "rvz", "ciso", "wia"), setOf("gc", "ngc", "gamecube"), 0xFF4527A0.toInt(), disco = true),
        Sistema("wii", "Wii", "Nintendo_-_Wii", setOf("wbfs", "wad"), setOf("wii"), 0xFF0288D1.toInt(), disco = true),
        Sistema("switch", "Nintendo Switch", "Nintendo_-_Nintendo_Switch", setOf("nsp", "xci", "nca", "nsz", "xcz"), setOf("switch", "nsw", "nintendoswitch"), 0xFFE53935.toInt()),
        Sistema("md", "Mega Drive", "Sega_-_Mega_Drive_-_Genesis", setOf("gen", "smd", "md"), setOf("md", "megadrive", "genesis", "segagenesis", "segamegadrive"), 0xFF1565C0.toInt()),
        Sistema("sms", "Master System", "Sega_-_Master_System_-_Mark_III", setOf("sms"), setOf("sms", "mastersystem", "segamastersystem"), 0xFFD84315.toInt()),
        Sistema("gg", "Game Gear", "Sega_-_Game_Gear", setOf("gg"), setOf("gg", "gamegear"), 0xFF283593.toInt()),
        Sistema("scd", "Mega CD", "Sega_-_Mega-CD_-_Sega_CD", emptySet(), setOf("segacd", "megacd", "scd"), 0xFF0D47A1.toInt(), disco = true),
        Sistema("saturn", "Sega Saturn", "Sega_-_Saturn", emptySet(), setOf("saturn", "segasaturn"), 0xFF37474F.toInt(), disco = true),
        Sistema("dc", "Dreamcast", "Sega_-_Dreamcast", setOf("gdi", "cdi"), setOf("dc", "dreamcast", "segadreamcast"), 0xFFEF6C00.toInt(), disco = true),
        Sistema("ps1", "PlayStation", "Sony_-_PlayStation", emptySet(), setOf("psx", "ps1", "psone", "playstation", "ps"), 0xFF455A64.toInt(), disco = true),
        Sistema("ps2", "PlayStation 2", "Sony_-_PlayStation_2", emptySet(), setOf("ps2", "playstation2"), 0xFF1A237E.toInt(), disco = true),
        Sistema("psp", "PSP", "Sony_-_PlayStation_Portable", setOf("cso", "pbp", "zso"), setOf("psp", "playstationportable"), 0xFF263238.toInt(), disco = true),
        Sistema("x360", "Xbox 360", "Microsoft_-_Xbox_360", setOf("xex"), setOf("xbox360", "x360", "xbox"), 0xFF1B5E20.toInt(), disco = true),
        Sistema("pce", "PC Engine", "NEC_-_PC_Engine_-_TurboGrafx_16", setOf("pce", "sgx"), setOf("pce", "pcengine", "tg16", "turbografx16", "turbografx"), 0xFFF57F17.toInt()),
        Sistema("a2600", "Atari 2600", "Atari_-_2600", setOf("a26"), setOf("atari2600", "a2600", "atari"), 0xFF6D4C41.toInt()),
        Sistema("32x", "Sega 32X", "Sega_-_32X", setOf("32x"), setOf("32x", "sega32x"), 0xFF6A1B9A.toInt()),
        Sistema("a7800", "Atari 7800", "Atari_-_7800", setOf("a78"), setOf("a7800", "atari7800"), 0xFF8D6E63.toInt()),
        Sistema("lynx", "Atari Lynx", "Atari_-_Lynx", setOf("lnx"), setOf("lynx", "atarilynx"), 0xFFEF6C00.toInt()),
        Sistema("ngp", "Neo Geo Pocket", "SNK_-_Neo_Geo_Pocket", setOf("ngp", "ngc"), setOf("ngp", "ngpc", "neogeopocket"), 0xFF00838F.toInt()),
        Sistema("ws", "WonderSwan", "Bandai_-_WonderSwan", setOf("ws", "wsc"), setOf("ws", "wsc", "wonderswan"), 0xFF455A64.toInt()),
        Sistema("vb", "Virtual Boy", "Nintendo_-_Virtual_Boy", setOf("vb", "vboy"), setOf("vb", "virtualboy"), 0xFFB71C1C.toInt()),
        Sistema("arcade", "Arcade", "MAME", emptySet(), setOf("arcade", "mame", "fbneo", "fba", "neogeo", "cps1", "cps2", "cps3"), 0xFFAD1457.toInt()),
    )

    val porId: Map<String, Sistema> = todos.associateBy { it.id }

    /** Extensiones que solo pertenecen a un sistema */
    val porExtension: Map<String, Sistema> = buildMap {
        for (s in todos) for (e in s.exts) put(e, s)
    }

    /** Extensiones que valen para varios sistemas: solo se aceptan si la carpeta indica cuál es */
    val ambiguas = setOf("iso", "cue", "chd", "zip", "bin", "img", "m3u")

    fun norm(n: String) = n.lowercase().filter { it.isLetterOrDigit() }

    fun porCarpeta(nombre: String): Sistema? {
        val n = norm(nombre)
        if (n.isEmpty()) return null
        todos.firstOrNull { n in it.carpetas }?.let { return it }
        for (p in nombre.lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }) {
            todos.firstOrNull { p in it.carpetas }?.let { return it }
        }
        return todos.firstOrNull { s -> s.carpetas.any { it.length >= 9 && n.contains(it) } }
    }
}

/** Ajustes y marcas del usuario (favoritos, ocultos, último juego...) */
class Prefs(ctx: Context) {
    private val sp: SharedPreferences = ctx.getSharedPreferences("consola", Context.MODE_PRIVATE)

    fun tiene(lista: String, id: String) = sp.getStringSet(lista, emptySet())!!.contains(id)

    fun poner(lista: String, id: String, valor: Boolean) {
        val s = HashSet(sp.getStringSet(lista, emptySet())!!)
        if (valor) s.add(id) else s.remove(id)
        sp.edit().putStringSet(lista, s).apply()
    }

    fun vaciar(lista: String) = sp.edit().remove(lista).apply()

    fun jugado(id: String) = sp.edit().putLong("ult_$id", System.currentTimeMillis()).apply()

    fun ultimos(): List<Pair<String, Long>> =
        sp.all.filterKeys { it.startsWith("ult_") }
            .mapNotNull { (k, v) -> (v as? Long)?.let { k.removePrefix("ult_") to it } }
            .sortedByDescending { it.second }

    fun ultimaVez(id: String) = sp.getLong("ult_$id", 0)
    fun tiempoJugado(id: String) = sp.getLong("ms_$id", 0)
    fun sumarTiempo(id: String, ms: Long) = sp.edit().putLong("ms_$id", tiempoJugado(id) + ms).apply()
    fun empezarSesion(id: String) = sp.edit().putString("ses_id", id).putLong("ses_t0", System.currentTimeMillis()).apply()
    /** Al volver al launcher: suma el rato que estuvo abierto el juego */
    fun cerrarSesion() {
        val id = sp.getString("ses_id", null) ?: return
        val ms = System.currentTimeMillis() - sp.getLong("ses_t0", 0)
        sp.edit().remove("ses_id").apply()
        if (ms in 15_000..(12 * 3600_000L)) sumarTiempo(id, ms)
    }

    fun texto(k: String): String? = sp.getString(k, null)
    fun guardarTexto(k: String, v: String?) = sp.edit().apply { if (v == null) remove(k) else putString(k, v) }.apply()
    fun leerInt(k: String) = sp.getInt(k, 0)
    fun guardarInt(k: String, v: Int) = sp.edit().putInt(k, v).apply()

    var ultimoEscaneo: Long
        get() = sp.getLong("escaneo", 0)
        set(v) = sp.edit().putLong("escaneo", v).apply()
}

const val FAVORITOS = "fav"
const val OCULTOS = "oculto"
const val SI_JUEGO = "sijuego"
const val NO_JUEGO = "nojuego"
