package com.oekodaddy.titel;

import com.oekodaddy.api.Wirtschaft;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class Titelliste {

    public record Eintrag(String id, String text, double preis, Material item, String recht) { }

    private final JavaPlugin plugin;
    private final Wirtschaft wirtschaft;
    private final Map<String, Eintrag> katalog = new LinkedHashMap<>();
    private final Map<UUID, Set<String>> besitz = new ConcurrentHashMap<>();
    private final Map<UUID, String> getragen = new ConcurrentHashMap<>();
    private volatile boolean schmutzig = false;
    private File datei;
    private YamlConfiguration daten;

    public Titelliste(JavaPlugin plugin, Wirtschaft wirtschaft) {
        this.plugin = plugin;
        this.wirtschaft = wirtschaft;
        katalogLaden();
        datenLaden();
    }

    private void katalogLaden() {
        var section = plugin.getConfig().getConfigurationSection("titel");
        if (section == null) return;
        for (String key : section.getKeys(false)) {
            String text = section.getString(key + ".text", "");
            double preis = section.getDouble(key + ".preis", 0.0);
            String matStr = section.getString(key + ".item", "PAPER");
            Material mat = Material.matchMaterial(matStr);
            if (mat == null) {
                plugin.getLogger().warning("Unbekanntes Material '" + matStr + "' fuer Titel '" + key + "'.");
                mat = Material.PAPER;
            }
            String recht = section.getString(key + ".recht");
            katalog.put(key, new Eintrag(key, text, preis, mat, recht));
        }
        plugin.getLogger().info("Katalog geladen: " + katalog.size() + " Titel.");
    }

    private void datenLaden() {
        datei = new File(plugin.getDataFolder(), "titel.yml");
        daten = YamlConfiguration.loadConfiguration(datei);
        var section = daten.getConfigurationSection("spieler");
        if (section == null) return;
        for (String key : section.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                List<String> besitzList = section.getStringList(key + ".besitz");
                if (!besitzList.isEmpty()) {
                    besitz.put(uuid, new java.util.HashSet<>(besitzList));
                }
                String getragenId = section.getString(key + ".getragen");
                if (getragenId != null) {
                    getragen.put(uuid, getragenId);
                }
            } catch (IllegalArgumentException ignored) {
                // Unlesbare UUID ueberspringen
            }
        }
    }

    public void speichern() {
        if (!schmutzig) return;
        schmutzig = false;
        try {
            daten.set("spieler", null);
            var section = daten.createSection("spieler");
            for (var entry : besitz.entrySet()) {
                section.set(entry.getKey().toString() + ".besitz", new ArrayList<>(entry.getValue()));
            }
            for (var entry : getragen.entrySet()) {
                section.set(entry.getKey().toString() + ".getragen", entry.getValue());
            }
            daten.save(datei);
        } catch (IOException e) {
            plugin.getLogger().severe("Fehler beim Speichern: " + e.getMessage());
        }
    }

    public Collection<Eintrag> alle() { return katalog.values(); }
    public Eintrag eintrag(String id) { return katalog.get(id); }
    public boolean besitzt(UUID wer, String id) { return besitz.getOrDefault(wer, Set.of()).contains(id); }
    public String getragenVon(UUID wer) { return getragen.get(wer); }

    public boolean darf(Player p, Eintrag e) {
        // Ohne 'recht' ist der Titel immer verfuegbar
        if (e.recht() == null || e.recht().isEmpty()) return true;
        return p.hasPermission(e.recht());
    }

    public String kaufen(Player p, String id) {
        Eintrag e = katalog.get(id);
        if (e == null) return "Titel nicht gefunden.";
        if (!darf(p, e)) return "Rechte fehlen.";
        if (besitzt(p.getUniqueId(), id)) return "Bereits im Besitz.";
        if (wirtschaft != null) {
            if (wirtschaft.stand(p.getUniqueId()) < e.preis()) return "Nicht genug Geld.";
            if (!wirtschaft.abbuchen(p.getUniqueId(), e.preis(), "Titelkauf")) return "Zahlung fehlgeschlagen.";
        }
        besitz.computeIfAbsent(p.getUniqueId(), k -> ConcurrentHashMap.newKeySet()).add(id);
        speichern();
        return null;
    }

    public boolean tragen(UUID wer, String id) {
        if (id == null) {
            getragen.put(wer, null);
            speichern();
            return true;
        }
        if (!besitzt(wer, id)) return false;
        getragen.put(wer, id);
        speichern();
        return true;
    }

    public String textVon(UUID wer) {
        String id = getragen.get(wer);
        if (id == null) return "";
        Eintrag e = katalog.get(id);
        return e != null ? e.text() : "";
    }
}
