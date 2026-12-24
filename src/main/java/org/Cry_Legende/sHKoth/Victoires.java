package org.Cry_Legende.sHKoth;

import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.DayOfWeek;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * Les victoires de chaque joueur : la table MariaDB, et en mémoire de quoi répondre aux placeholders sans jamais
 * toucher à la base depuis le fil principal ou celui de PlaceholderAPI.
 * <p>
 * Un seul fil ({@code SHKoth-base}) fait tout le travail de base : création de la table, reprise de {@code reprise.csv},
 * écritures, relecture complète toutes les {@code classement.rafraichissement-secondes} et classement des dix premiers.
 * Comme les écritures et les relectures passent par ce même fil, une relecture ne peut pas effacer une victoire qui vient
 * d'être écrite. Les lectures (placeholders) voient des cartes remplacées d'un bloc, jamais à moitié faites.
 */
final class Victoires {

    /** Un joueur du classement des victoires. */
    record Rang(UUID id, String nom, int victoires) {
    }

    private static final int TAILLE_CLASSEMENT = 10;

    private final SHKoth plugin;
    private final ExecutorService fil = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "SHKoth-base");
        t.setDaemon(true);
        return t;
    });
    // Touchés par le seul fil de la base
    private Base base;
    private boolean tablePrete;
    private final List<Base.Victoire> enAttente = new ArrayList<>();
    private boolean erreurDite;

    private volatile Map<UUID, long[]> parJoueur = new ConcurrentHashMap<>();
    private volatile List<Rang> classement = List.of();
    private final Map<UUID, String> noms = new ConcurrentHashMap<>();
    private BukkitTask rafraichissement;

    Victoires(SHKoth plugin) {
        this.plugin = plugin;
    }

    /** Ouvre la base, crée la table, reprend {@code reprise.csv} s'il y a lieu et charge les victoires. Hors du fil principal. */
    void demarrer(Base ouverte) {
        executer(() -> {
            base = ouverte;
            rafraichir();
        });
        long periode = Math.max(10, plugin.reglages().classementSecondes) * 20L;
        rafraichissement = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, () -> executer(this::rafraichir), periode, periode);
    }

    /** Relit la base sans attendre (rechargement). */
    void relire() {
        executer(this::rafraichir);
    }

    void fermer() {
        if (rafraichissement != null) {
            rafraichissement.cancel();
            rafraichissement = null;
        }
        // Les victoires écrites juste avant l'arrêt doivent partir : on attend la fin du fil
        fil.shutdown();
        try {
            if (!fil.awaitTermination(10, TimeUnit.SECONDS)) {
                plugin.getLogger().warning("Écritures en base non terminées après 10 s.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (base != null) {
            base.fermer();
            base = null;
        }
    }

    private void executer(Runnable tache) {
        try {
            fil.execute(() -> {
                try {
                    tache.run();
                } catch (RuntimeException e) {
                    plugin.getLogger().log(Level.SEVERE, "Erreur dans le fil de la base", e);
                }
            });
        } catch (RejectedExecutionException e) {
            // plugin en cours d'arrêt
        }
    }

    // ------------------------------------------------------------------ fil de la base

    private boolean preparer() {
        if (base == null) {
            return false;
        }
        if (tablePrete) {
            return true;
        }
        try {
            base.creerTable();
            reprendre();
            tablePrete = true;
            erreurDite = false;
            return true;
        } catch (java.sql.SQLException e) {
            dire("Base de données injoignable : " + e.getMessage() + ". Les victoires restent en mémoire et seront écrites dès que la base répond.");
            return false;
        }
    }

    private void dire(String texte) {
        if (!erreurDite) {
            erreurDite = true;
            plugin.getLogger().severe(texte);
        }
    }

    /** reprise.csv : importé une fois, quand la table est vide, puis renommé. */
    private void reprendre() throws java.sql.SQLException {
        Path fichier = plugin.getDataFolder().toPath().resolve("reprise.csv");
        if (!Files.isRegularFile(fichier)) {
            return;
        }
        if (base.compter() > 0) {
            plugin.getLogger().warning("reprise.csv ignoré : la table des victoires n'est pas vide.");
            return;
        }
        Reprise.Resultat lu;
        try {
            lu = Reprise.lire(Files.readAllLines(fichier, StandardCharsets.UTF_8));
        } catch (IOException e) {
            plugin.getLogger().warning("reprise.csv illisible : " + e.getMessage());
            return;
        }
        for (String rejetee : lu.rejetees()) {
            plugin.getLogger().warning("reprise.csv, " + rejetee + " ignorée.");
        }
        List<Base.Victoire> lot = new ArrayList<>();
        for (Reprise.Ligne l : lu.lignes()) {
            lot.add(new Base.Victoire(l.uuid(), l.zone(), l.horodatage()));
        }
        base.inserer(lot);
        try {
            Files.move(fichier, fichier.resolveSibling("reprise.csv.importe"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            plugin.getLogger().warning("reprise.csv importé mais pas renommé : " + e.getMessage());
        }
        plugin.getLogger().info("reprise.csv : " + lot.size() + " victoire(s) importée(s).");
    }

    private void rafraichir() {
        if (!preparer()) {
            return;
        }
        try {
            if (!enAttente.isEmpty()) {
                base.inserer(enAttente);
                plugin.getLogger().info(enAttente.size() + " victoire(s) en attente écrite(s) en base.");
                enAttente.clear();
            }
            List<Base.Victoire> toutes = base.toutLire();
            Map<UUID, List<Long>> tas = new HashMap<>();
            for (Base.Victoire v : toutes) {
                tas.computeIfAbsent(v.uuid(), k -> new ArrayList<>()).add(v.horodatage());
            }
            Map<UUID, long[]> neuve = new ConcurrentHashMap<>();
            for (Map.Entry<UUID, List<Long>> e : tas.entrySet()) {
                neuve.put(e.getKey(), e.getValue().stream().mapToLong(Long::longValue).sorted().toArray());
            }
            parJoueur = neuve;
            recalculerClassement();
            erreurDite = false;
        } catch (java.sql.SQLException e) {
            dire("Lecture des victoires impossible : " + e.getMessage() + ". Les valeurs en mémoire restent celles d'avant.");
        }
    }

    private void recalculerClassement() {
        List<Map.Entry<UUID, long[]>> tri = new ArrayList<>(parJoueur.entrySet());
        tri.sort(Comparator.<Map.Entry<UUID, long[]>>comparingInt(e -> e.getValue().length).reversed()
                .thenComparing(e -> e.getKey()));
        List<Rang> out = new ArrayList<>();
        for (Map.Entry<UUID, long[]> e : tri) {
            if (out.size() >= TAILLE_CLASSEMENT) {
                break;
            }
            out.add(new Rang(e.getKey(), nom(e.getKey()), e.getValue().length));
        }
        classement = List.copyOf(out);
    }

    private String nom(UUID id) {
        String connu = noms.get(id);
        if (connu != null) {
            return connu;
        }
        // Lu dans le fichier du joueur, une fois : sa prochaine connexion donnera son pseudo du moment
        String nom = Bukkit.getOfflinePlayer(id).getName();
        if (nom == null) {
            return plugin.messages().brut("placeholders.inconnu");
        }
        noms.put(id, nom);
        return nom;
    }

    // ------------------------------------------------------------------ appelé de partout

    /** Retient le pseudo d'un joueur qui se connecte, pour le classement. */
    void retenirNom(UUID id, String nom) {
        noms.put(id, nom);
    }

    /** Une victoire de plus : écrite en base par le fil de la base, puis visible dans les placeholders. */
    void enregistrer(UUID id, String zone, long horodatage) {
        executer(() -> {
            Base.Victoire v = new Base.Victoire(id, zone, horodatage);
            boolean ecrite = false;
            if (preparer()) {
                try {
                    base.inserer(List.of(v));
                    ecrite = true;
                } catch (java.sql.SQLException e) {
                    dire("Victoire non écrite en base : " + e.getMessage());
                }
            }
            if (!ecrite) {
                enAttente.add(v);
                plugin.getLogger().severe("Victoire en attente d'écriture : " + id + " zone " + zone + " horodatage " + horodatage);
            }
            parJoueur.merge(id, new long[]{horodatage}, (ancien, nouveau) -> {
                long[] liste = java.util.Arrays.copyOf(ancien, ancien.length + 1);
                liste[ancien.length] = horodatage;
                return liste;
            });
            recalculerClassement();
        });
    }

    /** Efface les victoires d'un joueur ; {@code fin} reçoit le nombre de lignes effacées (-1 si la base a refusé). */
    void reinitialiser(UUID id, Consumer<Integer> fin) {
        executer(() -> {
            int effacees = -1;
            if (preparer()) {
                try {
                    effacees = base.supprimer(id);
                    enAttente.removeIf(v -> v.uuid().equals(id));
                    parJoueur.remove(id);
                    recalculerClassement();
                } catch (java.sql.SQLException e) {
                    dire("Effacement impossible : " + e.getMessage());
                }
            }
            int resultat = effacees;
            Bukkit.getScheduler().runTask(plugin, () -> fin.accept(resultat));
        });
    }

    int total(UUID id) {
        long[] liste = parJoueur.get(id);
        return liste == null ? 0 : liste.length;
    }

    int depuis(UUID id, long horodatage) {
        long[] liste = parJoueur.get(id);
        if (liste == null) {
            return 0;
        }
        int n = 0;
        for (long t : liste) {
            if (t >= horodatage) {
                n++;
            }
        }
        return n;
    }

    int ceMois(UUID id, ZoneId fuseau) {
        return depuis(id, ZonedDateTime.now(fuseau).withDayOfMonth(1).toLocalDate().atStartOfDay(fuseau).toInstant().toEpochMilli());
    }

    int cetteSemaine(UUID id, ZoneId fuseau) {
        ZonedDateTime lundi = ZonedDateTime.now(fuseau).with(DayOfWeek.MONDAY).toLocalDate().atStartOfDay(fuseau);
        return depuis(id, lundi.toInstant().toEpochMilli());
    }

    /** Le n-ième du classement des victoires (1 à 10), null s'il n'y en a pas. */
    Rang rang(int n) {
        List<Rang> liste = classement;
        return n >= 1 && n <= liste.size() ? liste.get(n - 1) : null;
    }

    int joueurs() {
        return parJoueur.size();
    }
}
