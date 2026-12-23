package org.Cry_Legende.sHKoth;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Les zones terminées depuis la dernière ouverture. Quand la dernière se ferme, un seul tableau des vainqueurs part à
 * tout le serveur, puis chaque participant lit une seule ligne de record, sur son meilleur score.
 */
final class Bilan {

    /** Une zone terminée ; {@code gagnant} null quand personne ne l'a prise. */
    record Ligne(String zone, String gagnant, int points) {
    }

    private final SHKoth plugin;
    private final List<Ligne> lignes = new ArrayList<>();
    private final Map<UUID, Integer> meilleurs = new HashMap<>();
    private Zone derniere;

    Bilan(SHKoth plugin) {
        this.plugin = plugin;
    }

    void ajouter(Zone zone, Scores.Entree gagnant, List<Scores.Entree> enLigne) {
        derniere = zone;
        lignes.add(new Ligne(zone.nom(), gagnant == null ? null : gagnant.nom(), gagnant == null ? 0 : gagnant.points()));
        for (Scores.Entree e : enLigne) {
            meilleurs.merge(e.id(), e.points(), Math::max);
        }
    }

    /** Publie ce qui a été gardé, puis repart de zéro. Rien à dire : rien n'est envoyé. */
    void publier() {
        if (lignes.isEmpty()) {
            return;
        }
        Messages m = plugin.messages();
        List<String> texte = composer(lignes, m);
        if (!texte.isEmpty()) {
            Bukkit.getServer().sendMessage(Messages.composant(String.join("\n", texte)));
        }
        if (lignes.stream().anyMatch(l -> l.gagnant() != null)) {
            plugin.diffusion().son(derniere, plugin.reglages().sonVictoire);
        }
        lignes.clear();
        Map<UUID, Integer> participants = new HashMap<>(meilleurs);
        meilleurs.clear();
        Reglages r = plugin.reglages();
        if (!r.recordActif || participants.isEmpty()) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> participants.forEach((id, score) -> {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                ligneDeRecord(p, score);
            }
        }), r.recordDelaiTicks);
    }

    /** Les lignes du tableau : l'en-tête, une ligne par zone gagnée, les zones sans vainqueur réunies. */
    static List<String> composer(List<Ligne> lignes, Messages m) {
        List<String> gagnees = new ArrayList<>();
        List<String> libres = new ArrayList<>();
        for (Ligne l : lignes.stream().sorted(Comparator.comparing(Ligne::zone)).toList()) {
            if (l.gagnant() == null) {
                libres.add(l.zone());
            } else if (!m.vide("tableau.zone")) {
                gagnees.add(m.texte("tableau.zone", "%zone%", l.zone(), "%joueur%", l.gagnant(), "%points%", points(m, l.points())));
            }
        }
        List<String> texte = new ArrayList<>(gagnees);
        if (gagnees.isEmpty()) {
            if (!m.vide("tableau.aucun")) {
                texte.add(m.texte("tableau.aucun"));
            }
        } else if (!libres.isEmpty()) {
            String cle = libres.size() > 3 ? "tableau.sans-vainqueur-nombre" : "tableau.sans-vainqueur";
            if (!m.vide(cle)) {
                texte.add(m.texte(cle, "%zones%", String.join(m.texte("tableau.separateur"), libres),
                        "%nombre%", String.valueOf(libres.size())));
            }
        }
        if (!texte.isEmpty() && !m.vide("tableau.entete")) {
            texte.add(0, m.texte("tableau.entete"));
        }
        return texte;
    }

    private static String points(Messages m, int n) {
        return m.texte(n == 1 ? "record.point-un" : "record.point-plusieurs", "%n%", String.valueOf(n));
    }

    private void ligneDeRecord(Player p, int score) {
        Messages m = plugin.messages();
        PersistentDataContainer donnees = p.getPersistentDataContainer();
        NamespacedKey cle = plugin.cleRecord();
        Integer ancien = donnees.get(cle, PersistentDataType.INTEGER);
        RecordPerso.Resultat resultat = RecordPerso.decider(ancien, score);
        if (resultat.genre() != RecordPerso.Genre.GARDE) {
            donnees.set(cle, PersistentDataType.INTEGER, resultat.record());
        }
        switch (resultat.genre()) {
            case PREMIER -> m.envoyer(p, "record.premier", "%points%", points(m, score));
            case BATTU -> m.envoyer(p, "record.battu", "%points%", points(m, score), "%ancien%", String.valueOf(ancien));
            case GARDE -> m.envoyer(p, "record.garde", "%record%", points(m, ancien));
        }
    }
}
