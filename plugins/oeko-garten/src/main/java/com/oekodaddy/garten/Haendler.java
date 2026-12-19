package com.oekodaddy.garten;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.UUID;

public final class Haendler implements Listener {

    private final JavaPlugin plugin;
    private final Parzellen parzellen;
    private final Gartenshop shop;
    private final Verkaufsfenster verkauf;
    private final Geraeteladen laden;
    private final NamespacedKey keyBesitzer;   // "haendler_besitzer"
    private final NamespacedKey keyArt;        // "haendler_art"

    public Haendler(JavaPlugin plugin, Parzellen parzellen, Gartenshop shop,
                    Verkaufsfenster verkauf, Geraeteladen laden) {
        this.plugin = plugin;
        this.parzellen = parzellen;
        this.shop = shop;
        this.verkauf = verkauf;
        this.laden = laden;
        this.keyBesitzer = new NamespacedKey(plugin, "haendler_besitzer");
        this.keyArt = new NamespacedKey(plugin, "haendler_art");
    }

    /**
     * Am Rand der Parzelle, nicht mitten im Beet. Die drei stehen in
     * derselben Reihe nebeneinander, damit niemand suchen muss.
     */
    public Location platz(Parzellen.Parzelle p, World w, String art) {
        Location m = parzellen.mitte(p, w);
        int feld = plugin.getConfig().getInt("parzelle-groesse", 24);
        double dx = 0.0;
        if (art.equals("samen")) dx = -3.0;
        if (art.equals("booster")) dx = 3.0;
        return new Location(w, m.getX() + dx, m.getY(),
                            m.getZ() - (feld / 2.0) + 1.5, 0f, 0f);
    }

    private static final String[] ARTEN = { "samen", "ankauf", "booster" };

    /**
     * Stellt sicher, dass auf dieser Parzelle genau drei Haendler stehen.
     * Vorhandene werden erkannt an der Markierung im PersistentDataContainer.
     */
    public void sicherstellen(Parzellen.Parzelle p, World w) {
        for (String art : ARTEN) {
            einenSicherstellen(p, w, art);
        }
    }

    private void einenSicherstellen(Parzellen.Parzelle p, World w, String art) {
        Location ort = platz(p, w, art);
        if (!w.isChunkLoaded(ort.getBlockX() >> 4, ort.getBlockZ() >> 4)) {
            return;   // ohne geladenen Chunk geht kein Spawn
        }
        for (Entity e : w.getNearbyEntities(ort, 2, 3, 2)) {
            String wem = besitzerVon(e);
            if (wem == null || !wem.equals(p.besitzer().toString())) continue;
            String hat = artVon(e);
            if (hat != null && hat.equals(art)) {
                return;          // der Richtige steht schon da
            }
            // Falsche Art oder Altbestand ohne Markierung: an diesem
            // Platz hat er nichts verloren. Seine eigene Art entsteht
            // gleich an der richtigen Stelle neu.
            e.remove();
        }
        Villager v = w.spawn(ort, Villager.class);
        v.setProfession(beruf(art));
        v.setCustomName(anzeige(art));
        v.setCustomNameVisible(true);
        v.setAI(false);
        v.setInvulnerable(true);
        v.setSilent(true);
        v.setPersistent(true);
        v.setRemoveWhenFarAway(false);
        v.setCollidable(false);
        v.getPersistentDataContainer()
         .set(keyBesitzer, PersistentDataType.STRING, p.besitzer().toString());
        v.getPersistentDataContainer()
         .set(keyArt, PersistentDataType.STRING, art);
    }

    private Villager.Profession beruf(String art) {
        if (art.equals("ankauf")) return Villager.Profession.LIBRARIAN;
        if (art.equals("booster")) return Villager.Profession.CLERIC;
        return Villager.Profession.FARMER;
    }

    private String anzeige(String art) {
        if (art.equals("ankauf")) return "§6Aufkäufer";
        if (art.equals("booster")) return "§dGärtnerin";
        return "§aSamenhändler";
    }

    private String artVon(Entity e) {
        return e.getPersistentDataContainer()
                .get(keyArt, PersistentDataType.STRING);
    }

    /** true, wenn dieses Wesen ein Haendler von uns ist. */
    private String besitzerVon(Entity e) {
        return e.getPersistentDataContainer()
                .get(keyBesitzer, PersistentDataType.STRING);
    }

    /**
     * ANKLICKEN OEFFNET DEN LADEN
     */
    @EventHandler(ignoreCancelled = true)
    public void aufKlick(PlayerInteractEntityEvent e) {
        if (e instanceof PlayerInteractAtEntityEvent) return;
        String wem = besitzerVon(e.getRightClicked());
        if (wem == null) return;
        if (e.getHand() != EquipmentSlot.HAND) return;   // Nebenhand ueberspringen
        e.setCancelled(true);                            // kein Dorfbewohner-Handel
        String art = artVon(e.getRightClicked());
        if (art == null) art = "samen";
        if (art.equals("ankauf")) {
            verkauf.oeffnen(e.getPlayer());
        } else if (art.equals("booster")) {
            laden.oeffnen(e.getPlayer());
        } else {
            shop.oeffnen(e.getPlayer());
        }
    }

    /**
     * UNVERWUNDBAR UND UNVERRUECKBAR
     */
    @EventHandler
    public void aufSchaden(EntityDamageEvent e) {
        if (besitzerVon(e.getEntity()) != null) e.setCancelled(true);
    }

    @EventHandler
    public void aufZielen(EntityTargetLivingEntityEvent e) {
        if (besitzerVon(e.getEntity()) != null) e.setCancelled(true);
    }

    /**
     * NUR DEN EIGENEN SEHEN
     * Blendet fremde Haendler aus. Jeder soll nur den auf seiner eigenen
     * Parzelle sehen - sonst stuenden beim Besuch fremde Haendler herum.
     */
    public void sichtbarkeit(Player p) {
        if (!parzellen.inGartenwelt(p.getLocation())) return;
        Parzellen.Parzelle meine = parzellen.meine(p.getUniqueId());
        String meinId = meine == null ? null : meine.besitzer().toString();
        for (Entity e : p.getWorld().getEntities()) {
            String wem = besitzerVon(e);
            if (wem == null) continue;
            if (meinId != null && wem.equals(meinId)) {
                p.showEntity(plugin, e);
            } else {
                p.hideEntity(plugin, e);
            }
        }
    }

    /**
     * LAUFENDE PFLEGE
     * Wird von aussen regelmaessig gerufen: setzt fehlende Haendler nach
     * und richtet die Sichtbarkeit fuer alle Spieler in der Gartenwelt.
     */
    public void pflegen() {
        String weltName = plugin.getConfig().getString("welt", "garten");
        World w = Bukkit.getWorld(weltName);
        if (w == null) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!parzellen.inGartenwelt(p.getLocation())) continue;
            Parzellen.Parzelle meine = parzellen.meine(p.getUniqueId());
            if (meine != null) sicherstellen(meine, w);
            sichtbarkeit(p);
        }
    }

}
