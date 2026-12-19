package com.oekodaddy.spawnhub;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;

public final class SpawnDeko {
    private final JavaPlugin plugin;

    public SpawnDeko(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public int bauen(World welt, int mx, int my, int mz, int r, int tor) {
        int count = 0;
        count += gruenring(welt, mx, my, mz, r);
        count += rotunde(welt, mx, my, mz);
        count += pavillon(welt, mx - tor, my, mz);
        count += pavillon(welt, mx + tor, my, mz);
        return count;
    }

    private int gruenring(World welt, int mx, int my, int mz, int r) {
        int count = 0;
        for (int x = mx - r; x <= mx + r; x++) {
            for (int z = mz - r; z <= mz + r; z++) {
                double d = Math.sqrt((x - mx) * (x - mx) + (z - mz) * (z - mz));
                if (d > r - 3.2 && d <= r - 1.3) {
                    // Verhindert Gestruepp in den Hauptwegen
                    if (Math.abs(z - mz) <= 1 || Math.abs(x - mx) <= 1) continue;
                    setze(welt, x, my, z, Material.GRASS_BLOCK);
                    count++;
                    int w = Math.floorMod(x * 31 + z * 17, 10);
                    Material top = null;
                    if (w < 4) top = Material.SHORT_GRASS;
                    else if (w == 4) top = Material.OXEYE_DAISY;
                    else if (w == 5) top = Material.CORNFLOWER;
                    else if (w == 6) top = Material.AZURE_BLUET;
                    else if (w == 7) top = Material.SWEET_BERRY_BUSH;
                    if (top != null) {
                        setze(welt, x, my + 1, z, top);
                        count++;
                    }
                }
            }
        }
        return count;
    }

    private int rotunde(World welt, int mx, int my, int mz) {
        int count = 0;
        for (int x = mx - 5; x <= mx + 5; x++) {
            for (int z = mz - 5; z <= mz + 5; z++) {
                double d = Math.sqrt((x - mx) * (x - mx) + (z - mz) * (z - mz));
                if (d <= 5) {
                    // Aussenrand kontrastieren, Mitte glatt halten
                    Material m = d > 4.2 ? Material.CHISELED_QUARTZ_BLOCK : Material.SMOOTH_QUARTZ;
                    setze(welt, x, my, z, m);
                    count++;
                }
            }
        }
        // Leuchtet buendig im Boden, ohne Spieler zu blockieren
        setze(welt, mx, my, mz, Material.SEA_LANTERN);
        count++;
        int[] px = {mx - 4, mx - 4, mx + 4, mx + 4};
        int[] pz = {mz - 4, mz + 4, mz - 4, mz + 4};
        for (int i = 0; i < 4; i++) {
            for (int y = my + 1; y <= my + 6; y++) {
                setze(welt, px[i], y, pz[i], Material.QUARTZ_PILLAR);
                count++;
            }
        }
        for (int x = mx - 5; x <= mx + 5; x++) {
            for (int z = mz - 5; z <= mz + 5; z++) {
                double d = Math.sqrt((x - mx) * (x - mx) + (z - mz) * (z - mz));
                if (d > 3.2 && d <= 4.8) {
                    setze(welt, x, my + 7, z, Material.SMOOTH_QUARTZ_SLAB);
                    count++;
                }
            }
        }
        for (int i = 0; i < 4; i++) {
            setze(welt, px[i], my + 7, pz[i], Material.SEA_LANTERN);
            count++;
        }
        return count;
    }

    private int pavillon(World welt, int px, int my, int pz) {
        int count = 0;
        for (int y = my + 1; y <= my + 6; y++) {
            setze(welt, px, y, pz - 3, Material.DEEPSLATE_TILES);
            setze(welt, px, y, pz + 3, Material.DEEPSLATE_TILES);
            count += 2;
        }
        for (int x = px - 2; x <= px + 2; x++) {
            for (int z = pz - 3; z <= pz + 3; z++) {
                boolean edge = x == px - 2 || x == px + 2 || z == pz - 3 || z == pz + 3;
                // Treppen am Rand, Platte innen fuer sauberen Uebergang
                setze(welt, x, my + 7, z, edge ? Material.OXIDIZED_CUT_COPPER_STAIRS : Material.OXIDIZED_CUT_COPPER);
                count++;
            }
        }
        for (int x = px - 1; x <= px + 1; x++) {
            for (int z = pz - 2; z <= pz + 2; z++) {
                setze(welt, x, my + 8, z, Material.OXIDIZED_CUT_COPPER);
                count++;
            }
        }
        for (int z = pz - 1; z <= pz + 1; z++) {
            setze(welt, px, my + 9, z, Material.CUT_COPPER);
            count++;
        }
        // Licht an den Traegern, damit der Bereich nicht dunkel bleibt
        setze(welt, px, my + 6, pz - 3, Material.SEA_LANTERN);
        setze(welt, px, my + 6, pz + 3, Material.SEA_LANTERN);
        count += 2;
        return count;
    }

    private void setze(World welt, int x, int y, int z, Material m) {
        // Physik deaktivieren, damit Treppen und Blumen beim Bauen nicht abfallen
        welt.getBlockAt(x, y, z).setType(m, false);
    }
}
