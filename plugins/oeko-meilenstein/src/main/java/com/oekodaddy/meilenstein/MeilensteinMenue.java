package com.oekodaddy.meilenstein;

import com.oekodaddy.meilenstein.Meilensteine.Stein;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class MeilensteinMenue implements Listener {
    private static final String TITEL = "§8Meilensteine";
    private final JavaPlugin plugin;
    private final Meilensteine steine;

    public MeilensteinMenue(JavaPlugin plugin, Meilensteine steine) {
        this.plugin = plugin;
        this.steine = steine;
    }

    public void oeffnen(Player p) {
        Inventory inv = Bukkit.createInventory(null, 27, TITEL);
        // Rahmen mit grauem Glas füllen, damit die Lücken gefüllt sind
        for (int i = 0; i < 27; i++) {
            if (i >= 10 && i <= 16) continue;
            ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
            ItemMeta m = pane.getItemMeta();
            m.setDisplayName(" ");
            pane.setItemMeta(m);
            inv.setItem(i, pane);
        }
        // Meilensteine in die Mitte legen
        int platz = 10;
        Collection<Stein> alle = steine.alle();
        for (Stein s : alle) {
            if (platz > 16) break;
            int stand = steine.standVon(p.getUniqueId(), s.art());
            boolean fertig = steine.erreicht(p.getUniqueId(), s);
            boolean weg = steine.hatAbgeholt(p.getUniqueId(), s.id());
            ItemStack it = new ItemStack(s.item());
            ItemMeta m = it.getItemMeta();
            if (weg) m.setDisplayName("§7" + s.titel() + " §8(abgeholt)");
            else if (fertig) m.setDisplayName("§6§l" + s.titel());
            else m.setDisplayName("§e" + s.titel());
            List<String> lore = new ArrayList<>();
            lore.add("§7" + s.text());
            lore.add(balken(stand, s.ziel()) + " §f" + stand + " / " + s.ziel());
            if (fertig && !weg) lore.add("§aKlick zum Abholen");
            if (!fertig) lore.add("§8noch " + (s.ziel() - stand));
            for (Map.Entry<String, Integer> e : s.zauber().entrySet()) {
                lore.add("§7- " + e.getKey() + " " + e.getValue());
            }
            m.setLore(lore);
            it.setItemMeta(m);
            inv.setItem(platz, it);
            platz++;
        }
        p.openInventory(inv);
    }

    /** Zehn Felder, gefüllt nach Fortschritt. */
    private String balken(int stand, int ziel) {
        int voll = ziel <= 0 ? 10 : (int) Math.min(10, (long) stand * 10 / ziel);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 10; i++) {
            sb.append(i < voll ? "§a|" : "§8|");
        }
        return sb.toString();
    }

    @EventHandler
    public void aufKlick(InventoryClickEvent e) {
        if (!TITEL.equals(e.getView().getTitle())) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        int platz = e.getRawSlot();
        if (platz < 10 || platz > 16) return;
        // Stein an der geklickten Position ermitteln
        int idx = platz - 10;
        Collection<Stein> alle = steine.alle();
        Stein s = null;
        int i = 0;
        for (Stein candidate : alle) {
            if (i == idx) { s = candidate; break; }
            i++;
        }
        if (s == null) return;
        ItemStack lohn = steine.abholen(p.getUniqueId(), s.id());
        if (lohn == null) { p.sendMessage("§cFehler beim Abholen."); return; }
        // Restliche Items auf den Boden werfen, falls das Inventar voll ist
        Map<Integer, ItemStack> rest = p.getInventory().addItem(lohn);
        if (!rest.isEmpty()) {
            for (ItemStack item : rest.values()) {
                p.getWorld().dropItem(p.getLocation(), item);
            }
        }
        p.sendMessage("§aMeilenstein abgeholt!");
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
        oeffnen(p);
    }
}
