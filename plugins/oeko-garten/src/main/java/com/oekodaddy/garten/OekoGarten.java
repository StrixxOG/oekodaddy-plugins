package com.oekodaddy.garten;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import com.oekodaddy.api.Wirtschaft;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Random;
import java.util.UUID;
import org.bukkit.OfflinePlayer;

public final class OekoGarten extends JavaPlugin implements Listener, CommandExecutor {
    private Gartenware ware;
    private Gartenshop shop;
    private Verkaufsfenster verkauf;
    private Pflanzenbild bild;
    private Haustiere haustiere;
    private Gartengeraet geraete;
    private Gartenstart start;
    private Geraeteladen geraeteladen;
    private Geraetewirkung wirkung;
    private Parzellen parzellen;
    private Haendler haendler;
    private Schau schau;
    private Wirtschaft wirtschaft;
    private final Random zufall = new Random();
    private final Map<String, Pflanzung> pflanzungen = new ConcurrentHashMap<>();
    private final Map<UUID, Double> rekorde = new ConcurrentHashMap<>();
    private final Map<UUID, String> namen = new ConcurrentHashMap<>();
    private volatile boolean schmutzig = false;

    public record Pflanzung(UUID spieler, String sorteId, long gesetzt, long reif) {}

    @Override
    public void onEnable() {
        saveDefaultConfig();
        ware = new Gartenware(this);
        wirtschaft = getServer().getServicesManager().load(Wirtschaft.class);
        if (wirtschaft == null) {
            getLogger().warning("OekoWirtschaft fehlt - es gibt keine Sprossen.");
        }
        shop = new Gartenshop(this, ware, wirtschaft);
        verkauf = new Verkaufsfenster(this, ware, wirtschaft);
        bild = new Pflanzenbild(this);
        haustiere = new Haustiere(this);
        geraete = new Gartengeraet(this);
        geraeteladen = new Geraeteladen(this, geraete, wirtschaft);
        start = new Gartenstart(this, ware, geraete);
        getServer().getPluginManager().registerEvents(start, this);
        wirkung = new Geraetewirkung(this, geraete, haustiere);
        parzellen = new Parzellen(this); parzellen.laden();
        getServer().getPluginManager().registerEvents(parzellen, this);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(shop, this);
        getServer().getPluginManager().registerEvents(verkauf, this);
        getServer().getPluginManager().registerEvents(geraeteladen, this);
        getServer().getPluginManager().registerEvents(wirkung, this);
        getServer().getPluginManager().registerEvents(haustiere, this);
        // Haustiere zurueckholen, bevor sie von der Insel fallen.
        // Zwei Sekunden reichen und belasten den Server nicht.
        getServer().getScheduler().runTaskTimer(this,
                () -> haustiere.takt(), 40L, 40L);
        getServer().getPluginManager().registerEvents(new Wildwuchs(this), this);
        // Sprinkler giessen in einem ruhigen Takt - jede halbe Minute
        // reicht und belastet den Server nicht.
        long sprinklerTakt = Math.max(10L, getConfig().getLong("sprinkler-takt-sekunden", 30L)) * 20L;
        getServer().getScheduler().runTaskTimer(this, () -> wirkung.takt(), sprinklerTakt, sprinklerTakt);
        haendler = new Haendler(this, parzellen, shop, verkauf, geraeteladen);
        schau = new Schau(this, ware);
        getServer().getPluginManager().registerEvents(haendler, this);
        laden();
        PluginCommand gartenCmd = getCommand("garten");
        if (gartenCmd != null) {
            gartenCmd.setExecutor(this);
        }
        PluginCommand gartenshopCmd = getCommand("gartenshop");
        if (gartenshopCmd != null) {
            gartenshopCmd.setExecutor(this);
        }
        PluginCommand gartenlisteCmd = getCommand("gartenliste");
        if (gartenlisteCmd != null) {
            gartenlisteCmd.setExecutor(this);
        }
        long takt = getConfig().getLong("wachstum-takt-sekunden", 20L) * 20L;
        getServer().getScheduler().runTaskTimer(this, this::tick, takt, takt);
        getServer().getScheduler().runTaskTimer(this, () -> {
            speichern(); if (parzellen != null) parzellen.speichern(); }, 6000L, 6000L);
        // Alle fuenf Sekunden: fehlende Haendler nachsetzen und dafuer sorgen,
        // dass jeder nur den auf seiner eigenen Parzelle sieht.
        getServer().getScheduler().runTaskTimer(this, haendler::pflegen, 120L, 100L);
        // Auffangnetz: alle fuenf Ticks nachsehen, ob jemand unter der
        // Insel haengt. Billig, weil nur Weltname und Hoehe geprueft werden.
        getServer().getScheduler().runTaskTimer(this, this::rettung, 100L, 5L);
    }

    @Override
    public void onDisable() {
        speichern();
        if (start != null) start.speichern();
        if (parzellen != null) parzellen.speichern();
    }

    @EventHandler(ignoreCancelled = true)
    public void aufPflanzen(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (!inGartenwelt(e.getPlayer().getWorld())) return;
        if (e.getHand() != EquipmentSlot.HAND) return;
        Block b = e.getClickedBlock();
        if (b == null || !istErde(b.getType())) return;
        Player p = e.getPlayer();
        ItemStack hand = p.getInventory().getItemInMainHand();
        Gartenware.Sorte s = ware.sorteVonItem(hand);
        if (s == null) return;
        e.setCancelled(true);
        Block ziel = b.getRelative(BlockFace.UP);
        if (ziel.getType() != Material.AIR) {
            p.sendMessage("§cDa steht schon etwas."); return;
        }
        int grenze = grenzeAus(p, "garten", "pflanzen-grenze", 40);
        long eigene = pflanzungen.values().stream()
                .filter(x -> x.spieler().equals(p.getUniqueId())).count();
        // -1 heisst unbegrenzt - sonst wuerde eigene >= -1 immer greifen.
        if (grenze >= 0 && eigene >= grenze) {
            p.sendMessage("§cDu hast schon " + grenze + " Pflanzen. Ernte erst ab."); return;
        }
        if (b.getType() != Material.FARMLAND) {
            b.setType(Material.FARMLAND);
        }
        // Kein Pflanzenblock mehr - stattdessen klickbares Feld neben der Anzeige
        long jetzt = System.currentTimeMillis();
        pflanzungen.put(schluessel(ziel.getLocation()),
            new Pflanzung(p.getUniqueId(), s.id(), jetzt, jetzt + s.zeit() * 60000L));
        namen.put(p.getUniqueId(), p.getName());
        schmutzig = true;
        hand.setAmount(hand.getAmount() - 1);
        bild.setzen(ziel.getLocation(), s.modell(), 1);
        p.sendMessage("§a" + s.name() + " gepflanzt. §7Reif in " + s.zeit() + " Minuten.");
        p.playSound(p.getLocation(), Sound.ITEM_CROP_PLANT, 1.0f, 1.0f);
        melden(p.getUniqueId(), "pflanzen", 1);
    }

    public boolean erntenAn(Player p, Location ort) {
        if (!inGartenwelt(ort.getWorld())) return false;
        String k = schluessel(ort);
        Pflanzung pf = pflanzungen.get(k);
        if (pf == null) return false;
        if (!pf.spieler().equals(p.getUniqueId()) && !darfFremde(p)) {
            p.sendMessage("§cDas ist nicht deine Pflanze."); return false;
        }
        long jetzt = System.currentTimeMillis();
        if (jetzt < pf.reif()) {
            long restMin = (pf.reif() - jetzt) / 60000L + 1;
            p.sendMessage("§eNoch nicht reif - noch etwa " + restMin + " Minuten.");
            return false;
        }
        Gartenware.Sorte s = ware.sorte(pf.sorteId());
        bild.entfernen(ort);
        pflanzungen.remove(k); schmutzig = true;
        if (s == null) return false;
        World w = ort.getWorld();
        boolean gewitter = w.isThundering();
        boolean regen = w.hasStorm() && !gewitter;
        boolean nacht = w.getTime() >= 13000L && w.getTime() <= 23000L;
        boolean schnee = ort.getBlock().getTemperature() < 0.15;
        Gartenware.Mutation mut = ware.wuerfleMutation(zufall, regen, gewitter, schnee, nacht);
        double gewicht = ware.zufallsGewicht(zufall);
        double wert = s.wert() * gewicht * (mut == null ? 1.0 : mut.faktor());
        ItemStack frucht = ware.ernte(s, mut, gewicht, wert);
        // Ein Samen derselben Sorte faellt mit ab, sonst steht man nach der
        // Ernte ohne Saatgut da. Die Frucht selbst laesst sich nicht setzen.
        ItemStack nachschub = ware.samen(s, 1);
        for (ItemStack gabe : new ItemStack[] { frucht, nachschub }) {
            if (p.getInventory().firstEmpty() == -1) {
                w.dropItemNaturally(ort, gabe);
            } else {
                p.getInventory().addItem(gabe);
            }
        }
        namen.put(p.getUniqueId(), p.getName());
        if (wert > rekorde.getOrDefault(p.getUniqueId(), 0.0)) {
            rekorde.put(p.getUniqueId(), wert);
            p.sendMessage("§6Neuer persoenlicher Rekord!");
        }
        String zusatz = (mut == null ? "" : " " + mut.farbe() + mut.name() + "§7!");
        p.sendMessage("§aGeerntet: §f" + s.name() + "§7 (" + String.format("%.2f", gewicht)
                      + " kg)" + zusatz + " §7Wert: §6"
                      + String.format("%,.0f", wert) + " Sprossen");
        p.playSound(p.getLocation(), mut == null ? Sound.BLOCK_CROP_BREAK
                    : Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
        melden(p.getUniqueId(), "ernten", 1);
        melden(p.getUniqueId(), "sprossen", (int) Math.round(wert));
        return true;
    }


    @EventHandler(ignoreCancelled = true)
    public void aufFeldKlick(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;   // Nebenhand ueberspringen
        if (!bild.istPflanzenfeld(e.getRightClicked())) return;
        e.setCancelled(true);
        erntenAn(e.getPlayer(), bild.ortVonFeld(e.getRightClicked()));
    }

    /** Auch der Schlag soll ernten - das ist die gewohnte Geste. */
    @EventHandler(ignoreCancelled = true)
    public void aufFeldSchlag(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p)) return;
        if (!bild.istPflanzenfeld(e.getEntity())) return;
        e.setCancelled(true);
        erntenAn(p, bild.ortVonFeld(e.getEntity()));
    }
    @EventHandler(ignoreCancelled = true)
    public void aufTrampeln(EntityChangeBlockEvent e) {
        if (e.getBlock().getType() != Material.FARMLAND) return;
        if (e.getTo() != Material.DIRT) return;
        String welt = getConfig().getString("welt", "garten");
        if (!e.getBlock().getWorld().getName().equalsIgnoreCase(welt)) return;
        e.setCancelled(true);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (sender instanceof Player p) {
            if (cmd.getName().equalsIgnoreCase("gartenshop")) {
                if (!inGartenwelt(p.getWorld())) {
                    p.sendMessage("\u00a7cDer Samenladen gibt es nur im Garten. Mit \u00a7f/garten\u00a7c kommst du hin.");
                    return true;
                }
                shop.oeffnen(p);
                return true;
            } else if (cmd.getName().equalsIgnoreCase("garten")) {
                if (args.length == 0) {
                    // Erst der Schau-Garten: man soll sehen, was einen
                    // erwartet, bevor man eine eigene Parzelle bekommt.
                    World sw = Bukkit.getWorld(getConfig().getString("welt", "garten"));
                    if (sw == null) {
                        p.sendMessage("\u00a7cDie Gartenwelt ist nicht geladen.");
                        return true;
                    }
                    if (!schau.gebaut(sw)) {
                        // Beim ersten Mal selbst anlegen - sonst stuende man
                        // mitten in normalen Parzellen.
                        int sorten = schau.bauen(sw);
                        getLogger().info("Schau-Garten angelegt, " + sorten + " Sorten.");
                    }
                    p.teleport(schau.ort(sw));
                    p.sendMessage("\u00a72=== Schau-Garten ===");
                    p.sendMessage("\u00a77Hier siehst du jede Sorte einmal in voller Reife.");
                    p.sendMessage("\u00a77Eigene Parzelle: \u00a7f/garten home\u00a77  \u00a77Deine Pflanzen: \u00a7f/garten liste");
                    return true;
                } else if (args.length == 1 && args[0].equalsIgnoreCase("schau")) {
                    if (!p.hasPermission("oeko.garten.schau")) {
                        p.sendMessage("\u00a7cDafür fehlt dir das Recht.");
                        return true;
                    }
                    World bw = Bukkit.getWorld(getConfig().getString("welt", "garten"));
                    if (bw == null) {
                        p.sendMessage("\u00a7cDie Gartenwelt ist nicht geladen.");
                        return true;
                    }
                    int n = schau.bauen(bw);
                    p.sendMessage("\u00a7aSchau-Garten gebaut: \u00a7f" + n + "\u00a7a Sorten.");
                    p.teleport(schau.ort(bw));
                } else if (args.length == 1 && args[0].equalsIgnoreCase("level")) {
                    double w = inselwert(p.getUniqueId());
                    p.sendMessage("\u00a72=== Dein Garten ===");
                    p.sendMessage("\u00a77Stufe: \u00a7f" + stufe(w)
                            + "\u00a77   Inselwert: \u00a76" + String.format("%,.0f", w));
                    java.util.List<java.util.Map.Entry<java.util.UUID, Double>> rang =
                            new ArrayList<>();
                    for (java.util.UUID id : namen.keySet()) {
                        rang.add(java.util.Map.entry(id, inselwert(id)));
                    }
                    rang.sort(java.util.Map.Entry.<java.util.UUID, Double>comparingByValue().reversed());
                    p.sendMessage("\u00a77Die besten G\u00a7e4rten:");
                    int n = 0;
                    for (java.util.Map.Entry<java.util.UUID, Double> e : rang) {
                        if (++n > 5) break;
                        p.sendMessage("  \u00a77" + n + ". \u00a7f"
                                + namen.getOrDefault(e.getKey(), "Unbekannt")
                                + " \u00a77Stufe \u00a7f" + stufe(e.getValue())
                                + " \u00a78(" + String.format("%,.0f", e.getValue()) + ")");
                    }
                } else if (args.length == 1 && args[0].equalsIgnoreCase("liste")) {
                    p.sendMessage("§2=== Dein Garten ===");
                    long jetzt = System.currentTimeMillis();
                    for (Pflanzung pf : pflanzungen.values()) {
                        if (pf.spieler().equals(p.getUniqueId())) {
                            Gartenware.Sorte s = ware.sorte(pf.sorteId());
                            if (s != null) {
                                String status = jetzt < pf.reif() ? "§7noch " + ((pf.reif() - jetzt) / 60000L + 1) + " Min" : "§aerntereif";
                                p.sendMessage("§f" + s.name() + " - " + status);
                            }
                        }
                    }
                    p.sendMessage("§7Insgesamt: §f" + pflanzungen.values().stream()
                            .filter(x -> x.spieler().equals(p.getUniqueId())).count() + " Pflanzen");
                    if (pflanzungen.values().stream().noneMatch(x -> x.spieler().equals(p.getUniqueId()))) {
                        p.sendMessage("§7Du hast noch nichts gepflanzt. Samen gibt's mit /gartenshop.");
                    }
                } else if (args.length >= 2
                        && (args[0].equalsIgnoreCase("bildhoehe")
                         || args[0].equalsIgnoreCase("bildgroesse"))) {
                    if (!p.hasPermission("oeko.admin")) {
                        p.sendMessage("\u00a7cDaf\u00fcr fehlt dir das Recht.");
                        return true;
                    }
                    double wert;
                    try {
                        wert = Double.parseDouble(args[1].replace(",", "."));
                    } catch (NumberFormatException ex) {
                        p.sendMessage("\u00a7cDas ist keine Zahl.");
                        return true;
                    }
                    String schluessel = args[0].equalsIgnoreCase("bildhoehe")
                            ? "bild-hoehe" : "bild-groesse";
                    getConfig().set(schluessel, wert);
                    saveConfig();
                    // Vorhandene Anzeigen uebernehmen Hoehe und Groesse
                    // NICHT nachtraeglich - sie muessen weg, dann setzt
                    // der Takt sie neu.
                    int weg = 0;
                    World gw = Bukkit.getWorld(getConfig().getString("welt", "garten"));
                    if (gw != null) {
                        for (org.bukkit.entity.Entity ent : gw.getEntities()) {
                            if (ent instanceof org.bukkit.entity.ItemDisplay
                                    || ent instanceof org.bukkit.entity.Interaction) {
                                ent.remove();
                                weg++;
                            }
                        }
                    }
                    p.sendMessage("\u00a7a" + schluessel + " \u00a77steht jetzt auf \u00a7f"
                            + wert + "\u00a77. " + weg + " Anzeigen erneuert.");
                    return true;
                } else if (args.length >= 1 && args[0].equalsIgnoreCase("verkaufen")) {
                    if (!inGartenwelt(p.getWorld())) {
                        p.sendMessage("\u00a7cVerkaufen geht nur im Garten.");
                        return true;
                    }
                    // Ohne Zusatz oeffnet der Laden; "alles" raeumt wie frueher
                    // in einem Rutsch das ganze Inventar leer.
                    if (args.length >= 2 && args[1].equalsIgnoreCase("alles")) {
                        shop.verkaufen(p);
                    } else {
                        verkauf.oeffnen(p);
                    }
                } else if (args.length == 1 && (args[0].equalsIgnoreCase("home") || args[0].equalsIgnoreCase("start"))) {
                    World gw = Bukkit.getWorld(getConfig().getString("welt", "garten"));
                    if (gw == null) {
                        p.sendMessage("§cDie Gartenwelt ist nicht geladen.");
                        return true;
                    }
                    Parzellen.Parzelle pz = parzellen.zuweisen(p.getUniqueId(), p.getName());
                    if (pz == null) {
                        p.sendMessage("§cEs ist gerade keine Parzelle frei.");
                        return true;
                    }
                    p.teleport(parzellen.mitte(pz, gw));
                    // Der Zielchunk ist beim Teleport oft noch nicht geladen,
                    // deshalb erst eine halbe Sekunde spaeter spawnen.
                    final Parzellen.Parzelle neu = pz;
                    getServer().getScheduler().runTaskLater(this, () -> {
                        haendler.sicherstellen(neu, gw);
                        haendler.sichtbarkeit(p);
                    }, 10L);
                    p.sendMessage("§aWillkommen in deinem Garten! §7Parzelle §f" + pz.gx() + ":" + pz.gz());
                    p.sendMessage("§7Samen gibt's beim §aSamenhändler §7auf deiner Parzelle oder mit §f/gartenshop§7.");
                    p.sendMessage("§7Gepflanzt wird per Rechtsklick auf Ackerboden.");
                } else if (args.length >= 2 && args[0].equalsIgnoreCase("besuchen")) {
                    OfflinePlayer ziel = Bukkit.getOfflinePlayer(args[1]);
                    Parzellen.Parzelle fremd = parzellen.meine(ziel.getUniqueId());
                    if (fremd == null) {
                        p.sendMessage("§cDieser Spieler hat noch keinen Garten.");
                        return true;
                    }
                    World gw2 = Bukkit.getWorld(getConfig().getString("welt", "garten"));
                    if (gw2 == null) {
                        p.sendMessage("§cDie Gartenwelt ist nicht geladen.");
                        return true;
                    }
                    p.teleport(parzellen.mitte(fremd, gw2));
                    // Auf fremdem Grund darf kein Haendler zu sehen sein.
                    getServer().getScheduler().runTaskLater(this,
                            () -> haendler.sichtbarkeit(p), 10L);
                    p.sendMessage("§aDu besuchst den Garten von §f" + args[1] + "§7. Anfassen ist tabu.");
                }
                return true;
            } else if (cmd.getName().equalsIgnoreCase("gartenliste")) {
                p.sendMessage("§2=== Die größten Ernten ===");
                List<Map.Entry<UUID, Double>> sorted = new ArrayList<>(rekorde.entrySet());
                sorted.sort(Map.Entry.<UUID, Double>comparingByValue().reversed());
                for (int i = 0; i < Math.min(10, sorted.size()); i++) {
                    Map.Entry<UUID, Double> entry = sorted.get(i);
                    String name = namen.getOrDefault(entry.getKey(), "Unbekannt");
                    p.sendMessage("§7" + (i + 1) + ". §f" + name + " §7- §6" + String.format("%,.0f", entry.getValue()) + " Sprossen");
                }
                if (rekorde.isEmpty()) {
                    p.sendMessage("§7Noch keine Ernte.");
                }
                return true;
            }
        }
        return false;
    }

    private void tick() {
        shop.pruefeRotation();
        long jetzt = System.currentTimeMillis();
        Iterator<Map.Entry<String, Pflanzung>> iterator = pflanzungen.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Pflanzung> entry = iterator.next();
            Location l = ortVon(entry.getKey());
            if (l == null || !l.getWorld().isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) {
                // NUR ueberspringen. Ein Entfernen wuerde jede Pflanzung
                // vernichten, deren Chunk gerade nicht geladen ist - nach
                // einem Neustart also so gut wie alle.
                continue;
            }
            Pflanzung p = entry.getValue();
            Gartenware.Sorte so = ware.sorte(p.sorteId());
            if (so != null && so.modell() > 0) {
                bild.setzen(l, so.modell(),
                            bild.stufeAus(p.gesetzt(), p.reif(), jetzt));
            }
        }
    }

    private void speichern() {
        if (!schmutzig) return;
        schmutzig = false;
        File file = new File(getDataFolder(), "pflanzungen.yml");
        YamlConfiguration cfg = new YamlConfiguration();
        try {
            cfg.createSection("pflanzungen");
            for (Map.Entry<String, Pflanzung> entry : pflanzungen.entrySet()) {
                ConfigurationSection section = cfg.createSection("pflanzungen." + entry.getKey());
                section.set("spieler", entry.getValue().spieler().toString());
                section.set("sorte", entry.getValue().sorteId());
                section.set("gesetzt", entry.getValue().gesetzt());
                section.set("reif", entry.getValue().reif());
            }
            cfg.createSection("rekorde");
            for (Map.Entry<UUID, Double> entry : rekorde.entrySet()) {
                ConfigurationSection section = cfg.createSection("rekorde." + entry.getKey().toString());
                section.set("wert", entry.getValue());
                section.set("name", namen.getOrDefault(entry.getKey(), "Unbekannt"));
            }
            getDataFolder().mkdirs();
            cfg.save(file);
        } catch (IOException ex) {
            getLogger().severe("Fehler beim Speichern der Pflanzungen: " + ex.getMessage());
        }
    }

    private void laden() {
        File file = new File(getDataFolder(), "pflanzungen.yml");
        if (!file.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        int verworfen = 0;
        ConfigurationSection pflanzenSection = cfg.getConfigurationSection("pflanzungen");
        if (pflanzenSection != null) {
            for (String key : pflanzenSection.getKeys(false)) {
                // Der Schluessel faengt mit dem Weltnamen an. Was nicht in
                // der Gartenwelt liegt, stammt aus der Zeit vor der
                // Weltbegrenzung und waere heute weder erntbar noch
                // entfernbar - also gar nicht erst uebernehmen.
                String weltName = getConfig().getString("welt", "garten");
                if (!key.toLowerCase().startsWith(weltName.toLowerCase() + ":")) {
                    verworfen++;
                    continue;
                }
                try {
                    UUID spieler = UUID.fromString(pflanzenSection.getString(key + ".spieler"));
                    String sorteId = pflanzenSection.getString(key + ".sorte");
                    long gesetzt = pflanzenSection.getLong(key + ".gesetzt");
                    long reif = pflanzenSection.getLong(key + ".reif");
                    pflanzungen.put(key, new Pflanzung(spieler, sorteId, gesetzt, reif));
                } catch (Exception ex) {
                    getLogger().warning("Fehler beim Laden der Pflanzung " + key + ": " + ex.getMessage());
                }
            }
        }
        if (verworfen > 0) {
            getLogger().info(verworfen + " Pflanzung(en) ausserhalb der Gartenwelt verworfen.");
            schmutzig = true;   // damit die Datei ohne sie neu geschrieben wird
        }
        ConfigurationSection rekordeSection = cfg.getConfigurationSection("rekorde");
        if (rekordeSection != null) {
            for (String key : rekordeSection.getKeys(false)) {
                try {
                    UUID spieler = UUID.fromString(key);
                    double wert = rekordeSection.getDouble(key + ".wert");
                    String name = rekordeSection.getString(key + ".name");
                    rekorde.put(spieler, wert);
                    namen.put(spieler, name);
                } catch (Exception ex) {
                    getLogger().warning("Fehler beim Laden des Rekords " + key + ": " + ex.getMessage());
                }
            }
        }
    }

    /**
     * Verkuerzt die Reifezeit einer Pflanze um so viele Minuten. Gibt
     * false zurueck, wenn dort nichts waechst oder es schon reif ist.
     *
     * Bewusst schmal gehalten: die Ablage der Pflanzungen bleibt privat,
     * nach aussen geht nur dieser eine Weg.
     */
    public boolean giessen(Location ort, int minuten) {
        String k = schluessel(ort);
        Pflanzung pf = pflanzungen.get(k);
        if (pf == null) return false;
        long jetzt = System.currentTimeMillis();
        if (pf.reif() <= jetzt) return false;          // schon reif
        long neuReif = Math.max(jetzt, pf.reif() - (long) minuten * 60000L);
        pflanzungen.put(k, new Pflanzung(pf.spieler(), pf.sorteId(), pf.gesetzt(), neuReif));
        schmutzig = true;
        return true;
    }

    /** Gehoert dieses Objekt zu einer unserer Pflanzen? */
    public boolean bildFeld(org.bukkit.entity.Entity e) {
        return bild.istPflanzenfeld(e);
    }

    /** Die Blockstelle unter einem Pflanzenfeld. */
    public Location bildOrt(org.bukkit.entity.Entity e) {
        return bild.ortVonFeld(e);
    }

    /** Wem gehoert die Pflanze hier - oder null. */
    public java.util.UUID pflanzerAn(Location ort) {
        Pflanzung pf = pflanzungen.get(schluessel(ort));
        return pf == null ? null : pf.spieler();
    }

    /** Wie viele Minuten es dort noch bis zur Reife sind; 0 heisst reif. */
    public long restMinuten(Location ort) {
        Pflanzung pf = pflanzungen.get(schluessel(ort));
        if (pf == null) return -1L;
        long rest = pf.reif() - System.currentTimeMillis();
        return rest <= 0 ? 0L : rest / 60000L + 1L;
    }

    private static String schluessel(Location l) {
        return l.getWorld().getName() + ":" + l.getBlockX() + ":" + l.getBlockY() + ":" + l.getBlockZ();
    }

    private Location ortVon(String k) {
        String[] parts = k.split(":");
        if (parts.length != 4) return null;
        World w = Bukkit.getWorld(parts[0]);
        if (w == null) return null;
        int x = Integer.parseInt(parts[1]);
        int y = Integer.parseInt(parts[2]);
        int z = Integer.parseInt(parts[3]);
        return new Location(w, x, y, z);
    }

    /** Alles, worauf man pflanzen darf. */
    /**
     * Alles rund um den Garten gilt NUR in der Gartenwelt. In der Stadt oder
     * einer Farmwelt soll weder der Laden aufgehen noch etwas wachsen -
     * sonst waere der Garten dort beliebig wiederholbar.
     */
    /** Admin oder ausdrueckliches Recht fuer fremde Pflanzungen. */
    private boolean darfFremde(Player p) {
        // Nur OP oder das volle Recht oeko.garten.* - oeko.garten.andere
        // hatte die Moderatorengruppe und reichte fuer fremde Parzellen.
        return p.isOp() || p.hasPermission("oeko.garten.*");
    }


    /**
     * Groesste Zahl N, fuer die der Spieler oeko.garten.limit.N hat.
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


    /**
     * Holt zurueck, wer von seiner Insel gefallen ist. Ziel ist die eigene
     * Parzelle; wer noch keine hat, landet im Schau-Garten, und wenn auch
     * der noch nicht steht, am Weltspawn.
     */
    private void rettung() {
        World w = Bukkit.getWorld(getConfig().getString("welt", "garten"));
        if (w == null) return;
        int grenze = getConfig().getInt("parzelle-hoehe", 63)
                   - getConfig().getInt("rettung-tiefe", 20);
        for (Player p : getServer().getOnlinePlayers()) {
            if (!inGartenwelt(p.getWorld())) continue;
            if (p.getLocation().getY() > grenze) continue;

            Parzellen.Parzelle meine = parzellen.meine(p.getUniqueId());
            Location ziel;
            if (meine != null) {
                ziel = parzellen.mitte(meine, w);
            } else if (schau.gebaut(w)) {
                ziel = schau.ort(w);
            } else {
                ziel = w.getSpawnLocation().clone().add(0, 1, 0);
            }
            // Erst die Fallhoehe loeschen, sonst schlaegt der Spieler beim
            // Ankommen trotzdem auf.
            p.setFallDistance(0f);
            p.teleport(ziel);
            p.setFallDistance(0f);
            p.sendMessage("\u00a77Fast ins Leere gefallen \u2013 zur\u00fcck auf festen Boden.");
        }
    }


    /**
     * Meldet einen Schritt an die Tagesaufgaben, falls es sie gibt.
     * Bewusst jedes Mal frisch geholt - die Ladereihenfolge der Plugins
     * steht nicht fest.
     */
    private void melden(java.util.UUID spieler, String art, int menge) {
        com.oekodaddy.api.Aufgaben a =
                getServer().getServicesManager().load(com.oekodaddy.api.Aufgaben.class);
        if (a != null) a.fortschritt(spieler, art, menge);
    }


    /**
     * Wert einer Insel: was gerade waechst, plus der groesste je erzielte
     * Erntewert. So zaehlt sowohl, wer viel anbaut, als auch wer einmal
     * einen seltenen Treffer gelandet hat.
     */
    private double inselwert(java.util.UUID spieler) {
        double w = 0;
        for (Pflanzung pf : pflanzungen.values()) {
            if (!pf.spieler().equals(spieler)) continue;
            Gartenware.Sorte s = ware.sorte(pf.sorteId());
            if (s != null) w += s.wert();
        }
        return w + rekorde.getOrDefault(spieler, 0.0);
    }

    /** Aus dem Wert eine Stufe machen. Die Wurzel haelt die Abstaende fair. */
    private int stufe(double wert) {
        return (int) Math.floor(Math.sqrt(Math.max(0, wert) / 250.0));
    }

    private boolean inGartenwelt(org.bukkit.World w) {
        return w != null && w.getName().equalsIgnoreCase(
                getConfig().getString("welt", "garten"));
    }

    private static boolean istErde(Material m) {
        return m == Material.FARMLAND
            || m == Material.DIRT
            || m == Material.GRASS_BLOCK
            || m == Material.COARSE_DIRT
            || m == Material.ROOTED_DIRT
            || m == Material.PODZOL
            || m == Material.MYCELIUM
            || m == Material.MUD
            || m == Material.MOSS_BLOCK;
    }
}
