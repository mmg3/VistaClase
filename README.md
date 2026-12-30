# Vista Clase

Escanea el QR con la cámara del teléfono para descargar la última versión estable de Android. Si ya estás en el teléfono, toca la imagen o el enlace.

<a href="https://github.com/mmg3/VistaClase/releases/latest/download/VistaClase.apk"><img src="docs/android.png" width="280" alt="Descargar Vista Clase para Android"></a>

[Descargar la APK firmada para Android](https://github.com/mmg3/VistaClase/releases/latest/download/VistaClase.apk)

Vista Clase muestra qué aplicaciones estuvieron en primer plano y a qué hora. Permite consultar hoy y los seis días anteriores sin configurar horarios. La cronología separa los cambios de aplicación de los eventos de pantalla.

## Primer uso

1. En un teléfono con Android 10 o posterior, descarga la APK desde Releases e instálala. Si Android solicita permiso para instalar desde el navegador, puedes revocarlo después.
2. Abre **Acceso a datos de uso**, selecciona Vista Clase y autoriza la consulta. Vuelve a la aplicación.
3. Elige **Anterior**, **Hoy** o **Siguiente**. El día actual termina en el momento de la consulta. Vuelve a pulsar Hoy para actualizar.

## Configuración y privacidad

Por defecto, el informe permanece en el teléfono. La aplicación consulta el historial de Android al abrirse, sin servicio permanente. Usa Internet para consultar y descargar actualizaciones de GitHub. Explica qué datos se consultan a la persona que usa el dispositivo.

- **Contraseña familiar** protege los ajustes y la acción de compartir. El historial sigue visible. Para cambiarla, escribe al menos diez caracteres y repite la clave. Para conservarla, deja ambos campos vacíos.
- **Correo** abre un borrador en el cliente instalado. Guarda el campo vacío para desactivar esta opción.
- **Telegram** abre la aplicación oficial para elegir el destinatario. No requiere un bot.

Revisa el resumen antes de compartirlo. Incluye la fecha, las aplicaciones y los tiempos estimados. La cronología detallada permanece local. La app no lee mensajes, páginas web ni pulsaciones.

Android solo conserva eventos durante unos días. El uso en pantalla dividida, los intervalos sin datos y las diferencias entre fabricantes pueden afectar las estimaciones. Una pantalla encendida no demuestra que alguien estuviera usando el teléfono.

## Desarrollo

Abre la raíz del repositorio en Android Studio. Usa JDK 21, Android SDK 36 y Build Tools 37.0.0. Sincroniza Gradle y ejecuta el módulo app. En Windows también puedes compilar desde PowerShell.

~~~powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:assembleRelease
~~~

Las APK se generan en app/build/outputs/apk. Para distribuir una actualización, firma la variante Release con la misma clave que la instalación anterior. La clave privada se conserva fuera del repositorio. La APK de depuración tiene otra firma.

El código Kotlin está en [Main.kt](app/src/main/java/familia/vista/clase/Main.kt), [Log.kt](app/src/main/java/familia/vista/clase/Log.kt) y [Options.kt](app/src/main/java/familia/vista/clase/Options.kt).

Si Android Lint falla al interpretar la plataforma 37.0, usa un SDK separado con la plataforma 36 y Build Tools 37.0.0. Selecciona ese SDK en Android Studio o configura sdk.dir en local.properties sin subir ese archivo.


## Inicio y actualizaciones

Desde 1.3.0 abre la app una vez después de instalarla y permite las notificaciones. Al reiniciar Android se activa un receptor que muestra un aviso. Tócalo para abrir Vista Clase. Si bloqueas los avisos o fuerzas la detención, es posible que el aviso no aparezca.

Cada nueva apertura consulta el último release público de mmg3/VistaClase. También puedes pulsar Buscar actualizaciones. La consulta no incluye tu historial. La aplicación descarga VistaClase.apk, comprueba su paquete, versión y certificado y ofrece abrir el instalador. Android puede pedir permiso para instalar desde esta fuente y confirmación final. Con el repositorio privado, instala manualmente desde Releases.

Para publicar usa la etiqueta vX.Y.Z, el mismo versionName sin la v, un versionCode superior y la firma original.

Al publicar una versión estable, GitHub Actions regenera el QR con el número de versión y verifica su lectura. Adjunta VistaClase.apk antes de publicar el release. Puedes repetir el proceso desde Actions → Actualizar QR de Android. Los QR impresos siguen apuntando a la última APK.
