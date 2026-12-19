package com.oekodaddy.garten;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Gartengeraet {

    /** Was ein Geraet kostet und wie stark es wirkt. */
    public record Geraet(String id, Material stoff, String name,
                         double preis, int wert, int modell, List<String> text) { }

    private final JavaPlugin plugin;
    private final NamespacedKey keyArt;      // "geraet"
    private final NamespacedKey keyRest;     // "fuellungen"
    private final Map<String, Geraet> geraete = new LinkedHashMap<>();

    public Gartengeraet(JavaPlugin plugin) {
        this.plugin = plugin;
        this.keyArt = new NamespacedKey(plugin, "geraet");
        this.keyRest = new NamespacedKey(plugin, "fuellungen");
        laden();
    }

    /**
     * Liest die Geraete aus der config unter "geraete". Fehlt ein
     * Eintrag, gilt die eingebaute Vorgabe - so laeuft das Plugin auch
     * mit einer alten Konfigurationsdatei weiter.
     */
    private void laden() {
        eintragen("giesskanne", Material.BUCKET, "§bGießkanne", 2500.0, 10, 1101,
                  "Rechtsklick auf eine Pflanze", "Verkürzt die Reifezeit");
        eintragen("sprinkler", Material.OBSERVER, "§bSprinkler", 12000.0, 8, 1102,
                  "Hinstellen und stehen lassen", "Gießt von selbst im Umkreis");
        eintragen("booster", Material.GLOWSTONE_DUST, "§6Wachstumsbooster", 5000.0, 15, 1103,
                  "Einmal benutzen", "Alles wächst eine Zeit lang schneller");
        eintragen("haustier", Material.RABBIT_FOOT, "§dGartenhase", 20000.0, 5, 1104,
                  "Rechtsklick ruft ihn herbei", "Er folgt dir und bringt einen Bonus");
    }

    private void eintragen(String id, Material stoff, String name,
                           double preis, int wert, int modell, String... zeilen) {
        String pfad = "geraete." + id + ".";
        double p = plugin.getConfig().getDouble(pfad + "preis", preis);
        int w = plugin.getConfig().getInt(pfad + "wert", wert);
        int m = plugin.getConfig().getInt(pfad + "modell", modell);
        List<String> text = new ArrayList<>();
        for (String z : zeilen) text.add("§7" + z);
        geraete.put(id, new Geraet(id, stoff, name, p, w, m, text));
    }

    public Geraet geraet(String id) { return geraete.get(id); }

    public Collection<Geraet> alle() { return geraete.values(); }

    public ItemStack bauen(Geraet g, int anzahl) {
        ItemStack it = new ItemStack(g.stoff(), Math.max(1, anzahl));
        ItemMeta m = it.getItemMeta();
        if (m == null) return it;
        m.setDisplayName(g.name());
        List<String> lore = new ArrayList<>(g.text());
        if (g.id().equals("giesskanne")) {
            lore.add("§8Füllungen: §f" + g.wert());
        }
        m.setLore(lore);
        if (g.modell() > 0) {
            m.setCustomModelData(g.modell());
        }
        m.getPersistentDataContainer().set(keyArt, PersistentDataType.STRING, g.id());
        if (g.id().equals("giesskanne")) {
            m.getPersistentDataContainer().set(keyRest, PersistentDataType.INTEGER, g.wert());
        }
        it.setItemMeta(m);
        return it;
    }

    /** Welches Geraet ist das - oder null, wenn es keines ist. */
    public String artVon(ItemStack it) {
        if (it == null || it.getType() == Material.AIR) return null;
        ItemMeta m = it.getItemMeta();
        if (m == null) return null;
        return m.getPersistentDataContainer().get(keyArt, PersistentDataType.STRING);
    }

    public int fuellungen(ItemStack it) {
        if (it == null) return 0;
        ItemMeta m = it.getItemMeta();
        if (m == null) return 0;
        Integer r = m.getPersistentDataContainer().get(keyRest, PersistentDataType.INTEGER);
        return r == null ? 0 : r;
    }

    /**
     * Verbraucht eine Fuellung. Gibt zurueck, wie viele noch da sind.
     * Bei null wird der Gegenstand vom Aufrufer entfernt.
     */
    public int verbrauchen(ItemStack it) {
        int rest = fuellungen(it) - 1;
        ItemMeta m = it.getItemMeta();
        if (m == null) return 0;
        if (rest <= 0) {
            m.getPersistentDataContainer().set(keyRest, PersistentDataType.INTEGER, 0);
        } else {
            m.getPersistentDataContainer().set(keyRest, PersistentDataType.INTEGER, rest);
            List<String> lore = m.getLore();
            if (lore != null && !lore.isEmpty()) {
                lore.set(lore.size() - 1, "§8Füllungen: §f" + rest);
                m.setLore(lore);
            }
        }
        it.setItemMeta(m);
        return Math.max(0, rest);
    }
}
