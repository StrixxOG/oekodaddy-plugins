package com.oekodaddy.spawnhub;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.Particle;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class OekoSpawn extends JavaPlugin
        implements Listener, CommandExecutor {

    private SpawnBau bau;
    private SpawnSchutz schutz;
    private Startkiste kiste;
    private final Map<UUID, Long> sperre = new ConcurrentHashMap<>();
    private Jahreszeit zeit;
    private WinterBau winterBau;
    private WinterDeko winterDeko;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        bau = new SpawnBau(this);
        getServer().getPluginManager().registerEvents(this, this);
        schutz = new SpawnSchutz(this, bau);
        getServer().getPluginManager().registerEvents(schutz, this);
        getServer().getScheduler().runTaskTimer(this, () -> schutz.rettung(), 100L, 5L);
        kiste = new Startkiste(this);
        getServer().getPluginManager().registerEvents(kiste, this);
        zeit = new Jahreszeit(this);
        winterBau = new WinterBau(this);
        winterDeko = new WinterDeko(this);
        // Umschalten ohne Neustart: der Takt sieht nach, ob der Stichtag
        // erreicht ist. hatGewechselt liefert nur beim Wechsel true,
        // darum wird der Weltspawn genau einmal umgesetzt.
        long takt = Math.max(1L, getConfig().getLong("winter.pruef-minuten", 10L)) * 60L * 20L;
        getServer().getScheduler().runTaskTimer(this, this::jahreszeitPruefen, 100L, takt);
        // Schneeflocken ueber dem Winterplatz. Partikel statt Wetter -
        // lokales Wetter gibt es nicht, echtes Schneien traefe die ganze Welt.
        getServer().getScheduler().runTaskTimer(this, this::flocken, 40L, 20L);
        PluginCommand s = getCommand("startset");
        if (s != null) s.setExecutor(kiste);
        PluginCommand h = getCommand("hub");
        if (h != null) h.setExecutor(this);
        PluginCommand p = getCommand("portal");
        if (p != null) p.setExecutor(this);
        getLogger().info("OekoSpawn bereit.");
    }

    private World spawnWelt() {
        String n = getConfig().getString("spawn.welt", "");
        if (n == null || n.isBlank()) {
            return getServer().getWorlds().isEmpty() ? null : getServer().getWorlds().get(0);
        }
        return Bukkit.getWorld(n);
    }

    private Location ziel(String welcher) {
        String wn = getConfig().getString("ziele." + welcher + ".welt", "");
        World w = Bukkit.getWorld(wn);
        if (w == null) return null;
        if (getConfig().contains("ziele." + welcher + ".x")) {
            return new Location(w,
                    getConfig().getDouble("ziele." + welcher + ".x") + 0.5,
                    getConfig().getDouble("ziele." + welcher + ".y"),
                    getConfig().getDouble("ziele." + welcher + ".z") + 0.5);
        }
        return w.getSpawnLocation().clone().add(0, 1, 0);
    }

    @EventHandler(ignoreCancelled = true)
    public void aufBewegung(PlayerMoveEvent e) {
        if (e.getTo() == null) return;
        if (e.getFrom().getBlockX() == e.getTo().getBlockX()
                && e.getFrom().getBlockY() == e.getTo().getBlockY()
                && e.getFrom().getBlockZ() == e.getTo().getBlockZ()) return;

        Player p = e.getPlayer();
        World sw = spawnWelt();
        if (sw == null || !p.getWorld().equals(sw)) return;

        Long bis = sperre.get(p.getUniqueId());
        if (bis != null && System.currentTimeMillis() < bis) return;

        if (nah(e.getTo(), zeit.torLinks(sw))) {
            reisen(p, "garten", "Garten");
        } else if (nah(e.getTo(), zeit.torRechts(sw))) {
            reisen(p, "stadt", "Stadt");
        } else if (zeit.winter() && nah(e.getTo(), zeit.torSued(sw))) {
            reisen(p, "farm", "Farmwelt");
        }
    }

    private boolean nah(Location wo, Location tor) {
        return wo.getWorld().equals(tor.getWorld())
            && Math.abs(wo.getX() - tor.getX()) <= 1.5
            && Math.abs(wo.getZ() - tor.getZ()) <= 2.0
            && Math.abs(wo.getY() - tor.getY()) <= 2.5;
    }

    private void reisen(Player p, String welcher, String name) {
        Location z = ziel(welcher);
        if (z == null) {
            p.sendMessage("§cDieses Ziel ist gerade nicht erreichbar.");
            return;
        }
        sperre.put(p.getUniqueId(), System.currentTimeMillis() + 3000L);
        p.teleport(z);
        p.sendMessage("§7Willkommen im " + name + "§7.");
    }

    @EventHandler
    public void aufBeitritt(PlayerJoinEvent e) {
        if (!getConfig().getBoolean("neue-zum-spawn", true)) return;
        if (e.getPlayer().hasPlayedBefore()) return;
        World sw = spawnWelt();
        if (sw == null) return;
        getServer().getScheduler().runTaskLater(this,
                () -> e.getPlayer().teleport(zeit.ankunft(sw)), 10L);
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (cmd.getName().equalsIgnoreCase("portal") && args.length >= 1 && args[0].equalsIgnoreCase("bauen")) {
            World sw = spawnWelt();
            if (sw == null) {
                s.sendMessage("§cDie Spawnwelt ist nicht geladen.");
                return true;
            }
            if (!s.hasPermission("oeko.spawn.bauen")) {
                s.sendMessage("§cDafür fehlt dir das Recht.");
                return true;
            }
            int n = bau.bauen(sw);
            sw.setSpawnLocation(zeit.ankunft(sw));
            if (s instanceof Player p) {
                p.teleport(zeit.ankunft(sw));
            }
            s.sendMessage("§aSpawn gebaut: §f" + n + "§a Blöcke. Weltspawn gesetzt.");
            return true;
        }
        if (cmd.getName().equalsIgnoreCase("portal") && args.length >= 1 && args[0].equalsIgnoreCase("winter")) {
            World sw = spawnWelt();
            if (sw == null) {
                s.sendMessage("§cDie Spawnwelt ist nicht geladen.");
                return true;
            }
            if (!s.hasPermission("oeko.spawn.bauen")) {
                s.sendMessage("§cDafür fehlt dir das Recht.");
                return true;
            }
            int wx = getConfig().getInt("winter.x", 200);
            int wy = getConfig().getInt("winter.y", 100);
            int wz = getConfig().getInt("winter.z", 0);
            int wr = Math.max(12, getConfig().getInt("winter.radius", 24));
            int wt = Math.max(4, wr - 6);
            int n = winterBau.bauen(sw, wx, wy, wz, wr, wt);
            n += winterDeko.bauen(sw, wx, wy, wz, wr);
            if (s instanceof Player p) {
                p.teleport(zeit.ankunft(sw));
            }
            s.sendMessage("§aWinterplatz gebaut: §f" + n + "§a Blöcke.");
            return true;
        }
        if (!(s instanceof Player p)) {
            s.sendMessage("Das geht nur im Spiel.");
            return true;
        }
        World sw = spawnWelt();
        if (sw == null) {
            p.sendMessage("§cDie Spawnwelt ist nicht geladen.");
            return true;
        }
        if (cmd.getName().equalsIgnoreCase("hub")) {
            p.teleport(zeit.ankunft(sw));
            p.sendMessage("§aWillkommen am Spawn. §7Links in den Garten, rechts in die Stadt.");
            return true;
        }
        p.sendMessage("§a/hub §7- zum Spawn");
        p.sendMessage("§a/portal bauen §7- den Spawn neu aufbauen");
        return true;
    }

    private void jahreszeitPruefen() {
        World sw = spawnWelt();
        if (sw == null) return;
        if (!zeit.hatGewechselt()) return;
        sw.setSpawnLocation(zeit.ankunft(sw));
        String msg = zeit.winter() ? "§aDer Winterspawn ist jetzt offen." : "§7Der normale Spawn ist wieder aktiv.";
        Bukkit.getOnlinePlayers().forEach(p -> p.sendMessage(msg));
        getLogger().info(msg);
    }

    private void flocken() {
        if (!zeit.winter() || getConfig().getInt("winter.flocken-pro-takt", 12) <= 0) return;
        World sw = spawnWelt();
        if (sw == null) return;
        int anzahl = getConfig().getInt("winter.flocken-pro-takt", 12);
        double r = zeit.radius() + 10.0;
        for (Player p : sw.getPlayers()) {
            if (p.getLocation().distance(zeit.ankunft(sw)) <= r) {
                sw.spawnParticle(Particle.SNOWFLAKE, p.getLocation().add(0, 6, 0),
                        anzahl, zeit.radius() / 2.0, 2, zeit.radius() / 2.0, 0);
            }
        }
    }
}
