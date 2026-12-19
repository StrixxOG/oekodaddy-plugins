package com.oekodaddy.spawnhub;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class Startkiste implements Listener, CommandExecutor {
    private final JavaPlugin plugin;
    private final Set<UUID> bekommen = new HashSet<>();
    private File datei;
    private YamlConfiguration daten;

    public Startkiste(JavaPlugin plugin) {
        this.plugin = plugin;
        laden();
    }

    private void laden() {
        datei = new File(plugin.getDataFolder(), "startkiste.yml");
        daten = YamlConfiguration.loadConfiguration(datei);
        for (String s : daten.getStringList("bekommen")) {
            try { bekommen.add(UUID.fromString(s)); } catch (IllegalArgumentException ignored) {}
        }
    }

    public void speichern() {
        daten.set("bekommen", bekommen.stream().map(UUID::toString).toList());
        try { daten.save(datei); } catch (IOException e) { plugin.getLogger().warning("Speichern fehlgeschlagen"); }
    }

    @EventHandler
    public void aufBeitritt(PlayerJoinEvent e) { pruefen(e.getPlayer()); }

    @EventHandler
    public void aufWeltwechsel(PlayerChangedWorldEvent e) { pruefen(e.getPlayer()); }

    private void pruefen(Player p) {
        if (bekommen.contains(p.getUniqueId())) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (erlaubteWelt(p)) geben(p, false);
        }, 40L);
    }

    public boolean geben(Player p, boolean erneut) {
        if (!erlaubteWelt(p)) return false;
        if (!erneut && bekommen.contains(p.getUniqueId())) return false;
        bekommen.add(p.getUniqueId());
        speichern();
        List<String> items = plugin.getConfig().getStringList("starter-farm.sachen");
        if (items == null || items.isEmpty()) {
            items = Arrays.asList("STONE_PICKAXE 1", "STONE_AXE 1", "STONE_SHOVEL 1", "STONE_SWORD 1", "STONE_HOE 1", "BREAD 16", "TORCH 32", "OAK_SAPLING 4", "CHEST 1");
        }
        for (String s : items) {
            String[] parts = s.split(" ");
            if (parts.length != 2) continue;
            Material mat;
            try { mat = Material.getMaterial(parts[0].toUpperCase()); } catch (Exception ex) { mat = null; }
            if (mat == null) { plugin.getLogger().warning("Unbekanntes Material: " + parts[0]); continue; }
            int amount;
            try { amount = Integer.parseInt(parts[1]); } catch (NumberFormatException ex) { plugin.getLogger().warning("Ungueltige Anzahl bei: " + parts[0]); continue; }
            ItemStack it = new ItemStack(mat, amount);
            it.editMeta(meta -> meta.setLore(Arrays.asList("\u00a78Startgeschenk von \u00d6kodaddy")));
            inInventar(p, it);
        }
        p.sendMessage("\u00a7e\u00a7lStartgeschenk  \u00a77Deine Grundausr\u00fcstung f\u00fcrs Farmen \u2013 die gibt es nur einmal.");
        return true;
    }

    private void inInventar(Player p, ItemStack it) {
        Map<Integer, ItemStack> left = p.getInventory().addItem(it);
        if (!left.isEmpty()) {
            for (ItemStack remaining : left.values()) { p.getWorld().dropItem(p.getLocation(), remaining); }
        }
    }

    private boolean erlaubteWelt(Player p) {
        List<String> verbotene = plugin.getConfig().getStringList("starter-farm.nicht-in-welten");
        if (verbotene == null || verbotene.isEmpty()) verbotene = Arrays.asList("garteninsel");
        return verbotene.stream().noneMatch(w -> w.equalsIgnoreCase(p.getWorld().getName()));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!cmd.getName().equalsIgnoreCase("startset")) return false;
        if (args.length == 0) {
            if (!(sender instanceof Player p)) { sender.sendMessage("\u00a7cNur im Spiel verwendbar."); return true; }
            if (!erlaubteWelt(p)) { sender.sendMessage("\u00a7eHole dein Set au\u00dferhalb der Gartenwelt."); return true; }
            if (!geben(p, false)) sender.sendMessage("\u00a7cDu hast dein Set schon.");
            return true;
        }
        if (args[0].equalsIgnoreCase("neu") && args.length == 2) {
            if (!sender.hasPermission("oeko.startset.neu")) { sender.sendMessage("\u00a7cFehlende Berechtigung."); return true; }
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) { sender.sendMessage("\u00a7cSpieler nicht gefunden."); return true; }
            if (!erlaubteWelt(target)) { sender.sendMessage("\u00a7cDer Spieler befindet sich in der Gartenwelt."); return true; }
            zuruecksetzen(target.getUniqueId());
            geben(target, true);
            sender.sendMessage("\u00a7eSet f\u00fcr " + target.getName() + " zur\u00fcckgesetzt.");
            target.sendMessage("\u00a7eDein Startgeschenk wurde zur\u00fcckgesetzt.");
            return true;
        }
        sender.sendMessage("\u00a7e/startset - Set holen\n/startset neu <Spieler> - Set zur\u00fccksetzen");
        return true;
    }

    public void zuruecksetzen(UUID wer) {
        bekommen.remove(wer);
        speichern();
    }

    public boolean hat(UUID wer) {
        return bekommen.contains(wer);
    }
}
