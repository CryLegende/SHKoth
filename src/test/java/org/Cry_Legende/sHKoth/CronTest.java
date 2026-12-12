package org.Cry_Legende.sHKoth;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CronTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    private static ZonedDateTime paris(int a, int mo, int j, int h, int mi) {
        return ZonedDateTime.of(a, mo, j, h, mi, 0, 0, PARIS);
    }

    @Test
    void dimancheVingtHeures() {
        Cron c = Cron.lire("0 20 * * 0");
        // 2026-12-12 est un samedi, le dimanche suivant est le 13
        assertEquals(paris(2026, 12, 13, 20, 0), c.prochain(paris(2026, 12, 12, 5, 30)));
        // Le dimanche à 20:00 pile, l'échéance suivante est celle de la semaine d'après (strictement après)
        assertEquals(paris(2026, 12, 20, 20, 0), c.prochain(paris(2026, 12, 13, 20, 0)));
        // Une seconde avant, c'est encore celle du jour
        assertEquals(paris(2026, 12, 13, 20, 0), c.prochain(paris(2026, 12, 13, 19, 59).plusSeconds(59)));
    }

    @Test
    void septEstAussiLeDimanche() {
        assertEquals(Cron.lire("0 20 * * 0").prochain(paris(2026, 12, 1, 0, 0)), Cron.lire("0 20 * * 7").prochain(paris(2026, 12, 1, 0, 0)));
    }

    @Test
    void listesPlagesEtPas() {
        Cron c = Cron.lire("*/15 8-10 * * 1,3");
        assertTrue(c.correspond(LocalDateTime.of(2026, 12, 14, 8, 0)));   // lundi
        assertTrue(c.correspond(LocalDateTime.of(2026, 12, 16, 10, 45))); // mercredi
        assertFalse(c.correspond(LocalDateTime.of(2026, 12, 14, 8, 10)));
        assertFalse(c.correspond(LocalDateTime.of(2026, 12, 14, 11, 0)));
        assertFalse(c.correspond(LocalDateTime.of(2026, 12, 15, 9, 0)));  // mardi
        // Pas sur une plage : 10-20/5 donne 10, 15, 20
        Cron p = Cron.lire("10-20/5 * * * *");
        assertEquals(paris(2026, 12, 12, 9, 15), p.prochain(paris(2026, 12, 12, 9, 10)));
        assertEquals(paris(2026, 12, 12, 10, 10), p.prochain(paris(2026, 12, 12, 9, 20)));
    }

    @Test
    void jourDuMoisOuJourDeSemaine() {
        // Le 13 de chaque mois OU chaque vendredi (les deux sont précisés : l'un des deux suffit)
        Cron c = Cron.lire("0 12 13 * 5");
        assertTrue(c.correspond(LocalDateTime.of(2026, 12, 13, 12, 0)));  // dimanche 13
        assertTrue(c.correspond(LocalDateTime.of(2026, 12, 18, 12, 0)));  // vendredi 18
        assertFalse(c.correspond(LocalDateTime.of(2026, 12, 14, 12, 0))); // lundi 14
        // Avec une étoile d'un côté, les deux doivent correspondre
        Cron et = Cron.lire("0 12 13 * *");
        assertFalse(et.correspond(LocalDateTime.of(2026, 12, 18, 12, 0)));
    }

    @Test
    void passageDAnneeEtDeMois() {
        assertEquals(paris(2027, 1, 1, 0, 0), Cron.lire("0 0 1 1 *").prochain(paris(2026, 12, 31, 23, 59)));
        assertEquals(paris(2027, 2, 1, 6, 0), Cron.lire("0 6 1 * *").prochain(paris(2027, 1, 1, 6, 0)));
    }

    @Test
    void vingtNeufFevrierSeulementLesAnneesBissextiles() {
        assertEquals(paris(2028, 2, 29, 0, 0), Cron.lire("0 0 29 2 *").prochain(paris(2026, 12, 12, 0, 0)));
    }

    @Test
    void horaireImpossibleDonneNull() {
        assertNull(Cron.lire("0 0 31 2 *").prochain(paris(2026, 12, 12, 0, 0)));
    }

    @Test
    void nomsDeMoisEtDeJours() {
        Cron c = Cron.lire("30 9 * dec sun");
        assertEquals(paris(2026, 12, 13, 9, 30), c.prochain(paris(2026, 12, 12, 0, 0)));
    }

    @Test
    void heureDEteEtDHiver() {
        // Le 2027-03-28 la France passe à l'heure d'été : 20:00 reste 20:00 locale (UTC+2 au lieu de UTC+1)
        ZonedDateTime avant = paris(2027, 3, 21, 20, 0);
        ZonedDateTime apres = Cron.lire("0 20 * * 0").prochain(avant);
        assertEquals(paris(2027, 3, 28, 20, 0), apres);
        assertEquals(7 * 24 * 3600 - 3600, apres.toEpochSecond() - avant.toEpochSecond());
    }

    @Test
    void heureInexistanteReporteApresLeSaut() {
        // 02:30 le 2027-03-28 n'existe pas : l'échéance tombe juste après le saut, et une seule fois
        ZonedDateTime t = Cron.lire("30 2 28 3 *").prochain(paris(2027, 3, 27, 12, 0));
        assertEquals(3, t.getHour());
        assertEquals(28, t.getDayOfMonth());
    }

    @Test
    void erreursClaires() {
        assertThrows(IllegalArgumentException.class, () -> Cron.lire(""));
        assertThrows(IllegalArgumentException.class, () -> Cron.lire("0 20 * *"));
        assertThrows(IllegalArgumentException.class, () -> Cron.lire("60 20 * * *"));
        assertThrows(IllegalArgumentException.class, () -> Cron.lire("0 24 * * *"));
        assertThrows(IllegalArgumentException.class, () -> Cron.lire("0 20 32 * *"));
        assertThrows(IllegalArgumentException.class, () -> Cron.lire("0 20 * 13 *"));
        assertThrows(IllegalArgumentException.class, () -> Cron.lire("0 20 * * 8"));
        assertThrows(IllegalArgumentException.class, () -> Cron.lire("*/0 * * * *"));
        assertThrows(IllegalArgumentException.class, () -> Cron.lire("a 20 * * *"));
        assertThrows(IllegalArgumentException.class, () -> Cron.lire("5-1 20 * * *"));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Cron.lire("0 25 * * *"));
        assertTrue(e.getMessage().contains("heure"), e.getMessage());
    }
}
