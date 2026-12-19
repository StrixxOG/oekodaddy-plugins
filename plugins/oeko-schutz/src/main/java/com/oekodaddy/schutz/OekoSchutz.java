package com.oekodaddy.schutz;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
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
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class OekoSchutz extends JavaPlugin implements CommandExecutor, TabCompleter {

    private Verstoesse verstoesse;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        verstoesse = new Verstoesse(this);
        getServer().getPluginManager().registerEvents(new PruefBloecke(this, verstoesse), this);
        getServer().getPluginManager().registerEvents(new PruefBewegung(this, verstoesse), this);
        // Zutrittsbremse: haelt einen Anmeldeschwall ab, bevor er den
        // Hauptthread beschaeftigt.
        PruefZutritt zutritt = new PruefZutritt(this);
        getServer().getPluginManager().registerEvents(zutritt, this);
        getServer().getScheduler().runTaskTimer(this, zutritt::aufraeumen, 1200L, 1200L);
        PluginCommand c = getCommand("schutz");
        if (c != null) {
            c.setExecutor(this);
            c.setTabCompleter(this);
        }
        long takt = getConfig().getLong("verfall-takt-sekunden", 30L) * 20L;
        getServer().getScheduler().runTaskTimer(this, () -> verstoesse.verfallen(), takt, takt);
        getLogger().info("OekoSchutz bereit. Prüfungen: Reichweite, Nuker, Erntebot, Fliegen, Tempo.");
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (args.length == 0) {
            return uebersicht(s);
        }
        String a = args[0].toLowerCase();
        if (a.equals("info") && args.length >= 2) {
            return info(s, args[1]);
        }
        if (a.equals("frei") && args.length >= 2) {
            OfflinePlayer z = Bukkit.getOfflinePlayer(args[1]);
            verstoesse.zuruecksetzen(z.getUniqueId());
            s.sendMessage("§aPunkte von §f" + args[1] + "§a gelöscht.");
            return true;
        }
        if (a.equals("an") || a.equals("aus")) {
            getConfig().set("aktiv", a.equals("an"));
            saveConfig();
            s.sendMessage("§aSchutz ist jetzt §f" + (a.equals("an") ? "an" : "aus") + "§a.");
            return true;
        }
        s.sendMessage("§a/schutz §7- wer ist gerade auffällig");
        s.sendMessage("§a/schutz info <Spieler> §7- Einzelheiten");
        s.sendMessage("§a/schutz frei <Spieler> §7- Punkte löschen");
        s.sendMessage("§a/schutz an|aus");
        return true;
    }

    private boolean uebersicht(CommandSender s) {
        s.sendMessage("§2=== Schutz ===");
        s.sendMessage("§7Zustand: " + (getConfig().getBoolean("aktiv", true)
                ? "§aan" : "§caus"));
        Set<UUID> wer = verstoesse.auffaellige();
        if (wer.isEmpty()) {
            s.sendMessage("§7Niemand auffällig.");
            return true;
        }
        for (UUID id : wer) {
            OfflinePlayer o = Bukkit.getOfflinePlayer(id);
            String name = o.getName() == null ? id.toString().substring(0, 8) : o.getName();
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<String, Integer> e : verstoesse.uebersicht(id).entrySet()) {
                if (sb.length() > 0) sb.append("§7, ");
                sb.append("§e").append(e.getKey()).append(" §f").append(e.getValue());
            }
            s.sendMessage("§f" + name + "§7: " + sb);
        }
        return true;
    }

    private boolean info(CommandSender s, String name) {
        OfflinePlayer o = Bukkit.getOfflinePlayer(name);
        Map<String, Integer> m = verstoesse.uebersicht(o.getUniqueId());
        s.sendMessage("§2=== Schutz: " + name + " ===");
        if (m.isEmpty()) {
            s.sendMessage("§7Keine Auffälligkeiten.");
            return true;
        }
        for (Map.Entry<String, Integer> e : m.entrySet()) {
            int schwelle = getConfig().getInt("schwelle." + e.getKey(),
                            getConfig().getInt("schwelle.standard", 8));
            s.sendMessage("  §e" + e.getKey() + " §f" + e.getValue()
                    + " §8(Alarm ab " + schwelle + ")");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] args) {
        if (args.length == 1) {
            return Arrays.asList("info", "frei", "an", "aus");
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("info")
                              || args[0].equalsIgnoreCase("frei"))) {
            List<String> namen = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) namen.add(p.getName());
            return namen;
        }
        return Collections.emptyList();
    }
}
