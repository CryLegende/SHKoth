package org.Cry_Legende.sHKoth;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Lecture de {@code reprise.csv} : les victoires déjà gagnées, une par ligne, au format {@code uuid;horodatage_ms}
 * (la zone peut suivre en troisième colonne). Les lignes vides et celles qui commencent par {@code #} sont ignorées,
 * ainsi qu'une première ligne d'en-tête. Aucune dépendance au serveur.
 */
public final class Reprise {

    /** Une victoire à reprendre. */
    public record Ligne(UUID uuid, long horodatage, String zone) {
    }

    /** @param rejetees les lignes illisibles, avec leur numéro, pour le journal de la console */
    public record Resultat(List<Ligne> lignes, List<String> rejetees) {
    }

    private Reprise() {
    }

    public static Resultat lire(List<String> contenu) {
        List<Ligne> lignes = new ArrayList<>();
        List<String> rejetees = new ArrayList<>();
        boolean premiere = true;
        for (int i = 0; i < contenu.size(); i++) {
            String brut = contenu.get(i);
            if (i == 0 && brut != null && !brut.isEmpty() && brut.charAt(0) == '\uFEFF') {
                brut = brut.substring(1);
            }
            String ligne = brut == null ? "" : brut.strip();
            if (ligne.isEmpty() || ligne.startsWith("#")) {
                continue;
            }
            String[] colonnes = ligne.split(";", -1);
            UUID uuid = uuid(colonnes[0]);
            if (uuid == null) {
                // Première ligne utile qui n'est pas un identifiant : l'en-tête du fichier
                if (!premiere) {
                    rejetees.add("ligne " + (i + 1) + " : « " + ligne + " »");
                }
                premiere = false;
                continue;
            }
            premiere = false;
            long horodatage;
            try {
                horodatage = colonnes.length > 1 ? Long.parseLong(colonnes[1].strip()) : -1;
            } catch (NumberFormatException e) {
                horodatage = -1;
            }
            if (horodatage <= 0) {
                rejetees.add("ligne " + (i + 1) + " : « " + ligne + " »");
                continue;
            }
            String zone = colonnes.length > 2 ? colonnes[2].strip() : "";
            lignes.add(new Ligne(uuid, horodatage, zone.length() > 64 ? zone.substring(0, 64) : zone));
        }
        return new Resultat(lignes, rejetees);
    }

    private static UUID uuid(String texte) {
        String t = texte.strip();
        if (t.length() != 36) {
            return null;
        }
        try {
            return UUID.fromString(t);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
