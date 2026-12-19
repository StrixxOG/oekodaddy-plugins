package com.oekodaddy.spawnhub;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;

public final class WinterBau {
    private final JavaPlugin plugin;

    public WinterBau(JavaPlugin plugin) { this.plugin = plugin; }

    public int bauen(World welt, int mx, int my, int mz, int r, int tor) {
        int count = freiraeumen(welt, mx, my, mz, r);
        count += platte(welt, mx, my, mz, r);
        count += unterseite(welt, mx, my, mz, r);
        count += gelaender(welt, mx, my, mz, r);
        count += pavillon(welt, mx - tor, my, mz, "west");
        count += pavillon(welt, mx + tor, my, mz, "ost");
        count += pavillon(welt, mx, my, mz + tor, "sued");
        return count;
    }

    private int freiraeumen(World welt, int mx, int my, int mz, int r) {
        for (int x = mx - r - 14; x <= mx + r + 14; x++) {
            for (int z = mz - r - 14; z <= mz + r + 14; z++) {
                for (int y = my - 12; y <= my + 30; y++) {
                    setze(welt, x, y, z, Material.AIR);
                }
            }
        }
        return 0;
    }

    private int platte(World welt, int mx, int my, int mz, int r) {
        int count = 0;
        for (int x = mx - r; x <= mx + r; x++) {
            for (int z = mz - r; z <= mz + r; z++) {
                double d = Math.hypot(x - mx, z - mz);
                if (d > r) continue;
                Material m = Material.SNOW_BLOCK;
                if (d > r - 1.2) m = Material.PACKED_ICE;
                else if (istWeg(x - mx, z - mz, r)) m = Material.POLISHED_DIORITE;
                else if (d <= 6) m = Material.SMOOTH_QUARTZ;
                if (Math.floorMod(x - mx, 7) == 0 && Math.floorMod(z - mz, 7) == 0) m = Material.SEA_LANTERN;
                setze(welt, x, my, z, m);
                count++;
                for (int y = my - 1; y >= my - 4; y--) {
                    setze(welt, x, y, z, Material.PACKED_ICE);
                    count++;
                }
            }
        }
        return count;
    }

    private int unterseite(World welt, int mx, int my, int mz, int r) {
        int count = 0;
        for (int t = 5; t <= r; t++) {
            double rad = r - (t - 4) * 1.5;
            if (rad < 1) break;
            Material m = (t % 3 == 0) ? Material.PACKED_ICE : Material.BLUE_ICE;
            int radInt = (int) Math.ceil(rad);
            for (int x = mx - radInt; x <= mx + radInt; x++) {
                for (int z = mz - radInt; z <= mz + radInt; z++) {
                    if (Math.hypot(x - mx, z - mz) <= rad) {
                        setze(welt, x, my - t, z, m);
                        count++;
                    }
                }
            }
        }
        return count;
    }

    private int gelaender(World welt, int mx, int my, int mz, int r) {
        int count = 0;
        for (int x = mx - r; x <= mx + r; x++) {
            for (int z = mz - r; z <= mz + r; z++) {
                double d = Math.hypot(x - mx, z - mz);
                if (d > r - 1.2 && d <= r) {
                    setze(welt, x, my + 1, z, Material.SNOW_BLOCK);
                    count++;
                    if (Math.floorMod(x + z, 6) == 0) {
                        setze(welt, x, my + 2, z, Material.SEA_LANTERN);
                        count++;
                    }
                }
            }
        }
        return count;
    }

    private boolean istWeg(int dx, int dz, int r) {
        return (Math.abs(dz) <= 1 && Math.abs(dx) > 3 && Math.abs(dx) <= r - 2)
            || (Math.abs(dx) <= 1 && dz > 3 && dz <= r - 2);
    }

    private int pavillon(World welt, int px, int my, int pz, String richtung) {
        int count = 0;
        boolean alongX = richtung.equals("sued");
        // Torbogen: 5 hoch, 3 breit quer zur Laufrichtung
        for (int y = my + 1; y <= my + 5; y++) {
            for (int off = -1; off <= 1; off++) {
                int cx = alongX ? px + off : px;
                int cz = alongX ? pz : pz + off;
                Material m = (y == my + 5 || off == -1 || off == 1) ? Material.DARK_OAK_LOG : Material.TINTED_GLASS;
                setze(welt, cx, y, cz, m);
                count++;
            }
        }
        // Traeger: von my+1 bis my+6, drei Bloecke neben der Mitte
        for (int y = my + 1; y <= my + 6; y++) {
            for (int off = -3; off <= 3; off++) {
                if (Math.abs(off) != 3) continue;
                int cx = alongX ? px + off : px;
                int cz = alongX ? pz : pz + off;
                setze(welt, cx, y, cz, Material.DARK_OAK_LOG);
                count++;
            }
        }
        // Dach: my+7 (3 breit), my+8 (kleiner), my+9 (Spitze)
        for (int off = -1; off <= 1; off++) {
            int cx = alongX ? px + off : px;
            int cz = alongX ? pz : pz + off;
            setze(welt, cx, my + 7, cz, Material.SNOW_BLOCK); count++;
        }
        setze(welt, px, my + 8, pz, Material.SNOW_BLOCK); count++;
        setze(welt, px, my + 9, pz, Material.SNOW_BLOCK); count++;
        // Laternen an Traegern auf my+6
        for (int off = -3; off <= 3; off++) {
            if (Math.abs(off) != 3) continue;
            int cx = alongX ? px + off : px;
            int cz = alongX ? pz : pz + off;
            setze(welt, cx, my + 6, cz, Material.LANTERN); count++;
        }
        // Teppich unter dem Bogen
        Material carpet = richtung.equals("west") ? Material.GREEN_CARPET
            : richtung.equals("ost") ? Material.LIGHT_GRAY_CARPET : Material.YELLOW_CARPET;
        for (int off = -1; off <= 1; off++) {
            int cx = alongX ? px : px + off;
            int cz = alongX ? pz + off : pz;
            setze(welt, cx, my, cz, carpet); count++;
        }
        return count;
    }

    private void setze(World welt, int x, int y, int z, Material m) {
        welt.getBlockAt(x, y, z).setType(m, false);
    }
}
