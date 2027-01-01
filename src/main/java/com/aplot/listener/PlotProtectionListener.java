package com.aplot.listener;

import com.aplot.APlot;
import com.aplot.manager.ConfigManager;
import com.aplot.manager.PlotManager;
import com.aplot.world.PlotGrid;
import com.aplot.world.PlotGrid.PlotId;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.weather.WeatherChangeEvent;

import java.util.Objects;

public class PlotProtectionListener implements Listener {

    private final APlot plugin;
    private final PlotManager plotManager;
    private final PlotGrid grid;

    public PlotProtectionListener(APlot plugin, PlotManager plotManager) {
        this.plugin = plugin;
        this.plotManager = plotManager;
        this.grid = plotManager.getGrid();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (!grid.isPlotWorld(event.getBlock().getWorld())) return;
        if (!plotManager.canBuild(event.getPlayer(), event.getBlock().getLocation())) {
            event.setCancelled(true);
            plugin.getConfigManager().send(event.getPlayer(), "messages.no-build");
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (!grid.isPlotWorld(event.getBlock().getWorld())) return;
        if (!plotManager.canBuild(event.getPlayer(), event.getBlock().getLocation())) {
            event.setCancelled(true);
            plugin.getConfigManager().send(event.getPlayer(), "messages.no-build");
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        Block clicked = event.getClickedBlock();
        if (clicked == null || !grid.isPlotWorld(clicked.getWorld())) return;
        if (event.getAction() == Action.PHYSICAL) {
            if (!plotManager.canBuild(event.getPlayer(), clicked.getLocation())) {
                event.setCancelled(true);
            }
            return;
        }
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && clicked.getType().isInteractable()) {
            if (!plotManager.canBuild(event.getPlayer(), clicked.getLocation())) {
                event.setCancelled(true);
                plugin.getConfigManager().send(event.getPlayer(), "messages.no-interact");
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        if (!grid.isPlotWorld(event.getBlock().getWorld())) return;
        if (!plotManager.canBuild(event.getPlayer(), event.getBlock().getLocation())) {
            event.setCancelled(true);
            plugin.getConfigManager().send(event.getPlayer(), "messages.no-build");
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        if (!grid.isPlotWorld(event.getBlock().getWorld())) return;
        if (!plotManager.canBuild(event.getPlayer(), event.getBlock().getLocation())) {
            event.setCancelled(true);
            plugin.getConfigManager().send(event.getPlayer(), "messages.no-build");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onLiquidFlow(BlockFromToEvent event) {
        if (!grid.isPlotWorld(event.getBlock().getWorld())) return;
        PlotId fromId = grid.getPlotIdAt(event.getBlock().getLocation());
        PlotId toId = grid.getPlotIdAt(event.getToBlock().getLocation());
        if (!Objects.equals(fromId, toId) || toId == null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (!grid.isPlotWorld(event.getBlock().getWorld())) return;
        PlotId originId = grid.getPlotIdAt(event.getBlock().getLocation());
        for (Block moved : event.getBlocks()) {
            PlotId destId = grid.getPlotIdAt(moved.getRelative(event.getDirection()).getLocation());
            if (!Objects.equals(originId, destId) || destId == null) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (!grid.isPlotWorld(event.getBlock().getWorld())) return;
        PlotId originId = grid.getPlotIdAt(event.getBlock().getLocation());
        for (Block moved : event.getBlocks()) {
            PlotId srcId = grid.getPlotIdAt(moved.getLocation());
            if (!Objects.equals(originId, srcId) || srcId == null) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        if (grid.isPlotWorld(event.getLocation().getWorld())) {
            event.blockList().clear();
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        if (grid.isPlotWorld(event.getBlock().getWorld())) {
            event.blockList().clear();
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onWeatherChange(WeatherChangeEvent event) {
        if (!event.toWeatherState()) return;
        if (!grid.isPlotWorld(event.getWorld())) return;
        if (plugin.getConfig().getBoolean("options.disable-weather", true)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        if (!grid.isPlotWorld(event.getLocation().getWorld())) return;
        if (!plugin.getConfig().getBoolean("options.disable-mob-spawning", true)) return;

        SpawnReason reason = event.getSpawnReason();
        if (reason == SpawnReason.CUSTOM || reason == SpawnReason.COMMAND) return;
        if (plugin.getConfig().getBoolean("options.allow-spawners", true)
                && (reason == SpawnReason.SPAWNER || reason == SpawnReason.SPAWNER_EGG || reason == SpawnReason.BREEDING)) {
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        if (!grid.isPlotWorld(event.getEntity().getWorld())) return;
        if (event.getDamager() instanceof Player attacker && !(event.getEntity() instanceof Player)) {
            if (!plotManager.canBuild(attacker, event.getEntity().getLocation())) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (from.getBlockX() == to.getBlockX() && from.getBlockZ() == to.getBlockZ()) return;
        if (!grid.isPlotWorld(to.getWorld())) return;

        PlotId fromId = grid.getPlotIdAt(from);
        PlotId toId = grid.getPlotIdAt(to);
        if (Objects.equals(fromId, toId) || toId == null) return;

        Player player = event.getPlayer();
        ConfigManager cfg = plugin.getConfigManager();
        PlotManager.PlotData data = plotManager.getPlot(toId);

        if (data != null && data.isDenied(player.getUniqueId()) && !player.hasPermission("aplot.admin")) {
            event.setCancelled(true);
            cfg.send(player, "messages.plot-denied-entry", "owner", data.ownerName());
            return;
        }

        if (plugin.getConfig().getBoolean("options.enter-actionbar", true)) {
            if (data != null) {
                player.sendActionBar(cfg.get("messages.enter-owned", "owner", data.ownerName(), "id", toId.formatted()));
            } else {
                player.sendActionBar(cfg.get("messages.enter-free", "id", toId.formatted()));
            }
        }
    }
}
