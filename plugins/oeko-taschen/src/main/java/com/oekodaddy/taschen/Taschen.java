package com.oekodaddy.taschen;

import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

public final class Taschen {

    private final JavaPlugin plugin;

    public Taschen(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Zu welcher Gruppe diese Welt gehoert. Welten, die in der
     * Konfiguration unter gruppen.<name> stehen, bilden je eine eigene
     * Gruppe; alles andere landet in "standard".
     */
    public String gruppeVon(World w) {
        if (w == null) return "standard";
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("gruppen");
        if (sec != null) {
            for (String g : sec.getKeys(false)) {
                for (String welt : sec.getStringList(g)) {
                    if (welt.equalsIgnoreCase(w.getName())) return g;
                }
            }
        }
        return "standard";
    }

    private File datei(UUID wer, String gruppe) {
        File ordner = new File(plugin.getDataFolder(), "taschen/" + gruppe);
        if (!ordner.exists()) ordner.mkdirs();
        return new File(ordner, wer.toString() + ".yml");
    }

    /**
     * Schreibt den gesamten Stand des Spielers weg. Gibt false
     * zurueck, wenn das Schreiben scheitert - dann darf der Aufrufer
     * das Inventar NICHT leeren.
     */
    public boolean sichern(Player p, String gruppe) {
        YamlConfiguration y = new YamlConfiguration();
        y.set("inhalt", p.getInventory().getContents());
        y.set("ruestung", p.getInventory().getArmorContents());
        y.set("nebenhand", p.getInventory().getItemInOffHand());
        y.set("endertruhe", p.getEnderChest().getContents());
        y.set("stufe", p.getLevel());
        y.set("fortschritt", (double) p.getExp());
        y.set("name", p.getName());
        y.set("zeit", System.currentTimeMillis());
        try {
            y.save(datei(p.getUniqueId(), gruppe));
            return true;
        } catch (IOException e) {
            plugin.getLogger().severe("Tasche von " + p.getName()
                    + " nicht gesichert: " + e.getMessage());
            return false;
        }
    }

    /**
     * Holt den Stand der Gruppe. Gibt es noch keinen, wird das
     * Inventar geleert - das ist der erste Besuch in dieser Gruppe.
     */
    public void holen(Player p, String gruppe) {
        File f = datei(p.getUniqueId(), gruppe);
        p.getInventory().clear();
        p.getInventory().setArmorContents(null);
        p.getInventory().setItemInOffHand(null);
        p.setLevel(0);
        p.setExp(0f);
        if (!f.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
        p.getInventory().setContents(liste(y, "inhalt", 41));
        p.getInventory().setArmorContents(liste(y, "ruestung", 4));
        ItemStack neben = y.getItemStack("nebenhand");
        if (neben != null) p.getInventory().setItemInOffHand(neben);
        p.getEnderChest().setContents(liste(y, "endertruhe", 27));
        p.setLevel(y.getInt("stufe", 0));
        p.setExp((float) y.getDouble("fortschritt", 0.0));
        p.updateInventory();
    }

    /**
     * Liest eine Liste und bringt sie auf die erwartete Laenge.
     * setContents wirft, wenn die Laenge nicht passt - das kann nach
     * einer Spielaktualisierung vorkommen.
     */
    private ItemStack[] liste(YamlConfiguration y, String pfad, int laenge) {
        List<?> roh = y.getList(pfad);
        ItemStack[] aus = new ItemStack[laenge];
        if (roh == null) return aus;
        for (int i = 0; i < laenge && i < roh.size(); i++) {
            Object o = roh.get(i);
            aus[i] = (o instanceof ItemStack s) ? s : null;
        }
        return aus;
    }

    /**
     * Wechselt von einer Gruppe in die andere. Erst sichern, dann
     * holen - und wenn das Sichern scheitert, passiert GAR NICHTS.
     * Lieber zwei gleiche Inventare als ein verlorenes.
     */
    public boolean umziehen(Player p, String von, String nach) {
        if (von.equals(nach)) return true;
        if (!sichern(p, von)) {
            p.sendMessage("§cDeine Sachen konnten nicht gesichert werden. "
                        + "§7Es wurde nichts verändert - sag Bescheid.");
            return false;
        }
        holen(p, nach);
        return true;
    }
}
