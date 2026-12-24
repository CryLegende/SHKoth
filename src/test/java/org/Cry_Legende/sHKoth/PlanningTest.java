package org.Cry_Legende.sHKoth;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlanningTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    private static Planning lire(String texte) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(texte);
        return Planning.lire(y);
    }

    @Test
    void unTexteSeulVautUneListe() throws Exception {
        Planning p = lire("paliers:\n  soir:\n    horaires: '0 20 * * 0'\n    zones: Temple\n");
        assertEquals(List.of("Temple"), p.paliers.getFirst().zones());
        assertEquals(ZonedDateTime.of(2026, 12, 27, 20, 0, 0, 0, PARIS),
                p.paliers.getFirst().prochain(ZonedDateTime.of(2026, 12, 24, 12, 0, 0, 0, PARIS)));
        assertTrue(p.remarques.isEmpty());
    }

    /** Le serveur revient à 20:00:30 un dimanche : le départ de 20:00 est encore dans la minute de retard permise. */
    @Test
    void unDepartTombePendantLeDemarrageEstRetrouve() throws Exception {
        Planning.Palier p = lire("paliers:\n  dimanche:\n    horaires:\n      - '0 20 * * 0'\n    zones:\n      - Temple\n").paliers.getFirst();
        ZonedDateTime vingtHeures = ZonedDateTime.of(2026, 12, 27, 20, 0, 0, 0, PARIS);
        assertEquals(vingtHeures, p.prochain(vingtHeures.plusSeconds(30).minusSeconds(60)));
        assertEquals(vingtHeures.plusWeeks(1), p.prochain(vingtHeures.plusSeconds(90).minusSeconds(60)));
    }

    @Test
    void unPalierQuiNePartiraJamaisEstDit() throws Exception {
        Planning p = lire("paliers:\n  vide:\n    actif: true\n  coupe:\n    actif: false\n");
        assertEquals(2, p.remarques.size());
        assertTrue(p.remarques.getFirst().contains("vide"));
    }

    @Test
    void lePlanningDuJarSeLit() throws Exception {
        Planning p = Planning.lire(YamlConfiguration.loadConfiguration(new java.io.InputStreamReader(
                PlanningTest.class.getResourceAsStream("/planning.yml"), java.nio.charset.StandardCharsets.UTF_8)));
        assertEquals(1, p.paliers.size());
        assertEquals(2, p.annonces.size());
        assertTrue(p.remarques.isEmpty());
    }

    @Test
    void unHoraireFauxNommeSonPalier() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> lire("paliers:\n  soir:\n    horaires:\n      - '0 25 * * 0'\n    zones:\n      - Temple\n"));
        assertTrue(e.getMessage().startsWith("paliers.soir.horaires"), e.getMessage());
    }
}
