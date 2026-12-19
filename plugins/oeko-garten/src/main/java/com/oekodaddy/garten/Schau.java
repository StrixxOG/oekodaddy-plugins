package com.oekodaddy.garten;

import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.Collection;

/** Platzhalter - wird vom Bauauftrag ersetzt. */
public final class Schau {

    private final JavaPlugin plugin;
    private final Gartenware ware;

    public Schau(JavaPlugin plugin, Gartenware ware) {
        this.plugin = plugin;
        this.ware = ware;
    }

    private int hoehe() { return plugin.getConfig().getInt("parzelle-hoehe", 63); }

    /**
     * Bewusst weit weg vom Raster der Spielerparzellen. Die Vergabe laeuft
     * spiralfoermig von 0:0 nach aussen und erreicht diese Gegend
     * praktisch nie.
     */
    public Location ort(World welt) {
        int x = plugin.getConfig().getInt("schau-x", 4000);
        int z = plugin.getConfig().getInt("schau-z", 4000);
        return new Location(welt, x + 0.5, hoehe() + 1, z + 0.5, 0f, 0f);
    }

    /**
     * Baut den Schau-Garten neu auf. Gibt die Anzahl der gezeigten Sorten
     * zurueck. Vorhandenes wird ueberschrieben - der Bereich gehoert
     * niemandem.
     */
    /**
     * Liegt der Schau-Garten schon? Erkennbar an einem Markierblock unter
     * der Mitte - dort laeuft niemand hin, und im normalen Parzellenraster
     * kommt er nicht vor.
     */
    public boolean gebaut(World welt) {
        Location m = ort(welt);
        return welt.getBlockAt(m.getBlockX(), hoehe() - 1, m.getBlockZ())
                   .getType() == Material.LODESTONE;
    }

    public int bauen(World welt) {
        Location m = ort(welt);
        int mx = m.getBlockX();
        int mz = m.getBlockZ();
        int y = hoehe();

        // Grundflaeche: Wiese mit Steinrand, damit der Bereich klar endet.
        int halb = 26;
        for (int x = mx - halb; x <= mx + halb; x++) {
            for (int z = mz - halb; z <= mz + halb; z++) {
                boolean rand = (x == mx - halb || x == mx + halb
                             || z == mz - halb || z == mz + halb);
                welt.getBlockAt(x, y, z).setType(
                        rand ? Material.SMOOTH_STONE : Material.GRASS_BLOCK, false);
                for (int h = 1; h <= 5; h++) {
                    welt.getBlockAt(x, y + h, z).setType(Material.AIR, false);
                }
            }
        }

        // Je Sorte ein Beet von drei mal drei, in Reihen zu fuenf.
        int i = 0;
        for (Gartenware.Sorte s : ware.alleSorten()) {
            int spalte = i % 5;
            int reihe = i / 5;
            int bx = mx - 20 + spalte * 9;
            int bz = mz - 16 + reihe * 10;
            beet(welt, bx, y, bz, s);
            i++;
        }
        // Markierung, damit /garten beim naechsten Mal weiss, dass hier
        // schon gebaut wurde.
        welt.getBlockAt(mx, y - 1, mz).setType(Material.LODESTONE, false);
        return i;
    }

    /** Ein Beet samt Schild. */
    private void beet(World welt, int bx, int y, int bz, Gartenware.Sorte s) {
        for (int x = bx; x < bx + 3; x++) {
            for (int z = bz; z < bz + 3; z++) {
                welt.getBlockAt(x, y, z).setType(Material.FARMLAND, false);
                Block pflanze = welt.getBlockAt(x, y + 1, z);
                pflanze.setType(s.block(), false);
                // Voll ausgewachsen zeigen, nicht als Keimling.
                BlockData bd = pflanze.getBlockData();
                if (bd instanceof Ageable a) {
                    a.setAge(a.getMaximumAge());
                    pflanze.setBlockData(a, false);
                }
            }
        }
        // Wasserrinne an der Seite, wie in den echten Beeten.
        welt.getBlockAt(bx - 1, y, bz + 1).setType(Material.WATER, false);

        Block schild = welt.getBlockAt(bx + 1, y + 1, bz - 1);
        schild.setType(Material.OAK_SIGN, false);
        if (schild.getState() instanceof Sign sign) {
            SignSide vorn = sign.getSide(Side.FRONT);
            vorn.line(0, Component.text(s.name()));
            vorn.line(1, Component.text(s.seltenheit()));
            vorn.line(2, Component.text("Kauf " + Math.round(s.preis())));
            vorn.line(3, Component.text("Wert " + Math.round(s.wert())));
            sign.update(true, false);
        }
    }
}
