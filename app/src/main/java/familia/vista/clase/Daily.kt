package familia.vista.clase

import android.app.*
import android.content.Context
import android.security.keystore.*
import android.util.Base64
import androidx.work.*
import org.json.*
import java.net.URL
import java.security.KeyStore
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec
import javax.net.ssl.HttpsURLConnection

object Daily {
    private const val channel = "daily"
    private const val alias = "vista.daily"
    fun prefs(c: Context) = c.getSharedPreferences("daily",0)
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return store.getKey(alias,null) as? SecretKey ?: KeyGenerator.getInstance("AES","AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build())
            generateKey()
        }
    }
    fun protect(value: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key())
        return Base64.encodeToString(cipher.iv + cipher.doFinal(value.toByteArray()),Base64.NO_WRAP)
    }
    fun reveal(value: String): String {
        val bytes = Base64.decode(value,Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes,0,12))
        return String(cipher.doFinal(bytes,12,bytes.size-12))
    }
    fun notices(c: Context): Boolean {
        val manager = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(NotificationChannel(channel,"Supervisión familiar",NotificationManager.IMPORTANCE_DEFAULT))
        return manager.areNotificationsEnabled() && manager.getNotificationChannel(channel).importance > 0
    }
    fun status(c: Context): String {
        val p = prefs(c)
        val mode = p.getString("mode","")
        if (mode.isNullOrEmpty()) return "Informes diarios desactivados"
        val state = if (notices(c)) p.getString("state","Programado") else "Pausado · habilita las notificaciones"
        return "Supervisión diaria · $mode · ${p.getString("time","")} aprox.\nDestino: ${p.getString("to","")}\n$state\nÚltimo envío aceptado: ${p.getString("last","pendiente")}"
    }
    fun notify(c: Context, message: String) {
        val manager = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val pi = PendingIntent.getActivity(c,1,android.content.Intent(c,Main::class.java),PendingIntent.FLAG_IMMUTABLE)
        manager.notify(2,Notification.Builder(c,channel).setSmallIcon(R.drawable.icon)
            .setContentTitle("Vista Clase · Supervisión familiar").setContentText(message)
            .setStyle(Notification.BigTextStyle().bigText(message)).setContentIntent(pi).setOngoing(true).build())
    }
    fun schedule(c: Context) {
        val manager = WorkManager.getInstance(c)
        if (prefs(c).getString("mode","").isNullOrEmpty()) {
            manager.cancelUniqueWork(channel)
            (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(2)
            return
        }
        val job = PeriodicWorkRequest.Builder(ReportWorker::class.java,15,TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,15,TimeUnit.MINUTES).build()
        manager.enqueueUniquePeriodicWork(channel,ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,job)
        notify(c,status(c))
    }
}

class ReportWorker(private val c: Context, params: WorkerParameters): Worker(c,params) {
    private val prefs = Daily.prefs(c)
    override fun doWork(): Result {
        val mode = prefs.getString("mode","").orEmpty()
        if (mode.isEmpty()) return Result.success()
        val revision = prefs.getLong("revision",0)
        val now = LocalDateTime.now()
        val date = LocalDate.parse(prefs.getString("next",now.toLocalDate().toString()))
        val day = dueDay(now,date,LocalTime.parse(prefs.getString("time","08:00")))
        if (day == null) return Result.success()
        val dest = prefs.getString("to","").orEmpty()
        fun active() = !isStopped && revision == prefs.getLong("revision",0) && Daily.notices(c)
        if (!active()) return Result.success()
        var error = "Revisa el acceso a datos de uso"
        try {
            val ops = c.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            check(ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),c.packageName)==AppOpsManager.MODE_ALLOWED)

            val log = c.readDay(day)
            val title = "Vista Clase · $day"
            val report = buildString {
                appendLine(title)
                appendLine("Uso estimado · ${log.span(log.total)} · Pantalla interactiva · ${log.span(log.interactive)}")
                if (log.events == 0) appendLine("Sin eventos. Android puede haber eliminado el historial.")
                log.sums.entries.sortedByDescending { it.value }.forEach { appendLine("${it.key} · ${log.span(it.value)}") }
                appendLine("\nCronología local")
                log.lines.sorted().forEach { appendLine(it) }
            }
            error = "Revisa las credenciales de $mode"
            val token = Daily.reveal(prefs.getString("secret","").orEmpty())
            if (!active()) return Result.success()
            Daily.notify(c,"Enviando aplicaciones, horarios y tiempos de $day por $mode a $dest")
            val tg = mode=="Telegram"
            val url = if (tg) "https://api.telegram.org/bot$token/sendDocument" else "https://api.resend.com/emails"
            val conn = URL(url).openConnection() as HttpsURLConnection
            try {
                conn.instanceFollowRedirects=false
                conn.connectTimeout=15000
                conn.readTimeout=30000
                conn.requestMethod="POST"
                conn.doOutput=true
                val body = if (tg) {
                    val b = java.util.UUID.randomUUID().toString()
                    conn.setRequestProperty("Content-Type","multipart/form-data; boundary=$b")
                    "--$b\r\nContent-Disposition: form-data; name=\"chat_id\"\r\n\r\n$dest\r\n--$b\r\nContent-Disposition: form-data; name=\"document\"; filename=\"VistaClase-$day.txt\"\r\nContent-Type: text/plain; charset=utf-8\r\n\r\n$report\r\n--$b--\r\n"
                } else {
                    conn.setRequestProperty("Authorization","Bearer $token")
                    conn.setRequestProperty("Idempotency-Key","vista-$revision-$day")
                    conn.setRequestProperty("Content-Type","application/json")
                    JSONObject().put("from",prefs.getString("from","")).put("to",JSONArray().put(dest))
                        .put("subject",title).put("text",report).toString()
                }
                error = "Error de conexión con $mode"
                if (!active()) return Result.success()
                conn.outputStream.use { it.write(body.toByteArray()) }
                val code = conn.responseCode
                error = "$mode · HTTP $code · Revisa destino y credenciales"
                check(code in 200..299)
                val result = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                check(if (tg) result.optBoolean("ok") else result.optString("id").isNotBlank())
            } finally { conn.disconnect() }
            if (revision == prefs.getLong("revision",0)) {
                val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                prefs.edit().putString("last","$stamp · informe $day").putString("state","Programado")
                    .putString("next",day.plusDays(1).toString()).commit()
                Daily.notify(c,"Informe $day aceptado por $mode · $dest · $stamp")
            }
            return Result.success()
        } catch (_: Exception) {
            if (active()) {
                prefs.edit().putString("state","$error · Reintento pendiente").apply()
                Daily.notify(c,"$error · Reintento pendiente")
            }
            return Result.retry()
        }
    }
}

