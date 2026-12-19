package com.oekodaddy.wirtschaft;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import com.oekodaddy.api.Wirtschaft;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class OekoWirtschaft extends JavaPlugin implements CommandExecutor, TabCompleter {

    private Konten konten;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        konten = new Konten(this);
        konten.laden();
        getServer().getServicesManager().register(Wirtschaft.class, konten, this, ServicePriority.Normal);

        PluginCommand sprossenCmd = getCommand("sprossen");
        if (sprossenCmd != null) {
            sprossenCmd.setExecutor(this);
            sprossenCmd.setTabCompleter(this);
        }

        PluginCommand zahlenCmd = getCommand("zahlen");
        if (zahlenCmd != null) {
            zahlenCmd.setExecutor(this);
            zahlenCmd.setTabCompleter(this);
        }

        PluginCommand oekoecoCmd = getCommand("oekoeco");
        if (oekoecoCmd != null) {
            oekoecoCmd.setExecutor(this);
            oekoecoCmd.setTabCompleter(this);
        }

        PluginCommand bestenlisteCmd = getCommand("bestenliste");
        if (bestenlisteCmd != null) {
            bestenlisteCmd.setExecutor(this);
            bestenlisteCmd.setTabCompleter(this);
        }

        getServer().getScheduler().runTaskTimer(this, () -> konten.speichern(), 6000L, 6000L);
        getLogger().info("Sprossen bereit, " + konten.guthaben.size() + " Konten geladen.");
    }

    @Override
    public void onDisable() {
        // konten ist null, wenn onEnable vorzeitig abgebrochen hat -
        // sonst verdeckt eine NullPointerException hier den echten Startfehler.
        if (konten != null) {
            konten.speichern();
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (cmd.getName().equalsIgnoreCase("sprossen")) {
            // Admin-Unterbefehle zuerst - sonst wuerde /sprossen give nach
            // einem Spieler namens "give" suchen.
            if (args.length >= 3 && (args[0].equalsIgnoreCase("give")
                                  || args[0].equalsIgnoreCase("remove"))) {
                if (!sender.hasPermission("oeko.admin")) {
                    sender.sendMessage("\u00a7cDaf\u00fcr fehlt dir das Recht.");
                    return true;
                }
                double betrag;
                try {
                    betrag = Double.parseDouble(args[2]);
                } catch (NumberFormatException ex) {
                    sender.sendMessage("\u00a7cDas ist keine Zahl.");
                    return true;
                }
                if (betrag <= 0) {
                    sender.sendMessage("\u00a7cDer Betrag muss gr\u00f6\u00dfer als null sein.");
                    return true;
                }
                OfflinePlayer adminZiel = Bukkit.getOfflinePlayer(args[1]);
                konten.namenMerken(adminZiel.getUniqueId(), args[1]);
                if (args[0].equalsIgnoreCase("give")) {
                    konten.gutschreiben(adminZiel.getUniqueId(), betrag, "Admin-Give");
                    sender.sendMessage("\u00a7a" + args[1] + " \u00a77erhielt \u00a7f"
                        + konten.formatieren(betrag) + "\u00a77, neuer Stand: \u00a7f"
                        + konten.formatieren(konten.stand(adminZiel.getUniqueId())));
                } else {
                    if (!konten.abbuchen(adminZiel.getUniqueId(), betrag, "Admin-Remove")) {
                        sender.sendMessage("\u00a7cSo viel hat dieser Spieler nicht.");
                        return true;
                    }
                    sender.sendMessage("\u00a7a" + args[1] + " \u00a77verlor \u00a7f"
                        + konten.formatieren(betrag) + "\u00a77, neuer Stand: \u00a7f"
                        + konten.formatieren(konten.stand(adminZiel.getUniqueId())));
                }
                return true;
            }

            if (args.length == 0) {
                if (sender instanceof Player) {
                    Player player = (Player) sender;
                    konten.merken(player);
                    sender.sendMessage("§aDein Kontostand: §f" + konten.formatieren(konten.stand(player.getUniqueId())));
                } else {
                    sender.sendMessage("§cBitte geben Sie einen Namen an.");
                }
            } else if (args.length == 1) {
                OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
                {
                    String wer = target.getName() != null ? target.getName() : args[0];
                    sender.sendMessage("§a" + wer + "§7 hat §f" + konten.formatieren(konten.stand(target.getUniqueId())));
                }
            }
        } else if (cmd.getName().equalsIgnoreCase("zahlen")) {
            if (sender instanceof Player) {
                if (args.length == 2) {
                    try {
                        double betrag = Double.parseDouble(args[1]);
                        if (betrag <= 0) {
                            sender.sendMessage("§cDer Betrag muss größer als null sein.");
                            return true;
                        }
                        OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
                        if (target.hasPlayedBefore()) {
                            UUID targetId = target.getUniqueId();
                            if (targetId.equals(((Player) sender).getUniqueId())) {
                                sender.sendMessage("§cDu kannst dir nicht selbst zahlen.");
                                return true;
                            }
                            if (konten.ueberweisen(((Player) sender).getUniqueId(), targetId, betrag)) {
                                sender.sendMessage("§aGezahlt: §f" + konten.formatieren(betrag) + " §aan §f" + target.getName());
                                Player targetPlayer = target.getPlayer();
                                if (targetPlayer != null) {
                                    targetPlayer.sendMessage("§a" + sender.getName() + " §7hat dir §f" + konten.formatieren(betrag) + " §aüberwiesen.");
                                }
                            } else {
                                sender.sendMessage("§cDafür reichen deine Sprossen nicht.");
                            }
                        } else {
                            sender.sendMessage("§cDieser Spieler existiert nicht.");
                        }
                    } catch (NumberFormatException e) {
                        sender.sendMessage("§cDas ist keine Zahl.");
                    }
                } else {
                    sender.sendMessage("§cBitte geben Sie einen Namen und einen Betrag an.");
                }
            } else {
                sender.sendMessage("§cDieser Befehl kann nur von Spielern ausgeführt werden.");
            }
        } else if (cmd.getName().equalsIgnoreCase("oekoeco")) {
            if (sender.hasPermission("oeko.admin")) {
                if (args.length == 3) {
                    String unterbefehl = args[0];
                    OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
                    // Bewusst ohne hasPlayedBefore: Ein Admin soll jemanden
                    // ausstatten koennen, bevor er das erste Mal verbindet.
                    konten.namenMerken(target.getUniqueId(), args[1]);
                    {
                        try {
                            double betrag = Double.parseDouble(args[2]);
                            UUID targetId = target.getUniqueId();
                            switch (unterbefehl) {
                                case "give":
                                    konten.gutschreiben(targetId, betrag, "Admin-Give");
                                    sender.sendMessage("§a" + args[1] + " §7erhielt §f" + konten.formatieren(betrag) + "§7, neuer Stand: §f" + konten.formatieren(konten.stand(targetId)));
                                    break;
                                case "take":
                                    konten.abbuchen(targetId, betrag, "Admin-Take");
                                    sender.sendMessage("§a" + args[1] + " §7verlor §f" + konten.formatieren(betrag) + "§7, neuer Stand: §f" + konten.formatieren(konten.stand(targetId)));
                                    break;
                                case "set":
                                    konten.setzen(targetId, betrag, "Admin-Set");
                                    sender.sendMessage("§aKontostand von §f" + args[1] + " §asteht jetzt auf §f" + konten.formatieren(konten.stand(targetId)));
                                    break;
                                default:
                                    sender.sendMessage("§cUngültiger Unterbefehl.");
                            }
                        } catch (NumberFormatException e) {
                            sender.sendMessage("§cDas ist keine Zahl.");
                        }
                    }
                } else {
                    sender.sendMessage("§cSo geht's: /oekoeco <give|take|set> <Name> <Betrag>");
                }
            } else {
                sender.sendMessage("§cDafür fehlt dir das Recht.");
            }
        } else if (cmd.getName().equalsIgnoreCase("bestenliste")) {
            List<Wirtschaft.Eintrag> bestenliste = konten.bestenliste(10);
            sender.sendMessage("§2=== Die reichsten Oekodaddys ===");
            if (!bestenliste.isEmpty()) {
                for (int i = 0; i < bestenliste.size(); i++) {
                    Wirtschaft.Eintrag eintrag = bestenliste.get(i);
                    sender.sendMessage("§7" + (i + 1) + ". §f" + eintrag.name() + " §7- §a" + konten.formatieren(eintrag.stand()));
                }
            } else {
                sender.sendMessage("§7Noch keine Konten.");
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (cmd.getName().equalsIgnoreCase("zahlen") || cmd.getName().equalsIgnoreCase("oekoeco")) {
            if (args.length == 1) {
                List<String> suggestions = new ArrayList<>();
                for (Player player : Bukkit.getOnlinePlayers()) {
                    if (player.getName().toLowerCase().startsWith(args[0].toLowerCase())) {
                        suggestions.add(player.getName());
                    }
                }
                return suggestions;
            } else if (cmd.getName().equalsIgnoreCase("oekoeco") && args.length == 2) {
                List<String> suggestions = Arrays.asList("give", "take", "set");
                List<String> filteredSuggestions = new ArrayList<>();
                for (String suggestion : suggestions) {
                    if (suggestion.toLowerCase().startsWith(args[1].toLowerCase())) {
                        filteredSuggestions.add(suggestion);
                    }
                }
                return filteredSuggestions;
            }
        }
        return Collections.emptyList();
    }

    private static class Konten implements Wirtschaft {
        private final Map<UUID, Double> guthaben = new ConcurrentHashMap<>();
        private final Map<UUID, String> namen = new ConcurrentHashMap<>();
        private final File datei;
        private final JavaPlugin plugin;
        private volatile boolean schmutzig = false;

        public Konten(JavaPlugin plugin) {
            this.plugin = plugin;
            this.datei = new File(plugin.getDataFolder(), "konten.yml");
        }

        public void laden() {
            if (!datei.exists()) {
                return;
            }
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(datei);
            ConfigurationSection sek = cfg.getConfigurationSection("konten");
            if (sek != null) {
                for (String schluessel : sek.getKeys(false)) {
                    try {
                        UUID id = UUID.fromString(schluessel);
                        double stand = sek.getDouble(schluessel + ".stand");
                        guthaben.put(id, stand);
                        String name = sek.getString(schluessel + ".name");
                        if (name != null) {
                            namen.put(id, name);
                        }
                    } catch (Exception e) {
                        plugin.getLogger().warning("Fehler beim Laden des Kontos mit der ID " + schluessel);
                    }
                }
            }
        }

        public void speichern() {
            if (!schmutzig) {
                return;
            }
            YamlConfiguration cfg = new YamlConfiguration();
            for (Map.Entry<UUID, Double> entry : guthaben.entrySet()) {
                UUID id = entry.getKey();
                double wert = entry.getValue();
                cfg.set("konten." + id + ".stand", wert);
                cfg.set("konten." + id + ".name", namen.getOrDefault(id, "?"));
            }
            try {
                plugin.getDataFolder().mkdirs();
                cfg.save(datei);
            } catch (IOException e) {
                plugin.getLogger().warning("Fehler beim Speichern der Konten.");
            }
            schmutzig = false;
        }

        @Override
        public double stand(UUID spieler) {
            return guthaben.getOrDefault(spieler, plugin.getConfig().getDouble("startguthaben", 50.0));
        }

        @Override
        public boolean hatGenug(UUID spieler, double betrag) {
            return stand(spieler) + 0.0001 >= betrag;
        }

        @Override
        public boolean gutschreiben(UUID spieler, double betrag, String grund) {
            if (betrag <= 0) {
                return false;
            }
            double neuerStand = runden(stand(spieler) + betrag);
            guthaben.put(spieler, neuerStand);
            schmutzig = true;
            buchen(spieler, betrag, grund);
            return true;
        }

        @Override
        public boolean abbuchen(UUID spieler, double betrag, String grund) {
            if (betrag <= 0 || !hatGenug(spieler, betrag)) {
                return false;
            }
            double neuerStand = runden(stand(spieler) - betrag);
            guthaben.put(spieler, neuerStand);
            schmutzig = true;
            buchen(spieler, -betrag, grund);
            return true;
        }

        @Override
        public boolean ueberweisen(UUID von, UUID nach, double betrag) {
            if (betrag <= 0 || von.equals(nach)) {
                return false;
            }
            if (!abbuchen(von, betrag, "Ueberweisung an " + nach)) {
                return false;
            }
            if (!gutschreiben(nach, betrag, "Ueberweisung von " + von)) {
                // Gutschrift gescheitert - Abbuchung zuruecknehmen, sonst
                // verschwindet das Geld zwischen den beiden Konten.
                gutschreiben(von, betrag, "Ruecknahme fehlgeschlagener Ueberweisung");
                return false;
            }
            return true;
        }

        @Override
        public String formatieren(double betrag) {
            return String.format("%,.2f Sprossen", betrag);
        }

        @Override
        public List<Wirtschaft.Eintrag> bestenliste(int anzahl) {
            List<Wirtschaft.Eintrag> liste = new ArrayList<>();
            for (Map.Entry<UUID, Double> e : guthaben.entrySet()) {
                liste.add(new Wirtschaft.Eintrag(e.getKey(), namen.getOrDefault(e.getKey(), "Unbekannt"), e.getValue()));
            }
            liste.sort((a, b) -> Double.compare(b.stand(), a.stand()));
            if (liste.size() > anzahl) {
                return new ArrayList<>(liste.subList(0, anzahl));
            }
            return liste;
        }

        private void buchen(UUID id, double betrag, String grund) {
            try {
                plugin.getDataFolder().mkdirs();
                String zeile = LocalDateTime.now() + " | " + id + " | " + betrag + " | " + grund;
                Files.writeString(plugin.getDataFolder().toPath().resolve("kassenbuch.log"), zeile + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (Exception e) {
                plugin.getLogger().warning("Fehler beim Buchen der Transaktion.");
            }
        }

        public void merken(Player p) {
            namen.put(p.getUniqueId(), p.getName());
        }

        /** Merkt einen Namen auch ohne Player-Objekt, damit die Bestenliste lesbar bleibt. */
        public void namenMerken(UUID id, String name) {
            if (name != null && !name.isBlank()) {
                namen.put(id, name);
                schmutzig = true;
            }
        }

        private void setzen(UUID spieler, double betrag, String grund) {
            guthaben.put(spieler, betrag);
            schmutzig = true;
            buchen(spieler, betrag, grund);
        }

        private static double runden(double d) {
            return Math.round(d * 100.0) / 100.0;
        }
    }
}
