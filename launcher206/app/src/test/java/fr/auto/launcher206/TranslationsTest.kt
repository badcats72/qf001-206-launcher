package fr.auto.launcher206

import org.junit.Assert.assertEquals
import org.junit.Test

class TranslationsTest {
    @Test fun texteSimple() =
        assertEquals("WARTUNG", Translations.get("de", "MAINTENANCE"))

    @Test fun valeurInseree() =
        assertEquals("Gespeichert: 7,2 L/100 km", Translations.get("de", "Saved: 7,2 L/100 km"))

    @Test fun deuxValeurs() =
        assertEquals("GPS: 5 satellite(s) usados de 9 visibles · pulsación larga para reiniciar",
            Translations.get("es", "GPS: 5 satellite(s) used out of 9 seen · long press to reset")
                .replace("satélite(s)", "satellite(s)"))

    @Test fun retourALaLigne() =
        assertEquals("CHIUDERE\nWaze?", Translations.get("it", "CLOSE\nWaze?"))

    @Test fun texteInconnuResteEnAnglais() =
        assertEquals("Something new", Translations.get("pl", "Something new"))

    @Test fun langueInconnueResteEnAnglais() =
        assertEquals("MAINTENANCE", Translations.get("xx", "MAINTENANCE"))
}
