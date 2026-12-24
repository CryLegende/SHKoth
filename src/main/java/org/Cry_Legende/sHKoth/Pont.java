package org.Cry_Legende.sHKoth;

import org.Cry_Legende.socle.PontServeur;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

/** Une entité montrée aux joueurs sans qu'elle existe dans le monde : ses paquets, fabriqués par le serveur (voir {@link PontServeur}). */
final class Pont {

    private final PontServeur serveur;

    private Pont(PontServeur serveur) {
        this.serveur = serveur;
    }

    /** @throws ReflectiveOperationException quand ce serveur n'expose pas ce qu'il faut : le plugin ne montre rien */
    static Pont creer() throws ReflectiveOperationException {
        return new Pont(PontServeur.creer());
    }

    /** Paquet d'apparition de l'entité à un endroit. */
    Object apparition(Entity e, double x, double y, double z) {
        return serveur.apparition(serveur.type(serveur.handle(e)), e.getEntityId(), e.getUniqueId(), x, y, z, 0f, 0f, 0, 0d);
    }

    /** Tout ce qui distingue l'entité d'une entité neuve, tel qu'elle est réglée à cet instant. */
    Object donnees(Entity e) {
        return serveur.donnees(e.getEntityId(), serveur.valeurs(serveur.handle(e)));
    }

    Object retrait(Entity e) {
        return serveur.retrait(e.getEntityId());
    }

    void envoyer(Player joueur, Object paquet) {
        serveur.envoyer(joueur, paquet);
    }
}
