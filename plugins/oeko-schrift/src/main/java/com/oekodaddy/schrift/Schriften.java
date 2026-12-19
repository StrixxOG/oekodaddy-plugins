package com.oekodaddy.schrift;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Platzhalter - wird vom Bauauftrag ersetzt. */
public final class Schriften {

    /** Eine benannte Schrift. */
    public record Schrift(String name, String welt, double x, double y, double z,
                          List<String> zeilen) { }

    private final JavaPlugin plugin;
    private final Map<String, Schrift> schriften = new ConcurrentHashMap<>();
    private final NamespacedKey keyName;      // "schrift_name"
    private volatile boolean schmutzig = false;

    private static final LegacyComponentSerializer AMPERSAND =
            LegacyComponentSerializer.legacyAmpersand();

    public Schriften(JavaPlugin plugin) {
        this.plugin = plugin;
        this.keyName = new NamespacedKey(plugin, "schrift_name");
    }

    public boolean gibtEs(String name) {
        return schriften.containsKey(name.toLowerCase());
    }

    public Collection<Schrift> alle() {
        return schriften.values();
    }

    public Schrift hole(String name) {
        return schriften.get(name.toLowerCase());
    }

    /** Legt eine neue Schrift an. false, wenn es den Namen schon gibt. */
    public boolean anlegen(String name, Location ort, String ersteZeile) {
        String k = name.toLowerCase();
        if (schriften.containsKey(k)) return false;
        List<String> z = new ArrayList<>();
        z.add(ersteZeile);
        schriften.put(k, new Schrift(name, ort.getWorld().getName(),
                ort.getX(), ort.getY(), ort.getZ(), z));
        schmutzig = true;
        zeichnen(k);
        return true;
    }

    public boolean entfernen(String name) {
        String k = name.toLowerCase();
        Schrift s = schriften.remove(k);
        if (s == null) return false;
        loeschenInWelt(s);
        schmutzig = true;
        return true;
    }

    public boolean zeileAnhaengen(String name, String text) {
        Schrift s = hole(name);
        if (s == null) return false;
        s.zeilen().add(text);
        schmutzig = true;
        zeichnen(name.toLowerCase());
        return true;
    }

    /** Zeilennummer ist 1-basiert, so wie der Spieler sie sieht. */
    public boolean zeileSetzen(String name, int nr, String text) {
        Schrift s = hole(name);
        if (s == null || nr < 1 || nr > s.zeilen().size()) return false;
        s.zeilen().set(nr - 1, text);
        schmutzig = true;
        zeichnen(name.toLowerCase());
        return true;
    }

    public boolean zeileEntfernen(String name, int nr) {
        Schrift s = hole(name);
        if (s == null || nr < 1 || nr > s.zeilen().size()) return false;
        s.zeilen().remove(nr - 1);
        schmutzig = true;
        zeichnen(name.toLowerCase());
        return true;
    }

    public boolean verschieben(String name, Location ort) {
        Schrift s = hole(name);
        if (s == null) return false;
        loeschenInWelt(s);
        schriften.put(name.toLowerCase(), new Schrift(s.name(),
                ort.getWorld().getName(), ort.getX(), ort.getY(), ort.getZ(),
                s.zeilen()));
        schmutzig = true;
        zeichnen(name.toLowerCase());
        return true;
    }

    /** Platzhalter ersetzen. Ohne Spieler bleiben die spielerbezogenen leer. */
    private String fuellen(String roh) {
        return roh
            .replace("%online%", String.valueOf(Bukkit.getOnlinePlayers().size()))
            .replace("%max%", String.valueOf(Bukkit.getMaxPlayers()));
    }

    private Location ortVon(Schrift s) {
        World w = Bukkit.getWorld(s.welt());
        return w == null ? null : new Location(w, s.x(), s.y(), s.z());
    }

    /** Entfernt das Wesen zu dieser Schrift, falls vorhanden. */
    private void loeschenInWelt(Schrift s) {
        Location ort = ortVon(s);
        if (ort == null) return;
        if (!ort.getWorld().isChunkLoaded(ort.getBlockX() >> 4, ort.getBlockZ() >> 4)) return;
        for (Entity e : ort.getWorld().getNearbyEntities(ort, 3, 3, 3)) {
            String n = e.getPersistentDataContainer()
                        .get(keyName, PersistentDataType.STRING);
            if (n != null && n.equalsIgnoreCase(s.name())) e.remove();
        }
    }

    /**
     * Zeichnet eine Schrift neu. Das alte Wesen wird vorher entfernt -
     * sonst stapeln sich mit jedem Neuzeichnen weitere uebereinander.
     */
    public void zeichnen(String name) {
        Schrift s = hole(name);
        if (s == null) return;
        Location ort = ortVon(s);
        if (ort == null) return;
        if (!ort.getWorld().isChunkLoaded(ort.getBlockX() >> 4, ort.getBlockZ() >> 4)) return;
        loeschenInWelt(s);
        if (s.zeilen().isEmpty()) return;

        Component text = Component.empty();
        boolean erste = true;
        for (String z : s.zeilen()) {
            if (!erste) text = text.append(Component.newline());
            text = text.append(AMPERSAND.deserialize(fuellen(z)));
            erste = false;
        }
        TextDisplay t = ort.getWorld().spawn(ort, TextDisplay.class);
        t.text(text);
        t.setBillboard(Display.Billboard.CENTER);
        t.setBackgroundColor(Color.fromARGB(120, 0, 0, 0));
        t.setShadowed(true);
        t.setPersistent(true);
        t.getPersistentDataContainer().set(keyName, PersistentDataType.STRING, s.name());
    }

    /** Alle neu zeichnen - nach dem Start und fuer die Platzhalter. */
    public void alleZeichnen() {
        for (String k : schriften.keySet()) zeichnen(k);
    }

    private File datei() { return new File(plugin.getDataFolder(), "schriften.yml"); }

    public void speichern() {
        if (!schmutzig) return;
        plugin.getDataFolder().mkdirs();
        YamlConfiguration y = new YamlConfiguration();
        y.options().pathSeparator('/');
        for (Schrift s : schriften.values()) {
            String w = "schriften/" + s.name();
            y.set(w + "/welt", s.welt());
            y.set(w + "/x", s.x());
            y.set(w + "/y", s.y());
            y.set(w + "/z", s.z());
            y.set(w + "/zeilen", new ArrayList<>(s.zeilen()));
        }
        try {
            y.save(datei());
            schmutzig = false;
        } catch (IOException ex) {
            plugin.getLogger().warning("schriften.yml nicht schreibbar: " + ex.getMessage());
        }
    }

    public void laden() {
        schriften.clear();
        File f = datei();
        if (!f.exists()) return;
        YamlConfiguration y = new YamlConfiguration();
        y.options().pathSeparator('/');
        try {
            y.load(f);
        } catch (Exception ex) {
            plugin.getLogger().warning("schriften.yml nicht lesbar: " + ex.getMessage());
            return;
        }
        ConfigurationSection sec = y.getConfigurationSection("schriften");
        if (sec == null) return;
        for (String name : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(name);
            if (s == null) continue;
            schriften.put(name.toLowerCase(), new Schrift(name,
                    s.getString("welt", "world"),
                    s.getDouble("x"), s.getDouble("y"), s.getDouble("z"),
                    new ArrayList<>(s.getStringList("zeilen"))));
        }
        plugin.getLogger().info(schriften.size() + " Schriften geladen.");
    }
}
