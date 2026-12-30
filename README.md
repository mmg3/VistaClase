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

Los informes diarios están desactivados al instalar o actualizar desde 1.3. La consulta de actualizaciones usa GitHub. Para activar los informes explica primero qué se comparte y con quién. Autoriza las notificaciones y el acceso de uso.

### 1. Informes diarios

En Configuración elige un canal y una hora local. El primer informe corresponde a ayer y puede salir al guardar si ya pasó la hora. Incluye aplicaciones, duración estimada y cronología de pantalla y uso. Comprueba el destino antes de autorizar. Los datos pasan por el proveedor elegido y las copias enviadas no se eliminan automáticamente.

- **Telegram**. Crea un bot exclusivo con [BotFather](https://t.me/BotFather), abre un chat privado con él y envíale un mensaje. Identifica el valor message.chat.id de ese mensaje mediante getUpdates de la API del bot en un cliente de confianza. Introduce el ID numérico y el token del bot. Recibirás un archivo TXT.
- **Correo**. Configura un dominio en [Resend](https://resend.com/), crea una clave API con permiso de solo envío para ese dominio y escribe el destinatario y el remitente verificado. El informe llega en el cuerpo del correo. No introduzcas tu contraseña de correo.
- **Desactivados**. Guarda para cancelar la tarea y retirar del dispositivo la credencial guardada. Un envío ya iniciado podría completarse.

Vista Clase cifra la credencial con Android Keystore. El teléfono muestra un aviso y el último envío aceptado por el proveedor. Esto no garantiza la recepción. Si bloqueas las notificaciones, se suspenden los envíos. WorkManager comprueba la hora aproximadamente cada 15 minutos cuando hay red, incluso tras cerrar normalmente la ventana. Android puede retrasar la tarea por ahorro de batería, y forzar la detención impide su ejecución hasta volver a abrir la app. Se reintentan errores y se recuperan hasta seis días anteriores si Android conserva los eventos. Un corte al confirmar el envío podría duplicar un informe.

### 2. Compartir manualmente

El correo abre un borrador y Telegram abre la aplicación oficial. Revisa el resumen antes de compartirlo. Este modo omite la cronología y no necesita un bot ni clave API.

### 3. Contraseña familiar

Clave opcional de Vista Clase para proteger los ajustes y el envío manual. El historial sigue visible. Usa al menos diez caracteres y repite la clave. Deja ambos campos vacíos para conservar la actual. No es una contraseña de Telegram ni del correo. La app no lee mensajes, páginas web ni pulsaciones.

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
