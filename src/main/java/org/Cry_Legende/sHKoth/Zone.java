package org.Cry_Legende.sHKoth;

import org.bukkit.configuration.ConfigurationSection;

import java.util.List;

/**
 * Une zone du KoTH, lue dans {@code zones/<id>.yml} : un pavé de blocs entiers dans un monde donné par son nom. L'objet
 * est immuable : une partie en cours garde la zone telle qu'elle était à son départ, même si le fichier change ensuite.
 *
 * @param id             nom du fichier sans {@code .yml}, utilisé dans les commandes
 * @param nom            nom affiché (codes couleur &amp;)
 * @param coin1          premier coin, null tant qu'il n'est pas posé
 * @param coin2          second coin, null tant qu'il n'est pas posé
 * @param dureeMax       secondes de jeu
 * @param pointsVictoire points qui arrêtent la partie tout de suite, 0 ou moins : pas de limite
 * @param actif          faux : la zone n'est jamais lancée par le planning (le lancement à la main reste possible)
 * @param lignesActives  texte de l'hologramme quand un joueur tient la zone, null : celui de config.yml
 * @param lignesRepos    texte de l'hologramme quand personne ne la tient, null : celui de config.yml
 */
public record Zone(String id, String nom, String monde, Coin coin1, Coin coin2, int dureeMax, int pointsVictoire,
                   int minimumJoueurs, boolean actif, List<Recompense> recompenses,
                   List<String> lignesActives, List<String> lignesRepos) {

    /** Bornes de la zone, bornes comprises. */
    public int minX() {
        return Math.min(coin1.x(), coin2.x());
    }

    public int minY() {
        return Math.min(coin1.y(), coin2.y());
    }

    public int minZ() {
        return Math.min(coin1.z(), coin2.z());
    }

    public int maxX() {
        return Math.max(coin1.x(), coin2.x());
    }

    public int maxY() {
        return Math.max(coin1.y(), coin2.y());
    }

    public int maxZ() {
        return Math.max(coin1.z(), coin2.z());
    }

    /** Les deux coins sont posés : la zone peut être lancée. */
    public boolean complete() {
        return coin1 != null && coin2 != null && monde != null && !monde.isBlank();
    }

    /** Un joueur est dans la zone quand le bloc où il se tient y est. */
    public boolean contient(double x, double y, double z) {
        return x >= minX() && x < maxX() + 1.0 && z >= minZ() && z < maxZ() + 1.0 && y >= minY() && y < maxY() + 1.0;
    }

    /** Distance entre le point et la zone (0 dedans). */
    public double distance(double x, double y, double z) {
        double dx = Math.max(Math.max(minX() - x, 0), x - (maxX() + 1.0));
        double dy = Math.max(Math.max(minY() - y, 0), y - (maxY() + 1.0));
        double dz = Math.max(Math.max(minZ() - z, 0), z - (maxZ() + 1.0));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public double centreX() {
        return (minX() + maxX() + 1) / 2.0;
    }

    public double centreY() {
        return (minY() + maxY() + 1) / 2.0;
    }

    public double centreZ() {
        return (minZ() + maxZ() + 1) / 2.0;
    }

    /**
     * Lit un fichier de zone. Les valeurs absentes viennent des valeurs par défaut de config.yml.
     *
     * @param fichier le contenu du fichier
     * @param defauts section {@code zones.defauts} de config.yml
     */
    public static Zone lire(String id, ConfigurationSection fichier, ConfigurationSection defauts) {
        String nom = fichier.getString("nom");
        if (nom == null || nom.isBlank()) {
            nom = id;
        }
        String monde = fichier.getString("monde", defauts.getString("monde", ""));
        ConfigurationSection holo = fichier.getConfigurationSection("hologramme");
        return new Zone(id, nom, monde,
                Coin.lire(fichier.getString("coin1")), Coin.lire(fichier.getString("coin2")),
                Math.max(1, fichier.getInt("duree-max", defauts.getInt("duree-max", 600))),
                fichier.getInt("points-victoire", defauts.getInt("points-victoire", -1)),
                Math.max(0, fichier.getInt("minimum-joueurs", defauts.getInt("minimum-joueurs", 0))),
                fichier.getBoolean("actif", true),
                Recompense.lireToutes(fichier.getStringList("recompenses")),
                holo != null && holo.isList("lignes-actives") ? holo.getStringList("lignes-actives") : null,
                holo != null && holo.isList("lignes-repos") ? holo.getStringList("lignes-repos") : null);
    }
}
