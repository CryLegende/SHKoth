package org.Cry_Legende.sHKoth;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.Cry_Legende.socle.Couleurs;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Les placeholders {@code %shkoth_…%}. Appelés depuis n'importe quel fil (TAB, SHTops, hologrammes) : ils ne
 * lisent que des instantanés et des valeurs en mémoire, jamais la base ni le monde.
 */
final class ExpansionKoth extends PlaceholderExpansion {

    private final SHKoth plugin;

    ExpansionKoth(SHKoth plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public boolean canRegister() {
        return true;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "shkoth";
    }

    @Override
    public @NotNull String getAuthor() {
        return "Cry_Legende";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public String onRequest(OfflinePlayer joueur, @NotNull String params) {
        Messages m = plugin.messages();
        String p = params.toLowerCase(Locale.ROOT);
        UUID id = joueur == null ? null : joueur.getUniqueId();
        switch (p) {
            case "actif":
                return m.brut(plugin.parties().nombre() > 0 ? "placeholders.oui" : "placeholders.non");
            case "actifs":
                return String.valueOf(plugin.parties().nombre());
            case "zones_actives":
                return zonesActives();
            case "prochain":
                return prochain();
            case "prochain_delai":
                return prochainDelai();
            case "prochain_date":
                return prochainDate();
            case "victoires":
                return id == null ? "0" : String.valueOf(plugin.victoires().total(id));
            case "victoires_mois":
                return id == null ? "0" : String.valueOf(plugin.victoires().ceMois(id, plugin.reglages().fuseau));
            case "victoires_semaine":
                return id == null ? "0" : String.valueOf(plugin.victoires().cetteSemaine(id, plugin.reglages().fuseau));
            case "proche", "zone", "capteur", "temps", "score", "rang":
                return pourLeJoueur(p, id);
            default:
                break;
        }
        // partie_top_<n>_nom, partie_top_<n>_points : le classement de la partie de la zone la plus proche
        if (p.startsWith("partie_top_")) {
            return classementDePartie(p.substring("partie_top_".length()), id);
        }
        // top_<n>_nom, top_<n>_victoires : le classement de toutes les victoires
        if (p.startsWith("top_")) {
            return classementDesVictoires(p.substring("top_".length()));
        }
        return null;
    }

    // ------------------------------------------------------------------ la zone la plus proche du joueur

    private String pourLeJoueur(String cle, UUID id) {
        Messages m = plugin.messages();
        Parties.Proche proche = id == null ? null : plugin.parties().proche(id);
        if (cle.equals("proche")) {
            return m.brut(proche != null && proche.proche() ? "placeholders.oui" : "placeholders.non");
        }
        String aucun = m.brut("placeholders.aucun");
        if (proche == null) {
            return cle.equals("score") ? "0" : aucun;
        }
        Partie.Vue vue = proche.partie().vue();
        switch (cle) {
            case "zone":
                return Couleurs.codes(proche.partie().zone.nom());
            case "capteur":
                return vue.capteur() == null ? aucun : vue.capteur();
            case "temps":
                return Temps.formater(vue.restantSecondes(), plugin.reglages().formatTemps, m.unites());
            case "score":
                return String.valueOf(points(vue, id));
            case "rang":
                Integer rang = vue.rangs().get(id);
                return rang == null ? aucun : String.valueOf(rang);
            default:
                return null;
        }
    }

    private static int points(Partie.Vue vue, UUID id) {
        Integer rang = vue.rangs().get(id);
        return rang == null ? 0 : vue.classement().get(rang - 1).points();
    }

    private String classementDePartie(String reste, UUID id) {
        Messages m = plugin.messages();
        String aucun = m.brut("placeholders.aucun");
        int souligne = reste.indexOf('_');
        Integer n = souligne < 0 ? null : entier(reste.substring(0, souligne));
        String champ = souligne < 0 ? "" : reste.substring(souligne + 1);
        if (n == null || (!champ.equals("nom") && !champ.equals("points"))) {
            return null;
        }
        Parties.Proche proche = id == null ? null : plugin.parties().proche(id);
        Scores.Entree e = proche == null ? null : proche.partie().vue().top(n);
        if (champ.equals("nom")) {
            return e == null ? aucun : e.nom();
        }
        return e == null ? "0" : String.valueOf(e.points());
    }

    private String classementDesVictoires(String reste) {
        Messages m = plugin.messages();
        int souligne = reste.indexOf('_');
        Integer n = souligne < 0 ? null : entier(reste.substring(0, souligne));
        String champ = souligne < 0 ? "" : reste.substring(souligne + 1);
        if (n == null || (!champ.equals("nom") && !champ.equals("victoires"))) {
            return null;
        }
        Victoires.Rang rang = plugin.victoires().rang(n);
        if (champ.equals("nom")) {
            return rang == null ? m.brut("placeholders.aucun") : rang.nom();
        }
        return rang == null ? "0" : String.valueOf(rang.victoires());
    }

    private static Integer entier(String texte) {
        try {
            return Integer.parseInt(texte);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ globaux

    private String zonesActives() {
        List<String> noms = new ArrayList<>();
        for (Partie p : plugin.parties().toutes()) {
            noms.add(Couleurs.codes(p.zone.nom()));
        }
        return noms.isEmpty() ? plugin.messages().brut("placeholders.aucun") : String.join("§7, ", noms);
    }

    /** La prochaine partie en une phrase courte : « Dans 3 jours », « Demain à 20h00 », « Aujourd'hui à 20h00 », « En cours ». */
    private String prochain() {
        Messages m = plugin.messages();
        if (plugin.parties().nombre() > 0) {
            return m.brut("prochain.en-cours");
        }
        Planificateur.Echeance e = plugin.planificateur().prochaine();
        if (e == null) {
            return m.brut("prochain.aucune");
        }
        Reglages r = plugin.reglages();
        ZonedDateTime maintenant = ZonedDateTime.now(r.fuseau);
        long jours = ChronoUnit.DAYS.between(maintenant.toLocalDate(), e.quand().toLocalDate());
        String heure = e.quand().format(r.formatHeure);
        if (jours <= 0) {
            return m.texte("prochain.aujourdhui", "%heure%", heure);
        }
        if (jours == 1) {
            return m.texte("prochain.demain", "%heure%", heure);
        }
        return m.texte("prochain.dans-jours", "%jours%", String.valueOf(jours), "%heure%", heure);
    }

    /** Le temps avant la prochaine partie, « 2j 3h », « 12m ». */
    private String prochainDelai() {
        Planificateur.Echeance e = plugin.planificateur().prochaine();
        if (e == null) {
            return plugin.messages().brut("placeholders.aucun");
        }
        long secondes = Math.max(0, e.quand().toEpochSecond() - ZonedDateTime.now(plugin.reglages().fuseau).toEpochSecond());
        return Temps.courtDouble(secondes, plugin.messages().unites());
    }

    /** Le jour et l'heure de la prochaine partie, « dimanche 20:00 ». */
    private String prochainDate() {
        Planificateur.Echeance e = plugin.planificateur().prochaine();
        if (e == null) {
            return plugin.messages().brut("placeholders.aucun");
        }
        return plugin.dateCourte(e.quand());
    }
}
