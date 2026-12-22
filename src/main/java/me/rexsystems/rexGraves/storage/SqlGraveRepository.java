package me.rexsystems.rexGraves.storage;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import me.rexsystems.rexGraves.RexGraves;
import me.rexsystems.rexGraves.grave.Grave;
import me.rexsystems.rexGraves.util.ItemSerializer;
import me.rexsystems.rexGraves.util.SchedulerUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;

public abstract class SqlGraveRepository implements GraveRepository {

    protected final RexGraves plugin;
    protected final HikariDataSource dataSource;
    protected final String table;
    /** False if the table was already there, i.e. graves.yml was imported (or not wanted) long ago. */
    private final boolean freshTable;
    private final Object saveLock = new Object();
    private final AtomicLong generations = new AtomicLong();
    private long writtenGeneration;
    /**
     * Rows this server loaded or wrote: id -> content hash of the last committed write (null = rewrite it).
     * Only these are ever deleted. Rows that could not be read, or that belong to another server
     * using the same table, stay in the database.
     */
    private Map<String, Integer> ownRows = new HashMap<>();

    protected SqlGraveRepository(RexGraves plugin, HikariDataSource dataSource, String table) {
        this.plugin = plugin;
        this.dataSource = dataSource;
        this.table = table;
        this.freshTable = createTable();
    }

    protected abstract String upsertSql();

    protected static HikariDataSource createSqlitePool(RexGraves plugin, File dbFile) {
        if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
            plugin.getLogger().warning("Could not create plugin data folder.");
        }
        HikariConfig config = new HikariConfig();
        config.setPoolName("RexGraves-SQLite");
        config.setJdbcUrl("jdbc:sqlite:" + dbFile.getAbsolutePath());
        config.setMaximumPoolSize(1);
        config.setConnectionTimeout(10_000L);
        config.addDataSourceProperty("journal_mode", "WAL");
        return new HikariDataSource(config);
    }

    protected static HikariDataSource createMysqlPool(RexGraves plugin) {
        var cfg = plugin.getConfigManager();
        HikariConfig config = new HikariConfig();
        config.setPoolName("RexGraves-MySQL");
        config.setJdbcUrl(String.format(
                "jdbc:mysql://%s:%d/%s?useSSL=%s&allowPublicKeyRetrieval=true&characterEncoding=utf8",
                cfg.mysqlHost(),
                cfg.mysqlPort(),
                cfg.mysqlDatabase(),
                cfg.mysqlUseSsl()
        ));
        config.setUsername(cfg.mysqlUsername());
        config.setPassword(cfg.mysqlPassword());
        config.setMaximumPoolSize(Math.max(1, cfg.mysqlPoolSize()));
        config.setConnectionTimeout(10_000L);
        return new HikariDataSource(config);
    }

    /** @return true if the table did not exist before */
    private boolean createTable() {
        String sql = """
                CREATE TABLE IF NOT EXISTS %s (
                    id VARCHAR(64) PRIMARY KEY NOT NULL,
                    owner_id VARCHAR(36) NOT NULL,
                    owner_name VARCHAR(64) NOT NULL,
                    world VARCHAR(128) NOT NULL,
                    x DOUBLE NOT NULL,
                    y DOUBLE NOT NULL,
                    z DOUBLE NOT NULL,
                    yaw FLOAT NOT NULL,
                    pitch FLOAT NOT NULL,
                    experience INT NOT NULL,
                    created_at BIGINT NOT NULL,
                    expires_at BIGINT NOT NULL,
                    items LONGTEXT NOT NULL,
                    marker_uuid VARCHAR(36),
                    clickbox_uuid VARCHAR(36),
                    hologram_uuids TEXT,
                    death_cause VARCHAR(64),
                    killer_name VARCHAR(128),
                    killer_id VARCHAR(36)
                )
                """.formatted(table);
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            boolean fresh = existingColumns(statement).isEmpty();
            statement.execute(sql);
            if (!fresh) {
                addMissingColumns(statement);
            }
            return fresh;
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to create graves table", e);
            throw new IllegalStateException("Failed to create graves table", e);
        }
    }

    /** Lowercase column names, or empty if the table does not exist. */
    private java.util.Set<String> existingColumns(Statement statement) {
        java.util.Set<String> columns = new java.util.HashSet<>();
        try (ResultSet rs = statement.executeQuery("SELECT * FROM " + table + " WHERE 1 = 0")) {
            for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) {
                columns.add(rs.getMetaData().getColumnName(i).toLowerCase(java.util.Locale.ROOT));
            }
        } catch (SQLException missingTable) {
            return columns;
        }
        return columns;
    }

    private void addMissingColumns(Statement statement) throws SQLException {
        java.util.Set<String> columns = existingColumns(statement);
        String[][] added = {{"death_cause", "VARCHAR(64)"}, {"killer_name", "VARCHAR(128)"}, {"killer_id", "VARCHAR(36)"}};
        for (String[] column : added) {
            if (!columns.contains(column[0])) {
                statement.execute("ALTER TABLE " + table + " ADD COLUMN " + column[0] + " " + column[1]);
            }
        }
    }

    /** Runs once, when the SQL table was just created. */
    protected List<Grave> maybeImportYaml(List<Grave> existing) {
        if (!existing.isEmpty()) {
            return existing;
        }
        File yamlFile = new File(plugin.getDataFolder(), "graves.yml");
        if (!yamlFile.exists()) {
            return existing;
        }
        if (!freshTable) {
            // Importing again would bring back graves that were already looted.
            plugin.getLogger().warning("graves.yml was not imported because the SQL table already existed. "
                    + "Delete the file if you do not need it.");
            return existing;
        }
        try {
            YamlConfiguration data = YamlConfiguration.loadConfiguration(yamlFile);
            List<Grave> imported = new ArrayList<>();
            var root = data.getConfigurationSection("graves");
            if (root == null) {
                return existing;
            }
            for (String key : root.getKeys(false)) {
                var section = root.getConfigurationSection(key);
                if (section == null) {
                    continue;
                }
                try {
                    imported.add(Grave.load(section));
                } catch (Exception e) {
                    plugin.getLogger().log(Level.WARNING, "Failed to import YAML grave " + key, e);
                }
            }
            if (imported.isEmpty()) {
                return existing;
            }
            if (writeRowsSync(GraveSnapshot.from(imported))) {
                File done = new File(plugin.getDataFolder(), "graves.yml.imported");
                if (!yamlFile.renameTo(done)) {
                    plugin.getLogger().warning("Could not rename graves.yml to " + done.getName() + ".");
                }
            }
            plugin.getLogger().info("Imported " + imported.size() + " grave(s) from graves.yml into SQL storage.");
            return imported;
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "YAML import into SQL storage failed", e);
            return existing;
        }
    }

    @Override
    public List<Grave> loadAll() {
        List<Grave> graves = new ArrayList<>();
        String sql = "SELECT * FROM " + table;
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                try {
                    Grave grave = fromResultSet(rs);
                    graves.add(grave);
                    ownRows.put(grave.getId(), null);
                } catch (Exception e) {
                    plugin.getLogger().log(Level.WARNING, "Failed to load grave row " + rs.getString("id")
                            + ". It stays in the database.", e);
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to load graves from SQL. They stay in the database "
                    + "and come back after a restart with a working connection.", e);
            return graves;
        }
        return maybeImportYaml(graves);
    }

    @Override
    public void saveAll(Collection<Grave> graves, Runnable onFailure) {
        List<GraveSnapshot> snapshot = GraveSnapshot.from(graves);
        long generation = generations.incrementAndGet();
        SchedulerUtils.runAsync(plugin, () -> {
            if (!write(snapshot, generation)) {
                onFailure.run();
            }
        });
    }

    @Override
    public void saveAllSync(Collection<Grave> graves) {
        List<GraveSnapshot> snapshot = GraveSnapshot.from(graves);
        write(snapshot, generations.incrementAndGet());
    }

    /**
     * Async tasks can run out of order; never let an older snapshot overwrite a newer one.
     * @return false only if the write itself failed
     */
    private boolean write(List<GraveSnapshot> snapshot, long generation) {
        synchronized (saveLock) {
            if (generation <= writtenGeneration) {
                return true;
            }
            if (!writeRowsSync(snapshot)) {
                return false;
            }
            writtenGeneration = generation;
            return true;
        }
    }

    @Override
    public void close() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }

    /**
     * Only upserts rows whose content changed since the last successful write and only deletes
     * own rows that disappeared. After a failed write every row is written again.
     */
    private boolean writeRowsSync(List<GraveSnapshot> snapshots) {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Map<String, Integer> next = new HashMap<>();
                try (PreparedStatement upsert = connection.prepareStatement(upsertSql())) {
                    boolean any = false;
                    for (GraveSnapshot row : snapshots) {
                        int hash = row.contentHash();
                        next.put(row.id, hash);
                        Integer previous = ownRows.get(row.id);
                        if (previous != null && previous == hash) {
                            continue;
                        }
                        bindUpsert(upsert, row);
                        upsert.addBatch();
                        any = true;
                    }
                    if (any) {
                        upsert.executeBatch();
                    }
                }

                List<String> remove = new ArrayList<>();
                for (String id : ownRows.keySet()) {
                    if (!next.containsKey(id)) {
                        remove.add(id);
                    }
                }
                if (!remove.isEmpty()) {
                    try (PreparedStatement delete = connection.prepareStatement(
                            "DELETE FROM " + table + " WHERE id = ?")) {
                        for (String id : remove) {
                            delete.setString(1, id);
                            delete.addBatch();
                        }
                        delete.executeBatch();
                    }
                }

                connection.commit();
                ownRows = next;
            } catch (SQLException e) {
                ownRows.replaceAll((id, hash) -> null);
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
            return true;
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save graves to SQL", e);
            return false;
        }
    }

    private void bindUpsert(PreparedStatement statement, GraveSnapshot row) throws SQLException {
        statement.setString(1, row.id);
        statement.setString(2, row.ownerId);
        statement.setString(3, row.ownerName);
        statement.setString(4, row.world == null ? "" : row.world);
        statement.setDouble(5, row.x);
        statement.setDouble(6, row.y);
        statement.setDouble(7, row.z);
        statement.setFloat(8, row.yaw);
        statement.setFloat(9, row.pitch);
        statement.setInt(10, row.experience);
        statement.setLong(11, row.createdAt);
        statement.setLong(12, row.expiresAt);
        statement.setString(13, row.items == null ? "" : row.items);
        statement.setString(14, row.markerUuid);
        statement.setString(15, row.clickBoxUuid);
        statement.setString(16, row.hologramUuids);
        statement.setString(17, row.deathCause);
        statement.setString(18, row.killerName);
        statement.setString(19, row.killerId);
    }

    private Grave fromResultSet(ResultSet rs) throws SQLException {
        String id = rs.getString("id");
        UUID ownerId = UUID.fromString(rs.getString("owner_id"));
        String ownerName = rs.getString("owner_name");
        String worldName = rs.getString("world");
        double x = rs.getDouble("x");
        double y = rs.getDouble("y");
        double z = rs.getDouble("z");
        float yaw = rs.getFloat("yaw");
        float pitch = rs.getFloat("pitch");
        int experience = rs.getInt("experience");
        long createdAt = rs.getLong("created_at");
        long expiresAt = rs.getLong("expires_at");
        org.bukkit.inventory.ItemStack[] items = ItemSerializer.deserialize(rs.getString("items"));

        Location location = null;
        World world = worldName == null || worldName.isBlank() ? null : Bukkit.getWorld(worldName);
        if (world != null) {
            location = new Location(world, x, y, z, yaw, pitch);
        }

        Grave grave = new Grave(id, ownerId, ownerName, location, items, experience, createdAt, expiresAt);
        if (location == null) {
            grave.setLocationCoords(worldName, x, y, z, yaw, pitch);
        }

        String killerId = rs.getString("killer_id");
        grave.setDeathInfo(rs.getString("death_cause"), rs.getString("killer_name"),
                killerId == null || killerId.isBlank() ? null : UUID.fromString(killerId));

        String marker = rs.getString("marker_uuid");
        if (marker != null && !marker.isBlank()) {
            grave.setMarkerUuid(UUID.fromString(marker));
        }
        String clickBox = rs.getString("clickbox_uuid");
        if (clickBox != null && !clickBox.isBlank()) {
            try {
                grave.setClickBoxUuid(UUID.fromString(clickBox));
            } catch (IllegalArgumentException ignored) {
            }
        }
        String hologramsRaw = rs.getString("hologram_uuids");
        List<UUID> holograms = new ArrayList<>();
        if (hologramsRaw != null && !hologramsRaw.isBlank()) {
            for (String part : hologramsRaw.split(",")) {
                String trimmed = part.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                try {
                    holograms.add(UUID.fromString(trimmed));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        grave.setHologramUuids(holograms);
        return grave;
    }
}
