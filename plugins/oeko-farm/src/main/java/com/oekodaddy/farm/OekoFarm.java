package com.oekodaddy.farm;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class OekoFarm extends JavaPlugin
        implements Listener, CommandExecutor, TabCompleter {

    private FarmSpawn bau;
    private Farmwelten welten;
    private FarmSchutz schutz;
    private Platzwechsel wechsel;

    /** Wann wer zuletzt durch ein Tor ging - gegen Dauerschleifen. */
    private final Map<UUID, Long> zuletzt = new ConcurrentHashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        bau = new FarmSpawn(this);
        welten = new Farmwelten(this, bau);
        schutz = new FarmSchutz(this, bau);
        wechsel = new Platzwechsel(this);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(schutz, this);
        PluginCommand c = getCommand("farm");
        if (c != null) { c.setExecutor(this); c.setTabCompleter(this); }
        getServer().getScheduler().runTask(this, () -> welten.bereitstellen());
        getLogger().info("OekoFarm bereit.");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("§cDas geht nur im Spiel.");
            return true;
        }
            if (args.length >= 1 && args[0].equalsIgnoreCase("schutz")) {
            if (!p.hasPermission("oeko.admin")) {
                p.sendMessage("\u00a7cDaf\u00fcr fehlt dir das Recht.");
                return true;
            }
            World w = p.getWorld();
            if (!welten.unsere(w)) {
                p.sendMessage("\u00a7cDu bist in keiner Farmwelt.");
                return true;
            }
            // Der Schluessel wird mit Bindestrich gebaut: der Punkt waere
            // in Bukkit-YAML ein Pfadtrenner und wuerde den Weltnamen
            // zerlegen.
            String schluessel = "schutz-radius-" + w.getName();
            if (args.length < 2) {
                int jetzt = getConfig().getInt(schluessel,
                        getConfig().getInt("schutz-radius", 500));
                p.sendMessage("\u00a77Schutzring in \u00a7f" + w.getName()
                        + "\u00a77: \u00a7f" + jetzt + "\u00a77 Bl\u00f6cke. "
                        + "\u00a78/farm schutz <Zahl>");
                return true;
            }
            int neuWert;
            try {
                neuWert = Integer.parseInt(args[1]);
            } catch (NumberFormatException ex) {
                p.sendMessage("\u00a7cDas ist keine Zahl. \u00a77/farm schutz <Zahl>");
                return true;
            }
            if (neuWert < 0) neuWert = 0;
            if (neuWert > 5000) neuWert = 5000;
            getConfig().set(schluessel, neuWert);
            saveConfig();
            p.sendMessage("\u00a7aSchutzring in \u00a7f" + w.getName()
                    + "\u00a7a steht jetzt auf \u00a7f" + neuWert + "\u00a7a Bl\u00f6cken. "
                    + "\u00a77Gilt sofort.");
            return true;
        }
        if (args.length >= 1 && args[0].equalsIgnoreCase("neuplatz")) {
                if (!p.hasPermission("oeko.admin")) {
                    p.sendMessage("\u00a7cDaf\u00fcr fehlt dir das Recht.");
                    return true;
                }
                World w = p.getWorld();
                if (!welten.unsere(w)) {
                    p.sendMessage("\u00a7cDu bist in keiner Farmwelt.");
                    return true;
                }
                int altX = bau.mitteX(w), altY = bau.mitteY(w), altZ = bau.mitteZ(w);
                int weite = getConfig().getInt("suchweite", 512);
                p.sendMessage("\u00a77Suche eine ebene, offene Fl\u00e4che \u2026");
                int[] neu = wechsel.suchen(w, altX, altZ, bau.radius(), weite);
                if (neu == null) {
                    p.sendMessage("\u00a7cIm Umkreis von " + weite
                            + " Bl\u00f6cken ist nichts Ebenes erzeugt. "
                            + "\u00a77Lauf ein St\u00fcck und versuch es dort noch einmal.");
                    return true;
                }
                // Erst den alten Platz abraeumen - er liegt weit genug weg,
                // dass sich beides nicht in die Quere kommt.
                wechsel.abraeumen(w, altX, altY, altZ, bau.radius() + 8, p);
                getConfig().set("spawn." + w.getName() + ".x", neu[0]);
                getConfig().set("spawn." + w.getName() + ".y", neu[1]);
                getConfig().set("spawn." + w.getName() + ".z", neu[2]);
                saveConfig();
                int n = welten.neubau(w, true);
                p.teleport(bau.ankunft(w));
                p.sendMessage("\u00a7aNeuer Platz auf \u00a7f" + neu[0] + " / " + neu[1]
                        + " / " + neu[2] + "\u00a7a - " + n + " Bl\u00f6cke gesetzt.");
                return true;
            }
        if (args.length >= 1 && args[0].equalsIgnoreCase("bauen")) {
            if (!p.hasPermission("oeko.admin")) {
                p.sendMessage("§cDafür fehlt dir das Recht.");
                return true;
            }
            World w = p.getWorld();
            if (!welten.unsere(w)) {
                p.sendMessage("§cDu bist in keiner Farmwelt.");
                return true;
            }
            int n = welten.neubau(w, true);
            p.teleport(bau.ankunft(w));
            p.sendMessage("§aPlatz neu gebaut: §f" + n + "§a Blöcke.");
            return true;
        }
        World ziel = welten.oberwelt();
        String wohin = "in die Farmwelt";
        if (args.length >= 1 && args[0].equalsIgnoreCase("nether")) {
            ziel = welten.nether();
            wohin = "in den Nether";
        } else if (args.length >= 1 && args[0].equalsIgnoreCase("end")) {
            ziel = welten.end();
            wohin = "ins End";
        }
        if (ziel == null) {
            p.sendMessage("§cDiese Welt ist nicht geladen.");
            return true;
        }
        p.teleport(bau.ankunft(ziel));
        p.sendMessage("§aWillkommen " + wohin + ". §7Die ersten "
                + getConfig().getInt("schutz-radius", 500)
                + " Blöcke sind geschützt - geh weiter hinaus zum Abbauen.");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (args.length == 1) return Arrays.asList("nether", "end", "bauen", "neuplatz", "schutz");
        return Collections.emptyList();
    }

    /**
     * Kein echtes Portal, sondern Naehe zum Torbogen. Echte Portale
     * braeuchten Obsidian und wuerden in die falschen Welten fuehren.
     */
    @EventHandler(ignoreCancelled = true)
    public void aufBewegung(PlayerMoveEvent e) {
        if (e.getTo() == null) return;
        // Nur bei echtem Ortswechsel rechnen - sonst laeuft das bei
        // jeder Kopfdrehung.
        if (e.getFrom().getBlockX() == e.getTo().getBlockX()
                && e.getFrom().getBlockY() == e.getTo().getBlockY()
                && e.getFrom().getBlockZ() == e.getTo().getBlockZ()) return;
        Player p = e.getPlayer();
        World w = p.getWorld();
        if (!welten.unsere(w)) return;
        long jetzt = System.currentTimeMillis();
        Long letzt = zuletzt.get(p.getUniqueId());
        if (letzt != null && jetzt - letzt < 4000L) return;

        World links = zielLinks(w);
        World rechts = zielRechts(w);
        if (links != null && nah(e.getTo(), bau.torLinks(w))) {
            zuletzt.put(p.getUniqueId(), jetzt);
            p.teleport(bau.ankunft(links));
            p.sendMessage(begruessung(links));
        } else if (rechts != null && nah(e.getTo(), bau.torRechts(w))) {
            zuletzt.put(p.getUniqueId(), jetzt);
            p.teleport(bau.ankunft(rechts));
            p.sendMessage(begruessung(rechts));
        }
    }

    /** Naeher als zwei Bloecke am Durchgang? */
    private boolean nah(Location wo, Location tor) {
        if (wo == null || tor == null) return false;
        if (wo.getWorld() == null || !wo.getWorld().equals(tor.getWorld())) return false;
        return wo.distanceSquared(tor) <= 4.0;
    }

    @EventHandler
    public void aufAbmelden(PlayerQuitEvent e) {
        zuletzt.remove(e.getPlayer().getUniqueId());
    }

    /** Wohin das LINKE Tor dieser Welt fuehrt. */
    private World zielLinks(World w) {
        if (w.getEnvironment() == World.Environment.NORMAL) return welten.nether();
        return welten.oberwelt();
    }

    /** Wohin das RECHTE Tor dieser Welt fuehrt. */
    private World zielRechts(World w) {
        if (w.getEnvironment() == World.Environment.THE_END) return welten.nether();
        return welten.end();
    }

    private String begruessung(World ziel) {
        if (ziel.getEnvironment() == World.Environment.NETHER) {
            return "§cDu trittst in den Nether.";
        }
        if (ziel.getEnvironment() == World.Environment.THE_END) {
            return "§5Du trittst ins End.";
        }
        return "§aZurück in der Farmwelt.";
    }
}
