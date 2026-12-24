package org.Cry_Legende.sHKoth;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.Cry_Legende.socle.Couleurs;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** Les annonces : celles d'une zone (portée de config.yml) et celles de tout le serveur. */
final class Diffusion {

    private final SHKoth plugin;

    Diffusion(SHKoth plugin) {
        this.plugin = plugin;
    }

    /** Les joueurs qui reçoivent les annonces d'une zone. */
    List<Player> auditoire(Zone zone) {
        Reglages r = plugin.reglages();
        if (r.portee == Reglages.Portee.SERVEUR) {
            return new ArrayList<>(Bukkit.getOnlinePlayers());
        }
        World monde = Bukkit.getWorld(zone.monde());
        if (monde == null) {
            return List.of();
        }
        List<Player> joueurs = monde.getPlayers();
        if (r.portee == Reglages.Portee.RAYON && zone.complete()) {
            double max = r.rayon * r.rayon;
            List<Player> proches = new ArrayList<>();
            for (Player p : joueurs) {
                double dx = p.getX() - zone.centreX();
                double dy = p.getY() - zone.centreY();
                double dz = p.getZ() - zone.centreZ();
                if (dx * dx + dy * dy + dz * dz <= max) {
                    proches.add(p);
                }
            }
            return proches;
        }
        return joueurs;
    }

    /** Envoie le message de messages.yml à l'auditoire de la zone ; un texte vide ne part pas. */
    void zone(Zone zone, String cle, String... remplacements) {
        Messages m = plugin.messages();
        if (m.vide(cle)) {
            return;
        }
        Component texte = m.get(cle, remplacements);
        for (Player p : auditoire(zone)) {
            p.sendMessage(texte);
        }
    }

    void son(Zone zone, Son son) {
        if (son == null) {
            return;
        }
        for (Player p : auditoire(zone)) {
            son.jouer(p);
        }
    }

    /** Message à tous les joueurs connectés (et à la console) ; un texte vide ne part pas. */
    void serveur(String texteAvecCodes) {
        if (texteAvecCodes == null || texteAvecCodes.isEmpty()) {
            return;
        }
        Bukkit.getServer().sendMessage(Couleurs.composant(texteAvecCodes));
    }

    /**
     * L'annonce de début pour tout le serveur : cliquable quand {@code annonces.commande-clic} est rempli (le survol dit
     * où le clic mène).
     */
    void serveurCliquable(String texteAvecCodes) {
        if (texteAvecCodes == null || texteAvecCodes.isEmpty()) {
            return;
        }
        Component texte = Couleurs.composant(texteAvecCodes);
        String commande = plugin.reglages().commandeClic;
        if (!commande.isEmpty()) {
            texte = cliquable(texte, commande);
        }
        Bukkit.getServer().sendMessage(texte);
    }

    /** Le texte devient un bouton : le clic lance la commande, le survol (messages.yml, clé {@code survol-clic}) l'explique. */
    Component cliquable(Component texte, String commande) {
        String c = commande.startsWith("/") ? commande : "/" + commande;
        Messages m = plugin.messages();
        Component avecClic = texte.clickEvent(ClickEvent.runCommand(c));
        if (m.vide("survol-clic")) {
            return avecClic;
        }
        return avecClic.hoverEvent(HoverEvent.showText(m.get("survol-clic", "%commande%", c)));
    }
}
