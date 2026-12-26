# JarvisPhone

Asistente para el móvil (Android) que se controla por voz: abrir apps, llamar a
contactos, WhatsApp (con envío automático vía servicio de accesibilidad), SMS y
ajustes. Funciona en el propio móvil, sin depender del Mac.

## Compilar sin ordenador (en la nube)

Este repo compila solo en **GitHub Actions**. Cada vez que hay un cambio en `main`,
se genera el **APK** y se publica en la pestaña **Releases**.

1. Ve a la pestaña **Actions** del repo → espera a que termine "Compilar APK" (verde).
2. Ve a **Releases** → descarga `app-debug.apk` en el móvil.
3. Instálalo (permite "instalar apps de orígenes desconocidos").
4. Abre la app, concede los permisos (micrófono, teléfono, contactos, SMS).
5. Para el envío automático de WhatsApp: Ajustes del móvil → **Accesibilidad** →
   **JarvisPhone** → activar.

## Editar desde el móvil
Abre cualquier archivo en GitHub (web o app), toca el lápiz ✏️, cambia y confirma.
Se recompila solo y aparece un APK nuevo en Releases.

## Órdenes de ejemplo
«abre instagram» · «llama a mamá» · «whatsapp a juan: hola qué tal» ·
«manda un sms a ana: voy de camino» · «linterna» · «sube el volumen»
