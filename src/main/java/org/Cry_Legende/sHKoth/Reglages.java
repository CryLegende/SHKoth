package org.Cry_Legende.sHKoth;

import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.logging.Logger;

/** Les réglages de config.yml lus une fois : un rechargement les remplace d'un bloc. */
final class Reglages {

    enum Portee { MONDE, SERVEUR, RAYON }

    ZoneId fuseau;
    int planningVerificationTicks;
    int retardMaxSecondes;

    int intervalleTicks;
    int pointsParIntervalle;

    boolean surbrillance;
    int surbrillanceTicks;

    boolean hologramme;
    double hologrammeX;
    double hologrammeY;
    double hologrammeZ;
    Color hologrammeFond;
    boolean hologrammeOmbre;
    boolean hologrammeTraverse;
    TextDisplay.TextAlignment hologrammeAlignement;
    Display.Billboard hologrammeOrientation;
    float hologrammeVue;
    List<String> lignesActives;
    List<String> lignesRepos;

    boolean faisceau;
    Material faisceauLibre;
    Material faisceauTenu;
    float faisceauLargeur;
    float faisceauHauteur;
    double faisceauDepart;
    double faisceauDistance;

    Portee portee;
    double rayon;
    int statutSecondes;
    String commandeClic;

    Son sonDebut;
    Son sonCapture;
    Son sonVictoire;

    Temps.Format formatTemps;
    DateTimeFormatter formatHeure;
    DateTimeFormatter formatHeureDate;

    double distanceProche;
    int classementSecondes;

    boolean recordActif;
    int recordDelaiTicks;
    String recordAncienneCle;

    ConfigurationSection zonesDefauts;
    int confirmationSecondes;

    static Reglages lire(ConfigurationSection c, Logger log) {
        Reglages r = new Reglages();
        String fuseau = c.getString("planning.fuseau", "Europe/Paris");
        try {
            r.fuseau = ZoneId.of(fuseau.strip());
        } catch (DateTimeException e) {
            log.warning("config.yml planning.fuseau : fuseau inconnu « " + fuseau + " », Europe/Paris utilisé.");
            r.fuseau = ZoneId.of("Europe/Paris");
        }
        r.planningVerificationTicks = Math.max(1, c.getInt("planning.verification-ticks", 20));
        r.retardMaxSecondes = Math.max(0, c.getInt("planning.retard-max-secondes", 60));

        r.intervalleTicks = Math.max(1, c.getInt("partie.intervalle-ticks", 20));
        r.pointsParIntervalle = Math.max(1, c.getInt("partie.points-par-intervalle", 1));

        r.surbrillance = c.getBoolean("surbrillance.actif", true);
        r.surbrillanceTicks = Math.max(2, c.getInt("surbrillance.duree-ticks", 30));

        r.hologramme = c.getBoolean("hologramme.actif", true);
        r.hologrammeX = c.getDouble("hologramme.decalage.x", 0);
        r.hologrammeY = c.getDouble("hologramme.decalage.y", 1.05);
        r.hologrammeZ = c.getDouble("hologramme.decalage.z", 0);
        r.hologrammeFond = couleur(c.getString("hologramme.fond", "00000000"), log);
        r.hologrammeOmbre = c.getBoolean("hologramme.ombre", true);
        r.hologrammeTraverse = c.getBoolean("hologramme.traverse-les-blocs", false);
        r.hologrammeAlignement = enumerer(TextDisplay.TextAlignment.class, c.getString("hologramme.alignement"),
                TextDisplay.TextAlignment.CENTER, "hologramme.alignement", log);
        r.hologrammeOrientation = enumerer(Display.Billboard.class, c.getString("hologramme.orientation"),
                Display.Billboard.VERTICAL, "hologramme.orientation", log);
        r.hologrammeVue = (float) Math.max(0.1, c.getDouble("hologramme.distance-vue", 1.0));
        r.lignesActives = c.getStringList("hologramme.lignes-actives");
        r.lignesRepos = c.getStringList("hologramme.lignes-repos");

        r.faisceau = c.getBoolean("faisceau.actif", true);
        r.faisceauLibre = bloc(c.getString("faisceau.bloc-libre"), Material.WHITE_STAINED_GLASS, "faisceau.bloc-libre", log);
        r.faisceauTenu = bloc(c.getString("faisceau.bloc-tenu"), Material.RED_STAINED_GLASS, "faisceau.bloc-tenu", log);
        r.faisceauLargeur = (float) Math.max(0.05, c.getDouble("faisceau.largeur", 0.3));
        r.faisceauHauteur = (float) Math.max(1, c.getDouble("faisceau.hauteur", 60));
        r.faisceauDepart = c.getDouble("faisceau.depart", 1.5);
        r.faisceauDistance = Math.max(16, c.getDouble("faisceau.distance", 160));

        r.portee = enumerer(Portee.class, c.getString("annonces.portee"), Portee.MONDE, "annonces.portee", log);
        r.rayon = Math.max(1, c.getDouble("annonces.rayon", 100));
        r.statutSecondes = c.getInt("annonces.statut-secondes", -1);
        String clic = c.getString("annonces.commande-clic", "");
        r.commandeClic = clic == null ? "" : clic.strip();

        r.sonDebut = Son.lire(c.getConfigurationSection("sons.debut"), log, "sons.debut");
        r.sonCapture = Son.lire(c.getConfigurationSection("sons.capture"), log, "sons.capture");
        r.sonVictoire = Son.lire(c.getConfigurationSection("sons.victoire"), log, "sons.victoire");

        r.formatTemps = enumerer(Temps.Format.class, c.getString("temps.format"), Temps.Format.TEXTE, "temps.format", log);
        r.formatHeure = motif(c.getString("temps.format-heure", "HH'h'mm"), "HH'h'mm", "temps.format-heure", log);
        r.formatHeureDate = motif(c.getString("temps.format-heure-date", "HH:mm"), "HH:mm", "temps.format-heure-date", log);

        r.distanceProche = Math.max(1, c.getDouble("placeholders.distance-proche", 40));
        r.classementSecondes = Math.max(10, c.getInt("classement.rafraichissement-secondes", 180));

        r.recordActif = c.getBoolean("record.actif", true);
        r.recordDelaiTicks = Math.max(1, c.getInt("record.delai-ticks", 2));
        String ancienne = c.getString("record.ancienne-cle", "");
        r.recordAncienneCle = ancienne == null ? "" : ancienne.strip();

        r.confirmationSecondes = Math.max(1, c.getInt("zones.confirmation-suppression-secondes", 15));
        r.zonesDefauts = c.getConfigurationSection("zones.defauts");
        if (r.zonesDefauts == null) {
            r.zonesDefauts = new org.bukkit.configuration.MemoryConfiguration();
        }
        return r;
    }

    private static Material bloc(String texte, Material defaut, String option, Logger log) {
        Material m = texte == null ? null : Material.matchMaterial(texte.strip());
        if (m != null && m.isBlock()) {
            return m;
        }
        if (texte != null) {
            log.warning("config.yml " + option + " : bloc « " + texte + " » inconnu, " + defaut.name().toLowerCase(Locale.ROOT) + " utilisé.");
        }
        return defaut;
    }

    private static Color couleur(String texte, Logger log) {
        try {
            return Color.fromARGB((int) Long.parseLong(texte.strip().replace("#", ""), 16));
        } catch (RuntimeException e) {
            log.warning("config.yml hologramme.fond : « " + texte + " » illisible (format AARRGGBB en hexadécimal), fond transparent.");
            return Color.fromARGB(0);
        }
    }

    private static <E extends Enum<E>> E enumerer(Class<E> type, String texte, E defaut, String option, Logger log) {
        if (texte != null) {
            try {
                return Enum.valueOf(type, texte.strip().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                log.warning("config.yml " + option + " : « " + texte + " » inconnu, " + defaut.name().toLowerCase(Locale.ROOT) + " utilisé.");
            }
        }
        return defaut;
    }

    private static DateTimeFormatter motif(String texte, String defaut, String option, Logger log) {
        try {
            return DateTimeFormatter.ofPattern(texte);
        } catch (IllegalArgumentException e) {
            log.warning("config.yml " + option + " : motif « " + texte + " » invalide, " + defaut + " utilisé.");
            return DateTimeFormatter.ofPattern(defaut);
        }
    }
}
