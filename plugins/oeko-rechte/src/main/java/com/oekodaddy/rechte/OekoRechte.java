package com.oekodaddy.rechte;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class OekoRechte extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {
    private RechteKern kern;
    private Anzeige anzeige;
    private final Map<UUID, PermissionAttachment> anhaenge = new ConcurrentHashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        kern = new RechteKern(this);
        kern.laden();
        getServer().getPluginManager().registerEvents(this, this);
        anzeige = new Anzeige(this, kern);
        getServer().getPluginManager().registerEvents(anzeige, this);
        PluginCommand c = getCommand("rechte");
        if (c != null) {
            c.setExecutor(this);
            c.setTabCompleter(this);
        }
        for (Player p : getServer().getOnlinePlayers()) {
            anwenden(p);
        }
        getServer().getScheduler().runTaskTimer(this, () -> kern.speichern(), 6000L, 6000L);
        // Kopf und Fuss der Spielerliste regelmaessig neu schicken,
        // sonst stuende dort ewig die Online-Zahl vom Beitritt.
        long tabTakt = Math.max(1L, getConfig().getLong("tab.takt-sekunden", 5L)) * 20L;
        getServer().getScheduler().runTaskTimer(this,
                () -> { if (anzeige != null) anzeige.alleAuffrischen(); },
                tabTakt, tabTakt);
        getLogger().info("OekoRechte bereit, " + kern.alleGruppen().size() + " Gruppen.");
    }

    @Override
    public void onDisable() {
        if (kern != null) kern.speichern();
    }

    private void anwenden(Player p) {
        PermissionAttachment alt = anhaenge.remove(p.getUniqueId());
        if (alt != null) {
            try {
                p.removeAttachment(alt);
            } catch (IllegalArgumentException ignored) {
            }
        }
        PermissionAttachment neu = p.addAttachment(this);
        for (Map.Entry<String, Boolean> e : kern.berechne(p.getUniqueId()).entrySet()) {
            if (e.getKey() == null || e.getKey().isEmpty()) continue;
            neu.setPermission(e.getKey(), Boolean.TRUE.equals(e.getValue()));
        }
        anhaenge.put(p.getUniqueId(), neu);
        p.recalculatePermissions();
        // Hier laufen alle Wege zusammen - Beitritt, Gruppenwechsel,
        // Neuladen. Deshalb wird die Anzeige genau hier mitgezogen.
        if (anzeige != null) anzeige.auffrischen(p);
    }

    @EventHandler
    public void aufBeitritt(PlayerJoinEvent e) {
        kern.merken(e.getPlayer().getUniqueId(), e.getPlayer().getName());
        anwenden(e.getPlayer());
    }

    @EventHandler
    public void aufVerlassen(PlayerQuitEvent e) {
        anhaenge.remove(e.getPlayer().getUniqueId());
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("oeko.rechte")) {
            sender.sendMessage("§cDafür fehlt dir das Recht.");
            return true;
        }
        if (args.length == 0) return hilfe(sender);
        String a = args[0].toLowerCase();
        if (a.equals("gruppe")) return befehlGruppe(sender, args);
        if (a.equals("spieler")) return befehlSpieler(sender, args);
        if (a.equals("neuladen")) return befehlNeuladen(sender);
        return hilfe(sender);
    }


    /**
     * Alles zu einer Gruppe auf einen Blick. Geerbte Rechte stehen getrennt,
     * damit man sieht, was die Gruppe SELBST setzt und was nur durchgereicht
     * wird.
     */
    private boolean befehlGruppeInfo(CommandSender s, String name) {
        RechteKern.Gruppe g = kern.gruppe(name);
        if (g == null) {
            s.sendMessage("\u00a7cDiese Gruppe gibt es nicht.");
            return true;
        }
        s.sendMessage("\u00a72=== Gruppe " + g.name() + " ===");

        String praefix = g.praefix();
        if (praefix == null || praefix.isBlank()) {
            s.sendMessage("\u00a77Pr\u00e4fix: \u00a78keiner");
        } else {
            // Einmal so, wie es im Spiel aussieht, und einmal zum Abtippen.
            s.sendMessage("\u00a77Pr\u00e4fix: " + praefix.replace('&', '\u00a7')
                        + " \u00a78(" + praefix + ")");
        }

        if (kern.standardGruppe().equalsIgnoreCase(g.name())) {
            s.sendMessage("\u00a77Dies ist die \u00a7fVorgabegruppe\u00a77 f\u00fcr neue Spieler.");
        }

        // Vererbungskette aufbauen, mit Obergrenze gegen Ringvererbung.
        List<RechteKern.Gruppe> kette = new ArrayList<>();
        RechteKern.Gruppe lauf = g;
        int schutz = 0;
        while (lauf != null && schutz < 20) {
            kette.add(lauf);
            String eltern = lauf.erbtVon();
            lauf = (eltern == null || eltern.isEmpty()) ? null : kern.gruppe(eltern);
            schutz++;
        }
        if (kette.size() > 1) {
            StringBuilder sb = new StringBuilder();
            for (RechteKern.Gruppe k : kette) {
                if (sb.length() > 0) sb.append(" \u00a78< \u00a7f");
                sb.append(k.name());
            }
            s.sendMessage("\u00a77Erbt: \u00a7f" + sb);
        } else {
            s.sendMessage("\u00a77Erbt: \u00a78von niemandem");
        }

        s.sendMessage("\u00a77Eigene Rechte: \u00a7f" + g.rechte().size());
        if (g.rechte().isEmpty()) {
            s.sendMessage("  \u00a78keine");
        }
        for (Map.Entry<String, Boolean> e : g.rechte().entrySet()) {
            boolean ja = Boolean.TRUE.equals(e.getValue());
            s.sendMessage("  " + (ja ? "\u00a7a+ " : "\u00a7c- ") + e.getKey());
        }

        // Von hinten durch die Kette, damit naehere Gruppen die entfernteren
        // ueberschreiben. Was die Gruppe selbst setzt, faellt heraus.
        Map<String, Boolean> geerbt = new LinkedHashMap<>();
        for (int i = kette.size() - 1; i >= 1; i--) {
            geerbt.putAll(kette.get(i).rechte());
        }
        for (String eigen : g.rechte().keySet()) {
            geerbt.remove(eigen);
        }
        if (!geerbt.isEmpty()) {
            s.sendMessage("\u00a77Geerbt: \u00a7f" + geerbt.size());
            for (Map.Entry<String, Boolean> e : geerbt.entrySet()) {
                boolean ja = Boolean.TRUE.equals(e.getValue());
                s.sendMessage("  " + (ja ? "\u00a72+ " : "\u00a74- ") + e.getKey() + " \u00a78(geerbt)");
            }
        }

        List<String> drin = new ArrayList<>();
        for (UUID id : kern.alleSpieler()) {
            if (g.name().equalsIgnoreCase(kern.gruppeVon(id))) {
                String n = kern.nameVon(id);
                drin.add(n == null ? id.toString().substring(0, 8) : n);
            }
        }
        s.sendMessage("\u00a77Spieler: \u00a7f" + drin.size()
                + (drin.isEmpty() ? "" : " \u00a78" + String.join(", ", drin)));
        return true;
    }

    private boolean hilfe(CommandSender s) {
        s.sendMessage("§2=== OekoRechte ===");
        s.sendMessage("§a/rechte gruppe liste");
        s.sendMessage("\u00a7a/rechte gruppe info <Gruppe> \u00a77- Pr\u00e4fix, Vererbung und Rechte auf einen Blick");
        s.sendMessage("§a/rechte gruppe neu <Name>");
        s.sendMessage("§a/rechte gruppe loeschen <Name>");
        s.sendMessage("§a/rechte gruppe erbt <Gruppe> <Elterngruppe>");
        s.sendMessage("§a/rechte gruppe setze <Gruppe> <Recht> <ja|nein|weg>");
        s.sendMessage("§a/rechte gruppe praefix <Gruppe> <Text>");
        s.sendMessage("§a/rechte spieler gruppe <Spieler> <Gruppe>");
        s.sendMessage("§a/rechte spieler setze <Spieler> <Recht> <ja|nein|weg>");
        s.sendMessage("§a/rechte spieler info <Spieler>");
        s.sendMessage("§a/rechte neuladen");
        return true;
    }

    private boolean befehlGruppe(CommandSender s, String[] args) {
        if (args.length < 2) {
            s.sendMessage("§cBitte geben Sie einen Unterbefehl an.");
            return true;
        }
        String a = args[1].toLowerCase();
        if (a.equals("info")) {
            if (args.length < 3) {
                s.sendMessage("\u00a7a/rechte gruppe info <Gruppe>");
                return true;
            }
            return befehlGruppeInfo(s, args[2]);
        }
        if (a.equals("liste")) {
            for (RechteKern.Gruppe g : kern.alleGruppen()) {
                s.sendMessage("§7- §f" + g.name() + " §7erbt von §f" + (g.erbtVon() == null ? "-" : g.erbtVon()) + " §7Rechte: §f" + g.rechte().size());
            }
        } else if (a.equals("neu")) {
            if (args.length < 3) {
                s.sendMessage("§cBitte geben Sie einen Gruppennamen an.");
                return true;
            }
            if (kern.gruppeAnlegen(args[2])) {
                s.sendMessage("§aGruppe angelegt.");
            } else {
                s.sendMessage("§cGruppe konnte nicht angelegt werden.");
            }
        } else if (a.equals("loeschen")) {
            if (args.length < 3) {
                s.sendMessage("§cBitte geben Sie einen Gruppennamen an.");
                return true;
            }
            if (kern.gruppeLoeschen(args[2])) {
                s.sendMessage("§aGruppe geloescht.");
            } else {
                s.sendMessage("§cDiese Gruppe kann nicht geloescht werden.");
            }
        } else if (a.equals("erbt")) {
            if (args.length < 4) {
                s.sendMessage("§cBitte geben Sie eine Gruppe und eine Elterngruppe an.");
                return true;
            }
            if (kern.setzeErbt(args[2], args[3])) {
                s.sendMessage("§aVererbung gesetzt.");
            } else {
                s.sendMessage("§cDas gaebe einen Kreis in der Vererbung.");
            }
        } else if (a.equals("setze")) {
            if (args.length < 5) {
                s.sendMessage("§cBitte geben Sie eine Gruppe, einen Rechteknoten und einen Wert an.");
                return true;
            }
            Boolean wert = null;
            if (args[4].equalsIgnoreCase("ja")) {
                wert = Boolean.TRUE;
            } else if (args[4].equalsIgnoreCase("nein")) {
                wert = Boolean.FALSE;
            }
            if (kern.setzeRecht(args[2], args[3], wert)) {
                alleAnwenden();
                s.sendMessage("§aRecht gesetzt.");
            } else {
                s.sendMessage("§cRecht konnte nicht gesetzt werden.");
            }
        } else if (a.equals("praefix")) {
            // args[2] ist die Gruppe, der Praefix beginnt erst bei args[3].
            if (args.length < 4) {
                s.sendMessage("§cBitte geben Sie eine Gruppe und einen Praefix an.");
                return true;
            }
            String praefix = String.join(" ", Arrays.copyOfRange(args, 3, args.length));
            if (kern.setzePraefix(args[2], praefix)) {
                s.sendMessage("§aPraefix gesetzt.");
            } else {
                s.sendMessage("§cPraefix konnte nicht gesetzt werden.");
            }
        } else {
            s.sendMessage("§cUnbekannter Unterbefehl.");
        }
        return true;
    }

    private boolean befehlSpieler(CommandSender s, String[] args) {
        if (args.length < 2) {
            s.sendMessage("§cBitte geben Sie einen Unterbefehl an.");
            return true;
        }
        String a = args[1].toLowerCase();
        if (a.equals("gruppe")) {
            if (args.length < 4) {
                s.sendMessage("§cBitte geben Sie einen Spielernamen und eine Gruppe an.");
                return true;
            }
            OfflinePlayer ziel = Bukkit.getOfflinePlayer(args[2]);
            if (kern.setzeGruppe(ziel.getUniqueId(), args[3], args[2])) {
                anwendenFalls(ziel);
                s.sendMessage("§aGruppe gesetzt.");
            } else {
                s.sendMessage("§cDiese Gruppe gibt es nicht.");
            }
        } else if (a.equals("setze")) {
            if (args.length < 5) {
                s.sendMessage("§cBitte geben Sie einen Spielernamen, einen Rechteknoten und einen Wert an.");
                return true;
            }
            OfflinePlayer ziel = Bukkit.getOfflinePlayer(args[2]);
            Boolean wert = null;
            if (args[4].equalsIgnoreCase("ja")) {
                wert = Boolean.TRUE;
            } else if (args[4].equalsIgnoreCase("nein")) {
                wert = Boolean.FALSE;
            }
            kern.setzeSpielerRecht(ziel.getUniqueId(), args[3], wert);
            anwendenFalls(ziel);
            s.sendMessage("§aRecht gesetzt.");
        } else if (a.equals("info")) {
            if (args.length < 3) {
                s.sendMessage("§cBitte geben Sie einen Spielernamen an.");
                return true;
            }
            OfflinePlayer ziel = Bukkit.getOfflinePlayer(args[2]);
            String gruppe = kern.gruppeVon(ziel.getUniqueId());
            String praefix = kern.praefixVon(ziel.getUniqueId());
            Map<String, Boolean> rechte = kern.berechne(ziel.getUniqueId());
            s.sendMessage("§7Gruppe: §f" + gruppe);
            s.sendMessage("§7Praefix: §f" + praefix);
            s.sendMessage("§7Rechte: §f" + rechte.size());
            int i = 0;
            for (Map.Entry<String, Boolean> e : rechte.entrySet()) {
                if (i >= 10) break;
                s.sendMessage("§7- §f" + e.getKey() + " §7= §f" + e.getValue());
                i++;
            }
        } else {
            s.sendMessage("§cUnbekannter Unterbefehl.");
        }
        return true;
    }

    private void anwendenFalls(OfflinePlayer ziel) {
        // Sofort sichern: ein harter Neustart darf keine Rechte
        // verschlucken. speichern() steigt aus, wenn nichts schmutzig ist.
        kern.speichern();   // sofort gesichert
        Player p = ziel.getPlayer();
        if (p != null) anwenden(p);
    }

    private void alleAnwenden() {
        kern.speichern();   // sofort gesichert
        for (Player p : getServer().getOnlinePlayers()) anwenden(p);
    }

    private boolean befehlNeuladen(CommandSender s) {
        kern.laden();
        alleAnwenden();
        s.sendMessage("§aRechte neu geladen.");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return Arrays.asList("gruppe", "spieler", "neuladen");
        }
        if (args.length == 2) {
            if (args[0].equalsIgnoreCase("gruppe")) {
                return Arrays.asList("info", "liste", "neu", "loeschen", "erbt", "setze", "praefix");
            } else if (args[0].equalsIgnoreCase("spieler")) {
                return Arrays.asList("gruppe", "setze", "info");
            }
        }
        if (args.length == 5) {
            if (args[0].equalsIgnoreCase("gruppe") && args[1].equalsIgnoreCase("info")) {
                List<String> namen = new ArrayList<>();
                for (RechteKern.Gruppe g : kern.alleGruppen()) namen.add(g.name());
                return namen;
            }
            if (args[0].equalsIgnoreCase("gruppe") && args[1].equalsIgnoreCase("setze")) {
                return Arrays.asList("ja", "nein", "weg");
            } else if (args[0].equalsIgnoreCase("spieler") && args[1].equalsIgnoreCase("setze")) {
                return Arrays.asList("ja", "nein", "weg");
            }
        }
        if (args.length == 3) {
            if (args[0].equalsIgnoreCase("gruppe") && (args[1].equalsIgnoreCase("neu") || args[1].equalsIgnoreCase("loeschen") || args[1].equalsIgnoreCase("erbt") || args[1].equalsIgnoreCase("setze") || args[1].equalsIgnoreCase("praefix"))) {
                List<String> gruppen = new ArrayList<>();
                for (RechteKern.Gruppe g : kern.alleGruppen()) {
                    gruppen.add(g.name());
                }
                return gruppen;
            } else if (args[0].equalsIgnoreCase("spieler") && (args[1].equalsIgnoreCase("gruppe") || args[1].equalsIgnoreCase("setze") || args[1].equalsIgnoreCase("info"))) {
                List<String> spieler = new ArrayList<>();
                for (Player p : getServer().getOnlinePlayers()) {
                    spieler.add(p.getName());
                }
                return spieler;
            }
        }
        return Collections.emptyList();
    }
}
