package com.sidro.consola

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

/** Dentro de un juego o emulador, "atrás" hay que pulsarlo dos veces para salir. */
class LakraAccesibilidad : AccessibilityService() {
    private var ultimo = 0L
    private var consumirSubida = false

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onKeyEvent(e: KeyEvent): Boolean {
        if (e.keyCode != KeyEvent.KEYCODE_BACK || !Lanzador.enJuego) return false
        if (e.action == KeyEvent.ACTION_UP) {
            val c = consumirSubida
            consumirSubida = false
            return c
        }
        if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) {
            val ahora = SystemClock.uptimeMillis()
            if (ahora - ultimo < 2000) { ultimo = 0; return false }
            ultimo = ahora
            consumirSubida = true
            Toast.makeText(this, "Pulsa atrás otra vez para salir", Toast.LENGTH_SHORT).show()
            return true
        }
        return consumirSubida
    }
}
