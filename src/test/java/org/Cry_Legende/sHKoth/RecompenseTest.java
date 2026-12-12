package org.Cry_Legende.sHKoth;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RecompenseTest {

    @Test
    void ligneSimpleEstPourLeGagnant() {
        Recompense r = Recompense.lire("shcrates givekey %player% rare 1 physical");
        assertEquals(1, r.rang());
        assertEquals("shcrates givekey %player% rare 1 physical", r.commande());
    }

    @Test
    void topAvecRang() {
        Recompense r = Recompense.lire("TOP:2:give %player% diamond 3");
        assertEquals(2, r.rang());
        assertEquals("give %player% diamond 3", r.commande());
        assertEquals(3, Recompense.lire("top:3: say %player%").rang());
    }

    @Test
    void slashInitialRetire() {
        assertEquals("say bonjour", Recompense.lire("/say bonjour").commande());
        assertEquals("say bonjour", Recompense.lire("TOP:1:/say bonjour").commande());
    }

    @Test
    void lignesVidesIgnorees() {
        assertNull(Recompense.lire(""));
        assertNull(Recompense.lire("   "));
        assertNull(Recompense.lire("TOP:2:"));
        assertEquals(1, Recompense.lireToutes(List.of("say a", "", "TOP:2:say b")).size() - 1);
    }

    @Test
    void variablesRemplacees() {
        Recompense r = Recompense.lire("shdiscord resultat koth %zone% %player% %points% %rang% %joueur%");
        assertEquals("shdiscord resultat koth Zone_Morte Nina 42 1 Nina", r.pour("Nina", "Zone_Morte", 42, 1));
    }
}
