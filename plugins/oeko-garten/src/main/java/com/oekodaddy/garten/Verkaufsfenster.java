package com.oekodaddy.garten;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import com.oekodaddy.api.Wirtschaft;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class Verkaufsfenster implements Listener {

    private static final int GROESSE = 54;
    private static final int WARE_BIS = 45;
    private static final int PLATZ_ABBRUCH = 48;
    private static final int PLATZ_VERKAUF = 52;
    private static final int PLATZ_SUMME = 53;

    private final JavaPlugin plugin;
    private final Gartenware ware;
    private final Wirtschaft wirtschaft;

    /** Je Spieler ein eigenes Fenster - sonst teilen sich zwei eines. */
    private final Map<UUID, Inventory> offene = new ConcurrentHashMap<>();

    public Verkaufsfenster(JavaPlugin plugin, Gartenware ware, Wirtschaft wirtschaft) {
        this.plugin = plugin;
        this.ware = ware;
        this.wirtschaft = wirtschaft;
    }

    private boolean inGartenwelt(Player p) {
        String welt = plugin.getConfig().getString("welt", "garten");
        return p.getWorld().getName().equalsIgnoreCase(welt);
    }

    public void oeffnen(Player p) {
        if (!inGartenwelt(p)) {
            p.sendMessage("§cVerkaufen geht nur im Garten.");
            return;
        }
        Inventory inv = Bukkit.createInventory(null, GROESSE, "§2Ernte verkaufen");
        leiste(inv, 0.0);
        offene.put(p.getUniqueId(), inv);
        p.openInventory(inv);
        p.sendMessage("§7Leg deine Ernte hinein und bestätige mit dem grünen Haken.");
    }

    private ItemStack knopf(Material stoff, String name, String zeile) {
        ItemStack it = new ItemStack(stoff);
        ItemMeta m = it.getItemMeta();
        if (m != null) {
            m.setDisplayName(name);
            List<String> lore = new ArrayList<>();
            lore.add(zeile);
            m.setLore(lore);
            it.setItemMeta(m);
        }
        return it;
    }

    /** Baut die unterste Reihe neu und schreibt die Summe hinein. */
    private void leiste(Inventory inv, double summe) {
        ItemStack fuell = knopf(Material.GRAY_STAINED_GLASS_PANE, " ", "§8");
        for (int i = WARE_BIS; i < GROESSE; i++) {
            inv.setItem(i, fuell);
        }
        inv.setItem(PLATZ_ABBRUCH, knopf(Material.RED_STAINED_GLASS_PANE,
                "§c✘ Abbrechen", "§7Du bekommst alles zurück"));
        inv.setItem(PLATZ_VERKAUF, knopf(Material.LIME_STAINED_GLASS_PANE,
                "§a✔ Verkaufen", "§7Jetzt abrechnen"));
        inv.setItem(PLATZ_SUMME, knopf(Material.OAK_SIGN, "§6Summe",
                "§f" + (wirtschaft == null ? String.valueOf(summe)
                                           : wirtschaft.formatieren(summe))));
    }

    private double summeVon(Inventory inv) {
        double summe = 0.0;
        for (int i = 0; i < WARE_BIS; i++) {
            ItemStack it = inv.getItem(i);
            if (it != null && ware.istErnte(it)) {
                summe += ware.wertVonItem(it) * it.getAmount();
            }
        }
        return summe;
    }

    @EventHandler
    public void aufKlick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Inventory inv = offene.get(p.getUniqueId());
        if (inv == null || !inv.equals(e.getView().getTopInventory())) return;

        Inventory geklickt = e.getClickedInventory();
        if (geklickt != null && geklickt.equals(inv) && e.getRawSlot() >= WARE_BIS) {
            e.setCancelled(true);
            if (e.getRawSlot() == PLATZ_VERKAUF) {
                abrechnen(p, inv);
                p.closeInventory();
            } else if (e.getRawSlot() == PLATZ_ABBRUCH) {
                alleszurueck(p, inv);
                p.closeInventory();
                p.sendMessage("§7Abgebrochen - du hast alles zurück.");
            }
            return;
        }
        auffrischen(p, inv);
    }

    @EventHandler
    public void aufZiehen(InventoryDragEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Inventory inv = offene.get(p.getUniqueId());
        if (inv == null || !inv.equals(e.getView().getTopInventory())) return;
        for (int platz : e.getRawSlots()) {
            if (platz >= WARE_BIS && platz < GROESSE) {
                e.setCancelled(true);
                return;
            }
        }
        auffrischen(p, inv);
    }

    /**
     * Die Summe erst im naechsten Tick nachtragen: waehrend des
     * Klickereignisses steht der neue Inhalt noch nicht im Inventar.
     */
    private void auffrischen(Player p, Inventory inv) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!offene.containsKey(p.getUniqueId())) return;
            leiste(inv, summeVon(inv));
        });
    }

    private void abrechnen(Player p, Inventory inv) {
        double summe = 0.0;
        int stueck = 0;
        for (int i = 0; i < WARE_BIS; i++) {
            ItemStack it = inv.getItem(i);
            if (it == null) continue;
            if (ware.istErnte(it)) {
                summe += ware.wertVonItem(it) * it.getAmount();
                stueck += it.getAmount();
            } else {
                zurueck(p, it);
            }
            inv.setItem(i, null);
        }
        if (stueck > 0 && wirtschaft != null) {
            wirtschaft.gutschreiben(p.getUniqueId(), summe, "Ernte verkauft");
            p.sendMessage("§aVerkauft: §f" + stueck + " Früchte §7für §6"
                          + wirtschaft.formatieren(summe));
        } else {
            p.sendMessage("§7Nichts verkauft.");
        }
    }

    private void alleszurueck(Player p, Inventory inv) {
        for (int i = 0; i < WARE_BIS; i++) {
            ItemStack it = inv.getItem(i);
            if (it == null) continue;
            zurueck(p, it);
            inv.setItem(i, null);
        }
    }

    private void zurueck(Player p, ItemStack it) {
        Map<Integer, ItemStack> rest = p.getInventory().addItem(it);
        for (ItemStack ueber : rest.values()) {
            p.getWorld().dropItemNaturally(p.getLocation(), ueber);
        }
    }

    /**
     * Einfaches Schliessen gilt als Abbruch - verkauft wird nur per
     * Knopf. Sonst kostet ein verrutschter Mausklick die halbe Ernte.
     */
    @EventHandler
    public void aufSchliessen(InventoryCloseEvent e) {
        if (!(e.getPlayer() instanceof Player p)) return;
        Inventory inv = offene.remove(p.getUniqueId());
        if (inv == null || !inv.equals(e.getInventory())) return;
        alleszurueck(p, inv);
    }

    @EventHandler
    public void aufAbmelden(PlayerQuitEvent e) {
        Inventory inv = offene.remove(e.getPlayer().getUniqueId());
        if (inv == null) return;
        for (int i = 0; i < WARE_BIS; i++) {
            ItemStack it = inv.getItem(i);
            if (it != null) {
                e.getPlayer().getWorld().dropItemNaturally(
                        e.getPlayer().getLocation(), it);
            }
        }
    }
}
