package org.Cry_Legende.sHKoth;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code /koth} (information pour les joueurs) et {@code /shkoth} (administration). Chaque sous-commande d'administration a sa
 * permission {@code shkoth.admin.<sous-commande>} ; toutes marchent depuis la console sauf celles qui ont besoin d'une
 * position (tp, pos1, pos2).
 */
final class Commandes implements TabExecutor {

    private static final String PERMISSION_UTILISER = "shkoth.use";
    private static final List<String> SOUS_COMMANDES = List.of("start", "stop", "stopall", "list", "tp", "create", "pos1", "pos2",
            "delete", "reload", "resetwins", "info");
    private static final List<String> AVEC_ZONE = List.of("start", "stop", "tp", "pos1", "pos2", "delete");

    private final SHKoth plugin;
    /** Suppression à confirmer en retapant la commande avant « fin ». */
    private record Attente(String zone, long fin) {
    }

    private final Map<String, Attente> suppressions = new ConcurrentHashMap<>();

    Commandes(SHKoth plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender expediteur, Command commande, String alias, String[] args) {
        if (commande.getName().equalsIgnoreCase("koth")) {
            informer(expediteur);
            return true;
        }
        String sous = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        if (!SOUS_COMMANDES.contains(sous)) {
            usage(expediteur);
            return true;
        }
        if (!expediteur.hasPermission("shkoth.admin." + sous)) {
            msg(expediteur, "admin.pas-de-permission");
            return true;
        }
        switch (sous) {
            case "start" -> demarrer(expediteur, args);
            case "stop" -> arreter(expediteur, args);
            case "stopall" -> msg(expediteur, "admin.tout-arrete", "%nombre%", String.valueOf(plugin.parties().arreterTout()));
            case "list" -> lister(expediteur);
            case "tp" -> aller(expediteur, args);
            case "create" -> creer(expediteur, args);
            case "pos1" -> poser(expediteur, args, 1);
            case "pos2" -> poser(expediteur, args, 2);
            case "delete" -> supprimer(expediteur, args);
            case "reload" -> {
                if (plugin.recharger(expediteur)) {
                    msg(expediteur, "admin.recharge");
                }
            }
            case "resetwins" -> reinitialiser(expediteur, args);
            case "info" -> etat(expediteur);
            default -> usage(expediteur);
        }
        return true;
    }

    private void msg(CommandSender cible, String cle, String... r) {
        plugin.messages().envoyer(cible, cle, r);
    }

    // ------------------------------------------------------------------ /koth

    private void informer(CommandSender expediteur) {
        if (!expediteur.hasPermission(PERMISSION_UTILISER)) {
            msg(expediteur, "admin.pas-de-permission");
            return;
        }
        Messages m = plugin.messages();
        msg(expediteur, "koth.entete");
        Planificateur.Echeance prochaine = plugin.planificateur().prochaine();
        if (prochaine == null) {
            msg(expediteur, "koth.aucune-prevue");
        } else {
            long secondes = Math.max(0, prochaine.quand().toEpochSecond() - ZonedDateTime.now(plugin.reglages().fuseau).toEpochSecond());
            msg(expediteur, "koth.prochaine", "%date%", plugin.dateCourte(prochaine.quand()),
                    "%delai%", Temps.courtDouble(secondes, m.unites()));
        }
        List<Partie> parties = new ArrayList<>(plugin.parties().toutes());
        if (parties.isEmpty()) {
            msg(expediteur, "koth.aucune-en-cours");
        } else {
            msg(expediteur, "koth.en-cours");
            for (Partie p : parties) {
                msg(expediteur, "koth.partie", "%zone%", p.zone.nom(),
                        "%joueur%", p.capteur() == null ? m.brut("placeholders.aucun") : p.capteur(),
                        "%temps%", p.temps(p.restantSecondes()));
            }
            String clic = plugin.reglages().commandeClic;
            if (!clic.isEmpty() && !m.vide("koth.bouton") && expediteur instanceof Player joueur) {
                Component bouton = plugin.diffusion().cliquable(m.get("koth.bouton"), clic);
                joueur.sendMessage(bouton);
            }
        }
        if (expediteur instanceof Player joueur) {
            msg(expediteur, "koth.victoires", "%victoires%", String.valueOf(plugin.victoires().total(joueur.getUniqueId())),
                    "%mois%", String.valueOf(plugin.victoires().ceMois(joueur.getUniqueId(), plugin.reglages().fuseau)));
        }
    }

    // ------------------------------------------------------------------ /shkoth

    private void usage(CommandSender expediteur) {
        List<String> permises = new ArrayList<>();
        for (String s : SOUS_COMMANDES) {
            if (expediteur.hasPermission("shkoth.admin." + s)) {
                permises.add(s);
            }
        }
        if (permises.isEmpty()) {
            msg(expediteur, "admin.pas-de-permission");
            return;
        }
        msg(expediteur, "admin.usage", "%sous-commandes%", String.join("|", permises));
    }

    private Zone zoneDe(CommandSender expediteur, String[] args, String sous) {
        if (args.length < 2) {
            msg(expediteur, "admin.usage-zone", "%sous-commande%", sous);
            return null;
        }
        Zone zone = plugin.zones().get(args[1]);
        if (zone == null) {
            msg(expediteur, "admin.zone-inconnue", "%zone%", args[1]);
        }
        return zone;
    }

    private void demarrer(CommandSender expediteur, String[] args) {
        Zone zone = zoneDe(expediteur, args, "start");
        if (zone == null) {
            return;
        }
        switch (plugin.parties().demarrer(zone, false)) {
            case OK -> msg(expediteur, "admin.demarree", "%zone%", zone.nom());
            case DEJA -> msg(expediteur, "admin.deja-en-cours", "%zone%", zone.nom());
            case INCOMPLETE -> msg(expediteur, "admin.zone-incomplete", "%zone%", zone.id());
            case MONDE_ABSENT -> msg(expediteur, "admin.monde-absent", "%monde%", zone.monde());
        }
    }

    private void arreter(CommandSender expediteur, String[] args) {
        Zone zone = zoneDe(expediteur, args, "stop");
        if (zone == null) {
            return;
        }
        if (plugin.parties().arreter(zone.id())) {
            msg(expediteur, "admin.arretee", "%zone%", zone.nom());
        } else {
            msg(expediteur, "admin.pas-en-cours", "%zone%", zone.nom());
        }
    }

    private void lister(CommandSender expediteur) {
        msg(expediteur, "admin.liste-entete", "%nombre%", String.valueOf(plugin.zones().toutes().size()));
        for (Zone z : plugin.zones().toutes()) {
            String etat = plugin.parties().enCours(z.id()) ? "admin.etat-en-cours"
                    : !z.complete() ? "admin.etat-incomplete" : !z.actif() ? "admin.etat-inactive" : "admin.etat-prete";
            msg(expediteur, "admin.liste-zone", "%id%", z.id(), "%zone%", z.nom(), "%monde%", z.monde(),
                    "%minimum%", String.valueOf(z.minimumJoueurs()), "%etat%", plugin.messages().brut(etat));
        }
    }

    private void aller(CommandSender expediteur, String[] args) {
        Player joueur = joueur(expediteur);
        Zone zone = joueur == null ? null : zoneDe(expediteur, args, "tp");
        if (zone == null) {
            return;
        }
        org.bukkit.World monde = zone.complete() ? Bukkit.getWorld(zone.monde()) : null;
        if (monde == null) {
            msg(expediteur, zone.complete() ? "admin.monde-absent" : "admin.zone-incomplete", "%monde%", zone.monde(), "%zone%", zone.id());
            return;
        }
        joueur.teleportAsync(new org.bukkit.Location(monde, zone.centreX(), zone.minY(), zone.centreZ(),
                joueur.getLocation().getYaw(), joueur.getLocation().getPitch()));
        msg(expediteur, "admin.teleporte", "%zone%", zone.nom());
    }

    private void creer(CommandSender expediteur, String[] args) {
        if (args.length < 2) {
            msg(expediteur, "admin.usage-zone", "%sous-commande%", "create");
            return;
        }
        String id = args[1];
        if (!Zones.idValide(id)) {
            msg(expediteur, "admin.nom-invalide", "%zone%", id);
            return;
        }
        if (plugin.zones().get(id) != null) {
            msg(expediteur, "admin.zone-existe", "%zone%", id);
            return;
        }
        String monde = expediteur instanceof Player p ? p.getWorld().getName() : plugin.reglages().zonesDefauts.getString("monde", "world");
        try {
            plugin.zones().creer(id, monde, plugin.reglages());
            msg(expediteur, "admin.creee", "%zone%", id, "%monde%", monde);
        } catch (IOException e) {
            plugin.getLogger().warning("Zone " + id + " non créée : " + e.getMessage());
            msg(expediteur, "admin.ecriture-impossible", "%erreur%", String.valueOf(e.getMessage()));
        }
    }

    private void poser(CommandSender expediteur, String[] args, int numero) {
        Player joueur = joueur(expediteur);
        Zone zone = joueur == null ? null : zoneDe(expediteur, args, "pos" + numero);
        if (zone == null) {
            return;
        }
        try {
            Zone nouvelle = plugin.zones().poserCoin(zone.id(), numero, joueur.getLocation(), plugin.reglages());
            Coin coin = numero == 1 ? nouvelle.coin1() : nouvelle.coin2();
            msg(expediteur, "admin.coin-pose", "%numero%", String.valueOf(numero), "%zone%", nouvelle.id(), "%position%", coin.ecrire());
            if (nouvelle.complete()) {
                msg(expediteur, "admin.zone-complete", "%zone%", nouvelle.id());
            }
        } catch (IOException e) {
            plugin.getLogger().warning("Zone " + zone.id() + " non modifiée : " + e.getMessage());
            msg(expediteur, "admin.ecriture-impossible", "%erreur%", String.valueOf(e.getMessage()));
        }
    }

    private void supprimer(CommandSender expediteur, String[] args) {
        Zone zone = zoneDe(expediteur, args, "delete");
        if (zone == null) {
            return;
        }
        if (plugin.parties().enCours(zone.id())) {
            msg(expediteur, "admin.suppression-en-cours", "%zone%", zone.id());
            return;
        }
        String qui = expediteur.getName();
        long maintenant = System.currentTimeMillis();
        Attente attente = suppressions.get(qui);
        if (attente == null || !attente.zone().equals(zone.id()) || attente.fin() < maintenant) {
            int secondes = plugin.reglages().confirmationSecondes;
            suppressions.put(qui, new Attente(zone.id(), maintenant + secondes * 1000L));
            msg(expediteur, "admin.suppression-confirmer", "%zone%", zone.id(), "%secondes%", String.valueOf(secondes));
            return;
        }
        suppressions.remove(qui);
        try {
            plugin.zones().supprimer(zone.id());
            msg(expediteur, "admin.supprimee", "%zone%", zone.id());
        } catch (IOException e) {
            plugin.getLogger().warning("Zone " + zone.id() + " non supprimée : " + e.getMessage());
            msg(expediteur, "admin.ecriture-impossible", "%erreur%", String.valueOf(e.getMessage()));
        }
    }

    private void reinitialiser(CommandSender expediteur, String[] args) {
        if (args.length < 2) {
            msg(expediteur, "admin.usage-joueur", "%sous-commande%", "resetwins");
            return;
        }
        UUID id = null;
        String nom = args[1];
        try {
            id = UUID.fromString(args[1]);
        } catch (IllegalArgumentException e) {
            OfflinePlayer connu = Bukkit.getOfflinePlayerIfCached(args[1]);
            if (connu == null) {
                connu = Bukkit.getPlayerExact(args[1]);
            }
            if (connu != null) {
                id = connu.getUniqueId();
                nom = connu.getName() == null ? args[1] : connu.getName();
            }
        }
        if (id == null) {
            msg(expediteur, "admin.joueur-inconnu", "%joueur%", args[1]);
            return;
        }
        String affiche = nom;
        plugin.victoires().reinitialiser(id, effacees -> {
            if (effacees < 0) {
                msg(expediteur, "admin.base-injoignable");
            } else {
                msg(expediteur, "admin.victoires-effacees", "%joueur%", affiche, "%nombre%", String.valueOf(effacees));
            }
        });
    }

    private void etat(CommandSender expediteur) {
        Messages m = plugin.messages();
        msg(expediteur, "admin.info-entete");
        msg(expediteur, "admin.info-zones", "%nombre%", String.valueOf(plugin.zones().toutes().size()),
                "%actives%", String.valueOf(plugin.zones().toutes().stream().filter(Zone::actif).count()));
        msg(expediteur, "admin.info-parties", "%nombre%", String.valueOf(plugin.parties().nombre()));
        Planificateur.Echeance e = plugin.planificateur().prochaine();
        msg(expediteur, "admin.info-prochaine", "%date%", e == null ? m.brut("placeholders.aucun") : e.quand().toLocalDateTime().toString().replace('T', ' ')
                + " " + e.quand().getZone(), "%paliers%", e == null ? "" : String.join(", ", e.paliers()));
        msg(expediteur, "admin.info-victoires", "%joueurs%", String.valueOf(plugin.victoires().joueurs()));
    }

    private Player joueur(CommandSender expediteur) {
        if (expediteur instanceof Player p) {
            return p;
        }
        msg(expediteur, "admin.joueur-requis");
        return null;
    }

    // ------------------------------------------------------------------ complétion

    @Override
    public List<String> onTabComplete(CommandSender expediteur, Command commande, String alias, String[] args) {
        List<String> propositions = new ArrayList<>();
        if (commande.getName().equalsIgnoreCase("koth")) {
            return propositions;
        }
        String tape = args[args.length - 1].toLowerCase(Locale.ROOT);
        if (args.length == 1) {
            for (String s : SOUS_COMMANDES) {
                if (expediteur.hasPermission("shkoth.admin." + s)) {
                    propositions.add(s);
                }
            }
        } else if (args.length == 2) {
            String sous = args[0].toLowerCase(Locale.ROOT);
            if (expediteur.hasPermission("shkoth.admin." + sous)) {
                if (AVEC_ZONE.contains(sous)) {
                    propositions.addAll(plugin.zones().ids());
                } else if (sous.equals("resetwins")) {
                    Bukkit.getOnlinePlayers().forEach(p -> propositions.add(p.getName()));
                }
            }
        }
        propositions.removeIf(s -> !s.toLowerCase(Locale.ROOT).startsWith(tape));
        return propositions;
    }
}
