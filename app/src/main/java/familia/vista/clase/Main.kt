package familia.vista.clase

import android.app.*
import android.app.usage.*
import android.os.*
import android.content.*
import android.provider.Settings
import android.view.WindowInsets
import android.widget.*
import java.time.*
import kotlin.concurrent.thread

class Main : Activity() {
    private lateinit var root: LinearLayout
    private var offset = 0
    private var generation = 0
    private val settings by lazy { Options(this) }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        offset = state?.getInt("day") ?: 0
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xfff3f7f6.toInt())
            val pad = (18 * resources.displayMetrics.density).toInt()
            setPadding(pad,pad,pad,pad)
        }
        setContentView(ScrollView(this).apply {
            addView(root)
            if (Build.VERSION.SDK_INT >= 35) setOnApplyWindowInsetsListener { v,i ->
                val x = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                v.setPadding(x.left,x.top,x.right,x.bottom)
                i
            }
        })
    }

    override fun onSaveInstanceState(out: Bundle) {
        out.putInt("day",offset)
        super.onSaveInstanceState(out)
    }
    private val updates by lazy { Updates(this) }
    override fun onResume() { super.onResume(); draw(); updates.check() }
    override fun onPause() { generation++; super.onPause() }

    private fun label(value: String, size: Float = 16f) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(0xff153948.toInt())
        setPadding(0,16,0,16)
        root.addView(this)
    }

    private fun button(title: String, parent: LinearLayout = root, action: () -> Unit) {
        val b = Button(this).apply {
            text = title
            isAllCaps = false
            setOnClickListener { action() }
        }
        parent.addView(b, LinearLayout.LayoutParams(if (parent === root) -1 else 0,-2,1f))
    }

    private fun draw() {
        val id = ++generation
        val date = LocalDate.now().minusDays(offset.toLong())
        root.removeAllViews()
        label("VISTA CLASE   /   $date",22f)
        val nav = LinearLayout(this)
        root.addView(nav)
        button("Anterior",nav) { if (offset < 6) { offset++; draw() } }
        button("Hoy",nav) { offset = 0; draw() }
        button("Siguiente",nav) { if (offset > 0) { offset--; draw() } }
        button("Configuración") { settings.open { draw() } }
        label(settings.status())
        button("Buscar actualizaciones") { updates.check(true) }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != 0)
            button("Permitir aviso al reiniciar") { requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),42) }
        button("Acceso a datos de uso") {
            try { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
            catch (_: ActivityNotFoundException) { label("Busca Acceso de uso en Ajustes.") }
        }
        val ops = getSystemService(APP_OPS_SERVICE) as AppOpsManager
        if (ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),packageName) != AppOpsManager.MODE_ALLOWED) {
            label("Autoriza Vista Clase para consultar el historial de aplicaciones y horas de Android. Puedes revocar el permiso en el mismo menú.")
            return
        }
        val loading = label("Consultando el historial…")
        thread {
            val data = runCatching { readDay(date) }.getOrNull()
            runOnUiThread {
                if (generation != id) return@runOnUiThread
                root.removeView(loading)
                if (data == null) label("No se pudo consultar el historial.")
                else render(date,data)
            }
        }
    }

    private fun readDay(date: LocalDate): Log {
        val zone = ZoneId.systemDefault()
        val a = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val b = minOf(System.currentTimeMillis(),date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
        val log = Log(a,b)
        val data = (getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager).queryEvents(a-3600000,b)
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

    private fun render(date: LocalDate, log: Log) {
        if (log.events == 0 && log.total == 0L && log.interactive == 0L) {
            label("Sin datos. El historial de Android puede estar incompleto.")
            return
        }
        val metrics = "Apps visibles · ${log.span(log.total)}\nPantalla interactiva · ${log.span(log.interactive)}"
        label(metrics,20f)
        val note = "Estimaciones parciales. La pantalla activa no demuestra distracción."
        label(note)
        val apps = log.sums.entries.sortedByDescending { it.value }.joinToString("\n") { "${it.key} · ${log.span(it.value)}" }
        val report = "Vista Clase · $date\n$metrics\n$note\n$apps"
        if (settings.enabled()) button("Revisar y compartir resumen") { settings.share(report) }
        label("Por aplicación",20f)
        label(apps)
        label("Cronología local",20f)
        label(log.lines.sorted().joinToString("\n"),14f)
    }
}
