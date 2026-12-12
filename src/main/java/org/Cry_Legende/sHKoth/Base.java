package org.Cry_Legende.sHKoth;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.bukkit.configuration.ConfigurationSection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * La table MariaDB des victoires : une ligne par zone gagnée. Utilisée seulement par le fil de {@link Victoires}, jamais
 * par le fil principal ni par un placeholder.
 */
final class Base {

    private static final Pattern NOM = Pattern.compile("[A-Za-z0-9_]{1,48}");
    // Collation écrite à la création : la base peut avoir une autre collation par défaut
    private static final String TABLE = " ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci";

    /** Une victoire lue ou à écrire. */
    record Victoire(UUID uuid, String zone, long horodatage) {
    }

    private final HikariDataSource source;
    private final String table;

    Base(ConfigurationSection c) {
        String nom = c.getString("table", "shkoth_victoires");
        if (!NOM.matcher(nom).matches()) {
            throw new IllegalArgumentException("base-de-donnees.table : lettres, chiffres et _ seulement (" + nom + ")");
        }
        this.table = "`" + nom + "`";
        HikariConfig h = new HikariConfig();
        h.setDriverClassName("org.mariadb.jdbc.Driver");
        h.setJdbcUrl("jdbc:mariadb://" + c.getString("hote", "localhost") + ":" + c.getInt("port", 3306) + "/"
                + c.getString("base", "Opale") + "?useBulkStmts=true&rewriteBatchedStatements=true");
        h.setUsername(c.getString("utilisateur", "Serveur"));
        h.setPassword(c.getString("mot-de-passe", ""));
        h.setMaximumPoolSize(Math.max(1, c.getInt("connexions", 2)));
        h.setMinimumIdle(1);
        h.setConnectionTimeout(5000);
        // La base peut être absente au démarrage : le pool se crée quand même, la première requête dit l'erreur
        h.setInitializationFailTimeout(-1);
        h.setPoolName("SHKoth");
        this.source = new HikariDataSource(h);
    }

    void creerTable() throws SQLException {
        try (Connection co = source.getConnection(); Statement s = co.createStatement()) {
            s.executeUpdate("CREATE TABLE IF NOT EXISTS " + table + " ("
                    + "id BIGINT AUTO_INCREMENT PRIMARY KEY,"
                    + "uuid CHAR(36) NOT NULL,"
                    + "zone VARCHAR(64) NOT NULL,"
                    + "horodatage BIGINT NOT NULL,"
                    + "KEY uuid (uuid),"
                    + "KEY horodatage (horodatage))" + TABLE);
        }
    }

    long compter() throws SQLException {
        try (Connection co = source.getConnection(); Statement s = co.createStatement();
             ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM " + table)) {
            return rs.next() ? rs.getLong(1) : 0;
        }
    }

    void inserer(List<Victoire> victoires) throws SQLException {
        if (victoires.isEmpty()) {
            return;
        }
        try (Connection co = source.getConnection()) {
            co.setAutoCommit(false);
            try (PreparedStatement ps = co.prepareStatement("INSERT INTO " + table + " (uuid, zone, horodatage) VALUES (?,?,?)")) {
                for (Victoire v : victoires) {
                    ps.setString(1, v.uuid().toString());
                    ps.setString(2, v.zone().length() > 64 ? v.zone().substring(0, 64) : v.zone());
                    ps.setLong(3, v.horodatage());
                    ps.addBatch();
                }
                ps.executeBatch();
                co.commit();
            } catch (SQLException e) {
                co.rollback();
                throw e;
            } finally {
                co.setAutoCommit(true);
            }
        }
    }

    List<Victoire> toutLire() throws SQLException {
        List<Victoire> out = new ArrayList<>();
        try (Connection co = source.getConnection(); Statement s = co.createStatement();
             ResultSet rs = s.executeQuery("SELECT uuid, zone, horodatage FROM " + table)) {
            while (rs.next()) {
                try {
                    out.add(new Victoire(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getLong(3)));
                } catch (IllegalArgumentException e) {
                    // identifiant illisible : la ligne est ignorée
                }
            }
        }
        return out;
    }

    int supprimer(UUID uuid) throws SQLException {
        try (Connection co = source.getConnection();
             PreparedStatement ps = co.prepareStatement("DELETE FROM " + table + " WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            return ps.executeUpdate();
        }
    }

    void fermer() {
        source.close();
    }
}
