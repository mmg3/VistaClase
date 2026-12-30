package familia.vista.clase

import org.junit.Assert.*
import org.junit.Test
import java.time.*

class ScheduleTest {
    private val today = LocalDate.of(2026,1,1)
    private val yesterday = today.minusDays(1)
    private val time = LocalTime.of(8,30)
    private val now = today.atTime(time)

    @Test fun beforeTime() = assertNull(dueDay(now.minusMinutes(1),yesterday,time))
    @Test fun atTime() = assertEquals(yesterday,dueDay(now,yesterday,time))
    @Test fun noDuplicate() = assertNull(dueDay(now.plusHours(5),today,time))
    @Test fun afterOffline() = assertEquals(today.minusDays(3),dueDay(now,today.minusDays(3),time))
    @Test fun limitBacklog() = assertEquals(today.minusDays(6),dueDay(now,today.minusDays(20),time))
    @Test fun midnight() = assertEquals(yesterday,dueDay(today.atStartOfDay(),yesterday,LocalTime.MIDNIGHT))
}
