package com.aplot.manager;

import com.aplot.APlot;
import com.aplot.world.PlotGrid;
import com.aplot.world.PlotGrid.PlotId;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissionAttachmentInfo;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class PlotManager {

    public static final String ROLE_TRUSTED = "TRUSTED";
    public static final String ROLE_DENIED = "DENIED";

    public static final class PlotData {
        private final PlotId id;
        private final UUID ownerUuid;
        private String ownerName;
        private Double homeX, homeY, homeZ;
        private Float homeYaw, homePitch;
        private final Map<UUID, String> trusted = new ConcurrentHashMap<>();
        private final Map<UUID, String> denied = new ConcurrentHashMap<>();

        public PlotData(PlotId id, UUID ownerUuid, String ownerName) {
            this.id = id;
            this.ownerUuid = ownerUuid;
            this.ownerName = ownerName;
        }

        public PlotId id() { return id; }
        public UUID ownerUuid() { return ownerUuid; }
        public String ownerName() { return ownerName; }
        public Map<UUID, String> trusted() { return trusted; }
        public Map<UUID, String> denied() { return denied; }

        public boolean isOwner(UUID uuid) { return ownerUuid.equals(uuid); }
        public boolean isTrusted(UUID uuid) { return trusted.containsKey(uuid); }
        public boolean isDenied(UUID uuid) { return denied.containsKey(uuid); }
        public boolean canBuild(UUID uuid) { return isOwner(uuid) || isTrusted(uuid); }

        public Location getHome(World world, PlotGrid grid) {
            if (homeX != null && homeY != null && homeZ != null) {
                return new Location(world, homeX, homeY, homeZ,
                        homeYaw != null ? homeYaw : 0f, homePitch != null ? homePitch : 0f);
            }
            return grid.defaultHome(world, id);
        }

        public void setHome(Location loc) {
            this.homeX = loc.getX();
            this.homeY = loc.getY();
            this.homeZ = loc.getZ();
            this.homeYaw = loc.getYaw();
            this.homePitch = loc.getPitch();
        }

        public DatabaseManager.PlotRow toRow() {
            return new DatabaseManager.PlotRow(id, ownerUuid, ownerName, homeX, homeY, homeZ, homeYaw, homePitch);
        }
    }

    private final APlot plugin;
    private final PlotGrid grid;
    private final DatabaseManager db;
    private final Map<PlotId, PlotData> plots = new ConcurrentHashMap<>();
    private final Set<PlotId> clearing = ConcurrentHashMap.newKeySet();

    public PlotManager(APlot plugin, PlotGrid grid, DatabaseManager db) {
        this.plugin = plugin;
        this.grid = grid;
        this.db = db;
        loadAll();
    }

    public void loadAll() {
        plots.clear();
        String world = grid.worldName();
        for (DatabaseManager.PlotRow row : db.loadPlots(world)) {
            PlotData data = new PlotData(row.id(), row.ownerUuid(), row.ownerName());
            data.homeX = row.homeX();
            data.homeY = row.homeY();
            data.homeZ = row.homeZ();
            data.homeYaw = row.homeYaw();
            data.homePitch = row.homePitch();
            plots.put(row.id(), data);
        }
        for (DatabaseManager.MemberRow member : db.loadMembers(world)) {
            PlotData data = plots.get(member.id());
            if (data == null) continue;
            if (ROLE_TRUSTED.equalsIgnoreCase(member.role())) {
                data.trusted().put(member.memberUuid(), member.memberName());
            } else if (ROLE_DENIED.equalsIgnoreCase(member.role())) {
                data.denied().put(member.memberUuid(), member.memberName());
            }
        }
    }

    public PlotGrid getGrid() { return grid; }

    public World getPlotWorld() {
        return Bukkit.getWorld(grid.worldName());
    }

    public PlotData getPlot(PlotId id) {
        return id != null ? plots.get(id) : null;
    }

    public PlotData getPlotAt(Location loc) {
        return getPlot(grid.getPlotIdAt(loc));
    }

    public List<PlotData> getPlotsByOwner(UUID ownerUuid) {
        List<PlotData> result = new ArrayList<>();
        for (PlotData data : plots.values()) {
            if (data.isOwner(ownerUuid)) result.add(data);
        }
        result.sort(Comparator.comparingInt((PlotData p) -> p.id().x()).thenComparingInt(p -> p.id().z()));
        return result;
    }

    public List<PlotData> getPlotsByOwnerName(String name) {
        List<PlotData> result = new ArrayList<>();
        for (PlotData data : plots.values()) {
            if (data.ownerName().equalsIgnoreCase(name)) result.add(data);
        }
        result.sort(Comparator.comparingInt((PlotData p) -> p.id().x()).thenComparingInt(p -> p.id().z()));
        return result;
    }

    public int getPlotLimit(Player player) {
        if (player.hasPermission("aplot.admin") || player.hasPermission("aplot.plots.unlimited")) {
            return Integer.MAX_VALUE;
        }
        int limit = plugin.getConfig().getInt("limits.default-plots", 1);
        for (PermissionAttachmentInfo perm : player.getEffectivePermissions()) {
            if (!perm.getValue()) continue;
            String name = perm.getPermission().toLowerCase(Locale.ROOT);
            if (name.startsWith("aplot.plots.")) {
                try {
                    int parsed = Integer.parseInt(name.substring("aplot.plots.".length()));
                    if (parsed > limit) limit = parsed;
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return limit;
    }

    public boolean canBuild(Player player, Location loc) {
        if (player.hasPermission("aplot.admin")) return true;
        PlotId id = grid.getPlotIdAt(loc);
        if (id == null) return false; // estrada ou borda
        PlotData data = plots.get(id);
        return data != null && data.canBuild(player.getUniqueId());
    }

    public PlotData claim(Player player, PlotId id) {
        if (plots.containsKey(id)) return null;
        PlotData data = new PlotData(id, player.getUniqueId(), player.getName());
        plots.put(id, data);
        db.savePlotAsync(grid.worldName(), data.toRow());
        return data;
    }

    // Busca em espiral a partir de (0,0) o primeiro plot livre
    public PlotId findNextFreePlot() {
        int x = 0, z = 0;
        int dx = 0, dz = -1;
        int maxIterations = Math.max(10_000, plots.size() * 4 + 100);
        for (int i = 0; i < maxIterations; i++) {
            PlotId candidate = new PlotId(x, z);
            if (!plots.containsKey(candidate)) {
                return candidate;
            }
            if (x == z || (x < 0 && x == -z) || (x > 0 && x == 1 - z)) {
                int tmp = dx;
                dx = -dz;
                dz = tmp;
            }
            x += dx;
            z += dz;
        }
        return new PlotId(plots.size() + 1, 0);
    }

    public void setHome(PlotData data, Location loc) {
        data.setHome(loc);
        db.savePlotAsync(grid.worldName(), data.toRow());
    }

    public boolean trust(PlotData data, UUID memberUuid, String memberName) {
        if (data.isOwner(memberUuid) || data.isTrusted(memberUuid)) return false;
        data.denied().remove(memberUuid);
        data.trusted().put(memberUuid, memberName);
        db.saveMemberAsync(grid.worldName(), data.id(), memberUuid, memberName, ROLE_TRUSTED);
        return true;
    }

    public boolean untrust(PlotData data, UUID memberUuid) {
        if (data.trusted().remove(memberUuid) == null) return false;
        db.removeMemberAsync(grid.worldName(), data.id(), memberUuid);
        return true;
    }

    public boolean deny(PlotData data, UUID memberUuid, String memberName) {
        if (data.isOwner(memberUuid) || data.isDenied(memberUuid)) return false;
        data.trusted().remove(memberUuid);
        data.denied().put(memberUuid, memberName);
        db.saveMemberAsync(grid.worldName(), data.id(), memberUuid, memberName, ROLE_DENIED);
        return true;
    }

    public boolean undeny(PlotData data, UUID memberUuid) {
        if (data.denied().remove(memberUuid) == null) return false;
        db.removeMemberAsync(grid.worldName(), data.id(), memberUuid);
        return true;
    }

    public void delete(PlotData data, Runnable onDone) {
        plots.remove(data.id());
        db.deletePlotAsync(grid.worldName(), data.id());
        clearPlot(data.id(), onDone);
    }

    // Limpa o plot em fatias de 2 fileiras X por tick para evitar queda de TPS
    public boolean clearPlot(PlotId id, Runnable onDone) {
        World world = getPlotWorld();
        if (world == null || !clearing.add(id)) return false;

        int minX = grid.minX(id);
        int maxX = grid.maxX(id);
        int minZ = grid.minZ(id);
        int maxZ = grid.maxZ(id);
        int minY = world.getMinHeight();
        int maxY = world.getMaxHeight() - 1;
        int floorY = grid.plotHeight();

        Material bottom = grid.bottomBlock();
        Material fill = grid.fillBlock();
        Material floor = grid.floorBlock();

        new BukkitRunnable() {
            int currentX = minX;

            @Override
            public void run() {
                int endX = Math.min(maxX, currentX + 1);
                for (int x = currentX; x <= endX; x++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        world.getBlockAt(x, minY, z).setType(bottom, false);
                        for (int y = minY + 1; y < floorY; y++) {
                            var b = world.getBlockAt(x, y, z);
                            if (b.getType() != fill) b.setType(fill, false);
                        }
                        var f = world.getBlockAt(x, floorY, z);
                        if (f.getType() != floor) f.setType(floor, false);
                        for (int y = floorY + 1; y <= maxY; y++) {
                            var a = world.getBlockAt(x, y, z);
                            if (!a.getType().isAir()) a.setType(Material.AIR, false);
                        }
                    }
                }
                currentX = endX + 1;
                if (currentX > maxX) {
                    clearing.remove(id);
                    cancel();
                    if (onDone != null) onDone.run();
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);

        return true;
    }
}
