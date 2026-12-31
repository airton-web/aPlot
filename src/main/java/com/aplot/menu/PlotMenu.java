package com.aplot.menu;

import com.aplot.APlot;
import com.aplot.manager.ConfigManager;
import com.aplot.manager.PlotManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

public class PlotMenu implements Listener {

    private static final int SLOT_AUTO = 10;
    private static final int SLOT_HOME = 12;
    private static final int SLOT_INFO = 14;
    private static final int SLOT_CLEAR = 16;

    private final APlot plugin;
    private final PlotManager plotManager;

    public PlotMenu(APlot plugin, PlotManager plotManager) {
        this.plugin = plugin;
        this.plotManager = plotManager;
    }

    public void open(Player player) {
        ConfigManager cfg = plugin.getConfigManager();
        Inventory inv = Bukkit.createInventory(new PlotMenuHolder(), 27, cfg.get("menu.title"));
        fill(inv);

        int count = plotManager.getPlotsByOwner(player.getUniqueId()).size();
        int limit = plotManager.getPlotLimit(player);
        String limitStr = limit == Integer.MAX_VALUE ? "∞" : String.valueOf(limit);

        inv.setItem(SLOT_AUTO, icon(Material.GRASS_BLOCK,
                cfg.get("menu.auto-name"),
                List.of(Component.empty(),
                        cfg.get("menu.auto-lore"),
                        cfg.get("menu.limit-lore", "count", String.valueOf(count), "limit", limitStr))));

        inv.setItem(SLOT_HOME, icon(Material.OAK_DOOR,
                cfg.get("menu.home-name"),
                List.of(Component.empty(), cfg.get("menu.home-lore"))));

        inv.setItem(SLOT_INFO, icon(Material.BOOK,
                cfg.get("menu.info-name"),
                List.of(Component.empty(), cfg.get("menu.info-lore"))));

        inv.setItem(SLOT_CLEAR, icon(Material.TNT,
                cfg.get("menu.clear-name"),
                List.of(Component.empty(), cfg.get("menu.clear-lore"))));

        player.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof PlotMenuHolder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getClickedInventory() != event.getInventory()) return;

        int slot = event.getSlot();
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.1f);
        player.closeInventory();

        if (slot == SLOT_AUTO) {
            player.performCommand("plot auto");
        } else if (slot == SLOT_HOME) {
            player.performCommand("plot home");
        } else if (slot == SLOT_INFO) {
            player.performCommand("plot info");
        } else if (slot == SLOT_CLEAR) {
            player.performCommand("plot clear");
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof PlotMenuHolder) {
            event.setCancelled(true);
        }
    }

    private ItemStack icon(Material mat, Component name, List<Component> lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(name);
        meta.lore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    private void fill(Inventory inv) {
        ItemStack pane = icon(Material.GRAY_STAINED_GLASS_PANE, Component.text(" "), List.of());
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, pane);
    }

    private static final class PlotMenuHolder implements InventoryHolder {
        @Override
        public Inventory getInventory() { return null; }
    }
}
