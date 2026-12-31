package com.aplot.world;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;

// Matemática pura do grid de plots (usa floorDiv/floorMod para lidar corretamente com coordenadas negativas)
public class PlotGrid {

    public record PlotId(int x, int z) {
        public String formatted() {
            return x + ";" + z;
        }
    }

    private final String worldName;
    private final int plotSize;
    private final int roadWidth;
    private final int totalSize;
    private final int plotHeight;

    private final Material floorBlock;
    private final Material fillBlock;
    private final Material roadBlock;
    private final Material wallBlock;
    private final Material bottomBlock;

    public PlotGrid(FileConfiguration config) {
        this.worldName = config.getString("world.name", "terrenos");
        this.plotSize = Math.max(8, config.getInt("world.plot-size", 32));
        this.roadWidth = Math.max(3, config.getInt("world.road-width", 7));
        this.totalSize = this.plotSize + this.roadWidth;
        this.plotHeight = Math.max(10, Math.min(250, config.getInt("world.plot-height", 64)));

        this.floorBlock = matchBlock(config.getString("world.floor-block"), Material.GRASS_BLOCK);
        this.fillBlock = matchBlock(config.getString("world.fill-block"), Material.DIRT);
        this.roadBlock = matchBlock(config.getString("world.road-block"), Material.STONE_BRICKS);
        this.wallBlock = matchBlock(config.getString("world.wall-block"), Material.SMOOTH_STONE_SLAB);
        this.bottomBlock = matchBlock(config.getString("world.bottom-block"), Material.BEDROCK);
    }

    public String worldName() { return worldName; }
    public int plotSize() { return plotSize; }
    public int roadWidth() { return roadWidth; }
    public int totalSize() { return totalSize; }
    public int plotHeight() { return plotHeight; }
    public Material floorBlock() { return floorBlock; }
    public Material fillBlock() { return fillBlock; }
    public Material roadBlock() { return roadBlock; }
    public Material wallBlock() { return wallBlock; }
    public Material bottomBlock() { return bottomBlock; }

    public boolean isPlotWorld(World world) {
        return world != null && world.getName().equalsIgnoreCase(worldName);
    }

    public boolean isInsidePlot(int blockX, int blockZ) {
        int lx = Math.floorMod(blockX, totalSize);
        int lz = Math.floorMod(blockZ, totalSize);
        return lx < plotSize && lz < plotSize;
    }

    public boolean isWall(int blockX, int blockZ) {
        int lx = Math.floorMod(blockX, totalSize);
        int lz = Math.floorMod(blockZ, totalSize);
        if (lx < plotSize && lz < plotSize) return false;
        boolean onXBorder = (lx == plotSize || lx == totalSize - 1) && (lz <= plotSize || lz == totalSize - 1);
        boolean onZBorder = (lz == plotSize || lz == totalSize - 1) && (lx <= plotSize || lx == totalSize - 1);
        return onXBorder || onZBorder;
    }

    // Devolve o PlotId se (blockX, blockZ) estiver dentro da área construível de um plot, ou null se for estrada/borda
    public PlotId getPlotIdAt(int blockX, int blockZ) {
        if (!isInsidePlot(blockX, blockZ)) return null;
        return new PlotId(Math.floorDiv(blockX, totalSize), Math.floorDiv(blockZ, totalSize));
    }

    public PlotId getPlotIdAt(Location loc) {
        if (loc == null || !isPlotWorld(loc.getWorld())) return null;
        return getPlotIdAt(loc.getBlockX(), loc.getBlockZ());
    }

    public int minX(PlotId id) { return id.x() * totalSize; }
    public int minZ(PlotId id) { return id.z() * totalSize; }
    public int maxX(PlotId id) { return minX(id) + plotSize - 1; }
    public int maxZ(PlotId id) { return minZ(id) + plotSize - 1; }

    // Spawn padrão: na borda frontal (estrada), olhando para dentro do plot
    public Location defaultHome(World world, PlotId id) {
        double cx = minX(id) + plotSize / 2.0;
        double z = minZ(id) - 1.5;
        return new Location(world, cx, plotHeight + 1.0, z, 0f, 0f);
    }

    private Material matchBlock(String name, Material fallback) {
        if (name == null) return fallback;
        Material m = Material.matchMaterial(name);
        return (m != null && m.isBlock()) ? m : fallback;
    }
}
