package com.oekodaddy.garten;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.UUID;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public final class Parzellen implements Listener {

    /** Eine vergebene Parzelle. */
    public record Parzelle(int gx, int gz, UUID besitzer, String name, long seit) { }

    private final JavaPlugin plugin;
    private final Map<String, Parzelle> nachOrt = new ConcurrentHashMap<>();   // "gx:gz"
    private final Map<UUID, String> nachSpieler = new ConcurrentHashMap<>();   // UUID -> "gx:gz"
    private volatile boolean schmutzig = false;

    public Parzellen(JavaPlugin plugin) { this.plugin = plugin; }

    // RASTER - dieselbe Rechnung wie im Generator

    private int feld()    { return plugin.getConfig().getInt("parzelle-groesse", 24); }
    private int weg()     { return plugin.getConfig().getInt("parzelle-weg", 4); }
    private int hoehe()   { return plugin.getConfig().getInt("parzelle-hoehe", 63); }
    private int periode() { return feld() + weg(); }

    private static String schluessel(int gx, int gz) { return gx + ":" + gz; }

    /** Rasterkoordinate aus einer Weltkoordinate. floorDiv, damit es
        auch im Negativen stimmt. */
    private int raster(int weltKoordinate) {
        return Math.floorDiv(weltKoordinate, periode());
    }

    /** true, wenn der Punkt auf dem Weg liegt und zu keiner Parzelle gehoert. */
    private boolean aufWeg(int x, int z) {
        return Math.floorMod(x, periode()) >= feld()
            || Math.floorMod(z, periode()) >= feld();
    }

    public boolean inGartenwelt(Location l) {
        if (l == null || l.getWorld() == null) return false;
        return l.getWorld().getName().equalsIgnoreCase(
               plugin.getConfig().getString("welt", "garten"));
    }

    // ZUWEISEN

    /** Die Parzelle des Spielers, oder null. */
    public Parzelle meine(UUID spieler) {
        String k = nachSpieler.get(spieler);
        return k == null ? null : nachOrt.get(k);
    }

    /**
     * Gibt dem Spieler eine Parzelle - die bereits vergebene, oder die
     * naechste freie. Gesucht wird in einer Spirale um den Ursprung,
     * damit die Gaeten beieinander liegen und niemand allein am Rand sitzt.
     */
    public Parzelle zuweisen(UUID spieler, String name) {
        Parzelle da = meine(spieler);
        if (da != null) return da;
        int gx = 0, gz = 0, dx = 0, dz = -1;
        int grenze = plugin.getConfig().getInt("parzellen-suchweite", 64);
        for (int i = 0; i < grenze * grenze; i++) {
            if (!nachOrt.containsKey(schluessel(gx, gz))) {
                Parzelle p = new Parzelle(gx, gz, spieler, name, System.currentTimeMillis());
                nachOrt.put(schluessel(gx, gz), p);
                nachSpieler.put(spieler, schluessel(gx, gz));
                schmutzig = true;
                return p;
            }
            // Spirale weiterdrehen
            if (gx == gz || (gx < 0 && gx == -gz) || (gx > 0 && gx == 1 - gz)) {
                int t = dx; dx = -dz; dz = t;
            }
            gx += dx; gz += dz;
        }
        return null;
    }

    /** Mitte einer Parzelle, zum Teleportieren. */
    public Location mitte(Parzelle p, World w) {
        double m = feld() / 2.0;
        return new Location(w, p.gx() * periode() + m, hoehe() + 1,
                            p.gz() * periode() + m);
    }

    /** Wem gehoert die Parzelle an dieser Stelle? null = frei oder Weg. */
    public Parzelle an(Location l) {
        if (!inGartenwelt(l)) return null;
        if (aufWeg(l.getBlockX(), l.getBlockZ())) return null;
        return nachOrt.get(schluessel(raster(l.getBlockX()), raster(l.getBlockZ())));
    }

    /**
     * Pflanzen erkennt man daran, dass sie wachsen koennen. Das deckt
     * Weizen, Karotten, Kartoffeln, Rote Bete, Beerenbusch und die
     * Kuerbis- und Melonenranken ab - also genau das, was im Garten
     * ueberhaupt gesetzt wird.
     */
    private static boolean istPflanze(Block b) {
        if (b == null) return false;
        if (b.getBlockData() instanceof Ageable) return true;
        Material m = b.getType();
        return m == Material.PUMPKIN || m == Material.MELON;
    }

    /**
     * Ist das ein Sprinkler von uns? Erkannt wird am Vermerk im
     * Gegenstand, nicht am Material - sonst waere jeder Observer einer.
     */
    private boolean istSprinklerItem(ItemStack it) {
        if (it == null || it.getType() == Material.AIR) return false;
        ItemMeta m = it.getItemMeta();
        if (m == null) return false;
        String art = m.getPersistentDataContainer().get(
                new NamespacedKey(plugin, "geraet"), PersistentDataType.STRING);
        return "sprinkler".equals(art);
    }

    /** Steht hier ein aufgestellter Sprinkler? */
    private boolean istSprinklerBlock(Block b) {
        long w = ((long) (b.getY()) + 2048L) << 8 | ((b.getX() & 15L) << 4) | (b.getZ() & 15L);
        long[] a = b.getChunk().getPersistentDataContainer().getOrDefault(
                new NamespacedKey(plugin, "sprinkler"),
                PersistentDataType.LONG_ARRAY, new long[0]);
        for (long v : a) {
            if (v == w) return true;
        }
        return false;
    }

    // SCHUTZ

    public boolean darfBauen(Player p, Location l) {
        if (p.hasPermission("oeko.admin")) return true;
        if (!inGartenwelt(l)) return true;
        if (aufWeg(l.getBlockX(), l.getBlockZ())) return false;   // Wege sind tabu
        Parzelle pz = an(l);
        if (pz == null) return false;              // freie Parzelle: erst zuweisen lassen
        return pz.besitzer().equals(p.getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void aufAbbau(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (p.hasPermission("oeko.admin")) return;
        if (!inGartenwelt(e.getBlock().getLocation())) return;
        if (!darfBauen(p, e.getBlock().getLocation())) {
            e.setCancelled(true);
            p.sendMessage("§cDas ist nicht dein Garten. §7Mit §f/garten home§7 kommst du zu deinem.");
            return;
        }
        if (!istPflanze(e.getBlock()) && !istSprinklerBlock(e.getBlock())) {
            e.setCancelled(true);
            p.sendMessage("§cIm Garten wird nur angebaut, nicht gebaut.");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void aufAufbau(BlockPlaceEvent e) {
        Player p = e.getPlayer();
        if (p.hasPermission("oeko.admin")) return;
        if (!inGartenwelt(e.getBlock().getLocation())) return;
        if (istSprinklerItem(e.getItemInHand())) {
            // Der Sprinkler ist zum Hinstellen gedacht. Nur auf der
            // eigenen Parzelle.
            if (!darfBauen(p, e.getBlock().getLocation())) {
                e.setCancelled(true);
                p.sendMessage("§cDas ist nicht dein Garten. §7Mit §f/garten home§7 kommst du zu deinem.");
            }
            return;
        }
        // Gepflanzt wird per Rechtsklick auf Ackerboden, nicht durch
        // Hinstellen von Bloecken.
        e.setCancelled(true);
        p.sendMessage("§cIm Garten wird nur angebaut, nicht gebaut.");
    }

    @EventHandler(ignoreCancelled = true)
    public void aufBenutzen(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getClickedBlock() == null) return;
        if (!darfBauen(e.getPlayer(), e.getClickedBlock().getLocation())) {
            e.setCancelled(true);
        }
    }

    // SPEICHERN / LADEN

    public void speichern() {
        if (!schmutzig) return;
        schmutzig = false;
        File datei = new File(plugin.getDataFolder(), "parzellen.yml");
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(datei);
        ConfigurationSection parzellenSection = cfg.createSection("parzellen");
        for (Map.Entry<String, Parzelle> entry : nachOrt.entrySet()) {
            Parzelle p = entry.getValue();
            String key = entry.getKey().replace(":", "_");
            ConfigurationSection parzelleSection = parzellenSection.createSection(key);
            parzelleSection.set("gx", p.gx());
            parzelleSection.set("gz", p.gz());
            parzelleSection.set("besitzer", p.besitzer().toString());
            parzelleSection.set("name", p.name());
            parzelleSection.set("seit", p.seit());
        }
        try {
            plugin.getDataFolder().mkdirs();
            cfg.save(datei);
        } catch (IOException ex) {
            ex.printStackTrace();
        }
    }

    public void laden() {
        File datei = new File(plugin.getDataFolder(), "parzellen.yml");
        if (!datei.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(datei);
        ConfigurationSection parzellenSection = cfg.getConfigurationSection("parzellen");
        if (parzellenSection == null) return;
        for (String key : parzellenSection.getKeys(false)) {
            String[] parts = key.split("_");
            if (parts.length != 2) continue;
            int gx = Integer.parseInt(parts[0]);
            int gz = Integer.parseInt(parts[1]);
            ConfigurationSection parzelleSection = parzellenSection.getConfigurationSection(key);
            if (parzelleSection == null) continue;
            int gxValue = parzelleSection.getInt("gx");
            int gzValue = parzelleSection.getInt("gz");
            String besitzerString = parzelleSection.getString("besitzer");
            UUID besitzer = null;
            try {
                besitzer = UUID.fromString(besitzerString);
            } catch (Exception ex) {
                continue;
            }
            String name = parzelleSection.getString("name");
            long seit = parzelleSection.getLong("seit");
            Parzelle p = new Parzelle(gxValue, gzValue, besitzer, name, seit);
            nachOrt.put(schluessel(gxValue, gzValue), p);
            nachSpieler.put(besitzer, schluessel(gxValue, gzValue));
        }
    }

    public int anzahl() { return nachOrt.size(); }
}
