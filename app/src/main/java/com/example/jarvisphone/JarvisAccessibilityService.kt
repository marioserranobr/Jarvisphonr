/*
 * JarvisAccessibilityService.kt — Pulsa "Enviar" en WhatsApp automáticamente.
 *
 * Cuando Acciones abre un chat de WhatsApp con el texto ya puesto, activa
 * 'autoEnviar'. Este servicio, al ver la pantalla de WhatsApp, busca el botón de
 * enviar y lo pulsa. Hay que activarlo a mano en Ajustes → Accesibilidad.
 *
 * Es la parte frágil del sistema: si WhatsApp cambia su diseño, hay que ajustar
 * el id del botón ('com.whatsapp:id/send') o la descripción ('enviar'/'send').
 */

package com.example.jarvisphone

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class JarvisAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var autoEnviar = false
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!autoEnviar) return
        if (event?.packageName != "com.whatsapp") return
        val raiz = rootInActiveWindow ?: return

        val porId = raiz.findAccessibilityNodeInfosByViewId("com.whatsapp:id/send")
        val boton = porId?.firstOrNull { it.isVisibleToUser }
            ?: buscarPorDescripcion(raiz, listOf("enviar", "send"))

        if (boton != null) {
            boton.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            autoEnviar = false
        }
    }

    override fun onInterrupt() {}

    private fun buscarPorDescripcion(
        nodo: AccessibilityNodeInfo,
        textos: List<String>
    ): AccessibilityNodeInfo? {
        val d = nodo.contentDescription?.toString()?.lowercase()
        if (d != null && nodo.isClickable && textos.any { d.contains(it) }) return nodo
        for (i in 0 until nodo.childCount) {
            val hijo = nodo.getChild(i) ?: continue
            val r = buscarPorDescripcion(hijo, textos)
            if (r != null) return r
        }
        return null
    }
}
