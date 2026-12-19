package com.oekodaddy.stadt;

import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Platzhalter - wird vom Bauauftrag ersetzt. */
public final class Flaggen implements Listener {

    /** Die schaltbaren Einstellungen mit ihrer Vorgabe. */
    public static final String[] NAMEN = {
        "betreten", "mobs", "explosionen", "interagieren", "feuer", "pvp"
    };

    public interface PlotSuche {
        OekoStadt.Plot an(Location l);
    }

    private final JavaPlugin plugin;
    private final PlotSuche suche;
    // "gx:gz" -> Flagge -> Wert
    private final Map<String, Map<String, Boolean>> werte = new ConcurrentHashMap<>();
    private volatile boolean schmutzig = false;

    public Flaggen(JavaPlugin plugin, PlotSuche suche) {
        this.plugin = plugin;
        this.suche = suche;
    }

    /** Vorgabe aus der Konfiguration, falls fuer das Grundstueck nichts steht. */
    public boolean vorgabe(String flagge) {
        // PvP ist die einzige Flagge, die im Zweifel AUS ist.
        boolean standard = !flagge.equalsIgnoreCase("pvp");
        return plugin.getConfig().getBoolean("flaggen-vorgabe." + flagge, standard);
    }

    public boolean wert(String plotId, String flagge) {
        Map<String, Boolean> m = werte.get(plotId);
        if (m == null || !m.containsKey(flagge)) return vorgabe(flagge);
        return m.get(flagge);
    }

    public void setzen(String plotId, String flagge, boolean an) {
        werte.computeIfAbsent(plotId, k -> new ConcurrentHashMap<>()).put(flagge, an);
        schmutzig = true;
    }

    public boolean umschalten(String plotId, String flagge) {
        boolean neu = !wert(plotId, flagge);
        setzen(plotId, flagge, neu);
        return neu;
    }

    private static String id(OekoStadt.Plot p) {
        return p.gx() + ":" + p.gz();
    }

    /** true, wenn der Spieler zum Grundstueck gehoert. */
    private boolean gehoertDazu(OekoStadt.Plot p, UUID wer) {
        return p.besitzer().equals(wer) || p.mitglieder().contains(wer);
    }

    @EventHandler(ignoreCancelled = true)
    public void aufExplosion(EntityExplodeEvent e) {
        // Jeden betroffenen Block einzeln pruefen - eine Explosion reicht
        // ueber Grundstuecksgrenzen hinweg.
        e.blockList().removeIf(b -> {
            OekoStadt.Plot p = suche.an(b.getLocation());
            return p != null && !wert(id(p), "explosionen");
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void aufSpawn(CreatureSpawnEvent e) {
        if (e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.CUSTOM) return;
        if (e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.SPAWNER_EGG) return;
        OekoStadt.Plot p = suche.an(e.getLocation());
        if (p != null && !wert(id(p), "mobs")) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void aufBenutzen(PlayerInteractEvent e) {
        if (e.getClickedBlock() == null) return;
        Player s = e.getPlayer();
        if (s.hasPermission("oeko.admin")) return;
        OekoStadt.Plot p = suche.an(e.getClickedBlock().getLocation());
        if (p == null || gehoertDazu(p, s.getUniqueId())) return;
        if (!wert(id(p), "interagieren")) {
            e.setCancelled(true);
            s.sendMessage("§cHier darfst du nichts anfassen.");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void aufFeuer(BlockBurnEvent e) {
        OekoStadt.Plot p = suche.an(e.getBlock().getLocation());
        if (p != null && !wert(id(p), "feuer")) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void aufSchaden(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player opfer)) return;

        // Auch indirekt: Pfeile, Schneebaelle, Tritte - sonst kaempft man
        // eben mit dem Bogen weiter.
        Player taeter = null;
        if (e.getDamager() instanceof Player p) {
            taeter = p;
        } else if (e.getDamager() instanceof Projectile pr
                && pr.getShooter() instanceof Player p2) {
            taeter = p2;
        }
        if (taeter == null) return;

        if (!inStadtwelt(opfer.getLocation())) return;

        // In der Stadt gilt: kein Kampf. Nur wer es auf seinem eigenen
        // Grundstueck ausdruecklich einschaltet, darf dort kaempfen.
        OekoStadt.Plot p = suche.an(opfer.getLocation());
        if (p == null || !wert(id(p), "pvp")) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void aufBewegung(PlayerMoveEvent e) {
        if (e.getTo() == null) return;
        // Nur pruefen, wenn der Block gewechselt wurde - PlayerMoveEvent
        // feuert sonst vielfach je Sekunde und die Pruefung waere teuer.
        if (e.getFrom().getBlockX() == e.getTo().getBlockX()
                && e.getFrom().getBlockZ() == e.getTo().getBlockZ()) return;
        Player s = e.getPlayer();
        if (s.hasPermission("oeko.admin")) return;
        OekoStadt.Plot p = suche.an(e.getTo());
        if (p == null || gehoertDazu(p, s.getUniqueId())) return;
        if (!wert(id(p), "betreten")) {
            e.setCancelled(true);
            s.sendMessage("§cDieses Grundstück ist geschlossen.");
        }
    }

    /** Liegt die Stelle in der Stadtwelt? */
    private boolean inStadtwelt(Location l) {
        return l != null && l.getWorld() != null
            && l.getWorld().getName().equalsIgnoreCase(
                   plugin.getConfig().getString("welt", "stadt"));
    }

    private File datei() { return new File(plugin.getDataFolder(), "flaggen.yml"); }

    public void speichern() {
        if (!schmutzig) return;
        plugin.getDataFolder().mkdirs();
        YamlConfiguration y = new YamlConfiguration();
        y.options().pathSeparator('/');
        for (Map.Entry<String, Map<String, Boolean>> e : werte.entrySet()) {
            for (Map.Entry<String, Boolean> f : e.getValue().entrySet()) {
                y.set("plots/" + e.getKey().replace(':', '_') + "/" + f.getKey(),
                      f.getValue());
            }
        }
        try {
            y.save(datei());
            schmutzig = false;
        } catch (IOException ex) {
            plugin.getLogger().warning("flaggen.yml nicht schreibbar: " + ex.getMessage());
        }
    }

    public void laden() {
        werte.clear();
        File f = datei();
        if (!f.exists()) return;
        YamlConfiguration y = new YamlConfiguration();
        y.options().pathSeparator('/');
        try {
            y.load(f);
        } catch (Exception ex) {
            plugin.getLogger().warning("flaggen.yml nicht lesbar: " + ex.getMessage());
            return;
        }
        ConfigurationSection sec = y.getConfigurationSection("plots");
        if (sec == null) return;
        for (String k : sec.getKeys(false)) {
            ConfigurationSection p = sec.getConfigurationSection(k);
            if (p == null) continue;
            Map<String, Boolean> m = new ConcurrentHashMap<>();
            for (String fl : p.getKeys(false)) {
                m.put(fl, p.getBoolean(fl));
            }
            werte.put(k.replace('_', ':'), m);
        }
    }
}
