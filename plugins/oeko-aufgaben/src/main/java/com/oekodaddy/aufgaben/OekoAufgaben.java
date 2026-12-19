package com.oekodaddy.aufgaben;

import com.oekodaddy.api.Aufgaben;
import com.oekodaddy.api.Wirtschaft;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public final class OekoAufgaben extends JavaPlugin
        implements CommandExecutor, TabCompleter, Aufgaben {

    private Tagesaufgaben aufgaben;
    private Treue treue;
    private AufgabenMenue menue;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Wirtschaft w = getServer().getServicesManager().load(Wirtschaft.class);
        if (w == null) {
            getLogger().warning("OekoWirtschaft fehlt - Belohnungen bleiben aus.");
        }
        aufgaben = new Tagesaufgaben(this, w);
        aufgaben.vorratLesen();
        aufgaben.laden();
        treue = new Treue(this, w);
        treue.laden();

        menue = new AufgabenMenue(this, aufgaben, treue);
        getServer().getPluginManager().registerEvents(menue, this);

        PluginCommand a = getCommand("aufgaben");
        if (a != null) { a.setExecutor(this); a.setTabCompleter(this); }
        PluginCommand t = getCommand("taeglich");
        if (t != null) { t.setExecutor(this); }

        long takt = Math.max(1L, getConfig().getLong("speichern-takt-sekunden", 120L)) * 20L;
        getServer().getScheduler().runTaskTimer(this, this::sichern, takt, takt);
        getLogger().info("OekoAufgaben bereit.");
    }

    @Override
    public void onDisable() {
        sichern();
    }

    private void sichern() {
        if (aufgaben != null) aufgaben.speichern();
        if (treue != null) treue.speichern();
    }

    @Override
    public void fortschritt(UUID spieler, String art, int menge) {
        if (aufgaben != null) aufgaben.fortschritt(spieler, art, menge);
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (!(s instanceof Player p)) {
            s.sendMessage("Das geht nur im Spiel.");
            return true;
        }
        if (cmd.getName().equalsIgnoreCase("taeglich")) {
            int serie = treue.abholen(p);
            if (serie > 0) {
                p.sendMessage("§aTreuebelohnung abgeholt – Tag §f" + serie
                        + "§a der Serie, §6"
                        + String.format("%,.0f", treue.betragFuer(serie)) + " Sprossen§a.");
            } else {
                p.sendMessage("§7Heute hast du schon abgeholt. Morgen wieder – die Serie steht bei §f"
                        + treue.naechsteSerie(p.getUniqueId()) + "§7.");
            }
            return true;
        }
        if (args.length >= 1 && args[0].equalsIgnoreCase("liste")) {
            return liste(p);
        }
        menue.oeffnen(p);
        return true;
    }

    /** Dieselben Angaben als Text, fuer alle, die kein Fenster moegen. */
    private boolean liste(Player p) {
        p.sendMessage("§2=== Deine Aufgaben heute ===");
        for (Tagesaufgaben.Aufgabe a : aufgaben.heutige(p.getUniqueId())) {
            int stand = aufgaben.stand(p.getUniqueId(), a.id());
            String zeichen = aufgaben.abgeholt(p.getUniqueId(), a.id()) ? "§8✔"
                            : (stand >= a.ziel() ? "§a✔" : "§7•");
            p.sendMessage(zeichen + " §f" + a.text() + " §7(" + stand + "/"
                    + a.ziel() + ") §6" + String.format("%,.0f", a.belohnung()));
        }
        p.sendMessage("§7Treue: Serie §f" + treue.naechsteSerie(p.getUniqueId())
                + "§7, " + (treue.heuteSchonAbgeholt(p.getUniqueId())
                    ? "heute schon abgeholt" : "§f/taeglich§7 zum Abholen"));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] args) {
        if (args.length == 1) return Arrays.asList("liste");
        return Collections.emptyList();
    }
}
