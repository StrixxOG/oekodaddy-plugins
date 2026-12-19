package com.oekodaddy.garten;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import com.oekodaddy.api.Wirtschaft;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class Geraeteladen implements Listener, InventoryHolder {

    private final JavaPlugin plugin;
    private final Gartengeraet geraete;
    private final Wirtschaft wirtschaft;
    private final Inventory fenster;

    public Geraeteladen(JavaPlugin plugin, Gartengeraet geraete, Wirtschaft wirtschaft) {
        this.plugin = plugin;
        this.geraete = geraete;
        this.wirtschaft = wirtschaft;
        this.fenster = Bukkit.createInventory(this, 27, "§dGartengeräte");
        fuellen();
    }

    @Override
    public Inventory getInventory() { return fenster; }

    private boolean inGartenwelt(Player p) {
        return p.getWorld().getName().equalsIgnoreCase(
                plugin.getConfig().getString("welt", "garten"));
    }

    private void fuellen() {
        int platz = 10;
        for (Gartengeraet.Geraet g : geraete.alle()) {
            ItemStack it = geraete.bauen(g, 1);
            ItemMeta m = it.getItemMeta();
            if (m != null) {
                List<String> lore = m.getLore() == null
                        ? new ArrayList<String>() : new ArrayList<String>(m.getLore());
                lore.add("");
                lore.add("§7Preis: §6" + (wirtschaft == null
                        ? String.valueOf(g.preis()) : wirtschaft.formatieren(g.preis())));
                lore.add("§8Klicken zum Kaufen");
                m.setLore(lore);
                it.setItemMeta(m);
            }
            fenster.setItem(platz, it);
            platz++;
            if (platz == 13) platz = 14;     // Luecke in der Mitte lassen
        }
    }

    public void oeffnen(Player p) {
        if (!inGartenwelt(p)) {
            p.sendMessage("§cDie Gärtnerin steht nur im Garten.");
            return;
        }
        p.openInventory(fenster);
    }

    @EventHandler
    public void aufKlick(InventoryClickEvent e) {
        // ZUERST pruefen, ob es unser Fenster ist. Bricht man vorher
        // ab, friert jeder Inventarklick auf dem Server ein.
        if (e.getView().getTopInventory().getHolder() != this) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Inventory geklickt = e.getClickedInventory();
        if (geklickt == null) { e.setCancelled(true); return; }
        if (geklickt.getHolder() != this) {
            // Eigenes Inventar - nur das Hineinschieben sperren.
            if (e.isShiftClick() || e.getClick() == ClickType.NUMBER_KEY
                    || e.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY
                    || e.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
                e.setCancelled(true);
            }
            return;
        }
        e.setCancelled(true);
        if (!inGartenwelt(p)) return;
        ItemStack it = e.getCurrentItem();
        if (it == null || it.getType() == Material.AIR) return;
        Gartengeraet.Geraet g = null;
        for (Gartengeraet.Geraet k : geraete.alle()) {
            if (k.stoff() == it.getType()) { g = k; break; }
        }
        if (g == null) return;
        if (wirtschaft == null) {
            p.sendMessage("§cDie Wirtschaft ist nicht erreichbar.");
            return;
        }
        if (p.getInventory().firstEmpty() == -1) {
            p.sendMessage("§cDein Inventar ist voll.");
            return;
        }
        if (!wirtschaft.abbuchen(p.getUniqueId(), g.preis(), "Gartengerät: " + g.id())) {
            p.sendMessage("§cDafür reichen deine Sprossen nicht.");
            return;
        }
        p.getInventory().addItem(geraete.bauen(g, 1));
        p.sendMessage("§aGekauft: " + g.name() + " §7für §6"
                    + wirtschaft.formatieren(g.preis()));
        p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_YES, 1.0f, 1.0f);
    }

    @EventHandler
    public void aufZiehen(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() != this) return;
        int oben = e.getView().getTopInventory().getSize();
        for (int platz : e.getRawSlots()) {
            if (platz < oben) { e.setCancelled(true); return; }
        }
    }
}
