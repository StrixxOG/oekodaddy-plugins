package com.oekodaddy.spawnhub;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;

public final class SpawnBau {
    private final JavaPlugin plugin;

    public SpawnBau(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public int mitteX() { return plugin.getConfig().getInt("spawn.x", 0); }
    public int mitteY() { return plugin.getConfig().getInt("spawn.y", 100); }
    public int mitteZ() { return plugin.getConfig().getInt("spawn.z", 0); }
    public int radius() { return Math.max(12, plugin.getConfig().getInt("spawn.radius", 20)); }

    /** Wie weit die Torbogen von der Mitte weg stehen - deutlich INNERHALB. */
    private int torAbstand() { return radius() - 6; }

    public Location ankunft(World welt) {
        return new Location(welt, mitteX() + 0.5, mitteY() + 1, mitteZ() + 0.5, 0f, 0f);
    }

    public Location torLinks(World welt) {
        return new Location(welt, mitteX() - torAbstand() + 0.5, mitteY() + 1,
                            mitteZ() + 0.5);
    }

    public Location torRechts(World welt) {
        return new Location(welt, mitteX() + torAbstand() + 0.5, mitteY() + 1,
                            mitteZ() + 0.5);
    }

    /**
     * Baut den Spawn neu auf. Gibt die Zahl gesetzter Bloecke zurueck.
     * Alles ohne Physik - bei einigen tausend Bloecken dauert es sonst
     * ein Vielfaches, und Glas und Stufen fallen beim Setzen ab.
     */
    public int bauen(World welt) {
        int gesetzt = 0;
        int mx = mitteX(), my = mitteY(), mz = mitteZ(), r = radius();

        // 1) Grosszuegig freiraumen, damit alte Landschaftsreste verschwinden.
        for (int x = mx - r - 14; x <= mx + r + 14; x++) {
            for (int z = mz - r - 14; z <= mz + r + 14; z++) {
                for (int y = my - 12; y <= my + 30; y++) {
                    setze(welt, x, y, z, Material.AIR);
                }
            }
        }

        // 2) Die Platte auf Hoehe mitteY(), gemustert mit regelmassigen Lichtquellen.
        for (int x = mx - r - 1; x <= mx + r + 1; x++) {
            for (int z = mz - r - 1; z <= mz + r + 1; z++) {
                double d = Math.sqrt((x - mx) * (x - mx) + (z - mz) * (z - mz));
                if (d > r) continue;
                Material boden;
                // Alle 7 Bloecke in beiden Richtungen geben Licht von unten.
                if ((x - mx) % 7 == 0 && (z - mz) % 7 == 0) {
                    boden = Material.SEA_LANTERN;
                } else if (istWeg(x - mx, z - mz)) {
                    boden = Material.SMOOTH_QUARTZ;
                } else if (((x + z) % 2 + 2) % 2 == 0) {
                    boden = Material.SMOOTH_STONE;
                } else {
                    boden = Material.POLISHED_DIORITE;
                }
                setze(welt, x, my, z, boden);
                gesetzt++;
                // Vier Lagen darunter als stabiler Unterbau.
                for (int t = 1; t <= 4; t++) {
                    setze(welt, x, my - t, z, Material.STONE_BRICKS);
                }
            }
        }

        // 3) Die Unterseite laeuft spitz zu, um den schwebenden Insel-Effekt zu erzeugen.
        for (int t = 5; t <= r; t++) {
            double rad = r - (t - 4) * 1.5;
            if (rad < 1) break;
            int ri = (int) Math.floor(rad);
            Material schicht = ((t - 5) % 3 == 0) ? Material.POLISHED_ANDESITE : Material.STONE_BRICKS;
            for (int x = mx - ri; x <= mx + ri; x++) {
                for (int z = mz - ri; z <= mz + ri; z++) {
                    double d = Math.sqrt((x - mx) * (x - mx) + (z - mz) * (z - mz));
                    if (d <= ri) {
                        setze(welt, x, my - t, z, schicht);
                        gesetzt++;
                    }
                }
            }
        }

        // 4) Gelaender ringsum ohne Luecken, damit niemand herunterspringen kann.
        for (int x = mx - r - 1; x <= mx + r + 1; x++) {
            for (int z = mz - r - 1; z <= mz + r + 1; z++) {
                double d = Math.sqrt((x - mx) * (x - mx) + (z - mz) * (z - mz));
                if (d > r - 1.2 && d <= r) {
                    setze(welt, x, my + 1, z, Material.POLISHED_BLACKSTONE_WALL);
                    gesetzt++;
                    // Alle 6 Bloecke eine SEA_LANTERN als Pfosten fuer bessere Ausleuchtung.
                    if ((x + z) % 6 == 0) {
                        setze(welt, x, my + 2, z, Material.SEA_LANTERN);
                        gesetzt++;
                    }
                }
            }
        }

        // 5) Brunnen, Torbogen und Laternen wie gewohnt.
        // Die Rotunde ersetzt den alten Brunnen: beides in der Mitte
        // wuerde uebereinander stehen.
        gesetzt += new SpawnDeko(plugin).bauen(welt, mx, my, mz, r, torAbstand());
        gesetzt += torbogen(welt, mx - torAbstand(), my, mz);
        gesetzt += torbogen(welt, mx + torAbstand(), my, mz);
        gesetzt += laternen(welt, mx, my, mz, r);
        return gesetzt;
    }

    /**
     * Drei breit, vier hoch, aus dunklem Glas im schwarzen Rahmen. Steht
     * quer zur Laufrichtung, man geht in x-Richtung hindurch.
     */
    private boolean istWeg(int dx, int dz) {
        return Math.abs(dz) <= 1 && Math.abs(dx) > 3 && Math.abs(dx) <= radius() - 2;
    }

    private int brunnen(World welt, int mx, int my, int mz) {
        int n = 0;
        for (int x = mx - 3; x <= mx + 3; x++) {
            for (int z = mz - 3; z <= mz + 3; z++) {
                int d = Math.max(Math.abs(x - mx), Math.abs(z - mz));
                if (d == 3) {
                    setze(welt, x, my, z, Material.STONE_BRICKS);
                    setze(welt, x, my + 1, z, Material.STONE_BRICK_SLAB);
                } else if (d == 0) {
                    setze(welt, x, my, z, Material.CHISELED_STONE_BRICKS);
                    setze(welt, x, my + 1, z, Material.SEA_LANTERN);
                    setze(welt, x, my + 2, z, Material.STONE_BRICK_WALL);
                } else {
                    setze(welt, x, my, z, Material.WATER);
                }
                n++;
            }
        }
        return n;
    }

    private int torbogen(World welt, int tx, int my, int mz) {
        int n = 0;
        for (int h = 0; h <= 5; h++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean rahmen = h == 0 || h == 5 || Math.abs(dz) == 2;
                boolean innen = h >= 1 && h <= 4 && Math.abs(dz) <= 1;
                Material m = null;
                if (rahmen && h > 0) {
                    m = Material.POLISHED_BLACKSTONE_BRICKS;
                } else if (innen) {
                    m = Material.TINTED_GLASS;
                }
                if (m != null) {
                    setze(welt, tx, my + h, mz + dz, m);
                    n++;
                }
            }
        }
        return n;
    }

    private int laternen(World welt, int mx, int my, int mz, int r) {
        int n = 0;
        for (int i = 0; i < 8; i++) {
            double w = Math.PI * 2 * i / 8.0;
            int x = mx + (int) Math.round(Math.cos(w) * (r - 4));
            int z = mz + (int) Math.round(Math.sin(w) * (r - 4));
            if (istWeg(x - mx, z - mz)) continue;
            for (int h = 1; h <= 3; h++) {
                setze(welt, x, my + h, z, Material.POLISHED_BLACKSTONE_WALL);
                n++;
            }
            setze(welt, x, my + 4, z, Material.SEA_LANTERN);
            n++;
        }
        return n;
    }

    private void setze(World welt, int x, int y, int z, Material m) {
        welt.getBlockAt(x, y, z).setType(m, false);
    }
}
