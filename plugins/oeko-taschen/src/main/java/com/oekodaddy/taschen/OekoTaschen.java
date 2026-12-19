package com.oekodaddy.taschen;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class OekoTaschen extends JavaPlugin implements Listener, CommandExecutor {

    private Taschen taschen;

    /** In welcher Gruppe jeder Spieler zuletzt war. */
    private final Map<UUID, String> letzte = new ConcurrentHashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        taschen = new Taschen(this);
        getServer().getPluginManager().registerEvents(this, this);
        PluginCommand c = getCommand("taschen");
        if (c != null) c.setExecutor(this);
        // Wer beim Neuladen schon drin ist, bekommt seinen Stand
        // vermerkt - sonst gilt er beim naechsten Wechsel als neu.
        for (Player p : getServer().getOnlinePlayers()) {
            letzte.put(p.getUniqueId(), taschen.gruppeVon(p.getWorld()));
        }
        getLogger().info("OekoTaschen bereit.");
    }

    @Override
    public void onDisable() {
        // Beim Herunterfahren alles wegschreiben, sonst geht der Stand
        // seit dem letzten Wechsel verloren.
        for (Player p : getServer().getOnlinePlayers()) {
            taschen.sichern(p, taschen.gruppeVon(p.getWorld()));
        }
    }

    /**
     * Beim Beitreten gilt der Stand, den der Server ohnehin geladen
     * hat - er gehoert zur Welt, in der man sich abgemeldet hat. Es
     * wird deshalb NICHTS geholt, nur vermerkt und gesichert.
     *
     * Holen wuerde beim allerersten Mal das Inventar leeren.
     */
    @EventHandler
    public void aufBeitreten(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        String g = taschen.gruppeVon(p.getWorld());
        letzte.put(p.getUniqueId(), g);
        taschen.sichern(p, g);
    }

    @EventHandler
    public void aufVerlassen(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        taschen.sichern(p, taschen.gruppeVon(p.getWorld()));
        letzte.remove(p.getUniqueId());
    }

    @EventHandler
    public void aufWeltwechsel(PlayerChangedWorldEvent e) {
        Player p = e.getPlayer();
        String von = letzte.getOrDefault(p.getUniqueId(),
                                         taschen.gruppeVon(e.getFrom()));
        String nach = taschen.gruppeVon(p.getWorld());
        if (von.equals(nach)) {
            letzte.put(p.getUniqueId(), nach);
            return;              // dieselbe Gruppe, nichts zu tun
        }
        if (taschen.umziehen(p, von, nach)) {
            letzte.put(p.getUniqueId(), nach);
            p.sendMessage("§7Deine §f" + nach + "§7-Sachen sind jetzt bei dir.");
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("§cDas geht nur im Spiel.");
            return true;
        }
        String g = taschen.gruppeVon(p.getWorld());
        p.sendMessage("§7Du bist in der Gruppe §f" + g + "§7.");
        if (args.length >= 1 && args[0].equalsIgnoreCase("sichern")) {
            if (taschen.sichern(p, g)) {
                p.sendMessage("§aGesichert.");
            } else {
                p.sendMessage("§cSichern fehlgeschlagen - sag Bescheid.");
            }
        }
        return true;
    }
}
