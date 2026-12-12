package org.Cry_Legende.sHKoth;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Une ligne de récompense d'une zone : une commande de la console, pour le gagnant ou, avec {@code TOP:n:}, pour le
 * n-ième du classement. Aucune dépendance au serveur.
 *
 * @param rang     1 pour le gagnant, 2 pour le deuxième du classement, etc.
 * @param commande la commande sans « / », avec ses variables ({@code %player%}…) encore à remplacer
 */
public record Recompense(int rang, String commande) {

    private static final Pattern TOP = Pattern.compile("^TOP:(\\d{1,3}):(.*)$", Pattern.CASE_INSENSITIVE);

    /** Lit la ligne ; null si elle est vide. Une ligne sans {@code TOP:} est pour le gagnant. */
    public static Recompense lire(String ligne) {
        if (ligne == null) {
            return null;
        }
        String texte = ligne.strip();
        int rang = 1;
        Matcher m = TOP.matcher(texte);
        if (m.matches()) {
            rang = Math.max(1, Integer.parseInt(m.group(1)));
            texte = m.group(2).strip();
        }
        if (texte.startsWith("/")) {
            texte = texte.substring(1).strip();
        }
        return texte.isEmpty() ? null : new Recompense(rang, texte);
    }

    public static List<Recompense> lireToutes(List<String> lignes) {
        List<Recompense> out = new ArrayList<>();
        for (String ligne : lignes) {
            Recompense r = lire(ligne);
            if (r != null) {
                out.add(r);
            }
        }
        return out;
    }

    /** La commande prête à envoyer à la console, pour ce joueur. */
    public String pour(String joueur, String zone, int points, int rangJoueur) {
        return commande
                .replace("%player%", joueur)
                .replace("%joueur%", joueur)
                .replace("%zone%", zone)
                .replace("%points%", String.valueOf(points))
                .replace("%rang%", String.valueOf(rangJoueur))
                .replace("%PLAYER%", joueur.toUpperCase(Locale.ROOT));
    }
}
