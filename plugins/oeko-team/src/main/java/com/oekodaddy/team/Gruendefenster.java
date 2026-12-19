package com.oekodaddy.team;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

public final class Gruendefenster implements Listener {

    private static final String TITEL = "Ökoteam: Grund wählen";

    /** Welche Farben die Knoepfe durchlaufen. */
    private static final Material[] FARBEN = {
            Material.LIME_STAINED_GLASS_PANE,
            Material.YELLOW_STAINED_GLASS_PANE,
            Material.ORANGE_STAINED_GLASS_PANE,
            Material.RED_STAINED_GLASS_PANE,
            Material.MAGENTA_STAINED_GLASS_PANE,
            Material.LIGHT_BLUE_STAINED_GLASS_PANE,
            Material.PINK_STAINED_GLASS_PANE,
            Material.GRAY_STAINED_GLASS_PANE,
    };

    private final JavaPlugin plugin;
    private final BiConsumer<Player, String> wennGewaehlt;

    /** Je Team-Mitglied: auf wen es gerade zielt und welche Art. */
    private final Map<UUID, String[]> wahl = new ConcurrentHashMap<>();

    public Gruendefenster(JavaPlugin plugin,
                          BiConsumer<Player, String> wennGewaehlt) {
        this.plugin = plugin;
        this.wennGewaehlt = wennGewaehlt;
    }

    public void oeffnen(Player team, String zielName, String art) {
        List<String> gruende = plugin.getConfig().getStringList(
                art.equals("kick") ? "gruende.kick" : "gruende.bann");
        if (gruende == null || gruende.isEmpty()) {
            team.sendMessage("§cEs sind keine Gründe hinterlegt. "
                    + "§7Gib einen Grund direkt im Befehl an.");
            return;
        }
        Inventory inv = Bukkit.createInventory(null, 27, TITEL);
        int platz = 0;
        for (String grund : gruende) {
            if (platz >= 27) break;
            ItemStack it = new ItemStack(FARBEN[platz % FARBEN.length]);
            ItemMeta m = it.getItemMeta();
            if (m != null) {
                m.setDisplayName("§f" + grund);
                List<String> lore = new ArrayList<>();
                lore.add("§7Betrifft: §f" + zielName);
                lore.add("§8Klicken zum Bestätigen");
                m.setLore(lore);
                it.setItemMeta(m);
            }
            inv.setItem(platz, it);
            platz++;
        }
        wahl.put(team.getUniqueId(), new String[] { zielName, art });
        team.openInventory(inv);
    }

    public void oeffnenOffline(Player team, String zielName, String art) {
        oeffnen(team, zielName, art);
    }

    @EventHandler
    public void aufKlick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player team)) return;
        // ZUERST pruefen, ob es unser Fenster ist. Bricht man vorher ab,
        // friert jeder Inventarklick auf dem ganzen Server ein - das ist
        // uns in einem anderen Plugin genau so passiert.
        if (!TITEL.equals(e.getView().getTitle())) return;
        if (!wahl.containsKey(team.getUniqueId())) return;
        e.setCancelled(true);

        if (e.getClickedInventory() == null) return;   // neben das Fenster
        ItemStack it = e.getCurrentItem();
        if (it == null || it.getType() == Material.AIR) return;
        ItemMeta m = it.getItemMeta();
        if (m == null) return;
        String grund = m.getDisplayName();
        if (grund == null || grund.isEmpty()) return;
        grund = org.bukkit.ChatColor.stripColor(grund);

        String[] info = wahl.remove(team.getUniqueId());
        team.closeInventory();
        if (info != null) {
            wennGewaehlt.accept(team, info[0] + "::" + info[1] + "::" + grund);
        }
    }
}
