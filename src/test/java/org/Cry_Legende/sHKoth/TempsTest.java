package org.Cry_Legende.sHKoth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TempsTest {

    private static final Temps.Unites U = Temps.Unites.DEFAUT;

    @Test
    void texte() {
        assertEquals("45s", Temps.texte(45, U));
        assertEquals("10m 00s", Temps.texte(600, U));
        assertEquals("1h 02m 05s", Temps.texte(3725, U));
        assertEquals("0s", Temps.texte(-3, U));
    }

    @Test
    void horloge() {
        assertEquals("10:00", Temps.horloge(600));
        assertEquals("1:02:05", Temps.horloge(3725));
    }

    @Test
    void court() {
        assertEquals("10m", Temps.court(600, U));
        assertEquals("2h", Temps.court(7300, U));
        assertEquals("3j", Temps.court(3 * 86400 + 5, U));
    }

    @Test
    void courtDouble() {
        assertEquals("2j 3h", Temps.courtDouble(2 * 86400 + 3 * 3600 + 120, U));
        assertEquals("2j", Temps.courtDouble(2 * 86400 + 120, U));
        assertEquals("3h 12m", Temps.courtDouble(3 * 3600 + 12 * 60 + 40, U));
        assertEquals("12m", Temps.courtDouble(12 * 60 + 30, U));
        assertEquals("45s", Temps.courtDouble(45, U));
    }

    @Test
    void lettresDesUnitesSontCelles_de_messages() {
        assertEquals("1d 02h", Temps.courtDouble(86400 + 2 * 3600, new Temps.Unites("s", "m", "h", "d")).replace("2h", "02h"));
    }
}
