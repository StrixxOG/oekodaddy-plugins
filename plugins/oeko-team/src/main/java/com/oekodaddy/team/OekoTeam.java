package com.oekodaddy.team;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class OekoTeam extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {

    private Strafen strafen;
    private DiscordLog discordLog;
    private Gruendefenster gruendefenster;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        // Datenbank initialisieren und laden
        File ordner = getDataFolder();
        if (!ordner.exists()) ordner.mkdirs();
        strafen = new Strafen(this);
        strafen.laden();
        discordLog = new DiscordLog(this);
        gruendefenster = new Gruendefenster(this, (spieler, auswahl) -> {
            // auswahl = zielName::art::grund
            String[] teile = auswahl.split("::");
            if (teile.length != 3) return;
            Player admin = spieler;
            String zielName = teile[0];
            String art = teile[1];
            String grund = teile[2];
            // Das Ziel suchen
            Player ziel = Bukkit.getPlayerExact(zielName);
            if (ziel == null) {
                admin.sendMessage(ChatColor.RED + "Spieler \"" + zielName + "\" ist nicht online.");
                return;
            }
            // Massnahme ausfuehren
            if (art.equals("kick")) {
                ausfuehrenKick(admin, ziel, grund);
            } else if (art.equals("bann")) {
                ausfuehrenBann(admin, ziel, grund, "dauerhaft");
            }
        });
        // Events registrieren
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(gruendefenster, this);
        getLogger().info("OekoTeam geladen - Kick/Bann mit Pflichtbegruendung");
    }

    @Override
    public void onDisable() {
        // Baenne speichern vor dem Beenden
        if (strafen != null) strafen.speichern();
    }

    // ======== Befehle ========

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player spieler)) {
            sender.sendMessage("Nur Spieler koennen diesen Befehl nutzen.");
            return true;
        }
        if (cmd.getName().equalsIgnoreCase("kick")) {
            if (!spieler.hasPermission("oeko.team.kick")) {
                spieler.sendMessage(ChatColor.RED + "Keine Rechte.");
                return true;
            }
            return handleKick(spieler, args);
        }
        if (cmd.getName().equalsIgnoreCase("bann")) {
            if (!spieler.hasPermission("oeko.team.bann")) {
                spieler.sendMessage(ChatColor.RED + "Keine Rechte.");
                return true;
            }
            return handleBann(spieler, args);
        }
        if (cmd.getName().equalsIgnoreCase("entbannen")) {
            if (!spieler.hasPermission("oeko.team.bann")) {
                spieler.sendMessage(ChatColor.RED + "Keine Rechte.");
                return true;
            }
            return handleEntbannen(spieler, args);
        }
        if (cmd.getName().equalsIgnoreCase("bannliste")) {
            if (!spieler.hasPermission("oeko.team.bann")) {
                spieler.sendMessage(ChatColor.RED + "Keine Rechte.");
                return true;
            }
            return handleBannliste(spieler);
        }
        return false;
    }

    // ======== Kick ========

    private boolean handleKick(Player spieler, String[] args) {
        if (args.length < 1) {
            spieler.sendMessage(ChatColor.RED + "Benutzung: /kick <Spieler> [Grund]");
            return true;
        }
        String zielName = args[0];
        String grund = args.length > 1 ? String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)) : "";
        Player ziel = Bukkit.getPlayerExact(zielName);
        if (ziel == null) {
            spieler.sendMessage(ChatColor.RED + "Spieler \"" + zielName + "\" ist nicht online.");
            return true;
        }
        // OHNE Grund -> Gruendefenster
        if (grund.isEmpty()) {
            gruendefenster.oeffnen(spieler, zielName, "kick");
            return true;
        }
        ausfuehrenKick(spieler, ziel, grund);
        return true;
    }

    /** Einen Spieler kicken und protokollfuehren */
    private void ausfuehrenKick(Player von, Player ziel, String grund) {
        // Rauswurf-Nachricht mit Handschrift
        StringBuilder nachricht = new StringBuilder();
        nachricht.append("\u00a7c\u00a7l\u00d6KODADDY\n");
        nachricht.append("\u00a77Du wurdest vom Server geworfen.\n");
        nachricht.append("\u00a7fGrund: \u00a7e").append(grund).append("\n");
        nachricht.append("\u00a77Von: \u00a7f").append(von.getDisplayName());
        ziel.kickPlayer(nachricht.toString());

        // Discord-Log
        discordLog.melden("Spieler gekickt", 0xE67E22,
                ziel.getDisplayName(),
                von.getDisplayName(),
                grund,
                "Keine Angabe");

        // Team-Bestatigung
        von.sendMessage(ChatColor.GREEN + "Du hast " + ziel.getDisplayName() + " gekickt.");
        // Andere sehen nur kurze Meldung
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p != von && p != ziel) {
                p.sendMessage(ChatColor.YELLOW + "[" + ChatColor.DARK_RED + "ÖKODADDY" + ChatColor.YELLOW + "] "
                        + ziel.getDisplayName() + " wurde gekickt von " + von.getDisplayName());
            }
        }
    }

    // ======== Bann ========

    private boolean handleBann(Player spieler, String[] args) {
        if (args.length < 1) {
            spieler.sendMessage(ChatColor.RED + "Benutzung: /bann <Spieler> [Dauer] [Grund]");
            return true;
        }
        String zielName = args[0];

        // Dauer und Grund parsen
        String dauer = null;
        String grund = "";

        if (args.length >= 2) {
            // Zweites Argument testen: ist es eine Dauer?
            if (istDauer(args[1])) {
                dauer = args[1];
                if (args.length >= 3) {
                    grund = String.join(" ", java.util.Arrays.copyOfRange(args, 2, args.length));
                }
            } else {
                grund = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));
            }
        }

        Player ziel = Bukkit.getPlayerExact(zielName);

        // OHNE Grund -> Gruendefenster
        if (grund.isEmpty()) {
            if (ziel == null) {
                // Ziel nicht online, trotzdem Fenster oeffnen mit offline-Name
                gruendefenster.oeffnenOffline(spieler, zielName, "bann");
                return true;
            }
            gruendefenster.oeffnen(spieler, zielName, "bann");
            return true;
        }

        if (dauer == null) dauer = "dauerhaft";
        if (ziel != null) {
            ausfuehrenBann(spieler, ziel, grund, dauer);
        } else {
            // Offline-Spieler bannen
            banneOffline(spieler, zielName, grund, dauer);
        }
        return true;
    }

    /** Dauer-String erkennen (30m, 2h, 7d, 4w, dauerhaft) */
    private boolean istDauer(String s) {
        if (s == null) return false;
        return s.matches("\\d+[mhdMHD]") || s.equalsIgnoreCase("dauerhaft") || s.equalsIgnoreCase("permanent");
    }

    /** Bann ausfuehren (online-Spieler) */
    private void ausfuehrenBann(Player von, Player ziel, String grund, String dauer) {
        long dauerMs = parseDauer(dauer);

        // Ziel kicken mit Bann-Nachricht
        StringBuilder nachricht = new StringBuilder();
        nachricht.append("\u00a7c\u00a7l\u00d6KODADDY\n");
        nachricht.append("\u00a77Du wurdest vom Server gebannt.\n");
        nachricht.append("\u00a7fGrund: \u00a7e").append(grund).append("\n");
        nachricht.append("\u00a77Von: \u00a7f").append(von.getDisplayName());
        if (dauerMs != 0) {
            java.util.Date bis = new java.util.Date(System.currentTimeMillis() + dauerMs);
            String bisStr = java.text.SimpleDateFormat.getDateInstance().format(bis)
                    + " " + java.text.SimpleDateFormat.getTimeInstance().format(bis);
            nachricht.append("\n\u00a77Bis: \u00a7f").append(bisStr);
        } else {
            nachricht.append("\n\u00a77Bis: \u00a7fdauerhaft");
        }
        ziel.kickPlayer(nachricht.toString());

        // Bann speichern
        if (strafen != null) {
            strafen.setzen(new Strafen.Bann(
                    ziel.getUniqueId(),
                    ziel.getName(),
                    von.getDisplayName(),
                    grund,
                    System.currentTimeMillis(),
                    dauerMs != 0 ? System.currentTimeMillis() + dauerMs : 0));
        }

        // Discord-Log
        String dauerStr = dauerMs == 0 ? "dauerhaft" : formatDauer(dauerMs);
        discordLog.melden("Spieler gebannt", 0xE74C3C,
                ziel.getDisplayName(),
                von.getDisplayName(),
                grund,
                dauerStr);

        // Team-Bestatigung
        von.sendMessage(ChatColor.GREEN + "Du hast " + ziel.getDisplayName() + " für " + dauerStr + " gebannt.");
        // Andere sehen nur kurze Meldung
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p != von && p != ziel) {
                p.sendMessage(ChatColor.YELLOW + "[" + ChatColor.DARK_RED + "ÖKODADDY" + ChatColor.YELLOW + "] "
                        + ziel.getDisplayName() + " wurde gebannt von " + von.getDisplayName());
            }
        }
    }

    /** Offline-Spieler bannen */
    private void banneOffline(Player von, String zielName, String grund, String dauer) {
        long dauerMs = parseDauer(dauer);

        // Bann speichern
        if (strafen != null) {
            UUID id = getOfflineUUID(zielName);
            strafen.setzen(new Strafen.Bann(
                    id != null ? id : UUID.randomUUID(),
                    zielName,
                    von.getDisplayName(),
                    grund,
                    System.currentTimeMillis(),
                    dauerMs != 0 ? System.currentTimeMillis() + dauerMs : 0));
        }

        // Discord-Log
        String dauerStr = dauerMs == 0 ? "dauerhaft" : formatDauer(dauerMs);
        discordLog.melden("Spieler gebannt (offline)", 0xE74C3C,
                zielName,
                von.getDisplayName(),
                grund,
                dauerStr);

        // Team-Bestatigung
        von.sendMessage(ChatColor.GREEN + "Du hast " + zielName + " für " + dauerStr + " gebannt.");
        // Alle anderen
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p != von) {
                p.sendMessage(ChatColor.YELLOW + "[" + ChatColor.DARK_RED + "ÖKODADDY" + ChatColor.YELLOW + "] "
                        + zielName + " wurde gebannt von " + von.getDisplayName());
            }
        }
    }

    /** UUID eines Offline-Spielers versuchen zu holen (nur Cache, keine API) */
    private UUID getOfflineUUID(String name) {
        try {
            org.bukkit.OfflinePlayer op = Bukkit.getOfflinePlayer(name);
            return op.getUniqueId();
        } catch (Exception ex) {
            return null;
        }
    }

    // ======== Entbannen ========

    private boolean handleEntbannen(Player spieler, String[] args) {
        if (args.length < 1) {
            spieler.sendMessage(ChatColor.RED + "Benutzung: /entbannen <Spieler>");
            return true;
        }
        String zielName = args[0];

        // Zuerst in unserer Datenbank
        UUID zielUuid = null;
        Player zielOnline = Bukkit.getPlayerExact(zielName);
        if (zielOnline != null) {
            zielUuid = zielOnline.getUniqueId();
        } else {
            org.bukkit.OfflinePlayer op = Bukkit.getOfflinePlayer(zielName);
            if (op != null && op.hasPlayedBefore()) {
                zielUuid = op.getUniqueId();
            }
        }

        boolean removed = false;
        if (zielUuid != null && strafen != null) {
            removed = strafen.aufheben(zielUuid);
        }

        // Bukkits eigene Bannliste bleibt aussen vor: unsere Ablage ist die
        // einzige Wahrheit, sonst haetten wir zwei Staende nebeneinander.
        if (!removed) {
            spieler.sendMessage(ChatColor.RED + zielName + " ist nicht gebannt.");
        } else {
            spieler.sendMessage(ChatColor.GREEN + zielName + " wurde entbannt.");
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.hasPermission("oeko.team.bann")) {
                    p.sendMessage(ChatColor.YELLOW + "[" + ChatColor.DARK_GREEN + "ÖKODADDY" + ChatColor.YELLOW + "] "
                            + zielName + " wurde entbannt von " + spieler.getDisplayName());
                }
            }
            // Discord-Log fuer Entbannen
            if (discordLog != null) {
                discordLog.melden("Spieler entbannt", 0x2ECC71,
                        zielName,
                        spieler.getDisplayName(),
                        "Kein Grund angegeben",
                        "Entbannt");
            }
        }
        return true;
    }

    // ======== Bannliste ========

    private boolean handleBannliste(Player spieler) {
        List<Strafen.Bann> baenne;
        if (strafen == null) {
            baenne = new ArrayList<>();
        } else {
            baenne = strafen.alle();
        }
        spieler.sendMessage(ChatColor.GOLD + "===== Aktive Baenne =====");
        if (baenne.isEmpty()) {
            spieler.sendMessage(ChatColor.GRAY + "Keine aktiven Baenne.");
        } else {
            int i = 1;
            for (Strafen.Bann b : baenne) {
                String dauer = b.bis() == 0 ? "dauerhaft" : formatDauer(b.bis() - b.zeit());
                spieler.sendMessage(ChatColor.WHITE + "[" + i + "] "
                        + ChatColor.RED + b.name()
                        + ChatColor.GRAY + " | Grund: " + b.grund()
                        + ChatColor.GRAY + " | Von: " + b.von()
                        + ChatColor.GRAY + " | " + dauer);
                i++;
            }
        }
        return true;
    }

    // ======== Helper ========

    /** Dauer-String in Millisekunden */
    private long parseDauer(String d) {
        if (d == null) return 0;
        String lower = d.toLowerCase().trim();
        if (lower.equals("dauerhaft") || lower.equals("permanent") || lower.equals("perm")) {
            return 0;
        }
        if (lower.length() < 2) return 0;
        char letztes = lower.charAt(lower.length() - 1);
        long zw;
        try {
            zw = Long.parseLong(lower.substring(0, lower.length() - 1));
        } catch (NumberFormatException ex) {
            return 0;
        }
        if (letztes == 'm' || letztes == 'M') return zw * 60 * 1000;
        if (letztes == 'h' || letztes == 'H') return zw * 60 * 60 * 1000;
        if (letztes == 'd' || letztes == 'D') return zw * 24 * 60 * 60 * 1000;
        if (letztes == 'w' || letztes == 'W') return zw * 7 * 24 * 60 * 60 * 1000;
        return 0;
    }

    /** Format Millisekunden zu lesbarer Dauer */
    private String formatDauer(long ms) {
        if (ms <= 0) return "dauerhaft";
        long sek = ms / 1000;
        long min = sek / 60;
        long stunden = min / 60;
        long tage = stunden / 24;
        long wochen = tage / 7;

        if (wochen > 0) return wochen + " Woche" + (wochen != 1 ? "n" : "");
        if (tage > 0) return tage + " Tag" + (tage != 1 ? "e" : "");
        if (stunden > 0) return stunden + " Stunde" + (stunden != 1 ? "n" : "");
        if (min > 0) return min + " Minute" + (min != 1 ? "n" : "");
        return sek + " Sekunde" + (sek != 1 ? "n" : "");
    }

    // ======== Events ========

    /** Gebannte Spieler beim Einloggen abweisen (AsyncPlayerPreLoginEvent) */
    @EventHandler
    public void aufPreLogin(AsyncPlayerPreLoginEvent e) {
        if (strafen == null) return;
        // Zuerst unsere Ban-List pruefen
        Strafen.Bann aktiv = strafen.aktiv(e.getUniqueId());
        if (aktiv != null) {
            e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_FULL,
                    "\u00a7c\u00a7l\u00d6KODADDY\n\u00a77Du bist von diesem Server gebannt.\n"
                            + "\u00a7fGrund: \u00a7e" + aktiv.grund()
                            + "\u00a77Von: \u00a7f" + aktiv.von()
                            + (aktiv.bis() != 0 ? "\n\u00a77Bis: \u00a7f"
                                    + java.text.SimpleDateFormat.getDateInstance().format(
                                            new java.util.Date(aktiv.bis())) : "\n\u00a77Bis: \u00a7fdauerhaft"));
            return;
        }
        // Bukkits eigene Bannliste fragen wir nicht ab - zwei Staende
        // nebeneinander waeren nur eine Fehlerquelle.
    }

    // ======== TabCompleter ========

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (!sender.hasPermission(cmd.getName().equals("kick") ? "oeko.team.kick" : "oeko.team.bann")) {
            return new ArrayList<>();
        }
        if (args.length == 1) {
            // Spieler-Autovervollstaendigung
            String eingabe = args[0].toLowerCase();
            List<String> vorschlaege = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase().startsWith(eingabe)) {
                    vorschlaege.add(p.getName());
                }
            }
            return vorschlaege;
        }
        return new ArrayList<>();
    }
}
