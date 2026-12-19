package com.oekodaddy.berufe;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.plugin.java.JavaPlugin;
import com.oekodaddy.api.Wirtschaft;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class OekoBerufe extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {
    /** Ein Beruf: was er heisst und was er je Block zahlt. */
    public record Beruf(String id, String name, String beschreibung,
                        Map<Material, Double> abbauen, Map<Material, Double> setzen) { }

    private Wirtschaft wirtschaft;                       // darf null sein
    private final Map<String, Beruf> berufe = new LinkedHashMap<>();
    private final Map<UUID, Set<String>> gewaehlt = new ConcurrentHashMap<>();
    private final Map<UUID, Double> verdient = new ConcurrentHashMap<>();
    private final Map<UUID, String> namen = new ConcurrentHashMap<>();
    private volatile boolean schmutzig = false;
    private final Map<String, Long> ortsschutz = new ConcurrentHashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        wirtschaft = getServer().getServicesManager().load(Wirtschaft.class);
        if (wirtschaft == null) getLogger().warning("OekoWirtschaft fehlt - es gibt keinen Lohn.");
        berufeLaden();
        datenLaden();
        getServer().getPluginManager().registerEvents(this, this);
        PluginCommand berufCmd = getCommand("beruf");
        if (berufCmd != null) {
            berufCmd.setExecutor(this);
            berufCmd.setTabCompleter(this);
        }
        PluginCommand berufeCmd = getCommand("berufe");
        if (berufeCmd != null) {
            berufeCmd.setExecutor(this);
        }
        getServer().getScheduler().runTaskTimer(this, this::speichern, 6000L, 6000L);
        getServer().getScheduler().runTaskTimer(this, this::raeumeOrtsschutz, 6000L, 6000L);
    }

    private void berufeLaden() {
        ConfigurationSection berufeSection = getConfig().getConfigurationSection("berufe");
        if (berufeSection != null) {
            for (String id : berufeSection.getKeys(false)) {
                try {
                    String name = berufeSection.getString(id + ".name", "Unbekannt");
                    String beschreibung = berufeSection.getString(id + ".beschreibung", "Keine Beschreibung");
                    ConfigurationSection abbauenSection = berufeSection.getConfigurationSection(id + ".abbauen");
                    ConfigurationSection setzenSection = berufeSection.getConfigurationSection(id + ".setzen");
                    Map<Material, Double> abbauen = new HashMap<>();
                    if (abbauenSection != null) {
                        for (String mat : abbauenSection.getKeys(false)) {
                            Material material = Material.matchMaterial(mat);
                            if (material != null) {
                                abbauen.put(material, abbauenSection.getDouble(mat, 0.0));
                            } else {
                                getLogger().warning("Unbekanntes Material: " + mat);
                            }
                        }
                    }
                    Map<Material, Double> setzen = new HashMap<>();
                    if (setzenSection != null) {
                        for (String mat : setzenSection.getKeys(false)) {
                            Material material = Material.matchMaterial(mat);
                            if (material != null) {
                                setzen.put(material, setzenSection.getDouble(mat, 0.0));
                            } else {
                                getLogger().warning("Unbekanntes Material: " + mat);
                            }
                        }
                    }
                    berufe.put(id, new Beruf(id, name, beschreibung, abbauen, setzen));
                } catch (Exception e) {
                    getLogger().warning("Fehler beim Laden des Berufs " + id + ": " + e.getMessage());
                }
            }
        }
    }

    /**
     * Holt die Spielerdaten zurueck. Ohne das waere jeder Neustart ein
     * Verlust: gewaehlter Beruf und Verdienst stehen nur im Arbeitsspeicher.
     */
    private void datenLaden() {
        File dataFile = new File(getDataFolder(), "berufe-daten.yml");
        if (!dataFile.exists()) return;
        YamlConfiguration data = YamlConfiguration.loadConfiguration(dataFile);
        ConfigurationSection spielerSection = data.getConfigurationSection("spieler");
        if (spielerSection == null) return;
        int count = 0;
        for (String uuidStr : spielerSection.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(uuidStr);
                Set<String> gewaehltList = new HashSet<>(spielerSection.getStringList(uuidStr + ".gewaehlt"));
                if (!gewaehltList.isEmpty()) {
                    gewaehlt.put(uuid, gewaehltList);
                }
                Double verdientVal = spielerSection.getDouble(uuidStr + ".verdient");
                if (verdientVal != 0.0) {
                    verdient.put(uuid, verdientVal);
                }
                String name = spielerSection.getString(uuidStr + ".name");
                if (name != null) {
                    namen.put(uuid, name);
                }
                count++;
            } catch (IllegalArgumentException e) {
                // unlesbare UUID wird uebersprungen
            }
        }
        getLogger().info(count + " Spielerdaten geladen.");
    }

    private void lohn(Player p, Block b, boolean abgebaut) {
        if (wirtschaft == null) return;
        if (p.getGameMode() == GameMode.CREATIVE) return;
        Set<String> meine = gewaehlt.get(p.getUniqueId());
        if (meine == null || meine.isEmpty()) return;

        // Derselbe Ort zahlt hoechstens einmal je Minute.
        String ort = b.getWorld().getName() + ":" + b.getX() + ":" + b.getY() + ":" + b.getZ();
        Long zuletzt = ortsschutz.get(ort);
        long jetzt = System.currentTimeMillis();
        if (zuletzt != null && jetzt - zuletzt < 60000L) return;

        double summe = 0.0;
        for (String id : meine) {
            Beruf be = berufe.get(id);
            if (be == null) continue;
            Double d = abgebaut ? be.abbauen().get(b.getType()) : be.setzen().get(b.getType());
            if (d != null) summe += d;
        }
        if (summe <= 0.0) return;
        ortsschutz.put(ort, jetzt);
        wirtschaft.gutschreiben(p.getUniqueId(), summe, "Arbeitslohn");
        verdient.merge(p.getUniqueId(), summe, Double::sum);
        schmutzig = true;
    }

    @EventHandler(ignoreCancelled = true)
    public void aufAbbau(BlockBreakEvent e) { lohn(e.getPlayer(), e.getBlock(), true); }

    @EventHandler(ignoreCancelled = true)
    public void aufAufbau(BlockPlaceEvent e) { lohn(e.getPlayer(), e.getBlock(), false); }

    private void raeumeOrtsschutz() {
        long jetzt = System.currentTimeMillis();
        ortsschutz.entrySet().removeIf(entry -> jetzt - entry.getValue() > 600000);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) return true;
        Player p = (Player) sender;
        if (command.getName().equalsIgnoreCase("beruf")) {
            if (args.length == 0) {
                return berufOhneArgument(p);
            } else if (args.length == 2 && args[0].equalsIgnoreCase("waehle")) {
                return berufWaehle(p, args[1]);
            } else if (args.length == 2 && args[0].equalsIgnoreCase("weg")) {
                return berufWeg(p, args[1]);
            } else if (args.length == 1 && args[0].equalsIgnoreCase("liste")) {
                return berufListe(p);
            }
        } else if (command.getName().equalsIgnoreCase("berufe")) {
            return berufeAnzeigen(p);
        }
        return false;
    }

    private boolean berufOhneArgument(Player p) {
        Set<String> meine = gewaehlt.get(p.getUniqueId());
        if (meine == null || meine.isEmpty()) {
            p.sendMessage("§7Du hast keine Berufe gewählt. Verwende §6/beruf wähle <id>§7.");
            return true;
        }
        p.sendMessage("§7Deine Berufe:");
        for (String id : meine) {
            Beruf b = berufe.get(id);
            if (b != null) {
                p.sendMessage("§6" + b.name() + "§7 - " + b.beschreibung());
            }
        }
        double meinVerdienst = verdient.getOrDefault(p.getUniqueId(), 0.0);
        p.sendMessage("§7Bisher verdient: §6" + wirtschaft.formatieren(meinVerdienst));
        p.sendMessage("§7Verwende §6/beruf wähle <id>§7, um einen Beruf zu wählen.");
        return true;
    }

    private boolean berufWaehle(Player p, String id) {
        Beruf b = berufe.get(id);
        if (b == null) {
            p.sendMessage("§cUnbekannter Beruf. Verwende §6/beruf wähle <id>§c.");
            p.sendMessage("§7Verfügbare Berufe:");
            for (Beruf beruf : berufe.values()) {
                p.sendMessage("§6" + beruf.id() + "§7 - " + beruf.name());
            }
            return true;
        }
        Set<String> meine = gewaehlt.computeIfAbsent(p.getUniqueId(), k -> new HashSet<>());
        int maxBerufe = getConfig().getInt("berufe-pro-spieler", 2);
        if (meine.size() >= maxBerufe) {
            p.sendMessage("§cDu kannst maximal " + maxBerufe + " Berufe haben.");
            return true;
        }
        if (meine.add(id)) {
            p.sendMessage("§7Du hast den Beruf §6" + b.name() + "§7 gewählt.");
            schmutzig = true;
        } else {
            p.sendMessage("§7Du hast bereits den Beruf §6" + b.name() + "§7.");
        }
        return true;
    }

    private boolean berufWeg(Player p, String id) {
        Set<String> meine = gewaehlt.get(p.getUniqueId());
        if (meine == null || !meine.contains(id)) {
            p.sendMessage("§cDu hast diesen Beruf nicht.");
            return true;
        }
        if (meine.remove(id)) {
            p.sendMessage("§7Du hast den Beruf §6" + berufe.get(id).name() + "§7 abgelegt.");
            schmutzig = true;
        }
        return true;
    }

    private boolean berufListe(Player p) {
        List<Map.Entry<UUID, Double>> sortedVerdienst = new ArrayList<>(verdient.entrySet());
        sortedVerdienst.sort(Map.Entry.<UUID, Double>comparingByValue().reversed());
        p.sendMessage("§7Bestenliste:");
        for (int i = 0; i < Math.min(sortedVerdienst.size(), 10); i++) {
            Map.Entry<UUID, Double> entry = sortedVerdienst.get(i);
            String name = namen.getOrDefault(entry.getKey(), "Unbekannt");
            p.sendMessage("§7" + (i + 1) + ". §f" + name + " §7- §6" + wirtschaft.formatieren(entry.getValue()));
        }
        return true;
    }

    private boolean berufeAnzeigen(Player p) {
        p.sendMessage("§7Verfügbare Berufe:");
        for (Beruf b : berufe.values()) {
            p.sendMessage("§6" + b.id() + "§7 - " + b.name() + "§7 - " + b.beschreibung());
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player)) return Collections.emptyList();
        if (command.getName().equalsIgnoreCase("beruf")) {
            if (args.length == 1) {
                return Arrays.asList("waehle", "weg", "liste");
            } else if (args.length == 2) {
                if (args[0].equalsIgnoreCase("waehle")) {
                    return new ArrayList<>(berufe.keySet());
                } else if (args[0].equalsIgnoreCase("weg")) {
                    Set<String> meine = gewaehlt.get(((Player) sender).getUniqueId());
                    if (meine != null) {
                        return new ArrayList<>(meine);
                    }
                }
            }
        }
        return Collections.emptyList();
    }

    private void speichern() {
        if (!schmutzig) return;
        schmutzig = false;
        File dataFile = new File(getDataFolder(), "berufe-daten.yml");
        YamlConfiguration data = new YamlConfiguration();
        for (Map.Entry<UUID, Set<String>> entry : gewaehlt.entrySet()) {
            String uuid = entry.getKey().toString();
            data.set("spieler." + uuid + ".gewaehlt", new ArrayList<>(entry.getValue()));
            data.set("spieler." + uuid + ".verdient", verdient.get(entry.getKey()));
            data.set("spieler." + uuid + ".name", namen.get(entry.getKey()));
        }
        try {
            data.save(dataFile);
        } catch (IOException e) {
            getLogger().warning("Fehler beim Speichern der Daten: " + e.getMessage());
        }
    }

    @Override
    public void onDisable() {
        speichern();
    }
}
