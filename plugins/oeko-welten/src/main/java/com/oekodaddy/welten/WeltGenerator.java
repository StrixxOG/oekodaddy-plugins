package com.oekodaddy.welten;

import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import java.util.Random;

public final class WeltGenerator extends ChunkGenerator {

    private final int feld;        // Kantenlaenge einer Parzelle
    private final int weg;         // Breite des Weges dazwischen
    private final int hoehe;       // Hoehe der Oberflaeche
    private final Material oben;   // Oberflaeche der Parzelle
    private final Material belag;  // Oberflaeche des Weges
    private final Material strich; // Mittelstreifen im Weg, darf null sein
    private final Material unter;  // Schicht direkt darunter
    private final Material tief;   // alles weiter unten

    private final Material pfosten;  // Laternenpfosten, null = keine Laternen
    private final Material licht;    // Leuchte oben drauf
    private final int lampenHoehe;   // wie hoch der Pfosten ist
    private final int rand;        // Grasrand innerhalb der Parzelle
    private final Material beet;   // Ackerboden im Inneren, null = keine Beete
    private final Material wasser; // Bewaesserungsrinne, null = keine

    private final boolean insel;     // true = Inselwelt statt Raster
    private final int inselTiefe;
    private final String biom;   // festes Biom der Welt    // wie dick die Insel ist

    public WeltGenerator(int feld, int weg, int hoehe, Material oben,
                         Material belag, Material strich, Material unter, Material tief,
                         int rand, Material beet, Material wasser,
                         Material pfosten, Material licht, int lampenHoehe,
                         boolean insel, int inselTiefe, String biom) {
        this.pfosten = pfosten;
        this.licht = licht;
        this.lampenHoehe = Math.max(2, lampenHoehe);
        this.rand = Math.max(0, rand);
        this.beet = beet;
        this.wasser = wasser;
        this.feld = Math.max(4, feld);
        this.weg = Math.max(1, weg);
        this.hoehe = hoehe;
        this.oben = oben; this.belag = belag; this.strich = strich;
        this.unter = unter; this.tief = tief;
        this.insel = insel;
        this.inselTiefe = Math.max(2, inselTiefe);
        this.biom = biom;
    }

    private int periode() { return feld + weg; }

    /** true, wenn diese Weltkoordinate auf dem Weg liegt und zu keiner Parzelle gehoert. */
    private boolean aufWeg(int x, int z) {
        return Math.floorMod(x, periode()) >= feld || Math.floorMod(z, periode()) >= feld;
    }

    /** true in der Mitte eines Weges - dort kommt der Mittelstreifen hin. */
    private boolean aufMittelstreifen(int x, int z) {
        if (strich == null || weg < 3) return false;
        int mx = Math.floorMod(x, periode());
        int mz = Math.floorMod(z, periode());
        int mitte = feld + weg / 2;
        boolean xMitte = mx == mitte;
        boolean zMitte = mz == mitte;
        // Nur laengs der Fahrbahn streifen, nicht auf den Kreuzungen
        if (xMitte && mz < feld) return true;
        if (zMitte && mx < feld) return true;
        return false;
    }

    /**
     * Welcher Block kommt innerhalb einer Parzelle an die Oberflaeche?
     * Aussen ein Grasrand, innen abwechselnd Ackerboden und
     * Bewaesserungsrinnen - Wasser haelt den Acker dauerhaft feucht.
     */
    private Material beetBelag(int wx, int wz) {
        int lx = Math.floorMod(wx, periode());
        int lz = Math.floorMod(wz, periode());
        if (lx < rand || lx >= feld - rand || lz < rand || lz >= feld - rand) {
            return oben;
        }
        int innen = lz - rand;
        if (wasser != null && innen % 5 == 2) {
            return wasser;
        }
        return beet;
    }

    /**
     * Eine Laterne je Kreuzung, und zwar MITTIG. Die Kreuzung reicht von
     * feld bis feld + weg - 1; an der Ecke stand die Laterne vorher schief
     * am Rand.
     */
    private boolean istLaternenPlatz(int wx, int wz) {
        int lx = Math.floorMod(wx, periode());
        int lz = Math.floorMod(wz, periode());
        int m = feld + weg / 2;
        return lx == m && lz == m;
    }

    /** Wo die Laternen frueher standen - an der Ecke der Kreuzung. */
    private boolean istAlterLaternenPlatz(int wx, int wz) {
        int lx = Math.floorMod(wx, periode());
        int lz = Math.floorMod(wz, periode());
        return lx == feld && lz == feld;
    }

    /**
     * Wie weit ist diese Stelle vom Rand der eigenen Insel entfernt?
     * Null heisst: direkt an der Kante.
     */
    private int randAbstand(int wx, int wz) {
        int lx = Math.floorMod(wx, periode());
        int lz = Math.floorMod(wz, periode());
        return Math.min(Math.min(lx, feld - 1 - lx),
                        Math.min(lz, feld - 1 - lz));
    }

    @Override
    public void generateSurface(WorldInfo welt, Random zufall, int chunkX, int chunkZ,
                                ChunkGenerator.ChunkData daten) {
        // In der Inselwelt gibt es keinen Boden. Ein Bedrockteppich ganz
        // unten hebt die Leere auf und steht unter jeder Insel im Bild.
        if (insel) return;
        int unten = daten.getMinHeight();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int wx = chunkX * 16 + x;
                int wz = chunkZ * 16 + z;
                if (insel) {
                    // Am Weltboden liegt sonst Grundgestein. Unter einer
                    // schwebenden Insel soll nichts sein.
                    for (int y = unten; y < unten + 6; y++) {
                        daten.setBlock(x, y, z, Material.AIR);
                    }
                }
                boolean aufWeg = aufWeg(wx, wz);
                if (insel && aufWeg) {
                    continue;        // zwischen den Inseln ist nichts
                }
                int tiefstes = Math.max(daten.getMinHeight() + 1, insel ? hoehe - inselTiefe : unten + 1);
                if (insel && randAbstand(wx, wz) < 1) {
                    tiefstes = tiefstes + 1;
                }
                for (int y = tiefstes; y < hoehe - 3; y++) {
                    daten.setBlock(x, y, z, tief);
                }
                for (int y = hoehe - 3; y < hoehe; y++) {
                    daten.setBlock(x, y, z, unter);
                }
                Material deck = oben;
                if (aufWeg) {
                    deck = aufMittelstreifen(wx, wz) && strich != null ? strich : belag;
                } else if (beet != null) {
                    deck = beetBelag(wx, wz);
                }
                daten.setBlock(x, hoehe, z, deck);

                if (pfosten != null && istLaternenPlatz(wx, wz)) {
                    for (int h = 1; h < lampenHoehe; h++) {
                        daten.setBlock(x, hoehe + h, z, pfosten);
                    }
                    daten.setBlock(x, hoehe + lampenHoehe, z,
                                   licht != null ? licht : pfosten);
                }
            }
        }
    }

    /**
     * Setzt Laternen in einen bereits erzeugten Bereich nach. Bestehende
     * Bauten werden nicht angetastet: gesetzt wird nur, wo die Saeule frei
     * ist. Gibt die Anzahl der gesetzten Laternen zurueck.
     */
    public int laternenNachruesten(World welt, int mitteX, int mitteZ, int radius) {
        if (pfosten == null) return 0;          // diese Welt hat keine Laternen
        int gesetzt = 0;
        for (int wx = mitteX - radius; wx <= mitteX + radius; wx++) {
            for (int wz = mitteZ - radius; wz <= mitteZ + radius; wz++) {
                if (!istLaternenPlatz(wx, wz)) continue;
                // Nur bauen, wo nichts im Weg steht.
                boolean frei = true;
                for (int h = 1; h <= lampenHoehe; h++) {
                    if (!welt.getBlockAt(wx, hoehe + h, wz).getType().isAir()) {
                        frei = false;
                        break;
                    }
                }
                if (!frei) continue;
                for (int h = 1; h < lampenHoehe; h++) {
                    // false = keine Physikberechnung; sonst fallen Zaeune und
                    // Laternen beim Setzen sofort wieder ab und es dauert ewig.
                    welt.getBlockAt(wx, hoehe + h, wz).setType(pfosten, false);
                }
                welt.getBlockAt(wx, hoehe + lampenHoehe, wz)
                    .setType(licht != null ? licht : pfosten, false);
                gesetzt++;
            }
        }
        return gesetzt;
    }

    /**
     * Raeumt die alten Eck-Laternen ab und baut sie mittig neu. Fuer
     * Gelaende, das schon erzeugt ist - der Generator allein erreicht nur
     * neue Chunks.
     *
     * Gibt zurueck, wie viele Laternen versetzt wurden.
     */
    public int laternenUmsetzen(World welt, int mitteX, int mitteZ, int radius) {
        if (pfosten == null) return 0;          // diese Welt hat keine Laternen
        int versetzt = 0;
        for (int wx = mitteX - radius; wx <= mitteX + radius; wx++) {
            for (int wz = mitteZ - radius; wz <= mitteZ + radius; wz++) {
                if (!istAlterLaternenPlatz(wx, wz)) continue;
                // Nur abraumen, was wirklich unsere Laterne ist - sonst
                // reisst der Befehl fremde Bauten weg.
                boolean unsere = false;
                for (int h = 1; h <= lampenHoehe; h++) {
                    Material m = welt.getBlockAt(wx, hoehe + h, wz).getType();
                    if (m == pfosten || (licht != null && m == licht)) {
                        unsere = true;
                    } else if (!m.isAir()) {
                        unsere = false;
                        break;
                    }
                }
                if (!unsere) continue;
                for (int h = 1; h <= lampenHoehe; h++) {
                    welt.getBlockAt(wx, hoehe + h, wz).setType(Material.AIR, false);
                }
                versetzt++;
            }
        }
        // Erst abraumen, dann neu setzen: sonst steht die alte Saeule der
        // neuen im Weg, wenn beide Stellen dicht beieinander liegen.
        laternenNachruesten(welt, mitteX, mitteZ, radius);
        return versetzt;
    }

    @Override
    public void generateBedrock(WorldInfo welt, Random zufall, int chunkX, int chunkZ,
                                ChunkGenerator.ChunkData daten) {
        if (insel) return;
        int unten = daten.getMinHeight();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                daten.setBlock(x, unten, z, Material.BEDROCK);
            }
        }
    }

    @Override
    public boolean shouldGenerateNoise() { return false; }

    @Override
    public boolean shouldGenerateSurface() { return true; }

    @Override
    public boolean shouldGenerateCaves() { return false; }

    @Override
    public boolean shouldGenerateDecorations() { return false; }

    @Override
    public boolean shouldGenerateMobs() { return false; }

    @Override
    public boolean shouldGenerateStructures() { return false; }

    @Override
    public int getBaseHeight(WorldInfo welt, Random zufall, int x, int z, HeightMap art) {
        return hoehe + 1;
    }

    @Override
    public Location getFixedSpawnLocation(World welt, Random zufall) {
        // Mitte der ersten Parzelle, damit niemand auf der Strasse landet
        double m = feld / 2.0;
        return new Location(welt, m, hoehe + 1, m);
    }

    @Override
    public boolean isParallelCapable() { return true; }

    /**
     * Festes Biom statt der Vanilla-Verteilung. Ohne das gilt, was an der
     * Stelle zufaellig vorgesehen ist - und in kalten Biomen friert das
     * Wasser in den Bewaesserungsrinnen zu Eis.
     */
    @Override
    public org.bukkit.generator.BiomeProvider getDefaultBiomeProvider(
            org.bukkit.generator.WorldInfo welt) {
        return new InselBiome(biom);
    }
}
