package com.aplot;

import com.aplot.commands.PlotCommands;
import com.aplot.listener.PlotProtectionListener;
import com.aplot.manager.ConfigManager;
import com.aplot.manager.DatabaseManager;
import com.aplot.manager.PlotManager;
import com.aplot.menu.PlotMenu;
import com.aplot.placeholders.APlotPlaceholders;
import com.aplot.world.PlotChunkGenerator;
import com.aplot.world.PlotGrid;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.command.PluginCommand;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.java.JavaPlugin;

import java.sql.SQLException;

public final class APlot extends JavaPlugin {

    private static APlot instance;

    private ConfigManager configManager;
    private PlotGrid grid;
    private DatabaseManager databaseManager;
    private PlotManager plotManager;

    @Override
    public void onLoad() {
        instance = this;
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        configManager = new ConfigManager(this);
        grid = new PlotGrid(getConfig());

        databaseManager = new DatabaseManager(this);
        try {
            databaseManager.initialize();
        } catch (SQLException e) {
            getLogger().severe("Falha ao inicializar banco de dados do aPlot: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        plotManager = new PlotManager(this, grid, databaseManager);
        PlotMenu plotMenu = new PlotMenu(this, plotManager);

        getServer().getPluginManager().registerEvents(new PlotProtectionListener(this, plotManager), this);
        getServer().getPluginManager().registerEvents(plotMenu, this);

        PluginCommand plotCmd = getCommand("plot");
        if (plotCmd != null) {
            PlotCommands executor = new PlotCommands(this, plotManager, plotMenu);
            plotCmd.setExecutor(executor);
            plotCmd.setTabCompleter(executor);
        }

        // Plugin carrega em STARTUP (para getDefaultWorldGenerator), então criação do mundo
        // e hook do PlaceholderAPI rodam no primeiro tick após POSTWORLD.
        Bukkit.getScheduler().runTask(this, () -> {
            World plotWorld = Bukkit.getWorld(grid.worldName());
            if (getConfig().getBoolean("world.auto-create", true) && plotWorld == null) {
                getLogger().info("Criando/carregando mundo de plots '" + grid.worldName() + "'...");
                WorldCreator creator = new WorldCreator(grid.worldName());
                creator.generator(new PlotChunkGenerator(grid));
                plotWorld = creator.createWorld();
            }

            if (plotWorld != null) {
                if (getConfig().getBoolean("options.disable-mob-spawning", true)) {
                    plotWorld.setGameRule(GameRule.DO_MOB_SPAWNING, false);
                }
                if (getConfig().getBoolean("options.disable-weather", true)) {
                    plotWorld.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
                    plotWorld.setStorm(false);
                    plotWorld.setThundering(false);
                }
                if (getConfig().getBoolean("options.always-day", true)) {
                    plotWorld.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
                    plotWorld.setTime(6000L);
                }
            }

            if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
                new APlotPlaceholders(this).register();
                getLogger().info("Placeholders do aPlot registrados no PlaceholderAPI.");
            }
        });

        getLogger().info("aPlot habilitado com sucesso! Mundo: " + grid.worldName());
    }

    @Override
    public void onDisable() {
        if (databaseManager != null) {
            databaseManager.close();
        }
        getLogger().info("aPlot desabilitado.");
    }

    // Permite criar mundos de plot via Multiverse-Core: /mv create terrenos normal -g aPlot
    @Override
    public ChunkGenerator getDefaultWorldGenerator(String worldName, String id) {
        if (grid == null) {
            saveDefaultConfig();
            grid = new PlotGrid(getConfig());
        }
        return new PlotChunkGenerator(grid);
    }

    public static APlot getInstance() { return instance; }
    public ConfigManager getConfigManager() { return configManager; }
    public PlotGrid getGrid() { return grid; }
    public PlotManager getPlotManager() { return plotManager; }
}
