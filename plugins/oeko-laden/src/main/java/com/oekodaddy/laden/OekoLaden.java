package com.oekodaddy.laden;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.WallSign;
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
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import com.oekodaddy.api.Wirtschaft;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class OekoLaden extends JavaPlugin implements Listener, CommandExecutor {
    private Wirtschaft wirtschaft;                  // darf null sein
    private final Map<String, Laden> laeden = new ConcurrentHashMap<>();
    private volatile boolean schmutzig = false;

    /** Ein Laden. ort ist der Schluessel des SCHILD-Blocks. */
    public record Laden(UUID besitzer, String besitzerName, int menge, double preis) { }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        wirtschaft = getServer().getServicesManager().load(Wirtschaft.class);
        if (wirtschaft == null) getLogger().warning("OekoWirtschaft fehlt - Laeden funktionieren nicht.");
        getServer().getPluginManager().registerEvents(this, this);
        laden();
        PluginCommand c = getCommand("laden");
        if (c != null) c.setExecutor(this);
        getServer().getScheduler().runTaskTimer(this, this::speichern, 6000L, 6000L);
    }

    @Override
    public void onDisable() {
        speichern();
    }

    private static String schluessel(Location l) {
        return l.getWorld().getName() + ":" + l.getBlockX() + ":" + l.getBlockY() + ":" + l.getBlockZ();
    }

    /**
     * Findet die Truhe zu einem Schild. Haengt das Schild an einer Wand,
     * ist es der Block hinter dem Schild; steht es auf etwas, der darunter.
     */
    private Container truheZu(Block schild) {
        BlockData bd = schild.getBlockData();
        Block kandidat;
        if (bd instanceof WallSign ws) {
            kandidat = schild.getRelative(ws.getFacing().getOppositeFace());
        } else {
            kandidat = schild.getRelative(BlockFace.DOWN);
        }
        BlockState st = kandidat.getState();
        if (st instanceof Container con) return con;
        return null;
    }

    /** Die Ware eines Ladens: der erste nicht leere Stapel in der Truhe. */
    private ItemStack ware(Container truhe) {
        for (ItemStack it : truhe.getInventory().getContents()) {
            if (it != null && it.getType() != Material.AIR) return it.clone();
        }
        return null;
    }

    /** Wie viele Stueck dieser Art in der Truhe liegen. */
    private int bestand(Container truhe, ItemStack muster) {
        int n = 0;
        for (ItemStack it : truhe.getInventory().getContents()) {
            if (it != null && it.isSimilar(muster)) n += it.getAmount();
        }
        return n;
    }

    @EventHandler(ignoreCancelled = true)
    public void aufSchild(SignChangeEvent e) {
        String z1 = e.getLine(0);
        if (z1 == null || !z1.equalsIgnoreCase("[Laden]")) return;
        Player p = e.getPlayer();
        Container truhe = truheZu(e.getBlock());
        if (truhe == null) {
            p.sendMessage("§cDa ist keine Truhe. Haeng das Schild an eine Truhe.");
            e.setLine(0, "");
            return;
        }
        int menge;
        double preis;
        try {
            menge = Integer.parseInt(e.getLine(1).trim());
            preis = Double.parseDouble(e.getLine(2).trim().replace(",", "."));
        } catch (Exception ex) {
            p.sendMessage("§cZeile 2 ist die Menge, Zeile 3 der Preis. Beides Zahlen.");
            e.setLine(0, "");
            return;
        }
        if (menge <= 0 || menge > 2304 || preis <= 0) {
            p.sendMessage("§cMenge und Preis muessen größer als null sein.");
            e.setLine(0, "");
            return;
        }
        laeden.put(schluessel(e.getBlock().getLocation()),
                   new Laden(p.getUniqueId(), p.getName(), menge, preis));
        schmutzig = true;
        e.setLine(0, "§2[Laden]");
        e.setLine(3, p.getName());
        p.sendMessage("§aLaden angelegt: §f" + menge + " Stück für "
                      + String.format("%,.0f", preis) + " Sprossen");
    }

    @EventHandler(ignoreCancelled = true)
    public void aufKlick(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getHand() != EquipmentSlot.HAND) return;      // sonst feuert es zweimal
        Block b = e.getClickedBlock();
        if (b == null) return;
        Laden l = laeden.get(schluessel(b.getLocation()));
        if (l == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (wirtschaft == null) { p.sendMessage("§cDer Laden hat keine Kasse."); return; }
        Container truhe = truheZu(b);
        if (truhe == null) { p.sendMessage("§cDie Truhe ist weg."); return; }
        if (l.besitzer().equals(p.getUniqueId())) {
            p.sendMessage("§7Dein eigener Laden: §f" + l.menge() + " Stück für §6"
                          + wirtschaft.formatieren(l.preis()));
            return;
        }
        if (p.isSneaking()) { verkaufeAnLaden(p, l, truhe); }
        else { kaufeAusLaden(p, l, truhe); }
    }

    private void kaufeAusLaden(Player p, Laden l, Container truhe) {
        ItemStack w = ware(truhe);
        if (w == null) {
            p.sendMessage("§cDer Laden ist leer.");
            return;
        }
        if (bestand(truhe, w) < l.menge()) {
            p.sendMessage("§cNicht genug auf Lager.");
            return;
        }
        if (!wirtschaft.hatGenug(p.getUniqueId(), l.preis())) {
            p.sendMessage("§cDafür reichen deine Sprossen nicht.");
            return;
        }
        if (p.getInventory().firstEmpty() == -1) {
            p.sendMessage("§cDein Inventar ist voll.");
            return;
        }
        ItemStack abgabe = w.clone();
        abgabe.setAmount(l.menge());
        if (!wirtschaft.abbuchen(p.getUniqueId(), l.preis(), "Kauf im Laden")) {
            p.sendMessage("§cDie Zahlung ist fehlgeschlagen.");
            return;
        }
        truhe.getInventory().removeItem(abgabe);
        p.getInventory().addItem(abgabe);
        wirtschaft.gutschreiben(l.besitzer(), l.preis(), "Verkauf im Laden");
        p.sendMessage("§aDu hast §f" + l.menge() + " §aStück §f" + w.getType().toString().toLowerCase() + " §afür §6"
                      + wirtschaft.formatieren(l.preis()) + " §agekaufte.");
        Player besitzer = Bukkit.getPlayer(l.besitzer());
        if (besitzer != null) {
            besitzer.sendMessage("§7" + p.getName() + " hat §f" + l.menge() + " §7Stück §f" + w.getType().toString().toLowerCase() + " §7bei dir gekauft.");
        }
        p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_YES, 1.0f, 1.2f);
    }

    private void verkaufeAnLaden(Player p, Laden l, Container truhe) {
        ItemStack w = ware(truhe);
        if (w == null) {
            p.sendMessage("§cDieser Laden kauft nichts an.");
            return;
        }
        int anzahl = 0;
        for (ItemStack it : p.getInventory().getContents()) {
            if (it != null && it.isSimilar(w)) anzahl += it.getAmount();
        }
        if (anzahl < l.menge()) {
            p.sendMessage("§cDu hast nicht genug davon.");
            return;
        }
        if (!wirtschaft.hatGenug(l.besitzer(), l.preis())) {
            p.sendMessage("§cDer Besitzer kann sich das gerade nicht leisten.");
            return;
        }
        if (truhe.getInventory().firstEmpty() == -1) {
            p.sendMessage("§cDie Truhe ist voll.");
            return;
        }
        if (!wirtschaft.abbuchen(l.besitzer(), l.preis(), "Verkauf an Laden")) {
            p.sendMessage("§cDie Zahlung ist fehlgeschlagen.");
            return;
        }
        ItemStack abgabe = w.clone();
        abgabe.setAmount(l.menge());
        p.getInventory().removeItem(abgabe);
        truhe.getInventory().addItem(abgabe);
        wirtschaft.gutschreiben(p.getUniqueId(), l.preis(), "Verkauf an Laden");
        p.sendMessage("§aDu hast §f" + l.menge() + " §aStück §f" + w.getType().toString().toLowerCase() + " §afür §6"
                      + wirtschaft.formatieren(l.preis()) + " §agekaufen.");
        Player besitzer = Bukkit.getPlayer(l.besitzer());
        if (besitzer != null) {
            besitzer.sendMessage("§7" + p.getName() + " hat §f" + l.menge() + " §7Stück §f" + w.getType().toString().toLowerCase() + " §7bei dir verkauft.");
        }
        p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_YES, 1.0f, 1.2f);
    }

    @EventHandler(ignoreCancelled = true)
    public void aufAbbau(BlockBreakEvent e) {
        Laden l = laeden.get(schluessel(e.getBlock().getLocation()));
        if (l == null) return;
        Player p = e.getPlayer();
        if (!l.besitzer().equals(p.getUniqueId()) && !darfFremde(p)) {
            e.setCancelled(true);
            p.sendMessage("§cDas ist nicht dein Laden.");
            return;
        }
        laeden.remove(schluessel(e.getBlock().getLocation()));
        schmutzig = true;
        p.sendMessage("§7Laden entfernt.");
    }

    private void speichern() {
        if (!schmutzig) return;
        File file = new File(getDataFolder(), "laeden.yml");
        getDataFolder().mkdirs();
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<String, Laden> entry : laeden.entrySet()) {
            String key = entry.getKey().replace(":", "_");
            ConfigurationSection sec = cfg.createSection("laeden." + key);
            sec.set("ort", entry.getKey());
            sec.set("besitzer", entry.getValue().besitzer().toString());
            sec.set("name", entry.getValue().besitzerName());
            sec.set("menge", entry.getValue().menge());
            sec.set("preis", entry.getValue().preis());
        }
        try {
            cfg.save(file);
            schmutzig = false;
        } catch (IOException ex) {
            getLogger().warning("Konnte Laeden nicht speichern: " + ex.getMessage());
        }
    }

    private void laden() {
        File file = new File(getDataFolder(), "laeden.yml");
        if (!file.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection sec = cfg.getConfigurationSection("laeden");
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            try {
                ConfigurationSection ladenSec = sec.getConfigurationSection(key);
                String ort = ladenSec.getString("ort");
                UUID besitzer = UUID.fromString(ladenSec.getString("besitzer"));
                String besitzerName = ladenSec.getString("name");
                int menge = ladenSec.getInt("menge");
                double preis = ladenSec.getDouble("preis");
                laeden.put(ort, new Laden(besitzer, besitzerName, menge, preis));
            } catch (Exception ex) {
                getLogger().warning("Konnte Laden nicht laden: " + ex.getMessage());
            }
        }
    }

    /** Admin oder ausdrueckliches Recht fuer fremde Laeden. */
    private boolean darfFremde(Player p) {
        // Nur OP oder das volle Recht oeko.laden.* - oeko.laden.andere
        // hatte die Moderatorengruppe und reichte fuer fremde Laeden.
        return p.isOp() || p.hasPermission("oeko.laden.*");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("§cDieser Befehl kann nur von Spielern ausgefuehrt werden.");
            return true;
        }
        Player p = (Player) sender;
        if (args.length == 0) {
            p.sendMessage("§2=== Laden anlegen ===");
            p.sendMessage("§71. Truhe hinstellen und Ware hineinlegen");
            p.sendMessage("§72. Schild daran haengen");
            p.sendMessage("§73. Zeile 1: §f[Laden]§7, Zeile 2: Menge, Zeile 3: Preis");
            p.sendMessage("§7Rechtsklick kauft, Shift-Rechtsklick verkauft an den Laden.");
            return true;
        }
        if (args[0].equalsIgnoreCase("liste")) {
            List<Laden> eigeneLaeden = new ArrayList<>();
            for (Laden l : laeden.values()) {
                if (l.besitzer().equals(p.getUniqueId())) eigeneLaeden.add(l);
            }
            if (eigeneLaeden.isEmpty()) {
                p.sendMessage("§7Du hast keine Laeden.");
            } else {
                p.sendMessage("§2Deine Laeden:");
                for (Laden l : eigeneLaeden) {
                    p.sendMessage("§7Ort: " + l.besitzerName() + ", Menge: " + l.menge() + ", Preis: " + wirtschaft.formatieren(l.preis()));
                }
            }
            return true;
        }
        return false;
    }
}
