package com.oekodaddy.spawnhub;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;

public final class WinterDeko {
    private final JavaPlugin plugin;

    public WinterDeko(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public int bauen(World welt, int mx, int my, int mz, int r) {
        int count = 0;
        count += baum(welt, mx, my, mz);
        count += geschenke(welt, mx, my, mz);
        count += lagerfeuer(welt, mx, my, mz);
        count += eisflaeche(welt, mx, my, mz);
        return count;
    }

    private int baum(World welt, int mx, int my, int mz) {
        int count = 0;
        // Sockel: Stone Bricks im Kern, Chiseled am Rand für optischen Rahmen
        for (int x = mx - 4; x <= mx + 4; x++) {
            for (int z = mz - 4; z <= mz + 4; z++) {
                int dist = Math.abs(x - mx) + Math.abs(z - mz);
                if (dist <= 4) {
                    setze(welt, x, my, z, dist <= 3 ? Material.STONE_BRICKS : Material.CHISELED_STONE_BRICKS);
                    count++;
                }
            }
        }
        // Stamm: Durchgehende Säule als tragendes Element
        for (int y = my + 1; y <= my + 13; y++) {
            setze(welt, mx, y, mz, Material.SPRUCE_LOG);
            count++;
        }
        // Geaest, Kugeln und Licht: Logik in einer Schleife, um Overhead zu vermeiden
        for (int h = 2; h <= 12; h++) {
            int breite = Math.max(1, (13 - h) / 2);
            for (int x = mx - breite; x <= mx + breite; x++) {
                for (int z = mz - breite; z <= mz + breite; z++) {
                    int dist = Math.abs(x - mx) + Math.abs(z - mz);
                    if (dist <= breite && dist > 0) {
                        Material m = Material.SPRUCE_LEAVES;
                        // Kugeln: Deterministische Platzierung statt Zufall für Reproduzierbarkeit
                        if (Math.floorMod(x * 7 + z * 13 + h, 11) == 0) {
                            int color = Math.floorMod(h, 3);
                            m = color == 0 ? Material.RED_STAINED_GLASS : (color == 1 ? Material.YELLOW_STAINED_GLASS : Material.LIGHT_BLUE_STAINED_GLASS);
                        }
                        setze(welt, x, my + h, z, m);
                        count++;
                    }
                }
            }
            // Licht: Strategisch platziert, um den Baum von innen zu erhellen
            if (h == 4 || h == 7 || h == 10) {
                setze(welt, mx + 1, my + h, mz, Material.SEA_LANTERN);
                setze(welt, mx - 1, my + h, mz, Material.SEA_LANTERN);
                count += 2;
            }
        }
        // Stern: Krönung des Baumes
        setze(welt, mx, my + 14, mz, Material.END_ROD);
        count++;
        setze(welt, mx + 1, my + 13, mz, Material.END_ROD);
        setze(welt, mx - 1, my + 13, mz, Material.END_ROD);
        setze(welt, mx, my + 13, mz + 1, Material.END_ROD);
        setze(welt, mx, my + 13, mz - 1, Material.END_ROD);
        count += 4;
        return count;
    }

    private int geschenke(World welt, int mx, int my, int mz) {
        int count = 0;
        int cx = mx - 9;
        int cz = mz - 9;
        // Feld im Nordwesten: Deterministische Musterung für konsistentes Erscheinungsbild
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                if (Math.floorMod(x * 3 + z * 5, 4) < 2) {
                    int woolColor = Math.floorMod(x + z, 3);
                    Material wool = woolColor == 0 ? Material.RED_WOOL : (woolColor == 1 ? Material.GREEN_WOOL : Material.BLUE_WOOL);
                    setze(welt, x, my + 1, z, wool);
                    count++;
                    // Teppich als Schleife: Farbe orientiert sich an der Wolle für Harmonie
                    Material carpet = (woolColor == 0 || woolColor == 2) ? Material.WHITE_CARPET : Material.RED_CARPET;
                    setze(welt, x, my + 2, z, carpet);
                    count++;
                }
            }
        }
        return count;
    }

    private int lagerfeuer(World welt, int mx, int my, int mz) {
        int count = 0;
        int cx = mx + 9;
        int cz = mz - 9;
        setze(welt, cx, my + 1, cz, Material.CAMPFIRE);
        count++;
        // Kranz aus Cobblestone: Begrenzt das Feuer optisch und physisch
        for (int x = cx - 1; x <= cx + 1; x++) {
            for (int z = cz - 1; z <= cz + 1; z++) {
                if (Math.abs(x - cx) + Math.abs(z - cz) == 1) {
                    setze(welt, x, my, z, Material.COBBLESTONE);
                    count++;
                }
            }
        }
        // Baenke nur im Nordosten: Verhindert, dass sie zentrale Wege blockieren
        for (int i = 0; i < 3; i++) {
            setze(welt, cx + 3 + i, my + 1, cz, Material.SPRUCE_STAIRS);
            count++;
        }
        for (int i = 0; i < 3; i++) {
            setze(welt, cx, my + 1, cz + 3 + i, Material.SPRUCE_STAIRS);
            count++;
        }
        return count;
    }

    private int eisflaeche(World welt, int mx, int my, int mz) {
        int count = 0;
        int cx = mx + 9;
        int cz = mz + 9;
        // Eisfläche: Schneeblock am Rand stoppt Spieler sanft, um Kollisionen zu vermeiden
        for (int x = cx - 4; x <= cx + 4; x++) {
            for (int z = cz - 4; z <= cz + 4; z++) {
                int dist = Math.abs(x - cx) + Math.abs(z - cz);
                if (dist <= 4) {
                    setze(welt, x, my, z, dist <= 3 ? Material.BLUE_ICE : Material.SNOW_BLOCK);
                    count++;
                }
            }
        }
        return count;
    }

    private void setze(World welt, int x, int y, int z, Material m) {
        // Ohne Physik, damit Teppiche und Lagerfeuer beim Bauen nicht abfallen
        welt.getBlockAt(x, y, z).setType(m, false);
    }
}
