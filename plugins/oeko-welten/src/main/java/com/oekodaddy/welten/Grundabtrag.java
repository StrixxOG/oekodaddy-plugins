package com.oekodaddy.welten;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.ArrayList;
import java.util.List;

public final class Grundabtrag {
    private final JavaPlugin plugin;

    /** Laeuft gerade ein Abtrag? Zwei gleichzeitig waeren zu viel. */
    private boolean laeuft = false;

    public Grundabtrag(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean laeuft() { return laeuft; }

    /**
     * Traegt den Bedrock im Umkreis ab. Gearbeitet wird chunkweise und
     * verteilt: je Tick nur ein paar Chunks, sonst steht der Server.
     *
     * melder bekommt Zwischenstand und Ergebnis.
     */
    public boolean starten(World welt, int mitteX, int mitteZ, int radius,
                           CommandSender melder) {
        if (laeuft) {
            melder.sendMessage("§cEs läuft schon ein Abtrag.");
            return false;
        }
        if (welt == null) return false;
        final int cx0 = (mitteX - radius) >> 4, cx1 = (mitteX + radius) >> 4;
        final int cz0 = (mitteZ - radius) >> 4, cz1 = (mitteZ + radius) >> 4;
        final List<int[]> offen = new ArrayList<>();
        for (int cx = cx0; cx <= cx1; cx++) {
            for (int cz = cz0; cz <= cz1; cz++) {
                // NUR schon erzeugte Chunks. Sonst erzeugt der Abtrag
                // selbst neue und die Welt waechst ins Unermessliche.
                if (welt.isChunkGenerated(cx, cz)) {
                    offen.add(new int[] { cx, cz });
                }
            }
        }
        if (offen.isEmpty()) {
            melder.sendMessage("§7Hier ist noch nichts erzeugt - nichts abzutragen.");
            return false;
        }
        laeuft = true;
        melder.sendMessage("§7Trage Bedrock in §f" + offen.size()
                         + "§7 Chunks ab …");
        arbeiten(welt, offen, melder, new int[] { 0 });
        return true;
    }

    private void arbeiten(World welt, List<int[]> offen, CommandSender melder,
                          int[] gezaehlt) {
        final int proTick = Math.max(1, plugin.getConfig().getInt("abtrag-chunks-pro-tick", 4));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            int n = 0;
            while (!offen.isEmpty() && n < proTick) {
                int[] c = offen.remove(offen.size() - 1);
                gezaehlt[0] += einenChunk(welt, c[0], c[1]);
                n++;
            }
            if (!offen.isEmpty()) {
                arbeiten(welt, offen, melder, gezaehlt);
            } else {
                laeuft = false;
                melder.sendMessage("§aFertig: §f" + gezaehlt[0]
                                 + "§a Bedrockblöcke abgetragen.");
            }
        }, 1L);
    }

    /**
     * Raeumt die untersten Ebenen eines Chunks. Bedrock liegt beim
     * Vanilla-Generator nicht nur ganz unten, sondern in einer
     * unregelmaessigen Schicht - deshalb mehrere Ebenen pruefen.
     */
    private int einenChunk(World welt, int cx, int cz) {
        int weg = 0;
        int unten = welt.getMinHeight();
        int bis = unten + Math.max(1, plugin.getConfig().getInt("abtrag-ebenen", 5));
        Chunk ch = welt.getChunkAt(cx, cz);
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = unten; y < bis; y++) {
                    Block b = ch.getBlock(x, y, z);
                    if (b.getType() == Material.BEDROCK) {
                        // false = ohne Physik, sonst dauert es ewig
                        b.setType(Material.AIR, false);
                        weg++;
                    }
                }
            }
        }
        return weg;
    }
}
