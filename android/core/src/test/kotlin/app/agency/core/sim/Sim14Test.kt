package app.agency.core.sim

import app.agency.core.base.Days
import app.agency.core.store.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The fourteen scripted days ([Sim14]) on an in-memory store. */
class Sim14Test {
    @Test fun fourteenDaysWithoutADeadEnd() {
        val sim = Sim()
        Sim14(sim).run()
        // The whole trace is kept next to the test reports for reading.
        runCatching { java.io.File("build/sim14-trace.txt").writeText(sim.trace.toString()) }

        // 霧城 never creates plan items, and daily tax is recorded once per simulated day.
        val today = Days.today(sim.clock)
        val plan = sim.company.today().plan
        assertTrue(plan.items.none { it.id.startsWith("city") })
        val firstDay = today.minusDays(13)
        var d = firstDay
        while (!d.isAfter(today)) {
            assertEquals("Expected exactly one CITY_TAX on $d", 1, sim.store.entries(d, Kind.CITY_TAX).size)
            d = d.plusDays(1)
        }
    }
}
