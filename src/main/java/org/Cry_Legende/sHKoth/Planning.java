package org.Cry_Legende.sHKoth;

import org.bukkit.configuration.ConfigurationSection;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Le contenu de planning.yml : des paliers, chacun avec ses horaires cron, ses zones et, au choix, une zone tirée au
 * sort ou toutes. Une liste {@code annonces-avant} au sommet du fichier (pour tous les paliers) et une par palier disent
 * quels messages partent avant un départ.
 */
final class Planning {

    /** Un message envoyé {@code secondesAvant} secondes avant un départ. */
    record Annonce(int secondesAvant, String message) {
    }

    record Palier(String id, boolean actif, List<Cron> horaires, boolean aleatoire, List<String> zones, List<Annonce> annonces) {

        /** Le prochain départ du palier après cet instant, null s'il n'y en a plus. */
        ZonedDateTime prochain(ZonedDateTime apres) {
            ZonedDateTime meilleur = null;
            for (Cron cron : horaires) {
                ZonedDateTime t = cron.prochain(apres);
                if (t != null && (meilleur == null || t.isBefore(meilleur))) {
                    meilleur = t;
                }
            }
            return meilleur;
        }
    }

    static final Planning VIDE = new Planning(List.of(), List.of());

    final List<Palier> paliers;
    final List<Annonce> annonces;

    private Planning(List<Palier> paliers, List<Annonce> annonces) {
        this.paliers = paliers;
        this.annonces = annonces;
    }

    /** @throws IllegalArgumentException si un horaire ou une annonce est illisible (le message dit où) */
    static Planning lire(ConfigurationSection c) {
        List<Palier> paliers = new ArrayList<>();
        ConfigurationSection section = c.getConfigurationSection("paliers");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                ConfigurationSection p = section.getConfigurationSection(id);
                if (p == null) {
                    throw new IllegalArgumentException("paliers." + id + " : une section est attendue");
                }
                List<Cron> horaires = new ArrayList<>();
                for (String h : p.getStringList("horaires")) {
                    try {
                        horaires.add(Cron.lire(h));
                    } catch (IllegalArgumentException e) {
                        throw new IllegalArgumentException("paliers." + id + ".horaires : " + e.getMessage());
                    }
                }
                paliers.add(new Palier(id, p.getBoolean("actif", true), List.copyOf(horaires), p.getBoolean("aleatoire", false),
                        List.copyOf(p.getStringList("zones")), annonces(p.getMapList("annonces-avant"), "paliers." + id + ".annonces-avant")));
            }
        }
        return new Planning(List.copyOf(paliers), annonces(c.getMapList("annonces-avant"), "annonces-avant"));
    }

    private static List<Annonce> annonces(List<Map<?, ?>> liste, String chemin) {
        List<Annonce> out = new ArrayList<>();
        for (Map<?, ?> m : liste) {
            Object secondes = m.get("secondes-avant");
            Object message = m.get("message");
            if (!(secondes instanceof Number n) || n.intValue() < 1) {
                throw new IllegalArgumentException(chemin + " : secondes-avant doit être un nombre de secondes d'au moins 1");
            }
            String texte = message == null ? "" : message.toString();
            if (!texte.isEmpty()) {
                out.add(new Annonce(n.intValue(), texte));
            }
        }
        return List.copyOf(out);
    }
}
