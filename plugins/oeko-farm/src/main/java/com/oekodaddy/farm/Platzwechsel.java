package com.oekodaddy.farm;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.ArrayList;
import java.util.List;

// Platzhalter - wird ersetzt.
public final class Platzwechsel {

    private final JavaPlugin plugin;
    private boolean laeuft = false;

    public Platzwechsel(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean laeuft() { return laeuft; }

    /**
     * Sucht im Ring um den Startpunkt eine ebene, offene Flaeche.
     * Geprueft wird ein Raster ueber die ganze Platzflaeche: der
     * Hoehenunterschied darf klein sein, und es darf kein Wasser oder
     * Lava an der Oberflaeche liegen.
     *
     * Gibt {x, y, z} zurueck oder null, wenn nichts passt.
     */
    public int[] suchen(World welt, int startX, int startZ, int radius, int suchweite) {
        int bestesMass = Integer.MAX_VALUE;
        int[] beste = null;
        // In Schritten von 32 Bloecken absuchen - feiner lohnt nicht.
        for (int x = startX - suchweite; x <= startX + suchweite; x += 32) {
            for (int z = startZ - suchweite; z <= startZ + suchweite; z += 32) {
                if (!welt.isChunkGenerated(x >> 4, z >> 4)) continue;
                int mass = bewerten(welt, x, z, radius);
                if (mass < 0) continue;
                if (mass < bestesMass) {
                    bestesMass = mass;
                    beste = new int[] { x, welt.getHighestBlockYAt(x, z), z };
                }
            }
        }
        return beste;
    }

    /**
     * Wie uneben ist es hier? Kleiner ist besser, minus eins heisst
     * unbrauchbar.
     */
    private int bewerten(World welt, int mx, int mz, int radius) {
        int hoch = Integer.MIN_VALUE, tief = Integer.MAX_VALUE;
        for (int dx = -radius; dx <= radius; dx += 4) {
            for (int dz = -radius; dz <= radius; dz += 4) {
                int x = mx + dx, z = mz + dz;
                int y = welt.getHighestBlockYAt(x, z);
                if (y < 55 || y > 110) return -1;          // zu tief oder zu hoch
                Material oben = welt.getBlockAt(x, y, z).getType();
                if (oben == Material.WATER || oben == Material.LAVA
                        || oben == Material.ICE) {
                    return -1;                              // kein Wasser, keine Lava
                }
                if (y > hoch) hoch = y;
                if (y < tief) tief = y;
            }
        }
        int unterschied = hoch - tief;
        // Mehr als acht Bloecke Unterschied heisst Berg oder Schlucht.
        return unterschied > 8 ? -1 : unterschied;
    }

    /**
     * Setzt alles im alten Platzbereich auf Luft - blockweise und
     * ueber Ticks verteilt, weil der Befehl fill auf diesem Server
     * nicht zur Verfuegung steht und zehntausende Bloecke auf einmal
     * den Server anhalten wuerden.
     */
    public boolean abraeumen(World welt, int mx, int my, int mz, int radius,
                             CommandSender melder) {
        if (laeuft) {
            melder.sendMessage("§cEs läuft schon ein Abtrag.");
            return false;
        }
        laeuft = true;
        final List<int[]> saeulen = new ArrayList<>();
        for (int x = mx - radius; x <= mx + radius; x++) {
            for (int z = mz - radius; z <= mz + radius; z++) {
                saeulen.add(new int[] { x, z });
            }
        }
        melder.sendMessage("§7Räume den alten Platz ab …");
        schritt(welt, saeulen, my, melder, new int[] { 0 });
        return true;
    }

    private void schritt(World welt, List<int[]> saeulen, int my,
                         CommandSender melder, int[] gezaehlt) {
        final int proTick = Math.max(50, plugin.getConfig().getInt("abraeumen-saeulen-pro-tick", 200));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            int n = 0;
            while (!saeulen.isEmpty() && n < proTick) {
                int[] s = saeulen.remove(saeulen.size() - 1);
                for (int y = my - 6; y <= my + 24; y++) {
                    Block b = welt.getBlockAt(s[0], y, s[1]);
                    if (!b.getType().isAir()) {
                        // false = ohne Physik, sonst dauert es ewig
                        b.setType(Material.AIR, false);
                        gezaehlt[0]++;
                    }
                }
                n++;
            }
            if (!saeulen.isEmpty()) {
                schritt(welt, saeulen, my, melder, gezaehlt);
            } else {
                laeuft = false;
                melder.sendMessage("§aAlter Platz abgeraeumt: §f"
                                 + gezaehlt[0] + "§a Blöcke.");
            }
        }, 1L);
    }
}
