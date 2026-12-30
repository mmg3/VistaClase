package familia.vista.clase

import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import java.net.URL
import java.io.File
import kotlin.concurrent.thread
import org.json.JSONObject

class Boot : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (!manager.areNotificationsEnabled()) return
        manager.createNotificationChannel(NotificationChannel("start","Inicio de Vista Clase",NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(context,0,Intent(context,Main::class.java),PendingIntent.FLAG_IMMUTABLE)
        val notice = Notification.Builder(context,"start").setSmallIcon(R.drawable.icon)
            .setContentTitle("Vista Clase").setContentText("Toca para consultar el uso y buscar actualizaciones.")
            .setContentIntent(open).setAutoCancel(true).build()
        manager.notify(1,notice)
    }
}

class Updates(private val a: Activity) {
    private var checked = false
    private var busy = false
    private var pending: File? = null
    private fun toast(s: String) = Toast.makeText(a,s,Toast.LENGTH_LONG).show()
    private fun download(url: String, limit: Int): ByteArray {
        val c = URL(url).openConnection()
        c.connectTimeout = 10000
        c.readTimeout = 30000
        c.setRequestProperty("User-Agent","VistaClase")
        return c.getInputStream().use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buf = ByteArray(16384)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                require(output.size()+n <= limit)
                output.write(buf,0,n)
            }
            output.toByteArray()
        }
    }
    private fun install(file: File) {
        if (!a.packageManager.canRequestPackageInstalls()) {
            pending = file
            a.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:"+a.packageName)))
            return
        }
        val uri = FileProvider.getUriForFile(a,a.packageName+".files",file)
        a.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
    fun check(manual: Boolean = false) {
        pending?.let {
            pending = null
            if (a.packageManager.canRequestPackageInstalls()) runCatching { install(it) }.onFailure { toast("No se pudo abrir el instalador.") }
            return
        }
        if (busy || (checked && !manual)) return
        checked = true
        busy = true
        thread {
            val result = runCatching {
                val json = JSONObject(String(download("https://api.github.com/repos/mmg3/VistaClase/releases/latest",1048576)))
                val tag = json.getString("tag_name")
                require(tag.matches(Regex("v[0-9]+[.][0-9]+[.][0-9]+")))
                val pm = a.packageManager
                val flags = PackageManager.GET_SIGNING_CERTIFICATES
                val current = pm.getPackageInfo(a.packageName,flags)
                val version = tag.drop(1).split(".").map { it.toInt() }
                val old = current.versionName!!.split(".").map { it.toInt() }
                if ((0..2).firstOrNull { version[it]!=old[it] }?.let { version[it]>old[it] } != true) return@runCatching null
                val file = File(File(a.cacheDir,"updates").apply { mkdirs() },"$tag.apk")
                file.writeBytes(download("https://github.com/mmg3/VistaClase/releases/download/$tag/VistaClase.apk",33554432))
                val next = requireNotNull(pm.getPackageArchiveInfo(file.path,flags))
                require(next.packageName==a.packageName && next.longVersionCode>current.longVersionCode && next.versionName==tag.drop(1))
                require(next.signingInfo!!.apkContentsSigners.contentEquals(current.signingInfo!!.apkContentsSigners))
                file
            }
            a.runOnUiThread {
                busy = false
                if (a.isFinishing || a.isDestroyed || !a.hasWindowFocus()) return@runOnUiThread
                val file = result.getOrNull()
                if (file != null) AlertDialog.Builder(a).setTitle("Actualizar Vista Clase")
                    .setMessage("Versión verificada ${file.nameWithoutExtension}. Android pedirá confirmar la instalación.")
                    .setNegativeButton("Después",null).setPositiveButton("Instalar") { _,_ ->
                        runCatching { install(file) }.onFailure { toast("No se pudo abrir el instalador.") }
                    }.show()
                else if (manual) toast(if (result.isSuccess) "Ya tienes la última versión." else "No se pudo verificar la actualización en GitHub.")
            }
        }
    }
}
