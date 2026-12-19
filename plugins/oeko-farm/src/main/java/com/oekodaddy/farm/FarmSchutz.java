package com.oekodaddy.farm;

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
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class FarmSchutz implements Listener {

    private final JavaPlugin plugin;
    private final FarmSpawn bau;

    public FarmSchutz(JavaPlugin plugin, FarmSpawn bau) {
        this.plugin = plugin;
        this.bau = bau;
    }

    /**
     * Die drei Farmwelten aus der Konfiguration. Ohne diese Pruefung
     * wuerde der Schutz auch in Stadt und Garten greifen.
     */
    private boolean istFarmwelt(World w) {
        if (w == null) return false;
        String n = w.getName();
        return n.equalsIgnoreCase(plugin.getConfig().getString("welt", "farm"))
            || n.equalsIgnoreCase(plugin.getConfig().getString("welt-nether", "farm_nether"))
            || n.equalsIgnoreCase(plugin.getConfig().getString("welt-end", "farm_end"));
    }

    /**
     * Wie weit der Schutz in DIESER Welt reicht. Erst der Eintrag fuer
     * die Welt, sonst der allgemeine - so bekommt das End einen engen
     * Ring, ohne dass die Oberwelt darunter leidet.
     */
    private int bannkreis(World w) {
        int allgemein = plugin.getConfig().getInt("schutz-radius", 500);
        return plugin.getConfig().getInt("schutz-radius-" + w.getName(), allgemein);
    }

    /**
     * Gemessen wird waagrecht vom Platzmittelpunkt DIESER Welt. Die
     * Hoehe spielt keine Rolle: sonst koennte man den Ring untergraben
     * oder darueber abbauen.
     */
    public boolean geschuetzt(Location l) {
        if (l == null || !istFarmwelt(l.getWorld())) return false;
        World w = l.getWorld();
        int bann = bannkreis(w);
        double dx = l.getX() - bau.mitteX(w);
        double dz = l.getZ() - bau.mitteZ(w);
        return (dx * dx + dz * dz) <= (double) bann * bann;
    }

    /** Darf dieser Spieler trotzdem? */
    private boolean darf(Player p) {
        return p.hasPermission("oeko.farm.bauen") || p.hasPermission("oeko.admin");
    }

    private void sagNein(Player p) {
        int bann = bannkreis(p.getWorld());
        p.sendMessage("§cDie ersten §f" + bann + "§c Blöcke um den Platz "
                    + "sind geschützt. §7Geh weiter hinaus zum Abbauen.");
    }

    @EventHandler(ignoreCancelled = true)
    public void aufAbbau(BlockBreakEvent e) {
        if (!geschuetzt(e.getBlock().getLocation()) || darf(e.getPlayer())) return;
        e.setCancelled(true);
        sagNein(e.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void aufAufbau(BlockPlaceEvent e) {
        if (!geschuetzt(e.getBlock().getLocation()) || darf(e.getPlayer())) return;
        e.setCancelled(true);
        sagNein(e.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void aufBenutzen(PlayerInteractEvent e) {
        if (e.getClickedBlock() == null) return;
        if (!geschuetzt(e.getClickedBlock().getLocation()) || darf(e.getPlayer())) return;
        // Nur Bloecke sperren - sonst koennte man dort nicht einmal
        // sein eigenes Werkzeug benutzen.
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK || e.getAction() == Action.PHYSICAL) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void aufEimer(PlayerBucketEmptyEvent e) {
        if (!geschuetzt(e.getBlock().getLocation()) || darf(e.getPlayer())) return;
        e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void aufEimerFuellen(PlayerBucketFillEvent e) {
        if (!geschuetzt(e.getBlock().getLocation()) || darf(e.getPlayer())) return;
        e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void aufExplosion(EntityExplodeEvent e) {
        // Blockweise: eine Explosion am Rand soll nicht pauschal alles
        // verschonen oder alles zerlegen.
        e.blockList().removeIf(b -> geschuetzt(b.getLocation()));
    }

    @EventHandler(ignoreCancelled = true)
    public void aufBlockExplosion(BlockExplodeEvent e) {
        e.blockList().removeIf(b -> geschuetzt(b.getLocation()));
    }

    @EventHandler(ignoreCancelled = true)
    public void aufFeuer(BlockBurnEvent e) {
        if (geschuetzt(e.getBlock().getLocation())) e.setCancelled(true);
    }

    /** Enderman, Ziegen, Wither - alles, was Bloecke anfasst. */
    @EventHandler(ignoreCancelled = true)
    public void aufMob(EntityChangeBlockEvent e) {
        if (geschuetzt(e.getBlock().getLocation())) e.setCancelled(true);
    }

    /** Bilderrahmen und Gemaelde abschlagen. */
    @EventHandler(ignoreCancelled = true)
    public void aufHaenger(HangingBreakByEntityEvent e) {
        if (!geschuetzt(e.getEntity().getLocation())) return;
        if (e.getRemover() instanceof Player p && darf(p)) return;
        e.setCancelled(true);
    }

    /** Nah am Platz, nicht im ganzen Schutzring. */
    private boolean amPlatz(Location l) {
        if (l == null || !istFarmwelt(l.getWorld())) return false;
        World w = l.getWorld();
        int nah = plugin.getConfig().getInt("mobfrei-radius", 60);
        double dx = l.getX() - bau.mitteX(w);
        double dz = l.getZ() - bau.mitteZ(w);
        return (dx * dx + dz * dz) <= (double) nah * nah;
    }

    /**
     * Nichts soll hier von selbst entstehen. Was ein Spieler
     * absichtlich herbeiruft - Ei, Spawner, Zucht - bleibt erlaubt,
     * sonst koennte man am Treffpunkt nicht einmal sein Pferd
     * abstellen.
     */
    @EventHandler(ignoreCancelled = true)
    public void aufMobErscheinen(CreatureSpawnEvent e) {
        // Im ganzen Schutzring, nicht nur am Platz: dort darf ohnehin
        // niemand bauen, also soll dort auch nichts von selbst kommen.
        if (!geschuetzt(e.getLocation())) return;
        CreatureSpawnEvent.SpawnReason g = e.getSpawnReason();
        if (g == CreatureSpawnEvent.SpawnReason.CUSTOM
                || g == CreatureSpawnEvent.SpawnReason.SPAWNER_EGG
                || g == CreatureSpawnEvent.SpawnReason.BREEDING
                || g == CreatureSpawnEvent.SpawnReason.DISPENSE_EGG) {
            return;
        }
        e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void aufAusbreiten(BlockSpreadEvent e) {
        if (geschuetzt(e.getBlock().getLocation())) e.setCancelled(true);
    }

    /**
     * Hunger gibt es nur dort, wo auch gefarmt und gekaempft wird. In
     * Garten und Stadt sinkt die Leiste nicht - Essen waere dort nur
     * laestig. Aufgefuellt werden darf ueberall.
     */
    @EventHandler(ignoreCancelled = true)
    public void aufHunger(FoodLevelChangeEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        if (istFarmwelt(p.getWorld())) return;          // dort ganz normal
        if (e.getFoodLevel() >= p.getFoodLevel()) return;   // Auffullen erlauben
        e.setCancelled(true);
    }

    /**
     * Im Schutzring nimmt niemand Schaden. Das gilt fuer alle Arten -
     * Sturz, Feuer, Lava, Ertrinken, Mitspieler. Draussen, wo gefarmt
     * wird, bleibt alles wie gewohnt.
     */
    @EventHandler(ignoreCancelled = true)
    public void aufSchaden(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        if (!geschuetzt(p.getLocation())) return;
        e.setCancelled(true);
    }
}
