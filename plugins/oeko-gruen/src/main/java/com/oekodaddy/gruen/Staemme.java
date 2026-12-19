package com.oekodaddy.gruen;

import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.Arrays;

public final class Staemme {

    private final NamespacedKey schluessel;

    public Staemme(JavaPlugin plugin) {
        this.schluessel = new NamespacedKey(plugin, "gesetzte-staemme");
    }

    /**
     * X und Z zaehlen innerhalb des Chunks nur von 0 bis 15, die Hoehe
     * bekommt einen Zuschlag, damit sie auch unter null nie negativ wird.
     */
    private long packen(Block b) {
        long x = b.getX() & 15L;
        long z = b.getZ() & 15L;
        long y = b.getY() + 2048L;
        return (y << 8) | (x << 4) | z;
    }

    private long[] lesen(Chunk c) {
        long[] a = c.getPersistentDataContainer()
                    .get(schluessel, PersistentDataType.LONG_ARRAY);
        return a == null ? new long[0] : a;
    }

    private void schreiben(Chunk c, long[] a) {
        if (a.length == 0) {
            // Leere Listen gar nicht erst mitschleppen.
            c.getPersistentDataContainer().remove(schluessel);
        } else {
            c.getPersistentDataContainer()
             .set(schluessel, PersistentDataType.LONG_ARRAY, a);
        }
    }

    /** Haelt fest, dass dieser Stamm von Hand gesetzt wurde. */
    public void merken(Block b) {
        long w = packen(b);
        long[] a = lesen(b.getChunk());
        for (long v : a) {
            if (v == w) return;          // steht schon drin
        }
        long[] neu = Arrays.copyOf(a, a.length + 1);
        neu[a.length] = w;
        schreiben(b.getChunk(), neu);
    }

    /**
     * War dieser Stamm von Hand gesetzt? Wenn ja, wird der Vermerk
     * gleich geloescht - sonst bliebe die Stelle fuer immer frei, und
     * ein spaeter dort gewachsener Baum waere umsonst zu faellen.
     */
    public boolean vergessen(Block b) {
        long w = packen(b);
        long[] a = lesen(b.getChunk());
        int pos = -1;
        for (int i = 0; i < a.length; i++) {
            if (a[i] == w) { pos = i; break; }
        }
        if (pos < 0) return false;
        long[] neu = new long[a.length - 1];
        System.arraycopy(a, 0, neu, 0, pos);
        System.arraycopy(a, pos + 1, neu, pos, a.length - 1 - pos);
        schreiben(b.getChunk(), neu);
        return true;
    }
}
