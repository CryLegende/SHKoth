package org.Cry_Legende.sHKoth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Les points d'une partie, par joueur, et la règle du gagnant. Aucune dépendance au serveur.
 * <p>
 * Classement : le plus de points d'abord ; à égalité, celui qui a marqué son dernier point le premier (il a atteint ce
 * score avant l'autre). Gagnant : le meilleur du classement parmi les joueurs en ligne, les déconnectés qui le
 * devançaient sont rendus à part pour que l'annonce puisse les nommer.
 */
public final class Scores {

    /** Un joueur du classement. */
    public record Entree(UUID id, String nom, int points) {
    }

    /**
     * @param gagnant           le meilleur joueur en ligne, null s'il n'y en a aucun
     * @param sautes            les déconnectés mieux classés que le gagnant (tous les déconnectés s'il n'y a pas de gagnant),
     *                          du meilleur au moins bon
     * @param classementEnLigne les joueurs en ligne, du meilleur au moins bon (le premier est le gagnant)
     */
    public record Fin(Entree gagnant, List<Entree> sautes, List<Entree> classementEnLigne) {
    }

    private static final class Ligne {
        final UUID id;
        String nom;
        int points;
        long dernier;
        final long ordre;

        Ligne(UUID id, String nom, long ordre) {
            this.id = id;
            this.nom = nom;
            this.ordre = ordre;
        }

        Entree entree() {
            return new Entree(id, nom, points);
        }
    }

    private static final Comparator<Ligne> ORDRE = Comparator
            .comparingInt((Ligne l) -> l.points).reversed()
            .thenComparingLong(l -> l.dernier)
            .thenComparingLong(l -> l.ordre);

    private final Map<UUID, Ligne> lignes = new HashMap<>();
    private long compteur;

    /**
     * Ajoute des points au joueur.
     *
     * @param tick instant de la partie (croissant), sert à départager les égalités
     * @return ses points après l'ajout
     */
    public synchronized int ajouter(UUID id, String nom, int points, long tick) {
        Ligne l = lignes.computeIfAbsent(id, k -> new Ligne(id, nom, compteur++));
        l.nom = nom;
        l.points += points;
        l.dernier = tick;
        return l.points;
    }

    public synchronized int points(UUID id) {
        Ligne l = lignes.get(id);
        return l == null ? 0 : l.points;
    }

    public synchronized boolean vide() {
        return lignes.isEmpty();
    }

    /** Le classement complet, du meilleur au moins bon. */
    public synchronized List<Entree> classement() {
        List<Ligne> tri = new ArrayList<>(lignes.values());
        tri.sort(ORDRE);
        List<Entree> out = new ArrayList<>(tri.size());
        for (Ligne l : tri) {
            out.add(l.entree());
        }
        return out;
    }

    /** Points par joueur, dans l'ordre du classement. */
    public synchronized Map<UUID, Integer> parJoueur() {
        Map<UUID, Integer> out = new LinkedHashMap<>();
        for (Entree e : classement()) {
            out.put(e.id(), e.points());
        }
        return out;
    }

    /** Résout la fin de partie : qui gagne parmi les joueurs en ligne. */
    public Fin resoudre(Predicate<UUID> enLigne) {
        List<Entree> tous = classement();
        List<Entree> sautes = new ArrayList<>();
        List<Entree> presents = new ArrayList<>();
        for (Entree e : tous) {
            if (enLigne.test(e.id())) {
                presents.add(e);
            } else if (presents.isEmpty()) {
                sautes.add(e);
            }
        }
        return new Fin(presents.isEmpty() ? null : presents.get(0), sautes, presents);
    }
}
