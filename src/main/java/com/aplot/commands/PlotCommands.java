package com.aplot.commands;

import com.aplot.APlot;
import com.aplot.manager.ConfigManager;
import com.aplot.manager.PlotManager;
import com.aplot.manager.PlotManager.PlotData;
import com.aplot.menu.PlotMenu;
import com.aplot.world.PlotGrid;
import com.aplot.world.PlotGrid.PlotId;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.*;

public class PlotCommands implements CommandExecutor, TabCompleter {

    private static final List<String> SUBS = List.of(
            "auto", "claim", "home", "sethome", "info", "list",
            "trust", "untrust", "deny", "undeny", "clear", "delete", "menu", "reload"
    );

    private final APlot plugin;
    private final PlotManager pm;
    private final PlotMenu menu;
    private final ConfigManager cfg;

    public PlotCommands(APlot plugin, PlotManager pm, PlotMenu menu) {
        this.plugin = plugin;
        this.pm = pm;
        this.menu = menu;
        this.cfg = plugin.getConfigManager();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 0) {
            if (sender instanceof Player player) {
                menu.open(player);
            } else {
                sendHelp(sender);
            }
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("reload")) {
            if (!sender.hasPermission("aplot.admin")) {
                cfg.send(sender, "commands.no-permission");
                return true;
            }
            cfg.reload();
            cfg.send(sender, "messages.reloaded");
            return true;
        }

        if (!(sender instanceof Player player)) {
            cfg.send(sender, "commands.player-only");
            return true;
        }

        if (!player.hasPermission("aplot.use")) {
            cfg.send(player, "commands.no-permission");
            return true;
        }

        switch (sub) {
            case "menu" -> menu.open(player);
            case "auto" -> handleAuto(player);
            case "claim" -> handleClaim(player);
            case "home", "h" -> handleHome(player, args);
            case "sethome" -> handleSetHome(player);
            case "info", "i" -> handleInfo(player);
            case "list" -> handleList(player);
            case "trust", "add" -> handleTrust(player, args);
            case "untrust", "remove" -> handleUntrust(player, args);
            case "deny", "ban" -> handleDeny(player, args);
            case "undeny", "unban" -> handleUndeny(player, args);
            case "clear" -> handleClear(player);
            case "delete", "dispose" -> handleDelete(player);
            default -> sendHelp(player);
        }
        return true;
    }

    private void handleAuto(Player player) {
        World world = pm.getPlotWorld();
        if (world == null) {
            cfg.send(player, "messages.world-not-found");
            return;
        }
        int owned = pm.getPlotsByOwner(player.getUniqueId()).size();
        int limit = pm.getPlotLimit(player);
        if (owned >= limit) {
            cfg.send(player, "messages.plot-limit-reached", "limit", String.valueOf(limit));
            return;
        }

        PlotId freeId = pm.findNextFreePlot();
        PlotData data = pm.claim(player, freeId);
        if (data == null) {
            cfg.send(player, "messages.already-claimed");
            return;
        }
        player.teleport(data.getHome(world, pm.getGrid()));
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.2f);
        cfg.send(player, "messages.claimed", "id", freeId.formatted());
    }

    private void handleClaim(Player player) {
        PlotGrid grid = pm.getGrid();
        if (!grid.isPlotWorld(player.getWorld())) {
            cfg.send(player, "messages.not-in-plot-world");
            return;
        }
        PlotId id = grid.getPlotIdAt(player.getLocation());
        if (id == null) {
            cfg.send(player, "messages.not-inside-plot");
            return;
        }
        if (pm.getPlot(id) != null) {
            cfg.send(player, "messages.already-claimed");
            return;
        }
        int owned = pm.getPlotsByOwner(player.getUniqueId()).size();
        int limit = pm.getPlotLimit(player);
        if (owned >= limit) {
            cfg.send(player, "messages.plot-limit-reached", "limit", String.valueOf(limit));
            return;
        }
        pm.claim(player, id);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.2f);
        cfg.send(player, "messages.claimed", "id", id.formatted());
    }

    private void handleHome(Player player, String[] args) {
        World world = pm.getPlotWorld();
        if (world == null) {
            cfg.send(player, "messages.world-not-found");
            return;
        }

        List<PlotData> targetPlots;
        int index = 1;

        if (args.length == 1) {
            targetPlots = pm.getPlotsByOwner(player.getUniqueId());
        } else {
            try {
                index = Integer.parseInt(args[1]);
                targetPlots = pm.getPlotsByOwner(player.getUniqueId());
            } catch (NumberFormatException e) {
                targetPlots = pm.getPlotsByOwnerName(args[1]);
                if (args.length >= 3) {
                    try { index = Integer.parseInt(args[2]); } catch (NumberFormatException ignored) {}
                }
            }
        }

        if (targetPlots.isEmpty()) {
            cfg.send(player, "messages.no-plots");
            return;
        }
        if (index < 1 || index > targetPlots.size()) {
            cfg.send(player, "messages.plot-index-invalid", "max", String.valueOf(targetPlots.size()));
            return;
        }

        PlotData data = targetPlots.get(index - 1);
        if (data.isDenied(player.getUniqueId()) && !player.hasPermission("aplot.admin")) {
            cfg.send(player, "messages.plot-denied-entry", "owner", data.ownerName());
            return;
        }

        player.teleport(data.getHome(world, pm.getGrid()));
        cfg.send(player, "messages.teleported-home", "id", data.id().formatted(), "owner", data.ownerName());
    }

    private void handleSetHome(Player player) {
        PlotData data = requireOwnedPlotHere(player);
        if (data == null) return;
        pm.setHome(data, player.getLocation());
        cfg.send(player, "messages.home-set");
    }

    private void handleInfo(Player player) {
        PlotId id = pm.getGrid().getPlotIdAt(player.getLocation());
        if (id == null) {
            cfg.send(player, "messages.not-inside-plot");
            return;
        }
        PlotData data = pm.getPlot(id);
        if (data == null) {
            cfg.send(player, "messages.info-free", "id", id.formatted());
            return;
        }
        String trusted = data.trusted().isEmpty() ? "Nenhum" : String.join(", ", data.trusted().values());
        String denied = data.denied().isEmpty() ? "Nenhum" : String.join(", ", data.denied().values());
        cfg.send(player, "messages.info-header", "id", id.formatted());
        cfg.send(player, "messages.info-owner", "owner", data.ownerName());
        cfg.send(player, "messages.info-trusted", "trusted", trusted);
        cfg.send(player, "messages.info-denied", "denied", denied);
    }

    private void handleList(Player player) {
        List<PlotData> owned = pm.getPlotsByOwner(player.getUniqueId());
        if (owned.isEmpty()) {
            cfg.send(player, "messages.no-plots");
            return;
        }
        int limit = pm.getPlotLimit(player);
        String limitStr = limit == Integer.MAX_VALUE ? "∞" : String.valueOf(limit);
        cfg.send(player, "messages.list-header", "count", String.valueOf(owned.size()), "limit", limitStr);
        for (int i = 0; i < owned.size(); i++) {
            cfg.send(player, "messages.list-entry", "num", String.valueOf(i + 1), "id", owned.get(i).id().formatted());
        }
    }

    private void handleTrust(Player player, String[] args) {
        if (args.length != 2) {
            cfg.send(player, "messages.usage-trust");
            return;
        }
        PlotData data = requireOwnedPlotHere(player);
        if (data == null) return;
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            cfg.send(player, "messages.player-not-found");
            return;
        }
        if (!pm.trust(data, target.getUniqueId(), target.getName())) {
            cfg.send(player, "messages.already-trusted");
            return;
        }
        cfg.send(player, "messages.trusted", "target", target.getName());
    }

    private void handleUntrust(Player player, String[] args) {
        if (args.length != 2) {
            cfg.send(player, "messages.usage-untrust");
            return;
        }
        PlotData data = requireOwnedPlotHere(player);
        if (data == null) return;
        UUID targetId = findMemberByName(data.trusted(), args[1]);
        if (targetId == null || !pm.untrust(data, targetId)) {
            cfg.send(player, "messages.not-trusted");
            return;
        }
        cfg.send(player, "messages.untrusted", "target", args[1]);
    }

    private void handleDeny(Player player, String[] args) {
        if (args.length != 2) {
            cfg.send(player, "messages.usage-deny");
            return;
        }
        PlotData data = requireOwnedPlotHere(player);
        if (data == null) return;
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            cfg.send(player, "messages.player-not-found");
            return;
        }
        if (!pm.deny(data, target.getUniqueId(), target.getName())) {
            cfg.send(player, "messages.already-denied");
            return;
        }
        // Expulsa na hora se o jogador banido estiver dentro do plot
        if (data.id().equals(pm.getGrid().getPlotIdAt(target.getLocation()))) {
            target.teleport(pm.getGrid().defaultHome(target.getWorld(), data.id()));
            cfg.send(target, "messages.plot-denied-entry", "owner", data.ownerName());
        }
        cfg.send(player, "messages.denied", "target", target.getName());
    }

    private void handleUndeny(Player player, String[] args) {
        if (args.length != 2) {
            cfg.send(player, "messages.usage-undeny");
            return;
        }
        PlotData data = requireOwnedPlotHere(player);
        if (data == null) return;
        UUID targetId = findMemberByName(data.denied(), args[1]);
        if (targetId == null || !pm.undeny(data, targetId)) {
            cfg.send(player, "messages.not-denied");
            return;
        }
        cfg.send(player, "messages.undenied", "target", args[1]);
    }

    private void handleClear(Player player) {
        PlotData data = requireOwnedPlotHere(player);
        if (data == null) return;
        if (!pm.clearPlot(data.id(), () -> {
            if (player.isOnline()) cfg.send(player, "messages.cleared");
        })) {
            cfg.send(player, "messages.already-clearing");
            return;
        }
        cfg.send(player, "messages.clearing");
    }

    private void handleDelete(Player player) {
        PlotData data = requireOwnedPlotHere(player);
        if (data == null) return;
        pm.delete(data, () -> {
            if (player.isOnline()) cfg.send(player, "messages.deleted");
        });
        cfg.send(player, "messages.clearing");
    }

    private PlotData requireOwnedPlotHere(Player player) {
        PlotId id = pm.getGrid().getPlotIdAt(player.getLocation());
        if (id == null) {
            cfg.send(player, "messages.not-inside-plot");
            return null;
        }
        PlotData data = pm.getPlot(id);
        if (data == null) {
            cfg.send(player, "messages.not-claimed");
            return null;
        }
        if (!data.isOwner(player.getUniqueId()) && !player.hasPermission("aplot.admin")) {
            cfg.send(player, "messages.not-owner");
            return null;
        }
        return data;
    }

    private UUID findMemberByName(Map<UUID, String> map, String name) {
        for (Map.Entry<UUID, String> entry : map.entrySet()) {
            if (entry.getValue().equalsIgnoreCase(name)) return entry.getKey();
        }
        return null;
    }

    private void sendHelp(CommandSender sender) {
        cfg.send(sender, "messages.help-header");
        cfg.send(sender, "messages.help-1");
        cfg.send(sender, "messages.help-2");
        cfg.send(sender, "messages.help-3");
        cfg.send(sender, "messages.help-4");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (args.length == 1) {
            String lower = args[0].toLowerCase(Locale.ROOT);
            List<String> out = new ArrayList<>();
            for (String s : SUBS) {
                if (s.equals("reload") && !sender.hasPermission("aplot.admin")) continue;
                if (s.startsWith(lower)) out.add(s);
            }
            return out;
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (List.of("trust", "add", "untrust", "remove", "deny", "ban", "undeny", "unban", "home", "h").contains(sub)) {
                String lower = args[1].toLowerCase(Locale.ROOT);
                List<String> names = new ArrayList<>();
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (p.getName().toLowerCase(Locale.ROOT).startsWith(lower)) names.add(p.getName());
                }
                return names;
            }
        }
        return List.of();
    }
}
