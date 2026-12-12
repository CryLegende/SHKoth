package org.Cry_Legende.sHKoth;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.List;

/**
 * Textes envoyés aux joueurs, lus dans messages.yml (texte du jar pour une clé absente du fichier du serveur). Un texte
 * vide est un silence. {@code %prefix%} est remplacé par la clé {@code prefix} du fichier.
 */
public final class Messages {

    private static final LegacyComponentSerializer ESPERLUETTE = LegacyComponentSerializer.builder().character('&').hexColors().build();
    private static final LegacyComponentSerializer PARAGRAPHE = LegacyComponentSerializer.builder().character('§').hexColors()
            .useUnusualXRepeatedCharacterHexFormat().build();

    private volatile FileConfiguration config;

    public Messages(FileConfiguration lu) {
        this.config = lu;
    }

    /** Remplace les textes par ceux d'un messages.yml déjà lu et validé (rechargement). */
    void apply(FileConfiguration lu) {
        this.config = lu;
    }

    /** Texte brut d'une clé (codes &amp; non appliqués), la clé elle-même si elle n'existe nulle part. */
    public String brut(String cle) {
        String texte = config.getString(cle);
        return texte == null ? cle : texte;
    }

    public boolean vide(String cle) {
        String texte = config.getString(cle);
        return texte != null && texte.isEmpty();
    }

    /**
     * Texte d'une clé avec {@code %prefix%} et les variables remplacés, codes &amp; non appliqués.
     *
     * @param remplacements paires variable / valeur, par exemple {@code "%joueur%", "Nina"}
     */
    public String texte(String cle, String... remplacements) {
        return remplacer(brut(cle), remplacements);
    }

    /** Pareil pour un texte qui ne vient pas de messages.yml (annonces du planning). */
    public String remplacer(String texte, String... remplacements) {
        String sortie = texte.replace("%prefix%", config.getString("prefix", ""));
        for (int i = 0; i + 1 < remplacements.length; i += 2) {
            sortie = sortie.replace(remplacements[i], remplacements[i + 1]);
        }
        return sortie;
    }

    public Component get(String cle, String... remplacements) {
        return composant(texte(cle, remplacements));
    }

    /** Envoie le message ; un texte vide ne part pas. */
    public void envoyer(CommandSender cible, String cle, String... remplacements) {
        if (!vide(cle)) {
            cible.sendMessage(get(cle, remplacements));
        }
    }

    public static Component composant(String texteAvecCodes) {
        return ESPERLUETTE.deserialize(texteAvecCodes);
    }

    /** Le texte avec ses codes &amp; changés en codes § : pour les valeurs rendues aux placeholders. */
    public static String enParagraphes(String texteAvecCodes) {
        return PARAGRAPHE.serialize(ESPERLUETTE.deserialize(texteAvecCodes));
    }

    public List<String> liste(String cle) {
        return config.getStringList(cle);
    }

    public Temps.Unites unites() {
        return new Temps.Unites(
                config.getString("temps.secondes", "s"), config.getString("temps.minutes", "m"),
                config.getString("temps.heures", "h"), config.getString("temps.jours", "j"));
    }
}
