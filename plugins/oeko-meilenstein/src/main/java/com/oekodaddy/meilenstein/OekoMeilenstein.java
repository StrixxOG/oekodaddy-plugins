package com.oekodaddy.meilenstein;

import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.*;

public final class OekoMeilenstein extends JavaPlugin implements Listener, CommandExecutor {
    private Gesetzte gesetzte;
    private Meilensteine steine;
    private MeilensteinMenue menue;

    @Override public void onEnable() {
        saveDefaultConfig();
        gesetzte = new Gesetzte(this);
        steine = new Meilensteine(this);
        menue = new MeilensteinMenue(this, steine);
        // Listener registrieren, damit Events an beide Stellen geleitet werden
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(menue, this);
        // Befehlszuweisung mit Null-Check, da getCommand() null sein kann
        PluginCommand cmd = getCommand("meilenstein");
        if (cmd != null) cmd.setExecutor(this);
        // Speichern in Ticks umrechnen, mindestens 1 Minute (20*60 Ticks)
        long mins = Math.max(1, getConfig().getLong("speichern-minuten", 5));
        getServer().getScheduler().runTaskTimer(this, steine::speichern, mins * 20L * 60, mins * 20L * 60);
        getLogger().info("Meilensteine geladen: " + steine.alle().size());
    }

    @Override public void onDisable() { steine.speichern(); }

    /** In welche Art faellt dieser Block - oder null. */
    private String artVon(Material m) {
        if (Tag.LOGS.isTagged(m)) return "holz";
        if (m.name().endsWith("_ORE") || m == Material.ANCIENT_DEBRIS) return "erz";
        if (m == Material.STONE || m == Material.COBBLESTONE || m == Material.DEEPSLATE ||
            m == Material.COBBLED_DEEPSLATE || m == Material.ANDESITE || m == Material.DIORITE ||
            m == Material.GRANITE || m == Material.TUFF || m == Material.CALCITE ||
            m == Material.BASALT || m == Material.BLACKSTONE || m == Material.NETHERRACK ||
            m == Material.END_STONE) return "stein";
        if (m == Material.DIRT || m == Material.GRASS_BLOCK || m == Material.COARSE_DIRT ||
            m == Material.ROOTED_DIRT || m == Material.PODZOL || m == Material.SAND ||
            m == Material.RED_SAND || m == Material.GRAVEL || m == Material.CLAY ||
            m == Material.SOUL_SAND || m == Material.SOUL_SOIL || m == Material.MUD) return "erde";
        return null;
    }

    /** Zaehlt diese Welt mit? */
    private boolean zaehltWelt(World w) {
        // Welt ausschließen, wenn ihr Name (case-insensitive) in der Config steht
        return getConfig().getStringList("nicht-in-welten").stream()
                .noneMatch(n -> n.equalsIgnoreCase(w.getName()));
    }

    @EventHandler(ignoreCancelled = true)
    public void aufAbbau(BlockBreakEvent e) {
        Player p = e.getPlayer();
        // Kreativmodus ausschließen, um Admins vor Spam zu schützen
        if (p.getGameMode() == GameMode.CREATIVE) return;
        if (!zaehltWelt(e.getBlock().getWorld())) return;
        // Bereits gesetzte Blöcke nicht doppelt zählen
        if (gesetzte.vergessen(e.getBlock())) return;
        String a = artVon(e.getBlock().getType());
        if (a != null) melden(p, a, 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void aufAufbau(BlockPlaceEvent e) {
        Player p = e.getPlayer();
        if (p.getGameMode() == GameMode.CREATIVE) return;
        if (!zaehltWelt(e.getBlock().getWorld())) return;
        // Immer merken, damit der Block beim Abbau erkannt wird
        gesetzte.merken(e.getBlockPlaced());
        melden(p, "bauen", 1);
    }

    /**
     * Meldet Fortschritt und sagt Bescheid, wenn etwas fertig wird.
     */
    private void melden(Player p, String art, int menge) {
        List<Meilensteine.Stein> fertig = steine.fortschritt(p.getUniqueId(), art, menge);
        for (Meilensteine.Stein s : fertig) {
            // Auffällige Gold-Farbe und Sound, damit der Spieler den Erfolg sofort bemerkt
            p.sendMessage("§6Meilenstein §e" + s.titel() + " §6geschafft! Hol dir dein Belohnung mit /meilenstein.");
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
        }
    }

    @Override public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        // s ist CommandSender, daher st für Player verwenden, um Namenskonflikte zu vermeiden
        if (!(s instanceof Player st)) { s.sendMessage("Das geht nur im Spiel."); return true; }
        if (args.length == 0) { menue.oeffnen(st); return true; }
        if (args[0].equalsIgnoreCase("liste")) {
            // Fortschritt aller Meilensteine auflisten
            for (Meilensteine.Stein m : steine.alle()) {
                st.sendMessage("§7" + m.titel() + " §8| §7Stand: " + steine.standVon(st.getUniqueId(), m.art()) + " §8/ §7" + m.ziel());
            }
            return true;
        }
        s.sendMessage("§7/meilenstein - Menu\n§7/meilenstein liste - Fortschritt");
        return true;
    }
}
