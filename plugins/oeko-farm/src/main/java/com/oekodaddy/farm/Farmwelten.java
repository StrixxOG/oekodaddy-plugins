package com.oekodaddy.farm;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.plugin.java.JavaPlugin;
import com.oekodaddy.farm.FarmSpawn;

public final class Farmwelten {

    private final JavaPlugin plugin;
    private final FarmSpawn bau;

    public Farmwelten(JavaPlugin plugin, FarmSpawn bau) {
        this.plugin = plugin;
        this.bau = bau;
    }

    public String nameOberwelt() {
        return plugin.getConfig().getString("welt", "farm");
    }

    public String nameNether() {
        return plugin.getConfig().getString("welt-nether", "farm_nether");
    }

    public String nameEnd() {
        return plugin.getConfig().getString("welt-end", "farm_end");
    }

    /**
     * Holt die Welt. Gibt es sie noch nicht, wird sie angelegt - mit
     * GANZ NORMALER Erzeugung. Kein eigener Generator, sonst faellt
     * genau das weg, wofuer die Farmwelt da ist.
     */
    public World holen(String name, World.Environment umgebung) {
        World da = Bukkit.getWorld(name);
        if (da != null) return da;
        WorldCreator wc = new WorldCreator(name);
        wc.environment(umgebung);
        wc.type(WorldType.NORMAL);
        wc.generateStructures(true);
        World w = wc.createWorld();
        if (w == null) {
            plugin.getLogger().warning("Welt " + name + " konnte nicht angelegt werden.");
            return null;
        }
        plugin.getLogger().info("Farmwelt " + name + " bereit.");
        return w;
    }

    public World oberwelt() { return holen(nameOberwelt(), World.Environment.NORMAL); }
    public World nether()   { return holen(nameNether(),   World.Environment.NETHER); }
    public World end()      { return holen(nameEnd(),      World.Environment.THE_END); }

    /**
     * Beim Start aufrufen. Legt die drei Welten an und baut in jeder
     * den Platz, falls das noch nicht geschehen ist. Ob gebaut wurde,
     * steht in der Konfiguration - sonst wuerde jeder Neustart den
     * Platz neu setzen und Spielerbauten am Rand ueberschreiben.
     */
    public void bereitstellen() {
        platzSichern(oberwelt(), true);
        platzSichern(nether(), true);
        platzSichern(end(), true);
    }

    private void platzSichern(World w, boolean mitTore) {
        if (w == null) return;
        String schluessel = "gebaut/" + w.getName();
        if (plugin.getConfig().getBoolean(schluessel, false)) {
            w.setSpawnLocation(bau.ankunft(w));
            return;
        }
        int n = bau.bauen(w, mitTore);
        w.setSpawnLocation(bau.ankunft(w));
        plugin.getConfig().set(schluessel, true);
        plugin.saveConfig();
        plugin.getLogger().info("Platz in " + w.getName() + " gebaut: " + n + " Bloecke.");
    }

    /** Fuer den Befehl: baut den Platz noch einmal, egal was vermerkt ist. */
    public int neubau(World w, boolean mitTore) {
        if (w == null) return 0;
        int n = bau.bauen(w, mitTore);
        w.setSpawnLocation(bau.ankunft(w));
        plugin.getConfig().set("gebaut/" + w.getName(), true);
        plugin.saveConfig();
        return n;
    }

    /** Gehoert diese Welt zu uns? */
    public boolean unsere(World w) {
        if (w == null) return false;
        String n = w.getName();
        return n.equalsIgnoreCase(nameOberwelt())
            || n.equalsIgnoreCase(nameNether())
            || n.equalsIgnoreCase(nameEnd());
    }
}
