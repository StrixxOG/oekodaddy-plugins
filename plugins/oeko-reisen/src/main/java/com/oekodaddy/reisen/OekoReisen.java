package com.oekodaddy.reisen;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class OekoReisen extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {
    /** Ein gemerkter Ort. */
    public record Ort(String welt, double x, double y, double z, float gier, float nick) { }

    private final Map<UUID, Map<String, Ort>> heime = new ConcurrentHashMap<>();
    private final Map<String, Ort> warps = new ConcurrentHashMap<>();
    private final Map<UUID, String> namen = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> anfragen = new ConcurrentHashMap<>();   // Ziel -> Anfragender
    private final Map<UUID, Long> anfrageZeit = new ConcurrentHashMap<>();
    private final Map<UUID, Richtung> antwortRichtung = new ConcurrentHashMap<>();
    private final Map<UUID, Ort> ozurueck = new ConcurrentHashMap<>();
    private final Map<UUID, Ort> sterbeOrt = new ConcurrentHashMap<>();
    private Ort spawn;
    private volatile boolean schmutzig = false;

    /** Richtung der Teleportanfrage. */
    private enum Richtung { TO_ZIEL, HER_ZU_MIR }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        laden();
        getServer().getPluginManager().registerEvents(this, this);
        verdrahteBefehle();
        getServer().getScheduler().runTaskTimer(this, this::speichern, 6000L, 6000L);
    }

    @Override
    public void onDisable() {
        speichern();
    }

    private void verdrahteBefehle() {
        PluginCommand cmd;
        cmd = getCommand("heim"); if (cmd != null) { cmd.setExecutor(this); cmd.setTabCompleter(this); }
        cmd = getCommand("setzeheim"); if (cmd != null) { cmd.setExecutor(this); cmd.setTabCompleter(this); }
        cmd = getCommand("heimliste"); if (cmd != null) { cmd.setExecutor(this); cmd.setTabCompleter(this); }
        cmd = getCommand("warp"); if (cmd != null) { cmd.setExecutor(this); cmd.setTabCompleter(this); }
        cmd = getCommand("setzwarp"); if (cmd != null) { cmd.setExecutor(this); cmd.setTabCompleter(this); }
        cmd = getCommand("warps"); if (cmd != null) { cmd.setExecutor(this); cmd.setTabCompleter(this); }
        cmd = getCommand("spawn"); if (cmd != null) { cmd.setExecutor(this); cmd.setTabCompleter(this); }
        cmd = getCommand("setzspawn"); if (cmd != null) { cmd.setExecutor(this); cmd.setTabCompleter(this); }
        cmd = getCommand("tpa"); if (cmd != null) { cmd.setExecutor(this); cmd.setTabCompleter(this); }
        cmd = getCommand("tpja"); if (cmd != null) { cmd.setExecutor(this); cmd.setTabCompleter(this); }
        cmd = getCommand("tpnein"); if (cmd != null) { cmd.setExecutor(this); cmd.setTabCompleter(this); }
        cmd = getCommand("zurueck"); if (cmd != null) { cmd.setExecutor(this); cmd.setTabCompleter(this); }
        cmd = getCommand("tpher"); if (cmd != null) { cmd.setExecutor(this); cmd.setTabCompleter(this); }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player)) return false;
        Player p = (Player) sender;
        if (cmd.getName().equalsIgnoreCase("heim")) {
            return heim(p, args);
        } else if (cmd.getName().equalsIgnoreCase("setzeheim")) {
            return setzeheim(p, args);
        } else if (cmd.getName().equalsIgnoreCase("heimliste")) {
            return heimliste(p, args);
        } else if (cmd.getName().equalsIgnoreCase("warp")) {
            return warp(p, args);
        } else if (cmd.getName().equalsIgnoreCase("setzwarp")) {
            return setzwarp(p, args);
        } else if (cmd.getName().equalsIgnoreCase("warps")) {
            return warps(p, args);
        } else if (cmd.getName().equalsIgnoreCase("spawn")) {
            return spawn(p, args);
        } else if (cmd.getName().equalsIgnoreCase("setzspawn")) {
            return setzspawn(p, args);
        } else if (cmd.getName().equalsIgnoreCase("tpa")) {
            return tpa(p, args);
        } else if (cmd.getName().equalsIgnoreCase("tpja")) {
            return tpja(p, args);
        } else if (cmd.getName().equalsIgnoreCase("tpnein")) {
            return tpnein(p, args);
        } else if (cmd.getName().equalsIgnoreCase("zurueck")) {
            return zurueck(p, args);
        } else if (cmd.getName().equalsIgnoreCase("tpher")) {
            return tpher(p, args);
        } else {
            return false;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (!(sender instanceof Player)) return Collections.emptyList();
        Player p = (Player) sender;
        if (cmd.getName().equalsIgnoreCase("heim")) {
            return heimTabComplete(p, args);
        } else if (cmd.getName().equalsIgnoreCase("warp")) {
            return warpTabComplete(args);
        } else if (cmd.getName().equalsIgnoreCase("tpa")) {
            return tpaTabComplete(args);
        } else if (cmd.getName().equalsIgnoreCase("tpher")) {
            return tpaTabComplete(args);
        } else {
            return Collections.emptyList();
        }
    }

    // ---- Heim --------------------------------------------------------

    private boolean heim(Player p, String[] args) {
        if (args.length == 0) {
            heimliste(p, new String[0]);
            return true;
        }
        String sub = args[0].toLowerCase();
        if ("weg".equals(sub)) {
            return heimWeg(p, args);
        } else if ("umbenennen".equals(sub)) {
            return heimUmbenennen(p, args);
        }
        String name = sub;
        Map<String, Ort> playerHeime = heime.get(p.getUniqueId());
        if (playerHeime == null || !playerHeime.containsKey(name)) {
            p.sendMessage("§cEin Heim mit dem Namen §f" + name + " §cgibt es nicht.");
            return true;
        }
        bringe(p, playerHeime.get(name), name);
        return true;
    }

    /** Heim loeschen. */
    private boolean heimWeg(Player p, String[] args) {
        if (args.length < 2) {
            p.sendMessage("§cBitte gebe den Namen des Heims an: /heim weg <Name>");
            return true;
        }
        String name = args[1];
        Map<String, Ort> playerHeime = heime.get(p.getUniqueId());
        if (playerHeime == null || !playerHeime.containsKey(name)) {
            // vorhandene Namen nennen
            if (playerHeime != null && !playerHeime.isEmpty()) {
                p.sendMessage("§cEin Heim mit dem Namen §f" + name + " §cgibt es nicht.");
                p.sendMessage("§aVorhandene Heime: §f" + String.join(", ", playerHeime.keySet()));
            } else {
                p.sendMessage("§cEin Heim mit dem Namen §f" + name + " §cgibt es nicht. Du hast keine Heime.");
            }
            return true;
        }
        playerHeime.remove(name);
        schmutzig = true;
        p.sendMessage("§aHeim §f" + name + " §aloeschen.");
        return true;
    }

    /** Ein Heim umbenennen. */
    private boolean heimUmbenennen(Player p, String[] args) {
        if (args.length < 3) {
            p.sendMessage("§cBitte alt und neu name angeben: /heim umbenennen <alt> <neu>");
            return true;
        }
        Map<String, Ort> playerHeime = heime.get(p.getUniqueId());
        if (playerHeime == null || !playerHeime.containsKey(args[1])) {
            p.sendMessage("§cEin Heim mit dem Namen §f" + args[1] + " §cgibt es nicht.");
            return true;
        }
        if (playerHeime.containsKey(args[2])) {
            p.sendMessage("§cEin Heim mit dem Namen §f" + args[2] + " §cgibt es bereits.");
            return true;
        }
        Ort ort = playerHeime.remove(args[1]);
        playerHeime.put(args[2], ort);
        schmutzig = true;
        p.sendMessage("§aHeim §f" + args[1] + " §ain §f" + args[2] + " §aumbenannt.");
        return true;
    }

    private boolean setzeheim(Player p, String[] args) {
        String name = args.length > 0 ? args[0] : "zuhause";
        Map<String, Ort> playerHeime = heime.computeIfAbsent(p.getUniqueId(), k -> new ConcurrentHashMap<>());
        int maxHeime = getConfig().getInt("max-heime-pro-spieler", 3);
        if (playerHeime.size() >= maxHeime) {
            p.sendMessage("§cDu kannst maximal " + maxHeime + " Heime haben.");
            return true;
        }
        playerHeime.put(name, ortVon(p.getLocation()));
        schmutzig = true;
        p.sendMessage("§aHeim §f" + name + " §agelegt.");
        return true;
    }

    private boolean heimliste(Player p, String[] args) {
        Map<String, Ort> playerHeime = heime.get(p.getUniqueId());
        if (playerHeime == null || playerHeime.isEmpty()) {
            p.sendMessage("§cDu hast keine Heime.");
            return true;
        }
        StringBuilder sb = new StringBuilder("§aDeine Heime: ");
        for (String name : playerHeime.keySet()) {
            sb.append("§f").append(name).append("§a, ");
        }
        p.sendMessage(sb.toString().substring(0, sb.length() - 2));
        return true;
    }

    // ---- Warp --------------------------------------------------------

    private boolean warp(Player p, String[] args) {
        if (args.length == 0) {
            // Subcommand erkennen oder Warps auflisten
            if (args.length >= 1) {
                String sub = args[0].toLowerCase();
                if ("weg".equals(sub)) {
                    return warpWeg(p, args);
                }
            }
            warps(p, args);
            return true;
        }
        String name = args[0];
        Ort ort = warps.get(name);
        if (ort == null) {
            p.sendMessage("§cWarp §f" + name + " §cgibt es nicht.");
            p.sendMessage("§aVerfügbare Warps: §f" + String.join(", ", warps.keySet()));
            return true;
        }
        bringe(p, ort, name);
        return true;
    }

    /** Warp loeschen. */
    private boolean warpWeg(Player p, String[] args) {
        if (!p.hasPermission("oeko.warp.setzen")) {
            p.sendMessage("§cDu hast keine Berechtigung, Warps zu loeschen.");
            return true;
        }
        if (args.length < 2) {
            p.sendMessage("§cBitte gebe den Namen des Warps an: /warp weg <Name>");
            return true;
        }
        String name = args[1];
        if (!warps.containsKey(name)) {
            if (!warps.isEmpty()) {
                p.sendMessage("§cEin Warp mit dem Namen §f" + name + " §cgibt es nicht.");
                p.sendMessage("§aVerfügbare Warps: §f" + String.join(", ", warps.keySet()));
            } else {
                p.sendMessage("§cEs gibt keine Warps.");
            }
            return true;
        }
        warps.remove(name);
        schmutzig = true;
        p.sendMessage("§aWarp §f" + name + " §aloeschen.");
        return true;
    }

    private boolean setzwarp(Player p, String[] args) {
        if (!p.hasPermission("oeko.warp.setzen")) {
            p.sendMessage("§cDu hast keine Berechtigung, einen Warp zu setzen.");
            return true;
        }
        if (args.length == 0) {
            p.sendMessage("§cBitte gib einen Warpnamen an.");
            return true;
        }
        String name = args[0];
        warps.put(name, ortVon(p.getLocation()));
        schmutzig = true;
        p.sendMessage("§aWarp §f" + name + " §agelegt.");
        return true;
    }

    private boolean warps(Player p, String[] args) {
        if (warps.isEmpty()) {
            p.sendMessage("§cEs gibt keine Warps.");
            return true;
        }
        p.sendMessage("§aVerfügbare Warps: §f" + String.join(", ", warps.keySet()));
        return true;
    }

    // ---- Spawn -------------------------------------------------------

    private boolean spawn(Player p, String[] args) {
        if (spawn != null) {
            bringe(p, spawn, "Spawn");
        } else {
            Location worldSpawn = p.getWorld().getSpawnLocation();
            p.teleport(worldSpawn);
            p.sendMessage("§aAngekommen: §fSpawn");
        }
        return true;
    }

    private boolean setzspawn(Player p, String[] args) {
        if (!p.hasPermission("oeko.admin")) {
            p.sendMessage("§cDu hast keine Berechtigung, den Spawn zu setzen.");
            return true;
        }
        spawn = ortVon(p.getLocation());
        schmutzig = true;
        p.sendMessage("§aSpawn §agelegt.");
        return true;
    }

    // ---- TPA / TPAHIER ------------------------------------------------

    private boolean tpa(Player p, String[] args) {
        if (args.length == 0) {
            p.sendMessage("§cBitte gib einen Spielernamen an.");
            return true;
        }
        Player ziel = Bukkit.getPlayer(args[0]);
        if (ziel == null || !ziel.isOnline()) {
            p.sendMessage("§cDer Spieler §f" + args[0] + " §cgibt es nicht oder ist offline.");
            return true;
        }
        if (ziel.getUniqueId().equals(p.getUniqueId())) {
            p.sendMessage("§cDu kannst dich nicht selbst teleportieren.");
            return true;
        }
        anfragen.put(ziel.getUniqueId(), p.getUniqueId());
        anfrageZeit.put(ziel.getUniqueId(), System.currentTimeMillis());
        antwortRichtung.put(ziel.getUniqueId(), Richtung.TO_ZIEL);
        ziel.sendMessage("§aTeleportanfrage von §f" + p.getName() + " §aangenommen. Nutze §f/tpja §aoder §f/tpnein §aum zu antworten.");
        p.sendMessage("§aAnfrage an §f" + ziel.getName() + " §aangegeben.");
        return true;
    }

    /** Richtung umkehren: der Andere kommt zu Mir. Gleiche Anfragen-Lage wie /tpa. */
    private boolean tpher(Player p, String[] args) {
        if (args.length == 0) {
            p.sendMessage("§cBitte gib einen Spielernamen an: /tpher <Name>");
            return true;
        }
        Player ziel = Bukkit.getPlayer(args[0]);
        if (ziel == null || !ziel.isOnline()) {
            p.sendMessage("§cDer Spieler §f" + args[0] + " §cgibt es nicht oder ist offline.");
            return true;
        }
        if (ziel.getUniqueId().equals(p.getUniqueId())) {
            p.sendMessage("§cDu kannst dich nicht selbst teleportieren.");
            return true;
        }
        // Gleiche Map teilen: Ziel -> Fragender, Richtung markieren
        anfragen.put(ziel.getUniqueId(), p.getUniqueId());
        antwortRichtung.put(ziel.getUniqueId(), Richtung.HER_ZU_MIR);
        anfrageZeit.put(ziel.getUniqueId(), System.currentTimeMillis());
        ziel.sendMessage("§a§f" + p.getName() + " §amoechte zu Dir. Nutze §f/tpja §aumzukommen oder §f/tpnein §zum Ablehnen.");
        p.sendMessage("§aAnfrage an §f" + ziel.getName() + " §agegeben: Er/Sie kommt zu Dir.");
        return true;
    }

    private boolean tpja(Player p, String[] args) {
        UUID zielId = anfragen.get(p.getUniqueId());
        if (zielId == null) {
            p.sendMessage("§cDu hast keine offene Teleportanfrage.");
            return true;
        }
        long anfragezeit = anfrageZeit.get(zielId);
        long tpaFrist = getConfig().getLong("tpa-frist-sekunden", 60) * 1000;
        if (System.currentTimeMillis() - anfragezeit > tpaFrist) {
            p.sendMessage("§cDie Anfrage ist abgelaufen.");
            anfragen.remove(p.getUniqueId());
            anfrageZeit.remove(p.getUniqueId());
            antwortRichtung.remove(p.getUniqueId());
            return true;
        }
        Player anfragender = Bukkit.getPlayer(zielId);
        if (anfragender == null || !anfragender.isOnline()) {
            p.sendMessage("§cDer Anfragende §f" + namen.get(zielId) + " §cgibt es nicht oder ist offline.");
            anfragen.remove(p.getUniqueId());
            anfrageZeit.remove(p.getUniqueId());
            antwortRichtung.remove(p.getUniqueId());
            return true;
        }
        Richtung richtung = antwortRichtung.remove(p.getUniqueId());
        // Standard: TO_ZIEL = Ziel teleported sich zu Anfragender (klassisches /tpa)
        // HER_ZU_MIR = Anfragender teleported sich zu Ziel (klassisches /tpher)
        if (richtung == Richtung.HER_ZU_MIR) {
            bringe(anfragender, ortVon(p.getLocation()), "zu " + p.getName());
        } else {
            bringe(p, ortVon(anfragender.getLocation()), "zu " + anfragender.getName());
        }
        anfragen.remove(p.getUniqueId());
        anfrageZeit.remove(p.getUniqueId());
        p.sendMessage("§aTeleport erfolgreich.");
        anfragender.sendMessage("§aTeleport erfolgreich.");
        return true;
    }

    private boolean tpnein(Player p, String[] args) {
        UUID zielId = anfragen.get(p.getUniqueId());
        if (zielId == null) {
            p.sendMessage("§cDu hast keine offene Teleportanfrage.");
            return true;
        }
        Player anfragender = Bukkit.getPlayer(zielId);
        if (anfragender != null && anfragender.isOnline()) {
            anfragender.sendMessage("§cDer Spieler §f" + p.getName() + " §ahat deine Teleportanfrage abgelehnt.");
        }
        p.sendMessage("§aDu hast die Teleportanfrage abgelehnt.");
        anfragen.remove(p.getUniqueId());
        anfrageZeit.remove(p.getUniqueId());
        antwortRichtung.remove(p.getUniqueId());
        return true;
    }

    // ---- ZURUECK -----------------------------------------------------

    private boolean zurueck(Player p, String[] args) {
        Ort ort = ozurueck.get(p.getUniqueId());
        if (ort == null) {
            ort = sterbeOrt.get(p.getUniqueId());
            if (ort == null) {
                p.sendMessage("§cEs gibt keinen Ort, zu dem du zurück könnten.");
                return true;
            }
        }
        bringe(p, ort, "Zurück");
        ozurueck.remove(p.getUniqueId());
        sterbeOrt.remove(p.getUniqueId());
        return true;
    }

    // ---- TabComplete -------------------------------------------------

    private List<String> heimTabComplete(Player p, String[] args) {
        if (args.length == 1) {
            List<String> vorschlaege = new ArrayList<>();
            vorschlaege.add("weg");
            vorschlaege.add("umbenennen");
            Map<String, Ort> playerHeime = heime.get(p.getUniqueId());
            if (playerHeime != null) {
                vorschlaege.addAll(playerHeime.keySet());
            }
            return vorschlaege;
        }
        if (args.length == 2 && "umbenennen".equalsIgnoreCase(args[1])) {
            Map<String, Ort> playerHeime = heime.get(p.getUniqueId());
            if (playerHeime != null) {
                return new ArrayList<>(playerHeime.keySet());
            }
        }
        return Collections.emptyList();
    }

    private List<String> warpTabComplete(String[] args) {
        if (args.length == 1) {
            return new ArrayList<>(warps.keySet());
        }
        return Collections.emptyList();
    }

    private List<String> tpaTabComplete(String[] args) {
        if (args.length == 1) {
            List<String> onlinePlayers = new ArrayList<>();
            for (Player player : Bukkit.getOnlinePlayers()) {
                onlinePlayers.add(player.getName());
            }
            return onlinePlayers;
        }
        return Collections.emptyList();
    }

    // ---- Hilfsmethoden -----------------------------------------------

    private static Ort ortVon(Location l) {
        return new Ort(l.getWorld().getName(), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch());
    }

    private Location nach(Ort o) {
        World w = Bukkit.getWorld(o.welt());
        if (w == null) return null;
        return new Location(w, o.x(), o.y(), o.z(), o.gier(), o.nick());
    }

    private void bringe(Player p, Ort o, String wohin) {
        Location l = nach(o);
        if (l == null) {
            p.sendMessage("§cDie Welt dazu gibt es nicht mehr.");
            return;
        }
        p.teleport(l);
        p.sendMessage("§aAngekommen: §f" + wohin);
    }

    // ---- Speichern / Laden -------------------------------------------

    private void speichern() {
        if (!schmutzig) return;
        schmutzig = false;
        File dataFolder = getDataFolder();
        if (!dataFolder.exists()) dataFolder.mkdirs();
        File configFile = new File(dataFolder, "reisen.yml");
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(configFile);
        try {
            for (Map.Entry<UUID, Map<String, Ort>> e : heime.entrySet()) {
                String id = e.getKey().toString();
                for (Map.Entry<String, Ort> h : e.getValue().entrySet()) {
                    String pfad = "heime." + id + "." + h.getKey();
                    Ort o = h.getValue();
                    cfg.set(pfad + ".welt", o.welt());
                    cfg.set(pfad + ".x", o.x());
                    cfg.set(pfad + ".y", o.y());
                    cfg.set(pfad + ".z", o.z());
                    cfg.set(pfad + ".gier", (double) o.gier());
                    cfg.set(pfad + ".nick", (double) o.nick());
                }
            }
            for (Map.Entry<String, Ort> e : warps.entrySet()) {
                String pfad = "warps." + e.getKey();
                Ort o = e.getValue();
                cfg.set(pfad + ".welt", o.welt());
                cfg.set(pfad + ".x", o.x());
                cfg.set(pfad + ".y", o.y());
                cfg.set(pfad + ".z", o.z());
                cfg.set(pfad + ".gier", (double) o.gier());
                cfg.set(pfad + ".nick", (double) o.nick());
            }
            if (spawn != null) {
                cfg.set("spawn.welt", spawn.welt());
                cfg.set("spawn.x", spawn.x());
                cfg.set("spawn.y", spawn.y());
                cfg.set("spawn.z", spawn.z());
                cfg.set("spawn.gier", (double) spawn.gier());
                cfg.set("spawn.nick", (double) spawn.nick());
            }
            cfg.save(configFile);
        } catch (IOException e) {
            getLogger().severe("Fehler beim Speichern der Konfiguration: " + e.getMessage());
        }
    }

    private void laden() {
        File configFile = new File(getDataFolder(), "reisen.yml");
        if (!configFile.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(configFile);
        try {
            ConfigurationSection heimeSection = cfg.getConfigurationSection("heime");
            if (heimeSection != null) {
                for (String uuidStr : heimeSection.getKeys(false)) {
                    UUID uuid = UUID.fromString(uuidStr);
                    ConfigurationSection playerHeimeSection = heimeSection.getConfigurationSection(uuidStr);
                    if (playerHeimeSection != null) {
                        Map<String, Ort> playerHeime = new ConcurrentHashMap<>();
                        for (String name : playerHeimeSection.getKeys(false)) {
                            ConfigurationSection ortSection = playerHeimeSection.getConfigurationSection(name);
                            if (ortSection != null) {
                                String welt = ortSection.getString("welt");
                                double x = ortSection.getDouble("x");
                                double y = ortSection.getDouble("y");
                                double z = ortSection.getDouble("z");
                                float gier = (float) ortSection.getDouble("gier");
                                float nick = (float) ortSection.getDouble("nick");
                                playerHeime.put(name, new Ort(welt, x, y, z, gier, nick));
                            }
                        }
                        heime.put(uuid, playerHeime);
                    }
                }
            }
            ConfigurationSection warpsSection = cfg.getConfigurationSection("warps");
            if (warpsSection != null) {
                for (String name : warpsSection.getKeys(false)) {
                    ConfigurationSection ortSection = warpsSection.getConfigurationSection(name);
                    if (ortSection != null) {
                        String welt = ortSection.getString("welt");
                        double x = ortSection.getDouble("x");
                        double y = ortSection.getDouble("y");
                        double z = ortSection.getDouble("z");
                        float gier = (float) ortSection.getDouble("gier");
                        float nick = (float) ortSection.getDouble("nick");
                        warps.put(name, new Ort(welt, x, y, z, gier, nick));
                    }
                }
            }
            ConfigurationSection spawnSection = cfg.getConfigurationSection("spawn");
            if (spawnSection != null) {
                String welt = spawnSection.getString("welt");
                double x = spawnSection.getDouble("x");
                double y = spawnSection.getDouble("y");
                double z = spawnSection.getDouble("z");
                float gier = (float) spawnSection.getDouble("gier");
                float nick = (float) spawnSection.getDouble("nick");
                spawn = new Ort(welt, x, y, z, gier, nick);
            }
            ConfigurationSection namenSection = cfg.getConfigurationSection("namen");
            if (namenSection != null) {
                for (String uuidStr : namenSection.getKeys(false)) {
                    UUID uuid = UUID.fromString(uuidStr);
                    String name = namenSection.getString(uuidStr);
                    if (name != null) {
                        namen.put(uuid, name);
                    }
                }
            }
        } catch (Exception e) {
            getLogger().severe("Fehler beim Laden der Konfiguration: " + e.getMessage());
        }
    }

    // ---- Events ------------------------------------------------------

    /** Letzten Ort vor Teleport merken, aber nicht wenn bereits /zurueck. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void aufTeleport(PlayerTeleportEvent e) {
        Player p = e.getPlayer();
        // Nur bei aktivem Teleport, nicht bei Reset
        if (e.getCause() == PlayerTeleportEvent.TeleportCause.PLUGIN
                || e.getCause() == PlayerTeleportEvent.TeleportCause.COMMAND) {
            ozurueck.put(p.getUniqueId(), ortVon(e.getFrom()));
        }
    }

    /** Todesort merken. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void aufTod(PlayerDeathEvent e) {
        Player p = e.getEntity();
        sterbeOrt.put(p.getUniqueId(), ortVon(e.getEntity().getLocation()));
    }

    @EventHandler
    public void aufBeitritt(PlayerJoinEvent e) {
        namen.put(e.getPlayer().getUniqueId(), e.getPlayer().getName());
        schmutzig = true;
    }
}
