package com.oekodaddy.stadt;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.MultipleFacing;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.block.data.type.Wall;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Rand {

    private final JavaPlugin plugin;

    public Rand(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    private int feld()    { return plugin.getConfig().getInt("plot-groesse", 32); }
    private int strasse() { return plugin.getConfig().getInt("strassen-breite", 5); }
    private int periode() { return feld() + strasse(); }

    /**
     * Auf welcher Ebene der Rand liegt. Fest aus der Konfiguration, NICHT
     * aus dem hoechsten Block: sonst wandert er mit jedem Loch nach unten
     * und mit jedem Aufbau nach oben.
     */
    private int randHoehe() {
        return plugin.getConfig().getInt("boden-hoehe", 63) + 1;
    }

    /**
     * Nur Zierbloecke. Sonst koennte sich jemand eine Mauer aus Bedrock
     * oder einen Ring aus TNT um sein Grundstueck legen.
     */
    public static boolean erlaubt(Material m) {
        if (m == null || !m.isBlock()) return false;
        String n = m.name();
        return n.endsWith("_SLAB") || n.endsWith("_LEAVES")
            || n.endsWith("_FENCE") || n.endsWith("_WALL")
            || n.endsWith("_CARPET") || n.endsWith("_BUTTON")
            || m == Material.TORCH || m == Material.LANTERN;
    }

    /** x und z in einer Zahl, damit sich die Flaeche in ein Set legen laesst. */
    private static long punkt(int x, int z) {
        return (((long) x) << 32) ^ (z & 0xffffffffL);
    }

    /** Liegt diese Stelle auf einem Grundstueck der Gruppe? */
    private boolean aufGrundstueck(Set<String> gruppe, int x, int z) {
        int p = periode();
        int lx = Math.floorMod(x, p);
        int lz = Math.floorMod(z, p);
        if (lx >= feld() || lz >= feld()) return false;   // das ist Strasse
        String id = Math.floorDiv(x, p) + ":" + Math.floorDiv(z, p);
        return gruppe.contains(id);
    }

    /**
     * Alle Stellen der Gruppe: die Grundstuecke selbst plus die
     * aufgeloesten Wege dazwischen.
     */
    private Set<Long> flaeche(Set<String> gruppe, Verbund verbund) {
        int p = periode();
        int minGx = Integer.MAX_VALUE, maxGx = Integer.MIN_VALUE;
        int minGz = Integer.MAX_VALUE, maxGz = Integer.MIN_VALUE;
        for (String id : gruppe) {
            String[] t = id.split(":");
            int gx = Integer.parseInt(t[0]);
            int gz = Integer.parseInt(t[1]);
            minGx = Math.min(minGx, gx); maxGx = Math.max(maxGx, gx);
            minGz = Math.min(minGz, gz); maxGz = Math.max(maxGz, gz);
        }
        Set<Long> aus = new HashSet<>();
        for (int x = minGx * p; x <= maxGx * p + feld() - 1; x++) {
            for (int z = minGz * p; z <= maxGz * p + feld() - 1; z++) {
                if (aufGrundstueck(gruppe, x, z)
                        || verbund.streifenInGruppe(x, z, gruppe)) {
                    aus.add(punkt(x, z));
                }
            }
        }
        return aus;
    }

    /**
     * Alle Stellen der Flaeche, die mindestens einen Nachbarn ausserhalb
     * haben. Dadurch laeuft der Rand um die GESAMTE Form, egal wie viele
     * Grundstuecke zusammengelegt wurden.
     */
    private List<int[]> ring(Set<String> gruppe, Verbund verbund) {
        Set<Long> drin = flaeche(gruppe, verbund);
        List<int[]> aus = new ArrayList<>();
        int p = periode();
        for (String id : gruppe) {
            String[] t = id.split(":");
            int gx = Integer.parseInt(t[0]);
            int gz = Integer.parseInt(t[1]);
            for (int x = gx * p - strasse(); x < gx * p + p; x++) {
                for (int z = gz * p - strasse(); z < gz * p + p; z++) {
                    if (!drin.contains(punkt(x, z))) continue;
                    if (!drin.contains(punkt(x + 1, z))
                     || !drin.contains(punkt(x - 1, z))
                     || !drin.contains(punkt(x, z + 1))
                     || !drin.contains(punkt(x, z - 1))) {
                        aus.add(new int[] { x, z });
                    }
                }
            }
        }
        return aus;
    }

    /**
     * Legt den Rand um die ganze Gruppe. Ein VORHANDENER Rand wird
     * ersetzt, nicht ueberbaut - sonst wuerde jeder Aufruf den Stapel
     * hoeher machen. Gibt zurueck, wie viele Bloecke gesetzt wurden.
     */
    public int setzen(World welt, Set<String> gruppe, Verbund verbund, Material stoff) {
        int gesetzt = 0;
        for (int[] s : innenGrenzen(gruppe, verbund)) {
            int y = randHoehe();
            Block b = welt.getBlockAt(s[0], y, s[1]);
            if (erlaubt(b.getType())) {
                b.setType(Material.AIR, false);
            }
        }
        for (int[] s : ring(gruppe, verbund)) {
            int y = randHoehe();
            Block ziel = welt.getBlockAt(s[0], y, s[1]);
            Material da = ziel.getType();
            // Nur auf Luft oder auf vorhandenen Rand setzen - fremde Bauten
            // auf der Grenze bleiben stehen.
            if (!da.isAir() && !erlaubt(da)) continue;

            BlockData daten = stoff.createBlockData();
            // Laub ohne diesen Schalter verschwindet nach kurzer Zeit von
            // selbst, weil kein Stamm in der Naehe steht.
            if (daten instanceof Leaves laub) {
                laub.setPersistent(true);
                daten = laub;
            }
            ziel.setBlockData(daten, false);       // false = keine Physik
            gesetzt++;
        }
        String name = stoff.name();
        if (name.endsWith("_FENCE") || name.endsWith("_WALL")) {
            verbinden(welt, ring(gruppe, verbund));
        }
        return gesetzt;
    }

    /**
     * Entfernt nur, was als Rand erlaubt waere - fremde Bauten auf der
     * Grenze bleiben stehen.
     */
    public int entfernen(World welt, Set<String> gruppe, Verbund verbund) {
        int weg = 0;
        for (int[] s : innenGrenzen(gruppe, verbund)) {
            int y = randHoehe();
            Block b = welt.getBlockAt(s[0], y, s[1]);
            if (erlaubt(b.getType())) {
                b.setType(Material.AIR, false);
                weg++;
            }
        }
        for (int[] s : ring(gruppe, verbund)) {
            int y = randHoehe();
            Block b = welt.getBlockAt(s[0], y, s[1]);
            if (!erlaubt(b.getType())) continue;
            b.setType(Material.AIR, false);
            weg++;
        }
        return weg;
    }

    /**
     * Schaut sich den vorhandenen Rand der Gruppe an und gibt das haeufigste
     * Material zurueck, oder null, wenn gar keiner liegt. Damit laesst sich
     * nach dem Zusammenlegen derselbe Rand wieder ziehen, ohne dass jemand
     * ihn neu auswaehlen muss.
     */
    public Material erkennen(World welt, Set<String> gruppe, Verbund verbund) {
        Map<Material, Integer> zaehler = new HashMap<>();
        for (int[] s : ring(gruppe, verbund)) {
            Material m = welt.getBlockAt(s[0], randHoehe(), s[1]).getType();
            if (!erlaubt(m)) continue;
            zaehler.merge(m, 1, Integer::sum);
        }
        Material beste = null;
        int hoechste = 0;
        for (Map.Entry<Material, Integer> e : zaehler.entrySet()) {
            if (e.getValue() > hoechste) {
                hoechste = e.getValue();
                beste = e.getKey();
            }
        }
        return beste;
    }

    /**
     * Stellen INNERHALB der Flaeche, die auf einer ehemaligen
     * Grundstuecksgrenze liegen, aber nicht mehr zum aeusseren Ring
     * gehoeren. Genau dort steht nach dem Zusammenlegen der alte Rand.
     *
     * Bewusst NICHT die ganze Innenflaeche: sonst wuerde eine Zierreihe aus
     * Stufen mitten auf dem Grundstueck mit abgeraeumt.
     */
    private List<int[]> innenGrenzen(Set<String> gruppe, Verbund verbund) {
        Set<Long> drin = flaeche(gruppe, verbund);
        Set<Long> aussen = new HashSet<>();
        for (int[] s : ring(gruppe, verbund)) {
            aussen.add(punkt(s[0], s[1]));
        }
        int p = periode();
        int f = feld();
        List<int[]> aus = new ArrayList<>();
        for (long l : drin) {
            int x = (int) (l >> 32);
            int z = (int) l;
            if (aussen.contains(l)) continue;          // das ist der neue Rand
            int lx = Math.floorMod(x, p);
            int lz = Math.floorMod(z, p);
            boolean aufGrenze = lx == 0 || lx == f - 1 || lz == 0 || lz == f - 1
                             || lx >= f || lz >= f;    // der aufgeloeste Weg
            if (aufGrenze) {
                aus.add(new int[] { x, z });
            }
        }
        return aus;
    }

    /**
     * Verbindet sich ein Zaun oder eine Mauer mit diesem Nachbarn?
     * Gleiches Material immer, ausserdem jeder volle, feste Block - so
     * schliesst der Rand auch an eine Hauswand an.
     */
    private boolean verbindetSich(Block nachbar, Material eigenes) {
        Material m = nachbar.getType();
        if (m.isAir()) return false;
        if (m == eigenes) return true;
        String n = m.name();
        if (n.endsWith("_FENCE") || n.endsWith("_WALL")) return true;
        return m.isOccluding();
    }

    /**
     * Zweiter Durchgang ueber dieselben Stellen: setzt die Verbindungen.
     * Muss NACH dem Legen laufen, sonst kennt der eine Block den anderen
     * noch nicht.
     */
    private void verbinden(World welt, List<int[]> zellen) {
        BlockFace[] seiten = { BlockFace.NORTH, BlockFace.EAST,
                               BlockFace.SOUTH, BlockFace.WEST };
        for (int[] s : zellen) {
            int y = randHoehe();
            Block b = welt.getBlockAt(s[0], y, s[1]);
            BlockData d = b.getBlockData();

            if (d instanceof MultipleFacing mf) {
                for (BlockFace f : seiten) {
                    // Nicht jede Seite ist bei jedem Block erlaubt -
                    // setFace wuerde sonst eine Ausnahme werfen.
                    if (!mf.getAllowedFaces().contains(f)) continue;
                    mf.setFace(f, verbindetSich(b.getRelative(f), b.getType()));
                }
                b.setBlockData(mf, false);
            } else if (d instanceof Wall wa) {
                boolean n = verbindetSich(b.getRelative(BlockFace.NORTH), b.getType());
                boolean o = verbindetSich(b.getRelative(BlockFace.EAST), b.getType());
                boolean s2 = verbindetSich(b.getRelative(BlockFace.SOUTH), b.getType());
                boolean w2 = verbindetSich(b.getRelative(BlockFace.WEST), b.getType());
                wa.setHeight(BlockFace.NORTH, n ? Wall.Height.LOW : Wall.Height.NONE);
                wa.setHeight(BlockFace.EAST, o ? Wall.Height.LOW : Wall.Height.NONE);
                wa.setHeight(BlockFace.SOUTH, s2 ? Wall.Height.LOW : Wall.Height.NONE);
                wa.setHeight(BlockFace.WEST, w2 ? Wall.Height.LOW : Wall.Height.NONE);
                // Pfosten nur, wo die Mauer NICHT gerade durchlaeuft, also
                // an Ecken, Enden und Kreuzungen. Sonst steht auf jedem
                // Block ein Stumpf und es sieht zerstueckelt aus.
                boolean gerade = (n && s2 && !o && !w2) || (o && w2 && !n && !s2);
                wa.setUp(!gerade);
                b.setBlockData(wa, false);
            }
        }
    }
}
