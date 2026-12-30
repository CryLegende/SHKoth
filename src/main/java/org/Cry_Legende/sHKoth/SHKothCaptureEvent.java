package org.Cry_Legende.sHKoth;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Lancé quand celui qui tient une zone change, sur le fil principal : au départ d'une partie (personne ne la tient encore), à chaque prise et à
 * chaque perte. {@link SHKothFinEvent} dit la fin.
 */
public final class SHKothCaptureEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Zone zone;
    private final Player capteur;

    SHKothCaptureEvent(Zone zone, Player capteur) {
        this.zone = zone;
        this.capteur = capteur;
    }

    public Zone getZone() {
        return zone;
    }

    /** Le joueur qui tient maintenant la zone, null si personne ne la tient. */
    public Player getCapteur() {
        return capteur;
    }

    @NotNull
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
