package org.Cry_Legende.sHKoth;

/** Règle du record personnel : le score d'une partie face au record du joueur. Aucune dépendance au serveur. */
public final class RecordPerso {

    public enum Genre {
        /** Pas encore de record : le score devient le record. */
        PREMIER,
        /** Score plus haut que le record. */
        BATTU,
        /** Record pas battu (égalité comprise), il ne change pas. */
        GARDE
    }

    /** @param record le record du joueur après cette partie */
    public record Resultat(Genre genre, int record) {
    }

    private RecordPerso() {
    }

    /**
     * @param ancien record gardé, null si le joueur n'en a pas encore
     * @param score  points marqués dans la partie qui vient de finir (plus de 0)
     */
    public static Resultat decider(Integer ancien, int score) {
        if (ancien == null || ancien < 1) {
            return new Resultat(Genre.PREMIER, score);
        }
        return score > ancien ? new Resultat(Genre.BATTU, score) : new Resultat(Genre.GARDE, ancien);
    }
}
