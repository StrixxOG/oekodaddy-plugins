package com.oekodaddy.garten;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventPriority;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class Geraetewirkung implements Listener {

    private final OekoGarten plugin;
    private final Gartengeraet geraete;
    private final Haustiere haustiere;
    private final NamespacedKey keySprinkler;   // "sprinkler"

    /** Wer bis wann einen Booster laufen hat. */
    private final Map<UUID, Long> booster = new ConcurrentHashMap<>();

    public Geraetewirkung(OekoGarten plugin, Gartengeraet geraete, Haustiere haustiere) {
        this.plugin = plugin;
        this.geraete = geraete;
        this.haustiere = haustiere;
        this.keySprinkler = new NamespacedKey(plugin, "sprinkler");
    }

    /**
     * Grundwirkung mal Zuschlaege. Der Hase zaehlt nur, wenn er im
     * Inventar liegt; der Booster nur, solange er laeuft.
     */
    private int staerke(Player p, int grund) {
        double f = 1.0;
        if (booster.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis()) {
            f += plugin.getConfig().getDouble("booster-zuschlag", 1.0);
        }
        if (hatHasen(p)) {
            f += plugin.getConfig().getDouble("haustier-zuschlag", 0.25);
        }
        return (int) Math.max(1, Math.round(grund * f));
    }

    /**
     * Zaehlt das herbeigerufene Tier, nicht mehr den Gegenstand im
     * Inventar - sonst bekaeme man den Bonus doppelt.
     */
    private boolean hatHasen(Player p) {
        return haustiere.finden(p.getUniqueId()) != null;
    }

    @EventHandler(ignoreCancelled = true)
    public void aufBenutzen(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;   // Nebenhand ueberspringen
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK
                && e.getAction() != Action.RIGHT_CLICK_AIR) return;
        Player p = e.getPlayer();
        ItemStack hand = p.getInventory().getItemInMainHand();
        String art = geraete.artVon(hand);
        if (art == null) return;

        if (art.equals("haustier")) {
            e.setCancelled(true);
            String name = plugin.getConfig().getString("haustier-name", "Gartenhase");
            haustiere.setzen(p, EntityType.RABBIT, p.getName() + "s " + name);
            hand.setAmount(hand.getAmount() - 1);
            p.playSound(p.getLocation(), Sound.ENTITY_RABBIT_AMBIENT, 1.0f, 1.2f);
            return;
        }

        if (art.equals("booster")) {
            e.setCancelled(true);
            long dauer = plugin.getConfig().getLong("booster-minuten", 15L) * 60000L;
            booster.put(p.getUniqueId(), System.currentTimeMillis() + dauer);
            hand.setAmount(hand.getAmount() - 1);
            p.sendMessage("§6Booster läuft für "
                    + plugin.getConfig().getLong("booster-minuten", 15L) + " Minuten.");
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.4f);
            return;
        }

        if (!art.equals("giesskanne")) return;
        e.setCancelled(true);
        Block b = e.getClickedBlock();
        if (b == null) {
            p.sendMessage("§7Ziel eine Pflanze an.");
            return;
        }
        // Die Pflanze sitzt ueber dem Ackerboden und hat selbst
        // keinen Block mehr - also beide Stellen versuchen.
        Location ziel = b.getLocation();
        if (plugin.restMinuten(ziel) < 0) {
            ziel = b.getRelative(BlockFace.UP).getLocation();
        }
        giessenAn(p, hand, ziel);
    }

    /** Giesst an dieser Stelle und verbraucht eine Fuellung. */
    private void giessenAn(Player p, ItemStack hand, Location ziel) {
        if (geraete.fuellungen(hand) <= 0) {
            p.sendMessage("§cDie Gießkanne ist leer. §7Bei der Gärtnerin gibt es eine neue.");
            return;
        }
        int minuten = staerke(p, geraete.geraet("giesskanne").wert());
        if (!plugin.giessen(ziel, minuten)) {
            p.sendMessage("§7Hier wächst nichts, was Wasser braucht.");
            return;
        }
        int rest = geraete.verbrauchen(hand);
        long nochMin = plugin.restMinuten(ziel);
        p.sendMessage("§bGegossen: §f" + minuten + " Minuten §bschneller. §7Noch "
                + nochMin + " Min. §8Füllungen: " + rest);
        ziel.getWorld().spawnParticle(Particle.SPLASH, ziel.clone().add(0.5, 1.2, 0.5), 12);
        if (rest <= 0) {
            hand.setAmount(hand.getAmount() - 1);
            p.sendMessage("§7Die Gießkanne ist aufgebraucht.");
        }
    }

    /**
     * Giessen durch Anklicken der Pflanze selbst. Laeuft mit niedriger
     * Reihenfolge VOR der Ernte und bricht ab, sonst wuerde geerntet
     * statt gegossen.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void aufPflanzeKlick(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (!"giesskanne".equals(geraete.artVon(hand))) return;
        if (!plugin.bildFeld(e.getRightClicked())) return;
        e.setCancelled(true);
        giessenAn(p, hand, plugin.bildOrt(e.getRightClicked()));
    }

    /**
     * Ein hingestellter Block traegt keine Beschreibung mehr. Deshalb wird
     * seine Stelle am Chunk vermerkt - so wie bei den gesetzten Staemmen.
     */
    @EventHandler(ignoreCancelled = true)
    public void aufAufbau(BlockPlaceEvent e) {
        if (!"sprinkler".equals(geraete.artVon(e.getItemInHand()))) return;
        merken(e.getBlock(), true);
        e.getPlayer().sendMessage("§bSprinkler aufgestellt. §7Er gießt von selbst.");
    }

    @EventHandler(ignoreCancelled = true)
    public void aufAbbau(BlockBreakEvent e) {
        if (!istSprinkler(e.getBlock())) return;
        merken(e.getBlock(), false);
        e.setDropItems(false);
        Gartengeraet.Geraet g = geraete.geraet("sprinkler");
        if (g != null) e.getBlock().getWorld().dropItemNaturally(
                e.getBlock().getLocation(), geraete.bauen(g, 1));
    }

    private long packen(Block b) {
        return (((long) b.getY() + 2048L) << 8) | ((b.getX() & 15L) << 4) | (b.getZ() & 15L);
    }

    private boolean istSprinkler(Block b) {
        long w = packen(b);
        long[] a = b.getChunk().getPersistentDataContainer()
                    .getOrDefault(keySprinkler, PersistentDataType.LONG_ARRAY, new long[0]);
        for (long v : a) if (v == w) return true;
        return false;
    }

    private void merken(Block b, boolean dazu) {
        long w = packen(b);
        long[] a = b.getChunk().getPersistentDataContainer()
                    .getOrDefault(keySprinkler, PersistentDataType.LONG_ARRAY, new long[0]);
        List<Long> neu = new ArrayList<>();
        for (long v : a) if (v != w) neu.add(v);
        if (dazu) neu.add(w);
        long[] aus = new long[neu.size()];
        for (int i = 0; i < neu.size(); i++) aus[i] = neu.get(i);
        if (aus.length == 0) {
            b.getChunk().getPersistentDataContainer().remove(keySprinkler);
        } else {
            b.getChunk().getPersistentDataContainer()
             .set(keySprinkler, PersistentDataType.LONG_ARRAY, aus);
        }
    }

    /**
     * Wird von aussen regelmaessig gerufen und giesst rund um jeden
     * Sprinkler in geladenen Chunks.
     */
    public void takt() {
        World w = Bukkit.getWorld(plugin.getConfig().getString("welt", "garten"));
        if (w == null) return;
        int reich = plugin.getConfig().getInt("sprinkler-reichweite", 4);
        int minuten = plugin.getConfig().getInt("sprinkler-minuten", 2);
        for (Chunk ch : w.getLoadedChunks()) {
            long[] a = ch.getPersistentDataContainer()
                         .getOrDefault(keySprinkler, PersistentDataType.LONG_ARRAY, new long[0]);
            for (long v : a) {
                int y = (int) ((v >> 8) - 2048L);
                int x = (ch.getX() << 4) + (int) ((v >> 4) & 15L);
                int z = (ch.getZ() << 4) + (int) (v & 15L);
                for (int dx = -reich; dx <= reich; dx++) {
                    for (int dz = -reich; dz <= reich; dz++) {
                        plugin.giessen(new Location(w, x + dx, y, z + dz), minuten);
                    }
                }
            }
        }
    }
}
