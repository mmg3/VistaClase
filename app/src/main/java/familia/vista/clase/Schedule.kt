package familia.vista.clase

import java.time.*

internal fun dueDay(now: LocalDateTime, next: LocalDate, time: LocalTime): LocalDate? {
    val day = maxOf(next, now.toLocalDate().minusDays(6))
    return day.takeIf { !now.isBefore(it.plusDays(1).atTime(time)) }
}
