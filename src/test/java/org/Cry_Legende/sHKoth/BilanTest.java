package org.Cry_Legende.sHKoth;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BilanTest {

    private static Messages messages() {
        return new Messages(YamlConfiguration.loadConfiguration(new InputStreamReader(
                BilanTest.class.getResourceAsStream("/messages.yml"), StandardCharsets.UTF_8)));
    }

    @Test
    void uneLigneParZoneGagneeEtLesAutresReunies() {
        List<String> t = Bilan.composer(List.of(
                new Bilan.Ligne("Temple", null, 0),
                new Bilan.Ligne("Aquatique", "Nina", 312),
                new Bilan.Ligne("Citadin", null, 0)), messages());
        assertEquals(3, t.size());
        assertEquals(" &8• Aquatique &8: &fNina &8(&7312 points&8)", t.get(1));
        assertEquals(" &8• &7Sans vainqueur : Citadin&7, Temple", t.get(2));
    }

    @Test
    void personne() {
        List<String> t = Bilan.composer(List.of(new Bilan.Ligne("Temple", null, 0)), messages());
        assertEquals(2, t.size());
    }

    @Test
    void beaucoupDeZonesLibresDonnentUnNombre() {
        List<String> t = Bilan.composer(List.of(new Bilan.Ligne("A", "x", 1), new Bilan.Ligne("B", null, 0),
                new Bilan.Ligne("C", null, 0), new Bilan.Ligne("D", null, 0), new Bilan.Ligne("E", null, 0)), messages());
        assertEquals(" &8• &7Sans vainqueur : &f4 zones", t.get(2));
        assertEquals(" &8• A &8: &fx &8(&71 point&8)", t.get(1));
    }
}
