package org.Cry_Legende.sHKoth;

import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Le planning : compare l'heure aux prochains départs de chaque palier (le calcul d'une échéance ne se refait qu'après un
 * départ ou un rechargement) et fait trois choses.
 * <ul>
 *   <li>Annonces avant un départ, à tous les joueurs connectés, seulement si une zone démarrera vraiment (mêmes règles que
 *   le départ : zone active, complète, libre, assez de joueurs en ligne).</li>
 *   <li>Départ des zones du palier : une tirée au sort parmi celles qui peuvent démarrer, ou toutes.</li>
 *   <li>Annonce de début à tous les joueurs, une seule fois par départ même si plusieurs paliers partent ensemble.</li>
 * </ul>
 * Un départ ou une annonce en retard de plus de {@code planning.retard-max-secondes} (serveur figé, plugin chargé trop tard)
 * est sauté.
 */
final class Planificateur {

    /** Le prochain départ, pour les placeholders et /koth. */
    record Echeance(ZonedDateTime quand, List<String> paliers) {
    }

    /** Les zones d'un palier qui démarreraient maintenant, et celles qui n'ont pas assez de joueurs. */
    record Selection(List<Zone> pretes, List<Zone> manquentDeJoueurs) {
    }

    private final SHKoth plugin;
    private volatile Planning planning = Planning.VIDE;
    private BukkitTask tache;
    private final Map<String, ZonedDateTime> prochains = new HashMap<>();
    private final Map<String, Long> envoyees = new HashMap<>();
    private final java.util.Set<String> inconnues = new java.util.HashSet<>();
    private volatile Echeance prochaine;

    Planificateur(SHKoth plugin) {
        this.plugin = plugin;
    }

    void demarrer(Planning lu) {
        planning = lu;
        // Un départ tombé pendant le démarrage du serveur part encore : verifier() refuse ceux qui ont trop de retard
        recalculer(maintenant().minusSeconds(plugin.reglages().retardMaxSecondes));
        int ticks = plugin.reglages().planningVerificationTicks;
        tache = Bukkit.getScheduler().runTaskTimer(plugin, this::verifier, ticks, ticks);
    }

    void arreter() {
        if (tache != null) {
            tache.cancel();
            tache = null;
        }
    }

    /** Planning et zones relus : les prochains départs sont recalculés, ce qui a déjà été annoncé n'est pas annoncé deux fois. */
    void recharger(Planning lu) {
        // Un départ dû à cette seconde part maintenant : recalculé, il serait repoussé à la fois suivante
        verifier();
        arreter();
        planning = lu;
        inconnues.clear();
        recalculer(maintenant());
        int ticks = plugin.reglages().planningVerificationTicks;
        tache = Bukkit.getScheduler().runTaskTimer(plugin, this::verifier, ticks, ticks);
    }

    Echeance prochaine() {
        return prochaine;
    }

    private ZonedDateTime maintenant() {
        return ZonedDateTime.now(plugin.reglages().fuseau);
    }

    /** Le premier départ de chaque palier après cet instant. */
    private void recalculer(ZonedDateTime apres) {
        prochains.clear();
        for (Planning.Palier p : planning.paliers) {
            if (!p.actif()) {
                continue;
            }
            ZonedDateTime t = p.prochain(apres);
            if (t != null) {
                prochains.put(p.id(), t);
            }
        }
        publier();
    }

    private void publier() {
        ZonedDateTime meilleur = null;
        for (ZonedDateTime t : prochains.values()) {
            if (meilleur == null || t.isBefore(meilleur)) {
                meilleur = t;
            }
        }
        if (meilleur == null) {
            prochaine = null;
            return;
        }
        List<String> ids = new ArrayList<>();
        for (Map.Entry<String, ZonedDateTime> e : prochains.entrySet()) {
            if (e.getValue().toInstant().equals(meilleur.toInstant())) {
                ids.add(e.getKey());
            }
        }
        prochaine = new Echeance(meilleur, ids);
    }

    // ------------------------------------------------------------------ à chaque vérification

    private void verifier() {
        if (prochains.isEmpty()) {
            return;
        }
        Instant maintenant = Instant.now();
        Reglages r = plugin.reglages();

        // Les annonces d'avant, par moment de départ
        Map<Instant, List<Planning.Palier>> parMoment = new LinkedHashMap<>();
        for (Planning.Palier p : planning.paliers) {
            ZonedDateTime t = prochains.get(p.id());
            if (t != null) {
                parMoment.computeIfAbsent(t.toInstant(), k -> new ArrayList<>()).add(p);
            }
        }
        for (Map.Entry<Instant, List<Planning.Palier>> e : parMoment.entrySet()) {
            Instant moment = e.getKey();
            if (!maintenant.isBefore(moment)) {
                continue;
            }
            for (Planning.Annonce a : planning.annonces) {
                annoncer("G|" + moment.getEpochSecond() + "|" + a.secondesAvant(), moment, a, e.getValue(), maintenant, r);
            }
            for (Planning.Palier p : e.getValue()) {
                for (Planning.Annonce a : p.annonces()) {
                    annoncer("P|" + p.id() + "|" + moment.getEpochSecond() + "|" + a.secondesAvant(), moment, a, List.of(p), maintenant, r);
                }
            }
        }

        // Les départs
        List<Zone> demarrees = new ArrayList<>();
        boolean change = false;
        for (Planning.Palier p : planning.paliers) {
            ZonedDateTime t = prochains.get(p.id());
            if (t == null || maintenant.isBefore(t.toInstant())) {
                continue;
            }
            change = true;
            long retard = maintenant.getEpochSecond() - t.toInstant().getEpochSecond();
            if (retard > r.retardMaxSecondes) {
                plugin.getLogger().warning("Départ du palier « " + p.id() + " » prévu " + t + " sauté : " + retard + " s de retard.");
            } else {
                demarrees.addAll(lancer(p));
            }
            ZonedDateTime suivant = p.prochain(maintenant().isAfter(t) ? maintenant() : t);
            if (suivant == null) {
                prochains.remove(p.id());
            } else {
                prochains.put(p.id(), suivant);
            }
        }
        if (change) {
            publier();
            envoyees.values().removeIf(quand -> quand < maintenant.getEpochSecond() - 3600);
        }
        if (!demarrees.isEmpty()) {
            annonceDeDebut(demarrees);
        }
    }

    private void annoncer(String cle, Instant moment, Planning.Annonce a, List<Planning.Palier> paliers, Instant maintenant, Reglages r) {
        Instant quand = moment.minusSeconds(a.secondesAvant());
        if (maintenant.isBefore(quand) || envoyees.containsKey(cle)) {
            return;
        }
        // Marquée dans tous les cas : une annonce ne se rattrape pas quelques secondes plus tard
        envoyees.put(cle, moment.getEpochSecond());
        if (maintenant.getEpochSecond() - quand.getEpochSecond() > r.retardMaxSecondes) {
            return;
        }
        int connectes = Bukkit.getOnlinePlayers().size();
        List<String> noms = new ArrayList<>();
        for (Planning.Palier p : paliers) {
            for (Zone z : choisir(p, connectes).pretes()) {
                if (!noms.contains(z.nom())) {
                    noms.add(z.nom());
                }
            }
        }
        if (noms.isEmpty()) {
            return;
        }
        Messages m = plugin.messages();
        String texte = m.remplacer(a.message(),
                "%zones%", String.join("&7, ", noms),
                "%temps%", Temps.formater(a.secondesAvant(), r.formatTemps, m.unites()),
                "%secondes%", String.valueOf(a.secondesAvant()));
        plugin.diffusion().serveur(texte);
    }

    /** Les zones du palier qui démarreraient avec ce nombre de joueurs connectés. */
    Selection choisir(Planning.Palier palier, int connectes) {
        List<Zone> pretes = new ArrayList<>();
        List<Zone> manque = new ArrayList<>();
        for (String id : palier.zones()) {
            Zone z = plugin.zones().get(id);
            if (z == null) {
                if (inconnues.add(palier.id() + "/" + id)) {
                    plugin.getLogger().warning("planning.yml, palier « " + palier.id() + " » : la zone « " + id + " » n'existe pas.");
                }
                continue;
            }
            if (!z.actif() || !z.complete() || plugin.parties().enCours(z.id()) || Bukkit.getWorld(z.monde()) == null) {
                continue;
            }
            if (z.minimumJoueurs() > connectes) {
                manque.add(z);
            } else {
                pretes.add(z);
            }
        }
        return new Selection(pretes, manque);
    }

    private List<Zone> lancer(Planning.Palier palier) {
        Selection s = choisir(palier, Bukkit.getOnlinePlayers().size());
        for (Zone z : s.manquentDeJoueurs()) {
            plugin.diffusion().zone(z, "pas-assez-de-joueurs", "%zone%", z.nom(), "%minimum%", String.valueOf(z.minimumJoueurs()),
                    "%joueurs%", String.valueOf(Bukkit.getOnlinePlayers().size()));
        }
        List<Zone> aLancer = s.pretes();
        if (palier.aleatoire() && aLancer.size() > 1) {
            aLancer = List.of(aLancer.get(ThreadLocalRandom.current().nextInt(aLancer.size())));
        }
        List<Zone> lancees = new ArrayList<>();
        for (Zone z : aLancer) {
            if (plugin.parties().demarrer(z, true) == Parties.Depart.OK) {
                lancees.add(z);
            }
        }
        if (lancees.isEmpty()) {
            plugin.getLogger().info("Palier « " + palier.id() + " » : aucune zone ne démarre (" + s.manquentDeJoueurs().size()
                    + " zone(s) sans assez de joueurs).");
        }
        return lancees;
    }

    private void annonceDeDebut(List<Zone> demarrees) {
        Messages m = plugin.messages();
        if (m.vide("serveur-debut")) {
            return;
        }
        List<String> noms = new ArrayList<>();
        for (Zone z : demarrees) {
            noms.add(z.nom());
        }
        plugin.diffusion().serveurCliquable(m.texte("serveur-debut", "%zones%", String.join("&7, ", noms),
                "%nombre%", String.valueOf(demarrees.size())));
    }
}
