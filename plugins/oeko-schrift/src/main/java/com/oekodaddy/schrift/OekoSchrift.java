package com.oekodaddy.schrift;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class OekoSchrift extends JavaPlugin
        implements CommandExecutor, TabCompleter {

    private Schriften schriften;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        schriften = new Schriften(this);
        schriften.laden();
        PluginCommand c = getCommand("schrift");
        if (c != null) { c.setExecutor(this); c.setTabCompleter(this); }
        // Erst zeichnen, wenn die Welten geladen sind.
        getServer().getScheduler().runTaskLater(this, schriften::alleZeichnen, 40L);
        // Platzhalter wie %online% muessen sich auffrischen.
        long takt = Math.max(5L, getConfig().getLong("auffrischen-sekunden", 20L)) * 20L;
        getServer().getScheduler().runTaskTimer(this, schriften::alleZeichnen, takt, takt);
        long sichern = 6000L;
        getServer().getScheduler().runTaskTimer(this, schriften::speichern, sichern, sichern);
        getLogger().info("OekoSchrift bereit.");
    }

    @Override
    public void onDisable() {
        if (schriften != null) schriften.speichern();
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (!(s instanceof Player p)) {
            s.sendMessage("Das geht nur im Spiel.");
            return true;
        }
        if (args.length == 0) return hilfe(p);
        String a = args[0].toLowerCase();

        if (a.equals("liste")) {
            p.sendMessage("§2=== Schriften ===");
            if (schriften.alle().isEmpty()) {
                p.sendMessage("§7Noch keine angelegt.");
            }
            for (Schriften.Schrift x : schriften.alle()) {
                p.sendMessage("§f" + x.name() + " §7(" + x.welt() + " "
                        + Math.round(x.x()) + "/" + Math.round(x.y()) + "/"
                        + Math.round(x.z()) + ", " + x.zeilen().size() + " Zeilen)");
            }
            return true;
        }

        if (args.length < 2) return hilfe(p);
        String name = args[1];

        if (a.equals("neu")) {
            if (args.length < 3) {
                p.sendMessage("§c/schrift neu <Name> <Text>");
                return true;
            }
            if (schriften.gibtEs(name)) {
                p.sendMessage("§cDen Namen gibt es schon.");
                return true;
            }
            // Auf Augenhoehe anlegen, nicht in den Fuesse.
            Location ort = p.getLocation().clone().add(0, 1.8, 0);
            schriften.anlegen(name, ort, rest(args, 2));
            p.sendMessage("§aSchrift §f" + name + "§a angelegt.");
            return true;
        }

        if (!schriften.gibtEs(name)) {
            p.sendMessage("§cDiese Schrift gibt es nicht.");
            return true;
        }

        if (a.equals("weg")) {
            schriften.entfernen(name);
            p.sendMessage("§aEntfernt.");
            return true;
        }
        if (a.equals("her")) {
            schriften.verschieben(name, p.getLocation().clone().add(0, 1.8, 0));
            p.sendMessage("§aHierher geholt.");
            return true;
        }
        if (a.equals("hin")) {
            Schriften.Schrift x = schriften.hole(name);
            World w = Bukkit.getWorld(x.welt());
            if (w == null) {
                p.sendMessage("§cDiese Welt ist nicht geladen.");
                return true;
            }
            p.teleport(new Location(w, x.x(), x.y(), x.z()));
            return true;
        }
        if (a.equals("plus")) {
            if (args.length < 3) {
                p.sendMessage("§c/schrift plus <Name> <Text>");
                return true;
            }
            schriften.zeileAnhaengen(name, rest(args, 2));
            p.sendMessage("§aZeile angehängt.");
            return true;
        }
        if (a.equals("zeile")) {
            if (args.length < 4) {
                p.sendMessage("§c/schrift zeile <Name> <Nummer> <Text>");
                return true;
            }
            int nr = zahl(args[2]);
            if (nr < 1 || !schriften.zeileSetzen(name, nr, rest(args, 3))) {
                p.sendMessage("§cDiese Zeile gibt es nicht.");
                return true;
            }
            p.sendMessage("§aZeile §f" + nr + "§a geändert.");
            return true;
        }
        if (a.equals("minus")) {
            if (args.length < 3) {
                p.sendMessage("§c/schrift minus <Name> <Nummer>");
                return true;
            }
            int nr = zahl(args[2]);
            if (nr < 1 || !schriften.zeileEntfernen(name, nr)) {
                p.sendMessage("§cDiese Zeile gibt es nicht.");
                return true;
            }
            p.sendMessage("§aZeile §f" + nr + "§a entfernt.");
            return true;
        }
        return hilfe(p);
    }

    /** Alles ab diesem Wort wieder zu einem Satz zusammensetzen. */
    private static String rest(String[] args, int ab) {
        return String.join(" ", Arrays.copyOfRange(args, ab, args.length));
    }

    private static int zahl(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private boolean hilfe(Player p) {
        p.sendMessage("§2=== Schriften ===");
        p.sendMessage("§a/schrift neu <Name> <Text> §7- hier anlegen");
        p.sendMessage("§a/schrift plus <Name> <Text> §7- Zeile anhängen");
        p.sendMessage("§a/schrift zeile <Name> <Nr> <Text> §7- Zeile ändern");
        p.sendMessage("§a/schrift minus <Name> <Nr> §7- Zeile entfernen");
        p.sendMessage("§a/schrift her <Name> §7- hierher holen");
        p.sendMessage("§a/schrift hin <Name> §7- hinteleportieren");
        p.sendMessage("§a/schrift weg <Name> §7- entfernen");
        p.sendMessage("§a/schrift liste");
        p.sendMessage("§7Farben mit &, Platzhalter: §f%online% %max%");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] args) {
        if (args.length == 1) {
            return Arrays.asList("neu", "plus", "zeile", "minus", "her", "hin", "weg", "liste");
        }
        if (args.length == 2 && !args[0].equalsIgnoreCase("neu")) {
            List<String> namen = new ArrayList<>();
            for (Schriften.Schrift x : schriften.alle()) namen.add(x.name());
            return namen;
        }
        return Collections.emptyList();
    }
}
