package org.Cry_Legende.sHKoth;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZonesTest {

    private static String jar(String nom) throws Exception {
        return new String(ZonesTest.class.getResourceAsStream(nom).readAllBytes(), StandardCharsets.UTF_8);
    }

    private static YamlConfiguration yaml(String texte) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(texte);
        return y;
    }

    /** Une zone créée en jeu : ses réglages viennent des valeurs par défaut, ses commentaires gardent leurs variables. */
    @Test
    void leModeleRempliSeLitEtGardeSesVariables() throws Exception {
        ConfigurationSection defauts = yaml("duree-max: 300\npoints-victoire: 120\nminimum-joueurs: 4\n");
        String texte = Zones.remplir(jar("/zone-modele.yml"), "Phare", "arene", defauts);
        assertFalse(texte.contains("<"), texte);
        assertTrue(texte.contains("%points% = ses points"));
        Zone z = Zone.lire("Phare", yaml(texte), defauts);
        assertEquals("&ePhare", z.nom());
        assertEquals("arene", z.monde());
        assertEquals(300, z.dureeMax());
        assertEquals(120, z.pointsVictoire());
        assertEquals(4, z.minimumJoueurs());
        assertFalse(z.complete());
        assertEquals("say %player% remporte la zone %zone% !", z.recompenses().getFirst().commande());
    }

    @Test
    void lesZonesDExempleSontCompletes() throws Exception {
        for (String nom : new String[]{"Exemple_Nord", "Exemple_Sud"}) {
            Zone z = Zone.lire(nom, yaml(jar("/zones/" + nom + ".yml")), new YamlConfiguration());
            assertTrue(z.complete(), nom);
            assertTrue(z.contient(z.centreX(), z.minY(), z.centreZ()), nom);
        }
    }

    @Test
    void unCoinIllisibleNeDonneRien() {
        assertNull(Coin.lire("12, 64"));
        assertNull(Coin.lire("12, soixante, 4"));
        assertEquals(new Coin(-6, 64, 10), Coin.lire("-5.5, 64, 10.9"));
    }
}
