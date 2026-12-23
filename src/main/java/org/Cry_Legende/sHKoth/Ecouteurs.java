package org.Cry_Legende.sHKoth;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

/** À la connexion : retient le pseudo pour le classement et recopie l'ancien record personnel s'il y en a un. */
final class Ecouteurs implements Listener {

    private final SHKoth plugin;

    Ecouteurs(SHKoth plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void connexion(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        plugin.victoires().retenirNom(p.getUniqueId(), p.getName());
        plugin.convertirRecord(p);
    }

    @EventHandler
    public void reapparition(PlayerRespawnEvent e) {
        plugin.parties().oublier(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void changementDeMonde(PlayerChangedWorldEvent e) {
        plugin.parties().oublier(e.getPlayer().getUniqueId());
    }
}
