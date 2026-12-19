package com.oekodaddy.stadt;

import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.Collection;
import java.util.function.Function;

/** Platzhalter - wird vom Bauauftrag ersetzt. */
public final class Grundstueck implements Listener {

    public interface PlotSuche {
        OekoStadt.Plot an(Location l);
    }

    private final JavaPlugin plugin;
    private final PlotSuche suche;
    private final NamespacedKey keySchild;   // "plot_anzeige"

    public Grundstueck(JavaPlugin plugin, PlotSuche suche) {
        this.plugin = plugin;
        this.suche = suche;
        this.keySchild = new NamespacedKey(plugin, "plot_anzeige");
    }

    private int feld()    { return plugin.getConfig().getInt("plot-groesse", 32); }
    private int strasse() { return plugin.getConfig().getInt("strassen-breite", 5); }
    private int periode() { return feld() + strasse(); }

    /** Auf welcher Ebene der Rand liegt - dieselbe wie in Rand.java. */
    private int randHoehe() {
        return plugin.getConfig().getInt("boden-hoehe", 63) + 1;
    }

    /**
     * Eine Stelle VOR dem Grundstueck, auf der Strasse, mit Blick
     * darauf. Bewusst nicht die Mitte: nach einem Verkauf hat man dort
     * nichts mehr verloren, und beim Kauf sieht man so zuerst die
     * ganze Flaeche.
     */
    public Location vorDem(World welt, OekoStadt.Plot plot) {
        int p = periode();
        int f = feld();
        // Mitte der Vorderkante, zwei Bloecke ausserhalb auf der Strasse.
        double x = plot.gx() * p + f / 2.0;
        int z = plot.gz() * p - 2;
        int y = welt.getHighestBlockYAt((int) x, z) + 1;
        // Blickrichtung Norden nach Sueden, also auf das Grundstueck zu.
        return new Location(welt, x, y, z + 0.5, 0f, 0f);
    }

    /** Wo die Anzeige schwebt: ueber der vorderen linken Ecke. */
    private Location anzeigeOrt(World welt, OekoStadt.Plot plot) {
        int p = periode();
        int x = plot.gx() * p;
        int z = plot.gz() * p;
        int y = welt.getHighestBlockYAt(x, z) + 2;
        return new Location(welt, x + 0.5, y, z + 0.5);
    }

    /**
     * Setzt oder erneuert die Anzeige. Eine vorhandene wird vorher
     * entfernt, sonst stapeln sich mit der Zeit mehrere uebereinander.
     */
    public void anzeigeSetzen(World welt, OekoStadt.Plot plot, String besitzer) {
        anzeigeEntfernen(welt, plot);
        Location ort = anzeigeOrt(welt, plot);
        if (!welt.isChunkLoaded(ort.getBlockX() >> 4, ort.getBlockZ() >> 4)) return;
        TextDisplay t = welt.spawn(ort, TextDisplay.class);
        t.text(Component.text("§a▬▬ §fGrundstück §a▬▬")
                .append(Component.newline())
                .append(Component.text("§7" + plot.gx() + ":" + plot.gz()))
                .append(Component.newline())
                .append(Component.text("§f" + besitzer)));
        // Dreht sich immer zum Betrachter - sonst liest man sie nur von
        // einer Seite.
        t.setBillboard(Display.Billboard.CENTER);
        t.setBackgroundColor(Color.fromARGB(140, 0, 0, 0));
        t.setShadowed(true);
        t.setPersistent(true);
        t.getPersistentDataContainer().set(keySchild, PersistentDataType.STRING,
                plot.gx() + ":" + plot.gz());
    }

    public void anzeigeEntfernen(World welt, OekoStadt.Plot plot) {
        Location ort = anzeigeOrt(welt, plot);
        if (!welt.isChunkLoaded(ort.getBlockX() >> 4, ort.getBlockZ() >> 4)) return;
        String id = plot.gx() + ":" + plot.gz();
        for (Entity e : welt.getNearbyEntities(ort, 4, 6, 4)) {
            String s = e.getPersistentDataContainer()
                        .get(keySchild, PersistentDataType.STRING);
            if (id.equals(s)) e.remove();
        }
    }

    /** Liegt die Stelle auf dem aeussersten Ring des Grundstuecks? */
    public boolean aufAeusseremRing(int x, int z) {
        int p = periode();
        int f = feld();
        int lx = Math.floorMod(x, p);
        int lz = Math.floorMod(z, p);
        if (lx >= f || lz >= f) return false;      // das ist Strasse
        return lx == 0 || lx == f - 1 || lz == 0 || lz == f - 1;
    }

    @EventHandler(ignoreCancelled = true)
    public void aufAbbau(BlockBreakEvent e) {
        if (e.getPlayer().hasPermission("oeko.admin")) return;
        Block b = e.getBlock();
        if (suche.an(b.getLocation()) == null) return;
        if (!aufAeusseremRing(b.getX(), b.getZ())) return;

        int rand = randHoehe();
        if (b.getY() > rand) {
            return;        // darueber ist normales Bauen, faellt auch normal
        }
        if (b.getY() == rand) {
            // Der Randblock selbst: abbauen ja, mitnehmen nein. So kann man
            // sich einen Eingang freischlagen, ohne den Randstoff abzufarmen.
            e.setDropItems(false);
            return;
        }
        // Darunter gar nicht - sonst graebt man den Rand von unten aus.
        e.setCancelled(true);
        e.getPlayer().sendMessage("§cUnter dem Rand wird nicht gegraben.");
    }

    /** Steht an dieser Stelle schon die richtige Tafel? */
    private boolean vorhanden(World welt, OekoStadt.Plot plot) {
        Location ort = anzeigeOrt(welt, plot);
        // Un geladene Chunks koennen nicht ueberprueft werden,
        // daher true zurueckgeben, um ein versehentliches Duplikat zu vermeiden.
        if (!welt.isChunkLoaded(ort.getBlockX() >> 4, ort.getBlockZ() >> 4)) return true;
        String id = plot.gx() + ":" + plot.gz();
        for (Entity e : welt.getNearbyEntities(ort, 4, 6, 4)) {
            String s = e.getPersistentDataContainer().get(keySchild, PersistentDataType.STRING);
            if (id.equals(s)) return true;
        }
        return false;
    }

    /**
     * Sieht fuer alle Grundstuecke nach und setzt fehlende Tafeln neu.
     * Laeuft in einem ruhigen Takt, deshalb darf sie nichts Teures tun.
     */
    public int pflegen(World welt, Collection<OekoStadt.Plot> alle,
                       Function<OekoStadt.Plot, String> name) {
        if (welt == null || alle.isEmpty()) return 0;
        int count = 0;
        for (OekoStadt.Plot plot : alle) {
            // Nur besetzte Grundstuecke erhalten eine Tafel.
            if (plot.besitzer() != null && !vorhanden(welt, plot)) {
                anzeigeSetzen(welt, plot, name.apply(plot));
                count++;
            }
        }
        return count;
    }
}
