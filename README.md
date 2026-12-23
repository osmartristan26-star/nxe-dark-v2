# NXE Dark para TCL (Android TV 11), versión 2.0

Pantalla principal con la disposición del dashboard del Xbox 360 de 2011 (pestañas arriba, mosaicos debajo),
verde Xbox y verde neón, widget de Spotify, mando Bluetooth y salvapantallas "Cielo de Toluca".
Paquete: `com.nxedark.tv`. Versiones: AGP 8.5.2, Gradle 8.7, Kotlin 1.9.24, JDK 17,
compileSdk 34, minSdk 26, targetSdk 30.
Permisos: `QUERY_ALL_PACKAGES` (listar apps) e `INTERNET` (solo para bajar la portada si Spotify la da como enlace).

## 1. Compilar (igual que antes)
Sube el contenido de la carpeta a tu repositorio de GitHub (reemplaza los archivos), ejecuta
Actions > Build APK > Run workflow y descarga `nxe-dark-apk` (`app-debug.apk`).

## 2. Instalar
    .\adb connect 192.168.1.13:5555
    .\adb install -r app-debug.apk
    .\adb shell am start -n com.nxedark.tv/.LauncherActivity

## 3. Widget de Spotify (una sola vez)
Android exige el permiso "acceso a notificaciones" para leer la canción. Se concede con:

    .\adb shell cmd notification allow_listener com.nxedark.tv/com.nxedark.tv.MediaListenerService
    .\adb shell settings get secure enabled_notification_listeners

La segunda línea debe mostrar `com.nxedark.tv/...MediaListenerService`.
Abre Spotify, pon una canción y vuelve al inicio: el mosaico grande muestra portada, canción y artista.
OK sobre el mosaico = pausa/play. Mantener OK = abrir Spotify.
Si no aparece nada, con la canción sonando ejecuta esto y mándame el resultado:

    .\adb shell dumpsys media_session | Select-String -Pattern "spotify" -Context 0,8

## 4. Mando Bluetooth genérico
Empareja el mando en la pestaña sistema > "Bluetooth y mandos" (o Configuración del TV, modo emparejamiento del mando).

| Mando | Acción |
|---|---|
| Cruceta / palanca izquierda | mover |
| A | seleccionar |
| B | atrás |
| X | añadir o quitar de inicio (sobre una app) |
| Y | Spotify pausa/play |
| L1 / R1 | cambiar de pestaña |
| L2 / R2 | canción anterior / siguiente |
| Start | ir a inicio |

Los botones pueden variar según el mando. Si alguno no responde, dime el modelo.

## 5. Salvapantallas
    .\adb shell am start -n com.nxedark.tv/.SkyPreviewActivity
    .\adb shell settings put secure screensaver_components com.nxedark.tv/.SkyDreamService

Volver al de Google:

    .\adb shell settings put secure screensaver_components com.google.android.backdrop/.Backdrop

## 6. Hacerlo la pantalla principal (probar primero con el paso 2)
0. Comprueba que ADB sobrevive a un reinicio: `.\adb reboot`, espera, `.\adb connect 192.168.1.13:5555`.
   Si no vuelve a conectar, NO sigas con este paso.
1. `.\adb shell cmd role add-role-holder --user 0 android.app.role.HOME com.nxedark.tv`
2. Si da error: `.\adb shell cmd package set-home-activity com.nxedark.tv/.LauncherActivity`
3. Comprueba: `.\adb shell cmd package resolve-activity -a android.intent.action.MAIN -c android.intent.category.HOME`
   (debe aparecer `com.nxedark.tv`). Pulsa Inicio en el TV.
4. Solo si el botón Inicio sigue yendo al de Google: `.\adb shell pm disable-user --user 0 com.google.android.tvlauncher`
   (con eso el mosaico "Launcher original de Google" deja de funcionar hasta reactivarlo).

Para volver atrás:

    .\adb shell pm enable com.google.android.tvlauncher
    .\adb shell cmd role add-role-holder --user 0 android.app.role.HOME com.google.android.tvlauncher
    .\adb uninstall com.nxedark.tv

## Notas
- Inicio muestra tus 4 primeras apps favoritas. Mantén OK (o pulsa X) sobre una app para añadirla.
- La hora usa UTC-6 fijo (Toluca no tiene horario de verano).
- El fondo es el cielo de Toluca oscurecido.
- ENTRADAS depende del firmware TCL: si no abre HDMI directo, abre la app de TV.
- Sin logotipos, fuentes ni sonidos de Microsoft.
