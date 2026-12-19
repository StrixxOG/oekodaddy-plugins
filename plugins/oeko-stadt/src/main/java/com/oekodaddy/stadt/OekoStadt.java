package com.oekodaddy.stadt;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.OfflinePlayer;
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
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.plugin.java.JavaPlugin;
import com.oekodaddy.api.Wirtschaft;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class OekoStadt extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {
    private Wirtschaft wirtschaft;
    private final Map<String, Plot> plots = new ConcurrentHashMap<>();
    private final Map<UUID, String> namen = new ConcurrentHashMap<>();
    private volatile boolean schmutzig = false;
    private Rand rand;
    private Verbund verbund;
    private RandMenue randMenue;
    private Flaggen flaggen;
    private Grundstueck grundstueck;
    private StadtSpawn stadtSpawn;
    private Plotverkauf plotverkauf;
    private FlaggenMenue flaggenMenue;

    public record Plot(int gx, int gz, UUID besitzer, double preis, long gekauft, Set<UUID> mitglieder) { }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        wirtschaft = getServer().getServicesManager().load(Wirtschaft.class);
        if (wirtschaft == null) {
            getLogger().warning("OekoWirtschaft fehlt - Grundstuecke sind gratis.");
        }
        getServer().getPluginManager().registerEvents(this, this);
        rand = new Rand(this);
        verbund = new Verbund(this);
        verbund.laden();
        randMenue = new RandMenue(this, rand, verbund);
        // Die Flaggen fragen beim Hauptplugin nach, welches Grundstueck
        // an einer Stelle liegt - so kennen sie dessen Innenleben nicht.
        flaggen = new Flaggen(this, this::plotAn);
        flaggen.laden();
        getServer().getPluginManager().registerEvents(flaggen, this);
        flaggenMenue = new FlaggenMenue(this, flaggen);
        grundstueck = new Grundstueck(this, this::plotAn);
        stadtSpawn = new StadtSpawn(this);
        plotverkauf = new Plotverkauf(this, new Plotverkauf.Stadt() {
            @Override
            public Plot plotAn(Location l) { return OekoStadt.this.plotAn(l); }
            @Override
            public void uebertragen(Plot plot, java.util.UUID neu) {
                // Mitglieder des alten Besitzers fallen weg - sonst
                // duerfte der Vorbesitzer weiter mitbauen.
                Plot frisch = new Plot(plot.gx(), plot.gz(), neu, plot.preis(),
                                       System.currentTimeMillis(),
                                       new java.util.HashSet<java.util.UUID>());
                plots.put(id(plot.gx(), plot.gz()), frisch);
                speichern();
                World w = Bukkit.getWorld(getConfig().getString("welt", "stadt"));
                if (w != null) {
                    org.bukkit.OfflinePlayer o = Bukkit.getOfflinePlayer(neu);
                    String name = o.getName() == null ? "?" : o.getName();
                    grundstueck.anzeigeSetzen(w, frisch, name);
                }
            }
        }, wirtschaft);
        getServer().getPluginManager().registerEvents(grundstueck, this);
        getServer().getPluginManager().registerEvents(flaggenMenue, this);
        getServer().getPluginManager().registerEvents(randMenue, this);
        laden();
        PluginCommand homeCmd = getCommand("home");
        if (homeCmd != null) { homeCmd.setExecutor(this); homeCmd.setTabCompleter(this); }
        PluginCommand stadtCmd = getCommand("stadt");
        if (stadtCmd != null) {
            stadtCmd.setExecutor(this);
            stadtCmd.setTabCompleter(this);
        }
        PluginCommand plotCmd = getCommand("plot");
        if (plotCmd != null) {
            plotCmd.setExecutor(this);
            plotCmd.setTabCompleter(this);
        }
        getServer().getScheduler().runTaskTimer(this, this::speichern, 6000L, 6000L);
        // Verlorene Tafeln nachsetzen. Beim Kauf entsteht eine Tafel nur
        // ein einziges Mal - war der Bereich damals nicht geladen oder hat
        // jemand Entities aufgeraeumt, kam sie nie wieder. Alle 30 Sekunden
        // nachsehen kostet fast nichts, weil ungeladene Chunks uebersprungen
        // werden.
        getServer().getScheduler().runTaskTimer(this, () -> {
            World w = Bukkit.getWorld(getConfig().getString("welt", "stadt"));
            if (w == null) return;
            grundstueck.pflegen(w, plots.values(), pl -> {
                org.bukkit.OfflinePlayer o = Bukkit.getOfflinePlayer(pl.besitzer());
                return o.getName() == null ? "?" : o.getName();
            });
        }, 200L, 600L);
        getLogger().info("OekoStadt bereit, " + plots.size() + " Grundstuecke geladen.");
    }

    @Override
    public void onDisable() {
        if (flaggen != null) flaggen.speichern();
        speichern();
    }

    private int strassenBreite() {
        return getConfig().getInt("strassen-breite", 5);
    }

    private int periode() {
        return getConfig().getInt("plot-groesse", 32) + getConfig().getInt("strassen-breite", 5);
    }

    private int raster(int weltKoordinate) {
        return Math.floorDiv(weltKoordinate, periode());
    }

    private boolean istStrasse(int x, int z) {
        int g = getConfig().getInt("plot-groesse", 32);
        return Math.floorMod(x, periode()) >= g || Math.floorMod(z, periode()) >= g;
    }

    private static String id(int gx, int gz) {
        return gx + ":" + gz;
    }

    private Plot plotAn(Location l) {
        if (!inStadtwelt(l)) return null;
        if (istStrasse(l.getBlockX(), l.getBlockZ())) {
            // Nach dem Zusammenlegen ist der Weg Teil der Flaeche.
            // Dann zaehlt er als eines der beiden Grundstuecke.
            if (verbund == null) return null;
            String[] paar = verbund.paarFuer(l.getBlockX(), l.getBlockZ());
            if (paar == null) return null;
            return plots.get(paar[0]);
        }
        return plots.get(id(raster(l.getBlockX()), raster(l.getBlockZ())));
    }

    private boolean inStadtwelt(Location l) {
        String welt = getConfig().getString("welt", "");
        if (welt == null || welt.isEmpty()) return true;
        return l.getWorld() != null && l.getWorld().getName().equalsIgnoreCase(welt);
    }

    /**
     * Darf dieser Spieler fremde Grundstuecke anfassen? Nur mit OP oder mit
     * dem vollen Stadtrecht oeko.stadt.* - sonst nichts.
     *
     * Vorher reichte oeko.stadt.andere, und das hatte die Moderatorengruppe.
     * Damit konnte ein Moderator fremde und unvergebene Grundstuecke
     * abbauen und die Strasse aufreissen. Betreuen heisst nicht bauen.
     */
    private boolean darfFremde(Player p) {
        return p.isOp() || p.hasPermission("oeko.stadt.*");
    }


    /**
     * Groesste Zahl N, fuer die der Spieler oeko.stadt.limit.N hat.
     * Vorbild ist plots.plot.<N> aus PlotSquared. Ohne passenden Knoten
     * gilt der Wert aus der config.yml. -1 bedeutet unbegrenzt.
     */
    private int grenzeAus(Player p, String bereich, String schluessel, int vorgabe) {
        if (p.hasPermission("oeko." + bereich + ".limit.unbegrenzt")) return -1;
        int beste = -2;
        for (org.bukkit.permissions.PermissionAttachmentInfo i : p.getEffectivePermissions()) {
            if (!i.getValue()) continue;
            String n = i.getPermission();
            String vorn = "oeko." + bereich + ".limit.";
            if (!n.startsWith(vorn)) continue;
            try {
                beste = Math.max(beste, Integer.parseInt(n.substring(vorn.length())));
            } catch (NumberFormatException ignored) {
                // "unbegrenzt" und aehnliches ueberspringen
            }
        }
        return beste >= 0 ? beste : getConfig().getInt(schluessel, vorgabe);
    }

    private boolean darfBauen(Player p, Location l) {
        if (darfFremde(p)) return true;
        if (!inStadtwelt(l)) return true;
        if (istStrasse(l.getBlockX(), l.getBlockZ())) {
            // Auf einer zusammengelegten Strasse gehoert die Flaeche zum
            // Grundstueck - dort darf der Besitzer bauen.
            if (verbund != null) {
                // Nicht die Nachbarn raten: der Verbund weiss genau, welche
                // beiden Grundstuecke zu diesem Streifen gehoeren. Sonst
                // koennte ein angrenzender Besitzer auf fremdem Grund bauen.
                String[] paar = verbund.paarFuer(l.getBlockX(), l.getBlockZ());
                if (paar != null) {
                    for (String k : paar) {
                        Plot teil = plots.get(k);
                        if (teil != null && (teil.besitzer().equals(p.getUniqueId())
                                          || teil.mitglieder().contains(p.getUniqueId()))) {
                            return true;
                        }
                    }
                }
            }
            return getConfig().getBoolean("strasse-bebaubar", false);
        }
        Plot plot = plots.get(id(raster(l.getBlockX()), raster(l.getBlockZ())));
        if (plot == null) return false;
        return plot.besitzer().equals(p.getUniqueId()) || plot.mitglieder().contains(p.getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void aufAbbau(BlockBreakEvent e) {
        if (!darfBauen(e.getPlayer(), e.getBlock().getLocation())) {
            e.setCancelled(true);
            e.getPlayer().sendMessage("§cHier darfst du nicht bauen.");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void aufAufbau(BlockPlaceEvent e) {
        if (!darfBauen(e.getPlayer(), e.getBlock().getLocation())) {
            e.setCancelled(true);
            e.getPlayer().sendMessage("§cHier darfst du nicht bauen.");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void aufBenutzen(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getClickedBlock() == null) return;
        if (!darfBauen(e.getPlayer(), e.getClickedBlock().getLocation())) {
            e.setCancelled(true);
        }
    }

    private double preisFuer(UUID spieler) {
        long eigene = plots.values().stream()
                .filter(x -> x.besitzer().equals(spieler)).count();
        // Das erste Grundstueck ist gratis - wer neu ist, soll sofort
        // anfangen koennen statt erst sparen zu muessen.
        if (eigene == 0 && getConfig().getBoolean("erstes-gratis", true)) {
            return 0.0;
        }
        double grund = getConfig().getDouble("grundpreis", 2500.0);
        double faktor = getConfig().getDouble("preis-steigerung", 1.6);
        return grund * Math.pow(faktor, eigene);
    }

    private void speichern() {
        if (!schmutzig) return;
        schmutzig = false;
        File plotsFile = new File(getDataFolder(), "plots.yml");
        getDataFolder().mkdirs();
        YamlConfiguration cfg = new YamlConfiguration();
        ConfigurationSection plotsSection = cfg.createSection("plots");
        for (Map.Entry<String, Plot> entry : plots.entrySet()) {
            Plot plot = entry.getValue();
            ConfigurationSection plotSection = plotsSection.createSection(entry.getKey());
            plotSection.set("besitzer", plot.besitzer().toString());
            plotSection.set("preis", plot.preis());
            plotSection.set("gekauft", plot.gekauft());
            plotSection.set("mitglieder", plot.mitglieder().stream().map(UUID::toString).toList());
        }
        ConfigurationSection namenSection = cfg.createSection("namen");
        for (Map.Entry<UUID, String> entry : namen.entrySet()) {
            namenSection.set(entry.getKey().toString(), entry.getValue());
        }
        try {
            cfg.save(plotsFile);
        } catch (IOException ex) {
            getLogger().warning("Fehler beim Speichern der Grundstuecke: " + ex.getMessage());
        }
    }

    private void laden() {
        File plotsFile = new File(getDataFolder(), "plots.yml");
        if (!plotsFile.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(plotsFile);
        ConfigurationSection plotsSection = cfg.getConfigurationSection("plots");
        if (plotsSection != null) {
            for (String key : plotsSection.getKeys(false)) {
                ConfigurationSection plotSection = plotsSection.getConfigurationSection(key);
                if (plotSection != null) {
                    try {
                        UUID besitzer = UUID.fromString(plotSection.getString("besitzer"));
                        double preis = plotSection.getDouble("preis");
                        long gekauft = plotSection.getLong("gekauft");
                        Set<UUID> mitglieder = ConcurrentHashMap.newKeySet();
                        List<String> mitgliederStrings = plotSection.getStringList("mitglieder");
                        for (String m : mitgliederStrings) {
                            mitglieder.add(UUID.fromString(m));
                        }
                        plots.put(key, new Plot(Integer.parseInt(key.split(":")[0]), Integer.parseInt(key.split(":")[1]), besitzer, preis, gekauft, mitglieder));
                    } catch (Exception ex) {
                        getLogger().warning("Fehler beim Laden des Grundstuecks " + key + ": " + ex.getMessage());
                    }
                }
            }
        }
        ConfigurationSection namenSection = cfg.getConfigurationSection("namen");
        if (namenSection != null) {
            for (String key : namenSection.getKeys(false)) {
                try {
                    namen.put(UUID.fromString(key), namenSection.getString(key));
                } catch (Exception ex) {
                    getLogger().warning("Fehler beim Laden des Spielernamens " + key + ": " + ex.getMessage());
                }
            }
        }
    }

    /** Die eigenen Grundstuecke, immer in derselben Reihenfolge. */
    private List<Plot> eigene(Player p) {
        return plots.values().stream()
                .filter(x -> x.besitzer().equals(p.getUniqueId()))
                .sorted(Comparator.comparingInt(x -> x.gx() * 1000 + x.gz()))
                .toList();
    }

    /**
     * /home bringt auf das eigene Grundstueck. Mit mehreren Grundstuecken
     * waehlt eine Nummer aus, /home liste zeigt sie an.
     */
    private boolean befehlHome(Player p, String[] args) {
        List<Plot> meine = eigene(p);
        if (meine.isEmpty()) {
            p.sendMessage("§cDu hast noch kein Grundstück. §7Mit §f/stadt auto §7bekommst du eines.");
            return true;
        }
        if (args.length >= 1 && args[0].equalsIgnoreCase("liste")) {
            p.sendMessage("§2=== Deine Grundstücke ===");
            for (int i = 0; i < meine.size(); i++) {
                Plot x = meine.get(i);
                p.sendMessage("§a" + (i + 1) + " §7- " + x.gx() + ":" + x.gz());
            }
            p.sendMessage("§7Mit §f/home <Nummer> §7kommst du hin.");
            return true;
        }
        int num = 0;
        if (args.length >= 1) {
            try {
                num = Integer.parseInt(args[0]) - 1;
            } catch (NumberFormatException ex) {
                p.sendMessage("§cVerwendung: §f/home [Nummer] §7oder §f/home liste");
                return true;
            }
        }
        if (num < 0 || num >= meine.size()) {
            p.sendMessage("§cSo viele Grundstücke hast du nicht. §7Du hast §f"
                          + meine.size() + "§7.");
            return true;
        }
        Plot plot = meine.get(num);
        World w = Bukkit.getWorld(getConfig().getString("welt", "stadt"));
        if (w == null) {
            p.sendMessage("§cDie Stadtwelt ist nicht geladen.");
            return true;
        }
        // Vor dem Grundstueck landen, nicht mittendrin - dort steht oft
        // schon etwas gebautes.
        p.teleport(grundstueck.vorDem(w, plot));
        p.sendMessage("§aWillkommen zu Hause. §7Grundstück §f" + plot.gx() + ":" + plot.gz()
                      + (meine.size() > 1 ? " §7(" + (num + 1) + " von " + meine.size() + ")" : ""));
        return true;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) return true;
        Player p = (Player) sender;
        if (command.getName().equalsIgnoreCase("home")) {
            return befehlHome(p, args);
        }
        if (args.length == 0) {
            World sw = Bukkit.getWorld(getConfig().getString("welt", "stadt"));
            if (sw == null) {
                p.sendMessage("§cDie Stadtwelt ist nicht geladen.");
                return true;
            }
            p.teleport(stadtSpawn.ankunft(sw));
            p.sendMessage("§aWillkommen in der Stadt! §7Freies Grundstück suchen und /stadt kaufen.");
            return true;
        }
        if (args[0].equalsIgnoreCase("hilfe")) {
            p.sendMessage("§2=== Ökodaddy Stadt ===");
            p.sendMessage("§a/stadt info §7- wem gehört dieses Grundstück");
            p.sendMessage("§a/stadt kaufen §7- das Grundstück unter dir kaufen");
            p.sendMessage("§a/stadt verkaufen §7- zurückgeben");
            p.sendMessage("§a/stadt mitglied <hinzu|weg> <Name> §7- jemanden mitbauen lassen");
            p.sendMessage("\u00a7a/stadt rand \u00a77- Auswahlfenster für den Rand deines Grundstücks");
            p.sendMessage("\u00a7a/stadt flaggen \u00a77- Einstellungen deines Grundstuecks");
            p.sendMessage("\u00a7a/stadt spawn \u00a77- zum Stadtplatz");
            p.sendMessage("\u00a7a/stadt verkaufen <Spieler> <Preis> \u00a77- an einen Mitspieler verkaufen");
            p.sendMessage("\u00a7a/stadt ablehnen \u00a77- ein Angebot ausschlagen");
            p.sendMessage("\u00a7a/stadt auto \u00a77- freies Grundstueck nehmen und hin");
            p.sendMessage("\u00a7a/stadt zusammenlegen \u00a77- mit dem Nachbargrundstück vereinen, in das du schaust");
            p.sendMessage("§a/stadt liste §7- deine Grundstücke");
            p.sendMessage("§a/stadt tp <Nummer> §7- zu deinem Grundstück");
            return true;
        }
        if (args[0].equalsIgnoreCase("info")) {
            Location l = p.getLocation();
            if (istStrasse(l.getBlockX(), l.getBlockZ())) {
                p.sendMessage("§7Du stehst auf der Straße.");
            } else {
                Plot plot = plotAn(l);
                if (plot == null) {
                    p.sendMessage("§7Dieses Grundstück ist frei. Preis: §6" + wirtschaft.formatieren(preisFuer(p.getUniqueId())) + " §7- /stadt kaufen");
                } else {
                    p.sendMessage("§7Besitzer: §f" + namen.getOrDefault(plot.besitzer(), "Unbekannt") + " §7Grundstück §f" + plot.gx() + ":" + plot.gz() + " §7Mitglieder: §f" + plot.mitglieder().size());
                }
            }
            return true;
        }
        if (args[0].equalsIgnoreCase("zusammenlegen")) {
            Location l = p.getLocation();
            if (!inStadtwelt(l)) {
                p.sendMessage("\u00a7cDas geht nur in der Stadtwelt.");
                return true;
            }
            Plot hier = plotAn(l);
            if (hier == null) {
                p.sendMessage("\u00a7cStell dich auf eines deiner Grundst\u00fccke.");
                return true;
            }
            if (!hier.besitzer().equals(p.getUniqueId())) {
                p.sendMessage("\u00a7cDas ist nicht dein Grundst\u00fcck.");
                return true;
            }
            // Ohne Angabe zaehlt die Blickrichtung - einfach in Richtung
            // des Nachbargrundstuecks schauen. Eine Himmelsrichtung darf
            // man trotzdem angeben, etwa wenn man nach unten schaut.
            int dx = 0, dz = 0;
            if (args.length >= 2) {
                String r = args[1].toLowerCase();
                if (r.startsWith("nord")) dz = -1;
                else if (r.startsWith("sued") || r.startsWith("sud") || r.startsWith("s\u00fcd")) dz = 1;
                else if (r.startsWith("ost")) dx = 1;
                else if (r.startsWith("west")) dx = -1;
                else {
                    p.sendMessage("\u00a7cRichtung nicht erkannt. M\u00f6glich: nord, sued, ost, west.");
                    return true;
                }
            } else {
                // getFacing liefert immer eine der vier waagerechten Richtungen.
                BlockFace blick = p.getFacing();
                dx = blick.getModX();
                dz = blick.getModZ();
                if (dx == 0 && dz == 0) {
                    p.sendMessage("\u00a7cSchau in Richtung des Nachbargrundstücks.");
                    return true;
                }
            }
            Plot nachbar = plots.get(id(hier.gx() + dx, hier.gz() + dz));
            if (nachbar == null) {
                p.sendMessage("\u00a7cIn diese Richtung ist kein gekauftes Grundst\u00fcck.");
                return true;
            }
            if (!nachbar.besitzer().equals(p.getUniqueId())) {
                p.sendMessage("\u00a7cDas Nachbargrundst\u00fcck geh\u00f6rt dir nicht.");
                return true;
            }
            if (verbund.verbunden(hier, nachbar)) {
                p.sendMessage("\u00a77Die beiden sind schon zusammengelegt.");
                return true;
            }
            double preis = getConfig().getDouble("zusammenlegen-preis", 5000.0);
            if (wirtschaft != null && !wirtschaft.abbuchen(p.getUniqueId(), preis, "Grundstuecke zusammenlegen")) {
                p.sendMessage("\u00a7cDaf\u00fcr brauchst du \u00a76" + wirtschaft.formatieren(preis) + "\u00a7c.");
                return true;
            }
            // Hatte eines der beiden schon einen Rand? Material jetzt merken -
            // nach dem Verbinden liegen Teile davon nicht mehr auf dem
            // aeusseren Ring und waeren nicht mehr zu finden.
            String hierId = hier.gx() + ":" + hier.gz();
            String nachbarId = nachbar.gx() + ":" + nachbar.gz();
            Material altRand = rand.erkennen(l.getWorld(), verbund.gruppe(hierId), verbund);
            if (altRand == null) {
                altRand = rand.erkennen(l.getWorld(), verbund.gruppe(nachbarId), verbund);
            }
            verbund.verbinden(hier, nachbar);
            int n = verbund.strasseFuellen(l.getWorld(), hier, nachbar, Material.GRASS_BLOCK);
            p.sendMessage("\u00a7aZusammengelegt. \u00a77" + n + " Bl\u00f6cke Stra\u00dfe sind jetzt Wiese.");
            if (altRand != null) {
                // Rand ueber die neue Gesamtform ziehen. setzen() raeumt dabei
                // die alte Grenze in der Mitte selbst ab.
                int rn = rand.setzen(l.getWorld(), verbund.gruppe(hierId), verbund, altRand);
                p.sendMessage("\u00a77Rand angepasst: \u00a7f" + rn + "\u00a77 Bl\u00f6cke, die alte Grenze in der Mitte ist weg.");
            }
            if (wirtschaft != null) {
                p.sendMessage("\u00a77Kosten: \u00a76" + wirtschaft.formatieren(preis));
            }
            return true;
        }
        if (args[0].equalsIgnoreCase("spawn")) {
            World ssw = Bukkit.getWorld(getConfig().getString("welt", "stadt"));
            if (ssw == null) {
                p.sendMessage("\u00a7cDie Stadtwelt ist nicht geladen.");
                return true;
            }
            if (args.length >= 2 && args[1].equalsIgnoreCase("bauen")) {
                if (!p.hasPermission("oeko.admin")) {
                    p.sendMessage("\u00a7cDaf\u00fcr fehlt dir das Recht.");
                    return true;
                }
                int n = stadtSpawn.bauen(ssw);
                ssw.setSpawnLocation(stadtSpawn.ankunft(ssw));
                p.teleport(stadtSpawn.ankunft(ssw));
                p.sendMessage("\u00a7aStadtplatz gebaut: \u00a7f" + n + "\u00a7a Bl\u00f6cke.");
                return true;
            }
            p.teleport(stadtSpawn.ankunft(ssw));
            p.sendMessage("\u00a7aWillkommen auf dem Stadtplatz.");
            return true;
        }
        if (args[0].equalsIgnoreCase("flaggen")) {
            Location l = p.getLocation();
            Plot plot = plotAn(l);
            if (plot == null) {
                p.sendMessage("\u00a7cStell dich auf dein Grundst\u00fcck.");
                return true;
            }
            if (!plot.besitzer().equals(p.getUniqueId()) && !darfFremde(p)) {
                p.sendMessage("\u00a7cDas ist nicht dein Grundst\u00fcck.");
                return true;
            }
            flaggenMenue.oeffnen(p, plot);
            return true;
        }
        if (args[0].equalsIgnoreCase("auto")) {
            World aw = Bukkit.getWorld(getConfig().getString("welt", "stadt"));
            if (aw == null) {
                p.sendMessage("\u00a7cDie Stadtwelt ist nicht geladen.");
                return true;
            }
            int grenze = grenzeAus(p, "stadt", "plots-pro-spieler", 5);
            if (grenze >= 0 && plots.values().stream()
                    .filter(x -> x.besitzer().equals(p.getUniqueId())).count() >= grenze) {
                p.sendMessage("\u00a7cDu hast schon die erlaubte Zahl an Grundst\u00fccken.");
                return true;
            }
            // Spiralfoermig vom Mittelpunkt nach aussen suchen, damit die
            // Stadt zusammenhaengend waechst statt zu zerfasern.
            int gx = 0, gz = 0, dx = 0, dz = -1;
            int gefundenX = Integer.MIN_VALUE, gefundenZ = 0;
            for (int i = 0; i < 40000; i++) {
                if (!plots.containsKey(id(gx, gz))
                        && !stadtSpawn.istSpawnPlot(gx, gz)) {
                    gefundenX = gx; gefundenZ = gz; break;
                }
                if (gx == gz || (gx < 0 && gx == -gz) || (gx > 0 && gx == 1 - gz)) {
                    int t = dx; dx = -dz; dz = t;
                }
                gx += dx; gz += dz;
            }
            if (gefundenX == Integer.MIN_VALUE) {
                p.sendMessage("\u00a7cEs ist gerade kein Grundst\u00fcck frei.");
                return true;
            }
            double preis = preisFuer(p.getUniqueId());
            if (preis > 0 && wirtschaft != null && !wirtschaft.hatGenug(p.getUniqueId(), preis)) {
                p.sendMessage("\u00a7cDaf\u00fcr reichen deine Sprossen nicht. Preis: \u00a7f"
                        + wirtschaft.formatieren(preis));
                return true;
            }
            if (preis > 0 && wirtschaft != null && !wirtschaft.abbuchen(p.getUniqueId(), preis, "Grundstueck kaufen")) {
                p.sendMessage("\u00a7cDie Zahlung ist fehlgeschlagen.");
                return true;
            }
            plots.put(id(gefundenX, gefundenZ), new Plot(gefundenX, gefundenZ,
                    p.getUniqueId(), preis, System.currentTimeMillis(),
                    ConcurrentHashMap.newKeySet()));
            namen.put(p.getUniqueId(), p.getName());
            schmutzig = true;
            Plot autoPlot = plots.get(id(gefundenX, gefundenZ));
            grundstueck.anzeigeSetzen(aw, autoPlot, p.getName());
            int px = gefundenX * periode() + getConfig().getInt("plot-groesse", 32) / 2;
            int pz = gefundenZ * periode() + getConfig().getInt("plot-groesse", 32) / 2;
            p.teleport(grundstueck.vorDem(aw, autoPlot));
            p.sendMessage("\u00a7aGrundst\u00fcck \u00a7f" + gefundenX + ":" + gefundenZ
                    + "\u00a7a geh\u00f6rt dir jetzt. \u00a77Einstellungen mit \u00a7f/stadt flaggen");
            return true;
        }
        if (args[0].equalsIgnoreCase("rand")) {
            Location l = p.getLocation();
            if (!inStadtwelt(l)) {
                p.sendMessage("§cDas geht nur in der Stadtwelt.");
                return true;
            }
            Plot plot = plotAn(l);
            if (plot == null) {
                p.sendMessage("§cHier gehört kein Grundstück jemandem.");
                return true;
            }
            // Mitglieder duerfen bauen, aber der Rand ist Sache des Besitzers.
            if (!plot.besitzer().equals(p.getUniqueId()) && !darfFremde(p)) {
                p.sendMessage("§cDas ist nicht dein Grundstück.");
                return true;
            }
            if (args.length < 2) {
                // Ohne Angabe das Auswahlfenster zeigen - Materialnamen
                // tippen muss niemand. Mit Angabe geht es weiterhin direkt.
                randMenue.oeffnen(p, plot);
                return true;
            }
            if (args[1].equalsIgnoreCase("weg")) {
                p.sendMessage("§a" + rand.entfernen(l.getWorld(), verbund.gruppe(plot.gx() + ":" + plot.gz()), verbund) + " Randblöcke abgeräumt.");
                return true;
            }
            Material stoff = Material.matchMaterial(args[1]);
            if (!Rand.erlaubt(stoff)) {
                p.sendMessage("§cDas geht nicht als Rand. Erlaubt sind Stufen, Laub, Zäune, Mauern, Teppiche, Knöpfe, Fackeln und Laternen.");
                return true;
            }
            p.sendMessage("§a" + rand.setzen(l.getWorld(), verbund.gruppe(plot.gx() + ":" + plot.gz()), verbund, stoff) + " Randblöcke gesetzt.");
            return true;
        }
        if (args[0].equalsIgnoreCase("kaufen")) {
            // Liegt ein Angebot eines Mitspielers vor, geht das vor dem
            // gewoehnlichen Kauf von der Stadt.
            if (plotverkauf.annehmen(p)) {
                return true;
            }
            Location l = p.getLocation();
            if (!inStadtwelt(l)) {
                p.sendMessage("§cHier gibt es keine Grundstücke.");
                return true;
            }
            if (istStrasse(l.getBlockX(), l.getBlockZ())) {
                p.sendMessage("§cAuf der Straße kannst du nicht kaufen.");
                return true;
            }
            Plot plot = plotAn(l);
            if (plot != null) {
                p.sendMessage("§cDas gehört schon jemandem.");
                return true;
            }
            if (stadtSpawn.istSpawnPlot(raster(l.getBlockX()), raster(l.getBlockZ()))) {
                p.sendMessage("\u00a7cDas ist der Stadtplatz. Der geh\u00f6rt allen.");
                return true;
            }
            int grenze = grenzeAus(p, "stadt", "plots-pro-spieler", 5);
            if (grenze >= 0 && plots.values().stream().filter(x -> x.besitzer().equals(p.getUniqueId())).count() >= grenze) {
                p.sendMessage("§cDu hast schon die erlaubte Zahl an Grundstücken.");
                return true;
            }
            double preis = preisFuer(p.getUniqueId());
            if (preis > 0 && wirtschaft != null && !wirtschaft.hatGenug(p.getUniqueId(), preis)) {
                p.sendMessage("§cDafür reichen deine Sprossen nicht. Preis: §f" + wirtschaft.formatieren(preis));
                return true;
            }
            if (preis > 0 && wirtschaft != null && !wirtschaft.abbuchen(p.getUniqueId(), preis, "Grundstueck kaufen")) {
                p.sendMessage("§cDie Zahlung ist fehlgeschlagen.");
                return true;
            }
            int gx = raster(l.getBlockX());
            int gz = raster(l.getBlockZ());
            plots.put(id(gx, gz), new Plot(gx, gz, p.getUniqueId(), preis, System.currentTimeMillis(), ConcurrentHashMap.newKeySet()));
            namen.put(p.getUniqueId(), p.getName());
            schmutzig = true;
            Plot neuerPlot = plots.get(id(gx, gz));
            grundstueck.anzeigeSetzen(l.getWorld(), neuerPlot, p.getName());
            // Vor das Grundstueck, nicht mittendrin - so sieht man zuerst
            // die ganze Flaeche.
            p.teleport(grundstueck.vorDem(l.getWorld(), neuerPlot));
            p.sendMessage("§aGekauft! §7Grundstück §f" + gx + ":" + gz + " §7für §6" + wirtschaft.formatieren(preis));
            return true;
        }
        if (args[0].equalsIgnoreCase("verkaufen") && args.length >= 3) {
            Player kaeufer = Bukkit.getPlayerExact(args[1]);
            if (kaeufer == null) {
                p.sendMessage("§cDieser Spieler ist nicht online.");
                return true;
            }
            double preis;
            try {
                preis = Double.parseDouble(args[2]);
            } catch (NumberFormatException ex) {
                p.sendMessage("§cDas ist keine Zahl. §7/stadt verkaufen <Spieler> <Preis>");
                return true;
            }
            plotverkauf.anbieten(p, kaeufer, preis);
            return true;
        }
        if (args[0].equalsIgnoreCase("ablehnen")) {
            plotverkauf.ablehnen(p);
            return true;
        }
        if (args[0].equalsIgnoreCase("verkaufen")) {
            Location l = p.getLocation();
            Plot plot = plotAn(l);
            if (plot == null) {
                p.sendMessage("§cDu besitzt dieses Grundstück nicht.");
                return true;
            }
            if (!plot.besitzer().equals(p.getUniqueId()) && !darfFremde(p)) {
                p.sendMessage("§cDu bist nicht der Besitzer dieses Grundstücks.");
                return true;
            }
            // --- war es zusammengelegt? Dann alles zurueckbauen ---
            String vid = id(plot.gx(), plot.gz());
            Set<String> gruppeVorher = verbund.gruppe(vid);
            Set<String> partner = verbund.partner(vid);
            Material altRand = rand.erkennen(l.getWorld(), gruppeVorher, verbund);
            // Erst den Rand der GANZEN alten Flaeche abraeumen - danach laesst
            // sich die verbleibende Form sauber neu einfassen.
            rand.entfernen(l.getWorld(), gruppeVorher, verbund);
            Material belag = Material.matchMaterial(
                    getConfig().getString("strasse-belag", "SMOOTH_STONE"));
            Material strich = Material.matchMaterial(
                    getConfig().getString("strasse-strich", "WHITE_CONCRETE"));
            int zurueck = 0;
            for (String pid : partner) {
                Plot anderer = plots.get(pid);
                if (anderer != null && belag != null) {
                    zurueck += verbund.strasseZurueckbauen(l.getWorld(), plot, anderer, belag, strich);
                }
            }
            int geloest = verbund.trennenAlle(vid);

            double rueckkauf = plot.preis() * getConfig().getDouble("rueckkauf-anteil", 0.5);
            if (wirtschaft != null) {
                wirtschaft.gutschreiben(p.getUniqueId(), rueckkauf, "Grundstueck verkaufen");
            }
            // Nur wegstellen, wenn man wirklich darauf steht - sonst
            // reisst es jemanden grundlos aus der Gegend.
            if (plotAn(p.getLocation()) != null
                    && plotAn(p.getLocation()).gx() == plot.gx()
                    && plotAn(p.getLocation()).gz() == plot.gz()) {
                p.teleport(grundstueck.vorDem(l.getWorld(), plot));
            }
            grundstueck.anzeigeEntfernen(l.getWorld(), plot);
            plots.remove(id(plot.gx(), plot.gz()));
            schmutzig = true;
            p.sendMessage("§aVerkauft! §7Du hast §6" + wirtschaft.formatieren(rueckkauf) + " §7erstattet.");
            if (geloest > 0) {
                // Die verbleibenden Grundstuecke wieder einfassen - mit dem
                // Material, das vorher schon drauflag.
                if (altRand != null) {
                    Set<String> schon = new HashSet<>();
                    for (String pid : partner) {
                        if (!plots.containsKey(pid) || schon.contains(pid)) continue;
                        Set<String> g = verbund.gruppe(pid);
                        schon.addAll(g);
                        rand.setzen(l.getWorld(), g, verbund, altRand);
                    }
                }
                p.sendMessage("\u00a77" + geloest + " Zusammenlegung(en) gel\u00f6st, \u00a7f"
                        + zurueck + "\u00a77 Bl\u00f6cke Stra\u00dfe wieder aufgebaut.");
            }
            return true;
        }
        if (args[0].equalsIgnoreCase("mitglied")) {
            if (args.length < 3) {
                p.sendMessage("§cVerwendung: /stadt mitglied <hinzu|weg> <Name>");
                return true;
            }
            Location l = p.getLocation();
            Plot plot = plotAn(l);
            if (plot == null) {
                p.sendMessage("§cDu besitzt dieses Grundstück nicht.");
                return true;
            }
            if (!plot.besitzer().equals(p.getUniqueId()) && !darfFremde(p)) {
                p.sendMessage("§cDu bist nicht der Besitzer dieses Grundstücks.");
                return true;
            }
            OfflinePlayer target = Bukkit.getOfflinePlayer(args[2]);
            if (!target.hasPlayedBefore()) {
                p.sendMessage("§cDieser Spieler existiert nicht.");
                return true;
            }
            UUID targetUUID = target.getUniqueId();
            if (args[1].equalsIgnoreCase("hinzu")) {
                plot.mitglieder().add(targetUUID);
                schmutzig = true;
                p.sendMessage("§a" + target.getName() + " wurde als Mitglied hinzugefuegt.");
            } else if (args[1].equalsIgnoreCase("weg")) {
                plot.mitglieder().remove(targetUUID);
                schmutzig = true;
                p.sendMessage("§a" + target.getName() + " wurde als Mitglied entfernt.");
            } else {
                p.sendMessage("§cVerwendung: /stadt mitglied <hinzu|weg> <Name>");
            }
            return true;
        }
        if (args[0].equalsIgnoreCase("liste")) {
            List<Plot> ownedPlots = plots.values().stream()
                    .filter(x -> x.besitzer().equals(p.getUniqueId()))
                    .sorted(Comparator.comparingInt(x -> x.gx() * 1000 + x.gz()))
                    .toList();
            if (ownedPlots.isEmpty()) {
                p.sendMessage("§7Du hast noch kein Grundstück.");
            } else {
                for (int i = 0; i < ownedPlots.size(); i++) {
                    Plot plot = ownedPlots.get(i);
                    p.sendMessage("§7" + (i + 1) + ". §f" + plot.gx() + ":" + plot.gz());
                }
            }
            return true;
        }
        if (args[0].equalsIgnoreCase("tp")) {
            if (args.length < 2) {
                p.sendMessage("§cVerwendung: /stadt tp <Nummer>");
                return true;
            }
            try {
                int num = Integer.parseInt(args[1]) - 1;
                List<Plot> ownedPlots = plots.values().stream()
                        .filter(x -> x.besitzer().equals(p.getUniqueId()))
                        .sorted(Comparator.comparingInt(x -> x.gx() * 1000 + x.gz()))
                        .toList();
                if (num < 0 || num >= ownedPlots.size()) {
                    p.sendMessage("§cDiese Nummer ist ungültig.");
                    return true;
                }
                Plot plot = ownedPlots.get(num);
                int g = getConfig().getInt("plot-groesse", 32);
                int mx = plot.gx() * periode() + g / 2;
                int mz = plot.gz() * periode() + g / 2;
                World w = Bukkit.getWorld(getConfig().getString("welt", ""));
                if (w == null) w = p.getWorld();
                Location ziel = new Location(w, mx + 0.5, w.getHighestBlockYAt(mx, mz) + 1.0, mz + 0.5);
                p.teleport(ziel);
                p.sendMessage("§aDu wurdest zum Grundstück §f" + plot.gx() + ":" + plot.gz() + " §7teleportiert.");
            } catch (NumberFormatException ex) {
                p.sendMessage("§cVerwendung: /stadt tp <Nummer>");
            }
            return true;
        }
        return false;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("home")) {
            if (args.length != 1 || !(sender instanceof Player p)) return Collections.emptyList();
            List<String> aus = new ArrayList<>();
            aus.add("liste");
            for (int i = 1; i <= eigene(p).size(); i++) aus.add(String.valueOf(i));
            return aus;
        }
        if (args.length == 1) {
            return Arrays.asList("info", "kaufen", "verkaufen", "mitglied", "liste", "tp", "rand", "zusammenlegen", "flaggen", "auto", "spawn", "ablehnen");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("zusammenlegen")) {
            return Arrays.asList("nord", "sued", "ost", "west");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("rand")) {
            return Arrays.asList("weg", "STONE_SLAB", "OAK_LEAVES", "OAK_FENCE", "COBBLESTONE_WALL");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("mitglied")) {
            return Arrays.asList("hinzu", "weg");
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("mitglied")) {
            List<String> completions = new ArrayList<>();
            for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                completions.add(onlinePlayer.getName());
            }
            return completions;
        }
        return Collections.emptyList();
    }
}
