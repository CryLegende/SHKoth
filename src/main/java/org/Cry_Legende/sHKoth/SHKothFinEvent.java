package org.Cry_Legende.sHKoth;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;

/**
 * Lancé à la fin d'une partie, une fois les annonces faites et les récompenses données, sur le fil principal.
 * Pour une partie arrêtée à la main ou sans vainqueur, {@link #getGagnant()} vaut null.
 */
public final class SHKothFinEvent extends Event {

    /** Pourquoi la partie s'est arrêtée. */
    public enum Raison {
        /** La durée de la partie est écoulée. */
        TEMPS,
        /** Un joueur a atteint les points de victoire de la zone. */
        POINTS,
        /** Arrêtée par un administrateur. */
        ARRET
    }

    private static final HandlerList HANDLERS = new HandlerList();

    private final Zone zone;
    private final Raison raison;
    private final Player gagnant;
    private final Map<UUID, Integer> scores;

    SHKothFinEvent(Zone zone, Raison raison, Player gagnant, Map<UUID, Integer> scores) {
        this.zone = zone;
        this.raison = raison;
        this.gagnant = gagnant;
        this.scores = scores;
    }

    public Zone getZone() {
        return zone;
    }

    public Raison getRaison() {
        return raison;
    }

    /** Le joueur qui gagne la zone, null s'il n'y en a pas. */
    public Player getGagnant() {
        return gagnant;
    }

    /** Les points de chaque joueur qui en a marqué, du meilleur au moins bon. */
    public Map<UUID, Integer> getScores() {
        return scores;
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
