package org.Cry_Legende.sHKoth;

/**
 * Durées écrites pour les joueurs. Les lettres des unités viennent de messages.yml ({@link Unites}), la forme de
 * config.yml ({@code temps.format}). Aucune dépendance au serveur.
 */
public final class Temps {

    /** Lettres des unités : secondes, minutes, heures, jours. */
    public record Unites(String s, String m, String h, String j) {
        public static final Unites DEFAUT = new Unites("s", "m", "h", "j");
    }

    /** Forme d'une durée dans les messages et les placeholders. */
    public enum Format {
        /** 10:00, 1:02:05 */
        HORLOGE,
        /** 10m, 2h, 45s : la plus grande unité seule */
        COURT,
        /** 10m 00s, 1h 02m 05s, 45s */
        TEXTE;

        public static Format lire(String nom) {
            if (nom != null) {
                for (Format f : values()) {
                    if (f.name().equalsIgnoreCase(nom.strip())) {
                        return f;
                    }
                }
            }
            return null;
        }
    }

    private Temps() {
    }

    public static String formater(long secondes, Format format, Unites u) {
        return switch (format) {
            case HORLOGE -> horloge(secondes);
            case COURT -> court(secondes, u);
            case TEXTE -> texte(secondes, u);
        };
    }

    public static String horloge(long secondes) {
        long s = Math.max(0, secondes);
        long h = s / 3600;
        long m = (s % 3600) / 60;
        long r = s % 60;
        return h > 0 ? String.format("%d:%02d:%02d", h, m, r) : String.format("%02d:%02d", m, r);
    }

    public static String court(long secondes, Unites u) {
        long s = Math.max(0, secondes);
        if (s >= 86400) {
            return (s / 86400) + u.j();
        }
        if (s >= 3600) {
            return (s / 3600) + u.h();
        }
        if (s >= 60) {
            return (s / 60) + u.m();
        }
        return s + u.s();
    }

    public static String texte(long secondes, Unites u) {
        long s = Math.max(0, secondes);
        long h = s / 3600;
        long m = (s % 3600) / 60;
        long r = s % 60;
        if (h > 0) {
            return h + u.h() + " " + String.format("%02d", m) + u.m() + " " + String.format("%02d", r) + u.s();
        }
        if (m > 0) {
            return m + u.m() + " " + String.format("%02d", r) + u.s();
        }
        return r + u.s();
    }

    /** Les deux plus grandes unités non nulles : « 2j 3h », « 3h 12m », « 12m », « 45s ». */
    public static String courtDouble(long secondes, Unites u) {
        long s = Math.max(0, secondes);
        long j = s / 86400;
        long h = (s % 86400) / 3600;
        long m = (s % 3600) / 60;
        long r = s % 60;
        if (j > 0) {
            return h > 0 ? j + u.j() + " " + h + u.h() : j + u.j();
        }
        if (h > 0) {
            return m > 0 ? h + u.h() + " " + m + u.m() : h + u.h();
        }
        if (m > 0) {
            return m + u.m();
        }
        return r + u.s();
    }
}
