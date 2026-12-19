package com.oekodaddy.gruen;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.Tag;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import com.oekodaddy.api.Gruenkonto;
import com.oekodaddy.api.Wirtschaft;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.UUID;

public final class OekoGruen extends JavaPlugin implements Listener, CommandExecutor {

    private Konten konten;
    private Wirtschaft wirtschaft;
    private final Map<String, Pflanzung> belohnteOrte = new ConcurrentHashMap<>();
    private Staemme staemme;

    /** Was eine Pflanzung eingebracht hat - noetig, um sie exakt zurueckbuchen zu koennen. */
    private record Pflanzung(UUID pflanzer, int punkte, double lohn, long zeit) { }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        konten = new Konten(this);
        staemme = new Staemme(this);
        konten.laden();
        getServer().getServicesManager().register(Gruenkonto.class, konten, this, ServicePriority.Normal);
        wirtschaft = getServer().getServicesManager().load(Wirtschaft.class);
        if (wirtschaft == null) {
            getLogger().warning("OekoWirtschaft nicht gefunden - es gibt nur Punkte, keine Sprossen.");
        }
        getServer().getPluginManager().registerEvents(this, this);
        PluginCommand c = getCommand("gruen");
        if (c != null) c.setExecutor(this);
        c = getCommand("gruenliste");
        if (c != null) c.setExecutor(this);
        getServer().getScheduler().runTaskTimer(this, () -> konten.speichern(), 6000L, 6000L);
        getServer().getScheduler().runTaskTimer(this, () -> {
            long fenster = getConfig().getLong("ruecknahme-fenster-minuten", 120L) * 60000L;
            belohnteOrte.entrySet().removeIf(x -> System.currentTimeMillis() - x.getValue().zeit() > fenster);
        }, 6000L, 6000L);
    }

    @Override
    public void onDisable() {
        if (konten != null) konten.speichern();
    }

    @EventHandler(ignoreCancelled = true)
    public void aufSetzling(BlockPlaceEvent e) {
        if (!Tag.SAPLINGS.isTagged(e.getBlockPlaced().getType())) return;
        Player p = e.getPlayer();
        if (p.getGameMode() == GameMode.CREATIVE) return;
        String ort = schluessel(e.getBlockPlaced().getLocation());
        if (belohnteOrte.containsKey(ort)) return;
        int wert = getConfig().getInt("punkte-pro-setzling", 6);
        konten.aendern(p.getUniqueId(), wert, "Setzling gepflanzt");
        konten.pflanzenZaehlen(p.getUniqueId());
        double lohn = getConfig().getDouble("lohn-pro-setzling", 2.0);
        boolean bezahlt = false;
        if (wirtschaft != null && lohn > 0 && darfNochKassieren(p.getUniqueId())) {
            wirtschaft.gutschreiben(p.getUniqueId(), lohn, "Setzling gepflanzt");
            bezahlt = true;
        }
        // Erst jetzt merken - mit allem, was zurueckgebucht werden muesste.
        belohnteOrte.put(ort, new Pflanzung(p.getUniqueId(), wert,
                bezahlt ? lohn : 0.0, System.currentTimeMillis()));
        hinweis(p, "§a+" + wert + " Grünkonto" + (bezahlt ? " §7und §f" + wirtschaft.formatieren(lohn) : ""));
    }

    /**
     * Haelt fest, dass dieser Stamm von Hand gesetzt wurde. Sonst zaehlt
     * ein selbst gebauter Baum beim Abreissen wie eine Rodung.
     */
    @EventHandler(ignoreCancelled = true)
    public void aufStammGesetzt(BlockPlaceEvent e) {
        if (!Tag.LOGS.isTagged(e.getBlockPlaced().getType())) return;
        staemme.merken(e.getBlockPlaced());
    }

    @EventHandler(ignoreCancelled = true)
    public void aufStamm(BlockBreakEvent e) {
        if (!Tag.LOGS.isTagged(e.getBlock().getType())) return;
        // Selbst hingestellt? Dann war es kein Baum, also kein Abzug. Der
        // Vermerk verschwindet dabei gleich mit.
        if (staemme.vergessen(e.getBlock())) return;
        Player p = e.getPlayer();
        if (p.getGameMode() == GameMode.CREATIVE) return;
        konten.aendern(p.getUniqueId(), -getConfig().getInt("punkte-pro-stamm", 1), "Stamm abgebaut");
        konten.faellenZaehlen(p.getUniqueId());
        int neu = konten.stand(p.getUniqueId());
        if (neu == konten.sperrgrenze()) {
            p.sendMessage("§cDein Grünkonto ist auf " + neu + ". Pflanz nach, sonst zahlt grüne Arbeit nicht mehr.");
        }
        hinweis(p, (neu < 0 ? "§c" : "§7") + "Grünkonto: " + neu);
    }

    /**
     * Wer seinen eigenen, frisch belohnten Setzling wieder abbaut, bekommt
     * Punkte und Sprossen zurueckgebucht. Damit ergibt Pflanzen, Abbauen und
     * Woanders-Hinsetzen netto null statt immer neuer Punkte.
     *
     * Bewusst nur beim Pflanzer selbst: Sonst koennte jemand fremde Setzlinge
     * abbauen, um anderen das Gruenkonto zu verhageln.
     */
    @EventHandler(ignoreCancelled = true)
    public void aufSetzlingAbgebaut(BlockBreakEvent e) {
        if (!Tag.SAPLINGS.isTagged(e.getBlock().getType())) return;
        String ort = schluessel(e.getBlock().getLocation());
        Pflanzung pf = belohnteOrte.get(ort);
        if (pf == null) return;
        Player p = e.getPlayer();
        if (!pf.pflanzer().equals(p.getUniqueId())) return;

        belohnteOrte.remove(ort);
        konten.aendern(p.getUniqueId(), -pf.punkte(), "Setzling wieder abgebaut");
        konten.pflanzenZurueck(p.getUniqueId());
        if (pf.lohn() > 0 && wirtschaft != null) {
            wirtschaft.abbuchen(p.getUniqueId(), pf.lohn(), "Setzling wieder abgebaut");
        }
        hinweis(p, "§c-" + pf.punkte() + " Grünkonto §7(Setzling wieder entfernt)");
    }

    private void hinweis(Player p, String text) {
        p.sendActionBar(net.kyori.adventure.text.Component.text(text));
    }

    // Wie viele bezahlte Setzlinge ein Spieler in der laufenden Stunde schon hatte.
    private final Map<UUID, int[]> bezahlteSetzlinge = new ConcurrentHashMap<>();

    /**
     * Begrenzt, wie oft Pflanzen Geld bringt. Punkte gibt es weiterhin immer -
     * nur der Geldhahn ist gedrosselt, damit Pflanzen-Abbauen-Pflanzen keine
     * Gelddruckmaschine wird.
     */
    private boolean darfNochKassieren(UUID id) {
        int grenze = getConfig().getInt("bezahlte-setzlinge-pro-stunde", 30);
        if (grenze <= 0) {
            return true;
        }
        int stunde = (int) (System.currentTimeMillis() / 3600000L);
        int[] stand = bezahlteSetzlinge.get(id);
        if (stand == null || stand[0] != stunde) {
            stand = new int[] { stunde, 0 };
            bezahlteSetzlinge.put(id, stand);
        }
        if (stand[1] >= grenze) {
            return false;
        }
        stand[1]++;
        return true;
    }

    private static String schluessel(Location l) {
        return l.getWorld().getName() + ":" + l.getBlockX() + ":" + l.getBlockY() + ":" + l.getBlockZ();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (cmd.getName().equalsIgnoreCase("gruen")) {
            if (args.length == 0) {
                if (sender instanceof Player) {
                    Player p = (Player) sender;
                    konten.merken(p.getUniqueId(), p.getName());
                    int punkte = konten.stand(p.getUniqueId());
                    int gefaellt = konten.gefaellt(p.getUniqueId());
                    int gepflanzt = konten.gepflanzt(p.getUniqueId());
                    p.sendMessage("§2=== Dein Grünkonto ===");
                    p.sendMessage("§7Punkte: §f" + punkte);
                    p.sendMessage("§7Gefällt: §f" + gefaellt + "  §7Gepflanzt: §f" + gepflanzt);
                    p.sendMessage(konten.darfErnten(p.getUniqueId()) ? "§aGrüne Arbeit zahlt." : "§cGrüne Arbeit zahlt nicht - pflanz nach.");
                } else {
                    sender.sendMessage("§cBitte gib einen Namen an.");
                }
            } else if (args.length == 1) {
                OfflinePlayer op = Bukkit.getOfflinePlayer(args[0]);
                if (op.hasPlayedBefore() || op.isOnline()) {
                    int punkte = konten.stand(op.getUniqueId());
                    int gefaellt = konten.gefaellt(op.getUniqueId());
                    int gepflanzt = konten.gepflanzt(op.getUniqueId());
                    sender.sendMessage("§2=== Grünkonto von " + (op.getName() != null ? op.getName() : args[0]) + " ===");
                    sender.sendMessage("§7Punkte: §f" + punkte);
                    sender.sendMessage("§7Gefällt: §f" + gefaellt + "  §7Gepflanzt: §f" + gepflanzt);
                    sender.sendMessage(konten.darfErnten(op.getUniqueId()) ? "§aGrüne Arbeit zahlt." : "§cGrüne Arbeit zahlt nicht - pflanz nach.");
                } else {
                    sender.sendMessage("§cSpieler nicht gefunden.");
                }
            }
        } else if (cmd.getName().equalsIgnoreCase("gruenliste")) {
            List<String> liste = konten.besteListe(10);
            sender.sendMessage("§2=== Die grünsten Ökodaddys ===");
            if (liste.isEmpty()) {
                sender.sendMessage("§7Noch keine Einträge.");
            } else {
                for (int i = 0; i < liste.size(); i++) {
                    sender.sendMessage("§7" + (i + 1) + ". §f" + liste.get(i));
                }
            }
        }
        return true;
    }

    static class Konten implements Gruenkonto {
        private final Map<UUID, Integer> punkte = new ConcurrentHashMap<>();
        private final Map<UUID, Integer> gefaelltZ = new ConcurrentHashMap<>();
        private final Map<UUID, Integer> gepflanztZ = new ConcurrentHashMap<>();
        private final Map<UUID, String> namen = new ConcurrentHashMap<>();
        private final File datei;
        private final JavaPlugin plugin;
        private volatile boolean schmutzig = false;

        public Konten(JavaPlugin plugin) {
            this.plugin = plugin;
            this.datei = new File(plugin.getDataFolder(), "gruenkonten.yml");
        }

        public void laden() {
            if (!datei.exists()) return;
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(datei);
            ConfigurationSection section = cfg.getConfigurationSection("konten");
            if (section != null) {
                for (String uuidStr : section.getKeys(false)) {
                    try {
                        UUID uuid = UUID.fromString(uuidStr);
                        ConfigurationSection playerSection = section.getConfigurationSection(uuidStr);
                        punkte.put(uuid, playerSection.getInt("punkte", 0));
                        gefaelltZ.put(uuid, playerSection.getInt("gefaellt", 0));
                        gepflanztZ.put(uuid, playerSection.getInt("gepflanzt", 0));
                        namen.put(uuid, playerSection.getString("name", "Unbekannt"));
                    } catch (Exception e) {
                        plugin.getLogger().warning("Fehler beim Laden des Kontos für UUID: " + uuidStr);
                    }
                }
            }
        }

        public void speichern() {
            if (!schmutzig) return;
            schmutzig = false;
            plugin.getDataFolder().mkdirs();
            YamlConfiguration cfg = new YamlConfiguration();
            ConfigurationSection section = cfg.createSection("konten");
            for (UUID uuid : punkte.keySet()) {
                ConfigurationSection playerSection = section.createSection(uuid.toString());
                playerSection.set("punkte", punkte.get(uuid));
                playerSection.set("gefaellt", gefaelltZ.get(uuid));
                playerSection.set("gepflanzt", gepflanztZ.get(uuid));
                playerSection.set("name", namen.get(uuid));
            }
            try {
                cfg.save(datei);
            } catch (IOException e) {
                plugin.getLogger().warning("Fehler beim Speichern der Konten.");
            }
        }

        @Override
        public int stand(UUID spieler) {
            return punkte.getOrDefault(spieler, 0);
        }

        @Override
        public int aendern(UUID spieler, int delta, String grund) {
            int neuerStand = punkte.getOrDefault(spieler, 0) + delta;
            punkte.put(spieler, neuerStand);
            schmutzig = true;
            return neuerStand;
        }

        @Override
        public boolean darfErnten(UUID spieler) {
            return stand(spieler) > sperrgrenze();
        }

        @Override
        public int sperrgrenze() {
            return plugin.getConfig().getInt("sperrgrenze", -10);
        }

        @Override
        public int gefaellt(UUID spieler) {
            return gefaelltZ.getOrDefault(spieler, 0);
        }

        @Override
        public int gepflanzt(UUID spieler) {
            return gepflanztZ.getOrDefault(spieler, 0);
        }

        public void faellenZaehlen(UUID spieler) {
            gefaelltZ.merge(spieler, 1, Integer::sum);
            schmutzig = true;
        }

        /** Nimmt eine gezaehlte Pflanzung zurueck, ohne unter null zu fallen. */
        public void pflanzenZurueck(UUID id) {
            gepflanztZ.computeIfPresent(id, (k, v) -> v > 0 ? v - 1 : 0);
            schmutzig = true;
        }

        public void pflanzenZaehlen(UUID spieler) {
            gepflanztZ.merge(spieler, 1, Integer::sum);
            schmutzig = true;
        }

        public void merken(UUID id, String name) {
            if (name != null) namen.put(id, name);
        }

        public List<String> besteListe(int n) {
            List<Map.Entry<UUID, Integer>> entries = new ArrayList<>(punkte.entrySet());
            entries.sort((a, b) -> b.getValue().compareTo(a.getValue()));
            List<String> liste = new ArrayList<>();
            for (int i = 0; i < Math.min(n, entries.size()); i++) {
                Map.Entry<UUID, Integer> entry = entries.get(i);
                String name = namen.getOrDefault(entry.getKey(), "Unbekannt");
                liste.add(name + " - " + entry.getValue());
            }
            return liste;
        }
    }
}
