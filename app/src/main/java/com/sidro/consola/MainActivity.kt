package com.sidro.consola

import android.app.AlertDialog
import android.app.NotificationManager
import android.content.Intent
import android.graphics.Color
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import java.io.File
import android.os.StrictMode
import android.provider.Settings
import android.view.Gravity
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.util.concurrent.Executors

// Apps que Android marca como juego pero no lo son
val NO_SON_JUEGOS = setOf("com.secundumreality.surfabeam")
// Juegos que Android no marca como juego
val SON_JUEGOS = setOf("com.driftdroid.android")

fun Int.dp(v: View): Int = (this * v.resources.displayMetrics.density).toInt()
fun Int.dp(c: android.content.Context): Int = (this * c.resources.displayMetrics.density).toInt()

var introHecha = false
var preguntado = false

class MainActivity : ComponentActivity() {

    private lateinit var prefs: Prefs
    private var apps: List<Item> = emptyList()
    private var roms: List<Item> = emptyList()
    private var escaneando = false
    val compacto get() = resources.configuration.screenHeightDp < 480
    fun anchoCard() = ((if (compacto) 104 else 124) * Estilo.escala).toInt()
    fun altoCard() = ((if (compacto) 140 else 166) * Estilo.escala).toInt()

    private lateinit var fondo: ImageView
    private lateinit var portadaGrande: ImageView
    private lateinit var tSub: TextView
    private lateinit var tTitulo: TextView
    private lateinit var tInfo: TextView
    private lateinit var botonJugar: TextView
    private lateinit var chipSistema: TextView
    private lateinit var zonaArte: FrameLayout
    private lateinit var pedestal: PedestalHud
    private lateinit var filaBotones: LinearLayout
    private var itemParaImagen: Item? = null
    private val elegirCarpeta = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()) { uri ->
        val f = uri?.let { Carpetas.deUri(it) }
        if (f == null) { if (uri != null) Toast.makeText(this, "No se pudo usar esa carpeta", Toast.LENGTH_LONG).show(); return@registerForActivityResult }
        cambiarCarpeta(f)
    }

    private fun cambiarCarpeta(f: File?) {
        Carpetas.elegida = f
        prefs.guardarTexto("carpeta_juegos", f?.absolutePath)
        Toast.makeText(this, "Carpeta de juegos: ${Carpetas.raiz().absolutePath}", Toast.LENGTH_LONG).show()
        if (Escaneo.puedeLeerTodo(this)) buscarRoms()
    }

    private fun menuCarpeta() {
        dialogo().setTitle("Carpeta de juegos")
            .setMessage("Ahora: ${Carpetas.raiz().absolutePath}\n\nEs donde el launcher crea una subcarpeta por consola y descomprime los juegos nuevos.")
            .setPositiveButton("Elegir otra…") { _, _ -> elegirCarpeta.launch(null) }
            .setNeutralButton("Usar la de por defecto") { _, _ -> cambiarCarpeta(null) }
            .setNegativeButton("Cerrar", null).show()
    }

    private val elegirImagen = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        val item = itemParaImagen
        if (uri != null && item != null) {
            Portadas.ponerPropia(this, item, uri) { ok ->
                Toast.makeText(this, if (ok) "Portada cambiada" else "No pude leer esa imagen", Toast.LENGTH_SHORT).show()
                if (ok) { estantes.notifyDataSetChanged(); mostrarHero(item) }
            }
        }
    }

    fun pedirImagen(item: Item) {
        itemParaImagen = item
        elegirImagen.launch(arrayOf("image/*"))
    }

    fun buscarPortada(item: Item) {
        Toast.makeText(this, "Buscando portada de ${item.titulo}…", Toast.LENGTH_SHORT).show()
        Portadas.buscarDeNuevo(this, item) { p ->
            Toast.makeText(this, if (p.bmp != null) "Portada encontrada" else "No encontré portada; usa \"Mi imagen\"", Toast.LENGTH_LONG).show()
            estantes.notifyDataSetChanged()
            mostrarHero(item)
        }
    }
    private lateinit var lista: RecyclerView
    private val estantes = EstanteAdapter(this)
    private var heroItem: Item? = null
    private var heroToken = 0
    private lateinit var heroLP: LinearLayout.LayoutParams
    private lateinit var heroLayout: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Fuente.iniciar(this)
        // Permite pasar rutas de archivo a los emuladores
        StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().build())
        prefs = Prefs(this)
        Carpetas.elegida = prefs.texto("carpeta_juegos")?.let { File(it) }
        Estilo.cargar(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(construirVista())
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (intro != null) { terminarIntro(); return }
                val ahora = SystemClock.uptimeMillis()
                if (ahora - ultimoAtras < 2000) {
                    quitarNoMolestar()
                    finish()
                } else {
                    ultimoAtras = ahora
                    Toast.makeText(this@MainActivity, "Pulsa atrás otra vez para salir", Toast.LENGTH_SHORT).show()
                }
            }
        })
        if (!introHecha) ponerIntro() else if (!preguntado) preguntarNoMolestar()
        roms = Escaneo.cargar(this)
        refrescar()
        if (Escaneo.puedeLeerTodo(this) && System.currentTimeMillis() - prefs.ultimoEscaneo > 6 * 3600_000L) buscarRoms()
    }

    override fun onResume() {
        super.onResume()
        Lanzador.enJuego = false
        prefs.cerrarSesion()
        modoInmersivo()
        val nuevas = Escaneo.apps(this)
        if (nuevas.map { it.id } != apps.map { it.id }) refrescar()
        // Al volver de dar el permiso de archivos
        if (roms.isEmpty() && Escaneo.puedeLeerTodo(this) && !escaneando) buscarRoms()
        else if (estantes.datos.firstOrNull()?.items?.firstOrNull()?.tipo == Tipo.ACCION && Escaneo.puedeLeerTodo(this)) refrescar()
    }

    override fun onConfigurationChanged(c: android.content.res.Configuration) {
        super.onConfigurationChanged(c)
        recreate()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        lista.smoothScrollToPosition(0)
    }

    // ---------- datos ----------

    private fun avisarCarpeta() {
        dialogo().setTitle("Carpeta Juegos creada")
            .setMessage("He creado la carpeta «${Carpetas.raiz().name}» en el almacenamiento del móvil (puedes cambiarla en Ajustes → Carpeta de juegos), con una subcarpeta por consola (por ejemplo «PlayStation 2»).\n\nCopia ahí tus juegos. Si son comprimidos (.zip, .7z, .rar…), al pulsar «Buscar juegos de emuladores otra vez» en Ajustes el launcher los descomprime, con una barra de progreso, y borra el comprimido.")
            .setPositiveButton("Entendido", null).show()
    }

    /** [manual]: solo cuando el usuario pulsa «Buscar juegos» se descomprimen los comprimidos nuevos */
    private fun buscarRoms(manual: Boolean = false) {
        if (escaneando) return
        escaneando = true
        Toast.makeText(this, "Buscando juegos de emuladores…", Toast.LENGTH_SHORT).show()
        Executors.newSingleThreadExecutor().execute {
            val creada = try { Carpetas.preparar() } catch (_: Exception) { false }
            // Si hay comprimidos nuevos con juegos, se descomprimen con barra de progreso; los .iso y demás se añaden directos
            val pend = if (!manual) emptyList() else try { Escaneo.comprimidos(this) } catch (_: Exception) { emptyList() }
            var hechos = 0
            val fallos = ArrayList<String>()
            if (pend.isNotEmpty()) hechos = descomprimirTodo(pend, fallos)
            val r = Escaneo.roms(this)
            Escaneo.guardar(this, r)
            prefs.ultimoEscaneo = System.currentTimeMillis()
            runOnUiThread {
                escaneando = false
                roms = r
                refrescar()
                if (creada) avisarCarpeta()
                if (hechos > 0) Toast.makeText(this, "Descomprimidos $hechos archivos con juegos", Toast.LENGTH_LONG).show()
                if (fallos.isNotEmpty()) dialogo().setTitle("No se pudo descomprimir").setMessage(fallos.joinToString("\n")).setPositiveButton("Vale", null).show()
                Toast.makeText(this, "${r.size} juegos de emuladores encontrados", Toast.LENGTH_SHORT).show()
                if (fallos.isEmpty()) pedirEmuladores(r)
            }
        }
    }

    /** Descomprime con una ventana de progreso; devuelve cuántos salieron bien */
    private fun descomprimirTodo(pend: List<Escaneo.Pendiente>, fallos: MutableList<String>): Int {
        val total = pend.sumOf { it.bytes }
        var hecho = 0L
        var ok = 0
        lateinit var barra: android.widget.ProgressBar
        lateinit var linea: TextView
        lateinit var porc: TextView
        val listo = java.util.concurrent.CountDownLatch(1)
        var dlg: AlertDialog? = null
        runOnUiThread {
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40.dp(this), 20.dp(this), 40.dp(this), 10.dp(this)) }
            linea = TextView(this).apply { setTextColor(Color.WHITE); textSize = 14f; maxLines = 2 }
            barra = android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 1000 }
            porc = TextView(this).apply { setTextColor(Estilo.acento); textSize = 13f; typeface = Fuente.negrita; setPadding(0, 8.dp(this), 0, 0) }
            col.addView(linea); col.addView(barra, LinearLayout.LayoutParams(-1, 12.dp(col)).apply { topMargin = 12.dp(col) }); col.addView(porc)
            dlg = dialogo().setTitle("Descomprimiendo juegos").setView(col).setCancelable(false).show()
            listo.countDown()
        }
        listo.await()
        var ultimo = -1
        for ((i, p) in pend.withIndex()) {
            runOnUiThread { linea.text = "(${i + 1}/${pend.size}) ${p.archivo.name}" }
            try {
                if (p.destino.usableSpace < p.bytes + 50_000_000L) throw RuntimeException("No hay espacio libre (hacen falta unos ${p.bytes / 1_000_000} MB)")
                Archivos.extraer(p.archivo, p.destino) { n ->
                    hecho += n
                    val v = (hecho * 1000 / total).toInt().coerceIn(0, 1000)
                    if (v != ultimo) { ultimo = v; runOnUiThread { barra.progress = v; porc.text = "${v / 10} %" } }
                }
                p.archivo.delete()
                ok++
            } catch (e: Exception) {
                fallos.add("${p.archivo.name}: ${e.message ?: "error"}")
                hecho += p.bytes
            }
        }
        runOnUiThread { dlg?.dismiss() }
        return ok
    }

    /** Si hay juegos de una consola y no tienes emulador, propone instalar el que hace falta */
    private fun pedirEmuladores(r: List<Item>) {
        val faltan = r.filter { it.sistemaId != null }.groupBy { it.sistemaId!! }
            .filter { (id, l) -> Catalogo.paraSistema(this, id).isEmpty() && l.size > prefs.leerInt("emu_n_$id") }
        val (id, l) = faltan.entries.firstOrNull() ?: return
        val sis = Sistemas.porId[id] ?: return
        val sug = Catalogo.sugerido(id)
        prefs.guardarInt("emu_n_$id", l.size)
        dialogo().setTitle("Te falta un emulador de ${sis.nombre}")
            .setMessage("Tienes ${l.size} ${if (l.size == 1) "juego" else "juegos"} de ${sis.nombre} («${l.first().titulo}»…) pero ningún emulador que los abra.\n\nTe recomiendo ${sug.nombre}. Se abrirá su página de descarga.\n\n¿Quieres instalarlo?")
            .setPositiveButton("Instalar ${sug.nombre}") { _, _ ->
                val intents = listOfNotNull(
                    sug.pkg?.let { Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$it")) },
                    Intent(Intent.ACTION_VIEW, Uri.parse(sug.web)),
                )
                for (i in intents) { try { startActivity(i); break } catch (_: Exception) {} }
            }
            .setNegativeButton("Ahora no", null)
            .setOnDismissListener { pedirEmuladores(roms) }
            .show()
    }

    private fun clasificarApps(): List<Item> = Escaneo.apps(this).map {
        when {
            prefs.tiene(SI_JUEGO, it.id) -> it.copy(tipo = Tipo.JUEGO_APP)
            prefs.tiene(NO_JUEGO, it.id) -> if (it.tipo == Tipo.EMULADOR) it else it.copy(tipo = Tipo.APP)
            it.tipo == Tipo.EMULADOR -> it
            it.pkg in SON_JUEGOS -> it.copy(tipo = Tipo.JUEGO_APP)
            it.pkg in NO_SON_JUEGOS -> it.copy(tipo = Tipo.APP)
            else -> it
        }
    }

    fun refrescar() {
        apps = clasificarApps()
        val visibles = { l: List<Item> -> l.filter { !prefs.tiene(OCULTOS, it.id) } }
        val todos = visibles(apps) + visibles(roms)
        val porId = todos.associateBy { it.id }
        val lista = ArrayList<Estante>()

        if (!Escaneo.puedeLeerTodo(this)) {
            lista.add(Estante("Para empezar", listOf(Item("accion:permiso", "Dar permiso para buscar juegos de emuladores", Tipo.ACCION))))
        }
        // Una sola fila con todos los juegos (Android y emuladores): últimos jugados, favoritos y el resto por orden alfabético
        val ultimos = prefs.ultimos().withIndex().associate { it.value.first to it.index }
        val juegosApp = visibles(apps).filter { it.tipo == Tipo.JUEGO_APP }
        val titulosApp = juegosApp.map { Sistemas.norm(it.titulo) }.toSet()
        val juegos = (juegosApp + visibles(roms).filter { Sistemas.norm(it.titulo) !in titulosApp }).sortedWith(
            compareBy<Item> { ultimos[it.id] ?: Int.MAX_VALUE }
                .thenBy { if (prefs.tiene(FAVORITOS, it.id)) 0 else 1 }
                .thenBy { it.titulo.lowercase() }
        )
        if (juegos.isNotEmpty()) lista.add(Estante("Juegos", juegos))
        val otras = visibles(apps).filter { it.tipo == Tipo.APP || it.tipo == Tipo.EMULADOR }
        if (otras.isNotEmpty()) lista.add(Estante("Aplicaciones", otras))

        estantes.datos = lista
        estantes.notifyDataSetChanged()
        val primero = lista.firstOrNull { it.items.firstOrNull()?.tipo != Tipo.ACCION }?.items?.firstOrNull()
        if (heroItem == null || todos.none { it.id == heroItem?.id }) mostrarHero(primero)
        tInfo.text = "${juegos.size} JUEGOS"
    }

    // ---------- vista ----------

    private fun construirVista(): View {
        val raiz = FrameLayout(this)
        raiz.setBackgroundColor(Estilo.actual.fondo)

        // Arte grande arriba a la derecha que se funde con el fondo
        zonaArte = FrameLayout(this)
        fondo = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            alpha = Estilo.alfaFondo
            if (Build.VERSION.SDK_INT >= 31 && Estilo.difuminado) setRenderEffect(RenderEffect.createBlurEffect(5f, 5f, Shader.TileMode.CLAMP))
        }
        zonaArte.addView(fondo, FrameLayout.LayoutParams(-1, -1))
        val fc = Estilo.actual.fondo
        zonaArte.addView(View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(fc, (0x70 shl 24) or (fc and 0xFFFFFF), 0x00000000))
        }, FrameLayout.LayoutParams(-1, -1))
        zonaArte.addView(View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0x00000000, 0x00000000, (0x99 shl 24) or (fc and 0xFFFFFF), fc))
        }, FrameLayout.LayoutParams(-1, -1))
        raiz.addView(zonaArte, FrameLayout.LayoutParams(-1, -1, Gravity.END or Gravity.TOP))

        val columna = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        raiz.addView(columna, FrameLayout.LayoutParams(-1, -1))
        raiz.addView(MarcoHud(this), FrameLayout.LayoutParams(-1, -1))

        // Barra superior: hora y ajustes
        val barra = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(22.dp(this), (if (compacto) 6 else 8).dp(this), 22.dp(this), 0)
        }
        tInfo = TextView(this).apply { setTextColor(Estilo.acento); textSize = 14f; typeface = Fuente.negrita; letterSpacing = 0.06f; includeFontPadding = false }
        barra.addView(tInfo)
        barra.addView(LineaHud(this, true), LinearLayout.LayoutParams(150.dp(this), 20.dp(this)).apply { leftMargin = 10.dp(this@MainActivity) })
        barra.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val vault = pildora("🌐  Abrir Vault", false).apply {
            setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://vimm.net/vault")))
            }
        }
        barra.addView(vault, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = 10.dp(this@MainActivity) })
        val ajustes = pildora("⚙  Ajustes", false).apply { setOnClickListener { menuAjustes() } }
        barra.addView(ajustes)
        columna.addView(barra)

        // Zona principal: datos del juego seleccionado + su portada
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
            setPadding(22.dp(this), 4.dp(this), 22.dp(this), (if (compacto) 6 else 8).dp(this))
        }
        val textos = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.BOTTOM }
        tSub = TextView(this).apply { setTextColor(0xFF7FD4D8.toInt()); textSize = 12f; letterSpacing = 0.05f; typeface = Fuente.media; includeFontPadding = false }
        chipSistema = TextView(this).apply {
            setTextColor(Estilo.acento); textSize = 10f; typeface = Fuente.negrita; letterSpacing = 0.1f; includeFontPadding = false
            setPadding(8.dp(this), 2.dp(this), 8.dp(this), 2.dp(this))
            background = GradientDrawable().apply { cornerRadius = 6f * resources.displayMetrics.density; setColor(0x22000000); setStroke((1.2f * resources.displayMetrics.density).toInt(), 0xAA000000.toInt() or (Estilo.acento and 0xFFFFFF)) }
        }
        tTitulo = TextView(this).apply {
            val claro = Color.rgb((Color.red(Estilo.acento) + 255) / 2 + 0, (Color.green(Estilo.acento) + 255) / 2, (Color.blue(Estilo.acento) + 255) / 2)
            setTextColor(claro); textSize = 28f; typeface = Fuente.negrita; letterSpacing = 0.02f; includeFontPadding = false
            setShadowLayer(22f, 0f, 0f, (0x99 shl 24) or (Estilo.acento and 0xFFFFFF))
            maxLines = 3; setPadding(0, 2.dp(this), 0, 6.dp(this))
        }
        botonJugar = pildora("▶  Jugar", true).apply { setOnClickListener { heroItem?.let { lanzar(it) } } }
        val filaSub = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        filaSub.addView(tSub)
        filaSub.addView(chipSistema, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = 10.dp(this@MainActivity) })
        textos.addView(filaSub)
        textos.addView(tTitulo)
        filaBotones = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        filaBotones.addView(botonJugar)
        val bBuscar = pildora("Buscar portada", false).apply { setOnClickListener { heroItem?.let { buscarPortada(it) } } }
        val bImagen = pildora("Mi imagen", false, true).apply { setOnClickListener { heroItem?.let { pedirImagen(it) } } }
        filaBotones.addView(bBuscar, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = 10.dp(this@MainActivity) })
        filaBotones.addView(bImagen, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = 10.dp(this@MainActivity) })
        textos.addView(filaBotones, LinearLayout.LayoutParams(-2, -2))
        hero.addView(textos, LinearLayout.LayoutParams(0, -2, 1f))

        portadaGrande = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply { cornerRadius = 14f * resources.displayMetrics.density; setColor(0xFF1B2140.toInt()) }
            clipToOutline = true
            outlineProvider = ViewOutlineProvider.BACKGROUND
            elevation = 12f * resources.displayMetrics.density
            val pd = (5 * resources.displayMetrics.density).toInt(); setPadding(pd, pd, pd, pd)
        }
        pedestal = PedestalHud(this)
        val cubierta = FrameLayout(this).apply { clipChildren = false }
        cubierta.addView(pedestal, FrameLayout.LayoutParams(130.dp(this), 40.dp(this), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        cubierta.addView(portadaGrande, FrameLayout.LayoutParams(130.dp(this), 174.dp(this), Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        hero.addView(cubierta, LinearLayout.LayoutParams(-2, -1).apply { leftMargin = 14.dp(this@MainActivity) })
        heroLP = LinearLayout.LayoutParams(-1, 130.dp(this))
        heroLayout = hero
        columna.addView(hero, heroLP)

        // Estantes
        lista = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = estantes
            clipToPadding = false
            setPadding(0, 0, 0, 24.dp(this))
            setItemViewCacheSize(4)
        }
        columna.addView(lista, LinearLayout.LayoutParams(-1, 0, 1f))

        raiz.addOnLayoutChangeListener { _, _, t, _, b, _, _, _, _ ->
            val alto = if (compacto) 116.dp(raiz) else ((b - t) * 0.22f).toInt().coerceIn(124.dp(raiz), 165.dp(raiz))
            val anchoArte = (raiz.width * 0.74f).toInt()
            val altoArte = ((b - t) * 0.82f).toInt()
            (zonaArte.layoutParams as FrameLayout.LayoutParams).let { if (it.width != anchoArte || it.height != altoArte) { it.width = anchoArte; it.height = altoArte; zonaArte.layoutParams = it } }
            if (heroLP.height != alto) {
                heroLP.height = alto
                val ch = alto - (if (compacto) 26 else 34).dp(raiz)
                portadaGrande.layoutParams = (portadaGrande.layoutParams as FrameLayout.LayoutParams).apply { width = ch * 3 / 4; height = ch }
                pedestal.layoutParams = (pedestal.layoutParams as FrameLayout.LayoutParams).apply { width = ch * 3 / 4 * 14 / 10; height = (if (compacto) 34 else 44).dp(raiz) }
                tTitulo.textSize = if (compacto) 22f else 28f
                tTitulo.maxLines = 2
                heroLayout.requestLayout()
            }
        }
        lista.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                if (dy != 0 && rv.scrollState != RecyclerView.SCROLL_STATE_IDLE) seleccionarFilaSuperior()
            }
        })
        ViewCompat.setOnApplyWindowInsetsListener(raiz) { v, ins ->
            val b = ins.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            ins
        }
        return raiz
    }

    private fun pildora(texto: String, principal: Boolean, ambar: Boolean = false): TextView = TextView(this).apply {
        val d = resources.displayMetrics.density
        isAllCaps = true
        includeFontPadding = false
        letterSpacing = 0.05f
        textSize = 13f
        typeface = Fuente.negrita
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        val sp = android.text.SpannableString(texto)
        if (principal && texto.startsWith("▶")) sp.setSpan(android.text.style.ForegroundColorSpan(Estilo.botonJugar), 0, 1, 0)
        text = sp
        setPadding(20.dp(this), 7.dp(this), 20.dp(this), 7.dp(this))
        fun marco(grosor: Float, c: Int, relleno: Int, radio: Float = 12f) = GradientDrawable().apply {
            cornerRadius = radio * d; setColor(relleno); setStroke((grosor * d).toInt().coerceAtLeast(1), c)
        }
        background = when {
            principal -> android.graphics.drawable.LayerDrawable(arrayOf(
                marco(2f, Estilo.botonJugar, 0x4422C070), marco(1f, (Estilo.botonJugar and 0xFFFFFF) or (0x88 shl 24), 0x00000000, 9f)
            )).apply { setLayerInset(1, (3 * d).toInt(), (3 * d).toInt(), (3 * d).toInt(), (3 * d).toInt()) }
            ambar -> marco(1.5f, Estilo.ambar, 0x33503A10, 20f)
            else -> marco(1.5f, 0xAA6C8796.toInt(), 0x55203444, 20f)
        }
        isFocusable = true
        setOnFocusChangeListener { v, f -> v.animate().scaleX(if (f) 1.08f else 1f).scaleY(if (f) 1.08f else 1f).setDuration(120).start() }
    }

    // ---------- selección y lanzamiento ----------

    /** Al mover una fila a los lados, el juego de arriba cambia al primero que se ve entero */
    fun seleccionarEnFila(rv: RecyclerView) {
        val lm = rv.layoutManager as LinearLayoutManager
        var pos = lm.findFirstCompletelyVisibleItemPosition()
        if (pos < 0) pos = lm.findFirstVisibleItemPosition()
        val item = (rv.adapter as TarjetaAdapter).datos.getOrNull(pos) ?: return
        if (item.id != heroItem?.id && item.tipo != Tipo.ACCION) mostrarHero(item)
    }

    /** Al subir o bajar, manda la fila que queda arriba del todo */
    private fun seleccionarFilaSuperior() {
        val lm = lista.layoutManager as LinearLayoutManager
        var pos = if (!lista.canScrollVertically(1)) lm.findLastCompletelyVisibleItemPosition() else lm.findFirstCompletelyVisibleItemPosition()
        if (pos < 0) pos = lm.findFirstVisibleItemPosition()
        val vh = lista.findViewHolderForAdapterPosition(pos) as? EstanteAdapter.VH ?: return
        seleccionarEnFila(vh.fila)
    }

    private fun resaltar() {
        for (i in 0 until lista.childCount) {
            val fila = (lista.getChildViewHolder(lista.getChildAt(i)) as? EstanteAdapter.VH)?.fila ?: continue
            for (j in 0 until fila.childCount) {
                (fila.getChildViewHolder(fila.getChildAt(j)) as? TarjetaAdapter.VH)?.marcar(heroItem?.id)
            }
        }
    }

    fun idSeleccionado(): String? = heroItem?.id

    fun mostrarHero(item: Item?) {
        heroItem = item
        val mi = ++heroToken
        resaltar()
        if (item == null) {
            tSub.text = ""; chipSistema.visibility = View.GONE; tTitulo.text = "LAKRA LAUNCHER"; filaBotones.visibility = View.GONE
            portadaGrande.setImageDrawable(null); fondo.setImageDrawable(null)
            return
        }
        tTitulo.alpha = 0f; tTitulo.animate().alpha(1f).setDuration(220).start()
        tTitulo.text = item.titulo.uppercase()
        tSub.text = subtitulo(item).uppercase()
        chipSistema.visibility = if (item.tipo == Tipo.ROM) View.VISIBLE else View.GONE
        chipSistema.text = (item.sistema?.id ?: "").let { if (it == "x360") "360" else it.uppercase() }
        filaBotones.visibility = if (item.tipo == Tipo.ACCION) View.GONE else View.VISIBLE
        Portadas.cargar(this, item) { p ->
            if (mi != heroToken) return@cargar
            fondo.setImageBitmap(p.bmp)
            val rb = (p.bmp?.width ?: 3).toFloat() / (p.bmp?.height ?: 4)
            portadaGrande.scaleType = if (p.esIcono || Math.abs(rb - 0.75f) / 0.75f < 0.22f) ImageView.ScaleType.FIT_XY else ImageView.ScaleType.CENTER_CROP
            portadaGrande.setPadding(0, 0, 0, 0)
            portadaGrande.setImageBitmap(p.bmp)
            portadaGrande.foreground = Estilo.marcoDe(resources.displayMetrics.density, item.sistema?.color, false)
            fondo.alpha = 0.2f
            fondo.animate().alpha(Estilo.alfaFondo).setDuration(250).start()
        }
    }

    private fun subtitulo(i: Item): String = when (i.tipo) {
        Tipo.ROM -> {
            val s = i.sistema!!
            val e = Catalogo.paraSistema(this, s.id).firstOrNull()
            s.nombre + if (e != null) "  ·  ${e.nombre}" else "  ·  sin emulador instalado"
        }
        Tipo.JUEGO_APP -> "Juego de Android"
        Tipo.EMULADOR -> "Emulador"
        Tipo.APP -> "Aplicación"
        Tipo.ACCION -> "Configuración"
    }

    fun lanzar(item: Item, emu: Emu? = null) {
        when {
            item.id == "accion:permiso" -> pedirPermiso()
            else -> empezar(item, emu)
        }
    }

    private fun empezar(item: Item, emu: Emu?) {
        prefs.jugado(item.id)
        prefs.empezarSesion(item.id)
        Lanzador.enJuego = true
        Lanzador.lanzar(this, item, emu)
    }

    // ---------- ficha del juego (1 toque) y lanzar (2 toques rápidos) ----------

    private val manejador = android.os.Handler(android.os.Looper.getMainLooper())
    private var pendiente: Runnable? = null
    private var pendienteId: String? = null
    private var ficha: android.app.Dialog? = null

    fun clicTarjeta(item: Item) {
        if (item.tipo == Tipo.ACCION) { lanzar(item); return }
        if (pendiente != null && pendienteId == item.id) {
            manejador.removeCallbacks(pendiente!!); pendiente = null
            ficha?.dismiss()
            lanzar(item)
            return
        }
        pendiente?.let { manejador.removeCallbacks(it) }
        val r = Runnable { pendiente = null; mostrarFicha(item) }
        pendiente = r; pendienteId = item.id
        manejador.postDelayed(r, 330)
    }

    private fun duracion(ms: Long): String {
        val min = ms / 60000
        return when {
            min < 1 -> "menos de 1 minuto"
            min < 60 -> "$min min"
            else -> "${min / 60} h ${min % 60} min"
        }
    }

    private fun hace(t: Long): String {
        if (t == 0L) return "nunca"
        val m = (System.currentTimeMillis() - t) / 60000
        return when {
            m < 2 -> "ahora mismo"
            m < 60 -> "hace $m min"
            m < 24 * 60 -> "hace ${m / 60} h"
            m < 48 * 60 -> "ayer"
            else -> "hace ${m / (24 * 60)} días"
        }
    }

    private fun mostrarFicha(item: Item) {
        val d = resources.displayMetrics.density
        val pant = resources.displayMetrics
        fun px(v: Float) = (v * d).toInt()
        fun txt(t: String, tam: Float, color: Int, negrita: Boolean = false) = TextView(this).apply {
            text = t; textSize = tam; setTextColor(color)
            if (negrita) typeface = Fuente.negrita
        }
        val dlg = android.app.Dialog(this, R.style.PantallaLakra)
        ficha = dlg
        val raiz = FrameLayout(this).apply { setBackgroundColor(Estilo.actual.fondo) }
        val scroll = ScrollView(this).apply { isFillViewport = true; isVerticalScrollBarEnabled = false }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(col, FrameLayout.LayoutParams(-1, -2))
        raiz.addView(scroll, FrameLayout.LayoutParams(-1, -1))

        // ----- banner superior -----
        val altoBanner = (pant.heightPixels * 0.56f).toInt()
        val banner = FrameLayout(this)
        val arte = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            if (Build.VERSION.SDK_INT >= 31) setRenderEffect(RenderEffect.createBlurEffect(28f, 28f, Shader.TileMode.CLAMP))
        }
        banner.addView(arte, FrameLayout.LayoutParams(-1, -1))
        val fondoC = Estilo.actual.fondo
        banner.addView(View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf((0xF2 shl 24) or (fondoC and 0xFFFFFF), (0x99 shl 24) or (fondoC and 0xFFFFFF), 0x22000000))
        }, FrameLayout.LayoutParams(-1, -1))
        banner.addView(View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0x00000000, 0x00000000, fondoC))
        }, FrameLayout.LayoutParams(-1, -1))
        col.addView(banner, LinearLayout.LayoutParams(-1, altoBanner))

        // barra superior: volver + ruta
        val barra = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(px(18f), px(10f), px(18f), 0) }
        val volver = txt("‹", 30f, Color.WHITE).apply { setPadding(px(8f), 0, px(14f), 0); isFocusable = true; isClickable = true; setOnClickListener { dlg.dismiss() } }
        barra.addView(volver)
        val seccion = if (item.tipo == Tipo.ROM || item.tipo == Tipo.JUEGO_APP) "Juegos" else "Aplicaciones"
        barra.addView(txt("Biblioteca  ›  $seccion  ›  ${item.titulo}", 12f, 0xB3FFFFFF.toInt()).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        banner.addView(barra, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))

        // contenido del banner: título + botones a la izquierda, portada a la derecha
        val contenido = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.BOTTOM; setPadding(px(28f), 0, px(28f), px(16f)) }
        val izq = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.BOTTOM }
        izq.addView(txt(item.titulo, if (compacto) 26f else 34f, Color.WHITE, true).apply { maxLines = 2 })
        val emu = if (item.tipo == Tipo.ROM) Catalogo.paraSistema(this, item.sistemaId ?: "").firstOrNull() else null
        val meta = when (item.tipo) {
            Tipo.ROM -> (item.sistema?.nombre ?: "Juego") + (emu?.let { "  ·  ${it.nombre}" } ?: "  ·  sin emulador instalado")
            Tipo.JUEGO_APP -> "Juego de Android"
            Tipo.EMULADOR -> "Emulador"
            else -> "Aplicación"
        }
        izq.addView(txt(meta, 14f, Estilo.acento).apply { setPadding(0, px(4f), 0, px(2f)) })
        val tj = prefs.tiempoJugado(item.id)
        izq.addView(txt("⏱  " + (if (tj == 0L) "Sin tiempo registrado" else duracion(tj) + " jugados") + "   ·   Última vez: " + hace(prefs.ultimaVez(item.id)), 12f, 0xCCFFFFFF.toInt()))
        val botones = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, px(14f), 0, 0) }
        fun boton(t: String, principal: Boolean, accion: (TextView) -> Unit): TextView = pildora(t, principal).apply {
            setOnClickListener { accion(this) }
        }
        val bJugar = boton("▶  Jugar", true) { dlg.dismiss(); lanzar(item) }
        botones.addView(bJugar)
        fun margen() = LinearLayout.LayoutParams(-2, -2).apply { leftMargin = px(10f) }
        var fav = prefs.tiene(FAVORITOS, item.id)
        botones.addView(boton(if (fav) "★  En favoritos" else "☆  Favorito", false) { b ->
            fav = !fav; prefs.poner(FAVORITOS, item.id, fav); b.text = if (fav) "★  En favoritos" else "☆  Favorito"; refrescar()
        }, margen())
        var cargarArte: () -> Unit = {}
        botones.addView(boton("Buscar portada", false) { _ ->
            Toast.makeText(this, "Buscando portada…", Toast.LENGTH_SHORT).show()
            Portadas.buscarDeNuevo(this, item) { p ->
                estantes.notifyDataSetChanged(); mostrarHero(item); cargarArte()
                if (p.bmp == null) Toast.makeText(this, "No encontré portada; usa \"Mi imagen\"", Toast.LENGTH_LONG).show()
            }
        }, margen())
        botones.addView(boton("Mi imagen", false) { dlg.dismiss(); pedirImagen(item) }, margen())
        botones.addView(boton("Opciones", false) { dlg.dismiss(); menuItem(item) }, margen())
        izq.addView(botones)
        contenido.addView(izq, LinearLayout.LayoutParams(0, -2, 1f))

        val altoPortada = (altoBanner * 0.66f).toInt()
        val portada = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            outlineProvider = ViewOutlineProvider.BACKGROUND
            background = GradientDrawable().apply { cornerRadius = Estilo.radioDp * d; setColor(0xFF1B2140.toInt()) }
            elevation = 14f * d
        }
        contenido.addView(portada, LinearLayout.LayoutParams(altoPortada * 3 / 4, altoPortada).apply { leftMargin = px(24f) })
        banner.addView(contenido, FrameLayout.LayoutParams(-1, -1).apply { topMargin = px(44f) })
        cargarArte = {
            Portadas.cargar(this, item) { p ->
                if (p.bmp != null) {
                    arte.setImageBitmap(p.bmp)
                    portada.scaleType = if (p.esIcono) ImageView.ScaleType.FIT_XY else ImageView.ScaleType.CENTER_CROP
                    portada.setImageBitmap(p.bmp)
                    portada.foreground = Estilo.marcoDe(d, item.sistema?.color, false)
                }
            }
        }
        cargarArte()

        // ----- cuerpo: descripción a la izquierda, datos a la derecha -----
        val cuerpo = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(px(28f), px(4f), px(28f), px(28f)) }
        val textoCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        textoCol.addView(txt("Acerca de este juego", 16f, Color.WHITE, true))
        val desc = txt("Buscando descripción…", 14f, 0xCCFFFFFF.toInt()).apply { setPadding(0, px(8f), 0, 0); setLineSpacing(0f, 1.15f) }
        textoCol.addView(desc)
        if (item.tipo == Tipo.APP || item.tipo == Tipo.EMULADOR) {
            val info = try { packageManager.getPackageInfo(item.pkg ?: "", 0) } catch (_: Exception) { null }
            desc.text = "Paquete: ${item.pkg}\nVersión: ${info?.versionName ?: "?"}"
            (textoCol.getChildAt(0) as TextView).text = "Acerca de esta aplicación"
        } else {
            Fichas.descripcion(this, item) { r -> desc.text = if (r.isEmpty()) "Sin descripción disponible." else r }
        }
        cuerpo.addView(textoCol, LinearLayout.LayoutParams(0, -2, 2f))

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(18f), px(8f), px(18f), px(8f))
            background = GradientDrawable().apply { cornerRadius = 14f * d; setColor(0x14FFFFFF); setStroke(px(1f).coerceAtLeast(1), 0x22FFFFFF) }
        }
        fun fila(k: String, v: String) {
            val f = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, px(9f), 0, px(9f)) }
            f.addView(txt(k, 13f, 0x99FFFFFF.toInt()), LinearLayout.LayoutParams(0, -2, 1f))
            f.addView(txt(v, 13f, Color.WHITE, true).apply { gravity = Gravity.END; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.MIDDLE }, LinearLayout.LayoutParams(0, -2, 1.3f))
            panel.addView(f)
        }
        if (item.tipo == Tipo.ROM) {
            val arch = File(item.ruta ?: "")
            fila("Consola", item.sistema?.nombre ?: "—")
            fila("Emulador", emu?.nombre ?: "Sin instalar")
            fila("Formato", arch.extension.uppercase().ifEmpty { "—" })
            fila("Tamaño", if (arch.exists()) "%.1f GB".format(arch.length() / 1073741824.0).let { if (arch.length() < 1073741824L) "${arch.length() / 1048576} MB" else it } else "—")
        } else {
            fila("Tipo", meta)
            val info = try { packageManager.getPackageInfo(item.pkg ?: "", 0) } catch (_: Exception) { null }
            fila("Versión", info?.versionName ?: "—")
            fila("Paquete", item.pkg ?: "—")
        }
        fila("Tiempo de juego", if (tj == 0L) "Sin registrar" else duracion(tj))
        fila("Última vez", hace(prefs.ultimaVez(item.id)))
        cuerpo.addView(panel, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = px(28f) })
        col.addView(cuerpo, LinearLayout.LayoutParams(-1, -2))

        dlg.setContentView(raiz)
        dlg.setOnDismissListener { ficha = null; modoInmersivo() }
        dlg.show()
        val c = androidx.core.view.WindowInsetsControllerCompat(dlg.window!!, dlg.window!!.decorView)
        c.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c.hide(WindowInsetsCompat.Type.systemBars())
        bJugar.requestFocus()
    }

    // ---------- pantalla completa tipo "modo juego": un deslizamiento solo muestra las barras ----------

    private fun modoInmersivo() {
        val c = androidx.core.view.WindowInsetsControllerCompat(window, window.decorView)
        c.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) modoInmersivo()
    }

    // ---------- estilo visual ----------

    private fun aplicarEstilo() { Estilo.guardar(this); recreate() }

    private fun menuEstilo() {
        val op = ArrayList<Pair<String, () -> Unit>>()
        op.add("Tema de colores: ${Estilo.actual.nombre}" to {
            dialogo().setTitle("Tema de colores").setItems(Estilo.temas.map { it.nombre }.toTypedArray()) { _, i -> Estilo.tema = i; Estilo.acentoPropio = 0; aplicarEstilo() }.show()
        })
        op.add("Color de acento propio…" to {
            val e = android.widget.EditText(this).apply { hint = "#RRGGBB, por ejemplo #FF5A5F"; setTextColor(Color.WHITE) }
            dialogo().setTitle("Color de acento").setView(e)
                .setPositiveButton("Aplicar") { _, _ ->
                    try { Estilo.acentoPropio = Color.parseColor(e.text.toString().trim().let { if (it.startsWith("#")) it else "#$it" }); aplicarEstilo() }
                    catch (_: Exception) { Toast.makeText(this, "Color no válido", Toast.LENGTH_SHORT).show() }
                }
                .setNeutralButton("Usar el del tema") { _, _ -> Estilo.acentoPropio = 0; aplicarEstilo() }
                .setNegativeButton("Cancelar", null).show()
        })
        op.add("Tamaño de las portadas: ${Estilo.tamanos[Estilo.tam]}" to {
            dialogo().setTitle("Tamaño de las portadas").setItems(Estilo.tamanos.toTypedArray()) { _, i -> Estilo.tam = i; aplicarEstilo() }.show()
        })
        op.add("Marcos de las portadas: ${Estilo.marcos[Estilo.marco]}" to {
            dialogo().setTitle("Marcos de las portadas").setItems(Estilo.marcos.toTypedArray()) { _, i -> Estilo.marco = i; aplicarEstilo() }.show()
        })
        op.add("Esquinas: ${Estilo.esquinas[Estilo.esquina]}" to {
            dialogo().setTitle("Esquinas").setItems(Estilo.esquinas.toTypedArray()) { _, i -> Estilo.esquina = i; aplicarEstilo() }.show()
        })
        op.add("Brillo del fondo: ${Estilo.brillos[Estilo.brillo]}" to {
            dialogo().setTitle("Brillo del fondo").setItems(Estilo.brillos.toTypedArray()) { _, i -> Estilo.brillo = i; aplicarEstilo() }.show()
        })
        op.add("Fondo difuminado: ${if (Estilo.difuminado) "sí" else "no"}" to { Estilo.difuminado = !Estilo.difuminado; aplicarEstilo() })
        op.add("Restablecer estilo original" to { Estilo.restablecer(this); recreate() })
        dialogo().setTitle("Estilo visual").setItems(op.map { it.first }.toTypedArray()) { _, i -> op[i].second() }.show()
    }

    private var filtroAnterior: Int? = null
    private var ultimoAtras = 0L
    private var intro: FrameLayout? = null

    /** Animación de entrada de Lakra Launcher */
    private fun ponerIntro() {
        val marco = FrameLayout(this).apply { setBackgroundColor(0xFF446847.toInt()); isClickable = true; isFocusable = true }
        val v = android.widget.VideoView(this)
        marco.addView(v, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
        marco.setOnClickListener { terminarIntro() }
        addContentView(marco, ViewGroup.LayoutParams(-1, -1))
        intro = marco
        v.setVideoURI(Uri.parse("android.resource://$packageName/raw/intro"))
        v.setOnCompletionListener { terminarIntro() }
        v.setOnErrorListener { _, _, _ -> terminarIntro(); true }
        v.start()
    }

    private fun terminarIntro() {
        val m = intro ?: return
        intro = null
        introHecha = true
        (m.parent as? ViewGroup)?.removeView(m)
        preguntarNoMolestar()
    }

    /** Pregunta si quieres No molestar antes de abrir el emulador */
    private fun preguntarNoMolestar() {
        preguntado = true
        val nm = getSystemService(NotificationManager::class.java)
        android.app.AlertDialog.Builder(this)
            .setTitle("¿Activar No molestar?")
            .setMessage("Silencia notificaciones y llamadas mientras usas Lakra Launcher y juegas. Se desactiva al salir del launcher.")
            .setPositiveButton("Sí") { _, _ ->
                if (nm.isNotificationPolicyAccessGranted) {
                    filtroAnterior = nm.currentInterruptionFilter
                    nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE)
                } else {
                    Toast.makeText(this, "Dale permiso a Lakra Launcher y vuelve a abrir el juego", Toast.LENGTH_LONG).show()
                    startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                }
            }
            .setNegativeButton("No", null)
            .show()
    }

    private fun quitarNoMolestar() {
        val f = filtroAnterior ?: return
        filtroAnterior = null
        try { getSystemService(NotificationManager::class.java).setInterruptionFilter(f) } catch (_: Throwable) {}
    }


    private fun pedirPermiso() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            requestPermissions(arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE), 1)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        buscarRoms()
    }

    // ---------- menús ----------

    private fun dialogo() = AlertDialog.Builder(this, R.style.DialogoLakra)

    fun menuItem(item: Item) {
        if (item.tipo == Tipo.ACCION) return
        val op = ArrayList<Pair<String, () -> Unit>>()
        val fav = prefs.tiene(FAVORITOS, item.id)
        op.add((if (fav) "Quitar de favoritos" else "Añadir a favoritos") to { prefs.poner(FAVORITOS, item.id, !fav); refrescar() })
        op.add("Buscar portada en internet" to { buscarPortada(item) })
        op.add("Poner mi propia imagen…" to { pedirImagen(item) })
        if (item.tipo == Tipo.ROM) {
            for (e in Catalogo.paraSistema(this, item.sistemaId ?: "")) op.add("Jugar con ${e.nombre}" to { lanzar(item, e) })
        } else {
            if (item.tipo == Tipo.JUEGO_APP) op.add("Mover a Aplicaciones" to {
                prefs.poner(NO_JUEGO, item.id, true); prefs.poner(SI_JUEGO, item.id, false); refrescar()
            }) else op.add("Mover a Juegos" to {
                prefs.poner(SI_JUEGO, item.id, true); prefs.poner(NO_JUEGO, item.id, false); refrescar()
            })
            op.add("Información de la app" to {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${item.pkg}")))
            })
            op.add("Desinstalar" to { startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${item.pkg}"))) })
        }
        op.add("Ocultar" to { prefs.poner(OCULTOS, item.id, true); refrescar() })
        dialogo().setTitle(item.titulo).setItems(op.map { it.first }.toTypedArray()) { _, i -> op[i].second() }.show()
    }

    private fun menuAjustes() {
        val op = ArrayList<Pair<String, () -> Unit>>()
        op.add("Estilo visual…" to { menuEstilo() })
        op.add("Carpeta de juegos…" to { menuCarpeta() })
        op.add("Buscar juegos de emuladores otra vez" to {
            if (Escaneo.puedeLeerTodo(this)) buscarRoms(true) else pedirPermiso()
        })
        if (!Escaneo.puedeLeerTodo(this)) op.add("Dar permiso de archivos" to { pedirPermiso() })
        op.add("Activar doble atrás en juegos (accesibilidad)" to { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
        op.add("Elegir Lakra Launcher como pantalla de inicio" to { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) })
        op.add("Mostrar lo que he ocultado" to { prefs.vaciar(OCULTOS); refrescar() })
        op.add("Borrar portadas descargadas" to { Portadas.borrarDescargadas(this); estantes.notifyDataSetChanged() })
        dialogo().setTitle("Ajustes").setItems(op.map { it.first }.toTypedArray()) { _, i -> op[i].second() }.show()
    }

    // ---------- mandos ----------

    private var ultimoStick = 0L

    private fun primeraTarjeta(): View? {
        for (i in 0 until lista.childCount) {
            val fila = (lista.getChildViewHolder(lista.getChildAt(i)) as? EstanteAdapter.VH)?.fila ?: continue
            if (fila.childCount > 0) return fila.getChildAt(0)
        }
        return null
    }

    private fun moverFoco(dir: Int) {
        val f = currentFocus
        if (f == null || !f.isShown) primeraTarjeta()?.requestFocus()
        else (f.focusSearch(dir) ?: return).requestFocus()
    }

    /** Palanca izquierda y cruceta analógica: cualquier mando */
    override fun onGenericMotionEvent(e: MotionEvent): Boolean {
        if ((e.source and InputDevice.SOURCE_JOYSTICK) != 0 && e.action == MotionEvent.ACTION_MOVE) {
            val x = if (Math.abs(e.getAxisValue(MotionEvent.AXIS_HAT_X)) > 0.5f) e.getAxisValue(MotionEvent.AXIS_HAT_X) else e.getAxisValue(MotionEvent.AXIS_X)
            val y = if (Math.abs(e.getAxisValue(MotionEvent.AXIS_HAT_Y)) > 0.5f) e.getAxisValue(MotionEvent.AXIS_HAT_Y) else e.getAxisValue(MotionEvent.AXIS_Y)
            val dir = when {
                y < -0.6f -> View.FOCUS_UP
                y > 0.6f -> View.FOCUS_DOWN
                x < -0.6f -> View.FOCUS_LEFT
                x > 0.6f -> View.FOCUS_RIGHT
                else -> 0
            }
            val ahora = SystemClock.uptimeMillis()
            if (dir != 0) {
                if (ahora - ultimoStick > 170) { ultimoStick = ahora; moverFoco(dir) }
                return true
            }
        }
        return super.onGenericMotionEvent(e)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            // Menú del juego: Y / X / triángulo / cuadrado / menú
            KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_MENU -> {
                (currentFocus?.tag as? Item)?.let { menuItem(it); return true }
            }
            KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_SELECT -> { menuAjustes(); return true }
            // Gatillos superiores: saltar de fila
            KeyEvent.KEYCODE_BUTTON_L1 -> { moverFoco(View.FOCUS_UP); return true }
            KeyEvent.KEYCODE_BUTTON_R1 -> { moverFoco(View.FOCUS_DOWN); return true }
            // Sin nada seleccionado, la primera pulsación elige el primer juego
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_BUTTON_A -> {
                if (currentFocus == null || !currentFocus!!.isShown) { primeraTarjeta()?.requestFocus(); return true }
            }
        }
        return super.onKeyDown(keyCode, event)
    }
}

// ---------- adaptadores ----------

class EstanteAdapter(private val act: MainActivity) : RecyclerView.Adapter<EstanteAdapter.VH>() {
    var datos: List<Estante> = emptyList()
    private val pool = RecyclerView.RecycledViewPool()

    class VH(val raiz: LinearLayout, val titulo: TextView, val cuenta: TextView, val fila: RecyclerView, val interno: TarjetaAdapter) : RecyclerView.ViewHolder(raiz)

    override fun onCreateViewHolder(p: ViewGroup, t: Int): VH {
        val raiz = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutParams = RecyclerView.LayoutParams(-1, -2) }
        val titulo = TextView(act).apply {
            setTextColor(Color.WHITE); textSize = 17f; typeface = Fuente.negrita; letterSpacing = 0.04f; includeFontPadding = false
        }
        val cuenta = TextView(act).apply {
            setTextColor(Estilo.botonJugar); textSize = 12f; typeface = Fuente.negrita; includeFontPadding = false
            setPadding(8.dp(this), 1.dp(this), 8.dp(this), 1.dp(this))
            background = GradientDrawable().apply { cornerRadius = 5f * resources.displayMetrics.density; setColor(0x22000000); setStroke((1.2f * resources.displayMetrics.density).toInt(), Estilo.botonJugar) }
        }
        val cabecera = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(30.dp(this), 8.dp(this), 30.dp(this), 2.dp(this))
        }
        cabecera.addView(titulo)
        cabecera.addView(cuenta, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = 10.dp(p) })
        cabecera.addView(LineaHud(act), LinearLayout.LayoutParams(0, 18.dp(p), 1f).apply { leftMargin = 12.dp(p) })
        val interno = TarjetaAdapter(act)
        val fila = RecyclerView(act).apply {
            layoutManager = LinearLayoutManager(act, LinearLayoutManager.HORIZONTAL, false)
            adapter = interno
            setRecycledViewPool(pool)
            addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                    if (dx != 0 && rv.scrollState != RecyclerView.SCROLL_STATE_IDLE && rv.focusedChild == null) act.seleccionarEnFila(rv)
                }
            })
            clipToPadding = false
            clipChildren = false
            itemAnimator = null
            setPadding(14.dp(this), 6.dp(this), 14.dp(this), 6.dp(this))
        }
        raiz.addView(cabecera)
        raiz.addView(fila, LinearLayout.LayoutParams(-1, -2))
        return VH(raiz, titulo, cuenta, fila, interno)
    }

    override fun getItemCount() = datos.size

    override fun onBindViewHolder(h: VH, pos: Int) {
        val e = datos[pos]
        h.titulo.text = e.titulo.uppercase()
        h.cuenta.text = e.items.size.toString()
        h.cuenta.visibility = if (e.items.size > 1) View.VISIBLE else View.GONE
        h.interno.datos = e.items
        h.interno.notifyDataSetChanged()
    }
}

class TarjetaAdapter(private val act: MainActivity) : RecyclerView.Adapter<TarjetaAdapter.VH>() {
    var datos: List<Item> = emptyList()

    class VH(val raiz: LinearLayout, val tarjeta: FrameLayout, val img: ImageView, val centro: TextView, val titulo: TextView) :
        RecyclerView.ViewHolder(raiz) {
        var idActual = ""
        var item: Item? = null
        fun marcar(sel: String?, animar: Boolean = true) {
            val s = sel == idActual
            val d = raiz.resources.displayMetrics.density
            raiz.animate().cancel()
            val esc = if (s) 1.08f else 1f
            if (animar && raiz.isAttachedToWindow) raiz.animate().scaleX(esc).scaleY(esc).setDuration(140).start() else { raiz.scaleX = esc; raiz.scaleY = esc }
            tarjeta.foreground = Estilo.marcoDe(d, item?.sistema?.color, s)
            tarjeta.elevation = (if (s) 14f else if (Estilo.marco == 4) 10f else 6f) * d
            if (Build.VERSION.SDK_INT >= 28) {
                val brillo = s || Estilo.marco == 4
                tarjeta.outlineSpotShadowColor = if (brillo) Estilo.acento else Color.BLACK
                tarjeta.outlineAmbientShadowColor = if (brillo) Estilo.acento else Color.BLACK
            }
            titulo.setTextColor(if (s) Color.WHITE else 0xB3FFFFFF.toInt())
            titulo.typeface = if (s) Fuente.negrita else Fuente.normal
        }
    }

    override fun onCreateViewHolder(p: ViewGroup, t: Int): VH {
        val raiz = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = RecyclerView.LayoutParams(act.anchoCard().dp(p), -2).apply { setMargins(8.dp(p), 4.dp(p), 8.dp(p), 4.dp(p)) }
            isFocusable = true
            isClickable = true
            if (Build.VERSION.SDK_INT >= 26) defaultFocusHighlightEnabled = false
        }
        val tarjeta = FrameLayout(act).apply {
            clipToOutline = true
            outlineProvider = ViewOutlineProvider.BACKGROUND
            elevation = 6f * resources.displayMetrics.density
        }
        val img = ImageView(act)
        val centro = TextView(act).apply {
            setTextColor(Color.WHITE); textSize = 13f; typeface = Fuente.negrita
            gravity = Gravity.CENTER; setPadding(8.dp(p), 8.dp(p), 8.dp(p), 8.dp(p)); maxLines = 5
        }
        tarjeta.addView(img, FrameLayout.LayoutParams(-1, -1).apply { setMargins(5.dp(p), 5.dp(p), 5.dp(p), 5.dp(p)) })
        tarjeta.addView(centro, FrameLayout.LayoutParams(-1, -1))
        val titulo = TextView(act).apply {
            setTextColor(0xCCFFFFFF.toInt()); textSize = 12f; maxLines = 2; includeFontPadding = false
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(2.dp(p), 7.dp(p), 2.dp(p), 0)
        }
        raiz.addView(tarjeta, LinearLayout.LayoutParams(-1, act.altoCard().dp(p)))
        raiz.addView(titulo, LinearLayout.LayoutParams(-1, -2))
        val vh = VH(raiz, tarjeta, img, centro, titulo)
        raiz.setOnClickListener { (it.tag as? Item)?.let { i -> act.clicTarjeta(i) } }
        raiz.setOnLongClickListener { (it.tag as? Item)?.let { i -> act.menuItem(i) }; true }
        raiz.setOnFocusChangeListener { v, f ->
            if (f) {
                (v.tag as? Item)?.let { act.mostrarHero(it) }
                (v.parent as? RecyclerView)?.let { fila ->
                    val dx = (v.left + v.right) / 2 - fila.width / 2
                    if (dx != 0) fila.smoothScrollBy(dx, 0)
                }
            }
        }
        return vh
    }

    override fun getItemCount() = datos.size

    override fun onBindViewHolder(h: VH, pos: Int) {
        val item = datos[pos]
        h.raiz.tag = item
        h.idActual = item.id
        h.item = item
        // Los iconos de app son cuadrados: tarjeta más ancha para que no se vean estirados
        val ancho = (if (item.tipo == Tipo.APP || item.tipo == Tipo.EMULADOR) act.altoCard() else act.anchoCard()).dp(h.raiz)
        (h.raiz.layoutParams as RecyclerView.LayoutParams).let { if (it.width != ancho) { it.width = ancho; h.raiz.layoutParams = it } }
        h.marcar(act.idSeleccionado(), false)
        h.titulo.text = item.titulo
        h.centro.text = if (item.tipo == Tipo.ACCION) item.titulo else item.titulo
        h.centro.visibility = View.VISIBLE
        h.img.setImageDrawable(null)
        val base = item.sistema?.color ?: 0xFF273056.toInt()
        val radio = Estilo.radioDp * h.raiz.resources.displayMetrics.density
        h.tarjeta.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR, intArrayOf(base, 0xFF0F1428.toInt())
        ).apply { cornerRadius = radio }
        if (item.tipo == Tipo.ACCION) return
        val miId = item.id
        Portadas.cargar(act, item) { p ->
            if (h.idActual != miId || p.bmp == null) return@cargar
            h.centro.visibility = View.GONE
            if (p.esIcono) {
                val c = p.bmp.let { android.graphics.Bitmap.createScaledBitmap(it, 1, 1, true).getPixel(0, 0) }
                val oscuro = Color.rgb((Color.red(c) * 0.45).toInt(), (Color.green(c) * 0.45).toInt(), (Color.blue(c) * 0.45).toInt())
                h.tarjeta.background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR, intArrayOf(Color.rgb((Color.red(c) * 0.8).toInt(), (Color.green(c) * 0.8).toInt(), (Color.blue(c) * 0.8).toInt()), oscuro)
                ).apply { cornerRadius = radio }
                h.img.setPadding(0, 0, 0, 0)
                h.img.scaleType = ImageView.ScaleType.FIT_XY
            } else {
                h.img.setPadding(0, 0, 0, 0)
                val r = p.bmp.width.toFloat() / p.bmp.height
                val rc = act.anchoCard().toFloat() / act.altoCard()
                h.img.scaleType = if (Math.abs(r - rc) / rc < 0.22f) ImageView.ScaleType.FIT_XY else if (r in 0.6f..0.95f) ImageView.ScaleType.CENTER_CROP else ImageView.ScaleType.FIT_CENTER
            }
            h.img.setImageBitmap(p.bmp)
        }
    }
}
