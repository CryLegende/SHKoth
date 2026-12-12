package org.Cry_Legende.sHKoth;

import org.bukkit.Location;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Les zones : un fichier {@code zones/<id>.yml} chacune. Relues par {@code /shkoth reload}, écrites par create, pos1, pos2 et delete. */
final class Zones {

    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{1,48}");
    private static final String MODELE = "zone-modele.yml";

    /** Les zones lues, ou le fichier qui n'a pas pu l'être. */
    record Lecture(Map<String, Zone> zones, String fichier, String erreur) {
        boolean ok() {
            return erreur == null;
        }
    }

    private final SHKoth plugin;
    private volatile Map<String, Zone> parId = Map.of();

    Zones(SHKoth plugin) {
        this.plugin = plugin;
    }

    Path dossier() {
        return plugin.getDataFolder().toPath().resolve("zones");
    }

    static boolean idValide(String id) {
        return id != null && ID.matcher(id).matches();
    }

    private static String cle(String id) {
        return id.toLowerCase(Locale.ROOT);
    }

    /** Lit tout le dossier ; la première erreur de YAML arrête la lecture et nomme le fichier. */
    Lecture lire(Reglages reglages) {
        Map<String, Zone> lues = new TreeMap<>();
        Path dossier = dossier();
        if (!Files.isDirectory(dossier)) {
            return new Lecture(lues, null, null);
        }
        List<Path> fichiers = new ArrayList<>();
        try (Stream<Path> flux = Files.list(dossier)) {
            flux.filter(p -> p.getFileName().toString().endsWith(".yml")).sorted().forEach(fichiers::add);
        } catch (IOException e) {
            return new Lecture(lues, "zones", e.getMessage());
        }
        for (Path fichier : fichiers) {
            String nom = fichier.getFileName().toString();
            String id = nom.substring(0, nom.length() - 4);
            if (!idValide(id)) {
                plugin.getLogger().warning("zones/" + nom + " ignoré : le nom ne peut avoir que des lettres, chiffres, _ et -.");
                continue;
            }
            try {
                YamlConfiguration yaml = new YamlConfiguration();
                yaml.loadFromString(Files.readString(fichier, StandardCharsets.UTF_8));
                Zone zone = Zone.lire(id, yaml, reglages.zonesDefauts);
                lues.put(cle(id), zone);
            } catch (IOException | InvalidConfigurationException e) {
                return new Lecture(lues, "zones/" + nom, premiereLigne(e.getMessage()));
            }
        }
        return new Lecture(lues, null, null);
    }

    private static String premiereLigne(String texte) {
        if (texte == null) {
            return "illisible";
        }
        String t = texte.strip();
        int fin = t.indexOf('\n');
        t = fin < 0 ? t : t.substring(0, fin).strip();
        return t.length() > 160 ? t.substring(0, 160) + "..." : t;
    }

    void remplacer(Map<String, Zone> lues) {
        this.parId = Map.copyOf(lues);
    }

    Zone get(String id) {
        return id == null ? null : parId.get(cle(id));
    }

    /** Les zones, triées par nom de fichier. */
    Collection<Zone> toutes() {
        return new TreeMap<>(parId).values();
    }

    List<String> ids() {
        List<String> ids = new ArrayList<>();
        for (Zone z : toutes()) {
            ids.add(z.id());
        }
        return ids;
    }

    // ------------------------------------------------------------------ écriture

    /** Crée {@code zones/<id>.yml} d'après le modèle du jar, sans coins. */
    Zone creer(String id, String monde, Reglages reglages) throws IOException {
        String modele;
        try (InputStream in = plugin.getResource(MODELE)) {
            if (in == null) {
                throw new IOException(MODELE + " absent du jar");
            }
            modele = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        String texte = modele
                .replace("%id%", id)
                .replace("%monde%", monde)
                .replace("%duree%", String.valueOf(reglages.zonesDefauts.getInt("duree-max", 600)))
                .replace("%points%", String.valueOf(reglages.zonesDefauts.getInt("points-victoire", -1)))
                .replace("%minimum%", String.valueOf(reglages.zonesDefauts.getInt("minimum-joueurs", 0)));
        Files.createDirectories(dossier());
        Files.writeString(dossier().resolve(id + ".yml"), texte, StandardCharsets.UTF_8);
        return relire(id, reglages);
    }

    boolean supprimer(String id) throws IOException {
        Zone zone = get(id);
        if (zone == null) {
            return false;
        }
        Files.deleteIfExists(dossier().resolve(zone.id() + ".yml"));
        Map<String, Zone> reste = new TreeMap<>(parId);
        reste.remove(cle(id));
        remplacer(reste);
        return true;
    }

    /** Pose le coin 1 ou 2 sur le bloc du joueur, et le monde de la zone sur le sien. */
    Zone poserCoin(String id, int numero, Location lieu, Reglages reglages) throws IOException {
        Zone zone = get(id);
        if (zone == null) {
            return null;
        }
        Path fichier = dossier().resolve(zone.id() + ".yml");
        Coin coin = new Coin(lieu.getBlockX(), lieu.getBlockY(), lieu.getBlockZ());
        ecrireCle(fichier, "monde", lieu.getWorld().getName());
        ecrireCle(fichier, "coin" + numero, coin.ecrire());
        return relire(zone.id(), reglages);
    }

    private Zone relire(String id, Reglages reglages) throws IOException {
        try {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.loadFromString(Files.readString(dossier().resolve(id + ".yml"), StandardCharsets.UTF_8));
            Zone zone = Zone.lire(id, yaml, reglages.zonesDefauts);
            Map<String, Zone> toutes = new TreeMap<>(parId);
            toutes.put(cle(id), zone);
            remplacer(toutes);
            return zone;
        } catch (InvalidConfigurationException e) {
            throw new IOException(premiereLigne(e.getMessage()), e);
        }
    }

    /** Change la valeur d'une clé de premier niveau ligne par ligne : commentaires et mise en page du reste du fichier ne bougent pas. */
    static void ecrireCle(Path fichier, String cle, String valeur) throws IOException {
        List<String> lignes = new ArrayList<>(List.of(Files.readString(fichier, StandardCharsets.UTF_8).split("\n", -1)));
        String neuve = cle + ": " + valeur;
        boolean trouvee = false;
        for (int i = 0; i < lignes.size(); i++) {
            if (lignes.get(i).startsWith(cle + ":")) {
                lignes.set(i, neuve);
                trouvee = true;
                break;
            }
        }
        if (!trouvee) {
            while (lignes.size() > 1 && lignes.get(lignes.size() - 1).isEmpty()) {
                lignes.remove(lignes.size() - 1);
            }
            lignes.add(neuve);
            lignes.add("");
        }
        Files.writeString(fichier, String.join("\n", lignes), StandardCharsets.UTF_8);
    }
}
