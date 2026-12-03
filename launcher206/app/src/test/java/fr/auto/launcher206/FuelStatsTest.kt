package fr.auto.launcher206

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FuelStatsTest {
    private fun e(t: Long, km: Double?, l: Double?, p: Double? = null, full: Boolean = true) =
        FuelEntry(t, km, l, p, full)

    @Test fun pleinsComplets_moyennePonderee() {
        val s = FuelStore.stats(listOf(e(1, 500.0, 35.0, 63.0), e(2, 400.0, 30.0, 54.0)))
        assertEquals(65.0 / 900.0 * 100, s.avgPer100!!, 1e-9)
        assertEquals(7.5, s.lastPer100!!, 1e-9)
        assertEquals(117.0 / 900.0 * 100, s.costPer100!!, 1e-9)
        assertEquals(1.8, s.pricePerLiter!!, 1e-9)
    }

    @Test fun pleinPartiel_compteAvecLePleinCompletSuivant() {
        // 200 km puis 15 L (partiel), puis 300 km et 20 L jusqu'au déclic -> 35 L / 500 km = 7,0
        val s = FuelStore.stats(listOf(e(1, 200.0, 15.0, full = false), e(2, 300.0, 20.0)))
        assertEquals(7.0, s.avgPer100!!, 1e-9)
        assertEquals(7.0, s.per100ByEntry[2L]!!, 1e-9)
        assertTrue(s.excluded.isEmpty())
    }

    @Test fun partielEnAttente_neComptePasEncore() {
        val s = FuelStore.stats(listOf(e(1, 500.0, 35.0), e(2, 100.0, 10.0, full = false)))
        assertEquals(7.0, s.avgPer100!!, 1e-9)
        assertTrue(2L in s.pending)
    }

    @Test fun valeurManquante_horsMoyenneMaisDansHistorique() {
        val s = FuelStore.stats(listOf(e(1, 500.0, 35.0), e(2, 450.0, null), e(3, 400.0, 30.0)))
        assertEquals(65.0 / 900.0 * 100, s.avgPer100!!, 1e-9)
        assertTrue(2L in s.excluded)
        assertEquals(1350.0, s.totalKm, 1e-9)
        assertEquals(3, s.entries)
    }

    @Test fun prixManquant_consoOkCoutSurLesAutres() {
        val s = FuelStore.stats(listOf(e(1, 500.0, 35.0, 63.0), e(2, 400.0, 30.0)))
        assertEquals(65.0 / 900.0 * 100, s.avgPer100!!, 1e-9)
        assertEquals(63.0 / 500.0 * 100, s.costPer100!!, 1e-9)
    }

    @Test fun valeurInhabituelle_detectee() {
        // 3 pleins à ~7 L/100 puis un plein oublié : 600 km pour 23 L = 3,8 L/100
        val s = FuelStore.stats(listOf(e(1, 500.0, 35.0), e(2, 400.0, 28.0), e(3, 450.0, 32.0), e(4, 600.0, 23.0)))
        assertTrue(4L in s.outliers)
        assertEquals(95.0 / 1350.0 * 100, s.outliers[4L]!!, 1e-9)
        assertTrue(s.outliers.size == 1)
    }

    @Test fun valeurInhabituelle_gardee_plusDAlerte() {
        val s = FuelStore.stats(listOf(e(1, 500.0, 35.0), e(2, 400.0, 28.0), e(3, 450.0, 32.0),
            FuelEntry(4, 600.0, 23.0, null, true, kept = true)))
        assertTrue(s.outliers.isEmpty())
    }

    @Test fun pasDAlerte_sansReferenceSuffisante() {
        val s = FuelStore.stats(listOf(e(1, 500.0, 35.0), e(2, 600.0, 23.0)))
        assertTrue(s.outliers.isEmpty())
    }

    @Test fun ecartNormal_pasDAlerte() {
        val s = FuelStore.stats(listOf(e(1, 500.0, 35.0), e(2, 400.0, 28.0), e(3, 450.0, 36.0)))
        assertTrue(s.outliers.isEmpty())
    }

    @Test fun historiqueVide() {
        val s = FuelStore.stats(emptyList())
        assertNull(s.avgPer100); assertNull(s.costPer100)
    }
}
