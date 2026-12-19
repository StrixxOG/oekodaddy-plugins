package com.oekodaddy.garten;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class Gartenstart implements Listener {
    private final JavaPlugin plugin;
    private final Gartenware ware;
    private final Gartengeraet geraete;
    private final Set<UUID> bekommen = new HashSet<>();
    private File datei;
    private YamlConfiguration daten;

    public Gartenstart(JavaPlugin plugin, Gartenware ware, Gartengeraet geraete) {
        this.plugin = plugin;
        this.ware = ware;
        this.geraete = geraete;
        laden(); // Initialisierung muss vor Nutzung erfolgen
    }

    private void laden() {
        datei = new File(plugin.getDataFolder(), "startergarten.yml");
        daten = YamlConfiguration.loadConfiguration(datei); // Immer setzen, auch bei fehlender Datei
        for (String s : daten.getStringList("bekommen")) {
            try { bekommen.add(UUID.fromString(s)); } catch (IllegalArgumentException ignored) {}
        }
    }

    public void speichern() {
        daten.set("bekommen", new ArrayList<>(bekommen));
        try { daten.save(datei); } catch (IOException e) { plugin.getLogger().warning("Speichern fehlgeschlagen"); }
    }

    @EventHandler public void aufWeltwechsel(PlayerChangedWorldEvent e) { pruefen(e.getPlayer()); }
    @EventHandler public void aufBeitritt(PlayerJoinEvent e) { pruefen(e.getPlayer()); }

    private void pruefen(Player p) {
        if (bekommen.contains(p.getUniqueId())) return;
        // Verzoegerung ist noetig, weil der Spieler beim Beitritt noch nicht fertig geladen ist.
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (imGarten(p)) geben(p, false);
        }, 20L);
    }

    public boolean geben(Player p, boolean erneut) {
        if (!erneut && hat(p.getUniqueId())) return false;
        // ZUERST eintragen und speichern, DANN austeilen - so kann ein Absturz das Geschenk nicht verdoppeln.
        bekommen.add(p.getUniqueId());
        speichern();
        var msg = new StringBuilder("\u00a7e=== Startergeschenk ===\n");
        var section = plugin.getConfig().getConfigurationSection("starter-garten.samen");
        if (section == null || section.getKeys(false).isEmpty()) {
            inInventar(p, ware.samen(ware.sorte("karotte"), 3));
            msg.append("\u00a7e- 3x Karotten-Samen\n");
            inInventar(p, ware.samen(ware.sorte("weizen"), 3));
            msg.append("\u00a7e- 3x Weizen-Samen\n");
        } else {
            for (String key : section.getKeys(false)) {
                var s = ware.sorte(key);
                if (s != null) {
                    int anzahl = section.getInt(key);
                    inInventar(p, ware.samen(s, anzahl));
                    msg.append("\u00a7e- ").append(anzahl).append("x ").append(s.name()).append("-Samen\n");
                }
            }
        }
        if (plugin.getConfig().getBoolean("starter-garten.giesskanne", true)) {
            var g = geraete.geraet("giesskanne");
            if (g != null) {
                inInventar(p, geraete.bauen(g, 1));
                msg.append("\u00a7e- 1x Gie\u00dfkanne\n");
            }
        }
        msg.append("\u00a7e(Dieses Geschenk gibt es nur einmal)\n");
        p.sendMessage(msg.toString());
        return true;
    }

    private void inInventar(Player p, ItemStack it) {
        if (it == null) return;
        var rest = p.getInventory().addItem(it);
        if (!rest.isEmpty()) {
            for (ItemStack item : rest.values()) {
                p.getWorld().dropItem(p.getLocation(), item);
            }
        }
    }

    public void zuruecksetzen(UUID wer) {
        bekommen.remove(wer);
        speichern();
    }

    public boolean hat(UUID wer) { return bekommen.contains(wer); }

    private boolean imGarten(Player p) {
        String welt = plugin.getConfig().getString("welt", "garten");
        return p.getWorld().getName().equalsIgnoreCase(welt);
    }
}
