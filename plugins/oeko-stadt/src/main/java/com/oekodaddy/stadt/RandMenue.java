package com.oekodaddy.stadt;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Platzhalter - wird vom Bauauftrag ersetzt. */
public final class RandMenue implements Listener, InventoryHolder {

    private final JavaPlugin plugin;
    private final Rand rand;
    private final Verbund verbund;

    // Welches Grundstueck war gemeint, als das Fenster aufging? Beim
    // Anklicken steht der Spieler vielleicht nicht mehr dort.
    private final Map<UUID, OekoStadt.Plot> offen = new ConcurrentHashMap<>();

    // Die Auswahl. Reihenfolge ist auch die Reihenfolge im Fenster.
    private static final Material[] AUSWAHL = {
        Material.STONE_SLAB, Material.SMOOTH_STONE_SLAB, Material.COBBLESTONE_SLAB,
        Material.OAK_SLAB, Material.SPRUCE_SLAB, Material.DARK_OAK_SLAB,
        Material.OAK_LEAVES, Material.SPRUCE_LEAVES, Material.BIRCH_LEAVES,
        Material.AZALEA_LEAVES, Material.FLOWERING_AZALEA_LEAVES, Material.MANGROVE_LEAVES,
        Material.OAK_FENCE, Material.SPRUCE_FENCE, Material.BAMBOO_FENCE,
        Material.COBBLESTONE_WALL, Material.MOSSY_COBBLESTONE_WALL, Material.STONE_BRICK_WALL,
        Material.WHITE_CARPET, Material.GREEN_CARPET, Material.LIME_CARPET,
        Material.TORCH, Material.LANTERN
    };

    public RandMenue(JavaPlugin plugin, Rand rand, Verbund verbund) {
        this.plugin = plugin;
        this.rand = rand;
        this.verbund = verbund;
    }

    @Override
    public Inventory getInventory() {
        return Bukkit.createInventory(this, 36, Component.text("Grundstücksrand"));
    }

    // FENSTER OEFFNEN
    public void oeffnen(Player p, OekoStadt.Plot plot) {
        Inventory inv = Bukkit.createInventory(this, 36,
                Component.text("§2Grundstücksrand"));
        for (int i = 0; i < AUSWAHL.length && i < 27; i++) {
            inv.setItem(i, knopf(AUSWAHL[i]));
        }
        ItemStack weg = new ItemStack(Material.BARRIER);
        ItemMeta wm = weg.getItemMeta();
        wm.displayName(Component.text("§cRand abräumen"));
        wm.lore(List.of(Component.text("§7Entfernt nur Randmaterial."),
                        Component.text("§7Deine Bauten bleiben stehen.")));
        weg.setItemMeta(wm);
        inv.setItem(31, weg);
        offen.put(p.getUniqueId(), plot);
        p.openInventory(inv);
    }

    private ItemStack knopf(Material m) {
        ItemStack it = new ItemStack(m);
        ItemMeta im = it.getItemMeta();
        im.displayName(Component.text("§a" + schoen(m)));
        im.lore(List.of(Component.text("§7Klicken, um den Rand zu setzen.")));
        it.setItemMeta(im);
        return it;
    }

    /** STONE_BRICK_WALL wird zu "Stone Brick Wall". */
    private static String schoen(Material m) {
        String[] teile = m.name().toLowerCase().split("_");
        StringBuilder sb = new StringBuilder();
        for (String t : teile) {
            if (t.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(t.charAt(0))).append(t.substring(1));
        }
        return sb.toString();
    }

    // ANKLICKEN
    @EventHandler
    public void aufKlick(InventoryClickEvent e) {
        // Am InventoryHolder erkennen, nicht am Titel - der Titel laesst
        // sich faelschen und ist uebersetzbar.
        if (e.getInventory().getHolder() != this) return;
        e.setCancelled(true);                  // nichts herausnehmen
        if (!(e.getWhoClicked() instanceof Player p)) return;
        ItemStack geklickt = e.getCurrentItem();
        if (geklickt == null || geklickt.getType() == Material.AIR) return;

        OekoStadt.Plot plot = offen.get(p.getUniqueId());
        if (plot == null) {
            p.closeInventory();
            return;
        }
        World w = p.getWorld();
        if (geklickt.getType() == Material.BARRIER) {
            p.sendMessage("§a" + rand.entfernen(w, verbund.gruppe(plot.gx() + ":" + plot.gz()), verbund) + " Randblöcke abgeraeumt.");
            p.closeInventory();
            return;
        }
        if (!Rand.erlaubt(geklickt.getType())) return;
        p.sendMessage("§a" + rand.setzen(w, verbund.gruppe(plot.gx() + ":" + plot.gz()), verbund, geklickt.getType())
                    + " Randbloecke gesetzt.");
        p.closeInventory();
    }

    @EventHandler
    public void aufSchliessen(InventoryCloseEvent e) {
        if (e.getInventory().getHolder() != this) return;
        offen.remove(e.getPlayer().getUniqueId());
    }
}
