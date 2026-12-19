package com.oekodaddy.meilenstein;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class Meilensteine {

    /** Ein Meilenstein, wie er in der config steht. */
    public record Stein(String id, String art, int ziel, String titel,
                        String text, Material item, String name,
                        List<String> lore, Map<String, Integer> zauber) {}

    private final JavaPlugin plugin;
    private final Map<String, Stein> steine = new LinkedHashMap<>();
    // Spieler -> Art -> Zahl
    private final Map<UUID, Map<String, Integer>> stand = new ConcurrentHashMap<>();
    // Spieler -> schon abgeholte Meilenstein-IDs
    private final Map<UUID, Set<String>> abgeholt = new ConcurrentHashMap<>();
    private volatile boolean schmutzig = false;
    private File datei;
    private YamlConfiguration daten;

    public Meilensteine(JavaPlugin plugin) {
        this.plugin = plugin;
        steineLaden();
        datenLaden();
    }

    private void steineLaden() {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("meilensteine");
        if (section == null) return;
        for (String id : section.getKeys(false)) {
            String art = section.getString(id + ".art", "abbauen");
            int ziel = section.getInt(id + ".ziel", 100);
            String titel = section.getString(id + ".titel", "Meilenstein");
            String text = section.getString(id + ".text", "");
            String itemStr = section.getString(id + ".item", "STONE_PICKAXE");
            Material mat = Material.matchMaterial(itemStr);
            if (mat == null) {
                // Unbekanntes Material ueberspringen und melden, NIE eine Ausnahme werfen
                plugin.getLogger().warning("Unbekanntes Material '" + itemStr + "' fuer Meilenstein '" + id + "'");
                continue;
            }
            String name = section.getString(id + ".name", "§6" + titel);
            List<String> lore = section.getStringList(id + ".lore");
            Map<String, Integer> zauber = new HashMap<>();
            ConfigurationSection zauberSec = section.getConfigurationSection(id + ".zauber");
            if (zauberSec != null) {
                for (String key : zauberSec.getKeys(false)) {
                    zauber.put(key, zauberSec.getInt(key));
                }
            }
            steine.put(id, new Stein(id, art, ziel, titel, text, mat, name, lore, zauber));
        }
        plugin.getLogger().info("Meilensteine geladen: " + steine.size());
    }

    private void datenLaden() {
        datei = new File(plugin.getDataFolder(), "meilensteine.yml");
        // daten IMMER setzen, YamlConfiguration.loadConfiguration vertraegt eine fehlende Datei
        this.daten = YamlConfiguration.loadConfiguration(datei);
        ConfigurationSection spieler = daten.getConfigurationSection("spieler");
        if (spieler == null) return;
        for (String uuidStr : spieler.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(uuidStr);
                ConfigurationSection standSec = spieler.getConfigurationSection(uuidStr + ".stand");
                if (standSec != null) {
                    for (String art : standSec.getKeys(false)) {
                        stand.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>())
                             .put(art, standSec.getInt(art));
                    }
                }
                List<String> abgeholtList = spieler.getStringList(uuidStr + ".abgeholt");
                if (!abgeholtList.isEmpty()) {
                    abgeholt.computeIfAbsent(uuid, k -> ConcurrentHashMap.newKeySet())
                            .addAll(abgeholtList);
                }
            } catch (IllegalArgumentException e) {
                // Unlesbare UUID ueberspringen
            }
        }
    }

    public void speichern() {
        if (!schmutzig) return;
        schmutzig = false;
        ConfigurationSection spieler = daten.createSection("spieler");
        for (Map.Entry<UUID, Map<String, Integer>> entry : stand.entrySet()) {
            ConfigurationSection s = spieler.createSection(entry.getKey().toString() + ".stand");
            for (Map.Entry<String, Integer> kv : entry.getValue().entrySet()) {
                s.set(kv.getKey(), kv.getValue());
            }
        }
        for (Map.Entry<UUID, Set<String>> entry : abgeholt.entrySet()) {
            spieler.set(entry.getKey().toString() + ".abgeholt", new ArrayList<>(entry.getValue()));
        }
        try { daten.save(datei); } catch (IOException e) {
            plugin.getLogger().warning("Speichern fehlgeschlagen");
        }
    }

    public Collection<Stein> alle() { return steine.values(); }
    public Stein stein(String id) { return steine.get(id); }
    public int standVon(UUID wer, String art) { return stand.getOrDefault(wer, Collections.emptyMap()).getOrDefault(art, 0); }
    public boolean hatAbgeholt(UUID wer, String id) { return abgeholt.getOrDefault(wer, Collections.emptySet()).contains(id); }
    public boolean erreicht(UUID wer, Stein s) { return standVon(wer, s.art()) >= s.ziel(); }

    /**
     * Zaehlt Fortschritt und meldet zurueck, welche Meilensteine
     * durch diesen Schritt FERTIG geworden sind (vorher darunter,
     * jetzt erreicht). Nur solche, die noch nicht abgeholt sind.
     */
    public List<Stein> fortschritt(UUID wer, String art, int menge) {
        stand.computeIfAbsent(wer, k -> new ConcurrentHashMap<>()).merge(art, menge, Integer::sum);
        List<Stein> fertig = new ArrayList<>();
        for (Stein s : steine.values()) {
            if (s.art().equals(art) && erreicht(wer, s) && !hatAbgeholt(wer, s.id())) {
                fertig.add(s);
            }
        }
        schmutzig = true;
        return fertig;
    }

    /**
     * Baut den Belohnungsgegenstand: Material, Anzeigename, Lore und
     * die Verzauberungen. Verzauberungen werden ueber die Registry
     * geholt, NICHT ueber die alten Konstanten.
     */
    public ItemStack belohnung(Stein s) {
        ItemStack item = new ItemStack(s.item());
        item.editMeta(meta -> {
            meta.setDisplayName(s.name());
            meta.setLore(s.lore());
        });
        for (Map.Entry<String, Integer> e : s.zauber().entrySet()) {
            NamespacedKey key = NamespacedKey.minecraft(e.getKey().toLowerCase());
            Enchantment ench = Registry.ENCHANTMENT.get(key);
            if (ench == null) {
                plugin.getLogger().warning("Unbekannte Verzauberung '" + e.getKey() + "'");
                continue;
            }
            item.addUnsafeEnchantment(ench, e.getValue());
        }
        return item;
    }

    /**
     * Holt die Belohnung ab. Gibt null zurueck, wenn es den
     * Meilenstein nicht gibt, er noch nicht erreicht ist oder schon
     * abgeholt wurde. Sonst wird er ZUERST als abgehlt vermerkt und
     * gespeichert, DANN der Gegenstand zurueckgegeben.
     */
    public ItemStack abholen(UUID wer, String id) {
        Stein s = steine.get(id);
        if (s == null || !erreicht(wer, s) || hatAbgeholt(wer, id)) return null;
        abgeholt.computeIfAbsent(wer, k -> ConcurrentHashMap.newKeySet()).add(id);
        schmutzig = true;
        speichern(); // ZUERST speichern, DANN zurueckgeben, um Verdopplung bei Absturz zu vermeiden
        return belohnung(s);
    }
}
