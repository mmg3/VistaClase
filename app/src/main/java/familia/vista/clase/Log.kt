package familia.vista.clase

import java.time.*
import java.time.format.DateTimeFormatter

class Log(val from: Long, val to: Long) {
    private var since = 0L
    private var screen = -1L
    private var current: String? = null
    @JvmField var total = 0L
    @JvmField var interactive = 0L
    @JvmField var events = 0
    @JvmField val lines = mutableListOf<String>()
    @JvmField val sums = mutableMapOf<String, Long>()
    private val zone = ZoneId.systemDefault()
    private val fmt = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(zone)
    private fun clock(t: Long) = fmt.format(Instant.ofEpochMilli(t))
    fun span(t: Long) = "${t/60000} min ${t/1000%60} s"

    private fun close(t: Long) {
        val app = current ?: return
        current = null
        val a = maxOf(from, since)
        val b = minOf(t, to)
        if (b <= a) return
        total += b-a
        sums[app] = sums.getOrDefault(app, 0L) + b-a
        val end = clock(b).let { if (it == "00:00:00") "24:00:00" else it }
        lines += "${clock(a)} – $end   $app · ${span(b-a)}"
    }

    fun accept(t: Long, kind: Int, app: String) {
        if (t >= to) return
        if (t >= from) events++
        when (kind) {
            1 -> if (app != current) { close(t); current = app; since = t }
            2 -> if (app == current) close(t)
            15 -> if (screen < 0) screen = t
            16, 26, 27 -> {
                close(t)
                if (screen >= 0) interactive += maxOf(0L, t-maxOf(screen, from))
                screen = -1
            }
        }
        val info = when (kind) {
            15 -> "Pantalla interactiva"
            16 -> "Pantalla inactiva"
            26 -> "Apagado registrado"
            27 -> "Inicio de Android"
            else -> return
        }
        if (t >= from) lines += "${clock(t)}   $info"
    }

    fun finish() {
        close(to)
        if (screen >= 0) interactive += maxOf(0L, to-maxOf(screen, from))
    }
}
