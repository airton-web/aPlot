package com.aplot.world;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.bukkit.block.Biome;

import java.util.List;
import java.util.Random;

public class PlotChunkGenerator extends ChunkGenerator {

    private final PlotGrid grid;

    public PlotChunkGenerator(PlotGrid grid) {
        this.grid = grid;
    }

    @Override
    public void generateNoise(WorldInfo worldInfo, Random random, int chunkX, int chunkZ, ChunkData chunkData) {
        int minY = worldInfo.getMinHeight();
        int height = grid.plotHeight();

        for (int lx = 0; lx < 16; lx++) {
            int worldX = (chunkX << 4) + lx;
            for (int lz = 0; lz < 16; lz++) {
                int worldZ = (chunkZ << 4) + lz;

                chunkData.setBlock(lx, minY, lz, grid.bottomBlock());
                for (int y = minY + 1; y < height; y++) {
                    chunkData.setBlock(lx, y, lz, grid.fillBlock());
                }

                if (grid.isInsidePlot(worldX, worldZ)) {
                    chunkData.setBlock(lx, height, lz, grid.floorBlock());
                } else {
                    chunkData.setBlock(lx, height, lz, grid.roadBlock());
                    if (grid.isWall(worldX, worldZ)) {
                        chunkData.setBlock(lx, height + 1, lz, grid.wallBlock());
                    }
                }
            }
        }
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo worldInfo) {
        return new BiomeProvider() {
            @Override
            public Biome getBiome(WorldInfo info, int x, int y, int z) {
                return Biome.PLAINS;
            }

            @Override
            public List<Biome> getBiomes(WorldInfo info) {
                return List.of(Biome.PLAINS);
            }
        };
    }

    @Override
    public Location getFixedSpawnLocation(World world, Random random) {
        return grid.defaultHome(world, new PlotGrid.PlotId(0, 0));
    }
}
