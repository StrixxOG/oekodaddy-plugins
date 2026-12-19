package com.oekodaddy.stadt;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.File;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Platzhalter - wird vom Bauauftrag ersetzt. */
public final class Verbund {

    private final JavaPlugin plugin;
    // Schluessel ist immer das kleinere Grundstueck zuerst, damit
    // "0:0|1:0" und "1:0|0:0" nicht zwei verschiedene Eintraege ergeben.
    private final Set<String> paare = ConcurrentHashMap.newKeySet();

    public Verbund(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    private int feld()    { return plugin.getConfig().getInt("plot-groesse", 32); }
    private int strasse() { return plugin.getConfig().getInt("strassen-breite", 5); }
    private int periode() { return feld() + strasse(); }

    /** Immer in derselben Reihenfolge, sonst entstehen Doppeleintraege. */
    private static String schluessel(int ax, int az, int bx, int bz) {
        String a = ax + ":" + az;
        String b = bx + ":" + bz;
        return a.compareTo(b) <= 0 ? a + "|" + b : b + "|" + a;
    }

    /**
     * true, wenn die beiden Grundstuecke direkt nebeneinander liegen -
     * also genau eine Rasterstelle auseinander, und zwar nur in einer
     * Richtung. Diagonale zaehlt nicht, dort gibt es keine gemeinsame
     * Strasse.
     */
    public boolean benachbart(OekoStadt.Plot a, OekoStadt.Plot b) {
        int dx = Math.abs(a.gx() - b.gx());
        int dz = Math.abs(a.gz() - b.gz());
        return (dx == 1 && dz == 0) || (dx == 0 && dz == 1);
    }

    public boolean verbunden(OekoStadt.Plot a, OekoStadt.Plot b) {
        return paare.contains(schluessel(a.gx(), a.gz(), b.gx(), b.gz()));
    }

    public void verbinden(OekoStadt.Plot a, OekoStadt.Plot b) {
        paare.add(schluessel(a.gx(), a.gz(), b.gx(), b.gz()));
        speichern();
    }

    public void trennen(OekoStadt.Plot a, OekoStadt.Plot b) {
        paare.remove(schluessel(a.gx(), a.gz(), b.gx(), b.gz()));
        speichern();
    }

    /**
     * Wird von der Bauerlaubnis gefragt: auf einer verbundenen Strasse
     * darf gebaut werden, auf jeder anderen nicht.
     */
    public boolean aufVerbundenerStrasse(int x, int z) {
        return paarFuer(x, z) != null;
    }

    /**
     * Der Streifen zwischen zwei benachbarten Grundstuecken: in der einen
     * Richtung die Strassenbreite, in der anderen die Laenge des
     * Grundstuecks.
     */
    private boolean imStreifen(int x, int z, int ax, int az, int bx, int bz) {
        int p = periode();
        int f = feld();
        if (az == bz) {                       // nebeneinander in x
            int links = Math.min(ax, bx);
            int x0 = links * p + f;
            int x1 = links * p + p - 1;
            int z0 = az * p;
            int z1 = az * p + f - 1;
            return x >= x0 && x <= x1 && z >= z0 && z <= z1;
        }
        if (ax == bx) {                       // untereinander in z
            int oben = Math.min(az, bz);
            int z0 = oben * p + f;
            int z1 = oben * p + p - 1;
            int x0 = ax * p;
            int x1 = ax * p + f - 1;
            return x >= x0 && x <= x1 && z >= z0 && z <= z1;
        }
        return false;
    }

    /**
     * Macht aus dem Strassenstreifen Wiese. Gibt zurueck, wie viele
     * Bloecke angefasst wurden. Laternen auf dem Streifen kommen weg -
     * sie stuenden sonst mitten auf dem Grundstueck.
     */
    public int strasseFuellen(World welt, OekoStadt.Plot a, OekoStadt.Plot b, Material oben) {
        int p = periode();
        int f = feld();
        int x0, x1, z0, z1;
        if (a.gz() == b.gz()) {
            int links = Math.min(a.gx(), b.gx());
            x0 = links * p + f;  x1 = links * p + p - 1;
            z0 = a.gz() * p;     z1 = a.gz() * p + f - 1;
        } else {
            int ob = Math.min(a.gz(), b.gz());
            z0 = ob * p + f;     z1 = ob * p + p - 1;
            x0 = a.gx() * p;     x1 = a.gx() * p + f - 1;
        }
        int angefasst = 0;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int y = welt.getHighestBlockYAt(x, z);
                // Erst abraeumen, was ueber dem Boden steht (Laternen),
                // dann die Oberflaeche setzen.
                for (int h = 0; h < 6; h++) {
                    Block ueber = welt.getBlockAt(x, y - h, z);
                    Material m = ueber.getType();
                    if (m == Material.LANTERN || m.name().endsWith("_FENCE")) {
                        ueber.setType(Material.AIR, false);
                    }
                }
                int boden = welt.getHighestBlockYAt(x, z);
                welt.getBlockAt(x, boden, z).setType(oben, false);
                angefasst++;
            }
        }
        return angefasst;
    }

    private File datei() {
        return new File(plugin.getDataFolder(), "verbunde.yml");
    }

    public void speichern() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("paare", new ArrayList<>(paare));
        try {
            y.save(datei());
        } catch (IOException ex) {
            plugin.getLogger().warning("verbunde.yml liess sich nicht schreiben: " + ex.getMessage());
        }
    }

    public void laden() {
        paare.clear();
        File f = datei();
        if (!f.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
        paare.addAll(y.getStringList("paare"));
    }

    public int anzahl() {
        return paare.size();
    }

    /**
     * Welche beiden Grundstuecke gehoeren zu dem aufgeloesten
     * Strassenstreifen an dieser Stelle? Liefert zwei Schluessel der Form
     * "gx:gz", oder null, wenn dort kein Verbund liegt.
     */
    public String[] paarFuer(int x, int z) {
        for (String s : paare) {
            String[] t = s.split("\\|");
            String[] a = t[0].split(":");
            String[] b = t[1].split(":");
            int ax = Integer.parseInt(a[0]), az = Integer.parseInt(a[1]);
            int bx = Integer.parseInt(b[0]), bz = Integer.parseInt(b[1]);
            if (imStreifen(x, z, ax, az, bx, bz)) {
                return new String[] { t[0], t[1] };
            }
        }
        return null;
    }

    /**
     * Alle Grundstuecke, die mit diesem zusammenhaengen - auch ueber mehrere
     * Schritte. Das eigene ist immer dabei. Schluesselform "gx:gz".
     * Breitensuche, damit auch Ketten wie A-B-C vollstaendig erfasst werden.
     */
    public Set<String> gruppe(String id) {
        Set<String> gefunden = new LinkedHashSet<>();
        Deque<String> offen = new ArrayDeque<>();
        gefunden.add(id);
        offen.add(id);
        while (!offen.isEmpty()) {
            String jetzt = offen.poll();
            for (String s : paare) {
                String[] t = s.split("\\|");
                String anderer = null;
                if (t[0].equals(jetzt)) anderer = t[1];
                else if (t[1].equals(jetzt)) anderer = t[0];
                if (anderer != null && gefunden.add(anderer)) {
                    offen.add(anderer);
                }
            }
        }
        return gefunden;
    }

    /**
     * true, wenn die Stelle auf einem aufgeloesten Streifen liegt, dessen
     * BEIDE Enden in der uebergebenen Gruppe stecken. So zaehlt der Weg
     * zwischen zwei zusammengelegten Grundstuecken zur Flaeche.
     */
    public boolean streifenInGruppe(int x, int z, Set<String> gruppe) {
        String[] paar = paarFuer(x, z);
        return paar != null && gruppe.contains(paar[0]) && gruppe.contains(paar[1]);
    }

    /** Alle Grundstuecke, die mit diesem DIREKT verbunden sind. */
    public Set<String> partner(String id) {
        Set<String> aus = new LinkedHashSet<>();
        for (String s : paare) {
            String[] t = s.split("\\|");
            if (t[0].equals(id)) aus.add(t[1]);
            else if (t[1].equals(id)) aus.add(t[0]);
        }
        return aus;
    }

    /**
     * Loest ALLE Verbindungen dieses Grundstuecks. Gibt zurueck, wie viele
     * geloest wurden. Wird beim Verkauf gebraucht.
     */
    public int trennenAlle(String id) {
        Set<String> weg = new LinkedHashSet<>();
        for (String s : paare) {
            String[] t = s.split("\\|");
            if (t[0].equals(id) || t[1].equals(id)) weg.add(s);
        }
        paare.removeAll(weg);
        if (!weg.isEmpty()) speichern();
        return weg.size();
    }

    /**
     * Macht aus dem gefuellten Streifen wieder Strasse. Gegenstueck zu
     * strasseFuellen. Gibt zurueck, wie viele Bloecke gesetzt wurden.
     *
     * Der Mittelstreifen laeuft nur laengs der Fahrbahn, nicht ueber die
     * Kreuzungen - genau wie im Weltgenerator.
     */
    public int strasseZurueckbauen(World welt, OekoStadt.Plot a, OekoStadt.Plot b,
                                   Material belag, Material strich) {
        int p = periode();
        int f = feld();
        int x0, x1, z0, z1;
        if (a.gz() == b.gz()) {
            int links = Math.min(a.gx(), b.gx());
            x0 = links * p + f;  x1 = links * p + p - 1;
            z0 = a.gz() * p;     z1 = a.gz() * p + f - 1;
        } else {
            int ob = Math.min(a.gz(), b.gz());
            z0 = ob * p + f;     z1 = ob * p + p - 1;
            x0 = a.gx() * p;     x1 = a.gx() * p + f - 1;
        }
        int weg = plugin.getConfig().getInt("strassen-breite", 5);
        int mitte = f + weg / 2;
        int gesetzt = 0;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                // Alles abraumen, was ueber dem Boden steht - sonst bliebe
                // der alte Grundstuecksrand auf der Fahrbahn liegen.
                int y = welt.getHighestBlockYAt(x, z);
                for (int h = 1; h <= 4; h++) {
                    welt.getBlockAt(x, y + h, z).setType(Material.AIR, false);
                }
                int boden = welt.getHighestBlockYAt(x, z);
                int mx = Math.floorMod(x, p);
                int mz = Math.floorMod(z, p);
                boolean streifen = strich != null
                        && ((mx == mitte && mz < f) || (mz == mitte && mx < f));
                welt.getBlockAt(x, boden, z).setType(streifen ? strich : belag, false);
                gesetzt++;
            }
        }
        return gesetzt;
    }
}
