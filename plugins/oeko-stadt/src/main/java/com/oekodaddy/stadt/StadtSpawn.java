package com.oekodaddy.stadt;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;

/** Platzhalter - wird vom Bauauftrag ersetzt. */
public final class StadtSpawn {

    private final JavaPlugin plugin;

    public StadtSpawn(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    private int feld()    { return plugin.getConfig().getInt("plot-groesse", 32); }
    private int strasse() { return plugin.getConfig().getInt("strassen-breite", 5); }
    private int periode() { return feld() + strasse(); }
    private int hoehe()   { return plugin.getConfig().getInt("boden-hoehe", 63); }

    public int spawnGx() { return plugin.getConfig().getInt("stadt-spawn.gx", -1); }
    public int spawnGz() { return plugin.getConfig().getInt("stadt-spawn.gz", -1); }

    /**
     * Gehoert dieses Rasterfeld dem Platz? Solche Felder darf niemand
     * kaufen - sonst gehoert der Ankunftsplatz irgendwann jemandem.
     */
    public boolean istSpawnPlot(int gx, int gz) {
        return gx == spawnGx() && gz == spawnGz();
    }

    /** Wo man ankommt: Mitte des Platzes. */
    public Location ankunft(World welt) {
        int p = periode();
        int f = feld();
        double x = spawnGx() * p + f / 2.0;
        double z = spawnGz() * p + f / 2.0;
        return new Location(welt, x, hoehe() + 1, z, 0f, 0f);
    }

    /**
     * Legt den Platz an. Gibt die Zahl gesetzter Bloecke zurueck.
     * Alles ohne Physik - bei ueber tausend Bloecken dauert es sonst ein
     * Vielfaches, und Mauern und Laternen fallen beim Setzen ab.
     */
    public int bauen(World welt) {
        int p = periode();
        int f = feld();
        int y = hoehe();
        int x0 = spawnGx() * p;
        int z0 = spawnGz() * p;
        int mx = x0 + f / 2;
        int mz = z0 + f / 2;
        int gesetzt = 0;

        for (int x = x0; x < x0 + f; x++) {
            for (int z = z0; z < z0 + f; z++) {
                // Erst freiraeumen, sonst steht der alte Untergrund im Weg.
                for (int h = 1; h <= 10; h++) {
                    setze(welt, x, y + h, z, Material.AIR);
                }
                int dx = Math.abs(x - mx);
                int dz = Math.abs(z - mz);
                Material boden;
                if (Math.max(dx, dz) <= 3) {
                    boden = Material.POLISHED_ANDESITE;      // Mittelfeld
                } else if (((x + z) % 2 + 2) % 2 == 0) {
                    boden = Material.SMOOTH_STONE;
                } else {
                    boden = Material.POLISHED_DIORITE;
                }
                setze(welt, x, y, z, boden);
                gesetzt++;
            }
        }

        gesetzt += mauer(welt, x0, z0, f, y);
        gesetzt += mitte(welt, mx, mz, y);
        gesetzt += laternen(welt, x0, z0, f, y);
        return gesetzt;
    }

    /**
     * Eine niedrige Mauer rundum, aber in der Mitte jeder Seite eine
     * Luecke von sechs Bloecken. Durch die laeuft man auf die Strasse
     * hinaus - in alle vier Richtungen.
     */
    private int mauer(World welt, int x0, int z0, int f, int y) {
        int n = 0;
        int mitteX = x0 + f / 2;
        int mitteZ = z0 + f / 2;
        for (int x = x0; x < x0 + f; x++) {
            for (int z = z0; z < z0 + f; z++) {
                boolean kante = x == x0 || x == x0 + f - 1
                             || z == z0 || z == z0 + f - 1;
                if (!kante) continue;
                // Luecke in der Mitte jeder Seite
                boolean luecke = (Math.abs(x - mitteX) <= 3 && (z == z0 || z == z0 + f - 1))
                              || (Math.abs(z - mitteZ) <= 3 && (x == x0 || x == x0 + f - 1));
                if (luecke) continue;
                setze(welt, x, y + 1, z, Material.STONE_BRICK_WALL);
                n++;
            }
        }
        return n;
    }

    private int mitte(World welt, int mx, int mz, int y) {
        int n = 0;
        for (int x = mx - 2; x <= mx + 2; x++) {
            for (int z = mz - 2; z <= mz + 2; z++) {
                boolean rand = Math.abs(x - mx) == 2 || Math.abs(z - mz) == 2;
                setze(welt, x, y, z, rand ? Material.STONE_BRICKS : Material.WATER);
                if (rand) {
                    setze(welt, x, y + 1, z, Material.STONE_BRICK_SLAB);
                }
                n++;
            }
        }
        setze(welt, mx, y, mz, Material.CHISELED_STONE_BRICKS);
        setze(welt, mx, y + 1, mz, Material.SEA_LANTERN);
        return n;
    }

    private int laternen(World welt, int x0, int z0, int f, int y) {
        int n = 0;
        int[][] ecken = {
            { x0 + 3, z0 + 3 }, { x0 + f - 4, z0 + 3 },
            { x0 + 3, z0 + f - 4 }, { x0 + f - 4, z0 + f - 4 }
        };
        for (int[] e : ecken) {
            for (int h = 1; h <= 3; h++) {
                setze(welt, e[0], y + h, e[1], Material.POLISHED_BLACKSTONE_WALL);
                n++;
            }
            setze(welt, e[0], y + 4, e[1], Material.SEA_LANTERN);
            n++;
        }
        return n;
    }

    private void setze(World welt, int x, int y, int z, Material m) {
        welt.getBlockAt(x, y, z).setType(m, false);
    }
}
