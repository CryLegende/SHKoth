package org.Cry_Legende.sHKoth;

import org.Cry_Legende.socle.NomsJeu;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.logging.Logger;

/** Un son réglé dans config.yml par une section {@code sound}, {@code volume}, {@code pitch}. */
public record Son(Sound sound, float volume, float pitch) {

    /**
     * @return le son de la section, ou null s'il n'y en a pas (section absente, son vide ou {@code none}, nom inconnu)
     */
    public static Son lire(ConfigurationSection section, Logger log, String chemin) {
        if (section == null) {
            return null;
        }
        String nom = section.getString("sound");
        if (nom == null || nom.isBlank() || nom.trim().equalsIgnoreCase("none")) {
            return null;
        }
        Sound sound = NomsJeu.son(nom, log, "config.yml " + chemin + ".sound");
        if (sound == null) {
            return null;
        }
        return new Son(sound, (float) section.getDouble("volume", 1.0), (float) section.getDouble("pitch", 1.0));
    }

    public void jouer(Player player) {
        player.playSound(player.getLocation(), sound, volume, pitch);
    }

    public void jouer(Location location) {
        location.getWorld().playSound(location, sound, volume, pitch);
    }
}
