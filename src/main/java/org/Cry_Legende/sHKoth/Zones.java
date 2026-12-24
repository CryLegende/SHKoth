package org.Cry_Legende.sHKoth;

import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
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

    /** Les zones lues ; « fichier » et « erreur » : le premier fichier illisible, null si tous se lisent. */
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

    /** Lit tout le dossier. Un fichier illisible est nommé, les autres zones sont lues quand même. */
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
        String fichierFaux = null;
        String erreur = null;
        for (Path fichier : fichiers) {
            String nom = fichier.getFileName().toString();
            String id = nom.substring(0, nom.length() - 4);
            if (!idValide(id)) {
                plugin.getLogger().warning("zones/" + nom + " ignoré : le nom ne peut avoir que des lettres, chiffres, _ et -.");
                continue;
            }
            try {
                lues.put(cle(id), lire(id, fichier, reglages));
            } catch (IOException | InvalidConfigurationException e) {
                String cause = premiereLigne(e.getMessage());
                if (erreur == null) {
                    fichierFaux = "zones/" + nom;
                    erreur = cause;
                } else {
                    plugin.getLogger().severe("zones/" + nom + " illisible aussi (" + cause + ").");
                }
            }
        }
        return new Lecture(lues, fichierFaux, erreur);
    }

    private Zone lire(String id, Path fichier, Reglages reglages) throws IOException, InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(Files.readString(fichier, StandardCharsets.UTF_8));
        for (String coin : List.of("coin1", "coin2")) {
            String texte = yaml.getString(coin, "");
            if (!texte.isBlank() && Coin.lire(texte) == null) {
                plugin.getLogger().warning("zones/" + id + ".yml, " + coin + " : « " + texte
                        + " » illisible (x, y, z attendus), la zone ne peut pas être lancée.");
            }
        }
        return Zone.lire(id, yaml, reglages.zonesDefauts);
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
        Files.createDirectories(dossier());
        Files.writeString(dossier().resolve(id + ".yml"), remplir(modele, id, monde, reglages.zonesDefauts), StandardCharsets.UTF_8);
        return relire(id, reglages);
    }

    /** Le modèle du jar avec ses « <…> » remplis ; les %variables% de ses commentaires et de ses commandes restent telles quelles. */
    static String remplir(String modele, String id, String monde, ConfigurationSection defauts) {
        return modele
                .replace("<id>", id)
                .replace("<monde>", monde)
                .replace("<duree>", String.valueOf(defauts.getInt("duree-max", 600)))
                .replace("<points>", String.valueOf(defauts.getInt("points-victoire", -1)))
                .replace("<minimum>", String.valueOf(defauts.getInt("minimum-joueurs", 0)));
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
            Zone zone = lire(id, dossier().resolve(id + ".yml"), reglages);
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
