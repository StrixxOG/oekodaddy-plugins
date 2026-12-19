package com.oekodaddy.tafel;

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
import com.oekodaddy.api.Wirtschaft;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class OekoTafel extends JavaPlugin implements Listener, CommandExecutor {

    private Tafel tafel;

    /** Wer die Leiste ausgeblendet hat. */
    private final Set<UUID> aus = ConcurrentHashMap.newKeySet();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Wirtschaft w = getServer().getServicesManager().load(Wirtschaft.class);
        if (w == null) {
            getLogger().warning("OekoWirtschaft nicht gefunden - der Kontostand bleibt leer.");
        }
        tafel = new Tafel(this, w);
        getServer().getPluginManager().registerEvents(this, this);
        PluginCommand c = getCommand("tafel");
        if (c != null) c.setExecutor(this);
        long takt = Math.max(20L, getConfig().getLong("takt-ticks", 40L));
        getServer().getScheduler().runTaskTimer(this, () -> {
            for (Player p : getServer().getOnlinePlayers()) {
                if (!aus.contains(p.getUniqueId())) tafel.zeichnen(p);
            }
        }, takt, takt);
        // Wer beim Neuladen schon drin ist, bekommt sie gleich.
        for (Player p : getServer().getOnlinePlayers()) tafel.zeichnen(p);
        getLogger().info("OekoTafel bereit.");
    }

    @EventHandler
    public void aufBeitreten(PlayerJoinEvent e) {
        if (!aus.contains(e.getPlayer().getUniqueId())) tafel.zeichnen(e.getPlayer());
    }

    /**
     * Beim Weltwechsel sofort auffrischen - sonst stuende dort bis
     * zum naechsten Takt noch der alte Bereich.
     */
    @EventHandler
    public void aufWeltwechsel(PlayerChangedWorldEvent e) {
        if (!aus.contains(e.getPlayer().getUniqueId())) tafel.zeichnen(e.getPlayer());
    }

    @EventHandler
    public void aufVerlassen(PlayerQuitEvent e) {
        aus.remove(e.getPlayer().getUniqueId());
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("§cDas geht nur im Spiel.");
            return true;
        }
        if (aus.remove(p.getUniqueId())) {
            tafel.zeichnen(p);
            p.sendMessage("§aDie Seitenleiste ist wieder da.");
        } else {
            aus.add(p.getUniqueId());
            tafel.weg(p);
            p.sendMessage("§7Seitenleiste ausgeblendet. §8/tafel zeigt sie wieder.");
        }
        return true;
    }
}
