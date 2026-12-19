package com.oekodaddy.schutz;

import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffectType;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PruefBewegung implements Listener {

    private final JavaPlugin plugin;
    private final Verstoesse verstoesse;
    private final Map<UUID, Integer> steigen = new ConcurrentHashMap<>();
    private final Map<UUID, Long> schonzeit = new ConcurrentHashMap<>();
    private final Map<UUID, Double> strecke = new ConcurrentHashMap<>();
    private final Map<UUID, Long> fenster = new ConcurrentHashMap<>();

    public PruefBewegung(JavaPlugin plugin, Verstoesse verstoesse) {
        this.plugin = plugin;
        this.verstoesse = verstoesse;
    }

    /** Ab jetzt eine Weile nicht pruefen. */
    private void schonen(Player p) {
        long dauer = plugin.getConfig().getLong("schonzeit-sekunden", 5L) * 1000L;
        schonzeit.put(p.getUniqueId(), System.currentTimeMillis() + dauer);
    }

    private boolean geschont(Player p) {
        Long bis = schonzeit.get(p.getUniqueId());
        return bis != null && System.currentTimeMillis() < bis;
    }

    @EventHandler public void aufTeleport(PlayerTeleportEvent e) { schonen(e.getPlayer()); }
    @EventHandler public void aufBeitritt(PlayerJoinEvent e) { schonen(e.getPlayer()); }
    @EventHandler public void aufWiedergeburt(PlayerRespawnEvent e) { schonen(e.getPlayer()); }
    @EventHandler public void aufWeltwechsel(PlayerChangedWorldEvent e) { schonen(e.getPlayer()); }

    @EventHandler
    public void aufSchaden(EntityDamageEvent e) {
        // Rueckstoss wirft den Spieler durch die Gegend - das ist kein Fliegen.
        if (e.getEntity() instanceof Player p) schonen(p);
    }

    @EventHandler
    public void aufVerlassen(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        steigen.remove(id); schonzeit.remove(id);
        strecke.remove(id); fenster.remove(id);
    }

    /**
     * Alle Gruende, aus denen jemand steigen oder schnell sein darf.
     * Lieber einen zu viel als einen zu wenig - ein Fehlalarm kostet
     * Vertrauen, ein uebersehener Cheat kostet nur Zeit.
     */
    private boolean erlaubt(Player p) {
        if (p.getGameMode() != GameMode.SURVIVAL) return true;
        if (p.hasPermission("oeko.schutz.ausnahme")) return true;
        if (p.getAllowFlight() || p.isFlying()) return true;
        if (p.isGliding() || p.isRiptiding()) return true;
        if (p.isInsideVehicle()) return true;
        if (p.isSwimming() || p.isClimbing()) return true;
        if (p.hasPotionEffect(PotionEffectType.LEVITATION)) return true;
        if (p.hasPotionEffect(PotionEffectType.SLOW_FALLING)) return true;
        if (p.hasPotionEffect(PotionEffectType.SPEED)) return true;
        if (p.hasPotionEffect(PotionEffectType.DOLPHINS_GRACE)) return true;
        Material unten = p.getLocation().clone().subtract(0, 1, 0).getBlock().getType();
        if (unten == Material.SLIME_BLOCK || unten == Material.HONEY_BLOCK) return true;
        Material drin = p.getLocation().getBlock().getType();
        if (drin == Material.WATER || drin == Material.BUBBLE_COLUMN
            || drin == Material.LAVA || drin == Material.COBWEB
            || drin == Material.SCAFFOLDING || drin == Material.LADDER
            || drin == Material.VINE) return true;
        return false;
    }

    @EventHandler(ignoreCancelled = true)
    public void aufBewegung(PlayerMoveEvent e) {
        if (!plugin.getConfig().getBoolean("aktiv", true)) return;
        if (e.getTo() == null) return;
        Player p = e.getPlayer();
        if (geschont(p) || erlaubt(p)) {
            steigen.remove(p.getUniqueId());
            return;
        }

        // --- Fliegen: wiederholt steigen, ohne Boden unter den Fuss ---
        double hoch = e.getTo().getY() - e.getFrom().getY();
        UUID id = p.getUniqueId();
        if (hoch > 0.0 && !p.isOnGround()) {
            int n = steigen.merge(id, 1, Integer::sum);
            int grenze = plugin.getConfig().getInt("fliegen-ticks", 25);
            if (n > grenze) {
                verstoesse.melden(p, "fliegen", n + " Schritte aufwärts ohne Grund");
                steigen.put(id, 0);
            }
        } else if (p.isOnGround()) {
            steigen.remove(id);
        }

        // --- Tempo: Strecke ueber eine Sekunde, nicht je Schritt ---
        double dx = e.getTo().getX() - e.getFrom().getX();
        double dz = e.getTo().getZ() - e.getFrom().getZ();
        double waagerecht = Math.sqrt(dx * dx + dz * dz);
        long jetzt = System.currentTimeMillis();
        Long start = fenster.get(id);
        if (start == null || jetzt - start > 1000L) {
            fenster.put(id, jetzt);
            strecke.put(id, waagerecht);
            return;
        }
        double gesamt = strecke.merge(id, waagerecht, Double::sum);
        double max = plugin.getConfig().getDouble("tempo-max-je-sekunde", 14.0);
        if (gesamt > max) {
            verstoesse.melden(p, "tempo",
                    String.format("%.1f", gesamt) + " Blöcke je Sekunde");
            fenster.put(id, jetzt);
            strecke.put(id, 0.0);
        }
    }
}
