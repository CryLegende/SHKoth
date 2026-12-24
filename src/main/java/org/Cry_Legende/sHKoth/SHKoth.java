package org.Cry_Legende.sHKoth;

import org.Cry_Legende.socle.FichierConfig;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permission;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Objects;

public final class SHKoth extends JavaPlugin {

    /** Zones d'exemple posées au premier démarrage, tant que le dossier zones n'existe pas. */
    private static final List<String> EXEMPLES = List.of("zones/Exemple_Nord.yml", "zones/Exemple_Sud.yml");
    /** Sections de contenu de planning.yml : les exemples du jar n'y sont jamais recopiés. */
    private static final String[] CONTENUS_PLANNING = {"paliers", "annonces-avant"};

    private volatile YamlConfiguration config;
    private volatile Reglages reglages;
    private Messages messages;
    private Zones zones;
    private Parties parties;
    private Planificateur planificateur;
    private Diffusion diffusion;
    private Victoires victoires;
    private ExpansionKoth expansion;
    private NamespacedKey cleRecord;
    private Pont pont;

    @Override
    public void onEnable() {
        declarerPermissions();
        cleRecord = new NamespacedKey(this, "record");

        // Les options nouvelles du jar sont ajoutées aux fichiers du serveur ; un fichier illisible n'est pas touché
        config = lire("config.yml");
        reglages = Reglages.lire(config, getLogger());
        messages = new Messages(lire("messages.yml"));
        YamlConfiguration fichierPlanning = lire("planning.yml", CONTENUS_PLANNING);

        try {
            pont = Pont.creer();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            getLogger().warning("Colonnes de lumière indisponibles sur ce serveur : " + e);
        }

        diffusion = new Diffusion(this);
        zones = new Zones(this);
        parties = new Parties(this);
        planificateur = new Planificateur(this);
        victoires = new Victoires(this);

        if (!Files.isDirectory(zones.dossier())) {
            for (String exemple : EXEMPLES) {
                saveResource(exemple, false);
            }
        }
        Zones.Lecture lecture = zones.lire(reglages);
        if (!lecture.ok()) {
            getLogger().severe(lecture.fichier() + " illisible (" + lecture.erreur() + ") : cette zone manque, les autres sont utilisées.");
        }
        zones.remplacer(lecture.zones());

        Planning planning;
        try {
            planning = Planning.lire(fichierPlanning);
        } catch (IllegalArgumentException e) {
            getLogger().severe("planning.yml : " + e.getMessage() + ". Aucun départ planifié.");
            planning = Planning.VIDE;
        }
        dire(planning);

        Base base = null;
        try {
            base = new Base(Objects.requireNonNull(config.getConfigurationSection("base-de-donnees"), "section base-de-donnees absente"));
        } catch (RuntimeException e) {
            getLogger().severe("Base de données non ouverte (" + e.getMessage() + ") : les victoires ne seront pas enregistrées.");
        }
        victoires.demarrer(base);

        getServer().getPluginManager().registerEvents(new Ecouteurs(this), this);
        Commandes commandes = new Commandes(this);
        for (String nom : List.of("koth", "shkoth")) {
            PluginCommand c = Objects.requireNonNull(getCommand(nom));
            c.setExecutor(commandes);
            c.setTabCompleter(commandes);
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            victoires.retenirNom(p.getUniqueId(), p.getName());
            convertirRecord(p);
        }

        planificateur.demarrer(planning);

        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            expansion = new ExpansionKoth(this);
            expansion.register();
        } else {
            getLogger().warning("PlaceholderAPI non trouvé : les placeholders %shkoth_...% ne répondront pas.");
        }
        getLogger().info(zones.toutes().size() + " zone(s), " + planning.paliers.size() + " palier(s).");
    }

    @Override
    public void onDisable() {
        if (planificateur != null) {
            planificateur.arreter();
        }
        if (parties != null) {
            parties.fermer();
        }
        // L'expansion persiste chez PlaceholderAPI : on la retire pour ne pas garder l'ancienne instance du plugin
        if (expansion != null) {
            expansion.unregister();
            expansion = null;
        }
        if (victoires != null) {
            victoires.fermer();
        }
    }

    /** Une permission déclarée dans plugin.yml mais absente (premier chargement à chaud) est ajoutée ici. */
    private void declarerPermissions() {
        PluginManager pm = getServer().getPluginManager();
        for (Permission p : getPluginMeta().getPermissions()) {
            if (pm.getPermission(p.getName()) == null) {
                pm.addPermission(p);
            }
        }
    }

    // ------------------------------------------------------------------ fichiers

    private YamlConfiguration lire(String nom, String... contenus) {
        try {
            return FichierConfig.charger(this, nom, contenus);
        } catch (IOException | InvalidConfigurationException e) {
            getLogger().severe(nom + " illisible, valeurs du jar utilisées : " + e.getMessage());
            YamlConfiguration jar = lireJar(nom);
            YamlConfiguration vide = new YamlConfiguration();
            vide.setDefaults(jar);
            return vide;
        }
    }

    private YamlConfiguration lireJar(String nom) {
        try (InputStream in = getResource(nom)) {
            if (in != null) {
                return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            getLogger().warning(nom + " du jar illisible : " + e.getMessage());
        }
        return new YamlConfiguration();
    }

    /**
     * Relit config.yml, messages.yml, planning.yml et les zones. Si l'un des fichiers est invalide, rien n'est appliqué :
     * l'ancienne configuration reste en place et l'expéditeur reçoit le fichier et l'erreur. Les parties en cours continuent
     * avec la zone telle qu'elle était à leur départ. Les données (victoires) ne sont pas touchées, seulement relues.
     *
     * @return vrai si tout a été rechargé
     */
    boolean recharger(CommandSender expediteur) {
        YamlConfiguration nouvelleConfig = lireOuRefuser(expediteur, "config.yml");
        YamlConfiguration nouveauxMessages = lireOuRefuser(expediteur, "messages.yml");
        YamlConfiguration nouveauPlanning = lireOuRefuser(expediteur, "planning.yml", CONTENUS_PLANNING);
        if (nouvelleConfig == null || nouveauxMessages == null || nouveauPlanning == null) {
            return false;
        }
        Reglages nouveaux = Reglages.lire(nouvelleConfig, getLogger());
        Planning planning;
        try {
            planning = Planning.lire(nouveauPlanning);
        } catch (IllegalArgumentException e) {
            echecRechargement(expediteur, "planning.yml", e.getMessage());
            return false;
        }
        Zones.Lecture lecture = zones.lire(nouveaux);
        if (!lecture.ok()) {
            echecRechargement(expediteur, lecture.fichier(), lecture.erreur());
            return false;
        }
        config = nouvelleConfig;
        reglages = nouveaux;
        messages.apply(nouveauxMessages);
        zones.remplacer(lecture.zones());
        planificateur.recharger(planning);
        victoires.relire();
        dire(planning);
        return true;
    }

    /** Ce qui, dans planning.yml, ne fera jamais rien partir. */
    private void dire(Planning planning) {
        planning.remarques.forEach(r -> getLogger().warning("planning.yml, " + r));
    }

    private YamlConfiguration lireOuRefuser(CommandSender expediteur, String nom, String... contenus) {
        try {
            return FichierConfig.charger(this, nom, contenus);
        } catch (IOException | InvalidConfigurationException e) {
            echecRechargement(expediteur, nom, String.valueOf(e.getMessage()));
            return null;
        }
    }

    private void echecRechargement(CommandSender expediteur, String fichier, String erreur) {
        getLogger().severe("Rechargement annulé, " + fichier + " est invalide : " + erreur);
        String texte = erreur.strip();
        if (texte.startsWith(fichier + " : ")) {
            texte = texte.substring(fichier.length() + 3);
        }
        int fin = texte.indexOf('\n');
        texte = fin < 0 ? texte : texte.substring(0, fin).strip();
        messages.envoyer(expediteur, "admin.recharge-refuse", "%fichier%", fichier,
                "%erreur%", texte.length() > 160 ? texte.substring(0, 160) + "..." : texte);
    }

    // ------------------------------------------------------------------ accès

    Reglages reglages() {
        return reglages;
    }

    Messages messages() {
        return messages;
    }

    Zones zones() {
        return zones;
    }

    Parties parties() {
        return parties;
    }

    Planificateur planificateur() {
        return planificateur;
    }

    Diffusion diffusion() {
        return diffusion;
    }

    Victoires victoires() {
        return victoires;
    }

    /** Null sur un serveur dont les noms ont changé : pas de colonne de lumière. */
    Pont pont() {
        return pont;
    }

    NamespacedKey cleRecord() {
        return cleRecord;
    }

    /** « dimanche 20:00 » : jour de la semaine (messages.yml, liste jours) et heure. */
    String dateCourte(ZonedDateTime quand) {
        List<String> jours = messages.liste("jours");
        int numero = quand.getDayOfWeek().getValue() - 1;
        String jour = numero < jours.size() ? jours.get(numero) : quand.getDayOfWeek().name();
        return messages.texte("prochain-date", "%jour%", jour, "%heure%", quand.format(reglages.formatHeureDate));
    }

    /**
     * Recopie l'ancien record personnel dans la clé du plugin quand le joueur n'a que l'ancienne
     * ({@code record.ancienne-cle}, vide : aucune conversion).
     */
    void convertirRecord(Player joueur) {
        String ancienne = reglages.recordAncienneCle;
        if (ancienne.isEmpty()) {
            return;
        }
        NamespacedKey ancienneCle = NamespacedKey.fromString(ancienne);
        if (ancienneCle == null) {
            return;
        }
        PersistentDataContainer donnees = joueur.getPersistentDataContainer();
        if (donnees.has(cleRecord, PersistentDataType.INTEGER)) {
            return;
        }
        Integer ancien = donnees.get(ancienneCle, PersistentDataType.INTEGER);
        if (ancien != null) {
            donnees.set(cleRecord, PersistentDataType.INTEGER, ancien);
        }
    }
}
