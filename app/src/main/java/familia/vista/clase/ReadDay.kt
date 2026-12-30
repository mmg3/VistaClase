package familia.vista.clase

import android.app.usage.*
import android.content.Context
import java.time.*

internal fun Context.readDay(date: LocalDate): Log {
    val zone = ZoneId.systemDefault()
    val a = date.atStartOfDay(zone).toInstant().toEpochMilli()
    val b = minOf(System.currentTimeMillis(),date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
    val log = Log(a,b)
    val data = (getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager).queryEvents(a-3600000,b)
    val e = UsageEvents.Event()
    val names = mutableMapOf<String,String>()
    while (data != null && data.hasNextEvent()) {
        data.getNextEvent(e)
        when (e.eventType) { 1,2,15,16,26,27 -> Unit; else -> continue }
        val p = e.packageName ?: "Android"
        val name = names.getOrPut(p) {
            runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(p,0)).toString() }.getOrDefault(p)
        }
        log.accept(e.timeStamp,e.eventType,name)
    }
    log.finish()
    return log
}

