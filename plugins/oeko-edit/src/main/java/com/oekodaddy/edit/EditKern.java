package com.oekodaddy.edit;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

public final class EditKern {

    // Drei oeffentliche records:
    public record Vorher(Location ort, BlockData alt) { }
    public record Schritt(String name, List<Vorher> bloecke) { }
    public record Abzug(int dx, int dy, int dz, BlockData daten) { }

    private final JavaPlugin plugin;
    private final Map<UUID, Location> ecke1 = new ConcurrentHashMap<>();
    private final Map<UUID, Location> ecke2 = new ConcurrentHashMap<>();
    private final Map<UUID, Deque<Schritt>> verlauf = new ConcurrentHashMap<>();
    private final Map<UUID, List<Abzug>> ablage = new ConcurrentHashMap<>();

    public EditKern(JavaPlugin plugin) { this.plugin = plugin; }

    public void setzeEcke(UUID spieler, int nummer, Location ort) {
        if (nummer == 1) {
            ecke1.put(spieler, ort);
        } else {
            ecke2.put(spieler, ort);
        }
    }

    public Location ecke(UUID spieler, int nummer) {
        if (nummer == 1) {
            return ecke1.get(spieler);
        } else {
            return ecke2.get(spieler);
        }
    }

    public boolean hatAuswahl(UUID spieler) {
        Location e1 = ecke1.get(spieler);
        Location e2 = ecke2.get(spieler);
        return e1 != null && e2 != null && e1.getWorld() != null && e2.getWorld() != null && e1.getWorld().equals(e2.getWorld());
    }

    public World welt(UUID spieler) {
        Location e1 = ecke1.get(spieler);
        return e1 != null ? e1.getWorld() : null;
    }

    public int[] grenzen(UUID spieler) {
        Location e1 = ecke1.get(spieler);
        Location e2 = ecke2.get(spieler);
        if (e1 == null || e2 == null) return null;
        int minX = Math.min(e1.getBlockX(), e2.getBlockX());
        int minY = Math.min(e1.getBlockY(), e2.getBlockY());
        int minZ = Math.min(e1.getBlockZ(), e2.getBlockZ());
        int maxX = Math.max(e1.getBlockX(), e2.getBlockX());
        int maxY = Math.max(e1.getBlockY(), e2.getBlockY());
        int maxZ = Math.max(e1.getBlockZ(), e2.getBlockZ());
        return new int[]{minX, minY, minZ, maxX, maxY, maxZ};
    }

    public long anzahl(UUID spieler) {
        int[] grenzen = grenzen(spieler);
        if (grenzen == null) return 0;
        int minX = grenzen[0];
        int minY = grenzen[1];
        int minZ = grenzen[2];
        int maxX = grenzen[3];
        int maxY = grenzen[4];
        int maxZ = grenzen[5];
        return (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
    }

    public List<Location> alleOrte(UUID spieler) {
        int[] grenzen = grenzen(spieler);
        if (grenzen == null) return Collections.emptyList();
        int minX = grenzen[0];
        int minY = grenzen[1];
        int minZ = grenzen[2];
        int maxX = grenzen[3];
        int maxY = grenzen[4];
        int maxZ = grenzen[5];
        List<Location> result = new ArrayList<>();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    result.add(new Location(welt(spieler), x, y, z));
                }
            }
        }
        return result;
    }

    public List<Location> wandOrte(UUID spieler) {
        int[] grenzen = grenzen(spieler);
        if (grenzen == null) return Collections.emptyList();
        int minX = grenzen[0];
        int minY = grenzen[1];
        int minZ = grenzen[2];
        int maxX = grenzen[3];
        int maxY = grenzen[4];
        int maxZ = grenzen[5];
        List<Location> result = new ArrayList<>();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                result.add(new Location(welt(spieler), x, y, minZ));
                result.add(new Location(welt(spieler), x, y, maxZ));
            }
        }
        for (int y = minY; y <= maxY; y++) {
            for (int z = minZ; z <= maxZ; z++) {
                result.add(new Location(welt(spieler), minX, y, z));
                result.add(new Location(welt(spieler), maxX, y, z));
            }
        }
        return result;
    }

    public List<Location> zylinderOrte(World w, Location mitte, int radius, int hoehe) {
        List<Location> result = new ArrayList<>();
        for (int y = 0; y < hoehe; y++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (Math.hypot(x, z) <= radius + 0.5) {
                        result.add(new Location(w, mitte.getBlockX() + x, mitte.getBlockY() + y, mitte.getBlockZ() + z));
                    }
                }
            }
        }
        return result;
    }

    public List<Location> kugelOrte(World w, Location mitte, int radius) {
        List<Location> result = new ArrayList<>();
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    if (Math.sqrt(x * x + y * y + z * z) <= radius + 0.5) {
                        result.add(new Location(w, mitte.getBlockX() + x, mitte.getBlockY() + y, mitte.getBlockZ() + z));
                    }
                }
            }
        }
        return result;
    }

    public boolean zuGross(long anzahl) {
        return anzahl > plugin.getConfig().getInt("block-grenze", 200000);
    }

    public int aendern(UUID spieler, String name, List<Location> orte, Function<Location, BlockData> neu) {
        List<Vorher> gesichert = new ArrayList<>();
        int gezaehlt = 0;
        for (Location l : orte) {
            BlockData soll = neu.apply(l);
            if (soll == null) continue;
            Block b = l.getBlock();
            if (b.getBlockData().matches(soll)) continue;
            gesichert.add(new Vorher(l, b.getBlockData()));
            b.setBlockData(soll, false);
            gezaehlt++;
        }
        if (!gesichert.isEmpty()) {
            Deque<Schritt> d = verlauf.computeIfAbsent(spieler, k -> new ArrayDeque<>());
            d.push(new Schritt(name, gesichert));
            int tiefe = plugin.getConfig().getInt("verlauf-tiefe", 15);
            while (d.size() > tiefe) d.removeLast();
        }
        return gezaehlt;
    }

    public Schritt rueckgaengig(UUID spieler) {
        Deque<Schritt> d = verlauf.get(spieler);
        if (d == null || d.isEmpty()) return null;
        Schritt schritt = d.pop();
        for (Vorher v : schritt.bloecke()) {
            v.ort().getBlock().setBlockData(v.alt(), false);
        }
        return schritt;
    }

    public int kopiere(UUID spieler, Location bezug) {
        int[] grenzen = grenzen(spieler);
        if (grenzen == null) return 0;
        int minX = grenzen[0];
        int minY = grenzen[1];
        int minZ = grenzen[2];
        int maxX = grenzen[3];
        int maxY = grenzen[4];
        int maxZ = grenzen[5];
        List<Abzug> result = new ArrayList<>();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    Location l = new Location(welt(spieler), x, y, z);
                    BlockData daten = l.getBlock().getBlockData();
                    if (!daten.getMaterial().isAir()) {
                        result.add(new Abzug(x - bezug.getBlockX(), y - bezug.getBlockY(), z - bezug.getBlockZ(), daten));
                    }
                }
            }
        }
        ablage.put(spieler, result);
        return result.size();
    }

    public List<Abzug> ablageVon(UUID spieler) {
        return ablage.getOrDefault(spieler, Collections.emptyList());
    }
}
