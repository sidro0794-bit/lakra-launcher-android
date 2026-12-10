# Lakra Launcher

<p align="center">
  <a href="https://github.com/sidro0794-bit/lakra-launcher-android/releases/latest/download/lakra-launcher.apk">
    <img src="https://img.shields.io/badge/⬇%20Descargar%20APK-Lakra%20Launcher-35E58B?style=for-the-badge&logo=android&logoColor=white" alt="Descargar APK">
  </a>
</p>

**Descarga directa:** [lakra-launcher.apk](https://github.com/sidro0794-bit/lakra-launcher-android/releases/latest/download/lakra-launcher.apk) · [Todas las versiones](https://github.com/sidro0794-bit/lakra-launcher-android/releases)

Launcher de Android al estilo «Big Picture» para móviles y consolas portátiles: reúne en una sola pantalla tus juegos de Android, los juegos de emuladores (con portada y título) y tus aplicaciones. Pensado para jugar con mando y en horizontal.

![Pantalla de inicio](docs/capturas/01-inicio.png)

## Qué hace

- **Dos filas:** «Juegos» (ordenados por último uso) y «Aplicaciones» (con los emuladores).
- **Banner dinámico:** cambia con el juego seleccionado: portada grande, fondo, consola y emulador que lo abre.
- **Detecta tus ROMs** de PS2, PS1, PSP, GameCube, Wii, Nintendo DS/3DS, Switch, Xbox 360, Dreamcast, NES, SNES, N64, Game Boy/Color/Advance, Mega Drive, Master System, Game Gear, Saturn, PC Engine, Atari, Neo Geo Pocket, WonderSwan, Virtual Boy y más. Mira dentro de los `.iso` para saber de qué consola son.
- **Portadas automáticas** (miniaturas de libretro y, si no hay, Wikipedia), con botones **Buscar portada** y **Mi imagen** para poner la tuya (cualquier formato de imagen).
- **Ficha del juego** al pulsar una vez (descripción, horas jugadas, consola, emulador, tamaño). Dos pulsaciones rápidas lo lanzan.
- **Mover y ocultar** juegos y apps, favoritos y menú de opciones (mantener pulsado, o Y/X en el mando).
- **Mando:** cualquier mando, con cruceta, palanca, L1/R1 para saltar de fila y Start para Ajustes.
- **Estilo visual** configurable: temas, color de acento, marcos de portada, tamaño, esquinas, brillo y difuminado.
- **Pantalla inmersiva** que no se cierra con un gesto; se sale con **doble «atrás»**, también dentro de los juegos si activas el servicio de accesibilidad.
- **No molestar** opcional al abrir el launcher.
- Animación de inicio y tipografía propia (Chakra Petch).

| Ficha de un juego | Ajustes |
|---|---|
| ![Ficha](docs/capturas/02-ficha.png) | ![Ajustes](docs/capturas/03-ajustes.png) |

## Juegos comprimidos

Mete tus juegos en la carpeta de juegos (por defecto `Juegos/` en el almacenamiento; se puede cambiar en **Ajustes → Carpeta de juegos**). En un móvil nuevo el launcher crea esa carpeta, con una subcarpeta por consola, y lo avisa en la primera apertura.

Al pulsar **Ajustes → Buscar juegos de emuladores otra vez**:

- Los `.iso`, `.chd`, `.rvz`, `.wbfs`, `.nsp`… se añaden directamente.
- Los comprimidos **nuevos** (`.zip`, `.7z`, `.rar`, `.tar`, `.tar.gz`) se descomprimen con una **barra de progreso** y se borran después. Lo que ya está descomprimido no se toca.
- Se usa 7-Zip nativo para `.7z` y `.rar` (incluido RAR5): unos 35 MB/s.
- Si detecta juegos de una consola y **no tienes emulador**, te dice cuál necesitas y te lleva a su página de descarga.

![Descomprimiendo](docs/capturas/04-descompresion.png)

## Emuladores compatibles

Un emulador por consola, sin intermediarios:

| Consola | Emulador |
|---|---|
| PS2 | NetherSX2 / AetherSX2, Play! |
| PS1 | DuckStation |
| PSP | PPSSPP |
| GameCube / Wii | Dolphin |
| Nintendo DS | DraStic, melonDS, NooDS |
| 3DS | Lime3DS, Citra |
| Switch | Eden, Yuzu y compatibles |
| Xbox 360 | Xenolith |
| Dreamcast | Flycast, Redream |
| NES / SNES / N64 | NES.emu, Snes9x EX+, Mupen64Plus FZ |
| Game Boy / Color / Advance | GBC.emu, Pizza Boy GBA, John GBA |
| Mega Drive, Master System, Game Gear, Mega CD | MD.emu |
| Saturn / PC Engine / Atari 2600 / Arcade | Yaba Sanshiro 2, PCE.emu, 2600.emu, MAME4droid |

Si falta el de una consola, el launcher te lleva a su página de Google Play o a su web oficial.

## Instalación

1. Descarga el [APK](https://github.com/sidro0794-bit/lakra-launcher-android/releases/latest/download/lakra-launcher.apk) en tu Android (8.0 o superior) e instálalo (permite «instalar apps desconocidas» para tu navegador o gestor de archivos).
   - Si **Play Protect** lo bloquea («Aplicación bloqueada»): pulsa **Más detalles → Instalar de todos modos**. Sale porque el APK no viene de Google Play y la app pide acceso a todos los archivos y a accesibilidad. Si no aparece esa opción, abre Play Store → tu perfil → **Play Protect** → ⚙ y desactiva «Analizar aplicaciones con Play Protect» mientras instalas.
2. Ábrelo y concede el **permiso de acceso a todos los archivos**, para que pueda encontrar tus juegos.
3. En **Ajustes → Elegir Lakra Launcher como pantalla de inicio**, márcalo como launcher predeterminado.
4. Opcional: **Ajustes → Activar doble atrás en juegos (accesibilidad)** para salir de los juegos con doble «atrás».

> Este proyecto no incluye juegos, BIOS ni claves. Usa solo copias de juegos que hayas obtenido legalmente.

## Compilar

Requisitos: Android Studio (o JDK 17) y el SDK de Android 36.

```powershell
./gradlew.bat assembleDebug      # en Linux/Mac: ./gradlew assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/app-debug.apk`.

Tecnologías: Kotlin, vistas nativas de Android (RecyclerView), 7-Zip-JBinding (7z/rar), commons-compress y junrar como respaldo.

## Límites conocidos

- Los `.7z` protegidos con contraseña no se descomprimen.
- La descompresión depende de la CPU del móvil: un `.7z` de varios GB puede tardar unos minutos.
- La salida con doble «atrás» dentro de los juegos requiere activar a mano el servicio de accesibilidad.

## Créditos

- Tipografía [Chakra Petch](https://fonts.google.com/specimen/Chakra+Petch) (SIL Open Font License 1.1).
- Portadas: [libretro-thumbnails](https://github.com/libretro-thumbnails) y Wikipedia.
