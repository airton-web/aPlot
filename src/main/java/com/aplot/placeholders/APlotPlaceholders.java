package com.aplot.placeholders;

import com.aplot.APlot;
import com.aplot.manager.PlotManager;
import com.aplot.world.PlotGrid.PlotId;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public class APlotPlaceholders extends PlaceholderExpansion {

    private final APlot plugin;

    public APlotPlaceholders(APlot plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() { return "aplot"; }

    @Override
    public @NotNull String getAuthor() { return "airton-web"; }

    @Override
    public @NotNull String getVersion() { return plugin.getPluginMeta().getVersion(); }

    @Override
    public boolean persist() { return true; }

    @Override
    public String onPlaceholderRequest(Player player, @NotNull String params) {
        if (player == null) return "";
        PlotManager pm = plugin.getPlotManager();
        return switch (params.toLowerCase()) {
            case "count" -> String.valueOf(pm.getPlotsByOwner(player.getUniqueId()).size());
            case "limit" -> {
                int lim = pm.getPlotLimit(player);
                yield lim == Integer.MAX_VALUE ? "∞" : String.valueOf(lim);
            }
            case "current_owner" -> {
                PlotId id = pm.getGrid().getPlotIdAt(player.getLocation());
                if (id == null) yield "Estrada";
                PlotManager.PlotData data = pm.getPlot(id);
                yield data != null ? data.ownerName() : "Livre";
            }
            case "current_id" -> {
                PlotId id = pm.getGrid().getPlotIdAt(player.getLocation());
                yield id != null ? id.formatted() : "-";
            }
            default -> null;
        };
    }
}
