package org.Cry_Legende.sHKoth;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScoresTest {

    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);
    private static final UUID C = new UUID(0, 3);

    @Test
    void lePlusDePointsGagne() {
        Scores s = new Scores();
        for (int t = 1; t <= 5; t++) {
            s.ajouter(A, "Alice", 1, t);
        }
        for (int t = 6; t <= 14; t++) {
            s.ajouter(B, "Bob", 1, t);
        }
        Scores.Fin fin = s.resoudre(id -> true);
        assertEquals("Bob", fin.gagnant().nom());
        assertEquals(9, fin.gagnant().points());
        assertEquals(List.of("Bob", "Alice"), fin.classementEnLigne().stream().map(Scores.Entree::nom).toList());
        assertTrue(fin.sautes().isEmpty());
    }

    @Test
    void egaliteAuPremierArrive() {
        Scores s = new Scores();
        // Alice atteint 3 points au tick 3, Bob au tick 6 : Alice a atteint ce score la première
        for (int t = 1; t <= 3; t++) {
            s.ajouter(A, "Alice", 1, t);
        }
        for (int t = 4; t <= 6; t++) {
            s.ajouter(B, "Bob", 1, t);
        }
        assertEquals("Alice", s.resoudre(id -> true).gagnant().nom());
        // Même chose si Bob avait été vu en premier dans la partie
        Scores s2 = new Scores();
        s2.ajouter(B, "Bob", 1, 1);
        s2.ajouter(A, "Alice", 1, 2);
        s2.ajouter(B, "Bob", 1, 3);
        s2.ajouter(A, "Alice", 1, 4);
        assertEquals("Bob", s2.resoudre(id -> true).gagnant().nom());
    }

    @Test
    void leDeconnecteEstSauteEtNomme() {
        Scores s = new Scores();
        for (int t = 1; t <= 10; t++) {
            s.ajouter(A, "Alice", 1, t);
        }
        for (int t = 11; t <= 16; t++) {
            s.ajouter(B, "Bob", 1, t);
        }
        for (int t = 17; t <= 19; t++) {
            s.ajouter(C, "Carl", 1, t);
        }
        Set<UUID> enLigne = Set.of(B, C);
        Scores.Fin fin = s.resoudre(enLigne::contains);
        assertEquals("Bob", fin.gagnant().nom());
        assertEquals(List.of("Alice"), fin.sautes().stream().map(Scores.Entree::nom).toList());
        assertEquals(List.of("Bob", "Carl"), fin.classementEnLigne().stream().map(Scores.Entree::nom).toList());
    }

    @Test
    void unDeconnecteMoinsBonQueLeGagnantNEstPasCite() {
        Scores s = new Scores();
        for (int t = 1; t <= 5; t++) {
            s.ajouter(A, "Alice", 1, t);
        }
        s.ajouter(B, "Bob", 1, 6);
        Scores.Fin fin = s.resoudre(id -> id.equals(A));
        assertEquals("Alice", fin.gagnant().nom());
        assertTrue(fin.sautes().isEmpty());
    }

    @Test
    void personneEnLigneOuAucunScore() {
        Scores s = new Scores();
        assertNull(s.resoudre(id -> true).gagnant());
        assertTrue(s.vide());
        s.ajouter(A, "Alice", 3, 1);
        Scores.Fin fin = s.resoudre(id -> false);
        assertNull(fin.gagnant());
        assertEquals(1, fin.sautes().size());
    }

    @Test
    void pointsParJoueurDansLOrdreDuClassement() {
        Scores s = new Scores();
        s.ajouter(A, "Alice", 1, 1);
        s.ajouter(B, "Bob", 5, 2);
        assertEquals(List.of(B, A), List.copyOf(s.parJoueur().keySet()));
        assertEquals(5, s.points(B));
        assertEquals(0, s.points(C));
    }
}
