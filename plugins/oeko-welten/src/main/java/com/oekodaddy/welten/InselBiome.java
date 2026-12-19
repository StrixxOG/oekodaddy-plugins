package com.oekodaddy.welten;

import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.WorldInfo;
import java.util.List;

/** Platzhalter - wird vom Bauauftrag ersetzt. */
public final class InselBiome extends BiomeProvider {

    private final Biome biom;

    /**
     * @param name Biomname aus der Konfiguration, z.B. "PLAINS".
     *             Unbekanntes faellt auf PLAINS zurueck - ein falscher
     *             Eintrag soll die Welt nicht unbrauchbar machen.
     */
    public InselBiome(String name) {
        Biome gewaehlt = Biome.PLAINS;
        if (name != null && !name.isBlank()) {
            try {
                NamespacedKey k = NamespacedKey.minecraft(name.toLowerCase());
                Biome b = Registry.BIOME.get(k);
                if (b != null) gewaehlt = b;
            } catch (Exception ignored) {
                // Bei Unsinn im Namen bleibt es bei PLAINS.
            }
        }
        this.biom = gewaehlt;
    }

    @Override
    public Biome getBiome(WorldInfo welt, int x, int y, int z) {
        return biom;
    }

    @Override
    public List<Biome> getBiomes(WorldInfo welt) {
        // Muss ALLE Biome enthalten, die getBiome je zurueckgeben kann -
        // sonst lehnt der Server die Welt beim Erzeugen ab.
        return List.of(biom);
    }
}
