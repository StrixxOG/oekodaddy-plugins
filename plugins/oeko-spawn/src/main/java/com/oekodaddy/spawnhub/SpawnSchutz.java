package com.oekodaddy.spawnhub;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class SpawnSchutz implements Listener {

    private final JavaPlugin plugin;
    private final SpawnBau bau;

    public SpawnSchutz(JavaPlugin plugin, SpawnBau bau) {
        this.plugin = plugin;
        this.bau = bau;
    }

    private World spawnWelt() {
        String n = plugin.getConfig().getString("spawn.welt", "");
        if (n == null || n.isBlank()) {
            return plugin.getServer().getWorlds().isEmpty()
                    ? null : plugin.getServer().getWorlds().get(0);
        }
        return Bukkit.getWorld(n);
    }

    /** Liegt die Stelle im geschuetzten Bereich? Etwas grosszuegiger als
     * der Platz selbst, damit niemand die Kante untergraebt. */
    public boolean imSpawn(Location l) {
        if (l == null || l.getWorld() == null) return false;
        World sw = spawnWelt();
        if (sw == null || !l.getWorld().equals(sw)) return false;
        int puffer = plugin.getConfig().getInt("spawn.schutz-puffer", 10);
        double dx = l.getX() - (bau.mitteX() + 0.5);
        double dz = l.getZ() - (bau.mitteZ() + 0.5);
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d > bau.radius() + puffer) return false;
        double dy = Math.abs(l.getY() - bau.mitteY());
        return dy <= 40;
    }

    /** Darf dieser Spieler hier trotzdem? */
    private boolean darf(Player p) {
        return p.hasPermission("oeko.spawn.bauen");
    }

    @EventHandler(ignoreCancelled = true)
    public void aufAbbau(BlockBreakEvent e) {
        if (!imSpawn(e.getBlock().getLocation()) || darf(e.getPlayer())) return;
        e.setCancelled(true);
        e.getPlayer().sendMessage("§cAm Spawn wird nicht gebaut.");
    }

    @EventHandler(ignoreCancelled = true)
    public void aufAufbau(BlockPlaceEvent e) {
        if (!imSpawn(e.getBlock().getLocation()) || darf(e.getPlayer())) return;
        e.setCancelled(true);
        e.getPlayer().sendMessage("§cAm Spawn wird nicht gebaut.");
    }

    @EventHandler(ignoreCancelled = true)
    public void aufBenutzen(PlayerInteractEvent e) {
        if (e.getClickedBlock() == null) return;
        if (!imSpawn(e.getClickedBlock().getLocation()) || darf(e.getPlayer())) return;
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK
                || e.getAction() == Action.PHYSICAL) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void aufEimer(PlayerBucketEmptyEvent e) {
        if (!imSpawn(e.getBlock().getLocation()) || darf(e.getPlayer())) return;
        e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void aufEimerFuellen(PlayerBucketFillEvent e) {
        if (!imSpawn(e.getBlock().getLocation()) || darf(e.getPlayer())) return;
        e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void aufExplosion(EntityExplodeEvent e) {
        e.blockList().removeIf(b -> imSpawn(b.getLocation()));
    }

    @EventHandler(ignoreCancelled = true)
    public void aufBlockExplosion(BlockExplodeEvent e) {
        e.blockList().removeIf(b -> imSpawn(b.getLocation()));
    }

    @EventHandler(ignoreCancelled = true)
    public void aufFeuer(BlockBurnEvent e) {
        if (imSpawn(e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void aufAusbreiten(BlockSpreadEvent e) {
        if (imSpawn(e.getBlock().getLocation())) e.setCancelled(true);
    }

    /** Enderman, Ziegen, Wither - alles, was Bloecke anfasst. */
    @EventHandler(ignoreCancelled = true)
    public void aufMob(EntityChangeBlockEvent e) {
        if (imSpawn(e.getBlock().getLocation())) e.setCancelled(true);
    }

    /** Bilderrahmen und Gemaelde abschlagen. */
    @EventHandler(ignoreCancelled = true)
    public void aufHaenger(HangingBreakByEntityEvent e) {
        if (!imSpawn(e.getEntity().getLocation())) return;
        if (e.getRemover() instanceof Player p && darf(p)) return;
        e.setCancelled(true);
    }

    /** Am Spawn entsteht nichts von selbst. Ein Zombie, der nachts
     * hinter dem Brunnen steht, hat auf einem Ankunftsplatz nichts
     * verloren. */
    @EventHandler(ignoreCancelled = true)
    public void aufMobSpawn(CreatureSpawnEvent e) {
        if (!imSpawn(e.getLocation())) return;
        CreatureSpawnEvent.SpawnReason r = e.getSpawnReason();
        if (r == CreatureSpawnEvent.SpawnReason.CUSTOM
                || r == CreatureSpawnEvent.SpawnReason.SPAWNER_EGG
                || r == CreatureSpawnEvent.SpawnReason.BREEDING
                || r == CreatureSpawnEvent.SpawnReason.DISPENSE_EGG) {
            return;
        }
        e.setCancelled(true);
    }

    /** Wer von der Platte faellt, kommt zurueck statt ins Wasser.
     * Laeuft in einem ruhigen Takt und prueft nur Hoehe und Abstand,
     * das kostet nichts. */
    public void rettung() {
        World w = spawnWelt();
        if (w == null) return;
        double minY = bau.mitteY() - 6;
        double maxDist = bau.radius() + 40;
        for (Player p : w.getPlayers()) {
            if (p == null) continue;
            Location loc = p.getLocation();
            if (loc.getY() > minY) continue;
            double dx = loc.getX() - (bau.mitteX() + 0.5);
            double dz = loc.getZ() - (bau.mitteZ() + 0.5);
            if (Math.sqrt(dx * dx + dz * dz) > maxDist) continue;
            p.setFallDistance(0f);
            p.teleport(bau.ankunft(w));
            p.setFallDistance(0f);
            p.sendMessage("§7Fast ins Leere gefallen – zurück auf den Platz.");
        }
    }

    /** Kein Sturzschaden am Spawn - die Platte ist hoch. */
    @EventHandler(ignoreCancelled = true)
    public void aufSchaden(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        if (!imSpawn(e.getEntity().getLocation())) return;
        DamageCause c = e.getCause();
        if (c == DamageCause.FALL || c == DamageCause.VOID) {
            e.setCancelled(true);
        }
    }
}
