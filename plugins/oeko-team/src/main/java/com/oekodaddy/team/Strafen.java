package com.oekodaddy.team;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class Strafen {

    /** bis == 0 heisst dauerhaft. */
    public record Bann(UUID wen, String name, String von, String grund,
                       long zeit, long bis) { }

    private final JavaPlugin plugin;
    private final File datei;
    private final Map<UUID, Bann> baenne = new ConcurrentHashMap<>();

    public Strafen(JavaPlugin plugin) {
        this.plugin = plugin;
        this.datei = new File(plugin.getDataFolder(), "baenne.yml");
    }

    public void laden() {
        baenne.clear();
        if (!datei.exists()) return;
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(datei);
        cfg.options().pathSeparator('/');
        for (String schluessel : cfg.getKeys(false)) {
            try {
                UUID id = UUID.fromString(schluessel);
                baenne.put(id, new Bann(id,
                        cfg.getString(schluessel + "/name", "?"),
                        cfg.getString(schluessel + "/von", "?"),
                        cfg.getString(schluessel + "/grund", "?"),
                        cfg.getLong(schluessel + "/zeit", 0L),
                        cfg.getLong(schluessel + "/bis", 0L)));
            } catch (IllegalArgumentException ex) {
                // kein gueltiger Schluessel - ueberspringen, nicht abstuerzen
            }
        }
    }

    public void speichern() {
        FileConfiguration cfg = new YamlConfiguration();
        cfg.options().pathSeparator('/');
        for (Bann b : baenne.values()) {
            String s = b.wen().toString();
            cfg.set(s + "/name", b.name());
            cfg.set(s + "/von", b.von());
            cfg.set(s + "/grund", b.grund());
            cfg.set(s + "/zeit", b.zeit());
            cfg.set(s + "/bis", b.bis());
        }
        try {
            if (!plugin.getDataFolder().exists()) plugin.getDataFolder().mkdirs();
            cfg.save(datei);
        } catch (IOException ex) {
            plugin.getLogger().warning("baenne.yml nicht geschrieben: " + ex.getMessage());
        }
    }

    /**
     * Der gueltige Bann oder null. Abgelaufene werden hier
     * uebersprungen, aber NICHT geloescht - die Nachweiskette bleibt.
     */
    public Bann aktiv(UUID wen) {
        Bann b = baenne.get(wen);
        if (b == null) return null;
        if (b.bis() != 0L && System.currentTimeMillis() > b.bis()) return null;
        return b;
    }

    public void setzen(Bann b) {
        baenne.put(b.wen(), b);
        speichern();        // sofort, ein Absturz darf keinen Bann verschlucken
    }

    public boolean aufheben(UUID wen) {
        if (baenne.remove(wen) == null) return false;
        speichern();
        return true;
    }

    /** Nur die gueltigen, neueste zuerst. */
    public List<Bann> alle() {
        List<Bann> aus = new ArrayList<>();
        for (Bann b : baenne.values()) {
            if (aktiv(b.wen()) != null) aus.add(b);
        }
        aus.sort(Comparator.comparingLong(Bann::zeit).reversed());
        return aus;
    }
}
