package org.Cry_Legende.sHKoth;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.metadata.MetadataValue;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Une partie en cours sur une zone. Tout se passe sur le fil principal, une fois par {@code partie.intervalle-ticks}
 * (appelé par {@link Parties}) ; les placeholders lisent seulement {@link #vue()}, un instantané immuable.
 * <p>
 * Le capteur est le premier joueur valide trouvé dans la zone ; il le reste tant qu'il est en ligne, vivant, dans la zone
 * et en survie ou en aventure hors vanish. Chaque intervalle il gagne des points. Les autres joueurs de la zone ne marquent
 * rien : il faut le sortir.
 */
final class Partie {

    /** L'état lisible par les placeholders, remplacé d'un bloc à chaque passage. */
    record Vue(String capteur, long restantSecondes, List<Scores.Entree> classement, Map<UUID, Integer> rangs) {
        Scores.Entree top(int n) {
            return n >= 1 && n <= classement.size() ? classement.get(n - 1) : null;
        }
    }

    final Zone zone;
    private final SHKoth plugin;
    private final Scores scores = new Scores();
    private final long dureeTicks;
    private final int pointsParIntervalle;
    private long ticks;
    private UUID capteurId;
    private String capteurNom;
    private long dernierStatut;
    private TextDisplay hologramme;
    private String texteHologramme = "";
    private volatile Vue vue;

    Partie(SHKoth plugin, Zone zone) {
        this.plugin = plugin;
        this.zone = zone;
        this.dureeTicks = zone.dureeMax() * 20L;
        this.pointsParIntervalle = plugin.reglages().pointsParIntervalle;
        this.vue = new Vue(null, zone.dureeMax(), List.of(), Map.of());
    }

    Vue vue() {
        return vue;
    }

    String capteur() {
        return capteurNom;
    }

    long restantSecondes() {
        return Math.max(0, (dureeTicks - ticks + 19) / 20);
    }

    // ------------------------------------------------------------------ règles

    /** Peut capturer : en ligne, vivant, en survie ou en aventure, pas en vanish (métadonnée « vanished » de PremiumVanish). */
    static boolean eligible(Player p) {
        return p.isOnline() && !p.isDead() && modeOk(p) && !vanish(p);
    }

    private static boolean modeOk(Player p) {
        GameMode mode = p.getGameMode();
        return mode == GameMode.SURVIVAL || mode == GameMode.ADVENTURE;
    }

    private static boolean vanish(Player p) {
        for (MetadataValue v : p.getMetadata("vanished")) {
            if (v.asBoolean()) {
                return true;
            }
        }
        return false;
    }

    private boolean dansLaZone(Player p) {
        return zone.contient(p.getX(), p.getY(), p.getZ());
    }

    // ------------------------------------------------------------------ début

    void demarrer() {
        creerHologramme();
        majVue();
        plugin.diffusion().zone(zone, "debut", "%zone%", zone.nom(), "%temps%", temps(zone.dureeMax()));
        plugin.diffusion().son(zone, plugin.reglages().sonDebut);
    }

    // ------------------------------------------------------------------ chaque intervalle

    /**
     * Un passage.
     *
     * @param joueurs les joueurs du monde de la zone
     * @return la raison de la fin si la partie est finie, sinon null
     */
    SHKothFinEvent.Raison avancer(List<Player> joueurs) {
        Reglages r = plugin.reglages();
        ticks += plugin.parties().periode();

        Player actuel = capteurId == null ? null : Bukkit.getPlayer(capteurId);
        if (capteurId != null && (actuel == null || !valide(actuel))) {
            perdre(actuel);
            actuel = null;
        }
        if (actuel == null) {
            for (Player p : joueurs) {
                if (!dansLaZone(p)) {
                    continue;
                }
                if (eligible(p)) {
                    actuel = p;
                    break;
                }
                refuser(p);
            }
            if (actuel != null) {
                prendre(actuel);
            }
        }

        if (actuel != null) {
            int points = scores.ajouter(actuel.getUniqueId(), actuel.getName(), pointsParIntervalle, ticks);
            if (r.surbrillance) {
                illuminer(actuel, r);
            }
            if (r.statutSecondes > 0 && ticks - dernierStatut >= r.statutSecondes * 20L) {
                dernierStatut = ticks;
                plugin.diffusion().zone(zone, "capture-statut", "%zone%", zone.nom(), "%joueur%", actuel.getName(),
                        "%temps%", temps(restantSecondes()));
            }
            if (zone.pointsVictoire() > 0 && points >= zone.pointsVictoire()) {
                return SHKothFinEvent.Raison.POINTS;
            }
        }
        if (ticks >= dureeTicks) {
            return SHKothFinEvent.Raison.TEMPS;
        }
        majHologramme();
        majVue();
        return null;
    }

    private boolean valide(Player p) {
        return p.getWorld().getName().equalsIgnoreCase(zone.monde()) && dansLaZone(p) && eligible(p);
    }

    private void prendre(Player p) {
        capteurId = p.getUniqueId();
        capteurNom = p.getName();
        dernierStatut = ticks;
        plugin.diffusion().zone(zone, "capture-debut", "%zone%", zone.nom(), "%joueur%", p.getName(), "%temps%", temps(restantSecondes()));
        Son son = plugin.reglages().sonCapture;
        if (son != null) {
            son.jouer(p);
        }
    }

    private void perdre(Player ancien) {
        String nom = capteurNom;
        capteurId = null;
        capteurNom = null;
        if (ancien != null) {
            retirerLueur(ancien);
        }
        plugin.diffusion().zone(zone, "capture-perdue", "%zone%", zone.nom(), "%joueur%", nom == null ? "" : nom,
                "%temps%", temps(restantSecondes()));
    }

    /** Un joueur de la zone qui ne peut pas capturer (créatif, spectateur, vanish) le lit dans sa barre d'action. */
    private void refuser(Player p) {
        if (p.isDead()) {
            return;
        }
        String cle = vanish(p) ? "capture-refusee-vanish" : !modeOk(p) ? "capture-refusee-mode" : null;
        if (cle != null && !plugin.messages().vide(cle)) {
            p.sendActionBar(plugin.messages().get(cle));
        }
    }

    // ------------------------------------------------------------------ surbrillance

    private void illuminer(Player p, Reglages r) {
        PotionEffect actuel = p.getPotionEffect(PotionEffectType.GLOWING);
        if (actuel != null && actuel.getDuration() > r.surbrillanceTicks) {
            return; // une surbrillance plus longue vient d'ailleurs, on n'y touche pas
        }
        p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, r.surbrillanceTicks, 0, false, false, false));
    }

    private void retirerLueur(Player p) {
        if (!plugin.reglages().surbrillance || !p.isOnline()) {
            return;
        }
        PotionEffect actuel = p.getPotionEffect(PotionEffectType.GLOWING);
        if (actuel != null && actuel.getDuration() <= plugin.reglages().surbrillanceTicks) {
            p.removePotionEffect(PotionEffectType.GLOWING);
        }
    }

    // ------------------------------------------------------------------ hologramme

    private void creerHologramme() {
        Reglages r = plugin.reglages();
        if (!r.hologramme || !zone.complete()) {
            return;
        }
        World monde = Bukkit.getWorld(zone.monde());
        if (monde == null) {
            return;
        }
        Location lieu = new Location(monde, zone.centreX() + r.hologrammeX, zone.centreY() + r.hologrammeY, zone.centreZ() + r.hologrammeZ);
        if (!monde.isChunkLoaded(lieu.getBlockX() >> 4, lieu.getBlockZ() >> 4)) {
            return;
        }
        try {
            hologramme = monde.spawn(lieu, TextDisplay.class, d -> {
                d.setPersistent(false);
                d.setBillboard(r.hologrammeOrientation);
                d.setAlignment(r.hologrammeAlignement);
                d.setBackgroundColor(r.hologrammeFond);
                d.setShadowed(r.hologrammeOmbre);
                d.setSeeThrough(r.hologrammeTraverse);
                d.setViewRange(r.hologrammeVue);
                d.text(Component.empty());
            });
            texteHologramme = "";
            majHologramme();
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "Hologramme de " + zone.id() + " non posé", e);
            hologramme = null;
        }
    }

    private void majHologramme() {
        Reglages r = plugin.reglages();
        if (!r.hologramme) {
            return;
        }
        if (hologramme == null || !hologramme.isValid()) {
            // Retiré par autre chose (chunk déchargé, commande) : on le repose quand le morceau de monde est là
            creerHologramme();
            if (hologramme == null) {
                return;
            }
        }
        List<String> lignes;
        if (capteurNom != null) {
            lignes = zone.lignesActives() != null ? zone.lignesActives() : r.lignesActives;
        } else {
            // Sans lignes de repos propres, une zone qui a ses lignes actives les garde (le capteur y devient « --- »)
            lignes = zone.lignesRepos() != null ? zone.lignesRepos()
                    : zone.lignesActives() != null ? zone.lignesActives() : r.lignesRepos;
        }
        String capteur = capteurNom != null ? capteurNom : plugin.messages().brut("textes.aucun-capteur");
        String texte = String.join("\n", lignes)
                .replace("%zone%", zone.nom())
                .replace("%capteur%", capteur)
                .replace("%temps%", temps(restantSecondes()))
                .replace("%points%", capteurId == null ? "0" : String.valueOf(scores.points(capteurId)));
        if (!texte.equals(texteHologramme)) {
            texteHologramme = texte;
            hologramme.text(Messages.composant(texte));
        }
    }

    // ------------------------------------------------------------------ instantané

    private void majVue() {
        List<Scores.Entree> classement = scores.classement();
        Map<UUID, Integer> rangs = new HashMap<>();
        for (int i = 0; i < classement.size(); i++) {
            rangs.put(classement.get(i).id(), i + 1);
        }
        vue = new Vue(capteurNom, restantSecondes(), classement, rangs);
    }

    String temps(long secondes) {
        return Temps.formater(secondes, plugin.reglages().formatTemps, plugin.messages().unites());
    }

    // ------------------------------------------------------------------ fin

    /** Retire ce que la partie avait posé : surbrillance du capteur et hologramme. */
    void nettoyer() {
        if (capteurId != null) {
            Player p = Bukkit.getPlayer(capteurId);
            if (p != null) {
                retirerLueur(p);
            }
        }
        if (hologramme != null) {
            hologramme.remove();
            hologramme = null;
        }
    }

    /**
     * Termine la partie : annonces, victoire en base, récompenses, ligne de record, évènement. Le gagnant est le meilleur
     * joueur en ligne ; un déconnecté mieux classé est nommé puis sauté.
     */
    void terminer(SHKothFinEvent.Raison raison) {
        nettoyer();
        Diffusion d = plugin.diffusion();
        Scores.Fin fin = scores.resoudre(id -> {
            Player p = Bukkit.getPlayer(id);
            return p != null && p.isOnline();
        });
        Map<UUID, Integer> parJoueur = scores.parJoueur();

        if (raison == SHKothFinEvent.Raison.ARRET) {
            d.zone(zone, "arret", "%zone%", zone.nom());
            plugin.getLogger().info("KoTH " + zone.id() + " arrêté à la main.");
            Bukkit.getPluginManager().callEvent(new SHKothFinEvent(zone, raison, null, parJoueur));
            return;
        }

        for (Scores.Entree saute : fin.sautes()) {
            d.zone(zone, "gagnant-hors-ligne", "%zone%", zone.nom(), "%joueur%", saute.nom(), "%points%", String.valueOf(saute.points()));
        }
        Player gagnant = null;
        if (fin.gagnant() == null) {
            d.zone(zone, "temps-ecoule", "%zone%", zone.nom());
            plugin.getLogger().info("KoTH " + zone.id() + " terminé sans vainqueur.");
        } else {
            gagnant = Bukkit.getPlayer(fin.gagnant().id());
            d.zone(zone, "capturee", "%zone%", zone.nom(), "%joueur%", fin.gagnant().nom(), "%points%", String.valueOf(fin.gagnant().points()));
            d.son(zone, plugin.reglages().sonVictoire);
            plugin.getLogger().info("KoTH " + zone.id() + " remporté par " + fin.gagnant().nom() + " (" + fin.gagnant().points() + " points).");
            plugin.victoires().enregistrer(fin.gagnant().id(), zone.id(), System.currentTimeMillis());
            donnerLesRecompenses(fin.classementEnLigne());
            annoncerLesRecords(fin.classementEnLigne());
        }
        Bukkit.getPluginManager().callEvent(new SHKothFinEvent(zone, raison, gagnant, parJoueur));
    }

    private void donnerLesRecompenses(List<Scores.Entree> enLigne) {
        for (Recompense r : zone.recompenses()) {
            if (r.rang() > enLigne.size()) {
                continue;
            }
            Scores.Entree e = enLigne.get(r.rang() - 1);
            String commande = r.pour(e.nom(), zone.id(), e.points(), r.rang());
            try {
                if (!Bukkit.dispatchCommand(Bukkit.getConsoleSender(), commande)) {
                    plugin.getLogger().warning("Récompense de " + zone.id() + " sans effet : " + commande);
                }
            } catch (RuntimeException ex) {
                plugin.getLogger().log(Level.WARNING, "Récompense de " + zone.id() + " en erreur : " + commande, ex);
            }
        }
    }

    /** La ligne de record de chaque participant encore connecté, quelques ticks après les annonces. */
    private void annoncerLesRecords(List<Scores.Entree> enLigne) {
        Reglages r = plugin.reglages();
        if (!r.recordActif || enLigne.isEmpty()) {
            return;
        }
        List<Scores.Entree> participants = new ArrayList<>(enLigne);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (Scores.Entree e : participants) {
                Player p = Bukkit.getPlayer(e.id());
                if (p != null) {
                    ligneDeRecord(p, e.points());
                }
            }
        }, r.recordDelaiTicks);
    }

    private void ligneDeRecord(Player p, int score) {
        Messages m = plugin.messages();
        PersistentDataContainer donnees = p.getPersistentDataContainer();
        NamespacedKey cle = plugin.cleRecord();
        Integer ancien = donnees.get(cle, PersistentDataType.INTEGER);
        RecordPerso.Resultat resultat = RecordPerso.decider(ancien, score);
        if (resultat.genre() != RecordPerso.Genre.GARDE) {
            donnees.set(cle, PersistentDataType.INTEGER, resultat.record());
        }
        switch (resultat.genre()) {
            case PREMIER -> m.envoyer(p, "record.premier", "%points%", points(score));
            case BATTU -> m.envoyer(p, "record.battu", "%points%", points(score), "%ancien%", String.valueOf(ancien));
            case GARDE -> m.envoyer(p, "record.garde", "%record%", points(ancien));
        }
    }

    private String points(int n) {
        return plugin.messages().texte(n == 1 ? "record.point-un" : "record.point-plusieurs", "%n%", String.valueOf(n));
    }
}
