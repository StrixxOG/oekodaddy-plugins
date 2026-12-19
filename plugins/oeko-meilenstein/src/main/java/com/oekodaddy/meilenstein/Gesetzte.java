package com.oekodaddy.meilenstein;

import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class Gesetzte {
    private final NamespacedKey schluessel;

    public Gesetzte(JavaPlugin plugin) {
        schluessel = new NamespacedKey(plugin, "gesetzte-bloecke");
    }

    /** Packt Lage und Hoehe in eine Zahl, um sie kompakt im Chunk zu speichern. */
    private static long schluesselVon(Block b) {
        int lx = b.getX() & 15;
        int lz = b.getZ() & 15;
        int y = b.getY();
        return ((long) lx << 40) | ((long) lz << 32) | ((long) (y + 2048) & 0xFFFFFFFFL);
    }

    private long[] lesen(Chunk c) {
        PersistentDataContainer pdc = c.getPersistentDataContainer();
        long[] a = pdc.get(schluessel, PersistentDataType.LONG_ARRAY);
        return a == null ? new long[0] : a;
    }

    private void schreiben(Chunk c, long[] a) {
        PersistentDataContainer pdc = c.getPersistentDataContainer();
        if (a.length == 0) {
            pdc.remove(schluessel);
        } else {
            pdc.set(schluessel, PersistentDataType.LONG_ARRAY, a);
        }
    }

    public void merken(Block b) {
        Chunk c = b.getChunk();
        long[] a = lesen(c);
        long s = schluesselVon(b);
        for (long v : a) if (v == s) return;
        long[] n = new long[a.length + 1];
        System.arraycopy(a, 0, n, 0, a.length);
        n[a.length] = s;
        schreiben(c, n);
    }

    public boolean vergessen(Block b) {
        Chunk c = b.getChunk();
        long[] a = lesen(c);
        long s = schluesselVon(b);
        int idx = -1;
        for (int i = 0; i < a.length; i++) if (a[i] == s) { idx = i; break; }
        if (idx == -1) return false;
        long[] n = new long[a.length - 1];
        System.arraycopy(a, 0, n, 0, idx);
        System.arraycopy(a, idx + 1, n, idx, a.length - idx - 1);
        schreiben(c, n);
        return true;
    }

    public boolean kennt(Block b) {
        long[] a = lesen(b.getChunk());
        long s = schluesselVon(b);
        for (long v : a) if (v == s) return true;
        return false;
    }
}
