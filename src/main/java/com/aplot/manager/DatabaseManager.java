package com.aplot.manager;

import com.aplot.APlot;
import com.aplot.world.PlotGrid.PlotId;

import java.io.File;
import java.sql.*;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class DatabaseManager {

    public record PlotRow(
            PlotId id,
            UUID ownerUuid,
            String ownerName,
            Double homeX,
            Double homeY,
            Double homeZ,
            Float homeYaw,
            Float homePitch
    ) {}

    public record MemberRow(PlotId id, UUID memberUuid, String memberName, String role) {}

    private final APlot plugin;
    private final String url;
    private final ExecutorService executor;
    private Connection connection;

    public DatabaseManager(APlot plugin) {
        this.plugin = plugin;
        File folder = plugin.getDataFolder();
        if (!folder.exists()) folder.mkdirs();
        this.url = "jdbc:sqlite:" + new File(folder, "plots.db").getAbsolutePath();
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "aPlot-DB");
            t.setDaemon(true);
            return t;
        });
    }

    public synchronized Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            connection = DriverManager.getConnection(url);
            try (Statement pragma = connection.createStatement()) {
                pragma.execute("PRAGMA journal_mode=WAL");
                pragma.execute("PRAGMA busy_timeout=5000");
            }
        }
        return connection;
    }

    public synchronized void initialize() throws SQLException {
        try (Statement stmt = getConnection().createStatement()) {
            stmt.executeUpdate("""
                CREATE TABLE IF NOT EXISTS plots (
                    world TEXT NOT NULL,
                    plot_x INTEGER NOT NULL,
                    plot_z INTEGER NOT NULL,
                    owner_uuid TEXT NOT NULL,
                    owner_name TEXT NOT NULL,
                    home_x REAL,
                    home_y REAL,
                    home_z REAL,
                    home_yaw REAL,
                    home_pitch REAL,
                    PRIMARY KEY (world, plot_x, plot_z)
                )
                """);
            stmt.executeUpdate("""
                CREATE TABLE IF NOT EXISTS plot_members (
                    world TEXT NOT NULL,
                    plot_x INTEGER NOT NULL,
                    plot_z INTEGER NOT NULL,
                    member_uuid TEXT NOT NULL,
                    member_name TEXT NOT NULL,
                    role TEXT NOT NULL,
                    PRIMARY KEY (world, plot_x, plot_z, member_uuid)
                )
                """);
        }
    }

    public synchronized List<PlotRow> loadPlots(String world) {
        List<PlotRow> list = new ArrayList<>();
        String sql = "SELECT plot_x, plot_z, owner_uuid, owner_name, home_x, home_y, home_z, home_yaw, home_pitch FROM plots WHERE world = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, world);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    UUID owner = parseUuid(rs.getString("owner_uuid"));
                    if (owner == null) continue;
                    Double hx = rs.getObject("home_x") != null ? rs.getDouble("home_x") : null;
                    Double hy = rs.getObject("home_y") != null ? rs.getDouble("home_y") : null;
                    Double hz = rs.getObject("home_z") != null ? rs.getDouble("home_z") : null;
                    Float yaw = rs.getObject("home_yaw") != null ? rs.getFloat("home_yaw") : null;
                    Float pitch = rs.getObject("home_pitch") != null ? rs.getFloat("home_pitch") : null;
                    list.add(new PlotRow(
                            new PlotId(rs.getInt("plot_x"), rs.getInt("plot_z")),
                            owner, rs.getString("owner_name"), hx, hy, hz, yaw, pitch
                    ));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao carregar plots: " + e.getMessage());
        }
        return list;
    }

    public synchronized List<MemberRow> loadMembers(String world) {
        List<MemberRow> list = new ArrayList<>();
        String sql = "SELECT plot_x, plot_z, member_uuid, member_name, role FROM plot_members WHERE world = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, world);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    UUID member = parseUuid(rs.getString("member_uuid"));
                    if (member == null) continue;
                    list.add(new MemberRow(
                            new PlotId(rs.getInt("plot_x"), rs.getInt("plot_z")),
                            member, rs.getString("member_name"), rs.getString("role")
                    ));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao carregar membros de plots: " + e.getMessage());
        }
        return list;
    }

    public void savePlotAsync(String world, PlotRow row) {
        runAsync(() -> {
            String sql = """
                INSERT INTO plots (world, plot_x, plot_z, owner_uuid, owner_name, home_x, home_y, home_z, home_yaw, home_pitch)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(world, plot_x, plot_z) DO UPDATE SET
                    owner_uuid = excluded.owner_uuid,
                    owner_name = excluded.owner_name,
                    home_x = excluded.home_x,
                    home_y = excluded.home_y,
                    home_z = excluded.home_z,
                    home_yaw = excluded.home_yaw,
                    home_pitch = excluded.home_pitch
                """;
            synchronized (this) {
                try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
                    ps.setString(1, world);
                    ps.setInt(2, row.id().x());
                    ps.setInt(3, row.id().z());
                    ps.setString(4, row.ownerUuid().toString());
                    ps.setString(5, row.ownerName());
                    setNullableDouble(ps, 6, row.homeX());
                    setNullableDouble(ps, 7, row.homeY());
                    setNullableDouble(ps, 8, row.homeZ());
                    setNullableFloat(ps, 9, row.homeYaw());
                    setNullableFloat(ps, 10, row.homePitch());
                    ps.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().severe("Erro ao salvar plot: " + e.getMessage());
                }
            }
        });
    }

    public void deletePlotAsync(String world, PlotId id) {
        runAsync(() -> {
            synchronized (this) {
                try (PreparedStatement ps1 = getConnection().prepareStatement(
                        "DELETE FROM plot_members WHERE world = ? AND plot_x = ? AND plot_z = ?");
                     PreparedStatement ps2 = getConnection().prepareStatement(
                        "DELETE FROM plots WHERE world = ? AND plot_x = ? AND plot_z = ?")) {
                    ps1.setString(1, world);
                    ps1.setInt(2, id.x());
                    ps1.setInt(3, id.z());
                    ps1.executeUpdate();

                    ps2.setString(1, world);
                    ps2.setInt(2, id.x());
                    ps2.setInt(3, id.z());
                    ps2.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().severe("Erro ao deletar plot: " + e.getMessage());
                }
            }
        });
    }

    public void saveMemberAsync(String world, PlotId id, UUID memberUuid, String memberName, String role) {
        runAsync(() -> {
            String sql = """
                INSERT INTO plot_members (world, plot_x, plot_z, member_uuid, member_name, role)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT(world, plot_x, plot_z, member_uuid) DO UPDATE SET
                    member_name = excluded.member_name,
                    role = excluded.role
                """;
            synchronized (this) {
                try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
                    ps.setString(1, world);
                    ps.setInt(2, id.x());
                    ps.setInt(3, id.z());
                    ps.setString(4, memberUuid.toString());
                    ps.setString(5, memberName);
                    ps.setString(6, role);
                    ps.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().severe("Erro ao salvar membro do plot: " + e.getMessage());
                }
            }
        });
    }

    public void removeMemberAsync(String world, PlotId id, UUID memberUuid) {
        runAsync(() -> {
            synchronized (this) {
                try (PreparedStatement ps = getConnection().prepareStatement(
                        "DELETE FROM plot_members WHERE world = ? AND plot_x = ? AND plot_z = ? AND member_uuid = ?")) {
                    ps.setString(1, world);
                    ps.setInt(2, id.x());
                    ps.setInt(3, id.z());
                    ps.setString(4, memberUuid.toString());
                    ps.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().severe("Erro ao remover membro do plot: " + e.getMessage());
                }
            }
        });
    }

    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
        synchronized (this) {
            if (connection != null) {
                try { connection.close(); } catch (SQLException ignored) {}
                connection = null;
            }
        }
    }

    private void runAsync(Runnable task) {
        if (executor.isShutdown()) {
            task.run();
        } else {
            executor.execute(task);
        }
    }

    private void setNullableDouble(PreparedStatement ps, int idx, Double v) throws SQLException {
        if (v == null) ps.setNull(idx, Types.REAL); else ps.setDouble(idx, v);
    }

    private void setNullableFloat(PreparedStatement ps, int idx, Float v) throws SQLException {
        if (v == null) ps.setNull(idx, Types.REAL); else ps.setFloat(idx, v);
    }

    private UUID parseUuid(String s) {
        try { return s != null ? UUID.fromString(s) : null; }
        catch (IllegalArgumentException e) { return null; }
    }
}
