package com.oekodaddy.aufgaben;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.ArrayList;
import java.util.List;

public final class AufgabenMenue implements Listener, InventoryHolder {

    private final JavaPlugin plugin;
    private final Tagesaufgaben aufgaben;
    private final Treue treue;
    private final NamespacedKey keyId;      // "aufgabe_id"

    public AufgabenMenue(JavaPlugin plugin, Tagesaufgaben aufgaben, Treue treue) {
        this.plugin = plugin;
        this.aufgaben = aufgaben;
        this.treue = treue;
        this.keyId = new NamespacedKey(plugin, "aufgabe_id");
    }

    @Override
    public Inventory getInventory() {
        return Bukkit.createInventory(this, 27, Component.text("Aufgaben"));
    }

    public void oeffnen(Player p) {
        Inventory inv = Bukkit.createInventory(this, 27,
                Component.text("§2Tagesaufgaben"));
        List<Tagesaufgaben.Aufgabe> heute = aufgaben.heutige(p.getUniqueId());
        int[] plaetze = { 10, 12, 14 };
        for (int i = 0; i < heute.size() && i < plaetze.length; i++) {
            inv.setItem(plaetze[i], knopf(p, heute.get(i)));
        }
        inv.setItem(22, treueKnopf(p));
        p.openInventory(inv);
    }

    private ItemStack knopf(Player p, Tagesaufgaben.Aufgabe a) {
        int stand = aufgaben.stand(p.getUniqueId(), a.id());
        boolean fertig = stand >= a.ziel();
        boolean weg = aufgaben.abgeholt(p.getUniqueId(), a.id());

        Material m;
        if (weg) {
            m = Material.GRAY_DYE;
        } else if (fertig) {
            m = Material.LIME_DYE;
        } else {
            m = Material.ORANGE_DYE;
        }
        ItemStack it = new ItemStack(m);
        ItemMeta im = it.getItemMeta();
        im.displayName(Component.text("§f" + a.text()));
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("§7Fortschritt: §f" + stand + "§7/§f" + a.ziel()));
        lore.add(Component.text("§7Belohnung: §6"
                + String.format("%,.0f", a.belohnung()) + " Sprossen"));
        lore.add(Component.empty());
        if (weg) {
            lore.add(Component.text("§8bereits abgeholt"));
        } else if (fertig) {
            lore.add(Component.text("§aKlicken zum Abholen"));
        } else {
            lore.add(Component.text("§7noch " + (a.ziel() - stand) + " zu tun"));
        }
        im.lore(lore);
        im.getPersistentDataContainer().set(keyId, PersistentDataType.STRING, a.id());
        it.setItemMeta(im);
        return it;
    }

    private ItemStack treueKnopf(Player p) {
        boolean weg = treue.heuteSchonAbgeholt(p.getUniqueId());
        int serie = treue.naechsteSerie(p.getUniqueId());
        ItemStack it = new ItemStack(weg ? Material.CLOCK : Material.SUNFLOWER);
        ItemMeta im = it.getItemMeta();
        im.displayName(Component.text(weg ? "§7Treuebelohnung"
                                          : "§eTreuebelohnung"));
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("§7Serie: §f" + serie + " Tag(e)"));
        lore.add(Component.text("§7Betrag: §6"
                + String.format("%,.0f", treue.betragFuer(serie)) + " Sprossen"));
        if (treue.istMeilenstein(serie)) {
            lore.add(Component.text("§d✦ Meilenstein!"));
        }
        lore.add(Component.empty());
        lore.add(Component.text(weg ? "§8heute schon abgeholt"
                                    : "§aKlicken zum Abholen"));
        im.lore(lore);
        im.getPersistentDataContainer().set(keyId, PersistentDataType.STRING, "__treue__");
        it.setItemMeta(im);
        return it;
    }

    @EventHandler
    public void aufKlick(InventoryClickEvent e) {
        if (e.getInventory().getHolder() != this) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        ItemStack it = e.getCurrentItem();
        if (it == null || it.getType() == Material.AIR) return;
        ItemMeta im = it.getItemMeta();
        if (im == null) return;
        String id = im.getPersistentDataContainer()
                      .get(keyId, PersistentDataType.STRING);
        if (id == null) return;

        if (id.equals("__treue__")) {
            int serie = treue.abholen(p);
            if (serie > 0) {
                p.sendMessage("§aTreuebelohnung abgeholt – Tag §f"
                        + serie + "§a der Serie.");
            } else {
                p.sendMessage("§7Heute hast du schon abgeholt.");
            }
        } else if (aufgaben.abholen(p, id)) {
            p.sendMessage("§aBelohnung abgeholt.");
        } else {
            p.sendMessage("§7Das geht gerade nicht.");
            return;
        }
        oeffnen(p);
    }
}
