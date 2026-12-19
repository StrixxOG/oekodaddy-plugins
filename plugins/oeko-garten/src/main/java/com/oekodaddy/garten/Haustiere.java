package com.oekodaddy.garten;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.UUID;

public final class Haustiere implements Listener {

    private final JavaPlugin plugin;
    private final NamespacedKey keyHerr;    // "haustier_herr"

    public Haustiere(JavaPlugin plugin) {
        this.plugin = plugin;
        this.keyHerr = new NamespacedKey(plugin, "haustier_herr");
    }

    /**
     * Setzt das Haustier eines Spielers. Ein vorhandenes wird vorher
     * entfernt - jeder hat genau eines.
     */
    public void setzen(Player besitzer, EntityType art, String name) {
        entfernen(besitzer.getUniqueId());
        Location ort = besitzer.getLocation();
        if (!(ort.getWorld().spawnEntity(ort, art) instanceof LivingEntity t)) return;
        t.setCustomName("§d" + name);
        t.setCustomNameVisible(true);
        t.setPersistent(true);
        t.setRemoveWhenFarAway(false);
        t.setInvulnerable(true);
        t.setCollidable(false);
        // Keine Schwerkraft ins Nichts: die Inseln schweben, ein
        // herunterfallendes Tier waere fuer immer weg.
        t.setSilent(true);
        if (t instanceof Tameable zahm) {
            zahm.setTamed(true);
            zahm.setOwner(besitzer);
        }
        t.getPersistentDataContainer().set(keyHerr, PersistentDataType.STRING,
                                           besitzer.getUniqueId().toString());
        besitzer.sendMessage("§d" + name + " §7folgt dir jetzt.");
    }

    /** Das Tier dieses Spielers in allen Welten - oder null. */
    public LivingEntity finden(UUID wer) {
        String kennung = wer.toString();
        for (World w : Bukkit.getWorlds()) {
            for (LivingEntity e : w.getLivingEntities()) {
                String s = e.getPersistentDataContainer()
                            .get(keyHerr, PersistentDataType.STRING);
                if (kennung.equals(s)) return e;
            }
        }
        return null;
    }

    public void entfernen(UUID wer) {
        LivingEntity t = finden(wer);
        if (t != null) t.remove();
    }

    public boolean istHaustier(Entity e) {
        return e.getPersistentDataContainer().has(keyHerr, PersistentDataType.STRING);
    }

    /**
     * Haelt jedes Tier bei seinem Besitzer. Zu weit weg oder unter
     * der Insel heisst: sofort zurueckholen. Die Gartenwelt besteht
     * aus schwebenden Inseln - ohne das waere ein Tier beim ersten
     * Fehltritt fuer immer verloren.
     */
    public void takt() {
        int weit = Math.max(4, plugin.getConfig().getInt("haustier-abstand", 12));
        int boden = plugin.getConfig().getInt("haustier-mindesthoehe", 50);
        for (Player p : Bukkit.getOnlinePlayers()) {
            LivingEntity t = finden(p.getUniqueId());
            if (t == null) continue;
            boolean andereWelt = !t.getWorld().equals(p.getWorld());
            boolean zuTief = t.getLocation().getY() < boden;
            boolean zuWeit = !andereWelt
                    && t.getLocation().distanceSquared(p.getLocation()) > (double) weit * weit;
            if (andereWelt || zuTief || zuWeit) {
                t.teleport(p.getLocation());
                t.setFallDistance(0f);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void aufSchaden(EntityDamageEvent e) {
        if (istHaustier(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void aufZielen(EntityTargetLivingEntityEvent e) {
        if (istHaustier(e.getEntity())) e.setCancelled(true);
    }

    /** Fremde Tiere soll niemand anfassen. */
    @EventHandler(ignoreCancelled = true)
    public void aufKlick(PlayerInteractEntityEvent e) {
        Entity t = e.getRightClicked();
        if (!istHaustier(t)) return;
        String s = t.getPersistentDataContainer()
                    .get(keyHerr, PersistentDataType.STRING);
        e.setCancelled(true);
        if (s != null && s.equals(e.getPlayer().getUniqueId().toString())) {
            e.getPlayer().sendMessage("§7Das ist " + t.getCustomName() + "§7, dein Haustier.");
        }
    }

    @EventHandler
    public void aufAbmelden(PlayerQuitEvent e) {
        // Beim Abmelden verschwindet es, beim naechsten Kauf oder
        // Beitreten kommt es wieder - sonst stehen ueberall
        // herrenlose Tiere herum.
        entfernen(e.getPlayer().getUniqueId());
    }
}
