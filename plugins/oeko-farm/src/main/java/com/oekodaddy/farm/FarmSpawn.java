package com.oekodaddy.farm;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Wall;
import org.bukkit.plugin.java.JavaPlugin;

public final class FarmSpawn {

    private final JavaPlugin plugin;

    public FarmSpawn(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public int radius() {
        return Math.max(12, plugin.getConfig().getInt("spawn.radius", 24));
    }

    /** Wie weit die Torbogen von der Mitte weg stehen - deutlich INNERHALB. */
    private int torAbstand() { return radius() - 6; }

    public int mitteX(World welt) {
        return plugin.getConfig().getInt("spawn." + welt.getName() + ".x", 0);
    }

    public int mitteY(World welt) {
        int vorgabe = welt.getEnvironment() == World.Environment.NETHER ? 64 : 80;
        return plugin.getConfig().getInt("spawn." + welt.getName() + ".y", vorgabe);
    }

    public int mitteZ(World welt) {
        return plugin.getConfig().getInt("spawn." + welt.getName() + ".z", 0);
    }

    public Location ankunft(World welt) {
        return new Location(welt, mitteX(welt) + 0.5, mitteY(welt) + 1,
                            mitteZ(welt) + 0.5, 0f, 0f);
    }

    public Location torLinks(World welt) {
        return new Location(welt, mitteX(welt) - torAbstand() + 0.5,
                            mitteY(welt) + 1, mitteZ(welt) + 0.5);
    }

    public Location torRechts(World welt) {
        return new Location(welt, mitteX(welt) + torAbstand() + 0.5,
                            mitteY(welt) + 1, mitteZ(welt) + 0.5);
    }

    /**
     * Baut den Platz. mitTore entscheidet, ob die beiden Durchgaenge
     * entstehen - im Nether und im End stehen keine.
     */
    public int bauen(World welt, boolean mitTore) {
        int gesetzt = 0;
        int mx = mitteX(welt), my = mitteY(welt), mz = mitteZ(welt), r = radius();

        // 1) GROSSZUEGIG FREIRAEUMEN - auch zur Seite und nach unten,
        //    sonst ragen Berge und Lava in den Platz hinein.
        for (int x = mx - r - 8; x <= mx + r + 8; x++) {
            for (int z = mz - r - 8; z <= mz + r + 8; z++) {
                for (int y = my - 6; y <= my + 24; y++) {
                    setze(welt, x, y, z, Material.AIR);
                }
            }
        }

        // 2) Die Platte
        for (int x = mx - r - 1; x <= mx + r + 1; x++) {
            for (int z = mz - r - 1; z <= mz + r + 1; z++) {
                double d = Math.sqrt((x - mx) * (x - mx) + (z - mz) * (z - mz));
                if (d > r) continue;
                Material boden;
                if (d > r - 1.2) {
                    boden = Material.POLISHED_ANDESITE;
                } else if (istWeg(x - mx, z - mz)) {
                    boden = Material.SMOOTH_QUARTZ;
                } else if (((x + z) % 2 + 2) % 2 == 0) {
                    boden = Material.SMOOTH_STONE;
                } else {
                    boden = Material.POLISHED_DIORITE;
                }
                setze(welt, x, my, z, boden);
                gesetzt++;
                for (int t = 1; t <= 4; t++) {
                    setze(welt, x, my - t, z, Material.STONE_BRICKS);
                }
            }
        }

        // Die Ankunft freiraeumen - sonst steckt man beim Teleport im
        // Block. Drei Bloecke hoch reichen fuer jede Haltung.
        for (int y = my + 1; y <= my + 3; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    setze(welt, mx + dx, y, mz + dz, Material.AIR);
                }
            }
        }

        // 3) Gelaender, damit niemand herunterfaellt - Wege bleiben offen
        for (int x = mx - r - 1; x <= mx + r + 1; x++) {
            for (int z = mz - r - 1; z <= mz + r + 1; z++) {
                double d = Math.sqrt((x - mx) * (x - mx) + (z - mz) * (z - mz));
                if (d <= r - 1.2 || d > r) continue;
                if (istWeg(x - mx, z - mz)) continue;
                setze(welt, x, my + 1, z, Material.POLISHED_BLACKSTONE_WALL);
                gesetzt++;
            }
        }

        gesetzt += brunnen(welt, mx, my, mz - 6);
        if (mitTore) {
            gesetzt += torbogen(welt, mx - torAbstand(), my, mz);
            gesetzt += torbogen(welt, mx + torAbstand(), my, mz);
        }
        gesetzt += laternen(welt, mx, my, mz, r);
        verbinden(welt, mx, my, mz, r);
        return gesetzt;
    }

    /** Drei Bloecke breiter Weg nach links und rechts, zu den Torbogen. */
    private boolean istWeg(int dx, int dz) {
        return Math.abs(dz) <= 1 && Math.abs(dx) > 3;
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
                    // Im Nether verdampft Wasser - dort bleibt es trocken.
                    setze(welt, x, my, z,
                          welt.getEnvironment() == World.Environment.NETHER
                          ? Material.SMOOTH_STONE : Material.WATER);
                }
                n++;
            }
        }
        return n;
    }

    /** Drei breit, vier hoch, dunkles Glas im schwarzen Rahmen. */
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

    /**
     * Zweiter Durchgang ueber die gesetzten Mauern: setzt die
     * Verbindungen. Muss NACH dem Legen laufen, sonst kennt der eine
     * Block den anderen noch nicht. Ein Pfosten gehoert nur dorthin, wo
     * die Mauer nicht gerade durchlaeuft.
     */
    private void verbinden(World welt, int mx, int my, int mz, int r) {
        BlockFace[] seiten = { BlockFace.NORTH, BlockFace.EAST,
                               BlockFace.SOUTH, BlockFace.WEST };
        for (int x = mx - r - 1; x <= mx + r + 1; x++) {
            for (int z = mz - r - 1; z <= mz + r + 1; z++) {
                for (int y = my + 1; y <= my + 4; y++) {
                    Block b = welt.getBlockAt(x, y, z);
                    if (!(b.getBlockData() instanceof Wall wa)) continue;
                    boolean[] an = new boolean[4];
                    for (int i = 0; i < 4; i++) {
                        Material m = b.getRelative(seiten[i]).getType();
                        an[i] = m == b.getType() || m.name().endsWith("_WALL")
                                || m.name().endsWith("_FENCE") || m.isOccluding();
                        wa.setHeight(seiten[i], an[i] ? Wall.Height.LOW : Wall.Height.NONE);
                    }
                    boolean gerade = (an[0] && an[2] && !an[1] && !an[3])
                                  || (an[1] && an[3] && !an[0] && !an[2]);
                    wa.setUp(!gerade);
                    b.setBlockData(wa, false);
                }
            }
        }
    }
}
