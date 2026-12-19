package com.oekodaddy.stadt;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Platzhalter - wird vom Bauauftrag ersetzt. */
public final class FlaggenMenue implements Listener, InventoryHolder {

    private final JavaPlugin plugin;
    private final Flaggen flaggen;
    private final NamespacedKey keyFlagge;
    private final Map<UUID, String> offen = new ConcurrentHashMap<>();

    private static final Map<String, String[]> TEXTE = Map.of(
        "betreten",     new String[]{"Betreten",     "Dürfen Fremde dein Grundstück betreten?"},
        "mobs",         new String[]{"Mobs",         "Spawnen hier Monster und Tiere?"},
        "explosionen",  new String[]{"Explosionen",  "Richten Creeper und TNT Schaden an?"},
        "interagieren", new String[]{"Anfassen",     "Dürfen Fremde Türen und Truhen benutzen?"},
        "feuer",        new String[]{"Feuer",        "Darf sich Feuer ausbreiten?"},
        "pvp",          new String[]{"PvP",          "Dürfen sich Spieler hier schlagen?"}
    );

    public FlaggenMenue(JavaPlugin plugin, Flaggen flaggen) {
        this.plugin = plugin;
        this.flaggen = flaggen;
        this.keyFlagge = new NamespacedKey(plugin, "flagge");
    }

    @Override
    public Inventory getInventory() {
        return Bukkit.createInventory(this, 27, Component.text("Einstellungen"));
    }

    public void oeffnen(Player p, OekoStadt.Plot plot) {
        String id = plot.gx() + ":" + plot.gz();
        Inventory inv = Bukkit.createInventory(this, 27,
                Component.text("§2Grundstück " + id));
        int[] plaetze = { 10, 11, 12, 14, 15, 16 };
        for (int i = 0; i < Flaggen.NAMEN.length && i < plaetze.length; i++) {
            inv.setItem(plaetze[i], knopf(id, Flaggen.NAMEN[i]));
        }
        offen.put(p.getUniqueId(), id);
        p.openInventory(inv);
    }

    private ItemStack knopf(String plotId, String flagge) {
        boolean an = flaggen.wert(plotId, flagge);
        ItemStack it = new ItemStack(an ? Material.LIME_WOOL : Material.RED_WOOL);
        ItemMeta im = it.getItemMeta();
        String[] t = TEXTE.getOrDefault(flagge, new String[]{flagge, ""});
        im.displayName(Component.text((an ? "§a" : "§c") + t[0]
                + "§7: " + (an ? "an" : "aus")));
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("§7" + t[1]));
        lore.add(Component.empty());
        lore.add(Component.text("§eKlicken zum Umschalten"));
        im.lore(lore);
        im.getPersistentDataContainer().set(keyFlagge, PersistentDataType.STRING, flagge);
        it.setItemMeta(im);
        return it;
    }

    @EventHandler
    public void aufKlick(InventoryClickEvent e) {
        if (e.getInventory().getHolder() != this) return;
        // Erst pruefen, ob es UNSER Fenster ist - sonst bricht dieser
        // Handler jeden Inventarklick auf dem ganzen Server ab.
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        ItemStack it = e.getCurrentItem();
        if (it == null || it.getType() == Material.AIR) return;
        ItemMeta im = it.getItemMeta();
        if (im == null) return;
        String flagge = im.getPersistentDataContainer()
                          .get(keyFlagge, PersistentDataType.STRING);
        if (flagge == null) return;
        String plotId = offen.get(p.getUniqueId());
        if (plotId == null) { p.closeInventory(); return; }

        boolean neu = flaggen.umschalten(plotId, flagge);
        String[] t = TEXTE.getOrDefault(flagge, new String[]{flagge, ""});
        p.sendMessage("§7" + t[0] + ": " + (neu ? "§aan" : "§caus"));
        e.getInventory().setItem(e.getSlot(), knopf(plotId, flagge));
    }

    @EventHandler
    public void aufSchliessen(InventoryCloseEvent e) {
        if (e.getInventory().getHolder() != this) return;
        offen.remove(e.getPlayer().getUniqueId());
    }
}
