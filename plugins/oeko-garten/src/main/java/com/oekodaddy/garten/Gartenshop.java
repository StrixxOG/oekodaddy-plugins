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
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import com.oekodaddy.api.Wirtschaft;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.UUID;

public final class Gartenshop implements Listener, InventoryHolder {

    private final JavaPlugin plugin;
    private final Gartenware ware;
    private final Wirtschaft wirtschaft;
    private final Map<UUID, Inventory> fenster = new ConcurrentHashMap<>();
    private final Map<UUID, List<Gartenware.Sorte>> angebote = new ConcurrentHashMap<>();
    private long letzterAbschnitt = -1L;

    public Gartenshop(JavaPlugin plugin, Gartenware ware, Wirtschaft wirtschaft) {
        this.plugin = plugin;
        this.ware = ware;
        this.wirtschaft = wirtschaft;
    }

    /**
     * Alles rund um den Garten gilt NUR in der Gartenwelt. Die Pruefung steht
     * absichtlich hier und nicht nur im Befehl: der Haendler ruft oeffnen()
     * direkt, und gekauft wird im Klickhandler.
     */
    private boolean inGartenwelt(Player p) {
        return p != null && p.getWorld() != null
            && p.getWorld().getName().equalsIgnoreCase(
                   plugin.getConfig().getString("welt", "garten"));
    }

    /** Je Spieler ein eigenes Fenster und ein eigenes Angebot. */
    private long abschnitt() {
        long minuten = Math.max(1L, plugin.getConfig().getLong("shop-rotation-minuten", 15L));
        return System.currentTimeMillis() / (minuten * 60000L);
    }

    /** Wann der naechste Wechsel faellig ist. */
    private long naechsterWechsel() {
        long minuten = Math.max(1L, plugin.getConfig().getLong("shop-rotation-minuten", 15L));
        return (abschnitt() + 1L) * minuten * 60000L;
    }

    public long restMinuten() {
        long rest = naechsterWechsel() - System.currentTimeMillis();
        return rest <= 0 ? 0 : rest / 60000L + 1L;
    }

    /**
     * Das Angebot dieses Spielers fuer den laufenden Abschnitt. Der
     * Startwert kommt aus Kennung UND Abschnitt - dadurch ist es fuer
     * ihn stabil, aber bei jedem Wechsel neu, und zwei Spieler sehen
     * Verschiedenes.
     */
    private List<Gartenware.Sorte> angebotFuer(UUID wer) {
        int plaetze = Math.max(1, Math.min(7, plugin.getConfig().getInt("shop-plaetze", 4)));
        Random r = new Random(wer.getMostSignificantBits() ^ wer.getLeastSignificantBits()
                              ^ (abschnitt() * 0x9E3779B97F4A7C15L));
        List<Gartenware.Sorte> aus = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < 80 && ids.size() < plaetze; i++) {
            Gartenware.Sorte s = ware.zufallsSorte(r);
            if (s != null && ids.add(s.id())) aus.add(s);
        }
        return aus;
    }

    /**
     * Baut oder frischt das Fenster dieses Spielers auf. Vorhandene
     * Fenster werden weiterbenutzt, damit sie beim Wechsel nicht
     * flackern.
     */
    private Inventory fensterFuer(Player p) {
        UUID id = p.getUniqueId();
        Inventory inv = fenster.get(id);
        if (inv == null) {
            inv = Bukkit.createInventory(this, 27, "§2Samenladen");
            fenster.put(id, inv);
        }
        List<Gartenware.Sorte> neu = angebotFuer(id);
        angebote.put(id, neu);
        inv.clear();
        for (int i = 0; i < neu.size(); i++) {
            Gartenware.Sorte s = neu.get(i);
            ItemStack it = ware.samen(s, 1);
            ItemMeta m = it.getItemMeta();
            if (m != null) {
                List<String> lore = m.getLore() == null
                        ? new ArrayList<String>() : new ArrayList<String>(m.getLore());
                lore.add("");
                lore.add("§7Preis: §6" + String.format("%,.0f", s.preis()) + " Sprossen");
                lore.add("§eLinksklick kauft einen");
                lore.add("§eShift-Klick kauft gleich acht");
                m.setLore(lore);
                it.setItemMeta(m);
            }
            inv.setItem(10 + i, it);
        }
        inv.setItem(22, uhr());
        return inv;
    }

    private ItemStack uhr() {
        ItemStack it = new ItemStack(Material.CLOCK);
        ItemMeta m = it.getItemMeta();
        if (m != null) {
            long rest = restMinuten();
            m.setDisplayName("§7Nächster Wechsel");
            List<String> l = new ArrayList<>();
            l.add("§7" + (rest <= 0 ? "jeden Moment" : rest + " Minuten"));
            l.add("§8Dein Angebot ist nur deins");
            m.setLore(l);
            it.setItemMeta(m);
        }
        return it;
    }

    public void oeffnen(Player p) {
        if (!inGartenwelt(p)) {
            p.sendMessage("§cDen Samenladen gibt es nur im Garten. Mit §f/garten§c kommst du hin.");
            return;
        }
        p.openInventory(fensterFuer(p));
    }

    @Override
    public Inventory getInventory() {
        return Bukkit.createInventory(null, 0);
    }

    @EventHandler
    public void aufKlick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player klicker)) return;
        Inventory meins = fenster.get(klicker.getUniqueId());
        if (meins == null || !meins.equals(e.getView().getTopInventory())) return;
        Inventory geklickt = e.getClickedInventory();
        if (geklickt == null) {
            e.setCancelled(true);
            return;
        }
        if (!geklickt.equals(meins)) {
            if (e.isShiftClick() || e.getClick() == ClickType.NUMBER_KEY
                    || e.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY
                    || e.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
                e.setCancelled(true);
            }
            return;
        }
        e.setCancelled(true);
        if (!inGartenwelt(klicker)) {
            klicker.closeInventory();
            klicker.sendMessage("§cDer Samenladen gilt nur im Garten.");
            return;
        }
        ItemStack geklicktItem = e.getCurrentItem();
        if (geklicktItem == null || geklicktItem.getType() == Material.AIR) return;

        List<Gartenware.Sorte> meinAngebot = angebote.get(klicker.getUniqueId());
        if (meinAngebot == null) return;

        int slot = e.getSlot();
        int index = slot - 10;
        if (index < 0 || index >= meinAngebot.size()) return;

        Gartenware.Sorte s = meinAngebot.get(index);
        int anzahl = e.isShiftClick() ? 8 : 1;
        double kosten = s.preis() * anzahl;

        if (wirtschaft == null) {
            klicker.sendMessage("§cDer Laden hat gerade keine Kasse.");
            return;
        }
        if (!wirtschaft.hatGenug(klicker.getUniqueId(), kosten)) {
            klicker.sendMessage("§cDafür reichen deine Sprossen nicht. Benötigt: §f" + wirtschaft.formatieren(kosten));
            return;
        }
        if (klicker.getInventory().firstEmpty() == -1) {
            klicker.sendMessage("§cDein Inventar ist voll.");
            return;
        }
        if (!wirtschaft.abbuchen(klicker.getUniqueId(), kosten, "Samen gekauft: " + s.name())) {
            klicker.sendMessage("§cDie Zahlung ist fehlgeschlagen.");
            return;
        }
        klicker.getInventory().addItem(ware.samen(s, anzahl));
        klicker.sendMessage("§aGekauft: §f" + anzahl + "x " + s.name() + "-Samen §7für §6" + wirtschaft.formatieren(kosten));
        klicker.playSound(klicker.getLocation(), Sound.ENTITY_VILLAGER_YES, 1.0f, 1.2f);
    }

    @EventHandler
    public void aufZiehen(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() != this) return;
        int oben = e.getView().getTopInventory().getSize();
        for (int platz : e.getRawSlots()) {
            if (platz < oben) {
                e.setCancelled(true);
                return;
            }
        }
    }

    /**
     * Frischt die offenen Fenster auf. Wechselt der Abschnitt, bekommt
     * jeder sein neues Angebot und eine Meldung.
     */
    public void pruefeRotation() {
        long jetzt = abschnitt();
        for (Map.Entry<UUID, Inventory> e : fenster.entrySet()) {
            Player p = Bukkit.getPlayer(e.getKey());
            if (p == null) continue;
            if (letzterAbschnitt != jetzt) {
                fensterFuer(p);
                p.sendMessage("§aDer Samenladen hat ein neues Angebot für dich.");
            } else {
                e.getValue().setItem(22, uhr());
            }
            p.updateInventory();
        }
        letzterAbschnitt = jetzt;
    }

    /** Abmelden */
    @EventHandler
    public void aufAbmelden(PlayerQuitEvent e) {
        fenster.remove(e.getPlayer().getUniqueId());
        angebote.remove(e.getPlayer().getUniqueId());
    }

    public int verkaufen(Player p) {
        if (!inGartenwelt(p)) {
            p.sendMessage("§cVerkaufen geht nur im Garten.");
            return 0;
        }
        double gesamtsumme = 0;
        int anzahl = 0;
        for (int i = 0; i < p.getInventory().getSize(); i++) {
            ItemStack it = p.getInventory().getItem(i);
            if (it != null && ware.istErnte(it)) {
                double einzel = ware.wertVonItem(it);
                double summe = einzel * it.getAmount();
                gesamtsumme += summe;
                anzahl += it.getAmount();
                p.getInventory().setItem(i, null);
            }
        }
        if (gesamtsumme > 0 && wirtschaft != null) {
            wirtschaft.gutschreiben(p.getUniqueId(), gesamtsumme, "Ernte verkauft");
        }
        if (anzahl > 0) {
            p.sendMessage("§aVerkauft: §f" + anzahl + " Früchte §7für §6" + wirtschaft.formatieren(gesamtsumme));
        } else {
            p.sendMessage("§7Du hast nichts zu verkaufen.");
        }
        return anzahl;
    }
}
