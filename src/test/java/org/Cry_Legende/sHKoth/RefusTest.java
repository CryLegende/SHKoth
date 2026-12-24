package org.Cry_Legende.sHKoth;

import org.bukkit.GameMode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RefusTest {

    /** Un joueur tué dans la zone y reste en spectateur quelques secondes : on ne lui parle pas de mode de jeu. */
    @Test
    void unSpectateurNeLitRien() {
        assertNull(Partie.cleRefus(GameMode.SPECTATOR, false));
        assertNull(Partie.cleRefus(GameMode.SPECTATOR, true));
    }

    @Test
    void creatifEtVanishSontPrevenus() {
        assertEquals("capture-refusee-mode", Partie.cleRefus(GameMode.CREATIVE, false));
        assertEquals("capture-refusee-vanish", Partie.cleRefus(GameMode.SURVIVAL, true));
        assertNull(Partie.cleRefus(GameMode.SURVIVAL, false));
    }
}
