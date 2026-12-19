package com.oekodaddy.garten;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.*;

public final class Gartenware {

    // Zwei records als oeffentliche Datentraeger:
    public record Sorte(String id, String name, String seltenheit, int zeit,
                        double wert, double preis, int gewicht,
                        Material block, Material symbol, int modell) { }

    public record Mutation(String id, String name, String farbe, double faktor,
                           String bedingung, double chance) { }

    private final JavaPlugin plugin;
    private final Map<String, Sorte> sorten = new LinkedHashMap<>();
    private final List<Mutation> mutationen = new ArrayList<>();
    private final NamespacedKey keySorte;      // "sorte"
    private final NamespacedKey keyMutation;   // "mutation"
    private final NamespacedKey keyGewicht;    // "gewicht"
    private final NamespacedKey keyWert;       // "wert"

    public Gartenware(JavaPlugin plugin) {
        this.plugin = plugin;
        this.keySorte = new NamespacedKey(plugin, "sorte");
        this.keyMutation = new NamespacedKey(plugin, "mutation");
        this.keyGewicht = new NamespacedKey(plugin, "gewicht");
        this.keyWert = new NamespacedKey(plugin, "wert");
        laden();
    }

    private void laden() {
        ConfigurationSection config = plugin.getConfig();
        ConfigurationSection sortenSection = config.getConfigurationSection("sorten");
        if (sortenSection != null) {
            for (String id : sortenSection.getKeys(false)) {
                try {
                    ConfigurationSection sorteConfig = sortenSection.getConfigurationSection(id);
                    String name = sorteConfig.getString("name", "");
                    String seltenheit = sorteConfig.getString("seltenheit", "");
                    int zeit = sorteConfig.getInt("zeit", 0);
                    double wert = sorteConfig.getDouble("wert", 0.0);
                    double preis = sorteConfig.getDouble("preis", 0.0);
                    int gewicht = sorteConfig.getInt("gewicht", 0);
                    String blockName = sorteConfig.getString("block", "");
                    String symbolName = sorteConfig.getString("symbol", "");
                    Material block = Material.matchMaterial(blockName);
                    Material symbol = Material.matchMaterial(symbolName);
                    // 0 heisst: kein eigenes Modell, das Item sieht aus wie sonst auch.
                    int modell = sorteConfig.getInt("modell", 0);
                    if (block == null || symbol == null) {
                        plugin.getLogger().warning("Ungueltiges Material in Sorte " + id);
                        continue;
                    }
                    sorten.put(id, new Sorte(id, name, seltenheit, zeit, wert, preis, gewicht, block, symbol, modell));
                } catch (Exception e) {
                    plugin.getLogger().warning("Fehler beim Laden der Sorte " + id + ": " + e.getMessage());
                }
            }
        }

        ConfigurationSection mutationenSection = config.getConfigurationSection("mutationen");
        if (mutationenSection != null) {
            for (String id : mutationenSection.getKeys(false)) {
                try {
                    ConfigurationSection mutationConfig = mutationenSection.getConfigurationSection(id);
                    String name = mutationConfig.getString("name", "");
                    String farbe = mutationConfig.getString("farbe", "");
                    double faktor = mutationConfig.getDouble("faktor", 0.0);
                    String bedingung = mutationConfig.getString("bedingung", "");
                    double chance = mutationConfig.getDouble("chance", 0.0);
                    mutationen.add(new Mutation(id, name, farbe, faktor, bedingung, chance));
                } catch (Exception e) {
                    plugin.getLogger().warning("Fehler beim Laden der Mutation " + id + ": " + e.getMessage());
                }
            }
        }

        plugin.getLogger().info("Gartenware: " + sorten.size() + " Sorten, " + mutationen.size() + " Mutationen geladen.");
    }

    public Sorte sorte(String id) {
        return sorten.get(id);
    }

    public Collection<Sorte> alleSorten() {
        return sorten.values();
    }

    public List<Mutation> alleMutationen() {
        return mutationen;
    }

    public Sorte zufallsSorte(Random r) {
        int totalWeight = sorten.values().stream().mapToInt(Sorte::gewicht).sum();
        if (totalWeight == 0) return null;
        int randomWeight = r.nextInt(totalWeight);
        int currentWeight = 0;
        for (Sorte sorte : sorten.values()) {
            currentWeight += sorte.gewicht();
            if (randomWeight < currentWeight) {
                return sorte;
            }
        }
        return null;
    }

    public ItemStack samen(Sorte s, int anzahl) {
        ItemStack it = new ItemStack(s.symbol(), anzahl);
        ItemMeta m = it.getItemMeta();
        if (m == null) return it;
        m.setDisplayName("§a" + s.name() + "-Samen");
        List<String> lore = new ArrayList<>();
        lore.add("§7Seltenheit: §f" + s.seltenheit());
        lore.add("§7Wachstum: §f" + s.zeit() + " Minuten");
        lore.add("§7Grundwert: §f" + String.format("%,.0f", s.wert()) + " Sprossen");
        lore.add("§8Auf Ackerboden setzen");
        m.setLore(lore);
        m.getPersistentDataContainer().set(keySorte, PersistentDataType.STRING, s.id());
        if (s.modell() > 0) {
            m.setCustomModelData(s.modell());
        }
        it.setItemMeta(m);
        return it;
    }

    /**
     * Die Sorte eines SAATGUT-Items. Ernte zaehlt ausdruecklich nicht: sie
     * traegt denselben Sortenvermerk, hat aber zusaetzlich einen Wert
     * eingetragen. Ohne diese Unterscheidung liesse sich eine geerntete
     * Karotte wieder einpflanzen.
     */
    public Sorte sorteVonItem(ItemStack it) {
        if (it == null || it.getType() == Material.AIR) return null;
        ItemMeta m = it.getItemMeta();
        if (m == null) return null;
        if (m.getPersistentDataContainer().has(keyWert, PersistentDataType.DOUBLE)) {
            return null;        // das ist Ernte, kein Saatgut
        }
        String id = m.getPersistentDataContainer().get(keySorte, PersistentDataType.STRING);
        return id != null ? sorte(id) : null;
    }

    public ItemStack ernte(Sorte s, Mutation mut, double gewicht, double wert) {
        ItemStack it = new ItemStack(s.symbol());
        ItemMeta m = it.getItemMeta();
        if (m == null) return it;
        String displayName = mut != null ? mut.farbe() + mut.name() + " " + s.name() : "§f" + s.name();
        m.setDisplayName(displayName);
        List<String> lore = new ArrayList<>();
        lore.add("§7Gewicht: §f" + String.format("%.2f", gewicht) + " kg");
        if (mut != null) {
            lore.add("§7Mutation: " + mut.farbe() + mut.name() + " §7(x" + String.format("%.1f", mut.faktor()) + ")");
        }
        lore.add("§7Wert: §a" + String.format("%,.0f", wert) + " Sprossen");
        lore.add("§8Mit /garten verkaufen zu Geld machen");
        m.setLore(lore);
        m.getPersistentDataContainer().set(keySorte, PersistentDataType.STRING, s.id());
        m.getPersistentDataContainer().set(keyMutation, PersistentDataType.STRING, mut != null ? mut.id() : "");
        m.getPersistentDataContainer().set(keyGewicht, PersistentDataType.DOUBLE, gewicht);
        m.getPersistentDataContainer().set(keyWert, PersistentDataType.DOUBLE, wert);
        if (s.modell() > 0) {
            m.setCustomModelData(s.modell());
        }
        it.setItemMeta(m);
        return it;
    }

    public double wertVonItem(ItemStack it) {
        if (it == null || it.getType() == Material.AIR) return 0.0;
        ItemMeta m = it.getItemMeta();
        if (m == null) return 0.0;
        Double wert = m.getPersistentDataContainer().get(keyWert, PersistentDataType.DOUBLE);
        return wert != null ? wert : 0.0;
    }

    public boolean istErnte(ItemStack it) {
        if (it == null || it.getType() == Material.AIR) return false;
        ItemMeta m = it.getItemMeta();
        if (m == null) return false;
        return m.getPersistentDataContainer().has(keyWert, PersistentDataType.DOUBLE);
    }

    public double zufallsGewicht(Random r) {
        double min = plugin.getConfig().getDouble("gewicht-min", 0.65);
        double max = plugin.getConfig().getDouble("gewicht-max", 1.45);
        double gewicht = min + (max - min) * r.nextDouble();
        double prachtexemplarChance = plugin.getConfig().getDouble("prachtexemplar-chance", 3.0);
        double prachtexemplarFaktor = plugin.getConfig().getDouble("prachtexemplar-faktor", 2.5);
        if (r.nextDouble() * 100 < prachtexemplarChance) {
            gewicht *= prachtexemplarFaktor;
        }
        return gewicht;
    }

    public Mutation wuerfleMutation(Random r, boolean regen, boolean gewitter,
                                  boolean schnee, boolean nacht) {
        Mutation bestMutation = null;
        for (Mutation mut : mutationen) {
            boolean conditionMet = switch (mut.bedingung()) {
                case "immer" -> true;
                case "regen" -> regen;
                case "gewitter" -> gewitter;
                case "schnee" -> schnee;
                case "nacht" -> nacht;
                case "tag" -> !nacht;
                default -> false;
            };
            if (conditionMet && r.nextDouble() * 100 < mut.chance()) {
                if (bestMutation == null || mut.faktor() > bestMutation.faktor()) {
                    bestMutation = mut;
                }
            }
        }
        return bestMutation;
    }
}
