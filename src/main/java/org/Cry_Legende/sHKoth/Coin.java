package org.Cry_Legende.sHKoth;

/** Un coin de zone : un bloc entier. Écrit {@code x,y,z} dans le fichier de la zone. */
public record Coin(int x, int y, int z) {

    /** Lit {@code x,y,z} (espaces permis, décimales arrondies au bloc qui les contient) ; null si le texte est vide ou illisible. */
    public static Coin lire(String texte) {
        if (texte == null || texte.isBlank()) {
            return null;
        }
        String[] p = texte.split(",");
        if (p.length != 3) {
            return null;
        }
        try {
            return new Coin((int) Math.floor(Double.parseDouble(p[0].strip())),
                    (int) Math.floor(Double.parseDouble(p[1].strip())),
                    (int) Math.floor(Double.parseDouble(p[2].strip())));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public String ecrire() {
        return x + ", " + y + ", " + z;
    }
}
