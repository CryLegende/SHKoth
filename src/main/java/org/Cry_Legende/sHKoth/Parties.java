package org.Cry_Legende.sHKoth;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Les parties en cours : une par zone au plus. Un seul minuteur sert toutes les parties, il n'existe que tant qu'une
 * partie tourne. À chaque passage il avance chaque partie avec les joueurs de son monde seulement, puis refait
 * l'instantané « zone la plus proche » de chaque joueur, lu par les placeholders.
 */
final class Parties {

    /** La partie la plus proche d'un joueur et s'il est assez près pour que {@code %shkoth_proche%} vaille oui. */
    record Proche(Partie partie, boolean proche) {
    }

    enum Depart { OK, DEJA, INCOMPLETE, MONDE_ABSENT }

    private final SHKoth plugin;
    private final Bilan bilan;
    private final Map<String, Partie> actives = new ConcurrentHashMap<>();
    private BukkitTask minuteur;
    private int periode = 20;
    private volatile Map<UUID, Proche> proches = Map.of();

    Parties(SHKoth plugin) {
        this.plugin = plugin;
        this.bilan = new Bilan(plugin);
    }

    Bilan bilan() {
        return bilan;
    }

    /** Le jeu d'un joueur a oublié ce qu'on lui montrait : les colonnes lui seront renvoyées. */
    void oublier(UUID joueur) {
        actives.values().forEach(p -> p.oublier(joueur));
    }

    private static String cle(String id) {
        return id.toLowerCase(Locale.ROOT);
    }

    /** Ticks entre deux passages du minuteur en cours. */
    int periode() {
        return periode;
    }

    Depart demarrer(Zone zone, boolean planifiee) {
        if (!zone.complete()) {
            return Depart.INCOMPLETE;
        }
        if (Bukkit.getWorld(zone.monde()) == null) {
            return Depart.MONDE_ABSENT;
        }
        Partie partie = new Partie(plugin, zone);
        if (actives.putIfAbsent(cle(zone.id()), partie) != null) {
            return Depart.DEJA;
        }
        plugin.getLogger().info("KoTH " + zone.id() + " démarré (" + zone.dureeMax() + " s, " + (planifiee ? "planning" : "à la main") + ").");
        partie.demarrer();
        if (minuteur == null) {
            periode = plugin.reglages().intervalleTicks;
            minuteur = Bukkit.getScheduler().runTaskTimer(plugin, this::passer, periode, periode);
        }
        return Depart.OK;
    }

    boolean enCours(String id) {
        return actives.containsKey(cle(id));
    }

    Partie partie(String id) {
        return actives.get(cle(id));
    }

    Collection<Partie> toutes() {
        return new ArrayList<>(actives.values());
    }

    int nombre() {
        return actives.size();
    }

    Proche proche(UUID joueur) {
        return proches.get(joueur);
    }

    /** Arrête une partie à la main, sans vainqueur. */
    boolean arreter(String id) {
        Partie p = actives.remove(cle(id));
        if (p == null) {
            return false;
        }
        p.terminer(SHKothFinEvent.Raison.ARRET);
        apresChangement();
        return true;
    }

    int arreterTout() {
        int n = 0;
        for (Partie p : new ArrayList<>(actives.values())) {
            if (arreter(p.zone.id())) {
                n++;
            }
        }
        return n;
    }

    /** Arrêt du plugin : parties arrêtées sans gagnant ni annonce, surbrillances et hologrammes retirés. */
    void fermer() {
        if (minuteur != null) {
            minuteur.cancel();
            minuteur = null;
        }
        for (Partie p : actives.values()) {
            p.nettoyer();
        }
        actives.clear();
        proches = Map.of();
    }

    private void apresChangement() {
        if (actives.isEmpty()) {
            if (minuteur != null) {
                minuteur.cancel();
                minuteur = null;
            }
            proches = Map.of();
            bilan.publier();
        }
    }

    // ------------------------------------------------------------------ le minuteur

    private void passer() {
        Map<String, List<Player>> parMonde = new HashMap<>();
        for (Partie partie : new ArrayList<>(actives.values())) {
            World monde = Bukkit.getWorld(partie.zone.monde());
            if (monde == null) {
                plugin.getLogger().warning("Le monde « " + partie.zone.monde() + " » n'est plus chargé : KoTH " + partie.zone.id() + " arrêté.");
                actives.remove(cle(partie.zone.id()));
                partie.nettoyer();
                continue;
            }
            List<Player> joueurs = parMonde.computeIfAbsent(cle(partie.zone.monde()), k -> monde.getPlayers());
            try {
                SHKothFinEvent.Raison fin = partie.avancer(joueurs);
                if (fin != null) {
                    actives.remove(cle(partie.zone.id()));
                    partie.terminer(fin);
                }
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.SEVERE, "Erreur pendant le KoTH " + partie.zone.id() + " : partie arrêtée", e);
                actives.remove(cle(partie.zone.id()));
                partie.nettoyer();
            }
        }
        if (actives.isEmpty()) {
            apresChangement();
            return;
        }
        refaireLesProches(parMonde);
    }

    /** Pour chaque joueur d'un monde où une partie tourne : la zone la plus proche, et s'il en est assez près. */
    private void refaireLesProches(Map<String, List<Player>> parMonde) {
        double distanceMax = plugin.reglages().distanceProche;
        Map<UUID, Proche> neuf = new HashMap<>();
        Map<UUID, Double> distances = new HashMap<>();
        for (Partie partie : actives.values()) {
            List<Player> joueurs = parMonde.get(cle(partie.zone.monde()));
            if (joueurs == null) {
                continue;
            }
            for (Player p : joueurs) {
                double d = partie.zone.distance(p.getX(), p.getY(), p.getZ());
                Double precedente = distances.get(p.getUniqueId());
                if (precedente == null || d < precedente) {
                    distances.put(p.getUniqueId(), d);
                    neuf.put(p.getUniqueId(), new Proche(partie, d <= distanceMax));
                }
            }
        }
        proches = neuf;
    }
}
