package org.Cry_Legende.sHKoth;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.BitSet;
import java.util.Locale;
import java.util.Map;

/**
 * Horaire au format cron à cinq champs : minute, heure, jour du mois, mois, jour de la semaine.
 * <p>
 * Chaque champ accepte {@code *}, un nombre, une plage {@code a-b}, un pas ({@code a-b/n}, ou une étoile suivie de {@code /n}), et des
 * listes séparées par des virgules ({@code 0,30}, {@code 1-5}). Les mois et les jours peuvent s'écrire en trois
 * lettres anglaises ({@code jan}, {@code sun}). Le dimanche vaut 0 ou 7. Comme dans cron, quand le jour du mois et
 * le jour de la semaine sont tous deux restreints, il suffit que l'un des deux corresponde.
 * <p>
 * Aucune dépendance au serveur : la classe se teste seule.
 */
public final class Cron {

    private static final Map<String, Integer> MOIS = Map.ofEntries(
            Map.entry("jan", 1), Map.entry("feb", 2), Map.entry("mar", 3), Map.entry("apr", 4),
            Map.entry("may", 5), Map.entry("jun", 6), Map.entry("jul", 7), Map.entry("aug", 8),
            Map.entry("sep", 9), Map.entry("oct", 10), Map.entry("nov", 11), Map.entry("dec", 12));
    private static final Map<String, Integer> JOURS = Map.of(
            "sun", 0, "mon", 1, "tue", 2, "wed", 3, "thu", 4, "fri", 5, "sat", 6);

    private final String texte;
    private final BitSet minutes;
    private final BitSet heures;
    private final BitSet joursDuMois;
    private final BitSet mois;
    private final BitSet joursDeSemaine;
    private final boolean jourDuMoisLibre;
    private final boolean jourDeSemaineLibre;

    private Cron(String texte, BitSet minutes, BitSet heures, BitSet joursDuMois, BitSet mois, BitSet joursDeSemaine,
                 boolean jourDuMoisLibre, boolean jourDeSemaineLibre) {
        this.texte = texte;
        this.minutes = minutes;
        this.heures = heures;
        this.joursDuMois = joursDuMois;
        this.mois = mois;
        this.joursDeSemaine = joursDeSemaine;
        this.jourDuMoisLibre = jourDuMoisLibre;
        this.jourDeSemaineLibre = jourDeSemaineLibre;
    }

    /**
     * @throws IllegalArgumentException si l'horaire n'a pas cinq champs ou si un champ est illisible (le message dit lequel)
     */
    public static Cron lire(String expression) {
        if (expression == null || expression.isBlank()) {
            throw new IllegalArgumentException("horaire vide");
        }
        String[] champs = expression.trim().split("\\s+");
        if (champs.length != 5) {
            throw new IllegalArgumentException("« " + expression.trim() + " » : il faut 5 champs (minute heure jour mois jour-de-semaine), pas " + champs.length);
        }
        BitSet minutes = champ(champs[0], 0, 59, null, "minute");
        BitSet heures = champ(champs[1], 0, 23, null, "heure");
        BitSet jours = champ(champs[2], 1, 31, null, "jour du mois");
        BitSet mois = champ(champs[3], 1, 12, MOIS, "mois");
        BitSet semaine = champ(champs[4], 0, 7, JOURS, "jour de la semaine");
        if (semaine.get(7)) {
            semaine.set(0);
            semaine.clear(7);
        }
        return new Cron(expression.trim(), minutes, heures, jours, mois, semaine,
                champs[2].startsWith("*"), champs[4].startsWith("*"));
    }

    private static BitSet champ(String texte, int min, int max, Map<String, Integer> noms, String nom) {
        BitSet valeurs = new BitSet(max + 1);
        for (String partie : texte.split(",", -1)) {
            if (partie.isEmpty()) {
                throw new IllegalArgumentException("champ « " + nom + " » : élément vide dans « " + texte + " »");
            }
            String base = partie;
            int pas = 1;
            int barre = partie.indexOf('/');
            if (barre >= 0) {
                base = partie.substring(0, barre);
                pas = nombre(partie.substring(barre + 1), null, nom, texte);
                if (pas < 1) {
                    throw new IllegalArgumentException("champ « " + nom + " » : le pas de « " + texte + " » doit être au moins 1");
                }
            }
            int debut;
            int fin;
            if (base.equals("*")) {
                debut = min;
                fin = max;
                if (max == 7) {
                    fin = 6;
                }
            } else {
                int tiret = base.indexOf('-');
                if (tiret > 0) {
                    debut = nombre(base.substring(0, tiret), noms, nom, texte);
                    fin = nombre(base.substring(tiret + 1), noms, nom, texte);
                } else {
                    debut = nombre(base, noms, nom, texte);
                    // « 5/10 » veut dire de 5 jusqu'au bout du champ, par pas de 10
                    fin = barre >= 0 ? (max == 7 ? 6 : max) : debut;
                }
            }
            if (debut < min || fin > max || debut > fin) {
                throw new IllegalArgumentException("champ « " + nom + " » : « " + partie + " » hors de " + min + "-" + max);
            }
            for (int v = debut; v <= fin; v += pas) {
                valeurs.set(v);
            }
        }
        return valeurs;
    }

    private static int nombre(String texte, Map<String, Integer> noms, String champ, String complet) {
        String t = texte.trim().toLowerCase(Locale.ROOT);
        if (noms != null && noms.containsKey(t)) {
            return noms.get(t);
        }
        try {
            return Integer.parseInt(t);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("champ « " + champ + " » : « " + texte + " » n'est pas un nombre (dans « " + complet + " »)");
        }
    }

    /** Vrai si cette minute (secondes ignorées) est une échéance de l'horaire. */
    public boolean correspond(LocalDateTime t) {
        return minutes.get(t.getMinute()) && heures.get(t.getHour()) && mois.get(t.getMonthValue()) && jourOk(t.toLocalDate());
    }

    private boolean jourOk(LocalDate jour) {
        boolean dm = joursDuMois.get(jour.getDayOfMonth());
        boolean ds = joursDeSemaine.get(jour.getDayOfWeek().getValue() % 7);
        if (!jourDuMoisLibre && !jourDeSemaineLibre) {
            return dm || ds;
        }
        return dm && ds;
    }

    /**
     * La première échéance strictement après {@code apres}, dans le fuseau de {@code apres} ; null s'il n'y en a pas dans les
     * huit ans qui suivent (horaire impossible comme le 31 février).
     */
    public ZonedDateTime prochain(ZonedDateTime apres) {
        ZoneId zone = apres.getZone();
        LocalDateTime t = apres.toLocalDateTime().truncatedTo(ChronoUnit.MINUTES).plusMinutes(1);
        LocalDateTime limite = t.plusYears(8);
        while (t.isBefore(limite)) {
            if (!mois.get(t.getMonthValue())) {
                t = t.toLocalDate().withDayOfMonth(1).plusMonths(1).atStartOfDay();
            } else if (!jourOk(t.toLocalDate())) {
                t = t.toLocalDate().plusDays(1).atStartOfDay();
            } else if (!heures.get(t.getHour())) {
                t = t.withMinute(0).plusHours(1);
            } else if (!minutes.get(t.getMinute())) {
                t = t.plusMinutes(1);
            } else {
                ZonedDateTime z = ZonedDateTime.ofLocal(t, zone, null);
                if (z.toInstant().isAfter(apres.toInstant())) {
                    return z;
                }
                t = t.plusMinutes(1);
            }
        }
        return null;
    }

    @Override
    public String toString() {
        return texte;
    }
}
