package com.oekodaddy.titel;

import com.oekodaddy.api.Titel;
import com.oekodaddy.api.Wirtschaft;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.ServicePriority;

import java.util.UUID;

public final class OekoTitel extends JavaPlugin implements CommandExecutor, com.oekodaddy.api.Titel {

    private Titelliste liste;
    private TitelLaden laden;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Wirtschaft w = getServer().getServicesManager().load(Wirtschaft.class);
        if (w == null) getLogger().warning("OekoWirtschaft fehlt - es laesst sich nichts kaufen.");
        liste = new Titelliste(this, w);
        laden = new TitelLaden(this, liste);
        getServer().getPluginManager().registerEvents(laden, this);
        // Als Dienst anmelden - OekoRechte fragt hier nach dem Titel.
        getServer().getServicesManager().register(Titel.class, this, this, ServicePriority.Normal);
        var c = getCommand("titel");
        if (c != null) c.setExecutor(this);
        // Speichertakt alle 5 Minuten: liste.speichern()
        getServer().getScheduler().runTaskTimer(this, () -> liste.speichern(), 6000L, 6000L);
        getLogger().info("Titel geladen: " + liste.alle().size());
    }

    @Override
    public void onDisable() {
        if (liste != null) liste.speichern();
    }

    /** Die Dienstmethode fuer OekoRechte. */
    @Override
    public String titelVon(UUID spieler) {
        return liste == null ? "" : liste.textVon(spieler);
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (!(s instanceof Player p)) {
            s.sendMessage("§cDas geht nur im Spiel.");
            return true;
        }
        if (args.length == 0) {
            laden.oeffnen(p);
            return true;
        }
        if (args[0].equalsIgnoreCase("ab")) {
            liste.tragen(p.getUniqueId(), null);
            p.sendMessage("§aTitel abgelegt. Rang gilt wieder.");
            return true;
        }
        if (args[0].equalsIgnoreCase("liste")) {
            for (Titelliste.Eintrag e : liste.alle()) {
                String status;
                if (liste.getragenVon(p.getUniqueId()) != null) {
                    status = "(getragen)";
                } else {
                    Wirtschaft w = getServer().getServicesManager().load(Wirtschaft.class);
                    status = w != null ? e.preis() + " GP" : "(gekauft)";
                }
                p.sendMessage("§f" + e.text() + " §7- §f" + status);
            }
            return true;
        }
        s.sendMessage("§7/titel | /titel ab | /titel liste");
        return true;
    }
}
