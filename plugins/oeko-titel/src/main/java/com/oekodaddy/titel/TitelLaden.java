package com.oekodaddy.titel;

import com.oekodaddy.titel.Titelliste.Eintrag;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class TitelLaden implements Listener {

    private static final String TITEL = "§8Titel";
    private final JavaPlugin plugin;
    private final Titelliste liste;
    // Reihenfolge der Titel pro Spieler speichern, damit Klicks nach Reload korrekt zugeordnet werden
    private final Map<UUID, List<String>> belegung = new HashMap<>();

    public TitelLaden(JavaPlugin plugin, Titelliste liste) {
        this.plugin = plugin;
        this.liste = liste;
    }

    public void oeffnen(Player p) {
        int anzahl = liste.alle().size();
        int reihen = Math.min(6, (anzahl / 9) + 2);
        Inventory inv = Bukkit.createInventory(null, reihen * 9, TITEL);

        List<String> ids = new ArrayList<>();
        // Getragenen Titel einmal abfragen, um Lore pro Titel korrekt zu setzen
        String getragenerTitel = liste.getragenVon(p.getUniqueId());

        for (Eintrag e : liste.alle()) {
            ItemStack item = new ItemStack(e.item());
            ItemMeta meta = item.getItemMeta();
            meta.setDisplayName(e.text().replace('&', '§'));

            List<String> lore = new ArrayList<>();
            if (getragenerTitel != null && getragenerTitel.equals(e.id())) {
                lore.add("§aWird getragen");
            } else if (liste.besitzt(p.getUniqueId(), e.id())) {
                lore.add("§eKlick zum Anziehen");
            } else if (!liste.darf(p, e)) {
                lore.add("§cNicht fuer dich");
            } else {
                lore.add("§7Preis: §f" + (int) e.preis());
                lore.add("§eKlick zum Kaufen");
            }
            meta.setLore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
            item.setItemMeta(meta);
            inv.addItem(item);
            ids.add(e.id());
        }

        // Letzter Platz dient zum Abnehmen des Titels, damit man zum Standard-Rang zurueckkehrt
        ItemStack barrier = new ItemStack(Material.BARRIER);
        ItemMeta barrierMeta = barrier.getItemMeta();
        barrierMeta.setDisplayName("§cTitel abnehmen");
        barrier.setItemMeta(barrierMeta);
        inv.setItem(inv.getSize() - 1, barrier);

        belegung.put(p.getUniqueId(), ids);
        p.openInventory(inv);
    }

    @EventHandler
    public void aufKlick(InventoryClickEvent e) {
        if (!TITEL.equals(e.getView().getTitle())) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;

        int platz = e.getRawSlot();
        if (platz < 0 || platz >= e.getInventory().getSize()) return;

        List<String> ids = belegung.get(p.getUniqueId());
        if (ids == null) return;

        // Letzter Platz: Titel abnehmen und zum Standard-Rang zurueckkehren
        if (platz == e.getInventory().getSize() - 1) {
            liste.tragen(p.getUniqueId(), null);
            p.sendMessage("§aTitel abgenommen");
            oeffnen(p);
            return;
        }

        String id = ids.get(platz);
        if (id == null) return;

        if (liste.besitzt(p.getUniqueId(), id)) {
            liste.tragen(p.getUniqueId(), id);
            p.sendMessage("§aTitel angewendet");
        } else {
            String grund = liste.kaufen(p, id);
            if (grund != null) {
                p.sendMessage("§c" + grund);
            } else {
                liste.tragen(p.getUniqueId(), id);
                p.sendMessage("§aTitel gekauft und angewendet");
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
            }
        }
        oeffnen(p);
    }

    @EventHandler
    public void aufSchliessen(InventoryCloseEvent e) {
        // Belegung vergessen, damit die Map nicht mit jedem Oeffnen weiter waechst
        if (e.getView().getTitle().equals(TITEL)) {
            Player p = (Player) e.getPlayer();
            belegung.remove(p.getUniqueId());
        }
    }
}
