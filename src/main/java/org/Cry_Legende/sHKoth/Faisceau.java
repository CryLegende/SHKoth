package org.Cry_Legende.sHKoth;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * La colonne de lumière d'une zone ouverte : un bloc affiché, étiré en hauteur, montré par paquets aux joueurs du monde.
 * Elle n'existe pas dans le monde. Un joueur reçoit deux paquets quand il la découvre, un seul quand elle change de
 * couleur, rien sinon. Fil principal, sauf {@link #oublier}.
 */
final class Faisceau {

    private final Pont pont;
    private final BlockDisplay modele;
    private final double x, y, z;
    private final double portee;
    private final Object ajout, libre, tenu, retrait;
    /** Les joueurs à qui la colonne est montrée ; un joueur en est retiré depuis le fil de son monde ({@link #oublier}). */
    private final Map<UUID, Player> voient = new ConcurrentHashMap<>();
    private boolean rouge;

    Faisceau(Pont pont, World monde, double x, double y, double z, Reglages r) {
        this.pont = pont;
        this.x = x;
        this.y = y;
        this.z = z;
        this.portee = r.faisceauDistance;
        float l = r.faisceauLargeur;
        modele = monde.createEntity(new Location(monde, x, y, z), BlockDisplay.class);
        modele.setBrightness(new Display.Brightness(15, 15));
        modele.setTransformation(new Transformation(new Vector3f(-l / 2, 0, -l / 2), new Quaternionf(),
                new Vector3f(l, r.faisceauHauteur, l), new Quaternionf()));
        modele.setDisplayWidth(Math.max(1f, l));
        modele.setDisplayHeight(r.faisceauHauteur);
        modele.setViewRange((float) (portee / 64.0));
        modele.setBlock(r.faisceauTenu.createBlockData());
        tenu = pont.donnees(modele);
        modele.setBlock(r.faisceauLibre.createBlockData());
        libre = pont.donnees(modele);
        ajout = pont.apparition(modele, x, y, z);
        retrait = pont.retrait(modele);
    }

    /** Un passage : les joueurs du monde de la zone, et si quelqu'un la tient. */
    void majoration(List<Player> joueurs, boolean capture) {
        boolean change = capture != rouge;
        rouge = capture;
        Object donnees = rouge ? tenu : libre;
        Set<UUID> presents = new HashSet<>();
        double max = portee * portee;
        for (Player p : joueurs) {
            double dx = p.getX() - x;
            double dz = p.getZ() - z;
            if (dx * dx + dz * dz > max) {
                continue;
            }
            UUID id = p.getUniqueId();
            presents.add(id);
            if (voient.put(id, p) != p) {
                pont.envoyer(p, ajout);
                pont.envoyer(p, donnees);
            } else if (change) {
                pont.envoyer(p, donnees);
            }
        }
        voient.entrySet().removeIf(e -> {
            if (presents.contains(e.getKey())) {
                return false;
            }
            retirerChez(e.getValue());
            return true;
        });
    }

    /** Le jeu du joueur a tout oublié (réapparition, changement de monde) : la colonne lui sera renvoyée. */
    void oublier(UUID joueur) {
        voient.remove(joueur);
    }

    void retirer() {
        voient.values().forEach(this::retirerChez);
        voient.clear();
    }

    private void retirerChez(Player p) {
        // hors du monde, son jeu l'a déjà oubliée
        if (p.isOnline() && Bukkit.getPlayer(p.getUniqueId()) == p && p.getWorld().equals(modele.getWorld())) {
            pont.envoyer(p, retrait);
        }
    }
}
