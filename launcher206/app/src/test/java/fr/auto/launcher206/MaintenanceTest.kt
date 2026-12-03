package fr.auto.launcher206

import org.junit.Assert.assertEquals
import org.junit.Test

class MaintenanceTest {
    private val day = 86_400_000L
    private val now = 1_800_000_000_000L

    @Test fun jamaisRenseigne_inconnu() {
        val s = MaintStore.status(MaintItem(1, "Vidange", everyKm = 15000, everyMonths = 12), 100000.0, now)
        assertEquals(MaintState.UNKNOWN, s.state)
    }

    @Test fun vidangeRecente_ok() {
        val m = MaintItem(1, "Vidange", lastTime = now - 30 * day, lastKm = 100000.0, everyKm = 15000, everyMonths = 12)
        val s = MaintStore.status(m, 102000.0, now)
        assertEquals(MaintState.OK, s.state)
        assertEquals(115000.0, s.dueKm!!, 0.1)
        assertEquals(13000.0, s.remainingKm!!, 0.1)
    }

    @Test fun bientot_parLesKm() {
        val m = MaintItem(1, "Vidange", lastTime = now - 30 * day, lastKm = 100000.0, everyKm = 15000, everyMonths = 12)
        assertEquals(MaintState.SOON, MaintStore.status(m, 114500.0, now).state)
    }

    @Test fun depasse_parLaDate_memeSansKm() {
        val m = MaintItem(9, "Contrôle technique", lastTime = now - 800 * day, everyMonths = 24)
        assertEquals(MaintState.OVERDUE, MaintStore.status(m, null, now).state)
    }

    @Test fun kilometrageEstime_avecLesPleins() {
        val ref = 100000.0 to now
        val fuel = listOf(
            FuelEntry(now - day, 400.0, 30.0, null),      // avant le relevé : ignoré
            FuelEntry(now + day, 500.0, 35.0, null),
            FuelEntry(now + 2 * day, 450.0, null, null)
        )
        assertEquals(100950.0, MaintStore.estimateOdometer(ref, fuel)!!, 0.1)
    }
}
