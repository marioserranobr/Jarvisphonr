/*
 * Acciones.kt — Interpreta la orden y ejecuta lo que Android permite en el móvil.
 *
 * Formatos de voz admitidos (ejemplos):
 *   "abre instagram"
 *   "llama a mamá"
 *   "whatsapp a juan: hola, ¿cómo estás?"        (o "whatsapp a juan que llego tarde")
 *   "manda un sms a ana: voy de camino"
 *   "activa el wifi" / "bluetooth" / "linterna" / "sube el volumen"
 *
 * Nota: para WhatsApp abre el chat con el texto puesto y el servicio de
 * accesibilidad pulsa "Enviar". Hay que activar ese servicio en Ajustes →
 * Accesibilidad → JarvisPhone. Es la parte más frágil (depende de WhatsApp).
 */

package com.example.jarvisphone

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.provider.Settings
import android.telephony.SmsManager

object Acciones {
    @Volatile
    private var torch = false

    fun ejecutar(ctx: Context, textoBruto: String): String {
        val t = textoBruto.lowercase().trim()
        return try {
            when {
                t.contains("whatsapp") -> whatsapp(ctx, t)
                t.contains("sms") || t.contains("mensaje de texto") ->
                    sms(ctx, quitar(t, listOf("manda un sms a", "envía un sms a", "envia un sms a",
                        "sms a", "mensaje de texto a", "sms")))
                t.startsWith("llama") || t.startsWith("llamar") || t.contains("llama a") ->
                    llamar(ctx, quitar(t, listOf("llamar a", "llama a", "llamar", "llama")))
                t.startsWith("abre") || t.startsWith("abrir") ->
                    abrirApp(ctx, quitar(t, listOf("abre la aplicación", "abre la app",
                        "abrir la app", "abrir", "abre")))
                t.contains("wifi") || t.contains("wi-fi") -> ajusteWifi(ctx)
                t.contains("bluetooth") -> ajusteBluetooth(ctx)
                t.contains("linterna") || t.contains("flash") -> linterna(ctx)
                t.contains("volumen") && (t.contains("sube") || t.contains("subir")) -> volumen(ctx, true)
                t.contains("volumen") && (t.contains("baja") || t.contains("bajar")) -> volumen(ctx, false)
                else -> "No entendí la orden: $textoBruto"
            }
        } catch (e: SecurityException) {
            "Me falta un permiso para eso, señor. Actívalo en Ajustes."
        } catch (e: Exception) {
            "No pude hacerlo: ${e.message}"
        }
    }

    // --- Abrir apps ---
    private fun abrirApp(ctx: Context, nombre: String): String {
        if (nombre.isBlank()) return "¿Qué aplicación abro, señor?"
        val pm = ctx.packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(main, 0)
        val objetivo = apps.firstOrNull {
            it.loadLabel(pm).toString().lowercase().contains(nombre)
        } ?: return "No encontré la app «$nombre»."
        val lanzar = pm.getLaunchIntentForPackage(objetivo.activityInfo.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) ?: return "No pude abrir «$nombre»."
        ctx.startActivity(lanzar)
        return "Abriendo ${objetivo.loadLabel(pm)}."
    }

    // --- Llamar ---
    private fun llamar(ctx: Context, nombre: String): String {
        if (nombre.isBlank()) return "¿A quién llamo, señor?"
        val c = buscarContacto(ctx, nombre) ?: return "No encontré a «$nombre» en tus contactos."
        val i = Intent(Intent.ACTION_CALL, Uri.parse("tel:${c.first}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
        return "Llamando a ${c.second}."
    }

    // --- WhatsApp ---
    private fun whatsapp(ctx: Context, t: String): String {
        val resto = quitar(t, listOf("manda un whatsapp a", "envía un whatsapp a",
            "envia un whatsapp a", "whatsapp a", "whatsapp"))
        val (nombre, mensaje) = partir(resto)
        if (nombre.isBlank()) return "¿A quién mando el WhatsApp, señor?"
        val c = buscarContacto(ctx, nombre) ?: return "No encontré a «$nombre»."
        val num = c.first.replace(Regex("[^0-9+]"), "")
        val uri = Uri.parse("https://api.whatsapp.com/send?phone=$num&text=${Uri.encode(mensaje)}")
        val i = Intent(Intent.ACTION_VIEW, uri).setPackage("com.whatsapp")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        JarvisAccessibilityService.autoEnviar = mensaje.isNotBlank()
        return try {
            ctx.startActivity(i)
            if (mensaje.isBlank()) "Abriendo WhatsApp con ${c.second}."
            else "Enviando WhatsApp a ${c.second}."
        } catch (e: Exception) {
            JarvisAccessibilityService.autoEnviar = false
            "No pude abrir WhatsApp. ¿Está instalado?"
        }
    }

    // --- SMS ---
    private fun sms(ctx: Context, resto: String): String {
        val (nombre, mensaje) = partir(resto)
        if (nombre.isBlank() || mensaje.isBlank()) return "Dime a quién y qué mensaje, señor."
        val c = buscarContacto(ctx, nombre) ?: return "No encontré a «$nombre»."
        val sms = ctx.getSystemService(SmsManager::class.java) ?: SmsManager.getDefault()
        sms.sendTextMessage(c.first, null, mensaje, null, null)
        return "SMS enviado a ${c.second}."
    }

    // --- Ajustes ---
    private fun ajusteWifi(ctx: Context): String {
        val i = if (Build.VERSION.SDK_INT >= 29) Intent(Settings.Panel.ACTION_WIFI)
        else Intent(Settings.ACTION_WIFI_SETTINGS)
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
        return "Abro los ajustes de Wi-Fi (Android no deja activarlo solo)."
    }

    private fun ajusteBluetooth(ctx: Context): String {
        ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return "Abro los ajustes de Bluetooth."
    }

    private fun linterna(ctx: Context): String {
        val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = cm.cameraIdList.firstOrNull {
            cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return "Tu móvil no tiene linterna."
        torch = !torch
        cm.setTorchMode(id, torch)
        return if (torch) "Linterna encendida." else "Linterna apagada."
    }

    private fun volumen(ctx: Context, subir: Boolean): String {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            if (subir) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
            AudioManager.FLAG_SHOW_UI
        )
        return if (subir) "Subiendo el volumen." else "Bajando el volumen."
    }

    // --- Utilidades ---
    /** Busca un contacto por nombre. Devuelve (número, nombre) o null. */
    private fun buscarContacto(ctx: Context, nombre: String): Pair<String, String>? {
        val cur = ctx.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
            ),
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
            arrayOf("%$nombre%"),
            null
        ) ?: return null
        cur.use {
            if (it.moveToFirst()) return it.getString(0) to (it.getString(1) ?: nombre)
        }
        return null
    }

    /** Quita el primer prefijo que aparezca y devuelve el resto. */
    private fun quitar(t: String, prefijos: List<String>): String {
        for (p in prefijos) if (t.startsWith(p)) return t.removePrefix(p).trim()
        for (p in prefijos) {
            val i = t.indexOf(p)
            if (i >= 0) return t.substring(i + p.length).trim()
        }
        return t.trim()
    }

    /** Separa "nombre" y "mensaje" por ':', ' que ', ' diciendo ', o por la 1ª palabra. */
    private fun partir(resto: String): Pair<String, String> {
        val r = resto.trim()
        for (sep in listOf(":", " diciendo ", " que diga ", " que ")) {
            val i = r.indexOf(sep)
            if (i > 0) return r.substring(0, i).trim() to r.substring(i + sep.length).trim()
        }
        val partes = r.split(" ", limit = 2)
        return if (partes.size == 2) partes[0].trim() to partes[1].trim() else r to ""
    }
}
