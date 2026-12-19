package com.oekodaddy.garten;

import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.inventory.ItemStack;

public final class Wildwuchs implements Listener {

    private final OekoGarten plugin;

    public Wildwuchs(OekoGarten plugin) {
        this.plugin = plugin;
    }

    private boolean imGarten(World w) {
        return w != null && w.getName().equalsIgnoreCase(
                plugin.getConfig().getString("welt", "garten"));
    }

    /** Melone oder Kuerbis - die beiden wachsen aus einem Staengel. */
    private boolean istFrucht(Material m) {
        return m == Material.MELON || m == Material.PUMPKIN;
    }

    /**
     * KEINE FRUCHT MEHR DANEBEN
     * Der Staengel waechst ueber BlockSpreadEvent eine Frucht auf ein
     * Nachbarfeld. Genau das wird hier unterbunden.
     */
    @EventHandler(ignoreCancelled = true)
    public void aufAusbreiten(BlockSpreadEvent e) {
        if (!imGarten(e.getBlock().getWorld())) return;
        if (!istFrucht(e.getNewState().getType())) return;
        e.setCancelled(true);
    }

    /**
     * Sicherheitshalber auch das gewoehnliche Wachsen abfangen - je
     * nach Fassung meldet der Server das eine oder das andere.
     */
    @EventHandler(ignoreCancelled = true)
    public void aufWachsen(BlockGrowEvent e) {
        if (!imGarten(e.getBlock().getWorld())) return;
        if (!istFrucht(e.getNewState().getType())) return;
        e.setCancelled(true);
    }

    /**
     * SCHON VORHANDENE WILDE FRUECHTE
     * Eine wilde Frucht faellt als GANZE Frucht, nicht in Scheiben.
     * Unsere eigenen Pflanzungen bleiben unberuehrt - um die kuemmert
     * sich die Ernte.
     */
    @EventHandler(ignoreCancelled = true)
    public void aufAbbau(BlockBreakEvent e) {
        Block b = e.getBlock();
        if (!imGarten(b.getWorld())) return;
        if (!istFrucht(b.getType())) return;
        if (plugin.pflanzerAn(b.getLocation()) != null) return;
        Material ganz = b.getType();
        e.setDropItems(false);
        if (e.getPlayer().getGameMode() != GameMode.CREATIVE) {
            b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 0.5, 0.5),
                                           new ItemStack(ganz, 1));
        }
    }
}
